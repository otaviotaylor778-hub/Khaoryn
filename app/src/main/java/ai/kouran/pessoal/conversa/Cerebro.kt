package ai.kouran.pessoal.conversa

import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.nucleo.Sinais
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Um problema da última tentativa. Pertence à pergunta {@code pergunta} e some com qualquer ação nova. */
data class Aviso(val texto: String, val pergunta: Long)

data class Tela(
    val conversa: Long = 0, val titulo: String = "", val mensagens: List<Mensagem> = emptyList(), val escrevendo: String? = null, val etapa: String = "",
    val aviso: Aviso? = null, val estado: Estado = Estado.REPOUSO, val ocupado: Boolean = false,
    val sugestao: String? = null, val guardou: String? = null,
)

/** O que vai junto da conversa para o modelo conhecer o dono. */
data class Sobre(val nome: String = "", val jeito: String = "", val memoria: Boolean = false, val lembrancas: List<Lembranca> = emptyList(), val trechos: List<Mensagem> = emptyList(), val porTelefone: Boolean = false)

/** Conduz a conversa: guarda, pede resposta, para, refaz e corrige. Vive enquanto o app vive, então girar a tela não interrompe nada. */
class Cerebro(private val banco: Banco, private val modelos: Modelos, private val sobre: () -> Sobre) {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val agora = MutableStateFlow(Tela())
    val tela: StateFlow<Tela> = agora.asStateFlow()
    private val lista = MutableStateFlow<List<Conversa>>(emptyList())
    val conversas: StateFlow<List<Conversa>> = lista.asStateFlow()
    private var trabalho: Job? = null
    /** Em ligação, as respostas são curtas e boas de ouvir. */
    @Volatile var porTelefone = false

    private val memoria = MutableStateFlow<List<Lembranca>>(emptyList())
    val lembrancas: StateFlow<List<Lembranca>> = memoria.asStateFlow()

    init { atualizarLista(); mexerNaMemoria {} }

    private fun mexerNaMemoria(acao: () -> Unit) { linha.launch { memoria.value = fora { acao(); banco.lembrancas() } } }
    fun lembrar(texto: String) { val limpo = texto.trim(); if (limpo.isNotEmpty()) mexerNaMemoria { banco.lembrar(limpo, System.currentTimeMillis()) } }
    fun mudarLembranca(id: Long, texto: String) { if (texto.isNotBlank()) mexerNaMemoria { banco.mudarLembranca(id, texto.trim()) } }
    fun esquecer(id: Long?) = mexerNaMemoria { banco.esquecer(id) }
    fun responderSugestao(guardar: Boolean) { val s = agora.value.sugestao ?: return; if (guardar) lembrar(s); agora.update { it.copy(sugestao = null, guardou = if (guardar) s else null) } }

    private suspend fun <T> fora(acao: () -> T) = withContext(Dispatchers.IO) { acao() }
    fun atualizarLista(busca: String = "") { linha.launch { lista.value = fora { banco.conversas(busca) } } }

    private fun quandoAgora() = System.currentTimeMillis()

    fun nova() { parar(); agora.value = Tela() }

    fun abrir(id: Long) {
        if (id == agora.value.conversa) return
        parar()
        linha.launch {
            val (titulo, mensagens) = fora { (banco.conversas().firstOrNull { it.id == id }?.titulo ?: "") to banco.mensagens(id) }
            agora.value = Tela(id, titulo, mensagens)
        }
    }

    fun digitando(sim: Boolean) = agora.update { if (it.ocupado) it else if (sim) it.copy(estado = Estado.DIGITANDO) else if (it.estado == Estado.DIGITANDO) it.copy(estado = Estado.REPOUSO) else it }

