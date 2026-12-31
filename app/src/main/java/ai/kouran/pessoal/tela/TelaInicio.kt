package ai.kouran.pessoal.tela

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.Destino
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Gesto
import ai.kouran.pessoal.nucleo.NucleoVivo
import ai.kouran.pessoal.nucleo.Sinais

private val ensaios = listOf(
    "Repouso" to Estado.REPOUSO, "Ouvindo" to Estado.OUVINDO, "Falando" to Estado.EXPLICANDO, "Pensando" to Estado.PENSANDO, "Pesquisando" to Estado.FERRAMENTA,
    "Feliz" to Estado.FELIZ, "Troca" to Estado.TROCANDO, "Erro" to Estado.ERRO,
)

@Composable
fun TelaInicio(ir: (Destino) -> Unit) {
    var estado by rememberSaveable { mutableStateOf(Estado.REPOUSO) }
    var ensaio by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(marca(), Modifier.padding(top = 20.dp), Cores.branco, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) { NucleoVivo(estado, Modifier.size(min(maxWidth, 460.dp)), cumprimentar = true) }
        Pontinhos()
        Text(marca("Olá! Eu sou o "), Modifier.padding(top = 18.dp).semantics { heading() }, Cores.branco, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
        Text("Seu assistente pessoal.\nToque em mim. A conversa chega na próxima versão.", Modifier.padding(12.dp), Cores.suave, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
        if (ensaio) {
            Fichas(ensaios.map { it.first }, ensaios.first { it.second == estado }.first) { nome -> estado = ensaios.first { it.first == nome }.second }
            Fichas(Gesto.entries.map { it.name.lowercase().replaceFirstChar(Char::uppercase) }, null) { nome -> Sinais.gesto(Gesto.valueOf(nome.uppercase())) }
        } else TextButton({ ensaio = true }) { Text("Ensaio", color = Cores.lavanda, fontSize = 16.sp) }
        TextButton({ ir(Destino.APARELHO) }, Modifier.padding(bottom = 16.dp)) { Text("Este aparelho", color = Cores.lavanda, fontSize = 16.sp) }
    }
}

/** Os pontos sob o núcleo, só enfeite da referência. */
@Composable
fun Pontinhos() = Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
    listOf(4, 5, 8, 5, 4).forEachIndexed { i, lado -> Box(Modifier.size(lado.dp).clip(CircleShape).background(if (i == 2) Cores.violeta else Cores.borda)) }
}

@Composable
private fun Fichas(nomes: List<String>, escolhida: String?, aoTocar: (String) -> Unit) = Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(16.dp, 6.dp), Arrangement.spacedBy(8.dp)) {
    val forma = RoundedCornerShape(24.dp)
    for (nome in nomes) Box(Modifier.heightIn(min = 48.dp).clip(forma).background(if (nome == escolhida) Cores.roxo else Cores.cartao).border(1.dp, Cores.borda, forma).clickable { aoTocar(nome) }.padding(18.dp, 0.dp), Alignment.Center) {
        Text(nome, color = Cores.branco, fontSize = 15.sp)
    }
}
