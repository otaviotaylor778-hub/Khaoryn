package ai.kouran.pessoal.conversa

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.min

/**
 * Entende o que o dono quis dizer, mesmo com letra trocada, palavra engolida, abreviação ou fala mal transcrita. Serve para os atalhos do app;
 * o texto que vai para a inteligência continua sendo o que ele escreveu. Na dúvida, não adivinha: devolve igual e a inteligência decide.
 */
object Entender {
    private fun simples(t: String) = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    /** Como a palavra soa em português: "xama", "chama" e "xhama" viram a mesma coisa. */
    fun som(palavra: String): String {
        var p = simples(palavra)
        for ((de, para) in listOf("ph" to "f", "ch" to "x", "sh" to "x", "lh" to "l", "nh" to "n", "qu" to "k", "ce" to "se", "ci" to "si", "ge" to "je", "gi" to "ji", "c" to "k", "q" to "k", "z" to "s", "y" to "i", "w" to "u", "h" to "")) p = p.replace(de, para)
        return p.replace(Regex("(.)\\1+"), "$1").replace(Regex("[mn](?= |$)"), "n").replace(Regex("l(?= |$)"), "u").replace(Regex("o(?= |$)"), "u")
    }

    /** Quantas letras precisam mudar. Duas vizinhas trocadas de lugar contam uma vez só. */
    fun distancia(a: String, b: String): Int {
        if (abs(a.length - b.length) > 3) return 9
        val d = Array(a.length + 1) { i -> IntArray(b.length + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
        for (i in 1..a.length) for (j in 1..b.length) {
            d[i][j] = min(min(d[i - 1][j], d[i][j - 1]) + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = min(d[i][j], d[i - 2][j - 2] + 1)
        }
        return d[a.length][b.length]
    }

    /** O quanto dois nomes se parecem: 0 é igual, null é diferente demais. Palavra curta precisa soar igual. */
    fun perto(dito: String, nome: String): Int? {
        val a = simples(dito); val b = simples(nome)
        if (a.isEmpty() || b.isEmpty()) return null
        if (a == b) return 0
        val x = som(dito); val y = som(nome); val menor = min(a.length, b.length)
        if (x == y) return if (menor >= 3) 1 else null
        val pode = if (menor >= 10) 2 else if (menor >= 5) 1 else 0
        val n = min(distancia(a, b), distancia(x, y))
        return if (n <= pode) n + 1 else null
    }

    /** O único nome da lista que ele pode ter querido dizer. Dois igualmente parecidos não resolvem: null. */
    fun qual(dito: String, nomes: List<String>): String? {
        val l = nomes.distinct().mapNotNull { n -> perto(dito, n)?.let { n to it } }.sortedBy { it.second }
        return if (l.isEmpty() || l.size > 1 && l[0].second == l[1].second) null else l[0].first
    }

    /** Procura um nome, de uma ou mais palavras, em qualquer lugar da frase. Devolve onde ele começa e termina. */
    fun achar(nome: String, frase: String): IntRange? {
        val n = simples(nome).split(' ').size; val palavras = Regex("\\S+").findAll(frase).toList()
        for (certo in listOf(true, false)) for (i in 0..palavras.size - n) { val p = palavras.subList(i, i + n); val d = perto(p.joinToString(" ") { it.value }, nome) ?: continue; if (d == 0 || !certo) return p.first().range.first..p.last().range.last }
        return null
    }

    private val ABREVIADO = mapOf("vc" to "voce", "vcs" to "voces", "pq" to "porque", "tb" to "tambem", "tbm" to "tambem", "msg" to "mensagem", "msgs" to "mensagens", "hj" to "hoje", "amanha" to "amanha", "dps" to "depois", "qnd" to "quando", "oq" to "o que", "pfv" to "por favor", "pfvr" to "por favor", "wpp" to "whatsapp", "zapp" to "whatsapp", "zapzap" to "whatsapp", "zap" to "whatsapp", "whats" to "whatsapp", "vid" to "video", "vids" to "videos", "mndar" to "mandar", "abri" to "abre", "xama" to "chama", "xame" to "chame", "manda ai" to "manda", "prox" to "proximo", "ttk" to "tiktok", "insta" to "instagram", "yt" to "youtube", "cel" to "celular", "notif" to "notificacoes", "add" to "adiciona")
    /** As palavras que os atalhos conhecem. Só estas são consertadas: o resto da frase pode ser nome de gente ou assunto. */
    private val COMANDOS = listOf("chama", "chame", "chamar", "traga", "traz", "convida", "convide", "coloca", "coloque", "dispensa", "abrir", "feche", "fecha", "manda", "mande", "mandar", "envia", "envie", "enviar", "responde", "responda", "mensagem", "mensagens", "whatsapp", "instagram", "youtube", "tiktok", "telegram", "proximo", "anterior", "video", "videos", "passa", "passe", "rolar", "desliza", "deslize", "lanterna", "acende", "acenda", "apaga", "apague", "desliga", "desligue", "volume", "aumenta", "abaixa", "diminui", "lembre", "lembra", "lembrete", "alarme", "despertador", "rotina", "pesquisa", "pesquise", "pesquisar", "procura", "procure", "noticias", "notificacoes", "notificacao", "internet", "previsao", "temperatura", "cotacao", "desenha", "desenhe", "imagem", "agente", "agentes", "habilidade", "escreve", "escreva", "resume", "resuma", "traduz", "traduza", "calcula", "calcule", "todos", "inicial", "voltar", "toque", "clique", "clica", "marque", "marca")
    /** Palavras de verdade que estão a uma letra de um comando. Consertá-las mudaria o que ele disse. */
    private val LEGITIMAS = setOf("manga", "mande", "mundo", "marco", "marcas", "barca", "carta", "passo", "pasta", "massa", "passei", "marido", "toques", "chamas", "chamou", "chamei", "chamo", "tomos", "todas", "toda", "todo", "modos", "todas", "imagens", "volumes", "ideia", "pesquisas", "pesquisou", "mandou", "mandei", "envio", "enviou", "enviei", "fechar", "fechou", "trazer", "trago", "lembro", "lembrou", "lembrar", "marcar", "marcou", "traduzir", "traduziu", "resumo", "resumir", "escrever", "escrevi", "escreveu", "calcular", "calculo", "agencia", "gente", "gentes", "desenho", "desenhos", "desenhar", "proxima", "proximos", "proximas", "anteriores", "colocar", "colocou", "apagar", "apagou", "desligar", "desligou", "procurar", "procuro", "procurou", "responder", "respondeu", "aumentar", "abaixar", "diminuir", "rotinas", "alarmes", "lembretes", "clicar", "clicou", "tocar", "toca", "acender", "passar", "passou", "coloquei", "convidar", "convidado", "dispensar", "dispenso", "deslizar", "volta", "volte", "voltou", "iniciar", "inicia", "iniciais", "noticia", "internets")

    /** A frase com os comandos consertados: "mnada um oi no zap" vira "manda um oi no whatsapp". */
    fun consertar(texto: String): String = simples(texto).split(' ').joinToString(" ") { p ->
        ABREVIADO[p] ?: if (p.length < 5 || p in COMANDOS || p in LEGITIMAS || p.any(Char::isDigit)) p else {
            val l = COMANDOS.filter { it.length >= 5 && it[0] == p[0] || som(it) == som(p) }.mapNotNull { c -> perto(p, c)?.let { c to it } }.sortedBy { it.second }
            l.firstOrNull()?.takeIf { l.size == 1 || l[1].second > it.second || som(l[0].first) == som(l[1].first) }?.first ?: p
        }
    }
}
