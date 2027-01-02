package ai.kouran.pessoal.conversa

import ai.kouran.pessoal.BuildConfig
import ai.kouran.pessoal.anexo.Achados
import ai.kouran.pessoal.anexo.Anexo
import ai.kouran.pessoal.anexo.Tipo
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ln

/** Um serviço conhecido. {@code gratis} decide o que o automático pode usar sem gastar dinheiro nem crédito. */
class Servico(val id: String, val nome: String, val endereco: String, private val formato: Regex, val pegarEm: String, val gratis: (Oferta) -> Boolean) {
    /** O serviço dá um crédito pré-pago, sem cartão. O que sai dele não vira conta para o dono, mas acaba. */
    fun credito(o: Oferta) = id == "pollinations" && !gratis(o) && !o.soPago
    /** Quantos testar. Onde há limite de pedidos por dia, testar demais gastaria o dia do dono. */
    val maximo get() = when (id) { "openrouter" -> 12; else -> 400 }
    /** Quantas perguntas de prova a varredura pode fazer por dia, para sobrar limite para o dono. */
    val provasPorDia get() = when (id) { "openrouter" -> 15; "gemini" -> 400; "pollinations" -> 600; "groq", "nvidia", "cerebras", "mistral" -> 300; "prova" -> 1_000; else -> 60 }
    fun reconhece(chave: String) = formato.matches(chave)

    companion object {
        val TODOS = listOf(
            Servico("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", Regex("(AIza|AQ\\.)[\\w.~+/=-]{20,}"), "aistudio.google.com/apikey") { it.gratis != false },
            Servico("groq", "Groq", "https://api.groq.com/openai/v1", Regex("gsk_[\\w-]{20,}"), "console.groq.com/keys") { it.gratis != false },
            Servico("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", Regex("sk-or-[\\w-]{20,}"), "openrouter.ai/keys") { it.id.endsWith(":free") },
            Servico("cerebras", "Cerebras", "https://api.cerebras.ai/v1", Regex("csk-[\\w-]{20,}"), "cloud.cerebras.ai") { it.gratis != false },
            Servico("nvidia", "NVIDIA", "https://integrate.api.nvidia.com/v1", Regex("nvapi-[\\w-]{20,}"), "build.nvidia.com") { it.gratis != false },
            Servico("pollinations", "Pollinations", "https://gen.pollinations.ai/v1", Regex("sk_[\\w-]{16,}"), "enter.pollinations.ai") { it.gratis == true },
            Servico("mistral", "Mistral", "https://api.mistral.ai/v1", Regex("\\w{32}"), "console.mistral.ai") { it.gratis != false },
        )
        /** Serviços que o app conhece mas cuja chave não dá para reconhecer, ou que não são grátis. */
        val OUTROS = listOf(
            Servico("huggingface", "Hugging Face", "https://router.huggingface.co/v1", Regex("hf_\\w{20,}"), "huggingface.co/settings/tokens") { it.gratis == true },
            Servico("sambanova", "SambaNova", "https://api.sambanova.ai/v1", Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"), "cloud.sambanova.ai/apis") { it.gratis != false },
            Servico("openai", "OpenAI", "https://api.openai.com/v1", Regex("sk-(proj|svcacct)-[\\w-]{20,}"), "platform.openai.com/api-keys") { it.gratis == true },
            Servico("xai", "xAI", "https://api.x.ai/v1", Regex("xai-\\w{20,}"), "console.x.ai") { it.gratis == true },
            Servico("deepseek", "DeepSeek", "https://api.deepseek.com/v1", Regex("sk-[0-9a-f]{32}"), "platform.deepseek.com/api_keys") { it.gratis == true },
        )

        /** Um serviço que o dono informou pelo endereço. {@code livre} é a palavra dele de que não cobra. */
        fun informado(endereco: String, livre: Boolean): Servico? {
            val url = endereco.trim().trimEnd('/').removeSuffix("/chat/completions").let { if ("://" in it) it else "https://$it" }
            val casa = runCatching { java.net.URI(url) }.getOrNull()?.takeIf { it.scheme == "https" && it.host?.contains('.') == true } ?: return null
            return Servico("outro-${casa.host}", casa.host, url, Regex("(?!)"), "") { if (livre) it.gratis != false else it.gratis == true }
        }

        /** Tira o que costuma vir junto ao copiar: espaços, quebras, aspas e "chave=". */
        fun limpar(chave: String) = chave.filterNot { it.isWhitespace() || it == '\u200B' || it == '\uFEFF' }.trim('"', '\'', '`', ',', ';').replace(Regex("^(?:Bearer|[A-Za-z_]*(?:API_?KEY|TOKEN)[A-Za-z_]*[=:])", RegexOption.IGNORE_CASE), "").trim('"', '\'')

        fun de(id: String) = (TODOS + OUTROS).firstOrNull { it.id == id }
        private val prova = Servico("prova", "Serviço de prova", BuildConfig.SERVIDOR_DE_PROVA, Regex("prova-\\w+"), "") { it.gratis != false }
        fun pela(chave: String) = (if (BuildConfig.SERVIDOR_DE_PROVA.isEmpty()) TODOS + OUTROS else TODOS + OUTROS + prova).firstOrNull { it.reconhece(chave) }
    }
}

enum class Situacao(val nome: String) { FUNCIONA("Funciona"), NAO_TESTADO("Pronto, ainda sem prova"), LIMITE("No limite agora, volta sozinho"), FALHOU("Não respondeu no teste"), PAGO("Pago, precisa de crédito no serviço"), DESLIGADO("Sua chave não tem acesso"), OUTRO("Imagem, som ou outro uso"), OCUPADO("Serviço cheio agora, volta sozinho");
    /** De graça e chamável: respondeu, ou só está esperando a vez. */
    val serve get() = this == FUNCIONA || this == NAO_TESTADO || this == LIMITE || this == OCUPADO
    /** Ordem de quem é chamado primeiro. */
    val ordem get() = when (this) { FUNCIONA -> 0; NAO_TESTADO, LIMITE, OCUPADO -> 1; FALHOU -> 2; else -> 3 }
}

data class Modelo(val id: String, val situacao: Situacao, val ms: Int = 0, val contexto: Int = 0, val ve: Boolean = false, val credito: Boolean = false) {
    val nome get() = id.removePrefix("models/").substringAfterLast('/')
}

/** O que o dono lê sobre quem paga a conta deste modelo. */
fun Modelo.custo(conta: Conta) = if (!credito) "" else if (conta.servico == "pollinations") ", usa crédito grátis" else ", gasta o seu crédito"

data class Conta(val servico: String, val nome: String, val endereco: String, val chave: String, val modelos: List<Modelo>, val usaCredito: Boolean = false)

enum class Pedido { CONVERSA, CODIGO, RACIOCINIO, ESCRITA, TAREFA, PESQUISA, ARQUIVO }

/** Contas de escolha, sem rede: servem para testar. */
object Escolha {
    private val FORA = Regex("(?:^|[^a-z])(?:tts|stt|asr|embed\\w*|rerank\\w*|whisper\\w*|transcri\\w*|image|imagen|images|dall|sora|veo|lyria|audio|live|realtime|robotics|computer|research|" +
        "video|moderation\\w*|guard\\w*|safeguard|shield\\w*|ocr|orpheus|playai|banana|aqa|bert|compound|reward|clip|voxtral|parakeet|decision|flux|musicgen)(?:[^a-z]|$)")
    private val FRACO = Regex("(?:lite|mini|nano|small|tiny|instant|8b|7b|4b|3b|2b|1b|e2b|e4b)(?:[^a-z0-9]|$)")
    private val PARAMETROS = Regex("(?:^|[^a-z0-9])(\\d{1,4})b(?:[^a-z0-9]|$)")
    private val GERACAO = Regex("(?:gemini|gemma|gpt|claude[a-z-]*|llama|qwen|glm|grok|kimi-k|deepseek-v|mistral[a-z-]*)-?(\\d{1,2}(?:\\.\\d{1,2})?)(?![0-9b])")
    /** Nomes conhecidos. Um modelo de que ninguém ouviu falar não responde na frente deles só por ser rápido. */
    private val FAMILIA = Regex("gemini|gemma|gpt|claude|kimi|glm|grok|deepseek|llama|qwen|qwq|mistral|mixtral|magistral|ministral|codestral|devstral|command-|phi-|nemotron|minimax|hermes|(?:^|[^a-z0-9])o[1-9](?:[^a-z0-9]|$)")
    private val ANAO = Regex("(?:^|[^a-z0-9])0[._-]?\\d{1,2}b")
    val TIPOS = listOf("Programação", "Raciocínio", "Visão", "Rápido", "Imagem e som")
    /** O que dá para dizer do modelo pelo nome e pelo teste, para os filtros da lista. */
    fun capacidades(m: Modelo): List<String> {
        val id = m.id.lowercase()
        return listOfNotNull(if (m.situacao == Situacao.FUNCIONA) "Funciona" else null, if (Regex("code|coder|devstral|codestral").containsMatchIn(id)) "Programação" else null,
            if (Regex("reason|think|r1|qwq|magistral|(?:^|[^a-z0-9])o[1-9]|-pro|opus|sol\\b|terra\\b").containsMatchIn(id)) "Raciocínio" else null, if (m.ve && m.situacao != Situacao.OUTRO) "Visão" else null,
            if (m.situacao == Situacao.FUNCIONA && m.ms in 1..1_800) "Rápido" else null, if (m.situacao == Situacao.OUTRO) "Imagem e som" else null)
    }
    fun anao(id: String) = ANAO.containsMatchIn(id.lowercase())
    private val CODIGO = Regex("```|\\b(?:c[oó]digo|program\\w+|script|bug|depur\\w+|compil\\w+|html|css|javascript|typescript|python|kotlin|java|sql|react|regex|algoritmo|site|aplicativo|app)\\b", RegexOption.IGNORE_CASE)
    private val RACIOCINIO = Regex("\\b(?:calcul\\w+|resolv\\w+|prove|demonstr\\w+|equa[cç]\\w+|matem[aá]tic\\w+|passo a passo|analis\\w+|compar\\w+|planej\\w+|plano|estrat[eé]g\\w+|vantagens|probabilidade)\\b", RegexOption.IGNORE_CASE)
    private val FUNDO = Regex("\\b(?:pens[ea] (?:bem|muito|a fundo|direito|com calma)|a fundo|com profundidade|capriche?|seja rigoros[oa])\\b", RegexOption.IGNORE_CASE)
    /** Perguntas difíceis valem a espera de ouvir mais de um modelo. */
    fun dificil(pergunta: String) = FUNDO.containsMatchIn(pergunta) || pergunta.length >= 140 && tipo(pergunta) == Pedido.RACIOCINIO
    private val ESCRITA = Regex("\\b(?:escrev\\w+|redij\\w+|reda[cç]\\w+|reescrev\\w+|texto|carta|e-?mail|poema|hist[oó]ria|roteiro|artigo|legenda|resum\\w+|traduz\\w+|corrij\\w+|post)\\b", RegexOption.IGNORE_CASE)

