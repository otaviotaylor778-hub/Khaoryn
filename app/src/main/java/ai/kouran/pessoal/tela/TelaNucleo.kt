package ai.kouran.pessoal.tela

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.nucleo.Acessorio
import ai.kouran.pessoal.nucleo.Aura
import ai.kouran.pessoal.nucleo.Boca
import ai.kouran.pessoal.nucleo.Corpo
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Expressao
import ai.kouran.pessoal.nucleo.Forma
import ai.kouran.pessoal.nucleo.NucleoDeAgente
import ai.kouran.pessoal.nucleo.NucleoVivo
import ai.kouran.pessoal.nucleo.Olhos
import ai.kouran.pessoal.nucleo.Textura
import ai.kouran.pessoal.nucleo.Vivo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.roundToInt

/** Montar um núcleo do zero: corpo, cores, rosto, acessórios, movimento e personalidade, ou a partir de uma imagem. {@code id} 0 é o Khaoryn. */
@Composable
fun TelaNucleo(app: Kouran, id: Long, nome: String, voltar: () -> Unit) {
    BackHandler(onBack = voltar)
    val linha = rememberCoroutineScope(); val formas = app.formas
    val forma = formas.de(id)
    val f = forma ?: Forma()
    fun mudar(nova: Forma) = formas.mudar(id, nova)
    var vivo by remember { mutableStateOf<Vivo?>(null) }; var qual by remember { mutableIntStateOf(0) }
    var recortar by remember { mutableStateOf(true) }; var ultima by remember { mutableStateOf<Any?>(null) }; var recado by remember { mutableStateOf("") }; var fazendo by remember { mutableStateOf(false) }
    fun daImagem(uri: Any) { ultima = uri; fazendo = true; recado = "Transformando a imagem…"; linha.launch { recado = try { mudar(withContext(Dispatchers.Default) { formas.daImagem(id, uri, recortar, f) }); "Pronto! Ele ficou com o corpo e as cores da imagem." } catch (falha: IOException) { falha.message ?: "Não consegui abrir a imagem." } catch (_: SecurityException) { "O Android não deixou abrir a imagem." } finally { fazendo = false } } }
    var pedindo by remember { mutableStateOf(false) }
    val dosArquivos = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(::daImagem) }
    if (pedindo) PedirTexto("Imagem de um site", "", "Usar", 1, { pedindo = false }) { link -> fazendo = true; recado = "Buscando a imagem…"; linha.launch { try { daImagem(app.internet.imagem(link)) } catch (falha: IOException) { fazendo = false; recado = falha.message?.takeIf { it.length > 20 } ?: "Não consegui abrir este endereço. Confira a internet." } } }
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(::daImagem) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho(nome, voltar)
        Box(Modifier.fillMaxWidth().height(230.dp).clickable(role = Role.Button, onClickLabel = "Ver outra expressão") { qual++; Expressao.entries[qual % Expressao.entries.size].let { e -> vivo?.pedir { it.expressar(e, 5f) } } }, Alignment.Center) {
            if (forma == null) NucleoVivo(Estado.REPOUSO, Modifier.size(220.dp), decorativo = true) { } else NucleoDeAgente(forma, Estado.REPOUSO, Modifier.size(230.dp), id, "Núcleo de $nome") { vivo = it }
        }
        Text("Toque nele para ver as expressões", color = Cores.suave, fontSize = 13.sp)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                Ficha("Me surpreenda", false) { mudar(Forma.inventar(System.nanoTime())) }
                Ficha(if (id == 0L) "Voltar à singularidade" else "Voltar ao original", false) { mudarPara(app, id) }
            }
            Cartao("A partir de uma imagem") {
                Text("Use qualquer imagem: da galeria, dos arquivos ou o link de um site. Ela vira o corpo dele, idêntica, e ganha brilho, profundidade e movimento. Fundo escuro vira luz, fundo liso some e uma foto inteira ganha um portal redondo.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                Chave("Recortar o fundo", recortar) { recortar = it; ultima?.let(::daImagem) }
                Button({ escolher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), !fazendo) { Text(if (f.corpo == Corpo.IMAGEM) "Trocar a imagem" else "Escolher imagem") }
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { Ficha("Dos arquivos", false) { if (!fazendo) dosArquivos.launch(arrayOf("image/*")) }; Ficha("Colar link", false) { if (!fazendo) pedindo = true } }
                if (recado.isNotEmpty()) Text(recado, color = Cores.lavanda, fontSize = 14.sp)
                if (f.corpo == Corpo.IMAGEM) {
                    Chave("Desenhar um rosto por cima", f.comRosto) { mudar(f.copy(comRosto = it)) }
                    Text("Sem o rosto desenhado, a imagem fica idêntica e ele se expressa pelo corpo e pelos símbolos. Com ele, os olhos e a boca se mexem de verdade.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
                    if (f.comRosto) Chave("Cobrir o rosto da imagem", f.cobrir) { mudar(f.copy(cobrir = it)) }
                }
            }
            Cartao("Formato") {
                Opcoes(Corpo.entries.filter { it != Corpo.IMAGEM || f.imagem.isNotEmpty() }, f.corpo.takeIf { forma != null }, { it.nome }) { mudar(f.copy(corpo = it)) }
                if (f.corpo.temPartes) Regua("Pontas", f.partes.toFloat(), 3f..16f) { mudar(f.copy(partes = it.roundToInt())) }
                if (f.corpo in listOf(Corpo.ESTRELA, Corpo.FLOR, Corpo.ENGRENAGEM)) Regua("Profundidade", f.recorte, 0f..0.8f) { mudar(f.copy(recorte = it)) }
                if (f.corpo in listOf(Corpo.CRISTAL, Corpo.ESTRELA, Corpo.FLOR, Corpo.ENGRENAGEM, Corpo.CUBO)) Regua("Arredondado", f.macio, 0f..1f) { mudar(f.copy(macio = it)) }
                if (f.corpo != Corpo.IMAGEM) Regua("Largura", f.largo, .55f..1.6f) { mudar(f.copy(largo = it)) }
                Regua("Tamanho", f.tamanho, .5f..1.35f) { mudar(f.copy(tamanho = it)) }
            }
            Cartao("Cores") {
                Cor("Cor principal", f.cor1) { mudar(f.copy(cor1 = it)) }
                Cor("Segunda cor", f.cor2) { mudar(f.copy(cor2 = it)) }
                Cor("Cor do rosto", f.corDoRosto) { mudar(f.copy(corDoRosto = it)) }
            }
            if (f.corpo != Corpo.IMAGEM || f.comRosto) Cartao("Rosto") {
                Text("Olhos", color = Cores.branco, fontSize = 15.sp); Opcoes(Olhos.entries, f.olhos.takeIf { forma != null }, { it.nome }) { mudar(f.copy(olhos = it)) }
                Text("Boca", color = Cores.branco, fontSize = 15.sp); Opcoes(Boca.entries, f.boca.takeIf { forma != null }, { it.nome }) { mudar(f.copy(boca = it)) }
                Regua("Tamanho do rosto", f.rostoTamanho, .4f..2f) { mudar(f.copy(rostoTamanho = it)) }
                Regua("Rosto para os lados", f.rostoX, -.8f..0.8f) { mudar(f.copy(rostoX = it)) }
                Regua("Rosto para cima e para baixo", f.rostoY, -.8f..0.8f) { mudar(f.copy(rostoY = it)) }
            }
            Cartao("Detalhes") {
                if (f.corpo != Corpo.IMAGEM) { Text("Textura", color = Cores.branco, fontSize = 15.sp); Opcoes(Textura.entries, f.textura.takeIf { forma != null }, { it.nome }) { mudar(f.copy(textura = it)) } }
                Text("Em volta", color = Cores.branco, fontSize = 15.sp); Opcoes(Aura.entries, f.aura.takeIf { forma != null }, { it.nome }) { mudar(f.copy(aura = it)) }
                Text("Acessório", color = Cores.branco, fontSize = 15.sp); Opcoes(Acessorio.entries, f.acessorio.takeIf { forma != null }, { it.nome }) { mudar(f.copy(acessorio = it)) }
                Chave("Mãos", f.maos) { mudar(f.copy(maos = it)) }
                if (f.corpo != Corpo.IMAGEM) Regua("Giro do corpo", f.giro, -1f..1f) { mudar(f.copy(giro = it)) }
                Regua("Agitação", f.energia, .2f..2.5f) { mudar(f.copy(energia = it)) }
            }
            if (id != 0L) Cartao("Personalidade de $nome") {
                val texto = rememberTextFieldState(formas.jeito(id))
                LaunchedEffect(Unit) { snapshotFlow { texto.text.toString() }.collect { formas.jeito(id, it) } }
                Text("Deixe vazio para ele falar igual ao Khaoryn, ou escreva um jeito só dele.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                OutlinedTextField(texto, Modifier.fillMaxWidth().semantics { contentDescription = "Personalidade de $nome" }, placeholder = { Text("Ex.: rabugento, mas de bom coração. Fala pouco e sempre com ironia.", color = Cores.suave) }, lineLimits = TextFieldLineLimits.MultiLine(3, 10))
            }
        }
    }
}

