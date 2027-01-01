package ai.kouran.pessoal.nucleo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Calcula cada quadro do núcleo. Não conhece Android nem placa gráfica, então pode ser testada sozinha. */
class Animacao(private val compacto: Boolean = false, private val sorte: Random = Random.Default) {
    var t = 0f; private set
    var fase = 0f; private set
    var giro = .26f; private set
    var energia = .1f; private set
    var foco = 0f; private set
    var desfaz = 0f; private set
    var ouve = 0f; private set
    var alerta = 0f; private set
    var matiz = 0f; private set
    var painel = 0f; private set
    var brilhos = 0f; private set
    var pulso = 0f; private set
    var som = 0f; private set
    var zoom = if (compacto) .72f else .98f; private set
    val bracos = FloatArray(2)
    val olhoE = Expressao.SERENA.rosto.olho.copyOf()
    val olhoD = Expressao.SERENA.rosto.olho.copyOf()
    val boca = floatArrayOf(*Expressao.SERENA.rosto.boca, 0f)
    val olhar = FloatArray(2)
    val lugar = FloatArray(2)
    val inclina = FloatArray(2)
    val ondas = FloatArray(12) { if (it % 4 == 2) 9f else 0f }
    val ossos = FloatArray(104)
    val raios = FloatArray(52)
    val poeira = Poeira(if (compacto) 16 else 120, sorte)

    /** O temperamento: acima de 1 inventa mais, abaixo fica mais quieto. */
    var agito = 1f
    var estado = Estado.REPOUSO; private set
    var gesto: Gesto? = null; private set
    private var desde = 0f
    private var gestoDesde = 0f
    private var expressaoPropria: Expressao? = null
    /** O que o rosto mostra agora. */
    @Volatile var expressao = Expressao.SERENA; private set
    private var quietoDesde = 0f
    private var expressaoAte = 0f
    private var onda = 0
    private var piscar = 2f
    private var alvoOlhar = FloatArray(2)
    private var mudaOlhar = 1f
    private var tocado = 0f
    private var alvoInclina = FloatArray(2)
    private var proximaVida = 3.5f
    private var fala: FloatArray? = null
    private var volume = 0f
    private var escrita = 0f
    private var azulado = false
    private val poses = arrayOfNulls<FloatArray>(2)

    fun mudar(novo: Estado) {
        if (novo == estado && novo.dura == 0f) return
        estado = novo
        desde = t; quietoDesde = t
        if (novo != Estado.FELIZ && novo != Estado.REPOUSO) expressaoPropria = null
        if (novo.explode > 0) { poeira.explodir(novo.explode); ondular(0f, 0f, .8f) }
        azulado = novo == Estado.TROCANDO || azulado && novo == Estado.PENSANDO
        if (novo == Estado.CANCELADO) { fala = null; escrita = 0f; gesto = null }
        if (novo.gesto != null) gesticular(novo.gesto) else if (gesto?.dura == 0f) gesto = null
        proximaVida = t + 5 + sorte.nextFloat() * 5
    }

    fun gesticular(novo: Gesto) { if (!compacto) { gesto = novo; gestoDesde = t } }

    /** Som que está tocando agora: abertura de 0 a 1 e largura de -1 (ó) a 1 (í). null devolve a boca à expressão. */
    fun boca(abertura: Float?, largura: Float = 0f) { fala = abertura?.let { floatArrayOf(it, largura) } }

    /** Chegou texto. Move a boca de leve, sem fingir que há som. */
    fun texto(letras: Int) { escrita = min(1f, escrita + letras * .05f) }

    fun nivel(valor: Float) { volume = valor }

    /** Coordenadas de -1 a 1 a partir do centro, com y para cima. */
    fun tocar(x: Float, y: Float) {
        ondular(x * zoom, y * zoom, 1f)
        alvoOlhar = floatArrayOf(x.coerceIn(-1f, 1f), y.coerceIn(-1f, 1f))
        tocado = t + 1.6f
        mudaOlhar = 1.6f
        pulso += .5f
        expressar(TOQUE[sorte.nextInt(TOQUE.size)], 2.2f); quietoDesde = t
    }

    private fun ondular(x: Float, y: Float, forca: Float) { floatArrayOf(x, y, 0f, forca).copyInto(ondas, onda * 4); onda = (onda + 1) % 3 }

