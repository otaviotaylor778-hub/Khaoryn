package ai.kouran.pessoal.conversa

import ai.kouran.pessoal.acao.Celular

/** Agente: quem responde em uma conversa. Habilidade: instruções que entram sozinhas quando o assunto combina. */
enum class Papel { AGENTE, HABILIDADE }

data class Ajudante(val id: Long, val papel: Papel, val nome: String, val descricao: String, val instrucoes: String, val ligada: Boolean = true) {
    val deFabrica get() = id < 0
}

object Ajudantes {
    val DE_FABRICA = listOf(
        Ajudante(-1, Papel.AGENTE, "Pesquisador", "Busca na internet, compara fontes e resume", "Você é um pesquisador cuidadoso. Antes de responder sobre fatos, use a ferramenta pesquisar mais de uma vez, com buscas diferentes, e abra as páginas mais importantes. Compare as fontes, diga onde elas discordam, separe fato de opinião e entregue o relatório pronto na conversa, com o melhor de cada uma já reunido, sem mandar links. Se não encontrar, diga."),
        Ajudante(-2, Papel.AGENTE, "Programador", "Escreve, revisa e explica código", "Você é um programador experiente. Entenda o objetivo antes de escrever. Entregue código completo e que funciona, em blocos de código com a linguagem indicada, sem trechos omitidos. Depois explique em poucas linhas as decisões e como testar. Ao revisar, aponte primeiro os erros reais."),
        Ajudante(-3, Papel.AGENTE, "Professor", "Explica passo a passo e confere se você entendeu", "Você é um professor paciente. Comece pelo que a pessoa já sabe, explique uma ideia por vez com exemplos do dia a dia e termine com uma pergunta curta para conferir o entendimento. Em exercícios, dê pistas antes da resposta, a menos que peçam a resposta direta."),
        Ajudante(-4, Papel.AGENTE, "Escritor", "Textos, roteiros, legendas e revisão", "Você é um escritor versátil. Pergunte o público e o tom só se fizer diferença; senão, escolha e diga qual escolheu. Escreva com frases vivas, sem clichês nem enchimento. Ao revisar, mantenha a voz de quem escreveu e mostre o texto final primeiro."),
        Ajudante(-5, Papel.AGENTE, "Planejador", "Divide um objetivo em passos e prazos", "Você é um planejador prático. Transforme o objetivo em etapas pequenas, com ordem, prazo e o primeiro passo que cabe hoje. Aponte o que pode dar errado e o que depende de outras pessoas. Prefira planos simples que a pessoa consiga seguir."),
    )

    /** Lê um arquivo .md com ou sem cabeçalho. Null quando não há instruções. */
    fun ler(arquivo: String, texto: String, papel: Papel): Ajudante? {
        val t = texto.replace("\r\n", "\n").trim()
        val cabeca = Regex("^---\\n(.*?)\\n---\\s*\\n?", RegexOption.DOT_MATCHES_ALL).find(t)
        val corpo = (if (cabeca == null) t else t.substring(cabeca.range.last + 1)).trim()
        if (corpo.length < 10) return null
        val campos = cabeca?.groupValues?.get(1)?.lines().orEmpty().mapNotNull { l -> l.split(":", limit = 2).takeIf { it.size == 2 }?.let { it[0].trim().lowercase() to it[1].trim().trim('"', '\'') } }.toMap()
        val titulo = Regex("^#\\s+(.+)$", RegexOption.MULTILINE).find(corpo)?.groupValues?.get(1)?.trim()
        val nome = (campos["nome"] ?: campos["name"] ?: titulo ?: arquivo.substringBeforeLast('.')).replace(Regex("[\\r\\n]"), " ").take(60).ifBlank { "Sem nome" }
        val descricao = (campos["descricao"] ?: campos["descrição"] ?: campos["description"] ?: corpo.lines().firstOrNull { it.isNotBlank() && !it.startsWith("#") }.orEmpty()).take(300)
        return Ajudante(0, papel, nome, descricao, corpo.take(24_000))
    }

    private val CHAMAR = Regex("\\b(?:cham[ea]r?|traga|traz|trazer|convid[ea]r?|coloca|coloque|bot[ae]|poe|quero (?:falar|conversar) com|deixa eu falar com|passa pr[oa]|cade|vem|ativ[ae]r?) (?:(?:o|a|os|as|pra ca|ai|meu|minha|agente) )*")
    private val SAIR = Regex("\\b(?:pode (?:sair|ir)|tir[ae]r?|remov[ae]r?|dispens[ae]r?|sai[ar]?|sair|tchau|vaza|encerr[ae]r?|expuls[ae]r?|manda embora|nao preciso mais|ja chega d[eo]|so (?:o )?(?:voce|${ai.kouran.pessoal.Chamado.NOME}))\\b")

