package ai.kouran.pessoal.voz

import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.Som
import ai.kouran.pessoal.conversa.Cerebro
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Modelos
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Sinais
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Fase(val nome: String, val nucleo: Estado) {
    LIGANDO("Chamando…", Estado.REPOUSO), OUVINDO("Ouvindo você", Estado.OUVINDO), PENSANDO("Pensando", Estado.PENSANDO), FALANDO("Falando", Estado.CONVERSANDO), PAUSADA("Chamada pausada", Estado.REPOUSO), FIM("Chamada encerrada", Estado.REPOUSO)
}

data class EstadoDaChamada(val fase: Fase = Fase.FIM, val mudo: Boolean = false, val alto: Boolean = true, val inicio: Long = 0, val voce: String = "", val aviso: String = "")

/** Uma ligação com o Khaoryn: ele ouve, responde falando e para quando a pessoa fala por cima. */
class Chamada(private val contexto: Context, private val cerebro: Cerebro, private val modelos: Modelos, private val falante: Falante) {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val agora = MutableStateFlow(EstadoDaChamada())
    val estado: StateFlow<EstadoDaChamada> = agora.asStateFlow()
    private var ouvindo: Job? = null
    private var vez: Job? = null
    private var calados = 0
    private var interromper = false
    private val interrupcao = Interrupcao()

    fun ligar() {
        if (agora.value.fase != Fase.FIM) return
        falante.parar()
        agora.value = EstadoDaChamada(Fase.LIGANDO, inicio = System.currentTimeMillis())
        cerebro.porTelefone = true
        calados = 0
        falante.emLigacao(false)
        ouvindo = linha.launch { delay(900); escutar() }
    }

    fun desligar() {
        if (agora.value.fase == Fase.FIM) return
        ouvindo?.cancel(); vez?.cancel(); falante.parar(); cerebro.parar()
        cerebro.porTelefone = false
        falante.emLigacao(false)
        Sinais.nivel(0f)
        agora.update { it.copy(fase = Fase.FIM) }
    }

    /** O Android fecha o microfone de quem sai da tela. A ligação espera a pessoa voltar. */
    fun pausar() {
        if (agora.value.fase == Fase.FIM || agora.value.fase == Fase.PAUSADA) return
        ouvindo?.cancel(); vez?.cancel(); falante.parar(); cerebro.parar()
        agora.update { it.copy(fase = Fase.PAUSADA) }
    }
    fun voltar() { if (agora.value.fase == Fase.PAUSADA) ouvindo = linha.launch { escutar() } }

    fun mudo() = agora.update { it.copy(mudo = !it.mudo) }
    fun alto() { agora.update { it.copy(alto = !it.alto) }; falante.emLigacao(!agora.value.alto) }
    /** Tocar no núcleo faz ele parar de falar e ouvir. */
    fun interromper() { interromper = true }

    private fun fase(nova: Fase) = agora.update { if (it.fase == Fase.FIM) it else it.copy(fase = nova) }

    private suspend fun escutar() {
        try {
            if (modelos.quemOuve() == null) comOAndroid() else comOMicrofone()
        } catch (parou: CancellationException) { throw parou
        } catch (falha: SemSom) {
            vez?.cancel(); falante.parar(); cerebro.parar(); cerebro.porTelefone = false; falante.emLigacao(false)
            agora.update { it.copy(fase = Fase.FIM, aviso = falha.message.orEmpty()) }
        }
    }

