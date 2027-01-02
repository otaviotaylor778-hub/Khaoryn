package ai.kouran.pessoal.nucleo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val VOLTA = (2 * PI).toFloat()

/** Quem pinta um núcleo fora da placa gráfica: o mesmo motor de expressões do Khaoryn em um corpo próprio. */
class VivoDeAgente(override val quem: Long) : Vivo {
    val animacao = Animacao(false)
    override fun pedir(acao: (Animacao) -> Unit) = acao(animacao)
    override fun acordar() = Unit
    override val expressao get() = animacao.expressao
}

@Composable
fun NucleoDeAgente(forma: Forma, estado: Estado, modifier: Modifier = Modifier, quem: Long = -999, nome: String = "", parado: Boolean = false, aoCriar: (Vivo) -> Unit = {}) {
    val vivo = remember(quem) { VivoDeAgente(quem) }
    val contexto = LocalContext.current
    // A imagem é reduzida para perto do tamanho em que aparece: nítida, sem pontilhado e sem gastar memória à toa.
    var lado by remember { mutableStateOf(0) }
    val imagem by produceState<ImageBitmap?>(null, forma.imagem, forma.corpo, lado) { value = if (lado == 0 || forma.corpo != Corpo.IMAGEM || forma.imagem.isEmpty()) null else withContext(Dispatchers.IO) { BitmapFactory.decodeFile(File(File(contexto.filesDir, "anexos"), forma.imagem).path)?.let { b -> val k = lado / maxOf(b.width, b.height).toFloat(); (if (k >= 1) b else Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true)).asImageBitmap() } } }
    val vidro = remember { Vidro.criar(contexto) }
    val quadro = remember { mutableLongStateOf(0) }
    val agora by rememberUpdatedState(estado)
    DisposableEffect(vivo) { if (!parado) Sinais.entrar(vivo); aoCriar(vivo); onDispose { Sinais.sair(vivo) } }
    LaunchedEffect(vivo, parado) {
        vivo.animacao.mudar(agora); vivo.animacao.passo(.03f); quadro.longValue++
        if (parado) return@LaunchedEffect
        var antes = 0L; var ritmo = 16L
        while (true) {
            withInfiniteAnimationFrameNanos { t ->
                vivo.animacao.mudar(agora); vivo.animacao.agito = forma.energia
                if (antes != 0L) Vidro.medir(((t - antes) / 1e6f).let { if (it < ritmo * 1.5f) minOf(it, 16.7f) else it })
                if (!Sinais.parado && quem !in Sinais.quietos) { vivo.animacao.passo(if (antes == 0L) .016f else (t - antes) / 1e9f); quadro.longValue = t }
                antes = t
            }
            ritmo = Cadencia.intervalo(agora != Estado.REPOUSO || vivo.animacao.gesto != null, lado in 1..260)
            delay(if (Sinais.lento) 2_500 else Cadencia.folga(ritmo))
        }
    }
    val lapis = remember { Lapis() }
    Canvas(modifier.onSizeChanged { s -> lado = minOf(s.width, s.height).let { if (it <= 0) 0 else if (it < 200) 192 else if (it < 420) 384 else if (it < 800) 768 else 1_024 } }.semantics { if (nome.isNotEmpty()) contentDescription = nome }) { quadro.longValue; lapis.run { pintar(forma, vivo.animacao, imagem, vidro) } }
}

/** As ferramentas de desenho, guardadas para não criar objetos a cada quadro. */
private class Lapis {
    private val corpo = Path(); private val risco = Path()
    private val pontos = FloatArray(Contorno.PONTOS * 2)

