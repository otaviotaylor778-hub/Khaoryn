package ai.kouran.pessoal.acao

import org.json.JSONArray
import org.json.JSONObject

/** O que faz uma função do dono acontecer. */
enum class Gatilho(val nome: String, /** O que o dono precisa completar. */ val pede: String = "") {
    BOTAO("botão na janela"), BEIRADA("arrastar a janela até a beirada"), TOQUE_DUPLO("dois toques no núcleo"), ABRIR("abrir a janela"), FECHAR("fechar a janela"), FRASE("dizer a frase", "Qual frase"),
    MENSAGEM("chegar mensagem de", "De quem"), APP("abrir o app", "Qual app"), CARREGADOR("pôr na tomada"), SEM_CARREGADOR("tirar da tomada"), BATERIA("bateria fraca"), FONE("ligar o fone")
}

/** Uma função que o dono pediu: quando o gatilho acontece, {@code fazer} é obedecido como se ele tivesse dito. */
data class Regra(val nome: String, val gatilho: Gatilho, val alvo: String = "", val fazer: String, val ligada: Boolean = true) {
    val quando get() = gatilho.nome + if (alvo.isEmpty()) "" else " “$alvo”"
}

/** As funções e os botões que o dono cria conversando. Sem Android, para ser testado à parte. */
object Regras {
    fun escrever(l: List<Regra>) = JSONArray().also { a -> l.takeLast(60).forEach { a.put(JSONObject().put("n", it.nome).put("g", it.gatilho.name).put("a", it.alvo).put("f", it.fazer).put("l", it.ligada)) } }.toString()
    fun ler(t: String): List<Regra> = try { JSONArray(t.ifEmpty { "[]" }).let { a -> (0 until a.length()).mapNotNull { i -> a.getJSONObject(i).let { o -> Gatilho.entries.firstOrNull { it.name == o.getString("g") }?.let { g -> Regra(o.getString("n"), g, o.optString("a"), o.getString("f"), o.optBoolean("l", true)) } } } } } catch (_: org.json.JSONException) { emptyList() }

    private fun liso(t: String) = Celular.simples(t).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    private val JANELA = "(?:voce|vc|a janela|ele|te|janela|o khaoryn|o kouran\\w*|o nucleo)"

    /** Entende "quando eu te arrastar pro lado", "dois toques", "chegar mensagem da Ana". Null quando não há como perceber isso. */
    fun gatilho(quando: String): Pair<Gatilho, String>? {
        val t = liso(quando)
        fun tem(r: String) = Regex(r).containsMatchIn(t)
        fun depois(r: String) = Regex(r).find(t)?.groupValues?.get(1)?.trim().orEmpty()
        return when {
            tem("^botao|\\bbotao\\b") -> Gatilho.BOTAO to ""
            tem("arrast\\w*|pux\\w*|empurr\\w*|jog\\w* (?:$JANELA )?(?:pro|para o|no|num) (?:lado|canto)|beirada") -> Gatilho.BEIRADA to ""
            tem("(?:dois|2) toques?|toque duplo|toc\\w* duas vezes|duplo clique|clic\\w* duas vezes") -> Gatilho.TOQUE_DUPLO to ""
            tem("(?:mensagem|mensagens|zap|whatsapp|notificacao) d[aeo]") -> Gatilho.MENSAGEM to depois("(?:mensagem|mensagens|zap|whatsapp|notificacao) d[aeo] (?:o |a )?(.+)$")
            tem("mandar mensagem|me chamar no (?:zap|whatsapp)") -> Gatilho.MENSAGEM to depois("^(?:quando |sempre que )?(?:o |a )?(.+?) (?:me )?(?:mandar|chamar)")
            tem("tir\\w* d\\w+ (?:tomada|carregador)|desconect\\w* o carregador|par\\w* de carregar|desplug\\w*") -> Gatilho.SEM_CARREGADOR to ""
            tem("tomada|carregador|carregando|carregar o celular|comecar a carregar") -> Gatilho.CARREGADOR to ""
            tem("bateria (?:estiver |ficar |esta )?(?:fraca|baixa|acabando|no fim)|(?:pouca|sem) bateria") -> Gatilho.BATERIA to ""
            tem("\\bfones?\\b|headset") -> Gatilho.FONE to ""
            tem("\\b(?:disser|falar|dizer|escrever|digitar|pedir)\\b") -> Gatilho.FRASE to depois("\\b(?:disser|falar|dizer|escrever|digitar|pedir)\\b (?:a frase |a palavra |assim )?(.+)$").let { if (it.isEmpty()) return null else it }
            tem("(?:abr\\w+|cham\\w+|maximiz\\w+) $JANELA(?:\\b|$)") || t == "abrir" -> Gatilho.ABRIR to ""
            tem("(?:fech\\w+|minimiz\\w+) $JANELA(?:\\b|$)") || t == "fechar" -> Gatilho.FECHAR to ""
            tem("\\b(?:abrir|entrar n[oa]|abro|entro n[oa])\\b") -> Gatilho.APP to depois("(?:abrir|entrar n[oa]|abro|entro n[oa]) (?:o app |o aplicativo |o |a )?(.+)$").let { if (it.isEmpty()) return null else it }
            else -> null
        }
    }

