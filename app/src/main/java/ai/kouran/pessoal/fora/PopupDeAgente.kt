package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Destino
import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.R
import ai.kouran.pessoal.acao.Avisos
import ai.kouran.pessoal.conversa.Ajudante
import ai.kouran.pessoal.conversa.Cerebro
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.NucleoDeAgente
import ai.kouran.pessoal.tela.BotaoSolto
import ai.kouran.pessoal.tela.Cores
import ai.kouran.pessoal.tela.Icones
import ai.kouran.pessoal.tela.TemaKouran
import ai.kouran.pessoal.voz.Etapa
import ai.kouran.pessoal.voz.Leitura
import android.annotation.SuppressLint
import android.app.Service
import android.graphics.PixelFormat
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Um agente fora da janela do Khaoryn: tem a própria janela, a própria conversa e o próprio ícone. Só existe quando o dono pede ao Khaoryn,
 * e vai embora junto com ele.
 */
class PopupDeAgente(private val c: Service, private val janelas: WindowManager, private val app: Kouran, val agente: Ajudante, private val linha: CoroutineScope, ordem: Int, private val fechou: () -> Unit) {
    val cerebro: Cerebro = app.cerebroDe(agente)
    private fun dp(n: Int) = (n * c.resources.displayMetrics.density).toInt()
    private val tela get() = janelas.currentWindowMetrics.bounds
    private var janela: ComposeView? = null
    private var icone: ComposeView? = null
    private val donos = HashMap<View, Dono>()
    private val ondeJanela = WindowManager.LayoutParams(minOf(dp(310), tela.width() - dp(20)), dp(380), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, NucleoFlutuante.SOLTA, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.START; x = dp(10 + 14 * ordem); y = (tela.height() / 2 - dp(40) + dp(26) * ordem).coerceAtMost(maxOf(dp(30), tela.height() - dp(420))); softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING }
    private val ondeIcone = WindowManager.LayoutParams(dp(74), dp(74), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.START; x = 0; y = tela.height() / 3 + dp(84) * ordem }
    private var guardada = false
    private val vigia: Job = linha.launch {
        var antes = false
        cerebro.tela.collect { t ->
            // Com a janela dele fechada ou guardada, a resposta chega como mensagem de um contato.
            if (antes && !t.ocupado && (janela == null || guardada)) t.mensagens.lastOrNull()?.takeIf { it.papel == "assistant" }?.let { Avisos.conversa(c, agente.id, agente.nome, t.mensagens.takeLast(4), t.conversa) }
            antes = t.ocupado
        }
    }

    private fun vestir(v: ComposeView, onde: WindowManager.LayoutParams, conteudo: @Composable () -> Unit): Boolean {
        val d = Dono(); v.setViewTreeLifecycleOwner(d); v.setViewTreeSavedStateRegistryOwner(d); v.setContent(conteudo)
        try { janelas.addView(v, onde) } catch (_: WindowManager.BadTokenException) { return false }
        d.acordar(); donos[v] = d; return true
    }
    private fun tirar(v: View?) { if (v == null) return; runCatching { janelas.removeView(v) }; donos.remove(v)?.acabar() }

    fun abrir() {
        guardada = false
        janela?.let { it.visibility = View.VISIBLE; return }
        tirar(icone); icone = null
        val v = ComposeView(ContextThemeWrapper(c, R.style.Tema))
        @SuppressLint("ClickableViewAccessibility") v.setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) focar(false); false }
        if (vestir(v, ondeJanela) { JanelaDoAgente(app, agente, cerebro, acoes) }) janela = v
    }

    @SuppressLint("ClickableViewAccessibility")
    fun minimizar() {
        tirar(janela); janela = null
        if (icone != null) return
        val v = ComposeView(ContextThemeWrapper(c, R.style.Tema)); val folga = ViewConfiguration.get(c).scaledTouchSlop
        var dx = 0f; var dy = 0f; var x0 = 0; var y0 = 0; var andou = false
        v.contentDescription = "Núcleo de ${agente.nome}. Toque para abrir a janela dele."
        v.setOnClickListener { abrir() }
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; x0 = ondeIcone.x; y0 = ondeIcone.y; andou = false }
                MotionEvent.ACTION_MOVE -> { if (abs(e.rawX - dx) > folga || abs(e.rawY - dy) > folga) andou = true; if (andou) { ondeIcone.x = x0 + (e.rawX - dx).toInt(); ondeIcone.y = (y0 + (e.rawY - dy).toInt()).coerceAtLeast(0); runCatching { janelas.updateViewLayout(v, ondeIcone) } } }
                MotionEvent.ACTION_UP -> if (!andou) v.performClick() else { ondeIcone.x = if (ondeIcone.x + ondeIcone.width / 2 < tela.width() / 2) 0 else tela.width() - ondeIcone.width; runCatching { janelas.updateViewLayout(v, ondeIcone) } }
            }
            true
        }
        if (vestir(v, ondeIcone) { TemaKouran { val t by cerebro.tela.collectAsState(); NucleoDeAgente(app.formas.doAgente(agente.id), t.estado, Modifier.fillMaxSize(), agente.id, agente.nome) } }) icone = v
    }

    /** Com o app aberto na tela inteira, nada flutua por cima. */
    fun guardar(sim: Boolean) { guardada = sim; val como = if (sim) View.GONE else View.VISIBLE; janela?.visibility = como; icone?.visibility = como }
    fun girou() {
        val t = tela; mexer { it.width = minOf(it.width, t.width() - dp(12)); it.height = minOf(it.height, t.height() - dp(40)); it.x = it.x.coerceIn(0, maxOf(0, t.width() - it.width)); it.y = it.y.coerceIn(0, maxOf(0, t.height() - it.height)) }
        ondeIcone.x = if (ondeIcone.x <= 0) 0 else t.width() - ondeIcone.width; ondeIcone.y = ondeIcone.y.coerceIn(0, maxOf(0, t.height() - ondeIcone.height)); icone?.let { runCatching { janelas.updateViewLayout(it, ondeIcone) } }
    }
    val aberta get() = janela != null && !guardada

    fun fechar() { vigia.cancel(); cerebro.parar(); tirar(janela); tirar(icone); janela = null; icone = null; fechou() }

    private fun mexer(muda: (WindowManager.LayoutParams) -> Unit) { val j = janela ?: return; muda(ondeJanela); runCatching { janelas.updateViewLayout(j, ondeJanela) } }
    private fun medida(l: Int, a: Int) = l.coerceIn(dp(220), tela.width()) to a.coerceIn(dp(200), tela.height() - dp(36))
    private fun focar(sim: Boolean) = mexer {
        it.flags = if (sim) NucleoFlutuante.SOLTA and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv() else NucleoFlutuante.SOLTA
        if (sim && it.y + it.height > tela.height() / 2) it.y = (tela.height() / 2 - it.height).coerceAtLeast(dp(30))
    }
    private val acoes = AcoesDaJanela(
        mover = { x, y -> mexer { it.x = x; it.y = y.coerceAtLeast(0) } }, lugar = { ondeJanela.x to ondeJanela.y }, medida = { ondeJanela.width to ondeJanela.height },
        esticar = { l, a -> val (nl, na) = medida(l, a); mexer { it.width = nl; it.height = na } }, esticarEsquerda = { l, a -> val (nl, na) = medida(l, a); mexer { it.x += it.width - nl; it.width = nl; it.height = na } },
        lembrar = { val fora = maxOf(-ondeJanela.x, ondeJanela.x + ondeJanela.width - tela.width()); if (fora > ondeJanela.width * .3f) { ondeIcone.x = if (ondeJanela.x < 0) 0 else tela.width() - ondeIcone.width; ondeIcone.y = ondeJanela.y; ondeJanela.x = dp(10); minimizar() } },
        focar = ::focar, minimizar = ::minimizar, fechar = ::fechar, esconder = ::minimizar, mudou = {}, abrirTela = { q -> NucleoFlutuante.abrirTela(c, q, agente.id) }, abrirApp = {},
    )
}

