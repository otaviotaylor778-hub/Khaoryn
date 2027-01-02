package ai.kouran.pessoal.fora

import kotlinx.coroutines.sync.withLock
import ai.kouran.pessoal.conversa.Ajudantes
import ai.kouran.pessoal.acao.Celular
import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.R
import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.Som
import ai.kouran.pessoal.acao.Avisos
import ai.kouran.pessoal.conversa.Fala
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Pedido
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.voz.Atender
import ai.kouran.pessoal.voz.Despedida
import ai.kouran.pessoal.voz.Detector
import ai.kouran.pessoal.voz.Etapa
import ai.kouran.pessoal.voz.Fase
import ai.kouran.pessoal.voz.Microfone
import ai.kouran.pessoal.voz.Nome
import ai.kouran.pessoal.voz.Onda
import ai.kouran.pessoal.voz.Portao
import ai.kouran.pessoal.voz.SemSom
import ai.kouran.pessoal.voz.Voz
import android.Manifest
import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

enum class Ouvindo { DESLIGADA, NOME, PEDIDO, ENTENDENDO, CONVERSANDO }

/**
 * Espera o dono chamar "Khaoryn". Em silêncio só olha o volume; com voz, compara com o molde dentro do celular e joga fora na hora. Quando algo
 * soa como o nome, só aquela frase é transcrita para conferir se era mesmo com ele. Só existe com a chave ligada pelo dono, e o Android mostra o sinal verde e uma notificação o tempo todo.
 */
