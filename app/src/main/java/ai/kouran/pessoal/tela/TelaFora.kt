package ai.kouran.pessoal.tela

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.Guardado
import ai.kouran.pessoal.fora.NucleoFlutuante
import ai.kouran.pessoal.fora.Olho
import ai.kouran.pessoal.fora.Widget
import kotlinx.coroutines.delay

/** Tudo aqui nasce desligado. Cada permissão é dada pelo dono nos ajustes do Android. */
@Composable
fun TelaFora(guardado: Guardado, voltar: () -> Unit) {
    val contexto = LocalContext.current
    var flutua by remember { mutableStateOf(guardado.flutuante) }
    var podeFlutuar by remember { mutableStateOf(Settings.canDrawOverlays(contexto)) }
    var olha by remember { mutableStateOf(Olho.ligado()) }
    // A permissão muda fora do app, então a tela confere enquanto está aberta.
    LaunchedEffect(Unit) { while (true) { podeFlutuar = Settings.canDrawOverlays(contexto); olha = Olho.ligado(); if (flutua && podeFlutuar) NucleoFlutuante.ligar(contexto); delay(1_500) } }
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Fora do app", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp)) {
            Cartao {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Núcleo flutuante", Modifier.weight(1f), Cores.branco, fontSize = 18.sp)
                    Switch(flutua, { sim ->
                        flutua = sim; guardado.flutuante = sim
                        if (!sim) NucleoFlutuante.desligar(contexto) else if (podeFlutuar) NucleoFlutuante.ligar(contexto) else contexto.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", contexto.packageName, null)))
                    }, Modifier.semantics { contentDescription = "Núcleo flutuante" })
                }
                Text("Ele fica por cima dos outros apps. Toque para conversar, arraste para mudar de lugar.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                if (flutua && !podeFlutuar) Text("Falta permitir “Aparecer sobre outros apps” nos ajustes do Android.", color = Cores.perigo, fontSize = 14.sp)
            }
            Cartao("Ler a tela e tocar nela") {
                Text(if (olha) "Ligado. Peça, por exemplo, “resuma o que está na tela” ou “toque em Pesquisar”." else "Desligado. Com isto, você pede em conversa e o KouranAI lê o app aberto ou toca nele.", color = Cores.branco, fontSize = 15.sp, lineHeight = 21.sp)
                Text("O texto da tela vai para o modelo que responde. Apps de banco e telas com senha nunca são lidos. Antes de enviar, comprar, apagar ou autorizar algo, ele pergunta. Nada é acompanhado sozinho.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
                Button({ contexto.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(if (olha) "Desligar nos ajustes do Android" else "Ligar nos ajustes do Android") }
                if (!olha) Text("Se o Android disser que a opção é restrita, abra os ajustes do app, toque nos três pontos e escolha “Permitir configurações restritas”.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
                if (!olha) TextButton({ contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))) }) { Text("Abrir ajustes do app", color = Cores.lavanda) }
            }
            Cartao("Widget") {
                Text("Escrever, falar ou ligar direto da tela inicial. O mesmo atalho existe nas configurações rápidas do Android.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                val gerente = remember { AppWidgetManager.getInstance(contexto) }
                if (gerente.isRequestPinAppWidgetSupported) Button({ gerente.requestPinAppWidget(ComponentName(contexto, Widget::class.java), null, null) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Pôr na tela inicial") }
            }
            Text("Em outros apps, selecione um texto ou use Compartilhar para mandar ao KouranAI.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}
