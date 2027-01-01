package ai.kouran.pessoal.tela

import ai.kouran.pessoal.conversa.Conversa
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MenuTest {
    @Test fun conversasFicamEmBlocosDeTempo() {
        val zona = ZoneId.of("America/Bahia"); val hoje = LocalDate.of(2027, 1, 1)
        fun c(id: Long, dias: Long, fixada: Boolean = false) = Conversa(id, "c$id", hoje.minusDays(dias).atTime(10, 0).atZone(zona).toInstant().toEpochMilli(), fixada)
        val g = porTempo(listOf(c(1, 200, true), c(2, 0), c(3, 1), c(4, 5), c(5, 20), c(6, 90)), hoje, zona)
        assertEquals(listOf("Fixadas", "Hoje", "Ontem", "Últimos 7 dias", "Últimos 30 dias", "Mais antigas"), g.map { it.first })
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L), g.flatMap { it.second }.map { it.id })
    }
}
