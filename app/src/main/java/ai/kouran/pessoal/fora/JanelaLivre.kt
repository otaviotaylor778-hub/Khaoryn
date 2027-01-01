package ai.kouran.pessoal.fora

import android.Manifest
import android.content.pm.PackageManager
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.NucleoVivo
import ai.kouran.pessoal.tela.BotaoRedondo
import ai.kouran.pessoal.tela.BotaoSolto
import ai.kouran.pessoal.tela.Cores
import ai.kouran.pessoal.tela.Icones
import ai.kouran.pessoal.tela.TemaKouran
import ai.kouran.pessoal.tela.TextoRico
import ai.kouran.pessoal.tela.marca
import ai.kouran.pessoal.voz.Etapa
import ai.kouran.pessoal.voz.Leitura
import android.content.ClipData
import android.content.ClipboardManager

/** O que a janela pede para quem cuida dela. Posições e tamanhos em pontos da tela. */
class AcoesDaJanela(
    val mover: (Int, Int) -> Unit, val lugar: () -> Pair<Int, Int>, val medida: () -> Pair<Int, Int>, val esticar: (Int, Int) -> Unit, val pronta: (Int, Int) -> Unit, val lembrar: () -> Unit,
    val focar: (Boolean) -> Unit, val minimizar: () -> Unit, val fechar: () -> Unit, val esconder: () -> Unit, val mudou: () -> Unit, val abrirApp: (String) -> Unit,
)

/** Arrasta pela posição na tela, e não na janela: como a janela anda junto com o dedo, a conta pela janela tremeria. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.arrastar(comecar: () -> Pair<Int, Int>, levar: (Int, Int) -> Unit, soltar: () -> Unit): Modifier {
    var x = 0f; var y = 0f; var de = 0 to 0
    return pointerInteropFilter { e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { x = e.rawX; y = e.rawY; de = comecar() }
            MotionEvent.ACTION_MOVE -> levar(de.first + (e.rawX - x).toInt(), de.second + (e.rawY - y).toInt())
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> soltar()
        }
        true
    }
}

/** A conversa em uma janela livre, com o que é mais útil a um toque de distância. */
@Composable
fun JanelaLivre(app: Kouran, acoes: AcoesDaJanela) = TemaKouran {
    val tela by app.cerebro.tela.collectAsState()
    val voz by app.voz.estado.collectAsState()
    val escuta by Escuta.estado.collectAsState()
    val opcoes by NucleoFlutuante.opcoesAbertas.collectAsState()
    val recado by NucleoFlutuante.recado.collectAsState()
    val falando by app.voz.falante.falando.collectAsState()
    val forma = RoundedCornerShape(24.dp)
    fun mandar(texto: String) { NucleoFlutuante.mexeu(); NucleoFlutuante.recado.value = ""; app.voz.calar(); app.cerebro.enviar(texto); if (app.guardado.leitura == Leitura.SEMPRE) app.voz.acompanhar() }
    val ouvindo = escuta == Ouvindo.PEDIDO || escuta == Ouvindo.CONVERSANDO || voz.etapa == Etapa.OUVINDO
    val estado = if (ouvindo) Estado.OUVINDO else if (escuta == Ouvindo.ENTENDENDO && !tela.ocupado) Estado.PENSANDO else voz.nucleo ?: tela.estado
    Box(Modifier.fillMaxSize().padding(3.dp).clip(forma).background(Cores.fundo.copy(alpha = .97f)).border(1.5.dp, Cores.roxo, forma)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(Cores.vidro).padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).arrastar(acoes.lugar, acoes.mover, acoes.lembrar).semantics { contentDescription = "Arraste para mover a janela" }, verticalAlignment = Alignment.CenterVertically) {
                    NucleoVivo(estado, Modifier.size(60.dp), decorativo = true)
                    Column(Modifier.padding(start = 4.dp)) {
                        Text(marca(), color = Cores.branco, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(when { ouvindo -> "Ouvindo você"; tela.ocupado -> tela.etapa.ifEmpty { "Respondendo" }; estado == Estado.PENSANDO -> "Entendendo"; falando != 0L -> "Falando"; else -> "Por aqui" },
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Cores.suave, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                BotaoSolto(Icones.ajustes, "Opções do núcleo") { NucleoFlutuante.mexeu(); NucleoFlutuante.opcoesAbertas.value = !opcoes }
                BotaoSolto(Icones.abaixo, "Minimizar") { acoes.minimizar() }
                BotaoSolto(Icones.fechar, "Fechar janela") { acoes.fechar() }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { if (opcoes) Opcoes(app, acoes) else Falas(app, recado) }
            tela.pergunta?.let { p ->
                Column(Modifier.fillMaxWidth().background(Cores.cartaoAlto).padding(12.dp), Arrangement.spacedBy(8.dp)) {
                    Text(p.texto, Modifier.heightIn(max = 130.dp).verticalScroll(rememberScrollState()), Cores.branco, fontSize = 15.sp, lineHeight = 20.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton({ p.resposta.complete(false) }, Modifier.weight(1f)) { Text("Cancelar", color = Cores.branco) }
                        Button({ p.resposta.complete(true) }, Modifier.weight(1f)) { Text("Pode") }
                    }
                }
            }
            if (!opcoes && tela.pergunta == null) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
                Ficha(Icones.busca, "Analisar a tela", !tela.ocupado) { mandar("Analise o que está na tela aberta agora e me diga o mais importante.") }
                Ficha(Icones.conversa, "Mensagens", !tela.ocupado) { mandar("Entre no WhatsApp e veja quais são as mensagens pendentes.") }
                Ficha(Icones.telefone, "Ligar", true) { acoes.abrirApp("ligar") }
                Ficha(Icones.mais, "Nova conversa", true) { app.cerebro.nova() }
                Ficha(Icones.celular, "Abrir o app", true) { acoes.abrirApp("") }
            }
            if (!opcoes) Escrita(app, tela.ocupado, voz.etapa == Etapa.OUVINDO, acoes, ::mandar)
        }
        // O canto de baixo estica a janela para qualquer tamanho.
        Canvas(Modifier.align(Alignment.BottomEnd).size(30.dp).arrastar(acoes.medida, acoes.esticar, acoes.lembrar).semantics { contentDescription = "Arraste para mudar o tamanho" }) {
            for (i in 1..3) drawLine(Cores.lavanda.copy(alpha = .7f), Offset(size.width - i * 5.dp.toPx() - 4.dp.toPx(), size.height - 6.dp.toPx()), Offset(size.width - 6.dp.toPx(), size.height - i * 5.dp.toPx() - 4.dp.toPx()), 1.5.dp.toPx())
        }
    }
}

