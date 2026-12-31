package ai.kouran.pessoal.conversa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoriaTest {
    @Test fun soGuardaQuandoOPedidoEClaro() {
        assertEquals("minha filha se chama Ana", Memoria.pedido("Lembre que minha filha se chama Ana."))
        assertEquals("eu trabalho à noite", Memoria.pedido("Kouran, por favor, não esqueça que eu trabalho à noite"))
        assertEquals("prefiro café sem açúcar", Memoria.pedido("Guarde na memória: prefiro café sem açúcar"))
        for (nao in listOf("Me lembre de comprar pão amanhã", "Você lembra que dia é hoje?", "Lembre de ligar para o João", "Lembra que dia é hoje?", "Escreva um texto que lembre que a vida é bela", "oi")) assertEquals(nao, null, Memoria.pedido(nao))
    }

    @Test fun aSugestaoSaiDoTexto() {
        assertEquals("Que legal!" to "Tem um cachorro chamado Rex", Memoria.separar("Que legal!\n\n[[lembrar: Tem um cachorro chamado Rex]]"))
        assertEquals("Oi" to null, Memoria.separar("Oi")); assertEquals("Oi" to null, Memoria.separar("Oi [[lembrar: fato curto]]"))
        val tudo = "Que legal!\n[[lembrar: Tem um cachorro]]"
        for (i in 1..tudo.length) assertFalse(tudo.take(i), "[" in Memoria.esconder(tudo.take(i)))
        assertEquals("matriz [[1, 2], [3", Memoria.esconder("matriz [[1, 2], [3"))
    }

    @Test fun escolheOQueCombinaECabe() {
        val todas = (1..200L).map { Lembranca(it, "assunto número $it " + "x".repeat(60), it) } + Lembranca(500, "o cachorro se chama Rex", 0)
        val usadas = Memoria.escolher(todas, "qual o nome do meu cachorro?")
        assertEquals(500L, usadas.first().id); assertTrue(usadas.sumOf { it.texto.length } <= 4_000 && usadas.size > 20)
    }

    @Test fun sabeQuandoPerguntamDoPassado() {
        assertTrue(Memoria.falaDoPassado("O que a gente combinou... lembra da viagem para Salvador?")); assertFalse(Memoria.falaDoPassado("Qual a capital da França?"))
        assertEquals(listOf("viagem", "salvador"), Memoria.palavras("Lembra da viagem para Salvador?"))
    }
}
