package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.acao.Apelidos
import ai.kouran.pessoal.acao.Celular
import ai.kouran.pessoal.acao.Desejos
import ai.kouran.pessoal.acao.Feito
import ai.kouran.pessoal.acao.Ferramenta
import ai.kouran.pessoal.acao.Regra
import ai.kouran.pessoal.acao.Regras
import ai.kouran.pessoal.conversa.Entender
import ai.kouran.pessoal.conversa.Papel
import ai.kouran.pessoal.conversa.Personalidade
import ai.kouran.pessoal.nucleo.Acessorio
import ai.kouran.pessoal.nucleo.Aura
import ai.kouran.pessoal.nucleo.Boca
import ai.kouran.pessoal.nucleo.Corpo
import ai.kouran.pessoal.nucleo.Forma
import ai.kouran.pessoal.nucleo.Olhos
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.nucleo.Textura
import ai.kouran.pessoal.tela.Paleta
import ai.kouran.pessoal.voz.Leitura
import org.json.JSONObject

/** O que o dono pode pedir para mudar no próprio Khaoryn, em conversa, sem procurar o botão. */
object Eu {
    fun ferramentas(app: Kouran): List<Ferramenta> = listOf(
        Ferramenta("minha_forma", "muda como VOCÊ aparece por cima dos outros apps: forma = tracinho (barrinha na beirada, como a do Game Turbo), icone (só o núcleo), janela ou sumir; lado = esquerda ou direita; altura = alto, meio ou baixo; tamanho = 40 a 200 (do ícone); janela = pequena, media ou grande; quieto = sim (parado e calado, só obedecendo) ou nao. Use só os campos que ele pediu. Ex.: [[usar: minha_forma | forma=tracinho; lado=direita; altura=alto]]", "Mudando de forma…") { d ->
            val v = Desejos.ler(d); if (v == ai.kouran.pessoal.acao.Virar()) Feito("Não entendi a forma. As que existem: tracinho, icone, janela e sumir.") else Feito(NucleoFlutuante.virar(app, v))
        },
        Ferramenta("meus_ajustes", "muda os ajustes DESTE app quando o dono pedir de qualquer jeito (“fala mais devagar”, “fica azul”, “seja mais brincalhão”, “para de falar em voz alta”). Campos: cor (nome ou matiz 0-360), cor_viva (0-130), fala_alto (sempre, quando_falo, nunca), velocidade (70-160), ritmo (rapido, medio ou longo: quanto você pensa antes de responder), humor, respostas, formal, carinho, iniciativa, energia (0 a 4 cada), jeito (texto livre de como falar), me_chame_de, me_contar_mensagens, ouvir_meu_nome, ouvir_com_tela_apagada, obedecer_na_hora, pensar_a_fundo, memoria, nucleo_em_movimento, so_aparecer_quando_chamar, e também ${ai.kouran.pessoal.acao.Chave.entries.joinToString { it.nome.lowercase() }} (sim ou nao). Ex.: [[usar: meus_ajustes | cor=azul; velocidade=90]]", "Ajustando…") { Feito(ajustar(app, Desejos.campos(it))) },
        Ferramenta("meu_nucleo", "muda o desenho do núcleo de um agente ou o seu (de=Khaoryn). Campos: de, corpo (${Corpo.entries.filter { it != Corpo.IMAGEM }.joinToString("/") { it.nome }}), cor1, cor2, cor_do_rosto (#RRGGBB), olhos (${Olhos.entries.joinToString("/") { it.nome }}), boca (${Boca.entries.joinToString("/") { it.nome }}), acessorio (${Acessorio.entries.joinToString("/") { it.nome }}), aura (${Aura.entries.joinToString("/") { it.nome }}), textura (${Textura.entries.joinToString("/") { it.nome }}), maos (sim/nao), original (sim). Ex.: [[usar: meu_nucleo | de=Programador; corpo=Gato; cor1=#FF8800; acessorio=Coroa]]", "Mudando o núcleo…") { Feito(nucleo(app, Desejos.campos(it))) },
        Ferramenta("criar_funcao", "cria uma função permanente em você, ou um BOTÃO na sua janela, do jeito que o dono pedir. Dados: nome | quando | o que fazer. Em quando: botao; arrastar a janela para a beirada; dois toques no nucleo; abrir a janela; fechar a janela; eu disser X; chegar mensagem de X; abrir o app X; por na tomada; tirar da tomada; bateria fraca; ligar o fone. Em o que fazer, escreva o pedido como o dono diria a você. Para horário marcado, use rotina. Você também pode propor uma quando perceber que ele repete muito o mesmo pedido. Ex.: [[usar: criar_funcao | Game Turbo | botao | volte a ser o tracinho do game turbo]]", "Criando a função…", { d, pedido ->
            if (Regex("fun[cç]|bot[aã]o|bot[oõ]es|sempre|toda vez|quando|regra|atalho", RegexOption.IGNORE_CASE).containsMatchIn(pedido)) null else d.split("|", limit = 3).map { it.trim() }.let { p -> if (p.size < 3) null else "Criar a função “${p[0]}”?\n\nQuando: ${p[1]}\nEu faço: ${p[2]}" }
        }) { d ->
            val p = d.split("|", limit = 3).map { it.trim() }; val g = p.getOrNull(1)?.let(Regras::gatilho)
            if (p.size < 3 || p[2].length < 3) Feito("Preciso de nome | quando | o que fazer.") else if (g == null) Feito("Não consigo perceber “${p[1]}”. O que percebo: botao, arrastar para a beirada, dois toques, abrir ou fechar a janela, uma frase dita, mensagem de alguém, abrir um app, tomada, bateria fraca e fone. Diga isso ao dono com clareza.")
            else { val r = Regra(p[0].take(28).ifEmpty { Regras.nomear(p[2]) }, g.first, g.second, p[2].take(600)); app.guardado.regras = Regras.com(app.guardado.regras, r); Feito(app.contar(r)) }
        },
        Ferramenta("mudar_funcao", "muda, liga, desliga, apaga ou executa uma função ou botão que já existe. Dados: nome | o que mudar (desligar, ligar, apagar, executar, ou o novo texto do que ela faz). Ex.: [[usar: mudar_funcao | Game Turbo | apagar]]", "Mudando a função…") { d ->
            val (nome, oQue) = d.split("|", limit = 2).map { it.trim() }.let { it[0] to it.getOrElse(1) { "" } }; val l = app.guardado.regras; val r = Regras.achar(l, nome); val s = Celular.simples(oQue)
            if (r == null) Feito(if (l.isEmpty()) "Não há nenhuma função criada." else "Não achei “$nome”. As que existem: " + l.joinToString("; ") { "${it.nome} (${it.quando})" }) else when {
                Regex("^(?:apag|exclu|remov|delet|tir)").containsMatchIn(s) -> { app.guardado.regras = l - r; Feito("Apaguei “${r.nome}”.") }
                Regex("^deslig|^desativ|^paus").containsMatchIn(s) -> { app.guardado.regras = l.map { if (it == r) it.copy(ligada = false) else it }; Feito("Desliguei “${r.nome}”. Ela continua guardada.") }
                Regex("^lig|^ativ").containsMatchIn(s) -> { app.guardado.regras = l.map { if (it == r) it.copy(ligada = true) else it }; Feito("“${r.nome}” está ligada.") }
                Regex("^execut|^faz|^rod|^us").matches(s.substringBefore(' ')) || s.isEmpty() -> Feito("A função “${r.nome}” faz isto: ${r.fazer}. Faça agora com as ferramentas.")
                else -> { app.guardado.regras = l.map { if (it == r) it.copy(fazer = oQue.take(600)) else it }; Feito("“${r.nome}” agora faz isto: $oQue") }
            }
        },
        Ferramenta("agente_em_janela", "abre um agente em uma janela flutuante só dele, fora da sua, com conversa própria, quando o dono quiser o agente por perto enquanto usa outros apps. Dados: nome | pedido para ele (pode ficar vazio). Ex.: [[usar: agente_em_janela | Nome do agente | o pedido]]", "Chamando…") { d ->
            val (nome, pedido) = d.split("|", limit = 2).map { it.trim() }.let { it[0] to it.getOrElse(1) { "" } }; val todos = app.cerebro.ajudantes.value.filter { it.papel == Papel.AGENTE }; val a = Entender.qual(nome, todos.map { it.nome })?.let { n -> todos.first { it.nome == n } }
            if (a == null) Feito("Não há o agente “$nome”. Os que existem: ${todos.joinToString { it.nome }}.") else Feito(if (NucleoFlutuante.chamarAgente(app, a, pedido)) "${a.nome} está na janela dele" + (if (NucleoFlutuante.appAberto) ", que aparece quando o dono sair deste app." else ".") else "Para abrir janelas, falta permitir “Aparecer sobre outros apps” em Configurações, Fora do app.")
        },
        Ferramenta("agente_faz", "manda um agente que está na tela ficar quieto, voltar a falar, minimizar, abrir a janela ou sair; ou passa um pedido para ele. Dados: nome | quieto, solto, minimizar, abrir, sair ou o texto do pedido. Ex.: [[usar: agente_faz | Nome do agente | quieto]]", "Falando com o agente…") { d ->
            val (nome, o) = d.split("|", limit = 2).map { it.trim() }.let { it[0] to it.getOrElse(1) { "" } }; val a = Entender.qual(nome, NucleoFlutuante.agentes.value.map { it.nome })?.let { n -> NucleoFlutuante.agentes.value.first { it.nome == n } }
            if (a == null) Feito("“$nome” não está na tela. Para chamar, use agente_em_janela.") else { val acao = ai.kouran.pessoal.acao.NoAgente.entries.firstOrNull { it.name.equals(o, true) }
                Feito(if (acao != null) NucleoFlutuante.mandarAgente(a.nome, acao) ?: "Não deu." else if (NucleoFlutuante.chamarAgente(app, a, o)) "Passei o pedido para ${a.nome}, que responde na janela dele." else "Não consegui falar com ele.") }
        },
        Ferramenta("abrir_tela", "abre uma tela DESTE app. Nomes: ${TELAS.keys.joinToString()}, ligacao (chamada de voz com você). Ex.: [[usar: abrir_tela | memoria]]", "Abrindo…") { d ->
            val t = Celular.simples(d).trim(); val qual = Entender.qual(t, TELAS.keys.toList())?.let { TELAS[it] }
            if (Regex("liga|chamada").containsMatchIn(t)) { NucleoFlutuante.abrirAcao(app, "ligar"); Feito("A chamada abriu.") } else if (qual == null) Feito("Não há a tela “$d”.") else { NucleoFlutuante.abrirTela(app, qual, 0); Feito("A tela abriu.") }
        },
        Ferramenta("escolher_modelo", "troca o modelo de inteligência que responde, quando o dono pedir. Dados: parte do nome, ou automatico. Ex.: [[usar: escolher_modelo | automatico]]", "Trocando o modelo…") { d ->
            val t = Celular.simples(d).trim(); if (t.startsWith("auto")) { app.modelos.fixar(null, null); Feito("Voltei para o automático, que escolhe o melhor para cada pedido.") } else {
                val junto = t.filter { it.isLetterOrDigit() }; val l = app.modelos.contas.value.flatMap { c -> c.modelos.filter { it.situacao.serve }.map { c to it } }.filter { (_, m) -> junto.length > 1 && junto in Celular.simples(m.id).filter { it.isLetterOrDigit() } }.sortedBy { it.second.situacao.ordem }
                val (c, m) = l.firstOrNull() ?: return@Ferramenta Feito("Não há um modelo pronto com “$d”."); app.modelos.fixar(c, m); Feito("Agora quem responde é ${m.nome}, do ${c.nome}, a partir da próxima mensagem.") }
        },
        Ferramenta("abrir_conversa", "reabre uma conversa antiga pelo assunto, quando o dono pedir. Ex.: [[usar: abrir_conversa | viagem]]", "Procurando a conversa…") { d ->
            app.cerebro.atualizarLista(); val l = app.cerebro.conversas.value.filter { it.id != app.cerebro.tela.value.conversa }; val c = Entender.qual(d, l.map { it.titulo })?.let { n -> l.first { it.titulo == n } } ?: l.firstOrNull { Celular.simples(d).trim() in Celular.simples(it.titulo) }
            if (c == null) Feito("Não achei uma conversa com “$d” no título.") else { app.abrirDepois(c.id); Feito("Vou abrir a conversa “${c.titulo}” assim que terminar de responder. Diga só isso.") }
        },
        Ferramenta("apelido", "guarda como o dono chama um contato, quando ele explicar ou quando ele confirmar quem é. Depois disso, mande a mensagem normalmente. Ex.: [[usar: apelido | hamster | Mestre Splinter]]", "Guardando o apelido…") { d ->
            val (como, quem) = Zap.partes(d); if (como.isEmpty() || quem.isEmpty()) Feito("Preciso do apelido e do nome salvo.") else { app.guardado.apelidos = app.guardado.apelidos.filterKeys { Celular.simples(it) != Celular.simples(como) } + (como to quem); Feito("Guardado: quando ele disser “$como”, é “$quem”.") }
        },
    )

