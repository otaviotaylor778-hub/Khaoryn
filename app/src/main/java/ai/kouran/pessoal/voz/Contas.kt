package ai.kouran.pessoal.voz

import ai.kouran.pessoal.Sinal
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Decide quando a pessoa começou e terminou de falar, comparando com o barulho do lugar.
 * Funciona com microfone baixo, porque não exige um volume fixo.
 */
class Detector(private val pausa: Int = 1_300, private val espera: Int = 9_000) {
    enum class Vez { ESPERANDO, FALANDO, ACABOU, NINGUEM }

    private var fundo = -1.0
    private var voz = 0
    private var silencio = 0
    private var seguidos = 0
    private var tempo = 0
    var vez = Vez.ESPERANDO; private set
    /** Onde a fala começou, em milissegundos desde o início. */
    var comeco = 0; private set

    /** {@code db} é o volume de um pedaço de {@code ms} milissegundos. */
    fun ouvir(db: Double, ms: Int): Vez {
        if (vez == Vez.ACABOU || vez == Vez.NINGUEM) return vez
        tempo += ms
        if (fundo == -1.0) fundo = min(db, -38.0)
        // O fundo desce rápido e sobe devagar: uma frase longa não pode virar "barulho do lugar".
        fundo += (db - fundo) * if (db < fundo) .08 else if (vez == Vez.FALANDO) .0004 * ms / 20 else .012 * ms / 20
        val corte = max(fundo + if (vez == Vez.FALANDO) 6.0 else 8.0, -66.0)
        // Um estalo isolado não conta como voz: precisa durar 60 ms.
        if (db > corte) { voz += ms; seguidos += ms } else seguidos = 0
        if (seguidos >= 60) silencio = 0 else { silencio += ms; if (vez == Vez.ESPERANDO && silencio > 180) voz = 0 }
        if (vez == Vez.ESPERANDO) {
            if (voz >= 140) { vez = Vez.FALANDO; comeco = max(0, tempo - voz - 400) } else if (tempo >= espera) vez = Vez.NINGUEM
        } else if (silencio >= pausa) vez = Vez.ACABOU
        return vez
    }
}

object Onda {
    /** Aumenta uma gravação baixa até um volume bom, sem estourar. */
    fun reforcar(som: ShortArray): ShortArray {
        if (som.isEmpty()) return som
        val alto = Sinal.percentil(Sinal.volumes(som, 320), .95)
        val pico = som.maxOf { abs(it.toInt()) } / 32_768.0
        val ganho = min(.14 / max(alto, 1e-5), 40.0).coerceAtMost(max(1.0, 3 * .95 / max(pico, 1e-5)))
        if (ganho <= 1.05) return som
        return ShortArray(som.size) { val x = som[it] / 32_768.0 * ganho; ((if (abs(x) < .8) x else (if (x > 0) 1 else -1) * (.8 + .2 * Math.tanh((abs(x) - .8) / .2))) * 32_767).toInt().toShort() }
    }

    fun wav(som: ShortArray, taxa: Int): ByteArray {
        val b = ByteBuffer.allocate(44 + som.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + som.size * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(taxa).putInt(taxa * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(som.size * 2)
        som.forEach(b::putShort)
        return b.array()
    }

    class Som(val amostras: ShortArray, val taxa: Int)

    /** Lê o WAV que a voz do Android gera. Aceita um ou dois canais de 16 bits e cabeçalhos incompletos. */
    fun ler(bytes: ByteArray): Som? {
        if (bytes.size < 44 || String(bytes, 0, 4) != "RIFF") return null
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var i = 12; var taxa = 0; var canais = 1
        while (i + 8 <= bytes.size) {
            val nome = String(bytes, i, 4); val tamanho = b.getInt(i + 4)
            if (nome == "fmt ") { if (b.getShort(i + 22).toInt() != 16) return null; canais = b.getShort(i + 10).toInt(); taxa = b.getInt(i + 12) }
            if (nome == "data") {
                val total = (if (tamanho in 1..bytes.size - i - 8) tamanho else bytes.size - i - 8) / 2 / canais
                if (taxa <= 0) return null
                return Som(ShortArray(total) { b.getShort(i + 8 + it * 2 * canais) }, taxa)
            }
            if (tamanho < 0) return null
            i += 8 + tamanho + tamanho % 2
        }
        return null
    }

    /** Abertura da boca, de 0 a 1, a cada 20 ms. */
    fun boca(som: Som): FloatArray {
        val volumes = Sinal.volumes(som.amostras, som.taxa / 50)
        val alto = max(Sinal.percentil(volumes, .95), .01)
        return FloatArray(volumes.size) { (volumes[it] / alto).toFloat().coerceIn(0f, 1f) }
    }

    /** Largura da boca pelo brilho do som: chiado e "i" abrem para os lados, "o" e "u" fecham. */
    fun largura(som: Som): FloatArray {
        val passo = som.taxa / 50
        return FloatArray(som.amostras.size / passo) { q ->
            var trocas = 0
            for (i in q * passo + 1 until (q + 1) * passo) if (som.amostras[i] >= 0 != som.amostras[i - 1] >= 0) trocas++
            ((trocas * 25f - 900f) / 1_300f).coerceIn(-1f, 1f)
        }
    }
}

/** Transforma o texto que está chegando em frases boas de ouvir. */
class Frases {
    private var lido = 0

    /** {@code texto} é tudo o que chegou até agora. Devolve só as frases novas que já estão completas. */
    fun novas(texto: String, acabou: Boolean): List<String> {
        val prontas = ArrayList<String>()
        while (lido < texto.length) {
            val resto = texto.substring(lido)
            if (resto.trimStart().startsWith("```")) {
                val abre = resto.indexOf("```"); val fecha = resto.indexOf("```", abre + 3)
                if (fecha < 0 && !acabou) break
                lido += if (fecha < 0) resto.length else fecha + 3
                prontas += "O código está na tela."
                continue
            }
            val fim = corte(resto, acabou) ?: break
            lido += fim
            falavel(resto.substring(0, fim)).takeIf { it.any(Char::isLetterOrDigit) }?.let { prontas += it }
        }
        return prontas
    }

    private fun corte(resto: String, acabou: Boolean): Int? {
        for (i in resto.indices) {
            if (resto.startsWith("```", i)) return i
            val c = resto[i]
            if (c == '\n' && resto.substring(0, i).isNotBlank()) return i + 1
            if (c in ".!?…" && i + 1 < resto.length && resto[i + 1].isWhitespace() && i >= 12 && !ABREVIADO.containsMatchIn(resto.substring(0, i + 1))) return i + 1
            if (i > 220 && c in ",;: ") return i + 1
        }
        return if (acabou) resto.length else null
    }

    companion object {
        private val ABREVIADO = Regex("(?:^|\\s)(?:Sr|Sra|Dr|Dra|etc|ex|p|pág|n|\\d+)\\.$", RegexOption.IGNORE_CASE)

        fun falavel(texto: String): String {
            val linha = texto.trim()
            if (linha.startsWith("|") || linha.matches(Regex("[-*_\\s|:]+"))) return ""
            return linha.replace(Regex("!?\\[([^]]+)]\\([^)]*\\)"), "$1").replace(Regex("https?://\\S+"), "o link na tela").replace(Regex("^\\s*(?:#{1,6}|>|[-*+•])\\s+"), "")
                .replace(Regex("[*_`~#]+"), " ").replace(Regex("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{FE0F}\\x{200D}]"), "").replace(Regex("\\s+"), " ").trim().let(ai.kouran.pessoal.Chamado::falar)
        }
    }
}
