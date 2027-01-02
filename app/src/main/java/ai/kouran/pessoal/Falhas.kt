package ai.kouran.pessoal

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import ai.kouran.pessoal.fora.Volta
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Guarda o motivo da última falha, para o diagnóstico contar o que houve mesmo depois de o app fechar. */
object Falhas {
    private const val LIMITE = 6_000
    private var lugar: File? = null

    /** Anota um erro que foi contido: o serviço continua de pé e o diagnóstico mostra o que houve. */
    fun anotar(erro: Throwable) { lugar?.let { l -> runCatching { l.writeText(momento(System.currentTimeMillis()) + " versão " + BuildConfig.VERSION_NAME + " (contido, o app não fechou)\n" + resumo(erro)) } } }
    private val amparo = CoroutineExceptionHandler { _, e -> anotar(e) }
    /** Toda linha de trabalho do app nasce aqui: um erro em uma tarefa não derruba o Khaoryn inteiro. */
    fun linha(onde: CoroutineDispatcher, extra: CoroutineContext = EmptyCoroutineContext) = CoroutineScope(SupervisorJob() + onde + amparo + extra)

    fun vigiar(contexto: Context) {
        val arquivo = arquivo(contexto); lugar = arquivo
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { linha, erro ->
            runCatching { arquivo.writeText(momento(System.currentTimeMillis()) + " versão " + BuildConfig.VERSION_NAME + "\n" + resumo(erro)) }
            // Cair não é sumir: poucos segundos depois ele volta para onde estava.
            runCatching { Volta.marcar(contexto, 4_000) }
            anterior?.uncaughtException(linha, erro)
        }
    }

    fun ultima(contexto: Context): String? = runCatching { arquivo(contexto).takeIf { it.exists() }?.readText() }.getOrNull()

    /** Inclui o que o próprio app não consegue ver: falta de memória, travamento e queda de código nativo. */
    fun encerramentos(contexto: Context): List<String> {
        val servico = contexto.getSystemService(ActivityManager::class.java) ?: return emptyList()
        return servico.getHistoricalProcessExitReasons(null, 0, 10).mapNotNull { saida ->
            motivo(saida.reason)?.let { "${momento(saida.timestamp)}: $it" + (saida.description?.let { d -> " (${d.take(120)})" } ?: "") }
        }.take(5)
    }

    fun resumo(erro: Throwable): String = erro.stackTraceToString().take(LIMITE)

    /** null para encerramentos normais, que não interessam. */
    fun motivo(codigo: Int): String? = when (codigo) {
        ApplicationExitInfo.REASON_CRASH -> "falha no app"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "falha em código nativo"
        ApplicationExitInfo.REASON_ANR -> "travou sem responder"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "faltou memória no celular"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "gastou recursos demais"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "não conseguiu abrir"
        else -> null
    }

    private fun arquivo(contexto: Context) = File(contexto.filesDir, "ultima-falha.txt")
    private fun momento(quando: Long) = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR")).format(Date(quando))
}
