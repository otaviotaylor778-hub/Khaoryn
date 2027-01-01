package ai.kouran.pessoal.tela

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.fora.Escuta
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Gesto
import ai.kouran.pessoal.nucleo.NucleoVivo
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.voz.Detector
import ai.kouran.pessoal.voz.Microfone
import ai.kouran.pessoal.voz.Nome
import ai.kouran.pessoal.voz.SemSom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val VEZES = 4

/** O dono diz o nome algumas vezes, e o celular aprende o jeito da voz dele. As gravações viram números e são jogadas fora. */
@Composable
fun TelaEnsinar(voltar: () -> Unit) {
    val contexto = LocalContext.current; val linha = rememberCoroutineScope()
    var qual by remember { mutableStateOf(Escuta.NOME) }
    var moldes by remember { mutableStateOf(emptyList<Array<FloatArray>>()) }
    var recado by remember { mutableStateOf("") }; var problema by remember { mutableStateOf(false) }
    var gravando by remember { mutableStateOf(false) }; var pronto by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { Escuta.ensinando = true; onDispose { Escuta.ensinando = false; Sinais.nivel(0f) } }
    val frase = if (qual == Escuta.NOME) "KouranAI" else "Já chega"

    /** Grava uma fala por vez até juntar todas. Uma que saiu diferente não entra. */
    fun gravar() {
        gravando = true; recado = "Diga “$frase”"; problema = false
        linha.launch {
            try {
                while (moldes.size < VEZES) {
                    val partes = ArrayList<ShortArray>(); val detector = Detector(pausa = 600, espera = 10_000)
                    Microfone.ouvir { p -> partes += p; val db = Sinal.db(Sinal.rms(p)); Sinais.nivel(((db + 62) / 42).toFloat().coerceIn(0f, 1f)); val v = detector.ouvir(db, 20); v != Detector.Vez.ACABOU && v != Detector.Vez.NINGUEM && partes.size < 50 * 12 }
                    if (detector.vez != Detector.Vez.ACABOU) { recado = "Não ouvi. Toque para continuar quando estiver em um lugar mais quieto."; problema = true; return@launch }
                    val novo = withContext(Dispatchers.Default) { Nome.molde(ShortArray(partes.size * Microfone.PEDACO).also { s -> partes.forEachIndexed { i, x -> x.copyInto(s, i * Microfone.PEDACO) } }) }
                    val perto = novo != null && (moldes.isEmpty() || withContext(Dispatchers.Default) { moldes.minOf { Nome.comparar(it, novo).first } < Nome.DIFERENTES })
                    if (novo == null) { recado = "Não peguei bem. Diga só “$frase”, no seu tom normal."; problema = true }
                    else if (!perto) { recado = "Essa saiu bem diferente das outras. Diga “$frase” de novo."; problema = true }
                    else { moldes = moldes + listOf(novo); Sinais.gesto(Gesto.ENFATIZAR); problema = false; recado = if (moldes.size < VEZES) "Isso! Mais ${VEZES - moldes.size}. Diga “$frase”" else "" }
                }
                withContext(Dispatchers.IO) { Escuta.guardar(contexto, qual, moldes) }; pronto = true; recado = "Aprendi sua voz dizendo “$frase”."; Sinais.gesto(Gesto.CELEBRAR)
            } catch (falha: SemSom) { recado = falha.message.orEmpty(); problema = true } finally { gravando = false; Sinais.nivel(0f) }
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Ensinar a minha voz", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            NucleoVivo(if (gravando) Estado.OUVINDO else if (pronto) Estado.FELIZ else Estado.REPOUSO, Modifier.size(240.dp))
            Text("“$frase”", color = Cores.branco, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { for (i in 0 until VEZES) Box(Modifier.size(34.dp), Alignment.Center) { if (i < moldes.size) BotaoRedondo(Icones.certo, "Gravada", aceso = true, aoTocar = {}) else Text("${i + 1}", color = Cores.suave, fontSize = 18.sp) } }
            if (recado.isNotEmpty()) Text(recado, (if (problema) Modifier.alvo(ALVO_ERRO) else Modifier).semantics { liveRegion = LiveRegionMode.Polite }, if (problema) Cores.perigo else Cores.lavanda, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
            if (!pronto) {
                Text("Diga o nome completo, quatro vezes, do jeito que você chamaria no dia a dia. Varie um pouco a distância do celular. As gravações não são guardadas: ficam só os números do som, neste celular.", color = Cores.suave, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                Button(::gravar, Modifier.fillMaxWidth().heightIn(min = 54.dp), !gravando) { Text(if (gravando) "Ouvindo…" else if (moldes.isEmpty()) "Começar" else "Continuar") }
            } else {
                if (qual == Escuta.NOME) {
                    Text("Falta uma: ensine também “Já chega”. Assim você o dispensa a qualquer momento, até sem internet e com ele falando.", color = Cores.suave, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                    Button({ qual = Escuta.CHEGA; moldes = emptyList(); pronto = false; recado = "" }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text("Ensinar “Já chega”") }
                }
                TextButton(voltar) { Text(if (qual == Escuta.NOME) "Pular por enquanto" else "Concluir", color = Cores.lavanda, fontSize = 16.sp) }
            }
        }
    }
}
