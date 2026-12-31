package ai.kouran.pessoal

import android.app.Application
import ai.kouran.pessoal.conversa.Banco
import ai.kouran.pessoal.conversa.Cerebro
import ai.kouran.pessoal.conversa.Cliente
import ai.kouran.pessoal.conversa.Cofre
import ai.kouran.pessoal.conversa.Modelos
import ai.kouran.pessoal.voz.Falante
import ai.kouran.pessoal.voz.Voz

class Kouran : Application() {
    lateinit var guardado: Guardado
        private set

    val modelos by lazy { Modelos(Cofre(this, "chaves"), Cliente()) }
    val cerebro by lazy { Cerebro(Banco(this), modelos) { guardado.nome } }
    val voz by lazy { Voz(this, cerebro, modelos, Falante(this, { guardado.voz }, { guardado.velocidade })) { guardado.leitura } }

    override fun onCreate() {
        super.onCreate()
        Falhas.vigiar(this)
        guardado = Guardado(this)
        guardado.registrarAbertura(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
    }
}