    private val TELAS = linkedMapOf("modelos" to ai.kouran.pessoal.Destino.MODELOS, "memoria" to ai.kouran.pessoal.Destino.MEMORIA, "agentes e habilidades" to ai.kouran.pessoal.Destino.AGENTES, "lembretes" to ai.kouran.pessoal.Destino.AGENDA, "funcoes e botoes" to ai.kouran.pessoal.Destino.FUNCOES, "aparencia e personalidade" to ai.kouran.pessoal.Destino.PERSONALIZAR,
        "vozes" to ai.kouran.pessoal.Destino.VOZES, "fora do app" to ai.kouran.pessoal.Destino.FORA, "copia e cadeado" to ai.kouran.pessoal.Destino.GUARDA, "este aparelho" to ai.kouran.pessoal.Destino.APARELHO, "configuracoes" to ai.kouran.pessoal.Destino.AJUSTES, "conversa" to ai.kouran.pessoal.Destino.INICIO)
    private fun sim(t: String) = !Regex("^(?:n[aã]o?|desl\\w*|off|false|0|nunca)$", RegexOption.IGNORE_CASE).matches(t.trim())
    private val CORES = mapOf("roxo" to 262, "violeta" to 275, "azul" to 212, "ciano" to 188, "turquesa" to 172, "verde" to 140, "limao" to 95, "amarelo" to 50, "dourado" to 44, "ouro" to 44, "laranja" to 24, "vermelho" to 355, "rosa" to 325, "magenta" to 305, "lilas" to 268)