    private val VE = Regex("gemini|gpt-4o|gpt-4\\.1|gpt-5|llama-4|gemma-[34]|pixtral|vision|-vl|llava|claude|mistral-(?:small|medium)|qwen.*omni")
    fun ve(id: String) = VE.containsMatchIn(id.lowercase())

    fun conversa(id: String) = !FORA.containsMatchIn(id.lowercase())

    private val INVENTADO = Regex("\\[?sil[eê]ncio]?|.*amara\\.org.*|legendas? (?:pela|por|adriana).*|obrigad[oa] por assistir.*|inscreva-se no canal.*|\\W*", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    /** Reconhecedores costumam inventar estas frases quando só há barulho. Viram "nada ouvido". */
    fun semInvencao(texto: String) = texto.trim().let { if (INVENTADO.matches(it.trimEnd('.', '!'))) "" else it }

    fun tipo(pergunta: String) = when {
        CODIGO.containsMatchIn(pergunta) -> Pedido.CODIGO
        RACIOCINIO.containsMatchIn(pergunta) || pergunta.length > 900 -> Pedido.RACIOCINIO
        ESCRITA.containsMatchIn(pergunta) -> Pedido.ESCRITA
        else -> Pedido.CONVERSA
    }

    /** Estimativa pelo nome: família, geração e porte. Serve para comparar, não é uma medida de qualidade. */
    fun qualidade(nome: String): Double {
        val id = nome.lowercase()
        val geracao = GERACAO.find(id)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        var nota = (if (FAMILIA.containsMatchIn(id)) 40.0 else 28.0) + when {
            "gemini" in id -> maxOf(geracao, 2.0) * 5
            "gemma" in id -> geracao * 2
            "gpt-oss" in id -> 9.0
            "claude" in id || "gpt" in id -> 10 + geracao * 2
            listOf("kimi", "glm", "grok", "deepseek").any { it in id } -> 16.0
            "llama" in id || "qwen" in id -> geracao * 2.5
            else -> 0.0
        }
        if (Regex("ultra|opus|(?:^|[^a-z])pro(?:[^a-z]|$)").containsMatchIn(id)) nota += 14
        if ("flash" in id && "lite" !in id) nota += 6
        if (FRACO.containsMatchIn(id)) nota -= 10
        if (ANAO.containsMatchIn(id)) nota -= 22
        PARAMETROS.find(id)?.groupValues?.get(1)?.toDoubleOrNull()?.let { nota += minOf(16.0, ln(maxOf(1.0, it)) / ln(2.0) * 2.4 - 6) }
        if ("preview" in id || "exp" in id) nota -= 1
        return nota
    }

    fun nota(tipo: Pedido, m: Modelo): Double {
        val id = m.id.lowercase()
        val rapidez = 40 / (1 + (if (m.ms > 0) m.ms / 1000.0 else 4.0) / 2)
        val codifica = Regex("code|coder|codestral|devstral").containsMatchIn(id)
        val pensa = Regex("think|reason|(?:^|[^a-z0-9])(?:r1|qwq|o[1-9])(?:[^a-z0-9]|$)").containsMatchIn(id)
        val q = qualidade(id)
        return when (tipo) {
            Pedido.CONVERSA -> q * .9 + rapidez * 1.1 - (if (codifica) 12 else 0) - (if (pensa) 10 else 0)
            Pedido.ESCRITA -> q + rapidez * .5 - (if (codifica) 14 else 0)
            Pedido.TAREFA -> q * 1.1 + rapidez * .5 - if (codifica) 4 else 0
            Pedido.PESQUISA -> q + rapidez * .5 - if (codifica) 10 else 0
            Pedido.ARQUIVO -> q * 1.2 + rapidez * .3
            Pedido.CODIGO -> q * 1.3 + rapidez * .1 + if (codifica) 18 else 0
            Pedido.RACIOCINIO -> q * 1.3 + rapidez * .1 + (if (pensa) 12 else 0) - if (codifica) 6 else 0
        }
    }

    /** Com pressa, ganha quem começa logo; com calma, quem é maior, mesmo que demore. */
    fun pressa(ritmo: Ritmo, m: Modelo, medido: Int): Double { val s = (if (medido > 0) medido else if (m.ms > 0) m.ms else 3_000) / 1000.0
        return when (ritmo) { Ritmo.MEDIO -> 0.0; Ritmo.RAPIDO -> 60 / (1 + s) - minOf(s, 12.0) * 2; Ritmo.LONGO -> qualidade(m.id) * .9 - 30 / (1 + s / 2) } }

    fun situacao(motivo: Motivo) = when (motivo) {
        Motivo.SEM_SALDO -> Situacao.PAGO
        Motivo.DESLIGADO, Motivo.CHAVE -> Situacao.DESLIGADO
        Motivo.LIMITE -> Situacao.LIMITE
        Motivo.SOBRECARGA, Motivo.DEMOROU, Motivo.CAIU -> Situacao.OCUPADO
        else -> Situacao.FALHOU
    }
}

/** Modelos que rodam dentro do celular, sem internet. */
interface Local {
    fun prontos(): List<String>
    fun nome(id: String): String
    suspend fun conversar(id: String, falas: List<Fala>, aoReceber: suspend (String) -> Unit): String
}

/** Reconhecimento de fala dentro do celular. */
interface OuvidoLocal {
    fun pronto(): Boolean
    /** O dono escolheu nunca mandar a voz para a internet. */
    fun preferido(): Boolean
    suspend fun transcrever(wav: ByteArray): String
}

/** As chaves do dono, o que cada modelo respondeu quando foi testado e a ordem de quem responde. */
class Modelos(private val cofre: Guarda, private val cliente: Cliente, private val local: Local? = null, private val ouvido: OuvidoLocal? = null, private val relogio: () -> Long = System::currentTimeMillis, private val fichario: Guarda? = null) {
    private val guardadas = MutableStateFlow<List<Conta>>(emptyList())
    val contas: StateFlow<List<Conta>> = guardadas.asStateFlow()
    /** "servico\nmodelo" fixado pelo dono, ou vazio para o automático. */
    private val fixo = MutableStateFlow("")
    /** A chave do Tavily, que não tem modelos: só pesquisa. */
    private val chaveDaBusca = MutableStateFlow("")
    val busca: StateFlow<String> = chaveDaBusca.asStateFlow()
    fun ligarBusca(chave: String) { chaveDaBusca.value = chave; guardar(guardadas.value) }
    val fixado: StateFlow<String> = fixo.asStateFlow()
    private val pausas = ConcurrentHashMap<String, Long>()
    private val recusas = ConcurrentHashMap<String, Int>()
    /** Em quanto tempo este modelo volta do limite, em milissegundos. Zero quando está livre. */
    fun descansa(conta: Conta, modelo: Modelo) = ((pausas[conta.servico + "\n" + modelo.id] ?: 0) - relogio()).coerceAtLeast(0)
    /** Quem acabou de responder funciona, não importa o que o teste disse. */
    private fun respondeu(conta: Conta, modelo: Modelo, ms: Int) {
        val k = conta.servico + "\n" + modelo.id; recusas.remove(k); pausas.remove(k)
        // Um pago que respondeu está gastando o crédito do dono: fica marcado, e o automático não o usa sem ele mandar.
        if (modelo.situacao != Situacao.FUNCIONA) trocarModelos(conta.servico) { l -> l.map { if (it.id == modelo.id) it.copy(situacao = Situacao.FUNCIONA, credito = it.credito || it.situacao == Situacao.PAGO, ms = if (ms > 0) ms else it.ms) else it } }
    }

