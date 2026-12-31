package ai.kouran.pessoal

import android.app.Application
import ai.kouran.pessoal.conversa.Banco
import ai.kouran.pessoal.conversa.Cerebro
import ai.kouran.pessoal.conversa.Cliente
import ai.kouran.pessoal.conversa.Cofre
import ai.kouran.pessoal.conversa.Modelos
import ai.kouran.pessoal.conversa.Sobre
import ai.kouran.pessoal.voz.Chamada
import ai.kouran.pessoal.voz.Falante
import ai.kouran.pessoal.voz.Voz

class Kouran : Application() {
    lateinit var guardado: Guardado
        private set

    val modelos by lazy { Modelos(Cofre(this, "chaves"), Cliente()) }
    val cerebro by lazy { Cerebro(Banco(this), modelos) { Sobre(guardado.nome, guardado.jeito, guardado.memoria) } }
    val falante by lazy { Falante(this, { guardado.voz }, { guardado.velocidade }) }
    val voz by lazy { Voz(this, cerebro, modelos, falante) { guardado.leitura } }
    val chamada by lazy { Chamada(this, cerebro, modelos, falante) }

    override fun onCreate() {
        super.onCreate()
        Falhas.vigiar(this)
        guardado = Guardado(this)
        guardado.registrarAbertura(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
    }
}
