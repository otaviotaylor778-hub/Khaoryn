package ai.kouran.pessoal.conversa

import ai.kouran.pessoal.acao.Ordem
import ai.kouran.pessoal.acao.Ordens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntenderTest {
    private val t = Ajudantes.DE_FABRICA

    @Test fun agenteChamadoComNomeErrado() {
        for (f in listOf("chame o progamador", "xama o programado", "chama o porgramador ai", "traz o programadro", "quero falar com o progamador", "chame o programador")) assertEquals(f, "Programador", Ajudantes.chamado(t, f)?.nome)
        for ((f, n) in listOf("chame o profesor" to "Professor", "chama o pesquizador" to "Pesquisador", "xame o planejado" to "Planejador", "chama o escrito" to "Escritor", "chama o profeçor" to "Professor")) assertEquals(f, n, Ajudantes.chamado(t, f)?.nome)
        assertEquals(listOf("Planejador", "Professor"), Ajudantes.chamados(t, "chame o planejadro e o profesor").map { it.nome })
        for (f in listOf("chame um táxi", "chama o processo de novo", "chama o escritório", "o que faz um progamador?", "chama o profesor no zap", "chama a programação da tv", "chama a polícia")) assertNull(f, Ajudantes.chamado(t, f))
    }

    @Test fun ordensComErroDeEscrita() {
        for ((f, o) in listOf("abri o tiktok" to Ordem("abrir", "tiktok"), "procimo video" to Ordem("rolar_tela", "baixo | 1"), "desliza o dedo" to null, "acende a lantena" to Ordem("lanterna", "ligar"), "mnada um oi pra ana no zap" to Ordem("whatsapp_enviar", "ana | oi"), "passa o vidio" to Ordem("rolar_tela", "baixo | 1"), "volumi em 40" to Ordem("volume", "40"))) assertEquals(f, o, Ordens.ler(f))
    }

    @Test fun naoMexeNoQueJaEstaCerto() {
        for (f in listOf("comprei uma manga e uma carta", "minha gente chamou o marido", "o desenho do mundo", "vi todas as imagens", "ele mandou o resumo da agencia")) assertEquals(f, Entender.consertar(f))
        assertEquals("manda mensagem no whatsapp", Entender.consertar("manda msg no zap")); assertEquals("pesquisa na internet sobre foguetes", Entender.consertar("pesqiusa na intenet sobre foguetes"))
    }

    @Test fun nomeParecidoSoValeQuandoEhUmSo() {
        val apps = listOf("Instagram", "WhatsApp", "YouTube", "TikTok", "Spotify", "Configurações", "Telegram"); assertEquals("Instagram", Entender.qual("instagran", apps)); assertEquals("Spotify", Entender.qual("spotfy", apps)); assertEquals("YouTube", Entender.qual("iutube", apps + "x")); assertEquals("Configurações", Entender.qual("configuraçoens", apps))
        assertNull("dois iguais", Entender.qual("marianu", listOf("Mariana", "Mariane"))); assertNull(Entender.qual("banco", apps)); assertNull("curto demais", Entender.qual("ana", listOf("Ada")))
    }
}
