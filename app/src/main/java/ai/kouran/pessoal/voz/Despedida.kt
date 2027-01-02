package ai.kouran.pessoal.voz

/** "Já chega" cala e recolhe a janela. "Vai embora" tira ele da tela. Uma coisa não é a outra: ele só some quando o dono manda sumir. */
object Despedida {
    private const val ANTES = "^(?:(?:ok|ta bom|ta|certo|beleza|valeu|obrigad[oa]|entao|${ai.kouran.pessoal.Chamado.NOME}|ai|pode|agora) )*"
    private const val DEPOIS = "(?: (?:por hoje|por agora|agora|ja|obrigad[oa]|${ai.kouran.pessoal.Chamado.NOME}|ai|ia|valeu|da tela|daqui|por favor))*$"
    private val CALA = Regex(ANTES + "(?:ja chega|chega|era so isso|e so isso|so isso|fecha(?: a janela)?|pode fechar(?: a janela)?|fech(?:a|ar) a janela|minimiz[ae]r?(?: a janela)?)" + DEPOIS)
    private val SOME = Regex(ANTES + "(?:ir(?: embora)?|pode ir(?: embora)?|vai embora|va embora|vai la|sai(?:r)?(?: da tela)?|some(?: da tela)?|sumir|suma|tchau|ate mais|ate logo|para de ouvir)" + DEPOIS)
    private fun liso(t: String) = ai.kouran.pessoal.acao.Celular.simples(t).replace(Regex("\\s+"), " ").trim()
    /** Recolhe e cala, mas o núcleo continua onde estava. */
    fun cala(texto: String) = CALA.matches(liso(texto))
    /** Sai da tela até ser chamado de novo. */
    fun some(texto: String) = SOME.matches(liso(texto))
    fun eh(texto: String) = cala(texto) || some(texto)
}
