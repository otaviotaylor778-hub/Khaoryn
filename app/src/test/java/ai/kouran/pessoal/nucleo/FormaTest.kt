package ai.kouran.pessoal.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class FormaTest {
    @Test fun formaVaiEVoltaETextoEstranhoNaoQuebra() {
        for (i in 1L..60L) { val f = Forma.inventar(i).copy(imagem = "nucleo-3-9.png", rostoX = .2f, cobrir = true); assertEquals(f, Forma.ler(f.escrever())) }
        assertNull(Forma.ler("lixo")); val f = Forma.ler("""{"corpo":"NAO_EXISTE","partes":900,"largo":-5,"recorte":"x"}""")!!
        assertEquals(Corpo.CIRCULO, f.corpo); assertEquals(16, f.partes); assertEquals(.55f, f.largo, 0f)
    }

    @Test fun cadaAgenteTemUmCorpoSoDele() {
        val fabrica = (-5L..-1L).map { Forma.deFabrica(it)!! }; assertEquals(5, fabrica.map { it.corpo }.toSet().size); assertEquals(5, fabrica.map { it.olhos }.toSet().size)
        assertEquals("a mesma semente dá o mesmo corpo", Forma.inventar(77), Forma.inventar(77)); assertTrue((1L..30L).map { Forma.inventar(it * 7_919) }.toSet().size == 30)
    }

    @Test fun todoContornoCabeEFechaSemSaltos() {
        for (c in Corpo.entries) for (n in listOf(3, 7, 16)) for (t in listOf(0f, 3.7f)) {
            val p = Contorno.pontos(Forma(c, partes = n, recorte = .5f, largo = 1.6f), t)
            for (i in 0 until Contorno.PONTOS) { assertTrue("$c fora do lugar", abs(p[i * 2]) < 1.7f && abs(p[i * 2 + 1]) < 1.6f); val j = (i + 1) % Contorno.PONTOS; assertTrue("$c com $n pontas salta em $i", abs(p[i * 2] - p[j * 2]) + abs(p[i * 2 + 1] - p[j * 2 + 1]) < .75f) }
        }
    }

    @Test fun recortaOFundoLisoEGuardaAsCores() {
        val l = 60; val sorte = Random(3); fun cinza() = (20 + sorte.nextInt(6)).let { (255 shl 24) or (it shl 16) or (it shl 8) or it }
        val verde = 0xFF20E060.toInt(); val rosa = 0xFFE02090.toInt()
        val p = IntArray(l * l) { i -> val dx = i % l - 30; val dy = i / l - 30; if (dx * dx + dy * dy < 300) (if (dx < 4) verde else rosa) else cinza() }
        val (a, b) = Recorte.cores(p); assertEquals(setOf(verde, rosa), setOf(a, b))
        assertTrue(Recorte.fundo(p, l, l)); assertEquals(0, p[0]); assertEquals(verde, p[30 * l + 25])
        val c = Recorte.caixa(p, l, l); assertTrue(c.toList().toString(), c[0] in 11..14 && c[2] in 46..49)
        val cheio = IntArray(l * l) { sorte.nextInt() or (255 shl 24) }; assertTrue("foto cheia fica inteira", !Recorte.fundo(cheio, l, l))
    }

    @Test fun oRostoAcompanhaOTexto() {
        for ((t, e) in listOf("kkkkk muito bom" to Expressao.RINDO, "Sinto muito pela sua perda" to Expressao.TRISTE, "Parabéns, você conseguiu!" to Expressao.ORGULHOSA, "boa noite, dorme bem" to Expressao.SONOLENTA, "desculpa, errei a conta" to Expressao.ENVERGONHADA)) assertEquals(t, e, Humor.de(t))
        assertNull(Humor.de("O resultado é 12.")); assertTrue(Expressao.entries.size >= 26)
    }

    @Test fun expressaoPedidaApareceEDepoisPassa() {
        val n = Animacao(false, Random(1)); repeat(20) { n.passo(.03f) }; n.expressar(Expressao.APAIXONADA, 1f); repeat(10) { n.passo(.03f) }; assertEquals(Expressao.APAIXONADA, n.expressao)
        repeat(30) { n.passo(.03f) }; assertNotEquals(Expressao.APAIXONADA, n.expressao)
    }
}