    fun DrawScope.pintar(f: Forma, n: Animacao, imagem: ImageBitmap?, pronto: Vidro?) {
        val vidro = pronto?.takeIf { Vidro.pode() && drawContext.canvas.nativeCanvas.isHardwareAccelerated }
        val t = n.t; val s = min(size.width, size.height); val r = s * .30f * f.tamanho
        val c1 = Color(f.cor1).perto(n.alerta); val c2 = Color(f.cor2).perto(n.alerta)
        val pulo = if (n.estado == Estado.FELIZ) abs(sin(t * 7)) * r * .30f else 0f
        val treme = if (n.estado == Estado.ERRO) sin(t * 34) * r * .02f else 0f
        val meio = Offset(size.width / 2 + n.lugar[0] * s + treme, size.height / 2 + n.lugar[1] * s * 1.3f + r * .08f - pulo)
        val respira = 1 + .025f * sin(t * 1.7f) + n.pulso * .07f; val achata = if (n.estado == Estado.FELIZ) 1 + .10f * cos(t * 14) else 1 + .015f * cos(t * 1.7f)
        if (vidro == null) aura(f, n, meio, r, c1, c2)
        // Sombra no chão: dá peso e mostra o pulo.
        drawOval(Color.Black.copy(alpha = .28f - pulo / r * .3f), Offset(meio.x - r * .6f, size.height / 2 + r * 1.28f), Size(r * 1.2f, r * .16f))
        withTransform({ translate(meio.x, meio.y); rotate(n.inclina[0] * 7 + (if (n.estado == Estado.PENSANDO) sin(t * 2) * 6 else 0f) + if (n.desfaz > .02f) n.desfaz * 360 else 0f, Offset.Zero); scale(respira * (2 - achata), respira * achata, Offset.Zero) }) {
            // A luz vai até a beirada da tela deste núcleo, e nunca passa dela.
            if (vidro != null) drawIntoCanvas { vidro.pintar(it.nativeCanvas, f, n, r, (s * .5f / r).coerceIn(1.3f, 1.72f), c1, c2, imagem?.asAndroidBitmap(), s > 150) }
            if (f.acessorio == Acessorio.ASAS) asas(n, r, c1, c2)
            if (vidro == null) if (f.corpo == Corpo.IMAGEM && imagem != null) foto(imagem, r) else forma(f, n, r, c1, c2)
            if (f.corpo != Corpo.IMAGEM || f.comRosto) withTransform({ translate(f.rostoX * r + n.olhar[0] * r * .07f, f.rostoY * r - n.olhar[1] * r * .06f); scale(f.rostoTamanho, f.rostoTamanho, Offset.Zero) }) {
                if (f.corpo == Corpo.IMAGEM && f.cobrir) drawOval(Brush.radialGradient(listOf(c2, c2, c2.copy(alpha = 0f)), Offset(0f, r * .1f), r * .72f), Offset(-r * .66f, -r * .46f), Size(r * 1.32f, r * 1.12f))
                rosto(f, n, r)
            }
            acessorio(f, n, r, c1, c2)
        }
        if (f.maos) maos(f, n, meio, r, c1, c2)
        sentimento(n.expressao, t, meio, r, c1)
    }

    private fun Color.perto(alerta: Float) = if (alerta < .02f) this else lerp(this, Color(0xFFFF4D5E), alerta * .55f)

