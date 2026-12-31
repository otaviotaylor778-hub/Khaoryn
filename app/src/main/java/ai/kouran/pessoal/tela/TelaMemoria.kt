package ai.kouran.pessoal.tela

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.Guardado
import ai.kouran.pessoal.conversa.Cerebro
import ai.kouran.pessoal.conversa.Lembranca

private val jeitos = listOf(
    "Amigo" to "Fale como um amigo próximo, descontraído e com bom humor.", "Direto" to "Vá direto ao ponto, com poucas palavras.",
    "Professor" to "Explique com calma, passo a passo, com exemplos simples.", "Formal" to "Use linguagem formal e educada.",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaMemoria(lembrancas: List<Lembranca>, guardado: Guardado, cerebro: Cerebro, voltar: () -> Unit) {
    var ligada by remember { mutableStateOf(guardado.memoria) }
    var mudando by remember { mutableStateOf<Lembranca?>(null) }
    var apagando by remember { mutableStateOf<Lembranca?>(null) }
    var apagarTudo by remember { mutableStateOf(false) }
    var nova by remember { mutableStateOf(false) }
    val jeito = rememberTextFieldState(guardado.jeito)
    var salvo by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Memória", voltar)
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Cartao {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Usar a memória", Modifier.weight(1f), Cores.branco, fontSize = 17.sp)
                        Switch(ligada, { ligada = it; guardado.memoria = it }, Modifier.semantics { contentDescription = "Usar a memória" })
                    }
                    Text("Entra aqui o que você pedir com “lembre que…” e o que você aprovar quando ele perguntar. As lembranças ficam guardadas neste celular e vão junto das perguntas para o modelo que responde.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
            item {
                Cartao("Jeito de falar") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { jeitos.forEach { (nome, texto) -> SuggestionChip({ jeito.setTextAndPlaceCursorAtEnd(texto); salvo = false }, { Text(nome, color = Cores.branco) }) } }
                    OutlinedTextField(jeito, Modifier.fillMaxWidth(), label = { Text("Como ele deve falar com você") }, lineLimits = TextFieldLineLimits.MultiLine(2, 6), inputTransformation = InputTransformation.maxLength(600))
                    Button({ guardado.jeito = jeito.text.toString().trim(); salvo = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(if (salvo) "Jeito guardado" else "Guardar jeito") }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (lembrancas.isEmpty()) "Nenhuma lembrança ainda" else "${lembrancas.size} " + if (lembrancas.size == 1) "lembrança" else "lembranças", Modifier.weight(1f), Cores.branco, fontSize = 17.sp)
                    TextButton({ nova = true }) { Text("Adicionar", color = Cores.lavanda) }
                }
            }
            items(lembrancas, key = { it.id }) { l ->
                Quadro({ mudando = l }) {
                    Text(l.texto, Modifier.weight(1f), Cores.branco, fontSize = 16.sp, lineHeight = 22.sp)
                    BotaoSolto(Icones.lixo, "Apagar lembrança") { apagando = l }
                }
            }
            if (lembrancas.isNotEmpty()) item { TextButton({ apagarTudo = true }, Modifier.padding(bottom = 20.dp)) { Text("Apagar toda a memória", color = Cores.perigo) } }
        }
    }
    if (nova) PedirTexto("Nova lembrança", "", "Guardar", 6, { nova = false }) { cerebro.lembrar(it) }
    mudando?.let { l -> PedirTexto("Editar lembrança", l.texto, "Guardar", 6, { mudando = null }) { cerebro.mudarLembranca(l.id, it) } }
    apagando?.let { l -> Confirmar("Apagar lembrança?", "“${l.texto}”", "Apagar", { apagando = null }) { cerebro.esquecer(l.id) } }
    if (apagarTudo) Confirmar("Apagar toda a memória?", "As ${lembrancas.size} lembranças serão apagadas deste celular. As conversas continuam.", "Apagar", { apagarTudo = false }) { cerebro.esquecer(null) }
}
