package ai.kouran.pessoal.conversa

import ai.kouran.pessoal.acao.Marcado
import ai.kouran.pessoal.acao.Quando
import ai.kouran.pessoal.anexo.Anexo
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Conversa(val id: Long, val titulo: String, val quando: Long, val fixada: Boolean, val agente: Long = 0,
    /** O começo da conversa resumido até a mensagem {@code resumida}, e a conversa que esta continua. */
    val resumo: String = "", val resumida: Long = 0, val origem: Long = 0, /** Os agentes que estão nesta conversa. */ val presentes: List<Long> = emptyList())
/** {@code papel}: user ou assistant. {@code modelo} é quem respondeu. {@code inteira} false quando foi parada ou caiu. */
data class Mensagem(val id: Long, val papel: String, val texto: String, val quando: Long, val modelo: String = "", val inteira: Boolean = true, val anexos: List<Anexo> = emptyList()) {
    /** O agente que escreveu, ou vazio quando foi o Khaoryn. */
    fun autor(agentes: Set<String>) = modelo.substringBefore(" · ", "").takeIf { it in agentes }.orEmpty()
}

/** Histórico no armazenamento privado do app, fora dos backups do Android. Chame fora da linha da tela. */
class Banco(contexto: Context, nome: String? = "conversas.db") : SQLiteOpenHelper(contexto, nome, null, 8) {
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true); db.enableWriteAheadLogging() }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE conversa (id INTEGER PRIMARY KEY AUTOINCREMENT, titulo TEXT NOT NULL, quando INTEGER NOT NULL, fixada INTEGER NOT NULL DEFAULT 0, agente INTEGER NOT NULL DEFAULT 0, " +
            "resumo TEXT NOT NULL DEFAULT '', resumida INTEGER NOT NULL DEFAULT 0, origem INTEGER NOT NULL DEFAULT 0, presentes TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE mensagem (id INTEGER PRIMARY KEY AUTOINCREMENT, conversa INTEGER NOT NULL REFERENCES conversa(id) ON DELETE CASCADE, papel TEXT NOT NULL, " +
            "texto TEXT NOT NULL, quando INTEGER NOT NULL, modelo TEXT NOT NULL DEFAULT '', inteira INTEGER NOT NULL DEFAULT 1, anexos TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE INDEX por_conversa ON mensagem(conversa, id)")
        memoria(db)
        ajudantes(db)
        marcados(db)
        licoes(db)
    }

    private fun licoes(db: SQLiteDatabase) = db.execSQL("CREATE TABLE licao (id INTEGER PRIMARY KEY AUTOINCREMENT, pedido TEXT NOT NULL, passos TEXT NOT NULL, quando INTEGER NOT NULL)")

    private fun marcados(db: SQLiteDatabase) = db.execSQL("CREATE TABLE marcado (id INTEGER PRIMARY KEY AUTOINCREMENT, rotina INTEGER NOT NULL, texto TEXT NOT NULL, quando TEXT NOT NULL, ligado INTEGER NOT NULL)")

    private fun ajudantes(db: SQLiteDatabase) = db.execSQL("CREATE TABLE ajudante (id INTEGER PRIMARY KEY AUTOINCREMENT, papel TEXT NOT NULL, nome TEXT NOT NULL, descricao TEXT NOT NULL, instrucoes TEXT NOT NULL, ligada INTEGER NOT NULL DEFAULT 1)")
    private fun memoria(db: SQLiteDatabase) = db.execSQL("CREATE TABLE lembranca (id INTEGER PRIMARY KEY AUTOINCREMENT, texto TEXT NOT NULL, quando INTEGER NOT NULL)")

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) memoria(db)
        if (oldVersion < 3) db.execSQL("ALTER TABLE mensagem ADD COLUMN anexos TEXT NOT NULL DEFAULT ''")
        if (oldVersion < 4) { ajudantes(db); db.execSQL("ALTER TABLE conversa ADD COLUMN agente INTEGER NOT NULL DEFAULT 0") }
        if (oldVersion < 5) marcados(db)
        if (oldVersion < 7) licoes(db)
        if (oldVersion < 6) { db.execSQL("ALTER TABLE conversa ADD COLUMN resumo TEXT NOT NULL DEFAULT ''"); db.execSQL("ALTER TABLE conversa ADD COLUMN resumida INTEGER NOT NULL DEFAULT 0"); db.execSQL("ALTER TABLE conversa ADD COLUMN origem INTEGER NOT NULL DEFAULT 0") }
        if (oldVersion < 8) { db.execSQL("ALTER TABLE conversa ADD COLUMN presentes TEXT NOT NULL DEFAULT ''"); db.execSQL("UPDATE conversa SET presentes = agente WHERE agente <> 0") }
    }

    /** O caminho que deu certo em um pedido. O mesmo pedido, feito de novo, troca o caminho antigo. Ficam os 80 mais novos. */
    fun aprender(l: Licao) {
        writableDatabase.delete("licao", "pedido = ?", arrayOf(l.pedido))
        writableDatabase.insertOrThrow("licao", null, ContentValues().apply { put("pedido", l.pedido); put("passos", l.passos); put("quando", l.quando) })
        writableDatabase.execSQL("DELETE FROM licao WHERE id NOT IN (SELECT id FROM licao ORDER BY id DESC LIMIT 80)")
    }
    fun licoes(): List<Licao> = readableDatabase.rawQuery("SELECT id, pedido, passos, quando FROM licao ORDER BY id DESC", null).use { c -> buildList { while (c.moveToNext()) add(Licao(c.getString(1), c.getString(2), c.getLong(3), c.getLong(0))) } }
    /** Sem número, apaga todas. */
    fun desaprender(id: Long?) { if (id == null) writableDatabase.delete("licao", null, null) else writableDatabase.delete("licao", "id = ?", arrayOf(id.toString())) }

    /** Com {@code busca}, procura no título e no texto. Maiúsculas não importam. */
    fun conversas(busca: String = ""): List<Conversa> {
        val texto = "%" + busca.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        val onde = if (busca.isBlank()) "" else "WHERE titulo LIKE ? ESCAPE '\\' OR id IN (SELECT conversa FROM mensagem WHERE texto LIKE ? ESCAPE '\\') "
        return readableDatabase.rawQuery("SELECT id, titulo, quando, fixada, agente FROM conversa ${onde}ORDER BY fixada DESC, quando DESC LIMIT 500", if (busca.isBlank()) null else arrayOf(texto, texto)).use { c ->
            buildList { while (c.moveToNext()) add(Conversa(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3) != 0, c.getLong(4))) }
        }
    }

    fun conversa(id: Long): Conversa? = readableDatabase.rawQuery("SELECT id, titulo, quando, fixada, agente, resumo, resumida, origem, presentes FROM conversa WHERE id = ?", arrayOf(id.toString())).use { c ->
        if (c.moveToFirst()) Conversa(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3) != 0, c.getLong(4), c.getString(5), c.getLong(6), c.getLong(7), c.getString(8).split(",").mapNotNull { it.toLongOrNull() }) else null
    }
    /** O começo da conversa em poucas palavras, até a mensagem {@code ate}. As mensagens continuam todas guardadas. */
    fun resumir(conversa: Long, resumo: String, ate: Long) { writableDatabase.execSQL("UPDATE conversa SET resumo = ?, resumida = ? WHERE id = ?", arrayOf<Any>(resumo, ate, conversa)) }
    fun continuar(titulo: String, quando: Long, agente: Long, origem: Long, resumo: String): Long = writableDatabase.insertOrThrow("conversa", null, ContentValues().apply { put("titulo", titulo); put("quando", quando); put("agente", agente); put("origem", origem); put("resumo", resumo) })
    fun porPresentes(conversa: Long, quem: List<Long>) { writableDatabase.execSQL("UPDATE conversa SET presentes = ? WHERE id = ?", arrayOf<Any>(quem.joinToString(","), conversa)) }
    fun porAgente(conversa: Long, agente: Long) { writableDatabase.execSQL("UPDATE conversa SET agente = ? WHERE id = ?", arrayOf<Any>(agente, conversa)) }

    fun mensagens(conversa: Long): List<Mensagem> =
        readableDatabase.rawQuery("SELECT id, papel, texto, quando, modelo, inteira, anexos FROM mensagem WHERE conversa = ? ORDER BY id", arrayOf(conversa.toString())).use { c ->
            buildList { while (c.moveToNext()) add(Mensagem(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3), c.getString(4), c.getInt(5) != 0, Anexo.ler(c.getString(6)))) }
        }

    /** Junta tudo em um arquivo só, para a cópia de segurança. */
    fun assentar() { writableDatabase.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() } }

    fun lembrancas(): List<Lembranca> = readableDatabase.rawQuery("SELECT id, texto, quando FROM lembranca ORDER BY quando DESC, id DESC", null).use { c -> buildList { while (c.moveToNext()) add(Lembranca(c.getLong(0), c.getString(1), c.getLong(2))) } }
    /** Guarda ou, com {@code no}, atualiza uma que já existia. Devolve o número dela, ou 0 quando já estava lá. */
    fun lembrar(texto: String, quando: Long, no: Long = 0): Long {
        if (lembrancas().any { it.id != no && it.texto.equals(texto, true) }) return 0
        if (no > 0) { writableDatabase.execSQL("UPDATE lembranca SET texto = ?, quando = ? WHERE id = ?", arrayOf<Any>(texto, quando, no)); return no }
        return writableDatabase.insertOrThrow("lembranca", null, ContentValues().apply { put("texto", texto); put("quando", quando) })
    }
    fun mudarLembranca(id: Long, texto: String) { writableDatabase.execSQL("UPDATE lembranca SET texto = ? WHERE id = ?", arrayOf<Any>(texto, id)) }
    /** Sem número, apaga todas. */
    fun esquecer(id: Long?) { if (id == null) writableDatabase.delete("lembranca", null, null) else writableDatabase.delete("lembranca", "id = ?", arrayOf(id.toString())) }

    /** Mensagens de outras conversas que falam destes assuntos, as mais parecidas primeiro. */
    fun trechos(palavras: List<String>, menos: Long, quantos: Int = 6): List<Mensagem> {
        val usar = palavras.take(6).ifEmpty { return emptyList() }
        val onde = usar.joinToString(" OR ") { "texto LIKE ?" }
        return readableDatabase.rawQuery("SELECT id, papel, texto, quando FROM mensagem WHERE conversa <> ? AND ($onde) ORDER BY id DESC LIMIT 200", (listOf(menos.toString()) + usar.map { "%$it%" }).toTypedArray()).use { c ->
            buildList { while (c.moveToNext()) add(Mensagem(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))) }
        }.sortedByDescending { m -> usar.count { it in m.texto.lowercase() } }.take(quantos).sortedBy { it.id }
    }

    /** Nomes de todos os arquivos que alguma mensagem ainda usa. */
    fun arquivos(): Set<String> = readableDatabase.rawQuery("SELECT anexos FROM mensagem WHERE anexos <> ''", null).use { c -> buildSet { while (c.moveToNext()) Anexo.ler(c.getString(0)).forEach { add(it.onde) } } }

    fun criar(titulo: String, quando: Long, agente: Long = 0): Long = writableDatabase.insertOrThrow("conversa", null, ContentValues().apply { put("titulo", titulo); put("quando", quando); put("agente", agente) })

    fun ajudantes(): List<Ajudante> = readableDatabase.rawQuery("SELECT id, papel, nome, descricao, instrucoes, ligada FROM ajudante ORDER BY nome COLLATE NOCASE", null).use { c ->
        buildList { while (c.moveToNext()) add(Ajudante(c.getLong(0), Papel.valueOf(c.getString(1)), c.getString(2), c.getString(3), c.getString(4), c.getInt(5) != 0)) }
    }
    fun guardarAjudante(a: Ajudante) {
        val v = ContentValues().apply { put("papel", a.papel.name); put("nome", a.nome); put("descricao", a.descricao); put("instrucoes", a.instrucoes); put("ligada", if (a.ligada) 1 else 0) }
        if (a.id > 0) writableDatabase.update("ajudante", v, "id = ?", arrayOf(a.id.toString())) else writableDatabase.insertOrThrow("ajudante", null, v)
    }
    fun marcados(): List<Marcado> = readableDatabase.rawQuery("SELECT id, rotina, texto, quando, ligado FROM marcado ORDER BY ligado DESC, id DESC", null).use { c -> buildList { while (c.moveToNext()) add(Marcado(c.getLong(0), c.getInt(1) != 0, c.getString(2), Quando.abrir(c.getString(3)), c.getInt(4) != 0)) } }
    fun marcar(m: Marcado): Marcado {
        val v = ContentValues().apply { put("rotina", if (m.rotina) 1 else 0); put("texto", m.texto); put("quando", m.quando.escrever()); put("ligado", if (m.ligado) 1 else 0) }
        return if (m.id > 0) m.also { writableDatabase.update("marcado", v, "id = ?", arrayOf(m.id.toString())) } else m.copy(id = writableDatabase.insertOrThrow("marcado", null, v))
    }
    fun desmarcar(id: Long) { writableDatabase.delete("marcado", "id = ?", arrayOf(id.toString())) }
    fun apagarAjudante(id: Long) { writableDatabase.delete("ajudante", "id = ?", arrayOf(id.toString())) }

    fun guardar(conversa: Long, m: Mensagem): Mensagem {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = db.insertOrThrow("mensagem", null, ContentValues().apply {
                put("conversa", conversa); put("papel", m.papel); put("texto", m.texto); put("quando", m.quando); put("modelo", m.modelo); put("inteira", if (m.inteira) 1 else 0); put("anexos", Anexo.escrever(m.anexos))
            })
            db.execSQL("UPDATE conversa SET quando = ? WHERE id = ?", arrayOf<Any>(m.quando, conversa))
            db.setTransactionSuccessful()
            return m.copy(id = id)
        } finally {
            db.endTransaction()
        }
    }

    /** Apaga desta mensagem em diante, incluindo ela. */
    fun cortar(conversa: Long, desde: Long) { writableDatabase.delete("mensagem", "conversa = ? AND id >= ?", arrayOf(conversa.toString(), desde.toString())) }
    fun renomear(conversa: Long, titulo: String) { writableDatabase.execSQL("UPDATE conversa SET titulo = ? WHERE id = ?", arrayOf<Any>(titulo, conversa)) }
    fun fixar(conversa: Long, sim: Boolean) { writableDatabase.execSQL("UPDATE conversa SET fixada = ? WHERE id = ?", arrayOf<Any>(if (sim) 1 else 0, conversa)) }
    fun apagar(conversa: Long) { writableDatabase.delete("conversa", "id = ?", arrayOf(conversa.toString())) }
}
