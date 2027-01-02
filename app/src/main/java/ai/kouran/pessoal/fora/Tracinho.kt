package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Guardado
import ai.kouran.pessoal.tela.Cores
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

/**
 * O tracinho na beirada, como o do Game Turbo: fino, quase invisível, e puxado para dentro abre a janela. A área do dedo é maior que o desenho.
 * Parado, ele não redesenha nada. Arrastar para cima ou para baixo muda a altura; segurar mostra as opções.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class Tracinho(c: Context, private val janelas: WindowManager, private val g: Guardado, private val puxou: (Int) -> Unit, private val segurou: () -> Unit) : View(c) {
    private fun dp(n: Float) = n * resources.displayMetrics.density
    private val onde = WindowManager.LayoutParams(dp(30f).toInt(), dp(92f).toInt(), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
    private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
    /** 0 parado, 1 puxado até abrir. {@code dedo} é 0 solto e 1 com o dedo nele. */
    private var puxado = 0f; private var dedo = 0f
    private var volta: ValueAnimator? = null; private var toque: ValueAnimator? = null

    private fun soltar() { volta?.cancel(); volta = ValueAnimator.ofFloat(puxado, 0f).apply { duration = 260; interpolator = OvershootInterpolator(1.6f); addUpdateListener { puxado = it.animatedValue as Float; invalidate() }; start() }; acender(0f) }
    private fun acender(ate: Float) { toque?.cancel(); toque = ValueAnimator.ofFloat(dedo, ate).apply { duration = 140; addUpdateListener { dedo = it.animatedValue as Float; invalidate() }; start() } }

    init {
        contentDescription = "Tracinho do Khaoryn. Puxe para dentro para abrir a janela."
        val tela = janelas.currentWindowMetrics.bounds
        onde.gravity = Gravity.TOP or if (g.tracoNaEsquerda) Gravity.START else Gravity.END
        onde.y = (if (g.tracoY < 0) tela.height() / 5 else g.tracoY).coerceIn(0, maxOf(0, tela.height() - onde.height))
        // Em aparelhos com recorte, o desenho acompanha a beirada de verdade.
        onde.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        val folga = ViewConfiguration.get(c).scaledTouchSlop; var x0 = 0f; var y0 = 0f; var antes = 0; var modo = 0
        val segurar = Runnable { if (modo == 0) { modo = 3; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); segurou() } }
        setOnClickListener { puxou(onde.y + onde.height / 2) }
        setOnTouchListener { _, e ->
            val dentro = (e.rawX - x0) * if (g.tracoNaEsquerda) 1 else -1
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { volta?.cancel(); x0 = e.rawX; y0 = e.rawY; antes = onde.y; modo = 0; acender(1f); postDelayed(segurar, 480) }
                MotionEvent.ACTION_MOVE -> {
                    val sobe = e.rawY - y0
                    if (modo == 0 && (abs(sobe) > folga || abs(dentro) > folga)) { removeCallbacks(segurar); modo = if (abs(sobe) > abs(dentro)) 2 else 1 }
                    if (modo == 2) { onde.y = (antes + sobe.toInt()).coerceIn(0, janelas.currentWindowMetrics.bounds.height() - onde.height); runCatching { janelas.updateViewLayout(this, onde) } }
                    // Acompanha o dedo com resistência e abre assim que passa do ponto, sem esperar soltar.
                    if (modo == 1) { val d = (dentro / dp(34f)).coerceAtLeast(0f); puxado = d / (1 + d * .35f); invalidate(); if (d >= 1f) { modo = 3; performHapticFeedback(HapticFeedbackConstants.GESTURE_END); soltar(); puxou(onde.y + onde.height / 2) } }
                }
                MotionEvent.ACTION_UP -> { removeCallbacks(segurar); if (modo == 0) performClick() else if (modo == 1 && dentro > dp(16f)) puxou(onde.y + onde.height / 2) else if (modo == 2) g.tracoY = onde.y; soltar() }
                MotionEvent.ACTION_CANCEL -> { removeCallbacks(segurar); if (modo == 1 && dentro > dp(16f)) puxou(onde.y + onde.height / 2); soltar() }
            }
            true
        }
    }

    /** O gesto de voltar do Android também nasce na beirada: aqui ele cede a vez. */
    override fun onLayout(mudou: Boolean, e: Int, c: Int, d: Int, b: Int) { super.onLayout(mudou, e, c, d, b); systemGestureExclusionRects = listOf(Rect(0, 0, width, height)) }

    override fun onDraw(tela: Canvas) {
        val p = puxado.coerceIn(0f, 1f); val largo = dp(3f) + dp(1f) * dedo + dp(5f) * p; val alto = dp(44f) + dp(4f) * dedo - dp(8f) * p
        val anda = dp(2.5f) + dp(14f) * puxado.coerceAtLeast(0f); val x = if (g.tracoNaEsquerda) anda else width - anda - largo; val y = (height - alto) / 2
        // Uma sombra leve faz ele aparecer tanto em fundo claro quanto em jogo escuro.
        tinta.shader = null; tinta.color = 0x40000000; tela.drawRoundRect(x - dp(.8f), y - dp(.8f), x + largo + dp(.8f), y + alto + dp(.8f), largo, largo, tinta)
        tinta.color = -1; tinta.alpha = (150 + 105 * maxOf(dedo, p)).toInt()
        tinta.shader = LinearGradient(0f, y, 0f, y + alto, intArrayOf(Cores.lavanda.toArgb(), Cores.violeta.toArgb(), Cores.roxo.toArgb()), null, Shader.TileMode.CLAMP)
        tela.drawRoundRect(x, y, x + largo, y + alto, largo / 2, largo / 2, tinta)
    }

    fun entrar() = try { janelas.addView(this, onde); true } catch (_: WindowManager.BadTokenException) { false }
    fun mostrar(sim: Boolean) { visibility = if (sim) VISIBLE else GONE }
    fun sair() { volta?.cancel(); toque?.cancel(); runCatching { janelas.removeView(this) } }
}
