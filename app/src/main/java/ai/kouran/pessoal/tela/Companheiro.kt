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
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Gesto
import ai.kouran.pessoal.nucleo.NucleoVivo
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
fun Companheiro(estado: Estado, naConversa: Boolean, lendoAntigas: Boolean, agito: Float, corpo: androidx.compose.ui.unit.Dp = 112.dp) {
    val alvos = LocalAlvos.current
    var caixa by remember { mutableStateOf(Rect.Zero) }
    var visto by remember { mutableStateOf("") }
    fun lugar(nome: String) = alvos.lugares[nome]?.takeIf { it.width > 2 && it.height > 2 }
    val chama = listOf(ALVO_ERRO, ALVO_CHEIA, ALVO_MEMORIA).firstOrNull { lugar(it) != null && it != visto }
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
    Box(Modifier.fillMaxSize().onGloballyPositioned { caixa = it.boundsInRoot() }.clearAndSetSemantics {}) {
        if (!ativo || caixa.isEmpty) return@Box
        val marcado = chama?.let(::lugar)
        if (marcado != null) Canvas(Modifier.fillMaxSize()) {
            val onda = .5f + .5f * sin(tempo.floatValue * 4); val folga = 5.dp.toPx() + onda * 3.dp.toPx()
            val cor = if (chama == ALVO_ERRO) Cores.perigo else Cores.violeta
            drawRoundRect(cor.copy(alpha = .45f + .45f * onda), Offset(marcado.left - caixa.left - folga, marcado.top - caixa.top - folga), Size(marcado.width + folga * 2, marcado.height + folga * 2), CornerRadius(22.dp.toPx()), Stroke(2.dp.toPx()))
        }
        Box(Modifier.size(corpo).graphicsLayer { translationX = x.floatValue - size.width / 2; translationY = y.floatValue - size.height / 2; scaleX = e.floatValue; scaleY = e.floatValue; rotationZ = tomba.floatValue }) {
            NucleoVivo(estadoDeAgora, Modifier.fillMaxSize(), decorativo = true)
        }
        LaunchedEffect(Unit) {
            // Nasce do núcleo grande do início, ou entra pela beirada quando vem só mostrar um problema.
            val tudo = Area(0f, 0f, caixa.width, caixa.height)
            if (naConversaAgora) voo.comecar(tudo.meio, tudo.altura * .32f, 2.6f) else voo.comecar(tudo.largura + lado * .4f, tudo.altura * .7f, .6f)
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
                        val livre = Area(0f, teto, tela.largura, chao + lado * .06f)
                        val (px, py) = voo.passear(livre, lado, agito); dx = px; dy = py
                        when (estadoDeAgora) {
                            Estado.PENSANDO, Estado.FERRAMENTA, Estado.ENVIANDO -> { dx = tela.meio + sin(total * 2.1f) * lado * .5f; dy = livre.y1 - lado * .5f + sin(total * 4.2f) * lado * .06f; de = 1.08f }
                            Estado.OUVINDO -> { dx = tela.meio; dy = livre.y1 - lado * .55f; de = 1.25f }
                            Estado.CONVERSANDO, Estado.EXPLICANDO -> { dx = lado * .55f; dy = livre.y1 - lado * .48f }
                            Estado.DIGITANDO -> { dx = tela.largura - lado * .5f; dy = livre.y1 - lado * .42f; de = .82f }
                            else -> Unit
                        }
                        // Quem está relendo mensagens antigas precisa do espaço: ele encolhe no canto.
                        if (antigasAgora) { dx = tela.largura - lado * .32f; dy = chao - lado * .32f; de = .56f }
                        if (!naConversaAgora) { dx = tela.largura + lado; de = .6f }
                    }
                    if (Sinais.lento) voo.saltar(dx, dy, de) else voo.passo(dt, dx, dy, de, if (alvo != null) 1.25f else 1f)
                    x.floatValue = voo.x; y.floatValue = voo.y; e.floatValue = voo.escala; tomba.floatValue = voo.tomba; tempo.floatValue = total
                }
                if (Sinais.lento) delay(1_500)
            }
        }
    }
}