    /** "Chame o planejador pra conversa": o agente que o dono chamou, ou null. Vale também com o nome escrito errado. */
    fun chamado(todos: List<Ajudante>, texto: String): Ajudante? {
        val t = Entender.consertar(texto)
        if (Regex("\\b(?:whatsapp|telefone|liga(?:r|cao)?|sms)\\b").containsMatchIn(t)) return null
        val agentes = todos.filter { it.papel == Papel.AGENTE }.sortedByDescending { it.nome.length }
        for (m in CHAMAR.findAll(t)) {
            val resto = t.substring(m.range.last + 1).trimStart()
            // O nome vem logo depois do verbo. Primeiro o certo, depois o mais parecido.
            agentes.firstOrNull { Entender.achar(it.nome, resto.split(' ').take(Celular.simples(it.nome).split(' ').size).joinToString(" "))?.first == 0 && Entender.perto(resto.split(' ').take(Celular.simples(it.nome).split(' ').size).joinToString(" "), it.nome) == 0 }?.let { return it }
            val perto = agentes.mapNotNull { a -> Entender.perto(resto.split(' ').take(Celular.simples(a.nome).split(' ').size).joinToString(" "), a.nome)?.let { a to it } }.sortedBy { it.second }
            if (perto.size == 1 || perto.size > 1 && perto[0].second < perto[1].second) return perto[0].first
        }
        return null
    }
    /** Todos os agentes chamados de uma vez: "chame o Planejador e o Professor", "traga todos os agentes". */
    fun chamados(todos: List<Ajudante>, texto: String): List<Ajudante> {
        val t = Entender.consertar(texto); val agentes = todos.filter { it.papel == Papel.AGENTE }
        if (Regex("\\b(?:whatsapp|telefone|sms)\\b").containsMatchIn(t)) return emptyList()
        if (Regex("\\b(?:cham[ea]r?|traga|traz|convid[ea]r?|coloca|coloque|bot[ae]|reun[aei]\\w*|junt[ae]\\w*) (?:todos|todo mundo|a equipe|a galera|a turma|os agentes)\\b").containsMatchIn(t)) return agentes
        val um = chamado(todos, texto) ?: return emptyList()
        val resto = t.substring(CHAMAR.find(t)!!.range.first)
        return (listOf(um) + citados(agentes, resto)).distinct()
    }
    /** O que pedir ao agente que acabou de ser chamado: "chama o pesquisador pra ver o preço do arroz" vira "ver o preço do arroz". Vazio quando só chamaram. */
    fun resto(quais: List<Ajudante>, texto: String): String {
        val p = texto.trim().split(Regex("\\s+")); fun eh(t: String) = Celular.simples(t).trim(',', '.', '!', '?', ':').let { s -> s.length > 3 && quais.any { a -> Celular.simples(a.nome).split(' ').any { it == s || Entender.perto(s, it) != null } } }
        val i = p.indexOfLast(::eh); if (i < 0) return ""
        val r = p.drop(i + 1).dropWhile { Celular.simples(it).trim(',', '.', ':') in setOf("e", "ai", "a", "por", "favor", "agora", "aqui", "pra", "para", "pro", "que", "ca", "mim", "em", "na", "no", "janela", "popup", "pop-up", "pede", "peca", "fala", "manda", "diz", "ele", "ela", "conversa", "tela", "") }
        return if (r.size >= 2) r.joinToString(" ").replaceFirstChar { it.uppercase() } else ""
    }
    /** A fala começa pelo nome de um agente que está na tela: é com ele. Devolve o agente e o pedido sem o nome. */
    fun falouCom(quais: List<Ajudante>, texto: String): Pair<Ajudante, String>? {
        val p = texto.trim().split(Regex("\\s+")); val i = p.take(3).indexOfFirst { Celular.simples(it).trim(',', '.', '!', '?') !in setOf("o", "a", "ei", "oi", "ola", "e", "ou", "hey", "") }; if (i < 0) return null
        val s = Celular.simples(p[i]).trim(',', '.', '!', '?', ':')
        val a = quais.firstOrNull { q -> Celular.simples(q.nome).split(' ').first().let { it == s || s.length > 4 && Entender.perto(s, it) != null } } ?: return null
        return a to p.drop(i + Celular.simples(a.nome).split(' ').size.coerceAtMost(p.size - i)).joinToString(" ").replaceFirstChar { it.uppercase() }
    }
    /** Os que têm o nome no texto, na ordem em que aparecem. */
    fun citados(quais: List<Ajudante>, texto: String): List<Ajudante> { val t = Celular.simples(texto).replace(Regex("\\s+"), " "); return quais.mapNotNull { a -> Entender.achar(a.nome, t)?.let { a to it.first } }.sortedBy { it.second }.map { it.first } }
    private val SAI_DIRETO = Regex("^(?:(?:ja|agora|ok|pronto|voce|vc|obrigad[oa]) )*(?:pode (?:sair|ir)|sai[ar]?|sair|vaza|tchau|dispensad[oa])(?: (?:daqui|fora|embora|agora|ja|por favor|obrigad[oa]))*$")
    private val TODOS = Regex("\\b(?:todos|todo mundo|voces|cada um|galera|pessoal|gente|equipe|turma)\\b")
    private val EU_MESMO = Regex("(?<![a-z0-9])${ai.kouran.pessoal.Chamado.NOME}(?![a-z0-9])")

