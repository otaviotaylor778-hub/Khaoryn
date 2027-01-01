package ai.kouran.pessoal.tela

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs

/** As cores do app e do núcleo saem todas de duas escolhas do dono: {@code tom}, de 0 a 359 graus, e {@code vivo}, de 0 (cinza) a 1. */
class Paleta(val tom: Int = ROXO, val vivo: Float = 1f) {
    private fun cor(original: Long): Color {
        val c = Color(original); val (h, s, v) = hsv(c)
        return Color.hsv(((h + tom - ROXO) % 360 + 360) % 360, s * vivo, v)
    }
    /** Escurece até o texto branco ficar fácil de ler por cima. Amarelo e verde claros precisam disso. */
    private fun fundoDeTexto(original: Long): Color { var c = cor(original); var (h, s, v) = hsv(c); while (c.luminance() > .21f && v > .2f) { v -= .02f; c = Color.hsv(h, s, v) }; return c }

    val fundo = cor(0xFF0B0714); val violeta = cor(0xFFB14FFF); val lavanda = cor(0xFFD9B8FF); val branco = cor(0xFFF5F1FF); val suave = cor(0xFFB9A9D6)
    val roxo = fundoDeTexto(0xFF7A3CFF); val cartao = cor(0xFF150D26); val cartaoAlto = cor(0xFF21123F); val borda = cor(0xFF3B2666); val contorno = cor(0xFF8B78B5)
    val perigo = Color(0xFFFF7A93)
    val aceso = Brush.horizontalGradient(listOf(fundoDeTexto(0xFF6A2BF0), fundoDeTexto(0xFFA63CFF)))
    val vidro = Brush.verticalGradient(listOf(cor(0xFF1D1138), cor(0xFF120A22)))
    val ambiente = Brush.verticalGradient(0f to cor(0xFF140A28), .45f to fundo, 1f to cor(0xFF120826))

    companion object {
        const val ROXO = 262
        class Pronta(val nome: String, val tom: Int, val vivo: Float = 1f)
        val PRONTAS = listOf(Pronta("Singularidade", ROXO), Pronta("Oceano", 212), Pronta("Aurora", 172), Pronta("Floresta", 140, .8f), Pronta("Ouro", 44, .9f), Pronta("Magma", 16), Pronta("Rubi", 345), Pronta("Neon rosa", 312), Pronta("Grafite", 230, .18f))

        fun hsv(c: Color): Triple<Float, Float, Float> {
            val maior = maxOf(c.red, c.green, c.blue); val d = maior - minOf(c.red, c.green, c.blue)
            val h = if (d == 0f) 0f else if (maior == c.red) 60 * (((c.green - c.blue) / d) % 6) else if (maior == c.green) 60 * ((c.blue - c.red) / d + 2) else 60 * ((c.red - c.green) / d + 4)
            return Triple((h + 360) % 360, if (maior == 0f) 0f else d / maior, maior)
        }
        /** A que mais se parece com a escolha, para mostrar o nome. */
        fun nome(tom: Int, vivo: Float) = PRONTAS.firstOrNull { abs(it.tom - tom) < 2 && abs(it.vivo - vivo) < .02f }?.nome ?: "Sua cor"
    }
}
