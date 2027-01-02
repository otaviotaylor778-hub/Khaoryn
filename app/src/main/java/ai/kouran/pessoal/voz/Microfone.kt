package ai.kouran.pessoal.voz

import ai.kouran.pessoal.BuildConfig
import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.Som
import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import kotlinx.coroutines.Dispatchers
import java.io.File
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class SemSom(mensagem: String) : Exception(mensagem)

/** Entrega o microfone em pedaços de 20 ms. Se uma fonte vier muda, tenta a próxima sozinho. */
object Microfone {
    const val PEDACO = Som.TAXA / 50

    /** {@code aoOuvir} devolve falso para parar. Cancelar a corrotina também fecha o microfone. */
    @SuppressLint("MissingPermission")
    suspend fun ouvir(chamada: Boolean = false, calmo: () -> Boolean = { false }, aoOuvir: suspend (ShortArray) -> Boolean) = withContext(Dispatchers.IO) {
        if (BuildConfig.SERVIDOR_DE_PROVA.isNotEmpty()) return@withContext deMentira(chamada, aoOuvir)
        var erro = "O microfone não abriu."
        // Na chamada, a fonte de ligação vem primeiro porque o Android tira dela o som do alto-falante.
        for ((_, fonte) in if (chamada) Som.FONTES.sortedBy { it.second != MediaRecorder.AudioSource.VOICE_COMMUNICATION } else Som.FONTES) {
            val minimo = AudioRecord.getMinBufferSize(Som.TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val m = try { AudioRecord(fonte, Som.TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minimo, Som.TAXA)) } catch (_: IllegalArgumentException) { continue }
            var eco: AcousticEchoCanceler? = null
            try {
                if (m.state != AudioRecord.STATE_INITIALIZED) continue
                if (chamada && AcousticEchoCanceler.isAvailable()) eco = AcousticEchoCanceler.create(m.audioSessionId)?.also { it.enabled = true }
                m.startRecording()
                if (m.recordingState != AudioRecord.RECORDSTATE_RECORDING) { erro = "Outro app está usando o microfone."; continue }
                val pedaco = ShortArray(PEDACO); val bloco = ShortArray(PEDACO * 6)
                var mudos = 0
                var vivo = false
                while (true) {
                    coroutineContext.ensureActive()
                    // Em silêncio, o celular acorda 8 vezes por segundo em vez de 50: o som é o mesmo, só chega em pedaços maiores.
                    if (vivo && calmo()) {
                        var tem = 0; while (tem < bloco.size) { val n = m.read(bloco, tem, bloco.size - tem); if (n <= 0) throw SemSom("O microfone parou de funcionar."); tem += n }
                        for (i in 0 until 6) if (!aoOuvir(bloco.copyOfRange(i * PEDACO, (i + 1) * PEDACO))) return@withContext
                        continue
                    }
                    var tem = 0
                    while (tem < PEDACO) { val n = m.read(pedaco, tem, PEDACO - tem); if (n <= 0) throw SemSom("O microfone parou de funcionar."); tem += n }
                    if (!vivo) if (pedaco.all { it == 0.toShort() }) mudos++ else vivo = true
                    if (mudos >= 40) { erro = if (m.activeRecordingConfiguration?.isClientSilenced == true) "O Android silenciou o microfone. Feche outros apps que gravam som." else "O microfone só mandou silêncio."; break }
                    if (!aoOuvir(pedaco.copyOf())) return@withContext
                }
            } finally { eco?.release(); m.release() }
        }
        throw SemSom(erro)
    }

    /** Só na versão de prova: cada arquivo posto na pasta é "dito" uma vez, na ordem, com um chiado baixo entre eles. */
    private suspend fun falas(pasta: File, aoOuvir: suspend (ShortArray) -> Boolean) {
        val sorte = java.util.Random(4)
        fun chiado(n: Int) = ShortArray(n) { (sorte.nextGaussian() * 30).toInt().toShort() }
        while (true) {
            val a = pasta.listFiles()?.filter { it.name.endsWith(".pcm") }?.minByOrNull { it.name }
            val som = if (a == null) chiado(PEDACO * 5) else { val b = java.nio.ByteBuffer.wrap(a.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer(); a.delete(); chiado(Som.TAXA) + ShortArray(b.remaining()) { (b.get() + sorte.nextGaussian() * 30).toInt().coerceIn(-32_768, 32_767).toShort() } + chiado(Som.TAXA * 2) }
            var i = 0
            while (i + PEDACO <= som.size) { if (!aoOuvir(som.copyOfRange(i, i + PEDACO))) return; i += PEDACO; kotlinx.coroutines.delay(20) }
        }
    }

    /** Só na versão de prova: silêncio, um som parecido com voz e silêncio. */
    private suspend fun deMentira(chamada: Boolean, aoOuvir: suspend (ShortArray) -> Boolean) {
        val fila = File("/sdcard/Android/data/${BuildConfig.APPLICATION_ID}/files/falas")
        if (fila.isDirectory) return falas(fila, aoOuvir)
        val som = ShortArray(Som.TAXA / 2) + Sinal.teste(Som.TAXA, 1.5) + ShortArray(Som.TAXA * if (chamada) 120 else 20)
        var i = 0
        while (i + PEDACO <= som.size && aoOuvir(som.copyOfRange(i, i + PEDACO))) { i += PEDACO; kotlinx.coroutines.delay(20) }
    }
}
