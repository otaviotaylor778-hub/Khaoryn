package ai.kouran.pessoal.acao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class QuandoTest {
    /** Quinta-feira, 31/12/2026, 15h. */
    private val agora = LocalDateTime.of(2026, 12, 31, 15, 0)
    private fun proxima(t: String) = Quando.ler(t, agora)?.proxima(agora)?.toString()

    @Test fun entendeOsHorarios() {
        for ((texto, certo) in mapOf("2027-01-05 08:00" to "2027-01-05T08:00", "05/01 8h" to "2027-01-05T08:00", "amanhã 7:30" to "2027-01-01T07:30", "hoje 18h" to "2026-12-31T18:00", "14:00" to "2027-01-01T14:00", "16:00" to "2026-12-31T16:00",
            "todo dia 07:00" to "2027-01-01T07:00", "seg a sex 06:45" to "2027-01-01T06:45", "seg, qua 19h" to "2027-01-04T19:00", "sábado 9h" to "2027-01-02T09:00", "domingos 10h30" to "2027-01-03T10:30", "quinta 14:00" to "2027-01-07T14:00", "dias úteis 8h" to "2027-01-01T08:00", "depois de amanhã 8h" to "2027-01-02T08:00")) assertEquals(texto, certo, proxima(texto))
        for (ruim in listOf("2026-12-30 08:00", "25:00", "31/02 8h", "qualquer hora", "hoje 10:00")) assertNull(ruim, proxima(ruim))
    }

    @Test fun vaiEVoltaEFalaBonito() {
        for ((texto, certo) in mapOf("todo dia 07:00" to "Todo dia às 07:00", "seg a sex 06:45" to "De segunda a sexta às 06:45", "seg, qua 19h" to "Seg, qua às 19:00", "2027-01-01 08:05" to "Amanhã às 08:05", "16:00" to "Hoje às 16:00", "2027-02-03 9h" to "03/02/2027 às 09:00")) {
            val q = Quando.ler(texto, agora)!!; assertEquals(q, Quando.abrir(q.escrever())); assertEquals(certo, q.dizer(agora))
        }
    }

    @Test fun achaOAppPeloNome() {
        val nomes = listOf("YouTube Music", "YouTube", "Câmera", "WhatsApp", "Meu Calendário")
        assertEquals("YouTube", Celular.melhor("youtube", nomes)); assertEquals("Câmera", Celular.melhor("a camera".removePrefix("a "), nomes)); assertEquals("WhatsApp", Celular.melhor("whats", nomes)); assertEquals("Meu Calendário", Celular.melhor("calendario", nomes)); assertNull(Celular.melhor("banco", nomes))
    }
}
