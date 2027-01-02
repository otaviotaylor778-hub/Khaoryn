package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Painel
import ai.kouran.pessoal.R
import ai.kouran.pessoal.TelaPrincipal
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.RemoteViews

/** O widget da tela inicial: escrever, falar ou ligar com um toque. */
class Widget : AppWidgetProvider() {
    override fun onUpdate(contexto: Context, gerente: AppWidgetManager, ids: IntArray) {
        val v = RemoteViews(contexto.packageName, R.layout.widget)
        v.setOnClickPendingIntent(R.id.widget_nucleo, abrir(contexto, "", TelaPrincipal::class.java)); v.setOnClickPendingIntent(R.id.widget_perguntar, abrir(contexto, "escrever", Painel::class.java))
        v.setOnClickPendingIntent(R.id.widget_falar, abrir(contexto, "falar", Painel::class.java)); v.setOnClickPendingIntent(R.id.widget_ligar, abrir(contexto, "ligar", TelaPrincipal::class.java))
        gerente.updateAppWidget(ids, v)
    }
    private fun abrir(contexto: Context, acao: String, onde: Class<*>) = PendingIntent.getActivity(contexto, acao.hashCode(), Intent(contexto, onde).setAction("widget-$acao").putExtra("acao", acao).putExtra("passe", (contexto.applicationContext as ai.kouran.pessoal.Kouran).guardado.passe).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

/** O botão nas configurações rápidas do Android. */
class BotaoRapido : TileService() {
    override fun onClick() {
        val ir = Intent(this, Painel::class.java).putExtra("acao", "escrever").putExtra("passe", (application as ai.kouran.pessoal.Kouran).guardado.passe).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 5, ir, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)) else @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") startActivityAndCollapse(ir)
    }
}