    private fun DrawScope.aura(f: Forma, n: Animacao, m: Offset, r: Float, c1: Color, c2: Color) {
        val t = n.t; val forte = .55f + n.energia * .6f
        if (f.aura != Aura.NENHUMA) drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = (.42f * forte).coerceAtMost(.8f)), c2.copy(alpha = .14f), Color.Transparent), m, r * 1.75f), r * 1.75f, m)
        when (f.aura) {
            Aura.ANEIS -> for (i in 0..2) { val q = r * (1.28f + i * .13f); val a = (t * (26 + i * 17) * if (i % 2 == 0) 1 else -1) % 360; for (k in 0..i + 1) drawArc(c1.copy(alpha = .75f - i * .18f), a + k * 360f / (i + 2), 64f - i * 8, false, Offset(m.x - q, m.y - q), Size(q * 2, q * 2), style = Stroke(r * .035f, cap = StrokeCap.Round)) }
            Aura.ORBITAS -> for (i in 0..2) withTransform({ translate(m.x, m.y); rotate(i * 60f + sin(t * .4f) * 10, Offset.Zero) }) { drawOval(c1.copy(alpha = .38f), Offset(-r * 1.55f, -r * .46f), Size(r * 3.1f, r * .92f), style = Stroke(r * .022f)); val a = t * (1.1f + i * .3f) + i * 2; drawCircle(if (i == 1) c2 else c1, r * .085f, Offset(cos(a) * r * 1.55f, sin(a) * r * .46f)); drawCircle(Color.White, r * .035f, Offset(cos(a) * r * 1.55f, sin(a) * r * .46f)) }
            Aura.FAISCAS -> for (i in 0..13) { val a = i * 2.4f + t * .25f * if (i % 2 == 0) 1 else -1; val q = r * (1.15f + .5f * ((i * .37f + t * .16f) % 1f)); val b = (.5f + .5f * sin(t * 3 + i * 1.7f)); estrela(Offset(m.x + cos(a) * q, m.y + sin(a) * q), r * (.05f + .06f * b), (if (i % 3 == 0) Color.White else c1).copy(alpha = b)) }
            Aura.ONDAS -> for (i in 0..2) { val v = (t * .35f * (1 + n.som) + i / 3f) % 1f; drawCircle(c1.copy(alpha = (1 - v) * .6f), r * (1 + v * .75f), m, style = Stroke(r * .05f * (1 - v) + 1f)) }
            Aura.RAIOS -> for (i in 0..11) { val a = i * VOLTA / 12 + t * .18f; val q = r * (1.42f + .16f * sin(t * 4 + i * 2)); drawLine(c1.copy(alpha = .7f), Offset(m.x + cos(a) * r * 1.16f, m.y + sin(a) * r * 1.16f), Offset(m.x + cos(a) * q, m.y + sin(a) * q), r * .045f, StrokeCap.Round) }
            Aura.PIXELS -> for (i in 0..15) { val v = (t * .22f + i * .137f) % 1f; val a = i * 2.39f; val q = r * (1.05f + v * .7f); val l = r * .10f * (1 - v); drawRect((if (i % 2 == 0) c1 else c2).copy(alpha = 1 - v), Offset(m.x + cos(a) * q - l / 2, m.y + sin(a) * q - l / 2), Size(l, l)) }
            else -> Unit
        }
    }

    private fun DrawScope.estrela(o: Offset, r: Float, cor: Color) { drawLine(cor, Offset(o.x - r, o.y), Offset(o.x + r, o.y), r * .35f, StrokeCap.Round); drawLine(cor, Offset(o.x, o.y - r), Offset(o.x, o.y + r), r * .35f, StrokeCap.Round) }

    private fun DrawScope.forma(f: Forma, n: Animacao, r: Float, c1: Color, c2: Color) {
        val t = n.t; val g = f.giro * t; val cg = cos(g); val sg = sin(g)
        Contorno.pontos(f, t, pontos); corpo.rewind()
        for (i in 0 until Contorno.PONTOS) { val x = pontos[i * 2] * r; val y = pontos[i * 2 + 1] * r; val px = x * cg - y * sg; val py = x * sg + y * cg; if (i == 0) corpo.moveTo(px, py) else corpo.lineTo(px, py) }
        corpo.close()
        val neon = f.textura == Textura.NEON
        drawPath(corpo, c1.copy(alpha = .25f), style = Stroke(r * .20f, join = StrokeJoin.Round))
        if (neon) drawPath(corpo, Color(0xF0080612)) else drawPath(corpo, Brush.radialGradient(listOf(lerp(c1, Color.White, .28f), c1, c2), Offset(-r * .3f, -r * .45f), r * 1.75f))
        clipPath(corpo) { when (f.textura) {
            Textura.LISTRAS -> for (i in -6..6) { val x = (i + (t * .12f) % 1f) * r * .34f; drawLine(Color.White.copy(alpha = .13f), Offset(x - r * .6f, r * 1.3f), Offset(x + r * .6f, -r * 1.3f), r * .13f) }
            Textura.PONTOS -> for (i in -4..4) for (j in -4..4) drawCircle(Color.White.copy(alpha = .15f), r * .055f, Offset((i + (j and 1) * .5f) * r * .30f, j * r * .28f))
            Textura.CIRCUITO -> for (i in 0..7) { val a = i * VOLTA / 8 + .2f; val p = Offset(cos(a) * r * .62f, sin(a) * r * .62f); val q = Offset(cos(a) * r * 1.2f, p.y); val b = .25f + .55f * (.5f + .5f * sin(t * 3 - i)); drawLine(f.rosto().copy(alpha = b * .6f), p, q, r * .028f); drawCircle(f.rosto().copy(alpha = b), r * .045f, p) }
            Textura.ESTRELADA -> for (i in 0..21) { val a = i * 2.39f; val q = r * .2f + r * .9f * ((i * .618f) % 1f); drawCircle(Color.White.copy(alpha = .25f + .6f * (.5f + .5f * sin(t * 2 + i * 1.3f))), r * (.014f + .02f * (i % 3)), Offset(cos(a) * q, sin(a) * q)) }
            Textura.VIDRO -> { drawOval(Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color.Transparent), -r * .95f, -r * .1f), Offset(-r * .62f, -r * .88f), Size(r * 1.24f, r * .72f)); drawCircle(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color.White.copy(alpha = .22f)), Offset.Zero, r * 1.02f), r * 1.1f, Offset.Zero) }
            else -> if (!neon) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .28f), Color.Transparent), Offset(-r * .35f, -r * .5f), r * .7f), r * .7f, Offset(-r * .35f, -r * .5f))
        } }
        drawPath(corpo, if (neon) Brush.linearGradient(listOf(c1, lerp(c1, Color.White, .6f), c2), Offset(-r, -r), Offset(r, r)) else Brush.linearGradient(listOf(lerp(c1, Color.White, .5f), c2), Offset(-r, -r), Offset(r, r)), style = Stroke(if (neon) r * .07f else r * .03f, join = StrokeJoin.Round))
    }
    private fun Forma.rosto() = Color(corDoRosto)

    private fun DrawScope.foto(i: ImageBitmap, r: Float) {
        val lado = r * 2.5f; val k = lado / maxOf(i.width, i.height); val w = (i.width * k).toInt(); val h = (i.height * k).toInt()
        drawImage(i, IntOffset.Zero, IntSize(i.width, i.height), IntOffset(-w / 2, -h / 2), IntSize(w, h))
    }

    private fun DrawScope.rosto(f: Forma, n: Animacao, r: Float) {
        val cor = f.rosto(); val escuro = lerp(Color(f.cor2), Color.Black, .55f); val e = n.expressao
        // A sobrancelha diz o que o olho sozinho não diz: brava desce para o meio, triste sobe.
        fun sobrancelha(lado: Int, o: FloatArray) { val k = o[3]; if (abs(k) < .2f || o[1] < .016f) return; val x = lado * r * .32f; val y = -r * (.16f + (o[1] * 2.6f).coerceAtMost(.26f)) - r * .06f; val d = k * r * .30f; drawLine(cor, Offset(x - lado * r * .15f, y - d), Offset(x + lado * r * .15f, y + d), r * .055f, StrokeCap.Round) }
        fun olho(lado: Int, o: FloatArray) {
            val x = lado * r * .32f; val y = -r * .10f; val w = r * .17f * (o[0] / .088f); val abre = o[1]; val curva = o[2]
            if (!escuroOuClaro(cor)) drawCircle(Brush.radialGradient(listOf(cor.copy(alpha = .38f), lerp(cor, Color(f.cor1), .6f).copy(alpha = .14f), Color.Transparent), Offset(x, y), w * 2.3f), w * 2.3f, Offset(x, y))
            withTransform({ translate(x, y); rotate(-Math.toDegrees(o[3].toDouble()).toFloat() * lado * -1, Offset.Zero) }) {
                val coracao = f.olhos == Olhos.CORACAO || e == Expressao.APAIXONADA
                when {
                    coracao -> coracao(Offset(0f, 0f), w * 1.15f * (1 + .1f * sin(n.t * 6)), if (f.olhos == Olhos.CORACAO) cor else Color(0xFFFF4F7B))
                    f.olhos == Olhos.ESTRELA -> estrelaCheia(w * 1.15f, cor, n.t * 20)
                    // Quase fechado, todo olho vira um traço com a curva da emoção.
                    f.olhos != Olhos.VISOR && f.olhos != Olhos.PIXEL && (f.olhos == Olhos.ARCO || abre < .016f) && abre < .05f -> arco(w, curva * r * 3.4f, r * (.055f + abre * .9f), cor)
                    f.olhos == Olhos.PIXEL -> { val l = w * .55f; val alto = (l * (abre * 30).coerceIn(.3f, 2.3f)); drawRect(cor, Offset(-l, -alto), Size(l * 2, alto * 2)); if (curva > .05f) drawRect(escuro, Offset(-l * .5f, 0f), Size(l, alto)) }
                    else -> {
                        val h = r * (.05f + abre * 2.6f + curva.coerceAtLeast(0f) * .5f).coerceAtMost(.30f)
                        when (f.olhos) {
                            Olhos.PONTO -> drawOval(cor, Offset(-w * .42f, -h * .55f), Size(w * .84f, h * 1.1f))
                            Olhos.FENDA -> { drawOval(cor, Offset(-w, -h), Size(w * 2, h * 2)); drawOval(escuro, Offset(-w * .2f + n.olhar[0] * w * .4f, -h * .85f), Size(w * .4f, h * 1.7f)) }
                            else -> { drawOval(cor, Offset(-w, -h), Size(w * 2, h * 2)); val p = min(w, h) * .62f; val onde = Offset(n.olhar[0] * w * .35f, -n.olhar[1] * h * .3f); drawCircle(escuro, p, onde); drawCircle(Color.White, p * .36f, Offset(onde.x - p * .3f, onde.y - p * .35f)) }
                        }
                    }
                }
            }
        }
        when (f.olhos) {
            Olhos.CICLOPE -> { val o = n.olhoD; val h = r * (.06f + o[1] * 3.4f + o[2].coerceAtLeast(0f) * 1.2f).coerceAtMost(.36f); val w = r * .36f
                if (o[1] < .016f) withTransform({ translate(0f, -r * .1f) }) { arco(w * .8f, o[2] * r * 4, r * .07f, cor) } else {
                    drawOval(cor, Offset(-w, -r * .10f - h), Size(w * 2, h * 2)); val p = min(w, h) * .66f; val onde = Offset(n.olhar[0] * w * .4f, -r * .10f - n.olhar[1] * h * .3f)
                    drawCircle(Color(f.cor2), p, onde); drawCircle(escuro, p * .6f, onde); drawCircle(Color.White, p * .24f, Offset(onde.x - p * .32f, onde.y - p * .36f)) } }
            Olhos.VISOR -> { val h = r * .19f; drawRoundRect(Color(0xF0080A14), Offset(-r * .62f, -r * .10f - h), Size(r * 1.24f, h * 2), CornerRadius(h)); drawRoundRect(cor.copy(alpha = .5f), Offset(-r * .62f, -r * .10f - h), Size(r * 1.24f, h * 2), CornerRadius(h), style = Stroke(r * .02f))
                for ((lado, o) in listOf(-1 to n.olhoE, 1 to n.olhoD)) withTransform({ translate(lado * r * .27f + n.olhar[0] * r * .08f, -r * .10f); rotate(Math.toDegrees(o[3].toDouble()).toFloat() * lado, Offset.Zero) }) { arco(r * .13f, o[2] * r * 2.4f, r * (.05f + o[1] * 1.6f).coerceAtMost(.13f), cor) } }
            else -> { olho(-1, n.olhoE); olho(1, n.olhoD); sobrancelha(-1, n.olhoE); sobrancelha(1, n.olhoD) }
        }
        if (e == Expressao.ENVERGONHADA || e == Expressao.APAIXONADA) for (l in listOf(-1, 1)) drawOval(Color(0xFFFF6B8B).copy(alpha = .5f), Offset(l * r * .52f - r * .13f, r * .10f), Size(r * .26f, r * .12f))
        boca(f, n, r, cor, escuro)
    }

    private fun escuroOuClaro(c: Color) = c.red + c.green + c.blue < 1.2f
    private fun DrawScope.arco(w: Float, curva: Float, grosso: Float, cor: Color) { risco.rewind(); risco.moveTo(-w, curva * .5f); risco.quadraticTo(0f, -curva * 1.1f, w, curva * .5f); drawPath(risco, cor, style = Stroke(grosso.coerceAtLeast(1f), cap = StrokeCap.Round)) }
    private fun DrawScope.coracao(o: Offset, r: Float, cor: Color) { risco.rewind(); risco.moveTo(o.x, o.y + r * .9f); risco.cubicTo(o.x - r * 1.7f, o.y - r * .2f, o.x - r * .7f, o.y - r * 1.3f, o.x, o.y - r * .35f); risco.cubicTo(o.x + r * .7f, o.y - r * 1.3f, o.x + r * 1.7f, o.y - r * .2f, o.x, o.y + r * .9f); drawPath(risco, cor) }
    private fun DrawScope.estrelaCheia(r: Float, cor: Color, gira: Float) { risco.rewind(); for (i in 0..9) { val a = i * VOLTA / 10 - VOLTA / 4 + gira / 57.3f; val q = if (i % 2 == 0) r else r * .45f; if (i == 0) risco.moveTo(cos(a) * q, sin(a) * q) else risco.lineTo(cos(a) * q, sin(a) * q) }; risco.close(); drawPath(risco, cor) }

    private fun DrawScope.boca(f: Forma, n: Animacao, r: Float, cor: Color, escuro: Color) {
        if (f.boca == Boca.NENHUMA) return
        val b = n.boca; val w = r * b[0] * 3.3f; val abre = r * b[1] * 3.7f; val riso = r * b[2] * 4.2f; val y = r * .34f; val x = b[3] * r * 3
        withTransform({ translate(x, y) }) { when (f.boca) {
            Boca.ONDA -> { risco.rewind(); val alto = abre * 1.5f + r * .012f; for (i in 0..24) { val u = i / 24f * 2 - 1; val py = sin(u * 9 + n.t * 12) * alto * (1 - u * u) + riso * (1 - u * u) * .6f; if (i == 0) risco.moveTo(u * r * .32f, py) else risco.lineTo(u * r * .32f, py) }; drawPath(risco, cor, style = Stroke(r * .05f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
            Boca.PIXEL -> { val l = r * .085f; for (i in -2..2) { val sobe = if (abs(i) == 2) riso * .8f else 0f; val h = l + abre; drawRect(cor, Offset(i * l * 1.1f - l / 2, -sobe - h / 2), Size(l, h)) } }
            else -> {
                if (abre > r * .035f) {
                    risco.rewind(); risco.moveTo(-w, -riso * .4f); risco.quadraticTo(0f, riso * .5f, w, -riso * .4f); risco.quadraticTo(w * .7f, riso + abre * 1.5f, 0f, riso + abre * 1.6f); risco.quadraticTo(-w * .7f, riso + abre * 1.5f, -w, -riso * .4f); risco.close()
                    drawPath(risco, escuro); clipPath(risco) { drawOval(Color(0xFFFF6F8E), Offset(-w * .55f, riso + abre * .8f), Size(w * 1.1f, abre * 1.6f)); if (f.boca == Boca.DENTES) for (i in -3..3) drawRoundRect(Color.White, Offset(i * w * .3f - w * .14f, -riso * .5f), Size(w * .28f, abre * .6f + riso * .5f), CornerRadius(w * .05f)) }
                    drawPath(risco, cor, style = Stroke(r * .04f, join = StrokeJoin.Round))
                } else { risco.rewind(); risco.moveTo(-w, -riso * .45f); risco.quadraticTo(0f, riso, w, -riso * .45f); drawPath(risco, cor, style = Stroke(r * .052f, cap = StrokeCap.Round)); if (f.boca == Boca.DENTES) for (l in listOf(-1, 1)) { risco.rewind(); risco.moveTo(l * w * .6f - r * .03f, riso * .1f); risco.lineTo(l * w * .6f + r * .03f, riso * .1f); risco.lineTo(l * w * .6f, riso * .1f + r * .09f); risco.close(); drawPath(risco, Color.White) } }
                if (f.boca == Boca.BIGODE) for (l in listOf(-1, 1)) { risco.rewind(); risco.moveTo(0f, -r * .10f); risco.cubicTo(l * r * .12f, -r * .19f, l * r * .26f, -r * .10f, l * r * .40f, -r * (.17f + .02f * sin(n.t * 3))); risco.cubicTo(l * r * .30f, r * .01f, l * r * .12f, -r * .01f, 0f, -r * .06f); risco.close(); drawPath(risco, cor) }
            }
        } }
    }

    private fun DrawScope.acessorio(f: Forma, n: Animacao, r: Float, c1: Color, c2: Color) {
        val cor = f.rosto(); val t = n.t
        when (f.acessorio) {
            Acessorio.ANTENA -> { val b = sin(t * 2.6f) * r * .10f; risco.rewind(); risco.moveTo(0f, -r * .86f); risco.quadraticTo(b * .2f, -r * 1.1f, b, -r * 1.30f); drawPath(risco, c2, style = Stroke(r * .05f, cap = StrokeCap.Round)); drawCircle(c1.copy(alpha = .4f + .3f * sin(t * 5)), r * .17f, Offset(b, -r * 1.34f)); drawCircle(Color.White, r * .085f, Offset(b, -r * 1.34f)) }
            Acessorio.OCULOS -> { for (l in listOf(-1, 1)) { drawCircle(Color.White.copy(alpha = .12f), r * .27f, Offset(l * r * .33f, -r * .10f)); drawCircle(cor, r * .27f, Offset(l * r * .33f, -r * .10f), style = Stroke(r * .05f)); drawLine(cor, Offset(l * r * .60f, -r * .12f), Offset(l * r * .88f, -r * .22f), r * .045f, StrokeCap.Round) }; drawLine(cor, Offset(-r * .06f, -r * .12f), Offset(r * .06f, -r * .12f), r * .05f, StrokeCap.Round) }
            Acessorio.COROA -> { risco.rewind(); risco.moveTo(-r * .44f, -r * .74f); risco.lineTo(-r * .50f, -r * 1.16f); risco.lineTo(-r * .22f, -r * .96f); risco.lineTo(0f, -r * 1.28f); risco.lineTo(r * .22f, -r * .96f); risco.lineTo(r * .50f, -r * 1.16f); risco.lineTo(r * .44f, -r * .74f); risco.close(); drawPath(risco, Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFE0A100)), -r * 1.28f, -r * .74f)); for (l in -1..1) drawCircle(c1, r * .05f, Offset(l * r * .25f, -r * .85f)) }
            Acessorio.CARTOLA -> { drawRoundRect(Color(0xFF17131F), Offset(-r * .38f, -r * 1.42f), Size(r * .76f, r * .66f), CornerRadius(r * .06f)); drawRect(c1, Offset(-r * .38f, -r * .96f), Size(r * .76f, r * .12f)); drawRoundRect(Color(0xFF221B2E), Offset(-r * .62f, -r * .84f), Size(r * 1.24f, r * .12f), CornerRadius(r * .06f)); drawRoundRect(c1.copy(alpha = .7f), Offset(-r * .38f, -r * 1.42f), Size(r * .76f, r * .58f), CornerRadius(r * .06f), style = Stroke(r * .025f)) }
            Acessorio.FONE -> { drawArc(c2, 200f, 140f, false, Offset(-r * .98f, -r * 1.08f), Size(r * 1.96f, r * 1.96f), style = Stroke(r * .11f, cap = StrokeCap.Round)); for (l in listOf(-1, 1)) { drawRoundRect(c2, Offset(l * r * .96f - r * .13f, -r * .34f), Size(r * .26f, r * .52f), CornerRadius(r * .12f)); drawRoundRect(c1.copy(alpha = .5f + .5f * n.som.coerceIn(0f, 1f)), Offset(l * r * .96f - r * .05f, -r * .22f), Size(r * .10f, r * .28f), CornerRadius(r * .05f)) } }
            Acessorio.CHIFRES -> for (l in listOf(-1, 1)) { risco.rewind(); risco.moveTo(l * r * .30f, -r * .74f); risco.quadraticTo(l * r * .52f, -r * 1.05f, l * r * .44f, -r * 1.34f); risco.quadraticTo(l * r * .78f, -r * 1.06f, l * r * .62f, -r * .58f); risco.close(); drawPath(risco, Brush.verticalGradient(listOf(Color(0xFFFFF0E0), c2), -r * 1.3f, -r * .6f)) }
            Acessorio.AUREOLA -> { val y = -r * (1.24f + .04f * sin(t * 2)); drawOval(Color(0xFFFFE58A).copy(alpha = .35f), Offset(-r * .50f, y - r * .15f), Size(r, r * .30f), style = Stroke(r * .15f)); drawOval(Color(0xFFFFF3C4), Offset(-r * .50f, y - r * .15f), Size(r, r * .30f), style = Stroke(r * .05f)) }
            Acessorio.LACO -> { for (l in listOf(-1, 1)) { risco.rewind(); risco.moveTo(0f, r * .80f); risco.lineTo(l * r * .36f, r * .62f); risco.lineTo(l * r * .36f, r * .98f); risco.close(); drawPath(risco, cor) }; drawCircle(c1, r * .085f, Offset(0f, r * .80f)) }
            else -> Unit
        }
    }

    private fun DrawScope.asas(n: Animacao, r: Float, c1: Color, c2: Color) { val bate = sin(n.t * (4 + n.energia * 8)) * 16; for (l in listOf(-1, 1)) withTransform({ translate(l * r * .7f, -r * .1f); rotate(l * bate, Offset.Zero) }) { risco.rewind(); risco.moveTo(0f, 0f); risco.cubicTo(l * r * .5f, -r * .9f, l * r * 1.25f, -r * .8f, l * r * 1.05f, -r * .1f); risco.cubicTo(l * r * .95f, r * .25f, l * r * .4f, r * .35f, 0f, r * .2f); risco.close(); drawPath(risco, Brush.horizontalGradient(listOf(c2.copy(alpha = .9f), c1.copy(alpha = .55f)), if (l > 0) 0f else -r * 1.2f, if (l > 0) r * 1.2f else 0f)); drawPath(risco, Color.White.copy(alpha = .5f), style = Stroke(r * .025f)) } }

    /** Mãos soltas, que acompanham o mesmo repertório de gestos do Khaoryn. */
    private fun DrawScope.maos(f: Forma, n: Animacao, m: Offset, r: Float, c1: Color, c2: Color) {
        val t = n.t; val g = n.gesto; val alto = 1.02f * f.largo.coerceIn(.8f, 1.2f)
        fun mao(l: Int, x: Float, y: Float, tam: Float = .15f) { val o = Offset(m.x + l * x * r, m.y + y * r); drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = .55f), Color.Transparent), o, r * tam * 2f), r * tam * 2f, o); drawCircle(Brush.radialGradient(listOf(lerp(c1, Color.White, .4f), c1, c2), Offset(o.x - r * .05f, o.y - r * .06f), r * tam * 1.6f), r * tam, o); drawCircle(Color.White.copy(alpha = .35f), r * tam, o, style = Stroke(r * .018f)) }
        val solta = .48f + .05f * sin(t * 1.9f)
        when (g) {
            Gesto.CELEBRAR, Gesto.ESPREGUICAR -> { mao(-1, alto, -.85f - .12f * abs(sin(t * 6))); mao(1, alto, -.85f - .12f * abs(sin(t * 6 + .5f))) }
            Gesto.ACENAR, Gesto.CUMPRIMENTAR, Gesto.BRINCAR -> { mao(-1, alto, solta); mao(1, alto + .12f + .12f * sin(t * 7), -.72f) }
            Gesto.EXPLICAR, Gesto.ENFATIZAR -> { mao(-1, alto + .1f, .12f + .16f * sin(t * 2.3f)); mao(1, alto + .1f, .12f + .16f * sin(t * 1.9f + 2)) }
            Gesto.DUVIDA -> { mao(-1, alto + .2f, -.05f); mao(1, alto + .2f, -.05f) }
            Gesto.APONTAR, Gesto.INDICAR -> { mao(-1, alto, solta); mao(1, alto + .26f, -.30f + .06f * sin(t * 4)); drawLine(c1, Offset(m.x + (alto + .30f) * r, m.y - .36f * r), Offset(m.x + (alto + .46f) * r, m.y - .62f * r), r * .09f, StrokeCap.Round) }
            else -> if (n.estado == Estado.PENSANDO) { mao(-1, alto, solta); mao(1, .30f, .72f) } else if (n.estado == Estado.DIGITANDO || n.estado == Estado.FERRAMENTA) { mao(-1, .52f, .92f + .07f * sin(t * 14)); mao(1, .52f, .92f + .07f * sin(t * 14 + 2)) } else { mao(-1, alto, solta); mao(1, alto, .48f + .05f * sin(t * 1.9f + 1.2f)) }
        }
    }
}

