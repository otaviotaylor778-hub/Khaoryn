package ai.kouran.pessoal.conversa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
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
        assertEquals(500L, usadas.first().id); assertTrue(usadas.sumOf { it.texto.length } <= 6_000 && usadas.size > 20)
    }

    @Test fun sabeQuandoPerguntamDoPassado() {
        assertTrue(Memoria.falaDoPassado("O que a gente combinou... lembra da viagem para Salvador?")); assertFalse(Memoria.falaDoPassado("Qual a capital da França?"))
        assertEquals(listOf("viagem", "salvador"), Memoria.palavras("Lembra da viagem para Salvador?"))
    }

    @Test fun guardaSozinhaSoOQueODonoDisse() {
        assertTrue(Memoria.podeGuardar("Trabalha como eletricista", listOf("eu trabalho de eletricista desde 2018"))); assertFalse("veio de outro lugar", Memoria.podeGuardar("Gosta de criptomoeda", listOf("resuma esta página")))
        for (s in listOf("A senha do wifi é gato123", "O CPF dele é 123.456.789-00", "Cartão termina em 1234")) assertFalse(s, Memoria.podeGuardar(s, listOf(s)))
        val todas = listOf(Lembranca(1, "Mora em Feira de Santana", 0), Lembranca(2, "Gosta de café sem açúcar", 0))
        assertEquals(1L, Memoria.parecida("mora em Feira", todas)?.id); assertEquals(2L, Memoria.parecida("gosta de café", todas)?.id); assertNull(Memoria.parecida("torce para o Bahia", todas))
    }

    @Test fun chamaODispensaOAgentePelaConversa() {
        val t = Ajudantes.DE_FABRICA
        for (f in listOf("chame o planejador pra conversa", "Chama o agente Planejador!", "quero falar com o planejador", "traga o planejador")) assertEquals(f, "Planejador", Ajudantes.chamado(t, f)?.nome)
        for (f in listOf("o que faz um planejador?", "chame um táxi", "ligue para o professor", "chama o professor no whatsapp")) assertNull(f, Ajudantes.chamado(t, f))
        val p = t.first { it.nome == "Planejador" }; assertTrue(Ajudantes.dispensado(p, "pode sair, planejador")); assertFalse(Ajudantes.dispensado(p, "quero sair de casa às oito"))
    }

    @Test fun conversaQueOKouranComecouELongaContinuam() {
        val falas = Cerebro.contexto(listOf(Mensagem(1, "assistant", "Oi!", 0), Mensagem(2, "user", "vamos", 0)), Sobre(resumo = "Ele quer abrir uma loja"))
        assertEquals(listOf("system", "user", "assistant", "user"), falas.map { it.papel }); assertTrue("abrir uma loja" in falas[0].texto)
    }

    @Test fun variosAgentesNaMesmaConversa() {
        val t = Ajudantes.DE_FABRICA
        fun n(l: List<Ajudante>) = l.map { it.nome }
        val plan = t.first { it.nome == "Planejador" }; val prof = t.first { it.nome == "Professor" }; val dois = listOf(plan, prof)
        assertEquals(listOf("Planejador", "Professor"), n(Ajudantes.chamados(t, "chame o planejador e o professor pra conversa"))); assertEquals(5, Ajudantes.chamados(t, "chama todos os agentes").size); assertEquals(emptyList<String>(), n(Ajudantes.chamados(t, "chame um táxi")))
        assertEquals(listOf(0L), Ajudantes.vez(emptyList(), emptyList(), -5, "oi")); assertEquals("quem chegou fala", listOf(plan.id, prof.id), Ajudantes.vez(dois, dois, 0, "x"))
        assertEquals(listOf(prof.id), Ajudantes.vez(dois, emptyList(), plan.id, "professor, explica isso")); assertEquals("segue quem estava falando", listOf(plan.id), Ajudantes.vez(dois, emptyList(), plan.id, "e depois?"))
        assertEquals(listOf(plan.id, prof.id, 0L), Ajudantes.vez(dois, emptyList(), 0, "o que vocês acham?")); assertEquals(listOf(0L), Ajudantes.vez(dois, emptyList(), plan.id, "Khaoryn, resume"))
        assertEquals(listOf("Professor"), n(Ajudantes.saindo(dois, "pode sair, professor"))); assertEquals(2, Ajudantes.saindo(dois, "todo mundo pode sair").size); assertEquals(0, Ajudantes.saindo(dois, "quero sair de casa às oito").size)
    }
}