@Composable
private fun Ficha(icone: ImageVector, nome: String, ligada: Boolean, aoTocar: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Row(Modifier.heightIn(min = 40.dp).clip(forma).background(Cores.cartaoAlto).border(1.dp, Cores.borda, forma).clickable(ligada, role = Role.Button, onClick = aoTocar).padding(horizontal = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Icon(icone, null, Modifier.size(16.dp), Cores.lavanda); Text(nome, color = if (ligada) Cores.branco else Cores.suave, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun Falas(app: Kouran, recado: String) {
    val tela by app.cerebro.tela.collectAsState()
    val lista = rememberLazyListState()
    val total = tela.mensagens.size + 1
    LaunchedEffect(total, tela.escrevendo, tela.aviso, recado) { lista.scrollToItem(total, 100_000) }
    fun copiar(t: String) { app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("KouranAI", t)) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp), lista, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Box(Modifier.size(6.dp)) }
        if (tela.mensagens.isEmpty() && !tela.ocupado && recado.isEmpty()) item { Text("Estou aqui. Peça por voz ou escreva. Para me dispensar, diga “já chega” ou toque no X.", Modifier.padding(8.dp), Cores.suave, fontSize = 15.sp, lineHeight = 21.sp) }
        items(tela.mensagens, key = { it.id }) { m ->
            if (m.papel == "user") Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) { Text(m.texto, Modifier.widthIn(max = 260.dp).clip(RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp)).background(Cores.aceso).padding(12.dp, 8.dp), Cores.branco, fontSize = 15.sp, lineHeight = 20.sp) }
            else Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp)).background(Cores.vidro).padding(12.dp, 8.dp), Arrangement.spacedBy(6.dp)) { TextoRico(m.texto, ::copiar) }
        }
        item {
            val aviso = recado.ifEmpty { tela.aviso?.texto.orEmpty() }
            if (tela.ocupado) Text(tela.escrevendo.orEmpty().ifBlank { tela.etapa }, Modifier.padding(8.dp), if (tela.escrevendo.isNullOrBlank()) Cores.suave else Cores.branco, fontSize = 15.sp, lineHeight = 21.sp)
            else if (aviso.isNotEmpty()) Text(aviso, Modifier.padding(8.dp), Cores.perigo, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun Escrita(app: Kouran, ocupado: Boolean, ouvindo: Boolean, acoes: AcoesDaJanela, mandar: (String) -> Unit) {
    val rascunho = rememberTextFieldState(); val forma = RoundedCornerShape(24.dp)
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 26.dp, top = 4.dp, bottom = 8.dp).clip(forma).background(Cores.cartao).border(1.dp, Cores.borda, forma).padding(4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        BasicTextField(rascunho, Modifier.weight(1f).padding(start = 12.dp).pointerAntes { NucleoFlutuante.mexeu(); acoes.focar(true) }.onFocusChanged { if (it.isFocused) acoes.focar(true) }.semantics { contentDescription = "Mensagem na janela" }, textStyle = TextStyle(Cores.branco, 15.sp),
            lineLimits = TextFieldLineLimits.MultiLine(1, 3), cursorBrush = SolidColor(Cores.violeta), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            decorator = { campo -> Box { if (rascunho.text.isEmpty()) Text("Peça algo…", color = Cores.suave, fontSize = 15.sp); campo() } })
        if (ocupado) BotaoRedondo(Icones.parar, "Parar", aceso = true) { app.voz.calar(); app.cerebro.parar() }
        else if (ouvindo) BotaoRedondo(Icones.certo, "Terminei de falar", aceso = true) { app.voz.pronto() }
        else if (rascunho.text.isBlank()) BotaoRedondo(Icones.microfone, "Falar", aceso = true) {
            NucleoFlutuante.mexeu()
            if (app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) NucleoFlutuante.recado.value = "Abra o app e toque no microfone uma vez para autorizar." else app.voz.ouvir()
        } else BotaoRedondo(Icones.enviar, "Enviar da janela", aceso = true) { val t = rascunho.text.toString(); rascunho.clearText(); acoes.focar(false); mandar(t) }
    }
}

/** Antes de o campo receber o toque, a janela já precisa aceitar o teclado. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.pointerAntes(acao: () -> Unit) = pointerInteropFilter { if (it.actionMasked == MotionEvent.ACTION_DOWN) acao(); false }

@Composable
private fun Opcoes(app: Kouran, acoes: AcoesDaJanela) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), Arrangement.spacedBy(12.dp)) {
    val g = app.guardado
    var bolha by remember { mutableStateOf(g.bolha) }; var chamar by remember { mutableStateOf(g.soQuandoChamar) }
    Text("Tamanho da janela", color = Cores.suave, fontSize = 14.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for ((nome, t) in listOf("Pequena" to (270 to 290), "Média" to (330 to 430), "Grande" to (400 to 640))) Ficha(Icones.camadas, nome, true) { acoes.pronta(t.first, t.second) } }
    Text("Tamanho da bolinha", color = Cores.suave, fontSize = 14.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for ((nome, t) in listOf("Mini" to 48, "Normal" to 76, "Grande" to 108)) Ficha(if (bolha == t) Icones.certo else Icones.brilho, nome, true) { g.bolha = t; bolha = t; acoes.mudou() } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("Só aparecer quando eu chamar", color = Cores.branco, fontSize = 15.sp); Text("Pela voz ou pela notificação.", color = Cores.suave, fontSize = 13.sp) }
        Switch(chamar, { chamar = it; g.soQuandoChamar = it; acoes.mudou() }, Modifier.semantics { contentDescription = "Só aparecer quando eu chamar" })
    }
    Ficha(Icones.fechar, "Esconder a bolinha por enquanto", true) { acoes.esconder() }
    Ficha(Icones.conversa, "Voltar à conversa", true) { NucleoFlutuante.opcoesAbertas.value = false }
}
