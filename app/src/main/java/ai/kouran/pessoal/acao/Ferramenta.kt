package ai.kouran.pessoal.acao

import ai.kouran.pessoal.anexo.Anexo
import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale

/** {@code foto} vai junto para os modelos que enxergam. */
data class Feito(val texto: String, val fontes: List<Anexo> = emptyList(), val foto: Anexo? = null,
    /** Um passo na tela que deu certo, escrito de um jeito que sirva da próxima vez. */
    val passo: String = "")

/** Algo que o modelo pode pedir para o app fazer. {@code confirmar} recebe os dados e o que o dono escreveu, e devolve a pergunta quando a ação precisa do sim do dono. */
class Ferramenta(val nome: String, val uso: String, val etapa: String, val confirmar: (String, String) -> String? = { _, _ -> null },
    /** Falso quando o pedido do dono nem fala do assunto: é o modelo inventando. */
    val cabe: (String) -> Boolean = { true }, val usar: suspend (String) -> Feito)

/** O modelo pede uma ferramenta escrevendo uma linha marcada. Funciona com qualquer modelo, inclusive o do celular. */
object Ferramentas {
    private val PEDIDO = Regex("\\[{1,2}\\s*usar\\s*:\\s*([\\p{L}_]+)\\s*(?:\\|\\s*(.*?))?\\s*](?:]|\\s*$)", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    /** Os nomes que existem. Um modelo que escreve [[pesquisar | x]], sem o "usar", também está pedindo a ferramenta. */
    @Volatile var nomes: Set<String> = emptySet()
    private val CURTO = Regex("\\[{1,2}\\s*([\\p{L}_]{4,})\\s*(?:[|:]\\s*(.*?))?\\s*](?:]|\\s*$)", RegexOption.DOT_MATCHES_ALL)
    private val SEM_COLCHETE = Regex("(?m)^\\s*`{0,3}usar\\s*:\\s*([\\p{L}_]+)\\s*(?:\\|\\s*(.*?))?`{0,3}\\s*$", RegexOption.IGNORE_CASE)
    private val JSON = Regex("\\{\\s*\"(?:name|tool|function)\"\\s*:\\s*\"([\\w]+)\"\\s*,\\s*\"(?:arguments|parameters|input)\"\\s*:\\s*(\\{.*?\\}|\".*?\")\\s*\\}", RegexOption.DOT_MATCHES_ALL)

    fun pedida(resposta: String): Pair<String, String>? {
        PEDIDO.find(resposta)?.let { return it.groupValues[1].lowercase() to it.groupValues[2].trim().take(12_000) }
        CURTO.findAll(resposta).firstOrNull { it.groupValues[1].lowercase() in nomes }?.let { return it.groupValues[1].lowercase() to it.groupValues[2].trim().take(12_000) }
        SEM_COLCHETE.find(resposta)?.takeIf { it.groupValues[1].lowercase() in nomes }?.let { return it.groupValues[1].lowercase() to it.groupValues[2].trim().take(12_000) }
        JSON.find(resposta)?.takeIf { it.groupValues[1].lowercase() in nomes }?.let { m -> return m.groupValues[1].lowercase() to Regex(":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(m.groupValues[2].let { if (it.startsWith("{")) it else ":$it" }).joinToString(" | ") { it.groupValues[1].replace("\\n", "\n").replace("\\\"", "\"") }.take(12_000) }
        return null
    }

    /** Um pedido que sobrou no fim não é resposta. */
    fun semPedido(t: String): String { var r = PEDIDO.replace(t, ""); r = CURTO.replace(r) { if (it.groupValues[1].lowercase() in nomes) "" else it.value }; r = SEM_COLCHETE.replace(r) { if (it.groupValues[1].lowercase() in nomes) "" else it.value }; return JSON.replace(r) { if (it.groupValues[1].lowercase() in nomes) "" else it.value }.trim() }

    fun explicar(quais: List<Ferramenta>) = if (quais.isEmpty()) "" else "Ferramentas do app. Quando uma delas for necessária, responda SÓ com a linha [[usar: nome | dados]], sem mais nada, e espere o resultado. " +
        "Use uma por vez, só quando o pedido precisar. Um pedido com vários passos usa várias, uma depois da outra, até terminar. Nunca diga que fez algo sem o resultado confirmar, e não peça permissão em texto: o app pergunta quando precisa.\n" + quais.joinToString("\n") { "- ${it.nome}: ${it.uso}" }

    val calcular = Ferramenta("calcular", "contas exatas. Ex.: [[usar: calcular | 15% de 230 + 12^2]]", "Calculando…") { conta -> Feito(try { "$conta = ${Calculadora.contar(conta)}" } catch (erro: IllegalArgumentException) { "Não consegui fazer esta conta: ${erro.message}" }) }
}

/** Contas com números decimais exatos. Aceita vírgula ou ponto, parênteses, porcentagem, potência e raiz. */
object Calculadora {
    fun contar(conta: String): String {
        val limpa = conta.lowercase().replace("r$", "").replace(Regex("(\\d)\\.(?=\\d{3}(?:\\D|$))"), "$1").replace(',', '.').replace("×", "*").replace("x", "*").replace("÷", "/").replace("−", "-").replace("**", "^").replace("√", "raiz")
            .replace(Regex("(\\d+(?:\\.\\d+)?)\\s*%\\s*d[aeo]\\s*"), "($1/100)*")
        val leitor = Leitor(limpa.filterNot { it.isWhitespace() })
        val valor = leitor.soma()
        require(leitor.acabou()) { "não entendi “${leitor.resto()}”" }
        return valor.round(MathContext(15)).stripTrailingZeros().toPlainString().replace('.', ',')
    }