    /** false quando o cofre existe e não abriu. As chaves não são apagadas por isso. */
    fun abrir(): Boolean = try {
        cofre.ler()?.let { texto ->
            val tudo = JSONObject(texto)
            val linhas = tudo.getJSONArray("contas")
            guardadas.value = (0 until linhas.length()).map { i ->
                val c = linhas.getJSONObject(i); val m = c.getJSONArray("modelos")
                Conta(c.getString("servico"), c.getString("nome"), c.getString("endereco"), c.getString("chave"), (0 until m.length()).map { j ->
                    m.getJSONObject(j).let { Modelo(it.getString("id"), Situacao.valueOf(it.getString("situacao")), it.optInt("ms"), it.optInt("contexto"), it.optBoolean("ve", Escolha.ve(it.getString("id"))), it.optBoolean("credito")) }
                }, c.optBoolean("usaCredito"))
            }
            fixo.value = tudo.optString("fixado"); chaveDaBusca.value = tudo.optString("busca")
        }
        abrirFichas()
        true
    } catch (erro: Exception) { false }

    private fun guardar(contas: List<Conta>, fixado: String = fixo.value) {
        val linhas = JSONArray()
        for (c in contas) linhas.put(JSONObject().put("servico", c.servico).put("nome", c.nome).put("endereco", c.endereco).put("chave", c.chave).put("modelos", JSONArray().also { m ->
            c.modelos.forEach { m.put(JSONObject().put("id", it.id).put("situacao", it.situacao.name).put("ms", it.ms).put("contexto", it.contexto).put("ve", it.ve).put("credito", it.credito)) }
        }).put("usaCredito", c.usaCredito))
        cofre.guardar(JSONObject().put("versao", 1).put("contas", linhas).put("fixado", fixado).put("busca", chaveDaBusca.value).toString())
        guardadas.value = contas
        fixo.value = fixado
    }

