package ai.kouran.pessoal.nucleo

import org.json.JSONException
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class Corpo(val nome: String, val temPartes: Boolean = false) {
    CIRCULO("Esfera"), CRISTAL("Cristal", true), ESTRELA("Estrela", true), FLOR("Flor", true), ENGRENAGEM("Engrenagem", true), CUBO("Cubo"), GOTA("Gota"), CHAMA("Chama"),
    NUVEM("Nuvem", true), FANTASMA("Fantasma", true), CORACAO("Coração"), GATO("Gato"), COELHO("Coelho"), ALIEN("Alien"), IMAGEM("Minha imagem"),
}
enum class Olhos(val nome: String) { ARCO("Arco"), BOLA("Redondos"), PONTO("Pontinhos"), PIXEL("Pixel"), VISOR("Visor"), CICLOPE("Um olho só"), FENDA("Felino"), CORACAO("Corações"), ESTRELA("Estrelas") }
enum class Boca(val nome: String) { NORMAL("Normal"), DENTES("Com dentes"), ONDA("Onda de som"), PIXEL("Pixel"), BIGODE("Bigode"), NENHUMA("Sem boca") }
enum class Acessorio(val nome: String) { NENHUM("Nenhum"), ANTENA("Antena"), OCULOS("Óculos"), COROA("Coroa"), CARTOLA("Cartola"), FONE("Fone"), CHIFRES("Chifres"), AUREOLA("Auréola"), LACO("Gravata-borboleta"), ASAS("Asas") }
enum class Aura(val nome: String) { NENHUMA("Nenhuma"), BRILHO("Brilho"), ANEIS("Anéis"), ORBITAS("Órbitas"), FAISCAS("Faíscas"), ONDAS("Ondas"), RAIOS("Raios"), PIXELS("Pixels") }
enum class Textura(val nome: String) { LISA("Lisa"), VIDRO("Vidro"), NEON("Só contorno"), LISTRAS("Listras"), PONTOS("Pontos"), CIRCUITO("Circuito"), ESTRELADA("Estrelada") }

