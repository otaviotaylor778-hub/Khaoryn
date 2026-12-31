package ai.kouran.pessoal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ai.kouran.pessoal.tela.Cores
import ai.kouran.pessoal.tela.TelaAparelho
import ai.kouran.pessoal.tela.TelaInicio
import ai.kouran.pessoal.tela.TemaKouran

enum class Destino { INICIO, APARELHO, MEDICAO }

class TelaPrincipal : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val guardado = (application as Kouran).guardado
        setContent {
            TemaKouran {
                var destino by rememberSaveable { mutableStateOf(Destino.INICIO) }
                BackHandler(destino == Destino.APARELHO) { destino = Destino.INICIO }
                Box(Modifier.fillMaxSize().background(Cores.ambiente)) {
                    when (destino) {
                        Destino.INICIO -> TelaInicio { destino = it }
                        Destino.APARELHO -> TelaAparelho(guardado, { destino = Destino.INICIO }, { Diagnostico.montar(this@TelaPrincipal, display) }, ::copiar, ::enviar,
                            { Som.volumeDeMidia(this@TelaPrincipal) < .4f }) { destino = Destino.MEDICAO }
                        Destino.MEDICAO -> Medicao(this@TelaPrincipal) { resultado -> resultado?.let { guardado.medicao = it }; destino = Destino.APARELHO }
                    }
                }
            }
        }
    }

    private fun copiar(texto: String) =
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Diagnóstico do KouranAI", texto))

    private fun enviar(texto: String) = startActivity(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null),
    )
}
