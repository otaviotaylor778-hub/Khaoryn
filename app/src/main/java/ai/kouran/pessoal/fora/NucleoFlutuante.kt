package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.Painel
import ai.kouran.pessoal.R
import ai.kouran.pessoal.TelaPrincipal
import ai.kouran.pessoal.nucleo.NucleoView
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/** O Khaoryn por cima dos outros apps: uma bolinha viva que abre uma janela livre, de mover e esticar. Só existe depois que o dono liga e o Android autoriza. */
class NucleoFlutuante : Service() {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as Kouran
    private val janelas by lazy { getSystemService(WindowManager::class.java) }
    private val densidade get() = resources.displayMetrics.density
    private fun dp(n: Int) = (n * densidade).toInt()

    private var bolha: NucleoView? = null
    private lateinit var ondeBolha: WindowManager.LayoutParams
    private var janela: ComposeView? = null
    private var dono: Dono? = null
    private lateinit var ondeJanela: WindowManager.LayoutParams
    private var porVoz = false
    private var some: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "desligar") { app.guardado.flutuante = false; fechar() }
        avisar()
        if (!Settings.canDrawOverlays(this) || !app.guardado.flutuante && intent?.action != "janela" && janela == null) { stopSelf(); return START_NOT_STICKY }
        vivo = this
        if (intent?.action == "janela") abrir(intent.getBooleanExtra("voz", false), intent.getBooleanExtra("opcoes", false))
        arrumar()
        return START_STICKY
    }

    private fun avisar() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("flutuante", "Núcleo flutuante", NotificationManager.IMPORTANCE_MIN))
        val desligar = PendingIntent.getService(this, 1, Intent(this, NucleoFlutuante::class.java).setAction("desligar"), PendingIntent.FLAG_IMMUTABLE)
        val abrir = PendingIntent.getService(this, 2, Intent(this, NucleoFlutuante::class.java).setAction("janela"), PendingIntent.FLAG_IMMUTABLE)
        val aviso = Notification.Builder(this, "flutuante").setSmallIcon(R.drawable.ic_aviso).setContentTitle("Khaoryn por perto").setContentText("Toque para abrir a janela").setContentIntent(abrir)
            .addAction(Notification.Action.Builder(null as Icon?, "Desligar", desligar).build()).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(7, aviso)
    }

    // ---- A bolinha

    /** Põe, tira e redimensiona a bolinha conforme os ajustes. */
    private fun arrumar() {
        val quer = app.guardado.flutuante && !app.guardado.soQuandoChamar && !escondida && janela == null && !appAberto && !recolhida
        val lado = dp(app.guardado.bolha)
        if (!quer) { bolha?.visibility = View.GONE; return }
        if (bolha == null) porBolha(lado)
        bolha?.visibility = View.VISIBLE
        if (bolha != null && ondeBolha.width != lado) { ondeBolha.width = lado; ondeBolha.height = lado; runCatching { janelas.updateViewLayout(bolha, ondeBolha) } }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun porBolha(lado: Int) {
        ondeBolha = WindowManager.LayoutParams(lado, lado, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
            .apply { gravity = Gravity.TOP or Gravity.START; x = app.guardado.flutuanteX; y = app.guardado.flutuanteY }
        val nova = NucleoView(this, true)
        nova.contentDescription = "Núcleo do Khaoryn. Toque para abrir a janela, segure para ver as opções."
        val folga = ViewConfiguration.get(this).scaledTouchSlop
        var dx = 0f; var dy = 0f; var x0 = 0; var y0 = 0; var arrastou = false; var segurou = false
        val segurar = Runnable { if (!arrastou) { segurou = true; nova.performLongClick() } }
        nova.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; x0 = ondeBolha.x; y0 = ondeBolha.y; arrastou = false; segurou = false; nova.postDelayed(segurar, 450) }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - dx) > folga || abs(e.rawY - dy) > folga) { arrastou = true; nova.removeCallbacks(segurar) }
                    if (arrastou && !segurou) { ondeBolha.x = x0 + (e.rawX - dx).toInt(); ondeBolha.y = (y0 + (e.rawY - dy).toInt()).coerceAtLeast(0); janelas.updateViewLayout(nova, ondeBolha) }
                }
                MotionEvent.ACTION_CANCEL -> nova.removeCallbacks(segurar)
                MotionEvent.ACTION_UP -> {
                    nova.removeCallbacks(segurar)
                    if (!arrastou && !segurou) nova.performClick() else if (arrastou) {
                        // Encosta na borda mais perto, para não cobrir o que a pessoa lê.
                        val tela = janelas.currentWindowMetrics.bounds; val l = ondeBolha.width
                        ondeBolha.x = if (ondeBolha.x + l / 2 < tela.width() / 2) -l / 8 else tela.width() - l * 7 / 8
                        ondeBolha.y = ondeBolha.y.coerceIn(0, tela.height() - l * 2)
                        janelas.updateViewLayout(nova, ondeBolha); app.guardado.flutuanteX = ondeBolha.x; app.guardado.flutuanteY = ondeBolha.y
                    }
                }
            }
            true
        }
        nova.setOnClickListener { Olho.guardarTela(); app.cerebro.nova(); abrir(voz = false, opcoes = false) }
        nova.setOnLongClickListener { abrir(voz = false, opcoes = true); true }
        try { janelas.addView(nova, ondeBolha) } catch (_: WindowManager.BadTokenException) { stopSelf(); return }
        bolha = nova
        linha.launch { app.cerebro.tela.collect { nova.mudar(it.estado) } }
    }

    // ---- A janela livre

    /** Uma janela fora de uma tela não tem quem diga se está viva. Este é o dono dela. */
    private class Dono : SavedStateRegistryOwner {
        private val vida = LifecycleRegistry(this); private val guarda = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = vida
        override val savedStateRegistry: SavedStateRegistry get() = guarda.savedStateRegistry
        init { guarda.performRestore(null) }
        fun acordar() { vida.currentState = Lifecycle.State.RESUMED }
        fun acabar() { vida.currentState = Lifecycle.State.DESTROYED }
    }

    private fun tamanho(l: Int, a: Int): Pair<Int, Int> { val t = janelas.currentWindowMetrics.bounds; return l.coerceIn(dp(200), t.width()) to a.coerceIn(dp(190), t.height() - dp(36)) }

    private fun abrir(voz: Boolean, opcoes: Boolean) {
        some?.cancel(); recolhida = false; escondida = false
        porVoz = voz
        opcoesAbertas.value = opcoes
        janela?.let { it.visibility = View.VISIBLE; return }
        app.modelos.abrir()
        val g = app.guardado; val t = janelas.currentWindowMetrics.bounds
        val (l, a) = tamanho(if (g.janelaL == 0) dp(330) else g.janelaL, if (g.janelaA == 0) dp(430) else g.janelaA)
        ondeJanela = WindowManager.LayoutParams(l, a, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, SOLTA, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START; x = if (g.janelaX < 0) t.width() - l - dp(8) else g.janelaX.coerceIn(0, maxOf(0, t.width() - l)); y = if (g.janelaY < 0) dp(90) else g.janelaY.coerceIn(dp(24), maxOf(dp(24), t.height() - a))
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        }
        val d = Dono(); val v = ComposeView(ContextThemeWrapper(this, R.style.Tema))
        v.setViewTreeLifecycleOwner(d); v.setViewTreeSavedStateRegistryOwner(d)
        v.setContent { JanelaLivre(app, acoes) }
        v.setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) focar(false); false }
        try { janelas.addView(v, ondeJanela) } catch (_: WindowManager.BadTokenException) { return }
        d.acordar(); janela = v; dono = d; janelaAberta = true; arrumar()
    }

    private val acoes = AcoesDaJanela(
        mover = { x, y -> mexer { it.x = x; it.y = y.coerceAtLeast(0) } }, lugar = { ondeJanela.x to ondeJanela.y }, medida = { ondeJanela.width to ondeJanela.height },
        esticar = { l, a -> val (nl, na) = tamanho(l, a); mexer { it.width = nl; it.height = na } },
        // Pelo canto esquerdo, a beirada direita fica parada.
        esticarEsquerda = { l, a -> val (nl, na) = tamanho(l, a); mexer { it.x += it.width - nl; it.width = nl; it.height = na } },
        lembrar = ::lembrar, focar = ::focar, minimizar = { fechar() }, fechar = { app.cerebro.parar(); app.voz.calar(); fechar() },
        esconder = { escondida = true; fechar() }, mudou = { arrumar() },
        abrirTela = { qual -> fechar(); startActivity(Intent(this, Painel::class.java).putExtra("seguir", true).putExtra("destino", qual.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
        abrirApp = { acao -> fechar(); startActivity(Intent(this, TelaPrincipal::class.java).putExtra("seguir", true).putExtra("acao", acao).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
    )

    private fun mexer(muda: (WindowManager.LayoutParams) -> Unit) { val j = janela ?: return; muda(ondeJanela); runCatching { janelas.updateViewLayout(j, ondeJanela) } }
    private fun lembrar() {
        val t = janelas.currentWindowMetrics.bounds
        // Sempre sobra um pedaço do cabeçalho para pegar de volta.
        mexer { it.x = it.x.coerceIn(-it.width + dp(90), t.width() - dp(90)); it.y = it.y.coerceIn(dp(24), t.height() - dp(90)) }
        app.guardado.run { janelaX = ondeJanela.x.coerceAtLeast(0); janelaY = ondeJanela.y; janelaL = ondeJanela.width; janelaA = ondeJanela.height }
    }

    private var antesDoTeclado = -1
    /** Para escrever, a janela precisa receber o teclado. Fora isso, o app de baixo continua mandando. */
    private fun focar(sim: Boolean) {
        val focada = ondeJanela.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0
        if (focada == sim) return
        mexer {
            it.flags = if (sim) SOLTA and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv() else SOLTA
            // O teclado cobre a metade de baixo: a janela sobe enquanto a pessoa escreve e volta depois.
            val meio = janelas.currentWindowMetrics.bounds.height() / 2
            if (sim && it.y + it.height > meio) { antesDoTeclado = it.y; it.y = (meio - it.height).coerceAtLeast(dp(30)) } else if (!sim && antesDoTeclado >= 0) { it.y = antesDoTeclado; antesDoTeclado = -1 }
        }
    }

    private fun fechar() {
        some?.cancel(); recado.value = ""
        janela?.let { runCatching { janelas.removeView(it) } }; dono?.acabar(); janela = null; dono = null; janelaAberta = false; recolhida = false; antesDoTeclado = -1
        if (app.guardado.flutuante) arrumar() else stopSelf()
    }

    override fun onDestroy() { vivo = null; linha.cancel(); bolha?.let { runCatching { janelas.removeView(it) } }; janela?.let { runCatching { janelas.removeView(it) } }; dono?.acabar(); bolha = null; janela = null; janelaAberta = false; super.onDestroy() }

    companion object {
        private const val SOLTA = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        @SuppressLint("StaticFieldLeak") private var vivo: NucleoFlutuante? = null
        /** Guardada até o próximo chamado, sem desligar nada. */
        private var escondida = false
        private var recolhida = false
        var janelaAberta = false
            private set
        val opcoesAbertas = MutableStateFlow(false)
        val recado = MutableStateFlow("")
        /** Com o Khaoryn na tela inteira, nada flutua por cima dele. */
        var appAberto = false
            set(sim) { field = sim; vivo?.run { if (sim && janela != null) fechar() else arrumar() } }

        fun ligar(contexto: Context) { if ((contexto.applicationContext as Kouran).guardado.flutuante && Settings.canDrawOverlays(contexto)) iniciar(contexto, Intent(contexto, NucleoFlutuante::class.java)) }
        private fun iniciar(contexto: Context, ir: Intent) { try { contexto.startForegroundService(ir) } catch (_: IllegalStateException) { } }
        fun desligar(contexto: Context) { contexto.stopService(Intent(contexto, NucleoFlutuante::class.java)) }
        fun abrirJanela(contexto: Context, porVoz: Boolean) {
            if (!Settings.canDrawOverlays(contexto)) return
            vivo?.let { it.abrir(porVoz, false); return }
            iniciar(contexto, Intent(contexto, NucleoFlutuante::class.java).setAction("janela").putExtra("voz", porVoz))
        }
        val chamadaPelaVoz get() = vivo?.run { porVoz && janela != null } == true
        fun fecharJanela() { vivo?.fechar() }
        /** Enquanto ele mexe no app de baixo, a janela sai da frente. Devolve se ela estava aberta. */
        fun recolher(): Boolean { val v = vivo ?: return false; val j = v.janela ?: return false; recolhida = true; v.focar(false); j.visibility = View.GONE; return true }
        fun voltarJanela(): Boolean { val v = vivo ?: return false; val j = v.janela ?: return false; recolhida = false; j.visibility = View.VISIBLE; return true }
        /** Ninguém disse nada. Se ela veio pela voz, vai embora sozinha. */
        fun descansar() { val v = vivo ?: return; if (v.porVoz && v.janela != null) { v.some?.cancel(); v.some = v.linha.launch { delay(2_000); if (!v.app.cerebro.tela.value.ocupado && v.app.voz.falante.falando.value == 0L) v.fechar() } } }
        fun mexeu() { vivo?.run { some?.cancel(); porVoz = false } }
    }
}
