package ai.kouran.pessoal.nucleo

import kotlin.math.abs
import kotlin.math.sin

/** Olho: largura, altura, curva (positiva sorri) e inclinação. Boca: largura, abertura e sorriso. */
class Rosto(val olho: FloatArray, val boca: FloatArray, val esquerdo: FloatArray = olho, val lado: Float = 0f)

private fun f(vararg x: Double) = FloatArray(x.size) { x[it].toFloat() }

enum class Expressao(val rosto: Rosto) {
    SERENA(Rosto(f(.088, .017, .050, .05), f(.036, .004, .014))),
    ATENTA(Rosto(f(.078, .030, .040, .02), f(.034, .005, .012))),
    ALEGRE(Rosto(f(.096, .013, .060, .05), f(.080, .018, .036))),
    CONCENTRADA(Rosto(f(.084, .018, .012, -.26), f(.040, .003, .0))),
    CURIOSA(Rosto(f(.074, .050, .014, .12), f(.030, .011, .010), f(.082, .026, .030, -.05), .02f)),
    SURPRESA(Rosto(f(.070, .078, .0, .0), f(.030, .038, .0))),
    CONFUSA(Rosto(f(.080, .026, .012, -.22), f(.048, .004, -.010), f(.072, .054, .006, .18), -.02f)),
    PREOCUPADA(Rosto(f(.074, .046, .006, .42), f(.044, .005, -.028))),
    SERIA(Rosto(f(.088, .020, .004, -.10), f(.052, .003, -.002))),
    EMPATICA(Rosto(f(.084, .028, .030, .22), f(.050, .005, .022))),
    ENTUSIASMADA(Rosto(f(.098, .018, .070, .06), f(.090, .044, .044))),
    RINDO(Rosto(f(.104, .012, .082, .10), f(.094, .056, .050))),
    TRISTE(Rosto(f(.080, .030, -.014, .46), f(.046, .004, -.036))),
    BRAVA(Rosto(f(.086, .034, -.006, -.48), f(.060, .010, -.022))),
    APAIXONADA(Rosto(f(.090, .058, .044, .12), f(.064, .020, .040))),
    ASSUSTADA(Rosto(f(.062, .090, .0, .16), f(.040, .030, -.016))),
    ORGULHOSA(Rosto(f(.100, .010, .034, -.10), f(.072, .006, .036), lado = .014f)),
    SONOLENTA(Rosto(f(.090, .009, -.020, .10), f(.026, .014, .0))),
    MALICIOSA(Rosto(f(.088, .022, .010, -.30), f(.070, .006, .030), f(.082, .030, .010, .10), .026f)),
    ENVERGONHADA(Rosto(f(.070, .016, .030, .34), f(.034, .004, .018), lado = -.012f)),
    DETERMINADA(Rosto(f(.088, .032, .006, -.34), f(.058, .006, .014))),
    DESCONFIADA(Rosto(f(.090, .012, .002, -.12), f(.044, .003, -.008), f(.082, .030, .004, -.06), .020f)),
    ALIVIADA(Rosto(f(.094, .010, -.036, .08), f(.060, .012, .030))),
    SONHADORA(Rosto(f(.082, .056, .024, .14), f(.040, .010, .020))),
    PISCADELA(Rosto(f(.090, .008, .046, .04), f(.072, .012, .036), f(.082, .046, .020, .04), .012f)),
    ENTEDIADA(Rosto(f(.086, .018, -.004, .04), f(.050, .003, -.006), lado = -.016f)),
    BRINCALHONA(Rosto(f(.078, .058, .020, .06), f(.076, .034, .036), f(.090, .014, .056, .05), .010f)),
}

/** O que está acontecendo no app. {@code depois} vale para acontecimentos passageiros. */
enum class Estado(
    val giro: Float, val energia: Float, val foco: Float, val expressao: Expressao, val dura: Float = 0f, val gesto: Gesto? = null,
    val explode: Float = 0f, val ouve: Float = 0f, val painel: Float = 0f, val alerta: Float = 0f, val desfaz: Float = 0f, val brilhos: Float = 0f,
) {
    REPOUSO(.26f, .14f, 0f, Expressao.SERENA),
    DIGITANDO(.36f, .24f, .1f, Expressao.ATENTA),
    ENVIANDO(1.5f, .9f, .3f, Expressao.ENTUSIASMADA, dura = .6f, explode = .9f),
    OUVINDO(.32f, .28f, 0f, Expressao.ATENTA, ouve = 1f),
    PENSANDO(1.5f, .5f, 1f, Expressao.CONCENTRADA),
    CONVERSANDO(.5f, .4f, .1f, Expressao.ALEGRE),
    EXPLICANDO(.5f, .44f, .1f, Expressao.ALEGRE, gesto = Gesto.EXPLICAR),
    FERRAMENTA(1f, .5f, .5f, Expressao.CURIOSA, painel = 1f),
    TROCANDO(2.2f, .8f, 0f, Expressao.SURPRESA, dura = 1.2f, desfaz = 1f),
    FELIZ(.7f, .8f, 0f, Expressao.ENTUSIASMADA, dura = 2.4f, gesto = Gesto.CELEBRAR, explode = 1f, brilhos = 1f),
    ERRO(.18f, .3f, 0f, Expressao.PREOCUPADA, alerta = 1f),
    CANCELADO(.2f, .06f, 0f, Expressao.SERENA, dura = 1.4f);

    val depois get() = if (this == ENVIANDO || this == TROCANDO) PENSANDO else REPOUSO
}

