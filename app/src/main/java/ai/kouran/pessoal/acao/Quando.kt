package ai.kouran.pessoal.acao

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Uma data única ou dias da semana que se repetem. {@code dias} usa 1 para segunda e 7 para domingo; vazio é uma vez só. */
data class Quando(val dia: LocalDate?, val hora: LocalTime, val dias: Set<Int> = emptySet()) {

    /** A próxima vez depois de {@code agora}, ou null se já passou e não se repete. */
    fun proxima(agora: LocalDateTime): LocalDateTime? {
        if (dias.isNotEmpty()) return (0L..7L).map { agora.toLocalDate().plusDays(it).atTime(hora) }.first { it > agora && it.dayOfWeek.value in dias }
        if (dia != null) return dia.atTime(hora).takeIf { it > agora }
        return agora.toLocalDate().atTime(hora).let { if (it > agora) it else it.plusDays(1) }
    }

    fun escrever() = listOf(dia?.toString().orEmpty(), hora.toString(), dias.sorted().joinToString("")).joinToString("|")

    /** Para a pessoa ler. */
    fun dizer(agora: LocalDateTime): String {
        val h = "%02d:%02d".format(hora.hour, hora.minute)
        if (dias.isNotEmpty()) return (when (dias) { (1..7).toSet() -> "Todo dia"; (1..5).toSet() -> "De segunda a sexta"; setOf(6, 7) -> "Sábado e domingo"; else -> dias.sorted().joinToString(", ") { NOMES[it - 1] }.replaceFirstChar(Char::uppercase) }) + " às $h"
        val quando = dia ?: proxima(agora)!!.toLocalDate()
        return (when (quando) { agora.toLocalDate() -> "Hoje"; agora.toLocalDate().plusDays(1) -> "Amanhã"; else -> "%02d/%02d/%d".format(quando.dayOfMonth, quando.monthValue, quando.year) }) + " às $h"
    }

    companion object {
        val NOMES = listOf("seg", "ter", "qua", "qui", "sex", "sáb", "dom")
        private val DATA = Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})|(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}))?")
        private val HORA = Regex("\\b(\\d{1,2})\\s*(?::|h)\\s*(\\d{2})?\\b")

        fun abrir(guardado: String): Quando = guardado.split("|").let { Quando(it[0].ifEmpty { null }?.let(LocalDate::parse), LocalTime.parse(it[1]), it[2].map(Char::digitToInt).toSet()) }

        /** Entende “2027-01-05 08:00”, “05/01 8h”, “amanhã 7:30”, “todo dia 07:00”, “seg a sex 06:45” e “seg, qua 19h”. */
        fun ler(texto: String, agora: LocalDateTime): Quando? = try {
            val t = texto.lowercase().replace("sab", "sáb").replace("terça", "ter").replace("-feira", "")
            val h = HORA.find(DATA.replace(t, " "))
            if (h == null) null else {
                val hora = LocalTime.of(h.groupValues[1].toInt(), h.groupValues[2].ifEmpty { "0" }.toInt())
                val d = DATA.find(t)?.groupValues
                val dia = when {
                    d == null -> if ("depois de amanh" in t) agora.toLocalDate().plusDays(2) else if ("amanh" in t) agora.toLocalDate().plusDays(1) else if ("hoje" in t) agora.toLocalDate() else null
                    d[1].isNotEmpty() -> LocalDate.of(d[1].toInt(), d[2].toInt(), d[3].toInt())
                    d[6].isNotEmpty() -> LocalDate.of(d[6].toInt(), d[5].toInt(), d[4].toInt())
                    else -> LocalDate.of(agora.year, d[5].toInt(), d[4].toInt()).let { if (it < agora.toLocalDate()) it.plusYears(1) else it }
                }
                fun dia(nome: String) = NOMES.indexOfFirst { nome.startsWith(it) } + 1
                val faixa = Regex("\\b(seg|ter|qua|qui|sex|sáb|dom)\\p{L}*\\s*(?:a|até|-)\\s*(seg|ter|qua|qui|sex|sáb|dom)").find(t)
                val dias = when {
                    dia != null -> emptySet()
                    Regex("tod(?:o|os)(?: os)? dias?|diariamente|diário").containsMatchIn(t) -> (1..7).toSet()
                    "úteis" in t || "uteis" in t -> (1..5).toSet()
                    "fim de semana" in t || "fins de semana" in t -> setOf(6, 7)
                    faixa != null -> { val a = dia(faixa.groupValues[1]); val b = dia(faixa.groupValues[2]); if (a <= b) (a..b).toSet() else ((a..7) + (1..b)).toSet() }
                    else -> Regex("\\b(?:seg|ter|qua|qui|sex|sáb|dom)(?:unda|ta|nta|rta|ado|ingo)?s?\\b").findAll(t).map { dia(it.value) }.toSet()
                }
                Quando(dia, hora, dias)
            }
        } catch (_: DateTimeException) { null }
    }
}
