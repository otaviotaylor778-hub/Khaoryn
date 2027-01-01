package ai.kouran.pessoal.fora

import ai.kouran.pessoal.acao.Celular

/** O que estava escrito em uma tela. {@code proibida} explica por que o conteúdo não foi lido. */
data class TelaLida(val app: String, val texto: String, val proibida: String = "")

/** Regras de quando ler e agir, sem nada do Android, para serem testadas à parte. */
object RegrasDoOlho {
    private val DINHEIRO = Regex("bank|banco|banc[oa]|nubank|com\\.nu\\.|\\bnu\\b|itau|bradesco|santander|caixa|\\binter\\b|c6bank|picpay|mercadopago|pagbank|pagseguro|paypal|wallet|carteira|invest|corretora|binance|cripto|crypto|neon|will", RegexOption.IGNORE_CASE)
    private val SERIO = Regex("envi|mand|publi|post|compr|pag|transf|exclu|apag|delet|remov|cancel|confirm|assin|contrat|lig[au]|chamar|aceit|permit|autoriz|send|buy|pay|delete|remove|confirm|accept|allow|submit|sair|desinstal|format", RegexOption.IGNORE_CASE)
    /** Gasta, apaga ou autoriza: pergunta sempre, mesmo que o dono já tenha falado. */
    private val GRAVE = Regex("compr|pag|transf|exclu|apag|delet|remov|assin|contrat|permit|autoriz|buy|pay|delete|remove|allow|desinstal|format|doar|pix", RegexOption.IGNORE_CASE)
    private val MANDA = Regex("\\b(?:envi\\w*|mand\\w*|dig[ao]|diz\\w*|fal[ae]\\w*|respond\\w*|escrev\\w*|avis\\w*)\\b")
    private val TOCA = Regex("\\b(?:toqu\\w*|toca\\w*|clic\\w*|cliqu\\w*|apert\\w*|pression\\w*)\\b")

    fun deDinheiro(pacote: String, nome: String) = DINHEIRO.containsMatchIn(pacote) || DINHEIRO.containsMatchIn(Celular.simples(nome))
    fun serio(botao: String) = SERIO.containsMatchIn(Celular.simples(botao))

    private fun junto(t: String) = " " + Celular.simples(t).replace(Regex("\\s+"), " ") + " "

    /** O dono já disse, com as palavras dele, para quem e o quê. Perguntar de novo só atrapalha. */
    fun jaMandou(pedido: String, pessoa: String, texto: String): Boolean {
        val p = junto(pedido); val t = junto(texto)
        return t.isNotBlank() && MANDA.containsMatchIn(p) && t in p && (simesmo(pessoa) && simesmo(pedido) || junto(pessoa).isNotBlank() && junto(pessoa) in p)
    }

    private val FAZ = Regex("\\b(?:post[ea]\\w*|public\\w*|curt[ea]\\w*|coment\\w*|sig[ao]\\w*|segu[ei]\\w*|lig[au]\\w*|aceit\\w*|confirm\\w*|cancel\\w*|chama\\w*|compartilh\\w*)\\b")
    /** No modo direto, basta o dono ter dito para quem: o texto pode ser escrito pela IA ("avise a Ana que vou atrasar"). A pessoa nunca é escolhida por ela. */
    fun mandouPara(pedido: String, pessoa: String) = junto(pedido).let { p -> MANDA.containsMatchIn(p) && (simesmo(pessoa) && simesmo(pedido) || junto(pessoa).isNotBlank() && junto(pessoa) in p) }
    /** "Diz que já vou": uma ordem de escrever, mesmo sem repetir para quem. */
    fun mandou(pedido: String) = MANDA.containsMatchIn(junto(pedido))
    /** No modo direto, um botão comum vale quando o dono deu uma ordem. Gastar, apagar e autorizar sempre perguntam. */
    fun mandouFazer(pedido: String, botao: String) = junto(pedido).let { p -> MANDA.containsMatchIn(p) || TOCA.containsMatchIn(p) || FAZ.containsMatchIn(p) } && !GRAVE.containsMatchIn(Celular.simples(botao))

    /** "Toque em Enviar" já é o sim para o botão Enviar. Para gastar ou apagar, não basta. */
    fun jaPediuToque(pedido: String, botao: String) = junto(pedido).let { p -> TOCA.containsMatchIn(p) && junto(botao).isNotBlank() && junto(botao) in p } && !GRAVE.containsMatchIn(Celular.simples(botao))

    private val EU = Regex("\\b(?:mim|eu mesmo|eu mesma|comigo|meu whatsapp|meu zap|meu proprio|pra eu|voce)\\b")
    /** "Manda pra mim": a conversa do WhatsApp com o próprio dono. */
    fun simesmo(texto: String) = EU.containsMatchIn(Celular.simples(texto))

    sealed interface Achado { data class Um(val nome: String) : Achado; data class Varios(val nomes: List<String>) : Achado; data object Nenhum : Achado }

    /** Escolhe a pessoa certa entre os nomes que apareceram. Na dúvida, devolve todos para o dono decidir. */
    fun pessoa(pedida: String, nomes: List<String>): Achado {
        val eu = simesmo(pedida)
        val p = Celular.simples(pedida)
        val todos = nomes.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (eu) return todos.firstOrNull { Regex("\\((?:voc[eê]|you)\\)\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(it) }?.let { Achado.Um(it) } ?: Achado.Nenhum
        if (p.isEmpty()) return Achado.Nenhum
        val iguais = todos.filter { Celular.simples(it).replace(Regex("\\s+"), " ") == p }
        if (iguais.size == 1) return Achado.Um(iguais[0])
        val perto = iguais.ifEmpty { todos.filter { n -> val s = Celular.simples(n); p.split(' ').all { parte -> s.split(' ').any { it.startsWith(parte) } } } }
        return when (perto.size) { 0 -> Achado.Nenhum; 1 -> Achado.Um(perto[0]); else -> Achado.Varios(perto.take(6)) }
    }
}