    private fun ajustar(app: Kouran, c: Map<String, String>): String {
        val g = app.guardado; val feito = ArrayList<String>(); val nao = ArrayList<String>(); var p = g.personalidade; fun nota(t: String) = t.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 4)
        for ((k, v) in c) {
            val n = v.filter(Char::isDigit).toIntOrNull()
            val ok: Boolean = when (k) {
                "cor" -> (n?.coerceIn(0, 360) ?: Paleta.PRONTAS.firstOrNull { Entender.perto(v, it.nome) != null }?.tom ?: CORES.entries.firstOrNull { it.key in Celular.simples(v) }?.value)?.let { g.tom = it; g.vestir(); true } == true
                "cor_viva" -> n?.let { g.vivo = it.coerceIn(0, 130) / 100f; g.vestir(); true } == true
                "fala_alto" -> { g.leitura = if (Regex("sempre|tudo|^sim", RegexOption.IGNORE_CASE).containsMatchIn(v)) Leitura.SEMPRE else if (Regex("quando|se ", RegexOption.IGNORE_CASE).containsMatchIn(v)) Leitura.QUANDO_FALO else Leitura.NUNCA; true }
                "velocidade" -> n?.let { g.velocidade = (if (it < 10) it * 100 else it).coerceIn(70, 160) / 100f; true } == true
                "humor" -> nota(v)?.let { p = p.copy(humor = it); true } == true; "respostas" -> nota(v)?.let { p = p.copy(tamanho = it); true } == true; "formal" -> nota(v)?.let { p = p.copy(formal = it); true } == true
                "carinho" -> nota(v)?.let { p = p.copy(carinho = it); true } == true; "iniciativa" -> nota(v)?.let { p = p.copy(iniciativa = it); true } == true; "energia" -> nota(v)?.let { p = p.copy(energia = it); true } == true
                "jeito" -> { g.jeito = v.take(20_000); true }
                "me_chame_de" -> { g.nome = v.take(40); true }
                "me_contar_mensagens" -> { g.contar = sim(v); true }
                "ouvir_meu_nome" -> { g.escuta = sim(v); if (!g.escuta) { Escuta.desligar(app); true } else { Escuta.ligar(app); Escuta.ensinado(app, Escuta.NOME) } }
                "ouvir_com_tela_apagada" -> { g.ouvirApagada = sim(v); true }
                "obedecer_na_hora" -> { g.direto = sim(v); true }
                "pensar_a_fundo" -> { g.afundo = sim(v); true }
                "memoria" -> { g.memoria = sim(v); true }
                "nucleo_em_movimento" -> { g.nucleoParado = !sim(v); Sinais.parado = g.nucleoParado || g.quieto; true }
                "ritmo" -> Entender.qual(v, ai.kouran.pessoal.conversa.Ritmo.entries.map { it.nome })?.let { n -> g.ritmo = ai.kouran.pessoal.conversa.Ritmo.entries.first { it.nome == n }; true } == true
                "so_aparecer_quando_chamar" -> { g.soQuandoChamar = sim(v); true }
                else -> ai.kouran.pessoal.acao.Comandos.achar(k)?.let { Chaves.por(app, it, sim(v)); true } == true
            }
            if (ok) feito += k.replace('_', ' ') + ": " + v.take(60) else nao += k
        }
        if (p != g.personalidade) { g.personalidade = p; g.vestir() }
        return (if (feito.isEmpty()) "Nada mudou." else "Mudei: ${feito.joinToString("; ")}.") + if (nao.isEmpty()) "" else " Não deu para mudar: ${nao.joinToString()}. Se o dono pediu algo que não está na lista de campos, diga com clareza que este app ainda não tem isso."
    }

    private fun nucleo(app: Kouran, c: Map<String, String>): String {
        val de = c["de"].orEmpty(); val agentes = app.cerebro.ajudantes.value.filter { it.papel == Papel.AGENTE }
        val id = if (de.isBlank() || Regex(ai.kouran.pessoal.Chamado.NOME).matches(Celular.simples(de)) || Entender.perto(de, "Khaoryn") != null) 0L else Entender.qual(de, agentes.map { it.nome })?.let { n -> agentes.first { it.nome == n }.id } ?: return "Não achei o agente “$de”."
        if (c["original"]?.let(::sim) == true) { app.formas.mudar(id, null); return "Voltou ao desenho original." }
        val j = JSONObject((app.formas.de(id) ?: Forma()).escrever()); var mudou = 0
        fun <T : Enum<T>> qual(campo: String, todos: List<T>, nome: (T) -> String) { c[campo]?.let { v -> todos.firstOrNull { Entender.perto(v, nome(it)) != null || Entender.perto(v, it.name) != null } }?.let { j.put(campo, it.name); mudou++ } }
        fun cor(campo: String, chave: String) { c[campo]?.let { v -> runCatching { android.graphics.Color.parseColor(if (v.startsWith("#")) v.take(7) else "#$v") }.getOrNull() ?: CORES.entries.firstOrNull { it.key in Celular.simples(v) }?.let { Forma.tinta(it.value.toFloat(), .8f, 1f) } }?.let { j.put(chave, it); mudou++ } }
        qual("corpo", Corpo.entries.filter { it != Corpo.IMAGEM }) { it.nome }; qual("olhos", Olhos.entries) { it.nome }; qual("boca", Boca.entries) { it.nome }; qual("acessorio", Acessorio.entries) { it.nome }; qual("aura", Aura.entries) { it.nome }; qual("textura", Textura.entries) { it.nome }
        cor("cor1", "cor1"); cor("cor2", "cor2"); cor("cor_do_rosto", "corDoRosto"); c["maos"]?.let { j.put("maos", sim(it)); mudou++ }
        if (mudou == 0) return "Nenhum campo reconhecido."
        app.formas.mudar(id, Forma.ler(j.toString()) ?: return "Não consegui montar essa aparência.")
        return "Pronto, o núcleo ${if (id == 0L) "do Khaoryn" else "de " + agentes.first { it.id == id }.nome} mudou."
    }
}
