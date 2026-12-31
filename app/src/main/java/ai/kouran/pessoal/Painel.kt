package ai.kouran.pessoal

import android.os.Bundle
import java.lang.ref.WeakReference

/** O mesmo KouranAI em uma folha por cima do app que está aberto. Abre pelo núcleo flutuante, pelo widget e pelo botão rápido. */
class Painel : TelaPrincipal() {
    override val folha get() = true
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); atual = WeakReference(this) }

    companion object {
        private var atual = WeakReference<Painel>(null)
        /** Sai da frente sem interromper o que está sendo feito. */
        fun esconder() { atual.get()?.takeIf { !it.isFinishing }?.finish() }
    }
}
