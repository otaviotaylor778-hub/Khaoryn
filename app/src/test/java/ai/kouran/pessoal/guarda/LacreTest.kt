package ai.kouran.pessoal.guarda

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random

class LacreTest {
    private val senha get() = "senha comprida".toCharArray()
    private fun fechar(dados: ByteArray) = ByteArrayOutputStream().also { o -> Lacre.fechar(o, senha).use { it.write(dados) } }.toByteArray()
    private fun abrir(copia: ByteArray, s: CharArray = senha) = Lacre.abrir(ByteArrayInputStream(copia), s).use { it.readBytes() }
    private fun recusa(copia: ByteArray, s: CharArray = senha) = try { abrir(copia, s); fail("deveria recusar"); "" } catch (e: NaoAbriuACopia) { e.message.orEmpty() }

    @Test fun vaiEVoltaEmQualquerTamanho() { for (n in listOf(0, 1, (1 shl 20) - 1, 1 shl 20, (1 shl 20) + 1, 2_600_000)) { val d = ByteArray(n).also { Random(3).nextBytes(it) }; assertArrayEquals("$n", d, abrir(fechar(d))) } }

    @Test fun senhaErradaEArquivoMexidoSaoRecusados() {
        val d = ByteArray(2_300_000).also { Random(5).nextBytes(it) }; val c = fechar(d)
        assertEquals("Senha errada.", recusa(c, "outra senha".toCharArray()))
        assertEquals("A cópia está estragada.", recusa(c.copyOf().also { it[c.size - 40] = (it[c.size - 40] + 1).toByte() }))
        assertEquals("cortar no fim de um pedaço também é percebido", "A cópia está incompleta.", recusa(c.copyOf(15 + 4 + 16 + 8 + 2 * (5 + (1 shl 20) + 16))))
        assertEquals("Este arquivo não é uma cópia do KouranAI.", recusa(ByteArray(500)))
    }

    @Test fun oConteudoNaoAparece() = assertFalse("segredo" in String(fechar("o segredo está aqui".toByteArray()), Charsets.ISO_8859_1))
}
