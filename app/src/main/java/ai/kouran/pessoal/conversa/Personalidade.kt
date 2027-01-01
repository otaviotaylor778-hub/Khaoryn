package ai.kouran.pessoal.conversa

/** O temperamento que o dono montou. Cada traço vai de 0 a 4, e 2 é o meio. */
data class Personalidade(val humor: Int = 2, val tamanho: Int = 2, val formal: Int = 2, val carinho: Int = 2, val iniciativa: Int = 2, val energia: Int = 2) {
    fun escrever() = listOf(humor, tamanho, formal, carinho, iniciativa, energia).joinToString(",")
    /** Quanto o núcleo se agita: calmo passeia devagar, elétrico não para quieto. */
    val agito get() = listOf(.45f, .7f, 1f, 1.5f, 2.2f)[energia]

    /** O que vai para o modelo. O meio não diz nada, para não gastar palavras. */
    fun texto() = listOf(
        listOf("Seja sério, sem piadas.", "Humor raro e discreto.", "", "Use humor leve quando couber.", "Seja brincalhão e espirituoso, com piadas no ponto, sem atrapalhar a resposta.")[humor],
        listOf("Responda no mínimo de palavras possível.", "Prefira respostas curtas.", "", "Explique com um pouco mais de detalhe.", "Dê respostas completas, com contexto, exemplos e próximos passos.")[tamanho],
        listOf("Fale bem informal, com gírias brasileiras naturais.", "Fale de um jeito bem informal, com contrações como tá, pra e cê.", "Fale natural e próximo, como um amigo no WhatsApp, sem formalidade.", "Use linguagem cuidada.", "Use linguagem formal e profissional.")[formal],
        listOf("Seja objetivo e neutro, sem frases de carinho.", "", "", "Seja caloroso e encorajador.", "Seja muito caloroso e próximo, comemorando as conquistas dele, sem exagerar nem bajular.")[carinho],
        listOf("Faça só o que foi pedido, sem sugestões.", "Sugira algo só quando for importante.", "", "Ofereça uma sugestão útil quando fizer sentido.", "Tenha iniciativa: antecipe problemas e proponha o próximo passo.")[iniciativa],
    ).filter { it.isNotEmpty() }.joinToString(" ")

    companion object {
        val TRACOS = listOf(Triple("Humor", "Sério", "Brincalhão"), Triple("Respostas", "Curtas", "Detalhadas"), Triple("Linguagem", "Gírias", "Formal"), Triple("Carinho", "Neutro", "Caloroso"), Triple("Iniciativa", "Só o pedido", "Antecipa"), Triple("Energia do núcleo", "Calmo", "Elétrico"))
        val PRONTAS = listOf("Equilibrado" to Personalidade(), "Parceiro" to Personalidade(3, 2, 1, 4, 3, 3), "Direto" to Personalidade(1, 0, 2, 1, 1, 1), "Profissional" to Personalidade(0, 2, 4, 1, 3, 1), "Mentor" to Personalidade(2, 4, 2, 3, 4, 2), "Zoeiro" to Personalidade(4, 1, 0, 3, 2, 4))
        fun ler(t: String): Personalidade = t.split(",").mapNotNull { it.trim().toIntOrNull()?.coerceIn(0, 4) }.takeIf { it.size == 6 }?.let { de(it) } ?: Personalidade()
        fun de(v: List<Int>) = Personalidade(v[0], v[1], v[2], v[3], v[4], v[5])
    }
    fun lista() = listOf(humor, tamanho, formal, carinho, iniciativa, energia)
}
