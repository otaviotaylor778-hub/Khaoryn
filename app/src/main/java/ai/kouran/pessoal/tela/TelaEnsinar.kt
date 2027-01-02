package ai.kouran.pessoal.tela

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.Som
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

/** Um passo do ensino. {@code qual} diz o que se aprende com ele. */
private class Passo(val diga: String, val dica: String, val qual: Int)
private const val SOZINHO = 0; private const val FRASE = 1; private const val LEITURA = 2; private const val CHEGA = 3

private fun passosDe(nome: String) = listOf(Passo(nome, "No seu tom normal.", SOZINHO), Passo(nome, "De novo, igual.", SOZINHO), Passo(nome, "Agora mais longe do celular.", SOZINHO), Passo(nome, "Como se estivesse com pressa.", SOZINHO),
    Passo("Hoje de manhã eu fui à padaria comprar pão e café. Depois caminhei até a praça, conversei com um amigo e voltei para casa antes do almoço.", "Leia em voz alta. É assim que eu aprendo o que não é o nome.", LEITURA))
private val DO_KHAORYN = listOf(
    Passo("Khaoryn", "No seu tom normal.", SOZINHO), Passo("Khaoryn", "De novo, igual.", SOZINHO), Passo("Khaoryn", "Agora mais longe do celular.", SOZINHO), Passo("Khaoryn", "Como se estivesse com pressa.", SOZINHO),
    Passo("Venha, Khaoryn", "A frase inteira, sem parar no meio.", FRASE), Passo("Khaoryn, analise isso pra mim", "A frase inteira, sem parar no meio.", FRASE),
    Passo("Hoje de manhã eu fui à padaria comprar pão e café. Depois caminhei até a praça, conversei com um amigo e voltei para casa antes do almoço.", "Leia em voz alta. É assim que eu aprendo o que não é o meu nome.", LEITURA),
    Passo("Já chega", "É como você me dispensa.", CHEGA), Passo("Já chega", "De novo.", CHEGA), Passo("Já chega", "Última.", CHEGA),
)

private fun juntar(p: List<ShortArray>) = ShortArray(p.size * Microfone.PEDACO).also { s -> p.forEachIndexed { i, x -> x.copyInto(s, i * Microfone.PEDACO) } }

