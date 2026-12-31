package ai.kouran.pessoal.tela

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.acao.Agenda
import ai.kouran.pessoal.acao.Avisos
import ai.kouran.pessoal.acao.Marcado
import ai.kouran.pessoal.acao.Quando
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun TelaAgenda(marcados: List<Marcado>, agenda: Agenda, voltar: () -> Unit) {
    val contexto = LocalContext.current
    val linha = rememberCoroutineScope()
    var editando by remember { mutableStateOf<Marcado?>(null) }
    var apagando by remember { mutableStateOf<Marcado?>(null) }
    var pode by remember { mutableStateOf(Avisos.pode(contexto)) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { deu -> pode = deu; if (!deu) contexto.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName)) }
    editando?.let { m -> EditarMarcado(m, { editando = null }) { novo -> linha.launch { agenda.guardar(novo) }; editando = null; if (!pode) pedir.launch(Manifest.permission.POST_NOTIFICATIONS) }; return }
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Lembretes e rotinas", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Text("Peça em conversa, como “me lembre amanhã às 8 de pagar a luz”, ou crie aqui. Um lembrete avisa. Uma rotina faz um pedido ao KouranAI na hora marcada e mostra a resposta.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
            if (!pode) Button({ pedir.launch(Manifest.permission.POST_NOTIFICATIONS) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Permitir notificações") }
            Row { TextButton({ editando = Marcado(0, false, "", Quando(null, LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0))) }) { Text("Novo lembrete", color = Cores.lavanda) }
                TextButton({ editando = Marcado(0, true, "", Quando(null, LocalTime.of(7, 0), (1..7).toSet())) }) { Text("Nova rotina", color = Cores.lavanda) } }
            for (m in marcados) Quadro({ editando = m }) {
                Column(Modifier.weight(1f)) { Text(m.texto, color = if (m.ligado) Cores.branco else Cores.suave, fontSize = 16.sp, lineHeight = 22.sp); Text((if (m.rotina) "Rotina. " else "Lembrete. ") + if (m.ligado) m.quando.dizer(LocalDateTime.now()) else "Desligado", color = Cores.suave, fontSize = 13.sp) }
                Switch(m.ligado, { sim -> linha.launch { agenda.guardar(m.copy(ligado = sim, quando = if (sim && m.quando.dias.isEmpty()) m.quando.copy(dia = null) else m.quando)) } }, Modifier.semantics { contentDescription = "Ligar ${m.texto}" })
                BotaoSolto(Icones.lixo, "Apagar ${m.texto}") { apagando = m }
            }
            if (marcados.isNotEmpty()) Text("Se um aviso não chegar, permita o “Início automático” do KouranAI nos ajustes do celular. A Xiaomi bloqueia isso em apps novos.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
            if (marcados.isNotEmpty()) TextButton({ contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))) }) { Text("Abrir ajustes do app", color = Cores.lavanda) }
        }
    }
    apagando?.let { m -> Confirmar(if (m.rotina) "Apagar rotina?" else "Apagar lembrete?", "“${m.texto}”", "Apagar", { apagando = null }) { linha.launch { agenda.apagar(m.id) } } }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditarMarcado(m: Marcado, voltar: () -> Unit, guardar: (Marcado) -> Unit) {
    androidx.activity.compose.BackHandler(onBack = voltar)
    val texto = rememberTextFieldState(m.texto); val hora = rememberTimePickerState(m.quando.hora.hour, m.quando.hora.minute, true)
    var dias by remember { mutableStateOf(m.quando.dias) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho(if (m.rotina) "Rotina" else "Lembrete", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            OutlinedTextField(texto, Modifier.fillMaxWidth(), label = { Text(if (m.rotina) "O que pedir ao KouranAI" else "Do que lembrar") }, lineLimits = TextFieldLineLimits.MultiLine(1, 6), inputTransformation = InputTransformation.maxLength(600))
            TimeInput(hora)
            Text(if (dias.isEmpty()) "Uma vez só" else "Repete nestes dias", color = Cores.suave, fontSize = 15.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Quando.NOMES.forEachIndexed { i, nome -> FilterChip(i + 1 in dias, { dias = if (i + 1 in dias) dias - (i + 1) else dias + (i + 1) }, { Text(nome) }) } }
        }
        Button({ val h = LocalTime.of(hora.hour, hora.minute); guardar(m.copy(texto = texto.text.toString().trim(), ligado = true, quando = Quando(if (dias.isEmpty() && h == m.quando.hora) m.quando.dia else null, h, dias))) }, Modifier.fillMaxWidth().padding(16.dp, 8.dp).heightIn(min = 52.dp), texto.text.isNotBlank()) { Text("Guardar") }
    }
}
