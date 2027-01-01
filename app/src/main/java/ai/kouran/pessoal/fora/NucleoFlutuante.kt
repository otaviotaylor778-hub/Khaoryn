package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.Painel
import ai.kouran.pessoal.R
import ai.kouran.pessoal.nucleo.NucleoView
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/** O núcleo vivo por cima dos outros apps. Só existe depois que o dono liga e o Android autoriza. */
class NucleoFlutuante : Service() {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var vista: NucleoView? = null
    private val janelas by lazy { getSystemService(WindowManager::class.java) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as Kouran
        if (intent?.action == "desligar") app.guardado.flutuante = false
        avisar()
        if (!app.guardado.flutuante || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        if (vista == null) mostrar(app)
        return START_STICKY
    }

    private fun avisar() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("flutuante", "Núcleo flutuante", NotificationManager.IMPORTANCE_MIN))
        val desligar = PendingIntent.getService(this, 1, Intent(this, NucleoFlutuante::class.java).setAction("desligar"), PendingIntent.FLAG_IMMUTABLE)
        val aviso = Notification.Builder(this, "flutuante").setSmallIcon(R.drawable.ic_aviso).setContentTitle("Núcleo flutuante ligado").setContentIntent(PendingIntent.getActivity(this, 2, Intent(this, Painel::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(Notification.Action.Builder(null as Icon?, "Desligar", desligar).build()).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(7, aviso)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun mostrar(app: Kouran) {
        val lado = (76 * resources.displayMetrics.density).toInt()
        val onde = WindowManager.LayoutParams(lado, lado, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
            .apply { gravity = Gravity.TOP or Gravity.START; x = app.guardado.flutuanteX; y = app.guardado.flutuanteY }
        val nova = NucleoView(this, true)
        nova.contentDescription = "Núcleo do KouranAI. Toque para conversar."
        val folga = ViewConfiguration.get(this).scaledTouchSlop
        var dx = 0f; var dy = 0f; var x0 = 0; var y0 = 0; var arrastou = false
        nova.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; x0 = onde.x; y0 = onde.y; arrastou = false }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - dx) > folga || abs(e.rawY - dy) > folga) arrastou = true
                    if (arrastou) { onde.x = x0 + (e.rawX - dx).toInt(); onde.y = (y0 + (e.rawY - dy).toInt()).coerceAtLeast(0); janelas.updateViewLayout(nova, onde) }
                }
                MotionEvent.ACTION_UP -> if (!arrastou) nova.performClick() else {
                    // Encosta na borda mais perto, para não cobrir o que a pessoa lê.
                    val tela = janelas.currentWindowMetrics.bounds
                    onde.x = if (onde.x + lado / 2 < tela.width() / 2) -lado / 8 else tela.width() - lado * 7 / 8
                    onde.y = onde.y.coerceIn(0, tela.height() - lado * 2)
                    janelas.updateViewLayout(nova, onde); app.guardado.flutuanteX = onde.x; app.guardado.flutuanteY = onde.y
                }
            }
            true
        }
        nova.setOnClickListener { Olho.guardarTela(); startActivity(Intent(this, Painel::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        try { janelas.addView(nova, onde) } catch (_: WindowManager.BadTokenException) { stopSelf(); return }
        vista = nova; nova.visibility = if (appAberto) View.GONE else View.VISIBLE
        aoMudar = { nova.visibility = if (it) View.GONE else View.VISIBLE }
        linha.launch { app.cerebro.tela.collect { nova.mudar(it.estado) } }
    }

    override fun onDestroy() { aoMudar = {}; linha.cancel(); vista?.let { runCatching { janelas.removeView(it) } }; vista = null; super.onDestroy() }

    companion object {
        private var aoMudar: (Boolean) -> Unit = {}
        /** Com o KouranAI na tela, o núcleo flutuante sai da frente. */
        var appAberto = false
            set(sim) { field = sim; aoMudar(sim) }
        fun ligar(contexto: Context) { if ((contexto.applicationContext as Kouran).guardado.flutuante && Settings.canDrawOverlays(contexto)) contexto.startForegroundService(Intent(contexto, NucleoFlutuante::class.java)) }
        fun desligar(contexto: Context) { contexto.stopService(Intent(contexto, NucleoFlutuante::class.java)) }
    }
}
