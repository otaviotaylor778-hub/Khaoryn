package ai.kouran.pessoal.nucleo

import ai.kouran.pessoal.conversa.Personalidade
import ai.kouran.pessoal.tela.Paleta
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class VooTest {
    private val tela = Area(0f, 0f, 1_080f, 2_200f); private val lado = 300f

    @Test fun oDedoEncostaNoErroPorCimaOuPorBaixo() {
        val baixo = Area(40f, 1_500f, 1_000f, 1_700f); val p = Voo.pousar(baixo, tela, lado); assertTrue(p.acima)
        assertEquals("a ponta do dedo fica na beirada de cima", baixo.y0, p.y + lado / 2 * Voo.DEDO_Y, 1f); assertEquals("e no meio do erro", baixo.meio, p.x + lado / 2 * Voo.DEDO_X, 1f)
        val topo = Area(40f, 60f, 1_000f, 200f); val q = Voo.pousar(topo, tela, lado); assertFalse(q.acima); assertEquals(topo.y1, q.y - lado / 2 * Voo.DEDO_Y, 1f)
        for (a in listOf(Area(0f, 0f, 30f, 30f), Area(1_050f, 2_150f, 1_080f, 2_200f), Area(0f, 0f, 1_080f, 2_200f))) Voo.pousar(a, tela, lado).let { assertTrue("nunca sai da tela", it.x in 0f..1_080f && it.y in 0f..2_200f) }
    }

    @Test fun chegaEParaNoLugar() {
        val v = Voo(Random(1)); v.comecar(540f, 700f, 2.6f); var maior = 0f
        repeat(240) { v.passo(1 / 60f, 200f, 1_900f, 1f); maior = maxOf(maior, abs(v.tomba)) }
        assertTrue(Voo.chegou(v, 200f, 1_900f, 40f)); assertEquals(1f, v.escala, .02f); assertTrue("inclina enquanto voa, sem virar", maior in 1f..16.1f)
    }

    @Test fun passeiaSoNaParteLivre() {
        val livre = Area(0f, 1_300f, 1_080f, 2_000f); val v = Voo(Random(3)); val lugares = HashSet<Int>()
        repeat(60 * 90) { v.passo(1 / 60f, 0f, 0f, 1f); val (x, y) = v.passear(livre, lado, 1f); assertTrue(x in 100f..980f && y in 1_420f..1_890f); lugares += (x / 200).toInt() }
        assertTrue("não fica sempre no mesmo canto", lugares.size >= 3)
    }

    @Test fun textoBrancoSeLeEmTodasAsCores() { for (t in 0 until 360 step 5) Paleta(t, 1f).let { p -> assertTrue("tom $t", 1.05f / (p.roxo.luminance() + .05f) >= 3.9f && (p.branco.luminance() + .05f) / (p.fundo.luminance() + .05f) > 12) } }
    @Test fun aCorDeSempreNaoMudou() { assertEquals(androidx.compose.ui.graphics.Color(0xFFB14FFF).red, Paleta().violeta.red, .01f); assertEquals("Singularidade", Paleta.nome(262, 1f)); assertEquals("Sua cor", Paleta.nome(100, 1f)) }
    @Test fun personalidadeViraInstrucao() {
        assertTrue("sem formalidade" in Personalidade().texto()); assertTrue("brincalhão" in Personalidade(humor = 4).texto()); assertEquals(Personalidade(4, 1, 0, 3, 2, 4), Personalidade.ler("4,1,0,3,2,4")); assertEquals(Personalidade(), Personalidade.ler("lixo"))
    }
}