private fun mudarPara(app: Kouran, id: Long) = app.formas.mudar(id, null)

@Composable
private fun Ficha(nome: String, acesa: Boolean, aoTocar: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Text(nome, Modifier.clip(forma).background(if (acesa) SolidColor(Cores.roxo) else SolidColor(Cores.cartaoAlto)).border(1.dp, if (acesa) Cores.violeta else Cores.borda, forma).clickable(role = Role.RadioButton, onClick = aoTocar).semantics { selected = acesa }.padding(14.dp, 10.dp), Cores.branco, fontSize = 14.sp, textAlign = TextAlign.Center)
}

@Composable
private fun <T> Opcoes(todas: List<T>, atual: T?, nome: (T) -> String, escolher: (T) -> Unit) = FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { for (o in todas) Ficha(nome(o), o == atual) { escolher(o) } }

@Composable
private fun Regua(nome: String, valor: Float, faixa: ClosedFloatingPointRange<Float>, mudar: (Float) -> Unit) = Column(Modifier.fillMaxWidth()) { Text(nome, color = Cores.branco, fontSize = 15.sp); Slider(valor, mudar, Modifier.semantics { contentDescription = nome }, valueRange = faixa) }

@Composable
private fun Chave(nome: String, sim: Boolean, mudar: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(nome, Modifier.weight(1f), Cores.branco, fontSize = 15.sp); Switch(sim, mudar, Modifier.semantics { contentDescription = nome }) }

