package ai.kouran.pessoal.anexo

import ai.kouran.pessoal.conversa.Cliente
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runInterruptible
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Achados(val texto: String, val fontes: List<Anexo>)

/** O que o Khaoryn consegue saber de agora, só com fontes públicas e grátis. {@code pesquisador} é o serviço que pesquisa, quando há chave para ele. */
class Internet(
    private val pesquisador: suspend (String) -> Achados?,
    private val clima: String = "https://api.open-meteo.com", private val lugares: String = "https://geocoding-api.open-meteo.com", private val noticias: String = "https://news.google.com",
    private val enciclopedia: String = "https://pt.wikipedia.org", private val moedas: String = "https://economia.awesomeapi.com.br", private val busca: String = "https://api.tavily.com", private val chaveDeBusca: () -> String = { "" }, /** Recusa endereços da rede de casa e do próprio celular. */ private val soFora: Boolean = false, base: OkHttpClient = Cliente.padrao,
) {
    private val rede = base.newBuilder().callTimeout(15, TimeUnit.SECONDS).build()

    private suspend fun pegar(url: String, maximo: Long = 2_000_000): Pair<String, String> = runInterruptible(Dispatchers.IO) {
        rede.newCall(Request.Builder().url(url).header("User-Agent", "Khaoryn/1.0 (assistente pessoal)").header("Accept-Language", "pt-BR,pt;q=0.9").build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            val fonte = r.body?.source() ?: throw IOException("vazio")
            fonte.request(maximo)
            fonte.buffer.readByteString(minOf(maximo, fonte.buffer.size)).string(r.body?.contentType()?.charset() ?: Charsets.UTF_8) to r.header("Content-Type").orEmpty()
        }
    }

    private suspend fun <T> tentar(acao: suspend () -> T): T? = try { acao() } catch (parou: CancellationException) { throw parou } catch (_: IOException) { null } catch (_: JSONException) { null } catch (_: IllegalArgumentException) { null }

    /** Null quando nada foi encontrado. Quem chama precisa dizer isso, e não inventar. */
    suspend fun procurar(pergunta: String, ondeMora: String?): Achados? = coroutineScope {
        val links = links(pergunta)
        if (links.isNotEmpty()) return@coroutineScope juntar(links.take(3).map { async { tentar { abrir(it) } } }.map { it.await() })
        val tarefas = ArrayList<suspend () -> Achados?>()
        if (CLIMA.containsMatchIn(pergunta)) (cidade(pergunta) ?: ondeMora)?.let { onde -> tarefas += { previsao(onde) } }
        if (MOEDA.containsMatchIn(pergunta)) tarefas += { cambio() }
        val prontos = juntar(tarefas.map { t -> async { tentar { t() } } }.map { it.await() })
        if (prontos != null) return@coroutineScope prontos
        val busca = limpar(pergunta)
        // Notícia pede data: as manchetes do dia vão junto com o conteúdo dos sites.
        if (Regex("not[ií]cia|manchete|novidade|aconteceu", RegexOption.IGNORE_CASE).containsMatchIn(pergunta)) juntar(listOf(async { tentar { manchetes(busca) } }, async { buscar(listOf(busca), 5, 9_000) }).map { it.await() })?.let { return@coroutineScope it }
        buscar(listOf(busca), 5, 9_000) ?: tentar { pesquisador(busca) } ?: juntar(listOf(async { tentar { manchetes(busca) } }, async { tentar { verbete(busca) } }).map { it.await() })
    }

    /**
     * Lê vários sites de uma vez e traz só os trechos que respondem. Com a chave do Tavily vale a cota do dono; sem ela, o modo aberto dele,
     * que é mais limitado. Null quando nada veio.
     */
    suspend fun buscar(consultas: List<String>, porConsulta: Int = 6, total: Int = 24_000): Achados? = coroutineScope {
        val paginas = consultas.distinct().take(4).map { c -> async { tentar { tavily(c, porConsulta) }.orEmpty() } }.flatMap { it.await() }.distinctBy { it.onde.substringBefore('#').trimEnd('/') }.sortedByDescending { it.nota }.take(10)
        if (paginas.isEmpty()) return@coroutineScope null
        val palavras = consultas.flatMap { Leitura.palavras(it) }.toSet(); val cada = (total / paginas.size).coerceIn(900, 5_000)
        Achados(paginas.joinToString("\n\n") { "[${it.titulo}] (${it.onde})\n${Leitura.melhor(it.texto, palavras, cada)}" }, paginas.map { Anexo(Tipo.FONTE, it.titulo.take(120), it.onde) })
    }

    private class Pagina(val titulo: String, val onde: String, val texto: String, val nota: Double)
    private suspend fun tavily(consulta: String, quantos: Int): List<Pagina> {
        val r = JSONObject(mandar("$busca/search", chaveDeBusca(), JSONObject().put("query", consulta.take(380)).put("search_depth", "basic").put("max_results", quantos).put("include_raw_content", true).put("include_answer", false)))
        val l = r.optJSONArray("results") ?: return emptyList()
        return (0 until l.length()).mapNotNull { l.optJSONObject(it) }.filter { it.optString("url").startsWith("http") }.map { p -> val cheio = if (p.isNull("raw_content")) "" else p.optString("raw_content"); Pagina(p.optString("title").ifBlank { p.optString("url") }, p.optString("url"), p.optString("content") + "\n\n" + cheio.take(60_000), p.optDouble("score", .0)) }
    }
    private suspend fun mandar(url: String, chave: String, corpo: JSONObject): String = runInterruptible(Dispatchers.IO) {
        val p = Request.Builder().url(url).post(corpo.toString().toRequestBody("application/json".toMediaType())).also { if (chave.isEmpty()) it.header("X-Tavily-Access-Mode", "keyless") else it.header("Authorization", "Bearer $chave") }.build()
        rede.newBuilder().callTimeout(30, TimeUnit.SECONDS).readTimeout(28, TimeUnit.SECONDS).build().newCall(p).execute().use { r -> if (!r.isSuccessful) throw IOException("HTTP ${r.code}"); r.body?.string().orEmpty() }
    }
    /** A imagem de um endereço. Se for uma página, a imagem principal dela. */
    suspend fun imagem(link: String): ByteArray = runInterruptible(Dispatchers.IO) {
        fun baixar(url: String, pagina: Boolean): ByteArray {
            conferir(url)
            val p = try { Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android) Khaoryn").header("Accept", "image/*,text/html;q=0.8").build() } catch (_: IllegalArgumentException) { throw IOException("Este endereço não parece certo.") }
            return rede.newBuilder().callTimeout(30, TimeUnit.SECONDS).build().newCall(p).execute().use { r ->
                if (!r.isSuccessful) throw IOException("O site não entregou a imagem (erro ${r.code}). Salve a imagem no celular e escolha pela galeria.")
                val corpo = r.body ?: throw IOException("O site não mandou nada."); val bytes = corpo.byteStream().readNBytes(20_000_000)
                if (!corpo.contentType().toString().startsWith("text/html")) return@use bytes
                val achada = if (!pagina) null else Regex("<meta[^>]+(?:og:image|twitter:image)[^>]*>", RegexOption.IGNORE_CASE).findAll(String(bytes)).firstNotNullOfOrNull { Regex("content=[\"']([^\"']+)", RegexOption.IGNORE_CASE).find(it.value)?.groupValues?.get(1) }
                baixar(r.request.url.resolve(achada?.replace("&amp;", "&") ?: throw IOException("Não achei uma imagem neste endereço. Abra a imagem sozinha no navegador e copie o link dela."))?.toString().orEmpty(), false)
            }
        }
        baixar(link.trim().let { if ("://" in it) it else "https://$it" }, true)
    }

    /** Confere uma chave nova com uma busca de verdade. Devolve o problema, ou null quando ela serve. */
    suspend fun conferirChave(chave: String): String? = try { mandar("$busca/search", chave, JSONObject().put("query", "previsão do tempo").put("search_depth", "basic").put("max_results", 1)); null } catch (falha: IOException) {
        when (falha.message) { "HTTP 401", "HTTP 403" -> "O Tavily recusou a chave. Copie de novo em app.tavily.com."; "HTTP 429", "HTTP 432", "HTTP 433" -> null; else -> "Não consegui falar com o Tavily agora. Confira a internet e tente de novo." }
    }

    private fun juntar(partes: List<Achados?>) = partes.filterNotNull().takeIf { it.isNotEmpty() }?.let { p -> Achados(p.joinToString("\n\n") { it.texto }, p.flatMap { it.fontes }) }

    private fun conferir(url: String) { if (soFora && ai.kouran.pessoal.acao.Sigilo.deCasa(try { url.toHttpUrl().host } catch (_: IllegalArgumentException) { throw IOException("Este endereço não parece certo.") })) throw IOException("Este endereço é da rede da casa ou do próprio celular, e não da internet.") }
    private suspend fun abrir(url: String): Achados {
        conferir(url)
        val (corpo, tipo) = pegar(url)
        if (!tipo.startsWith("text/") && "json" !in tipo && "xml" !in tipo) throw IOException("não é página")
        val (titulo, texto) = if ("html" in tipo) Documento.pagina(corpo) else "" to corpo
        if (texto.length < 40) throw IOException("sem texto")
        return Achados("Página $url\nTítulo: $titulo\n${texto.take(14_000)}", listOf(Anexo(Tipo.FONTE, titulo.ifBlank { url.toHttpUrl().host }, url)))
    }

    private suspend fun previsao(onde: String): Achados? {
        val achado = JSONObject(pegar("$lugares/v1/search".toHttpUrl().newBuilder().addQueryParameter("name", onde).addQueryParameter("count", "1").addQueryParameter("language", "pt").build().toString()).first).optJSONArray("results")?.optJSONObject(0) ?: return null
        val nome = listOf(achado.optString("name"), achado.optString("admin1"), achado.optString("country")).filter { it.isNotEmpty() }.joinToString(", ")
        val tudo = JSONObject(pegar("$clima/v1/forecast?latitude=${achado.getDouble("latitude")}&longitude=${achado.getDouble("longitude")}&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=7").first)
        val ja = tudo.getJSONObject("current"); val dias = tudo.getJSONObject("daily")
        val linhas = (0 until dias.getJSONArray("time").length()).joinToString("\n") { i ->
            "${dias.getJSONArray("time").getString(i)}: ${ceu(dias.getJSONArray("weather_code").optInt(i))}, mínima ${dias.getJSONArray("temperature_2m_min").opt(i)} °C, máxima ${dias.getJSONArray("temperature_2m_max").opt(i)} °C, chance de chuva ${dias.getJSONArray("precipitation_probability_max").opt(i)}%"
        }
        return Achados("Tempo em $nome, medido às ${ja.optString("time")}: ${ceu(ja.optInt("weather_code"))}, ${ja.opt("temperature_2m")} °C, sensação ${ja.opt("apparent_temperature")} °C, umidade ${ja.opt("relative_humidity_2m")}%, vento ${ja.opt("wind_speed_10m")} km/h.\n$linhas",
            listOf(Anexo(Tipo.FONTE, "Open-Meteo, $nome", "https://open-meteo.com")))
    }

    private suspend fun cambio(): Achados {
        val tudo = JSONObject(pegar("$moedas/json/last/USD-BRL,EUR-BRL,BTC-BRL").first)
        val linhas = tudo.keys().asSequence().map { tudo.getJSONObject(it) }.joinToString("\n") { "${it.optString("name")}: compra R$ ${it.optString("bid")}, venda R$ ${it.optString("ask")}, em ${it.optString("create_date")}" }
        return Achados("Cotações:\n$linhas", listOf(Anexo(Tipo.FONTE, "AwesomeAPI, cotações", "https://docs.awesomeapi.com.br")))
    }

    private suspend fun manchetes(busca: String): Achados? {
        val xml = pegar("$noticias/rss/search".toHttpUrl().newBuilder().addQueryParameter("q", busca).addQueryParameter("hl", "pt-BR").addQueryParameter("gl", "BR").addQueryParameter("ceid", "BR:pt-419").build().toString()).first
        val itens = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL).findAll(xml).take(8).mapNotNull { m ->
            fun campo(n: String) = Regex("<$n[^>]*>(.*?)</$n>", RegexOption.DOT_MATCHES_ALL).find(m.groupValues[1])?.groupValues?.get(1)?.let { Documento.pagina(it).second }.orEmpty()
            if (campo("title").isEmpty()) null else Triple(campo("title"), campo("pubDate"), campo("link"))
        }.toList()
        if (itens.isEmpty()) return null
        return Achados("Manchetes (só títulos, sem o texto das notícias):\n" + itens.joinToString("\n") { "- ${it.first} (${it.second})" }, itens.take(4).filter { it.third.startsWith("http") }.map { Anexo(Tipo.FONTE, it.first, it.third) })
    }

    private suspend fun verbete(busca: String): Achados? {
        val url = "$enciclopedia/w/api.php".toHttpUrl().newBuilder().addQueryParameter("action", "query").addQueryParameter("format", "json").addQueryParameter("generator", "search").addQueryParameter("gsrsearch", busca).addQueryParameter("gsrlimit", "2")
            .addQueryParameter("prop", "extracts|info").addQueryParameter("exintro", "1").addQueryParameter("explaintext", "1").addQueryParameter("exlimit", "2").addQueryParameter("inprop", "url").build()
        val paginas = JSONObject(pegar(url.toString()).first).optJSONObject("query")?.optJSONObject("pages") ?: return null
        val todas = paginas.keys().asSequence().map { paginas.getJSONObject(it) }.sortedBy { it.optInt("index") }.filter { it.optString("extract").isNotBlank() }.toList()
        if (todas.isEmpty()) return null
        return Achados(todas.joinToString("\n\n") { "Wikipédia, ${it.optString("title")}: ${it.optString("extract").take(2_500)}" }, todas.map { Anexo(Tipo.FONTE, "Wikipédia, ${it.optString("title")}", it.optString("fullurl")) })
    }

    companion object {
        private val LINK = Regex("https?://[^\\s<>\"')\\]]+")
        private val CLIMA = Regex("\\b(?:previs[aã]o|clima|temperatura|vai chover|chov\\w+|chuva|(?:como|qual)\\s+(?:est[aá]|[eé])\\s+o\\s+tempo|tempo (?:em|hoje|amanh[aã]|agora))\\b", RegexOption.IGNORE_CASE)
        private val MOEDA = Regex("\\b(?:cota[cç][aã]o|d[oó]lar|euro|bitcoin|c[aâ]mbio)\\b", RegexOption.IGNORE_CASE)
        private val PEDIDO = Regex("\\b(?:pesquis[ea]r?|procur[ea]r?|busc(?:a|ar|que))\\b.{0,40}\\b(?:internet|web|google|online|not[ií]cias?)\\b|^\\s*pesquis[ea]\\b|\\bna internet\\b", RegexOption.IGNORE_CASE)
        private val ATUAL = Regex("\\b(?:not[ií]cias?|[uú]ltimas novidades|manchetes?|quem ganhou|quanto (?:foi|ficou) o jogo|resultado do jogo|placar|que aconteceu (?:hoje|ontem)|(?:atual|atualmente|neste momento|essa semana|esta semana)|lan[cç]amentos?|pre[cç]o d[aeo]s?|quem [eé] o (?:presidente|governador|prefeito|t[eé]cnico))\\b", RegexOption.IGNORE_CASE)

        private val FUNDO = Regex("\\b(?:pesquis(?!ador)\\w*|investig\\w*|relat[oó]rio|levantamento|estud[ae] sobre|descubr\\w*|tudo sobre|a fundo)\\b", RegexOption.IGNORE_CASE)
        /** Pede um estudo de verdade, e não um dado rápido como o tempo ou o dólar. */
        fun querRelatorio(pergunta: String) = links(pergunta).isEmpty() && FUNDO.containsMatchIn(ai.kouran.pessoal.conversa.Entender.consertar(pergunta)) && !CLIMA.containsMatchIn(pergunta) && !MOEDA.containsMatchIn(pergunta)
        fun links(texto: String) = LINK.findAll(texto).map { it.value.trimEnd('.', ',', ';', '!', '?') }.distinct().toList()
        fun precisa(pergunta: String) = links(pergunta).isNotEmpty() || listOf(CLIMA, MOEDA, PEDIDO, ATUAL).any { it.containsMatchIn(pergunta) || it.containsMatchIn(ai.kouran.pessoal.conversa.Entender.consertar(pergunta)) }
        fun limpar(pergunta: String) = pergunta.replace(Regex("^\\s*(?:${ai.kouran.pessoal.Chamado.NOME}[,:]?\\s*)?(?:por favor,?\\s*)?(?:pesquis[ea]|procur[ea]|busque)\\s*(?:na (?:internet|web)|no google|online)?\\s*(?:sobre|por|:)?\\s*", RegexOption.IGNORE_CASE), "").trim().take(300).ifEmpty { pergunta.take(300) }
        fun cidade(pergunta: String) = Regex("\\b(?:em|para|de|no|na)\\s+(\\p{Lu}[\\p{L}'-]+(?:\\s+(?:d[aeo]s?\\s+)?\\p{Lu}[\\p{L}'-]+)*)").findAll(pergunta).lastOrNull()?.groupValues?.get(1)
        /** Onde o dono mora, se ele pediu para lembrar. */
        fun mora(lembrancas: List<String>) = lembrancas.firstNotNullOfOrNull { Regex("\\b(?:moro|mora|vivo|vive)\\s+em\\s+(\\p{Lu}[\\p{L}'-]+(?:\\s+(?:d[aeo]s?\\s+)?\\p{Lu}[\\p{L}'-]+)*)").find(it)?.groupValues?.get(1) }

        private fun ceu(codigo: Int) = when (codigo) {
            0 -> "céu limpo"; 1, 2 -> "poucas nuvens"; 3 -> "nublado"; 45, 48 -> "neblina"; in 51..57 -> "garoa"; in 61..67 -> "chuva"; in 71..77 -> "neve"; in 80..82 -> "pancadas de chuva"; in 95..99 -> "tempestade"; else -> "tempo indefinido"
        }
    }
}
