package ai.kouran.pessoal.voz

import java.nio.ByteBuffer
import java.util.Arrays
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Reconhece uma palavra pela voz de quem a ensinou, sem internet e sem entender o resto do que é dito. Nenhum reconhecedor
 * pronto sabe a palavra "KouranAI" em português; comparar com a gravação do próprio dono funciona em qualquer língua.
 */
object Nome {
    const val QUADRO = 160
    private const val JANELA = 400
    private const val N = 512
    private const val FAIXAS = 26
    private const val COEF = 12
    const val LARGURA = COEF * 2

    private val janela = FloatArray(JANELA) { (.54 - .46 * cos(2 * PI * it / (JANELA - 1))).toFloat() }
    private val filtros: Array<FloatArray> = run {
        fun mel(f: Double) = 2_595 * log10(1 + f / 700)
        val b = DoubleArray(FAIXAS + 2) { val m = mel(100.0) + (mel(7_000.0) - mel(100.0)) * it / (FAIXAS + 1); 700 * (10.0.pow(m / 2_595) - 1) * N / 16_000 }
        Array(FAIXAS) { i -> FloatArray(N / 2 + 1) { k -> max(0.0, min((k - b[i]) / (b[i + 1] - b[i]), (b[i + 2] - k) / (b[i + 2] - b[i + 1]))).toFloat() } }
    }
    private val cossenos = Array(COEF) { c -> FloatArray(FAIXAS) { (cos(PI * (c + 1) * (it + .5) / FAIXAS) * sqrt(2.0 / FAIXAS)).toFloat() } }
    private val giroR = FloatArray(N / 2) { cos(2 * PI * it / N).toFloat() }
    private val giroI = FloatArray(N / 2) { -sin(2 * PI * it / N).toFloat() }

    /** Um quadro de 25 ms vira 12 números do timbre e a energia. */
    private fun quadro(x: FloatArray, de: Int): Pair<FloatArray, Float> {
        val r = FloatArray(N); val im = FloatArray(N)
        for (i in 0 until JANELA) { var j = i; var v = 0; for (b in 0 until 9) { v = v shl 1 or (j and 1); j = j shr 1 }; r[v] = x[de + i] * janela[i] }
        var t = 2
        while (t <= N) {
            val m = t / 2; val p = N / t
            for (i in 0 until N step t) for (j in 0 until m) {
                val a = i + j; val b = a + m; val wr = giroR[j * p]; val wi = giroI[j * p]
                val br = r[b] * wr - im[b] * wi; val bi = r[b] * wi + im[b] * wr
                r[b] = r[a] - br; im[b] = im[a] - bi; r[a] += br; im[a] += bi
            }
            t *= 2
        }
        val potencia = FloatArray(N / 2 + 1) { r[it] * r[it] + im[it] * im[it] }
        val e = FloatArray(FAIXAS) { f -> var s = 0f; val filtro = filtros[f]; for (k in potencia.indices) s += potencia[k] * filtro[k]; ln(s + 1e-6f) }
        return FloatArray(COEF) { c -> var s = 0f; for (f in 0 until FAIXAS) s += e[f] * cossenos[c][f]; s } to ln(potencia.sum() + 1e-6f)
    }

    /** Transforma o som que chega aos pedaços em quadros, sem perder nada nas emendas. */
    class Medidor {
        private var resto = FloatArray(0)
        private var antes = 0f
        fun medir(p: ShortArray): List<Pair<FloatArray, Float>> {
            val x = resto.copyOf(resto.size + p.size)
            for (i in p.indices) { val v = p[i] / 32_768f; x[resto.size + i] = v - .97f * antes; antes = v }
            val saida = ArrayList<Pair<FloatArray, Float>>(); var i = 0
            while (i + JANELA <= x.size) { saida += quadro(x, i); i += QUADRO }
            resto = x.copyOfRange(i, x.size)
            return saida
        }
    }

    private fun corte(energias: FloatArray): Float { val o = energias.copyOf(); Arrays.sort(o); val piso = o[(o.size * .10).toInt().coerceAtMost(o.size - 1)]; val alto = o[(o.size * .95).toInt().coerceAtMost(o.size - 1)]; return if (alto - piso < 1.8f) Float.MAX_VALUE else piso + (alto - piso) * .35f }

    /** Junta a variação no tempo e tira o som do lugar e do microfone, pela média dos quadros com voz. */
    private fun preparar(q: List<Pair<FloatArray, Float>>, comVoz: (Int) -> Boolean): Array<FloatArray> {
        val media = FloatArray(COEF); var n = 0
        for (i in q.indices) if (comVoz(i)) { n++; for (c in 0 until COEF) media[c] += q[i].first[c] }
        for (c in 0 until COEF) media[c] /= max(1, n)
        return Array(q.size) { i -> FloatArray(LARGURA) { c ->
            if (c < COEF) q[i].first[c] - media[c] else if (i < 2 || i > q.size - 3) 0f else { val k = c - COEF; (q[i + 1].first[k] - q[i - 1].first[k] + 2 * (q[i + 2].first[k] - q[i - 2].first[k])) / 5f }
        } }
    }

