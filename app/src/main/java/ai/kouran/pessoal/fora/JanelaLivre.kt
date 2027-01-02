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
import ai.kouran.pessoal.Destino
import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.conversa.Escolha
import ai.kouran.pessoal.conversa.custo
import ai.kouran.pessoal.conversa.Papel
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.tela.ALVO_ESCRITA
import ai.kouran.pessoal.tela.ALVO_FIM
import ai.kouran.pessoal.tela.Alvos
import ai.kouran.pessoal.tela.Turma
import ai.kouran.pessoal.tela.LocalAlvos
import ai.kouran.pessoal.tela.alvo
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.tela.BotaoRedondo
import ai.kouran.pessoal.tela.BotaoSolto
import ai.kouran.pessoal.tela.Cores
import ai.kouran.pessoal.tela.EscolherRitmo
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
    val mover: (Int, Int) -> Unit, val lugar: () -> Pair<Int, Int>, val medida: () -> Pair<Int, Int>, val esticar: (Int, Int) -> Unit, val esticarEsquerda: (Int, Int) -> Unit, val lembrar: () -> Unit,
    val focar: (Boolean) -> Unit, val minimizar: () -> Unit, val fechar: () -> Unit, val esconder: () -> Unit, val mudou: () -> Unit, val abrirTela: (Destino) -> Unit, val abrirApp: (String) -> Unit,
)

