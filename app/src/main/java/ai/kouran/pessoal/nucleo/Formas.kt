package ai.kouran.pessoal.nucleo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import androidx.core.content.edit
import java.io.File
import java.io.IOException
import kotlin.math.abs

/** A aparência e a personalidade de cada núcleo, guardadas junto dos ajustes: atualizar e a cópia de segurança levam tudo. 0 é o Khaoryn. */
class Formas(private val contexto: Context) {
    private val dados = contexto.getSharedPreferences("guardado", Context.MODE_PRIVATE)
    private val vistas = mutableStateMapOf<Long, Forma?>()

    /** O Khaoryn sem forma escolhida é a singularidade de sempre. Um agente sempre tem um corpo só dele. */
    fun de(id: Long): Forma? = if (vistas.containsKey(id)) vistas[id] else guardada(id)
    private fun guardada(id: Long) = dados.getString("forma_$id", null)?.let(Forma::ler) ?: original(id)
    fun original(id: Long) = if (id == 0L) null else Forma.deFabrica(id) ?: Forma.inventar(id * 7_919)
    fun doAgente(id: Long) = de(id) ?: Forma()

    /** Null volta ao original. */
    fun mudar(id: Long, f: Forma?) { dados.edit { if (f == null) remove("forma_$id") else putString("forma_$id", f.escrever()) }; vistas[id] = f ?: original(id) }

    /** A personalidade própria do agente. Vazia, ele fala como o Khaoryn. */
    fun jeito(id: Long) = if (id == 0L) "" else dados.getString("jeito_$id", "").orEmpty()
    fun jeito(id: Long, texto: String) = dados.edit { putString("jeito_$id", texto.trim().take(4_000)) }

    fun esquecer(id: Long) { dados.edit { remove("forma_$id"); remove("jeito_$id") }; vistas.remove(id) }

    /**
     * Transforma uma imagem em corpo de núcleo: recorta o fundo liso, guarda com transparência e tira dela as cores da aura.
     * Chame fora da linha da tela.
     */
    fun daImagem(id: Long, uri: Uri, recortar: Boolean, base: Forma): Forma {
        val b = try { ImageDecoder.decodeBitmap(ImageDecoder.createSource(contexto.contentResolver, uri)) { d, info, _ -> d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE; d.isMutableRequired = true; val k = 640f / maxOf(info.size.width, info.size.height); if (k < 1) d.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1)) } }
            catch (falha: ImageDecoder.DecodeException) { throw IOException("Não consegui abrir esta imagem.", falha) }
        val l = b.width; val a = b.height; val p = IntArray(l * a); b.getPixels(p, 0, l, 0, 0, l, a)
        val (c1, c2) = Recorte.cores(p)
        if (recortar) Recorte.fundo(p, l, a)
        val caixa = Recorte.caixa(p, l, a)
        val nome = "nucleo-$id-${System.currentTimeMillis()}.png"
        val final = Bitmap.createBitmap(p, caixa[1] * l + caixa[0], l, caixa[2] - caixa[0] + 1, caixa[3] - caixa[1] + 1, Bitmap.Config.ARGB_8888)
        File(contexto.filesDir, "anexos").apply { mkdirs(); listFiles()?.filter { it.name.startsWith("nucleo-$id-") }?.forEach { it.delete() } }.let { File(it, nome).outputStream().use { s -> final.compress(Bitmap.CompressFormat.PNG, 100, s) } }
        return base.copy(corpo = Corpo.IMAGEM, imagem = nome, cor1 = c1, cor2 = c2, comRosto = false, maos = false, acessorio = Acessorio.NENHUM)
    }
}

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
