package ai.kouran.pessoal.local

import ai.kouran.pessoal.conversa.Fala
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Motivo
import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** Conversa com um modelo dentro do celular (LiteRT-LM, do Google). Usa a placa gráfica e, se ela não aguentar, o processador. */
class MotorLocal(private val contexto: Context) {
    private val trava = Mutex()
    private var aberto: Engine? = null
    private var qual = ""
    private val anotado = contexto.getSharedPreferences("motor-local", Context.MODE_PRIVATE)
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var descanso: Job? = null
    @Volatile var medicao = ""
        private set

    suspend fun conversar(arquivo: File, falas: List<Fala>, aoReceber: suspend (String) -> Unit): String = trava.withLock {
        descanso?.cancel()
        try { withContext(Dispatchers.IO) { responder(abrir(arquivo), arquivo.name.startsWith("qwen"), enxugar(falas, arquivo.name.startsWith("qwen")), aoReceber) }
        } catch (parou: CancellationException) { throw parou
        } catch (falha: Falha) { throw falha
        } catch (erro: Exception) { soltar(); throw Falha(Motivo.LOCAL, erro.javaClass.simpleName + " " + erro.message.orEmpty().take(200))
        } finally { descanso = linha.launch { delay(3 * 60_000); fecharSeParado() } }
    }

    private fun abrir(arquivo: File): Engine {
        aberto?.let { if (qual == arquivo.path) return it }
        soltar()
        // Uma placa gráfica incompatível pode derrubar o app inteiro. A anotação feita antes conta isso na próxima vez.
        val chave = "placa-" + arquivo.name
        val placa = anotado.getString(chave, "")
        if (placa == "abrindo") anotado.edit().putString(chave, "nao").commit()
        var erro: Exception? = null
        for (tipo in if (placa == "abrindo" || placa == "nao") listOf("processador") else listOf("placa", "processador")) {
            if (tipo == "placa") anotado.edit().putString(chave, "abrindo").commit()
            try {
                val inicio = System.nanoTime()
                val novo = Engine(EngineConfig(modelPath = arquivo.path, backend = if (tipo == "placa") Backend.GPU() else Backend.CPU(), maxNumTokens = 4_096, cacheDir = File(contexto.cacheDir, "motor").apply { mkdirs() }.path))
                novo.initialize()
                medicao = "abriu em ${(System.nanoTime() - inicio) / 1_000_000} ms, na ${if (tipo == "placa") "placa gráfica" else "CPU"}"
                if (tipo == "placa") anotado.edit().putString(chave, "sim").commit()
                aberto = novo; qual = arquivo.path
                return novo
            } catch (falhou: Exception) { erro = falhou; if (tipo == "placa") anotado.edit().putString(chave, "nao").commit() }
        }
        throw Falha(Motivo.LOCAL, erro?.message.orEmpty().take(200))
    }

    private suspend fun responder(motor: Engine, pensa: Boolean, todas: List<Fala>, aoReceber: suspend (String) -> Unit): String = withContext(Dispatchers.IO) {
        val falas = encurtar(todas)
        val sistema = falas.first().texto + if (pensa) " /no_think" else ""
        // Sem limite, um modelo pequeno às vezes se repete até acabar a memória dele.
        val antes = falas.drop(1).dropLast(1).map { if (it.papel == "user") Message.user(it.texto) else Message.model(it.texto) }
        motor.createConversation(ConversationConfig(systemInstruction = Contents.of(sistema), initialMessages = antes, maxOutputToken = 1_200)).use { conversa ->
            val vigia = launch(start = CoroutineStart.UNDISPATCHED) { try { awaitCancellation() } finally { runCatching { conversa.cancelProcess() } } }
            val tudo = StringBuilder()
            val inicio = System.nanoTime(); var primeira = 0L; var pedacos = 0
            try {
                conversa.sendMessageStream(falas.last().texto + if (pensa) " /no_think" else "").collect { m ->
                    if (primeira == 0L) primeira = System.nanoTime()
                    pedacos++
                    tudo.append(m.toString())
                    val limpo = semPensamento(tudo.toString())
                    if (limpo.isNotBlank()) aoReceber(limpo)
                }
            } finally { vigia.cancel() }
            if (pedacos > 3) medicao = medicao.substringBefore("; ") + "; primeira palavra em ${(primeira - inicio) / 1_000_000} ms, ${"%.1f".format(Locale.US, (pedacos - 1) * 1e9 / (System.nanoTime() - primeira))} pedaços por segundo"
            semPensamento(tudo.toString()).trim().ifEmpty { throw Falha(Motivo.VAZIO) }
        }
    }

    private fun soltar() { aberto?.let { runCatching { it.close() } }; aberto = null; qual = "" }
    suspend fun fechar() = trava.withLock { soltar() }
    /** Devolve a memória ao celular, a menos que uma resposta esteja sendo escrita. */
    fun fecharSeParado() { if (trava.tryLock()) try { soltar() } finally { trava.unlock() } }

    companion object {
        /** Modelos do celular não sugerem lembranças. O menor também não usa ferramentas: só se confundiria com as instruções. */
        fun enxugar(falas: List<Fala>, pequeno: Boolean): List<Fala> = listOf(falas.first().let { f -> f.copy(texto = f.texto.split("\n\n").filterNot { it.startsWith("Se nesta mensagem o dono contar") || pequeno && it.startsWith("Ferramentas do app.") }.joinToString("\n\n")) }) + falas.drop(1)

        /** O modelo do celular lê pouco de cada vez: ficam as instruções e o fim da conversa. */
        fun encurtar(falas: List<Fala>, letras: Int = 7_500): List<Fala> {
            var sobra = letras
            val ultima = falas.last().let { it.copy(texto = it.texto.take(letras)) }
            sobra -= ultima.texto.length
            val antes = falas.drop(1).dropLast(1).takeLastWhile { sobra -= it.texto.length; sobra >= 0 }.dropWhile { it.papel != "user" }
            return listOf(falas.first().let { it.copy(texto = it.texto.take(3_500)) }) + antes + ultima
        }

        fun semPensamento(texto: String): String {
            val t = texto.replace(Regex("<think>.*?</think>\\s*", RegexOption.DOT_MATCHES_ALL), "")
            return if (t.trimStart().startsWith("<think>") || t.isNotEmpty() && "<think>".startsWith(t.trimStart())) "" else t
        }
    }
}
