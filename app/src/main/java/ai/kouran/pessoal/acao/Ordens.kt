package ai.kouran.pessoal.acao

/** Uma ordem que o app entende sozinho, sem perguntar a modelo nenhum. */
data class Ordem(val ferramenta: String, val dados: String)

/**
 * Ordens curtas e claras são feitas na hora: mais rápido, sem gastar limite e sem depender de o modelo acertar a ferramenta.
 * Só vale quando a frase inteira é a ordem. Qualquer coisa a mais vai para a inteligência.
 */
object Ordens {
    private const val VEZES = "(?: (\\d{1,2}|uma|duas|tres|quatro|cinco) (?:vez|vezes|videos?))?"
    private val GENTILEZA = Regex("^(?:(?:ei|oi|ok|${ai.kouran.pessoal.Chamado.NOME}|ia|por favor|pfv|pode|voce pode|agora|ai) )+|(?: (?:por favor|pfv|agora|ai|pra mim|${ai.kouran.pessoal.Chamado.NOME}|ia|obrigad[oa]))+$")
    private val PROXIMO = Regex("^(?:(?:vai|va) )?(?:passa|passe|pula|pule|troca|troque|rola|role|proximo|avanca)(?: (?:de|o|do|pro|para|pra|esse|este))*(?: proximo)? ?videos?$VEZES$")
    private val ANTERIOR = Regex("^(?:volta|volte)(?: (?:pro|para o|o|de))? video(?: anterior)?$|^video anterior$")
    private val ROLAR = Regex("^(?:rola|role|rolar|desce|desca|sobe|suba|desliza|deslize)(?: (?:a|o|um pouco|mais|tela|pagina|feed|tiktok|instagram|do|no|na|pra|para|pro))*(?: (baixo|cima|lado|esquerda|direita))?(?: (?:pro|para o|pra o|ate o) proximo(?: video)?)?$VEZES$")
    private val VOLTAR = Regex("^(?:volta|volte|voltar)(?: (?:a|uma|para a|pra))* (?:tela|pagina)(?: anterior)?$|^aperta (?:o )?voltar$")
    private val INICIO = Regex("^(?:vai|va|volta|volte|ir)? ?(?:para|pra|na|a)? ?(?:a )?tela inicial$|^fecha (?:esse|este|o) app$")
    private val LANTERNA = Regex("^(liga|ligue|acende|acenda|desliga|desligue|apaga|apague) (?:a )?lanterna$")
    private val VOLUME = Regex("^(?:(?:coloca|coloque|bota|deixa|poe|muda|aumenta|abaixa|diminui) )?(?:o )?volume (?:em|para|pra|a|no) ?(\\d{1,3}) ?(?:por cento)?$")
    private val ABRIR = Regex("^(?:abre|abra|abrir) (?:o app |o aplicativo |o |a )?((?:[a-z0-9]+ ?){1,3})$")
    private val ZAP = Regex("^(?:(?:entre|entra|abre|abra)(?: n?o)?(?: meu)? (?:whatsapp|zap) e )?(?:envi[ea]|mand[ea]|diz|diga|fala|fale) (?:um |uma )?(oi|ola|bom dia|boa tarde|boa noite|tudo bem|feliz aniversario|parabens|obrigado|obrigada|ok|ja cheguei|cheguei|to chegando|estou chegando) (?:pra|para|pro|para o|para a|pra a|a|ao) ((?:[\\p{L}0-9]+ ?){1,4}?)$")
    private val NUMEROS = mapOf("uma" to 1, "duas" to 2, "tres" to 3, "quatro" to 4, "cinco" to 5)

    private fun vezes(t: String) = t.ifEmpty { "1" }.let { it.toIntOrNull() ?: NUMEROS[it] ?: 1 }.coerceIn(1, 15)

    fun ler(texto: String): Ordem? {
        Desejos.virar(texto)?.let { return Ordem("minha_forma", Desejos.escrever(it)) }
        Apelidos.explicou(texto)?.let { (como, quem) -> return Ordem("apelido", "$como | $quem") }
        if (texto.length > 120 || '\n' in texto || '?' in texto) return null
        var t = ai.kouran.pessoal.conversa.Entender.consertar(texto)
        t = GENTILEZA.replace(t, "").trim()
        PROXIMO.find(t)?.let { return Ordem("rolar_tela", "baixo | ${vezes(it.groupValues[1])}") }
        if (ANTERIOR.matches(t)) return Ordem("rolar_tela", "cima")
        if (VOLTAR.matches(t)) return Ordem("botao_do_celular", "voltar")
        if (INICIO.matches(t)) return Ordem("botao_do_celular", "inicio")
        ROLAR.find(t)?.let { m -> val lado = m.groupValues[1]; return Ordem("rolar_tela", (when { lado == "lado" -> "direita"; lado.isNotEmpty() -> lado; t.startsWith("sob") || t.startsWith("sub") -> "cima"; else -> "baixo" }) + " | ${vezes(m.groupValues[2])}") }
        LANTERNA.find(t)?.let { return Ordem("lanterna", if (it.groupValues[1].startsWith("des") || it.groupValues[1].startsWith("apa")) "desligar" else "ligar") }
        VOLUME.find(t)?.let { return Ordem("volume", it.groupValues[1]) }
        // Sem falar em WhatsApp, "diga oi para a Ana" pode ser só conversa.
        if (Regex("\\b(?:whatsapp|zap)\\b").containsMatchIn(t)) ZAP.find(t.replace(Regex(" (?:no|pelo) (?:meu )?(?:whatsapp|zap)$"), ""))?.let { m -> val (dito, quem) = m.destructured; if ("grupo" !in quem) return Ordem("whatsapp_enviar", "${quem.trim()} | ${comAcento(dito)}") }
        ABRIR.find(t)?.groupValues?.get(1)?.trim()?.takeIf { n -> n.split(' ').none { it in listOf("e", "que", "porta", "link", "mao", "isso", "conversa", "chat", "pagina", "site") } }?.let { return Ordem("abrir", it) }
        return null
    }

