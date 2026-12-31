package ai.kouran.pessoal

import android.app.Activity
import android.graphics.RuntimeShader
import android.media.AudioAttributes
import android.media.MediaRecorder
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.tela.Cores
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Anel de energia com peso ajustável. Serve para medir a placa gráfica, não é o núcleo final. */
private fun desenho(camadas: Int) = """
uniform float2 tela; uniform float t;
float acaso(float2 p){ p = fract(p * float2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float ruido(float2 p){ float2 i = floor(p), f = fract(p); f = f*f*(3.0-2.0*f);
  return mix(mix(acaso(i), acaso(i+float2(1,0)), f.x), mix(acaso(i+float2(0,1)), acaso(i+float2(1,1)), f.x), f.y); }
half4 main(float2 c){
  float2 p = (c - 0.5*tela) / (0.5*min(tela.x, tela.y)); float r = length(p), a = atan(p.y, p.x); float3 cor = float3(0.0);
  for (int i = 0; i < $camadas; i++){ float f = float(i), b = a + t*(0.3 + 0.05*f)*(mod(f, 2.0)*2.0 - 1.0);
    float n = ruido(float2(cos(b), sin(b))*2.4 + f*3.1 + t*0.3);
    float d = abs(r - 0.62 - 0.07*sin(2.0*b + f + t) - 0.10*(n - 0.5));
    cor += mix(float3(0.30,0.16,1.0), float3(0.85,0.45,1.0), n) * 0.010/(d + 0.006) * (0.35 + n) * 6.0/float($camadas); }
  cor = 1.0 - exp(-cor); return half4(half3(cor), 1.0); }
"""

private class Etapa(val titulo: String, val texto: String, val parte: Float)

