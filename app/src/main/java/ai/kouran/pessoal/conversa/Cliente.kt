package ai.kouran.pessoal.conversa

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** {@code partes} substitui o texto quando vai som ou imagem junto. */
data class Fala(val papel: String, val texto: String, val partes: JSONArray? = null)

/** O que o catálogo do serviço diz de um modelo. {@code gratis} null quando ele não informa preço. */
data class Oferta(val id: String, val gratis: Boolean?, val contexto: Int = 0, val ve: Boolean? = null,
    /** Cobra dinheiro de verdade, e não só do crédito que o serviço dá. */
    val soPago: Boolean = false)

/**
 * Fala com qualquer serviço no formato mais comum (Chat Completions). Todas as formas conhecidas de um serviço dizer
 * "não" são reconhecidas aqui, inclusive as que chegam disfarçadas de resposta.
 */
class Cliente(base: OkHttpClient = padrao, private val primeiraPalavra: Long = 35_000) {
    private val rede = base.newBuilder().readTimeout(primeiraPalavra, TimeUnit.MILLISECONDS).build()
    private val calma by lazy { rede.newBuilder().readTimeout(primeiraPalavra * 5, TimeUnit.MILLISECONDS).build() }
    private val semRitmo = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    suspend fun catalogo(endereco: String, chave: String): List<Oferta> = if (Gemini.eh(endereco)) chamar(Request.Builder().url(Gemini.casa(endereco) + "/models?pageSize=1000").header("x-goog-api-key", chave).build()) { Gemini.ofertas(JSONObject(corpo(it, 8_000_000))) }
    else chamar(Request.Builder().url("$endereco/models").header("Authorization", "Bearer $chave").build()) { resposta ->
        val tudo = corpo(resposta, 8_000_000).trim()
        val linhas = (if (tudo.startsWith("[")) JSONArray(tudo) else JSONObject(tudo).let { it.optJSONArray("data") ?: it.optJSONArray("models") }) ?: throw Falha(Motivo.RECUSOU, "catálogo sem data")
        (0 until linhas.length()).mapNotNull { linhas.optJSONObject(it)?.let(::oferta) }
    }

    /** {@code aoReceber} recebe o texto inteiro até agora. Devolve o texto final ou lança {@link Falha}. */
    suspend fun conversar(endereco: String, chave: String, modelo: String, falas: List<Fala>, limite: Int = 0, ritmo: Ritmo = Ritmo.MEDIO, aoReceber: suspend (String) -> Unit = {}): String {
        // Pedir mais ou menos raciocínio só funciona em alguns modelos. Quem recusa uma vez não é mais incomodado com isso.
        if (ritmo != Ritmo.MEDIO && "$endereco\n$modelo" !in semRitmo && Esforco.aceita(endereco, modelo)) try { return umaVez(endereco, chave, modelo, falas, limite, "max_tokens", ritmo, aoReceber) }
            catch (falha: Falha) { if (falha.motivo != Motivo.RECUSOU || "HTTP 4" !in falha.tecnico) throw falha; semRitmo += "$endereco\n$modelo" }
        if (limite <= 0 || Gemini.eh(endereco)) return umaVez(endereco, chave, modelo, falas, limite, "max_tokens", ritmo, aoReceber)
        // Cada família chama o limite de um jeito, e algumas não aceitam nenhum. Um "não" por causa disso não é um modelo quebrado.
        for (campo in listOf("max_tokens", "max_completion_tokens")) try { return umaVez(endereco, chave, modelo, falas, limite, campo, ritmo, aoReceber) }
            catch (falha: Falha) { if (falha.motivo != Motivo.RECUSOU || "HTTP 400" !in falha.tecnico) throw falha }
        return umaVez(endereco, chave, modelo, falas, 0, "", ritmo, aoReceber)
    }

