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
 * Reconhece uma palavra pela voz de quem a ensinou, sem internet e sem entender o resto do que é dito. Compara trechos do som com
 * as gravações do dono em um espaço treinado para ignorar tom, distância, sala e barulho (`res/raw/ouvido.bin`). O limite é pessoal:
 * sai de uma leitura em voz alta, que mostra o quanto outras palavras da mesma pessoa se parecem com o nome.
 */
object Nome {
    const val QUADRO = 160
    private const val JANELA = 400
    private const val N = 512
    private const val FAIXAS = 26
    private const val COEF = 12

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

    private const val CONTEXTO = 6
    const val FUTURO = CONTEXTO * 2
    private const val EIXOS = 28

    /** Os pesos treinados: 13 quadros vizinhos de 12 números viram 28. */
    class Ouvido(bytes: ByteArray) {
        private val w = FloatArray((2 * CONTEXTO + 1) * COEF * EIXOS).also { ByteBuffer.wrap(bytes).asFloatBuffer().get(it) }
        fun projetar(c: List<Pair<FloatArray, Float>>, i: Int): FloatArray {
            val r = FloatArray(EIXOS)
            for (k in 0..2 * CONTEXTO) { val q = c[(i + (k - CONTEXTO) * 2).coerceIn(0, c.size - 1)].first; for (m in 0 until COEF) { val v = q[m]; val de = (k * COEF + m) * EIXOS; for (e in 0 until EIXOS) r[e] += v * w[de + e] } }
            return r
        }
        /** O quanto a média do trecho desloca cada eixo. Como a conta é linear, basta subtrair. */
        fun media(m: FloatArray): FloatArray { val r = FloatArray(EIXOS); for (k in 0..2 * CONTEXTO) for (c in 0 until COEF) { val de = (k * COEF + c) * EIXOS; for (e in 0 until EIXOS) r[e] += m[c] * w[de + e] }; return r }
    }

    /** O que o dono ensinou: as gravações já transformadas e o quanto a leitura dele chega perto delas. */
    class Ensino(val moldes: List<Array<FloatArray>>, val leitura: Float) {
        val limite get() = leitura * .92f
        fun com(novo: Array<FloatArray>) = Ensino((moldes + listOf(novo)).takeLast(10), leitura)
    }

    /** Molde inteiro contra trecho inteiro, com folga nas pontas e fala até duas vezes mais rápida. */
    fun comparar(molde: Array<FloatArray>, trecho: Array<FloatArray>): Float {
        val m = trecho.size; val folga = max(2, m / 8); val longe = 1e9f
        var antes = FloatArray(m) { if (it < folga) distancia(molde[0], trecho[it]) else longe }; var agora = FloatArray(m)
        for (i in 1 until molde.size) {
            for (j in 0 until m) { var v = antes[j]; if (j > 0 && antes[j - 1] < v) v = antes[j - 1]; if (j > 1 && antes[j - 2] < v) v = antes[j - 2]; agora[j] = if (v >= longe) longe else v + distancia(molde[i], trecho[j]) }
            val t = antes; antes = agora; agora = t
        }
        var fim = longe; for (j in m - folga until m) fim = min(fim, antes[j])
        return fim / molde.size
    }
    private fun distancia(a: FloatArray, b: FloatArray): Float { var s = 0f; for (i in a.indices) { val d = a[i] - b[i]; s += d * d }; return sqrt(s) }
    private fun nota(moldes: List<Array<FloatArray>>, trecho: Array<FloatArray>): Float { var a = 1e9f; var b = 1e9f; for (m in moldes) { val d = comparar(m, trecho); if (d < a) { b = a; a = d } else if (d < b) b = d }; return if (moldes.size > 1) (a + b) / 2 else a }