    private class Leitor(val t: String) {
        var i = 0
        fun acabou() = i >= t.length
        fun resto() = t.drop(i).take(20)
        fun tem(c: Char) = (i < t.length && t[i] == c).also { if (it) i++ }
        private var porcento = false
        /** Como na calculadora do celular: 100 + 10% é 110. */
        fun soma(): BigDecimal {
            var v = vezes()
            while (true) { val mais = tem('+'); if (!mais && !tem('-')) return v; val d = vezes(); val muda = if (porcento) v.multiply(d) else d; v = if (mais) v.add(muda) else v.subtract(muda) }
        }
        fun vezes(): BigDecimal {
            var v = potencia()
            while (true) v = if (tem('*')) v.multiply(potencia()).also { porcento = false } else if (tem('/')) { val d = potencia(); require(d.signum() != 0) { "divisão por zero" }; porcento = false; v.divide(d, MathContext.DECIMAL128) } else return v
        }
        fun potencia(): BigDecimal {
            if (tem('-')) return potencia().negate()
            var v = numero()
            porcento = false
            while (tem('%')) { v = v.divide(BigDecimal(100)); porcento = true }
            if (!tem('^')) return v
            val e = potencia()
            return if (e.stripTrailingZeros().scale() <= 0 && e.abs() <= BigDecimal(9_999)) { val p = v.pow(e.abs().toInt(), MathContext.DECIMAL128); if (e.signum() >= 0) p else { require(p.signum() != 0) { "divisão por zero" }; BigDecimal.ONE.divide(p, MathContext.DECIMAL128) } }
            else real(Math.pow(v.toDouble(), e.toDouble()))
        }
        fun numero(): BigDecimal {
            if (t.startsWith("raiz", i)) { i += 4; val v = numero(); require(v.signum() >= 0) { "raiz de número negativo" }; return v.sqrt(MathContext.DECIMAL128) }
            if (tem('(')) { val v = soma(); require(tem(')')) { "falta fechar parênteses" }; return v }
            val de = i
            while (i < t.length && (t[i].isDigit() || t[i] == '.')) i++
            require(i > de) { if (acabou()) "a conta está incompleta" else "não entendi “${resto()}”" }
            return t.substring(de, i).toBigDecimalOrNull() ?: throw IllegalArgumentException("número estranho")
        }
        fun real(d: Double): BigDecimal { require(d.isFinite()) { "resultado grande demais" }; return BigDecimal(String.format(Locale.US, "%.15g", d)) }
    }
}