/** Cotovelo, punho, direção da mão em graus, quanto cada dedo dobra (polegar primeiro) e abertura dos dedos. */
class Braco(val cotX: Float, val cotY: Float, val punX: Float, val punY: Float, val direcao: Float, val dedos: FloatArray = ABERTA, val leque: Float = .2f) {
    fun numeros() = floatArrayOf(cotX, cotY, punX, punY, direcao, *dedos, leque)

    companion object {
        val ABERTA = floatArrayOf(.05f, 0f, 0f, .05f, .12f)
        val INDICADOR = floatArrayOf(.7f, 0f, .95f, .95f, .95f)
        val RELAXADA = floatArrayOf(.25f, .12f, .2f, .3f, .4f)
    }
}

class Pose(val direito: Braco? = null, val esquerdo: Braco? = null)

/** {@code dura} zero fica até o estado mudar. O lado esquerdo é espelhado na hora de desenhar. */
enum class Gesto(val dura: Float, val pose: (Float) -> Pose) {
    ACENAR(2.8f, { t -> Pose(Braco(.70f, -.20f, .76f + sin(t * 6.5f) * .035f, .06f, 90 + sin(t * 6.5f) * 20)) }),
    CUMPRIMENTAR(3.2f, { t -> Pose(Braco(.70f, -.20f, .76f + sin(t * 6) * .03f, .05f, 88 + sin(t * 6) * 16), Braco(.68f, -.34f, .80f, -.25f, 38f)) }),
    APONTAR(3.4f, { t -> Pose(Braco(.72f, -.24f, .74f, sin(t * 3) * .012f, 92 + sin(t * 2) * 4, Braco.INDICADOR, .1f), Braco(.68f, -.36f, .82f, -.30f, 20f)) }),
    EXPLICAR(0f, { t ->
        Pose(Braco(.68f, -.32f, .80f, -.17f + sin(t * 2.1f) * .04f, 48 + sin(t * 2.1f + .6f) * 14), Braco(.68f, -.34f, .80f, -.19f + sin(t * 1.7f + 2) * .045f, 44 + sin(t * 1.7f + 2.5f) * 14))
    }),
    ENFATIZAR(2.6f, { t -> Pose(Braco(.70f, -.22f, .76f, -.02f - abs(sin(t * 4.5f)) * .09f, 80f, floatArrayOf(.75f, .5f, .6f, .7f, .8f), .06f)) }),
    DUVIDA(3f, { t -> Braco(.70f, -.34f, .82f, -.17f + sin(t * 2) * .02f, 28f).let { Pose(it, it) } }),
    CELEBRAR(2.4f, { t -> Pose(Braco(.72f, 0f, .74f, .24f + abs(sin(t * 6)) * .05f, 78f), Braco(.72f, 0f, .74f, .24f + abs(sin(t * 6 + .5f)) * .05f, 78f)) }),
    INDICAR(3f, { t -> Pose(Braco(.72f, -.12f, .74f, -.34f - sin(t * 4) * .02f, -82f, Braco.INDICADOR, .1f)) }),
    /** Mostram um ponto da tela: o braço inteiro se estica e o dedo sai do corpo, para baixo ou para cima. */
    MOSTRAR_ABAIXO(3f, { t -> Pose(Braco(.74f, -.30f, .70f, -.52f - abs(sin(t * 4)) * .035f, -88f, Braco.INDICADOR, .1f)) }),
    MOSTRAR_ACIMA(3f, { t -> Pose(Braco(.76f, .04f, .70f, .50f + abs(sin(t * 4)) * .035f, 90f, Braco.INDICADOR, .1f)) }),
    ESPREGUICAR(3.2f, { t -> Pose(Braco(.70f, .06f, .66f, .34f + sin(t) * .02f, 104f, Braco.RELAXADA), Braco(.70f, .06f, .66f, .34f + sin(t + .4f) * .02f, 104f, Braco.RELAXADA)) }),
    BRINCAR(3.6f, { t -> Pose(Braco(.70f, -.24f, .77f + sin(t * 3) * .02f, -.02f, 84 + sin(t * 3) * 10, floatArrayOf(.1f, .15f + .35f * (.5f + .5f * sin(t * 8)), .15f + .35f * (.5f + .5f * sin(t * 8 + .8f)), .15f + .35f * (.5f + .5f * sin(t * 8 + 1.6f)), .2f + .35f * (.5f + .5f * sin(t * 8 + 2.4f))))) }),
}
