package ai.kouran.pessoal.local

import ai.kouran.pessoal.Som
import ai.kouran.pessoal.conversa.Cliente
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Motivo
import ai.kouran.pessoal.conversa.OuvidoLocal
import ai.kouran.pessoal.voz.Onda
import ai.kouran.pessoal.voz.SemSom
import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class Peca(val nome: String, val tamanho: Long, val sha256: String)
data class Conjunto(val id: String, val repositorio: String, val versao: String, val pecas: List<Peca>) { val tamanho get() = pecas.sumOf { it.tamanho } }
data class VozNeural(val id: String, val nome: String, val detalhe: String, val conjunto: String, val quem: Int = 0)
data class Ouvido(val conjunto: String, val nome: String, val detalhe: String)

/** Vozes naturais e reconhecimento de fala que rodam dentro do celular (sherpa-onnx). Nada disso precisa de internet depois de baixado. */
class VozesDoCelular(private val contexto: Context, private val ligado: () -> Boolean) : OuvidoLocal {
    private val pasta = File(contexto.noBackupFilesDir, "voz")
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rede = Cliente.padrao.newBuilder().callTimeout(0, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val estados = MutableStateFlow(CONJUNTOS.filter(::completo).associate { it.id to Baixando(pronto = true) })
    val andamento: StateFlow<Map<String, Baixando>> = estados.asStateFlow()
    private val downloads = HashMap<String, Job>()

    private fun lugar(c: Conjunto) = File(pasta, c.id)
    private fun completo(c: Conjunto) = c.pecas.all { File(lugar(c), it.nome).length() == it.tamanho }
    private fun dizer(c: Conjunto, e: Baixando?) = synchronized(estados) { estados.value = if (e == null) estados.value - c.id else estados.value + (c.id to e) }
    private fun conjunto(id: String) = CONJUNTOS.first { it.id == id }

    fun baixar(id: String) {
        val c = conjunto(id)
        if (estados.value[id]?.let { it.pronto || it.parte != null } == true) return
        if (pasta.apply { mkdirs() }.usableSpace < c.tamanho + 500_000_000) { dizer(c, Baixando(texto = "Falta espaço no celular.")); return }
        dizer(c, Baixando(0f, "Começando…"))
        downloads[id] = linha.launch {
            try { pecas(rede, c, lugar(c)) { feito -> dizer(c, Baixando(feito.toFloat() / c.tamanho, "${feito / 1_000_000} de ${c.tamanho / 1_000_000} MB")) }; dizer(c, Baixando(pronto = true))
            } catch (parou: CancellationException) { dizer(c, null); throw parou
            } catch (falha: IOException) { dizer(c, Baixando(texto = (falha as? ArquivoTrocado)?.message ?: "O download parou. Toque em Baixar para continuar de onde estava.")) }
        }
    }
    fun cancelar(id: String) { downloads.remove(id)?.cancel() }
    fun apagar(id: String) { linha.launch { trava.withLock { fecharVoz() }; travaDoOuvido.withLock { fecharOuvido() }; lugar(conjunto(id)).deleteRecursively(); dizer(conjunto(id), null) } }

    // Falar

    private val trava = Mutex()
    private var motor: OfflineTts? = null
    private var qual = ""
    private fun fecharVoz() { motor?.release(); motor = null; qual = "" }

    fun temVoz(id: String) = VOZES.firstOrNull { it.id == id }?.let { estados.value[it.conjunto]?.pronto } == true

    /** Vai para o diagnóstico: quanto a última frase demorou para ficar pronta. */
    @Volatile var medicao = ""
        private set
    @Volatile var medicaoDoOuvido = ""
        private set

    /** {@code velocidade} 1 é a normal. */
    suspend fun falar(id: String, texto: String, velocidade: Float): Onda.Som = trava.withLock { withContext(Dispatchers.Default) {
        val v = VOZES.first { it.id == id }
        try {
            if (qual != v.conjunto) { fecharVoz(); motor = abrirVoz(v); qual = v.conjunto }
            val antes = System.nanoTime()
            val audio = motor!!.generate(texto, v.quem, velocidade)
            val amostras = audio?.samples ?: throw SemSom("A voz ${v.nome} não gerou som.")
            medicao = "${v.nome}: ${amostras.size * 1_000L / audio.sampleRate} ms de som em ${(System.nanoTime() - antes) / 1_000_000} ms"
            Onda.Som(ShortArray(amostras.size) { (amostras[it] * 32_767).toInt().coerceIn(-32_767, 32_767).toShort() }, audio.sampleRate)
        } catch (erro: IllegalArgumentException) { fecharVoz(); throw SemSom("A voz ${v.nome} não abriu neste celular.") } catch (erro: LinkageError) { fecharVoz(); throw SemSom("A voz ${v.nome} não abriu neste celular.") }
    } }

    private fun abrirVoz(v: VozNeural): OfflineTts {
        val casa = lugar(conjunto(v.conjunto)); val fala = File(pasta, "espeak-ng-data")
        for (n in PRONUNCIA) File(fala, n).let { a -> if (!a.exists()) { a.parentFile?.mkdirs(); contexto.assets.open("voz/espeak-ng-data/$n").use { e -> a.outputStream().use(e::copyTo) } } }
        val m = OfflineTtsModelConfig.builder().setNumThreads(if (v.conjunto == "kokoro") 4 else 2).setDebug(false)
        if (v.conjunto == "kokoro") m.setKokoro(OfflineTtsKokoroModelConfig.builder().setModel(File(casa, "model.int8.onnx").path).setVoices(File(casa, "voices.bin").path).setTokens(File(casa, "tokens.txt").path).setDataDir(fala.path).setLang("pt-br").build())
        else m.setVits(OfflineTtsVitsModelConfig.builder().setModel(File(casa, conjunto(v.conjunto).pecas[0].nome).path).setTokens(File(casa, "tokens.txt").path).setDataDir(fala.path).build())
        return OfflineTts(OfflineTtsConfig.builder().setModel(m.build()).build())
    }

    // Ouvir

    private val travaDoOuvido = Mutex()
    private var ouvido: OfflineRecognizer? = null
    private var qualOuvido = ""
    private fun fecharOuvido() { ouvido?.release(); ouvido = null; qualOuvido = "" }

    override fun pronto() = OUVIDOS.any { estados.value[it.conjunto]?.pronto == true }
    override fun preferido() = ligado()

    override suspend fun transcrever(wav: ByteArray): String = travaDoOuvido.withLock { withContext(Dispatchers.Default) {
        val o = OUVIDOS.firstOrNull { estados.value[it.conjunto]?.pronto == true } ?: throw Falha(Motivo.NENHUM)
        try {
            if (qualOuvido != o.conjunto) { fecharOuvido(); ouvido = abrirOuvido(o); qualOuvido = o.conjunto }
            val som = Onda.ler(wav) ?: throw Falha(Motivo.VAZIO)
            val antes = System.nanoTime()
            val fluxo = ouvido!!.createStream()
            try { fluxo.acceptWaveform(FloatArray(som.amostras.size) { som.amostras[it] / 32_768f }, Som.TAXA); ouvido!!.decode(fluxo); ouvido!!.getResult(fluxo).text.trim().also { medicaoDoOuvido = "${o.nome}: ${som.amostras.size / 16} ms de fala em ${(System.nanoTime() - antes) / 1_000_000} ms" } } finally { fluxo.release() }
        } catch (erro: IllegalArgumentException) { fecharOuvido(); throw Falha(Motivo.LOCAL, erro.message.orEmpty()) } catch (erro: LinkageError) { fecharOuvido(); throw Falha(Motivo.LOCAL, erro.message.orEmpty()) }
    } }

    private fun abrirOuvido(o: Ouvido): OfflineRecognizer {
        val casa = lugar(conjunto(o.conjunto)); fun a(n: String) = File(casa, n).path
        val m = OfflineModelConfig.builder().setNumThreads(4).setDebug(false)
        if (o.conjunto == "parakeet") m.setTransducer(OfflineTransducerModelConfig.builder().setEncoder(a("encoder.int8.onnx")).setDecoder(a("decoder.int8.onnx")).setJoiner(a("joiner.int8.onnx")).build()).setTokens(a("tokens.txt")).setModelType("nemo_transducer")
        else m.setWhisper(OfflineWhisperModelConfig.builder().setEncoder(a("small-encoder.int8.onnx")).setDecoder(a("small-decoder.int8.onnx")).setLanguage("pt").setTask("transcribe").build()).setTokens(a("small-tokens.txt")).setModelType("whisper")
        return OfflineRecognizer(OfflineRecognizerConfig.builder().setOfflineModelConfig(m.build()).build())
    }

    fun soltarMemoria() { linha.launch { if (trava.tryLock()) try { fecharVoz() } finally { trava.unlock() }; if (travaDoOuvido.tryLock()) try { fecharOuvido() } finally { travaDoOuvido.unlock() } } }

    class ArquivoTrocado(mensagem: String) : IOException(mensagem)

    companion object {
        private const val CASA = "https://huggingface.co/csukuangfj/"
        private val PRONUNCIA = listOf("phondata", "phonindex", "phontab", "intonations", "pt_dict", "lang/roa/pt", "lang/roa/pt-BR")
        private fun piper(nome: String, versao: String, tamanho: Long, sha: String, letras: Long, shaLetras: String) = Conjunto(nome, "vits-piper-pt_BR-$nome", versao, listOf(Peca("pt_BR-$nome.onnx", tamanho, sha), Peca("tokens.txt", letras, shaLetras)))

        val CONJUNTOS = listOf(
            piper("faber-medium", "4f385076a8f9d5bc7b4cd9fea4dc77e6e8ca8167", 63_201_428, "39fb6b580d6d40a3230b7a9d0851d282074537b9694892b5b3cd90ff87c6cbb3", 907, "2619c1a9de1bcf928162f40c583caf39368cfd6b2340c7bcad51dc634411ec36"),
            piper("cadu-medium", "eb2a3d3b4184b5aa21dd5bfd9216225e6946284f", 62_950_207, "b6318f52e2c7ed8a9ac90caec529180aad581958b31e90f99cf3690a830a8ed7", 968, "e8a50ae0c75612d18cfcf3f90800dca79f961e3ed97f9574f3535194469187fd"),
            piper("jeff-medium", "2c440443ed6fa45432e598f74ff64ea5d61b6e6b", 62_950_207, "e5a8c799ee3782114eb788999a97f58fac5994f5444777d807d8930cb4c1cad7", 968, "e8a50ae0c75612d18cfcf3f90800dca79f961e3ed97f9574f3535194469187fd"),
            piper("dii-high", "cec12143297927fca80fb070c93d84b907bdde5a", 63_511_201, "0238b83d2c6f4a6690a256303cccd34e35aa28f1ee08cb53af6addb70c0401a7", 954, "620e1aecf1a68fea3ba5850d137b0138fa2037c9b372dad13b95a2a215d0849a"),
            Conjunto("kokoro", "kokoro-int8-multi-lang-v1_0", "d384ef19c482b7ada4a247f3441a652c9c3a7c87", listOf(Peca("model.int8.onnx", 114_260_535, "6bd8278f9da7ef00b4efba1478b05a8d284187dc3de441685ffe23e96c13ec61"), Peca("voices.bin", 28_200_960, "1c5a5b983d3d50d8586d437a51f3faa2da7919ce76a013c081e65671a3447c29"), Peca("tokens.txt", 687, "6ebb6bb288f20f3ae8d004d3c2ca27697da27c037d75e81a60e2a6a663f95425"))),
            Conjunto("parakeet", "sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8", "1b9656b62082e659d631466eedad15e7fa75b2e0", listOf(Peca("encoder.int8.onnx", 653_312_901, "75746d7d8c3c386eb12e4a853f97bc821c577f2635aba078777ed3466c5dfd2f"), Peca("decoder.int8.onnx", 11_845_274, "0222a86147299d4dee90edf95b6d13827edb42ad8b7c9cf0b2582f030937c0b5"),
                Peca("joiner.int8.onnx", 6_355_277, "cbd02f3696e9944970111fb439d9c3fd365a80374565f13f2b9c7007d253fc98"), Peca("tokens.txt", 93_939, "d58544679ea4bc6ac563d1f545eb7d474bd6cfa467f0a6e2c1dc1c7d37e3c35d"))),
            Conjunto("whisper", "sherpa-onnx-whisper-small", "8f3c18b358db4d1f2fc1eae49d75cd20989e4309", listOf(Peca("small-encoder.int8.onnx", 112_442_483, "4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9"), Peca("small-decoder.int8.onnx", 262_226_114, "acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee"), Peca("small-tokens.txt", 816_730, "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126"))),
        )
        val VOZES = listOf(
            VozNeural("neural:faber", "Faber", "Masculina, rápida", "faber-medium"), VozNeural("neural:cadu", "Cadu", "Masculina, rápida", "cadu-medium"), VozNeural("neural:jeff", "Jeff", "Masculina, rápida", "jeff-medium"),
            VozNeural("neural:dii", "Dii", "Feminina, rápida. Licença de uso pessoal", "dii-high"), VozNeural("neural:dora", "Dora", "Feminina, a mais natural, pode demorar", "kokoro", 42), VozNeural("neural:alex", "Alex", "Masculina, a mais natural, pode demorar", "kokoro", 43),
        )
        val OUVIDOS = listOf(Ouvido("parakeet", "Parakeet", "O mais preciso"), Ouvido("whisper", "Whisper Small", "Menor, porém mais lento"))

        /** Baixa o que falta, continuando pedaços pela metade, e só dá o nome final ao que bate com a impressão digital. */
        suspend fun pecas(rede: OkHttpClient, c: Conjunto, lugar: File, casa: String = CASA, andou: (Long) -> Unit) = withContext(Dispatchers.IO) {
            lugar.mkdirs()
            var antes = 0L
            for (p in c.pecas) {
                val pronto = File(lugar, p.nome); val parte = File(lugar, p.nome + ".parte")
                if (pronto.length() != p.tamanho) {
                    if (parte.length() > p.tamanho) parte.delete()
                    if (parte.length() < p.tamanho) rede.newCall(Request.Builder().url("$casa${c.repositorio}/resolve/${c.versao}/${p.nome}").apply { if (parte.length() > 0) header("Range", "bytes=${parte.length()}-") }.build()).execute().use { r ->
                        if (r.code != 200 && r.code != 206) throw IOException("HTTP ${r.code}")
                        if (r.code == 200) parte.delete()
                        val entrada = r.body?.byteStream() ?: throw IOException("vazio")
                        FileOutputStream(parte, true).use { s -> val b = ByteArray(1 shl 16); var avisado = 0L; while (true) { ensureActive(); val n = entrada.read(b); if (n < 0) break; s.write(b, 0, n); if (parte.length() - avisado > 500_000) { avisado = parte.length(); andou(antes + avisado) } } }
                    }
                    if (parte.length() < p.tamanho) throw IOException("incompleto")
                    val conta = MessageDigest.getInstance("SHA-256"); parte.inputStream().use { e -> val b = ByteArray(1 shl 20); while (true) { val n = e.read(b); if (n < 0) break; conta.update(b, 0, n) } }
                    if (parte.length() != p.tamanho || conta.digest().joinToString("") { "%02x".format(it) } != p.sha256) { parte.delete(); throw ArquivoTrocado("O arquivo chegou diferente do original e foi apagado. Tente de novo.") }
                    if (!parte.renameTo(pronto)) throw IOException("não gravou")
                }
                antes += p.tamanho; andou(antes)
            }
        }
    }
}
