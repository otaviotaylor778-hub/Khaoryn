package ai.kouran.pessoal.acao

import ai.kouran.pessoal.conversa.Entender

/** Como ele fica por cima dos outros apps. */
enum class Corpinho(val nome: String) { ICONE("só o núcleo"), TRACINHO("um tracinho na beirada"), JANELA("a janela"), SUMIDO("escondido") }

/** Uma mudança de forma já entendida. Campos vazios ficam como estão. */
data class Virar(val forma: Corpinho? = null, val lado: String = "", val altura: String = "", val tamanho: Int = 0, val janela: String = "", /** Parado e calado, mas obedecendo. */ val quieto: Boolean? = null)

/** O que o dono quer do próprio Khaoryn, dito de qualquer jeito. Sem Android, para ser testado à parte. */
object Desejos {
    private val TRACINHO = Regex("\\b(?:tracinho|traco|risquinho|risco|barrinha|barra lateral|linhazinha|listrinha|aba lateral|game ?turbo|palitinho)\\b")
    private val ICONE = Regex("\\b(?:icone\\w*|bolinha|bolha|nucleo\\w*|botaozinho|botao flutuante|flutuante)\\b")
    private val JANELA = Regex("\\b(?:janela\\w*|pop ?up|popup|telinha)\\b")
    private val MUDA = Regex("\\b(?:vir[ae]\\w*|fi[cq]\\w*|transform\\w*|form[ae]|deix[ae]\\w*|volt[ae]\\w*|mud[ae]\\w*|vira|so|somente|apenas|diminu\\w*|encolh\\w*|recolh\\w*|minimiz\\w*|igual|parecid\\w*|tipo|modo|coloc\\w*|coloque|bot[ae]|poe|quero|vai|abr[ae]\\w*|aument\\w*|aparec\\w*)\\b")
    private val SOME = Regex("^(?:(?:agora|pode|por favor|entao) )*(?:some|suma|sumir|se esconde\\w*|esconda se|esconde|desaparec\\w+|fique escondid\\w|fica escondid\\w)(?: (?:da tela|daqui|ai|agora|por enquanto|um pouco|por favor))*$")
    private const val INICIO = "^(?:(?:agora|pode|por favor|entao|khaoryn|so|voce|vc|quero que|e|ai|mano) )*"
    private const val FIM = "(?: (?:ai|aqui|agora|por favor|um pouco|por enquanto|no canto|no seu canto|na tela|sem se mexer|sem se mover|e quieto|e parado|e calado|so me obedecendo|de boa|imovel|ta))*$"
    private val QUIETO = Regex(INICIO + "(?:(?:fi[cq]\\w*|fique|deixa ele|seja) (?:bem |so |mais )?(?:quiet\\w*|parad\\w*|imovel|estatic\\w*|sem se mexer|sem se mover|de boa)|par[ae] (?:de )?(?:se )?(?:mexer|mover|pular|andar|mexendo)|nao se (?:mexa|mexe|mova)|sossega|aquieta|se aquieta|para quieto|pare quieto|para ai)" + FIM)
    private val SOLTA = Regex(INICIO + "(?:(?:se mex[ae]|se mov[ae])|(?:volta|volte|pode voltar) a (?:se )?(?:mexer|mover|andar|brincar)|pode (?:se )?(?:mexer|mover|andar|se soltar|brincar)|se solta|fi[cq]\\w* animad\\w*)" + FIM)
    private val CRIA = Regex("\\b(?:cri[ae]\\w*|adicion\\w*|faca|faz|bot[ae]|coloc\\w*|quero|apag\\w*|tir[ae]|mud[ae]) (?:\\w+ ){0,2}?(?:botao|funcao|regra)\\b(?! flutuante)|\\b(?:sempre que|toda vez|todas as vezes)\\b")
    private val FALA_DE_OUTRA_COISA = Regex("\\b(?:o que e|por que|como (?:faco|funciona)|imagem|desenh\\w+|codigo|site|excel|planilha|whatsapp|notificac\\w+|volume|do app|aplicativo)\\b")