    fun expressar(qual: Expressao, segundos: Float) { expressaoPropria = qual; expressaoAte = t + segundos }

    /** Vida própria: em repouso ou conversando, o núcleo faz algo por conta dele de tempos em tempos. */
    private fun viver() {
        val livre = estado == Estado.REPOUSO || estado == Estado.CONVERSANDO || estado == Estado.EXPLICANDO || estado == Estado.OUVINDO
        if (!livre || t < proximaVida || t < tocado) return
        proximaVida = t + (4 + sorte.nextFloat() * 6) / agito
        if (estado == Estado.OUVINDO) { alvoInclina = floatArrayOf(sorte.nextFloat() * 1.6f - .8f, .3f); return }
        if (estado != Estado.REPOUSO) { gesticular(FALANDO[sorte.nextInt(FALANDO.size)]); return }
        // Sem nada para fazer há um bom tempo, ele fica com sono.
        if (t - quietoDesde > 75 && sorte.nextInt(3) > 0) { expressar(if (sorte.nextInt(4) == 0) Expressao.ENTEDIADA else Expressao.SONOLENTA, 6f); return }
        when (sorte.nextInt(13)) {
            8, 9 -> { expressar(SOLTAS[sorte.nextInt(SOLTAS.size)], 2.6f + sorte.nextFloat() * 2); pulso += .2f }
            10 -> { expressar(Expressao.BRINCALHONA, 2.8f); gesticular(Gesto.BRINCAR) }
            11 -> { expressar(Expressao.PISCADELA, 1.4f); gesticular(Gesto.ACENAR) }
            0, 1 -> { alvoOlhar = floatArrayOf(if (sorte.nextBoolean()) .9f else -.9f, .2f); mudaOlhar = 2.2f; expressar(Expressao.CURIOSA, 2.4f) }
            2 -> { expressar(Expressao.ALEGRE, 2.6f); pulso += .4f }
            3 -> { poeira.explodir(.35f); ondular(0f, 0f, .4f); expressar(Expressao.ENTUSIASMADA, 1.6f) }
            else -> { gesticular(SOZINHO[sorte.nextInt(SOZINHO.size)]); expressar(Expressao.ALEGRE, 3f) }
        }
    }

    fun passo(segundos: Float) {
        val dt = segundos.coerceIn(.001f, .06f)
        fun k(v: Float) = 1 - exp(-v * dt)
        t += dt
        if (estado.dura > 0 && t - desde > estado.dura) mudar(estado.depois)
        val e = estado
        viver()
        giro += (e.giro - giro) * k(2.2f); energia += (e.energia - energia) * k(3.4f); foco += (e.foco - foco) * k(2.4f)
        ouve += (e.ouve - ouve) * k(4f); alerta += (e.alerta - alerta) * k(3f); painel += (e.painel - painel) * k(4f)
        brilhos += (e.brilhos - brilhos) * k(4f); matiz += ((if (azulado) 1f else 0f) - matiz) * k(1.6f); som += (volume - som) * k(16f)
        val quebra = if (e.desfaz > 0) sin(min(1f, (t - desde) / e.dura) * PI.toFloat()) else 0f
        desfaz += (quebra - desfaz) * k(9f)
        zoom += ((if (compacto) .72f else if (poses[0] != null || poses[1] != null) 1.12f else .98f) - zoom) * k(2.6f)
        fase = (fase + giro * dt) % 6283f
        pulso += ((fala?.let { it[0] * .5f } ?: (sin(t * 1.5f) * .18f + som * .5f)) - pulso) * k(9f)
        for (i in 0..2) if (ondas[i * 4 + 2] < 3) { ondas[i * 4 + 2] += dt; ondas[i * 4 + 3] *= exp(-dt * 1.4f) }
        // Flutua como algo leve: três ritmos que nunca se alinham.
        val passeio = if (compacto) .012f else .026f
        lugar[0] = passeio * (sin(t * .53f) + .5f * sin(t * .91f + 2)); lugar[1] = passeio * (sin(t * .71f + 1) + .5f * sin(t * 1.13f))
        if (e != Estado.OUVINDO && t > proximaVida - 2) alvoInclina = floatArrayOf(sin(t * .31f), cos(t * .23f))
        for (i in 0..1) inclina[i] += (alvoInclina[i] - inclina[i]) * k(1.4f)
        rosto(e, dt, ::k)
        bracos(::k)
        poeira.passo(dt, t, foco, giro, energia)
    }