    private fun distancia(a: FloatArray, b: FloatArray): Float { var s = 0f; for (i in a.indices) { val d = a[i] - b[i]; s += d * d }; return sqrt(s) }

    /** Alinha o molde inteiro com o melhor trecho do som, aceitando fala mais rápida ou mais lenta. Devolve a distância e onde o trecho termina. */
    fun comparar(molde: Array<FloatArray>, som: Array<FloatArray>): Pair<Float, Int> {
        var antes = FloatArray(som.size) { distancia(molde[0], som[it]) }
        for (i in 1 until molde.size) {
            val agora = FloatArray(som.size)
            for (j in som.indices) { var m = antes[j]; if (j > 0) m = min(m, antes[j - 1]); if (j > 1) m = min(m, antes[j - 2]); agora[j] = m + distancia(molde[i], som[j]) }
            antes = agora
        }
        var onde = 0; for (j in antes.indices) if (antes[j] < antes[onde]) onde = j
        return antes[onde] / molde.size to onde
    }

    /** Uma gravação do nome vira um molde. Null quando não há fala clara ou ela é curta ou longa demais. */
    fun molde(som: ShortArray): Array<FloatArray>? {
        val q = Medidor().medir(som); if (q.size < 30) return null
        val limite = corte(FloatArray(q.size) { q[it].second })
        val de = q.indexOfFirst { it.second > limite }; val ate = q.indexOfLast { it.second > limite }
        if (de < 0 || ate - de !in 29..149) return null
        return preparar(q) { it in de..ate }.copyOfRange(de, ate + 1)
    }

    /** A maior diferença entre as gravações. Acima de {@link DIFERENTES}, alguma saiu estranha. */
    fun variacao(moldes: List<Array<FloatArray>>): Float = moldes.indices.flatMap { a -> moldes.indices.filter { it != a }.map { comparar(moldes[a], moldes[it]).first } }.maxOrNull() ?: 0f
    const val DIFERENTES = 5.6f

    fun guardar(moldes: List<Array<FloatArray>>): ByteArray = ByteBuffer.allocate(4 + moldes.sumOf { 4 + it.size * LARGURA * 4 }).also { b -> b.putInt(moldes.size); moldes.forEach { m -> b.putInt(m.size); m.forEach { q -> q.forEach(b::putFloat) } } }.array()
    fun abrir(bytes: ByteArray): List<Array<FloatArray>> = try { val b = ByteBuffer.wrap(bytes); List(b.int.also { require(it in 1..12) }) { Array(b.int.also { require(it in 1..200) }) { FloatArray(LARGURA) { b.float } } } } catch (_: RuntimeException) { emptyList() }

    /** Escuta sem parar, olhando sempre os últimos dois segundos. {@code ajuste} positivo aceita mais, negativo aceita menos. */
    class Reconhecedor(private val moldes: List<Array<FloatArray>>, ajuste: Float = 0f) {
        private val medidor = Medidor()
        private val quadros = ArrayList<Pair<FloatArray, Float>>()
        private var novos = 0
        // Medido com cinco vozes brasileiras sintéticas: aqui ele atende cerca de 9 em 10 chamados e erra em 1 de cada 100 frases parecidas.
        private val limite = 4.8f + ajuste
        /** A última distância medida, para a tela de ensinar mostrar. */
        var nota = 99f; private set

        /** Devolve quantas amostras já passaram depois do nome, ou null quando ele não foi dito. */
        fun ouvir(p: ShortArray): Int? {
            val chegaram = medidor.medir(p); quadros += chegaram; novos += chegaram.size
            if (quadros.size > 220) quadros.subList(0, quadros.size - 220).clear()
            if (novos < 24 || quadros.size < 60) return null
            novos = 0
            val limiteDeVoz = corte(FloatArray(quadros.size) { quadros[it].second })
            if (quadros.count { it.second > limiteDeVoz } < 25) { nota = 99f; return null }
            val som = preparar(quadros) { quadros[it].second > limiteDeVoz }
            val notas = moldes.map { comparar(it, som) }.sortedBy { it.first }
            nota = if (notas.size > 1) (notas[0].first + notas[1].first) / 2 else notas[0].first
            if (nota > limite) return null
            val depois = (quadros.size - 1 - notas[0].second) * QUADRO
            quadros.clear()
            return depois
        }
    }
}

/** O que vale como "pode ir embora", já em texto. */
object Despedida {
    private val SIM = Regex("^(?:(?:ok|ta bom|ta|certo|beleza|valeu|obrigad[oa]|entao|kouran\\w*|ai) )*(?:ja chega|chega|pode ir|pode sumir|pode fechar|some|suma|tchau|ate mais|ate logo|era so isso|e so isso|so isso|fecha(?: a janela)?|para de ouvir)(?: (?:por hoje|por agora|ja|obrigad[oa]|kouran\\w*|ai|ia|valeu))*$")
    fun eh(texto: String) = SIM.matches(ai.kouran.pessoal.acao.Celular.simples(texto).replace(Regex("\\s+"), " "))
}
