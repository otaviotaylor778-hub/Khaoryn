package ai.kouran.pessoal.tela

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.voz.Chamada
import ai.kouran.pessoal.voz.EstadoDaChamada
import ai.kouran.pessoal.voz.Fase
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A ligação como um painel de nave: o núcleo no centro de um radar que desenha o som de verdade, com medidas reais em volta. Nenhum número aqui é enfeite. */
@Composable
fun TelaChamada(estado: EstadoDaChamada, frase: String, modelo: String, chamada: Chamada, ligarDeNovo: () -> Unit, sair: () -> Unit) {
    val vista = LocalView.current
    DisposableEffect(vista) { vista.keepScreenOn = true; onDispose { vista.keepScreenOn = false } }
    val acabou = estado.fase == Fase.FIM
    var segundos by remember { mutableLongStateOf(0) }
    LaunchedEffect(estado.inicio, acabou) { while (!acabou) { segundos = (System.currentTimeMillis() - estado.inicio) / 1_000; delay(500) } }
    // Sem problema para mostrar, a tela fecha sozinha, como um telefonema.
    LaunchedEffect(acabou) { if (acabou && estado.aviso.isEmpty()) { delay(900); sair() } }
    // Quanto demorou entre a pessoa parar de falar e a resposta começar.
    var perguntou by remember { mutableLongStateOf(0) }; var resposta by remember { mutableStateOf("") }
    LaunchedEffect(estado.fase) {
        if (estado.fase == Fase.PENSANDO) perguntou = System.currentTimeMillis()
        if (estado.fase == Fase.FALANDO && perguntou > 0) { resposta = String.format(Locale.forLanguageTag("pt-BR"), "%.1f s", (System.currentTimeMillis() - perguntou) / 1_000f); perguntou = 0 }
    }
    val relogio = remember { mutableFloatStateOf(0f) }; val som = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            withInfiniteAnimationFrameNanos { relogio.floatValue = (it / 1_000_000 % 3_600_000) / 1_000f; som.floatValue += (maxOf(Sinais.volume, Sinais.fala) - som.floatValue) * .25f }
            delay(if (Sinais.lento) 2_500 else ai.kouran.pessoal.nucleo.Cadencia.folga(16))
        }
    }
    Box(Modifier.fillMaxSize()) {
        Malha { relogio.floatValue }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(marca(), Modifier.semantics { heading() }, Cores.branco, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                    Text("Ligação em andamento".takeIf { !acabou } ?: "Ligação encerrada", color = Cores.suave, fontSize = 13.sp)
                }
                Text(if (estado.fase == Fase.LIGANDO) "--:--" else "%02d:%02d".format(segundos / 60, segundos % 60), color = Cores.lavanda, fontSize = 30.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                val lado = min(min(maxWidth, maxHeight), 460.dp)
                Canvas(Modifier.size(lado)) { radar(relogio.floatValue, som.floatValue, estado.fase) }
                val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as ai.kouran.pessoal.Kouran; val tela by app.cerebro.tela.collectAsState()
                androidx.compose.runtime.key(tela.vez) { NucleoDoDono(app, tela.vez, estado.fase.nucleo, Modifier.size(lado * .74f).semantics { onClick("Interromper") { chamada.interromper(); true } }, chamada::interromper) }
            }
            Text(if (estado.mudo && estado.fase == Fase.OUVINDO) "Seu microfone está desligado" else estado.fase.nome, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Cores.lavanda, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            val corte = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp)
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 116.dp).clip(corte).background(Cores.vidro).border(1.dp, if (estado.aviso.isNotEmpty()) Cores.perigo else Cores.borda, corte).padding(16.dp, 12.dp), Arrangement.spacedBy(8.dp)) {
                if (estado.aviso.isNotEmpty()) Text(estado.aviso, color = Cores.branco, fontSize = 16.sp, lineHeight = 22.sp)
                else {
                    if (estado.voce.isNotEmpty()) Linha("Você", estado.voce, Cores.suave, 2)
                    Linha("Khaoryn", frase.ifEmpty { if (estado.voce.isEmpty()) "Pode falar. Toque no núcleo para me interromper." else "…" }, Cores.branco, 3)
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), Arrangement.spacedBy(8.dp)) {
                Medida("Microfone", Modifier.weight(1f)) { if (estado.mudo) "mudo" else "${(Sinais.volume * 100).toInt()}%" }
                Medida("Resposta", Modifier.weight(1f)) { resposta.ifEmpty { "–" } }
                Medida("Modelo", Modifier.weight(1.4f)) { modelo.ifEmpty { "–" } }
            }
            if (acabou) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), Arrangement.SpaceEvenly) {
                Botao(Icones.fechar, "Fechar", Cores.cartaoAlto, aoTocar = sair)
                Botao(Icones.telefone, "Ligar de novo", Cores.roxo, aoTocar = ligarDeNovo)
            } else Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), Arrangement.SpaceEvenly) {
                Botao(Icones.microfone, "Mudo", if (estado.mudo) Cores.branco else Cores.cartaoAlto, estado.mudo, aoTocar = { chamada.mudo() })
                Botao(Icones.telefone, "Encerrar", Cores.perigo, aoTocar = { chamada.desligar() })
                Botao(Icones.som, "Alto-falante", if (estado.alto) Cores.branco else Cores.cartaoAlto, estado.alto, aoTocar = { chamada.alto() })
            }
        }
    }
}

