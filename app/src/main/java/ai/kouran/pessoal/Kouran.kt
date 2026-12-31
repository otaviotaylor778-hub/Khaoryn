package ai.kouran.pessoal

import android.app.Application

class Kouran : Application() {
    lateinit var guardado: Guardado
        private set

    override fun onCreate() {
        super.onCreate()
        Falhas.vigiar(this)
        guardado = Guardado(this)
        guardado.registrarAbertura(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
    }
}
