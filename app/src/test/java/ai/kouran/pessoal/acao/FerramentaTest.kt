package ai.kouran.pessoal.acao

import ai.kouran.pessoal.conversa.Ajudante
import ai.kouran.pessoal.conversa.Ajudantes
import ai.kouran.pessoal.conversa.Memoria
import ai.kouran.pessoal.conversa.Papel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FerramentaTest {
    @Test fun contasCertas() {
        for ((conta, certo) in mapOf("2+2*3" to "8", "(2+2)*3" to "12", "0,1+0,2" to "0,3", "15% de 230" to "34,5", "1.500,50 * 2" to "3001", "2^10" to "1024", "-3^2" to "-9", "10/4" to "2,5", "raiz(144)" to "12", "2^-1" to "0,5", "1/3*3" to "1", "R$ 100 + 10%" to "110", "200 - 5%" to "190", "50% * 80" to "40", "7 x 8" to "56")) assertEquals(conta, certo, Calculadora.contar(conta))
        for (ruim in listOf("1/0", "2+", "abc", "(1+2", "raiz(-1)", "")) try { fail(ruim + " = " + Calculadora.contar(ruim)) } catch (_: IllegalArgumentException) { }
    }

    @Test fun entendeOPedidoDoModeloESomeDaTela() {
        assertEquals("pesquisar" to "clima em Salvador", Ferramentas.pedida("Vou ver.\n[[usar: pesquisar | clima em Salvador]]")); assertEquals("bateria" to "", Ferramentas.pedida("[[usar: bateria]]")); assertNull(Ferramentas.pedida("matriz [[1,2],[3,4]]"))
        val tudo = "[[usar: pesquisar | x]]"
        for (i in 1..tudo.length) assertEquals("", Memoria.esconder(tudo.take(i)))
    }

    @Test fun leArquivosMdComESemCabecalho() {
        val a = Ajudantes.ler("x.md", "---\nname: Receitas\ndescription: \"cozinhar com pouco\"\n---\n\n# Título\nUse o que há em casa.", Papel.HABILIDADE)!!
        assertEquals("Receitas", a.nome); assertEquals("cozinhar com pouco", a.descricao); assertTrue(a.instrucoes.startsWith("# Título"))
        assertEquals("Meu guia", Ajudantes.ler("y.md", "# Meu guia\nFaça assim e assado.", Papel.AGENTE)!!.nome); assertEquals("sozinho", Ajudantes.ler("sozinho.md", "Faça assim e assado.", Papel.AGENTE)!!.nome)
        assertNull(Ajudantes.ler("z.md", "---\nname: x\n---\n", Papel.AGENTE))
        assertEquals(a, Ajudantes.ler("k.md", Ajudantes.escrever(a), Papel.HABILIDADE))
    }

    @Test fun habilidadeEntraSoQuandoCombina() {
        val todas = listOf(Ajudante(1, Papel.HABILIDADE, "Receitas", "cozinhar pratos simples", "x"), Ajudante(2, Papel.HABILIDADE, "Treino", "exercícios em casa", "x", ligada = false), Ajudante(3, Papel.AGENTE, "Receitas", "", "x"))
        assertEquals(listOf(1L), Ajudantes.combinam(todas, "me dê uma receita para cozinhar hoje").map { it.id }); assertTrue(Ajudantes.combinam(todas, "qual a capital da França?").isEmpty())
        assertEquals(listOf(1L), Ajudantes.combinam(todas, "/receitas com ovo").map { it.id }); assertTrue(Ajudantes.combinam(todas, "treino com exercícios").isEmpty())
    }
}
