package ai.kouran.pessoal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Paleta da referência do dono. */
object Cores {
    val fundo = Color(0xFF0B0714)
    val roxo = Color(0xFF7A3CFF)
    val violeta = Color(0xFFB14FFF)
    val lavanda = Color(0xFFD9B8FF)
    val branco = Color(0xFFF5F1FF)
    val cartao = Color(0xFF150D26)
    val borda = Color(0xFF3B2666)
}

private val esquema = darkColorScheme(
    primary = Cores.roxo, onPrimary = Cores.branco, secondary = Cores.violeta, background = Cores.fundo, onBackground = Cores.branco,
    surface = Cores.cartao, onSurface = Cores.branco, onSurfaceVariant = Cores.lavanda, outline = Cores.borda,
)

class TelaPrincipal : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val guardado = (application as Kouran).guardado
        setContent {
            MaterialTheme(colorScheme = esquema) {
                Fundacao(guardado, montar = { Diagnostico.montar(this, display) }, copiar = ::copiar, enviar = ::enviar)
            }
        }
    }

    private fun copiar(texto: String) =
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Diagnóstico do KouranAI", texto))

    private fun enviar(texto: String) = startActivity(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null),
    )
}

@Composable
private fun Fundacao(guardado: Guardado, montar: () -> String, copiar: (String) -> Unit, enviar: (String) -> Unit) {
    // Este tipo de campo aplica cada letra na hora. O outro podia perder letras em digitação rápida.
    val anotacao = rememberTextFieldState(guardado.anotacao)
    var aviso by rememberSaveable { mutableStateOf("") }
    var diagnostico by rememberSaveable { mutableStateOf("") }
    val versoes = remember { guardado.versoes }
    Column(
        Modifier.fillMaxSize().background(Cores.fundo).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(painterResource(R.drawable.singularidade), contentDescription = null, Modifier.size(150.dp))
        Text("KouranAI", color = Cores.branco, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        Text(
            "Etapa 1: a fundação. Versão ${BuildConfig.VERSION_NAME}, aberta ${guardado.aberturas} ${if (guardado.aberturas == 1) "vez" else "vezes"}.",
            color = Cores.lavanda, textAlign = TextAlign.Center,
        )
        Cartao("Teste da atualização") {
            Text(
                if (versoes.size > 1) "Este app já foi atualizado: ${versoes.joinToString(" → ")}. A anotação abaixo deve ser a mesma de antes."
                else "Escreva algo e guarde. Depois da próxima versão, o texto precisa continuar aqui.",
                color = Cores.lavanda,
            )
            OutlinedTextField(anotacao, Modifier.fillMaxWidth(), label = { Text("Sua anotação") }, inputTransformation = InputTransformation.maxLength(500))
            Button({ guardado.anotacao = anotacao.text.toString(); aviso = "Anotação guardada." }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Guardar anotação") }
        }
        Cartao("Diagnóstico") {
            Text("Dados do celular e do app, para o Claude entender um problema. Não inclui o que você escreve.", color = Cores.lavanda)
            Button({ diagnostico = montar(); copiar(diagnostico); aviso = "Diagnóstico copiado. Cole na conversa." }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Copiar diagnóstico") }
            if (diagnostico.isNotEmpty()) {
                OutlinedButton({ enviar(diagnostico) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Enviar por outro app") }
                Text(diagnostico, color = Cores.branco, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        if (aviso.isNotEmpty()) Text(aviso, color = Cores.branco, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
private fun Cartao(titulo: String, conteudo: @Composable () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    Column(
        Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(forma).background(Cores.cartao).border(1.dp, Cores.borda, forma).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(titulo, color = Cores.branco, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        conteudo()
    }
}
