package ai.kouran.pessoal.tela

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.Image
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.anexo.Anexo
import ai.kouran.pessoal.anexo.Gaveta
import ai.kouran.pessoal.anexo.Tipo
import ai.kouran.pessoal.conversa.Mensagem
import ai.kouran.pessoal.conversa.Tela
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.voz.EstadoDaVoz
import ai.kouran.pessoal.voz.Etapa
import ai.kouran.pessoal.voz.Voz
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

enum class Origem { FOTOS, CAMERA, ARQUIVO }

class AcoesDaImagem(val gaveta: Gaveta, val salvar: (Anexo) -> Unit, val compartilhar: (Anexo) -> Unit, val abrirLink: (String) -> Unit, val anexar: (Origem) -> Unit, val tirar: (Anexo) -> Unit)

class AcoesDaConversa(
    val imagem: AcoesDaImagem, val enviar: (String) -> Unit, val parar: () -> Unit, val refazer: () -> Unit, val corrigir: (Mensagem, String) -> Unit, val renomear: (String) -> Unit, val digitando: (Boolean) -> Unit,
    val copiar: (String) -> Unit, val compartilhar: (String) -> Unit, val abrirMenu: () -> Unit, val abrirModelos: () -> Unit, val nova: () -> Unit, val ouvir: () -> Unit, val ligar: () -> Unit, val voz: Voz, val desfazerMemoria: () -> Unit, val abrirMemoria: () -> Unit, val seguirAqui: () -> Unit, val continuar: () -> Unit, val abrirOrigem: () -> Unit, val trocarModelo: () -> Unit,
)

private class Atalho(val icone: ImageVector, val titulo: String, val texto: String, val comeco: String)
private val atalhos = listOf(
    Atalho(Icones.lapis, "Criar conteúdo", "Textos, ideias e muito mais", "Me ajude a escrever "), Atalho(Icones.codigo, "Desenvolver código", "Projetos, revisão e ajuda", "Me ajude com este código: "),
    Atalho(Icones.grafico, "Analisar dados", "Insights e relatórios", "Analise estes dados: "), Atalho(Icones.camadas, "Resolver problemas", "Explicações e soluções", "Me ajude a resolver: "),
)

@Composable
fun TelaInicio(tela: Tela, anexos: List<Anexo>, rascunho: TextFieldState, modelo: String, temChave: Boolean, voz: EstadoDaVoz, lendo: Long, lendoAntigas: (Boolean) -> Unit, acoes: AcoesDaConversa) {
    val foco = remember { FocusRequester() }
    var renomeando by remember { mutableStateOf(false) }
    LaunchedEffect(rascunho) { snapshotFlow { rascunho.text.toString() }.drop(1).collectLatest { acoes.digitando(it.isNotEmpty()); kotlinx.coroutines.delay(1_200); acoes.digitando(false) } }
    val comecou = tela.mensagens.isNotEmpty() || tela.ocupado
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            BotaoRedondo(Icones.menu, "Abrir menu", aoTocar = acoes.abrirMenu)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (comecou) Text(tela.titulo.ifEmpty { "Nova conversa" }, Modifier.clickable(onClickLabel = "Renomear conversa") { if (tela.conversa != 0L) renomeando = true }.semantics { heading() }, Cores.branco, fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                else Text(marca(), Modifier.semantics { heading() }, Cores.branco, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Escolher modelo e ritmo", role = Role.Button, onClick = if (temChave) acoes.trocarModelo else acoes.abrirModelos).heightIn(min = 30.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                    Text(modelo, color = Cores.suave, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icones.abaixo, null, Modifier.size(13.dp), Cores.suave)
                }
            }
            BotaoRedondo(Icones.telefone, "Ligar para o Khaoryn", aoTocar = acoes.ligar)
            if (comecou) BotaoRedondo(Icones.mais, "Nova conversa", aoTocar = acoes.nova)
        }
        Box(Modifier.weight(1f)) {
            if (comecou) Conversa(tela, lendo, acoes, lendoAntigas) else Boasvindas(tela.estado, temChave, acoes) { rascunho.setTextAndPlaceCursorAtEnd(it); foco.requestFocus() }
        }
        Column(Modifier.alvo(ALVO_ESCRITA)) {
            if (voz.aviso.isNotEmpty()) AvisoDaVoz(voz, acoes.voz)
            if (voz.etapa == Etapa.PARADA) Escrita(rascunho, anexos, tela.ocupado, foco, acoes) else Ouvindo(voz, acoes.voz)
        }
    }
    if (renomeando) PedirTexto("Renomear conversa", tela.titulo, "Salvar", 1, { renomeando = false }, acoes.renomear)
}