    fun fixarLocal(id: String) = guardar(guardadas.value, CELULAR + "\n" + id)
    fun soltarLocal(id: String) { if (fixo.value == CELULAR + "\n" + id) guardar(guardadas.value, "") }
    /** Há pelo menos uma chave ou um modelo no celular. */
    fun temQuemResponda() = guardadas.value.isNotEmpty() || local?.prontos()?.isNotEmpty() == true

    private suspend fun doCelular(falas: List<Fala>, aoReceber: suspend (String) -> Unit): Resposta? {
        val id = fixo.value.split("\n").takeIf { it.size == 2 && it[0] == CELULAR && it[1] in local?.prontos().orEmpty() }?.get(1) ?: local?.prontos()?.firstOrNull() ?: return null
        return Resposta(local!!.conversar(id, falas, aoReceber), local.nome(id) + ", no celular", true)
    }

    fun fixar(conta: Conta?, modelo: Modelo?) = guardar(guardadas.value, if (conta == null || modelo == null) "" else conta.servico + "\n" + modelo.id)
    fun remover(conta: Conta) = guardar(guardadas.value.filter { it.servico != conta.servico }, if (fixo.value.startsWith(conta.servico + "\n")) "" else fixo.value)

    /** Lê o catálogo e testa cada modelo grátis com um pedido mínimo. {@code andamento} recebe feitos e total. */
    suspend fun ligar(servico: Servico, chave: String, andamento: (Int, Int) -> Unit = { _, _ -> }): Conta {
        ligados[servico.id] = servico
        val (ofertas, outros) = cliente.catalogo(servico.endereco, chave).distinctBy { it.id }.partition { Escolha.conversa(it.id) }
        if (ofertas.isEmpty()) throw Falha(Motivo.NENHUM, "catálogo vazio")
        val (gratis, cobram) = ofertas.partition(servico.gratis)
        val (comCredito, pagos) = cobram.partition(servico::credito)
        val candidatos = gratis.sortedByDescending { Escolha.qualidade(it.id) } + comCredito.sortedByDescending { Escolha.qualidade(it.id) }
        val testar = candidatos.take(servico.maximo)
        var feitos = 0
        val fila = Semaphore(if (servico.id == "pollinations" || servico.id == "nvidia") 6 else 3)
        val medidos = coroutineScope {
            testar.map { oferta -> async { fila.withPermit { testar(servico, chave, oferta).also { andamento(++feitos, testar.size) } } } }.awaitAll()
        }.toMutableList()
        // Três testes ao mesmo tempo podem estourar o limite por minuto. Quem falhou por pressa ganha outra chance, um por vez.
        var chances = 24
        for ((i, m) in medidos.withIndex()) if (chances > 0 && (m.situacao == Situacao.LIMITE || m.situacao == Situacao.OCUPADO || m.situacao == Situacao.FALHOU)) {
            chances--; delay(1_500)
            medidos[i] = testar(servico, chave, testar[i])
        }
        if (medidos.isNotEmpty() && medidos.all { it.situacao == Situacao.DESLIGADO } && medidos.size >= 3) throw Falha(Motivo.CHAVE, "nenhum modelo aceitou a chave")
        val resto = (candidatos - testar.toSet()).map { Modelo(it.id, Situacao.NAO_TESTADO, contexto = it.contexto, ve = it.ve ?: Escolha.ve(it.id), credito = servico.credito(it)) } + pagos.map { Modelo(it.id, Situacao.PAGO, contexto = it.contexto, ve = it.ve ?: Escolha.ve(it.id)) } + outros.map { Modelo(it.id, Situacao.OUTRO) }
        val conta = Conta(servico.id, servico.nome, servico.endereco, chave, medidos + resto, guardadas.value.firstOrNull { it.servico == servico.id }?.usaCredito ?: false)
        if (medidos.isNotEmpty() && medidos.all { it.situacao == Situacao.FALHOU || it.situacao == Situacao.OCUPADO }) throw Falha(Motivo.SOBRECARGA, "nenhum dos ${medidos.size} modelos respondeu")
        guardar(guardadas.value.filter { it.servico != servico.id } + conta)
        pausas.keys.removeAll { it.startsWith(servico.id + "\n") }
        return conta
    }

    fun usarCredito(conta: Conta, sim: Boolean) = guardar(guardadas.value.map { if (it.servico == conta.servico) it.copy(usaCredito = sim) else it })

    private suspend fun testar(servico: Servico, chave: String, oferta: Oferta): Modelo {
        val inicio = System.nanoTime(); val credito = servico.credito(oferta); val ve = oferta.ve ?: Escolha.ve(oferta.id)
        return try {
            cliente.conversar(servico.endereco, chave, oferta.id, listOf(Fala("user", "Responda só com a palavra: ok")), 512)
            Modelo(oferta.id, Situacao.FUNCIONA, ((System.nanoTime() - inicio) / 1_000_000).toInt(), oferta.contexto, ve, credito)
        } catch (parou: CancellationException) { throw parou
        } catch (falha: Falha) {
            if (falha.motivo == Motivo.SEM_INTERNET) throw falha
            Modelo(oferta.id, if (credito && falha.motivo == Motivo.SEM_SALDO) Situacao.LIMITE else Escolha.situacao(falha.motivo), contexto = oferta.contexto, ve = ve, credito = credito)
        } catch (caiu: Cliente.Interrompida) { Modelo(oferta.id, Situacao.FALHOU, contexto = oferta.contexto, ve = ve, credito = credito) }
    }