/** A aparência de um núcleo. Tudo é livre: o dono muda cada número na tela de personalizar. Cores em ARGB. */
data class Forma(
    val corpo: Corpo = Corpo.CIRCULO, val cor1: Int = 0xFF7A3CFF.toInt(), val cor2: Int = 0xFFB14FFF.toInt(), val corDoRosto: Int = 0xFFFFFFFF.toInt(),
    val olhos: Olhos = Olhos.BOLA, val boca: Boca = Boca.NORMAL, val acessorio: Acessorio = Acessorio.NENHUM, val aura: Aura = Aura.BRILHO, val textura: Textura = Textura.LISA,
    val partes: Int = 6, val recorte: Float = .35f, val macio: Float = .3f, val largo: Float = 1f, val tamanho: Float = 1f, val giro: Float = 0f, val energia: Float = 1f,
    val rostoTamanho: Float = 1f, val rostoX: Float = 0f, val rostoY: Float = 0f, val maos: Boolean = true,
    /** Arquivo da imagem que vira o corpo, se o rosto é desenhado por cima e se o rosto original é coberto. */
    val imagem: String = "", val comRosto: Boolean = true, val cobrir: Boolean = false,
) {
    fun escrever(): String = JSONObject().put("corpo", corpo.name).put("cor1", cor1).put("cor2", cor2).put("corDoRosto", corDoRosto).put("olhos", olhos.name).put("boca", boca.name).put("acessorio", acessorio.name).put("aura", aura.name).put("textura", textura.name)
        .put("partes", partes).put("recorte", recorte.toDouble()).put("macio", macio.toDouble()).put("largo", largo.toDouble()).put("tamanho", tamanho.toDouble()).put("giro", giro.toDouble()).put("energia", energia.toDouble())
        .put("rostoTamanho", rostoTamanho.toDouble()).put("rostoX", rostoX.toDouble()).put("rostoY", rostoY.toDouble()).put("maos", maos).put("imagem", imagem).put("comRosto", comRosto).put("cobrir", cobrir).toString()

    companion object {
        private inline fun <reified T : Enum<T>> JSONObject.qual(nome: String, padrao: T) = enumValues<T>().firstOrNull { it.name == optString(nome) } ?: padrao
        private fun JSONObject.num(nome: String, padrao: Float, de: Float, ate: Float) = optDouble(nome, padrao.toDouble()).toFloat().let { if (it.isNaN()) padrao else it.coerceIn(de, ate) }

        /** Null quando o texto não é uma forma. Campos que faltam ou são estranhos ficam no padrão. */
        fun ler(texto: String): Forma? = try {
            val j = JSONObject(texto); val p = Forma()
            Forma(j.qual("corpo", p.corpo), j.optInt("cor1", p.cor1), j.optInt("cor2", p.cor2), j.optInt("corDoRosto", p.corDoRosto), j.qual("olhos", p.olhos), j.qual("boca", p.boca), j.qual("acessorio", p.acessorio), j.qual("aura", p.aura), j.qual("textura", p.textura),
                j.optInt("partes", p.partes).coerceIn(3, 16), j.num("recorte", p.recorte, 0f, .8f), j.num("macio", p.macio, 0f, 1f), j.num("largo", 1f, .55f, 1.6f), j.num("tamanho", 1f, .5f, 1.35f), j.num("giro", 0f, -1f, 1f), j.num("energia", 1f, .2f, 2.5f),
                j.num("rostoTamanho", 1f, .4f, 2f), j.num("rostoX", 0f, -.8f, .8f), j.num("rostoY", 0f, -.8f, .8f), j.optBoolean("maos", true), j.optString("imagem"), j.optBoolean("comRosto", true), j.optBoolean("cobrir", false))
        } catch (_: JSONException) { null }

        private fun cor(matiz: Float, sat: Float, luz: Float): Int {
            fun c(n: Float): Int { val k = (n + matiz / 60f) % 6; return ((luz - luz * sat * max(0f, min(min(k, 4 - k), 1f))) * 255).toInt().coerceIn(0, 255) }
            return (255 shl 24) or (c(5f) shl 16) or (c(3f) shl 8) or c(1f)
        }
        fun tinta(matiz: Float, sat: Float, luz: Float) = cor((matiz % 360 + 360) % 360, sat.coerceIn(0f, 1f), luz.coerceIn(0f, 1f))

        /** Uma aparência inventada, sempre a mesma para a mesma semente. Nunca sai roxa como o Khaoryn. */
        fun inventar(semente: Long): Forma {
            val s = Random(semente)
            fun <T> um(l: List<T>) = l[s.nextInt(l.size)]
            val m = (320f + s.nextFloat() * 290f) % 360; val corpo = um(Corpo.entries - Corpo.IMAGEM); val textura = um(Textura.entries)
            return Forma(corpo, tinta(m, .6f + s.nextFloat() * .35f, .85f + s.nextFloat() * .15f), tinta(m + 25 + s.nextFloat() * 110, .6f + s.nextFloat() * .4f, .55f + s.nextFloat() * .4f), if (s.nextInt(3) == 0 && textura != Textura.NEON) 0xFF101018.toInt() else 0xFFFFFFFF.toInt(),
                um(Olhos.entries), um(Boca.entries - Boca.NENHUMA), um(Acessorio.entries), um(Aura.entries - Aura.NENHUMA), textura, 4 + s.nextInt(8), .2f + s.nextFloat() * .35f, s.nextFloat(), .85f + s.nextFloat() * .35f, 1f, if (corpo in listOf(Corpo.ENGRENAGEM, Corpo.FLOR, Corpo.ESTRELA)) .3f else 0f, .7f + s.nextFloat())
        }

        /** Os agentes que vêm com o app têm cada um a sua cara. */
        fun deFabrica(id: Long): Forma? = when (id) {
            -1L -> Forma(Corpo.CIRCULO, 0xFF12C2E9.toInt(), 0xFF0B5FA5.toInt(), olhos = Olhos.CICLOPE, acessorio = Acessorio.ANTENA, aura = Aura.ORBITAS, textura = Textura.VIDRO, energia = 1.1f)
            -2L -> Forma(Corpo.CUBO, 0xFF1EE68A.toInt(), 0xFF0A5C45.toInt(), 0xFFCFFFE6.toInt(), Olhos.PIXEL, Boca.PIXEL, Acessorio.FONE, Aura.PIXELS, Textura.CIRCUITO, macio = .55f)
            -3L -> Forma(Corpo.GATO, 0xFFFFC24A.toInt(), 0xFFE07A1F.toInt(), 0xFF3A1D05.toInt(), Olhos.BOLA, Boca.NORMAL, Acessorio.OCULOS, Aura.FAISCAS, Textura.LISA, energia = .8f)
            -4L -> Forma(Corpo.GOTA, 0xFFFF5FA2.toInt(), 0xFF7B1E5A.toInt(), olhos = Olhos.ARCO, boca = Boca.BIGODE, acessorio = Acessorio.LACO, aura = Aura.ONDAS, textura = Textura.VIDRO, largo = 1.1f)
            -5L -> Forma(Corpo.ENGRENAGEM, 0xFFFF7A45.toInt(), 0xFFB3261E.toInt(), olhos = Olhos.VISOR, boca = Boca.ONDA, aura = Aura.ANEIS, textura = Textura.LISTRAS, partes = 9, recorte = .22f, macio = .4f, giro = .35f)
            else -> null
        }
    }
}

