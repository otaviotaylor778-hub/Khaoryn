package ai.kouran.pessoal.voz

import ai.kouran.pessoal.Sinal
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContasTest {
    private fun rodar(vararg trechos: Pair<Double, Int>): Triple<Detector.Vez, Int, Int> {
        val d = Detector(); var tempo = 0; val acaso = java.util.Random(4)
        for ((db, ms) in trechos) repeat(ms / 20) {
            tempo += 20
            val v = d.ouvir(db + acaso.nextGaussian() * 1.5, 20)
            if (v == Detector.Vez.ACABOU || v == Detector.Vez.NINGUEM) return Triple(v, d.comeco, tempo)
        }
        return Triple(d.vez, d.comeco, tempo)
    }

    @Test fun percebeOComecoEOFim() {
        val (vez, comeco, fim) = rodar(-60.0 to 1_500, -28.0 to 2_000, -60.0 to 3_000)
        assertEquals(Detector.Vez.ACABOU, vez); assertTrue("$comeco", comeco in 1_000..1_500); assertTrue("$fim", fim in 4_600..5_000)
    }
    @Test fun ouveMicrofoneBaixoELugarBarulhento() {
        assertEquals(Detector.Vez.ACABOU, rodar(-75.0 to 1_000, -55.0 to 1_500, -75.0 to 3_000).first)
        assertEquals(Detector.Vez.ACABOU, rodar(-36.0 to 1_500, -20.0 to 2_000, -36.0 to 3_000).first)
    }
    @Test fun falarLogoDeCaraFunciona() = assertEquals(Detector.Vez.ACABOU, rodar(-25.0 to 1_500, -60.0 to 3_000).first)
    @Test fun pausaCurtaNaoCorta() { val (vez, _, fim) = rodar(-60.0 to 800, -25.0 to 1_000, -60.0 to 700, -25.0 to 1_000, -60.0 to 3_000); assertEquals(Detector.Vez.ACABOU, vez); assertTrue(fim > 4_500) }
    @Test fun fraseLongaNaoViraBarulho() { val (vez, _, fim) = rodar(-60.0 to 500, -30.0 to 25_000, -60.0 to 3_000); assertEquals(Detector.Vez.ACABOU, vez); assertTrue("$fim", fim > 26_000) }
    @Test fun silencioAvisaQueNaoOuviu() { assertEquals(Detector.Vez.NINGUEM, rodar(-60.0 to 12_000).first); assertEquals(Detector.Vez.NINGUEM, rodar(-120.0 to 12_000).first) }

    @Test fun reforcaSemEstourar() {
        val baixo = ShortArray(16_000) { (200 * kotlin.math.sin(it / 9.0)).toInt().toShort() }
        val forte = Onda.reforcar(baixo)
        assertTrue(Sinal.rms(forte) > Sinal.rms(baixo) * 10); assertTrue(forte.all { it in -32_767..32_767 })
        assertTrue(Onda.reforcar(ShortArray(0)).isEmpty())
    }
    @Test fun wavVaiEVolta() {
        val som = ShortArray(500) { (it * 60 - 15_000).toShort() }
        val lido = Onda.ler(Onda.wav(som, 24_000))!!
        assertEquals(24_000, lido.taxa); assertArrayEquals(som, lido.amostras); assertEquals(null, Onda.ler(ByteArray(60)))
    }

    @Test fun falaFraseAFraseSemRepetir() {
        val texto = "## Oi\nO Dr. Silva chegou às 3.5 horas. Veja **isto**: [site](https://a.com).\n```kotlin\nval x = 1.\n```\n- Item 😀 um\n| a | b |\nFim sem ponto"
        val f = Frases(); val ditas = ArrayList<String>()
        for (i in 1..texto.length) ditas += f.novas(texto.substring(0, i), false)
        ditas += f.novas(texto, true)
        assertEquals(listOf("Oi", "O Dr. Silva chegou às 3.5 horas.", "Veja isto : site.", "O código está na tela.", "Item um", "Fim sem ponto"), ditas)
        assertEquals(emptyList<String>(), f.novas(texto, true))
    }
}
