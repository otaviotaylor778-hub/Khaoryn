package ai.kouran.pessoal.nucleo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import ai.kouran.pessoal.R

/**
 * O corpo detalhado de um agente, pintado ponto a ponto pela placa gráfica dentro da própria tela, então rosto, mãos e acessórios
 * andam junto dele. Se o aparelho recusar o desenho, {@code criar} devolve null e vale o desenho simples.
 */
internal class Vidro private constructor(fonte: String) {
    private val sombra = RuntimeShader(fonte)
    private val tinta = Paint().apply { isAntiAlias = false }
    private var daImagem: Bitmap? = null
    private val vazio = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

    init { porImagem(vazio) }

    private fun porImagem(b: Bitmap) {
        if (daImagem === b) return
        daImagem = b
        sombra.setInputShader("foto", BitmapShader(b, Shader.TileMode.DECAL, Shader.TileMode.DECAL).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
    }

    /** A origem da tela já está no meio do corpo. {@code borda} é até onde a luz vai, em raios. */
    fun pintar(tela: Canvas, f: Forma, n: Animacao, r: Float, borda: Float, c1: Color, c2: Color, imagem: Bitmap?, detalhe: Boolean) {
        porImagem(imagem ?: vazio)
        fun u(nome: String, v: Float) = sombra.setFloatUniform(nome, v)
        u("raio", r); u("borda", borda); u("t", n.t % 1000); u("giro", (f.giro * n.t) % 6.2831853f); u("energia", n.energia.coerceIn(0f, 2f)); u("pulso", n.pulso); u("som", n.som.coerceIn(0f, 1f)); u("alerta", n.alerta)
        u("corpo", if (f.corpo == Corpo.IMAGEM && imagem == null) 0f else f.corpo.ordinal.toFloat()); u("textura", f.textura.ordinal.toFloat()); u("aura", f.aura.ordinal.toFloat()); u("partes", f.partes.coerceIn(3, 16).toFloat()); u("recorte", f.recorte); u("macio", f.macio); u("largo", f.largo)
        u("detalhe", if (detalhe) 1f else 0f); u("claro", if (Color(f.corDoRosto).let { it.red + it.green + it.blue } < 1.2f) 1f else 0f)
        sombra.setFloatUniform("olhar", n.olhar[0], -n.olhar[1]); sombra.setFloatUniform("inclina", n.inclina[0], n.inclina[1])
        sombra.setFloatUniform("c1", c1.red, c1.green, c1.blue); sombra.setFloatUniform("c2", c2.red, c2.green, c2.blue)
        val l = (imagem?.width ?: 1).toFloat(); val a = (imagem?.height ?: 1).toFloat(); sombra.setFloatUniform("foto3", l, a, maxOf(l, a) / 2.5f)
        tinta.shader = sombra; tinta.color = Color.Black.toArgb()
        tela.drawRect(-borda * r, -borda * r, borda * r, borda * r, tinta)
    }

    companion object {
        @Volatile private var fonte: String? = null
        /** Vai para o diagnóstico. Vazio enquanto nenhum agente foi desenhado. */
        @Volatile var situacao = ""; private set
        private var descanso = 0L; private var media = 12f; private var quadros = 0

        fun criar(contexto: Context): Vidro? = try { Vidro(fonte ?: contexto.resources.openRawResource(R.raw.agente).bufferedReader().use { it.readText() }.also { fonte = it }).also { situacao = "detalhado" } }
            catch (recusa: IllegalArgumentException) { situacao = "simples, porque o aparelho recusou: " + recusa.message.orEmpty().take(300); null }

        /** Se a tela engasgar de verdade por um bom tempo, os agentes ficam no desenho simples por um minuto. */
        fun medir(ms: Float) {
            if (Sinais.lento || ms > 250) return
            media += (ms - media) * .04f; if (++quadros < 150) return
            if (media > 36f) { descanso = SystemClock.elapsedRealtime() + 60_000; quadros = 0; media = 12f; situacao = "simples por um minuto, para aliviar" }
        }
        fun pode() = (SystemClock.elapsedRealtime() >= descanso).also { if (it && situacao.startsWith("simples por")) situacao = "detalhado" }
    }
}