/** O contorno de cada corpo em pontos de -1 a 1, com y para baixo. Não conhece Android, então dá para testar sozinho. */
object Contorno {
    const val PONTOS = 120
    private const val VOLTA = (2 * PI).toFloat()

    /** {@code t} move o que é vivo no próprio contorno, como a chama e a barra do fantasma. */
    fun pontos(f: Forma, t: Float, saida: FloatArray = FloatArray(PONTOS * 2)): FloatArray {
        for (i in 0 until PONTOS) {
            val a = VOLTA * i / PONTOS
            var x: Float; var y: Float
            if (f.corpo == Corpo.CORACAO) { x = sin(a).pow(3) * .98f; y = -(13 * cos(a) - 5 * cos(2 * a) - 2 * cos(3 * a) - cos(4 * a)) / 16.5f - .06f }
            else { val r = raio(f, a, t); x = sin(a) * r; y = -cos(a) * r }
            if (f.corpo == Corpo.FANTASMA && y > .1f) { val dx = x.coerceIn(-.86f, .86f); val fundo = (1 - abs(dx) / .9f).coerceIn(0f, 1f).pow(.3f); x = dx * (1 + .08f * y); y = .1f + (y - .1f) * .4f + fundo * .5f + sin(dx * f.partes * 1.6f + t * 2.4f) * .09f * fundo }
            saida[i * 2] = x * f.largo.coerceAtMost(1.25f); saida[i * 2 + 1] = y / f.largo.coerceAtLeast(.8f)
        }
        return saida
    }

