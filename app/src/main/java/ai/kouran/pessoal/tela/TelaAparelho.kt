package ai.kouran.pessoal.tela

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.BuildConfig
import ai.kouran.pessoal.Guardado

/** Medições, diagnóstico e a anotação que prova as atualizações. */
@Composable
fun TelaAparelho(guardado: Guardado, voltar: () -> Unit, montar: () -> String, copiar: (String) -> Unit, enviar: (String) -> Unit, volumeBaixo: () -> Boolean, medir: () -> Unit) {
    // Este tipo de campo aplica cada letra na hora. O outro podia perder letras em digitação rápida.
    val anotacao = rememberTextFieldState(guardado.anotacao)
    var aviso by rememberSaveable { mutableStateOf("") }
    var diagnostico by rememberSaveable { mutableStateOf("") }
    val versoes = remember { guardado.versoes }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Cabecalho("Este aparelho", voltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        Text("Versão ${BuildConfig.VERSION_NAME}, aberta ${guardado.aberturas} ${if (guardado.aberturas == 1) "vez" else "vezes"}.", color = Cores.suave)
        val contexto = LocalContext.current
        val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { liberado ->
            if (liberado) medir() else aviso = "Sem o microfone não dá para medir a voz. Libere nas permissões do app."
        }
        Cartao("Medir este celular") {
            Text(
                if (guardado.medicao.isEmpty()) "Leva cerca de um minuto e meio. Vá para um lugar calmo, sem fone, com o volume de mídia pela metade ou mais. O som não é guardado nem enviado."
                else "Medição pronta. Toque em Copiar diagnóstico e cole na conversa.",
                color = Cores.lavanda,
            )
            Button({
                aviso = ""
                if (volumeBaixo()) aviso = "Aumente o volume de mídia e toque de novo."
                else if (contexto.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) medir()
                else pedir.launch(Manifest.permission.RECORD_AUDIO)
            }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (guardado.medicao.isEmpty()) "Começar medição" else "Medir de novo") }
            if (aviso.isNotEmpty()) Text(aviso, color = Cores.branco, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Cartao("Diagnóstico") {
            Text("Dados do celular e do app, para o Claude entender um problema. Não inclui o que você escreve.", color = Cores.lavanda)
            Button({ diagnostico = montar(); copiar(diagnostico) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Copiar diagnóstico") }
            if (diagnostico.isNotEmpty()) {
                Text("Diagnóstico copiado. Cole na conversa.", color = Cores.branco, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                OutlinedButton({ enviar(diagnostico) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Enviar por outro app") }
                Text(diagnostico, color = Cores.branco, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        Cartao("Teste da atualização") {
            Text(
                if (versoes.size > 1) "Este app já foi atualizado: ${versoes.joinToString(" → ")}. A anotação abaixo deve ser a mesma de antes."
                else "Escreva algo e guarde. Depois da próxima versão, o texto precisa continuar aqui.",
                color = Cores.lavanda,
            )
            OutlinedTextField(anotacao, Modifier.fillMaxWidth(), label = { Text("Sua anotação") }, inputTransformation = InputTransformation.maxLength(500))
            Button({ guardado.anotacao = anotacao.text.toString(); aviso = "Anotação guardada." }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Guardar anotação") }
        }
        }
    }
}
