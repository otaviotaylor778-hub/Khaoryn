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
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Slider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableFloatStateOf
import ai.kouran.pessoal.fora.Carteiro
import ai.kouran.pessoal.fora.Escuta
import ai.kouran.pessoal.fora.Ouvindo
import ai.kouran.pessoal.fora.Presenca
import kotlinx.coroutines.delay

/** Tudo aqui nasce desligado. Cada permissão é dada pelo dono nos ajustes do Android. */
@Composable
fun TelaFora(guardado: Guardado, ensinar: () -> Unit, voltar: () -> Unit) {
    val contexto = LocalContext.current
    var flutua by remember { mutableStateOf(guardado.flutuante) }
    var podeFlutuar by remember { mutableStateOf(Settings.canDrawOverlays(contexto)) }
    var olha by remember { mutableStateOf(Olho.ligado()) }
    // A permissão muda fora do app, então a tela confere enquanto está aberta.
    LaunchedEffect(Unit) { while (true) { podeFlutuar = Settings.canDrawOverlays(contexto); olha = Olho.ligado(); Escuta.ligar(contexto); if (flutua && podeFlutuar) NucleoFlutuante.ligar(contexto); delay(1_500) } }
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Fora do app", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp)) {
            Cartao {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Núcleo flutuante", Modifier.weight(1f), Cores.branco, fontSize = 18.sp)
                    Switch(flutua, { sim ->
                        flutua = sim; guardado.flutuante = sim
                        if (!sim) NucleoFlutuante.desligar(contexto) else if (podeFlutuar) NucleoFlutuante.aparecer(contexto) else contexto.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", contexto.packageName, null)))
                    }, Modifier.semantics { contentDescription = "Núcleo flutuante" })
                }
                Text("Uma bolinha por cima dos outros apps. Toque para abrir a janela livre, que você move e estica. Segure para ver as opções: tamanho, esconder e aparecer só quando chamar. Minimizar a janela deixa o núcleo na tela. Peça “fica quieto” e ele para de se mexer, mas continua obedecendo.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                var traco by remember { mutableStateOf(guardado.tracinho) }
                if (flutua) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Ser um tracinho na beirada", color = Cores.branco, fontSize = 16.sp); Text("Como o do Game Turbo. Ele aparece quando você sai do Khaoryn: puxe para dentro e a janela abre. Também dá para pedir em conversa: “vire um tracinho”, “volte a ser o núcleo”.", color = Cores.suave, fontSize = 14.sp, lineHeight = 19.sp) }
                    Switch(traco, { traco = it; guardado.tracinho = it; NucleoFlutuante.aparecer(contexto) }, Modifier.semantics { contentDescription = "Ser um tracinho na beirada" })
                }
                if (flutua && !podeFlutuar) Text("Falta permitir “Aparecer sobre outros apps” nos ajustes do Android.", color = Cores.perigo, fontSize = 14.sp)
            }
            Cartao {
                var escuta by remember { mutableStateOf(guardado.escuta) }; var fino by remember { mutableFloatStateOf(guardado.ouvidoFino) }
                val sabe = remember { Escuta.ensinado(contexto, Escuta.NOME) }; val ouvindo by Escuta.estado.collectAsState()
                val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { deu -> if (deu) ensinar() }
                fun aprender() { if (contexto.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) ensinar() else pedir.launch(Manifest.permission.RECORD_AUDIO) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Atender quando eu disser “Khaoryn”", Modifier.weight(1f), Cores.branco, fontSize = 18.sp, lineHeight = 23.sp)
                    Switch(escuta && sabe, { sim -> if (sim && !sabe) { guardado.escuta = true; aprender() } else { escuta = sim; guardado.escuta = sim; if (sim) Escuta.ligar(contexto) else Escuta.desligar(contexto) } }, Modifier.semantics { contentDescription = "Ativação por voz" })
                }
                Text("Com qualquer app aberto, diga “Khaoryn, analise isso pra mim” ou “venha, Khaoryn”. Antes de aparecer, ele confere se o nome foi dito mesmo e se era com ele: falar dele para um amigo não chama. Diga “já chega” e ele some, mas continua esperando.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                if (escuta && sabe) Text(if (ouvindo == Ouvindo.DESLIGADA) "Esperando o microfone ficar livre." else "Escutando agora.", color = Cores.lavanda, fontSize = 14.sp)
                if (escuta && sabe && !podeFlutuar) Text("Para a janela aparecer, falta permitir “Aparecer sobre outros apps”: ligue o núcleo flutuante acima.", color = Cores.perigo, fontSize = 14.sp, lineHeight = 19.sp)
                if (Escuta.ensinoAntigo(contexto)) Text("O nome mudou e o meu ouvido é novo: ensine a sua voz mais uma vez para eu voltar a atender.", color = Cores.violeta, fontSize = 15.sp, lineHeight = 21.sp)
                val ultima by Escuta.ultima.collectAsState()
                if (ultima > 0) Text("Atendi você às " + android.text.format.DateFormat.format("HH:mm:ss", ultima) + ".", color = Cores.lavanda, fontSize = 14.sp)
                Button({ aprender() }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(if (sabe) "Ensinar de novo" else "Ensinar a minha voz") }
                if (sabe) {
                    Text("Sensibilidade", color = Cores.branco, fontSize = 15.sp)
                    Slider(fino, { fino = it }, Modifier.semantics { contentDescription = "Sensibilidade" }, valueRange = -.1f..0.12f, onValueChangeFinished = { guardado.ouvidoFino = fino; Escuta.desligar(contexto) })
                    Text("Para a direita ele atende mais fácil, mas pode aparecer sem ser chamado.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
                }
                val ignorados by Escuta.ignorados.collectAsState()
                if (ignorados > 0) Text("Ignorei $ignorados ${if (ignorados == 1) "som parecido ou conversa" else "sons parecidos ou conversas"} que não eram comigo.", color = Cores.suave, fontSize = 14.sp)
                var apagada by remember { mutableStateOf(guardado.ouvirApagada) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Ouvir com a tela apagada", color = Cores.branco, fontSize = 16.sp); Text("Desligado, o microfone fecha junto com a tela. É o que mais poupa bateria.", color = Cores.suave, fontSize = 14.sp, lineHeight = 19.sp) }
                    Switch(apagada, { apagada = it; guardado.ouvirApagada = it }, Modifier.semantics { contentDescription = "Ouvir com a tela apagada" })
                }
                Text("Em silêncio, ele só olha o volume. Com voz, compara o som dentro do celular e joga fora. Só quando algo soa como o nome é que aquela frase vai para o serviço que transforma fala em texto, para conferir. Com a escuta sem internet, em Vozes naturais, nem isso sai do celular.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
                Text("Em uma ligação, ele só consegue ouvir com “Ler a tela e tocar nela” ligado, e o celular ainda pode negar o microfone. Depois de reiniciar, abra o Khaoryn uma vez.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
                val energia = remember { contexto.getSystemService(android.os.PowerManager::class.java) }; var livre by remember { mutableStateOf(energia.isIgnoringBatteryOptimizations(contexto.packageName)) }; var poupando by remember { mutableStateOf(energia.isPowerSaveMode) }
                LaunchedEffect(Unit) { while (true) { delay(1_500); livre = energia.isIgnoringBatteryOptimizations(contexto.packageName); poupando = energia.isPowerSaveMode } }
                Text(if (livre) "Liberado da economia de bateria do Android" + (if (poupando) ", que está ligada agora." else ".") else "A economia de bateria do Android pode me fechar. Me libere para eu continuar atendendo com ela ligada.", color = if (livre) Cores.lavanda else Cores.branco, fontSize = 15.sp, lineHeight = 21.sp)
                if (!livre) Button({ try { contexto.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", contexto.packageName, null))) } catch (_: android.content.ActivityNotFoundException) { contexto.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Liberar da economia de bateria") }
                Text("O Xiaomi tem mais duas travas: nos ajustes do app, Economia de bateria em “Sem restrições” e Início automático ligado.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
                TextButton({ contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))) }) { Text("Abrir ajustes do app", color = Cores.lavanda) }
            }
            Cartao("Ler a tela e tocar nela") {
                Text(if (!olha && Olho.travado(contexto)) "Travou. O Android mostra ligado, mas não deixou ele funcionar (“Não está funcionando”). Toque abaixo, entre em Khaoryn, desligue a chave e ligue de novo." else if (olha) "Ligado. Peça, por exemplo, “resuma o que está na tela” ou “toque em Pesquisar”." else "Desligado. Com isto, você pede em conversa e o Khaoryn lê o app aberto ou toca nele.", color = Cores.branco, fontSize = 15.sp, lineHeight = 21.sp)
                Text("O texto da tela vai para o modelo que responde. Apps de banco e telas com senha nunca são lidos. Antes de enviar, comprar, apagar ou autorizar algo, ele pergunta. Nada é acompanhado sozinho.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
                Button({ contexto.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(if (!olha && Olho.travado(contexto)) "Destravar nos ajustes do Android" else if (olha) "Desligar nos ajustes do Android" else "Ligar nos ajustes do Android") }
                if (!olha) Text("Se o Android disser que a opção é restrita, abra os ajustes do app, toque nos três pontos e escolha “Permitir configurações restritas”.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
                if (!olha) TextButton({ contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))) }) { Text("Abrir ajustes do app", color = Cores.lavanda) }
            }
            Cartao("Funções e botões que você criou") {
                val regras by guardado.regrasAgora.collectAsState()
                Text("Peça em conversa: “crie um botão pra você voltar ao formato do Game Turbo”, “sempre que eu te der dois toques, leia minhas notificações”, “apague o botão tal”.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                for (r in regras.orEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(r.nome, color = Cores.branco, fontSize = 16.sp); Text("${r.quando.replaceFirstChar { it.uppercase() }}: ${r.fazer}", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp) }
                    TextButton({ guardado.regras = guardado.regras - r }) { Text("Apagar", color = Cores.perigo) }
                    Switch(r.ligada, { sim -> guardado.regras = guardado.regras.map { if (it == r) it.copy(ligada = sim) else it } }, Modifier.semantics { contentDescription = "Função ${r.nome}" })
                }
            }
            Cartao("Aviso de que estou ativo") {
                var some by remember { mutableStateOf(Presenca.escondida(contexto)) }; var existe by remember { mutableStateOf(Presenca.existe(contexto)) }
                LaunchedEffect(Unit) { while (true) { delay(1_500); some = Presenca.escondida(contexto); existe = Presenca.existe(contexto) } }
                Text(if (some) "Escondido. O núcleo e a voz continuam funcionando." else "O Android obriga a existir um aviso enquanto o núcleo flutua ou eu espero você me chamar. Agora é um só, calado e fora da tela bloqueada. Para sumir de vez, toque abaixo e desligue a chave: nada para de funcionar.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                if (existe) Button({ Presenca.ajustar(contexto) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(if (some) "Mostrar de novo" else "Esconder de vez") }
            }
            Cartao("Notificações") {
                var le by remember { mutableStateOf(Carteiro.ligado(contexto)) }; var conta by remember { mutableStateOf(guardado.contar) }
                LaunchedEffect(Unit) { while (true) { delay(1_500); le = Carteiro.ligado(contexto) } }
                Text(if (le) "Ligado. Peça “o que chegou?”, “quem me mandou mensagem?” ou “responda a Ana que já vou”." else "Desligado. Com isto, ele vê as notificações que estão na tela e responde mensagens sem abrir o app.", color = Cores.branco, fontSize = 15.sp, lineHeight = 21.sp)
                Text("Só quando você pede. O texto vai para o modelo que responde e não fica guardado à parte. Avisos de banco e códigos de confirmação nunca são lidos.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
                Button({ contexto.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(if (le) "Desligar notificações no Android" else "Ligar notificações no Android") }
                if (le) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Me contar quando chegar mensagem", color = Cores.branco, fontSize = 16.sp); Text("Quando ele está por perto e o celular destrancado, conta quem mandou e o quê. Aí é só dizer, do seu jeito: responder, ignorar ou marcar como lida.", color = Cores.suave, fontSize = 14.sp, lineHeight = 19.sp) }
                    Switch(conta, { conta = it; guardado.contar = it }, Modifier.semantics { contentDescription = "Me contar quando chegar mensagem" })
                }
            }
            Cartao("Widget") {
                Text("Escrever, falar ou ligar direto da tela inicial. O mesmo atalho existe nas configurações rápidas do Android.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                val gerente = remember { AppWidgetManager.getInstance(contexto) }
                if (gerente.isRequestPinAppWidgetSupported) Button({ gerente.requestPinAppWidget(ComponentName(contexto, Widget::class.java), null, null) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Pôr na tela inicial") }
            }
            Text("Em outros apps, selecione um texto ou use Compartilhar para mandar ao Khaoryn.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}
