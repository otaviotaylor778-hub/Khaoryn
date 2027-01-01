package ai.kouran.pessoal.fora

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OlhoTest {
    @Test fun naoLeAppsDeDinheiro() {
        for ((pacote, nome) in mapOf("com.nu.production" to "Nubank", "com.itau" to "Itaú", "br.com.intermedium" to "Inter", "com.picpay" to "PicPay", "com.mercadopago.wallet" to "Mercado Pago", "x.y" to "Meu Banco")) assertTrue(nome, RegrasDoOlho.deDinheiro(pacote, nome))
        for ((pacote, nome) in mapOf("com.whatsapp" to "WhatsApp", "com.google.android.youtube" to "YouTube", "com.android.chrome" to "Chrome", "com.instagram.android" to "Instagram")) assertFalse(nome, RegrasDoOlho.deDinheiro(pacote, nome))
    }

    @Test fun perguntaAntesDoQueEImportante() {
        for (sim in listOf("Enviar", "Comprar agora", "Excluir conta", "Confirmar", "Send", "Publicar", "Aceitar")) assertTrue(sim, RegrasDoOlho.serio(sim))
        for (nao in listOf("Pesquisar", "Início", "Ver mais", "Configurações", "Abrir")) assertFalse(nao, RegrasDoOlho.serio(nao))
    }

    @Test fun quemEOQueJaDitosNaoPedemOutroSim() {
        val p = "entre no meu whatsapp e envie um oi pra Mestre Splinter"
        assertTrue(RegrasDoOlho.jaMandou(p, "Mestre Splinter", "oi")); assertTrue(RegrasDoOlho.jaMandou(p, "mestre splinter", "Oi!"))
        assertFalse("texto que ele não disse", RegrasDoOlho.jaMandou(p, "Mestre Splinter", "oi, me empresta 50 reais")); assertFalse("outra pessoa", RegrasDoOlho.jaMandou(p, "Leonardo", "oi"))
        assertFalse("sem mandar", RegrasDoOlho.jaMandou("quem é o mestre splinter? oi", "mestre splinter", "oi")); assertTrue(RegrasDoOlho.jaMandou("manda um oi pra mim no whatsapp", "mim", "oi"))
        assertTrue(RegrasDoOlho.jaPediuToque("toque em Enviar", "Enviar")); assertFalse(RegrasDoOlho.jaPediuToque("toque em comprar agora", "Comprar agora")); assertFalse(RegrasDoOlho.jaPediuToque("veja isso", "Enviar"))
    }

    @Test fun achaAPessoaCertaEPerguntaNaDuvida() {
        val nomes = listOf("Mestre Splinter", "Mestre Splinter e filhos", "Ana Paula", "Ana Clara", "Otávio (Você)")
        assertEquals(RegrasDoOlho.Achado.Um("Mestre Splinter"), RegrasDoOlho.pessoa("mestre splinter", nomes)); assertEquals(RegrasDoOlho.Achado.Um("Otávio (Você)"), RegrasDoOlho.pessoa("mim", nomes))
        assertEquals(RegrasDoOlho.Achado.Varios(listOf("Ana Paula", "Ana Clara")), RegrasDoOlho.pessoa("Ana", nomes)); assertEquals(RegrasDoOlho.Achado.Um("Ana Clara"), RegrasDoOlho.pessoa("ana cla", nomes)); assertEquals(RegrasDoOlho.Achado.Nenhum, RegrasDoOlho.pessoa("Bruno", nomes))
        assertEquals("Mestre Splinter" to "oi | tudo bem?", Zap.partes("Mestre Splinter | oi | tudo bem?"))
    }
}
