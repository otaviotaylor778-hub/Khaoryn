package ai.kouran.pessoal.voz

import kotlin.math.max

/**
 * Percebe a pessoa falando por cima do KouranAI sem confundir com o próprio som que sai do alto-falante.
 * Aprende o quanto do som tocado volta para o microfone e só aceita o que passa bem disso.
 */
class Interrupcao {
    private var volta = 0.0
    private var aprendido = 0
    private var seguidos = 0
    private var fundo = -50.0
    private val tocados = ArrayDeque<Double>()

    /** {@code mic} e {@code tocado} são volumes em dB do mesmo pedaço de {@code ms}. Devolve verdadeiro uma vez, quando a pessoa interrompe. */
    fun ouvir(mic: Double, tocado: Double, ms: Int): Boolean {
        tocados.addLast(tocado); if (tocados.size * ms > 400) tocados.removeFirst()
        // O som leva um tempo para sair e voltar, então vale o mais alto dos últimos 400 ms.
        val saiu = tocados.max()
        fundo += (mic - fundo) * if (mic < fundo) .1 else .002
        if (saiu > -45) {
            val medida = mic - saiu
            if (aprendido == 0) volta = medida
            // Sobe rápido só no começo. Depois, uma fala por cima não pode ser aprendida como eco.
            volta += (medida - volta) * if (medida > volta) (if (aprendido < APRENDER) .3 else .004) else .004
            aprendido += ms
        }
        if (aprendido < APRENDER) return false
        val limite = max(max(if (saiu > -70) saiu + volta + 9 else -120.0, fundo + 12), -52.0)
        seguidos = if (mic > limite) seguidos + ms else max(0, seguidos - 2 * ms)
        if (seguidos < 260) return false
        seguidos = 0
        return true
    }

    /** O que foi aprendido sobre o eco continua valendo na próxima fala. */
    fun proxima() { seguidos = 0; tocados.clear() }

    private companion object { const val APRENDER = 900 }
}
