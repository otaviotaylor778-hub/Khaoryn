package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.acao.Despertar
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock

/** O celular pode encerrar o app a qualquer hora. Se o dono não mandou ele embora, um despertador do Android o traz de volta. */
object Volta {
    /** O dono quer ele por perto? */
    fun quer(c: Context) = (c.applicationContext as Kouran).guardado.run { !escondido && (flutuante && !soQuandoChamar || naTela) }
    private fun carta(c: Context) = PendingIntent.getBroadcast(c, 77_001, Intent(c, Despertar::class.java).setAction("voltar"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun marcar(c: Context, daqui: Long) {
        if (!quer(c)) return
        val g = (c.applicationContext as Kouran).guardado; val agora = System.currentTimeMillis()
        // Caiu muitas vezes seguidas: insistir só gastaria bateria. Tenta de novo bem mais tarde.
        val ultimas = (g.voltas.filter { agora - it < 10 * 60_000 } + agora).takeLast(12); g.voltas = ultimas
        val espera = if (daqui < 60_000 && ultimas.size > 6) 15 * 60_000 else daqui
        c.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + espera, carta(c))
    }
    /** De tempos em tempos confere se ele continua de pé. Não acorda o celular. */
    fun vigiar(c: Context) { if (quer(c)) c.getSystemService(AlarmManager::class.java).set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 15 * 60_000, PendingIntent.getBroadcast(c, 77_002, Intent(c, Despertar::class.java).setAction("voltar"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)) }
}