/** O dono diz o nome, duas frases e uma leitura, e o celular aprende o jeito da voz dele. As gravações viram números e são jogadas fora. No fim, um teste de verdade. */
@Composable
fun TelaEnsinar(agente: ai.kouran.pessoal.conversa.Ajudante? = null, voltar: () -> Unit) {
    val PASSOS = remember(agente) { if (agente == null) DO_KHAORYN else passosDe(agente.nome) }; val deQuem = if (agente == null) Escuta.NOME else "agente-${agente.id}"
    val contexto = LocalContext.current; val linha = rememberCoroutineScope()
    val guardado = (contexto.applicationContext as Kouran).guardado
    var passo by remember { mutableIntStateOf(0) }
    val sons = remember { ArrayList<ShortArray>() }
    val moldes = remember { ArrayList<Array<FloatArray>>() }; val moldesChega = remember { ArrayList<Array<FloatArray>>() }
    var ensino by remember { mutableStateOf<Nome.Ensino?>(null) }
    var recado by remember { mutableStateOf("") }; var problema by remember { mutableStateOf(false) }
    var gravando by remember { mutableStateOf(false) }; var acertos by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { Escuta.ensinando = true; onDispose { Escuta.ensinando = false; Sinais.nivel(0f) } }
    fun dizer(t: String, ruim: Boolean = false) { recado = t; problema = ruim }

    suspend fun gravar(p: Passo): ShortArray? {
        val partes = ArrayList<ShortArray>(); val detector = Detector(pausa = if (p.qual == LEITURA) 1_700 else 650, espera = 12_000)
        Microfone.ouvir { som -> partes += som; val db = Sinal.db(Sinal.rms(som)); Sinais.nivel(((db + 62) / 42).toFloat().coerceIn(0f, 1f)); val v = detector.ouvir(db, 20); v != Detector.Vez.ACABOU && v != Detector.Vez.NINGUEM && partes.size < 50 * if (p.qual == LEITURA) 25 else 12 }
        return if (detector.vez == Detector.Vez.NINGUEM || detector.vez == Detector.Vez.ESPERANDO) null else juntar(partes)
    }

    /** Uma fala por vez até juntar todas. Uma que saiu diferente não entra, e ele diz por quê. */
    fun comecar() {
        gravando = true
        linha.launch {
            try {
                val o = withContext(Dispatchers.Default) { Escuta.ouvido(contexto) }
                while (passo < PASSOS.size) {
                    val p = PASSOS[passo]
                    val som = gravar(p) ?: return@launch dizer("Não ouvi. Toque em Continuar quando estiver em um lugar mais quieto.", true)
                    when (p.qual) {
                        SOZINHO, CHEGA -> {
                            val lista = if (p.qual == CHEGA) moldesChega else moldes
                            val novo = withContext(Dispatchers.Default) { Nome.molde(o, som) }
                            if (novo == null) { dizer("Não peguei bem. Diga só “${p.diga}”.", true); continue }
                            if (lista.isNotEmpty() && withContext(Dispatchers.Default) { lista.minOf { Nome.comparar(it, novo) } } > Nome.DIFERENTES) { dizer("Essa saiu bem diferente das outras. Diga “${p.diga}” de novo.", true); continue }
                            lista += novo
                        }
                        LEITURA -> if (som.size < Som.TAXA * 5) { dizer("Foi curto demais. Leia o texto inteiro, sem pressa.", true); continue } else sons += som
                        else -> sons += som
                    }
                    Sinais.gesto(Gesto.ENFATIZAR); dizer(listOf("Isso!", "Boa!", "Peguei.", "Perfeito.")[passo % 4]); passo++
                }
                dizer("Aprendendo…")
                val e = withContext(Dispatchers.Default) { Nome.aprender(o, moldes, if (agente == null) sons.take(2) else emptyList(), sons.last()) }
                val c = if (agente != null) null else withContext(Dispatchers.Default) { Nome.aprender(o, moldesChega, emptyList(), sons.last()) }
                withContext(Dispatchers.IO) { Escuta.guardar(contexto, deQuem, e); c?.let { Escuta.guardar(contexto, Escuta.CHEGA, it) } }
                if (agente == null) guardado.escuta = true; ensino = e; sons.clear(); dizer("Aprendi sua voz."); Sinais.gesto(Gesto.CELEBRAR)
            } catch (falha: SemSom) { dizer(falha.message.orEmpty(), true) } finally { gravando = false; Sinais.nivel(0f) }
        }
    }

    /** O teste usa o mesmo ouvido da escuta. Se ele errar, aquela chamada entra no ensino e a próxima fica mais fácil. */
    fun testar() {
        val e = ensino ?: return
        gravando = true; dizer("Pode chamar, de onde você estiver.")
        linha.launch {
            try {
                val o = Escuta.ouvido(contexto); val quem = Nome.Reconhecedor(o, e, guardado.ouvidoFino); val detector = Detector(pausa = 1_200, espera = 12_000); val partes = ArrayList<ShortArray>(); var ouviu = false
                Microfone.ouvir { som -> partes += som; val db = Sinal.db(Sinal.rms(som)); Sinais.nivel(((db + 62) / 42).toFloat().coerceIn(0f, 1f)); if (quem.ouvir(som) != null) ouviu = true; val v = detector.ouvir(db, 20); !ouviu && v != Detector.Vez.ACABOU && v != Detector.Vez.NINGUEM && partes.size < 50 * 15 }
                if (ouviu) { acertos++; Sinais.gesto(Gesto.CELEBRAR); dizer("Ouvi você!") }
                else if (detector.vez != Detector.Vez.ACABOU) dizer("Não ouvi nada. Tente de novo.", true)
                else {
                    val (nota, trecho) = withContext(Dispatchers.Default) { Nome.melhor(o, juntar(partes), e.moldes) }
                    if (trecho != null && nota < e.leitura * 1.15f) { val novo = e.com(trecho); withContext(Dispatchers.IO) { Escuta.guardar(contexto, deQuem, novo) }; ensino = novo; dizer("Essa passou, mas aprendi com ela. Chame de novo.", true) }
                    else dizer("Não pareceu o meu nome. Diga “${agente?.nome ?: "Khaoryn"}” do jeito que ensinou.", true)
                }
            } catch (falha: SemSom) { dizer(falha.message.orEmpty(), true) } finally { gravando = false; Sinais.nivel(0f) }
        }
    }
    val p = PASSOS.getOrNull(passo); val pronto = ensino != null
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Ensinar a minha voz", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            NucleoVivo(if (gravando) Estado.OUVINDO else if (pronto) Estado.FELIZ else Estado.REPOUSO, Modifier.size(210.dp))
            if (!pronto && p != null) {
                LinearProgressIndicator({ passo / PASSOS.size.toFloat() }, Modifier.fillMaxWidth())
                Text("${passo + 1} de ${PASSOS.size}. Diga:", color = Cores.suave, fontSize = 15.sp)
                Text("“${p.diga}”", color = Cores.branco, fontSize = if (p.qual == LEITURA) 21.sp else 29.sp, lineHeight = if (p.qual == LEITURA) 29.sp else 36.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                Text(p.dica, color = Cores.lavanda, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            if (recado.isNotEmpty()) Text(recado, (if (problema) Modifier.alvo(ALVO_ERRO) else Modifier).semantics { liveRegion = LiveRegionMode.Polite }, if (problema) Cores.perigo else Cores.lavanda, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
            if (!pronto) {
                Button(::comecar, Modifier.fillMaxWidth().heightIn(min = 54.dp), !gravando) { Text(if (gravando) "Ouvindo…" else if (passo == 0) "Começar" else "Continuar") }
                Text("Leva um minuto, e no fim eu já fico esperando você me chamar. As gravações não são guardadas: ficam só os números do som, neste celular.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            } else {
                Text(if (acertos == 0) "Agora o teste de verdade: me chame algumas vezes, de perto e de longe." else "Acertei $acertos. Teste mais, mude a distância, ou conclua.", color = Cores.suave, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                Button(::testar, Modifier.fillMaxWidth().heightIn(min = 54.dp), !gravando) { Text(if (gravando) "Ouvindo…" else "Testar me chamando") }
                TextButton(voltar) { Text("Concluir", color = Cores.lavanda, fontSize = 16.sp) }
            }
        }
    }
}
