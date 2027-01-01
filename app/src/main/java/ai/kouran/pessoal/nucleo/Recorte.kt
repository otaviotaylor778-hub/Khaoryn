package ai.kouran.pessoal.nucleo

import kotlin.math.abs

/** Contas sobre os pontos da imagem, sem nada do Android além dos números ARGB. */
object Recorte {
    private fun r(c: Int) = c shr 16 and 255
    private fun g(c: Int) = c shr 8 and 255
    private fun b(c: Int) = c and 255
    private fun longe(x: Int, y: Int) = maxOf(abs(r(x) - r(y)), abs(g(x) - g(y)), abs(b(x) - b(y)))

    /** Apaga o que está ligado à beirada e tem a cor dela. Fundo cheio de detalhe fica como está. Devolve se recortou. */
    fun fundo(p: IntArray, l: Int, a: Int, folga: Int = 26): Boolean {
        val beira = (0 until l).flatMap { listOf(it, (a - 1) * l + it) } + (0 until a).flatMap { listOf(it * l, it * l + l - 1) }
        // Imagem que já veio sem fundo.
        if (beira.count { p[it] ushr 24 < 20 } > beira.size / 2) return true
        fun meio(de: (Int) -> Int) = beira.map { de(p[it]) }.sorted()[beira.size / 2]
        val cor = (255 shl 24) or (meio(::r) shl 16) or (meio(::g) shl 8) or meio(::b)
        if (beira.count { longe(p[it], cor) <= folga } < beira.size * .6) return false
        val fila = IntArray(l * a); var ini = 0; var fim = 0; val visto = BooleanArray(l * a)
        for (i in beira) if (!visto[i] && longe(p[i], cor) <= folga) { visto[i] = true; fila[fim++] = i }
        while (ini < fim) {
            val i = fila[ini++]; val x = i % l
            for (j in intArrayOf(if (x > 0) i - 1 else -1, if (x < l - 1) i + 1 else -1, i - l, i + l)) if (j in p.indices && !visto[j] && longe(p[j], cor) <= folga) { visto[j] = true; fila[fim++] = j }
        }
        // Recortar tudo é não ter recortado nada.
        if (fim > l * a * .97) return false
        for (k in 0 until fim) p[fila[k]] = 0
        // A beirada fica macia, sem serrilhado, no lugar de um corte seco.
        for (i in p.indices) if (!visto[i]) { val x = i % l; var vazios = 0; if (x > 0 && visto[i - 1]) vazios++; if (x < l - 1 && visto[i + 1]) vazios++; if (i >= l && visto[i - l]) vazios++; if (i + l < p.size && visto[i + l]) vazios++
            if (vazios > 0) p[i] = (p[i] and 0xFFFFFF) or ((minOf(255, longe(p[i], cor) * 4) * (4 - vazios) / 4).coerceIn(40, 255) shl 24) }
        return true
    }

    /** O melhor recorte para cada imagem: fundo escuro vira luz transparente, fundo liso é apagado e foto cheia de cena ganha um portal redondo. */
    fun melhor(p: IntArray, l: Int, a: Int) {
        val beira = (0 until l).flatMap { listOf(it, (a - 1) * l + it) } + (0 until a).flatMap { listOf(it * l, it * l + l - 1) }
        if (beira.count { p[it] ushr 24 < 20 } > beira.size / 2) return
        fun luz(c: Int) = maxOf(r(c), g(c), b(c))
        if (beira.map { luz(p[it]) }.sorted()[beira.size / 2] <= 56) return escuro(p, l, a, beira)
        if (!fundo(p, l, a)) portal(p, l, a)
    }