/** O desenho de um sentimento ao lado do núcleo: zzz, corações, gota, interrogação. Serve para qualquer núcleo. */
fun DrawScope.sentimento(e: Expressao, t: Float, m: Offset, r: Float, cor: Color) {
    fun letra(s: String, x: Float, y: Float, tam: Float, c: Color, alfa: Float = 1f) = drawIntoCanvas { TINTA.color = c.copy(alpha = alfa.coerceIn(0f, 1f)).toArgb(); TINTA.textSize = tam; it.nativeCanvas.drawText(s, x, y, TINTA) }
    fun sobe(s: String, c: Color, quantos: Int) { for (i in 0 until quantos) { val v = (t * .45f + i / quantos.toFloat()) % 1f; letra(s, m.x + r * (.75f + .28f * sin(t * 1.5f + i * 2)) , m.y - r * (.55f + v * .9f), r * (.26f + .18f * v), c, sin(v * PI.toFloat()) * 1.2f) } }
    fun fixo(s: String, c: Color) = letra(s, m.x + r * .98f, m.y - r * (.78f + .07f * abs(sin(t * 5))), r * .62f, c)
    when (e) {
        Expressao.SONOLENTA -> sobe("z", Color.White, 3)
        Expressao.APAIXONADA -> sobe("♥", Color(0xFFFF5B86), 4)
        Expressao.SURPRESA, Expressao.ASSUSTADA -> fixo("!", Color(0xFFFFD45E))
        Expressao.CONFUSA, Expressao.DESCONFIADA -> fixo("?", lerp(cor, Color.White, .5f))
        Expressao.RINDO, Expressao.BRINCALHONA -> sobe("♪", Color(0xFFFFE08A), 2)
        Expressao.ORGULHOSA, Expressao.ENTUSIASMADA -> sobe("★", Color(0xFFFFD45E), 3)
        Expressao.DETERMINADA -> sobe("▲", Color(0xFFFF8A4C), 2)
        Expressao.SONHADORA -> sobe("✦", lerp(cor, Color.White, .6f), 3)
        Expressao.BRAVA -> { val o = Offset(m.x + r * .86f, m.y - r * .80f); val k = r * (.15f + .03f * sin(t * 9)); for (i in 0..3) { val a = i * 90f + 45; withTransform({ translate(o.x, o.y); rotate(a, Offset.Zero) }) { drawArc(Color(0xFFFF4D5E), 180f, 90f, false, Offset(k * .25f, k * .25f), Size(k, k), style = Stroke(r * .05f, cap = StrokeCap.Round)) } } }
        Expressao.ENVERGONHADA, Expressao.PREOCUPADA, Expressao.ALIVIADA -> { val v = (t * .6f) % 1f; gota(Offset(m.x + r * .80f, m.y - r * (.62f - v * .35f)), r * .13f, Color(0xFF8FD8FF).copy(alpha = 1 - v * .7f)) }
        Expressao.TRISTE -> { val v = (t * .5f) % 1f; gota(Offset(m.x - r * .34f, m.y + r * (.05f + v * .75f)), r * .09f, Color(0xFF8FD8FF).copy(alpha = 1 - v)) }
        else -> Unit
    }
}
private val GOTA = Path()
private fun DrawScope.gota(o: Offset, r: Float, cor: Color) { GOTA.rewind(); GOTA.moveTo(o.x, o.y - r * 1.7f); GOTA.quadraticTo(o.x + r * 1.5f, o.y + r * .4f, o.x, o.y + r); GOTA.quadraticTo(o.x - r * 1.5f, o.y + r * .4f, o.x, o.y - r * 1.7f); drawPath(GOTA, cor) }
private val TINTA = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
