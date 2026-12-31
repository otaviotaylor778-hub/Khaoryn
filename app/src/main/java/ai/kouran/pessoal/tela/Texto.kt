package ai.kouran.pessoal.tela

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pedaços de uma resposta em Markdown. Só o que os modelos usam de verdade. */
sealed interface Bloco {
    data class Paragrafo(val texto: String) : Bloco
    data class Titulo(val nivel: Int, val texto: String) : Bloco
    data class Item(val marca: String, val recuo: Int, val texto: String) : Bloco
    data class Codigo(val lingua: String, val texto: String) : Bloco
    data class Tabela(val linhas: List<List<String>>) : Bloco
    data class Citacao(val texto: String) : Bloco
    data object Linha : Bloco
}

private val TITULO = Regex("(#{1,6})\\s+(.+)")
private val ITEM = Regex("(\\s*)([-*+•]|\\d{1,3}[.)])\\s+(.*)")
private val DIVISORIA = Regex("\\s*\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)*\\|?\\s*")

fun separar(texto: String): List<Bloco> {
    val linhas = texto.lines()
    val blocos = ArrayList<Bloco>()
    val corrido = ArrayList<String>()
    fun fechar() { if (corrido.isNotEmpty()) blocos += Bloco.Paragrafo(corrido.joinToString("\n")); corrido.clear() }
    var i = 0
    while (i < linhas.size) {
        val linha = linhas[i]
        val item = ITEM.matchEntire(linha)
        val titulo = TITULO.matchEntire(linha.trim())
        when {
            linha.trimStart().startsWith("```") -> {
                fechar()
                val fim = (i + 1 until linhas.size).firstOrNull { linhas[it].trim() == "```" } ?: linhas.size
                blocos += Bloco.Codigo(linha.trim().removePrefix("```").trim(), linhas.subList(i + 1, fim).joinToString("\n"))
                i = fim
            }
            linha.isBlank() -> fechar()
            titulo != null -> { fechar(); blocos += Bloco.Titulo(titulo.groupValues[1].length, titulo.groupValues[2].trimEnd('#', ' ')) }
            linha.trim().matches(Regex("([-*_])\\s*(\\1\\s*){2,}")) -> { fechar(); blocos += Bloco.Linha }
            item != null -> { fechar(); blocos += Bloco.Item(if (item.groupValues[2][0].isDigit()) item.groupValues[2] else "•", item.groupValues[1].length / 2, item.groupValues[3]) }
            linha.trimStart().startsWith(">") -> { fechar(); blocos += Bloco.Citacao(linha.trimStart().removePrefix(">").trim()) }
            linha.contains('|') && i + 1 < linhas.size && linhas[i + 1].contains('|') && DIVISORIA.matches(linhas[i + 1]) -> {
                fechar()
                fun celulas(l: String) = l.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }
                val fim = (i + 2 until linhas.size).firstOrNull { !linhas[it].contains('|') } ?: linhas.size
                blocos += Bloco.Tabela(listOf(celulas(linha)) + linhas.subList(i + 2, fim).map(::celulas))
                i = fim - 1
            }
            else -> corrido += linha.trim()
        }
        i++
    }
    fechar()
    return blocos
}

private val ENFASE = Regex("`([^`\n]+)`|\\*\\*(.+?)\\*\\*|__(.+?)__|(?<![\\w*])\\*(?!\\s)([^*\n]+)(?<!\\s)\\*(?![\\w*])|~~(.+?)~~|\\[([^]\n]+)]\\(<?(https?://[^)\\s>]+)>?\\)|(https?://[^\\s<>()\\]]+[^\\s<>()\\].,;:!?])")

fun enfeitar(texto: String): AnnotatedString = buildAnnotatedString {
    var antes = 0
    val link = TextLinkStyles(SpanStyle(color = Cores.lavanda, textDecoration = TextDecoration.Underline))
    for (achado in ENFASE.findAll(texto)) {
        append(texto.substring(antes, achado.range.first))
        antes = achado.range.last + 1
        val g = achado.groupValues
        when {
            g[1].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Cores.cartaoAlto, color = Cores.lavanda)) { append(g[1]) }
            g[2].isNotEmpty() || g[3].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(enfeitar(g[2] + g[3])) }
            g[4].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[4]) }
            g[5].isNotEmpty() -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(g[5]) }
            g[6].isNotEmpty() -> withLink(LinkAnnotation.Url(g[7], link)) { append(g[6]) }
            else -> withLink(LinkAnnotation.Url(g[8], link)) { append(g[8]) }
        }
    }
    append(texto.substring(antes))
}

@Composable
fun TextoRico(texto: String, copiar: (String) -> Unit) {
    val blocos = remember(texto) { separar(texto) }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        for (b in blocos) when (b) {
            is Bloco.Paragrafo -> Corrido(b.texto)
            is Bloco.Titulo -> Text(enfeitar(b.texto), Modifier.padding(top = 4.dp).semantics { heading() }, Cores.branco, fontSize = (if (b.nivel <= 2) 20 else 17).sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp)
            is Bloco.Item -> Row(Modifier.padding(start = (b.recuo * 16).dp), Arrangement.spacedBy(9.dp)) { Text(b.marca, color = Cores.violeta, fontSize = 16.sp, lineHeight = 24.sp); Corrido(b.texto) }
            is Bloco.Citacao -> Row(Modifier.border(1.dp, Cores.borda, RoundedCornerShape(10.dp)).padding(12.dp, 8.dp)) { Corrido(b.texto) }
            is Bloco.Codigo -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Cores.fundo).border(1.dp, Cores.borda, RoundedCornerShape(12.dp))) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(b.lingua.ifEmpty { "código" }, color = Cores.suave, fontSize = 13.sp)
                    BotaoSolto(Icones.copiar, "Copiar código") { copiar(b.texto) }
                }
                Text(b.texto, Modifier.horizontalScroll(rememberScrollState()).padding(14.dp, 0.dp, 14.dp, 14.dp), Cores.branco, fontSize = 13.sp, fontFamily = FontFamily.Monospace, lineHeight = 19.sp, softWrap = false)
            }
            is Bloco.Tabela -> Column(Modifier.horizontalScroll(rememberScrollState()).clip(RoundedCornerShape(12.dp)).border(1.dp, Cores.borda, RoundedCornerShape(12.dp))) {
                val colunas = b.linhas.maxOf { it.size }
                b.linhas.forEachIndexed { n, linha ->
                    Row(Modifier.background(if (n == 0) Cores.cartaoAlto else Cores.cartao)) {
                        for (c in 0 until colunas) Text(enfeitar(linha.getOrElse(c) { "" }), Modifier.widthIn(min = 130.dp, max = 130.dp).padding(10.dp, 8.dp), Cores.branco, fontSize = 14.sp, fontWeight = if (n == 0) FontWeight.SemiBold else null)
                    }
                }
            }
            Bloco.Linha -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Cores.borda).padding(top = 1.dp)) {}
        }
    }
}

@Composable
private fun Corrido(texto: String) = Text(enfeitar(texto), color = Cores.branco, fontSize = 16.sp, lineHeight = 24.sp)
