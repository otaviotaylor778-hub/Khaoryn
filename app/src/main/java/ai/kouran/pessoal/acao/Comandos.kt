package ai.kouran.pessoal.acao

import ai.kouran.pessoal.conversa.Entender

/** Tudo que se liga e desliga no app, com os nomes que o dono pode usar. A mesma lista serve à voz, à conversa e à tela. */
enum class Chave(val nome: String, val detalhe: String, internal val fala: String) {
    FLUTUANTE("Núcleo flutuante", "Aparecer por cima dos outros apps", "nucleo flutuante|bolinha flutuante|flutuar|aparecer por cima"),
    TRACINHO("Tracinho na beirada", "Como o do Game Turbo", "tracinho|traco|risquinho"),
    COMIGO("Vir comigo ao sair do app", "Fecha o app e ele continua na tela", "vir comigo|venha comigo|me acompanh\\w+|me segu\\w+|ficar comigo"),
    BALAO("Balão de fala", "O texto ao lado do núcleo quando a janela está fechada", "balao|baloes|baloezinhos|texto do lado|mensagem do lado"),
    AVISO("Notificação de resposta", "Como a mensagem de um contato", "notificac\\w+ (?:de |das |da sua |das suas )?respostas?|notificac\\w+ do khaoryn|suas notificac\\w+"),
    SO_CHAMAR("Só aparecer quando eu chamar", "Fora isso, ele não fica na tela", "so aparecer quando (?:eu )?chamar|aparecer so quando"),
    NOME("Ouvir o meu nome", "Atender quando você disser Khaoryn", "ouvir (?:o )?(?:seu |meu )?nome|escuta (?:do|pelo) nome|ativacao (?:por|de) voz|escuta ativa|ficar (?:me )?(?:ouvindo|escutando)"),
    APAGADA("Ouvir com a tela apagada", "Gasta mais bateria", "(?:ouvir|escutar|escuta) com (?:a )?tela (?:apagada|desligada|bloqueada)"),
    FALA("Responder em voz alta", "Ler toda resposta", "voz alta|(?:falar|ler) (?:as |suas )?respostas|resposta (?:por|em) voz|sua voz"),
    DIRETO("Obedecer na hora", "Sem confirmar o que dá para desfazer", "obedecer na hora|sem confirmar|fazer direto|confirmac\\w+"),
    FUNDO("Pensar a fundo", "Ouvir mais de um modelo no que é difícil", "pensar a fundo|pensamento profundo|raciocinio profundo|conselho"),
    MEMORIA("Memória", "Lembrar do que você conta", "memoria|lembrar de mim"),
    MOVIMENTO("Núcleo em movimento", "Desligado, ele fica parado", "movimento|animac\\w+|se mexer"),
    CONTAR("Contar mensagens que chegam", "Ele diz quem mandou e o quê", "contar (?:as )?mensagens|avisar (?:das|de) mensagens|ler mensagens que chegam"),
}

/** O que o dono manda fazer com um agente que está na tela. */
enum class NoAgente { QUIETO, SOLTO, MINIMIZAR, ABRIR, SAIR }

/** Ordens que não precisam da inteligência. Sem Android, para ser testado à parte. */
object Comandos {
    private fun liso(t: String) = Celular.simples(t).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    private const val INICIO = "^(?:(?:khaoryn|por favor|agora|pode|voce|vc|quero que|quero|eu|ai|entao|mano|ei|voce pode|da pra) )*"
    private val LIGA = Regex(INICIO + "(?:lig\\w*|ativ\\w*|habilit\\w*|volt[ae]r? (?:com|a)|mostr\\w*|deix[ae]r? ligad[oa])\\b")
    private val DESLIGA = Regex(INICIO + "(?:deslig\\w*|desativ\\w*|desabilit\\w*|tir[ae]r?|remov\\w*|escond\\w*|par[ae]r? (?:com|de)|nao (?:mostr\\w*|quero)|sem)\\b")

    /** "Desativa o balão", "liga a memória". Null quando a frase é outra coisa. */
    fun chave(texto: String): Pair<Chave, Boolean>? {
        val t = liso(texto); if (t.length > 90 || texto.trim().endsWith("?")) return null
        val desliga = DESLIGA.find(t); val liga = if (desliga == null) LIGA.find(t) else null; val m = desliga ?: liga ?: return null
        val resto = t.substring(m.range.last + 1).replace(Regex("^(?: (?:o|a|os|as|essa?s?|esse|de|do|da|seu|sua|modo|opcao|funcao))+ "), " ").replace(Regex("(?: (?:por favor|agora|ai|pra mim|do khaoryn|de vez|de novo|do lado|de fala))+$"), "").trim()
        val c = Chave.entries.firstOrNull { Regex("^(?:${it.fala})$").matches(resto) } ?: return null
        return c to (desliga == null)
    }
    /** O nome que a inteligência escreveu na ferramenta. */
    fun achar(nome: String): Chave? { val t = liso(nome.replace('_', ' ')); return Chave.entries.firstOrNull { liso(it.nome) == t || Regex("\\b(?:${it.fala})\\b").containsMatchIn(t) } }

