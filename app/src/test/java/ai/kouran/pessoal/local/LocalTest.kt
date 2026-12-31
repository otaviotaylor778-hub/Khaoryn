package ai.kouran.pessoal.local

import ai.kouran.pessoal.conversa.Cliente
import ai.kouran.pessoal.conversa.Fala
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Guarda
import ai.kouran.pessoal.conversa.Local
import ai.kouran.pessoal.conversa.Modelos
import ai.kouran.pessoal.conversa.Motivo
import ai.kouran.pessoal.conversa.Pedido
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class LocalTest {
    private class Memoria(var texto: String? = null) : Guarda { override fun ler() = texto; override fun guardar(texto: String) { this.texto = texto } }
    private class DeMentira(val quais: List<String>) : Local {
        override fun prontos() = quais
        override fun nome(id: String) = "Modelo $id"
        override suspend fun conversar(id: String, falas: List<Fala>, aoReceber: suspend (String) -> Unit): String { aoReceber("oi"); return "resposta de $id" }
    }
    // Porta fechada: é o que acontece sem internet.
    private val comChave = """{"versao":1,"contas":[{"servico":"groq","nome":"Groq","endereco":"http://127.0.0.1:1/v1","chave":"k","modelos":[{"id":"m","situacao":"FUNCIONA"}]}],"fixado":""}"""
    private val oi = listOf(Fala("system", "s"), Fala("user", "oi"))

    @Test fun semInternetOCelularAssume() = runBlocking {
        val m = Modelos(Memoria(comChave), Cliente(), DeMentira(listOf("a"))).also { it.abrir() }
        val trocas = ArrayList<String>()
        val r = m.responder(oi, Pedido.CONVERSA, { trocas += it }) {}
        assertEquals("resposta de a", r.texto); assertEquals("Modelo a, no celular", r.modelo); assertEquals(listOf("Modelo a"), trocas)
        try { m.responder(oi, Pedido.CONVERSA, {}, comImagem = true) {}; fail() } catch (f: Falha) { assertTrue(f.motivo in setOf(Motivo.SEM_VISAO, Motivo.SEM_INTERNET)) }
    }

    @Test fun semNadaNoCelularContinuaDizendoQueFaltaInternet() = runBlocking {
        val m = Modelos(Memoria(comChave), Cliente(), DeMentira(emptyList())).also { it.abrir() }
        try { m.responder(oi, Pedido.CONVERSA, {}) {}; fail() } catch (f: Falha) { assertEquals(Motivo.SEM_INTERNET, f.motivo) }
        assertFalse(Modelos(Memoria(), Cliente(), DeMentira(emptyList())).temQuemResponda()); assertTrue(Modelos(Memoria(), Cliente(), DeMentira(listOf("a"))).temQuemResponda())
    }

    @Test fun escolhaDoDonoVale() = runBlocking {
        val m = Modelos(Memoria(comChave), Cliente(), DeMentira(listOf("a", "b"))).also { it.abrir() }
        m.fixarLocal("b"); assertEquals("resposta de b", m.responder(oi, Pedido.CONVERSA, { fail() }) {}.texto)
        m.soltarLocal("b"); assertEquals("", m.fixado.value)
    }

    @Test fun conversaLongaCabeNoModeloPequeno() {
        val falas = listOf(Fala("system", "x".repeat(9_000))) + (1..30).map { Fala(if (it % 2 == 1) "user" else "assistant", "$it " + "y".repeat(900)) } + Fala("user", "agora")
        val curtas = MotorLocal.encurtar(falas)
        assertEquals("system", curtas[0].papel); assertEquals("user", curtas[1].papel); assertEquals("agora", curtas.last().texto); assertTrue(curtas.sumOf { it.texto.length } < 11_100)
        assertEquals(2, MotorLocal.encurtar(listOf(Fala("system", "a"), Fala("user", "z".repeat(50_000)))).size)
    }

    @Test fun instrucoesMenoresParaOModeloPequeno() {
        val s = ai.kouran.pessoal.conversa.Cerebro.identidade(ai.kouran.pessoal.conversa.Sobre("Ana", memoria = true, ferramentas = ai.kouran.pessoal.acao.Ferramentas.explicar(listOf(ai.kouran.pessoal.acao.Ferramentas.calcular))))
        val falas = listOf(Fala("system", s), Fala("user", "oi"))
        assertTrue("[[usar:" in s && "[[lembrar:" in s); assertFalse("[[" in MotorLocal.enxugar(falas, true)[0].texto); assertTrue("[[usar:" in MotorLocal.enxugar(falas, false)[0].texto && "[[lembrar:" !in MotorLocal.enxugar(falas, false)[0].texto)
    }

    @Test fun oPensamentoNaoAparece() {
        assertEquals("", MotorLocal.semPensamento("<thi")); assertEquals("", MotorLocal.semPensamento("<think>\nhum")); assertEquals("Oi!", MotorLocal.semPensamento("<think>\n\n</think>\n\nOi!")); assertEquals("a < b", MotorLocal.semPensamento("a < b"))
    }

    @Test fun arquivoDiferenteERecusado() {
        val a = File.createTempFile("modelo", ".x").apply { writeText("abc") }
        val p = Pacote("x", "x", "", "", 3, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
        assertTrue(ModelosDoCelular.confere(a, p)); assertFalse(ModelosDoCelular.confere(a, p.copy(tamanho = 4))); assertFalse(ModelosDoCelular.confere(a, p.copy(sha256 = "00"))); a.delete()
    }
}
