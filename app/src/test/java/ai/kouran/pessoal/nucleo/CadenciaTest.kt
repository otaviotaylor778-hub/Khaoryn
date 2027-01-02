package ai.kouran.pessoal.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CadenciaTest {
    @Test fun lisoQuandoImportaEPoupadoQuandoNao() {
        assertEquals(16L, Cadencia.conta(vivo = true, pequeno = true, poupando = true)); assertEquals(33L, Cadencia.conta(false, true, false)); assertEquals(25L, Cadencia.conta(false, false, false)); assertEquals(33L, Cadencia.conta(false, false, true))
        for (i in listOf(16L, 25L, 33L)) assertTrue(Cadencia.folga(i) in 1 until i)
    }
}
