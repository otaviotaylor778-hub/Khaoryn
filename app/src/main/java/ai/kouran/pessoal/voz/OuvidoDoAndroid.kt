package ai.kouran.pessoal.voz

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** O reconhecimento de fala que já vem no celular. Não precisa de chave. */
object OuvidoDoAndroid {
    fun existe(contexto: Context) = SpeechRecognizer.isRecognitionAvailable(contexto)

    suspend fun ouvir(contexto: Context, controle: (SpeechRecognizer) -> Unit, nivel: (Float) -> Unit, parcial: (String) -> Unit): String = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { volta ->
            val ouvido = SpeechRecognizer.createSpeechRecognizer(contexto)
            var ultimo = ""
            fun texto(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            fun fechar() { ouvido.setRecognitionListener(null); ouvido.destroy() }
            volta.invokeOnCancellation { contexto.mainExecutor.execute { ouvido.cancel(); ouvido.destroy() } }
            ouvido.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = nivel(((rmsdB + 2) / 12).coerceIn(0f, 1f))
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) { texto(partialResults).takeIf { it.isNotBlank() }?.let { ultimo = it; parcial(it) } }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                override fun onResults(results: Bundle?) { if (volta.isActive) { fechar(); volta.resume(texto(results).ifBlank { ultimo }) } }
                override fun onError(error: Int) {
                    if (!volta.isActive) return
                    fechar()
                    if (ultimo.isNotBlank()) volta.resume(ultimo) else volta.resumeWithException(SemSom(explicar(error)))
                }
            })
            ouvido.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, contexto.packageName))
            controle(ouvido)
        }
    }

    private fun explicar(codigo: Int) = when (codigo) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não ouvi sua voz. Tente de novo, mais perto do microfone."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "O reconhecimento do celular precisa de internet e não conseguiu conectar."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "O reconhecimento do celular está sem permissão de microfone."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "O reconhecimento do celular não tem português. Adicione uma chave do Groq em Modelos de IA."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "O reconhecimento do celular está ocupado. Tente de novo."
        else -> "O reconhecimento do celular falhou (código $codigo)."
    }
}
