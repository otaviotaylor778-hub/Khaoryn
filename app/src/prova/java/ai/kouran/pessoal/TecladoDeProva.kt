package ai.kouran.pessoal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.inputmethodservice.InputMethodService
import android.util.Base64

/** Recebe o texto do roteiro de prova e escreve letra por letra, como os dedos no teclado da tela. */
class TecladoDeProva : InputMethodService() {
    private val ouvido = object : BroadcastReceiver() {
        override fun onReceive(contexto: Context, pedido: Intent) {
            val campo = currentInputConnection ?: return
            if (pedido.getBooleanExtra("limpar", false)) { campo.performContextMenuAction(android.R.id.selectAll); campo.commitText("", 1) }
            String(Base64.decode(pedido.getStringExtra("texto").orEmpty(), Base64.DEFAULT)).forEach { campo.commitText(it.toString(), 1) }
            resultCode = 7
        }
    }
    override fun onCreate() { super.onCreate(); registerReceiver(ouvido, IntentFilter("kouran.digitar"), RECEIVER_EXPORTED) }
    override fun onDestroy() { unregisterReceiver(ouvido); super.onDestroy() }
    override fun onEvaluateInputViewShown() = false
    override fun onEvaluateFullscreenMode() = false
}
