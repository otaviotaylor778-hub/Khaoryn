package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.R
import ai.kouran.pessoal.Sinal
import ai.kouran.pessoal.Som
import ai.kouran.pessoal.TelaPrincipal
import ai.kouran.pessoal.acao.Avisos
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.voz.Despedida
import ai.kouran.pessoal.voz.Detector
import ai.kouran.pessoal.voz.Etapa
import ai.kouran.pessoal.voz.Fase
import ai.kouran.pessoal.voz.Microfone
import ai.kouran.pessoal.voz.Nome
import ai.kouran.pessoal.voz.Onda
import ai.kouran.pessoal.voz.SemSom
import ai.kouran.pessoal.voz.Voz
import android.Manifest
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
 * Espera o dono dizer "Khaoryn". Até ouvir o nome, o som é comparado com o molde dentro do celular e jogado fora na hora:
 * nada é gravado nem enviado. Só existe com a chave ligada pelo dono, e o Android mostra o sinal verde e uma notificação o tempo todo.
 */
class Escuta : Service() {
    private val linha = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as Kouran
    private var rodando = false
    private var conversarAte = 0L
    /** Quantas vezes ainda espera o dono continuar antes de ir embora. Enquanto a janela está aberta pela voz, "já chega" sempre é ouvido. */
    private var voltas = 0

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { linha.cancel(); agora.value = Ouvindo.DESLIGADA; super.onDestroy() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "desligar") app.guardado.escuta = false
        if (!pode(this)) { stopSelf(); return START_NOT_STICKY }
        val canal = "escuta"
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(canal, "Ativação por voz", NotificationManager.IMPORTANCE_LOW))
        val desligar = PendingIntent.getService(this, 3, Intent(this, Escuta::class.java).setAction("desligar"), PendingIntent.FLAG_IMMUTABLE)
        val aviso = Notification.Builder(this, canal).setSmallIcon(R.drawable.ic_aviso).setContentTitle("Esperando você dizer “Khaoryn”").setContentText("O som fica no celular até você chamar.")
            .setContentIntent(PendingIntent.getActivity(this, 4, Intent(this, TelaPrincipal::class.java), PendingIntent.FLAG_IMMUTABLE)).addAction(Notification.Action.Builder(null as Icon?, "Desligar", desligar).build()).build()
        // O Android só deixa abrir o microfone com o app à vista. Fora disso, espera a próxima vez que o dono abrir.
        try { startForeground(8, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) } catch (_: RuntimeException) { stopSelf(); return START_NOT_STICKY }
        if (!rodando) { rodando = true; linha.launch { viver() } }
        return START_NOT_STICKY
    }

    private fun ocupado() = app.voz.estado.value.etapa != Etapa.PARADA || app.chamada.estado.value.fase != Fase.FIM || getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL || ensinando

    private suspend fun viver() {
        app.modelos.abrir()
        while (true) {
            if (!app.guardado.escuta) { stopSelf(); return }
            if (ocupado()) { agora.value = Ouvindo.DESLIGADA; delay(500); continue }
            val nome = ensino(this, NOME); val chega = ensino(this, CHEGA)
            if (nome == null) { stopSelf(); return }
            val o = ouvido(this); val fino = app.guardado.ouvidoFino
            try { escutar(Nome.Reconhecedor(o, nome, fino), chega?.let { Nome.Reconhecedor(o, it, fino) }); delay(300) } catch (_: SemSom) { agora.value = Ouvindo.DESLIGADA; delay(4_000) }
        }
    }

    private suspend fun escutar(nome: Nome.Reconhecedor, chega: Nome.Reconhecedor?) {
        var detector: Detector? = null
        val partes = ArrayDeque<ShortArray>()
        var mudos = 0
        agora.value = Ouvindo.NOME
        fun pedir(espera: Int) { detector = Detector(pausa = 1_000, espera = espera); partes.clear() }
        Microfone.ouvir { p ->
            // Outro app pode calar o microfone sem avisar, e ele às vezes não volta sozinho: depois de um tempo de silêncio perfeito, abre de novo.
            if (p.all { it == 0.toShort() }) { if (++mudos > 50 * 6) return@ouvir false } else mudos = 0
            val foiNome = nome.ouvir(p); val foiChega = chega?.ouvir(p)
            withContext(Dispatchers.Main.immediate) {
                if (ocupado() || !app.guardado.escuta) return@withContext false
                val db = Sinal.db(Sinal.rms(p))
                partes += p; while (partes.size > 50 * 60) partes.removeFirst()
                if (foiChega != null && (NucleoFlutuante.janelaAberta || app.cerebro.tela.value.ocupado || app.voz.falante.falando.value != 0L)) { dispensar(); detector = null; partes.clear(); agora.value = Ouvindo.NOME; return@withContext true }
                if (foiNome != null && agora.value != Ouvindo.ENTENDENDO) {
                    ultima.value = System.currentTimeMillis(); app.voz.calar(); chamar()
                    val ficam = (foiNome / Microfone.PEDACO + 4).coerceAtMost(partes.size)
                    val depois = partes.takeLast(ficam); pedir(5_000); voltas = 3
                    // O que já foi dito depois do nome faz parte do pedido.
                    depois.forEach { partes += it; detector?.ouvir(Sinal.db(Sinal.rms(it)), 20) }
                    agora.value = Ouvindo.PEDIDO
                    return@withContext true
                }
                when (agora.value) {
                    Ouvindo.NOME -> {
                        while (partes.size > 150) partes.removeFirst()
                        // Depois de uma resposta, dá para continuar sem repetir o nome por alguns segundos.
                        if (SystemClock.elapsedRealtime() < conversarAte && !app.cerebro.tela.value.ocupado && app.voz.falante.falando.value == 0L) { pedir(8_000); conversarAte = 0; voltas = 3; agora.value = Ouvindo.CONVERSANDO }
                    }
                    Ouvindo.PEDIDO, Ouvindo.CONVERSANDO -> {
                        Sinais.nivel(((db + 62) / 42).toFloat().coerceIn(0f, 1f))
                        when (detector?.ouvir(db, 20)) {
                            Detector.Vez.ACABOU -> { val som = juntar(partes); partes.clear(); detector = null; agora.value = Ouvindo.ENTENDENDO; linha.launch { entender(som) } }
                            Detector.Vez.NINGUEM -> if (--voltas > 0 && NucleoFlutuante.chamadaPelaVoz) { pedir(8_000); agora.value = Ouvindo.CONVERSANDO } else { detector = null; agora.value = Ouvindo.NOME; Sinais.nivel(0f); NucleoFlutuante.descansar() }
                            else -> Unit
                        }
                    }
                    else -> Unit
                }
                true
            }
        }
    }

    private fun juntar(p: List<ShortArray>) = ShortArray(p.size * Microfone.PEDACO).also { s -> p.forEachIndexed { i, x -> x.copyInto(s, i * Microfone.PEDACO) } }

    private fun trancado() = getSystemService(KeyguardManager::class.java).isDeviceLocked

    /** Aparece na hora em que ouve o nome, antes mesmo de saber o pedido. */
    private fun chamar() {
        // Uma vibração curta: mesmo sem olhar, o dono sabe que foi ouvido.
        getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(VibrationEffect.createOneShot(70, 180))
        if (trancado()) return
        if (!NucleoFlutuante.appAberto && !Settings.canDrawOverlays(this)) Avisos.ouvi(this)
        if (!NucleoFlutuante.appAberto) { Olho.guardarTela(); if (!NucleoFlutuante.janelaAberta) app.cerebro.nova(); NucleoFlutuante.abrirJanela(this, porVoz = true) }
    }
    private fun dispensar() { app.cerebro.parar(); app.voz.calar(); conversarAte = 0; NucleoFlutuante.fecharJanela() }

    private suspend fun entender(som: ShortArray) {
        try {
            if (app.modelos.quemOuve() == null) return avisar("Para entender o que você fala, preciso de uma chave do Groq ou do Gemini, ou da escuta sem internet, em Vozes naturais e escuta.")
            val texto = app.modelos.transcrever(Onda.wav(Onda.reforcar(som), Som.TAXA)) {}.trim()
            if (texto.isEmpty()) return
            if (Despedida.eh(texto)) return dispensar()
            if (trancado()) { app.voz.falante.ler(Voz.AGORA, "Destranque o celular e me chame de novo."); return }
            app.cerebro.enviar(texto); app.voz.acompanhar()
            app.cerebro.tela.first { !it.ocupado }
            val t = app.cerebro.tela.value
            // Com a janela fechada, a resposta chega como uma mensagem.
            if (!NucleoFlutuante.janelaAberta && !NucleoFlutuante.appAberto) t.mensagens.lastOrNull()?.takeIf { it.papel == "assistant" }?.let { Avisos.rotina(this, 900_000 + t.conversa, "Khaoryn", it.texto, t.conversa) }
            conversarAte = SystemClock.elapsedRealtime() + 60_000
        } catch (falha: Falha) { avisar("Não consegui entender sua voz. " + falha.motivo.explicacao)
        } finally { Sinais.nivel(0f); if (agora.value == Ouvindo.ENTENDENDO) agora.value = Ouvindo.NOME }
    }
    private fun avisar(texto: String) { NucleoFlutuante.recado.value = texto; app.voz.falante.ler(Voz.AGORA, texto) }

    companion object {
        const val NOME = "nome"; const val CHEGA = "chega"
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
        fun guardar(c: Context, qual: String, e: Nome.Ensino) { arquivo(c, qual).writeBytes(Nome.guardar(e)); File(c.filesDir, "molde-$qual.bin").delete() }
        fun esquecer(c: Context) { arquivo(c, NOME).delete(); arquivo(c, CHEGA).delete() }

        fun pode(c: Context) = (c.applicationContext as Kouran).guardado.escuta && ensinado(c, NOME) && c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        /** Chame com o app à vista. */
        fun ligar(c: Context) { if (pode(c) && estado.value == Ouvindo.DESLIGADA) try { c.startForegroundService(Intent(c, Escuta::class.java)) } catch (_: IllegalStateException) { } }
        fun desligar(c: Context) { c.stopService(Intent(c, Escuta::class.java)) }
    }
}
