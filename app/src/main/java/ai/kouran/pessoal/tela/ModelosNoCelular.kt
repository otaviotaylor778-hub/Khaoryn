package ai.kouran.pessoal.tela

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.conversa.Modelos
import ai.kouran.pessoal.local.Baixando
import ai.kouran.pessoal.local.ModelosDoCelular
import ai.kouran.pessoal.local.Pacote

/** Modelos que respondem sem internet. Baixar é uma escolha do dono; depois, o automático usa quando faltar conexão. */
@Composable
fun ModelosNoCelular(estados: Map<String, Baixando>, fixado: String, locais: ModelosDoCelular, modelos: Modelos) = Cartao("Sem internet") {
    var soWifi by rememberSaveable { mutableStateOf(true) }
    var apagando by remember { mutableStateOf<Pacote?>(null) }
    Text("Estes modelos rodam dentro do celular. Nada do que você escreve sai dele, e o automático usa quando faltar conexão. São mais simples que os da internet.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
    for (p in ModelosDoCelular.CATALOGO) {
        val e = estados[p.id]
        Opcao(p.nome, p.detalhe, fixado == "celular\n" + p.id, e?.pronto == true) { modelos.fixarLocal(p.id) }
        if (e?.parte != null) LinearProgressIndicator({ e.parte }, Modifier.fillMaxWidth())
        if (!e?.texto.isNullOrEmpty()) Text(e.texto, color = if (e.parte == null) Cores.perigo else Cores.suave, fontSize = 14.sp)
        Row(Modifier.fillMaxWidth(), Arrangement.End) {
            if (e?.pronto == true) TextButton({ apagando = p }) { Text("Apagar", color = Cores.perigo) }
            else if (e?.parte != null) TextButton({ locais.cancelar(p) }) { Text("Cancelar", color = Cores.lavanda) }
            else TextButton({ locais.baixar(p, soWifi) }) { Text("Baixar ${p.nome}", color = Cores.lavanda) }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Baixar só no Wi-Fi", Modifier.weight(1f), Cores.branco, fontSize = 16.sp)
        Switch(soWifi, { soWifi = it }, Modifier.semantics { contentDescription = "Baixar só no Wi-Fi" })
    }
    apagando?.let { p -> Confirmar("Apagar ${p.nome}?", "O arquivo sai do celular. Para usar de novo, será preciso baixar outra vez.", "Apagar", { apagando = null }) { modelos.soltarLocal(p.id); locais.apagar(p) } }
}
