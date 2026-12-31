package ai.kouran.pessoal.anexo

import ai.kouran.pessoal.conversa.Cliente
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Motivo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Cria imagens no AI Horde: computadores de voluntários, de graça, com fila. O pedido fica visível para quem executa,
 * por isso o app avisa e nunca manda para lá nada além da descrição da imagem.
 */
class Desenhista(private val endereco: String = "https://aihorde.net/api/v2", base: OkHttpClient = Cliente.padrao, private val passo: Long = 4_000) {
    private val rede = base.newBuilder().callTimeout(60, TimeUnit.SECONDS).build()

    /** Uma queda rápida da conexão não pode perder o desenho: tenta de novo uma vez. */
    private suspend fun pedir(caminho: String, corpo: JSONObject? = null, metodo: String = if (corpo == null) "GET" else "POST"): Pair<Int, JSONObject> =
        try { umaVez(caminho, corpo, metodo) } catch (caiu: Falha) { if (caiu.motivo != Motivo.SEM_INTERNET) throw caiu; delay(1_500); umaVez(caminho, corpo, metodo) }

    private suspend fun umaVez(caminho: String, corpo: JSONObject?, metodo: String): Pair<Int, JSONObject> = runInterruptible(Dispatchers.IO) {
        val pedido = Request.Builder().url(endereco + caminho).header("apikey", "0000000000").header("Client-Agent", "KouranAI:1:pessoal").method(metodo, corpo?.toString()?.toRequestBody("application/json".toMediaType()))
        try { rede.newCall(pedido.build()).execute().use { r -> r.code to JSONObject(r.body?.string().orEmpty()) } }
        catch (erro: JSONException) { throw Falha(Motivo.SOBRECARGA, "resposta ilegível") } catch (erro: IOException) { throw Falha(Motivo.SEM_INTERNET, erro.javaClass.simpleName) }
    }

    private fun recusa(codigo: Int, corpo: JSONObject) = Falha(when (codigo) { 429 -> Motivo.LIMITE; 403 -> Motivo.SEM_SALDO; in 500..599 -> Motivo.SOBRECARGA; else -> Motivo.RECUSOU }, "HTTP $codigo ${corpo.optString("message").take(200)}")

    /** {@code andamento} conta a fila em palavras. Devolve os bytes da imagem. */
    suspend fun criar(descricao: String, andamento: (String) -> Unit): ByteArray {
        var id = ""
        // Tamanhos grandes às vezes são recusados para quem não tem conta. O menor sempre é aceito.
        for (lado in listOf(1_024, 768, 512)) {
            val (codigo, corpo) = pedir("/generate/async", JSONObject().put("prompt", "${descricao.take(900)} ### blurry, deformed, bad anatomy, watermark, text, signature, nudity").put("nsfw", false).put("censor_nsfw", true).put("r2", true).put("slow_workers", true)
                .put("params", JSONObject().put("width", lado).put("height", lado).put("steps", 24).put("cfg_scale", 6.5).put("sampler_name", "k_euler_a").put("karras", true).put("n", 1)).put("models", JSONArray()))
            if (codigo == 202) { id = corpo.optString("id"); break }
            if (codigo != 403 || lado == 512) throw recusa(codigo, corpo)
        }
        if (id.isEmpty()) throw Falha(Motivo.RECUSOU, "sem número de pedido")
        try {
            val limite = System.nanoTime() + 9 * 60_000_000_000L
            var falhas = 0
            while (true) {
                delay(passo)
                val (codigo, como) = try { pedir("/generate/check/$id") } catch (caiu: Falha) { if (++falhas > 5) throw caiu; continue }
                if (codigo == 429) { delay(passo); continue }
                if (codigo != 200) throw recusa(codigo, como)
                if (como.optBoolean("faulted") || !como.optBoolean("is_possible", true)) throw Falha(Motivo.SOBRECARGA, "ninguém pode desenhar agora")
                if (como.optBoolean("done")) break
                if (System.nanoTime() > limite) throw Falha(Motivo.DEMOROU, "fila longa")
                val fila = como.optInt("queue_position"); val espera = como.optInt("wait_time")
                andamento(if (fila > 0) "Na fila para desenhar, posição $fila" + (if (espera > 0) ", cerca de ${tempo(espera)}" else "") else "Desenhando…")
            }
            val (codigo, pronto) = pedir("/generate/status/$id")
            if (codigo != 200) throw recusa(codigo, pronto)
            val feita = pronto.optJSONArray("generations")?.optJSONObject(0) ?: throw Falha(Motivo.VAZIO, "sem imagem")
            if (feita.optBoolean("censored")) throw Falha(Motivo.RECUSOU, "o filtro do serviço bloqueou a imagem")
            val onde = feita.optString("img")
            id = ""
            return if (onde.startsWith("http")) runInterruptible(Dispatchers.IO) {
                try { rede.newCall(Request.Builder().url(onde).build()).execute().use { r -> if (!r.isSuccessful) throw Falha(Motivo.CAIU, "HTTP ${r.code}"); r.body?.bytes() ?: throw Falha(Motivo.VAZIO) } }
                catch (falha: Falha) { throw falha } catch (erro: IOException) { throw Falha(Motivo.CAIU, erro.javaClass.simpleName) }
            } else try { java.util.Base64.getMimeDecoder().decode(onde) } catch (erro: IllegalArgumentException) { throw Falha(Motivo.RECUSOU, "imagem ilegível") }
        } finally {
            // Desistiu ou deu errado: libera a vez na fila dos voluntários.
            if (id.isNotEmpty()) withContext(NonCancellable) { runCatching { pedir("/generate/status/$id", metodo = "DELETE") } }
        }
    }

    companion object {
        private val PEDIDO = Regex("^(?:kouran\\w*[,:]?\\s+)?(?:por favor,?\\s+)?(?:(?:voc[eê] )?(?:pode|consegue|quero que(?: voc[eê])?)\\s+)?(?:me\\s+)?(?:cri[ae]r?|ger[ae]r?|fa[cz](?:a|er)|desenh[ae]r?|mont[ae]r?|produz(?:a|ir))\\s+(?:para mim\\s+|pra mim\\s+)?(?:(?:uma?|a|o)\\s+)?(?:nova\\s+)?" +
            "(?:(?:imagem|imagens|foto|fotografia|ilustra[cç][aã]o|desenho|logo|logotipo|papel de parede|wallpaper|avatar)\\b\\s*(?:d[aeo]s?|com|que|mostrando|sobre|:)?\\s*)(.{3,})$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val DESENHE = Regex("^(?:kouran\\w*[,:]?\\s+)?(?:por favor,?\\s+)?desenh[ae]\\s+(.{3,})$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        /** O que desenhar, ou null se a frase não pede uma imagem. */
        fun pedido(texto: String): String? = (PEDIDO.find(texto.trim()) ?: DESENHE.find(texto.trim()))?.groupValues?.get(1)?.trim()?.trimEnd('.', '!')
        fun tempo(segundos: Int) = if (segundos < 90) "$segundos segundos" else "${(segundos + 30) / 60} minutos"
    }
}