    /** Quem pode responder, do melhor para o pior. O pago nunca entra sozinho. */
    fun fila(tipo: Pedido, comImagem: Boolean = false, ritmo: Ritmo = Ritmo.MEDIO): List<Pair<Conta, Modelo>> {
        val agora = relogio()
        val ordem = guardadas.value.flatMap { c -> c.modelos.filter { it.situacao != Situacao.PAGO && it.situacao != Situacao.DESLIGADO && it.situacao != Situacao.OUTRO && (!it.credito || c.usaCredito) }.map { c to it } }
            .filter { (c, m) -> (pausas[c.servico + "\n" + m.id] ?: 0) < agora && (!comImagem || m.ve) }
            // Um modelo minúsculo só responde quando não sobrou mais ninguém.
            .let { todos -> todos.filter { (_, m) -> !Escolha.anao(m.id) }.ifEmpty { todos } }
            .sortedWith(compareBy<Pair<Conta, Modelo>> { it.second.situacao.ordem }.thenByDescending { (c, m) -> val f = fichas.value[chaveDe(c, m)] ?: Ficha(); Escolha.nota(tipo, if (f.ms > 0) m.copy(ms = f.ms) else m) + f.peso(Funcao.de(tipo)) + Escolha.pressa(ritmo, m, f.ms) })
        val escolhido = fixo.value.split("\n").takeIf { it.size == 2 && it[0] != CELULAR } ?: return ordem
        return guardadas.value.filter { it.servico == escolhido[0] }.flatMap { c -> c.modelos.filter { it.id == escolhido[1] }.map { c to it } }
    }

    fun anotar(conta: Conta, modelo: Modelo, motivo: Motivo, espera: Long = 0) {
        // Crédito que acabou volta depois. O modelo descansa, mas continua na lista.
        if (modelo.credito && motivo == Motivo.SEM_SALDO && conta.servico == "pollinations") { conta.modelos.filter { it.credito }.forEach { pausas[conta.servico + "\n" + it.id] = relogio() + 3 * 3_600_000 }; return }
        val nova = Escolha.situacao(motivo)
        if (nova == Situacao.PAGO || nova == Situacao.DESLIGADO) {
            guardar(guardadas.value.map { c -> if (c.servico != conta.servico) c else c.copy(modelos = c.modelos.map { if (it.id == modelo.id) it.copy(situacao = nova, credito = it.credito && conta.servico == "pollinations") else it }) })
        } else {
            // Cada recusa seguida dobra o descanso. Quando o serviço diz a hora de voltar, vale a dele.
            val k = conta.servico + "\n" + modelo.id; val vezes = (recusas[k] ?: 0) + 1; recusas[k] = vezes
            pausas[k] = relogio() + if (espera > 0) espera + 500 else minOf(45_000L shl minOf(vezes - 1, 5), 15 * 60_000L)
        }
    }

    // ---- Varredura: provas com resposta conhecida, para saber quem é melhor em quê antes de o dono perguntar.

    private val boletins = MutableStateFlow<Map<String, Ficha>>(emptyMap())
    val fichas: StateFlow<Map<String, Ficha>> = boletins.asStateFlow()
    private var gastos = HashMap<String, Int>()
    private var catalogos = HashMap<String, Long>()
    private var usado: Pair<String, Funcao>? = null
    private fun chaveDe(c: Conta, m: Modelo) = c.servico + "\n" + m.id

    private fun abrirFichas() {
        val tudo = try { JSONObject(fichario?.ler() ?: return) } catch (_: Exception) { return }
        fun notas(j: JSONObject?) = if (j == null) emptyMap() else Funcao.entries.filter { j.has(it.name) }.associateWith { j.optInt(it.name) }
        val f = tudo.optJSONObject("fichas") ?: JSONObject()
        boletins.value = f.keys().asSequence().associateWith { k -> f.getJSONObject(k).let { Ficha(notas(it.optJSONObject("notas")), it.optInt("ms"), it.optLong("quando"), notas(it.optJSONObject("refeitas")), notas(it.optJSONObject("dificeis"))) } }
        tudo.optJSONObject("gastos")?.let { g -> g.keys().forEach { gastos[it] = g.optInt(it) } }
        tudo.optJSONObject("catalogos")?.let { g -> g.keys().forEach { catalogos[it] = g.optLong(it) } }
    }
    @Synchronized private fun guardarFichas() {
        if (fichario == null) return
        fun notas(m: Map<Funcao, Int>) = JSONObject().also { j -> m.forEach { (k, v) -> j.put(k.name, v) } }
        val f = JSONObject(); boletins.value.forEach { (k, v) -> f.put(k, JSONObject().put("notas", notas(v.notas)).put("ms", v.ms).put("quando", v.quando).put("refeitas", notas(v.refeitas)).put("dificeis", notas(v.dificeis))) }
        fichario.guardar(JSONObject().put("fichas", f).put("gastos", JSONObject().also { g -> gastos.forEach { (k, v) -> g.put(k, v) } }).put("catalogos", JSONObject().also { g -> catalogos.forEach { (k, v) -> g.put(k, v) } }).toString())
    }
    @Synchronized private fun anotarFicha(k: String, muda: (Ficha) -> Ficha) { boletins.value = boletins.value + (k to muda(boletins.value[k] ?: Ficha())) }

    /** A rapidez de verdade, no uso do dia a dia, vale mais que a do teste. */
    private fun medirNoUso(k: String, ms: Int) { anotarFicha(k) { it.copy(ms = if (it.ms == 0) ms else (it.ms * 3 + ms) / 4) } }

    /** O dono pediu outra resposta: quem respondeu perde pontos naquele trabalho. */
    fun refizeram() { val (k, f) = usado ?: return; usado = null; anotarFicha(k) { it.copy(refeitas = it.refeitas + (f to (it.refeitas[f] ?: 0) + 1)) }; guardarFichas() }

    /** O primeiro da fila de cada trabalho: é quem vai responder na próxima mensagem. */
    fun melhores(): Map<Funcao, Pair<Conta, Modelo>> = if (fixo.value.isNotEmpty()) emptyMap() else Funcao.entries.mapNotNull { f -> fila(f.pedido).firstOrNull()?.let { f to it } }.toMap()

