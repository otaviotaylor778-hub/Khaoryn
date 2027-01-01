package ai.kouran.pessoal

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Descobre quais vozes em português o celular já tem. Bloqueia; chame fora da tela. */
@Suppress("OVERRIDE_DEPRECATION")
object VozDoAndroid {
    fun medir(contexto: Context): String {
        val pronto = CountDownLatch(1)
        var estado = TextToSpeech.ERROR
        val fala = TextToSpeech(contexto) { estado = it; pronto.countDown() }
        try {
            if (!pronto.await(10, TimeUnit.SECONDS) || estado != TextToSpeech.SUCCESS) return "não respondeu"
            val portugues = fala.voices.orEmpty().filter { it.locale.language == "pt" }
            val instaladas = portugues.filter { !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
            val inicio = "motor ${fala.defaultEngine}, ${portugues.size} vozes em português, ${instaladas.size} sem internet"
            val voz = instaladas.maxByOrNull { (if (it.locale.country == "BR") 1_000 else 0) + it.quality } ?: return inicio
            fala.voice = voz
            val arquivo = File(contexto.cacheDir, "voz.wav")
            val fim = CountDownLatch(1)
            var falhou = false
            fala.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) = fim.countDown()
                @Deprecated("Deprecated in Java") @Suppress("OVERRIDE_DEPRECATION")
                override fun onError(utteranceId: String?) { falhou = true; fim.countDown() }
            })
            val antes = System.nanoTime()
            fala.synthesizeToFile(Chamado.falar("Olá! Eu sou o Khaoryn e esta é a minha voz."), Bundle(), arquivo, "teste")
            val acabou = fim.await(20, TimeUnit.SECONDS)
            val tempo = (System.nanoTime() - antes) / 1_000_000
            val tamanho = arquivo.length()
            arquivo.delete()
            return "$inicio, ${voz.name}: " + if (!acabou || falhou || tamanho < 1_000) "falhou" else "gerou em $tempo ms"
        } finally {
            fala.shutdown()
        }
    }
}
