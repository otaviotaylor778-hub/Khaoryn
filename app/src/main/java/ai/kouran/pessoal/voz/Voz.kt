package ai.kouran.pessoal.voz

import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.Som
import ai.kouran.pessoal.conversa.Cerebro
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Modelos
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Sinais
import android.content.Context
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Etapa { PARADA, OUVINDO, ENTENDENDO }
enum class Leitura(val nome: String) { QUANDO_FALO("Quando eu perguntar por voz"), SEMPRE("Sempre"), NUNCA("Só quando eu tocar em Ouvir") }

data class EstadoDaVoz(val etapa: Etapa = Etapa.PARADA, val nivel: Float = 0f, val parcial: String = "", val quem: String = "", val aviso: String = "", val temGravacao: Boolean = false) {
    val nucleo get() = when (etapa) { Etapa.OUVINDO -> Estado.OUVINDO; Etapa.ENTENDENDO -> Estado.PENSANDO; Etapa.PARADA -> null }
}

/** Perguntar falando e ouvir a resposta. Toda falha aparece com o motivo, ao lado do botão. */
class Voz(private val contexto: Context, private val cerebro: Cerebro, private val modelos: Modelos, val falante: Falante, private val nomes: () -> List<String>, private val quandoLer: () -> Leitura) {
    private val linha = ai.kouran.pessoal.Falhas.linha(Dispatchers.Main.immediate)
    private val agora = MutableStateFlow(EstadoDaVoz())
    val estado: StateFlow<EstadoDaVoz> = agora.asStateFlow()
    private var trabalho: Job? = null
    private var gravado: ShortArray? = null
    private var terminou = false
    private var doAndroid: SpeechRecognizer? = null

    /** Com quem o dono está falando agora: o Khaoryn ou um agente na janela dele. */
    private var para: Cerebro = cerebro
    fun daqui(c: Cerebro) = para === c

    fun ouvir(com: Cerebro = cerebro) {
        if (agora.value.etapa != Etapa.PARADA) return
        para = com; falante.parar(); gravado = null; terminou = false
        val servico = modelos.quemOuve()
        if (servico == null && !OuvidoDoAndroid.existe(contexto)) { agora.value = EstadoDaVoz(aviso = "Este celular não tem reconhecimento de fala. Adicione uma chave do Groq ou do Gemini em Modelos de IA."); return }
        agora.value = EstadoDaVoz(Etapa.OUVINDO, quem = servico ?: "Android")
        trabalho = linha.launch {
            tentar {
                if (servico == null) OuvidoDoAndroid.ouvir(contexto, { doAndroid = it }, ::nivel) { p -> agora.update { it.copy(parcial = p) } }
                else { gravado = gravar(); entender() }
            }
        }
    }

    /** Usa de novo a última gravação, sem a pessoa precisar repetir. */
    fun tentarDeNovo() {
        if (gravado == null) return ouvir()
        if (agora.value.etapa == Etapa.PARADA) trabalho = linha.launch { tentar { entender() } }
    }

    private suspend fun tentar(acao: suspend () -> String) {
        try {
            val texto = acao().trim()
            if (texto.isEmpty()) throw SemSom("Não entendi nenhuma palavra. Tente falar de novo.")
            gravado = null
            agora.value = EstadoDaVoz()
            para.enviar(texto, voz = outraEscuta); outraEscuta = ""
            if (quandoLer() != Leitura.NUNCA) acompanhar(para)
        } catch (parou: CancellationException) { agora.value = EstadoDaVoz(); throw parou
        } catch (falha: SemSom) { agora.value = EstadoDaVoz(aviso = falha.message.orEmpty())
        } catch (falha: Falha) { agora.value = EstadoDaVoz(aviso = "Não consegui transformar sua voz em texto. " + falha.motivo.explicacao, temGravacao = gravado != null)
        } finally { doAndroid = null; Sinais.nivel(0f) }
    }

    private fun nivel(valor: Float) { Sinais.nivel(valor); agora.update { it.copy(nivel = valor) } }