/** A janela de um agente: o corpo dele, a conversa dele e as conversas antigas que teve com o dono. */
@Composable
private fun JanelaDoAgente(app: Kouran, a: Ajudante, cerebro: Cerebro, acoes: AcoesDaJanela) = TemaKouran {
    val tela by cerebro.tela.collectAsState(); val voz by app.voz.estado.collectAsState(); val todas by cerebro.conversas.collectAsState()
    var antigas by remember { mutableStateOf(false) }; val forma = RoundedCornerShape(28.dp); val desenho = app.formas.doAgente(a.id)
    val daqui = app.voz.daqui(cerebro); val ouvindo = daqui && voz.etapa == Etapa.OUVINDO
    fun mandar(t: String) { antigas = false; app.voz.calar(); cerebro.enviar(t); if (app.guardado.leitura == Leitura.SEMPRE) app.voz.acompanhar(cerebro) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(2.dp).clip(forma).background(Brush.verticalGradient(listOf(Cores.cartaoAlto, Cores.fundo))).border(1.5.dp, Brush.linearGradient(listOf(Color(desenho.cor1), Color(desenho.cor2))), forma)) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 6.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
                Row(Modifier.weight(1f).arrastar(acoes.lugar, acoes.mover, acoes.lembrar).semantics { contentDescription = "Arraste para mover a janela de ${a.nome}" }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    NucleoDeAgente(desenho, if (ouvindo) Estado.OUVINDO else tela.estado, Modifier.size(58.dp), a.id, a.nome)
                    Column { Text(a.nome, color = Cores.branco, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (ouvindo) "Ouvindo você" else if (tela.ocupado) tela.etapa.ifEmpty { "Respondendo" } else "Por aqui", color = Cores.suave, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                BotaoSolto(Icones.historico, "Conversas de ${a.nome}") { cerebro.atualizarLista(); antigas = !antigas }
                BotaoSolto(Icones.abaixo, "Minimizar ${a.nome}") { acoes.minimizar() }
                BotaoSolto(Icones.fechar, "Fechar ${a.nome}") { acoes.fechar() }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!antigas) Falas(app, if (daqui) voz.aviso else "", cerebro) else Lista {
                    Item(Icones.mais, "Nova conversa", "Só com ${a.nome}", false) { cerebro.conversarCom(a); antigas = false }
                    for (c in todas.filter { a.id in it.presentes || it.agente == a.id }.take(40)) Item(Icones.conversa, c.titulo.ifBlank { "Conversa" }, "", c.id == tela.conversa) { cerebro.abrir(c.id); antigas = false }
                    TextButton({ acoes.abrirTela(Destino.ENSINAR) }) { Text("Ensinar a me chamar só por “${a.nome}”", color = Cores.lavanda) }
                }
            }
            tela.pergunta?.let { Pergunta(it) }
            Escrita(app, tela.ocupado, ouvindo, acoes, ::mandar, cerebro)
        }
        Canto(Modifier.align(Alignment.BottomEnd).arrastar(acoes.medida, acoes.esticar, acoes.lembrar), false)
        Canto(Modifier.align(Alignment.BottomStart).arrastar(acoes.medida, acoes.esticarEsquerda, acoes.lembrar, -1), true)
    }
}