    /** Um som já medido, pronto para dar trechos com a própria média tirada. */
    private class Medido(val o: Ouvido) {
        val q = ArrayList<Pair<FloatArray, Float>>(); val e = ArrayList<FloatArray?>()
        fun limiteDeVoz() = corte(FloatArray(q.size) { q[it].second })
        fun trecho(de: Int, n: Int, voz: Float): Array<FloatArray>? {
            var com = 0; var comeco = false; var fim = false
            for (i in 0 until n) if (q[de + i].second > voz) { com++; if (i < 8) comeco = true; if (i >= n - 8) fim = true }
            if (!comeco || !fim || com < n * .55f) return null
            val m = FloatArray(COEF); for (i in de until de + n) { val c = q[i].first; for (k in 0 until COEF) m[k] += c[k] / n }
            val tira = o.media(m)
            return Array(n) { i -> val p = e[de + i] ?: o.projetar(q, de + i).also { e[de + i] = it }; FloatArray(EIXOS) { p[it] - tira[it] } }
        }
        fun cortar(quantos: Int) { q.subList(0, quantos).clear(); e.subList(0, quantos).clear() }
    }
    private val TAMANHOS = floatArrayOf(.72f, .86f, 1f, 1.18f, 1.38f)
    private fun medir(o: Ouvido, som: ShortArray) = Medido(o).also { m -> m.q += Medidor().medir(som); repeat(m.q.size) { m.e += null } }
    private fun base(moldes: List<Array<FloatArray>>) = moldes.map { it.size }.sorted().let { it[it.size / 2] }

    /** Uma gravação do nome sozinho vira um molde. Null quando não há fala clara ou ela é curta ou longa demais. */
    fun molde(o: Ouvido, som: ShortArray): Array<FloatArray>? {
        val m = medir(o, som); if (m.q.size < 30) return null
        val voz = m.limiteDeVoz(); val de = m.q.indexOfFirst { it.second > voz }; val ate = m.q.indexOfLast { it.second > voz }
        return if (de < 0 || ate - de !in 17..139) null else m.trecho(de, ate - de + 1, voz)
    }

    /** O pedaço do som que mais se parece com os moldes, e o quanto. */
    fun melhor(o: Ouvido, som: ShortArray, moldes: List<Array<FloatArray>>): Pair<Float, Array<FloatArray>?> {
        val m = medir(o, som); if (m.q.size < 30) return 99f to null
        val voz = m.limiteDeVoz(); val b = base(moldes); var nota = 99f; var qual: Array<FloatArray>? = null
        for (r in TAMANHOS) { val n = (b * r).toInt(); for (de in 0..m.q.size - n step 5) { val t = m.trecho(de, n, voz) ?: continue; val d = nota(moldes, t); if (d < nota) { nota = d; qual = t } } }
        return nota to qual
    }

    /** Junta tudo. {@code frases} trazem o nome no meio da fala, e {@code leitura} não tem o nome. */
    fun aprender(o: Ouvido, sozinhos: List<Array<FloatArray>>, frases: List<ShortArray>, leitura: ShortArray): Ensino {
        val todos = sozinhos + frases.mapNotNull { f -> melhor(o, f, sozinhos).second }
        // Uma leitura que por acaso não lembra nada o nome deixaria o limite frouxo demais.
        return Ensino(todos, melhor(o, leitura, todos).first.let { if (it > 40f) 13f else it.coerceIn(9f, 14.2f) })
    }
    /** Acima disto, a gravação saiu diferente demais das outras. */
    const val DIFERENTES = 15f

    fun guardar(e: Ensino): ByteArray = ByteBuffer.allocate(12 + e.moldes.sumOf { 4 + it.size * EIXOS * 4 }).also { b -> b.putInt(2); b.putFloat(e.leitura); b.putInt(e.moldes.size); e.moldes.forEach { m -> b.putInt(m.size); m.forEach { q -> q.forEach(b::putFloat) } } }.array()
    fun abrir(bytes: ByteArray): Ensino? = try { val b = ByteBuffer.wrap(bytes); require(b.int == 2); val l = b.float; Ensino(List(b.int.also { require(it in 1..12) }) { Array(b.int.also { require(it in 1..200) }) { FloatArray(EIXOS) { b.float } } }, l) } catch (_: RuntimeException) { null }

