package ai.kouran.pessoal.nucleo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Um retângulo na tela, sem depender do Android. */
data class Area(val x0: Float, val y0: Float, val x1: Float, val y1: Float) { val largura get() = x1 - x0; val altura get() = y1 - y0; val meio get() = (x0 + x1) / 2; val vazia get() = largura < 2 || altura < 2 }

/** Onde ficar para o dedo encostar no alvo, e se é por cima dele. */
data class Pouso(val x: Float, val y: Float, val acima: Boolean)

/**
 * O jeito de o núcleo voar pela tela: uma mola leve, com um pouco de embalo. Posições são do centro do corpo.
 * Não conhece Android, então dá para testar sozinho.
 */
class Voo(private val sorte: Random = Random.Default) {
    var x = 0f; private set
    var y = 0f; private set
    var escala = 1f; private set
    var tomba = 0f; private set
    private var vx = 0f; private var vy = 0f; private var ve = 0f
    private var t = 0f
    private var ateQuando = 0f
    private var lugarX = .84f; private var lugarY = 1f

    fun comecar(x: Float, y: Float, escala: Float) { this.x = x; this.y = y; this.escala = escala; vx = 0f; vy = 0f; ve = 0f }

    /** Sem placa gráfica, vai direto. */
    fun saltar(dx: Float, dy: Float, de: Float) { x = dx; y = dy; escala = de; tomba = 0f }

    fun passo(segundos: Float, dx: Float, dy: Float, de: Float, pressa: Float = 1f) {
        val dt = segundos.coerceIn(.001f, .04f); t += dt
        val k = 30f * pressa; val c = 8.6f * pressa
        vx += (k * (dx - x) - c * vx) * dt; vy += (k * (dy - y) - c * vy) * dt; ve += (52f * (de - escala) - 12f * ve) * dt
        x += vx * dt; y += vy * dt; escala += ve * dt
        // O corpo se inclina para onde vai, como quem corre.
        tomba += ((vx * .012f).coerceIn(-16f, 16f) - tomba) * (dt * 9).coerceAtMost(1f)
    }

    /** Passeio pela parte livre da tela: troca de lugar de tempos em tempos e flutua enquanto isso. */
    fun passear(livre: Area, lado: Float, agito: Float): Pair<Float, Float> {
        if (t > ateQuando) { ateQuando = t + (5 + sorte.nextFloat() * 8) / agito; lugarX = if (sorte.nextInt(3) == 0) sorte.nextFloat() else if (sorte.nextBoolean()) .92f else .08f; lugarY = .25f + sorte.nextFloat() * .75f }
        val m = lado / 2
        val px = livre.x0 + m + (livre.largura - lado).coerceAtLeast(0f) * lugarX + sin(t * .9f * agito) * lado * .05f
        // Onde só cabe uma fileira, ele anda de lado. Com espaço, sobe e desce também.
        val py = livre.y1 - m - (livre.altura - lado).coerceAtLeast(0f) * (1 - lugarY) + sin(t * 1.3f * agito + PI.toFloat() / 3) * lado * .035f
        return px to py
    }

    companion object {
        /** A ponta do dedo estendido, em metades do corpo a partir do centro. */
        const val DEDO_X = .625f
        const val DEDO_Y = .74f

        fun pousar(alvo: Area, tela: Area, lado: Float): Pouso {
            val m = lado / 2
            val precisa = m * (1 + DEDO_Y)
            val acima = alvo.y0 - tela.y0 >= precisa || tela.y1 - alvo.y1 < precisa && alvo.y0 - tela.y0 >= tela.y1 - alvo.y1
            val x = (alvo.x0 + alvo.largura * .5f - m * DEDO_X).coerceIn(tela.x0 + m * .8f, (tela.x1 - m * .9f).coerceAtLeast(tela.x0 + m * .8f))
            val y = if (acima) alvo.y0 - m * DEDO_Y else alvo.y1 + m * DEDO_Y
            return Pouso(x, y.coerceIn(tela.y0 + m * .7f, (tela.y1 - m * .7f).coerceAtLeast(tela.y0 + m * .7f)), acima)
        }
        fun chegou(voo: Voo, x: Float, y: Float, lado: Float) = abs(voo.x - x) + abs(voo.y - y) < lado * .25f
    }
}
