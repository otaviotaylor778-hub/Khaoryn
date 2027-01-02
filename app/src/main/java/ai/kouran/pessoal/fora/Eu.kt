package ai.kouran.pessoal.fora

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.acao.Apelidos
import ai.kouran.pessoal.acao.Celular
import ai.kouran.pessoal.acao.Desejos
import ai.kouran.pessoal.acao.Feito
import ai.kouran.pessoal.acao.Ferramenta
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
        Ferramenta("meus_ajustes", "muda os ajustes DESTE app quando o dono pedir de qualquer jeito (“fala mais devagar”, “fica azul”, “seja mais brincalhão”, “para de falar em voz alta”). Campos: cor (nome ou matiz 0-360), cor_viva (0-130), fala_alto (sempre, quando_falo, nunca), velocidade (70-160), ritmo (rapido, medio ou longo: quanto você pensa antes de responder), humor, respostas, formal, carinho, iniciativa, energia (0 a 4 cada), jeito (texto livre de como falar), me_chame_de, me_contar_mensagens, ouvir_meu_nome, ouvir_com_tela_apagada, obedecer_na_hora, pensar_a_fundo, memoria, nucleo_em_movimento, so_aparecer_quando_chamar (sim ou nao). Ex.: [[usar: meus_ajustes | cor=azul; velocidade=90]]", "Ajustando…") { Feito(ajustar(app, Desejos.campos(it))) },
        Ferramenta("meu_nucleo", "muda o desenho do núcleo de um agente ou o seu (de=Khaoryn). Campos: de, corpo (${Corpo.entries.filter { it != Corpo.IMAGEM }.joinToString("/") { it.nome }}), cor1, cor2, cor_do_rosto (#RRGGBB), olhos (${Olhos.entries.joinToString("/") { it.nome }}), boca (${Boca.entries.joinToString("/") { it.nome }}), acessorio (${Acessorio.entries.joinToString("/") { it.nome }}), aura (${Aura.entries.joinToString("/") { it.nome }}), textura (${Textura.entries.joinToString("/") { it.nome }}), maos (sim/nao), original (sim). Ex.: [[usar: meu_nucleo | de=Programador; corpo=Gato; cor1=#FF8800; acessorio=Coroa]]", "Mudando o núcleo…") { Feito(nucleo(app, Desejos.campos(it))) },
        Ferramenta("apelido", "guarda como o dono chama um contato, quando ele explicar ou quando ele confirmar quem é. Depois disso, mande a mensagem normalmente. Ex.: [[usar: apelido | hamster | Mestre Splinter]]", "Guardando o apelido…") { d ->
            val (como, quem) = Zap.partes(d); if (como.isEmpty() || quem.isEmpty()) Feito("Preciso do apelido e do nome salvo.") else { app.guardado.apelidos = app.guardado.apelidos.filterKeys { Celular.simples(it) != Celular.simples(como) } + (como to quem); Feito("Guardado: quando ele disser “$como”, é “$quem”.") }
        },
    )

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
                "jeito" -> { g.jeito = v.take(4_000); true }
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
                else -> false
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