    /** {@code a} é o ângulo a partir do alto. */
    private fun raio(f: Forma, a: Float, t: Float): Float {
        val n = f.partes.coerceIn(3, 16); val fatia = VOLTA / n; val onde = (a / fatia) - floor(a / fatia)
        fun perto(centro: Float, largura: Float): Float { var d = abs(a - centro); if (d > PI) d = VOLTA - d; return (1 - d / largura).coerceAtLeast(0f) }
        return when (f.corpo) {
            Corpo.CRISTAL -> { val reto = cos(fatia / 2) / cos((onde - .5f) * fatia); reto + (.94f - reto) * f.macio }
            Corpo.ESTRELA -> { val bico = abs(onde * 2 - 1); val onda = .5f + .5f * cos(onde * VOLTA); 1 - f.recorte * (1 - (bico + (onda - bico) * f.macio)) }
            Corpo.FLOR -> 1 - f.recorte * (1 - abs(cos(a * n / 2)).pow(.6f + f.macio))
            Corpo.ENGRENAGEM -> { val dente = ((cos(onde * VOLTA) + .15f) * (5f - 3.6f * f.macio)).coerceIn(-1f, 1f); 1 - f.recorte * .5f * (1 - dente) }
            Corpo.CUBO -> { val p = 2.2f + (1 - f.macio) * 9; (abs(sin(a)).pow(p) + abs(cos(a)).pow(p)).pow(-1 / p) * .84f }
            Corpo.GOTA -> .74f + .50f * max(0f, cos(a)).pow(12) + .05f * max(0f, cos(a))
            Corpo.CHAMA -> { val b = a + sin(t * 2.6f) * .10f; val alto = max(0f, cos(b)); val longe = abs(b).let { if (it > PI) abs(VOLTA - it) else it }; .74f + .52f * (1 - longe / .80f).coerceAtLeast(0f).pow(1.5f) + .06f * alto + (sin(a * 5 + t * 5) * .5f + sin(a * 9 - t * 7.3f) * .5f) * .05f * (.2f + alto) }
            Corpo.NUVEM -> .80f + .17f * abs(sin(a * n / 2 + .4f))
            Corpo.GATO -> max(.86f, .86f + .40f * max(perto(.62f, .30f), perto(VOLTA - .62f, .30f)))
            Corpo.COELHO -> .74f + .46f * max(perto(.34f, .24f), perto(VOLTA - .34f, .24f)).pow(.45f)
            Corpo.ALIEN -> .80f + .18f * cos(a) + .06f * cos(2 * a)
            else -> .92f
        }
    }
}

/** O sentimento de um texto, para o rosto acompanhar o assunto. Null quando não dá para saber. */
object Humor {
    private val PISTAS = listOf(
        Expressao.RINDO to Regex("k{3,}|(?:ha){2,}|rsrs|😂|🤣|😆|piada|engracad|hilari"),
        Expressao.TRISTE to Regex("sinto muito|que pena|triste|infelizmente|saudade|faleceu|luto|😢|😭|😔"),
        Expressao.BRAVA to Regex("odeio|raiva|irritad|absurdo|que saco|porcaria|😡|🤬|😠"),
        Expressao.APAIXONADA to Regex("te amo|amei|apaixonad|lindo demais|linda demais|❤|😍|🥰|💜"),
        Expressao.ASSUSTADA to Regex("cuidado|perigo|urgente|socorro|medo|assustador|😱|⚠"),
        Expressao.ORGULHOSA to Regex("parabens|consegui|arrasou|mandou bem|vitoria|orgulho|🏆|🎉|💪"),
        Expressao.SONOLENTA to Regex("boa noite|com sono|dormir|cansad|😴|🥱"),
        Expressao.MALICIOSA to Regex("segredo|entre nos|aposto que|😏|😈"),
        Expressao.ENVERGONHADA to Regex("desculp|foi mal|errei|meu erro|vergonha|😳|🙈"),
        Expressao.SURPRESA to Regex("serio mesmo|nossa|uau|caramba|incrivel|😮|😲|🤯"),
        Expressao.DETERMINADA to Regex("bora|vamos la|partiu|mao na massa|🔥|🚀"),
        Expressao.DESCONFIADA to Regex("golpe|suspeit|estranho|duvido|sera que|🤨"),
        Expressao.ALIVIADA to Regex("ufa|ainda bem|que alivio|deu certo|😌|😅"),
        Expressao.SONHADORA to Regex("imagin|sonho|um dia|estrelas|universo|✨|🌙"),
        Expressao.PISCADELA to Regex("combinado|pode deixar|deixa comigo|fechou|😉"),
        Expressao.EMPATICA to Regex("entendo voce|estou aqui|to aqui|calma|vai passar|🤗"),
    )
    fun de(texto: String): Expressao? {
        val t = java.text.Normalizer.normalize(texto.lowercase().take(600), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        return PISTAS.mapNotNull { (e, r) -> r.find(t)?.let { e to it.range.first } }.minByOrNull { it.second }?.first
    }
}
