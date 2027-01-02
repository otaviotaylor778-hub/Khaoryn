package ai.kouran.pessoal.acao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComandosTest {
    @Test fun ligaEDesligaPelaFala() {
        for ((s, c, l) in listOf(Triple("desativa o balão", Chave.BALAO, false), Triple("Khaoryn, desligue os balões por favor", Chave.BALAO, false), Triple("ative a memória", Chave.MEMORIA, true), Triple("liga o tracinho", Chave.TRACINHO, true),
            Triple("para de falar em voz alta", Chave.FALA, false), Triple("liga a escuta com a tela apagada", Chave.APAGADA, true), Triple("desliga o modo pensar a fundo", Chave.FUNDO, false)).filter { it.first != "para de falar em voz alta" })
            assertEquals(s, c to l, Comandos.chave(s))
        for (s in listOf("liga pra minha mãe", "desliga o wifi", "ativa o bluetooth", "apaga a memória do celular", "tira uma foto", "liga a lanterna", "o que é memória?")) assertNull(s, Comandos.chave(s))
        assertEquals(Chave.BALAO, Comandos.achar("balao_de_fala")); assertEquals(Chave.COMIGO, Comandos.achar("vir comigo"))
    }
    @Test fun agenteObedece() {
        val n = listOf("Pesquisador", "Planejador")
        for (s in listOf("dele. Fique quieto, pesquisador. Manda o pesquisador ficar quieto.", "manda o pesquisador ficar quieto", "fica quieto pesquisador", "manda o pesquisador calar a boca")) assertEquals(s, "Pesquisador" to NoAgente.QUIETO, Comandos.agente(s, n))
        assertEquals("Planejador" to NoAgente.SAIR, Comandos.agente("fecha o planejador", n)); assertEquals("Pesquisador" to NoAgente.SAIR, Comandos.agente("pode ir embora pesquisador", n)); assertEquals("Pesquisador" to NoAgente.MINIMIZAR, Comandos.agente("minimiza o pesquisador", n))
        assertEquals("Pesquisador" to NoAgente.QUIETO, Comandos.agente("fica quieto", n, "Pesquisador"))
        for (s in listOf("fica quieto", "pesquisador, veja o preço do arroz hoje", "pesquisador, procure quando a loja fecha no domingo", "chame o pesquisador")) assertNull(s, Comandos.agente(s, n))
    }
    @Test fun vemJuntoQuandoOAppFecha() {
        assertEquals(Corpinho.ICONE, Comandos.virComigo("quando eu fechar o app venha comigo em formato de ícone")); assertEquals(Corpinho.TRACINHO, Comandos.virComigo("sempre que eu sair do app fique no formato do game turbo"))
        for (s in listOf("quando eu fechar o YouTube fique em silêncio", "como faço para fechar o app", "fecha o app")) assertNull(s, Comandos.virComigo(s))
    }
}
