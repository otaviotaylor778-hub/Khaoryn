package ai.kouran.pessoal.anexo

import java.text.Normalizer

/** Separa, de uma página comprida, os parágrafos que respondem à pergunta. Sem rede, para ser testado à parte. */
object Leitura {
    private val COMUNS = "para como quando onde qual quais quem sobre isso esse essa este esta com uma uns das dos que por mais melhor fazer faca".split(" ").toSet()
    private val LIXO = Regex("cookie|assine|newsletter|publicidade|leia tamb[eé]m|veja tamb[eé]m|compartilh|todos os direitos|pol[ií]tica de privacidade|fa[cç]a login|cadastre-se|siga-nos|whatsapp do", RegexOption.IGNORE_CASE)
    private fun liso(t: String) = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    fun palavras(t: String) = liso(t).split(Regex("[^a-z0-9]+")).filter { it.length > 3 && it !in COMUNS }.map { it.take(6) }.toSet()

    /** Os trechos mais úteis, na ordem em que aparecem na página, até {@code maximo} letras. */
    fun melhor(texto: String, procuradas: Set<String>, maximo: Int): String {
        val limpo = texto.replace(Regex("!?\\[([^\\]]*)]\\([^)]*\\)"), "$1").replace(Regex("[ \\t]+"), " ")
        val partes = limpo.split(Regex("\\n\\s*\\n|\\n(?=[#*-])")).map { it.trim() }.filter { it.length > 25 && !LIXO.containsMatchIn(it) }.distinct()
        if (partes.isEmpty()) return limpo.trim().take(maximo)
        val notas = partes.mapIndexed { i, p -> val n = palavras(p).count { it in procuradas }; i to n * 3.0 + (if (Regex("\\d").containsMatchIn(p)) 1 else 0) + (if (p.length in 120..900) 1.5 else 0.0) - i * .01 }
        val ficam = sortedSetOf<Int>(); var soma = 0
        for ((i, _) in notas.sortedByDescending { it.second }) { val t = minOf(partes[i].length, 1_200); if (soma + t > maximo && soma > 0) continue; ficam += i; soma += t; if (soma >= maximo) break }
        return ficam.joinToString("\n") { partes[it].take(1_200) }.take(maximo)
    }
}
