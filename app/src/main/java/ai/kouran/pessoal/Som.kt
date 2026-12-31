package ai.kouran.pessoal

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.os.SystemClock

/** Microfone e alto-falante de verdade. Nada é gravado em arquivo nem sai do celular. */
object Som {
    const val TAXA = 16_000
    val FONTES = listOf(
        "Reconhecimento" to MediaRecorder.AudioSource.VOICE_RECOGNITION,
        "Ligação" to MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        "Comum" to MediaRecorder.AudioSource.MIC,
    )

    class Gravacao(val som: ShortArray, val calado: Boolean)

    /** Bloqueia por {@code milissegundos}. {@code comecou} roda quando a gravação já está valendo. */
    @SuppressLint("MissingPermission")
    fun gravar(fonte: Int, milissegundos: Int, tirarEco: Boolean = false, nivel: (Float) -> Unit = {}, comecou: () -> Unit = {}): Gravacao {
        val minimo = AudioRecord.getMinBufferSize(TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val microfone = AudioRecord(fonte, TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minimo, TAXA))
        var eco: AcousticEchoCanceler? = null
        try {
            check(microfone.state == AudioRecord.STATE_INITIALIZED) { "o microfone não abriu" }
            if (tirarEco && AcousticEchoCanceler.isAvailable()) eco = AcousticEchoCanceler.create(microfone.audioSessionId)?.also { it.enabled = true }
            microfone.startRecording()
            check(microfone.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "outro app está usando o microfone" }
            val som = ShortArray(TAXA / 1_000 * milissegundos)
            var tem = 0
            var avisou = false
            var calado = false
            val prazo = SystemClock.elapsedRealtime() + milissegundos + 3_000
            while (tem < som.size && SystemClock.elapsedRealtime() < prazo) {
                val lidas = microfone.read(som, tem, minOf(TAXA / 20, som.size - tem), AudioRecord.READ_NON_BLOCKING)
                check(lidas >= 0) { "o microfone parou (código $lidas)" }
                if (lidas == 0) { Thread.sleep(5); continue }
                if (!avisou) { avisou = true; comecou() }
                nivel(((Sinal.db(Sinal.rms(som, tem, tem + lidas)) + 60) / 50).toFloat().coerceIn(0f, 1f))
                calado = calado || microfone.activeRecordingConfiguration?.isClientSilenced == true
                tem += lidas
            }
            check(tem > 0) { "o microfone não mandou som" }
            return Gravacao(som.copyOf(tem), calado)
        } finally {
            eco?.release()
            microfone.release()
        }
    }

    /** Toca e só volta quando o som termina. */
    fun tocar(som: ShortArray, uso: Int) {
        val alto = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(uso).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(TAXA).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(som.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
        try {
            alto.write(som, 0, som.size)
            alto.play()
            Thread.sleep(som.size * 1_000L / TAXA + 250)
        } finally {
            alto.release()
        }
    }

    /** Toca o som de teste e procura por ele no microfone: prova que o alto-falante e o microfone funcionam, sem depender de opinião. */
    fun voltaCompleta(uso: Int, fonte: Int, tirarEco: Boolean): String {
        val antes = 500
        val teste = Sinal.teste(TAXA, 1.2)
        var tocador: Thread? = null
        val gravado = gravar(fonte, 2_600, tirarEco) {
            tocador = Thread { Thread.sleep(antes.toLong()); runCatching { tocar(teste, uso) } }.also { it.start() }
        }.also { tocador?.join() }.som
        val chegou = Sinal.chegada(gravado, TAXA, TAXA / 1_000 * (antes - 40)) ?: return "não ouvido"
        val forca = Sinal.db(Sinal.notas(gravado, TAXA, chegou, chegou + TAXA))
        return "ouvido a ${Math.round(forca)} dB, atraso ${maxOf(0, chegou * 1_000 / TAXA - antes)} ms"
    }

    /** O modo de telefone do Android, com o som no alto-falante. Sempre volta ao normal no fim. */
    fun comoLigacao(contexto: Context, trabalho: () -> String): String {
        val audio = contexto.getSystemService(AudioManager::class.java)
        val alto = audio.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        try {
            if (alto != null) audio.setCommunicationDevice(alto)
            Thread.sleep(300)
            return trabalho()
        } finally {
            audio.clearCommunicationDevice()
            audio.mode = AudioManager.MODE_NORMAL
        }
    }

    fun volumes(contexto: Context): String {
        val audio = contexto.getSystemService(AudioManager::class.java)
        fun de(tipo: Int) = "${audio.getStreamVolume(tipo)}/${audio.getStreamMaxVolume(tipo)}"
        val toque = when (audio.ringerMode) { AudioManager.RINGER_MODE_SILENT -> "silencioso"; AudioManager.RINGER_MODE_VIBRATE -> "vibrar"; else -> "normal" }
        return "mídia ${de(AudioManager.STREAM_MUSIC)}, ligação ${de(AudioManager.STREAM_VOICE_CALL)}, toque $toque" + if (audio.isMicrophoneMute) ", MICROFONE MUDO" else ""
    }

    fun volumeDeMidia(contexto: Context): Float {
        val audio = contexto.getSystemService(AudioManager::class.java)
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }

    /** Uma linha por fonte: o quanto a fala fica acima do barulho é o que decide se dá para entender. */
    fun resumir(silencio: Gravacao, fala: Gravacao): String {
        val fundo = Sinal.db(Sinal.percentil(Sinal.volumes(silencio.som, TAXA / 50), .5))
        val voz = Sinal.db(Sinal.percentil(Sinal.volumes(fala.som, TAXA / 50), .9))
        val estouro = fala.som.count { it >= 32_700 || it <= -32_700 } * 100.0 / fala.som.size
        return "fala ${Math.round(voz)} dB, fundo ${Math.round(fundo)} dB, diferença ${Math.round(voz - fundo)}" +
            (if (estouro > .1) ", estourando" else "") + (if (fala.calado) ", ANDROID SILENCIOU" else "") + (if (fala.som.all { it == 0.toShort() }) ", MUDO" else "")
    }
}
