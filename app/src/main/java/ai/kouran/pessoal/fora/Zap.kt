package ai.kouran.pessoal.fora

import ai.kouran.pessoal.acao.Celular
import ai.kouran.pessoal.acao.Feito
import ai.kouran.pessoal.fora.Olho.Companion.escrito
import android.content.Intent
import android.net.Uri
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay

/** O caminho dentro do WhatsApp, feito com calma e conferido: nada é escrito antes de a conversa aberta ter o nome certo. */
class Zap(private val olho: Olho) {
    private fun id(no: AccessibilityNodeInfo) = no.viewIdResourceName?.substringAfterLast('/').orEmpty()
    private fun aberto() = olho.raiz()?.takeIf { it.packageName?.startsWith("com.whatsapp") == true }
    private fun nos(serve: (AccessibilityNodeInfo) -> Boolean) = olho.nos(aberto(), serve)

    private suspend fun entrar(): String? {
        val gerente = olho.packageManager
        val ir = gerente.getLaunchIntentForPackage("com.whatsapp") ?: gerente.getLaunchIntentForPackage("com.whatsapp.w4b") ?: return "O WhatsApp não está instalado."
        if (!olho.abrirApp(ir.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))) return "O Android não deixou abrir o WhatsApp."
        olho.esperar(20_000) { nos { escrito(it).isNotEmpty() }.takeIf { it.size > 3 } } ?: return "O WhatsApp não abriu. No Xiaomi, a permissão “Abrir novas janelas em segundo plano” do Khaoryn pode estar desligada. Se ele estiver trancado com digital, destranque e peça de novo."
        delay(600)
        return null
    }

    private val nomes = setOf("conversations_row_contact_name", "contactpicker_row_name", "chat_able_contacts_row_name", "contact_name")
    /** Os nomes das conversas na lista. Sem os marcadores conhecidos, serve qualquer texto que não seja o campo. */
    private fun pessoas(): List<AccessibilityNodeInfo> = nos { id(it) in nomes && escrito(it).isNotEmpty() }.ifEmpty { nos { !it.isEditable && it.text != null && escrito(it).length in 1..60 } }

    /** Abre a conversa com a pessoa. Devolve o problema, ou null quando a conversa certa está na tela. */
    private suspend fun conversa(quem: String): String? {
        val numero = quem.filter(Char::isDigit)
        if (numero.length in 10..13 && quem.none { it.isLetter() }) {
            if (!olho.abrirApp(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + if (numero.length <= 11) "55$numero" else numero)).setPackage(olho.packageManager.getLaunchIntentForPackage("com.whatsapp")?.`package` ?: "com.whatsapp.w4b"))) return "O WhatsApp não está instalado."
            return if (olho.esperar(20_000) { caixa() } == null) "Este número não abriu uma conversa no WhatsApp." else null
        }
        entrar()?.let { return it }
        var achado = RegrasDoOlho.pessoa(quem, pessoas().map(::escrito))
        // Um nome só parecido nunca recebe mensagem sozinho: vira uma pergunta ao dono.
        val parecido = ai.kouran.pessoal.conversa.Entender.qual(quem, pessoas().map(::escrito))
        // Na lista aberta só vale o nome exato: a busca pode mostrar outra pessoa mais parecida.
        if (achado !is RegrasDoOlho.Achado.Um || !RegrasDoOlho.simesmo(quem) && Celular.simples(achado.nome) != Celular.simples(quem)) {
            val lupa = nos { id(it).let { i -> "search" in i && "input" !in i } }.firstOrNull() ?: nos { Regex("pesquis|search|buscar", RegexOption.IGNORE_CASE).containsMatchIn(escrito(it)) }.firstOrNull() ?: return "Não achei a busca do WhatsApp."
            if (!lupa.isEditable) olho.tocarEm(lupa)
            val campo = olho.esperar(4_000) { nos { it.isEditable }.firstOrNull() } ?: return "A busca do WhatsApp não abriu."
            if (!olho.escreverEm(campo, if (RegrasDoOlho.simesmo(quem)) "Você" else quem)) return "Não consegui escrever na busca do WhatsApp."
            delay(1_000)
            achado = olho.esperar(5_000) { RegrasDoOlho.pessoa(quem, pessoas().map(::escrito)).takeIf { it != RegrasDoOlho.Achado.Nenhum } } ?: RegrasDoOlho.Achado.Nenhum
        }
        val certo = when (achado) {
            is RegrasDoOlho.Achado.Um -> achado.nome
            is RegrasDoOlho.Achado.Varios -> return "Achei mais de uma conversa: ${achado.nomes.joinToString(", ")}. Pergunte ao dono qual é."
            RegrasDoOlho.Achado.Nenhum -> return if (parecido != null) "Não achei “$quem”, mas há uma conversa com “$parecido”. Pergunte ao dono se é essa pessoa antes de mandar." else "Não achei “$quem” no WhatsApp. Veja se pelas suas lembranças ou por esta conversa dá para saber quem é; senão, pergunte ao dono como a pessoa está salva. Quando souber, guarde com a ferramenta apelido e mande."
        }
        olho.tocarEm(pessoas().firstOrNull { escrito(it) == certo } ?: return "A lista mudou antes de eu tocar. Tente de novo.")
        olho.esperar(6_000) { caixa() } ?: return "A conversa com $certo não abriu, ou não aceita mensagens."
        // O nome no alto da conversa precisa ser o da pessoa escolhida.
        val alto = olho.resources.displayMetrics.heightPixels / 5
        val confere = olho.esperar(3_000) { nos { n -> Celular.simples(escrito(n)).let { it.isNotEmpty() && Celular.simples(certo).startsWith(it.removeSuffix(" voce")) && it.length >= Celular.simples(certo).length / 2 } && android.graphics.Rect().also(n::getBoundsInScreen).top < alto }.firstOrNull() }
        return if (confere == null) "Abri uma conversa, mas o nome no alto não é $certo. Parei sem escrever." else { aberta = certo; null }
    }
    private var aberta = ""

    private fun caixa() = nos { it.isEditable && !id(it).contains("search") }.let { c -> c.firstOrNull { id(it) == "entry" } ?: c.lastOrNull() }

    suspend fun enviar(quem: String, texto: String): Feito {
        conversa(quem)?.let { return Feito(it) }
        if (!olho.escreverEm(caixa(), texto)) return Feito("Abri a conversa com ${aberta.ifEmpty { quem }}, mas não consegui escrever.")
        val botao = olho.esperar(3_000) { nos { id(it) == "send" }.firstOrNull() ?: nos { it.isClickable && escrito(it).lowercase() in listOf("enviar", "send") }.firstOrNull() } ?: return Feito("Escrevi a mensagem para ${aberta.ifEmpty { quem }}, mas não achei o botão de enviar.")
        olho.tocarEm(botao)
        // Enviada de verdade é quando a caixa esvazia.
        val foi = olho.esperar(5_000) { caixa()?.let { c -> if (escrito(c).contains(texto.take(40)) && !c.isShowingHintText) null else true } }
        return Feito(if (foi == true) "Mensagem enviada no WhatsApp para ${aberta.ifEmpty { quem }}: “$texto”." else "Toquei em enviar para ${aberta.ifEmpty { quem }}, mas o texto continua na caixa. Diga ao dono para conferir.")
    }

    suspend fun ler(quem: String): Feito {
        if (quem.isNotEmpty()) {
            conversa(quem)?.let { return Feito(it) }
            return Feito("Conversa com ${aberta.ifEmpty { quem }} no WhatsApp, da mais antiga para a mais nova:\n" + olho.ler()?.texto.orEmpty())
        }
        entrar()?.let { return Feito(it) }
        val filtro = nos { Regex("^(?:n[aã]o lidas|unread)\\b.*", RegexOption.IGNORE_CASE).matches(escrito(it)) && !id(it).startsWith("conversations_row") }.firstOrNull()
        if (filtro != null) { olho.tocarEm(filtro); delay(900) }
        val linhas = LinkedHashSet<String>()
        for (volta in 0..2) {
            val antes = linhas.size
            for (nome in nos { id(it) in nomes }) {
                var linha: AccessibilityNodeInfo = nome
                while (!linha.isClickable) linha = linha.parent ?: break
                val dentro = olho.nos(linha) { escrito(it).isNotEmpty() }
                val quantas = dentro.firstOrNull { id(it) == "conversations_row_message_count" || Regex("n[aã]o lida|unread", RegexOption.IGNORE_CASE).containsMatchIn(it.contentDescription ?: "") }
                if (filtro != null || quantas != null) linhas += dentro.map(::escrito).distinct().joinToString(" · ").take(300)
            }
            val lista = nos { it.isScrollable && it.childCount > 4 }.firstOrNull()
            if (volta == 2 || linhas.size == antes && volta > 0 || lista?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) != true) break
            delay(800)
        }
        if (linhas.isEmpty()) return Feito("Não encontrei conversas marcadas como não lidas. Tela do WhatsApp:\n" + olho.ler()?.texto?.take(3_000).orEmpty())
        return Feito("Conversas não lidas no WhatsApp (nome, hora, última mensagem e quantas). Nenhuma foi aberta:\n" + linhas.joinToString("\n") { "- $it" })
    }

    companion object { fun partes(d: String) = d.split("|", limit = 2).map { it.trim().trim('“', '”', '"') }.let { it[0] to it.getOrElse(1) { "" } } }
}
