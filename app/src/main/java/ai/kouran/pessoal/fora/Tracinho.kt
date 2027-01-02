package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Guardado
import ai.kouran.pessoal.tela.Cores
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.sin

/**
 * O tracinho na beirada, como o do Game Turbo: quase não aparece, e puxado para dentro abre a janela. Arrastar para cima ou para baixo
 * muda a altura; segurar mostra as opções.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class Tracinho(c: Context, private val janelas: WindowManager, private val g: Guardado, private val puxou: (Int) -> Unit, private val segurou: () -> Unit) : View(c) {
    private fun dp(n: Float) = n * resources.displayMetrics.density
    private val onde = WindowManager.LayoutParams(dp(26f).toInt(), dp(118f).toInt(), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
    private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
    private var puxado = 0f

    init {
        contentDescription = "Tracinho do Khaoryn. Puxe para dentro para abrir a janela."
        val tela = janelas.currentWindowMetrics.bounds
        onde.gravity = Gravity.TOP or if (g.tracoNaEsquerda) Gravity.START else Gravity.END
        onde.y = (if (g.tracoY < 0) tela.height() / 5 else g.tracoY).coerceIn(0, tela.height() - onde.height)
        val folga = ViewConfiguration.get(c).scaledTouchSlop; var x0 = 0f; var y0 = 0f; var antes = 0; var modo = 0
        val segurar = Runnable { if (modo == 0) { modo = 3; segurou() } }
        setOnClickListener { puxou(onde.y + onde.height / 2) }
        setOnTouchListener { _, e ->
            val dentro = (e.rawX - x0) * if (g.tracoNaEsquerda) 1 else -1
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; antes = onde.y; modo = 0; postDelayed(segurar, 480) }
                MotionEvent.ACTION_MOVE -> {
                    val sobe = e.rawY - y0
                    if (modo == 0 && (abs(sobe) > folga || abs(dentro) > folga)) { removeCallbacks(segurar); modo = if (abs(sobe) > abs(dentro)) 2 else 1 }
                    if (modo == 2) { onde.y = (antes + sobe.toInt()).coerceIn(0, janelas.currentWindowMetrics.bounds.height() - onde.height); runCatching { janelas.updateViewLayout(this, onde) } }
                    if (modo == 1) { puxado = (dentro / dp(40f)).coerceIn(0f, 1f); invalidate() }
                }
                MotionEvent.ACTION_UP -> { removeCallbacks(segurar); if (modo == 0) performClick() else if (modo == 1 && dentro > dp(22f)) puxou(onde.y + onde.height / 2) else if (modo == 2) g.tracoY = onde.y; puxado = 0f; invalidate() }
                MotionEvent.ACTION_CANCEL -> { removeCallbacks(segurar); if (modo == 1 && dentro > dp(22f)) puxou(onde.y + onde.height / 2); puxado = 0f; invalidate() }
            }
            true
        }
    }

    /** O gesto de voltar do Android também nasce na beirada: aqui ele cede a vez. */
    override fun onLayout(mudou: Boolean, e: Int, c: Int, d: Int, b: Int) { super.onLayout(mudou, e, c, d, b); systemGestureExclusionRects = listOf(Rect(0, 0, width, height)) }

    override fun onDraw(tela: Canvas) {
        val t = (System.currentTimeMillis() % 100_000) / 1000f; val largo = dp(4.5f) + dp(7f) * puxado; val folga = dp(2f); val x = if (g.tracoNaEsquerda) folga else width - folga - largo; val y = dp(14f) - dp(6f) * puxado
        tinta.shader = null; tinta.color = Cores.roxo.toArgb(); tinta.alpha = (38 + 22 * sin(t * 1.6f)).toInt(); tela.drawRoundRect(x - dp(4f), y - dp(4f), x + largo + dp(4f), height - y + dp(4f), dp(9f), dp(9f), tinta)
        val corre = (sin(t * .9f) + 1) / 2
        tinta.alpha = 235; tinta.shader = LinearGradient(0f, y, 0f, height - y, intArrayOf(Cores.roxo.toArgb(), Cores.lavanda.toArgb(), Cores.violeta.toArgb()), floatArrayOf(0f, .15f + .7f * corre, 1f), Shader.TileMode.CLAMP)
        tela.drawRoundRect(x, y, x + largo, height - y, largo / 2, largo / 2, tinta)
        // Seis quadros por segundo bastam para ele parecer vivo, e a bateria nem sente.
        if (visibility == VISIBLE && !ai.kouran.pessoal.nucleo.Sinais.parado) postInvalidateDelayed(if (puxado > 0) 16 else 160)
    }

    fun entrar() = try { janelas.addView(this, onde); true } catch (_: WindowManager.BadTokenException) { false }
    fun mostrar(sim: Boolean) { visibility = if (sim) VISIBLE else GONE }
    fun sair() { runCatching { janelas.removeView(this) } }
}