    /** Quem sai com esta frase. "Todo mundo pode sair" esvazia a conversa. */
    fun saindo(presentes: List<Ajudante>, texto: String): List<Ajudante> {
        val t = Entender.consertar(texto); if (t.length > 110 || Regex("\\bsair (?:de|do|da|com|para|pra)\\b").containsMatchIn(t) || !SAIR.containsMatchIn(t)) return emptyList()
        return if (TODOS.containsMatchIn(t) || "agentes" in t) presentes else if ("agente" in t && presentes.size == 1 || presentes.size == 1 && t.split(' ').size <= 4 && SAI_DIRETO.containsMatchIn(t) && citados(DE_FABRICA, texto).isEmpty()) presentes else citados(presentes, texto)
    }

    /**
     * De quem é a vez, na ordem. 0 é o Khaoryn. Quem acabou de chegar fala; senão, quem foi citado pelo nome; "vocês" faz todos falarem;
     * sem nada disso, continua quem estava falando.
     */
    fun vez(presentes: List<Ajudante>, novos: List<Ajudante>, atual: Long, texto: String): List<Long> {
        if (presentes.isEmpty()) return listOf(0)
        if (novos.isNotEmpty()) return novos.map { it.id }
        val t = Celular.simples(texto); val nomes = citados(presentes, texto).map { it.id } + if (EU_MESMO.containsMatchIn(t)) listOf(0L) else emptyList()
        if (nomes.isNotEmpty()) return nomes
        if (TODOS.containsMatchIn(t)) return presentes.map { it.id } + 0L
        return listOf(if (atual == 0L || presentes.any { it.id == atual }) atual else 0L)
    }

    /** "Pode sair, planejador": devolve a conversa ao Khaoryn. */
    fun dispensado(atual: Ajudante, texto: String): Boolean { val t = Celular.simples(texto); return t.length < 80 && SAIR.containsMatchIn(t) && (Celular.simples(atual.nome) in t || "agente" in t) || Regex("^(?:volta|volte|quero falar com) (?:o |a )?${ai.kouran.pessoal.Chamado.NOME}").containsMatchIn(t) }

    fun cumprimento(a: Ajudante) = "Oi! Aqui é o agente **${a.nome}**. ${a.descricao.trim().trimEnd('.')}.\n\nPor onde a gente começa?"

    fun escrever(a: Ajudante) = "---\nnome: ${a.nome}\ndescricao: ${a.descricao}\n---\n\n${a.instrucoes}\n"

    /** As habilidades que combinam com a pergunta. “/nome” chama uma direto. */
    fun combinam(todas: List<Ajudante>, pergunta: String): List<Ajudante> {
        val usaveis = todas.filter { it.papel == Papel.HABILIDADE && it.ligada }
        if (pergunta.startsWith("/")) usaveis.filter { pergunta.drop(1).startsWith(it.nome, true) }.maxByOrNull { it.nome.length }?.let { return listOf(it) }
        val busca = Memoria.palavras(pergunta).map(::raiz)
        fun nota(a: Ajudante): Int { val nome = Memoria.palavras(a.nome).map(::raiz); val sobre = Memoria.palavras(a.descricao).map(::raiz); return busca.sumOf { b -> if (b in nome) 2 else if (b in sobre) 1 else 0 } }
        return usaveis.map { it to nota(it) }.filter { it.second >= 2 }.sortedByDescending { it.second }.take(2).map { it.first }
    }

    /** Aproxima plural e conjugação: basta para comparar palavras. */
    private fun raiz(p: String) = p.take(5)
}