    /** O microfone fica aberto a ligação inteira, para dar para interromper a qualquer momento. */
    private suspend fun comOMicrofone() {
        var detector = Detector(pausa = 900, espera = 60_000)
        val partes = ArrayDeque<ShortArray>()
        fase(Fase.OUVINDO)
        fun escutarDeNovo(guardar: Int) { detector = Detector(pausa = 900, espera = 60_000); while (partes.size > guardar) partes.removeFirst(); fase(Fase.OUVINDO) }
        Microfone.ouvir(chamada = true) { bruto ->
            withContext(Dispatchers.Main.immediate) {
                val mudo = agora.value.mudo
                val p = if (mudo) ShortArray(bruto.size) else bruto
                val db = if (mudo) -70.0 else Sinal.db(Sinal.rms(p))
                partes += p
                when (agora.value.fase) {
                    Fase.OUVINDO -> {
                        Sinais.nivel(((db + 62) / 42).toFloat().coerceIn(0f, 1f))
                        interromper = false
                        val v = detector.ouvir(db, 20)
                        // Enquanto ninguém fala, guarda só o último segundo e meio.
                        if (v == Detector.Vez.ESPERANDO) while (partes.size > 75) partes.removeFirst()
                        if (v == Detector.Vez.NINGUEM) { if (++calados >= 5) throw SemSom("Encerrei a chamada porque não ouvi ninguém por 5 minutos."); escutarDeNovo(25) }
                        if (v == Detector.Vez.ACABOU || v == Detector.Vez.FALANDO && partes.size > 50 * 90) {
                            calados = 0
                            val som = ShortArray(partes.size * Microfone.PEDACO); partes.forEachIndexed { i, x -> x.copyInto(som, i * Microfone.PEDACO) }
                            partes.clear(); Sinais.nivel(0f); interrupcao.proxima()
                            fase(Fase.PENSANDO)
                            vez = linha.launch { responder { modelos.transcrever(Onda.wav(Onda.reforcar(som), Som.TAXA)) {} } }
                        }
                    }
                    Fase.PENSANDO, Fase.FALANDO -> {
                        while (partes.size > 45) partes.removeFirst()
                        val falou = agora.value.fase == Fase.FALANDO && interrupcao.ouvir(db, falante.volume, 20)
                        if (interromper || falou) {
                            interromper = false
                            vez?.cancel(); cerebro.parar(); falante.parar()
                            escutarDeNovo(if (falou) 45 else 0)
                        } else if (vez?.isActive != true) escutarDeNovo(0)
                    }
                    else -> Unit
                }
            }
            true
        }
    }

    /** Sem chave que transcreva, usa o reconhecimento do celular, uma fala por vez e sem interrupção por voz. */
    private suspend fun comOAndroid() {
        if (!OuvidoDoAndroid.existe(contexto)) throw SemSom("Este celular não tem reconhecimento de fala. Adicione uma chave do Groq ou do Gemini em Modelos de IA.")
        while (true) {
            fase(Fase.OUVINDO)
            val texto = try { OuvidoDoAndroid.ouvir(contexto, {}, Sinais::nivel) { p -> agora.update { it.copy(voce = p) } } } catch (nada: SemSom) {
                if (++calados >= 12) throw nada
                delay(400); continue
            }
            Sinais.nivel(0f)
            if (agora.value.mudo || texto.isBlank()) continue
            calados = 0; interromper = false
            fase(Fase.PENSANDO)
            val trabalho = linha.launch { responder { texto } }.also { vez = it }
            while (trabalho.isActive) { if (interromper) { interromper = false; trabalho.cancel(); cerebro.parar(); falante.parar() }; delay(60) }
        }
    }

    private suspend fun responder(entender: suspend () -> String) {
        val texto = try { entender() } catch (falha: Falha) { return avisar("Não consegui te ouvir. " + falha.motivo.explicacao) }
        if (texto.isBlank()) return
        agora.update { it.copy(voce = texto, aviso = "") }
        cerebro.enviar(texto, voz = "")
        var leitura: Falante.Leitura? = null
        var lido = ""
        cerebro.tela.first { tela ->
            val escrito = tela.escrevendo.orEmpty()
            if (tela.ocupado) { if (leitura != null && !Voz.continua(lido, escrito)) { falante.parar(); leitura = null }; lido = escrito }
            if (tela.ocupado && escrito.isNotBlank()) (leitura ?: comecarAFalar().also { leitura = it }).texto(escrito, false)
            !tela.ocupado
        }
        val tela = cerebro.tela.value
        val ultima = tela.mensagens.lastOrNull()
        if (tela.aviso != null) return avisar(tela.aviso.texto)
        if (ultima?.papel == "assistant") (leitura?.takeIf { Voz.continua(lido, ultima.texto) } ?: comecarAFalar()).texto(ultima.texto, true)
        falante.falando.first { it == 0L }
        falante.aviso.value.takeIf { it.isNotEmpty() }?.let { a -> agora.update { it.copy(aviso = a) } }
        delay(200)
    }

    private fun comecarAFalar(): Falante.Leitura { Sinais.falando = cerebro.tela.value.vez; fase(Fase.FALANDO); return falante.comecar(Voz.AGORA) }

    /** Um problema é dito e mostrado como problema. Não entra na conversa. */
    private suspend fun avisar(texto: String) {
        agora.update { it.copy(aviso = texto) }
        fase(Fase.FALANDO); falante.ler(Voz.AGORA, texto); falante.falando.first { it == 0L }; delay(200)
    }
}
