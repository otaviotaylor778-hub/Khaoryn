package ai.kouran.pessoal.tela

import org.junit.Assert.assertEquals
import org.junit.Test

class TextoTest {
    @Test fun separaOsBlocosQueOsModelosUsam() {
        val texto = "# Título\nUm **forte**.\nmesma linha\n\n- a\n  - b\n1. c\n> fala\n---\n```kotlin\nval x = 1\n\n```\n| A | B |\n|---|:-:|\n| 1 | 2 |\nfim"
        assertEquals(listOf(
            Bloco.Titulo(1, "Título"), Bloco.Paragrafo("Um **forte**.\nmesma linha"), Bloco.Item("•", 0, "a"), Bloco.Item("•", 1, "b"), Bloco.Item("1.", 0, "c"), Bloco.Citacao("fala"), Bloco.Linha,
            Bloco.Codigo("kotlin", "val x = 1\n"), Bloco.Tabela(listOf(listOf("A", "B"), listOf("1", "2"))), Bloco.Paragrafo("fim"),
        ), separar(texto))
    }

    @Test fun codigoAindaAbertoApareceEnquantoChega() = assertEquals(listOf(Bloco.Codigo("py", "print(1)")), separar("```py\nprint(1)"))

    @Test fun enfeitesSomemDoTexto() {
        assertEquals("forte, leve, cod, site e https://a.com/b.", enfeitar("**forte**, *leve*, `cod`, [site](<https://x.com>) e https://a.com/b.").text)
        assertEquals("2 * 3 * 4 e snake_case_nome", enfeitar("2 * 3 * 4 e snake_case_nome").text)
        assertEquals(1, enfeitar("[top up](<https://x.com/t>)").getLinkAnnotations(0, 6).size)
    }
}