    private val ACOES = listOf(
        NoAgente.QUIETO to Regex("\\b(?:fi[cq]\\w*|fique) (?:bem |mais )?(?:quiet\\w*|parad\\w*|calad\\w*|mud[oa])|\\b(?:sosseg\\w*|aquiet\\w*|cal[ae]\\w* (?:a )?boca|(?:se )?cal[ae]r?|silencio|par[ae]r? (?:de )?(?:se )?(?:falar|mexer|mover|pular))\\b"),
        NoAgente.SOLTO to Regex("\\b(?:(?:pode|volt[ae]r? a) (?:se )?(?:mexer|mover|falar)|se solt\\w+)\\b"),
        NoAgente.MINIMIZAR to Regex("\\b(?:minimiz\\w*|vir[ae]r? (?:um )?icone|fi[cq]\\w* (?:so |em |no )?(?:formato de )?icone|so o nucleo|encolh\\w*)\\b"),
        NoAgente.SAIR to Regex("\\b(?:fech\\w*|ir embora|vai embora|embora|sum[ai]\\w*|some|sai[ar]?|saia|dispens\\w*|tir[ae]r?|mand[ae]r? embora|ja chega)\\b"),
        NoAgente.ABRIR to Regex("\\b(?:abr[aei]r? a janela|maximiz\\w*|volt[ae]r? (?:pra|para) (?:a )?janela|aparec\\w*)\\b"),
    )
    /**
     * "Fica quieto, pesquisador", "manda o pesquisador ficar quieto", "fecha o pesquisador". {@code sozinho} é o agente que está ouvindo direto:
     * para ele, o nome não precisa ser dito. Só vale quando a frase inteira é a ordem.
     */
    fun agente(texto: String, nomes: List<String>, sozinho: String? = null): Pair<String, NoAgente>? {
        val t = liso(texto); val p = t.split(' '); if (p.size > 16 || texto.trim().endsWith("?")) return null
        val quem = nomes.firstOrNull { n -> val d = liso(n).split(' ').first(); p.any { it == d || it.length > 5 && Entender.perto(it, d) != null } } ?: sozinho ?: return null
        val acao = ACOES.firstOrNull { it.second.containsMatchIn(t) } ?: return null
        // O que sobra, sem o nome, a ordem e as palavras de ligação, diz se havia outro pedido junto.
        val d = liso(quem).split(' ').first()
        val sobra = acao.second.replace(t, " ").split(' ').filter { it.isNotBlank() && it != d && Entender.perto(it, d) == null && it !in LIGACAO && !acao.second.containsMatchIn(it) }
        return if (sobra.size <= 1) quem to acao.first else null
    }
    private val LIGACAO = setOf("o", "a", "os", "as", "e", "pra", "para", "pro", "de", "do", "da", "dele", "dela", "manda", "mande", "mandar", "fala", "fale", "diz", "diga", "pede", "peca", "faz", "faca", "fazer", "deixa", "deixe", "khaoryn", "agente", "janela", "por", "favor", "agora", "ai", "aqui", "pode", "voce", "vc", "ele", "ela", "que", "fique", "ficar", "ja", "ta", "bom", "ok", "no", "na", "tela", "um", "pouco", "so", "se", "mano", "ei", "entao", "com", "esse", "essa", "chega", "quero", "vai", "ir")

    private val SAIR_DO_APP = Regex("\\b(?:fechar|sair|minimizar|sair d[oe]|largar|fecho|saio|minimizo)\\b(?: (?:d?o|do seu|deste|desse|n?esse|n?este|a|da))* ?(?:app|aplicativo|tela|aqui|khaoryn|chat)?")
    /** "Quando eu fechar o app, venha comigo em formato de ícone." Devolve a forma pedida, ou o ícone. */
    fun virComigo(texto: String): Corpinho? {
        val t = liso(texto); if (!SAIR_DO_APP.containsMatchIn(t) || !Regex("\\b(?:quando|sempre|toda vez|se|assim que|ao)\\b").containsMatchIn(t)) return null
        if (!Regex("\\b(?:venh\\w*|vem|vir|fi[cq]\\w*|fique|continu\\w*|apare\\w*|me acompanh\\w*|me sig\\w*|me segu\\w*|vire|vira)\\b").containsMatchIn(t) || Regex("\\bnao (?:venh|vem|fi[cq]|apare|continu)").containsMatchIn(t)) return null
        if (Regex("\\b(?:whatsapp|youtube|tiktok|instagram|chrome|jogo)\\b").containsMatchIn(t)) return null
        return if (Regex("\\b(?:traco|tracinho|risquinho|game turbo)\\b").containsMatchIn(t)) Corpinho.TRACINHO else if (Regex("\\bjanela\\b").containsMatchIn(t)) Corpinho.JANELA else Corpinho.ICONE
    }
}
