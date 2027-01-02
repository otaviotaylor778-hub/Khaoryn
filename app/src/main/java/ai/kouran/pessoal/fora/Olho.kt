package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.Painel
import ai.kouran.pessoal.TelaPrincipal
import ai.kouran.pessoal.acao.Celular
import ai.kouran.pessoal.acao.Feito
import ai.kouran.pessoal.acao.Ferramenta
import ai.kouran.pessoal.tela.Cores
import ai.kouran.pessoal.voz.Fase
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Lê a tela e mexe nela, só quando o dono pede. Fica desligado até ele ligar nos ajustes do Android. Não guarda nem acompanha nada sozinho. */
class Olho : AccessibilityService() {
    private val linha = ai.kouran.pessoal.Falhas.linha(Dispatchers.Main.immediate)
    /** Os botões da última leitura, pelo número que o modelo viu. */
    private var numerados = emptyList<AccessibilityNodeInfo>()

    override fun onServiceConnected() { super.onServiceConnected(); vivo = this }
    override fun onUnbind(intent: Intent?): Boolean {
        // Se o Android desligar o serviço no meio de um pedido, a conversa não pode ficar escondida.
        if (vigia?.isActive == true) mostrarPainel(application as Kouran)
        vivo = null; tirarFaixa(); linha.cancel(); return super.onUnbind(intent)
    }
    private var appDeAntes = ""
    /** Só o nome do app que veio para a frente, e só se o dono criou uma função para isso. Nada da tela é lido aqui. */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val qual = event?.packageName?.toString() ?: return; val app = application as Kouran
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || qual == appDeAntes || qual == packageName || qual.startsWith("com.android.systemui") || qual.contains("inputmethod")) return
        appDeAntes = qual; if (!trabalhando && app.guardado.regras.any { it.ligada && it.gatilho == ai.kouran.pessoal.acao.Gatilho.APP }) app.aconteceu(ai.kouran.pessoal.acao.Gatilho.APP, nome(qual))
    }
    override fun onInterrupt() = Unit

    /** O app de baixo, mesmo quando a janela do Khaoryn está por cima recebendo o teclado. */
    fun raiz(): AccessibilityNodeInfo? = rootInActiveWindow?.takeIf { it.packageName != packageName } ?: windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName.let { p -> p != null && p != packageName } }?.root
    private fun nome(pacote: String) = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pacote, 0)).toString() }.getOrDefault(pacote)
    private fun percorrer(no: AccessibilityNodeInfo?, fundo: Int = 0, visita: (AccessibilityNodeInfo) -> Unit) { if (no == null || fundo > 60 || !no.isVisibleToUser) return; visita(no); for (i in 0 until no.childCount) percorrer(no.getChild(i), fundo + 1, visita) }
    fun nos(de: AccessibilityNodeInfo? = raiz(), serve: (AccessibilityNodeInfo) -> Boolean): List<AccessibilityNodeInfo> = buildList { percorrer(de) { if (serve(it)) add(it) } }

    @Suppress("DEPRECATION") // O jeito novo de ler o botão de ligar só existe no Android 16.
    fun ler(): TelaLida? {
        val r = raiz() ?: return null
        val pacote = r.packageName?.toString().orEmpty(); val app = nome(pacote)
        if (RegrasDoOlho.deDinheiro(pacote, app)) return TelaLida(app, "", "Não leio apps de banco ou de pagamento.")
        val linhas = LinkedHashSet<String>(); val botoes = ArrayList<AccessibilityNodeInfo>(); var senha = false
        percorrer(r) { no ->
            if (no.isPassword) { senha = true; return@percorrer }
            val t = escrito(no)
            val campo = no.isEditable
            if (t.isEmpty() && !campo) return@percorrer
            val marca = if (campo || no.isClickable || no.isCheckable) { botoes += no; "[${botoes.size}] " } else ""
            linhas += marca + t.take(400).ifEmpty { "vazio" } + if (campo) " (campo de texto)" else if (no.isCheckable) (if (no.isChecked) " (ligado)" else " (desligado)") else if (marca.isNotEmpty()) " (botão)" else ""
        }
        if (senha) return TelaLida(app, "", "Esta tela tem um campo de senha, então não li.")
        numerados = botoes
        return TelaLida(app, ai.kouran.pessoal.acao.Sigilo.cobrir(linhas.joinToString("\n")).take(7_000))
    }

    /** O nome do botão pedido, seja por número ou por texto. */
    private fun rotulo(pedido: String) = numero(pedido)?.let { escrito(it) } ?: pedido
    private fun numero(pedido: String) = Regex("^\\[?(\\d{1,3})]?$").find(pedido.trim())?.groupValues?.get(1)?.toInt()?.let { numerados.getOrNull(it - 1) }

    private fun achar(texto: String): AccessibilityNodeInfo? {
        numero(texto)?.let { if (it.refresh()) return it }
        val todos = nos { !it.isPassword && escrito(it).isNotEmpty() }
        val qual = Celular.melhor(texto, todos.map(::escrito)) ?: return null
        return todos.first { escrito(it) == qual }
    }

    suspend fun tocarEm(no: AccessibilityNodeInfo, longo: Boolean = false): Boolean {
        var alvo: AccessibilityNodeInfo? = no
        while (alvo != null && !(if (longo) alvo.isLongClickable else alvo.isClickable)) alvo = alvo.parent
        if (alvo?.performAction(if (longo) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK) == true) return true
        val r = Rect().also(no::getBoundsInScreen)
        return gesto(Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }, if (longo) 700 else 60)
    }

    private suspend fun gesto(caminho: Path, tempo: Long): Boolean {
        val fim = CompletableDeferred<Boolean>()
        val aviso = object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) { fim.complete(true) }
            override fun onCancelled(g: GestureDescription?) { fim.complete(false) }
        }
        if (!dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(caminho, 0, tempo)).build(), aviso, null)) return false
        return withTimeoutOrNull(tempo + 2_000) { fim.await() } ?: false
    }

    /**
     * Um dedo de verdade deslizando pela tela. Pedir "role" ao app escolhia a lista errada: no TikTok, a primeira é a que vai
     * para o perfil da pessoa. O dedo na vertical passa o vídeo, e na horizontal troca de aba.
     */
    private suspend fun deslizar(para: String): Boolean {
        val t = getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
        val l = t.width().toFloat(); val a = t.height().toFloat()
        val (de, ate) = when {
            para.contains("cima", true) -> (l * .45f to a * .30f) to (l * .45f to a * .74f)
            para.contains("esq", true) -> (l * .22f to a * .5f) to (l * .85f to a * .5f)
            para.contains("dir", true) -> (l * .85f to a * .5f) to (l * .15f to a * .5f)
            else -> (l * .45f to a * .72f) to (l * .45f to a * .24f)
        }
        return gesto(Path().apply { moveTo(de.first, de.second); lineTo(ate.first, ate.second) }, 220)
    }

    private fun porValor(no: AccessibilityNodeInfo, quanto: Int): Boolean { val r = no.rangeInfo ?: return false; return no.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id, Bundle().apply { putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, r.min + (r.max - r.min) * quanto.coerceIn(0, 100) / 100f) }) }

    private val CHAVES = mapOf("wi" to "wi-?fi|wlan|internet", "blue" to "bluetooth", "dados" to "dados|mobile data|celular", "avi" to "avi[aã]o|airplane", "rota" to "rota[cç][aã]o|girar|rotate|orienta", "pertu" to "perturbe|disturb|dnd", "local" to "localiza|location|gps", "econom" to "economia|bateria|battery saver", "ponto" to "ponto de acesso|hotspot|roteador", "escuro" to "escuro|dark", "silen" to "silencioso|mudo|mute|som", "nfc" to "nfc")
    /** O painel de controles do Android é do próprio sistema: o botão é achado pelo nome, como um dedo faria. */
    private suspend fun chaveRapida(qual: String, ligar: Boolean): Feito {
        val procura = Regex(CHAVES.entries.firstOrNull { it.key in Celular.simples(qual) }?.value ?: Regex.escape(qual), RegexOption.IGNORE_CASE)
        if (!performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)) return Feito("O Android não abriu o painel de controles.")
        fun painel() = windows.mapNotNull { it.root }.filter { it.packageName != packageName }.flatMap { r -> nos(r) { procura.containsMatchIn(escrito(it)) } }
        val no = esperar(4_000) { painel().firstOrNull { it.isCheckable } ?: painel().firstOrNull() }
        if (no == null) { performGlobalAction(GLOBAL_ACTION_BACK); return Feito("Não achei “$qual” no painel de controles deste celular. Use a ferramenta ajuste para abrir a tela dele e tocar na chave.") }
        var chave: AccessibilityNodeInfo = no; while (!chave.isCheckable && !chave.isClickable) chave = chave.parent ?: break
        val dito = (listOf(no, chave).map { escrito(it) + " " + (it.stateDescription ?: "") }.joinToString(" "))
        @Suppress("DEPRECATION") val ligada = if (Regex("desativad|desligad|\\boff\\b", RegexOption.IGNORE_CASE).containsMatchIn(dito)) false else if (Regex("ativad|ligad|conectad|\\bon\\b", RegexOption.IGNORE_CASE).containsMatchIn(dito)) true else if (chave.isCheckable) chave.isChecked else null
        val deu = ligada == ligar || tocarEm(chave); delay(900); repeat(2) { performGlobalAction(GLOBAL_ACTION_BACK); delay(300) }
        val verbo = if (ligar) "ligado" else "desligado"
        return Feito(if (ligada == ligar) "$qual já estava $verbo." else if (!deu) "Achei “$qual”, mas o toque não funcionou." else if (ligada == null) "Toquei em “$qual” para deixar $verbo, mas o painel não diz como ficou." else "$qual $verbo.")
    }

    fun campo(): AccessibilityNodeInfo? = nos { it.isEditable && !it.isPassword }.let { c -> c.firstOrNull { it.isFocused } ?: c.lastOrNull() }
    fun escreverEm(campo: AccessibilityNodeInfo?, texto: String): Boolean {
        campo?.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        return campo?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, texto) }) == true
    }

    /** Espera algo aparecer, em vez de contar segundos no escuro. */
    suspend fun <T : Any> esperar(ms: Long = 7_000, procurar: () -> T?): T? = withTimeoutOrNull(ms) { var achou = procurar(); while (achou == null) { delay(200); achou = procurar() }; achou }

    private suspend fun fotografar(): Bitmap? {
        val fim = CompletableDeferred<Bitmap?>()
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(s: ScreenshotResult) { s.hardwareBuffer.use { b -> fim.complete(Bitmap.wrapHardwareBuffer(b, s.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)) } }
            override fun onFailure(codigo: Int) { fim.complete(null) }
        })
        return withTimeoutOrNull(4_000) { fim.await() }
    }

    // ---- A faixa que mostra o que ele está fazendo no lugar do app, com o botão de parar.
    private var faixa: LinearLayout? = null
    private var passo: TextView? = null
    private var vigia: Job? = null

    private fun comecar(app: Kouran) {
        if (vigia?.isActive == true) return
        vigia = linha.launch {
            var naFrente = false
            try { app.cerebro.tela.collect { t ->
                if (!t.ocupado) throw Terminou()
                // Uma pergunta ao dono só pode ser respondida com o Khaoryn à vista.
                if (t.pergunta != null && !naFrente) { tirarFaixa(); naFrente = true; mostrarPainel(app) } else if (t.pergunta == null) naFrente = false
                passo?.text = t.etapa.ifEmpty { "Terminando…" }
            } } catch (_: Terminou) { tirarFaixa(); mostrarPainel(app) }
        }
    }
    private class Terminou : RuntimeException(null, null, false, false)

    private fun porFaixa(app: Kouran) {
        if (faixa != null) return
        fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
        fun escrita(t: String, cor: Int) = TextView(this).apply { text = t; setTextColor(cor); textSize = 15f; setPadding(dp(14), dp(10), dp(14), dp(10)); maxLines = 1 }
        val p = escrita(app.cerebro.tela.value.etapa.ifEmpty { "Trabalhando…" }, Cores.branco.toArgb()); val parar = escrita("Parar", Cores.lavanda.toArgb())
        parar.setOnClickListener { app.cerebro.parar() }
        val f = LinearLayout(this).apply { addView(p); addView(parar); background = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(Cores.cartaoAlto.toArgb()); setStroke(dp(1), Cores.roxo.toArgb()) } }
        val onde = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT)
            .apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(44) }
        try { getSystemService(WindowManager::class.java).addView(f, onde); faixa = f; passo = p } catch (_: WindowManager.BadTokenException) { faixa = null }
    }
    private fun tirarFaixa() { faixa?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }; faixa = null; passo = null }
    // O serviço de acessibilidade pode abrir telas mesmo com o app fora da frente.
    fun abrirApp(ir: Intent) = runCatching { startActivity(ir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    private fun mostrarPainel(app: Kouran) {
        if (NucleoFlutuante.appAberto || NucleoFlutuante.voltarJanela()) return
        // No meio de uma ligação volta a tela inteira, onde a ligação está.
        abrirApp(Intent(app, if (app.chamada.estado.value.fase == Fase.FIM) Painel::class.java else TelaPrincipal::class.java).putExtra("seguir", true))
    }

    companion object {
        @Volatile private var vivo: Olho? = null
        fun ligado() = vivo != null
        /** Ligado nos ajustes, mas o Android não pôs para funcionar: acontece depois de atualizar o app ou de ele ser fechado à força. */
        fun travado(c: Context) = vivo == null && Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().contains(c.packageName + "/")
        /** Vai direto à página do Khaoryn nos ajustes de acessibilidade quando o celular sabe abrir; se não, à lista. */
        fun ajustes(c: Context) {
            val eu = android.content.ComponentName(c, Olho::class.java).flattenToString()
            val direto = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS").putExtra(Intent.EXTRA_COMPONENT_NAME, eu).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { c.startActivity(direto) } catch (_: RuntimeException) { c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        private const val TRAVADO = "O controle da tela está ligado, mas o Android travou ele (“Não está funcionando”). O dono precisa abrir Configurações do app, Fora do app, tocar em “Destravar nos ajustes do Android”, desligar a chave do Khaoryn e ligar de novo."
        /** Está mexendo em outro app a pedido do dono: sair da frente agora não é abandonar a tarefa. */
        val trabalhando get() = vivo?.vigia?.isActive == true
        const val DESLIGADO = "O controle da tela está desligado. O dono liga em Configurações, Fora do app."
        /** A tela que estava aberta quando o dono chamou o Khaoryn. Só fica na memória e vale uma vez. */
        @Volatile private var ultima: TelaLida? = null
        fun guardarTela() { ultima = vivo?.ler() }
        /** Outro app vai abrir: a tela guardada não vale mais. */
        fun esquecerTela() { ultima = null }

        /** Sai da frente, mostra a faixa e deixa as mãos trabalharem no app que aparece. O painel volta sozinho no fim. */
        suspend fun usar(app: Kouran, acao: suspend Olho.() -> Feito): Feito {
            val olho = vivo ?: return Feito(if (travado(app)) TRAVADO else DESLIGADO)
            ultima = null
            olho.comecar(app)
            if (NucleoFlutuante.appAberto) { Painel.esconder(); TelaPrincipal.sairDaFrente(); withTimeoutOrNull(3_000) { while (NucleoFlutuante.appAberto) delay(100) }; delay(350) }
            if (NucleoFlutuante.recolher()) delay(250)
            olho.porFaixa(app)
            return olho.acao()
        }

        private suspend fun agir(app: Kouran, feito: String, passo: String = "", acao: suspend Olho.() -> Boolean): Feito = usar(app) {
            val antes = esperar(4_000) { ler() } ?: return@usar Feito("Não há outro app aberto. Abra um com a ferramenta abrir.")
            if (antes.proibida.isNotEmpty()) return@usar Feito(antes.proibida)
            val deu = acao(); delay(1_100)
            val depois = ler()
            Feito((if (deu) feito else "Não deu certo: não encontrei isso na tela.") + "\nTela agora, ${depois?.app ?: "nenhum app"}:\n" + (depois?.proibida?.ifEmpty { null } ?: depois?.texto.orEmpty()), passo = if (deu) passo else "")
        }

        fun ferramentas(app: Kouran) = listOf(
            Ferramenta("ver_tela", "lê o que está escrito no app aberto por baixo do Khaoryn. Os botões vêm com um número. [[usar: ver_tela]]", "Lendo a tela…") {
                val t = ultima; ultima = null
                if (t != null) Feito(t.proibida.ifEmpty { "Tela do ${t.app}:\n${t.texto}" }) else agir(app, "") { true }
            },
            Ferramenta("foto_da_tela", "tira uma foto do app aberto, para quando for preciso VER imagens, vídeo ou desenho. [[usar: foto_da_tela]]", "Olhando a tela…") {
                usar(app) {
                    val t = esperar(4_000) { ler() } ?: return@usar Feito("Não há outro app aberto.")
                    if (t.proibida.isNotEmpty()) return@usar Feito(t.proibida)
                    tirarFaixa(); delay(250); val foto = fotografar(); porFaixa(app)
                    if (foto == null) Feito("O Android não deixou tirar a foto. Texto da tela do ${t.app}:\n${t.texto}") else Feito("Foto da tela do ${t.app}. Texto que aparece nela:\n${t.texto.take(3_000)}", foto = app.gaveta.daTela(foto))
                }
            },
            Ferramenta("tocar_na_tela", "toca em um botão pelo número ou pelo texto dele. Ex.: [[usar: tocar_na_tela | 12]] ou [[usar: tocar_na_tela | Pesquisar]]", "Tocando…", { b, pedido ->
                val nome = vivo?.rotulo(b) ?: b
                if (RegrasDoOlho.serio(nome) && !RegrasDoOlho.jaPediuToque(pedido, nome) && !(app.guardado.direto && RegrasDoOlho.mandouFazer(pedido, nome))) "Tocar em “${nome.take(80)}”" + (vivo?.raiz()?.packageName?.let { " no " + vivo?.nome(it.toString()) } ?: "") + "?" else null
            }) { b -> val nome = vivo?.rotulo(b) ?: b; agir(app, "Toquei em “$nome”.", "tocar_na_tela | $nome") { achar(b)?.let { tocarEm(it) } == true } },
            Ferramenta("segurar_na_tela", "toca e segura. Ex.: [[usar: segurar_na_tela | 4]]", "Tocando…") { b -> agir(app, "Segurei em “$b”.") { achar(b)?.let { tocarEm(it, true) } == true } },
            Ferramenta("escrever_na_tela", "escreve no campo do app de baixo, sem enviar. Ex.: [[usar: escrever_na_tela | bom dia]]", "Escrevendo…") { t -> agir(app, "Escrevi no campo, sem enviar.", "escrever_na_tela | (o texto do pedido)") { escreverEm(campo(), t) } },
            Ferramenta("buscar_na_tela", "confirma a busca escrita no campo, como a tecla de lupa do teclado. [[usar: buscar_na_tela]]", "Buscando…") { agir(app, "Busca feita.", "buscar_na_tela") { campo()?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id) == true } },
            Ferramenta("rolar_tela", "desliza o dedo na tela. “baixo” mostra o que vem depois e passa para o PRÓXIMO VÍDEO no TikTok, Reels e Shorts; “cima” volta; “esquerda” e “direita” trocam de aba. Pode repetir. Ex.: [[usar: rolar_tela | baixo]] ou [[usar: rolar_tela | baixo | 3]]", "Deslizando…") { d ->
                val vezes = d.substringAfter('|', "1").trim().toIntOrNull()?.coerceIn(1, 15) ?: 1
                agir(app, "Deslizei para ${d.substringBefore('|').trim()}" + if (vezes > 1) ", $vezes vezes." else ".", "rolar_tela | $d") { var deu = true; repeat(vezes) { if (it > 0) delay(900); deu = deslizar(d.substringBefore('|')) && deu }; deu }
            },
            Ferramenta("botao_do_celular", "voltar, inicio, recentes, notificacoes, controles, captura (foto da tela salva na galeria), bloquear, dividir ou desligar. Ex.: [[usar: botao_do_celular | voltar]]", "Tocando…") { b ->
                usar(app) {
                    val deu = performGlobalAction(when { b.contains("ini", true) || b.contains("home", true) -> GLOBAL_ACTION_HOME; b.contains("rec", true) -> GLOBAL_ACTION_RECENTS; b.contains("not", true) -> GLOBAL_ACTION_NOTIFICATIONS; b.contains("contr", true) || b.contains("rapid", true) -> GLOBAL_ACTION_QUICK_SETTINGS; b.contains("capt", true) || b.contains("print", true) || b.contains("foto", true) -> GLOBAL_ACTION_TAKE_SCREENSHOT; b.contains("bloq", true) || b.contains("tranc", true) -> GLOBAL_ACTION_LOCK_SCREEN; b.contains("divid", true) -> GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN; b.contains("desl", true) || b.contains("reini", true) -> GLOBAL_ACTION_POWER_DIALOG; else -> GLOBAL_ACTION_BACK })
                    delay(900); Feito((if (deu) "Feito." else "O Android não aceitou.") + "\nTela agora:\n" + ler()?.let { it.proibida.ifEmpty { it.texto } }.orEmpty())
                }
            },
            Ferramenta("chave_do_celular", "liga ou desliga wifi, bluetooth, dados móveis, modo avião, rotação, não perturbe, localização, economia de bateria, ponto de acesso ou modo escuro pelo painel de controles. Ex.: [[usar: chave_do_celular | bluetooth | desligar]]", "Mexendo nos controles…") { d ->
                val (qual, quer) = Zap.partes(d); usar(app) { chaveRapida(qual, !Regex("desl|apag|off|tir", RegexOption.IGNORE_CASE).containsMatchIn(quer)) }
            },
            Ferramenta("ajustar_na_tela", "leva uma barra deslizante da tela (brilho, volume, duração) até uma porcentagem, pelo número dela em ver_tela ou 1 para a primeira. Ex.: [[usar: ajustar_na_tela | 1 | 40]]", "Ajustando…") { d ->
                val (qual, quanto) = Zap.partes(d); agir(app, "Ajustei para $quanto%.") { val b = nos { it.rangeInfo != null }; val no = numero(qual)?.takeIf { it.rangeInfo != null } ?: b.getOrNull((qual.toIntOrNull() ?: 1) - 1) ?: b.firstOrNull(); no != null && porValor(no, quanto.filter(Char::isDigit).toIntOrNull() ?: 50) }
            },
            Ferramenta("whatsapp_enviar", "manda de verdade uma mensagem no WhatsApp: acha a pessoa ou o grupo, escreve e envia. Use “mim” para a conversa do dono com ele mesmo. Ex.: [[usar: whatsapp_enviar | Mestre Splinter | oi]]", "Enviando no WhatsApp…", { d, pedido ->
                val (quem, texto) = Zap.partes(d)
                if (quem.isEmpty() || texto.isEmpty() || RegrasDoOlho.jaMandou(pedido, quem, texto) || app.guardado.direto && app.mandouPara(pedido, quem)) null else "Enviar no WhatsApp para ${if (RegrasDoOlho.simesmo(quem)) "você mesmo" else quem}:\n\n“$texto”"
            }) { d -> val (quem, texto) = Zap.partes(d); if (quem.isEmpty() || texto.isEmpty()) Feito("Preciso do nome da pessoa e do texto.") else usar(app) { Zap(this).enviar(app.contato(quem), texto) } },
            Ferramenta("whatsapp_ler", "vê as conversas com mensagens pendentes no WhatsApp, sem abrir nenhuma; com um nome, abre a conversa e lê as últimas. Ex.: [[usar: whatsapp_ler]] ou [[usar: whatsapp_ler | Mestre Splinter]]", "Lendo o WhatsApp…") { quem -> usar(app) { Zap(this).ler(if (quem.isBlank()) "" else app.contato(quem.trim())) } },
        )

        fun escrito(no: AccessibilityNodeInfo) = (no.text ?: no.contentDescription)?.toString()?.trim().orEmpty()
    }
}
