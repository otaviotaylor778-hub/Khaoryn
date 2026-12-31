package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.Painel
import ai.kouran.pessoal.acao.Celular
import ai.kouran.pessoal.acao.Feito
import ai.kouran.pessoal.acao.Ferramenta
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay

/** O que estava escrito em uma tela. {@code proibida} explica por que o conteúdo não foi lido. */
data class TelaLida(val app: String, val texto: String, val proibida: String = "")

/** Regras de quando ler e agir, sem nada do Android, para serem testadas à parte. */
object RegrasDoOlho {
    private val DINHEIRO = Regex("bank|banco|banc[oa]|nubank|com\\.nu\\.|\\bnu\\b|itau|bradesco|santander|caixa|\\binter\\b|c6bank|picpay|mercadopago|pagbank|pagseguro|paypal|wallet|carteira|invest|corretora|binance|cripto|crypto|neon|will", RegexOption.IGNORE_CASE)
    private val SERIO = Regex("envi|mand|publi|post|compr|pag|transf|exclu|apag|delet|remov|cancel|confirm|assin|contrat|lig[au]|chamar|aceit|permit|autoriz|send|buy|pay|delete|remove|confirm|accept|allow|submit|sair|desinstal|format", RegexOption.IGNORE_CASE)
    fun deDinheiro(pacote: String, nome: String) = DINHEIRO.containsMatchIn(pacote) || DINHEIRO.containsMatchIn(Celular.simples(nome))
    /** Botões que mandam, gastam, apagam ou autorizam pedem o sim do dono todas as vezes. */
    fun serio(botao: String) = SERIO.containsMatchIn(Celular.simples(botao))
}