/** Qualquer cor, em três réguas: matiz, força e luz. */
@Composable
private fun Cor(nome: String, cor: Int, mudar: (Int) -> Unit) {
    val lido = FloatArray(3).also { android.graphics.Color.colorToHSV(cor, it) }
    // Cinza e preto não têm matiz: ela fica guardada aqui para a régua não voltar a zero.
    var matiz by remember { mutableStateOf(lido[0]) }; var forca by remember { mutableStateOf(lido[1]) }
    if (lido[1] > .02f && lido[2] > .02f) { if (kotlin.math.abs(lido[0] - matiz) > 2f) matiz = lido[0]; if (kotlin.math.abs(lido[1] - forca) > .02f) forca = lido[1] }
    fun ir(m: Float = matiz, s: Float = forca, v: Float = lido[2]) { matiz = m; forca = s; mudar(Forma.tinta(m, s, v)) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Box(Modifier.size(30.dp).clip(CircleShape).background(Color(cor)).border(1.dp, Cores.borda, CircleShape)); Text(nome, color = Cores.branco, fontSize = 15.sp) }
        Canvas(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) { drawRect(Brush.horizontalGradient((0..12).map { Color.hsv((it * 30f) % 360, .85f, 1f) })) }
        Slider(matiz, { ir(m = it.coerceAtMost(359.9f)) }, Modifier.semantics { contentDescription = "$nome, matiz" }, valueRange = 0f..360f)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) { Text("Força", color = Cores.suave, fontSize = 12.sp); Slider(forca, { ir(s = it) }, Modifier.semantics { contentDescription = "$nome, força" }) }
            Column(Modifier.weight(1f)) { Text("Luz", color = Cores.suave, fontSize = 12.sp); Slider(lido[2], { ir(v = it) }, Modifier.semantics { contentDescription = "$nome, luz" }) }
        }
    }
}
