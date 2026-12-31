package ai.kouran.pessoal.nucleo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import ai.kouran.pessoal.R

/** Avisos rápidos para o núcleo que está na tela, sem passar pela montagem da interface. */
object Sinais {
    private val vivos = java.util.concurrent.CopyOnWriteArrayList<NucleoView>()
    /** Só o ajuste do dono muda isto. */
    @Volatile var parado = false
        set(sim) { field = sim; vivos.forEach { it.acordar() } }
    internal fun entrar(v: NucleoView) { vivos += v }
    internal fun sair(v: NucleoView) { vivos -= v }
    private fun todos(acao: (Animacao) -> Unit) = vivos.forEach { it.pedir(acao) }
    fun gesto(qual: Gesto) = todos { it.gesticular(qual) }
    fun texto(letras: Int) = todos { it.texto(letras) }
    fun nivel(valor: Float) = todos { it.nivel(valor) }
    fun boca(abertura: Float?, largura: Float = 0f) = todos { it.boca(abertura, largura) }
}

@Composable
fun NucleoVivo(estado: Estado, modifier: Modifier = Modifier, compacto: Boolean = false, cumprimentar: Boolean = false, aoTocar: () -> Unit = {}) {
    var falhou by remember { mutableStateOf(false) }
    val nome = if (compacto) "" else "Núcleo do KouranAI"
    if (falhou) { Image(painterResource(R.drawable.singularidade), nome.ifEmpty { null }, modifier); return }
    var visto by remember { mutableStateOf<NucleoView?>(null) }
    AndroidView(
        { contexto -> NucleoView(contexto, compacto).also { v -> v.aoFalhar = { falhou = true }; if (cumprimentar) v.pedir { it.gesticular(Gesto.CUMPRIMENTAR) }; visto = v } },
        modifier.semantics { if (!compacto) contentDescription = nome }, update = { it.mudar(estado); it.aoTocar = aoTocar },
    )
    DisposableEffect(visto) {
        val atual = visto
        if (atual != null) Sinais.entrar(atual)
        onDispose { if (atual != null) Sinais.sair(atual) }
    }
}
