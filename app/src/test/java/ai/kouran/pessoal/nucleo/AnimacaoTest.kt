package ai.kouran.pessoal.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AnimacaoTest {
    private fun Animacao.andar(segundos: Float) = repeat((segundos * 60).toInt()) { passo(1 / 60f) }

    @Test fun seMexeEGesticulaSozinho() {
        val n = Animacao(sorte = Random(3))
        val gestos = HashSet<Gesto>()
        val lugares = HashSet<Int>()
        repeat(120 * 60) { n.passo(1 / 60f); n.gesto?.let(gestos::add); lugares += (n.lugar[0] * 1000).toInt() }
        assertTrue("gestos em dois minutos sem ninguém tocar: $gestos", gestos.size >= 3)
        assertTrue("flutua o tempo todo", lugares.size > 30)
        assertEquals(Estado.REPOUSO, n.estado)
    }

    @Test fun acontecimentoPassageiroSegueParaOEstadoCerto() {
        val n = Animacao(sorte = Random(1))
        n.mudar(Estado.ENVIANDO); n.andar(1f); assertEquals(Estado.PENSANDO, n.estado)
        n.mudar(Estado.FELIZ); n.andar(3f); assertEquals(Estado.REPOUSO, n.estado)
    }

    @Test fun aBocaSegueOSomEVolta() {
        val n = Animacao(sorte = Random(1))
        n.boca(1f, 0f); n.andar(.4f); val aberta = n.boca[1]
        n.boca(0f, 0f); n.andar(.4f); assertTrue(aberta > .04f && n.boca[1] < .01f)
        n.boca(null); n.andar(1f); assertTrue(n.boca[2] > 0)
    }

    @Test fun oPequenoNaoTemBracos() {
        val n = Animacao(compacto = true, sorte = Random(1))
        n.mudar(Estado.EXPLICANDO); n.andar(20f)
        assertNull(n.gesto); assertEquals(0f, n.bracos[0], .001f)
    }

    @Test fun nenhumNumeroEscapaEmUmaHora() {
        val n = Animacao(sorte = Random(9))
        val estados = Estado.entries
        repeat(3_600) { i -> if (i % 7 == 0) n.mudar(estados[i / 7 % estados.size]); repeat(10) { n.passo(.06f) } }
        val tudo = n.olhoE + n.olhoD + n.boca + n.olhar + n.lugar + n.inclina + n.ossos + n.raios + n.poeira.dados + floatArrayOf(n.fase, n.zoom, n.pulso, n.energia)
        assertTrue(tudo.all { it.isFinite() })
    }

    @Test fun baixaANitidezQuandoEngasgaESobeQuandoSobra() {
        val q = Nitidez(false); val antes = q.escala
        repeat(200) { q.medir(33_000_000, 25_000_000) }
        assertTrue(q.escala < antes)
        repeat(3_000) { q.medir(16_600_000, 2_000_000) }
        assertEquals(1f, q.escala, 0f)
    }
}
