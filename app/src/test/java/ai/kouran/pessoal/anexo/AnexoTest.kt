package ai.kouran.pessoal.anexo

import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Motivo
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AnexoTest {
    private val servidor = MockWebServer()
    private val vistos = ArrayList<String>()
    private var responde: (String, String) -> MockResponse = { _, _ -> MockResponse().setResponseCode(404) }
    private lateinit var url: String

    @Before fun ligar() {
        servidor.dispatcher = object : Dispatcher() { override fun dispatch(request: RecordedRequest): MockResponse { val c = "${request.method} ${request.path}"; synchronized(vistos) { vistos += c }; return responde(c, request.body.readUtf8()) } }
        servidor.start(); url = servidor.url("/").toString().trimEnd('/')
    }
    @After fun desligar() = servidor.shutdown()

    private fun pacote(vararg partes: Pair<String, String>) = ByteArrayInputStream(ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> partes.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } } }.toByteArray())

    @Test fun leWordExcelEPowerPoint() {
        assertEquals("Olá & mundo\nLinha 2", Documento.office("a.docx", pacote("word/document.xml" to "<w:document><w:p><w:r><w:t>Olá &amp; mundo</w:t></w:r></w:p><w:p><w:t>Linha 2</w:t></w:p></w:document>")))
        assertEquals("Planilha 1\nNome | 10\n | dentro", Documento.office("a.xlsx", pacote("xl/sharedStrings.xml" to "<sst><si><t>Nome</t></si></sst>",
            "xl/worksheets/sheet1.xml" to "<sheetData><row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\"><v>10</v></c></row><row r=\"2\"><c r=\"A2\"/><c r=\"B2\" t=\"inlineStr\"><is><t>dentro</t></is></c></row></sheetData>")))
        assertTrue(Documento.office("a.pptx", pacote("ppt/slides/slide10.xml" to "<a:p><a:t>dez</a:t></a:p>", "ppt/slides/slide2.xml" to "<a:p><a:t>dois</a:t></a:p>")).startsWith("Slide 2\ndois"))
        assertEquals("ação", Documento.texto(ByteArrayInputStream("ação".toByteArray(Charsets.ISO_8859_1))))
    }

    @Test fun paginaViraTextoLimpo() {
        val (titulo, texto) = Documento.pagina("<html><head><title>Um &eacute; dois</title><style>p{}</style></head><body><nav>menu</nav><h1>Oi</h1><p>Texto  &#39;bom&#39;</p><script>x()</script><footer>fim</footer></body></html>")
        assertEquals("Um é dois", titulo); assertEquals("Oi\nTexto 'bom'", texto)
    }

    @Test fun reconhecePedidoDeImagem() {
        assertEquals("um gato astronauta", Desenhista.pedido("Crie uma imagem de um gato astronauta."))
        assertEquals("um dragão azul", Desenhista.pedido("Kouran, por favor, desenhe um dragão azul"))
        assertEquals("minha loja de bolos", Desenhista.pedido("você pode criar um logo para mim com minha loja de bolos".replace("para mim com", "com")))
        for (nao in listOf("Crie um texto sobre imagem de marca", "Como criar uma imagem de disco no Linux?", "O que há nesta imagem?", "Faça um plano de estudos")) assertNull(nao, Desenhista.pedido(nao))
    }

    @Test fun sabeQuandoPrecisaDaInternet() {
        for (sim in listOf("vai chover amanhã em Salvador?", "Qual a cotação do dólar?", "pesquise na internet sobre abelhas", "últimas notícias do Bahia", "resuma https://exemplo.com/a", "quem é o presidente do Brasil?")) assertTrue(sim, Internet.precisa(sim))
        for (nao in listOf("me explique fotossíntese", "quanto é 2+2", "escreva um poema", "passei muito tempo estudando")) assertFalse(nao, Internet.precisa(nao))
        assertEquals("abelhas nativas", Internet.limpar("Pesquise na internet sobre abelhas nativas")); assertEquals("Feira de Santana", Internet.cidade("como está o tempo em Feira de Santana hoje?"))
        assertEquals("Vitória da Conquista", Internet.mora(listOf("gosta de café", "moro em Vitória da Conquista"))); assertEquals(listOf("https://a.com/x"), Internet.links("veja https://a.com/x."))
    }

    private fun internet(pesquisador: suspend (String) -> Achados? = { null }) = Internet(pesquisador, url, url, url, url, url)

    @Test fun previsaoComACidadeDaPergunta() = runBlocking {
        responde = { c, _ -> if ("search" in c) MockResponse().setBody("""{"results":[{"name":"Salvador","admin1":"Bahia","country":"Brasil","latitude":-12.9,"longitude":-38.5}]}""")
            else MockResponse().setBody("""{"current":{"time":"2026-12-31T15:00","temperature_2m":30.1,"apparent_temperature":34,"relative_humidity_2m":70,"weather_code":2,"wind_speed_10m":12},"daily":{"time":["2026-12-31"],"weather_code":[61],"temperature_2m_max":[31],"temperature_2m_min":[25],"precipitation_probability_max":[80]}}""") }
        val a = internet { fail(); null }.procurar("Vai chover em Salvador?", null)!!
        assertTrue(a.texto, listOf("Salvador, Bahia", "30.1 °C", "chance de chuva 80%", "chuva").all { it in a.texto }); assertEquals(1, a.fontes.size)
    }

    @Test fun semPesquisadorUsaManchetesEWikipediaESemNadaAvisa() = runBlocking {
        responde = { c, _ -> if ("/rss/" in c) MockResponse().setBody("<rss><item><title>Bahia vence &amp; sobe</title><link>https://news.google.com/a</link><pubDate>hoje</pubDate></item></rss>") else MockResponse().setResponseCode(500) }
        val a = internet().procurar("últimas notícias do Bahia", null)!!
        assertTrue("Bahia vence & sobe" in a.texto); assertEquals("https://news.google.com/a", a.fontes.single().onde)
        responde = { _, _ -> MockResponse().setResponseCode(500) }
        assertNull(internet().procurar("últimas notícias do Bahia", null))
    }

    private val desenhista get() = Desenhista(url, passo = 5, classico = "$url/prompt", comChave = "$url/image")

    @Test fun desenhaEsperandoAFila() = runBlocking {
        var olhou = 0; val png = byteArrayOf(1, 2, 3)
        responde = { c, corpo -> when {
            "async" in c -> if ("1024" in corpo) MockResponse().setResponseCode(403).setBody("""{"message":"KudosUpfront"}""") else MockResponse().setResponseCode(202).setBody("""{"id":"abc"}""")
            "check" in c -> MockResponse().setBody(if (++olhou < 3) """{"done":false,"is_possible":true,"queue_position":7,"wait_time":120}""" else """{"done":true,"is_possible":true}""")
            else -> MockResponse().setBody("""{"generations":[{"img":"${java.util.Base64.getEncoder().encodeToString(png)}","censored":false}]}""")
        } }
        val filas = ArrayList<String>()
        assertArrayEquals(png, desenhista.criar("a cat") { filas += it })
        assertEquals("Na fila para desenhar, posição 7, cerca de 2 minutos", filas.first()); assertFalse("nada foi cancelado", vistos.any { it.startsWith("DELETE") })
    }

    @Test fun desenhaRapidoESoCaiNaFilaSePrecisar() = runBlocking {
        val grande = "x".repeat(3_000)
        responde = { c, _ -> if ("/prompt/" in c) MockResponse().setHeader("Content-Type", "image/jpeg").setBody(grande) else MockResponse().setResponseCode(500) }
        desenhista.desenhar("a red cat", null) {}.let { assertEquals("Pollinations", it.por); assertEquals(3_000, it.imagem.size) }
        assertFalse("sem o dono deixar, o crédito não é tocado", vistos.any { "/image/" in it })
        responde = { c, _ -> when { "/prompt/" in c -> MockResponse().setResponseCode(429); "async" in c -> MockResponse().setResponseCode(202).setBody("""{"id":"abc"}"""); "check" in c -> MockResponse().setBody("""{"done":true,"is_possible":true}"""); else -> MockResponse().setBody("""{"generations":[{"img":"AAAA","censored":false}]}""") } }
        assertEquals("AI Horde", desenhista.desenhar("a red cat", null) {}.por)
    }

    @Test fun imagemBloqueadaOuImpossivelViraFalhaELiberaAFila() = runBlocking {
        responde = { c, _ -> when { "async" in c -> MockResponse().setResponseCode(202).setBody("""{"id":"abc"}"""); "check" in c -> MockResponse().setBody("""{"done":false,"is_possible":false}"""); else -> MockResponse().setBody("{}") } }
        try { desenhista.criar("x") {}; fail() } catch (f: Falha) { assertEquals(Motivo.SOBRECARGA, f.motivo) }
        assertTrue(vistos.any { it.startsWith("DELETE") })
        responde = { c, _ -> when { "async" in c -> MockResponse().setResponseCode(202).setBody("""{"id":"abc"}"""); "check" in c -> MockResponse().setBody("""{"done":true}"""); else -> MockResponse().setBody("""{"generations":[{"img":"AAAA","censored":true}]}""") } }
        try { desenhista.criar("x") {}; fail() } catch (f: Falha) { assertEquals(Motivo.RECUSOU, f.motivo) }
    }

    @Test fun anexosVaoEVoltamDoBanco() {
        val l = listOf(Anexo(Tipo.IMAGEM, "a \"b\"", "1.jpg"), Anexo(Tipo.FONTE, "x", "https://y"))
        assertEquals(l, Anexo.ler(Anexo.escrever(l))); assertEquals(emptyList<Anexo>(), Anexo.ler("quebrado")); assertEquals("", Anexo.escrever(emptyList()))
    }
}