    /** Serviços ligados nesta sessão. Um informado pelo dono pode não estar na lista dos conhecidos. */
    private val ligados = ConcurrentHashMap<String, Servico>()
    private fun servicoDe(c: Conta) = ligados[c.servico] ?: Servico.de(c.servico) ?: Servico.pela(c.chave)?.takeIf { it.id == c.servico } ?: Servico.informado(c.endereco, true)
    private fun examinaveis(c: Conta) = c.modelos.filter { it.situacao != Situacao.PAGO && it.situacao != Situacao.OUTRO && (!it.credito || c.usaCredito && c.servico == "pollinations") }
    private fun vencida(c: Conta, m: Modelo, antes: Long) = boletins.value[chaveDe(c, m)].let { f -> f == null || f.quando < antes || f.notas.size < Funcao.entries.size }
    /** Quantos modelos ainda não têm prova em dia, e de quantos. */
    fun progresso(): Pair<Int, Int> { val antes = relogio() - SEMANA; val l = guardadas.value.flatMap { c -> examinaveis(c).map { c to it } }; return l.count { (c, m) -> !vencida(c, m, antes) } to l.size }

    @Synchronized private fun trocarModelos(servico: String, muda: (List<Modelo>) -> List<Modelo>) { guardar(guardadas.value.map { if (it.servico == servico) it.copy(modelos = muda(it.modelos)) else it }) }

    /** Modelo novo no serviço entra na lista; o que saiu do catálogo sai também. */
    private suspend fun renovarCatalogo(c: Conta, s: Servico) {
        if (relogio() - (catalogos[c.servico] ?: 0) < DIA) return
        val ofertas = try { cliente.catalogo(c.endereco, c.chave).distinctBy { it.id } } catch (falha: Falha) { if (falha.motivo == Motivo.SEM_INTERNET) throw falha; return }
        if (ofertas.isEmpty()) return
        trocarModelos(c.servico) { antes ->
            val tinha = antes.associateBy { it.id }
            ofertas.map { o -> val ve = o.ve ?: Escolha.ve(o.id); val conversa = Escolha.conversa(o.id)
                val novo = Modelo(o.id, if (!conversa) Situacao.OUTRO else if (s.gratis(o) || s.credito(o)) Situacao.NAO_TESTADO else Situacao.PAGO, contexto = o.contexto, ve = ve, credito = conversa && s.credito(o))
                // Quem era grátis e passou a cobrar não pode continuar no automático.
                tinha[o.id]?.takeIf { (it.situacao == Situacao.PAGO) == (novo.situacao == Situacao.PAGO) && it.credito == novo.credito || it.credito && it.situacao == Situacao.FUNCIONA && novo.situacao == Situacao.PAGO } ?: novo }
        }
        synchronized(this) { catalogos[c.servico] = relogio() }
    }

    /**
     * Examina quem está sem prova ou com prova velha, do mais promissor para o menos. Cada serviço anda no seu passo, com um
     * teto por dia. Enquanto o dono conversa, espera. Pode ser cancelada a qualquer hora: o que já foi medido fica.
     */
    suspend fun varrer(tudo: Boolean = false, ocupado: () -> Boolean = { false }, passo: Long = 1_200, maximo: Int = Int.MAX_VALUE, andamento: (Int, Int, String) -> Unit = { _, _, _ -> }) {
        val hoje = relogio() / DIA; gastos.keys.filter { !it.endsWith("|$hoje") }.forEach { gastos.remove(it) }
        for (c in guardadas.value) servicoDe(c)?.let { renovarCatalogo(c, it) }
        val antes = if (tudo) relogio() else relogio() - SEMANA
        val alvos = guardadas.value.associateWith { c -> examinaveis(c).filter { vencida(c, it, antes) }.sortedWith(compareBy<Modelo> { it.situacao.ordem }.thenByDescending { Escolha.qualidade(it.id) }) }
        val cada = if (maximo == Int.MAX_VALUE) maximo else maxOf(1, maximo / maxOf(1, alvos.count { it.value.isNotEmpty() }))
        val total = alvos.values.sumOf { minOf(it.size, cada) }; val feitos = java.util.concurrent.atomic.AtomicInteger(); andamento(0, total, "")
        try { coroutineScope { for ((conta, lista) in alvos) launch {
            val teto = servicoDe(conta)?.provasPorDia ?: 60; val conta1 = conta.servico + "|$hoje"; var negados = 0
            for (m in lista.take(cada)) {
                if (negados >= 3) break
                if (synchronized(this@Modelos) { gastos[conta1] ?: 0 } + Funcao.entries.size > teto) break
                andamento(feitos.get(), total, m.nome)
                when (examinar(conta, m, conta1, ocupado, if (passo >= 1_000 && conta.servico == "gemini") maxOf(passo, 7_000) else passo)) { Motivo.LIMITE -> negados++; Motivo.CHAVE -> break; else -> negados = 0 }
                andamento(feitos.incrementAndGet(), total, m.nome); guardarFichas()
            }
        } } } finally { guardarFichas() }
    }

    /** Devolve o que impediu a prova, ou null quando ela terminou. */
    private suspend fun examinar(conta: Conta, m: Modelo, gasto: String, ocupado: () -> Boolean, passo: Long): Motivo? {
        val notas = HashMap<Funcao, Int>(); val dificeis = HashMap<Funcao, Int>(); val tempos = ArrayList<Int>(); val semente = relogio() / DIA
        // Limite e serviço cheio passam: não mudam o que já se sabe de um modelo que funciona.
        fun sair(f: Falha): Motivo {
            anotar(conta, m, f.motivo, f.espera); val nova = if (m.credito && f.motivo == Motivo.SEM_SALDO) Situacao.LIMITE else Escolha.situacao(f.motivo)
            if (m.situacao != Situacao.FUNCIONA || !nova.serve) trocarModelos(conta.servico) { l -> l.map { if (it.id == m.id) it.copy(situacao = nova) else it } }
            return f.motivo
        }
        /** Null quando a prova não aconteceu: a falha volta em {@code recusa}. */
        var recusa: Falha? = null
        suspend fun fazer(q: Questao): Int? {
            for (vez in 0..2) {
                while (ocupado()) delay(1_500)
                val inicio = relogio(); var comecou = 0L
                synchronized(this) { gastos[gasto] = (gastos[gasto] ?: 0) + 1 }
                val r = try { withTimeoutOrNull(90_000) { cliente.conversar(conta.endereco, conta.chave, m.id, listOf(Fala("system", q.sistema), Fala("user", q.pergunta)), 4_000) { if (comecou == 0L) comecou = relogio() } } }
                    catch (caiu: Cliente.Interrompida) { caiu.parte }
                    catch (falha: Falha) {
                        if (falha.motivo == Motivo.SEM_INTERNET) throw falha
                        // O limite por minuto volta logo: esperar é melhor que dar o modelo por perdido.
                        if (vez < 2 && passo >= 1_000 && falha.motivo == Motivo.LIMITE && falha.espera <= 65_000) { delay(if (falha.espera > 0) falha.espera + 800 else 20_000); continue }
                        if (vez < 1 && passo >= 1_000 && falha.motivo == Motivo.SOBRECARGA) { delay(6_000); continue }
                        // Uma resposta vazia é uma prova ruim; uma recusa é não ter feito a prova.
                        if (falha.motivo == Motivo.VAZIO || falha.motivo == Motivo.DEMOROU) null else { recusa = falha; return null }
                    }
                if (comecou > 0) tempos += (comecou - inicio).toInt()
                delay(passo)
                return if (r == null || r == Cliente.PENSOU) 0 else q.corrigir(r)
            }
            return 0
        }
        for (f in Funcao.entries) { notas[f] = fazer(Exame.questao(f, semente)) ?: return sair(recusa!!) }
        for (f in Funcao.entries) if (notas.getValue(f) >= 80) { val q = Exame.dificil(f, semente) ?: continue; dificeis[f] = fazer(q) ?: break }
        val ms = tempos.sorted().getOrNull(tempos.size / 2) ?: 0
        // Prova nova, folha limpa: as respostas refeitas de antes perdem metade do peso.
        anotarFicha(chaveDe(conta, m)) { Ficha(notas, if (ms > 0) ms else it.ms, relogio(), it.refeitas.mapValues { (_, n) -> n / 2 }.filterValues { n -> n > 0 }, dificeis) }
        trocarModelos(conta.servico) { l -> l.map { if (it.id == m.id) it.copy(situacao = if (tempos.isEmpty()) Situacao.FALHOU else Situacao.FUNCIONA, ms = if (ms > 0) ms else it.ms) else it } }
        return null
    }

