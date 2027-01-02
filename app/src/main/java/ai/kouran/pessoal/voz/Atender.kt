package ai.kouran.pessoal.voz

import ai.kouran.pessoal.Chamado
import ai.kouran.pessoal.acao.Celular
import ai.kouran.pessoal.conversa.Entender

/**
 * O nome ter soado não basta para aparecer. Aqui, com a frase já em texto, o app confere se o nome foi mesmo dito e se a frase era com ele
 * ou só sobre ele. Nada do Android, para ser testado à parte.
 */
object Atender {
    enum class Chama { SIM, NAO, TALVEZ }
    private val NOME = Regex("^${Chamado.NOME}$")
    private val OUTRAS = setOf("karina", "corina", "carina", "carolina", "carine", "karine", "carinho", "carinha", "caro", "cara", "claro", "coroa", "clarin", "corrida", "correio", "cair", "caiu", "caindo")
    private fun soa(p: String) = NOME.matches(p) || p.length >= 4 && p !in OUTRAS && Entender.distancia(Entender.som(p), "kaorin") <= 1

    private fun palavras(t: String) = Celular.simples(t.replace(Regex("[-,.;:!?…/]"), " ")).split(Regex("\\s+")).filter { it.isNotEmpty() }

    /** As palavras da frase com o nome trocado por "@". Quem transcreve às vezes parte o nome em dois: "cao rin". */
    private fun marcar(t: String): List<String> {
        val p = palavras(ERRADOS.replace(t, "Khaoryn")); val r = ArrayList<String>(); var i = 0
        while (i < p.size) {
            val junto = (3 downTo 2).firstOrNull { n -> i + n <= p.size && p.subList(i, i + n).let { s -> s.all { it.length <= 4 } && s.none(::soa) && NOME.matches(s.joinToString("")) } }
            if (junto != null) { r += "@"; i += junto } else { r += if (soa(p[i])) "@" else p[i]; i++ }
        }
        return r
    }
    /** Como quem transcreve costuma errar o nome dele, em duas palavras ou em outra língua. */
    private val ERRADOS = Regex("(?<![\\p{L}])(?:ca[ií]o rin|cai[oó] ?rin|cau[eê] ?rin|cal rin|ca o rin|cao ren|kao ren|c[aá]lorin|caul?ryn|c[aá]orim|caurim|calrin|corin|corrin|kourin|cowrin|cowren|calren)(?![\\p{L}])", RegexOption.IGNORE_CASE)
    /** O som era mesmo o nome, mas a transcrição escreveu outra coisa: a primeira ou a última palavra, se for parecida, vira o nome. */
    fun comNome(t: String): String {
        if (citou(t)) return t
        val p = t.trim().split(Regex("\\s+")); fun perto(x: String) = Celular.simples(x).trim(',', '.', '!', '?').let { s -> s.length in 4..8 && s !in OUTRAS && s[0] in "ckqg" && Entender.distancia(Entender.som(s), "kaorin") <= 2 }
        val i = (p.indices.take(3) + p.indices.toList().takeLast(1)).firstOrNull { perto(p[it]) } ?: return t
        return p.mapIndexed { k, x -> if (k == i) "Khaoryn," else x }.joinToString(" ")
    }
    fun citou(t: String) = "@" in marcar(t)

