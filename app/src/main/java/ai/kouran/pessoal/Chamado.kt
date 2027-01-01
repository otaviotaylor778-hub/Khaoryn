package ai.kouran.pessoal

/** O nome do assistente em um lugar só. */
object Chamado {
    const val OFICIAL = "Khaoryn"
    /** Como ele é dito em voz alta. As vozes em português não sabem ler a escrita. */
    const val FALADO = "Caórin"
    /** As formas que aparecem em texto sem acento: como o dono escreve, como quem transcreve ouve e o nome antigo. */
    const val NOME = "(?:kouran\\w*|(?:kh|k|c)h?a[ou]h?r[iy]\\w{0,2})"
    private val ESCRITO = Regex("\\bKhaoryn\\b", RegexOption.IGNORE_CASE)
    fun falar(texto: String) = ESCRITO.replace(texto, FALADO)
}
