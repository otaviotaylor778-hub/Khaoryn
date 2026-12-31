package ai.kouran.pessoal.local

import ai.kouran.pessoal.conversa.Fala
import ai.kouran.pessoal.conversa.Local
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.StatFs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest

/** Um modelo que roda dentro do celular. O tamanho e a impressão digital vêm da página oficial e são conferidos. */
data class Pacote(val id: String, val nome: String, val detalhe: String, val url: String, val tamanho: Long, val sha256: String)

data class Baixando(val parte: Float? = null, val texto: String = "", val pronto: Boolean = false)

/** Baixa, confere, guarda e apaga os modelos do celular. O download é do próprio Android: continua com a tela apagada. */
class ModelosDoCelular(private val contexto: Context, private val motor: MotorLocal = MotorLocal(contexto)) : Local {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pasta get() = File(contexto.getExternalFilesDir(null), "modelos").apply { mkdirs() }
    private val anotado = contexto.getSharedPreferences("modelos-do-celular", Context.MODE_PRIVATE)
    private val gerente = contexto.getSystemService(DownloadManager::class.java)
    private val estados = MutableStateFlow<Map<String, Baixando>>(emptyMap())
    val andamento: StateFlow<Map<String, Baixando>> = estados.asStateFlow()
    private val vigias = HashMap<String, Job>()

    init { CATALOGO.forEach { p -> if (arquivo(p).exists()) dizer(p, Baixando(pronto = true)) else if (anotado.contains(p.id)) vigiar(p) } }

    private fun arquivo(p: Pacote) = File(pasta, p.id + ".litertlm")
    private fun chegando(p: Pacote) = File(pasta, p.id + ".baixando")
    private fun dizer(p: Pacote, e: Baixando?) { synchronized(estados) { estados.value = if (e == null) estados.value - p.id else estados.value + (p.id to e) } }

    override fun prontos() = CATALOGO.filter { estados.value[it.id]?.pronto == true }.map { it.id }
    override fun nome(id: String) = CATALOGO.firstOrNull { it.id == id }?.nome ?: id

    fun baixar(p: Pacote, soWifi: Boolean) {
        if (estados.value[p.id]?.let { it.pronto || it.parte != null } == true) return
        val livre = StatFs(pasta.path).availableBytes
        if (livre < p.tamanho + 1_500_000_000) { dizer(p, Baixando(texto = "Falta espaço: libere ${"%.1f".format((p.tamanho + 1_500_000_000 - livre) / 1e9)} GB.")); return }
        chegando(p).delete()
        val numero = gerente.enqueue(DownloadManager.Request(Uri.parse(p.url)).setTitle(p.nome).setDescription("Modelo do KouranAI").setAllowedOverMetered(!soWifi).setAllowedOverRoaming(false)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE).setDestinationInExternalFilesDir(contexto, null, "modelos/${p.id}.baixando"))
        anotado.edit().putLong(p.id, numero).apply()
        vigiar(p)
    }

    private fun vigiar(p: Pacote) {
        synchronized(vigias) { vigias.remove(p.id)?.cancel(); vigias[p.id] = linha.launch {
            dizer(p, Baixando(0f, "Começando…"))
            while (true) {
                val fim = gerente.query(DownloadManager.Query().setFilterById(anotado.getLong(p.id, -1))).use { c ->
                    if (!c.moveToFirst()) "O download foi interrompido." else {
                        fun n(coluna: String) = c.getLong(c.getColumnIndexOrThrow(coluna))
                        val feito = n(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR).coerceAtLeast(0)
                        val parte = (feito.toFloat() / p.tamanho).coerceIn(0f, 1f)
                        when (n(DownloadManager.COLUMN_STATUS).toInt()) {
                            DownloadManager.STATUS_SUCCESSFUL -> ""
                            DownloadManager.STATUS_FAILED -> if (n(DownloadManager.COLUMN_REASON).toInt() == DownloadManager.ERROR_INSUFFICIENT_SPACE) "Acabou o espaço do celular." else "O download falhou (código ${n(DownloadManager.COLUMN_REASON)})."
                            DownloadManager.STATUS_PAUSED -> { dizer(p, Baixando(parte, if (n(DownloadManager.COLUMN_REASON).toInt() == DownloadManager.PAUSED_QUEUED_FOR_WIFI) "Esperando o Wi-Fi" else "Esperando a conexão")); null }
                            else -> { dizer(p, Baixando(parte, "${"%.2f".format(feito / 1e9)} de ${"%.2f".format(p.tamanho / 1e9)} GB")); null }
                        }
                    }
                }
                if (fim == null) { delay(1_000); continue }
                val certo = fim.isEmpty() && run { dizer(p, Baixando(1f, "Conferindo o arquivo…")); confere(chegando(p), p) }
                anotado.edit().remove(p.id).apply()
                if (certo && chegando(p).renameTo(arquivo(p))) dizer(p, Baixando(pronto = true)) else { chegando(p).delete(); dizer(p, Baixando(texto = fim.ifEmpty { "O arquivo chegou diferente do original e foi apagado. Tente de novo." })) }
                break
            }
        } }
    }

    fun cancelar(p: Pacote) {
        synchronized(vigias) { vigias.remove(p.id)?.cancel() }
        gerente.remove(anotado.getLong(p.id, -1)); anotado.edit().remove(p.id).apply(); chegando(p).delete(); dizer(p, null)
    }

    fun apagar(p: Pacote) { linha.launch { motor.fechar(); arquivo(p).delete(); dizer(p, null) } }

    override suspend fun conversar(id: String, falas: List<Fala>, aoReceber: suspend (String) -> Unit): String = motor.conversar(arquivo(CATALOGO.first { it.id == id }), falas, aoReceber)
    fun soltarMemoria() { linha.launch { motor.fecharSeParado() } }
    /** Vai para o diagnóstico. */
    fun resumo() = prontos().joinToString().ifEmpty { "nenhum" } + motor.medicao.let { if (it.isEmpty()) "" else ". $it" }

    companion object {
        private const val CASA = "https://huggingface.co/litert-community/"
        val CATALOGO = listOf(
            Pacote("gemma-4-e2b", "Gemma 4 E2B", "O melhor para este celular. Ocupa 2,6 GB.", CASA + "gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm", 2_588_147_712, "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c"),
            Pacote("qwen3-0.6b", "Qwen3 0.6B", "Leve e rápido, com respostas simples. Ocupa 0,6 GB.", CASA + "Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm", 613_722_264, "c5f39b4191926786c3e6668b62af4d6eb15248dfc7a5348252a9b406f33f2108"),
        )

        fun confere(a: File, p: Pacote): Boolean {
            if (a.length() != p.tamanho) return false
            val conta = MessageDigest.getInstance("SHA-256")
            a.inputStream().use { e -> val b = ByteArray(1 shl 20); while (true) { val n = e.read(b); if (n < 0) break; conta.update(b, 0, n) } }
            return conta.digest().joinToString("") { "%02x".format(it) } == p.sha256
        }
    }
}