@Composable
private fun Boasvindas(estado: Estado, temChave: Boolean, acoes: AcoesDaConversa, comecar: (String) -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) { NucleoDoDono(androidx.compose.ui.platform.LocalContext.current.applicationContext as ai.kouran.pessoal.Kouran, 0, estado, Modifier.size(min(maxWidth, 440.dp))) }
        Pontinhos()
        Text(marca("Olá! Eu sou o "), Modifier.padding(top = 14.dp).semantics { heading() }, Cores.branco, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Text("Seu assistente de IA avançado.\nComo posso te ajudar hoje?", Modifier.padding(16.dp, 8.dp), Cores.suave, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
        if (!temChave) Row(Modifier.padding(16.dp, 6.dp).clip(RoundedCornerShape(18.dp)).background(Cores.aceso).clickable(role = Role.Button, onClick = acoes.abrirModelos).padding(18.dp, 13.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(Icones.chave, null, Modifier.size(20.dp), Cores.branco); Text("Adicionar uma chave grátis para conversar", color = Cores.branco, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        Column(Modifier.widthIn(max = 640.dp).padding(16.dp, 8.dp), Arrangement.spacedBy(10.dp)) {
            for (par in atalhos.chunked(2)) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                for (a in par) {
                    val forma = RoundedCornerShape(16.dp)
                    Column(Modifier.weight(1f).heightIn(min = 104.dp).clip(forma).background(Cores.vidro).border(1.dp, Cores.borda, forma).clickable(role = Role.Button) { comecar(a.comeco) }.padding(14.dp), Arrangement.spacedBy(5.dp)) {
                        Icon(a.icone, null, Modifier.size(22.dp), Cores.violeta)
                        Text(a.titulo, color = Cores.branco, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(a.texto, color = Cores.suave, fontSize = 13.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }

/** Quando foi um agente que falou, o rosto e a cor dele vêm na frente. */
@Composable
private fun Autor(m: Mensagem) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as ai.kouran.pessoal.Kouran
    val todos by app.cerebro.ajudantes.collectAsState()
    val a = todos.firstOrNull { it.papel == ai.kouran.pessoal.conversa.Papel.AGENTE && m.modelo.startsWith(it.nome + " · ") } ?: return
    val f = app.formas.doAgente(a.id)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { ai.kouran.pessoal.nucleo.NucleoDeAgente(f, Estado.REPOUSO, Modifier.size(44.dp), a.id, parado = true); Text(a.nome, color = androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.Color(f.cor1), Cores.branco, .35f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

/** Os pontos sob o núcleo, só enfeite da referência. */
@Composable
private fun Pontinhos() = Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
    listOf(4, 5, 8, 5, 4).forEachIndexed { i, lado -> Box(Modifier.size(lado.dp).clip(CircleShape).background(if (i == 2) Cores.violeta else Cores.borda)) }
}

@OptIn(FlowPreview::class)
@Composable
private fun Conversa(tela: Tela, lendo: Long, acoes: AcoesDaConversa, lendoAntigas: (Boolean) -> Unit) {
    val lista = rememberLazyListState()
    var corrigindo by remember { mutableStateOf<Mensagem?>(null) }
    val total = tela.mensagens.size + (if (tela.ocupado || tela.aviso != null) 1 else 0) + (if (tela.guardou != null) 1 else 0) + if (!tela.ocupado && tela.cheia) 1 else 0
    val noFim = !lista.canScrollForward
    val extra = if (tela.origem != 0L) 1 else 0
    LaunchedEffect(total) { if (total > 0) lista.animateScrollToItem(total - 1 + extra, 100_000) }
    // Acompanha a resposta só se a pessoa já estava no fim. Quem subiu para ler não é puxado de volta.
    LaunchedEffect(tela.escrevendo) { if (noFim && total > 0) lista.scrollToItem(total - 1 + extra, 100_000) }
    LaunchedEffect(lista) { snapshotFlow { lista.layoutInfo.let { i -> (i.visibleItemsInfo.lastOrNull()?.index ?: 0) < i.totalItemsCount - 2 } }.collectLatest { lendoAntigas(it) } }
    DisposableEffect(Unit) { onDispose { lendoAntigas(false) } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), lista, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (tela.origem != 0L) item("origem") { TextButton(acoes.abrirOrigem) { Icon(Icones.voltar, null, Modifier.size(16.dp), Cores.lavanda); Text("  Ver a conversa anterior", color = Cores.lavanda, fontSize = 14.sp) } }
        itemsIndexed(tela.mensagens, key = { _, m -> m.id }) { i, m ->
            if (m.papel == "user") MinhaFala(m, !tela.ocupado, acoes, { corrigindo = m }) { acoes.copiar(m.texto) }
            else Resposta(m, i == tela.mensagens.lastIndex && !tela.ocupado, lendo == m.id || lendo == Voz.AGORA && i == tela.mensagens.lastIndex, acoes)
        }
        if (tela.ocupado) item("escrevendo") {
            Balao {
                if (tela.vez != 0L) Autor(Mensagem(0, "assistant", "", 0, (( androidx.compose.ui.platform.LocalContext.current.applicationContext as ai.kouran.pessoal.Kouran).cerebro.ajudantes.value.firstOrNull { it.id == tela.vez }?.nome ?: "") + " · "))
                if (tela.escrevendo.isNullOrBlank()) Text(tela.etapa, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Cores.suave, fontSize = 16.sp)
                else { TextoRico(tela.escrevendo, acoes.copiar); if (tela.etapa.isNotEmpty()) Text(tela.etapa, color = Cores.suave, fontSize = 14.sp) }
            }
        } else if (tela.aviso != null) item("aviso") {
            Balao(Modifier.alvo(ALVO_ERRO)) {
                Text(tela.aviso.texto, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, Cores.branco, fontSize = 16.sp, lineHeight = 23.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(acoes.refazer) { Text("Tentar de novo", color = Cores.lavanda, fontSize = 15.sp) }
                    TextButton(acoes.abrirModelos) { Text("Ver modelos", color = Cores.lavanda, fontSize = 15.sp) }
                }
            }
        }
        if (tela.guardou != null) item("guardou") {
            Row(Modifier.fillMaxWidth().alvo(ALVO_MEMORIA), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Icon(Icones.memoria, null, Modifier.size(18.dp), Cores.lavanda)
                Text("Memória atualizada: ${tela.guardou.texto}", Modifier.weight(1f).clickable(onClickLabel = "Ver a memória", onClick = acoes.abrirMemoria).padding(vertical = 10.dp), Cores.lavanda, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                TextButton(acoes.desfazerMemoria) { Text("Desfazer", color = Cores.suave, fontSize = 14.sp) }
            }
        }
        if (!tela.ocupado && tela.cheia) item("cheia") {
            Cartao("Esta conversa está cheia", Modifier.alvo(ALVO_CHEIA)) {
                Text("Ela passou do tamanho que um modelo consegue ler de uma vez. Nada se perde: posso seguir aqui com o começo resumido, ou abrir um novo chat que já sabe de tudo.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                Button(acoes.continuar, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Continuar em um novo chat") }
                TextButton(acoes.seguirAqui, Modifier.fillMaxWidth()) { Text("OK, seguir aqui", color = Cores.lavanda, fontSize = 15.sp) }
            }
        }
        // O chão do núcleo: a última mensagem nunca fica embaixo dele.
        item("folga") { Box(Modifier.fillMaxWidth().height(92.dp).alvo(ALVO_FIM)) }
    }
    corrigindo?.let { m -> PedirTexto("Editar mensagem", m.texto, "Enviar", 10, { corrigindo = null }) { acoes.corrigir(m, it) } }
}

private fun hora(quando: Long) = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR")).format(Date(quando))

@Composable
private fun MinhaFala(m: Mensagem, podeEditar: Boolean, acoes: AcoesDaConversa, editar: () -> Unit, copiar: () -> Unit) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
    val forma = RoundedCornerShape(20.dp, 6.dp, 20.dp, 20.dp)
    m.anexos.forEach { a -> if (a.tipo == Tipo.IMAGEM) Imagem(a, acoes.imagem.gaveta, Modifier.padding(bottom = 6.dp).widthIn(max = 220.dp)) else Arquivo(a) }
    Column(Modifier.widthIn(max = 480.dp).padding(start = 48.dp).clip(forma).background(Cores.aceso).padding(15.dp, 11.dp), horizontalAlignment = Alignment.End) {
        SelectionContainer { Text(m.texto, color = Cores.branco, fontSize = 16.sp, lineHeight = 23.sp) }
        Text(hora(m.quando), color = Cores.lavanda, fontSize = 12.sp)
    }
    Row { BotaoSolto(Icones.copiar, "Copiar mensagem", aoTocar = copiar); BotaoSolto(Icones.lapis, "Editar mensagem", podeEditar, editar) }
}

@Composable
private fun Resposta(m: Mensagem, ultima: Boolean, lendo: Boolean, acoes: AcoesDaConversa) = Balao {
    Autor(m)
    SelectionContainer { TextoRico(m.texto, acoes.copiar) }
    m.anexos.filter { it.tipo == Tipo.IMAGEM }.forEach { a ->
        Imagem(a, acoes.imagem.gaveta, Modifier.fillMaxWidth())
        Row { BotaoSolto(Icones.baixar, "Salvar na galeria") { acoes.imagem.salvar(a) }; BotaoSolto(Icones.compartilhar, "Compartilhar imagem") { acoes.imagem.compartilhar(a) } }
    }
    m.anexos.filter { it.tipo == Tipo.FONTE }.takeIf { it.isNotEmpty() }?.let { fontes ->
        // O conteúdo já está na resposta. Quem quiser conferir abre a lista.
        var abertas by remember(m.id) { mutableStateOf(false) }
        Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { abertas = !abertas }.padding(vertical = 8.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { Icon(Icones.globo, null, Modifier.size(15.dp), Cores.suave); Text("Li ${fontes.size} ${if (fontes.size == 1) "página" else "páginas"}", color = Cores.suave, fontSize = 13.sp); Icon(if (abertas) Icones.abaixo else Icones.seta, null, Modifier.size(13.dp), Cores.suave) }
        if (abertas) fontes.forEach { f -> Text(f.nome, Modifier.clickable(role = Role.Button) { acoes.imagem.abrirLink(f.onde) }.padding(vertical = 5.dp), Cores.lavanda, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textDecoration = TextDecoration.Underline) }
    }
    if (!m.inteira) Text("Resposta incompleta", color = Cores.suave, fontSize = 13.sp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        BotaoSolto(if (lendo) Icones.parar else Icones.som, if (lendo) "Parar de ler" else "Ouvir resposta") { if (lendo) acoes.voz.calar() else acoes.voz.ler(m.id, m.texto) }
        BotaoSolto(Icones.copiar, "Copiar resposta") { acoes.copiar(m.texto) }
        BotaoSolto(Icones.compartilhar, "Compartilhar resposta") { acoes.compartilhar(m.texto) }
        if (ultima) BotaoSolto(Icones.refazer, "Refazer resposta", aoTocar = acoes.refazer)
        Text(listOf(m.modelo.substringAfterLast(" · "), hora(m.quando)).filter { it.isNotEmpty() }.joinToString(" · "), Modifier.padding(start = 4.dp), Cores.suave, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Fala do Khaoryn. O núcleo não mora mais aqui: ele passeia por cima da conversa, no Companheiro. */
@Composable
private fun Balao(modifier: Modifier = Modifier, conteudo: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().padding(end = 20.dp)) {
    val forma = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp)
    Column(modifier.widthIn(max = 640.dp).clip(forma).background(Cores.vidro).border(1.dp, Cores.borda, forma).padding(15.dp, 12.dp), Arrangement.spacedBy(8.dp)) { conteudo() }
}

@Composable
private fun Escrita(rascunho: TextFieldState, anexos: List<Anexo>, ocupado: Boolean, foco: FocusRequester, acoes: AcoesDaConversa) {
    val forma = RoundedCornerShape(28.dp)
    var escolhendo by remember { mutableStateOf(false) }
    if (anexos.isNotEmpty()) LazyRow(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(anexos) { a -> Row(verticalAlignment = Alignment.CenterVertically) { if (a.tipo == Tipo.IMAGEM) Imagem(a, acoes.imagem.gaveta, Modifier.size(64.dp)) else Arquivo(a); BotaoSolto(Icones.fechar, "Tirar ${a.nome}") { acoes.imagem.tirar(a) } } }
    }
    Row(Modifier.fillMaxWidth().padding(12.dp, 8.dp).clip(forma).background(Cores.vidro).border(1.dp, Cores.borda, forma).padding(5.dp), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
        Box {
            BotaoSolto(Icones.mais, "Anexar", !ocupado) { escolhendo = true }
            DropdownMenu(escolhendo, { escolhendo = false }, containerColor = Cores.cartaoAlto) {
                @Composable fun opcao(nome: String, icone: ImageVector, acao: () -> Unit) = DropdownMenuItem({ Text(nome, color = Cores.branco, fontSize = 16.sp) }, { escolhendo = false; acao() }, leadingIcon = { Icon(icone, null, Modifier.size(20.dp), Cores.lavanda) })
                opcao("Fotos", Icones.imagem) { acoes.imagem.anexar(Origem.FOTOS) }
                opcao("Câmera", Icones.camera) { acoes.imagem.anexar(Origem.CAMERA) }
                opcao("Arquivo", Icones.arquivo) { acoes.imagem.anexar(Origem.ARQUIVO) }
                opcao("Criar imagem", Icones.brilho) { rascunho.setTextAndPlaceCursorAtEnd("Crie uma imagem de "); foco.requestFocus() }
                opcao("Pesquisar na internet", Icones.globo) { rascunho.setTextAndPlaceCursorAtEnd("Pesquise na internet: "); foco.requestFocus() }
            }
        }
        BasicTextField(
            rascunho, Modifier.weight(1f).heightIn(min = 48.dp).padding(vertical = 13.dp).focusRequester(foco).semantics { contentDescription = "Mensagem" }, textStyle = TextStyle(Cores.branco, 16.sp, lineHeight = 22.sp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), lineLimits = TextFieldLineLimits.MultiLine(1, 6), cursorBrush = SolidColor(Cores.violeta),
            decorator = { campo -> Box { if (rascunho.text.isEmpty()) Text("Pergunte ao Khaoryn…", color = Cores.suave, fontSize = 16.sp); campo() } },
        )
        if (ocupado) BotaoRedondo(Icones.parar, "Parar resposta", aceso = true, aoTocar = acoes.parar)
        else if (rascunho.text.isBlank() && anexos.isEmpty()) BotaoRedondo(Icones.microfone, "Perguntar por voz", aceso = true, aoTocar = acoes.ouvir)
        else BotaoRedondo(Icones.enviar, "Enviar", aceso = true) { val texto = rascunho.text.toString(); rascunho.clearText(); acoes.enviar(texto) }
    }
}

/** Fica no lugar da caixa de escrever enquanto a voz é gravada e transformada em texto. */
@Composable
private fun Ouvindo(voz: EstadoDaVoz, acoes: Voz) {
    val forma = RoundedCornerShape(28.dp)
    val niveis = remember { mutableStateListOf(*Array(26) { 0f }) }
    LaunchedEffect(voz.nivel) { niveis.removeAt(0); niveis.add(voz.nivel) }
    Row(Modifier.fillMaxWidth().padding(12.dp, 8.dp).clip(forma).background(Cores.vidro).border(1.dp, Cores.roxo, forma).padding(5.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        BotaoRedondo(Icones.fechar, "Cancelar voz", aoTocar = acoes::cancelar)
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            if (voz.etapa == Etapa.OUVINDO) Canvas(Modifier.fillMaxWidth().height(24.dp)) {
                val passo = size.width / niveis.size
                niveis.forEachIndexed { i, n -> val alto = (3.dp.toPx() + n * (size.height - 3.dp.toPx())); drawRoundRect(Cores.violeta, Offset(i * passo, (size.height - alto) / 2), Size(passo * .5f, alto), CornerRadius(passo)) }
            }
            Text(voz.parcial.ifEmpty { if (voz.etapa == Etapa.OUVINDO) "Ouvindo… (${voz.quem})" else "Entendendo… (${voz.quem})" }, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Cores.suave, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (voz.etapa == Etapa.OUVINDO) BotaoRedondo(Icones.certo, "Terminei de falar", aceso = true, aoTocar = acoes::pronto)
    }
}

@Composable
private fun AvisoDaVoz(voz: EstadoDaVoz, acoes: Voz) = Row(Modifier.alvo(ALVO_ERRO).fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(18.dp)).background(Cores.cartaoAlto).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(voz.aviso, Modifier.weight(1f).padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Assertive }, Cores.branco, fontSize = 15.sp, lineHeight = 20.sp)
    if (voz.temGravacao) TextButton(acoes::tentarDeNovo) { Text("Tentar de novo", color = Cores.lavanda) }
    BotaoSolto(Icones.fechar, "Fechar aviso", aoTocar = acoes::esquecerAviso)
}

@Composable
private fun Imagem(a: Anexo, gaveta: Gaveta, modifier: Modifier) {
    val foto by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, a) { value = withContext(Dispatchers.IO) { gaveta.miniatura(a, 1_024)?.asImageBitmap() } }
    foto?.let { Image(it, a.nome, modifier.clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.FillWidth) }
}

@Composable
private fun Arquivo(a: Anexo) = Row(Modifier.padding(bottom = 6.dp).widthIn(max = 260.dp).clip(RoundedCornerShape(14.dp)).background(Cores.cartaoAlto).padding(12.dp, 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Icon(Icones.arquivo, null, Modifier.size(20.dp), Cores.lavanda); Text(a.nome, color = Cores.branco, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
