package ai.kouran.pessoal

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import ai.kouran.pessoal.fora.NucleoFlutuante
import ai.kouran.pessoal.conversa.Ajudante
import ai.kouran.pessoal.acao.Regras
import ai.kouran.pessoal.acao.Regra
import ai.kouran.pessoal.acao.Gatilho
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
    val internet by lazy { if (BuildConfig.SERVIDOR_DE_PROVA.isEmpty()) Internet(modelos::pesquisar, chaveDeBusca = { modelos.busca.value }, soFora = true) else BuildConfig.SERVIDOR_DE_PROVA.let { Internet(modelos::pesquisar, it, it, it, it, it, it, { modelos.busca.value }) } }
    private val desenhista by lazy { if (BuildConfig.SERVIDOR_DE_PROVA.isEmpty()) Desenhista() else Desenhista(BuildConfig.SERVIDOR_DE_PROVA, passo = 1_000, classico = BuildConfig.SERVIDOR_DE_PROVA + "/prompt", comChave = BuildConfig.SERVIDOR_DE_PROVA + "/image") }
    /** O nome salvo de quem o dono chamou por apelido, pelo que ele já explicou. */
    fun contato(quem: String) = ai.kouran.pessoal.acao.Apelidos.de(quem, guardado.apelidos, cerebro.lembrancas.value.map { it.texto })
    /** Pessoas e agentes que ele costuma citar, para a voz não virar palavra parecida. */
    fun nomesDoDono() = (guardado.apelidos.flatMap { listOf(it.key, it.value) } + ai.kouran.pessoal.fora.Carteiro.recentes() + cerebro.ajudantes.value.filter { it.papel == ai.kouran.pessoal.conversa.Papel.AGENTE }.map { it.nome }).distinct()
    /** O dono disse para quem é, pelo nome ou pelo apelido. */
    fun mandouPara(pedido: String, quem: String): Boolean = ai.kouran.pessoal.fora.RegrasDoOlho.mandouPara(pedido, quem) || ai.kouran.pessoal.fora.RegrasDoOlho.mandou(pedido) && ai.kouran.pessoal.acao.Celular.simples(pedido).split(Regex("\\s+")).let { p -> (1..3).any { n -> p.windowed(n).any { j -> val d = j.joinToString(" "); d.length > 2 && contato(d).let { it != d && ai.kouran.pessoal.acao.Celular.simples(it) == ai.kouran.pessoal.acao.Celular.simples(contato(quem)) } } } }
    private fun novoCerebro() = Cerebro(banco, modelos, gaveta, internet, desenhista, Celular(this) { agenda }.ferramentas + Olho.ferramentas(this) + ai.kouran.pessoal.fora.Carteiro.ferramentas(this) + ai.kouran.pessoal.fora.Eu.ferramentas(this), { formas.jeito(it) }) { Sobre(guardado.nome, listOf(guardado.personalidade.texto(), guardado.jeito).filter { it.isNotBlank() }.joinToString(" "), guardado.memoria, direto = guardado.direto, afundo = guardado.afundo, ritmo = guardado.ritmo) }.also { it.criarRegra = ::criarRegra; it.regras = { t -> comoContar(t) } }
    val cerebro: Cerebro by lazy { novoCerebro().also { c -> c.manter(guardado.ultima(0), { guardado.ultima(0, it) }); c.emJanela = { quais, texto -> NucleoFlutuante.agentesEmJanela(this, quais, texto) } } }
    /** Cada agente com janela própria conversa por conta própria, e lembra onde parou. */
    private val dosAgentes = HashMap<Long, Cerebro>()
    fun cerebroDe(a: Ajudante): Cerebro = dosAgentes.getOrPut(a.id) { novoCerebro().also { c -> c.manter(guardado.ultima(a.id), { guardado.ultima(a.id, it) }) { c.conversarCom(a) } } }

    // ---- As funções do dono
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private fun criarRegra(texto: String): String? { val r = Regras.pedida(texto) ?: return null; guardado.regras = Regras.com(guardado.regras, r); return contar(r) }
    fun contar(r: Regra) = if (r.gatilho == Gatilho.BOTAO) "Pronto, criei o botão **${r.nome}** na minha janela. Ele faz isto: ${r.fazer}. Fica lá até você mandar mudar ou apagar." else "Função criada: quando acontecer “${r.quando}”, eu faço isto: ${r.fazer}. Vale até você mudar ou apagar."
    private fun comoContar(texto: String): String { val l = guardado.regras; if (l.isEmpty()) return ""
        return "Funções e botões que o dono criou em você:\n" + l.joinToString("\n") { "- ${it.nome}: ${it.quando} → ${it.fazer}" + if (it.ligada) "" else " (desligada)" } + Regras.ditas(l, texto).joinToString("") { "\nEle acabou de dizer a frase da função “${it.nome}”. Faça agora, com as ferramentas: ${it.fazer}" } }
    private val ultimas = HashMap<Gatilho, Long>()
    /** Aconteceu algo que pode ter uma função ligada. Devolve se alguma foi feita. */
    fun aconteceu(g: Gatilho, alvo: String = ""): Boolean {
        val l = Regras.da(guardado.regras, g, alvo); if (l.isEmpty()) return false
        // Uma função que fecha a janela não pode disparar a si mesma sem parar.
        val t = android.os.SystemClock.elapsedRealtime(); if (t - (ultimas[g] ?: -10_000) < 1_500) return false; ultimas[g] = t
        l.forEach { executar(it, if (alvo.isEmpty()) "" else alvo) }; return true
    }
    fun executar(r: Regra, quem: String = "") { linha.launch {
        ai.kouran.pessoal.acao.Desejos.virar(r.fazer)?.let { NucleoFlutuante.virar(this@Kouran, it); return@launch }
        kotlinx.coroutines.withTimeoutOrNull(120_000) { cerebro.tela.first { !it.ocupado } } ?: return@launch
        cerebro.enviar(r.fazer + if (r.gatilho == Gatilho.MENSAGEM && quem.isNotEmpty()) " (acabou de chegar mensagem de $quem)" else ""); if (guardado.leitura != ai.kouran.pessoal.voz.Leitura.NUNCA && r.gatilho != Gatilho.BOTAO) voz.acompanhar()
    } }
    private fun verEconomia() { ai.kouran.pessoal.nucleo.Cadencia.poupando = getSystemService(android.os.PowerManager::class.java).isPowerSaveMode }
    private val tomadas = object : android.content.BroadcastReceiver() { override fun onReceive(c: android.content.Context, i: android.content.Intent) { if (i.action == android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) { verEconomia(); return }; if (isInitialStickyBroadcast) return
        when (i.action) { android.content.Intent.ACTION_POWER_CONNECTED -> aconteceu(Gatilho.CARREGADOR); android.content.Intent.ACTION_POWER_DISCONNECTED -> aconteceu(Gatilho.SEM_CARREGADOR); android.content.Intent.ACTION_BATTERY_LOW -> aconteceu(Gatilho.BATERIA); android.content.Intent.ACTION_HEADSET_PLUG -> if (i.getIntExtra("state", 0) == 1) aconteceu(Gatilho.FONE) } } }

    /** Ele respondeu com a janela fechada: chega como mensagem de um contato, e dá para responder dali. */
    private fun vigiarRespostas() { linha.launch { kotlinx.coroutines.delay(1_500); var antes = false; /* Depois da primeira tela: abrir o app não espera por isto. */ cerebro.tela.collect { t ->
        if (antes && !t.ocupado && !cerebro.porTelefone) t.mensagens.lastOrNull()?.takeIf { it.papel == "assistant" && !NucleoFlutuante.appAberto && !NucleoFlutuante.janelaAberta }?.let { ai.kouran.pessoal.acao.Avisos.conversa(this@Kouran, 0, "Khaoryn", t.mensagens.takeLast(4), t.conversa) }
        antes = t.ocupado } } }
    val falante by lazy { Falante(this, { guardado.voz }, { guardado.velocidade }, vozes) }
    val voz by lazy { Voz(this, cerebro, modelos, falante, ::nomesDoDono) { guardado.leitura } }
    val chamada by lazy { Chamada(this, cerebro, modelos, falante) }

    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); if (level >= TRIM_MEMORY_UI_HIDDEN) { locais.soltarMemoria(); if (chamada.estado.value.fase == Fase.FIM) vozes.soltarMemoria() } }

    override fun onCreate() {
        super.onCreate()
        Falhas.vigiar(this)
        guardado = Guardado(this)
        Sinais.parado = guardado.nucleoParado || guardado.quieto
        modelos.dica = { nomesDoDono().take(40).joinToString(", ").let { "Khaoryn, WhatsApp, Hamster".takeIf { _ -> it.isEmpty() } ?: "Khaoryn, WhatsApp, $it" } + ". Manda oi pra ele no zap. Abre o YouTube. Aumenta o volume." }
        guardado.vestir()
        registerReceiver(tomadas, android.content.IntentFilter().apply { addAction(android.content.Intent.ACTION_POWER_CONNECTED); addAction(android.content.Intent.ACTION_POWER_DISCONNECTED); addAction(android.content.Intent.ACTION_BATTERY_LOW); addAction(android.content.Intent.ACTION_HEADSET_PLUG); addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) }, RECEIVER_NOT_EXPORTED)
        verEconomia(); vigiarRespostas()
        ai.kouran.pessoal.acao.Varredura.agendar(this)
        guardado.registrarAbertura(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
    }
}
