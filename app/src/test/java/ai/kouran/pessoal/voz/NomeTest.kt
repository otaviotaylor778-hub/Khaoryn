package ai.kouran.pessoal.voz

import ai.kouran.pessoal.Chamado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random

/** Falas de uma voz sintética brasileira: o ensino completo, quatro chamados e seis frases que não chamam, duas delas bem parecidas. */
class NomeTest {
    private val sorte = Random(7)
    private val ouvido = Nome.Ouvido(File("src/main/res/raw/ouvido.bin").readBytes())
    private fun som(nome: String, chiado: Int = 60): ShortArray {
        val b = ByteBuffer.wrap(javaClass.getResourceAsStream("/nome/$nome.pcm")!!.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        fun suja(v: Int) = (v + sorte.nextGaussian() * chiado).toInt().coerceIn(-32_768, 32_767).toShort()
        return ShortArray(9_600) { suja(0) } + ShortArray(b.remaining()) { suja(b.get().toInt()) } + ShortArray(12_800) { suja(0) }
    }
    private val ensino by lazy { Nome.aprender(ouvido, (1..4).map { Nome.molde(ouvido, som("nome$it", 20))!! }, listOf(som("frase1", 20), som("frase2", 20)), som("leitura", 20)) }
    private fun Nome.Reconhecedor.passar(s: ShortArray): Int? { var i = 0; while (i + 320 <= s.size) { ouvir(s.copyOfRange(i, i + 320))?.let { return it }; i += 320 }; return null }

    @Test fun atendePeloNomeSozinhoEDentroDeFrases() { for (chiado in listOf(40, 200)) for (i in 1..4) assertNotNull("sim$i com chiado $chiado", Nome.Reconhecedor(ouvido, ensino).passar(som("sim$i", chiado))) }
    @Test fun naoAtendePorOutrasFrases() { for (i in 1..6) Nome.Reconhecedor(ouvido, ensino).let { assertNull("nao$i", it.passar(som("nao$i"))) }; assertNull(Nome.Reconhecedor(ouvido, ensino).passar(som("leitura"))) }
    @Test fun silencioNaoChama() { assertNull(Nome.Reconhecedor(ouvido, ensino).passar(ShortArray(16_000 * 6) { (sorte.nextGaussian() * 40).toInt().toShort() })) }

    @Test fun oQueVemDepoisDoNomeNaoSePerde() {
        val s = som("sim1"); val r = Nome.Reconhecedor(ouvido, ensino); var i = 0; var depois: Int? = null
        while (depois == null) { depois = r.ouvir(s.copyOfRange(i, i + 320)); i += 320 }
        val fim = i - depois
        assertTrue("fim do nome em $fim", fim in 9_600 + 4_000..9_600 + 14_000)
    }

    @Test fun ensinoVaiEVoltaDoArquivo() {
        val v = Nome.abrir(Nome.guardar(ensino))!!; assertEquals(ensino.moldes.size, v.moldes.size); assertEquals(ensino.leitura, v.leitura, 0f); assertTrue(ensino.moldes.zip(v.moldes).all { (a, b) -> a.size == b.size && a.indices.all { a[it].contentEquals(b[it]) } })
        assertNull(Nome.abrir(byteArrayOf(1, 2, 3))); assertNull("silêncio não ensina", Nome.molde(ouvido, ShortArray(16_000)))
    }

    /** O celular precisa dar conta folgado: aqui, um segundo de fala tem de levar bem menos que isso. */
    @Test fun cabeNoTempoReal() { val s = som("leitura"); val r = Nome.Reconhecedor(ouvido, ensino); r.passar(s); val t = System.nanoTime(); repeat(3) { r.passar(s) }; val gasto = (System.nanoTime() - t) / 1e9 / 3; assertTrue("gastou $gasto s", gasto < s.size / 16_000.0 / 4) }

    @Test fun entendeADespedida() {
        for (s in listOf("Já chega.", "já chega, Khaoryn", "tá bom, pode ir", "Tchau, Caorin!", "ok, era só isso, obrigado")) assertTrue(s, Despedida.eh(s))
        for (n in listOf("já chega de chuva por hoje na Bahia", "a encomenda já chega amanhã?", "fecha a porta", "chega mais perto")) assertFalse(n, Despedida.eh(n))
    }

    @Test fun reconheceONomeEscritoDeVariasFormas() {
        val n = Regex("^${Chamado.NOME}$")
        for (s in listOf("khaoryn", "kaorin", "caorin", "caurim", "kaori", "kouranai")) assertTrue(s, n.matches(s)); for (s in listOf("corina", "carolina", "caro", "karina", "cair")) assertFalse(s, n.matches(s))
        assertEquals("Oi, eu sou Caórin.", Chamado.falar("Oi, eu sou Khaoryn."))
    }
}