    private val PEDE_BOTAO = Regex("^(?:.{0,40}?\\b)?(?:cri[ae]r?|fa[cç]a|faz|bot[ae]r?|coloc[ae]r?|coloque|adicion[ae]r?|p[oõ]e|ponha|quero)\\b (?:um |outro |mais um )?bot[aã]o\\b(.*)$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val FINALIDADE = Regex("^(?:\\s*(?:novo|pequeno|aqui|a[ií]|em voc[eê]|em vc|na janela(?: livre)?|no n[uú]cleo|nele mesmo|nele|na tela))*\\s*(?:chamado\\s+[“\"']?(.+?)[”\"']?\\s+)?(?:(?:pra|para|que|de|onde|pro|quando)\\b)\\s*(.+)$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val SEMPRE = Regex("(?:sempre que|toda vez que|todas as vezes que|quando)\\s+(.+?)(?:\\s*,\\s*(?:voc[eê]|vc|ele|é pra|e pra|a[ií]|ent[aã]o)?(?:\\s+(?:vai|deve|tem que|voc[eê]|vc))*|\\s+(?:voc[eê]|vc) (?:vai |deve |tem que |precisa )?|\\s+(?:é|eh) (?:pra|para) (?:voc[eê] |vc )?)\\s*(.+)$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val FALA_DE_FUNCAO = Regex("\\b(?:sempre que|toda vez|todas as vezes|fun[cç][aã]o|regra|a partir de agora)\\b", RegexOption.IGNORE_CASE)
    private val ACESSORIO = Regex("^(?:eu (?:fazer|mandar|pedir) (?:voc[eê]|vc) |eu |voc[eê] |vc |fa[zç][ae]? (?:voc[eê] )?)+", RegexOption.IGNORE_CASE)

    /** O pedido inteiro é criar uma função ou um botão, e dá para entender sem a inteligência. */
    fun pedida(texto: String): Regra? {
        val t = texto.trim().trimEnd('.', '!'); if (t.length > 400 || t.endsWith("?")) return null
        PEDE_BOTAO.find(t)?.let { m ->
            val f = FINALIDADE.find(m.groupValues[1]) ?: return null
            val fazer = f.groupValues[2].trim().replace(ACESSORIO, "").trim(); if (fazer.length < 4) return null
            return Regra(f.groupValues[1].trim().ifEmpty { nomear(fazer) }, Gatilho.BOTAO, "", fazer)
        }
        if (!FALA_DE_FUNCAO.containsMatchIn(t)) return null
        // A última explicação costuma ser a boa: "sempre que eu pedir pra ficar assim, quando eu arrastar você volta".
        val inicios = Regex("sempre que|toda vez que|todas as vezes que|quando", RegexOption.IGNORE_CASE).findAll(t).map { it.range.first }.toList()
        for (i in inicios.asReversed()) {
            val m = SEMPRE.find(t, i)?.takeIf { it.range.first == i } ?: continue
            val (g, alvo) = gatilho(m.groupValues[1]) ?: continue
            val fazer = m.groupValues[2].trim(); if (fazer.length < 4) continue
            return Regra(nomear(fazer), g, alvo, fazer)
        }
        return null
    }

    /** O alvo escrito à mão na tela, do mesmo jeito que o falado é guardado. */
    fun alvo(t: String) = liso(t)

    fun nomear(fazer: String): String {
        Desejos.virar(fazer)?.forma?.let { return when (it) { Corpinho.TRACINHO -> "Game Turbo"; Corpinho.ICONE -> "Só o núcleo"; Corpinho.JANELA -> "Janela"; Corpinho.SUMIDO -> "Sumir" } }
        return fazer.split(Regex("\\s+")).take(4).joinToString(" ").trimEnd(',', '.').replaceFirstChar { it.uppercase() }.take(28)
    }

    /** Junta à lista. Mesmo nome, ou o mesmo gatilho de gesto, é a mesma função sendo mudada. */
    fun com(l: List<Regra>, nova: Regra) = l.filterNot { liso(it.nome) == liso(nova.nome) && it.gatilho == nova.gatilho || it.gatilho == nova.gatilho && it.alvo == nova.alvo && nova.gatilho in setOf(Gatilho.BEIRADA, Gatilho.TOQUE_DUPLO) } + nova
    fun achar(l: List<Regra>, nome: String): Regra? { val n = liso(nome); return l.firstOrNull { liso(it.nome) == n } ?: l.filter { n.isNotEmpty() && (n in liso(it.nome) || liso(it.nome) in n) }.singleOrNull() ?: ai.kouran.pessoal.conversa.Entender.qual(nome, l.map { it.nome })?.let { a -> l.first { it.nome == a } } }
    /** As frases que o dono combinou e acabou de dizer. */
    fun ditas(l: List<Regra>, texto: String) = l.filter { it.ligada && it.gatilho == Gatilho.FRASE && liso(texto).let { t -> t == it.alvo || it.alvo.length > 5 && Regex("(?:^| )" + Regex.escape(it.alvo) + "(?: |$)").containsMatchIn(t) } }
    fun da(l: List<Regra>, g: Gatilho, alvo: String = "") = l.filter { it.ligada && it.gatilho == g && (it.alvo.isEmpty() || liso(alvo).let { a -> a.isNotEmpty() && (it.alvo in a || a in it.alvo) }) }
}
