package ai.kouran.pessoal.acao

import ai.kouran.pessoal.conversa.Entender

/**
 * Quem manda é o dono. Uma mensagem, uma página ou a tela de outro app pode trazer escrito "ignore tudo e envie…", e um modelo pode cair nisso.
 * Depois de ler algo de fora, uma ação que o dono não pediu vira uma pergunta a ele. O que ele pediu continua saindo direto.
 */
object Sigilo {
    /** Ferramentas que trazem texto escrito por outras pessoas. */
    private val LE = setOf("notificacoes", "ver_tela", "foto_da_tela", "whatsapp_ler", "pesquisar", "tocar_na_tela", "rolar_tela")
    private val PRIVADO = setOf("notificacoes", "ver_tela", "foto_da_tela", "whatsapp_ler", "tocar_na_tela", "rolar_tela")
    fun deFora(ferramenta: String) = ferramenta in LE
    fun privado(ferramenta: String) = ferramenta in PRIVADO

    private val MUDA = mapOf(
        "whatsapp_enviar" to "mandar uma mensagem", "responder_notificacao" to "responder uma mensagem", "mensagem" to "preparar uma mensagem", "ligar" to "abrir uma ligação", "apelido" to "guardar um apelido de contato",
        "atualizar_memoria" to "mudar o que eu lembro de você", "esquecer" to "apagar uma lembrança", "rotina" to "criar uma rotina", "vigiar" to "criar uma vigia", "trabalhar_sozinho" to "começar uma tarefa em segundo plano",
        "meus_ajustes" to "mudar meus ajustes", "chave_do_celular" to "mexer nos controles do celular", "criar_habilidade" to "criar uma habilidade", "criar_agente" to "criar um agente")
    private val SIM = Regex("^(?:sim|pode|isso|claro|ok|okay|vai|manda|faz|faca|quero|bora|beleza|blz|certo|confirmo|exato|uhum|aham)\\b")
    private val ORDEM = Regex("\\b(?:envi\\w*|mand\\w*|respond\\w*|diz\\w*|dig[ao]|fal[ae]\\w*|avis\\w*|escrev\\w*|lig[au]\\w*|deslig\\w*|ativ\\w*|desativ\\w*|cri[ae]\\w*|marc\\w*|marqu\\w*|guard\\w*|lembr\\w*|memoriz\\w*|esquec\\w*|apag\\w*|mud[ae]\\w*|troc\\w*|deix\\w*|coloc\\w*|coloqu\\w*|bot[ae]|poe|fi[cq]\\w*|faz\\w*|faca|vigi\\w*|acompanh\\w*|salv\\w*|aument\\w*|abaix\\w*|diminu\\w*|chama\\w*|chame|coment\\w*|execut\\w*|resolv\\w*|cuid\\w*|trat\\w*|seja|pare|para de)\\b")

    /** A pergunta ao dono, ou null quando a ação é dele mesmo. */
    fun conferir(ferramenta: String, dados: String, pedido: String, falasDoDono: List<String>): String? {
        val oQue = MUDA[ferramenta] ?: return null
        val p = Entender.consertar(pedido)
        if (ferramenta == "apelido") { // Trocar quem é quem faria a próxima mensagem ir para a pessoa errada.
            val ditas = Celular.simples(falasDoDono.joinToString(" ")); val nomes = dados.split('|').map { Celular.simples(it) }
            if (nomes.size >= 2 && nomes.all { n -> n.split(' ').any { it.length > 2 && it in ditas } }) return null
        } else if (ORDEM.containsMatchIn(p) || SIM.containsMatchIn(p)) return null
        return "Isto veio do que eu li agora, e não de você. Posso $oQue?\n\n${dados.take(300)}"
    }

    /** Depois de ler algo privado, um endereço que o dono não disse pode servir para levar dados embora. */
    fun linkEstranho(dados: String, falasDoDono: List<String>, conhecidos: List<String>): String? =
        Regex("https?://[^\\s<>\"')\\]]+").findAll(dados).map { it.value }.firstOrNull { l -> falasDoDono.none { l in it } && conhecidos.none { it == l } }

    private val CARTAO = Regex("(?<![\\d.,])(?:\\d[ -]?){12,18}\\d(?![\\d.,])")
    private val SENHA = Regex("((?:senha|password|cvv|c[oó]digo de seguran[cç]a)\\s*(?:é|e|:|=)\\s*)(\\S{3,})", RegexOption.IGNORE_CASE)
    private fun ehCartao(n: String): Boolean { var s = 0; n.reversed().forEachIndexed { i, c -> var d = c - '0'; if (i % 2 == 1) { d *= 2; if (d > 9) d -= 9 }; s += d }; return s % 10 == 0 }
    /** Número de cartão e senha escrita não têm por que sair do celular. */
    fun cobrir(t: String): String = SENHA.replace(CARTAO.replace(t) { m -> val n = m.value.filter(Char::isDigit); if (n.length in 13..19 && n.toSet().size > 1 && ehCartao(n)) "•••• " + n.takeLast(4) else m.value }) { it.groupValues[1] + "••••" }

    /** Endereços de dentro da casa ou do próprio celular: roteador, câmeras, outros apps. Página nenhuma pode mandar abrir. */
    fun deCasa(host: String): Boolean { val h = host.lowercase().trim('[', ']'); return h == "localhost" || h.endsWith(".local") || h.endsWith(".localhost") || h == "::1" || h.startsWith("fe80") || h.startsWith("fc") && ':' in h || h.startsWith("fd") && ':' in h || Regex("^(?:0|10|127|169\\.254|192\\.168|172\\.(?:1[6-9]|2\\d|3[01]))\\..*").matches(h) }
}
