package ai.kouran.pessoal.tela

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import ai.kouran.pessoal.nucleo.Area
import ai.kouran.pessoal.nucleo.Cadencia
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Gesto
import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.conversa.Tela
import ai.kouran.pessoal.nucleo.Expressao
import ai.kouran.pessoal.nucleo.Forma
import ai.kouran.pessoal.nucleo.NucleoDeAgente
import ai.kouran.pessoal.nucleo.NucleoVivo
import ai.kouran.pessoal.nucleo.Vivo
import ai.kouran.pessoal.nucleo.sentimento
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.ui.input.pointer.pointerInput
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.nucleo.Voo
import kotlinx.coroutines.delay
import kotlin.math.sin

/** Os lugares da tela que o núcleo conhece. Cada tela marca os seus, e ele voa até lá. */
class Alvos { val lugares = mutableStateMapOf<String, Rect>() }
val LocalAlvos = staticCompositionLocalOf { Alvos() }

const val ALVO_ERRO = "erro"
const val ALVO_MEMORIA = "memoria"
const val ALVO_CHEIA = "cheia"
const val ALVO_ESCRITA = "escrita"
const val ALVO_FIM = "fim"

@Composable
fun Modifier.alvo(nome: String): Modifier {
    val alvos = LocalAlvos.current
    DisposableEffect(nome) { onDispose { alvos.lugares.remove(nome) } }
    return onGloballyPositioned { alvos.lugares[nome] = it.boundsInRoot() }
}

/**
 * O núcleo que acompanha a conversa. Pequeno, fica na parte livre acima da caixa de escrever; quando algo precisa de atenção,
 * atravessa a tela e encosta o dedo exatamente no lugar.
 */