    private fun rosto(e: Estado, dt: Float, k: (Float) -> Float) {
        if (expressaoPropria != null && t > expressaoAte) expressaoPropria = null
        expressao = expressaoPropria ?: e.expressao
        val r = expressao.rosto
        piscar -= dt
        if (piscar < -.13f) piscar = if (sorte.nextInt(5) == 0) .12f else 2 + sorte.nextFloat() * 4
        val fechado = piscar < 0
        fun leva(de: FloatArray, para: FloatArray, v: Float) = para.forEachIndexed { i, x -> de[i] += (x - de[i]) * k(v) }
        for ((olho, alvo) in listOf(olhoE to r.esquerdo, olhoD to r.olho)) {
            leva(olho, if (fechado) floatArrayOf(alvo[0], alvo[1] * .12f, alvo[2] * .5f, alvo[3]) else alvo, if (fechado) 40f else 11f)
        }
        escrita *= exp(-dt * 3.2f)
        var (largura, abre, riso) = r.boca
        fala?.let { (v, l) -> largura = .050f + l * .024f + v * .012f; abre = .003f + v * (.050f - l * .012f); riso *= .5f }
            ?: run { if (escrita > .04f) abre += escrita * .015f * (.5f + .5f * sin(t * 11)) }
        leva(boca, floatArrayOf(largura, abre, riso, r.lado), if (fala != null) 26f else 10f)
        mudaOlhar -= dt
        if (mudaOlhar < 0) { mudaOlhar = 1.2f + sorte.nextFloat() * 3; alvoOlhar = floatArrayOf(sorte.nextFloat() * .9f - .45f, sorte.nextFloat() * .6f - .3f) }
        leva(olhar, when {
            t < tocado -> alvoOlhar
            e == Estado.DIGITANDO -> floatArrayOf(0f, -.9f)
            e == Estado.PENSANDO -> floatArrayOf(sin(t * .9f) * .5f, .45f)
            else -> alvoOlhar
        }, 6f)
    }

    private fun bracos(k: (Float) -> Float) {
        gesto?.let { if (it.dura > 0 && t - gestoDesde > it.dura) gesto = null }
        val pose = gesto?.pose?.invoke(t - gestoDesde)
        for (lado in 0..1) {
            val alvo = (if (lado == 0) pose?.direito else pose?.esquerdo)?.numeros()
            bracos[lado] += ((if (alvo != null) 1f else 0f) - bracos[lado]) * k(if (alvo != null) 4f else 5f)
            val atual = poses[lado]
            if (alvo != null) { if (atual == null) poses[lado] = alvo else alvo.forEachIndexed { i, x -> atual[i] += (x - atual[i]) * k(9f) } }
            else if (bracos[lado] < .02f) poses[lado] = null
            poses[lado]?.let { esqueleto(it, bracos[lado], if (lado == 0) 1f else -1f, lado * 13) }
        }
    }

