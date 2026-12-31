package ai.kouran.pessoal.voz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/** O alto-falante volta para o microfone com atraso e com força diferente em cada celular. Só a pessoa pode interromper. */
class InterrupcaoTest {
    private fun soma(vararg db: Double) = 10 * log10(db.sumOf { 10.0.pow(it / 10) })

    /** Devolve em que milissegundo interrompeu, ou null. A pessoa fala de {@code de} a {@code ate}. */
    private fun rodar(perda: Double, pessoa: Double = -120.0, de: Int = 0, ate: Int = 0, total: Int = 20_000, atraso: Int = 120, i: Interrupcao = Interrupcao()): Int? {
        val acaso = java.util.Random(7)
        fun tocado(t: Int) = if (t < 0 || t % 3_000 > 2_700) -120.0 else -20 + 7 * sin(t / 130.0) + acaso.nextGaussian() * 2
        for (t in 0 until total step 20) {
            val eco = tocado(t - atraso) + perda + acaso.nextGaussian() * 2
            val voz = if (t in de until ate) pessoa + 5 * sin(t / 90.0) else -120.0
            if (i.ouvir(soma(eco, voz, -62.0), tocado(t), 20)) return t
        }
        return null
    }

    @Test fun oProprioSomNuncaInterrompe() { for (perda in listOf(-45.0, -30.0, -20.0, -10.0, 0.0, 5.0)) for (atraso in listOf(60, 200, 320)) assertEquals("perda $perda atraso $atraso", null, rodar(perda, atraso = atraso)) }

    @Test fun aPessoaInterrompe() { for (perda in listOf(-45.0, -30.0, -20.0)) { val quando = rodar(perda, pessoa = -18.0, de = 6_000, ate = 8_000); assertTrue("perda $perda: $quando", quando != null && quando in 6_200..7_200) } }

    @Test fun umEstaloNaoInterrompe() = assertEquals(null, rodar(-30.0, pessoa = -10.0, de = 6_000, ate = 6_140))
}