@Composable
fun Companheiro(estado: Estado, naConversa: Boolean, lendoAntigas: Boolean, agito: Float, corpo: androidx.compose.ui.unit.Dp = 112.dp, quem: Long = 0, forma: Forma? = null, nome: String = "", vaga: Int = 0, vagas: Int = 1) {
    // Com mais de um na tela, cada um tem a sua faixa, e só o primeiro aponta os problemas.
    val aponta = vaga == 0
    val alvos = LocalAlvos.current
    var caixa by remember { mutableStateOf(Rect.Zero) }
    var visto by remember { mutableStateOf("") }
    fun lugar(nome: String) = alvos.lugares[nome]?.takeIf { it.width > 2 && it.height > 2 }
    val chama = if (!aponta) null else listOf(ALVO_ERRO, ALVO_CHEIA, ALVO_MEMORIA).firstOrNull { lugar(it) != null && it != visto }
    // Um erro fica apontado enquanto estiver na tela. O resto ele só mostra e volta.
    LaunchedEffect(chama) { if (chama == null) return@LaunchedEffect; if (chama != ALVO_ERRO || !naConversa) { delay(if (chama == ALVO_ERRO) 9_000 else 4_500); visto = chama } }
    LaunchedEffect(alvos.lugares.keys.contains(visto)) { if (visto.isNotEmpty() && !alvos.lugares.containsKey(visto)) visto = "" }
    val ativo = naConversa || chama != null
    val estadoDeAgora by rememberUpdatedState(if (chama == ALVO_ERRO) Estado.ERRO else estado)
    val chamaDeAgora by rememberUpdatedState(chama)
    val naConversaAgora by rememberUpdatedState(naConversa)
    val antigasAgora by rememberUpdatedState(lendoAntigas)
    val densidade = LocalDensity.current
    val lado = with(densidade) { corpo.toPx() }
    val voo = remember { Voo() }
    val x = remember { mutableFloatStateOf(0f) }; val y = remember { mutableFloatStateOf(0f) }; val e = remember { mutableFloatStateOf(0f) }; val tomba = remember { mutableFloatStateOf(0f) }; val tempo = remember { mutableFloatStateOf(0f) }
    var vivo by remember { mutableStateOf<Vivo?>(null) }
    // O dono pegou o núcleo: ele fica onde for posto por um tempo e depois volta.
    val mao = remember { Mao() }
    Box(Modifier.fillMaxSize().onGloballyPositioned { caixa = it.boundsInRoot() }.clearAndSetSemantics {}) {
        if (!ativo || caixa.isEmpty) return@Box
        val marcado = chama?.let(::lugar)
        if (marcado != null) Canvas(Modifier.fillMaxSize()) {
            val onda = .5f + .5f * sin(tempo.floatValue * 4); val folga = 5.dp.toPx() + onda * 3.dp.toPx()
            val cor = if (chama == ALVO_ERRO) Cores.perigo else Cores.violeta
            drawRoundRect(cor.copy(alpha = .45f + .45f * onda), Offset(marcado.left - caixa.left - folga, marcado.top - caixa.top - folga), Size(marcado.width + folga * 2, marcado.height + folga * 2), CornerRadius(22.dp.toPx()), Stroke(2.dp.toPx()))
        }
        Box(Modifier.size(corpo).graphicsLayer { translationX = x.floatValue - size.width / 2; translationY = y.floatValue - size.height / 2; scaleX = e.floatValue; scaleY = e.floatValue; rotationZ = tomba.floatValue }.pointerInput(quem) {
            detectDragGestures({ mao.comecar(x.floatValue, y.floatValue); vivo?.pedir { a -> a.expressar(Expressao.SURPRESA, 1.2f) } }, { mao.soltar(tempo.floatValue); vivo?.pedir { a -> a.expressar(Expressao.BRINCALHONA, 2.5f); a.gesticular(Gesto.ACENAR) } }, { mao.soltar(tempo.floatValue) }) { toque, anda -> toque.consume(); mao.levar(anda.x * e.floatValue, anda.y * e.floatValue) }
        }.pointerInput(quem) { detectTapGestures { onde -> mao.tocar(tempo.floatValue); vivo?.pedir { a -> a.tocar((onde.x / size.width * 2 - 1).coerceIn(-1f, 1f), (1 - onde.y / size.height * 2).coerceIn(-1f, 1f)) } } }) {
            if (forma == null) { NucleoVivo(estadoDeAgora, Modifier.fillMaxSize(), decorativo = true, aoCriar = { vivo = it }); Canvas(Modifier.fillMaxSize()) { tempo.floatValue; vivo?.let { sentimento(it.expressao, tempo.floatValue, center, size.minDimension * .30f, Cores.violeta) } } }
            else NucleoDeAgente(forma, estadoDeAgora, Modifier.fillMaxSize(), quem, nome) { vivo = it }
        }
        LaunchedEffect(Unit) {
            // Nasce do núcleo grande do início, ou entra pela beirada quando vem só mostrar um problema.
            val tudo = Area(0f, 0f, caixa.width, caixa.height)
            if (naConversaAgora) voo.comecar(if (vagas == 1) tudo.meio else tudo.largura * (vaga + .5f) / vagas, if (vaga == 0) tudo.altura * .32f else tudo.altura * .2f, if (vaga == 0) 2.6f else .1f) else voo.comecar(tudo.largura + lado * .4f, tudo.altura * .7f, .6f)
            var antes = 0L; var gestoEm = 0f; var total = 0f
            while (true) {
                withInfiniteAnimationFrameNanos { agora ->
                    val dt = if (antes == 0L) .016f else (agora - antes) / 1e9f; antes = agora; total += dt
                    val tela = Area(0f, 0f, caixa.width, caixa.height)
                    fun local(r: Rect) = Area(r.left - caixa.left, r.top - caixa.top, r.right - caixa.left, r.bottom - caixa.top)
                    val qual = chamaDeAgora; val alvo = qual?.let(::lugar)?.let(::local)
                    val escrita = lugar(ALVO_ESCRITA)?.let(::local)
                    var dx: Float; var dy: Float; var de = 1f
                    if (alvo != null) {
                        val p = Voo.pousar(alvo, tela, lado); dx = p.x; dy = p.y
                        if (total > gestoEm && Voo.chegou(voo, dx, dy, lado)) { gestoEm = total + 2.2f; Sinais.gesto(if (p.acima) Gesto.MOSTRAR_ABAIXO else Gesto.MOSTRAR_ACIMA) }
                    } else {
                        val chao = escrita?.y0 ?: tela.y1
                        val teto = (lugar(ALVO_FIM)?.let(::local)?.y1 ?: (chao - lado)).coerceIn(tela.y1 * .12f, (chao - lado).coerceAtLeast(tela.y1 * .12f))
                        val toda = Area(0f, teto, tela.largura, chao + lado * .06f)
                        val livre = toda.copy(x0 = tela.largura * vaga / vagas, x1 = tela.largura * (vaga + 1) / vagas)
                        val (px, py) = voo.passear(livre, lado, agito); dx = px; dy = py
                        when (estadoDeAgora) {
                            Estado.PENSANDO, Estado.FERRAMENTA, Estado.ENVIANDO -> { dx = livre.meio + sin(total * 2.1f) * lado * (if (vagas == 1) .5f else .15f); dy = livre.y1 - lado * .5f + sin(total * 4.2f) * lado * .06f; de = 1.08f }
                            Estado.OUVINDO -> { dx = livre.meio; dy = livre.y1 - lado * .55f; de = 1.25f }
                            Estado.CONVERSANDO, Estado.EXPLICANDO -> { dx = if (vagas == 1) lado * .55f else livre.meio; dy = livre.y1 - lado * .48f }
                            Estado.DIGITANDO -> { dx = if (vagas == 1) tela.largura - lado * .5f else livre.meio; dy = livre.y1 - lado * .42f; de = .82f }
                            else -> Unit
                        }
                        // Quem está relendo mensagens antigas precisa do espaço: ele encolhe no canto.
                        if (antigasAgora) { dx = tela.largura - lado * (.32f + .42f * vaga); dy = chao - lado * .32f; de = .56f }
                        if (!naConversaAgora) { dx = tela.largura + lado; de = .6f }
                    }
                    mao.onde(total)?.let { p -> dx = p.x.coerceIn(lado * .2f, tela.largura - lado * .2f); dy = p.y.coerceIn(lado * .3f, tela.altura - lado * .3f); de = if (mao.segurando) 1.18f else 1.05f }
                    if (Sinais.lento) voo.saltar(dx, dy, de) else voo.passo(dt, dx, dy, de, if (mao.segurando) 5f else if (alvo != null) 1.25f else 1f)
                    x.floatValue = voo.x; y.floatValue = voo.y; e.floatValue = voo.escala; tomba.floatValue = voo.tomba; tempo.floatValue = total
                }
                if (Sinais.lento) delay(1_500) else Cadencia.descansar(estadoDeAgora != Estado.REPOUSO || mao.segurando || chamaDeAgora != null || total < 4f)
            }
        }
    }
}

