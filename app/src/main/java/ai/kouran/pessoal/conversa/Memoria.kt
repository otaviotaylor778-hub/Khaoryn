package ai.kouran.pessoal.conversa

data class Lembranca(val id: Long, val texto: String, val quando: Long)

/** Um caminho na tela que já deu certo. */
data class Licao(val pedido: String, val passos: String, val quando: Long, val id: Long = 0)

/** Contas da memória, sem banco nem rede. O dono pediu que ela se atualize sozinha: ele vê cada mudança e pode desfazer. */
object Memoria {
    private const val VERBO = "(?:lembr[ea](?:-se)?|n[aã]o (?:se )?esque[cç]a|memoriz[ea]|(?:guard|anot)[ea] na (?:sua )?mem[oó]ria|grav[ea] na (?:sua )?mem[oó]ria)"
    private val PEDIDO = Regex("^(?:(?:ei|oi|ok),?\\s+)?(?:kouran\\w*[,!:]?\\s+)?(?:por favor,?\\s+)?$VERBO(?:(?:\\s+de)?\\s+que\\s+|\\s*:\\s*)(.{3,400})$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val MARCA = Regex("\\[\\[\\s*lembrar\\s*:\\s*(.+?)\\s*]]", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val INICIOS = listOf("[[lembrar:", "[[usar:")
    private val PASSADO = Regex("\\b(?:lembra\\w*|conversamos|conversou|falamos|falei|falou|disse(?:mos)?|comentei|contei|combinamos|decidimos|perguntei|outro dia|[uú]ltima vez|semana passada|m[eê]s passado|ontem|antes)\\b", RegexOption.IGNORE_CASE)
    private val COMUNS = ("para como quando onde qual quais quem sobre isso esse essa este esta aquilo aquele aquela voce você mais menos muito pouco ainda também tambem porque pois então entao depois antes sempre nunca " +
        "lembra lembrar conversamos conversou falamos falei falou disse dissemos comentei contei combinamos decidimos perguntei outro ultima última semana passada ontem estava foram tinha sido gente nossa nosso minha meu").split(" ").toSet()

    /** "Lembre que…" é pedido claro e vai direto. "Me lembre de…" é lembrete com hora, não memória. */
    fun pedido(texto: String): String? = PEDIDO.find(texto.trim())?.groupValues?.get(1)?.trim()?.trimEnd('.', '!')?.takeIf { it.length >= 3 && !it.endsWith('?') }

    /** Tira da resposta a linha em que o modelo sugere guardar algo. */
    fun separar(resposta: String): Pair<String, String?> = MARCA.replace(resposta, "").trim() to MARCA.find(resposta)?.groupValues?.get(1)?.trim()?.take(300)?.takeIf { it.length > 3 && !it.trimEnd('.').equals("fato curto", true) }

    /** Enquanto a resposta chega, esconde a marca mesmo pela metade. */
    fun esconder(parcial: String): String {
        val i = parcial.lastIndexOf("[[")
        if (i < 0) return if (parcial.endsWith("[")) parcial.dropLast(1) else parcial
        val resto = parcial.substring(i).lowercase().replace(" ", "")
        return if (INICIOS.any { it.startsWith(resto) || resto.startsWith(it) } || ai.kouran.pessoal.acao.Ferramentas.nomes.any { n -> "[[$n".startsWith(resto) || resto.startsWith("[[$n") }) parcial.substring(0, i).trimEnd() else parcial
    }

    private val SEGREDO = Regex("senha|password|\\bpin\\b|cpf|\\brg\\b|cart[aã]o|c[oó]digo de|token|chave de api|\\d[\\d .-]{7,}\\d", RegexOption.IGNORE_CASE)
    /** O que a IA quer guardar sozinha precisa ter saído da boca do dono, e nunca é segredo. */
    fun podeGuardar(fato: String, falasDoDono: List<String>): Boolean {
        if (SEGREDO.containsMatchIn(fato)) return false
        val ditas = falasDoDono.flatMap(::palavras).map { it.take(5) }.toSet()
        return palavras(fato).any { it.take(5) in ditas }
    }

    /** A lembrança que fala da mesma coisa que {@code texto}, para corrigir em vez de duplicar. */
    fun parecida(texto: String, todas: List<Lembranca>): Lembranca? {
        val busca = palavras(texto).map { it.take(5) }.ifEmpty { return todas.firstOrNull { it.texto.contains(texto.trim(), true) } }
        return todas.map { l -> val dela = palavras(l.texto).map { it.take(5) }; l to busca.count { it in dela }.toDouble() / minOf(busca.size, dela.size.coerceAtLeast(1)) }.filter { it.second >= .6 }.maxByOrNull { it.second }?.first
    }

    fun palavras(texto: String): List<String> = Regex("[\\p{L}\\p{N}]{4,}").findAll(texto.lowercase()).map { it.value }.filter { it !in COMUNS }.distinct().toList()

    /** As que combinam com a pergunta vêm primeiro; depois, as mais novas, até caber. */
    fun escolher(todas: List<Lembranca>, pergunta: String, letras: Int = 6_000): List<Lembranca> {
        val busca = palavras(pergunta)
        var sobra = letras
        return todas.sortedWith(compareByDescending<Lembranca> { l -> busca.count { it in l.texto.lowercase() } }.thenByDescending { it.quando }).takeWhile { sobra -= it.texto.length; sobra >= 0 }
    }

    /** O caminho de um pedido parecido com este, para não começar do zero. */
    fun licao(pedido: String, todas: List<Licao>): Licao? {
        val busca = palavras(pedido).map { it.take(5) }.ifEmpty { return null }
        return todas.map { l -> val dela = palavras(l.pedido).map { it.take(5) }; l to busca.count { it in dela }.toDouble() / maxOf(busca.size, dela.size, 1) }.filter { it.second >= .5 }.maxByOrNull { it.second }?.first
    }

    fun falaDoPassado(pergunta: String) = PASSADO.containsMatchIn(pergunta) && palavras(pergunta).isNotEmpty()
}
