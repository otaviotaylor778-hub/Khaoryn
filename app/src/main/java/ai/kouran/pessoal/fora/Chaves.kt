package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.acao.Chave
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.voz.Leitura
import android.provider.Settings

/** O que cada chave muda de verdade. A voz, a conversa e as telas passam todas por aqui. */
object Chaves {
    fun ler(app: Kouran, c: Chave): Boolean = app.guardado.run {
        when (c) {
            Chave.FLUTUANTE -> flutuante; Chave.TRACINHO -> tracinho; Chave.COMIGO -> flutuante && !soQuandoChamar; Chave.BALAO -> balao; Chave.AVISO -> avisarResposta; Chave.SO_CHAMAR -> soQuandoChamar
            Chave.NOME -> escuta && Escuta.ensinado(app, Escuta.NOME); Chave.APAGADA -> ouvirApagada; Chave.FALA -> leitura != Leitura.NUNCA; Chave.DIRETO -> direto; Chave.FUNDO -> afundo; Chave.MEMORIA -> memoria
            Chave.MOVIMENTO -> !nucleoParado && !quieto; Chave.CONTAR -> contar
        }
    }

    /** Muda e devolve o que dizer ao dono. */
    fun por(app: Kouran, c: Chave, sim: Boolean): String {
        val g = app.guardado; val cobre = Settings.canDrawOverlays(app)
        when (c) {
            Chave.FLUTUANTE -> { g.flutuante = sim; if (sim) NucleoFlutuante.aparecer(app) else NucleoFlutuante.irEmbora() }
            Chave.TRACINHO -> { g.tracinho = sim; if (sim) g.flutuante = true; NucleoFlutuante.refazer(app) }
            Chave.COMIGO -> { g.flutuante = sim; if (sim) NucleoFlutuante.aparecer(app) }
            Chave.BALAO -> { g.balao = sim; if (!sim) NucleoFlutuante.semBalao() }
            Chave.AVISO -> g.avisarResposta = sim
            Chave.SO_CHAMAR -> { g.soQuandoChamar = sim; NucleoFlutuante.refazer(app) }
            Chave.NOME -> { g.escuta = sim; if (!sim) Escuta.desligar(app) else if (Escuta.ensinado(app, Escuta.NOME)) Escuta.ligar(app) else return "Liguei, mas falta você ensinar a sua voz uma vez, em Configurações, Fora do app." }
            Chave.APAGADA -> g.ouvirApagada = sim
            Chave.FALA -> { g.leitura = if (sim) Leitura.SEMPRE else Leitura.NUNCA; if (!sim) app.voz.calar() }
            Chave.DIRETO -> g.direto = sim; Chave.FUNDO -> g.afundo = sim; Chave.MEMORIA -> g.memoria = sim; Chave.CONTAR -> g.contar = sim
            Chave.MOVIMENTO -> { g.nucleoParado = !sim; if (sim) g.quieto = false; Sinais.parado = g.nucleoParado || g.quieto }
        }
        if (sim && !cobre && c in setOf(Chave.FLUTUANTE, Chave.TRACINHO, Chave.COMIGO)) return "Liguei, mas falta permitir “Aparecer sobre outros apps” em Configurações, Fora do app."
        return "${c.nome}: ${if (sim) "ligado" else "desligado"}."
    }
}