/** Arrasta pela posição na tela, e não na janela: como a janela anda junto com o dedo, a conta pela janela tremeria. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.arrastar(comecar: () -> Pair<Int, Int>, levar: (Int, Int) -> Unit, soltar: () -> Unit, lado: Int = 1): Modifier {
    // Guardado entre desenhos da tela: sem isto, uma resposta chegando no meio do arrasto fazia a janela pular.
    val dedo = remember { floatArrayOf(0f, 0f, 0f, 0f) }
    return pointerInteropFilter { e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { val (a, b) = comecar(); dedo[0] = e.rawX; dedo[1] = e.rawY; dedo[2] = a.toFloat(); dedo[3] = b.toFloat() }
            MotionEvent.ACTION_MOVE -> levar((dedo[2] + (e.rawX - dedo[0]) * lado).toInt(), (dedo[3] + e.rawY - dedo[1]).toInt())
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> soltar()
        }
        true
    }
}

private enum class Aba { CONVERSA, OPCOES, CONVERSAS, MODELOS, AGENTES, VISUAL }

/** A conversa em uma janela livre: o núcleo passeia dentro dela, e tudo que o app faz está a um ou dois toques. */
@Composable
fun JanelaLivre(app: Kouran, acoes: AcoesDaJanela) = TemaKouran { CompositionLocalProvider(LocalAlvos provides remember { Alvos() }) {
    val tela by app.cerebro.tela.collectAsState()
    val voz by app.voz.estado.collectAsState()
    val escuta by Escuta.estado.collectAsState()
    val pediuOpcoes by NucleoFlutuante.opcoesAbertas.collectAsState()
    val recado by NucleoFlutuante.recado.collectAsState()
    val falando by app.voz.falante.falando.collectAsState()
    var aba by remember { mutableStateOf(if (pediuOpcoes) Aba.OPCOES else Aba.CONVERSA) }
    LaunchedEffect(pediuOpcoes) { if (pediuOpcoes) { aba = Aba.OPCOES; NucleoFlutuante.opcoesAbertas.value = false } }
    val forma = RoundedCornerShape(30.dp)
    fun ir(para: Aba) { NucleoFlutuante.mexeu(); aba = para }
    fun mandar(texto: String) { NucleoFlutuante.mexeu(); aba = Aba.CONVERSA; NucleoFlutuante.recado.value = ""; app.voz.calar(); app.cerebro.enviar(texto); if (app.guardado.leitura == Leitura.SEMPRE) app.voz.acompanhar() }
    val ouvindo = escuta == Ouvindo.PEDIDO || escuta == Ouvindo.CONVERSANDO || voz.etapa == Etapa.OUVINDO
    val estado = if (ouvindo) Estado.OUVINDO else if (escuta == Ouvindo.ENTENDENDO && !tela.ocupado) Estado.PENSANDO else voz.nucleo ?: tela.estado
    // Chamado pela voz, a conversa volta para a frente.
    LaunchedEffect(ouvindo) { if (ouvindo) aba = Aba.CONVERSA }
    Box(Modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(2.dp).clip(forma).background(Brush.verticalGradient(listOf(Cores.cartaoAlto, Cores.fundo))).border(1.5.dp, Brush.linearGradient(listOf(Cores.violeta, Cores.roxo.copy(alpha = .35f), Cores.lavanda.copy(alpha = .8f))), forma)) {
        val pequena = maxHeight < 300.dp; val estreita = maxWidth < 260.dp
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().arrastar(acoes.lugar, acoes.mover, acoes.lembrar).semantics { contentDescription = "Arraste para mover a janela" }.padding(top = 8.dp, bottom = 2.dp), Alignment.Center) { Box(Modifier.size(44.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Cores.lavanda.copy(alpha = .55f))) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (aba != Aba.CONVERSA) BotaoSolto(Icones.voltar, "Voltar na janela") { ir(if (aba == Aba.OPCOES) Aba.CONVERSA else Aba.OPCOES) }
                Column(Modifier.weight(1f).arrastar(acoes.lugar, acoes.mover, acoes.lembrar).padding(start = if (aba == Aba.CONVERSA) 14.dp else 2.dp, top = 4.dp, bottom = 4.dp)) {
                    if (aba == Aba.CONVERSA) Text(marca(), color = Cores.branco, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    else Text(when (aba) { Aba.OPCOES -> "Tudo do app"; Aba.CONVERSAS -> "Conversas"; Aba.MODELOS -> "Modelos"; Aba.AGENTES -> "Agentes"; else -> "Janela e núcleo" }, color = Cores.branco, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (!pequena) Text(when { ouvindo -> "Ouvindo você"; tela.ocupado -> tela.etapa.ifEmpty { "Respondendo" }; estado == Estado.PENSANDO -> "Entendendo"; falando != 0L -> "Falando"; else -> "Por aqui" },
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Cores.suave, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (aba == Aba.CONVERSA) BotaoSolto(Icones.camadas, "Opções do núcleo") { ir(Aba.OPCOES) }
                if (!estreita) BotaoSolto(Icones.abaixo, "Minimizar") { acoes.minimizar() }
                BotaoSolto(Icones.fechar, "Fechar janela") { acoes.fechar() }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { when (aba) {
                Aba.CONVERSA -> Falas(app, recado)
                Aba.OPCOES -> Tudo(app, acoes, ::ir, ::mandar)
                Aba.CONVERSAS -> Lista { val l by app.cerebro.conversas.collectAsState(); if (l.isEmpty()) Text("Nenhuma conversa ainda.", color = Cores.suave, fontSize = 15.sp); for (c in l.take(40)) Item(Icones.conversa, c.titulo.ifBlank { "Conversa" }, "", c.id == tela.conversa) { app.cerebro.abrir(c.id); ir(Aba.CONVERSA) } }
                Aba.MODELOS -> Lista {
                    val fixado by app.modelos.fixado.collectAsState(); val contas by app.modelos.contas.collectAsState()
                    EscolherRitmo(app)
                    Item(Icones.brilho, "Automático", "O melhor grátis para cada pedido", fixado.isEmpty()) { app.modelos.fixar(null, null) }
                    for (c in contas) for (m in c.modelos.filter { it.situacao.serve }.sortedWith(compareBy<ai.kouran.pessoal.conversa.Modelo> { it.situacao.ordem }.thenByDescending { Escolha.qualidade(it.id) }).take(60)) Item(Icones.modelo, m.nome, c.nome + m.custo(c), fixado == c.servico + "\n" + m.id) { app.modelos.fixar(c, m) }
                    Item(Icones.mais, "Adicionar chave e ver todos", "", false) { acoes.abrirTela(Destino.MODELOS) }
                }
                Aba.AGENTES -> Lista {
                    val todos by app.cerebro.ajudantes.collectAsState()
                    Text("Toque para pôr ou tirar da conversa. Dá para chamar quantos quiser.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
                    for (a in todos.filter { it.papel == Papel.AGENTE }) Item(Icones.pessoa, a.nome, a.descricao, a.id in tela.presentes) { app.cerebro.turma(a.id, a.id !in tela.presentes) }
                    Item(Icones.mais, "Criar e editar agentes", "", false) { acoes.abrirTela(Destino.AGENTES) }
                }
                Aba.VISUAL -> Visual(app, acoes)
            } }
            tela.pergunta?.let { p ->
                Pergunta(p)
            }
            // O núcleo passeia só acima daqui.
            if (aba == Aba.CONVERSA) Column(Modifier.alvo(ALVO_ESCRITA)) {
            if (tela.pergunta == null && !pequena) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
                val minhas by app.guardado.regrasAgora.collectAsState()
                // Os botões que o dono mandou criar vêm primeiro. Segurar não apaga: quem apaga é ele, pedindo.
                minhas.orEmpty().filter { it.ligada && it.gatilho == ai.kouran.pessoal.acao.Gatilho.BOTAO }.forEach { r -> Ficha(Icones.brilho, r.nome, !tela.ocupado) { app.executar(r) } }
                Ficha(Icones.busca, "Analisar a tela", !tela.ocupado) { mandar(ANALISAR) }
                Ficha(Icones.conversa, "Mensagens", !tela.ocupado) { mandar(MENSAGENS) }
                Ficha(Icones.telefone, "Ligar", true) { acoes.abrirApp("ligar") }
                Ficha(Icones.mais, "Nova conversa", true) { app.cerebro.nova() }
                Ficha(Icones.camadas, "Mais", true) { ir(Aba.OPCOES) }
            }
            Escrita(app, tela.ocupado, voz.etapa == Etapa.OUVINDO, acoes, ::mandar)
            }
        }
        // O mesmo núcleo que acompanha a conversa no app, do tamanho que cabe nesta janela.
        if (aba == Aba.CONVERSA && tela.pergunta == null) Turma(app, tela, estado, true, false, Sinais.agito, if (pequena) 58.dp else 82.dp)
    }
        // Fora do recorte arredondado: o dedo costuma pegar bem na quina. Os dois cantos de baixo esticam a janela para qualquer tamanho, como na janela livre do Xiaomi.
        Canto(Modifier.align(Alignment.BottomEnd).arrastar(acoes.medida, acoes.esticar, acoes.lembrar).semantics { contentDescription = "Arraste para mudar o tamanho" }, false)
        Canto(Modifier.align(Alignment.BottomStart).arrastar(acoes.medida, acoes.esticarEsquerda, acoes.lembrar, -1).semantics { contentDescription = "Arraste para mudar o tamanho pela esquerda" }, true)
    }
} }

@Composable
internal fun Pergunta(p: ai.kouran.pessoal.conversa.Consulta) = Column(Modifier.fillMaxWidth().background(Cores.cartaoAlto).padding(12.dp), Arrangement.spacedBy(8.dp)) {
    Text(p.texto, Modifier.heightIn(max = 130.dp).verticalScroll(rememberScrollState()), Cores.branco, fontSize = 15.sp, lineHeight = 20.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton({ p.resposta.complete(false) }, Modifier.weight(1f)) { Text("Cancelar", color = Cores.branco, maxLines = 1) }
        Button({ p.resposta.complete(true) }, Modifier.weight(1f)) { Text("Pode", maxLines = 1) }
    }
}

/** A imagem que ele mandou, dentro da janela. Tocar abre no app. */
@Composable
private fun Retrato(app: Kouran, a: ai.kouran.pessoal.anexo.Anexo) {
    val foto by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, a) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { app.gaveta.miniatura(a, 900) }.getOrNull() } }
    foto?.let { androidx.compose.foundation.Image(it.asImageBitmap(), "Imagem enviada pelo Khaoryn", Modifier.fillMaxWidth().heightIn(max = 260.dp).clip(RoundedCornerShape(12.dp))) }
}

