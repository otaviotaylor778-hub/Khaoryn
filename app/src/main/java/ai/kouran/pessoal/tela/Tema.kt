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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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

/** As cores de agora. Trocar a paleta repinta o app inteiro na hora. */
object Cores {
    var paleta by mutableStateOf(Paleta())
    val fundo get() = paleta.fundo
    val roxo get() = paleta.roxo
    val violeta get() = paleta.violeta
    val lavanda get() = paleta.lavanda
    val branco get() = paleta.branco
    val suave get() = paleta.suave
    val cartao get() = paleta.cartao
    val cartaoAlto get() = paleta.cartaoAlto
    val borda get() = paleta.borda
    val perigo get() = paleta.perigo
    val aceso get() = paleta.aceso
    val vidro get() = paleta.vidro
    val ambiente get() = paleta.ambiente
}

private val Inter = FontFamily(Font(R.font.inter_regular), Font(R.font.inter_medium, FontWeight.Medium), Font(R.font.inter_semibold, FontWeight.SemiBold))

@Composable
fun TemaKouran(conteudo: @Composable () -> Unit) {
    val base = Typography()
    fun TextStyle.inter() = copy(fontFamily = Inter, letterSpacing = 0.sp)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cores.roxo, onPrimary = Cores.branco, secondary = Cores.violeta, background = Cores.fundo, onBackground = Cores.branco, surface = Cores.cartao,
            onSurface = Cores.branco, onSurfaceVariant = Cores.suave, outline = Cores.paleta.contorno, surfaceContainerHigh = Cores.cartaoAlto, error = Cores.perigo,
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