class Escuta : Service() {
    private val linha = ai.kouran.pessoal.Falhas.linha(Dispatchers.Main.immediate)
    private val app get() = application as Kouran
    private var rodando = false
    private var conversarAte = 0L
    /** Quantas vezes ainda espera o dono continuar antes de ir embora. Enquanto a janela está aberta pela voz, "já chega" sempre é ouvido. */
    private var voltas = 0

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { viva = null; linha.cancel(); agora.value = Ouvindo.DESLIGADA; super.onDestroy() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "desligar") app.guardado.escuta = false
        viva = this; if (!pode(this)) { stopSelf(); return START_NOT_STICKY }
        // O Android só deixa abrir o microfone com o app à vista. Fora disso, espera a próxima vez que o dono abrir.
        try { startForeground(Presenca.NUMERO, Presenca.aviso(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) } catch (_: RuntimeException) { viva = null; stopSelf(); return START_NOT_STICKY }
        if (!rodando) { rodando = true; arquivo(this, "falsos").delete(); linha.launch { while (true) try { viver(); break } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: RuntimeException) { ai.kouran.pessoal.Falhas.anotar(e); delay(3_000) } } }
        return START_NOT_STICKY
    }

    /** Em uma ligação o Android só entrega o microfone a quem tem o controle da tela ligado. Sem ele, não adianta insistir. */
    private fun emLigacao() = getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL
    private fun ocupado() = app.voz.estado.value.etapa != Etapa.PARADA || app.chamada.estado.value.fase != Fase.FIM || emLigacao() && !Olho.ligado() || ensinando
    /** Com a tela apagada não há o que fazer por ele, e o microfone aberto é o que mais gasta. */
    private fun dormindo() = !app.guardado.ouvirApagada && !getSystemService(PowerManager::class.java).isInteractive

    private suspend fun viver() {
        app.modelos.abrir()
        while (true) {
            if (!app.guardado.escuta) { stopSelf(); return }
            if (ocupado() || dormindo()) { agora.value = Ouvindo.DESLIGADA; delay(if (dormindo()) 900 else 500); continue }
            val nome = ensino(this, NOME); val chega = ensino(this, CHEGA)
            if (nome == null) { stopSelf(); return }
            val o = ouvido(this); val fino = app.guardado.ouvidoFino
            // O chamado pelo nome só vale para agentes que estão na tela e cujo nome o dono ensinou.
            val dosAgentes = NucleoFlutuante.agentes.value.mapNotNull { a -> ensino(this, "agente-${a.id}")?.let { a.id to Nome.Reconhecedor(o, it, fino) } }; naTela = NucleoFlutuante.agentes.value.map { it.id }
            try { escutar(dosAgentes, Nome.Reconhecedor(o, nome, fino, ensino(this, FALSOS)?.moldes.orEmpty()), chega?.let { Nome.Reconhecedor(o, it, fino) }); delay(300) } catch (_: SemSom) { agora.value = Ouvindo.DESLIGADA; delay(4_000) }
        }
    }

    /** O dono acabou de ser atendido só pelo nome, ou chegou mensagem: agora é a vez dele de falar. */
    @Volatile private var abrirOuvido = 0
    private var conferindo = false
    private var naTela: List<Long> = emptyList()
    /** Com quem é a conversa por voz: 0 é o Khaoryn. */
    private var com = 0L; private var suspeito = 0L
    private val fila = kotlinx.coroutines.sync.Mutex()
    /** O que já foi dito antes do dono respirar. A fala seguinte é emendada nisto, para o pedido não perder o começo. */
    private var antes: ShortArray? = null
    private var emendas = 0
    /** O dono continuou falando enquanto o nome era conferido. */
    private var depois: Detector? = null
    private var recomecar = false

    private suspend fun escutar(agentes: List<Pair<Long, Nome.Reconhecedor>>, nome: Nome.Reconhecedor, chega: Nome.Reconhecedor?) {
        var detector: Detector? = null
        val partes = ArrayDeque<ShortArray>(); val portao = Portao()
        // Algo parecido com o nome soou. Nada aparece ainda: a frase termina primeiro e é conferida.
        var suspeita: Detector? = null; var forte = false; var mudos = 0; var volta = 0; var eraChega = false; var falou = 0L
        agora.value = Ouvindo.NOME; recomecar = false; antes = null; depois = null
        /** Começa a ouvir o pedido. O que foi dito enquanto ele se aprontava também vale. */
        fun pedir(espera: Int) { val d = Detector(pausa = 1_500, espera = espera); partes.forEach { d.ouvir(Sinal.db(Sinal.rms(it)), 20) }; detector = if (d.vez == Detector.Vez.NINGUEM) Detector(pausa = 1_500, espera = espera).also { partes.clear() } else d }
        // Calmo é ninguém falando nem esperando resposta. No primeiro som, volta a ler na hora.
        var quieto = 0
        Microfone.ouvir(calmo = { quieto > 100 }) { p ->
            // Outro app pode calar o microfone sem avisar, e ele às vezes não volta sozinho: depois de um tempo de silêncio perfeito, abre de novo.
            if (p.all { it == 0.toShort() }) { if (++mudos > 50 * 6) return@ouvir false } else mudos = 0
            val db = Sinal.db(Sinal.rms(p))
            // Em silêncio, só o volume é olhado. E quem está parado não precisa acordar a tela 50 vezes por segundo.
            val sons = portao.passar(p, db)
            if (sons.isEmpty() && suspeita == null && detector == null && !conferindo) quieto++ else quieto = 0
            if (app.voz.falante.falando.value != 0L) falou = SystemClock.elapsedRealtime()
            val janelaOuFala = NucleoFlutuante.emCena || app.cerebro.tela.value.ocupado || app.voz.falante.falando.value != 0L
            var daVez = 0L; var foiNome: Int? = null; var foiChega: Int? = null
            for (x in sons) { nome.ouvir(x)?.let { foiNome = it; forte = nome.perto > 1.10f }; if (janelaOuFala) chega?.ouvir(x)?.let { foiChega = it }; if (foiNome == null) for ((id, r) in agentes) r.ouvir(x)?.let { foiNome = it; forte = false; daVez = id } }
            partes += p
            if (sons.isEmpty() && suspeita == null && detector == null && agora.value == Ouvindo.NOME && !conferindo && abrirOuvido == 0 && conversarAte == 0L && !recomecar && ++volta % 50 != 0) { while (partes.size > 150) partes.removeFirst(); return@ouvir true }
            withContext(Dispatchers.Main.immediate) {
                if (ocupado() || dormindo() || recomecar || !app.guardado.escuta || suspeita == null && !conferindo && agora.value == Ouvindo.NOME && naTela != NucleoFlutuante.agentes.value.map { it.id }) return@withContext false
                while (partes.size > 50 * 60) partes.removeFirst()
                // "Já chega" também é conferido: um som parecido não pode mandar ele embora.
                if (foiChega != null && foiNome == null) { foiNome = foiChega; forte = false; eraChega = true } else if (foiNome != null) eraChega = false
                if (abrirOuvido > 0) { pedir(abrirOuvido); voltas = 1; abrirOuvido = 0; depois = null; agora.value = Ouvindo.PEDIDO; return@withContext true }
                foiNome?.let { quando -> if (agora.value == Ouvindo.NOME && suspeita == null && !conferindo) {
                    // Os três segundos de antes ficam: o pedido pode ter vindo primeiro, como em "analisa isso, Khaoryn".
                    while (partes.size > 150) partes.removeFirst()
                    suspeito = daVez
                    suspeita = Detector(pausa = 750, espera = 900).also { d -> partes.takeLast((quando / Microfone.PEDACO + 4).coerceAtMost(partes.size)).forEach { d.ouvir(Sinal.db(Sinal.rms(it)), 20) } }
                } }
                suspeita?.let { d ->
                    val vez = d.ouvir(db, 20)
                    if (vez == Detector.Vez.ACABOU || vez == Detector.Vez.NINGUEM || partes.size > 50 * 30) { val som = juntar(partes); val era = forte; val de = suspeito; val chegaDeu = eraChega; eraChega = false; suspeita = null; partes.clear(); conferindo = true; depois = Detector(pausa = 1_500, espera = 60_000); linha.launch { try { conferir(som, era, de, chegaDeu) } finally { conferindo = false } } }
                    return@withContext true
                }
                when (agora.value) {
                    Ouvindo.NOME -> {
                        depois?.ouvir(db, 20)
                        while (partes.size > if (conferindo) 50 * 30 else 150) partes.removeFirst()
                        // Depois de uma resposta, dá para continuar sem repetir o nome, mas só com a janela ali, à vista.
                        if (conversarAte > 0 && !conferindo && !app.cerebro.tela.value.ocupado && app.voz.falante.falando.value == 0L && SystemClock.elapsedRealtime() - falou > 600) {
                            if (SystemClock.elapsedRealtime() < conversarAte && (NucleoFlutuante.chamadaPelaVoz || NucleoFlutuante.janelaAberta || com != 0L && com in naTela)) { partes.clear(); emendas = 0; pedir(12_000); voltas = 1; agora.value = Ouvindo.CONVERSANDO }
                            conversarAte = 0
                        }
                    }
                    Ouvindo.PEDIDO, Ouvindo.CONVERSANDO -> {
                        Sinais.nivel(((db + 62) / 42).toFloat().coerceIn(0f, 1f))
                        when (detector?.ouvir(db, 20)) {
                            Detector.Vez.ACABOU -> { val som = juntar(partes); val continua = agora.value == Ouvindo.CONVERSANDO; partes.clear(); detector = null; agora.value = Ouvindo.ENTENDENDO; linha.launch { entender(som, continua) } }
                            Detector.Vez.NINGUEM -> if (antes != null) { partes.clear(); detector = null; agora.value = Ouvindo.ENTENDENDO; linha.launch { entender(ShortArray(0), false) } } else if (--voltas > 0 && NucleoFlutuante.chamadaPelaVoz) { partes.clear(); pedir(8_000); agora.value = Ouvindo.CONVERSANDO } else { detector = null; agora.value = Ouvindo.NOME; Sinais.nivel(0f); NucleoFlutuante.descansar() }
                            else -> Unit
                        }
                    }
                    // Enquanto ele entende, o que vier depois fica guardado: o dono pode não ter terminado.
                    else -> while (partes.size > 50 * 20) partes.removeFirst()
                }
                true
            }
        }
    }

    /** Para conferir o nome, quem transcreve não recebe dica: com ela, ouviria o nome onde ele não foi dito. */
    private suspend fun texto(som: ShortArray, dica: Boolean = false) = app.modelos.transcrever(Onda.wav(Onda.reforcar(som), Som.TAXA), dica) {}.trim()
    /** Duas escutas da mesma fala. Volta a que faz mais sentido, e a outra quando discordam. */
    private suspend fun textoBom(som: ShortArray): Pair<String, String> { val (a, b) = app.modelos.ouvirDuas(Onda.wav(Onda.reforcar(som), Som.TAXA)); return Atender.melhorEscuta(a.trim(), b.trim(), app.nomesDoDono()) }

    /** O nome foi dito mesmo? Era com ele? Enquanto isso não é certo, nada aparece, nem vibra. */
    private suspend fun conferir(som: ShortArray, forte: Boolean, de: Long, chega: Boolean) {
        val dito = (try { if (app.modelos.quemOuve() == null) null else texto(som) } catch (_: Falha) { null })?.let { if (forte && de == 0L) Atender.comNome(it) else it }
        if (chega) {
            // Sem quem transcreva, só recolhe. Sumir da tela exige ter certeza do que foi dito.
            if (dito == null) return recolher()
            val p = Atender.pedido(dito).ifEmpty { dito }; if (Despedida.some(p)) return dispensar(); if (Despedida.cala(p)) return recolher()
            if (!Atender.citou(dito)) return
        }
        if (de != 0L) { // Chamaram um agente que está na tela, pelo nome dele.
            val (quem, pedido) = dito?.let { Ajudantes.falouCom(NucleoFlutuante.agentes.value.filter { a -> a.id == de }, it) } ?: return
            vibrar(); com = quem.id; emendas = 0
            if (pedido.isBlank()) { antes = null; abrirOuvido = 10_000 } else if (Atender.incompleto(pedido) || depois?.vez == Detector.Vez.FALANDO || depois?.vez == Detector.Vez.ACABOU) { antes = som; emendas = 1; abrirOuvido = 3_500 } else { agora.value = Ouvindo.ENTENDENDO; atender(pedido) }
            return
        }
        if (dito == null) { // Sem ninguém para transcrever, só um chamado muito parecido com o que ele ensinou vale.
            if (forte) { com = 0; chamar(); abrirOuvido = 10_000 }
            return
        }
        when (val vez = (if (Atender.citou(dito) && Ajudantes.falouCom(NucleoFlutuante.agentes.value, Atender.pedido(dito)) != null) Atender.Chama.SIM else Atender.julgar(dito)).let { if (it == Atender.Chama.TALVEZ) decidir(dito) else it }) {
            Atender.Chama.SIM -> { com = 0; chamar(); val pedido = Atender.pedido(dito); emendas = 0
                if (pedido.isEmpty()) { antes = null; abrirOuvido = 10_000 }
                // A frase parou no meio, ou ele seguiu falando: espera o resto e entende tudo junto.
                else if (Atender.incompleto(pedido) || depois?.vez == Detector.Vez.FALANDO || depois?.vez == Detector.Vez.ACABOU) { antes = som; emendas = 1; abrirOuvido = 3_500 }
                else {
                    agora.value = Ouvindo.ENTENDENDO
                    val (bom, outra) = Atender.melhorEscuta(pedido, try { Atender.pedido(texto(som, true)) } catch (_: Falha) { "" }, app.nomesDoDono())
                    atender(bom, outra.takeIf { liso(it) != liso(bom) }.orEmpty())
                } }
            else -> { ignorados.value++; if (vez == Atender.Chama.NAO && !forte && dito.trim().split(' ').size >= 3 && !Atender.citou(Atender.comNome(dito))) enganou(som) }
        }
    }
    private fun liso(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
    private suspend fun decidir(dito: String): Atender.Chama = try {
        val r = withContext(Dispatchers.Default) { app.modelos.responder(listOf(Fala("system", Atender.DUVIDA), Fala("user", dito.take(600))), Pedido.CONVERSA, trocou = {}) {} }.texto.trim().uppercase()
        if (r.startsWith("SIM")) Atender.Chama.SIM else Atender.Chama.NAO
    } catch (_: Falha) { Atender.Chama.NAO }

    /** O som que enganou vira exemplo do que não é o nome. Ficam os seis últimos. */
    private suspend fun enganou(som: ShortArray) = withContext(Dispatchers.Default) {
        val e = ensino(this@Escuta, NOME) ?: return@withContext
        val (nota, trecho) = Nome.melhor(ouvido(this@Escuta), som, e.moldes)
        // Parecido demais com a voz do dono ensinando: pode ter sido a transcrição que errou.
        if (trecho == null || nota < e.limite * .85f) return@withContext
        guardar(this@Escuta, FALSOS, Nome.Ensino((ensino(this@Escuta, FALSOS)?.moldes.orEmpty() + listOf(trecho)).takeLast(3), e.leitura)); recomecar = true
    }

    private fun juntar(p: List<ShortArray>) = ShortArray(p.size * Microfone.PEDACO).also { s -> p.forEachIndexed { i, x -> x.copyInto(s, i * Microfone.PEDACO) } }

    private fun trancado() = getSystemService(KeyguardManager::class.java).isDeviceLocked

    /** Aparece na hora em que ouve o nome, antes mesmo de saber o pedido. */
    private fun chamar() {
        vibrar(); app.voz.calar()
        if (trancado()) return
        if (!NucleoFlutuante.appAberto && !Settings.canDrawOverlays(this)) Avisos.ouvi(this)
        if (!NucleoFlutuante.appAberto) { Olho.guardarTela(); if (!NucleoFlutuante.janelaAberta) app.cerebro.retomar(); NucleoFlutuante.abrirJanela(this, porVoz = true) }
    }
    /** Uma vibração curta: mesmo sem olhar, o dono sabe que foi ouvido. */
    private fun vibrar() = getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(VibrationEffect.createOneShot(70, 180))
    private fun dispensar() { app.cerebro.parar(); app.voz.calar(); conversarAte = 0; NucleoFlutuante.irEmbora() }
    private fun recolher() { app.cerebro.parar(); app.voz.calar(); conversarAte = 0; NucleoFlutuante.calar() }

    private suspend fun entender(som: ShortArray, continua: Boolean) {
        try {
            if (app.modelos.quemOuve() == null) return avisar("Para entender o que você fala, preciso de uma chave do Groq ou do Gemini, ou da escuta sem internet, em Vozes naturais e escuta.")
            val inteiro = (antes ?: ShortArray(0)) + som; val acabou = som.isEmpty(); antes = null
            val (dito, outra) = textoBom(inteiro)
            // Só o chamado de novo, como "vênia": não é assunto. Continua esperando o pedido.
            if (Atender.soChamou(dito)) { if (continua && !Atender.citou(dito) || ++emendas > 2) NucleoFlutuante.descansar() else abrirOuvido = 10_000; return }
            if (!acabou && emendas < 3 && Atender.incompleto(dito)) { emendas++; antes = inteiro; abrirOuvido = 4_000; return }
            // Conversa solta perto do celular, logo depois de uma resposta, não é pedido.
            if (dito.isEmpty() || Atender.solto(dito) || continua && Atender.citou(dito) && Atender.julgar(dito) == Atender.Chama.NAO) { NucleoFlutuante.descansar(); return }
            atender(Atender.pedido(dito).ifEmpty { dito }, outra)
        } catch (falha: Falha) { avisar("Não consegui entender sua voz. " + falha.motivo.explicacao)
        } finally { Sinais.nivel(0f); if (agora.value == Ouvindo.ENTENDENDO) agora.value = Ouvindo.NOME }
    }

    private suspend fun atender(texto: String, outra: String = "") {
        try {
            if (Despedida.some(texto)) return dispensar(); if (Despedida.cala(texto)) return recolher()
            if (trancado()) { app.voz.falante.ler(Voz.AGORA, "Destranque o celular e me chame de novo."); return }
            // "Pesquisador, veja isso": com ele na tela, é ele quem responde.
            val falou = Ajudantes.falouCom(NucleoFlutuante.agentes.value, texto); if (falou != null) com = falou.first.id
            val quem = com; val cerebro = (if (quem == 0L) null else NucleoFlutuante.cerebroDoAgente(quem)) ?: app.cerebro; val pedido = falou?.second?.ifBlank { null } ?: if (falou != null) "Oi" else texto
            // Enquanto ele trabalha, o nome já volta a ser ouvido. Um pedido novo espera a vez, e "para" para na hora.
            if (agora.value == Ouvindo.ENTENDENDO) agora.value = Ouvindo.NOME
            if (cerebro.tela.value.ocupado && PARA.matches(Celular.simples(pedido).trim('.', '!', ' '))) { cerebro.parar(); app.voz.calar(); return }
            fila.withLock {
            kotlinx.coroutines.withTimeoutOrNull(180_000) { cerebro.tela.first { !it.ocupado } } ?: return
            cerebro.enviar(pedido, voz = outra); app.voz.acompanhar(cerebro)
            cerebro.tela.first { !it.ocupado }
            if (com == quem) conversarAte = SystemClock.elapsedRealtime() + 45_000
            }
        } finally { Sinais.nivel(0f); if (agora.value == Ouvindo.ENTENDENDO) agora.value = Ouvindo.NOME }
    }
    private fun avisar(texto: String) { NucleoFlutuante.recado.value = texto; app.voz.falante.ler(Voz.AGORA, texto) }

    companion object {
        const val NOME = "nome"; const val CHEGA = "chega"; private const val FALSOS = "falsos2"
        private val PARA = Regex("^(?:para|pare|parar|cancela|cancele|deixa pra la|esquece|chega)(?: (?:ai|isso|agora|tudo|por favor))*$")
        /** Quantas vezes o nome pareceu soar e não era com ele, desde que o app abriu. */
        val ignorados = MutableStateFlow(0)
        @Volatile private var viva: Escuta? = null
        /** Chegou uma mensagem e ele contou: escuta o que o dono quer fazer. */
        fun darAVez() { viva?.abrirOuvido = 9_000 }
        private val agora = MutableStateFlow(Ouvindo.DESLIGADA)
        val estado: StateFlow<Ouvindo> = agora.asStateFlow()
        /** A tela de ensinar usa o microfone: a escuta espera. */
        @Volatile var ensinando = false
        /** Quando ele ouviu o nome pela última vez, para o dono conferir. */
        val ultima = MutableStateFlow(0L)
        private fun arquivo(c: Context, qual: String) = File(c.filesDir, "ensino-$qual.bin")
        @Volatile private var pesos: Nome.Ouvido? = null
        fun ouvido(c: Context) = pesos ?: Nome.Ouvido(c.resources.openRawResource(R.raw.ouvido).use { it.readBytes() }).also { pesos = it }
        fun ensino(c: Context, qual: String) = try { Nome.abrir(arquivo(c, qual).readBytes()) } catch (_: IOException) { null }
        /** Ensinou na versão antiga, com o nome antigo: precisa ensinar de novo. */
        fun ensinoAntigo(c: Context) = !ensinado(c, NOME) && File(c.filesDir, "molde-nome.bin").exists()
        fun ensinado(c: Context, qual: String) = arquivo(c, qual).exists()
        fun guardar(c: Context, qual: String, e: Nome.Ensino) { if (qual == NOME) arquivo(c, FALSOS).delete(); arquivo(c, qual).writeBytes(Nome.guardar(e)); File(c.filesDir, "molde-$qual.bin").delete() }
        fun esquecer(c: Context) { arquivo(c, NOME).delete(); arquivo(c, CHEGA).delete(); arquivo(c, FALSOS).delete() }

        fun pode(c: Context) = (c.applicationContext as Kouran).guardado.escuta && ensinado(c, NOME) && c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        /** Chame com o app à vista. */
        fun ligar(c: Context) { if (pode(c) && estado.value == Ouvindo.DESLIGADA) try { c.startService(Intent(c, Escuta::class.java)) } catch (_: IllegalStateException) { } }
        /** Nenhuma escuta de pé, mas o dono quer uma. */
        val parada get() = viva == null
        fun desligar(c: Context) { c.stopService(Intent(c, Escuta::class.java)) }
    }
}
