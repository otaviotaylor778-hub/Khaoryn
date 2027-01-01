package ai.kouran.pessoal.nucleo

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14 as E
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.GLES30
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.MotionEvent
import android.view.TextureView
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.roundToInt

/**
 * O núcleo tem a própria linha de desenho e o próprio relógio. A tela pode estar ocupada que ele continua liso, e ele
 * não obedece à opção "animações desligadas" do Android: só para quando não está visível.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class NucleoView(contexto: Context, private val compacto: Boolean) : TextureView(contexto), TextureView.SurfaceTextureListener, Vivo {
    override val quem get() = 0L
    override val expressao get() = linha?.expressao ?: Expressao.SERENA
    private val pedidos = ConcurrentLinkedQueue<(Animacao) -> Unit>()
    private var linha: Linha? = null
    private var estado = Estado.REPOUSO
    var aoFalhar: (String) -> Unit = {}
    var aoTocar: () -> Unit = {}

    init {
        isOpaque = false
        surfaceTextureListener = this
        if (!compacto) setOnTouchListener { _, toque ->
            if (toque.actionMasked == MotionEvent.ACTION_DOWN) {
                val meio = minOf(width, height) / 2f
                val x = (toque.x - width / 2f) / meio
                val y = -(toque.y - height / 2f) / meio
                pedir { it.tocar(x, y) }
                aoTocar()
                performClick()
            }
            toque.actionMasked == MotionEvent.ACTION_DOWN
        }
    }

    override fun pedir(acao: (Animacao) -> Unit) { if (pedidos.size < 200) pedidos += acao }

    fun mudar(novo: Estado) {
        if (novo == estado) return
        estado = novo
        pedir { it.mudar(novo) }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        linha = Linha(surface, width, height).also { it.start(); it.comecar() }
    }
    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) { linha?.tamanho(width, height) }
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        linha?.parar()
        linha = null
        return false
    }

    override fun acordar() { linha?.visivel(false); linha?.visivel(true) }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        linha?.visivel(visibility == VISIBLE)
    }

    private inner class Linha(private val superficie: SurfaceTexture, private var largura: Int, private var altura: Int) : HandlerThread("nucleo"), Choreographer.FrameCallback {
        private lateinit var mao: Handler
        private val animacao = Animacao(compacto).also { it.mudar(estado) }
        val expressao get() = animacao.expressao
        private val nitidez = Nitidez(compacto)
        private val monitor = E.eglGetDisplay(E.EGL_DEFAULT_DISPLAY)
        private var tela = E.EGL_NO_SURFACE
        private var ambiente = E.EGL_NO_CONTEXT
        private var pintor: Pintor? = null
        private var antes = 0L
        private var ligada = true
        private var l = 0
        private var a = 0

        fun comecar() {
            mao = Handler(looper)
            mao.post {
                try { abrir(); Choreographer.getInstance().postFrameCallback(this) }
                catch (erro: RuntimeException) { val porque = erro.message ?: "placa gráfica indisponível"; post { aoFalhar(porque) } }
            }
        }

        fun tamanho(novaL: Int, novaA: Int) { mao.post { largura = novaL; altura = novaA; ajustar() } }

        fun visivel(sim: Boolean) { mao.post { if (sim && !ligada && pintor != null) { ligada = true; antes = 0; Choreographer.getInstance().postFrameCallback(this) } else if (!sim) ligada = false } }

        fun parar() { mao.post { ligada = false; Choreographer.getInstance().removeFrameCallback(this); fechar(); quitSafely() } }

        private var semPlaca = false

        private fun abrir() {
            val versao = IntArray(2)
            check(E.eglInitialize(monitor, versao, 0, versao, 1)) { "sem placa gráfica" }
            val achadas = arrayOfNulls<EGLConfig>(1); val quantas = IntArray(1)
            E.eglChooseConfig(monitor, intArrayOf(E.EGL_RED_SIZE, 8, E.EGL_GREEN_SIZE, 8, E.EGL_BLUE_SIZE, 8, E.EGL_ALPHA_SIZE, 8, E.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, E.EGL_NONE), 0, achadas, 0, 1, quantas, 0)
            check(quantas[0] > 0) { "sem OpenGL 3" }
            ambiente = E.eglCreateContext(monitor, achadas[0], E.EGL_NO_CONTEXT, intArrayOf(E.EGL_CONTEXT_CLIENT_VERSION, 3, E.EGL_NONE), 0)
            ajustarTampao()
            tela = E.eglCreateWindowSurface(monitor, achadas[0], superficie, intArrayOf(E.EGL_NONE), 0)
            check(E.eglMakeCurrent(monitor, tela, tela, ambiente)) { "OpenGL não abriu" }
            semPlaca = GLES30.glGetString(GLES30.GL_RENDERER).orEmpty().contains(Regex("swiftshader|llvmpipe|softpipe", RegexOption.IGNORE_CASE))
            if (semPlaca) Sinais.lento = true
            pintor = Pintor(context, if (compacto) 0 else 2)
        }

        private fun ajustarTampao() {
            val maior = maxOf(largura, altura).coerceAtLeast(1)
            val escala = minOf(nitidez.escala, (if (compacto) 260f else 1_080f) / maior)
            l = (largura * escala).roundToInt().coerceAtLeast(2); a = (altura * escala).roundToInt().coerceAtLeast(2)
            superficie.setDefaultBufferSize(l, a)
        }

        private fun ajustar() { ajustarTampao() }

        override fun doFrame(agora: Long) {
            if (!ligada) return
            // Só no Android emulado, que não tem placa gráfica. Em um celular de verdade o núcleo nunca descansa.
            if (Sinais.parado && antes != 0L) { ligada = false; return }
            if (semPlaca) Choreographer.getInstance().postFrameCallbackDelayed(this, 2_500) else Choreographer.getInstance().postFrameCallback(this)
            val passou = if (antes == 0L) 16_666_667L else agora - antes
            // Em tela de 90 ou 120 Hz, o repouso desenha um quadro sim, um não. O olho não percebe e a bateria agradece.
            val calmo = compacto || animacao.estado == Estado.REPOUSO && animacao.gesto == null
            if (antes != 0L && calmo && passou < 11_500_000L) return
            antes = agora
            while (true) (pedidos.poll() ?: break)(animacao)
            animacao.agito = Sinais.agito
            animacao.passo(passou / 1e9f)
            val inicio = System.nanoTime()
            pintor?.pintar(animacao, l, a, compacto)
            GLES30.glFlush()
            if (!E.eglSwapBuffers(monitor, tela)) { ligada = false; return }
            if (nitidez.medir(passou, System.nanoTime() - inicio)) ajustar()
            ultimaMedicao = nitidez.resumo()
        }

        private fun fechar() {
            pintor = null
            E.eglMakeCurrent(monitor, E.EGL_NO_SURFACE, E.EGL_NO_SURFACE, E.EGL_NO_CONTEXT)
            if (tela != E.EGL_NO_SURFACE) E.eglDestroySurface(monitor, tela)
            if (ambiente != E.EGL_NO_CONTEXT) E.eglDestroyContext(monitor, ambiente)
            superficie.release()
        }
    }

    companion object {
        /** Vai para o diagnóstico: quadros por segundo e nitidez do último núcleo desenhado. */
        @Volatile var ultimaMedicao = ""; private set
    }
}