    private suspend fun umaVez(endereco: String, chave: String, modelo: String, falas: List<Fala>, limite: Int, campo: String, ritmo: Ritmo, aoReceber: suspend (String) -> Unit): String {
        val google = Gemini.eh(endereco); val pede = ritmo != Ritmo.MEDIO && "$endereco\n$modelo" !in semRitmo && Esforco.aceita(endereco, modelo)
        val mensagens = JSONArray()
        falas.forEach { mensagens.put(JSONObject().put("role", it.papel).put("content", it.partes ?: it.texto)) }
        val pedido = JSONObject().put("model", modelo).put("messages", mensagens).put("stream", true)
        if (limite > 0) pedido.put(campo, limite)
        if (pede && !google) pedido.put("reasoning_effort", if (ritmo == Ritmo.RAPIDO) "low" else "high")
        val montado = if (google) Request.Builder().url("${Gemini.casa(endereco)}/${Gemini.caminho(modelo)}:streamGenerateContent?alt=sse").header("x-goog-api-key", chave).post(Gemini.pedido(modelo, falas, limite, if (pede) ritmo else Ritmo.MEDIO).toString().toRequestBody(JSON)).build()
        else Request.Builder().url("$endereco/chat/completions").header("Authorization", "Bearer $chave").header("Accept", "text/event-stream, application/json")
            .post(pedido.toString().toRequestBody(JSON)).build()
        return chamar(montado, ritmo) { resposta ->
            // O Pollinations responde "sem saldo" como se fosse uma fala do modelo e avisa só neste cabeçalho.
            resposta.header("X-Pollinations-Notice")?.let { throw Falha(if (it.contains("PERMISSION")) Motivo.DESLIGADO else Motivo.SEM_SALDO, it) }
            if (resposta.header("Content-Type").orEmpty().startsWith("text/html")) throw Falha(Motivo.RECUSOU, "página no lugar da resposta")
            val texto = StringBuilder(); var pensou = false
            if (resposta.header("Content-Type").orEmpty().startsWith("application/json")) {
                val tudo = JSONObject(corpo(resposta, 2_000_000)); texto.append(pedaco(tudo, "message")); pensou = pensa(tudo, "message")
            } else {
                val fonte = resposta.body?.source() ?: throw Falha(Motivo.VAZIO)
                var fim = false
                try {
                    while (!fim) {
                        coroutineContext.ensureActive()
                        val linha = fonte.readUtf8Line() ?: break
                        if (!linha.startsWith("data:")) continue
                        val dado = linha.substring(5).trim()
                        if (dado == "[DONE]") { fim = true; continue }
                        val evento = try { JSONObject(dado) } catch (ruim: JSONException) { throw Falha(Motivo.CAIU, "trecho ilegível") }
                        val (novo, acabou) = if (google) { erroEm(evento); Gemini.trecho(evento) } else pedaco(evento, "delta") to false
                        if (!pensou) pensou = if (google) Gemini.pensou(evento) else pensa(evento, "delta")
                        if (novo.isNotEmpty()) { texto.append(novo); aoReceber(texto.toString()) }
                        if (!evento.optJSONArray("choices")?.optJSONObject(0)?.optString("finish_reason").let { it.isNullOrEmpty() || it == "null" } || acabou) fim = true
                    }
                } catch (parou: IOException) {
                    coroutineContext.ensureActive()
                    if (parou is Falha) throw parou
                    throw if (texto.isBlank()) Falha(Motivo.DEMOROU, parou.javaClass.simpleName) else Interrompida(texto.toString())
                }
                if (!fim && !(pensou && limite > 0)) throw if (texto.isBlank()) Falha(Motivo.VAZIO, "terminou sem fim") else Interrompida(texto.toString())
            }
            // No teste, quem gastou o limite pensando também está vivo.
            texto.toString().trim().ifEmpty { if (pensou && limite > 0) PENSOU else throw Falha(Motivo.VAZIO) }
        }
    }

    /** Um pedido inteiro de uma vez, para quando a resposta traz mais do que texto. */
    suspend fun inteiro(endereco: String, chave: String, pedido: JSONObject): JSONObject =
        chamar(Request.Builder().url("$endereco/chat/completions").header("Authorization", "Bearer $chave").post(pedido.toString().toRequestBody(JSON)).build()) { JSONObject(corpo(it, 4_000_000)) }