    fun enviar(texto: String) {
        val limpo = texto.trim()
        if (limpo.isEmpty() || agora.value.ocupado) return
        val pedido = if (sobre().memoria) Memoria.pedido(limpo) else null
        agora.update { it.copy(ocupado = true, aviso = null, estado = Estado.ENVIANDO, escrevendo = "", etapa = "Pensando…", sugestao = null, guardou = pedido) }
        trabalho = linha.launch {
            if (pedido != null) memoria.value = fora { banco.lembrar(pedido, quandoAgora()); banco.lembrancas() }
            var id = agora.value.conversa
            val quando = System.currentTimeMillis()
            if (id == 0L) {
                val titulo = limpo.lineSequence().first().take(48).trim()
                id = fora { banco.criar(titulo, quando) }
                agora.update { it.copy(conversa = id, titulo = titulo) }
            }
            val minha = fora { banco.guardar(id, Mensagem(0, "user", limpo, quando)) }
            agora.update { it.copy(mensagens = it.mensagens + minha) }
            responder(id)
        }
    }

    /** Pede de novo a resposta da última pergunta. Serve para refazer e para tentar depois de uma falha. */
    fun refazer() {
        val tela = agora.value
        val pergunta = tela.mensagens.lastOrNull { it.papel == "user" } ?: return
        if (tela.ocupado) return
        agora.update { it.copy(ocupado = true, aviso = null, estado = Estado.ENVIANDO, escrevendo = "", etapa = "Pensando…") }
        trabalho = linha.launch {
            val depois = tela.mensagens.firstOrNull { it.id > pergunta.id }
            if (depois != null) fora { banco.cortar(tela.conversa, depois.id) }
            agora.update { it.copy(mensagens = it.mensagens.filter { m -> m.id <= pergunta.id }) }
            responder(tela.conversa)
        }
    }

    /** Troca o texto de uma pergunta. O que veio depois dela é apagado, porque respondia à versão antiga. */
    fun corrigir(mensagem: Mensagem, texto: String) {
        val tela = agora.value
        if (tela.ocupado || texto.isBlank()) return
        linha.launch {
            fora { banco.cortar(tela.conversa, mensagem.id) }
            agora.update { it.copy(mensagens = it.mensagens.filter { m -> m.id < mensagem.id }, aviso = null) }
            enviar(texto)
        }
    }

    private suspend fun responder(conversa: Long) {
        val pergunta = agora.value.mensagens.last()
        val falas = pergunta.let { p ->
            val dono = sobre()
            val passado = if (dono.memoria && Memoria.falaDoPassado(p.texto)) fora { banco.trechos(Memoria.palavras(p.texto), conversa) } else emptyList()
            contexto(agora.value.mensagens, dono.copy(lembrancas = if (dono.memoria) Memoria.escolher(memoria.value, p.texto) else emptyList(), trechos = passado, porTelefone = porTelefone))
        }
        var escrito = ""
        try {
            var mostrado = 0L
            val resposta = withContext(Dispatchers.Default) {
                modelos.responder(falas, Escolha.tipo(pergunta.texto), trocou = { outro -> agora.update { it.copy(estado = Estado.TROCANDO, etapa = "Trocando para $outro…") } }) { parte ->
                    Sinais.texto((parte.length - escrito.length).coerceAtMost(12))
                    escrito = parte
                    val hora = System.nanoTime()
                    // A tela acompanha 20 vezes por segundo. Mais que isso só gastaria bateria.
                    if (hora - mostrado > 50_000_000) { mostrado = hora; agora.update { it.copy(escrevendo = Memoria.esconder(parte), estado = if (parte.length > 400) Estado.EXPLICANDO else Estado.CONVERSANDO, etapa = "") } }
                }
            }
            val (texto, sugestao) = Memoria.separar(resposta.texto)
            if (texto.isEmpty()) throw Falha(Motivo.VAZIO)
            guardar(conversa, texto, resposta.modelo, resposta.inteira, Estado.FELIZ)
            if (sugestao != null && sobre().memoria && memoria.value.none { it.texto.equals(sugestao, true) }) agora.update { if (it.conversa == conversa) it.copy(sugestao = sugestao) else it }
        } catch (parou: CancellationException) {
            if (escrito.isNotBlank()) guardar(conversa, Memoria.esconder(Memoria.separar(escrito).first), "", false, Estado.CANCELADO) else agora.update { if (it.conversa == conversa) it.copy(ocupado = false, escrevendo = null, etapa = "", estado = Estado.CANCELADO) else it }
            throw parou
        } catch (falha: Falha) {
            agora.update { if (it.conversa == conversa) it.copy(ocupado = false, escrevendo = null, etapa = "", estado = Estado.ERRO, aviso = Aviso(falha.motivo.explicacao, pergunta.id)) else it }
        }
    }

