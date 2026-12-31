package ai.kouran.pessoal.anexo

import java.io.InputStream
import java.util.zip.ZipInputStream

/** Tira o texto de arquivos comuns, sem biblioteca e sem mandar o arquivo para ninguém. */
object Documento {
    const val MAXIMO = 60_000
    private val TEXTO = setOf("txt", "md", "csv", "tsv", "json", "xml", "yaml", "yml", "html", "htm", "log", "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "css", "c", "cpp", "h", "cs", "go", "rs", "rb", "php", "sh", "sql", "ini", "toml", "gradle", "srt", "vtt", "ics")

    fun final(nome: String) = nome.substringAfterLast('.', "").lowercase()
    fun ehTexto(nome: String, tipo: String) = final(nome) in TEXTO || tipo.startsWith("text/") || tipo == "application/json"
    fun ehOffice(nome: String) = final(nome) in setOf("docx", "xlsx", "pptx")

    fun texto(entrada: InputStream): String {
        val bytes = entrada.readNBytes(4 * MAXIMO)
        val utf = String(bytes, Charsets.UTF_8)
        val certo = if (utf.dropLast(1).count { it == '\uFFFD' } > utf.length / 500) String(bytes, Charsets.ISO_8859_1) else utf
        return certo.removePrefix("\uFEFF").take(MAXIMO)
    }

    /** Word, Excel e PowerPoint são pacotes com XML dentro. */
    fun office(nome: String, entrada: InputStream): String {
        val partes = java.util.TreeMap<String, String>(compareBy<String> { Regex("\\d+").find(it.substringAfterLast('/'))?.value?.toInt() ?: 0 }.thenBy { it })
        ZipInputStream(entrada).use { z ->
            var sobra = 40_000_000L
            while (true) {
                val e = z.nextEntry ?: break
                val quer = e.name == "word/document.xml" || e.name == "xl/sharedStrings.xml" || e.name.matches(Regex("xl/worksheets/sheet\\d+\\.xml|ppt/slides/slide\\d+\\.xml"))
                if (!quer) continue
                val b = z.readNBytes(minOf(sobra, 12_000_000L).toInt()); sobra -= b.size
                partes[e.name] = String(b, Charsets.UTF_8)
                if (sobra <= 0) break
            }
        }
        val texto = when (final(nome)) {
            "docx" -> partes["word/document.xml"]?.let { limpar(it.replace(Regex("</w:p>|<w:br/?>"), "\n").replace("</w:tc>", " | ").replace("<w:tab/>", "\t")) }
            "pptx" -> partes.entries.joinToString("\n\n") { (n, x) -> "Slide " + Regex("\\d+").find(n.substringAfterLast('/'))?.value + "\n" + limpar(x.replace("</a:p>", "\n")) }
            else -> planilha(partes)
        }.orEmpty().trim()
        return texto.take(MAXIMO)
    }

    private fun planilha(partes: Map<String, String>): String {
        val frases = partes["xl/sharedStrings.xml"]?.let { Regex("<si>(.*?)</si>|<si/>", RegexOption.DOT_MATCHES_ALL).findAll(it).map { m -> limpar(m.groupValues[1]).trim() }.toList() }.orEmpty()
        return partes.filterKeys { "sheet" in it && "shared" !in it }.entries.joinToString("\n\n") { (nome, x) ->
            "Planilha " + Regex("\\d+").find(nome.substringAfterLast('/'))?.value + "\n" + Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL).findAll(x).take(3_000).joinToString("\n") { linha ->
                Regex("<c ([^>]*?)(?:/>|>(.*?)</c>)", RegexOption.DOT_MATCHES_ALL).findAll(linha.groupValues[1]).joinToString(" | ") { c ->
                    val valor = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL).find(c.groupValues[2])?.groupValues?.get(1) ?: limpar(c.groupValues[2])
                    if ("t=\"s\"" in c.groupValues[1]) frases.getOrElse(valor.toIntOrNull() ?: -1) { "" } else limpar(valor)
                }
            }
        }
    }

    private fun limpar(xml: String) = trocar(xml.replace(Regex("<[^>]+>"), ""))

    private fun trocar(texto: String) = Regex("&(#x?[0-9a-fA-F]+|\\w+);").replace(texto) { m ->
        val n = m.groupValues[1]
        when {
            n.startsWith("#x") -> n.drop(2).toIntOrNull(16)?.takeIf(Character::isValidCodePoint)?.let { String(Character.toChars(it)) }
            n.startsWith("#") -> n.drop(1).toIntOrNull()?.takeIf(Character::isValidCodePoint)?.let { String(Character.toChars(it)) }
            else -> mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "eacute" to "é", "aacute" to "á", "atilde" to "ã", "ccedil" to "ç", "iacute" to "í", "oacute" to "ó", "otilde" to "õ", "ecirc" to "ê", "acirc" to "â", "ocirc" to "ô", "uacute" to "ú", "agrave" to "à")[n]
        } ?: m.value
    }

    /** O que se lê em uma página da internet, sem menus nem programas. Devolve título e texto. */
    fun pagina(html: String): Pair<String, String> {
        val titulo = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)?.groupValues?.get(1)?.let { limpar(it).trim() }.orEmpty()
        val opcoes = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        var corpo = html.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        for (fora in listOf("script", "style", "noscript", "svg", "nav", "footer", "header", "form", "aside", "head")) corpo = corpo.replace(Regex("<$fora\\b.*?</$fora>", opcoes), " ")
        Regex("<(?:article|main)\\b[^>]*>(.*)</(?:article|main)>", opcoes).find(corpo)?.groupValues?.get(1)?.takeIf { it.length > 1_500 }?.let { corpo = it }
        val texto = limpar(corpo.replace(Regex("\\s+"), " ").replace(Regex("<(?:/p|br|/h\\d|/li|/tr|/div)\\b[^>]*>", RegexOption.IGNORE_CASE), "\n"))
        return titulo to texto.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    }
}
