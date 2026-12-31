package ai.kouran.pessoal.voz

import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.local.VozesDoCelular
import ai.kouran.pessoal.nucleo.Sinais
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class VozPossivel(val id: String, val nome: String)

/**
 * Lê em voz alta. A voz do Android gera o som e o app toca, para a boca do núcleo seguir o som de verdade
 * e para parar na mesma hora. Enquanto uma frase toca, a próxima já está sendo gerada.
 */
class Falante(private val contexto: Context, private val vozEscolhida: () -> String, private val velocidade: () -> Float, private val neurais: VozesDoCelular? = null) {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val quem = MutableStateFlow(0L)
    /** Qual mensagem está sendo lida; 0 quando está calado. */
    val falando: StateFlow<Long> = quem.asStateFlow()
    private val problema = MutableStateFlow("")
    val aviso: StateFlow<String> = problema.asStateFlow()

    private val dizendo = MutableStateFlow("")
    /** A frase que está tocando agora. */
    val frase: StateFlow<String> = dizendo.asStateFlow()
    /** Volume, em dB, do som que está saindo agora. */
    @Volatile var volume = -120.0
        private set
    @Volatile private var ligacao = false

    /** No ouvido, como em um telefonema, o som precisa passar pelo modo de ligação do Android. */
    fun emLigacao(noOuvido: Boolean) {
        ligacao = noOuvido
        val ouvido = audio.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        if (noOuvido && ouvido != null) { audio.mode = AudioManager.MODE_IN_COMMUNICATION; audio.setCommunicationDevice(ouvido) } else if (audio.mode == AudioManager.MODE_IN_COMMUNICATION) { audio.clearCommunicationDevice(); audio.mode = AudioManager.MODE_NORMAL }
    }

    private val trava = Mutex()
    private var motor: TextToSpeech? = null
    private val esperas = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private var contador = 0
    private val audio = contexto.getSystemService(AudioManager::class.java)
    private val jeito get() = AudioAttributes.Builder().setUsage(if (ligacao) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    /** Uma fala em andamento. Recebe o texto conforme ele chega. */
    inner class Leitura internal constructor(val id: Long) {
        private val frases = Frases()
        private val fila = Channel<String>(Channel.UNLIMITED)
        internal lateinit var trabalho: Job
        fun texto(tudo: String, acabou: Boolean) { frases.novas(tudo, acabou).forEach { fila.trySend(it) }; if (acabou) fila.close() }
        internal fun entrada() = fila
    }

    private var atual: Leitura? = null

    @Synchronized fun comecar(id: Long): Leitura {
        parar()
        problema.value = ""
        val leitura = Leitura(id)
        quem.value = id
        leitura.trabalho = linha.launch {
            val foco = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(jeito).build()
            audio.requestAudioFocus(foco)
            try {
                coroutineScope {
                    val prontos = Channel<Pair<String, Onda.Som>>(1)
                    launch { try { for (frase in leitura.entrada()) prontos.send(frase to gerar(frase)) } finally { prontos.close() } }
                    for ((frase, som) in prontos) { dizendo.value = frase; tocar(som) }
                }
            } catch (parou: CancellationException) { throw parou
            } catch (falha: SemSom) { problema.value = falha.message.orEmpty()
            } finally {
                Sinais.boca(null); volume = -120.0; dizendo.value = ""; audio.abandonAudioFocusRequest(foco)
                quem.compareAndSet(id, 0)
            }
        }
        atual = leitura
        return leitura
    }

    fun ler(id: Long, texto: String) = comecar(id).texto(texto, true)

    @Synchronized fun parar() { atual?.trabalho?.cancel(); atual = null; quem.value = 0 }

    private suspend fun abrir(): TextToSpeech = trava.withLock {
        motor?.let { return it }
        val pronto = CompletableDeferred<Int>()
        val novo = TextToSpeech(contexto) { pronto.complete(it) }
        if (withTimeoutOrNull(8_000) { pronto.await() } != TextToSpeech.SUCCESS) { novo.shutdown(); throw SemSom("A voz do Android não respondeu.") }
        novo.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) { esperas.remove(utteranceId)?.complete(true) }
            @Deprecated("Deprecated in Java") @Suppress("OVERRIDE_DEPRECATION")
            override fun onError(utteranceId: String?) { esperas.remove(utteranceId)?.complete(false) }
            override fun onError(utteranceId: String?, errorCode: Int) { esperas.remove(utteranceId)?.complete(false) }
        })
        motor = novo
        novo
    }

    private fun boas(t: TextToSpeech): List<Voice> = runCatching { t.voices }.getOrNull().orEmpty().filterNotNull()
        .filter { it.locale.language == "pt" && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
        .sortedWith(compareByDescending<Voice> { it.locale.country == "BR" }.thenBy { it.isNetworkConnectionRequired }.thenByDescending { it.quality }.thenBy { it.name })

    suspend fun vozes(): List<VozPossivel> = boas(abrir()).mapIndexed { i, v -> VozPossivel(v.name, "Voz ${i + 1}" + (if (v.locale.country == "BR") "" else " (Portugal)") + if (v.isNetworkConnectionRequired) ", pela internet" else "") }

    private suspend fun gerar(frase: String): Onda.Som {
        val escolhida = vozEscolhida()
        if (neurais != null && neurais.temVoz(escolhida)) return neurais.falar(escolhida, frase, velocidade())
        val t = abrir()
        val vozes = boas(t)
        val voz = vozes.firstOrNull { it.name == vozEscolhida() } ?: vozes.firstOrNull()
        if (voz != null) t.voice = voz else if (t.setLanguage(Locale.forLanguageTag("pt-BR")) < TextToSpeech.LANG_AVAILABLE) throw SemSom("Este celular não tem voz em português. Instale em Configurações do Android, Texto para fala.")
        t.setSpeechRate(velocidade())
        val id = "fala-${++contador}"
        val arquivo = File(contexto.cacheDir, "$id.wav")
        val espera = CompletableDeferred<Boolean>()
        esperas[id] = espera
        try {
            if (t.synthesizeToFile(frase, Bundle(), arquivo, id) != TextToSpeech.SUCCESS) throw SemSom("A voz do Android recusou o texto.")
            if (withTimeoutOrNull(20_000) { espera.await() } != true) throw SemSom("A voz do Android falhou.")
            return Onda.ler(arquivo.readBytes())?.takeIf { it.amostras.isNotEmpty() } ?: throw SemSom("A voz do Android gerou um som vazio.")
        } finally { esperas.remove(id); arquivo.delete() }
    }

    private suspend fun tocar(som: Onda.Som) {
        val boca = Onda.boca(som); val volumes = Sinal.volumes(som.amostras, som.taxa / 50); val largura = Onda.largura(som)
        val alto = AudioTrack.Builder().setAudioAttributes(jeito)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(som.taxa).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(som.amostras.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
        try {
            if (alto.write(som.amostras, 0, som.amostras.size) <= 0) throw SemSom("O alto-falante não abriu.")
            alto.play()
            val limite = System.nanoTime() + (som.amostras.size * 1_000_000_000L / som.taxa) + 1_500_000_000L
            while (System.nanoTime() < limite) {
                val onde = alto.playbackHeadPosition
                if (onde >= som.amostras.size - som.taxa / 100) break
                val i = (onde / (som.taxa / 50)).coerceIn(0, boca.lastIndex.coerceAtLeast(0))
                if (boca.isNotEmpty()) { Sinais.boca(boca[i], largura[i]); volume = Sinal.db(volumes[i]) }
                delay(20)
            }
        } finally { runCatching { alto.pause(); alto.flush() }; alto.release() }
    }
}