    private suspend fun guardar(conversa: Long, texto: String, modelo: String, inteira: Boolean, estado: Estado) = withContext(NonCancellable) {
        val nova = fora { banco.guardar(conversa, Mensagem(0, "assistant", texto, System.currentTimeMillis(), modelo, inteira)) }
        agora.update { if (it.conversa == conversa) it.copy(mensagens = it.mensagens + nova, ocupado = false, escrevendo = null, etapa = "", estado = estado) else it }
        atualizarLista()
    }

    fun parar() { trabalho?.cancel(); trabalho = null }

    fun renomear(id: Long, titulo: String) {
        val limpo = titulo.trim().take(80).ifEmpty { return }
        linha.launch { fora { banco.renomear(id, limpo) }; agora.update { if (it.conversa == id) it.copy(titulo = limpo) else it }; atualizarLista() }
    }
    fun fixar(id: Long, sim: Boolean) { linha.launch { fora { banco.fixar(id, sim) }; atualizarLista() } }
    fun apagar(id: Long) { if (agora.value.conversa == id) nova(); linha.launch { fora { banco.apagar(id) }; atualizarLista() } }

    companion object {
        private const val LETRAS = 48_000

        /** As mensagens mais recentes que cabem, sempre começando por uma pergunta, com a identidade na frente. */
        fun contexto(mensagens: List<Mensagem>, sobre: Sobre): List<Fala> {
            var sobra = LETRAS
            val cabem = mensagens.takeLast(40).takeLastWhile { sobra -= it.texto.length; sobra >= 0 }.ifEmpty { mensagens.takeLast(1).map { it.copy(texto = it.texto.take(LETRAS)) } }
            val falas = cabem.dropWhile { it.papel != "user" }.map { Fala(it.papel, it.texto) }
            return listOf(Fala("system", identidade(sobre) + if (sobre.porTelefone) " Vocês estão em uma ligação: fale como em uma conversa, em uma a três frases curtas, sem listas, títulos, código, links nem emojis. Se o assunto for longo, diga o principal e pergunte se quer mais." else "")) + falas
        }

        fun identidade(sobre: Sobre) = "Você é o KouranAI, o assistente pessoal" + (if (sobre.nome.isBlank()) "" else " de ${sobre.nome}") + ". Responda em português do Brasil, a menos que peçam outra língua. " +
            "Seja direto, claro e simpático, com respostas do tamanho que a pergunta pede. Quando não souber ou não tiver certeza, diga. Não invente fatos, fontes nem ações: você ainda não acessa a internet nem controla o celular. " +
            "Se perguntarem quem você é, você é o KouranAI. Hoje é " + java.time.format.DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy, HH:mm", java.util.Locale.forLanguageTag("pt-BR")).format(java.time.LocalDateTime.now()) + "." +
            (if (sobre.jeito.isBlank()) "" else "\n\nJeito de falar que o dono escolheu: ${sobre.jeito}") +
            (if (sobre.lembrancas.isEmpty()) "" else "\n\nO que o dono autorizou você a lembrar (use só quando ajudar, sem ficar repetindo):\n" + sobre.lembrancas.joinToString("\n") { "- ${it.texto}" }) +
            (if (sobre.trechos.isEmpty()) "" else "\n\nTrechos de conversas antigas que podem ter relação com a pergunta:\n" + sobre.trechos.joinToString("\n") { m -> "- " + java.time.Instant.ofEpochMilli(m.quando).atZone(java.time.ZoneId.systemDefault()).toLocalDate() + ", " + (if (m.papel == "user") "dono" else "você") + ": " + m.texto.replace('\n', ' ').take(500) }) +
            (if (!sobre.memoria) "" else "\n\nSe nesta mensagem o dono contar algo novo e duradouro sobre ele (gosto, família, trabalho, rotina, projeto), termine com uma última linha exatamente assim: [[lembrar: fato curto]]. No máximo uma, nunca com senha, documento, saúde ou dinheiro, e só quando valer a pena. O app pergunta a ele se pode guardar, então não diga que guardou.")
    }
}
