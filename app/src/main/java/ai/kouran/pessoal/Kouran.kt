package ai.kouran.pessoal

import android.app.Application
import ai.kouran.pessoal.acao.Agenda
import ai.kouran.pessoal.acao.Celular
import ai.kouran.pessoal.anexo.Desenhista
import ai.kouran.pessoal.anexo.Gaveta
import ai.kouran.pessoal.anexo.Internet
import ai.kouran.pessoal.conversa.Banco
import ai.kouran.pessoal.conversa.Cerebro
import ai.kouran.pessoal.conversa.Cliente
import ai.kouran.pessoal.conversa.Cofre
import ai.kouran.pessoal.conversa.Modelos
import ai.kouran.pessoal.conversa.Sobre
import ai.kouran.pessoal.fora.Olho
import ai.kouran.pessoal.guarda.Copia
import ai.kouran.pessoal.guarda.Porta
import ai.kouran.pessoal.local.ModelosDoCelular
import ai.kouran.pessoal.local.VozesDoCelular
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.voz.Chamada
import ai.kouran.pessoal.voz.Falante
import ai.kouran.pessoal.voz.Fase
import ai.kouran.pessoal.voz.Voz

class Kouran : Application() {
    lateinit var guardado: Guardado
        private set

    val vozes by lazy { VozesDoCelular(this) { guardado.ouvirAqui } }
    val locais by lazy { ModelosDoCelular(this) }
    val modelos by lazy { Modelos(Cofre(this, "chaves"), Cliente(), locais, vozes, fichario = Cofre(this, "fichas")) }
    val varredura by lazy { ai.kouran.pessoal.acao.Varredura(this) }
    val formas by lazy { ai.kouran.pessoal.nucleo.Formas(this) }
    val porta by lazy { Porta { guardado.trancado } }
    val copia by lazy { Copia(this, { banco.close() }) { banco.assentar() } }
    private val banco by lazy { Banco(this) }
    val agenda by lazy { Agenda(this, banco) }
    val gaveta by lazy { Gaveta(this) }
    val internet by lazy { if (BuildConfig.SERVIDOR_DE_PROVA.isEmpty()) Internet(modelos::pesquisar, chaveDeBusca = { modelos.busca.value }) else BuildConfig.SERVIDOR_DE_PROVA.let { Internet(modelos::pesquisar, it, it, it, it, it, it, { modelos.busca.value }) } }
    private val desenhista by lazy { if (BuildConfig.SERVIDOR_DE_PROVA.isEmpty()) Desenhista() else Desenhista(BuildConfig.SERVIDOR_DE_PROVA, passo = 1_000, classico = BuildConfig.SERVIDOR_DE_PROVA + "/prompt", comChave = BuildConfig.SERVIDOR_DE_PROVA + "/image") }
    val cerebro: Cerebro by lazy { Cerebro(banco, modelos, gaveta, internet, desenhista, Celular(this) { agenda }.ferramentas + Olho.ferramentas(this) + ai.kouran.pessoal.fora.Carteiro.ferramentas(this), { formas.jeito(it) }) { Sobre(guardado.nome, listOf(guardado.personalidade.texto(), guardado.jeito).filter { it.isNotBlank() }.joinToString(" "), guardado.memoria, direto = guardado.direto, afundo = guardado.afundo) } }
    val falante by lazy { Falante(this, { guardado.voz }, { guardado.velocidade }, vozes) }
    val voz by lazy { Voz(this, cerebro, modelos, falante) { guardado.leitura } }
    val chamada by lazy { Chamada(this, cerebro, modelos, falante) }

    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); if (level >= TRIM_MEMORY_UI_HIDDEN) { locais.soltarMemoria(); if (chamada.estado.value.fase == Fase.FIM) vozes.soltarMemoria() } }

    override fun onCreate() {
        super.onCreate()
        Falhas.vigiar(this)
        guardado = Guardado(this)
        Sinais.parado = guardado.nucleoParado
        guardado.vestir()
        ai.kouran.pessoal.acao.Varredura.agendar(this)
        guardado.registrarAbertura(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
    }
}