@Composable
private fun Linha(quem: String, texto: String, cor: Color, linhas: Int) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(quem, Modifier.width(72.dp), Cores.violeta, fontSize = 13.sp, lineHeight = 22.sp, maxLines = 1)
    Text(texto, Modifier.weight(1f), cor, fontSize = 16.sp, lineHeight = 22.sp, maxLines = linhas, overflow = TextOverflow.Ellipsis)
}

/** Lida duas vezes por segundo: mais que isso o olho não acompanha um número. */
@Composable
private fun Medida(nome: String, modifier: Modifier, valor: () -> String) {
    var agora by remember { mutableStateOf("") }
    LaunchedEffect(valor) { while (true) { agora = valor(); delay(500) } }
    val corte = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp)
    Column(modifier.clip(corte).background(Cores.cartao).border(1.dp, Cores.borda, corte).padding(10.dp, 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(nome, color = Cores.suave, fontSize = 12.sp, maxLines = 1)
        Text(agora, color = Cores.branco, fontSize = 15.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** O chão em perspectiva, correndo devagar para quem olha. */
@Composable
private fun Malha(tempo: () -> Float) = Canvas(Modifier.fillMaxSize()) {
    val chao = size.height * .62f; val cor = Cores.violeta; val meio = size.width / 2; val anda = (tempo() * .12f) % 1f
    for (i in 0..11) { val f = (i + anda) / 12; val y = chao + (size.height - chao) * f * f; drawLine(cor.copy(alpha = .16f * f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()) }
    for (i in -9..9) drawLine(cor.copy(alpha = .09f), Offset(meio + i * size.width * .035f, chao), Offset(meio + i * size.width * .24f, size.height), 1.dp.toPx())
}

/** Anéis com marcas, um ponteiro que varre e o som em volta, barra por barra. */
private fun DrawScope.radar(t: Float, som: Float, fase: Fase) {
    val r = size.minDimension / 2; val c = center; val fino = 1.dp.toPx()
    fun arco(raio: Float, de: Float, quanto: Float, cor: Color, grosso: Float, ponta: StrokeCap = StrokeCap.Round) = drawArc(cor, de, quanto, false, Offset(c.x - raio, c.y - raio), Size(raio * 2, raio * 2), style = Stroke(grosso, cap = ponta))
    val vivo = when (fase) { Fase.PENSANDO -> 3.2f; Fase.FALANDO -> 1.4f; else -> .7f }
    // As barras: o som real, mais forte na frente e espelhado dos dois lados.
    for (i in 0 until 72) {
        val a = i / 72f * 2 * PI.toFloat() - PI.toFloat() / 2
        val onda = .5f + .5f * sin(i * .9f + t * 7) * cos(i * .37f - t * 4.3f)
        val alto = r * (.018f + som * .13f * onda)
        val de = r * .80f
        drawLine(Cores.violeta.copy(alpha = .35f + .6f * (som * onda)), Offset(c.x + cos(a) * de, c.y + sin(a) * de), Offset(c.x + cos(a) * (de + alto), c.y + sin(a) * (de + alto)), 2.2f * fino, StrokeCap.Round)
    }
    drawCircle(Cores.borda, r * .965f, c, style = Stroke(fino))
    for (i in 0 until 60) { val a = i * 6 * PI.toFloat() / 180; val grande = i % 5 == 0; val de = r * if (grande) .935f else .95f; drawLine(Cores.lavanda.copy(alpha = if (grande) .6f else .25f), Offset(c.x + cos(a) * de, c.y + sin(a) * de), Offset(c.x + cos(a) * r * .965f, c.y + sin(a) * r * .965f), fino) }
    arco(r * .985f, t * 24 * vivo, 52f, Cores.lavanda, 2 * fino); arco(r * .985f, t * 24 * vivo + 180, 26f, Cores.violeta, 2 * fino)
    arco(r * .775f, -t * 16 * vivo, 96f, Cores.violeta.copy(alpha = .8f), 1.5f * fino); arco(r * .775f, -t * 16 * vivo + 150, 40f, Cores.lavanda.copy(alpha = .7f), 1.5f * fino)
    // O ponteiro do radar, com um rastro que some.
    val p = t * 50 * vivo; for (i in 0 until 14) arco(r * .875f, p - i * 3f, 3f, Cores.roxo.copy(alpha = .22f * (1 - i / 14f)), r * .11f, StrokeCap.Butt)
}

@Composable
private fun Botao(icone: ImageVector, nome: String, fundo: Color, ligado: Boolean? = null, aoTocar: () -> Unit) = Column(Modifier.width(96.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
    val claro = fundo == Cores.branco
    val forma = CutCornerShape(18.dp)
    Box(Modifier.size(70.dp).clip(forma).background(fundo).border(1.dp, if (claro) Cores.branco else if (fundo == Cores.perigo) Cores.perigo else Cores.violeta, forma).clickable(onClickLabel = nome, role = if (ligado == null) Role.Button else Role.Switch, onClick = aoTocar)
        .semantics { if (ligado != null) toggleableState = ToggleableState(ligado) }, Alignment.Center) { Icon(icone, nome, Modifier.size(30.dp), if (claro || fundo == Cores.perigo) Cores.fundo else Cores.branco) }
    Text(nome, color = Cores.suave, fontSize = 14.sp, maxLines = 1)
}
