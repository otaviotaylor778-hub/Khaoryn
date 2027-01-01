package ai.kouran.pessoal.acao

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.R
import ai.kouran.pessoal.TelaPrincipal
import ai.kouran.pessoal.conversa.Banco
import ai.kouran.pessoal.conversa.Falha
import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.PersistableBundle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId

/** Um lembrete avisa com o texto. Uma rotina faz o pedido ao Khaoryn na hora marcada e avisa com a resposta. */
data class Marcado(val id: Long, val rotina: Boolean, val texto: String, val quando: Quando, val ligado: Boolean = true)

/** Guarda e dispara lembretes e rotinas, mesmo com o app fechado e depois de reiniciar o celular. */
class Agenda(private val contexto: Context, private val banco: Banco) {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lista = MutableStateFlow<List<Marcado>>(emptyList())
    val marcados: StateFlow<List<Marcado>> = lista.asStateFlow()
    private val relogio = contexto.getSystemService(AlarmManager::class.java)

    init { linha.launch { atualizar() } }

    private suspend fun atualizar() { lista.value = withContext(Dispatchers.IO) { banco.marcados() } }
    private fun disparo(id: Long, vez: String = "") = PendingIntent.getBroadcast(contexto, id.toInt(), Intent(contexto, Despertar::class.java).setAction("marcado$vez-$id").putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    suspend fun guardar(m: Marcado): Marcado { val novo = withContext(Dispatchers.IO) { banco.marcar(m) }; agendar(novo); atualizar(); return novo }
    suspend fun apagar(id: Long) { relogio.cancel(disparo(id)); withContext(Dispatchers.IO) { banco.desmarcar(id) }; atualizar() }

    private fun agendar(m: Marcado) {
        val hora = if (m.ligado) m.quando.proxima(LocalDateTime.now()) else null
        if (hora == null) { relogio.cancel(disparo(m.id)); return }
        val ms = hora.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val abre = PendingIntent.getActivity(contexto, 0, Intent(contexto, TelaPrincipal::class.java), PendingIntent.FLAG_IMMUTABLE)
        // O jeito que o Android respeita mesmo com o celular parado e a economia de bateria ligada.
        if (relogio.canScheduleExactAlarms()) relogio.setAlarmClock(AlarmManager.AlarmClockInfo(ms, abre), disparo(m.id)) else relogio.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, disparo(m.id))
    }

    /** Depois de reiniciar, atualizar o app ou mudar a hora, o Android esquece os horários. */
    suspend fun reagendar() = withContext(Dispatchers.IO) { banco.marcados().forEach(::agendar) }

    suspend fun chegou(id: Long) {
        val m = withContext(Dispatchers.IO) { banco.marcados().firstOrNull { it.id == id } } ?: return
        if (!m.ligado) return
        if (m.quando.dias.isEmpty()) withContext(Dispatchers.IO) { banco.marcar(m.copy(ligado = false)) } else agendar(m)
        atualizar()
        if (!m.rotina) Avisos.lembrete(contexto, m)
        else fazer(m.id, m.texto)
    }

    /** Uma tarefa que começa agora e continua mesmo com o app fechado. */
    fun jaFazer(texto: String) { val id = 500_000L + System.currentTimeMillis() / 1_000 % 90_000; fazer(id, texto) }
    private fun fazer(id: Long, texto: String) { contexto.getSystemService(JobScheduler::class.java).schedule(JobInfo.Builder(20_000 + id.toInt(), ComponentName(contexto, FazerRotina::class.java)).setExpedited(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        .setExtras(PersistableBundle().apply { putString("texto", texto); putLong("id", id) }).build()) }

    fun adiar(id: Long, minutos: Int) { relogio.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + minutos * 60_000L, disparo(id, "-adiado").also { }) }
    suspend fun adiado(id: Long) { withContext(Dispatchers.IO) { banco.marcados().firstOrNull { it.id == id } }?.let { Avisos.lembrete(contexto, it) } }
}