    fun virar(texto: String): Virar? {
        if (texto.length > 260 || texto.trim().endsWith("?") && !Regex("\\b(?:pode|consegue|da pra)\\b", RegexOption.IGNORE_CASE).containsMatchIn(texto)) return null
        val t = Entender.consertar(texto)
        if (SOME.matches(t)) return Virar(Corpinho.SUMIDO)
        if (SOLTA.matches(t)) return Virar(quieto = false)
        if (QUIETO.matches(t)) return Virar(quieto = true)
        // Criar um botão ou uma função que muda a forma não é mudar a forma agora.
        if (CRIA.containsMatchIn(t)) return null
        if (FALA_DE_OUTRA_COISA.containsMatchIn(t) || !MUDA.containsMatchIn(t)) return null
        // "no lugar da janela" e "feche a janela" dizem o que ele NÃO quer.
        val limpo = t.replace(Regex("(?:no lugar|em vez|ao inves|sem|fech[ae]\\w*|tir[ae]\\w*|nao)(?: de| do| da| dessa| essa| esta| a| ser| uma| um)* (?:janela|pop ?up|popup|telinha)(?: livre)?"), " ")
        val tem = listOf(Corpinho.TRACINHO to TRACINHO, Corpinho.ICONE to ICONE, Corpinho.JANELA to JANELA).mapNotNull { (f, r) -> r.find(limpo)?.let { f to it.range.first } }
        val forma = (if (tem.any { it.first == Corpinho.TRACINHO }) Corpinho.TRACINHO else tem.minByOrNull { it.second }?.first) ?: return null
        // "aumente a janela" mexe nela; "abra outra janela do Chrome" não é com ele.
        if (forma == Corpinho.JANELA && !Regex("\\b(?:livre|sua|voce|vc|pop ?up|popup|telinha|volt[ae]\\w*|vir[ae]\\w*|janelinha|aument\\w*|diminu\\w*|maior|menor)\\b").containsMatchIn(limpo)) return null
        if (forma == Corpinho.ICONE && Regex("\\bicones? d[oae]s? (?!khaoryn|voce|nucleo|tela|canto)\\w+").containsMatchIn(limpo)) return null
        val lado = if (Regex("\\besquerd\\w*").containsMatchIn(t)) "esquerda" else if (Regex("\\bdireit\\w*").containsMatchIn(t)) "direita" else ""
        val altura = if (Regex("\\b(?:em cima|no alto|no topo|superior|la em cima)\\b").containsMatchIn(t)) "alto" else if (Regex("\\b(?:em baixo|embaixo|no fim|inferior|la embaixo)\\b").containsMatchIn(t)) "baixo" else if (Regex("\\bno meio\\b").containsMatchIn(t)) "meio" else ""
        val tamanho = if (forma != Corpinho.ICONE) 0 else if (Regex("\\b(?:pequen\\w*|minusculo|iconezinho|menor)\\b").containsMatchIn(t)) 54 else if (Regex("\\b(?:grande|enorme|gigante|maior)\\b").containsMatchIn(t)) 130 else 0
        val janela = if (forma != Corpinho.JANELA) "" else if (Regex("\\b(?:aument\\w*|maior|grande)\\b").containsMatchIn(t)) "grande" else if (Regex("\\b(?:diminu\\w*|menor|pequen\\w*)\\b").containsMatchIn(t)) "pequena" else ""
        return Virar(forma, lado, altura, tamanho, janela)
    }

    /** O que a inteligência escreve na ferramenta: "forma=tracinho; lado=direita; altura=alto; tamanho=60; janela=grande". */
    fun ler(dados: String): Virar {
        val c = campos(dados); val f = c["forma"] ?: if ('=' in dados) "" else dados
        val forma = Entender.consertar(f).let { s -> if (s.isBlank()) null else if (TRACINHO.containsMatchIn(s)) Corpinho.TRACINHO else if (Regex("some|sum|escond").containsMatchIn(s)) Corpinho.SUMIDO else if (JANELA.containsMatchIn(s)) Corpinho.JANELA else if (ICONE.containsMatchIn(s)) Corpinho.ICONE else null }
        return Virar(forma, c["lado"].orEmpty().lowercase(), c["altura"].orEmpty().lowercase(), c["tamanho"]?.filter(Char::isDigit)?.toIntOrNull()?.coerceIn(40, 200) ?: 0, c["janela"].orEmpty().lowercase(), c["quieto"]?.let { !Regex("n[aã]o|false|0", RegexOption.IGNORE_CASE).containsMatchIn(it) })
    }
    fun escrever(v: Virar) = listOfNotNull(v.forma?.let { "forma=" + mapOf(Corpinho.ICONE to "icone", Corpinho.TRACINHO to "tracinho", Corpinho.JANELA to "janela", Corpinho.SUMIDO to "sumir")[it] }, v.lado.takeIf { it.isNotEmpty() }?.let { "lado=$it" }, v.altura.takeIf { it.isNotEmpty() }?.let { "altura=$it" }, v.tamanho.takeIf { it > 0 }?.let { "tamanho=$it" }, v.janela.takeIf { it.isNotEmpty() }?.let { "janela=$it" }, v.quieto?.let { if (it) "quieto=sim" else "quieto=nao" }).joinToString("; ")
    fun campos(dados: String): Map<String, String> = dados.split(';', '\n').mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { Celular.simples(it[0]).replace(" ", "_") to it[1].trim().trim('"', '“', '”') } }.toMap()
}

