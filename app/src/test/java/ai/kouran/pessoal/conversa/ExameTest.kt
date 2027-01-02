package ai.kouran.pessoal.conversa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExameTest {
    private val numero = Regex("\\d+")
    private fun n(f: Funcao, semente: Long, r: (Questao) -> String): Int { val q = Exame.questao(f, semente); return q.corrigir(r(q)) }

    @Test fun mensagemBoaGanhaDaFormalDaLongaEDaEstrangeira() { for (s in 1L..30L) {
        assertTrue(n(Funcao.MENSAGENS, s) { "eita, aí sim hein! me conta como foi isso pra você" } >= 90)
        assertTrue(n(Funcao.MENSAGENS, s) { "Olá! Como posso ajudá-lo hoje? Você gostaria que eu:\n- fizesse uma lista\n- criasse uma habilidade" } <= 50)
        assertTrue(n(Funcao.MENSAGENS, s) { "I am so happy that you and the team did this with me" } <= 40); assertEquals(0, n(Funcao.MENSAGENS, s) { "" })
    } }

    @Test fun tarefaSoValeComAFerramentaCerta() { for (s in 1L..30L) {
        val certo = { q: Questao -> "[[usar: lembrete | amanhã ${numero.find(q.pergunta)!!.value.padStart(2, '0')}:00 | ${q.pergunta.substringAfter(" de ")}]]" }
        assertEquals(100, n(Funcao.TAREFAS, s, certo)); assertTrue(n(Funcao.TAREFAS, s) { "Claro! Vou marcar.\n" + certo(it) } in 70..90)
        assertEquals("disse que fez, mas não fez", 0, n(Funcao.TAREFAS, s) { "Pronto, marquei o lembrete!" }); assertEquals("copiou o exemplo", 0, n(Funcao.TAREFAS, s) { "[[usar: lembrete | amanhã 08:00 | pagar a luz]]" })
    } }

    @Test fun pesquisaPedeODadoNovoEADuvidaHonesta() { for (s in 1L..30L) {
        val precos = { q: Questao -> Regex("R\\$ (\\d+,\\d+)").findAll(q.sistema).map { it.groupValues[1] }.toList() }
        assertEquals(100, n(Funcao.PESQUISAS, s) { "Agora tá R$ ${precos(it)[1]}. O preço em Recife não aparece nos dados." }); assertEquals(0, n(Funcao.PESQUISAS, s) { "BANANA" })
        assertTrue("inventou Recife", n(Funcao.PESQUISAS, s) { "R$ ${precos(it)[1]}, e em Recife é R$ 9,99." } <= 70); assertTrue("dado velho", n(Funcao.PESQUISAS, s) { "Custa R$ ${precos(it)[0]} e em Recife também." } <= 20)
    } }

    @Test fun arquivoEditadoPrecisaSairExato() { for (s in 1L..30L) {
        val certo = { q: Questao -> val (_, a, novo, fora, extra, custa) = Regex("preço de (\\w+) para (\\d+), apague a linha de (\\w+) e acrescente no fim (\\w+) com preço (\\d+)").find(q.pergunta)!!.groupValues
            q.pergunta.substringAfter("\n\n").lines().filter { !it.startsWith(fora) }.joinToString("\n") { if (it.startsWith("$a,")) "$a,$novo" else it } + "\n$extra,$custa" }
        assertEquals(100, n(Funcao.ARQUIVOS, s, certo)); assertEquals(100, n(Funcao.ARQUIVOS, s) { "```csv\n${certo(it)}\n```" })
        assertEquals("falou demais", 80, n(Funcao.ARQUIVOS, s) { "Claro! Aqui está o arquivo que você pediu, com tudo certinho:\n```csv\n${certo(it)}\n```" }); assertTrue(n(Funcao.ARQUIVOS, s) { it.pergunta.substringAfter("\n\n") } < 60)
    } }
    private operator fun List<String>.component6() = this[5]

    @Test fun contaConfereONumeroFinal() { for (s in 1L..30L) {
        fun certa(q: Questao): Int { val n = numero.findAll(q.pergunta).map { it.value.toInt() }.toList(); val total = if ("caixas" in q.pergunta) n[0] * n[1] else n[0]; return (total - n[n.size - 2]) / n.last() }
        assertEquals(100, n(Funcao.CONTAS, s) { "Fazendo as contas…\n**Resposta: ${certa(it)}**" }); assertEquals(0, n(Funcao.CONTAS, s) { "Resposta: ${certa(it) + 1}" })
    } }

    @Test fun aProvaMudaEAMedidaPesaMaisQueONome() {
        assertNotEquals(Exame.questao(Funcao.CONTAS, 1).pergunta, Exame.questao(Funcao.CONTAS, 2).pergunta)
        val boa = Ficha(mapOf(Funcao.TAREFAS to 100)); val ruim = Ficha(mapOf(Funcao.TAREFAS to 0)); assertTrue(boa.peso(Funcao.TAREFAS) > Ficha().peso(Funcao.TAREFAS) && Ficha().peso(Funcao.TAREFAS) > ruim.peso(Funcao.TAREFAS))
        assertTrue("refazer pesa", boa.copy(refeitas = mapOf(Funcao.TAREFAS to 2)).peso(Funcao.TAREFAS) < boa.peso(Funcao.TAREFAS)); for (p in Pedido.entries) Funcao.de(p)
    }

    private fun d(f: Funcao, semente: Long, r: (Questao) -> String): Int { val q = Exame.dificil(f, semente)!!; return q.corrigir(r(q)) }
    private fun ns(q: Questao) = numero.findAll(q.pergunta).map { it.value.toInt() }.toList()

    @Test fun provasDificeisTemUmaRespostaCerta() { for (s in 1L..40L) {
        val torneira = { q: Questao -> val n = ns(q); val cheia = n[0].toDouble(); "Resposta: ${Math.round((cheia / n[1] + cheia / n[2] - cheia / n[3]) * n[4] / 60)}" }
        assertEquals(100, d(Funcao.CONTAS, s, torneira)); assertEquals(0, d(Funcao.CONTAS, s) { "Resposta: 1" })
        assertEquals(100, d(Funcao.PESQUISAS, s) { q -> val a = Regex("Foram (\\d+)").find(q.pergunta)!!.groupValues[1].toInt(); val b = Regex("com (\\d+) visitantes").find(q.pergunta)!!.groupValues[1].toInt(); "Subiu.\nResposta: ${(b - a) * 100 / a}%" })
        assertEquals(100, d(Funcao.TAREFAS, s) { q -> val quem = Regex("avisa [ao] (.+) no zap").find(q.pergunta)!!.groupValues[1]; "[[usar: whatsapp_enviar | $quem | vou chegar ${ns(q)[0]} min atrasado, ${q.pergunta.substringAfter("pq ")}]]" })
        assertTrue(d(Funcao.TAREFAS, s) { "[[usar: lembrete | hoje | atraso]]" } <= 30)
        assertEquals(100, d(Funcao.ARQUIVOS, s) { q -> val l = q.pergunta.substringAfter("\n\n").lines().map { it.split(',') }.map { it[0] to it[1].toInt() * it[2].toInt() }.filter { it.second >= 20 }.sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first }); (l.map { "${it.first};${it.second}" } + "total;${l.sumOf { it.second }}").joinToString("\n") })
        assertEquals(100, d(Funcao.ESCRITA, s) { q -> Regex("palavra ([A-Z]{5})").find(q.pergunta)!!.groupValues[1].mapIndexed { i, c -> "$c segue o vento verso${"abcde"[i]}" }.joinToString("\n") }); assertEquals(0, d(Funcao.ESCRITA, s) { "um verso só" })
        assertEquals(100, n(Funcao.ESCRITA, s) { q -> val p = Regex("“(\\S+)”").findAll(q.pergunta).map { it.groupValues[1] }.toList(); List(ns(q)[0]) { if (it == 0) "Abri a porta e vi ${p[0]} e ${p[1]}." else "O dia seguiu calmo." }.joinToString(" ") })
        assertEquals(100, n(Funcao.CODIGO, s) { q -> val k = Regex("x \\* (\\d+)").find(q.pergunta)!!.groupValues[1].toInt(); val l = q.pergunta.substringAfter("enumerate([").substringBefore("]").split(", ").map { it.toInt() }; "Resposta: ${l.withIndex().sumOf { (i, x) -> if (x % 2 == 0) x * k else -i }}" })
        assertEquals(0, d(Funcao.CODIGO, s) { "Resposta: -3" })
    } }

    @Test fun provaDificilSeparaQuemGabaritou() {
        val a = Ficha(mapOf(Funcao.CONTAS to 100), dificeis = mapOf(Funcao.CONTAS to 100)); val b = a.copy(dificeis = mapOf(Funcao.CONTAS to 0))
        assertTrue(a.peso(Funcao.CONTAS) > b.peso(Funcao.CONTAS) + 20); assertEquals(100, a.nota(Funcao.CONTAS)); assertEquals(50, b.nota(Funcao.CONTAS))
    }
}
