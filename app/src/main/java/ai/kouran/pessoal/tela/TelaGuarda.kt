package ai.kouran.pessoal.tela

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.net.Uri
import android.os.Process
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.TelaPrincipal
import ai.kouran.pessoal.guarda.Porta
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.NucleoVivo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

@Composable
fun TelaTrancada(aviso: String, abrir: () -> Unit) = Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
    NucleoVivo(Estado.REPOUSO, Modifier.size(260.dp))
    Text(marca(), color = Cores.branco, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
    Text(aviso.ifEmpty { "Trancado" }, color = Cores.suave, fontSize = 16.sp, textAlign = TextAlign.Center)
    Button(abrir, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Destrancar") }
}

@Composable
fun TelaGuarda(app: Kouran, aoTrancar: (Boolean) -> Unit, voltar: () -> Unit) {
    val tela = LocalActivity.current as Activity
    val linha = rememberCoroutineScope()
    var trancado by remember { mutableStateOf(app.guardado.trancado) }
    var recado by remember { mutableStateOf("") }
    var fazendo by remember { mutableStateOf(false) }
    var trazer by remember { mutableStateOf<Uri?>(null) }
    var apagar by remember { mutableStateOf(false) }
    val senha = rememberTextFieldState(); val repete = rememberTextFieldState(); val senhaDaCopia = rememberTextFieldState()
    val criar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { onde ->
        if (onde != null) linha.launch {
            fazendo = true; recado = "Fazendo a cópia…"
            recado = withContext(Dispatchers.IO) { try { app.copia.fazer(onde, senha.text.toString().toCharArray()); "Cópia pronta. Sem a senha ninguém abre, nem você. Guarde os dois em lugares seguros." } catch (falha: IOException) { falha.message ?: "Não consegui fazer a cópia." } }
            fazendo = false
        }
    }
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { trazer = it }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Proteção e cópia", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp)) {
            Cartao {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Trancar o app", Modifier.weight(1f), Cores.branco, fontSize = 18.sp)
                    Switch(trancado, { sim -> if (sim && !Porta.temComo(tela)) recado = "Primeiro crie uma senha de tela no Android." else { trancado = sim; app.guardado.trancado = sim; aoTrancar(sim) } }, Modifier.semantics { contentDescription = "Trancar o app" })
                }
                Text("Pede sua digital, rosto ou senha do celular ao abrir e depois de um minuto fora.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
            }
            Cartao("Cópia de segurança") {
                Text("Leva conversas, memória, agentes, rotinas, anexos, ajustes e chaves em um arquivo cifrado com a sua senha.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                OutlinedSecureTextField(senha, Modifier.fillMaxWidth(), label = { Text("Senha da cópia (8 letras ou mais)") }); OutlinedSecureTextField(repete, Modifier.fillMaxWidth(), label = { Text("Repita a senha") })
                val certa = senha.text.length >= 8 && senha.text.toString() == repete.text.toString()
                if (repete.text.isNotEmpty() && senha.text.toString() != repete.text.toString()) Text("As senhas estão diferentes.", color = Cores.perigo, fontSize = 14.sp)
                Button({ criar.launch("KouranAI-${LocalDate.now()}.copia") }, Modifier.fillMaxWidth().heightIn(min = 50.dp), certa && !fazendo) { Text("Fazer cópia") }
                OutlinedButton({ escolher.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), !fazendo) { Text("Trazer uma cópia", color = Cores.branco) }
                if (trazer != null) {
                    Text("Trazer a cópia substitui as conversas e os ajustes que estão aqui agora.", color = Cores.branco, fontSize = 15.sp, lineHeight = 21.sp)
                    OutlinedSecureTextField(senhaDaCopia, Modifier.fillMaxWidth(), label = { Text("Senha usada na cópia") })
                    Button({
                        val onde = trazer ?: return@Button
                        linha.launch {
                            fazendo = true; recado = "Conferindo a cópia…"
                            val falha = withContext(Dispatchers.IO) { try { app.copia.trazer(onde, senhaDaCopia.text.toString().toCharArray()); null } catch (erro: IOException) { erro.message ?: "Não consegui abrir a cópia." } }
                            fazendo = false
                            if (falha != null) recado = falha else { tela.startActivity(Intent(tela, TelaPrincipal::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); Process.killProcess(Process.myPid()) }
                        }
                    }, Modifier.fillMaxWidth().heightIn(min = 50.dp), !fazendo && senhaDaCopia.text.isNotEmpty()) { Text("Substituir pelo que está na cópia") }
                }
                if (recado.isNotEmpty()) Text(recado, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Cores.branco, fontSize = 15.sp, lineHeight = 21.sp)
            }
            TextButton({ apagar = true }) { Text("Apagar tudo do KouranAI", color = Cores.perigo, fontSize = 16.sp) }
        }
    }
    if (apagar) Confirmar("Apagar tudo?", "Conversas, memória, chaves, rotinas, anexos e modelos baixados saem deste celular. Só uma cópia de segurança traz de volta.", "Apagar tudo", { apagar = false }) { app.getSystemService(ActivityManager::class.java).clearApplicationUserData() }
}
