package ai.kouran.pessoal.tela

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import ai.kouran.pessoal.local.Baixando
import ai.kouran.pessoal.local.VozesDoCelular
import ai.kouran.pessoal.voz.Falante

@Composable
fun TelaVozes(vozes: VozesDoCelular, guardado: Guardado, falante: Falante, voltar: () -> Unit) {
    val estados by vozes.andamento.collectAsState()
    var escolhida by remember { mutableStateOf(guardado.voz) }
    var aqui by remember { mutableStateOf(guardado.ouvirAqui) }
    fun tamanho(id: String) = VozesDoCelular.CONJUNTOS.first { it.id == id }.tamanho / 1_000_000
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Vozes naturais e escuta", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp)) {
            Cartao("Vozes naturais") {
                Text("Baixe uma vez e use sem internet. Toque em uma voz pronta para escolher e ouvir.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                for (v in VozesDoCelular.VOZES) {
                    val e = estados[v.conjunto]
                    Opcao(v.nome, v.detalhe, v.id == escolhida, e?.pronto == true) { escolhida = v.id; guardado.voz = v.id; falante.ler(-2, "Olá! Eu sou o KouranAI. Esta é a voz ${v.nome}.") }
                    Baixar(e, "Baixar ${v.nome}, ${tamanho(v.conjunto)} MB", { vozes.baixar(v.conjunto) }, { vozes.cancelar(v.conjunto) }) { if (VozesDoCelular.VOZES.any { it.id == escolhida && it.conjunto == v.conjunto }) { escolhida = ""; guardado.voz = "" }; vozes.apagar(v.conjunto) }
                }
            }
            Cartao("Entender sua fala sem internet") {
                for (o in VozesDoCelular.OUVIDOS) {
                    val e = estados[o.conjunto]
                    Text("${o.nome}. ${o.detalhe}", color = Cores.branco, fontSize = 16.sp)
                    Baixar(e, "Baixar ${o.nome}, ${tamanho(o.conjunto)} MB", { vozes.baixar(o.conjunto) }, { vozes.cancelar(o.conjunto) }) { vozes.apagar(o.conjunto) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Nunca mandar minha voz para a internet", Modifier.weight(1f), Cores.branco, fontSize = 16.sp)
                    Switch(aqui, { aqui = it; guardado.ouvirAqui = it }, Modifier.semantics { contentDescription = "Nunca mandar minha voz para a internet" }, enabled = vozes.pronto())
                }
                Text("Sem marcar, o celular só assume quando faltar conexão.", color = Cores.suave, fontSize = 14.sp)
            }
            Text("Deixe o app aberto enquanto baixa. Se parar, ele continua de onde estava.", color = Cores.suave, fontSize = 14.sp)
        }
    }
}

@Composable
private fun Baixar(e: Baixando?, nome: String, baixar: () -> Unit, cancelar: () -> Unit, apagar: () -> Unit) {
    if (e?.parte != null) LinearProgressIndicator({ e.parte }, Modifier.fillMaxWidth())
    if (!e?.texto.isNullOrEmpty()) Text(e.texto, color = if (e.parte == null) Cores.perigo else Cores.suave, fontSize = 14.sp)
    Row(Modifier.fillMaxWidth(), Arrangement.End) {
        if (e?.pronto == true) TextButton(apagar) { Text("Apagar", color = Cores.perigo) } else if (e?.parte != null) TextButton(cancelar) { Text("Cancelar", color = Cores.lavanda) } else TextButton(baixar) { Text(nome, color = Cores.lavanda) }
    }
}