    /** Uma pose vira 13 ossos: braço, antebraço, palma e cinco dedos de duas partes. */
    private fun esqueleto(q: FloatArray, cresce: Float, espelho: Float, de: Int) {
        var n = de
        fun osso(ax: Float, ay: Float, bx: Float, by: Float, r1: Float, r2: Float) {
            floatArrayOf(ax * espelho, ay, bx * espelho, by).copyInto(ossos, n * 4)
            raios[n * 2] = r1 * (.35f + .65f * cresce); raios[n * 2 + 1] = r2 * (.35f + .65f * cresce)
            n++
        }
        val cx = .40f + (q[0] - .40f) * cresce; val cy = -.20f + (q[1] + .20f) * cresce
        val px = cx + (q[2] - cx) * cresce; val py = cy + (q[3] - cy) * cresce
        val dir = q[4] * PI.toFloat() / 180
        fun x(a: Float, ang: Float, d: Float) = a + cos(ang) * d * cresce
        fun y(a: Float, ang: Float, d: Float) = a + sin(ang) * d * cresce
        osso(.40f, -.20f, cx, cy, .040f, .050f)
        osso(cx, cy, px, py, .052f, .036f)
        val mx = x(px, dir, .094f); val my = y(py, dir, .094f)
        osso(x(px, dir, .018f), y(py, dir, .018f), mx, my, .044f, .062f)
        for (i in 0..4) {
            val dobra = q[5 + i]
            if (i == 0) {
                val bx = x(x(px, dir, .048f), dir + 1.35f, .043f); val by = y(y(py, dir, .048f), dir + 1.35f, .043f)
                val ang = dir + .85f - dobra * .7f
                val jx = x(bx, ang, .066f); val jy = y(by, ang, .066f); val fim = ang - .25f - dobra * 1.1f
                osso(bx, by, jx, jy, .0245f, .0215f); osso(jx, jy, x(jx, fim, .055f), y(jy, fim, .055f), .0215f, .0165f)
                continue
            }
            val onde = i - 2.5f; val avanca = .014f - kotlin.math.abs(onde) * .009f; val lateral = dir - PI.toFloat() / 2
            val bx = x(x(mx, dir, avanca), lateral, onde * .0345f); val by = y(y(my, dir, avanca), lateral, onde * .0345f)
            val ang = dir - onde * q[10] * (1 - dobra * .8f); val (l1, l2) = DEDOS[i - 1]
            val jx = x(bx, ang, l1 * (1 - dobra * .62f)); val jy = y(by, ang, l1 * (1 - dobra * .62f)); val fim = ang + dobra * 2.6f
            osso(bx, by, jx, jy, .0205f, .0185f); osso(jx, jy, x(jx, fim, l2 * (1 - dobra * .45f)), y(jy, fim, l2 * (1 - dobra * .45f)), .0185f, .0138f)
        }
    }

    private companion object {
        val DEDOS = arrayOf(.106f to .088f, .120f to .100f, .109f to .089f, .083f to .069f)
        val TOQUE = arrayOf(Expressao.ALEGRE, Expressao.CURIOSA, Expressao.RINDO, Expressao.PISCADELA, Expressao.SURPRESA, Expressao.ENVERGONHADA, Expressao.BRINCALHONA)
        val SOLTAS = arrayOf(Expressao.SONHADORA, Expressao.MALICIOSA, Expressao.ORGULHOSA, Expressao.CURIOSA, Expressao.DESCONFIADA, Expressao.ALIVIADA, Expressao.DETERMINADA, Expressao.RINDO)
        val SOZINHO = arrayOf(Gesto.ACENAR, Gesto.BRINCAR, Gesto.ESPREGUICAR, Gesto.DUVIDA, Gesto.APONTAR, Gesto.CUMPRIMENTAR)
        val FALANDO = arrayOf(Gesto.EXPLICAR, Gesto.EXPLICAR, Gesto.ENFATIZAR, Gesto.APONTAR, Gesto.DUVIDA)
    }
}

/** Partículas em volta. Guarda x, y, tamanho e brilho de cada uma. */
class Poeira(val total: Int, sorte: Random) {
    val dados = FloatArray(total * 4)
    private val a = FloatArray(total) { sorte.nextFloat() * 6.283f }
    private val base = FloatArray(total) { .42f + sorte.nextFloat() * .58f }
    private val r = base.copyOf()
    private val v = FloatArray(total) { .10f + sorte.nextFloat() * .26f }
    private val vr = FloatArray(total)
    private val tamanho = FloatArray(total) { .4f + sorte.nextFloat() }
    private val passo = FloatArray(total) { sorte.nextFloat() * 6.283f }

    fun explodir(forca: Float) { for (i in 0 until total) if (i % 4 != 0) { r[i] = min(r[i], .5f); vr[i] = forca * (.5f + v[i] * 4) } }

    fun passo(dt: Float, t: Float, foco: Float, giro: Float, energia: Float) {
        for (i in 0 until total) {
            val alvo = base[i] * (1 - foco * .42f) + if (foco > .3f) .08f else 0f
            a[i] += v[i] * dt * (.35f + giro * 1.4f) * if (i % 3 == 0) -1 else 1
            vr[i] += ((alvo - r[i]) * 1.6f - vr[i] * 1.7f) * dt
            r[i] += vr[i] * dt
            dados[i * 4] = cos(a[i]) * r[i]; dados[i * 4 + 1] = sin(a[i]) * r[i]; dados[i * 4 + 2] = tamanho[i]
            dados[i * 4 + 3] = if (r[i] < .33f) 0f else (.45f + .55f * sin(t * (1 + v[i] * 4) + passo[i])).coerceAtLeast(0f) * (.45f + energia * .8f)
        }
    }
}