    /**
     * Brilho sobre fundo escuro: cortar com tesoura mataria a luz em volta. Cada ponto fica tão opaco quanto claro, e o miolo, que a
     * beirada não alcança pelo escuro, continua sólido.
     */
    private fun escuro(p: IntArray, l: Int, a: Int, beira: List<Int>) {
        fun luz(c: Int) = maxOf(r(c), g(c), b(c))
        val base = beira.map { luz(p[it]) }.sorted()[beira.size / 2]; val corte = base + 34
        val fila = IntArray(l * a); var ini = 0; var fim = 0; val fora = BooleanArray(l * a)
        for (i in beira) if (!fora[i] && luz(p[i]) <= corte) { fora[i] = true; fila[fim++] = i }
        while (ini < fim) { val i = fila[ini++]; val x = i % l
            for (j in intArrayOf(if (x > 0) i - 1 else -1, if (x < l - 1) i + 1 else -1, i - l, i + l)) if (j in p.indices && !fora[j] && luz(p[j]) <= corte) { fora[j] = true; fila[fim++] = j } }
        // A passagem do sólido para a luz é larga e macia: não pode aparecer um contorno.
        var solido = FloatArray(l * a) { if (fora[it]) 0f else 1f }; val raio = maxOf(l, a) / 50 + 1
        repeat(2) { solido = borrar(borrar(solido, l, a, raio, 1), l, a, raio, l) }
        for (i in p.indices) { val c = p[i]; val v = ((luz(c) - base * 1.1f) / (255f - base)).coerceIn(0f, 1f); val cheio = ((solido[i] - .55f) / .4f).coerceIn(0f, 1f)
            // Perto da beirada do arquivo tudo some, para não sobrar um quadrado.
            val x = i % l; val y = i / l; val borda = (minOf(x, l - 1 - x, minOf(y, a - 1 - y)) / (minOf(l, a) * .05f)).coerceIn(0f, 1f)
            val alfa = maxOf(v, cheio) * borda; if (alfa < .004f) { p[i] = 0; continue }
            // A cor volta à força original, porque o transparente já escurece.
            val k = if (cheio > .999f) 1f else 1 / maxOf(v, cheio); fun f(x: Int) = ((x - base * (1 - cheio) * .9f) * k).toInt().coerceIn(0, 255)
            p[i] = ((alfa * 255).toInt() shl 24) or (f(r(c)) shl 16) or (f(g(c)) shl 8) or f(b(c)) }
    }

    /** Média corrida em linha ({@code passo} 1) ou em coluna ({@code passo} l). */
    private fun borrar(e: FloatArray, l: Int, a: Int, raio: Int, passo: Int): FloatArray {
        val s = FloatArray(e.size); val linhas = if (passo == 1) a else l; val n = if (passo == 1) l else a; val pulo = if (passo == 1) l else 1
        for (k in 0 until linhas) { val o = k * pulo; var soma = 0f; for (i in -raio..raio) soma += e[o + i.coerceIn(0, n - 1) * passo]
            for (i in 0 until n) { s[o + i * passo] = soma / (raio * 2 + 1); soma += e[o + (i + raio + 1).coerceAtMost(n - 1) * passo] - e[o + (i - raio).coerceAtLeast(0) * passo] } }
        return s
    }

    /** Cena inteira, sem fundo para tirar: fica a maior roda, com a beirada macia. */
    private fun portal(p: IntArray, l: Int, a: Int) {
        val q = minOf(l, a) / 2f
        for (i in p.indices) { val d = kotlin.math.hypot(i % l - l / 2f, i / l - a / 2f) / q; val k = ((1 - d) / .06f).coerceIn(0f, 1f); p[i] = (p[i] and 0xFFFFFF) or (((p[i] ushr 24) * k).toInt() shl 24) }
    }

    /** O retângulo que tem desenho: esquerda, alto, direita, baixo. */
    fun caixa(p: IntArray, l: Int, a: Int): IntArray {
        var x0 = l; var y0 = a; var x1 = -1; var y1 = -1
        for (i in p.indices) if (p[i] ushr 24 > 24) { val x = i % l; val y = i / l; if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
        return if (x1 < 0) intArrayOf(0, 0, l - 1, a - 1) else intArrayOf(x0, y0, x1, y1)
    }

    /** As duas cores mais vivas e presentes, diferentes entre si. */
    fun cores(p: IntArray): Pair<Int, Int> {
        val peso = FloatArray(4_096); val soma = Array(3) { LongArray(4_096) }; val conta = IntArray(4_096)
        for (i in p.indices step 3) { val c = p[i]; if (c ushr 24 < 128) continue
            val alto = maxOf(r(c), g(c), b(c)); val baixo = minOf(r(c), g(c), b(c)); if (alto < 50) continue
            val k = (r(c) shr 4 shl 8) or (g(c) shr 4 shl 4) or (b(c) shr 4); peso[k] += .08f + (alto - baixo) / 255f * alto / 255f; conta[k]++; soma[0][k] += r(c); soma[1][k] += g(c); soma[2][k] += b(c) }
        fun cor(k: Int) = (255 shl 24) or ((soma[0][k] / conta[k]).toInt() shl 16) or ((soma[1][k] / conta[k]).toInt() shl 8) or (soma[2][k] / conta[k]).toInt()
        val ordem = peso.indices.filter { conta[it] > 0 }.sortedByDescending { peso[it] }
        val a = ordem.firstOrNull()?.let(::cor) ?: return 0xFF8A8AFF.toInt() to 0xFF3A3A8A.toInt()
        return a to (ordem.take(60).map(::cor).firstOrNull { longe(it, a) > 70 } ?: a)
    }
}
