package ai.kouran.pessoal

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FundacaoTest {
    @Test fun abrirDeNovoNaoRepeteAVersaoEAtualizarAcrescenta() {
        val primeira = Guardado.comVersao(emptyList(), "0.1.0 (1)")
        assertEquals(listOf("0.1.0 (1)"), Guardado.comVersao(primeira, "0.1.0 (1)"))
        assertEquals(listOf("0.1.0 (1)", "0.1.1 (2)"), Guardado.comVersao(primeira, "0.1.1 (2)"))
    }

    @Test fun historicoDeVersoesTemLimite() {
        val muitas = (1..50).fold(emptyList<String>()) { antes, n -> Guardado.comVersao(antes, "v$n") }
        assertEquals(20, muitas.size)
        assertEquals("v50", muitas.last())
    }

    @Test fun diagnosticoMostraFalhaSoQuandoExiste() {
        val limpo = Diagnostico.texto(listOf("App" to "1"), emptyList(), null)
        assertTrue(limpo.contains("Quedas recentes: nenhuma"))
        assertFalse(limpo.contains("Última falha"))
        assertTrue(Diagnostico.texto(emptyList(), listOf("01/01 10:00: falha no app"), "erro x").endsWith("- 01/01 10:00: falha no app\nÚltima falha:\nerro x"))
    }

    @Test fun encerramentoNormalNaoEQueda() {
        assertNull(Falhas.motivo(ApplicationExitInfo.REASON_USER_REQUESTED))
        assertEquals("faltou memória no celular", Falhas.motivo(ApplicationExitInfo.REASON_LOW_MEMORY))
    }

    @Test fun falhaEnormeECortada() = assertTrue(Falhas.resumo(RuntimeException("x".repeat(20_000))).length <= 6_000)
}