    data class Resposta(val texto: String, val modelo: String, val inteira: Boolean)

    /**
     * Tenta um modelo por vez até alguém responder. Só troca quando nenhuma palavra foi escrita, para não misturar dois modelos.
     * {@code trocou} avisa quando a vez passa para outro.
     */
    suspend fun responder(falas: List<Fala>, tipo: Pedido, trocou: (String) -> Unit, comImagem: Boolean = false, ritmo: Ritmo = Ritmo.MEDIO, esperando: (Int) -> Unit = {}, usando: (String) -> Unit = {}, aoReceber: suspend (String) -> Unit): Resposta {
        var ultima: Falha? = null
        val semChave = HashSet<String>()
        val dentro = !comImagem && fixo.value.startsWith(CELULAR + "\n")
        if (dentro) doCelular(falas, aoReceber)?.let { return it }
        var tentativas = 0
        for ((conta, modelo) in fila(tipo, comImagem, ritmo)) {
            if (conta.servico in semChave) continue
            if (++tentativas > 8) break
            if (tentativas > 1) trocou(modelo.nome)
            usando(modelo.nome)
            // Um modelo que o dono escolheu merece paciência: o limite por minuto e o serviço cheio passam em segundos.
            val chances = if (fixo.value.isNotEmpty()) 3 else 1; var vez = 0; var escreveu = false
            while (++vez <= chances) try {
                val inicio = relogio(); var comecou = 0L
                val texto = cliente.conversar(conta.endereco, conta.chave, modelo.id, falas, 0, ritmo) { parte -> if (comecou == 0L) comecou = relogio(); escreveu = true; aoReceber(parte) }
                val ms = if (comecou > 0) (comecou - inicio).toInt() else 0
                usado = chaveDe(conta, modelo) to Funcao.de(tipo); if (ms > 0 && ritmo != Ritmo.LONGO) medirNoUso(chaveDe(conta, modelo), ms); respondeu(conta, modelo, ms)
                return Resposta(texto, modelo.nome, true)
            } catch (parte: Cliente.Interrompida) { return Resposta(parte.parte, modelo.nome, false)
            } catch (falha: Falha) {
                ultima = falha
                val passa = when (falha.motivo) { Motivo.LIMITE -> if (falha.espera in 1..65_000) falha.espera + 700 else if (falha.espera == 0L) PACIENCIA * vez else 0; Motivo.SOBRECARGA, Motivo.VAZIO, Motivo.CAIU -> PACIENCIA * vez / 2; else -> 0 }
                if (vez < chances && passa > 0 && !escreveu && paciente) { var falta = passa; while (falta > 0) { esperando((falta / 1000 + 1).toInt()); val n = minOf(falta, 1_000L); delay(n); falta -= n }; continue }
                anotar(conta, modelo, falha.motivo, falha.espera)
                if (falha.motivo == Motivo.CHAVE) semChave += conta.servico
                break
            }
            if (ultima?.motivo?.outroPodeTentar == false) break
        }
        // Sem internet, ou com todos os grátis esgotados, o modelo do celular assume.
        if (!comImagem && fixo.value.isEmpty()) local?.prontos()?.firstOrNull()?.let { trocou(local.nome(it)) }
        if (!comImagem && fixo.value.isEmpty()) doCelular(falas, aoReceber)?.let { return it }
        val fim = ultima
        if (fim != null && !fim.motivo.outroPodeTentar) throw fim
        if (comImagem && tentativas == 0) throw Falha(Motivo.SEM_VISAO)
        throw if (fixo.value.isNotEmpty() && fim != null) fim else Falha(Motivo.NENHUM, fim?.motivo?.name.orEmpty())
    }
    /** Os testes não esperam de verdade. */
    internal var paciente = true

    /**
     * A mesma pergunta para até três modelos de serviços diferentes, ao mesmo tempo. Cada um erra de um jeito, e juntar as
     * respostas corrige boa parte. Vazio quando não há dois serviços livres ou o dono fixou um modelo.
     */
    suspend fun conselho(falas: List<Fala>, tipo: Pedido): List<Resposta> {
        if (fixo.value.isNotEmpty()) return emptyList()
        val quais = fila(tipo, ritmo = Ritmo.LONGO).filter { it.second.situacao == Situacao.FUNCIONA }.distinctBy { it.first.servico }.take(3)
        if (quais.size < 2) return emptyList()
        return coroutineScope {
            quais.map { (conta, modelo) -> async {
                try { withTimeoutOrNull(75_000) { Resposta(cliente.conversar(conta.endereco, conta.chave, modelo.id, falas, 0, Ritmo.LONGO), modelo.nome, true) } }
                catch (_: Cliente.Interrompida) { null } catch (falha: Falha) { anotar(conta, modelo, falha.motivo, falha.espera); null }
            } }.awaitAll().filterNotNull()
        }
    }

