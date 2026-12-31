package ai.kouran.pessoal.voz

import ai.kouran.pessoal.BuildConfig
import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.Som
import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class SemSom(mensagem: String) : Exception(mensagem)

/** Entrega o microfone em pedaços de 20 ms. Se uma fonte vier muda, tenta a próxima sozinho. */
object Microfone {
    const val PEDACO = Som.TAXA / 50

    /** {@code aoOuvir} devolve falso para parar. Cancelar a corrotina também fecha o microfone. */
    @SuppressLint("MissingPermission")
    suspend fun ouvir(aoOuvir: suspend (ShortArray) -> Boolean) = withContext(Dispatchers.IO) {
        if (BuildConfig.SERVIDOR_DE_PROVA.isNotEmpty()) return@withContext deMentira(aoOuvir)
        var erro = "O microfone não abriu."
        for ((_, fonte) in Som.FONTES) {
            val minimo = AudioRecord.getMinBufferSize(Som.TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val m = try { AudioRecord(fonte, Som.TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minimo, Som.TAXA)) } catch (_: IllegalArgumentException) { continue }
            try {
                if (m.state != AudioRecord.STATE_INITIALIZED) continue
                m.startRecording()
                if (m.recordingState != AudioRecord.RECORDSTATE_RECORDING) { erro = "Outro app está usando o microfone."; continue }
                val pedaco = ShortArray(PEDACO)
                var mudos = 0
                var vivo = false
                while (true) {
                    coroutineContext.ensureActive()
                    var tem = 0
                    while (tem < PEDACO) { val n = m.read(pedaco, tem, PEDACO - tem); if (n <= 0) throw SemSom("O microfone parou de funcionar."); tem += n }
                    if (!vivo) if (pedaco.all { it == 0.toShort() }) mudos++ else vivo = true
                    if (mudos >= 40) { erro = if (m.activeRecordingConfiguration?.isClientSilenced == true) "O Android silenciou o microfone. Feche outros apps que gravam som." else "O microfone só mandou silêncio."; break }
                    if (!aoOuvir(pedaco.copyOf())) return@withContext
                }
            } finally { m.release() }
        }
        throw SemSom(erro)
    }

    /** Só na versão de prova: silêncio, um som parecido com voz e silêncio. */
    private suspend fun deMentira(aoOuvir: suspend (ShortArray) -> Boolean) {
        val som = ShortArray(Som.TAXA / 2) + Sinal.teste(Som.TAXA, 1.5) + ShortArray(Som.TAXA * 20)
        var i = 0
        while (i + PEDACO <= som.size && aoOuvir(som.copyOfRange(i, i + PEDACO))) { i += PEDACO; kotlinx.coroutines.delay(20) }
    }
}