    private val ENCHE = setOf("ei", "oi", "ola", "o", "ou", "ow", "opa", "hey", "ok", "okay", "alo", "ai", "entao", "bom", "e", "ta", "mano", "cara", "por", "favor", "ia", "ae", "eai", "psiu", "bora", "agora", "ne", "viu", "tu", "voce", "vc", "meu", "querido", "parceiro")
    /** Antes do nome, estas palavras falam dele, e não com ele. */
    private val SOBRE = setOf("do", "no", "pro", "ao", "pelo", "de", "em", "com", "sobre", "para", "pra", "esse", "este", "aquele", "nosso", "chamado", "chama", "chamada", "nome", "app", "aplicativo", "assistente", "uso", "usar", "usando", "igual", "tipo", "que", "se", "um", "seu", "teu")
    private val TERCEIRA = setOf("e", "era", "foi", "esta", "ta", "tava", "estava", "fica", "ficou", "ficava", "tem", "tinha", "vai", "serve", "funciona", "funcionou", "consegue", "conseguiu", "sabe", "parece", "falou", "disse", "fez", "faz", "abriu", "apareceu", "veio", "errou", "travou", "respondeu", "entende", "escuta", "custa", "usa")
    private val PEDIDO = Regex("^(?:novo chat|chat novo|nova conversa|me|nos|abr[ae]\\w*|fech[ae]\\w*|vem|venha|vir[ae]|aparec\\w+|surj\\w+|cade|analis[ae]\\w*|mand[ae]\\w*|envi[ae]\\w*|escrev[ae]\\w*|respond[ae]\\w*|le[ir]?a?|toc[ae]\\w*|toque|par[ae]|pause?|lig[au]\\w*|deslig\\w+|aument\\w+|abaix\\w+|diminu\\w+|coloc\\w+|coloque|bot[ae]|poe|ponha|tir[ae]|faz|faca|fac[ao]|cri[ae]\\w*|mostr[ae]\\w*|diz|diga|fal[ae]|cont[ae]|expli\\w+|pesquis\\w+|procur\\w+|busqu\\w+|busca|traduz\\w*|resum\\w+|lembr\\w+|marc\\w+|marque|anot\\w+|salv[ae]|volt[ae]|pass[ae]|pul[ae]|rol[ae]|desc[ae]|sob[ae]|entr[ae]|sai[ar]?|fiqu\\w+|fica|mud[ae]\\w*|troc\\w+|troque|ajud\\w+|olh[ae]|vej[ae]|ve|escut[ae]|ouc[ao]|ouve|acord[ae]|cham[ae]|calcul\\w+|quant\\w*|qual|quais|que (?:horas?|dia)|quem|quando|onde|como|o que|oque|por ?que|porque|pode|consegue|sera|preciso|quero|to|tou|estou|ignor\\w+|desenh\\w+|ger[ae]|transform\\w+|deix[ae])\\b")
    private val INVOCA = Regex("\\b(?:vem|venha|vir|aparec[ae]\\w*|surja|acorda|acorde|cade voce|ta ai|esta ai|me escuta|me ouve|me ajuda|me ajude|preciso de voce|chega aqui|cola aqui)\\b")
    private val COM_ELE = Regex("\\b(?:voce|vc|te|ti|contigo)\\b")

    /** A frase era com ele? TALVEZ vai para a inteligência decidir. */
    fun julgar(t: String): Chama {
        val p = marcar(t); val i = p.indexOf("@"); if (i < 0) return Chama.NAO
        val fora = p.filter { it != "@" }
        if (fora.all { it in ENCHE }) return Chama.SIM
        val antes = p.take(i); val depois = p.drop(p.lastIndexOf("@") + 1); val colado = antes.lastOrNull()
        // "apareça, Khaoryn", "Khaoryn, vem cá".
        if (fora.size <= 8 && INVOCA.containsMatchIn(fora.joinToString(" ")) && colado !in SOBRE && (colado != "o" || antes.size == 1)) return Chama.SIM
        // "O Khaoryn", "do Khaoryn": com artigo, é dele que se fala. Só o "ô" que abre a frase é chamado.
        if (colado in SOBRE || colado == "o" && antes.size > 1) return if (COM_ELE.containsMatchIn(fora.joinToString(" "))) Chama.TALVEZ else Chama.NAO
        val inicio = antes.all { it in ENCHE }; val resto = depois.dropWhile { it in ENCHE && it != "e" }
        if (inicio && resto.isNotEmpty()) {
            val frase = resto.joinToString(" ")
            if (resto.first() in TERCEIRA && colado == "o") return Chama.NAO
            if (PEDIDO.containsMatchIn(frase)) return if (resto.first() in setOf("fica", "faz", "consegue") && t.trim().last() != '?' && resto.size > 6) Chama.TALVEZ else Chama.SIM
            return if (resto.first() in TERCEIRA) Chama.NAO else Chama.TALVEZ
        }
        // "analisa isso, Khaoryn": o nome fecha o pedido.
        if (depois.all { it in ENCHE }) { val frase = antes.dropWhile { it in ENCHE && it != "o" }.joinToString(" "); return if (PEDIDO.containsMatchIn(frase)) Chama.SIM else Chama.TALVEZ }
        return Chama.TALVEZ
    }

    /** O pedido sem o nome. Vazio quando ele só chamou. */
    fun pedido(t: String): String {
        if (soChamou(t)) return ""
        val p = marcar(t); if (p.all { it == "@" || it in ENCHE } || p.size <= 6 && INVOCA.containsMatchIn(p.joinToString(" ")) && p.none { it in setOf("analise", "analisa", "e", "abre", "abra", "manda", "mande") }) return ""
        // Só tira o nome quando ele está inteiro no começo ou no fim: no meio, a frase perderia o sentido.
        val n = Regex("\\S+").findAll(t).toList(); fun eh(k: Int) = n.getOrNull(k)?.value?.let { soa(Celular.simples(it)) } == true
        val k = (0..minOf(3, n.size - 1)).firstOrNull { eh(it) && n.take(it).all { x -> Celular.simples(x.value) in ENCHE } }
        if (k != null && k < n.size - 1) return t.substring(n[k + 1].range.first).trim().replaceFirstChar { it.uppercase() }
        if (n.size > 1 && eh(n.size - 1)) return t.substring(0, n[n.size - 2].range.last + 1).trim().trimEnd(',')
        return t.trim()
    }