/** Como o dono chama cada pessoa: "hamster" é "Mestre Splinter". Vem do que ele explicou, por ferramenta ou em uma lembrança. */
object Apelidos {
    private val EXPLICA = listOf(
        Regex("^(?:quando|sempre que) eu (?:falar|disser|chamar|citar|pedir)(?: de| por| pro| pra| o| a)? (.{2,30}?) (?:e|eh|quer dizer|significa|(?:es)?tou falando d[oae]|e pr[oa]|e para o|e para a) (?:o |a )?(.{2,40})$"),
        Regex("^(?:o |a )?(.{2,30}?) (?:es)?ta salv[oa] (?:como|por|no whatsapp como|com o nome(?: de)?) (?:o |a )?(.{2,40})$"))
    /** "Hamster está salvo como Mestre Splinter": a explicação inteira é isso, então vale na hora. */
    fun explicou(t: String): Pair<String, String>? { val s = Entender.consertar(t); return if (t.length > 120) null else EXPLICA.firstNotNullOfOrNull { it.find(s) }?.let { it.groupValues[1].trim() to it.groupValues[2].trim() }?.takeIf { (a, b) -> a != b && a.split(' ').size <= 3 && b.split(' ').size <= 5 } }
    fun ler(t: String): Map<String, String> = t.lines().mapNotNull { l -> l.split('\t').takeIf { it.size == 2 && it.all(String::isNotBlank) }?.let { it[0] to it[1] } }.toMap()
    fun escrever(m: Map<String, String>) = m.entries.toList().takeLast(200).joinToString("\n") { "${it.key}\t${it.value}" }
    private const val LIGA = "(?:e|eh|esta salv[oa] como|ta salv[oa] como|salv[oa] como|se chama|e o nome d[eo]|e o apelido d[aeo]|e como eu chamo|no whatsapp e|na verdade e|quer dizer|significa)"

    /** O nome salvo de quem o dono chamou por apelido. Sem apelido conhecido, devolve igual. */
    fun de(quem: String, apelidos: Map<String, String>, lembrancas: List<String>): String {
        val q = Celular.simples(quem).replace(Regex("^(?:o|a|meu|minha) "), ""); if (q.isEmpty()) return quem
        (apelidos.keys.firstOrNull { Celular.simples(it) == q } ?: Entender.qual(q, apelidos.keys.toList()))?.let { return apelidos.getValue(it) }
        for (l in lembrancas.asReversed()) {
            val s = Celular.simples(l).replace(Regex("\\s+"), " ")
            Regex("(?:^| )(?:o |a |contato )?${Regex.escape(q)} $LIGA (?:(?:o|a) )?(?:contato )?((?:[a-z0-9]+ ?){1,4})$").find(s)?.let { m -> return original(l, m.groupValues[1].trim()) }
            Regex("^(?:o |a )?((?:[a-z0-9]+ ?){1,4}?) (?:e o apelido|tem o apelido de|eu chamo de|e chamad[oa] de|tambem e|e o|e a) (?:o |a )?${Regex.escape(q)}$").find(s)?.let { m -> return original(l, m.groupValues[1].trim()) }
        }
        return quem
    }
    private fun original(frase: String, simples: String): String { val n = simples.split(' ').size; val p = frase.split(Regex("\\s+")); for (i in 0..p.size - n) { val j = p.subList(i, i + n).joinToString(" "); if (Celular.simples(j) == simples) return j.trim('.', ',', '"', '“', '”') }; return simples }
}
