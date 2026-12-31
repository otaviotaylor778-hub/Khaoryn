package ai.kouran.pessoal.fora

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
}
