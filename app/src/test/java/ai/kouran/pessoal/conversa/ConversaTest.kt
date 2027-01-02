package ai.kouran.pessoal.conversa

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

/** Servidores de mentira que falham de todas as formas já vistas nos serviços reais. Nenhuma pode virar resposta. */
class ConversaTest {
    private val servidor = MockWebServer()
    private val respostas = HashMap<String, () -> MockResponse>()
    private val pedidos = ArrayList<String>()
    private var catalogo = """{"data":[]}"""
    private lateinit var url: String
    private val cliente = Cliente(primeiraPalavra = 700)
    private val oi = listOf(Fala("user", "oi"))

    @Before fun ligar() {
        servidor.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.path!!.endsWith("/models")) return MockResponse().setBody(catalogo)
                if (request.path!!.endsWith("/audio/transcriptions")) return (respostas["ouvir"] ?: { MockResponse().setResponseCode(404) })()
                val modelo = JSONObject(request.body.readUtf8()).getString("model")
                synchronized(pedidos) { pedidos += modelo }
                return (respostas[modelo] ?: { MockResponse().setResponseCode(404) })()
            }
        }
        servidor.start(); url = servidor.url("/v1").toString()
    }

    @After fun desligar() = servidor.shutdown()

    private fun trecho(texto: String, fim: String? = null) = "data: " + JSONObject().put("choices", org.json.JSONArray().put(JSONObject().put("delta", JSONObject().put("content", texto)).put("finish_reason", fim ?: JSONObject.NULL))) + "\n\n"
    private fun fala(vararg partes: String) = MockResponse().setHeader("Content-Type", "text/event-stream").setBody(partes.joinToString("") { trecho(it) } + "data: [DONE]\n\n")
    private fun motivo(modelo: String) = runBlocking { try { cliente.conversar(url, "k", modelo, oi); null } catch (f: Falha) { f.motivo } }

    @Test fun recebeAosPoucosEJuntaTudo() = runBlocking {
        respostas["bom"] = { fala("Olá", ", tudo", " bem?") }
        val partes = ArrayList<String>()
        assertEquals("Olá, tudo bem?", cliente.conversar(url, "k", "bom", oi) { partes += it })
        assertEquals(listOf("Olá", "Olá, tudo", "Olá, tudo bem?"), partes)
    }

    @Test fun avisoDeSaldoDoPollinationsNaoViraResposta() {
        respostas["pago"] = { fala("This request needs about $0.9251 available. That is more than your balance.").setHeader("X-Pollinations-Notice", "INSUFFICIENT_BALANCE") }
        assertEquals(Motivo.SEM_SALDO, motivo("pago"))
    }

    @Test fun cadaRecusaTemOMotivoCerto() {
        fun erro(codigo: Int, texto: String = "{}") = { MockResponse().setResponseCode(codigo).setBody(texto) }
        respostas["chave"] = erro(401); respostas["chave400"] = erro(400, """{"error":{"message":"API key not valid. Please pass a valid API key."}}""")
        respostas["saldo"] = erro(402); respostas["limite"] = erro(429, """{"error":{"message":"rate_limit_exceeded"}}""")
        respostas["zero"] = erro(429, """[{"error":{"code":429,"message":"Quota exceeded, limit: 0, model: x","status":"RESOURCE_EXHAUSTED"}}]""")
        respostas["fora"] = erro(503); respostas["velho"] = erro(400, """{"error":{"message":"The model has been decommissioned"}}"""); respostas["html"] = { MockResponse().setHeader("Content-Type", "text/html").setBody("<html>entre</html>") }
        respostas["vazio"] = { fala("  ") }; respostas["meio"] = { MockResponse().setHeader("Content-Type", "text/event-stream").setBody("data: {\"error\":{\"message\":\"Provider overloaded\",\"code\":502}}\n\n") }
        respostas["mudo"] = { MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE) }
        val esperado = mapOf("chave" to Motivo.CHAVE, "chave400" to Motivo.CHAVE, "saldo" to Motivo.SEM_SALDO, "limite" to Motivo.LIMITE, "zero" to Motivo.SEM_SALDO, "fora" to Motivo.SOBRECARGA, "velho" to Motivo.DESLIGADO,
            "html" to Motivo.RECUSOU, "vazio" to Motivo.VAZIO, "meio" to Motivo.SOBRECARGA, "mudo" to Motivo.DEMOROU)
        assertEquals(esperado, esperado.mapValues { motivo(it.key) })
    }

    @Test fun quedaNoMeioGuardaOQueChegou() = runBlocking {
        respostas["cai"] = { MockResponse().setHeader("Content-Type", "text/event-stream").setBody(trecho("Metade da")) }
        try { cliente.conversar(url, "k", "cai", oi); fail() } catch (caiu: Cliente.Interrompida) { assertEquals("Metade da", caiu.parte) }
    }

    @Test fun quedaRapidaTentaDeNovo() = runBlocking {
        var vezes = 0
        respostas["volta"] = { if (++vezes == 1) MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST) else fala("voltei") }
        assertEquals("voltei", cliente.conversar(url, "k", "volta", oi)); assertEquals(2, vezes)
    }

    @Test fun pararCancelaNaHora() = runBlocking {
        respostas["lento"] = { fala("a", "b", "c").throttleBody(20, 300, TimeUnit.MILLISECONDS) }
        val inicio = System.nanoTime()
        val trabalho = launch(kotlinx.coroutines.Dispatchers.IO) { try { cliente.conversar(url, "k", "lento", oi); fail() } catch (parou: CancellationException) { throw parou } }
        delay(350); trabalho.cancelAndJoin()
        assertTrue(trabalho.isCancelled && System.nanoTime() - inicio < 1_500_000_000)
    }

    private class Memoria(var texto: String? = null) : Guarda { override fun ler() = texto; override fun guardar(texto: String) { this.texto = texto } }
    private fun servico(gratis: (Oferta) -> Boolean = { it.gratis != false }) = Servico("s", "Serviço", url, Regex(".*"), "", gratis)

    @Test fun soTestaGratisESepararQuemConversa() = runBlocking {
        catalogo = """{"data":[{"id":"rapido"},{"id":"caro","pricing":{"prompt":"0.00002"}},{"id":"livre","pricing":{"prompt":"0","completion":"0"}},{"id":"whisper-large"},{"id":"morto"},{"id":"agente","agent":true}]}"""
        respostas["rapido"] = { fala("ok") }; respostas["livre"] = { fala("ok") }
        val guarda = Memoria()
        val conta = Modelos(guarda, cliente).ligar(servico(), "segredo")
        assertEquals(mapOf("rapido" to Situacao.FUNCIONA, "livre" to Situacao.FUNCIONA, "morto" to Situacao.DESLIGADO, "caro" to Situacao.PAGO, "agente" to Situacao.PAGO, "whisper-large" to Situacao.OUTRO), conta.modelos.associate { it.id to it.situacao })
        assertFalse("o pago nem é chamado", "caro" in pedidos)
        val outra = Modelos(guarda, cliente).also { assertTrue(it.abrir()) }
        assertEquals(setOf("rapido", "livre"), outra.fila(Pedido.CONVERSA).map { it.second.id }.toSet())
    }

    @Test fun creditoDoPollinationsSoEntraSozinhoSeODonoDeixar() = runBlocking {
        catalogo = """{"data":[{"id":"openai/gpt-9","pricing":{"prompt":"0.001"}},{"id":"gemma-4b","pricing":{"prompt":"0"}},{"id":"gpt-caro","paid_only":true,"pricing":{"prompt":"0.1"}}]}"""
        respostas["openai/gpt-9"] = { fala("ok") }; respostas["gemma-4b"] = { fala("ok") }
        val m = Modelos(Memoria(), cliente); val conta = m.ligar(Servico("pollinations", "Pollinations", url, Regex(".*"), "", { it.gratis == true }), "sk_x")
        assertEquals(mapOf("openai/gpt-9" to Situacao.FUNCIONA, "gemma-4b" to Situacao.FUNCIONA, "gpt-caro" to Situacao.PAGO), conta.modelos.associate { it.id to it.situacao })
        assertFalse("o que só aceita dinheiro nem é chamado", "gpt-caro" in pedidos)
        assertEquals(listOf("gemma-4b"), m.fila(Pedido.CONVERSA).map { it.second.id })
        m.usarCredito(conta, true); assertEquals("openai/gpt-9", m.fila(Pedido.CONVERSA).first().second.id)
    }

    @Test fun pagoEscolhidoNaMaoRespondeMasNuncaEntraSozinho() = runBlocking {
        catalogo = """{"data":[{"id":"rapido"},{"id":"caro","pricing":{"prompt":"0.00002"}}]}"""; respostas["rapido"] = { fala("ok") }; respostas["caro"] = { fala("oi do pago") }
        val m = Modelos(Memoria(), cliente); val conta = m.ligar(servico(), "segredo")
        m.fixar(conta, conta.modelos.first { it.id == "caro" }); assertEquals("oi do pago", m.responder(oi, Pedido.CONVERSA, trocou = {}) {}.texto)
        m.fixar(null, null); assertEquals("o automático não gasta dinheiro do dono", listOf("rapido"), m.fila(Pedido.CONVERSA).map { it.second.id })
        m.varrer(passo = 0); assertEquals("prova nenhuma gasta dinheiro do dono", 1, pedidos.count { it == "caro" })
        m.usarCredito(conta, true); assertTrue("caro" in m.fila(Pedido.CONVERSA).map { it.second.id })
    }

    @Test fun testeEntendeQuemSoPensouEQuemNaoAceitaOLimite() = runBlocking {
        respostas["pensador"] = { MockResponse().setHeader("Content-Type", "text/event-stream").setBody("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"hmm\"},\"finish_reason\":\"length\"}]}\n\ndata: [DONE]\n\n") }
        assertEquals(Cliente.PENSOU, cliente.conversar(url, "k", "pensador", oi, 128))
        assertEquals("fora do teste, pensar não é responder", Motivo.VAZIO, motivo("pensador"))
        var vez = 0; respostas["exigente"] = { if (++vez < 3) MockResponse().setResponseCode(400).setBody("{}") else fala("ok") }
        assertEquals("ok", cliente.conversar(url, "k", "exigente", oi, 128)); assertEquals(3, vez)
    }

    @Test fun modeloMinusculoSoRespondeQuandoNaoSobraNinguem() {
        fun conta(vararg ids: String) = """{"versao":1,"contas":[{"servico":"s","nome":"s","endereco":"$url","chave":"k","modelos":[${ids.joinToString { """{"id":"$it","situacao":"FUNCIONA","ms":200}""" }}]}],"fixado":""}"""
        fun fila(vararg ids: String) = Modelos(Memoria(conta(*ids)), cliente).also { it.abrir() }.fila(Pedido.CONVERSA).map { it.second.id }
        assertEquals(listOf("llama3.1-8b"), fila("bryllm-qwen35-08b", "llama3.1-8b")); assertEquals(listOf("bryllm-qwen35-08b"), fila("bryllm-qwen35-08b"))
    }

    @Test fun trocaSozinhoAteAlguemResponder() = runBlocking {
        catalogo = """{"data":[{"id":"a-70b"},{"id":"b-8b"},{"id":"c-4b"}]}"""
        listOf("a-70b", "b-8b", "c-4b").forEach { respostas[it] = { fala("ok") } }
        val modelos = Modelos(Memoria(), cliente).also { it.ligar(servico(), "k") }
        val ordem = modelos.fila(Pedido.RACIOCINIO).map { it.second.id }
        respostas[ordem[0]] = { fala("aviso de saldo").setHeader("X-Pollinations-Notice", "INSUFFICIENT_BALANCE") }
        respostas[ordem[1]] = { MockResponse().setResponseCode(503) }
        respostas[ordem[2]] = { fala("Resposta de verdade") }
        val trocas = ArrayList<String>()
        val r = modelos.responder(oi, Pedido.RACIOCINIO, { trocas += it }) {}
        assertEquals("Resposta de verdade", r.texto); assertEquals(2, trocas.size)
        assertEquals("quem falhou sai da vez", listOf(ordem[2]), modelos.fila(Pedido.RACIOCINIO).map { it.second.id })
    }

    @Test fun modeloFixadoNaoTrocaESemNinguemAvisa() = runBlocking {
        catalogo = """{"data":[{"id":"um"},{"id":"dois"}]}"""
        respostas["um"] = { fala("ok") }; respostas["dois"] = { fala("ok") }
        val modelos = Modelos(Memoria(), cliente); val conta = modelos.ligar(servico(), "k")
        modelos.fixar(conta, conta.modelos.first { it.id == "um" }); modelos.paciente = false; respostas["um"] = { MockResponse().setResponseCode(429).setBody("Please try again in 4m30s") }
        try { modelos.responder(oi, Pedido.CONVERSA, { fail() }) {}; fail() } catch (f: Falha) { assertEquals(Motivo.LIMITE, f.motivo); assertTrue(f.explicacao, "5 minutos" in f.explicacao) }
        // No teste e no dia a dia, quem responde funciona: o aviso antigo some sozinho, e o limite de segundos é esperado.
        modelos.paciente = true; var v = 0; respostas["um"] = { if (++v == 1) MockResponse().setResponseCode(429).setBody("{\"error\":{\"details\":[{\"retryDelay\":\"0.4s\"}]}}") else fala("voltei") }
        val esperas = ArrayList<Int>(); assertEquals("voltei", modelos.responder(oi, Pedido.CONVERSA, { fail() }, esperando = { esperas += it }) {}.texto); assertTrue(esperas.isNotEmpty())
        modelos.remover(conta)
        try { modelos.responder(oi, Pedido.CONVERSA, {}) {}; fail() } catch (f: Falha) { assertEquals(Motivo.NENHUM, f.motivo) }
    }

    @Test fun reconheceAChaveDeCadaServico() {
        val chaves = mapOf("AIza" + "x".repeat(35) to "gemini", "gsk_" + "a".repeat(40) to "groq", "sk-or-v1-" + "b".repeat(40) to "openrouter", "csk-" + "c".repeat(30) to "cerebras", "nvapi-" + "d".repeat(30) to "nvidia", "sk_" + "e".repeat(30) to "pollinations")
        assertEquals(chaves.values.toList(), chaves.keys.map { Servico.pela(it)?.id })
        assertEquals(null, Servico.pela("qualquer coisa"))
    }

    @Test fun vozViraTextoETrocaDeServico() = runBlocking {
        val conta = { id: String -> """{"servico":"$id","nome":"$id","endereco":"$url","chave":"k","modelos":[{"id":"models/gemini-9-flash","situacao":"FUNCIONA"}]}""" }
        val m = Modelos(Memoria("""{"versao":1,"contas":[${conta("gemini")},${conta("groq")}],"fixado":""}"""), cliente).also { assertTrue(it.abrir()) }
        assertEquals(listOf("groq", "gemini"), m.ouvintes().map { it.servico })
        respostas["ouvir"] = { MockResponse().setBody("""{"text":" Que horas são? "}""") }
        assertEquals("Que horas são?", m.transcrever(ByteArray(50)) { fail() })
        respostas["ouvir"] = { MockResponse().setBody("""{"text":"Legendas pela comunidade Amara.org"}""") }
        assertEquals("", m.transcrever(ByteArray(50)) { fail() })
        respostas["ouvir"] = { MockResponse().setResponseCode(429) }; respostas["models/gemini-9-flash"] = { fala("Bom ", "dia") }
        val trocas = ArrayList<String>()
        assertEquals("Bom dia", m.transcrever(ByteArray(50)) { trocas += it }); assertEquals(listOf("gemini"), trocas)
        assertEquals("quem falhou descansa", listOf("gemini"), m.ouvintes().map { it.servico })
        assertEquals("Obrigado.", Escolha.semInvencao("Obrigado."))
    }

    @Test fun contextoComecaPorPerguntaECabe() {
        val longa = (1..60).map { Mensagem(it.toLong(), if (it % 2 == 1) "user" else "assistant", "m$it " + "x".repeat(3_000), 0) } + Mensagem(61, "user", "agora", 0)
        val falas = Cerebro.contexto(longa, Sobre("Otávio", jeito = "bem direto", lembrancas = listOf(Lembranca(1, "gosta de café", 0))))
        assertEquals("system", falas[0].papel); assertTrue(listOf("Otávio", "bem direto", "gosta de café").all { it in falas[0].texto })
        assertEquals("user", falas[1].papel); assertEquals("agora", falas.last().texto)
        assertTrue(falas.sumOf { it.texto.length } < 53_000)
        assertEquals(2, Cerebro.contexto(listOf(Mensagem(1, "user", "y".repeat(200_000), 0)), Sobre()).size)
    }

    /** Cada modelo é bom em uma coisa: a varredura descobre, e a mensagem seguinte já vai para o certo. */
    @Test fun varreduraDescobreQuemEhMelhorEmCadaTrabalho() = runBlocking {
        catalogo = """{"data":[{"id":"gpt-falador"},{"id":"gpt-maos"},{"id":"gpt-contas"}]}"""
        fun modelo(acerta: Funcao) = { -> MockResponse() } to acerta
        val bons = listOf(modelo(Funcao.MENSAGENS), modelo(Funcao.TAREFAS), modelo(Funcao.CONTAS)).map { it.second }; val ids = listOf("gpt-falador", "gpt-maos", "gpt-contas")
        servidor.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.path!!.endsWith("/models")) return MockResponse().setBody(catalogo)
                val p = JSONObject(request.body.readUtf8()); val id = p.getString("model"); synchronized(pedidos) { pedidos += id }; val m = p.getJSONArray("messages"); val s = m.getJSONObject(0).getString("content"); val q = m.getJSONObject(m.length() - 1).getString("content")
                val qual = Funcao.entries.firstOrNull { Exame.questao(it, 1).sistema.take(20) == s.take(20) } ?: return fala("ok")
                if (qual != bons[ids.indexOf(id)]) return fala("the thing with you and that")
                return fala(when (qual) { Funcao.MENSAGENS -> "poxa, descansa hoje que você merece, viu"; Funcao.TAREFAS -> "[[usar: lembrete | ${q.substringAfter("lembra ").replace(" às ", " ").replace(" de ", ":00 | ")}]]"
                    else -> { val n = Regex("\\d+").findAll(q).map { it.value.toInt() }.toList(); val total = if ("caixas" in q) n[0] * n[1] else n[0]; "Resposta: ${(total - n[n.size - 2]) / n.last()}" } })
            }
        }
        var hora = 100L * 86_400_000; val fichario = Memoria(); val guarda = Memoria()
        val m = Modelos(guarda, cliente, relogio = { hora }, fichario = fichario); m.ligar(servico(), "k"); assertEquals(0 to 3, m.progresso())
        m.varrer(passo = 0); assertEquals(3 to 3, m.progresso())
        val quem = m.melhores().mapValues { it.value.second.id }; assertEquals("gpt-falador", quem[Funcao.MENSAGENS]); assertEquals("gpt-maos", quem[Funcao.TAREFAS]); assertEquals("gpt-contas", quem[Funcao.CONTAS])
        // Guardado, e sem repetir prova em dia.
        val outro = Modelos(guarda, cliente, relogio = { hora }, fichario = fichario).also { it.abrir() }; assertEquals("gpt-maos", outro.fila(Pedido.TAREFA).first().second.id)
        pedidos.clear(); outro.varrer(passo = 0); assertEquals(0, pedidos.size); hora += 8L * 86_400_000
        // O que saiu do serviço sai da lista, e a prova da semana se repete.
        catalogo = """{"data":[{"id":"gpt-falador"},{"id":"gpt-maos"}]}"""; m.varrer(passo = 0); assertEquals(setOf("gpt-falador", "gpt-maos"), m.contas.value.single().modelos.map { it.id }.toSet()); assertEquals("sete provas cada um, e uma difícil para quem gabaritou tarefas", 15, pedidos.size)
    }

    @Test fun sabeQuandoOLimiteVolta() {
        assertEquals(7_500L, Cliente.espera(null, "Rate limit. Please try again in 7.5s. Visit")); assertEquals(62_000L, Cliente.espera(null, "try again in 1m2s")); assertEquals(12_000L, Cliente.espera("12", "")); assertEquals(340L, Cliente.espera(null, "try again in 340ms"))
        assertEquals(31_000L, Cliente.espera("5", "{\"retryDelay\": \"31s\"}")); assertEquals(3 * 3_600_000L, Cliente.espera(null, "quotaId: GenerateRequestsPerDayPerProject retryDelay: 20s")); assertEquals(0L, Cliente.espera(null, "erro"))
    }

    @Test fun ritmoPedeMaisOuMenosRaciocinio() {
        fun g(m: String, r: Ritmo) = Gemini.pedido(m, oi, 0, r).optJSONObject("generationConfig")?.optJSONObject("thinkingConfig")?.toString()
        assertEquals("{\"thinkingLevel\":\"low\"}", g("gemini-3.5-flash", Ritmo.RAPIDO)); assertEquals("{\"thinkingBudget\":0}", g("gemini-2.5-flash", Ritmo.RAPIDO)); assertEquals(null, g("gemini-3.5-flash", Ritmo.MEDIO))
        assertTrue(Esforco.aceita("https://x/v1", "openai/gpt-oss-120b")); assertFalse(Esforco.aceita("https://x/v1", "llama-3.3-70b"))
        assertTrue("só pensou, mas está vivo", Gemini.pensou(JSONObject("{\"candidates\":[{\"finishReason\":\"MAX_TOKENS\"}]}")))
    }
}