    /** Escuta sem parar. {@code ajuste} positivo atende mais fácil. */
    class Reconhecedor(o: Ouvido, private val ensino: Ensino, ajuste: Float = 0f, /** Sons que já enganaram. */ private val falsos: List<Array<FloatArray>> = emptyList()) {
        private val medidor = Medidor()
        private val m = Medido(o)
        private var novos = 0
        private var total = 0L
        private val limite = ensino.leitura * (.92f + ajuste)
        private val b = base(ensino.moldes)
        private var achou = 99f; private var fimDoAchado = 0L; private var esperas = 0
        private var quase = -10_000L
        /** A última proximidade: 1 é o limite, maior é mais parecido. */
        var perto = 0f; private set

        /** Devolve quantas amostras já passaram depois do nome, ou null quando ele não foi dito. */
        fun ouvir(p: ShortArray): Int? {
            val c = medidor.medir(p); m.q += c; repeat(c.size) { m.e += null }; novos += c.size; total += c.size
            if (m.q.size > 320) m.cortar(m.q.size - 300)
            if (novos < 10 || m.q.size < 60) return null
            novos = 0
            val voz = m.limiteDeVoz(); var nota = 99f; var fim = 0; var qual: Array<FloatArray>? = null
            if (voz < Float.MAX_VALUE) for (f in intArrayOf(m.q.size - FUTURO, m.q.size - FUTURO - 5)) for (r in TAMANHOS) { val n = (b * r).toInt(); if (f - n < 0) continue; val t = m.trecho(f - n, n, voz) ?: continue; val d = nota(ensino.moldes, t); if (d < nota) { nota = d; fim = f; qual = t } }
            if (nota < limite * 1.08f && falsos.isNotEmpty() && qual != null && falsos.minOf { comparar(it, qual) } < nota * .92f) nota = 99f
            perto = if (nota >= 99f) 0f else limite / nota
            val fimAgora = total - (m.q.size - fim)
            // Chamou duas vezes seguidas e as duas ficaram por pouco: é ele insistindo.
            if (nota < limite * 1.08f && nota >= limite) { if (fimAgora - quase in 80..800) { nota = limite * .99f; quase = -10_000 } else if (fimAgora - quase > 80) quase = fimAgora }
            if (nota < limite && nota < achou) { achou = nota; fimDoAchado = fimAgora; esperas = 0 } else if (achou < 99f) esperas++
            // Espera um instante: o melhor encaixe costuma vir logo depois do primeiro.
            if (achou >= 99f || esperas < 2) return null
            val depois = ((total - fimDoAchado) * QUADRO).toInt()
            achou = 99f; esperas = 0; quase = -10_000; m.cortar(m.q.size)
            return depois
        }
    }
}

/** O que vale como "pode ir embora", já em texto. */
object Despedida {
    private val SIM = Regex("^(?:(?:ok|ta bom|ta|certo|beleza|valeu|obrigad[oa]|entao|${ai.kouran.pessoal.Chamado.NOME}|ai) )*(?:ja chega|chega|pode ir(?: embora)?|vai embora|vai la|sai da tela|some da tela|pode sair|pode sumir|pode fechar|some|suma|tchau|ate mais|ate logo|era so isso|e so isso|so isso|fecha(?: a janela)?|para de ouvir)(?: (?:por hoje|por agora|ja|obrigad[oa]|${ai.kouran.pessoal.Chamado.NOME}|ai|ia|valeu))*$")
    fun eh(texto: String) = SIM.matches(ai.kouran.pessoal.acao.Celular.simples(texto).replace(Regex("\\s+"), " "))
}
