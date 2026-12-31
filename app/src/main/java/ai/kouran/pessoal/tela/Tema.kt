package ai.kouran.pessoal.tela

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.R

/** Paleta e letra da referência do dono. */
object Cores {
    val fundo = Color(0xFF0B0714)
    val roxo = Color(0xFF7A3CFF)
    val violeta = Color(0xFFB14FFF)
    val lavanda = Color(0xFFD9B8FF)
    val branco = Color(0xFFF5F1FF)
    val suave = Color(0xFFB9A9D6)
    val cartao = Color(0xFF150D26)
    val cartaoAlto = Color(0xFF21123F)
    val borda = Color(0xFF3B2666)
    val perigo = Color(0xFFFF7A93)
    val aceso = Brush.horizontalGradient(listOf(Color(0xFF6A2BF0), Color(0xFFA63CFF)))
    val vidro = Brush.verticalGradient(listOf(Color(0xFF1D1138), Color(0xFF120A22)))
    val ambiente = Brush.verticalGradient(0f to Color(0xFF140A28), .45f to fundo, 1f to Color(0xFF120826))
}

private val Inter = FontFamily(Font(R.font.inter_regular), Font(R.font.inter_medium, FontWeight.Medium), Font(R.font.inter_semibold, FontWeight.SemiBold))

@Composable
fun TemaKouran(conteudo: @Composable () -> Unit) {
    val base = Typography()
    fun TextStyle.inter() = copy(fontFamily = Inter, letterSpacing = 0.sp)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cores.roxo, onPrimary = Cores.branco, secondary = Cores.violeta, background = Cores.fundo, onBackground = Cores.branco, surface = Cores.cartao,
            onSurface = Cores.branco, onSurfaceVariant = Cores.suave, outline = Color(0xFF8B78B5), surfaceContainerHigh = Cores.cartaoAlto, error = Cores.perigo,
        ),
        typography = Typography(
            displaySmall = base.displaySmall.inter(), headlineMedium = base.headlineMedium.inter(), headlineSmall = base.headlineSmall.inter(), titleLarge = base.titleLarge.inter(),
            titleMedium = base.titleMedium.inter(), titleSmall = base.titleSmall.inter(), bodyLarge = base.bodyLarge.inter(), bodyMedium = base.bodyMedium.inter(),
            bodySmall = base.bodySmall.inter(), labelLarge = base.labelLarge.inter(), labelMedium = base.labelMedium.inter(), labelSmall = base.labelSmall.inter(),
        ),
        content = conteudo,
    )
}

/** "KouranAI" com o AI em violeta, como na referência. */
fun marca(antes: String = "") = buildAnnotatedString { append(antes); append("Kouran"); withStyle(SpanStyle(color = Cores.violeta)) { append("AI") } }

@Composable
fun BotaoRedondo(icone: ImageVector, nome: String, modifier: Modifier = Modifier, aceso: Boolean = false, ligado: Boolean = true, tamanho: Int = 48, aoTocar: () -> Unit) {
    val fundo = if (aceso) Modifier.background(Cores.aceso) else Modifier.background(Cores.vidro).border(1.dp, Cores.borda, CircleShape)
    Box(modifier.size(tamanho.dp).alpha(if (ligado) 1f else .45f).clip(CircleShape).then(fundo).clickable(ligado, onClickLabel = nome, role = Role.Button, onClick = aoTocar), Alignment.Center) {
        Icon(icone, nome, Modifier.size((tamanho * .46f).dp), tint = Cores.branco)
    }
}

@Composable
fun Cartao(titulo: String? = null, modifier: Modifier = Modifier, conteudo: @Composable () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    Column(modifier.widthIn(max = 640.dp).fillMaxWidth().clip(forma).background(Cores.vidro).border(1.dp, Cores.borda, forma).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        if (titulo != null) Text(titulo, color = Cores.branco, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        conteudo()
    }
}

/** Cabeçalho das telas de dentro: voltar, título no meio e o que mais couber à direita. */
@Composable
fun Cabecalho(titulo: String, voltar: () -> Unit, direita: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        BotaoRedondo(Icones.voltar, "Voltar", aoTocar = voltar)
        Text(titulo, Modifier.weight(1f).semantics { heading() }, Cores.branco, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        direita()
    }
}