    /** Transforma uma gravação em texto, no formato de transcrição que Groq e Mistral usam. */
    suspend fun transcrever(endereco: String, chave: String, modelo: String, wav: ByteArray, dica: String = ""): String {
        val corpo = MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("model", modelo).addFormDataPart("language", "pt").addFormDataPart("temperature", "0")
            .addFormDataPart("response_format", "json").also { if (dica.isNotBlank()) it.addFormDataPart("prompt", dica.take(700)) }.addFormDataPart("file", "voz.wav", wav.toRequestBody("audio/wav".toMediaType())).build()
        return chamar(Request.Builder().url("$endereco/audio/transcriptions").header("Authorization", "Bearer $chave").post(corpo).build()) { resposta ->
            val tudo = JSONObject(corpo(resposta, 1_000_000))
            if (!tudo.has("text")) throw Falha(Motivo.RECUSOU, "transcrição sem texto")
            tudo.optString("text").trim()
        }
    }

    /** A conexão caiu, mas parte da resposta chegou. */
    class Interrompida(val parte: String) : IOException(Motivo.CAIU.explicacao)

    private fun pedaco(evento: JSONObject, onde: String): String {
        erroEm(evento)
        val conteudo = evento.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject(onde)?.opt("content")
        return conteudo as? String ?: ""
    }

    private fun pensa(evento: JSONObject, onde: String): Boolean {
        val m = evento.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject(onde) ?: return false
        return listOf("reasoning_content", "reasoning").any { (m.opt(it) as? String)?.isNotBlank() == true }
    }

    private fun erroEm(evento: JSONObject) {
        val erro = evento.opt("error")
        if (erro != null && erro != JSONObject.NULL) throw Falha(motivo((erro as? JSONObject)?.optInt("code") ?: 0, erro.toString()), erro.toString().take(300))
    }

    private fun oferta(linha: JSONObject): Oferta? {
        val id = linha.optString("id").ifEmpty { return null }
        val preco = linha.optJSONObject("pricing")
        val cobra = preco?.keys()?.asSequence()?.any { preco.optString(it).toDoubleOrNull()?.let { valor -> valor > 0 } == true }
        val pago = linha.optBoolean("paid_only") || linha.optBoolean("agent")
        val entradas = (linha.optJSONObject("architecture")?.optJSONArray("input_modalities") ?: linha.optJSONArray("input_modalities"))?.toString()
        return Oferta(id, if (pago) false else cobra?.not(), maxOf(linha.optInt("context_length"), linha.optInt("context_window")), entradas?.contains("image"), linha.optBoolean("paid_only"))
    }

    private suspend fun <T> chamar(pedido: Request, ritmo: Ritmo = Ritmo.MEDIO, ler: suspend (Response) -> T): T = withContext(Dispatchers.IO) {
        // Quem pensa muito demora a escrever a primeira palavra, e isso não é estar fora do ar.
        val rede = if (ritmo == Ritmo.LONGO) calma else rede
        var chamada = rede.newCall(pedido)
        val vigia = launch(start = CoroutineStart.UNDISPATCHED) { try { awaitCancellation() } finally { chamada.cancel() } }
        try {
            responder(chamada) { rede.newCall(pedido).also { chamada = it } }.use { resposta ->
                if (!resposta.isSuccessful) {
                    val texto = runCatching { corpo(resposta, 40_000) }.getOrDefault("")
                    throw Falha(motivo(resposta.code, texto), "HTTP ${resposta.code} ${texto.take(200)}", espera(resposta.header("Retry-After"), texto))
                }
                ler(resposta)
            }
        } catch (ruim: JSONException) {
            throw Falha(Motivo.RECUSOU, "formato desconhecido")
        } finally {
            vigia.cancel()
        }
    }

    /** Uma conexão que caiu antes de qualquer resposta (troca de antena, Wi-Fi piscando) merece outra chance antes de dizer "sem internet". */
    private suspend fun responder(primeira: Call, nova: () -> Call): Response {
        var chamada = primeira
        for (espera in longArrayOf(900, 2_500, 0)) try { return chamada.execute() } catch (erro: IOException) {
            coroutineContext.ensureActive()
            if (erro is java.net.SocketTimeoutException) throw Falha(Motivo.DEMOROU, erro.javaClass.simpleName)
            if (espera == 0L) throw Falha(Motivo.SEM_INTERNET, erro.javaClass.simpleName + " " + erro.message.orEmpty().take(120))
            delay(espera)
            chamada = nova()
        }
        error("sem saída")
    }

