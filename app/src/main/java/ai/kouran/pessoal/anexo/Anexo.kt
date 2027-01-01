package ai.kouran.pessoal.anexo

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

enum class Tipo { IMAGEM, TEXTO, FONTE }

/** Algo preso a uma mensagem. {@code onde}: arquivo na pasta do app, ou o endereço quando é uma fonte da internet. */
data class Anexo(val tipo: Tipo, val nome: String, val onde: String) {
    companion object {
        fun ler(texto: String): List<Anexo> = if (texto.isEmpty()) emptyList() else runCatching {
            JSONArray(texto).let { l -> (0 until l.length()).map { i -> l.getJSONObject(i).let { Anexo(Tipo.valueOf(it.getString("tipo")), it.getString("nome"), it.getString("onde")) } } }
        }.getOrDefault(emptyList())
        fun escrever(anexos: List<Anexo>) = if (anexos.isEmpty()) "" else JSONArray().also { l -> anexos.forEach { l.put(JSONObject().put("tipo", it.tipo.name).put("nome", it.nome).put("onde", it.onde)) } }.toString()
    }
}

class NaoAbriu(mensagem: String) : IOException(mensagem)

/** Fotos e arquivos copiados para a pasta privada do app. Todas as funções demoram: chame fora da linha da tela. */
class Gaveta(private val contexto: Context) {
    private val pasta = File(contexto.filesDir, "anexos").apply { mkdirs() }
    private fun novo(final: String) = File(pasta, "${System.currentTimeMillis()}-${(1000..9999).random()}.$final")
    fun arquivo(a: Anexo) = File(pasta, a.onde)
    private fun uri(a: File): Uri = FileProvider.getUriForFile(contexto, contexto.packageName + ".arquivos", a)
    fun endereco(a: Anexo): Uri = uri(arquivo(a))

    /** Um arquivo vazio para a câmera do celular preencher. */
    fun paraCamera(): Uri { daVez.writeBytes(ByteArray(0)); return daCamera() }
    fun daCamera(): Uri = uri(daVez)
    private val daVez get() = File(contexto.cacheDir, "foto.jpg")

    fun guardar(uri: Uri): List<Anexo> {
        val quem = contexto.contentResolver
        val nome = runCatching { quem.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull() ?: "arquivo"
        val tipo = quem.getType(uri).orEmpty()
        fun entrada() = quem.openInputStream(uri) ?: throw NaoAbriu("Não consegui abrir “$nome”.")
        return when {
            tipo.startsWith("image/") -> listOf(imagem(uri, nome))
            tipo == "application/pdf" || Documento.final(nome) == "pdf" -> pdf(uri, nome)
            Documento.ehOffice(nome) -> listOf(texto(nome, entrada().use { Documento.office(nome, it) }))
            Documento.ehTexto(nome, tipo) -> listOf(texto(nome, entrada().use(Documento::texto)))
            else -> throw NaoAbriu("Ainda não leio este tipo de arquivo. Aceito fotos, PDF, Word, Excel, PowerPoint e texto.")
        }
    }

    private fun texto(nome: String, conteudo: String): Anexo {
        if (conteudo.isBlank()) throw NaoAbriu("“$nome” não tem texto para ler.")
        return novo("txt").let { it.writeText(conteudo); Anexo(Tipo.TEXTO, nome, it.name) }
    }

    /** A foto da tela, menor, só para o modelo olhar. */
    fun daTela(foto: Bitmap): Anexo { val maior = maxOf(foto.width, foto.height); return guardar(if (maior <= 1_280) foto else Bitmap.createScaledBitmap(foto, foto.width * 1_280 / maior, foto.height * 1_280 / maior, true), "Foto da tela") }

    /** Reduz a foto: vai mais rápido, gasta menos do limite grátis e perde a localização que a câmera grava. */
    private fun imagem(uri: Uri, nome: String): Anexo {
        val foto = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(contexto.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maior = maxOf(info.size.width, info.size.height)
                if (maior > LADO) d.setTargetSize((info.size.width.toLong() * LADO / maior).toInt().coerceAtLeast(1), (info.size.height.toLong() * LADO / maior).toInt().coerceAtLeast(1))
            }
        } catch (erro: IOException) { throw NaoAbriu("Não consegui abrir a foto.") }
        return guardar(foto, nome)
    }

    private fun guardar(foto: Bitmap, nome: String) = novo("jpg").let { a -> a.outputStream().use { foto.compress(Bitmap.CompressFormat.JPEG, 86, it) }; Anexo(Tipo.IMAGEM, nome, a.name) }

    /** Lê o texto do PDF. Se for escaneado, vira imagem das primeiras páginas. */
    private fun pdf(uri: Uri, nome: String): List<Anexo> = try {
        val aberto = contexto.contentResolver.openFileDescriptor(uri, "r") ?: throw NaoAbriu("Não consegui abrir “$nome”.")
        aberto.use { a -> PdfRenderer(a).use { pdf ->
            val lido = StringBuilder()
            if (Build.VERSION.SDK_INT >= 35) for (i in 0 until minOf(pdf.pageCount, 80)) {
                pdf.openPage(i).use { p -> p.textContents.forEach { lido.append(it.text).append('\n') } }
                if (lido.length > Documento.MAXIMO) break
            }
            if (lido.count(Char::isLetterOrDigit) > 40 * minOf(pdf.pageCount, 3)) listOf(texto(nome, lido.toString().take(Documento.MAXIMO)))
            else (0 until minOf(pdf.pageCount, 3)).map { i -> pdf.openPage(i).use { p ->
                val e = LADO.toFloat() / maxOf(p.width, p.height)
                val foto = Bitmap.createBitmap((p.width * e).toInt().coerceAtLeast(1), (p.height * e).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
                p.render(foto, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                guardar(foto, "$nome, página ${i + 1}")
            } }
        } }
    } catch (protegido: SecurityException) { throw NaoAbriu("“$nome” é protegido por senha.") }

    /** Guarda uma imagem que chegou da internet, só depois de confirmar que é mesmo uma imagem. */
    fun daInternet(bytes: ByteArray, nome: String): Anexo = guardar(BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw NaoAbriu("O serviço não mandou uma imagem."), nome)

    fun ler(a: Anexo): String = runCatching { arquivo(a).readText() }.getOrDefault("")
    fun embutida(a: Anexo): String? = runCatching { "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(arquivo(a).readBytes()) }.getOrNull()

    fun miniatura(a: Anexo, lado: Int): Bitmap? {
        val medida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val onde = arquivo(a).path
        BitmapFactory.decodeFile(onde, medida)
        var divide = 1; while (maxOf(medida.outWidth, medida.outHeight) / (divide * 2) >= lado) divide *= 2
        return BitmapFactory.decodeFile(onde, BitmapFactory.Options().apply { inSampleSize = divide })
    }

    fun salvarNaGaleria(a: Anexo) {
        val quem = contexto.contentResolver
        val destino = quem.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Khaoryn-${a.onde}"); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg"); put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Khaoryn")
        }) ?: throw NaoAbriu("A galeria não aceitou a imagem.")
        quem.openOutputStream(destino)?.use { s -> arquivo(a).inputStream().use { it.copyTo(s) } } ?: throw NaoAbriu("A galeria não aceitou a imagem.")
    }

    /** Apaga do celular o que nenhuma conversa usa mais. */
    fun limpar(usados: Set<String>) { pasta.listFiles()?.filter { it.name !in usados && !it.name.startsWith("nucleo-") && System.currentTimeMillis() - it.lastModified() > 86_400_000 }?.forEach { it.delete() } }

    private companion object { const val LADO = 1_280 }
}