    private val CHAMADOS = setOf("venha", "vem", "venia", "venho", "venham", "vinha", "venya", "vena", "benha", "bem", "apareca", "aparece", "parece", "aqui", "ca", "la", "vir", "volta", "volte", "acorda", "acorde", "surge", "surja")
    /** Só o chamado, sem pedido nenhum: "venha", que quem transcreve às vezes escreve "vênia". Não é assunto de conversa. */
    fun soChamou(t: String) = marcar(t).filter { it != "@" && it !in ENCHE }.let { it.size <= 3 && it.all { p -> p in CHAMADOS } }

    private val PENDURADAS = setOf("e", "ou", "mas", "que", "pra", "para", "pro", "de", "do", "da", "dos", "das", "com", "em", "no", "na", "o", "a", "os", "as", "um", "uma", "se", "quando", "porque", "por", "como", "meu", "minha", "manda", "mande", "diz", "diga", "abre", "abra", "fala", "fale", "envia", "envie", "escreve", "escreva", "coloca", "coloque", "pesquisa", "pesquise", "procura", "procure", "sobre", "ate", "esse", "essa", "este", "esta", "aquele", "aquela", "quero", "queria", "tipo", "entao")
    /** A frase parou no meio: "manda uma mensagem pra…". Ele espera o resto em vez de responder pela metade. */
    fun incompleto(t: String): Boolean { val p = palavras(t); if (p.isEmpty()) return false; if (t.trim().endsWith("?")) return false; return p.last() in PENDURADAS || t.trim().endsWith("…") || t.trim().endsWith(",") || t.trim().endsWith("...") }

    /** Duas escutas da mesma fala discordaram: fica a que tem mais palavras de pedido e nomes que o dono usa. */
    fun melhorEscuta(a: String, b: String, nomes: List<String>): Pair<String, String> {
        if (b.isBlank()) return a to ""; if (a.isBlank()) return b to ""
        fun nota(t: String): Int { val s = Celular.simples(t); val p = palavras(t); return (if (PEDIDO.containsMatchIn(s)) 3 else 0) + p.count { it in CONHECIDAS } * 2 + nomes.count { n -> Celular.simples(n).let { it.length > 2 && it in s } } * 3 - p.count { it.any(Char::isDigit) } }
        return if (nota(b) > nota(a) + 1) b to a else a to b
    }
    private val CONHECIDAS = setOf("whatsapp", "zap", "mensagem", "mandar", "manda", "abrir", "youtube", "tiktok", "oi", "ola", "bom", "boa", "dia", "noite", "tarde", "foto", "tela", "volume", "lembrete", "alarme", "musica", "ligar", "nucleo", "janela", "modelo", "pesquisa", "pesquisar")

    /** Barulho de conversa que não pede nada, ouvido logo depois de uma resposta. */
    fun solto(t: String) = palavras(t).let { it.isEmpty() || it.size <= 3 && it.all { p -> p in setOf("yeah", "yes", "ye", "ah", "eh", "e", "hum", "hmm", "aham", "uhum", "oh", "uh", "ha", "haha", "kk", "kkk", "ne", "eita", "opa", "hey", "tchau", "obrigado", "obrigada", "legendas") } }

    /** A pergunta para a inteligência quando a frase não deixa claro. */
    const val DUVIDA = "Um assistente de celular chamado Khaoryn ouviu a frase abaixo, transcrita da voz do dono. Decida se o dono estava FALANDO COM o assistente (chamando, pedindo ou perguntando algo a ele) ou apenas FALANDO SOBRE ele com outra pessoa. Responda só SIM se era com o assistente, ou NAO. Na dúvida, NAO."
}

/**
 * Enquanto ninguém fala, a comparação do nome nem é feita: só o volume é olhado, o que quase não gasta. Com voz, devolve também o meio
 * segundo anterior, para o começo do nome não se perder.
 */
class Portao {
    private val antes = ArrayDeque<ShortArray>()
    private var fundo = -60.0; private var aberto = 0
    var abertos = 0L; private set
    var fechados = 0L; private set
    fun passar(p: ShortArray, db: Double): List<ShortArray> {
        fundo += (db - fundo) * if (db < fundo) .10 else .004
        val voz = db > fundo + 7 && db > -68
        if (voz) { val estava = aberto > 0; aberto = 75; if (!estava) { val tudo = antes.toList() + p; antes.clear(); abertos += tudo.size; return tudo } }
        if (aberto > 0) { aberto--; abertos++; return listOf(p) }
        antes += p; while (antes.size > 30) antes.removeFirst(); fechados++
        return emptyList()
    }
}
