package ai.kouran.pessoal.acao

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.voz.Etapa
import ai.kouran.pessoal.voz.Fase
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AndamentoDaVarredura(val rodando: Boolean = false, val feitos: Int = 0, val total: Int = 0, val modelo: String = "", val aviso: String = "")

/** Examina os modelos por conta própria: ao entrar uma chave, ao abrir o app e uma vez por dia com ele fechado. Nunca na frente do dono. */
class Varredura(private val app: Kouran) {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val agora = MutableStateFlow(AndamentoDaVarredura())
    val estado: StateFlow<AndamentoDaVarredura> = agora.asStateFlow()
    private var trabalho: Job? = null

    private fun ocupado() = app.cerebro.tela.value.ocupado || app.voz.estado.value.etapa != Etapa.PARADA || app.chamada.estado.value.fase != Fase.FIM

    /** Fora da tomada, ao abrir o app, só os mais promissores são examinados. O resto fica para quando o celular estiver carregando. */
    private fun naTomada() = app.getSystemService(android.os.BatteryManager::class.java).isCharging

    /** {@code tudo} refaz até as provas em dia. Uma varredura já em andamento continua, a menos que o dono peça tudo de novo. */
    @Synchronized fun comecar(tudo: Boolean = false, espera: Long = 0): Job {
        trabalho?.takeIf { it.isActive }?.let { if (!tudo) return it; it.cancel() }
        val anterior = trabalho
        return linha.launch {
            anterior?.join(); delay(espera)
            app.modelos.abrir()
            if (app.modelos.contas.value.isEmpty()) return@launch
            agora.value = AndamentoDaVarredura(rodando = true)
            val aviso = try { app.modelos.varrer(tudo, ::ocupado, maximo = if (tudo || espera == 0L || naTomada()) Int.MAX_VALUE else 6) { f, t, m -> agora.value = AndamentoDaVarredura(true, f, t, m) }; "" }
                catch (parou: CancellationException) { throw parou }
                catch (falha: Falha) { falha.motivo.explicacao }
                finally { agora.value = agora.value.copy(rodando = false) }
            agora.value = agora.value.copy(aviso = aviso)
        }.also { trabalho = it }
    }

    companion object {
        private const val NUMERO = 30_002
        /** Uma vez por dia, com internet. O Android escolhe a hora, e a economia de bateria pode atrasar: abrir o app também varre. */
        fun agendar(c: Context) {
            val j = c.getSystemService(JobScheduler::class.java)
            j.cancel(30_001) // o de antes rodava fora da tomada
            if (j.getPendingJob(NUMERO) == null) j.schedule(JobInfo.Builder(NUMERO, ComponentName(c, VarrerSozinho::class.java)).setPeriodic(24 * 3_600_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setRequiresCharging(true).build())
        }
    }
}

class VarrerSozinho : JobService() {
    private var trabalho: Job? = null
    override fun onStartJob(dados: JobParameters): Boolean { trabalho = (application as Kouran).varredura.comecar().also { it.invokeOnCompletion { jobFinished(dados, false) } }; return true }
    /** O Android pediu para parar. O que já foi medido está guardado, e a próxima continua daí. */
    override fun onStopJob(dados: JobParameters): Boolean { trabalho?.cancel(); return true }
}