/** Lê a tela e toca nela, só quando o dono pede. Fica desligado até ele ligar nos ajustes do Android. Não guarda nem acompanha nada sozinho. */
class Olho : AccessibilityService() {
    override fun onServiceConnected() { super.onServiceConnected(); vivo = this }
    override fun onUnbind(intent: Intent?): Boolean { vivo = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    private fun raiz(): AccessibilityNodeInfo? = rootInActiveWindow?.takeIf { it.packageName != packageName }
    private fun nome(pacote: String) = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pacote, 0)).toString() }.getOrDefault(pacote)
    private fun percorrer(no: AccessibilityNodeInfo?, fundo: Int = 0, visita: (AccessibilityNodeInfo) -> Unit) { if (no == null || fundo > 60 || !no.isVisibleToUser) return; visita(no); for (i in 0 until no.childCount) percorrer(no.getChild(i), fundo + 1, visita) }

    fun ler(): TelaLida? {
        val r = raiz() ?: return null
        val pacote = r.packageName?.toString().orEmpty(); val app = nome(pacote)
        if (RegrasDoOlho.deDinheiro(pacote, app)) return TelaLida(app, "", "Não leio apps de banco ou de pagamento.")
        val linhas = LinkedHashSet<String>(); var senha = false
        percorrer(r) { no ->
            if (no.isPassword) { senha = true; return@percorrer }
            val t = (no.text ?: no.contentDescription)?.toString()?.trim().orEmpty()
            if (t.isNotEmpty()) linhas += t.take(600) + if (no.isEditable) " (campo de texto)" else if (no.isClickable) " (botão)" else ""
        }
        if (senha) return TelaLida(app, "", "Esta tela tem um campo de senha, então não li.")
        return TelaLida(app, linhas.joinToString("\n").take(14_000))
    }

    private fun achar(texto: String): AccessibilityNodeInfo? {
        val nos = ArrayList<AccessibilityNodeInfo>(); percorrer(raiz()) { if (!it.isPassword && !(it.text ?: it.contentDescription).isNullOrBlank()) nos += it }
        val qual = Celular.melhor(texto, nos.map { (it.text ?: it.contentDescription).toString() }) ?: return null
        return nos.first { (it.text ?: it.contentDescription).toString() == qual }
    }

    private fun tocar(texto: String): Boolean {
        val no = achar(texto) ?: return false
        var alvo: AccessibilityNodeInfo? = no
        while (alvo != null && !alvo.isClickable) alvo = alvo.parent
        if (alvo?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return true
        val r = Rect().also(no::getBoundsInScreen)
        return dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }, 0, 60)).build(), null, null)
    }

    private fun escrever(texto: String): Boolean {
        var campo: AccessibilityNodeInfo? = null
        percorrer(raiz()) { if (it.isEditable && !it.isPassword && (campo == null || it.isFocused)) campo = it }
        return campo?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, texto) }) == true
    }

    private fun rolar(baixo: Boolean): Boolean {
        var lista: AccessibilityNodeInfo? = null; percorrer(raiz()) { if (it.isScrollable && lista == null) lista = it }
        return lista?.performAction(if (baixo) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) == true
    }

    companion object {
        @Volatile private var vivo: Olho? = null
        fun ligado() = vivo != null
        /** A tela que estava aberta quando o dono tocou no núcleo flutuante. Só fica na memória. */
        @Volatile var ultima: TelaLida? = null
            private set
        private var quando = 0L
        fun guardarTela() { ultima = vivo?.ler(); quando = SystemClock.elapsedRealtime() }
        /** Depois de dois minutos a tela já mudou: esquece e lê de novo. */
        private fun recente(): TelaLida? { if (SystemClock.elapsedRealtime() - quando > 120_000) ultima = null; return ultima }

        /** Abaixa o painel, age no app de trás, lê o resultado e traz o painel de volta. */
        private suspend fun agir(app: Kouran, acao: Olho.() -> Boolean, feito: String): Feito {
            val olho = vivo ?: return Feito("A leitura de tela está desligada. O dono liga em Configurações, Fora do app.")
            Painel.esconder(); delay(700)
            val antes = olho.ler()
            if (antes == null) { voltar(app); return Feito("Não há outro app aberto por baixo.") }
            if (antes.proibida.isNotEmpty()) { voltar(app); return Feito(antes.proibida) }
            val deu = olho.acao(); delay(1_300)
            val depois = olho.ler(); ultima = depois; quando = SystemClock.elapsedRealtime()
            voltar(app)
            return Feito((if (deu) feito else "Não encontrei isso na tela.") + "\nTela agora, ${depois?.app}:\n" + (depois?.proibida?.ifEmpty { null } ?: depois?.texto?.take(6_000).orEmpty()))
        }
        private fun voltar(app: Kouran) { runCatching { app.startActivity(Intent(app, Painel::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

        fun ferramentas(app: Kouran) = listOf(
            Ferramenta("ver_tela", "lê o que está escrito no app aberto por baixo do KouranAI. [[usar: ver_tela]]", "Lendo a tela…") {
                recente()?.let { t -> Feito(t.proibida.ifEmpty { "Tela do ${t.app}:\n${t.texto}" }) } ?: agir(app, { true }, "")
            },
            Ferramenta("tocar_na_tela", "toca em um botão do app de baixo pelo texto dele. Ex.: [[usar: tocar_na_tela | Pesquisar]]", "Tocando…", { b -> if (RegrasDoOlho.serio(b)) "Tocar em “$b” no app que está aberto?" else null }) { b -> agir(app, { tocar(b) }, "Toquei em “$b”.") },
            Ferramenta("escrever_na_tela", "escreve no campo do app de baixo, sem enviar. Ex.: [[usar: escrever_na_tela | bom dia]]", "Escrevendo…") { t -> agir(app, { escrever(t) }, "Escrevi o texto no campo, sem enviar.") },
            Ferramenta("rolar_tela", "[[usar: rolar_tela | baixo]] ou [[usar: rolar_tela | cima]]", "Rolando…") { d -> agir(app, { rolar(!d.contains("cima", true)) }, "Rolei a tela.") },
        )
    }
}
