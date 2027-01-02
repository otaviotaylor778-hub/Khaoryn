package ai.kouran.pessoal.tela

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.conversa.Personalidade
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Gesto
import ai.kouran.pessoal.nucleo.Sinais
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.imePadding

/** As cores e o temperamento do Khaoryn. Tudo muda na hora, com o núcleo à vista para conferir. */
@Composable
fun TelaPersonalizar(app: ai.kouran.pessoal.Kouran, voltar: () -> Unit) {
    val guardado = app.guardado
    var montando by remember { mutableStateOf(false) }
    if (montando) { TelaNucleo(app, 0, "Khaoryn") { montando = false }; return }
    var tom by remember { mutableIntStateOf(guardado.tom) }
    var vivo by remember { mutableFloatStateOf(guardado.vivo) }
    var jeito by remember { mutableStateOf(guardado.personalidade) }
    fun pintar(t: Int, v: Float) { tom = t; vivo = v; guardado.tom = t; guardado.vivo = v; guardado.vestir() }
    fun mudar(p: Personalidade) { jeito = p; guardado.personalidade = p; guardado.vestir(); Sinais.gesto(if (p.energia > 2) Gesto.CELEBRAR else Gesto.ACENAR) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Aparência e personalidade", voltar)
        NucleoDoDono(app, 0, Estado.REPOUSO, Modifier.size(190.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            androidx.compose.material3.Button({ montando = true }, Modifier.fillMaxWidth()) { Text("Mudar o corpo do núcleo") }
            Cartao("Cores") {
                Text(Paleta.nome(tom, vivo), color = Cores.lavanda, fontSize = 15.sp)
                FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(12.dp)) {
                    for (p in Paleta.PRONTAS) {
                        val escolhida = Paleta.nome(tom, vivo) == p.nome; val amostra = remember(p) { Paleta(p.tom, p.vivo) }
                        Column(Modifier.width(80.dp).clickable(role = Role.RadioButton, onClickLabel = "Usar ${p.nome}") { pintar(p.tom, p.vivo) }, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(Brush.linearGradient(listOf(amostra.roxo, amostra.violeta, amostra.lavanda))).border(if (escolhida) 3.dp else 1.dp, if (escolhida) Cores.branco else Cores.borda, CircleShape))
                            Text(p.nome, color = if (escolhida) Cores.branco else Cores.suave, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
                        }
                    }
                }
                Text("Ou escolha a sua", color = Cores.suave, fontSize = 14.sp)
                Canvas(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))) { drawRect(Brush.horizontalGradient((0..12).map { Color.hsv((it * 30f) % 360, .75f, 1f) })) }
                Slider(tom.toFloat(), { pintar(it.roundToInt() % 360, vivo) }, Modifier.semantics { contentDescription = "Cor"; stateDescription = "$tom graus" }, valueRange = 0f..359f)
                Regua("Intensidade", "Cinza", "Viva", vivo) { pintar(tom, it) }
            }
            Cartao("Personalidade nas suas palavras") {
                val livre = androidx.compose.foundation.text.input.rememberTextFieldState(guardado.jeito)
                androidx.compose.runtime.LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { livre.text.toString() }.collect { guardado.jeito = it.trim().take(20_000) } }
                Text("Escreva como você quer que ele seja: o jeito, as gírias, como te chama, o que nunca deve dizer. Isso manda mais que as réguas abaixo e vale também na ligação e no pop-up.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                androidx.compose.material3.OutlinedTextField(livre, Modifier.fillMaxWidth().semantics { contentDescription = "Personalidade escrita" }, placeholder = { Text("Ex.: fale como meu parceiro de rua, com gíria da Bahia, me chame de mano, seja zoeiro e direto.", color = Cores.suave) }, lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.MultiLine(4, 12))
                Text("Salvo enquanto você escreve.", color = Cores.suave, fontSize = 13.sp)
            }
            Cartao("Obediência e inteligência") {
                Chave("Obedecer na hora", "Faz o que você mandar sem perguntar de novo. Comprar, pagar, apagar e dar permissão ainda pedem o seu sim.", guardado.direto) { guardado.direto = it }
                Chave("Pensar a fundo", "Nas perguntas difíceis, ou quando você disser “pense bem”, ele ouve até três modelos ao mesmo tempo, confere e junta. Demora um pouco mais.", guardado.afundo) { guardado.afundo = it }
            }
            Cartao("Personalidade") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((nome, p) in Personalidade.PRONTAS) {
                        val escolhida = p == jeito; val forma = RoundedCornerShape(16.dp)
                        Text(nome, Modifier.clip(forma).background(if (escolhida) Cores.roxo else Cores.cartaoAlto).border(1.dp, if (escolhida) Cores.violeta else Cores.borda, forma).clickable(role = Role.RadioButton) { mudar(p) }.padding(15.dp, 11.dp), Cores.branco, fontSize = 15.sp)
                    }
                }
                Personalidade.TRACOS.forEachIndexed { i, (nome, pouco, muito) ->
                    Regua(nome, pouco, muito, jeito.lista()[i] / 4f, 3) { v -> val n = (v * 4).roundToInt(); if (n != jeito.lista()[i]) mudar(Personalidade.de(jeito.lista().toMutableList().also { it[i] = n })) }
                }
                Text("Vale para a conversa, a voz e a ligação a partir da próxima resposta.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun Chave(nome: String, texto: String, inicial: Boolean, aoMudar: (Boolean) -> Unit) {
    var sim by remember { mutableStateOf(inicial) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) { Text(nome, color = Cores.branco, fontSize = 16.sp); Text(texto, color = Cores.suave, fontSize = 14.sp, lineHeight = 19.sp) }
        Switch(sim, { sim = it; aoMudar(it) }, Modifier.semantics { contentDescription = nome })
    }
}

@Composable
private fun Regua(nome: String, pouco: String, muito: String, valor: Float, passos: Int = 0, aoMudar: (Float) -> Unit) = Column(Modifier.fillMaxWidth()) {
    Text(nome, color = Cores.branco, fontSize = 15.sp)
    Slider(valor, aoMudar, Modifier.semantics { contentDescription = nome }, steps = passos)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(pouco, color = Cores.suave, fontSize = 13.sp); Text(muito, color = Cores.suave, fontSize = 13.sp) }
}
