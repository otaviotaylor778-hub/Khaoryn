package ai.kouran.pessoal.nucleo

import android.os.SystemClock
import kotlinx.coroutines.delay

/**
 * De quanto em quanto tempo um núcleo é redesenhado. Redesenhar 120 vezes por segundo um corpo que só respira era o maior gasto de bateria
 * do app. Falando, ouvindo, pensando ou com o dono mexendo, ele fica em 60. Parado há um tempo, em 30 ou 40, e volta a 60 no primeiro toque.
 * Entre um quadro e outro nada acorda, então a tela também pode baixar o próprio ritmo.
 */
object Cadencia {
    @Volatile private var ultimo = 0L
    /** O Android está em economia de bateria. */
    @Volatile var poupando = false
    fun mexeu() { ultimo = SystemClock.elapsedRealtime() }

    /** Milissegundos entre quadros. {@code pequeno} é o ícone flutuante e os corpos miúdos. */
    fun intervalo(ativo: Boolean, pequeno: Boolean, agora: Long = SystemClock.elapsedRealtime()) = conta(ativo || agora - ultimo < 10_000 && !pequeno, pequeno, poupando, agora - ultimo > 60_000)
    fun conta(vivo: Boolean, pequeno: Boolean, poupando: Boolean, sozinho: Boolean = false) = if (vivo) 16L else if (sozinho) (if (pequeno) 66L else 50L) else if (pequeno || poupando) 33L else 25L
    /** Quanto esperar antes de pedir o próximo quadro. Um pouco menos que o intervalo, porque o quadro só sai na batida da tela. */
    fun folga(intervalo: Long) = (intervalo - 7).coerceAtLeast(0)
    suspend fun descansar(ativo: Boolean, pequeno: Boolean = false) = delay(folga(intervalo(ativo, pequeno)))
}
