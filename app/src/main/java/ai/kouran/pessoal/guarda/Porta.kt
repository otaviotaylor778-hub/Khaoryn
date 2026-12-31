package ai.kouran.pessoal.guarda

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Tranca o app com a digital, o rosto ou a senha do celular. */
class Porta(private val usar: () -> Boolean) {
    var fechada by mutableStateOf(usar())
        private set
    var aviso by mutableStateOf("")
        private set
    private var saiu = 0L
    private var pedindo = false

    fun saiu() { saiu = SystemClock.elapsedRealtime() }
    /** Voltar em menos de um minuto não pede de novo. */
    fun voltou() { if (usar() && saiu != 0L && SystemClock.elapsedRealtime() - saiu > 60_000) fechada = true; if (!usar()) fechada = false }

    fun abrir(tela: Activity) {
        if (pedindo) return
        if (!tela.getSystemService(KeyguardManager::class.java).isDeviceSecure) { fechada = false; return }
        pedindo = true; aviso = ""
        BiometricPrompt.Builder(tela).setTitle("KouranAI").setSubtitle("Confirme que é você").setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL).build()
            .authenticate(CancellationSignal(), tela.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { pedindo = false; fechada = false }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { pedindo = false; aviso = errString?.toString().orEmpty() }
            })
    }

    companion object { fun temComo(tela: Activity) = tela.getSystemService(KeyguardManager::class.java).isDeviceSecure }
}
