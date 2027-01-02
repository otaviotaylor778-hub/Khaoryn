package ai.kouran.pessoal.fora

import kotlinx.coroutines.flow.first
import ai.kouran.pessoal.conversa.Ajudante
import ai.kouran.pessoal.acao.Gatilho
import kotlinx.coroutines.flow.combine
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.acao.Corpinho
import ai.kouran.pessoal.acao.Virar
import ai.kouran.pessoal.Painel
import ai.kouran.pessoal.R
import ai.kouran.pessoal.TelaPrincipal
import ai.kouran.pessoal.nucleo.NucleoView
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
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
    private var traco: Tracinho? = null
    private var janela: ComposeView? = null
    private var dono: Dono? = null
    private lateinit var ondeJanela: WindowManager.LayoutParams
    private var porVoz = false
    private var some: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "desligar") { app.guardado.flutuante = false; ficou = false; fechar() }
        avisar()
        if (!Settings.canDrawOverlays(this) || !app.guardado.flutuante && !ficou && intent?.action != "janela" && janela == null) { stopSelf(); return START_NOT_STICKY }
        vivo = this
        if (intent?.action == "janela") abrir(intent.getBooleanExtra("voz", false), intent.getBooleanExtra("opcoes", false))
        arrumar()
        return START_STICKY
    }

    private fun avisar() {
        val aviso = Presenca.aviso(this)
        if (Build.VERSION.SDK_INT >= 34) startForeground(Presenca.NUMERO, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(Presenca.NUMERO, aviso)
    }

    // ---- A bolinha

    /** Põe, tira e redimensiona a bolinha conforme os ajustes. */
    private fun arrumar() {
        val quer = (app.guardado.flutuante && !app.guardado.soQuandoChamar || ficou) && !escondida && janela == null && !appAberto && !recolhida
        val lado = dp(app.guardado.bolha)
        if (quer && app.guardado.tracinho) { bolha?.visibility = View.GONE; (traco ?: Tracinho(this, janelas, app.guardado, { doTraco(it) }) { abrir(voz = false, opcoes = true) }.also { if (it.entrar()) traco = it }).mostrar(true); return }
        traco?.mostrar(false)
        if (!quer) { bolha?.visibility = View.GONE; balao.tirar(); return }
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
        var toque: Job? = null
        fun tocado() { Olho.guardarTela(); app.cerebro.retomar(); abrir(voz = false, opcoes = false) }
        // Só espera o segundo toque quando o dono criou uma função para ele.
        nova.setOnClickListener {
            if (ai.kouran.pessoal.acao.Regras.da(app.guardado.regras, Gatilho.TOQUE_DUPLO).isEmpty()) tocado()
            else if (toque?.isActive == true) { toque?.cancel(); app.aconteceu(Gatilho.TOQUE_DUPLO) } else toque = linha.launch { delay(320); tocado() }
        }
        nova.setOnLongClickListener { abrir(voz = false, opcoes = true); true }
        try { janelas.addView(nova, ondeBolha) } catch (_: WindowManager.BadTokenException) { stopSelf(); return }
        bolha = nova
        linha.launch { combine(app.cerebro.tela, Escuta.estado, recado) { t, o, r -> Triple(t, o, r) }.collect { (t, o, r) ->
            nova.mudar(if (o == Ouvindo.PEDIDO || o == Ouvindo.CONVERSANDO) Estado.OUVINDO else if (o == Ouvindo.ENTENDENDO && !t.ocupado) Estado.PENSANDO else t.estado)
            if (!presente()) return@collect
            // Uma pergunta ao dono precisa dos botões, e eles ficam na janela.
            if (t.pergunta != null) { abrir(voz = true, opcoes = false); return@collect }
            if (porVoz) balao.dizer(when { r.isNotEmpty() -> r; o == Ouvindo.PEDIDO -> "Pode falar, estou ouvindo."; o == Ouvindo.ENTENDENDO && !t.ocupado -> "Entendendo…"
                t.ocupado -> t.escrevendo?.takeIf { it.isNotBlank() } ?: t.etapa.ifEmpty { "Pensando…" }; o == Ouvindo.CONVERSANDO || app.voz.falante.falando.value != 0L -> t.aviso?.texto ?: t.mensagens.lastOrNull()?.takeIf { it.papel == "assistant" && System.currentTimeMillis() - it.quando < 40_000 }?.texto.orEmpty(); else -> t.aviso?.texto.orEmpty() }, ondeBolha)
        } }
    }

    /** Puxou o tracinho: a janela nasce do mesmo lado, na altura do dedo. */
    private fun doTraco(y: Int) {
        Olho.guardarTela(); app.cerebro.retomar()
        val t = janelas.currentWindowMetrics.bounds; val g = app.guardado; val (l, a) = tamanho(if (g.janelaL == 0) dp(330) else g.janelaL, if (g.janelaA == 0) dp(430) else g.janelaA)
        g.janelaX = if (g.tracoNaEsquerda) dp(6) else t.width() - l - dp(6); g.janelaY = (y - a / 3).coerceIn(dp(30), maxOf(dp(30), t.height() - a - dp(30)))
        abrir(voz = false, opcoes = false)
    }

    /** O dono mandou ele mudar de forma. Devolve o que ficou, em palavras. */
    private fun virar(v: Virar): String {
        val g = app.guardado; val t = janelas.currentWindowMetrics.bounds
        val y = when { "alt" in v.altura || "cima" in v.altura || "topo" in v.altura -> t.height() / 8; "mei" in v.altura -> t.height() / 2; "baix" in v.altura -> t.height() * 3 / 4; else -> -1 }
        if (v.forma == Corpinho.SUMIDO) { escondida = true; ficou = false; fechar(); return "Sumi da tela. É só me chamar pelo nome, ou pelo app, que eu volto." }
        if (v.quieto != null) {
            g.quieto = v.quieto; Sinais.parado = g.quieto || g.nucleoParado; if (!Sinais.parado) bolha?.acordar(); traco?.invalidate()
            if (v.quieto && v.forma == null) { ficou = true; escondida = false; fechar() }
            if (v.forma == null && v.janela.isEmpty() && v.lado.isEmpty() && v.altura.isEmpty() && v.tamanho == 0) return if (v.quieto) "Fico parado e quieto aqui. É só pedir que eu obedeço." else "Voltei a me mexer."
        }
        if (v.forma == Corpinho.JANELA || v.forma == null && v.janela.isNotEmpty()) {
            val (l, a) = if (v.janela.startsWith("gran")) tamanho(t.width() - dp(16), t.height() * 7 / 10) else if (v.janela.startsWith("peq")) tamanho(dp(250), dp(300)) else tamanho(if (g.janelaL == 0) dp(330) else g.janelaL, if (g.janelaA == 0) dp(430) else g.janelaA)
            g.janelaL = l; g.janelaA = a; if (v.lado.startsWith("esq")) g.janelaX = dp(6) else if (v.lado.startsWith("dir")) g.janelaX = t.width() - l - dp(6) else if (g.janelaX + l > t.width()) g.janelaX = maxOf(0, t.width() - l - dp(8)); if (y >= 0) g.janelaY = y
            if (janela == null) abrir(porVoz, false) else mexer { it.width = l; it.height = a; it.x = maxOf(0, g.janelaX); if (y >= 0 || it.y + a > t.height()) it.y = (if (y >= 0) y else t.height() - a - dp(30)).coerceAtLeast(dp(24)) }
            return "Pronto, estou na janela" + (if (v.janela.startsWith("gran")) " grande." else if (v.janela.startsWith("peq")) " pequena." else ".")
        }
        g.flutuante = true; g.soQuandoChamar = false; escondida = false
        if (v.forma != null) g.tracinho = v.forma == Corpinho.TRACINHO
        if (g.tracinho) { if (v.lado.isNotEmpty()) g.tracoNaEsquerda = v.lado.startsWith("esq"); if (y >= 0) g.tracoY = y; traco?.let { it.sair() }; traco = null }
        else { if (v.tamanho > 0) g.bolha = v.tamanho; val l = dp(g.bolha); if (v.lado.isNotEmpty()) g.flutuanteX = if (v.lado.startsWith("esq")) -l / 8 else t.width() - l * 7 / 8; if (y >= 0) g.flutuanteY = y
            if (bolha != null) { ondeBolha.x = g.flutuanteX; ondeBolha.y = g.flutuanteY; runCatching { janelas.updateViewLayout(bolha, ondeBolha) } } }
        fechar()
        return if (g.tracinho) "Virei um tracinho na beirada ${if (g.tracoNaEsquerda) "esquerda" else "direita"}. Puxe para dentro que a janela abre, ou me chame." else "Agora sou só o núcleo. Toque em mim ou me chame quando precisar."
    }

    // ---- A janela livre

    private fun tamanho(l: Int, a: Int): Pair<Int, Int> { val t = janelas.currentWindowMetrics.bounds; return l.coerceIn(dp(200), t.width()) to a.coerceIn(dp(190), t.height() - dp(36)) }

    private fun abrir(voz: Boolean, opcoes: Boolean) {
        some?.cancel(); recolhida = false; escondida = false; balao.tirar()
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
        d.acordar(); janela = v; dono = d; janelaAberta = true; arrumar(); app.aconteceu(Gatilho.ABRIR)
    }

    private val acoes = AcoesDaJanela(
        mover = { x, y -> mexer { it.x = x; it.y = y.coerceAtLeast(0) } }, lugar = { ondeJanela.x to ondeJanela.y }, medida = { ondeJanela.width to ondeJanela.height },
        esticar = { l, a -> val (nl, na) = tamanho(l, a); mexer { it.width = nl; it.height = na } },
        // Pelo canto esquerdo, a beirada direita fica parada.
        esticarEsquerda = { l, a -> val (nl, na) = tamanho(l, a); mexer { it.x += it.width - nl; it.width = nl; it.height = na } },
        lembrar = ::lembrar, focar = ::focar, minimizar = { minimizar() }, fechar = { app.cerebro.parar(); app.voz.calar(); ficou = false; fechar() },
        esconder = { escondida = true; ficou = false; fechar() }, mudou = { arrumar() },
        abrirTela = { qual -> fechar(); startActivity(Intent(this, Painel::class.java).putExtra("seguir", true).putExtra("destino", qual.name).putExtra("passe", app.guardado.passe).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
        abrirApp = { acao -> fechar(); startActivity(Intent(this, TelaPrincipal::class.java).putExtra("seguir", true).putExtra("acao", acao).putExtra("passe", app.guardado.passe).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
    )

    private fun mexer(muda: (WindowManager.LayoutParams) -> Unit) { val j = janela ?: return; muda(ondeJanela); runCatching { janelas.updateViewLayout(j, ondeJanela) } }
    private fun lembrar() {
        val t = janelas.currentWindowMetrics.bounds
        // Levada até a beirada, ela volta ao formato que o dono escolheu, daquele lado e naquela altura.
        if (maxOf(-ondeJanela.x, ondeJanela.x + ondeJanela.width - t.width()) > ondeJanela.width * .3f) return encostar(ondeJanela.x < 0)
        // Sempre sobra um pedaço do cabeçalho para pegar de volta.
        mexer { it.x = it.x.coerceIn(-it.width + dp(90), t.width() - dp(90)); it.y = it.y.coerceIn(dp(24), t.height() - dp(90)) }
        app.guardado.run { janelaX = ondeJanela.x.coerceAtLeast(0); janelaY = ondeJanela.y; janelaL = ondeJanela.width; janelaA = ondeJanela.height }
    }

    private fun encostar(esquerda: Boolean) {
        val g = app.guardado; val t = janelas.currentWindowMetrics.bounds; val l = dp(g.bolha)
        g.tracoNaEsquerda = esquerda; g.tracoY = ondeJanela.y + ondeJanela.height / 4; traco?.sair(); traco = null
        g.flutuanteX = if (esquerda) -l / 8 else t.width() - l * 7 / 8; g.flutuanteY = ondeJanela.y.coerceIn(0, t.height() - l * 2)
        if (bolha != null) { ondeBolha.x = g.flutuanteX; ondeBolha.y = g.flutuanteY; runCatching { janelas.updateViewLayout(bolha, ondeBolha) } }
        minimizar(); app.aconteceu(Gatilho.BEIRADA)
    }

    // ---- Os agentes, cada um na sua janela
    private val popups = LinkedHashMap<Long, PopupDeAgente>()
    private fun chamar(a: Ajudante, pedido: String) {
        val p = popups.getOrPut(a.id) { PopupDeAgente(this, janelas, app, a, linha, popups.size) { popups.remove(a.id); agentes.value = popups.values.map { it.agente }; if (popups.isEmpty() && janela == null && !app.guardado.flutuante && !ficou) stopSelf() } }
        agentes.value = popups.values.map { it.agente }
        p.abrir(); if (appAberto) p.guardar(true)
        if (pedido.isNotBlank()) linha.launch { p.cerebro.tela.first { it.conversa != 0L && !it.ocupado }; p.cerebro.enviar(pedido); if (app.guardado.leitura != ai.kouran.pessoal.voz.Leitura.NUNCA) app.voz.acompanhar(p.cerebro) }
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

    /** A janela sai e o núcleo fica, vivo e pronto para o toque, mesmo para quem escolheu vê-lo só quando chama. */
    private fun minimizar() { ficou = true; escondida = false; fechar() }
    /** Só o núcleo está à vista. */
    private fun presente() = janela == null && bolha?.visibility == View.VISIBLE

    private val balao by lazy { Balao(this, janelas) { abrir(voz = false, opcoes = false) } }

    private fun fechar() {
        val havia = janela != null
        some?.cancel(); recado.value = ""
        janela?.let { runCatching { janelas.removeView(it) } }; dono?.acabar(); janela = null; dono = null; janelaAberta = false; recolhida = false; antesDoTeclado = -1
        if (app.guardado.flutuante || ficou || popups.isNotEmpty()) arrumar() else stopSelf()
        if (havia && !appAberto) app.aconteceu(Gatilho.FECHAR)
    }

    override fun onDestroy() { vivo = null; popups.values.toList().forEach { it.fechar() }; linha.cancel(); balao.tirar(); traco?.sair(); traco = null; bolha?.let { runCatching { janelas.removeView(it) } }; janela?.let { runCatching { janelas.removeView(it) } }; dono?.acabar(); bolha = null; janela = null; janelaAberta = false; super.onDestroy() }

    companion object {
        internal const val SOLTA = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        @SuppressLint("StaticFieldLeak") private var vivo: NucleoFlutuante? = null
        /** Guardada até o próximo chamado, sem desligar nada. */
        private var escondida = false
        private var recolhida = false
        /** A janela foi minimizada: o núcleo continua na tela até o dono mandar sair. */
        private var ficou = false
        /** Ele está à vista fora do app, com a janela ou só com o núcleo. */
        val emCena get() = janelaAberta || ficou && !escondida || vivo?.run { porVoz && presente() } == true
        /** O dono ligou a bolinha ou o tracinho nos ajustes: nada de antes pode continuar escondendo. */
        fun aparecer(c: Context) { (c.applicationContext as Kouran).guardado.soQuandoChamar = false; escondida = false; ligar(c) }
        /** Foi dispensado: sai da tela inteiro e volta quando for chamado. */
        fun irEmbora() { ficou = false; escondida = true; vivo?.run { porVoz = false; popups.values.toList().forEach { it.fechar() }; fechar() } }
        /** Os agentes que estão com janela ou ícone na tela. */
        val agentes = MutableStateFlow<List<Ajudante>>(emptyList())
        fun cerebroDoAgente(id: Long) = vivo?.popups?.get(id)?.cerebro
        /** Chama um agente para fora. O pedido, quando há, já vai para ele. */
        suspend fun chamarAgente(c: Context, a: Ajudante, pedido: String): Boolean {
            if (!Settings.canDrawOverlays(c)) return false
            if (vivo == null) { ficou = true; iniciar(c, Intent(c, NucleoFlutuante::class.java)); kotlinx.coroutines.withTimeoutOrNull(3_000) { while (vivo == null) delay(50) } }
            val v = vivo ?: return false; v.chamar(a, pedido); return true
        }
        /** Pedido feito com ele flutuando: o agente vem para fora também. Com o app na tela inteira, entra na conversa como sempre. */
        fun agentesEmJanela(c: Context, quais: List<Ajudante>, texto: String): Boolean {
            val v = vivo; if (v == null || appAberto || !Settings.canDrawOverlays(c)) return false
            val resto = ai.kouran.pessoal.conversa.Ajudantes.resto(quais, texto); quais.forEach { v.chamar(it, resto) }; return true
        }
        fun abrirTela(c: Context, qual: ai.kouran.pessoal.Destino, agente: Long) = c.startActivity(Intent(c, Painel::class.java).putExtra("seguir", true).putExtra("destino", qual.name).putExtra("agente", agente).putExtra("passe", (c.applicationContext as Kouran).guardado.passe).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        var janelaAberta = false
            private set
        val opcoesAbertas = MutableStateFlow(false)
        val recado = MutableStateFlow("")
        /** Com o Khaoryn na tela inteira, nada flutua por cima dele. */
        var appAberto = false
            set(sim) { field = sim; if (sim) escondida = false; vivo?.run { if (sim) balao.tirar(); popups.values.forEach { it.guardar(sim) }; if (sim && janela != null) fechar() else arrumar() } }

        fun ligar(contexto: Context) { if ((contexto.applicationContext as Kouran).guardado.flutuante && Settings.canDrawOverlays(contexto)) iniciar(contexto, Intent(contexto, NucleoFlutuante::class.java)) }
        private fun iniciar(contexto: Context, ir: Intent) { try { contexto.startForegroundService(ir) } catch (_: IllegalStateException) { } }
        fun desligar(contexto: Context) { contexto.stopService(Intent(contexto, NucleoFlutuante::class.java)) }
        fun abrirJanela(contexto: Context, porVoz: Boolean) {
            if (!Settings.canDrawOverlays(contexto)) return
            vivo?.let {
                // Só com o núcleo na tela, ele atende dali mesmo, pela voz e com um balão.
                if (porVoz && it.presente()) { it.some?.cancel(); it.porVoz = true; recado.value = ""; it.balao.dizer("Pode falar, estou ouvindo.", it.ondeBolha) } else it.abrir(porVoz, false)
                return
            }
            iniciar(contexto, Intent(contexto, NucleoFlutuante::class.java).setAction("janela").putExtra("voz", porVoz))
        }
        /** Quando ele mudou de forma pela última vez: fechar a janela a pedido não é uma resposta que o dono perdeu. */
        @Volatile var mudouEm = 0L; private set
        suspend fun virar(c: Context, v: Virar): String {
            if (!Settings.canDrawOverlays(c)) return "Para eu aparecer por cima dos outros apps, ligue o Núcleo flutuante em Configurações, Fora do app, e permita “Aparecer sobre outros apps”."
            mudouEm = android.os.SystemClock.elapsedRealtime(); val g = (c.applicationContext as Kouran).guardado
            if (vivo == null) { if (v.forma == Corpinho.SUMIDO) { escondida = true; ficou = false; return "Já estou fora da tela." }; if (v.quieto != null && v.forma == null) ficou = true else g.flutuante = true; iniciar(c, Intent(c, NucleoFlutuante::class.java)); kotlinx.coroutines.withTimeoutOrNull(3_000) { while (vivo == null) delay(50) } }
            return vivo?.virar(v) ?: "O Android não deixou eu aparecer agora. Abra o app uma vez e peça de novo."
        }
        val chamadaPelaVoz get() = vivo?.run { porVoz && (janela != null || presente()) } == true
        /** Enquanto ele mexe no app de baixo, a janela sai da frente. Devolve se ela estava aberta. */
        fun recolher(): Boolean { val v = vivo ?: return false; val j = v.janela ?: return false; recolhida = true; v.focar(false); j.visibility = View.GONE; return true }
        fun voltarJanela(): Boolean { val v = vivo ?: return false; val j = v.janela ?: return false; recolhida = false; j.visibility = View.VISIBLE; return true }
        /** Ninguém disse nada. Se a janela veio pela voz, ela sai e o núcleo fica esperando. */
        fun descansar() { val v = vivo ?: return; if (v.porVoz && (v.janela != null || v.presente())) { v.some?.cancel(); v.some = v.linha.launch { delay(2_000); if (!v.app.cerebro.tela.value.ocupado && v.app.voz.falante.falando.value == 0L) { v.porVoz = false; v.balao.tirar(); if (v.janela != null) v.minimizar() } } } }
        fun mexeu() { vivo?.run { some?.cancel(); porVoz = false } }
    }
}

/** Uma janela fora de uma tela não tem quem diga se está viva. Este é o dono dela. */
internal class Dono : SavedStateRegistryOwner {
    private val vida = LifecycleRegistry(this); private val guarda = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = vida
    override val savedStateRegistry: SavedStateRegistry get() = guarda.savedStateRegistry
    init { guarda.performRestore(null) }
    fun acordar() { vida.currentState = Lifecycle.State.RESUMED }
    fun acabar() { vida.currentState = Lifecycle.State.DESTROYED }
}
