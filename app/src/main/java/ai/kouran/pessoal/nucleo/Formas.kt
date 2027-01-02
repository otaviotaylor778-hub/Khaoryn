package ai.kouran.pessoal.nucleo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import androidx.core.content.edit
import java.io.File
import java.io.IOException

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
    fun jeito(id: Long, texto: String) = dados.edit { putString("jeito_$id", texto.trim().take(20_000)) }

    fun esquecer(id: Long) { dados.edit { remove("forma_$id"); remove("jeito_$id") }; vistas.remove(id) }

    /**
     * Transforma uma imagem em corpo de núcleo: recorta o fundo liso, guarda com transparência e tira dela as cores da aura.
     * Chame fora da linha da tela.
     */
    fun daImagem(id: Long, fonte: Any, recortar: Boolean, base: Forma): Forma {
        val b = try { ImageDecoder.decodeBitmap(if (fonte is ByteArray) ImageDecoder.createSource(java.nio.ByteBuffer.wrap(fonte)) else ImageDecoder.createSource(contexto.contentResolver, fonte as Uri)) { d, info, _ -> d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE; d.isMutableRequired = true; val k = 1_024f / maxOf(info.size.width, info.size.height); if (k < 1) d.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1)) } }
            catch (falha: ImageDecoder.DecodeException) { throw IOException("Não consegui abrir esta imagem.", falha) }
        val l = b.width; val a = b.height; val p = IntArray(l * a); b.getPixels(p, 0, l, 0, 0, l, a)
        val (c1, c2) = Recorte.cores(p)
        if (recortar) Recorte.melhor(p, l, a)
        val caixa = Recorte.caixa(p, l, a)
        val nome = "nucleo-$id-${System.currentTimeMillis()}.png"
        val final = Bitmap.createBitmap(p, caixa[1] * l + caixa[0], l, caixa[2] - caixa[0] + 1, caixa[3] - caixa[1] + 1, Bitmap.Config.ARGB_8888)
        File(contexto.filesDir, "anexos").apply { mkdirs(); listFiles()?.filter { it.name.startsWith("nucleo-$id-") }?.forEach { it.delete() } }.let { File(it, nome).outputStream().use { s -> final.compress(Bitmap.CompressFormat.PNG, 100, s) } }
        return base.copy(corpo = Corpo.IMAGEM, imagem = nome, cor1 = c1, cor2 = c2, comRosto = false, maos = false, acessorio = Acessorio.NENHUM)
    }
}