/** Baixa a resolução antes de o movimento engasgar e volta devagar quando sobra folga. */
class Nitidez(private val compacto: Boolean) {
    private var nivel = if (compacto) 3 else 2
    private var media = 16.7f
    private var quadros = 0
    private var bons = 0
    val escala get() = ESCALAS[nivel]

    /** Tempo entre quadros e tempo gasto desenhando, em nanossegundos. Devolve true quando a resolução mudou. */
    fun medir(intervalo: Long, desenho: Long): Boolean {
        // Um quadro sozinho muito atrasado costuma ser o app voltando, não falta de força.
        media += (minOf(intervalo / 1e6f, 400f) - media) * .08f
        if (++quadros < 40) return false
        if (media > 21f && nivel > 0) { nivel--; quadros = 0; bons = 0; return true }
        if (media < 17.6f && desenho < 7_000_000L) bons++ else bons = 0
        if (bons > 600 && nivel < 3 && !compacto) { nivel++; quadros = 0; bons = 0; return true }
        return false
    }

    fun resumo() = "${(1000 / media).roundToInt()} quadros/s, nitidez ${nivel + 1} de 4" + if (compacto) " (pequeno)" else ""

    private companion object { val ESCALAS = floatArrayOf(.35f, .5f, .72f, 1f) }
}
