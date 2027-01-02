package ai.kouran.pessoal.acao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RegrasTest {
    @Test fun criaBotaoPelaFrase() {
        val r = Regras.pedida("crie um botão pra eu fazer você voltar pro formato de game turbo")!!
        assertEquals(Gatilho.BOTAO, r.gatilho); assertEquals("Game Turbo", r.nome); assertEquals(Corpinho.TRACINHO, Desejos.virar(r.fazer)?.forma)
        val b = Regras.pedida("bota um botão aí chamado Notícias que pesquisa as notícias de hoje")!!; assertEquals("Notícias", b.nome); assertEquals("pesquisa as notícias de hoje", b.fazer)
        for (n in listOf("o que é um botão?", "crie um botão em HTML", "como faço um botão no site?", "quero uma calça com botão")) assertNull(n, Regras.pedida(n))
    }
    @Test fun criaFuncaoPelaFrase() {
        val r = Regras.pedida("crie a função de sempre que eu pedir pra você ficar em formato do game turbo quando eu arrastar você totalmente pro lado ou pra um canto da tela você vai voltar ao formato do game turbo")!!
        assertEquals(Gatilho.BEIRADA, r.gatilho); assertEquals(Corpinho.TRACINHO, Desejos.virar(r.fazer)?.forma)
        val z = Regras.pedida("sempre que eu te tocar duas vezes, leia minhas notificações")!!; assertEquals(Gatilho.TOQUE_DUPLO, z.gatilho); assertEquals("leia minhas notificações", z.fazer)
        assertEquals(Gatilho.CARREGADOR, Regras.pedida("toda vez que eu colocar o celular na tomada, me diga a porcentagem")!!.gatilho)
        assertNull(Regras.pedida("quando eu era criança, você sabe como eram os celulares"))
    }
    @Test fun entendeOsGatilhos() {
        assertEquals(Gatilho.MENSAGEM to "ana paula", Regras.gatilho("chegar mensagem da Ana Paula")); assertEquals(Gatilho.APP to "youtube", Regras.gatilho("eu abrir o YouTube"))
        assertEquals(Gatilho.FRASE to "modo foco", Regras.gatilho("eu disser “modo foco”")); assertEquals(Gatilho.SEM_CARREGADOR, Regras.gatilho("eu tirar da tomada")!!.first); assertNull(Regras.gatilho("chover"))
        assertEquals(Gatilho.FECHAR, Regras.gatilho("eu fechar a janela")!!.first); assertEquals(Gatilho.ABRIR, Regras.gatilho("eu abrir você")!!.first)
    }
    @Test fun guardaMudaEAcha() {
        val a = Regra("Game Turbo", Gatilho.BOTAO, "", "vire tracinho"); val f = Regra("Foco", Gatilho.FRASE, "modo foco", "silencie o celular")
        val l = Regras.com(Regras.com(emptyList(), a), f); assertEquals(l, Regras.ler(Regras.escrever(l))); assertEquals(2, Regras.com(l, a.copy(fazer = "vire icone")).size)
        assertNotNull(Regras.achar(l, "botão game turbo")); assertEquals(listOf(f), Regras.ditas(l, "Modo foco!")); assertEquals(emptyList<Regra>(), Regras.ditas(l, "qual o foco da câmera"))
        assertNull(Desejos.virar("crie um botão pra você voltar pro formato do game turbo")); assertNull(Desejos.virar("sempre que eu te arrastar vire um tracinho"))
    }
}