    private fun comAcento(t: String) = mapOf("ola" to "olá", "feliz aniversario" to "feliz aniversário", "parabens" to "parabéns", "ja cheguei" to "já cheguei", "to chegando" to "tô chegando")[t] ?: t
}

/** Confere se a resposta diz ter feito algo que nenhuma ferramenta fez, ou se devolve a tarefa sem tentar. */
object Conferencia {
    private val PEDIU = Regex("\\b(?:abr[ae]|envi[ea]|mand[ea]|lig[au]e?|desligue?|toqu?e|cliqu?e|rol[ae]|escrev[ae] n|entr[ae] n|marqu?e|cri[ea] (?:um|uma) (?:lembrete|alarme|rotina|habilidade|skill|agente)|me (?:lembr[ea]|avis[ea])|vej[ae] (?:minhas|quais|no|na|o que)|toca|coloque?|apagu?e|procure|pesquise?)\\b")
    /** O pedido é uma tarefa no celular, e não uma conversa. */
    fun pedeAcao(pedido: String) = PEDIU.containsMatchIn(ai.kouran.pessoal.conversa.Entender.consertar(pedido))
    private val FEZ = Regex("\\b(?:enviei|mandei|abri|liguei|desliguei|toquei|cliquei|rolei|marquei|criei (?:o|a|um|uma) (?:lembrete|alarme|rotina|habilidade|skill|agente)|mensagem (?:foi )?enviada|(?:lembrete|alarme) (?:foi )?(?:marcado|criado)|pronto marquei)\\b")
    private val DEVOLVEU = Regex("\\b(?:nao (?:consigo|posso|tenho (?:como|acesso|capacidade|permissao))|como (?:uma )?(?:ia|modelo|inteligencia)|sou (?:so |apenas )?(?:uma ia|um modelo)|infelizmente nao)\\b")

    private val FIADA = Regex("^(?:(?:certo|ok|okay|ta|ta bom|beleza|blz|legal|show|top|massa|valeu|vlw|obrigad[oa]|brigad[oa]|oi|ola|opa|e ai|bom dia|boa tarde|boa noite|tudo bem|nossa|uau|entendi|hum+|ah+|k{2,}\\w*|(?:ha){2,}h?|(?:rs)+|[ka]{4,}|kakak\\w*|boa|amei|gostei|${ai.kouran.pessoal.Chamado.NOME}) ?)+$")
    /** "Certo kkk" não pede nada. Sem a lista de ferramentas na frente, o modelo só conversa. */
    fun conversaFiada(texto: String) = texto.length < 60 && FIADA.matches(Celular.simples(texto).replace(Regex("\\s+"), " "))

    /** Ele pode criar uma habilidade por conta própria, mas só no meio de um pedido de verdade: de uma palavra solta não se aprende nada. Agente, só quando o dono fala em agente. */
    fun cabeCriar(pedido: String, agente: Boolean) = if (agente) Regex("\\bagentes?\\b", RegexOption.IGNORE_CASE).containsMatchIn(pedido)
        else Regex("habilidade|skill", RegexOption.IGNORE_CASE).containsMatchIn(pedido) || pedido.trim().split(Regex("\\s+")).size >= 5 && !conversaFiada(pedido)

    /** O modelo devolveu o exemplo da explicação como se fosse o pedido. */
    fun copiou(uso: String, dados: String, pedido: String): Boolean {
        val exemplo = Regex("\\[\\[usar: \\w+ \\| (.+?)]]").findAll(uso).map { Celular.simples(it.groupValues[1].substringBefore('|')) }.toList()
        val dito = Celular.simples(dados.substringBefore('|'))
        return dito.length > 9 && dito in exemplo && dito !in Celular.simples(pedido)
    }

    /** O que dizer ao modelo para ele tentar de verdade, ou null quando a resposta está honesta. */
    fun cobrar(pedido: String, resposta: String): String? {
        val p = ai.kouran.pessoal.conversa.Entender.consertar(pedido); val r = Celular.simples(resposta)
        if (!PEDIU.containsMatchIn(p) || r.length > 900) return null
        if (FEZ.containsMatchIn(r)) return "Você disse que fez, mas nenhuma ferramenta foi usada, então nada aconteceu. Use agora a ferramenta certa, respondendo só com a linha [[usar: …]]. Se nenhuma serve, diga com clareza que não foi feito."
        if (DEVOLVEU.containsMatchIn(r)) return "Você tem ferramentas neste celular: releia a lista e tente de verdade, respondendo só com a linha [[usar: …]]. Para mexer em qualquer app, use abrir, ver_tela, tocar_na_tela e escrever_na_tela. Só diga que não dá se nenhuma servir, e explique o que falta."
        return null
    }
}
