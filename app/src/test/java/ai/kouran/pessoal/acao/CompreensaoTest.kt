package ai.kouran.pessoal.acao

import ai.kouran.pessoal.anexo.Desenhista
import ai.kouran.pessoal.anexo.Internet
import ai.kouran.pessoal.anexo.Leitura
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CompreensaoTest {
    @Before fun nomes() { Ferramentas.nomes = setOf("pesquisar", "criar_imagem", "dispensar_agente") }

    @Test fun ferramentaEmQualquerFormato() {
        assertEquals("pesquisar" to "prompt para vídeo", Ferramentas.pedida("[[pesquisar | prompt para vídeo]]"))
        assertEquals("pesquisar" to "prompt", Ferramentas.pedida("Certo.\n[pesquisar: prompt]"))
        assertEquals("pesquisar" to "prompt", Ferramentas.pedida("usar: pesquisar | prompt"))
        assertEquals("pesquisar" to "prompt", Ferramentas.pedida("{\"name\": \"pesquisar\", \"arguments\": {\"busca\": \"prompt\"}}"))
        assertNull(Ferramentas.pedida("Veja [este link](https://a.b) e a lista [nota: importante]"))
        assertEquals("Certo.", Ferramentas.semPedido("Certo.\n[[pesquisar | prompt]]")); assertEquals("val x = [valor | y]", Ferramentas.semPedido("val x = [valor | y]"))
    }

    @Test fun imagemDeQualquerJeito() {
        assertEquals("um gato de armadura", Desenhista.pedido("mano, quero que vc gere uma foto de um gato de armadura"))
        assertEquals("um dragão comendo pizza na lua", Desenhista.pedido("me dá uma imagem de um dragão comendo pizza na lua"))
        for (nao in listOf("quero saber sobre a arte do Renascimento", "faça um resumo da arte barroca", "crie um código que gere imagem de fractal", "me explica essa foto de satélite", "quero comprar um quadro")) assertNull(nao, Desenhista.pedido(nao))
        val antes = listOf("crie uma imagem de um gato laranja de terno")
        for (sim in listOf("Gere esse gato", "Gere o gato que eu pedi", "Cade", "tenta dnv", "faz com um chapéu")) assertTrue(sim, Desenhista.continua(sim, antes))
        for (nao in listOf("faça um resumo do dia", "quero pizza", "que horas são?", "crie um lembrete")) assertFalse(nao, Desenhista.continua(nao, antes))
        assertFalse(Desenhista.continua("Gere esse gato", listOf("oi", "tudo bem?")))
        assertTrue(Desenhista.desistiu("Desculpe, não consigo gerar imagens diretamente.")); assertFalse(Desenhista.desistiu("Aqui está o seu código."))
        assertTrue(Desenhista.explicito("mulher pelada")); assertFalse(Desenhista.explicito("gato nucleado de terno"))
    }

    @Test fun sabeQuandoEhRelatorio() {
        assertTrue(Internet.querRelatorio("pesquise sobre como fazer um prompt pra vídeo")); assertTrue(Internet.querRelatorio("quero um relatório sobre energia solar"))
        assertFalse(Internet.querRelatorio("pesquise a previsão do tempo")); assertFalse(Internet.querRelatorio("oi, tudo bem?")); assertFalse(Internet.querRelatorio("chame o pesquisador")); assertTrue(Internet.querRelatorio("chame o pesquisador e pesquise sobre energia solar"))
    }

    @Test fun leOQueInteressa() {
        val pagina = "Aceite os cookies para continuar navegando no site\n\n" + "Receita de bolo de chocolate com cobertura e morango fresco\n\n".repeat(3) + "Um bom prompt para vídeo descreve câmera, luz, movimento e duração em 5 partes.\n\nAssine a newsletter do portal agora mesmo"
        val l = Leitura.melhor(pagina, Leitura.palavras("prompt para vídeo"), 90)
        assertTrue(l, "câmera" in l); assertFalse("cookies" in l); assertFalse("newsletter" in l)
    }
}