    private suspend fun gravar(): ShortArray {
        val partes = ArrayList<ShortArray>()
        val detector = Detector()
        Microfone.ouvir { p ->
            partes += p
            val db = Sinal.db(Sinal.rms(p))
            if (partes.size % 3 == 0) nivel(((db + 62) / 42).toFloat().coerceIn(0f, 1f))
            val vez = detector.ouvir(db, 20)
            if (vez == Detector.Vez.NINGUEM && !terminou) throw SemSom("Não ouvi sua voz. Tente de novo, mais perto do microfone.")
            vez != Detector.Vez.ACABOU && !terminou && partes.size < 50 * 90
        }
        // Tocar em "Pronto" vale mesmo que o detector não tenha percebido a voz: quem decide é a pessoa.
        val inicio = if (detector.vez == Detector.Vez.ESPERANDO) 0 else detector.comeco * Som.TAXA / 1_000
        val tudo = ShortArray(partes.size * Microfone.PEDACO)
        partes.forEachIndexed { i, p -> p.copyInto(tudo, i * Microfone.PEDACO) }
        return Onda.reforcar(tudo.copyOfRange(inicio.coerceAtMost(tudo.size), tudo.size))
    }

    private var outraEscuta = ""
    private suspend fun entender(): String {
        agora.update { EstadoDaVoz(Etapa.ENTENDENDO, quem = it.quem) }
        val (uma, outra) = modelos.ouvirDuas(Onda.wav(gravado!!, Som.TAXA)); val (fica, sobra) = Atender.melhorEscuta(uma, outra, nomes()); outraEscuta = sobra
        return fica
    }

    /** A pessoa avisou que terminou de falar. */
    fun pronto() { terminou = true; doAndroid?.stopListening() }
    fun cancelar() { trabalho?.cancel(); trabalho = null; agora.value = EstadoDaVoz() }
    fun esquecerAviso() = agora.update { it.copy(aviso = "", temGravacao = false) }

    private var acompanhando: Job? = null

    /** Lê a resposta enquanto ela é escrita. */
    fun acompanhar(cerebro: Cerebro = this.cerebro) {
        if (cerebro.tela.value.vez in ai.kouran.pessoal.nucleo.Sinais.quietos) return
        acompanhando?.cancel()
        acompanhando = linha.launch {
            val conversa = cerebro.tela.value.conversa
            var leitura: Falante.Leitura? = null
            var lido = ""; var vistas = cerebro.tela.value.mensagens.size
            var acabou = false
            cerebro.tela.takeWhile { !acabou }.collect { tela ->
                if (conversa != 0L && tela.conversa != conversa) { falante.parar(); acabou = true; return@collect }
                Sinais.falando = tela.vez
                // Em grupo, a resposta de um acaba e a do próximo começa: a voz termina uma antes de ir para a outra.
                val feita = tela.mensagens.lastOrNull()
                if (tela.ocupado && tela.mensagens.size > vistas && feita?.papel == "assistant") { (leitura?.takeIf { continua(lido, feita.texto) } ?: falante.comecar(AGORA)).texto(feita.texto, true); falante.falando.first { it == 0L }; leitura = null; lido = "" }
                vistas = tela.mensagens.size
                if (tela.ocupado) {
                    val escrito = tela.escrevendo.orEmpty()
                    // O texto mudou ou foi trocado por outro: a voz não continua lendo o que já saiu da tela.
                    if (leitura != null && !continua(lido, escrito)) { falante.parar(); leitura = null }
                    lido = escrito
                    if (escrito.isNotBlank()) (leitura ?: falante.comecar(AGORA).also { leitura = it }).texto(escrito, false)
                } else {
                    acabou = true
                    val ultima = tela.mensagens.lastOrNull()
                    if (ultima?.papel == "assistant" && tela.estado != Estado.CANCELADO) (leitura?.takeIf { continua(lido, ultima.texto) } ?: falante.comecar(AGORA)).texto(ultima.texto, true) else falante.parar()
                }
            }
        }
    }

    fun ler(id: Long, texto: String) { if (falante.falando.value == id) falante.parar() else falante.ler(id, texto) }
    fun calar() { acompanhando?.cancel(); falante.parar() }

    companion object { /** Marca a resposta que está chegando, que ainda não tem número. */ const val AGORA = -1L
        fun continua(lido: String, novo: String) = lido.isEmpty() || novo.isNotBlank() && novo.startsWith(lido.take(40).trimEnd()) }
}