private const val ANALISAR = "Analise o que está na tela aberta agora e me diga o mais importante."
private const val MENSAGENS = "Entre no WhatsApp e veja quais são as mensagens pendentes."

@Composable
internal fun Canto(onde: Modifier, esquerda: Boolean) = Canvas(onde.size(40.dp)) {
    val g = 3.dp.toPx(); val m = 7.dp.toPx(); val raio = 20.dp.toPx()
    drawArc(Cores.lavanda.copy(alpha = .9f), if (esquerda) 90f else 0f, 90f, false, Offset(if (esquerda) m else size.width - m - raio * 2, size.height - m - raio * 2), androidx.compose.ui.geometry.Size(raio * 2, raio * 2), style = Stroke(g, cap = StrokeCap.Round))
}

@Composable
internal fun Lista(dentro: @Composable () -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 34.dp), Arrangement.spacedBy(6.dp)) { dentro() }

@Composable
internal fun Item(icone: ImageVector, nome: String, detalhe: String, escolhido: Boolean, aoTocar: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().clip(forma).background(if (escolhido) Cores.aceso else SolidColor(Cores.cartao)).border(1.dp, if (escolhido) Cores.violeta else Cores.borda, forma).clickable(role = Role.Button, onClick = aoTocar).heightIn(min = 48.dp).padding(12.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Icon(if (escolhido) Icones.certo else icone, null, Modifier.size(18.dp), Cores.lavanda)
        Column(Modifier.weight(1f)) { Text(nome, color = Cores.branco, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); if (detalhe.isNotEmpty()) Text(detalhe, color = Cores.suave, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** Um quadrado com ícone e nome. Aceso quando é uma chave ligada. */
@Composable
private fun Quadrado(icone: ImageVector, nome: String, aceso: Boolean = false, aoTocar: () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    Column(Modifier.size(92.dp, 78.dp).clip(forma).background(if (aceso) Cores.aceso else SolidColor(Cores.cartaoAlto)).border(1.dp, if (aceso) Cores.violeta else Cores.borda, forma).clickable(role = Role.Button, onClick = aoTocar).semantics { selected = aceso }.padding(6.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(icone, null, Modifier.size(22.dp), if (aceso) Cores.branco else Cores.lavanda)
        Text(nome, Modifier.padding(top = 5.dp), Cores.branco, fontSize = 12.sp, lineHeight = 14.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Grade(nome: String, dentro: @Composable () -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    Text(nome, color = Cores.violeta, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { dentro() }
}

/** Tudo que o app tem. O que cabe na janela abre nela; o resto abre na folha por cima do app de baixo. */
@Composable
private fun Tudo(app: Kouran, acoes: AcoesDaJanela, ir: (Aba) -> Unit, mandar: (String) -> Unit) {
    val g = app.guardado
    var direto by remember { mutableStateOf(g.direto) }; var afundo by remember { mutableStateOf(g.afundo) }; var le by remember { mutableStateOf(g.leitura) }; var escuta by remember { mutableStateOf(g.escuta && Escuta.ensinado(app, Escuta.NOME)) }; var memoria by remember { mutableStateOf(g.memoria) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, bottom = 34.dp), Arrangement.spacedBy(14.dp)) {
        Grade("Fazer agora") {
            Quadrado(Icones.telefone, "Ligar") { acoes.abrirApp("ligar") }
            Quadrado(Icones.busca, "Analisar a tela") { mandar(ANALISAR) }
            Quadrado(Icones.imagem, "Olhar a tela") { mandar("Tire uma foto da tela aberta agora e me diga o que você vê.") }
            Quadrado(Icones.conversa, "Mensagens") { mandar(MENSAGENS) }
            Quadrado(Icones.sino, "Notificações") { mandar("O que chegou nas minhas notificações?") }
            Quadrado(Icones.globo, "Notícias") { mandar("Pesquise as últimas notícias de hoje e resuma as principais.") }
            Quadrado(Icones.arquivo, "Foto ou arquivo") { acoes.abrirTela(Destino.INICIO) }
        }
        Grade("Conversa") {
            Quadrado(Icones.mais, "Nova") { app.cerebro.nova(); ir(Aba.CONVERSA) }
            Quadrado(Icones.historico, "Conversas") { app.cerebro.atualizarLista(); ir(Aba.CONVERSAS) }
            Quadrado(Icones.modelo, "Modelo") { ir(Aba.MODELOS) }
            Quadrado(Icones.pessoa, "Agentes") { ir(Aba.AGENTES) }
        }
        Grade("Ligar e desligar") {
            Quadrado(Icones.som, if (le == Leitura.SEMPRE) "Fala tudo" else if (le == Leitura.NUNCA) "Calado" else "Fala se eu falo", le != Leitura.NUNCA) { le = when (le) { Leitura.QUANDO_FALO -> Leitura.SEMPRE; Leitura.SEMPRE -> Leitura.NUNCA; else -> Leitura.QUANDO_FALO }; g.leitura = le; if (le == Leitura.NUNCA) app.voz.calar() }
            Quadrado(Icones.microfone, "Ouvir meu nome", escuta) { if (!Escuta.ensinado(app, Escuta.NOME)) acoes.abrirTela(Destino.ENSINAR) else if (escuta) { escuta = false; g.escuta = false; Escuta.desligar(app) } else { g.escuta = true; acoes.abrirTela(Destino.FORA) } }
            Quadrado(Icones.certo, "Obedecer na hora", direto) { direto = !direto; g.direto = direto }
            Quadrado(Icones.brilho, "Pensar a fundo", afundo) { afundo = !afundo; g.afundo = afundo }
            Quadrado(Icones.memoria, "Lembrar de mim", memoria) { memoria = !memoria; g.memoria = memoria }
        }
        Grade("Abrir") {
            Quadrado(Icones.ajustes, "Janela e núcleo") { ir(Aba.VISUAL) }
            Quadrado(Icones.brilho, "Aparência e personalidade") { acoes.abrirTela(Destino.PERSONALIZAR) }
            Quadrado(Icones.brilho, "Funções e botões") { acoes.abrirTela(Destino.FUNCOES) }
            Quadrado(Icones.sino, "Lembretes") { acoes.abrirTela(Destino.AGENDA) }
            Quadrado(Icones.memoria, "Memória") { acoes.abrirTela(Destino.MEMORIA) }
            Quadrado(Icones.camadas, "Habilidades") { acoes.abrirTela(Destino.AGENTES) }
            Quadrado(Icones.som, "Vozes") { acoes.abrirTela(Destino.VOZES) }
            Quadrado(Icones.chave, "Cópia e cadeado") { acoes.abrirTela(Destino.GUARDA) }
            Quadrado(Icones.celular, "Fora do app") { acoes.abrirTela(Destino.FORA) }
            Quadrado(Icones.ajustes, "Configurações") { acoes.abrirTela(Destino.AJUSTES) }
            Quadrado(Icones.celular, "App inteiro") { acoes.abrirApp("") }
        }
    }
}

@Composable
private fun Visual(app: Kouran, acoes: AcoesDaJanela) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, bottom = 34.dp), Arrangement.spacedBy(12.dp)) {
    val g = app.guardado
    var bolha by remember { mutableFloatStateOf(g.bolha.toFloat()) }; var chamar by remember { mutableStateOf(g.soQuandoChamar) }
    Text("Para mudar o tamanho da janela, puxe qualquer um dos dois cantos de baixo. Ela guarda o último tamanho e lugar.", color = Cores.suave, fontSize = 14.sp, lineHeight = 19.sp)
    Text("Tamanho do núcleo flutuante", color = Cores.branco, fontSize = 15.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Slider(bolha, { bolha = it; g.bolha = it.toInt() }, Modifier.weight(1f).semantics { contentDescription = "Tamanho do núcleo flutuante" }, valueRange = 40f..200f, onValueChangeFinished = { acoes.mudou() })
        Box(Modifier.size(64.dp), Alignment.Center) { Box(Modifier.size((bolha / 200 * 64).dp).clip(CircleShape).background(Brush.radialGradient(listOf(Cores.fundo, Cores.roxo, Cores.violeta)))) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("Só aparecer quando eu chamar", color = Cores.branco, fontSize = 15.sp); Text("Pela voz ou pela notificação.", color = Cores.suave, fontSize = 13.sp) }
        Switch(chamar, { chamar = it; g.soQuandoChamar = it; acoes.mudou() }, Modifier.semantics { contentDescription = "Só aparecer quando eu chamar" })
    }
    Ficha(Icones.fechar, "Esconder a bolinha por enquanto", true) { acoes.esconder() }
    Ficha(Icones.brilho, "Cores e personalidade", true) { acoes.abrirTela(Destino.PERSONALIZAR) }
}

@Composable
private fun Ficha(icone: ImageVector, nome: String, ligada: Boolean, aoTocar: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Row(Modifier.heightIn(min = 40.dp).clip(forma).background(Cores.cartaoAlto).border(1.dp, Cores.borda, forma).clickable(ligada, role = Role.Button, onClick = aoTocar).padding(horizontal = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Icon(icone, null, Modifier.size(16.dp), Cores.lavanda); Text(nome, color = if (ligada) Cores.branco else Cores.suave, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
internal fun Falas(app: Kouran, recado: String, cerebro: ai.kouran.pessoal.conversa.Cerebro = app.cerebro) {
    val tela by cerebro.tela.collectAsState()
    val lista = rememberLazyListState()
    val total = tela.mensagens.size + 1
    LaunchedEffect(total, tela.escrevendo, tela.aviso, recado) { lista.scrollToItem(total, 100_000) }
    fun copiar(t: String) { app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Khaoryn", t)) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp), lista, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Box(Modifier.size(6.dp)) }
        if (tela.mensagens.isEmpty() && !tela.ocupado && recado.isEmpty()) item { Text("Estou aqui. Peça por voz ou escreva. Minimize que eu continuo na tela. Diga “já chega” para eu me calar, e “vai embora” para eu sair da tela.", Modifier.padding(8.dp), Cores.suave, fontSize = 15.sp, lineHeight = 21.sp) }
        items(tela.mensagens, key = { it.id }) { m ->
            if (m.papel == "user") Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) { Text(m.texto, Modifier.widthIn(max = 260.dp).clip(RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp)).background(Cores.aceso).padding(12.dp, 8.dp), Cores.branco, fontSize = 15.sp, lineHeight = 20.sp) }
            else Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp)).background(Cores.vidro).padding(12.dp, 8.dp), Arrangement.spacedBy(6.dp)) { TextoRico(m.texto, ::copiar); m.anexos.filter { it.tipo == ai.kouran.pessoal.anexo.Tipo.IMAGEM }.forEach { Retrato(app, it) } }
        }
        item { Column {
            val aviso = recado.ifEmpty { tela.aviso?.texto.orEmpty() }
            if (tela.ocupado) Text(tela.escrevendo.orEmpty().ifBlank { tela.etapa }, Modifier.padding(8.dp), if (tela.escrevendo.isNullOrBlank()) Cores.suave else Cores.branco, fontSize = 15.sp, lineHeight = 21.sp)
            else if (aviso.isNotEmpty()) Text(aviso, Modifier.padding(8.dp), Cores.perigo, fontSize = 15.sp, lineHeight = 21.sp)
            Box(Modifier.alvo(ALVO_FIM).fillMaxWidth().heightIn(min = 4.dp)); Box(Modifier.size(70.dp))
        } }
    }
}

@Composable
internal fun Escrita(app: Kouran, ocupado: Boolean, ouvindo: Boolean, acoes: AcoesDaJanela, mandar: (String) -> Unit, cerebro: ai.kouran.pessoal.conversa.Cerebro = app.cerebro) {
    val rascunho = rememberTextFieldState(); val forma = RoundedCornerShape(24.dp)
    Row(Modifier.fillMaxWidth().padding(start = 30.dp, end = 30.dp, top = 4.dp, bottom = 10.dp).clip(forma).background(Cores.cartao).border(1.dp, Cores.borda, forma).padding(4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        BasicTextField(rascunho, Modifier.weight(1f).padding(start = 12.dp).pointerAntes { NucleoFlutuante.mexeu(); acoes.focar(true) }.onFocusChanged { if (it.isFocused) acoes.focar(true) }.semantics { contentDescription = "Mensagem na janela" }, textStyle = TextStyle(Cores.branco, 15.sp),
            lineLimits = TextFieldLineLimits.MultiLine(1, 3), cursorBrush = SolidColor(Cores.violeta), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            decorator = { campo -> Box { if (rascunho.text.isEmpty()) Text("Peça algo…", color = Cores.suave, fontSize = 15.sp); campo() } })
        if (ocupado) BotaoRedondo(Icones.parar, "Parar", aceso = true) { app.voz.calar(); cerebro.parar() }
        else if (ouvindo) BotaoRedondo(Icones.certo, "Terminei de falar", aceso = true) { app.voz.pronto() }
        else if (rascunho.text.isBlank()) BotaoRedondo(Icones.microfone, "Falar", aceso = true) {
            NucleoFlutuante.mexeu()
            if (app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) NucleoFlutuante.recado.value = "Abra o app e toque no microfone uma vez para autorizar." else app.voz.ouvir(cerebro)
        } else BotaoRedondo(Icones.enviar, "Enviar da janela", aceso = true) { val t = rascunho.text.toString(); rascunho.clearText(); acoes.focar(false); mandar(t) }
    }
}

/** Antes de o campo receber o toque, a janela já precisa aceitar o teclado. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.pointerAntes(acao: () -> Unit) = pointerInteropFilter { if (it.actionMasked == MotionEvent.ACTION_DOWN) acao(); false }