    private fun corpo(resposta: Response, maximo: Long): String {
        val fonte = resposta.body?.source() ?: return ""
        fonte.request(maximo)
        return fonte.buffer.readUtf8(minOf(maximo, fonte.buffer.size))
    }

    companion object {
        const val PENSOU = "(só pensou)"
        private val JSON = "application/json; charset=utf-8".toMediaType()
        val padrao: OkHttpClient by lazy { OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).callTimeout(5, TimeUnit.MINUTES).build() }

        /** Em quanto tempo o serviço volta a atender: no cabeçalho, no "retryDelay" do Google ou no "try again in 7.5s" da Groq. */
        fun espera(cabecalho: String?, texto: String): Long {
            val dia = Regex("per ?day|daily|\\b[RT]PD\\b|PerDay|free-models-per-day", RegexOption.IGNORE_CASE).containsMatchIn(texto)
            val dito = Regex("\"retryDelay\"\\s*:\\s*\"([\\d.]+)s\"").find(texto)?.groupValues?.get(1)?.toDoubleOrNull()
                ?: Regex("(?:try again|retry) in (?:(\\d+)h)?\\s*(?:(\\d+)m(?!s))?\\s*(?:([\\d.]+)\\s*(ms|s))?", RegexOption.IGNORE_CASE).find(texto)?.groupValues?.let { (_, h, m, s, u) -> ((h.toDoubleOrNull() ?: 0.0) * 3600 + (m.toDoubleOrNull() ?: 0.0) * 60 + (s.toDoubleOrNull() ?: 0.0) / (if (u == "ms") 1000 else 1)).takeIf { it > 0 } }
                ?: cabecalho?.trim()?.toDoubleOrNull()
            val ms = ((dito ?: 0.0) * 1000).toLong()
            // O limite do dia não volta em segundos, mesmo quando o serviço sugere isso.
            return if (dia) maxOf(ms, 3 * 3_600_000L) else ms
        }

        fun motivo(codigo: Int, texto: String): Motivo {
            val t = texto.lowercase()
            return when {
                codigo == 401 || t.contains("access_token_type_unsupported") || t.contains("api key not valid") || t.contains("api_key_invalid") || t.contains("invalid api key") -> Motivo.CHAVE
                codigo == 402 || t.contains("insufficient_quota") || t.contains("insufficient balance") || t.contains("limit: 0,") || t.contains("limit: 0\\n") || t.contains("requires more credits") -> Motivo.SEM_SALDO
                codigo == 429 || t.contains("rate_limit") || t.contains("resource_exhausted") -> Motivo.LIMITE
                codigo == 404 || codigo == 410 || t.contains("decommissioned") || t.contains("model_not_found") || t.contains("does not exist") -> Motivo.DESLIGADO
                codigo == 403 -> Motivo.DESLIGADO
                codigo >= 500 || t.contains("overloaded") -> Motivo.SOBRECARGA
                else -> Motivo.RECUSOU
            }
        }
    }
}

/** O quanto ele pensa antes de responder, escolhido pelo dono na conversa. */
enum class Ritmo(val nome: String, val detalhe: String) {
    RAPIDO("Rápido", "Responde na hora, direto ao ponto"), MEDIO("Médio", "Equilibra rapidez e capricho"), LONGO("Longo", "Pensa com calma, confere e responde completo")
}

/** Quais modelos aceitam que se peça mais ou menos raciocínio. */
internal object Esforco {
    private val PENSA = Regex("gpt-oss|gpt-5|qwen-?3|qwq|deepseek|nemotron|magistral|glm|grok|minimax|think|reason|(?:^|[^a-z0-9])o[1-9](?:[^a-z0-9]|$)")
    private val GOOGLE = Regex("gemini-(?:2\\.5|[3-9]|\\d{2})")
    fun aceita(endereco: String, modelo: String) = if (Gemini.eh(endereco)) GOOGLE.containsMatchIn(modelo) else PENSA.containsMatchIn(modelo.lowercase())
}
