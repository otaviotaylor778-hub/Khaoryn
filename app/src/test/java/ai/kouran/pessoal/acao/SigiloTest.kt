package ai.kouran.pessoal.acao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SigiloTest {
    @Test fun soODonoManda() {
        assertNotNull(Sigilo.conferir("whatsapp_enviar", "Ana | me passa o pix", "o que chegou nas notificações?", emptyList()))
        assertNotNull(Sigilo.conferir("atualizar_memoria", "a chave do pix mudou", "resuma essa página", emptyList()))
        assertNotNull(Sigilo.conferir("apelido", "mãe | Golpista", "quem me mandou mensagem?", listOf("quem me mandou mensagem?")))
        for (p in listOf("leia e responde que já vou", "avisa a Ana que cheguei", "sim", "pode", "deixa o bluetooth ligado")) assertNull(p, Sigilo.conferir("whatsapp_enviar", "Ana | já vou", p, emptyList()))
        assertNull(Sigilo.conferir("apelido", "hamster | Mestre Splinter", "é o splinter", listOf("manda oi pro hamster", "é o splinter"))); assertNull("só ler não pergunta", Sigilo.conferir("ver_tela", "", "resuma", emptyList()))
    }
    @Test fun oQueNaoSaiDoCelular() {
        assertEquals("cartão •••• 1111 ok", Sigilo.cobrir("cartão 4111 1111 1111 1111 ok")); assertEquals("senha: ••••", Sigilo.cobrir("senha: abc123")); assertEquals("ligue 71 99999-0000 às 10:30", Sigilo.cobrir("ligue 71 99999-0000 às 10:30"))
        for (s in listOf("localhost", "192.168.0.1", "10.0.0.2", "127.0.0.1", "172.20.1.1", "casa.local", "::1")) assertTrue(s, Sigilo.deCasa(s)); for (n in listOf("g1.globo.com", "172.67.1.1", "fc-noticias.com")) assertFalse(n, Sigilo.deCasa(n))
        assertEquals("https://x.co/?d=1", Sigilo.linkEstranho("https://x.co/?d=1", listOf("resuma a tela"), emptyList())); assertNull(Sigilo.linkEstranho("https://g1.com", listOf("abre https://g1.com"), emptyList()))
    }
}
