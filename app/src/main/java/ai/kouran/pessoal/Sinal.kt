package ai.kouran.pessoal

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Contas de som e de quadros, sem nada do Android, para serem testadas à parte. */
object Sinal {
    /** Harmônicos do som de teste. O microfone procura exatamente estes. */
    val NOTAS = doubleArrayOf(600.0, 900.0, 1_200.0)

    fun rms(som: ShortArray, de: Int = 0, ate: Int = som.size): Double {
        if (ate <= de) return 0.0
        var soma = 0.0
        for (i in de until ate) { val x = som[i] / 32_768.0; soma += x * x }
        return sqrt(soma / (ate - de))
    }

    /** 0 é o máximo possível. Silêncio total vira -120. */
    fun db(valor: Double) = 20 * log10(max(valor, 1e-6))

    fun percentil(valores: List<Double>, parte: Double): Double {
        if (valores.isEmpty()) return 0.0
        val ordem = valores.sorted()
        return ordem[(ceil(parte * ordem.size).toInt() - 1).coerceIn(0, ordem.lastIndex)]
    }

    fun volumes(som: ShortArray, janela: Int): List<Double> = (0 until som.size / janela).map { rms(som, it * janela, (it + 1) * janela) }

    /** Som de teste parecido com voz: três harmônicos que pulsam. */
    fun teste(taxa: Int, segundos: Double) = ShortArray((taxa * segundos).toInt()) { i ->
        val t = i.toDouble() / taxa
        val pulso = 0.55 + 0.45 * sin(2 * PI * 4 * t)
        val borda = minOf(1.0, t / 0.01, (segundos - t) / 0.01)
        (NOTAS.sumOf { sin(2 * PI * it * t) } / 3 * pulso * borda * 0.8 * 32_767).toInt().toShort()
    }

    /** Força das notas do teste em um trecho (Goertzel). */
    fun notas(som: ShortArray, taxa: Int, de: Int, ate: Int): Double {
        val fim = minOf(ate, som.size)
        if (fim <= de) return 0.0
        return NOTAS.sumOf { nota ->
            val c = 2 * cos(2 * PI * nota / taxa)
            var a = 0.0
            var b = 0.0
            for (i in de until fim) { val novo = som[i] / 32_768.0 + c * a - b; b = a; a = novo }
            sqrt(max(0.0, a * a + b * b - c * a * b)) * 2 / (fim - de)
        } / NOTAS.size
    }

    /** Onde o som de teste aparece na gravação, ou null se não apareceu. O começo da gravação serve de silêncio. */
    fun chegada(som: ShortArray, taxa: Int, silencio: Int): Int? {
        val passo = taxa / 50
        val fundo = (0 until silencio / passo).map { notas(som, taxa, it * passo, (it + 1) * passo) }.maxOrNull() ?: 0.0
        val minimo = max(fundo * 4, 0.0006)
        return (silencio / passo until som.size / passo - 1).firstOrNull {
            notas(som, taxa, it * passo, (it + 1) * passo) > minimo && notas(som, taxa, (it + 1) * passo, (it + 2) * passo) > minimo
        }?.times(passo)
    }

    data class Quadros(val porSegundo: Int, val atrasados: Int, val pior: Int)

    /** {@code intervalos} em nanossegundos. Atrasado é o quadro que passou de uma vez e meia o ritmo da tela. */
    fun quadros(intervalos: List<Long>, hertz: Float): Quadros {
        if (intervalos.isEmpty()) return Quadros(0, 0, 0)
        val limite = 1.5e9 / hertz
        return Quadros(Math.round(intervalos.size * 1e9 / intervalos.sum()).toInt(), Math.round(100.0 * intervalos.count { it > limite } / intervalos.size).toInt(),
            Math.round(intervalos.max() / 1e6).toInt())
    }
}
