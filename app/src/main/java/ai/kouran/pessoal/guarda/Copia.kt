package ai.kouran.pessoal.guarda

import ai.kouran.pessoal.conversa.Cofre
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Cópia de tudo o que é do dono: conversas, memória, agentes, rotinas, anexos, ajustes e chaves. Só abre com a senha dele. Os modelos do celular ficam de fora, porque podem ser baixados de novo. */
class Copia(private val contexto: Context, private val fecharBanco: () -> Unit, private val prepararBanco: () -> Unit) {
    private val banco get() = contexto.getDatabasePath("conversas.db")
    private val anexos get() = File(contexto.filesDir, "anexos")
    private val ajustes get() = contexto.getSharedPreferences("guardado", Context.MODE_PRIVATE)

    fun fazer(destino: Uri, senha: CharArray) {
        prepararBanco()
        val saida = contexto.contentResolver.openOutputStream(destino, "wt") ?: throw NaoAbriuACopia("Não consegui criar o arquivo.")
        ZipOutputStream(Lacre.fechar(saida.buffered(), senha)).use { z ->
            fun por(nome: String, dados: ByteArray) { z.putNextEntry(ZipEntry(nome)); z.write(dados); z.closeEntry() }
            por("versao", "1".toByteArray())
            val lista = JSONObject(); ajustes.all.forEach { (k, v) -> if (k != "medicao") lista.put(k, JSONObject().put("tipo", v!!.javaClass.simpleName).put("valor", v)) }
            por("ajustes", lista.toString().toByteArray())
            Cofre(contexto, "chaves").ler()?.let { por("chaves", it.toByteArray()) }
            z.putNextEntry(ZipEntry("banco")); banco.inputStream().use { it.copyTo(z) }; z.closeEntry()
            anexos.listFiles()?.filter { it.isFile }?.forEach { a -> z.putNextEntry(ZipEntry("anexos/" + a.name)); a.inputStream().use { it.copyTo(z) }; z.closeEntry() }
        }
    }

    /** Confere a cópia inteira em uma pasta à parte antes de tocar no que existe. Só então troca. O app precisa reiniciar depois. */
    fun trazer(origem: Uri, senha: CharArray) {
        val sala = File(contexto.cacheDir, "trazendo").apply { deleteRecursively(); mkdirs() }
        try {
            val entrada = contexto.contentResolver.openInputStream(origem) ?: throw NaoAbriuACopia("Não consegui abrir o arquivo.")
            ZipInputStream(Lacre.abrir(entrada.buffered(), senha)).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val nome = e.name
                    if (nome !in setOf("versao", "ajustes", "chaves", "banco") && !Regex("anexos/[\\w.-]+").matches(nome) || ".." in nome) throw NaoAbriuACopia("A cópia tem um arquivo estranho.")
                    File(sala, nome).apply { parentFile?.mkdirs() }.outputStream().use { z.copyTo(it) }
                }
            }
            val novo = File(sala, "banco"); if (!novo.exists()) throw NaoAbriuACopia("A cópia está incompleta.")
            try { SQLiteDatabase.openDatabase(novo.path, null, SQLiteDatabase.OPEN_READONLY).use { db -> db.rawQuery("SELECT count(*) FROM mensagem", null).use { it.moveToFirst() }; if (!db.isDatabaseIntegrityOk) throw NaoAbriuACopia("A cópia está estragada.") } } catch (_: SQLiteException) { throw NaoAbriuACopia("A cópia está estragada.") }
            val lista = JSONObject(File(sala, "ajustes").readText())

            fecharBanco()
            listOf("-wal", "-shm", "-journal").forEach { File(banco.path + it).delete() }
            novo.copyTo(banco, overwrite = true)
            File(sala, "anexos").listFiles()?.forEach { it.copyTo(File(anexos.apply { mkdirs() }, it.name), overwrite = true) }
            File(sala, "chaves").takeIf { it.exists() }?.let { Cofre(contexto, "chaves").guardar(it.readText()) }
            val muda = ajustes.edit()
            for (k in lista.keys()) { val v = lista.getJSONObject(k); when (v.getString("tipo")) { "String" -> muda.putString(k, v.getString("valor")); "Boolean" -> muda.putBoolean(k, v.getBoolean("valor")); "Integer" -> muda.putInt(k, v.getInt("valor")); "Float" -> muda.putFloat(k, v.getDouble("valor").toFloat()); "Long" -> muda.putLong(k, v.getLong("valor")) } }
            muda.commit()
        } catch (ruim: ZipException) { throw NaoAbriuACopia("A cópia está estragada.")
        } catch (falha: NaoAbriuACopia) { throw falha
        } catch (falha: IOException) { throw NaoAbriuACopia(falha.message ?: "Não consegui ler o arquivo.")
        } finally { sala.deleteRecursively() }
    }
}
