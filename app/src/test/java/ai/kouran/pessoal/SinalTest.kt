package ai.kouran.pessoal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SinalTest {
    private val taxa = 16_000
    private fun chiado(tamanho: Int, volume: Int) = Random(7).let { r -> ShortArray(tamanho) { (r.nextInt(-volume, volume + 1)).toShort() } }

    @Test fun volumeDeSilencioEDeSomCheio() {
        assertEquals(-120.0, Sinal.db(Sinal.rms(ShortArray(100))), .01)
        assertEquals(0.0, Sinal.db(Sinal.rms(ShortArray(100) { 32_767 })), .01)
    }

    @Test fun achaOSomDeTesteFracoNoMeioDoBarulho() {
        val gravado = chiado(taxa * 2, 120)
        val teste = Sinal.teste(taxa, 1.0)
        val onde = taxa * 7 / 10
        for (i in teste.indices) gravado[onde + i] = (gravado[onde + i] + teste[i] / 40).toShort()
        val achou = Sinal.chegada(gravado, taxa, taxa / 2)
        assertNotNull(achou)
        assertEquals(onde.toDouble(), achou!!.toDouble(), taxa * .06)
    }

    @Test fun barulhoSozinhoNaoContaComoSom() {
        assertNull(Sinal.chegada(chiado(taxa * 2, 400), taxa, taxa / 2))
        assertNull(Sinal.chegada(ShortArray(taxa * 2), taxa, taxa / 2))
    }

    @Test fun oSomDeTesteNaoEstoura() = assertTrue(Sinal.teste(taxa, 1.2).all { it in -30_000..30_000 })

    @Test fun contaQuadrosEAtrasos() {
        assertEquals(Sinal.Quadros(120, 0, 8), Sinal.quadros(List(480) { 8_333_333L }, 120f))
        val travando = Sinal.quadros(List(90) { 16_666_667L } + List(10) { 50_000_000L }, 60f)
        assertEquals(10, travando.atrasados)
        assertEquals(50, travando.pior)
        assertEquals(Sinal.Quadros(0, 0, 0), Sinal.quadros(emptyList(), 60f))
    }

    @Test fun percentilNasPontas() {
        assertEquals(3.0, Sinal.percentil(listOf(3.0, 1.0, 2.0), .9), 0.0)
        assertEquals(1.0, Sinal.percentil(listOf(3.0, 1.0, 2.0), .1), 0.0)
    }
}
