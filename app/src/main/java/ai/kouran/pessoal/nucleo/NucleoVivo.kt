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

/** Um núcleo que está na tela, qualquer que seja o corpo. {@code quem} é 0 para o Khaoryn e o número do agente para os outros. */
interface Vivo { val quem: Long; val expressao: Expressao; fun pedir(acao: (Animacao) -> Unit); fun acordar() }

/** Avisos rápidos para o núcleo que está na tela, sem passar pela montagem da interface. */
object Sinais {
    private val vivos = java.util.concurrent.CopyOnWriteArrayList<Vivo>()
    /** De quem é a voz que está tocando: só a boca dele se mexe. */
    @Volatile var falando = 0L
    /** Só o ajuste do dono muda isto. */
    @Volatile var parado = false
        set(sim) { field = sim; vivos.forEach { it.acordar() } }
    /** Agentes que o dono mandou ficar quietos: parados e sem voz, mas obedecendo. */
    @Volatile var quietos: Set<Long> = emptySet()
    /** A cor escolhida pelo dono, em radianos a partir do roxo, e o quanto ela é viva. */
    @Volatile var tom = 0f
    @Volatile var vivo = 1f
    @Volatile var agito = 1f
    /** Sem placa gráfica, que só acontece no Android emulado, nada passeia. */
    @Volatile var lento = false
    /** O primeiro núcleo já abriu e disse se há placa gráfica. */
    @Volatile var medido = false
    /** O último volume ouvido e a última abertura da boca, para quem desenha o som de outro jeito. */
    @Volatile var volume = 0f
        private set
    @Volatile var fala = 0f
        private set
    fun entrar(v: Vivo) { vivos += v }
    fun sair(v: Vivo) { vivos -= v }
    private fun todos(acao: (Animacao) -> Unit) = vivos.forEach { it.pedir(acao) }
    fun gesto(qual: Gesto) = todos { it.gesticular(qual) }
    private fun dele(acao: (Animacao) -> Unit) { val l = vivos.filter { it.quem == falando }; (l.ifEmpty { vivos }).forEach { it.pedir(acao) } }
    fun texto(letras: Int) = dele { it.texto(letras) }
    fun expressar(quem: Long, qual: Expressao, segundos: Float) = vivos.filter { it.quem == quem }.forEach { v -> v.pedir { it.expressar(qual, segundos) } }
    fun nivel(valor: Float) { volume = valor; todos { it.nivel(valor) } }
    fun boca(abertura: Float?, largura: Float = 0f) { fala = abertura ?: 0f; if (abertura == null) todos { it.boca(null) } else dele { it.boca(abertura, largura) } }
}

@Composable
fun NucleoVivo(estado: Estado, modifier: Modifier = Modifier, compacto: Boolean = false, cumprimentar: Boolean = false, decorativo: Boolean = false, aoCriar: (Vivo) -> Unit = {}, aoTocar: () -> Unit = {}) {
    var falhou by remember { mutableStateOf(false) }
    val nome = if (compacto || decorativo) "" else "Núcleo do Khaoryn"
    if (falhou) { Image(painterResource(R.drawable.singularidade), nome.ifEmpty { null }, modifier); return }
    var visto by remember { mutableStateOf<NucleoView?>(null) }
    AndroidView(
        { contexto -> NucleoView(contexto, compacto).also { v -> v.aoFalhar = { falhou = true }; if (cumprimentar) v.pedir { it.gesticular(Gesto.CUMPRIMENTAR) }; if (decorativo) v.setOnTouchListener(null); visto = v; aoCriar(v) } },
        modifier.semantics { if (nome.isNotEmpty()) contentDescription = nome }, update = { it.mudar(estado); it.aoTocar = aoTocar },
    )
    DisposableEffect(visto) {
        val atual = visto
        if (atual != null) Sinais.entrar(atual)
        onDispose { if (atual != null) Sinais.sair(atual) }
    }
}
