package ai.kouran.pessoal.tela

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ícones de traço fino, no estilo da referência. Desenhados aqui para não carregar uma biblioteca inteira. */
object Icones {
    private fun traco(vararg caminhos: String) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        caminhos.forEach { addPath(addPathNodes(it), stroke = SolidColor(Color.White), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }
    }.build()
    private fun bola(x: Double, y: Double, r: Double) = "M${x - r},${y}a$r,$r 0,1 0,${2 * r} 0a$r,$r 0,1 0,${-2 * r} 0"

    val menu by lazy { traco("M4,7H20M4,12H20M4,17H20") }
    val voltar by lazy { traco("M19,12H5M11,6L5,12L11,18") }
    val fechar by lazy { traco("M6,6L18,18M18,6L6,18") }
    val mais by lazy { traco("M12,5V19M5,12H19") }
    val seta by lazy { traco("M9,6L15,12L9,18") }
    val abaixo by lazy { traco("M6,9L12,15L18,9") }
    val pontos by lazy { traco(bola(5.0, 12.0, .6), bola(12.0, 12.0, .6), bola(19.0, 12.0, .6)) }
    val enviar by lazy { traco("M21,3L10,14M21,3L14,21L10,14L3,10Z") }
    val parar by lazy { traco("M7,7H17V17H7Z") }
    val lapis by lazy { traco("M4,20L5,16L16,5A2.1,2.1 0,0 1,19 8L8,19Z") }
    val codigo by lazy { traco("M8,7L3,12L8,17M16,7L21,12L16,17M14,4L10,20") }
    val grafico by lazy { traco("M5,20V13M12,20V8M19,20V4") }
    val camadas by lazy { traco("M12,3L21,8L12,13L3,8Z", "M3,12L12,17L21,12M3,16L12,21L21,16") }
    val conversa by lazy { traco("M5,4H19A2,2 0,0 1,21 6V14A2,2 0,0 1,19 16H11L6,20V16H5A2,2 0,0 1,3 14V6A2,2 0,0 1,5 4Z") }
    val historico by lazy { traco("M4,12A8,8 0,1 0,7 5.8M4,4V8H8M12,8V12L15,14") }
    val modelo by lazy { traco("M12,3L20,7.5V16.5L12,21L4,16.5V7.5Z", "M12,12L20,7.5M12,12V21M12,12L4,7.5") }
    val busca by lazy { traco(bola(11.0, 11.0, 7.0), "M20,20L16,16") }
    val ajustes by lazy { traco("M4,7H12M18,7H20M4,17H6M12,17H20", bola(15.0, 7.0, 2.6), bola(9.0, 17.0, 2.6)) }
    val celular by lazy { traco("M8,2.5H16A2,2 0,0 1,18 4.5V19.5A2,2 0,0 1,16 21.5H8A2,2 0,0 1,6 19.5V4.5A2,2 0,0 1,8 2.5ZM11,18.5H13") }
    val copiar by lazy { traco("M9,9H19V20H9Z", "M15,9V5H5V16H9") }
    val refazer by lazy { traco("M20,12A8,8 0,1 1,17 5.8M20,4V8H16") }
    val compartilhar by lazy { traco(bola(6.0, 12.0, 2.5), bola(18.0, 6.0, 2.5), bola(18.0, 18.0, 2.5), "M8.3,11L15.7,7M8.3,13L15.7,17") }
    val lixo by lazy { traco("M4,7H20M9,7V4H15V7M6,7L7,20H17L18,7M10,11V16M14,11V16") }
    val chave by lazy { traco(bola(8.0, 15.0, 4.0), "M11,12L20,3M17,6L20,9M14,9L16,11") }
    val certo by lazy { traco("M5,13L10,18L19,7") }
    val microfone by lazy { traco("M12,3A3,3 0,0 1,15 6V11A3,3 0,0 1,9 11V6A3,3 0,0 1,12 3Z", "M5,11A7,7 0,0 0,19 11M12,18V21") }
    val telefone by lazy { traco("M6,3H9L11,8L8.5,10A12,12 0,0 0,14 15.5L16,13L21,15V18A3,3 0,0 1,18 21A15,15 0,0 1,3 6A3,3 0,0 1,6 3Z") }
    val som by lazy { traco("M4,9V15H8L13,19V5L8,9Z", "M16,9A4,4 0,0 1,16 15M18.5,6.5A8,8 0,0 1,18.5 17.5") }
    val memoria by lazy { traco("M12,5C7,5 4,6.3 4,8S7,11 12,11S20,9.7 20,8S17,5 12,5Z", "M4,8V16C4,17.7 7,19 12,19S20,17.7 20,16V8M4,12C4,13.7 7,15 12,15S20,13.7 20,12") }
    val sino by lazy { traco("M6,16V11A6,6 0,0 1,18 11V16L20,18H4ZM10,21H14") }
    val pessoa by lazy { traco(bola(12.0, 8.0, 4.0), "M4,21A8,8 0,0 1,20 21") }
    val globo by lazy { traco(bola(12.0, 12.0, 9.0), "M3,12H21M12,3C15,6 16,9 16,12S15,18 12,21C9,18 8,15 8,12S9,6 12,3") }
    val imagem by lazy { traco("M4,4H20V20H4Z", bola(9.0, 9.0, 1.6), "M4,17L10,12L14,16L17,13L20,16") }
    val camera by lazy { traco("M4,7H8L10,4H14L16,7H20V19H4Z", bola(12.0, 13.0, 3.6)) }
    val arquivo by lazy { traco("M6,3H14L19,8V21H6Z", "M14,3V8H19M9,13H16M9,17H14") }
    val baixar by lazy { traco("M12,4V15M7,11L12,16L17,11M4,20H20") }
    val brilho by lazy { traco("M12,3L14,10L21,12L14,14L12,21L10,14L3,12L10,10Z") }
}
