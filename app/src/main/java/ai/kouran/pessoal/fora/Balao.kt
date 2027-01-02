package ai.kouran.pessoal.fora

import ai.kouran.pessoal.tela.Cores
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb

/** O que ele diz quando só o núcleo está na tela: um balão ao lado dele. Tocar abre a janela. */
@SuppressLint("ViewConstructor")
class Balao(private val c: Context, private val janelas: WindowManager, private val tocou: () -> Unit) {
    private var vista: TextView? = null
    private lateinit var onde: WindowManager.LayoutParams
    private fun dp(n: Int) = (n * c.resources.displayMetrics.density).toInt()

    fun dizer(texto: String, nucleo: WindowManager.LayoutParams) {
        val limpo = texto.replace(Regex("[*#`_]+"), "").trim()
        if (limpo.isEmpty()) return tirar()
        val t = janelas.currentWindowMetrics.bounds; val largo = (t.width() * .68f).toInt(); val naEsquerda = nucleo.x + nucleo.width / 2 < t.width() / 2
        val v = vista ?: TextView(c).apply {
            setTextColor(Cores.branco.toArgb()); textSize = 15f; setLineSpacing(0f, 1.15f); setPadding(dp(14), dp(10), dp(14), dp(10)); maxLines = 7; ellipsize = TextUtils.TruncateAt.START; maxWidth = largo
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Cores.cartaoAlto.copy(alpha = .96f).toArgb()); setStroke(dp(1), Cores.violeta.toArgb()) }
            setOnClickListener { tocou() }
        }
        // Mostra o fim do que está sendo dito, que é a parte nova.
        v.text = if (limpo.length > 260) "…" + limpo.takeLast(260).substringAfter(' ') else limpo; v.contentDescription = "Balão do Khaoryn: ${v.text}"
        val lado = if (naEsquerda) Gravity.START else Gravity.END
        val x = if (naEsquerda) nucleo.x + nucleo.width + dp(6) else t.width() - nucleo.x + dp(6); val y = (nucleo.y + nucleo.height / 4).coerceIn(dp(30), t.height() - dp(220))
        if (vista == null) {
            onde = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT)
            onde.gravity = Gravity.TOP or lado; onde.x = x.coerceAtLeast(0); onde.y = y
            try { janelas.addView(v, onde); vista = v } catch (_: WindowManager.BadTokenException) { }
        } else if (onde.x != x.coerceAtLeast(0) || onde.y != y || onde.gravity != (Gravity.TOP or lado)) { onde.gravity = Gravity.TOP or lado; onde.x = x.coerceAtLeast(0); onde.y = y; runCatching { janelas.updateViewLayout(v, onde) } }
    }
    fun tirar() { vista?.let { runCatching { janelas.removeView(it) } }; vista = null }
}