class Despertar : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intencao: Intent) {
        val app = contexto.applicationContext as Kouran
        val id = intencao.getLongExtra("id", -1)
        val acao = intencao.action.orEmpty()
        val espera = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when {
                    acao.startsWith("adiar") -> { Avisos.tirar(contexto, id); app.agenda.adiar(id, 10) }
                    acao.startsWith("feito") -> Avisos.tirar(contexto, id)
                    acao.startsWith("marcado-adiado") -> app.agenda.adiado(id)
                    acao.startsWith("marcado") -> app.agenda.chegou(id)
                    else -> app.agenda.reagendar()
                }
            } finally { espera.finish() }
        }
    }
}

/** Faz a pergunta da rotina com o app fechado. */
class FazerRotina : JobService() {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var trabalho: Job? = null

    override fun onStartJob(dados: JobParameters): Boolean {
        val texto = dados.extras.getString("texto").orEmpty(); val id = dados.extras.getLong("id")
        trabalho = linha.launch {
            try {
                val app = application as Kouran; app.modelos.abrir()
                // Vigia sem novidade não incomoda.
                app.cerebro.rotina(texto)?.let { (conversa, resposta) -> Avisos.rotina(this@FazerRotina, id, texto, resposta, conversa) }
            } catch (parou: CancellationException) { throw parou
            } catch (falha: Falha) { Avisos.rotina(this@FazerRotina, id, texto, "Não consegui fazer agora. ${falha.motivo.explicacao}", 0) }
            jobFinished(dados, false)
        }
        return true
    }
    override fun onStopJob(dados: JobParameters): Boolean { trabalho?.cancel(); return true }
}

object Avisos {
    fun pode(contexto: Context) = contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun gerente(contexto: Context) = contexto.getSystemService(NotificationManager::class.java).also {
        it.createNotificationChannel(NotificationChannel("lembretes", "Lembretes", NotificationManager.IMPORTANCE_HIGH)); it.createNotificationChannel(NotificationChannel("rotinas", "Rotinas", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun base(contexto: Context, canal: String, id: Long, titulo: String, texto: String, conversa: Long) = Notification.Builder(contexto, canal).setSmallIcon(R.drawable.ic_aviso).setColor(0xFF7C3AFF.toInt()).setContentTitle(titulo).setContentText(texto).setAutoCancel(true)
        .setStyle(Notification.BigTextStyle().bigText(texto.take(4_000)))
        .setContentIntent(PendingIntent.getActivity(contexto, id.toInt(), Intent(contexto, TelaPrincipal::class.java).setAction("abrir-$id").putExtra("conversa", conversa).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

    fun lembrete(contexto: Context, m: Marcado) {
        fun botao(nome: String, acao: String) = Notification.Action.Builder(null as Icon?, nome, PendingIntent.getBroadcast(contexto, m.id.toInt(), Intent(contexto, Despertar::class.java).setAction("$acao-${m.id}").putExtra("id", m.id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)).build()
        if (pode(contexto)) gerente(contexto).notify(m.id.toInt(), base(contexto, "lembretes", m.id, "Lembrete", m.texto, 0).setCategory(Notification.CATEGORY_REMINDER).addAction(botao("Feito", "feito")).addAction(botao("Daqui a 10 min", "adiar")).build())
    }
    fun rotina(contexto: Context, id: Long, titulo: String, resposta: String, conversa: Long) { if (pode(contexto)) gerente(contexto).notify(id.toInt(), base(contexto, "rotinas", id, titulo, resposta, conversa).build()) }
    /** Sem a permissão de aparecer por cima, o sinal de que ele ouviu é um aviso. */
    fun ouvi(contexto: Context) { if (pode(contexto)) gerente(contexto).notify(900_001, base(contexto, "lembretes", 900_001, "Ouvi você, pode falar", "Para eu aparecer na tela, permita “Aparecer sobre outros apps” em Fora do app.", 0).setTimeoutAfter(8_000).build()) }
    fun tirar(contexto: Context, id: Long) = contexto.getSystemService(NotificationManager::class.java).cancel(id.toInt())
}