/** Onde o dono pôs o núcleo. Depois de solto, ele fica ali alguns segundos antes de voltar a passear. */
private class Mao {
    private var x = 0f; private var y = 0f; private var ate = -1f
    var segurando = false; private set
    fun comecar(x0: Float, y0: Float) { x = x0; y = y0; segurando = true }
    fun levar(dx: Float, dy: Float) { x += dx; y += dy }
    fun soltar(agora: Float) { segurando = false; ate = agora + 6f }
    /** Um toque o segura no lugar por um instante, para dar tempo de brincar. */
    fun tocar(agora: Float) { if (ate < agora + 1) ate = -1f }
    fun onde(agora: Float): Offset? = if (segurando || agora < ate) Offset(x, y) else null
}

/** O Khaoryn e todos os agentes que estão nesta conversa. Quem está com a vez mostra o que está acontecendo; os outros acompanham. */
@Composable
fun Turma(app: Kouran, tela: Tela, humor: Estado, naConversa: Boolean, lendoAntigas: Boolean, agito: Float, corpo: androidx.compose.ui.unit.Dp = 112.dp) {
    val todos by app.cerebro.ajudantes.collectAsState()
    // Ao abrir em uma conversa com agentes, o texto vem primeiro: cada corpo de agente custa à placa gráfica montar.
    var pronto by remember { mutableStateOf(false) }; LaunchedEffect(Unit) {
        delay(700)
        // Com o app recém-aberto, espera o primeiro núcleo dizer se há placa gráfica. Sem ela, que só acontece no Android emulado, os agentes vêm bem depois.
        if (android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime() < 30_000) { var vezes = 0; while (!ai.kouran.pessoal.nucleo.Sinais.medido && vezes++ < 60) delay(50); if (ai.kouran.pessoal.nucleo.Sinais.lento) delay(12_000) }
        pronto = true
    }
    val la = if (naConversa && pronto) tela.presentes.mapNotNull { id -> todos.firstOrNull { it.id == id } } else emptyList()
    val n = la.size + 1; val lado = (corpo / (1 + .20f * (n - 1))).coerceAtLeast(50.dp)
    fun estado(de: Long) = if (tela.vez == de || de == 0L && la.isEmpty()) humor else if (humor == Estado.OUVINDO || humor == Estado.DIGITANDO || humor == Estado.FELIZ) humor else Estado.REPOUSO
    key(0L) { Companheiro(estado(0), naConversa, lendoAntigas, agito, lado, 0, app.formas.de(0), vaga = 0, vagas = n) }
    la.forEachIndexed { i, a -> key(a.id) { Companheiro(estado(a.id), true, lendoAntigas, app.formas.doAgente(a.id).energia, lado, a.id, app.formas.doAgente(a.id), a.nome, i + 1, n) } }
}

/** O núcleo de alguém com o corpo que o dono escolheu para ele. */
@Composable
fun NucleoDoDono(app: Kouran, quem: Long, estado: Estado, modifier: Modifier = Modifier, aoTocar: () -> Unit = {}) {
    val forma = app.formas.de(quem)
    if (forma == null) NucleoVivo(estado, modifier, cumprimentar = true, aoTocar = aoTocar)
    else NucleoDeAgente(forma, estado, modifier.pointerInput(quem) { detectTapGestures { aoTocar(); ai.kouran.pessoal.nucleo.Sinais.expressar(quem, Expressao.entries.random(), 2.5f) } }, quem, if (quem == 0L) "Núcleo do Khaoryn" else "Núcleo do agente")
}
