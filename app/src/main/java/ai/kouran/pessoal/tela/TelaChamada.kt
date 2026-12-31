package ai.kouran.pessoal.tela

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.nucleo.NucleoVivo
import ai.kouran.pessoal.voz.Chamada
import ai.kouran.pessoal.voz.EstadoDaChamada
import ai.kouran.pessoal.voz.Fase
import kotlinx.coroutines.delay

/** A ligação: nome, tempo, o núcleo vivo no meio e os botões de telefone embaixo. */
@Composable
fun TelaChamada(estado: EstadoDaChamada, frase: String, chamada: Chamada, ligarDeNovo: () -> Unit, sair: () -> Unit) {
    val vista = LocalView.current
    DisposableEffect(vista) { vista.keepScreenOn = true; onDispose { vista.keepScreenOn = false } }
    val acabou = estado.fase == Fase.FIM
    var segundos by remember { mutableLongStateOf(0) }
    LaunchedEffect(estado.inicio, acabou) { while (!acabou) { segundos = (System.currentTimeMillis() - estado.inicio) / 1_000; delay(500) } }
    // Sem problema para mostrar, a tela fecha sozinha, como um telefonema.
    LaunchedEffect(acabou) { if (acabou && estado.aviso.isEmpty()) { delay(900); sair() } }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(marca(), Modifier.padding(top = 18.dp).semantics { heading() }, Cores.branco, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
        Text(if (estado.fase == Fase.LIGANDO) estado.fase.nome else "%02d:%02d".format(segundos / 60, segundos % 60), Modifier.padding(top = 4.dp), Cores.suave, fontSize = 17.sp)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            NucleoVivo(estado.fase.nucleo, Modifier.size(min(min(maxWidth, maxHeight), 460.dp)).clip(CircleShape).clickable(remember { MutableInteractionSource() }, null, estado.fase == Fase.FALANDO || estado.fase == Fase.PENSANDO, "Interromper", Role.Button) { chamada.interromper() }, cumprimentar = true)
        }
        Text(if (estado.mudo && estado.fase == Fase.OUVINDO) "Seu microfone está desligado" else estado.fase.nome, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Cores.lavanda, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        Box(Modifier.fillMaxWidth().heightIn(min = 92.dp).padding(vertical = 10.dp), Alignment.TopCenter) {
            val legenda = estado.aviso.ifEmpty { frase.ifEmpty { estado.voce } }
            Text(legenda, color = if (estado.aviso.isNotEmpty() || frase.isNotEmpty()) Cores.branco else Cores.suave, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        if (acabou) Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), Arrangement.SpaceEvenly) {
            Botao(Icones.fechar, "Fechar", Cores.cartaoAlto, aoTocar = sair)
            Botao(Icones.telefone, "Ligar de novo", Cores.roxo, aoTocar = ligarDeNovo)
        } else Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), Arrangement.SpaceEvenly) {
            Botao(Icones.microfone, "Mudo", if (estado.mudo) Cores.branco else Cores.cartaoAlto, estado.mudo, aoTocar = { chamada.mudo() })
            Botao(Icones.telefone, "Encerrar", Cores.perigo, aoTocar = { chamada.desligar() })
            Botao(Icones.som, "Alto-falante", if (estado.alto) Cores.branco else Cores.cartaoAlto, estado.alto, aoTocar = { chamada.alto() })
        }
    }
}

@Composable
private fun Botao(icone: ImageVector, nome: String, fundo: Color, ligado: Boolean? = null, aoTocar: () -> Unit) = Column(Modifier.width(96.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
    val claro = fundo == Cores.branco
    Box(Modifier.size(72.dp).clip(CircleShape).background(fundo).border(1.dp, if (claro) Cores.branco else Cores.borda, CircleShape).clickable(onClickLabel = nome, role = if (ligado == null) Role.Button else Role.Switch, onClick = aoTocar)
        .semantics { if (ligado != null) toggleableState = ToggleableState(ligado) }, Alignment.Center) { Icon(icone, nome, Modifier.size(30.dp), if (claro || fundo == Cores.perigo) Cores.fundo else Cores.branco) }
    Text(nome, color = Cores.suave, fontSize = 14.sp, maxLines = 1)
}
