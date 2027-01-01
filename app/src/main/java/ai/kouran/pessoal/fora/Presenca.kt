package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.R
import ai.kouran.pessoal.TelaPrincipal
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * O Android exige um aviso enquanto o núcleo flutua ou a escuta espera o nome, e não deixa o app escondê-lo sozinho. Por isso é um só para
 * os dois, sem som, sem ícone no alto e fora da tela bloqueada. Quem pode sumir com ele de vez é o dono, nos ajustes do Android: tudo segue funcionando.
 */
object Presenca {
    const val NUMERO = 7
    private const val CANAL = "presenca"

    fun aviso(c: Context): Notification {
        val g = c.getSystemService(NotificationManager::class.java)
        g.createNotificationChannel(NotificationChannel(CANAL, "Khaoryn por perto", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false); lockscreenVisibility = Notification.VISIBILITY_SECRET; description = "Pode desligar: o núcleo e a voz continuam funcionando." })
        // Os dois avisos das versões antigas. Um canal ainda em uso não pode ser apagado: fica para a próxima.
        for (velho in listOf("escuta", "flutuante")) try { g.deleteNotificationChannel(velho) } catch (_: SecurityException) { }
        val abrir = PendingIntent.getActivity(c, 4, Intent(c, TelaPrincipal::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(c, CANAL).setSmallIcon(R.drawable.ic_aviso).setContentTitle("Khaoryn por perto").setContentIntent(abrir).setVisibility(Notification.VISIBILITY_SECRET).setShowWhen(false).build()
    }

    fun escondida(c: Context) = c.getSystemService(NotificationManager::class.java).getNotificationChannel(CANAL)?.importance == NotificationManager.IMPORTANCE_NONE
    fun existe(c: Context) = (c.applicationContext as Kouran).guardado.run { flutuante || escuta } && c.getSystemService(NotificationManager::class.java).getNotificationChannel(CANAL) != null
    fun ajustar(c: Context) = c.startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, CANAL))
}