/** Conduz as medições uma a uma. Uma que falhe é anotada e as outras seguem. */
@Composable
fun Medicao(tela: Activity, terminar: (String?) -> Unit) {
    var etapa by remember { mutableStateOf(Etapa("Preparando", "", 0f)) }
    var camadas by remember { mutableStateOf(0) }
    var nivel by remember { mutableFloatStateOf(-1f) }
    var pergunta by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    val quadros = remember { ArrayList<Long>() }
    val placa = remember { ArrayList<Long>() }
    BackHandler { terminar(null) }
    LigarTela(tela, placa)
    LaunchedEffect(Unit) {
        val linhas = ArrayList<String>()
        suspend fun medir(nome: String, trabalho: suspend () -> String) {
            val valor = try { trabalho() } catch (parou: CancellationException) { throw parou } catch (erro: Exception) { "falhou: ${erro.message ?: erro.javaClass.simpleName}" }
            linhas += "$nome: $valor"
        }
        suspend fun <T> fora(trabalho: () -> T) = withContext(Dispatchers.IO) { trabalho() }

        for ((i, peso) in listOf(6, 14, 28).withIndex()) {
            etapa = Etapa("Animação", "Só olhe. Leva alguns segundos.", .02f + i * .08f)
            medir("Animação peso ${i + 1}") {
                camadas = peso
                delay(700)
                synchronized(placa) { placa.clear() }
                quadros.clear()
                delay(4_000)
                val hertz = tela.display?.refreshRate ?: 60f
                val medida = Sinal.quadros(quadros.toList(), hertz)
                val gpu = synchronized(placa) { Sinal.percentil(placa.map { it / 1e6 }, .9) }
                "${medida.porSegundo} quadros/s em tela de ${Math.round(hertz)} Hz, ${medida.atrasados}% atrasados, pior ${medida.pior} ms, placa gráfica ${"%.1f".format(java.util.Locale.ROOT, gpu)} ms"
            }
        }
        camadas = 0
        linhas += "Volumes: " + Som.volumes(tela)
        var melhor: Som.Gravacao? = null
        for ((i, fonte) in Som.FONTES.withIndex()) medir("Microfone ${fonte.first}") {
            val aoMedir = { v: Float -> nivel = v }
            etapa = Etapa("Microfone ${i + 1} de 3", "Fique em silêncio.", .28f + i * .13f)
            delay(900)
            val silencio = fora { Som.gravar(fonte.second, 1_500, nivel = aoMedir) }
            etapa = Etapa("Microfone ${i + 1} de 3", "Agora leia em voz normal:\n\n“Oi, Kouran. Amanhã às nove horas eu tenho uma consulta.”", .33f + i * .13f)
            val fala = fora { Som.gravar(fonte.second, 5_000, nivel = aoMedir) }
            if (melhor == null) melhor = fala
            Som.resumir(silencio, fala)
        }
        nivel = -1f
        melhor?.let { gravado ->
            medir("Ouviu a própria voz") {
                etapa = Etapa("Sua voz", "Vou tocar o que o microfone ouviu.", .68f)
                delay(700)
                fora { Som.tocar(gravado.som, AudioAttributes.USAGE_MEDIA) }
                etapa = Etapa("Sua voz", "Você ouviu a sua voz?", .74f)
                val resposta = CompletableDeferred<Boolean>().also { pergunta = it }
                if (resposta.await()) "sim" else "não"
            }
            pergunta = null
        }
        etapa = Etapa("Alto-falante", "Fique em silêncio. O celular vai apitar cinco vezes.", .78f)
        delay(900)
        val ouvir = MediaRecorder.AudioSource.VOICE_RECOGNITION
        val ligacao = MediaRecorder.AudioSource.VOICE_COMMUNICATION
        medir("Som de mídia") { fora { Som.voltaCompleta(AudioAttributes.USAGE_MEDIA, ouvir, false) } }
        medir("Som de assistente") { fora { Som.voltaCompleta(AudioAttributes.USAGE_ASSISTANT, ouvir, false) } }
        etapa = Etapa("Alto-falante", "Mais três.", .86f)
        medir("Som de ligação") { fora { Som.voltaCompleta(AudioAttributes.USAGE_VOICE_COMMUNICATION, ouvir, false) } }
        medir("Eco com mídia") { fora { Som.voltaCompleta(AudioAttributes.USAGE_MEDIA, ligacao, true) } }
        medir("Eco em modo telefone") { fora { Som.comoLigacao(tela) { Som.voltaCompleta(AudioAttributes.USAGE_VOICE_COMMUNICATION, ligacao, true) } } }
        etapa = Etapa("Voz do Android", "Procurando vozes em português.", .95f)
        medir("Voz do Android") { fora { VozDoAndroid.medir(tela) } }
        terminar(linhas.joinToString("\n"))
    }
    Column(
        Modifier.fillMaxSize().background(Cores.fundo).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        LinearProgressIndicator({ etapa.parte }, Modifier.fillMaxWidth())
        Text(etapa.titulo, color = Cores.branco, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Text(etapa.texto, color = Cores.lavanda, fontSize = 20.sp, lineHeight = 28.sp, textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (camadas > 0) Anel(camadas, quadros)
            if (nivel >= 0) LinearProgressIndicator({ nivel }, Modifier.fillMaxWidth().heightIn(min = 14.dp), color = Cores.violeta)
        }
        pergunta?.let { resposta ->
            Row(Modifier.widthIn(max = 480.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button({ resposta.complete(true) }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Ouvi") }
                OutlinedButton({ resposta.complete(false) }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Não ouvi") }
            }
        }
        OutlinedButton({ terminar(null) }, Modifier.heightIn(min = 48.dp)) { Text("Cancelar") }
    }
}

@Composable
private fun Anel(camadas: Int, quadros: ArrayList<Long>) {
    val sombra = remember(camadas) { RuntimeShader(desenho(camadas)) }
    val pincel = remember(sombra) { ShaderBrush(sombra) }
    var tempo by remember { mutableFloatStateOf(0f) }
    // O relógio de quadros não obedece à opção "animações desligadas" do Android.
    LaunchedEffect(camadas) {
        val inicio = withFrameNanos { it }
        var antes = inicio
        while (true) withFrameNanos { agora -> quadros += agora - antes; antes = agora; tempo = (agora - inicio) / 1e9f }
    }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
        sombra.setFloatUniform("tela", size.width, size.height)
        sombra.setFloatUniform("t", tempo)
        drawRect(pincel)
    }
}

/** Mantém a tela acesa no ritmo mais alto e anota quanto a placa gráfica trabalha em cada quadro. */
@Composable
private fun LigarTela(tela: Activity, placa: ArrayList<Long>) = DisposableEffect(Unit) {
    val janela = tela.window
    val antes = janela.attributes.preferredDisplayModeId
    val atual = tela.display?.mode
    val melhor = tela.display?.supportedModes?.filter { it.physicalWidth == atual?.physicalWidth && it.physicalHeight == atual.physicalHeight }?.maxByOrNull { it.refreshRate }
    janela.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    if (melhor != null) janela.attributes = janela.attributes.apply { preferredDisplayModeId = melhor.modeId }
    val linha = HandlerThread("quadros").apply { start() }
    val ouvinte = Window.OnFrameMetricsAvailableListener { _, dados, _ -> synchronized(placa) { placa += dados.getMetric(FrameMetrics.GPU_DURATION) } }
    janela.addOnFrameMetricsAvailableListener(ouvinte, Handler(linha.looper))
    onDispose {
        janela.removeOnFrameMetricsAvailableListener(ouvinte)
        linha.quitSafely()
        janela.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        janela.attributes = janela.attributes.apply { preferredDisplayModeId = antes }
    }
}
