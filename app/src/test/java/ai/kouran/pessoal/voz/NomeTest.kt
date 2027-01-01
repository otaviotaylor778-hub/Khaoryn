package ai.kouran.pessoal.voz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random

/** Falas feitas por uma voz sintética brasileira: três ensinam, três chamam dentro de frases e seis não têm nada a ver. */
class NomeTest {
    private val sorte = Random(7)
    private fun som(nome: String, chiado: Int = 60): ShortArray {
        val b = ByteBuffer.wrap(javaClass.getResourceAsStream("/nome/$nome.pcm")!!.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        fun suja(v: Int) = (v + sorte.nextGaussian() * chiado).toInt().coerceIn(-32_768, 32_767).toShort()
        return ShortArray(9_600) { suja(0) } + ShortArray(b.remaining()) { suja(b.get().toInt()) } + ShortArray(9_600) { suja(0) }
    }
    private fun moldes() = (1..3).map { Nome.molde(som("molde$it", 20))!! }
    private fun Nome.Reconhecedor.passar(s: ShortArray): Int? { var i = 0; while (i + 320 <= s.size) { ouvir(s.copyOfRange(i, i + 320))?.let { return it }; i += 320 }; return null }

    @Test fun atendePeloNomeDentroDeFrases() { val m = moldes(); for (i in 1..3) Nome.Reconhecedor(m).let { assertNotNull("sim$i, nota ${it.nota}", it.passar(som("sim$i"))) } }
    @Test fun naoAtendePorOutrasFrases() { val m = moldes(); for (i in 1..6) Nome.Reconhecedor(m).let { assertNull("nao$i, nota ${it.nota}", it.passar(som("nao$i"))) } }
    @Test fun silencioNaoChama() { assertNull(Nome.Reconhecedor(moldes()).passar(ShortArray(16_000 * 6) { (sorte.nextGaussian() * 40).toInt().toShort() })) }

    @Test fun oQueVemDepoisDoNomeNaoSePerde() {
        val s = som("sim1"); val r = Nome.Reconhecedor(moldes()); var i = 0; var depois: Int? = null
        while (depois == null) { depois = r.ouvir(s.copyOfRange(i, i + 320)); i += 320 }
        val fim = i - depois
        // "KouranAI, analise isso pra mim": o nome acaba perto de um segundo depois do silêncio do começo.
        assertTrue("fim do nome em $fim", fim in 9_600 + 9_000..9_600 + 24_000)
    }

    @Test fun moldeVaiEVoltaDoArquivo() {
        val m = moldes(); val v = Nome.abrir(Nome.guardar(m)); assertEquals(m.size, v.size); assertTrue(m.zip(v).all { (a, b) -> a.size == b.size && a.indices.all { a[it].contentEquals(b[it]) } })
        assertTrue(Nome.abrir(byteArrayOf(1, 2, 3)).isEmpty()); assertNull("silêncio não ensina", Nome.molde(ShortArray(16_000))); assertTrue(Nome.variacao(m) < Nome.DIFERENTES)
    }

    @Test fun entendeADespedida() {
        for (s in listOf("Já chega.", "já chega, KouranAI", "tá bom, pode ir", "Tchau!", "ok, era só isso, obrigado")) assertTrue(s, Despedida.eh(s))
        for (n in listOf("já chega de chuva por hoje na Bahia", "a encomenda já chega amanhã?", "fecha a porta", "chega mais perto")) assertFalse(n, Despedida.eh(n))
    }
}