    /** Pesquisa na internet com o serviço da Groq que já faz isso sozinho. Null quando não há chave ou ele não trouxe nada. */
    suspend fun pesquisar(busca: String): Achados? {
        val conta = guardadas.value.firstOrNull { it.servico == "groq" || it.servico == "prova" } ?: return null
        if ((pausas[conta.servico + "\npesquisar"] ?: 0) > relogio()) return null
        try {
            val r = cliente.inteiro(conta.endereco, conta.chave, JSONObject().put("model", "groq/compound-mini").put("messages", JSONArray()
                .put(JSONObject().put("role", "user").put("content", "Pesquise na web e responda em português, com datas e números exatos: $busca"))))
            val fala = r.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message") ?: return null
            val usadas = fala.optJSONArray("executed_tools") ?: return null
            val fontes = (0 until usadas.length()).flatMap { i -> usadas.optJSONObject(i)?.optJSONObject("search_results")?.optJSONArray("results")?.let { l -> (0 until l.length()).mapNotNull { l.optJSONObject(it) } }.orEmpty() }.filter { it.optString("url").startsWith("http") }.distinctBy { it.optString("url") }
            // Sem fonte nenhuma, ele respondeu de cabeça. Isso não é pesquisa.
            if (fontes.isEmpty()) return null
            return Achados("Resumo da pesquisa: " + fala.optString("content").take(6_000) + "\n\n" + fontes.take(6).joinToString("\n") { "- ${it.optString("title")} (${it.optString("url")}): ${it.optString("content").take(500)}" },
                fontes.take(4).map { Anexo(Tipo.FONTE, it.optString("title").ifBlank { it.optString("url") }, it.optString("url")) })
        } catch (falha: Falha) { if (falha.motivo != Motivo.SEM_INTERNET) pausas[conta.servico + "\npesquisar"] = relogio() + 5 * 60_000; return null }
    }

    /** Contas que transformam voz em texto de graça, da melhor para a pior. */
    fun ouvintes(): List<Conta> {
        val agora = relogio()
        return OUVINTES.keys.mapNotNull { id -> guardadas.value.firstOrNull { it.servico == id } }.filter { (pausas[it.servico + "\nouvir"] ?: 0) < agora }
    }

    /** Quem vai entender a próxima fala, ou null quando só resta o reconhecimento do Android. */
    fun quemOuve(): String? = if (ouvido?.pronto() == true && ouvido.preferido()) "no celular" else ouvintes().firstOrNull()?.nome ?: if (ouvido?.pronto() == true) "no celular" else null

    /** Nomes e pedidos do dono, para quem transcreve não trocar por palavras parecidas. */
    var dica: () -> String = { "" }

    suspend fun transcrever(wav: ByteArray, comDica: Boolean = true, trocou: (String) -> Unit): String {
        var ultima: Falha? = null
        if (ouvido?.pronto() == true && ouvido.preferido()) return Escolha.semInvencao(ouvido.transcrever(wav))
        for ((i, conta) in ouvintes().withIndex()) {
            if (i > 0) trocou(conta.nome)
            try { return ouvirCom(conta, wav, comDica) } catch (falha: Falha) {
                ultima = falha
                if (falha.motivo == Motivo.SEM_INTERNET) { if (ouvido?.pronto() == true) { trocou("no celular"); return Escolha.semInvencao(ouvido.transcrever(wav)) }; throw falha }
            }
            pausas[conta.servico + "\nouvir"] = relogio() + maxOf(60_000L, ultima.espera)
        }
        if (ouvido?.pronto() == true) { trocou("no celular"); return Escolha.semInvencao(ouvido.transcrever(wav)) }
        throw ultima ?: Falha(Motivo.NENHUM, "ninguém transcreve")
    }

    private suspend fun ouvirCom(conta: Conta, wav: ByteArray, comDica: Boolean): String {
        val nomes = OUVINTES.getValue(conta.servico).ifEmpty { conta.modelos.filter { it.situacao.serve && "gemini" in it.id && "flash" in it.id && Escolha.conversa(it.id) }.sortedByDescending { Escolha.nota(Pedido.CONVERSA, it) }.map { it.id }.take(2) }
        val ajuda = if (comDica) dica() else ""; var ultima: Falha? = null
        for (nome in nomes) try {
            val texto = if (conta.servico != "gemini") cliente.transcrever(conta.endereco, conta.chave, nome, wav, ajuda) else {
                val partes = JSONArray().put(JSONObject().put("type", "text").put("text", "Transcreva exatamente o que a pessoa fala neste áudio, em português do Brasil." + (if (ajuda.isEmpty()) "" else " Podem aparecer: $ajuda.") + " Responda só com a transcrição, sem comentar. Se não houver fala, responda só: [silêncio]"))
                    .put(JSONObject().put("type", "input_audio").put("input_audio", JSONObject().put("data", java.util.Base64.getEncoder().encodeToString(wav)).put("format", "wav")))
                cliente.conversar(conta.endereco, conta.chave, nome, listOf(Fala("user", "", partes)), 0, Ritmo.RAPIDO)
            }
            return Escolha.semInvencao(texto).let { if (ajuda.isNotEmpty() && it.length > 40 && it.trim('.', ' ') in ajuda) "" else it }
        } catch (caiu: Cliente.Interrompida) { ultima = Falha(Motivo.CAIU)
        } catch (falha: Falha) { ultima = falha; if (falha.motivo == Motivo.SEM_INTERNET || falha.motivo == Motivo.CHAVE) throw falha }
        throw ultima ?: Falha(Motivo.NENHUM, "ninguém transcreve")
    }

    /** A mesma fala entendida por dois serviços. O segundo só entra se responder logo; vazio quando não há outro ou ele concorda. */
    suspend fun ouvirDuas(wav: ByteArray): Pair<String, String> = coroutineScope {
        val outra = ouvintes().getOrNull(1)?.takeIf { ouvido?.preferido() != true }?.let { c -> async { try { ouvirCom(c, wav, true) } catch (_: Falha) { "" } } }
        val uma = transcrever(wav) {}
        val b = outra?.let { withTimeoutOrNull(2_500) { it.await() } }.orEmpty(); outra?.cancel()
        fun liso(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
        uma to if (liso(b) == liso(uma)) "" else b
    }

    private companion object {
        const val CELULAR = "celular"
        private const val PACIENCIA = 8_000L
        private const val DIA = 86_400_000L
        private const val SEMANA = 7 * DIA
        val OUVINTES = mapOf("prova" to listOf("ouvinte"), "groq" to listOf("whisper-large-v3", "whisper-large-v3-turbo"), "gemini" to emptyList(), "mistral" to listOf("voxtral-mini-latest"))
    }
}
