package ai.kouran.pessoal

import ai.kouran.pessoal.conversa.Personalidade
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.tela.Cores
import ai.kouran.pessoal.tela.Paleta
import ai.kouran.pessoal.voz.Leitura
import android.content.Context
import androidx.core.content.edit

/** O que precisa sobreviver a uma atualização. Nesta etapa é pouco, de propósito: serve para provar que nada se perde. */
class Guardado(contexto: Context) {
    private val dados = contexto.getSharedPreferences("guardado", Context.MODE_PRIVATE)

    val aberturas get() = dados.getInt("aberturas", 0)
    /** Versões instaladas neste aparelho, da primeira à atual. */
    val versoes get() = dados.getString("versoes", "").orEmpty().split('\n').filter { it.isNotEmpty() }
    var anotacao
        get() = dados.getString("anotacao", "").orEmpty()
        set(texto) = dados.edit { putString("anotacao", texto) }

    /** Como o dono quer ser chamado. */
    var nome
        get() = dados.getString("nome", "").orEmpty()
        set(texto) = dados.edit { putString("nome", texto) }

    /** Como o Khaoryn deve falar, nas palavras do dono. */
    var jeito
        get() = dados.getString("jeito", "").orEmpty()
        set(texto) = dados.edit { putString("jeito", texto) }
    var memoria
        get() = dados.getBoolean("memoria", true)
        set(sim) = dados.edit { putBoolean("memoria", sim) }

    /** O que ele contou sobre o dono da última vez, e de quais lembranças saiu. */
    var retrato
        get() = dados.getString("retrato", "").orEmpty()
        set(texto) = dados.edit { putString("retrato", texto) }
    var retratoDe
        get() = dados.getInt("retratoDe", 0)
        set(v) = dados.edit { putInt("retratoDe", v) }

    /** Aparência e temperamento escolhidos pelo dono. */
    var tom
        get() = dados.getInt("tom", Paleta.ROXO)
        set(v) = dados.edit { putInt("tom", v) }
    var vivo
        get() = dados.getFloat("vivo", 1f)
        set(v) = dados.edit { putFloat("vivo", v) }
    var personalidade
        get() = Personalidade.ler(dados.getString("personalidade", "").orEmpty())
        set(p) = dados.edit { putString("personalidade", p.escrever()) }
    /** Repinta o app e o núcleo com o que está guardado. */
    fun vestir() { Cores.paleta = Paleta(tom, vivo); Sinais.tom = Math.toRadians((tom - Paleta.ROXO).toDouble()).toFloat(); Sinais.vivo = vivo; Sinais.agito = personalidade.agito }

    /** Faz na hora o que o dono mandou, sem perguntar de novo. Gastar, apagar e dar permissão continuam perguntando. */
    var direto
        get() = dados.getBoolean("direto", true)
        set(sim) = dados.edit { putBoolean("direto", sim) }
    /** Ouvir mais de um modelo nas perguntas difíceis. */
    /** Rápido, Médio ou Longo: o quanto ele pensa antes de responder. */
    var ritmo
        get() = dados.getString("ritmo", null)?.let { n -> ai.kouran.pessoal.conversa.Ritmo.entries.firstOrNull { it.name == n } } ?: ai.kouran.pessoal.conversa.Ritmo.MEDIO
        set(r) = dados.edit { putString("ritmo", r.name) }
    /** As funções e os botões que o dono criou conversando. */
    private val regrasVivas = kotlinx.coroutines.flow.MutableStateFlow<List<ai.kouran.pessoal.acao.Regra>?>(null)
    val regrasAgora: kotlinx.coroutines.flow.StateFlow<List<ai.kouran.pessoal.acao.Regra>?> get() { regras; return regrasVivas }
    var regras: List<ai.kouran.pessoal.acao.Regra>
        get() = regrasVivas.value ?: ai.kouran.pessoal.acao.Regras.ler(dados.getString("regras", "").orEmpty()).also { regrasVivas.value = it }
        set(l) { regrasVivas.value = l; dados.edit { putString("regras", ai.kouran.pessoal.acao.Regras.escrever(l)) } }
    /** A conversa em que cada um parou: fechar e abrir volta para ela. 0 é o Khaoryn. */
    fun ultima(quem: Long) = dados.getLong("ultima_$quem", 0)
    fun ultima(quem: Long, conversa: Long) = dados.edit { putLong("ultima_$quem", conversa) }
    /** A janela foi minimizada e o núcleo ficou, ou o dono mandou ele sair. Sobrevive a o Android encerrar o app. */
    var naTela
        get() = dados.getBoolean("naTela", false)
        set(sim) = dados.edit { putBoolean("naTela", sim) }
    var escondido
        get() = dados.getBoolean("escondido", false)
        set(sim) = dados.edit { putBoolean("escondido", sim) }
    /** As últimas vezes em que precisou voltar sozinho. */
    var voltas
        get() = dados.getString("voltas", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        set(l) = dados.edit(commit = true) { putString("voltas", l.joinToString(",")) }
    /** O balão ao lado do núcleo e a notificação de contato, cada um com a sua chave. */
    var balao
        get() = dados.getBoolean("balao", true)
        set(sim) = dados.edit { putBoolean("balao", sim) }
    var avisarResposta
        get() = dados.getBoolean("avisarResposta", true)
        set(sim) = dados.edit { putBoolean("avisarResposta", sim) }
    /** O dono pediu para ele ficar parado e calado. Continua obedecendo. */
    var quieto
        get() = dados.getBoolean("quieto", false)
        set(sim) = dados.edit { putBoolean("quieto", sim) }
    var afundo
        get() = dados.getBoolean("afundo", true)
        set(sim) = dados.edit { putBoolean("afundo", sim) }

    var flutuante
        get() = dados.getBoolean("flutuante", false)
        set(sim) = dados.edit { putBoolean("flutuante", sim) }
    /** Lado da bolinha em dp, e se ela só aparece quando o dono chama. */
    var bolha
        get() = dados.getInt("bolha", 76)
        set(v) = dados.edit { putInt("bolha", v) }
    var soQuandoChamar
        get() = dados.getBoolean("soQuandoChamar", false)
        set(sim) = dados.edit { putBoolean("soQuandoChamar", sim) }
    var janelaX
        get() = dados.getInt("janelaX", -1)
        set(v) = dados.edit { putInt("janelaX", v) }
    var janelaY
        get() = dados.getInt("janelaY", -1)
        set(v) = dados.edit { putInt("janelaY", v) }
    var janelaL
        get() = dados.getInt("janelaL", 0)
        set(v) = dados.edit { putInt("janelaL", v) }
    var janelaA
        get() = dados.getInt("janelaA", 0)
        set(v) = dados.edit { putInt("janelaA", v) }
    /** Ficar esperando o nome "Khaoryn". Nasce desligado. */
    var escuta
        get() = dados.getBoolean("escuta", false)
        set(sim) = dados.edit { putBoolean("escuta", sim) }
    /** De -0,1 (mais rígido) a 0,12 (atende mais fácil). */
    var ouvidoFino
        get() = dados.getFloat("ouvidoFino2", 0f)
        set(v) = dados.edit { putFloat("ouvidoFino2", v) }
    /** Contar quando uma pessoa manda mensagem. Só acontece com ele por perto e com as notificações liberadas no Android. */
    var contar
        get() = dados.getBoolean("contar", true)
        set(sim) = dados.edit { putBoolean("contar", sim) }
    /** Só o próprio app conhece: sem ele, outro app não consegue abrir o Khaoryn já ligando ou ouvindo. */
    val passe: String get() = dados.getString("passe", null) ?: java.util.UUID.randomUUID().toString().also { p -> dados.edit(commit = true) { putString("passe", p) } }
    /** Fora do app ele é a bolinha ou o tracinho da beirada, como o do Game Turbo. */
    var tracinho
        get() = dados.getBoolean("tracinho", false)
        set(sim) = dados.edit { putBoolean("tracinho", sim) }
    var tracoY
        get() = dados.getInt("tracoY", -1)
        set(v) = dados.edit { putInt("tracoY", v) }
    var tracoNaEsquerda
        get() = dados.getBoolean("tracoNaEsquerda", false)
        set(sim) = dados.edit { putBoolean("tracoNaEsquerda", sim) }
    /** Com a tela apagada o microfone fecha: é o que mais poupa bateria. */
    var ouvirApagada
        get() = dados.getBoolean("ouvirApagada", false)
        set(sim) = dados.edit { putBoolean("ouvirApagada", sim) }
    /** "hamster" é "Mestre Splinter": como o dono chama cada contato. */
    var apelidos
        get() = ai.kouran.pessoal.acao.Apelidos.ler(dados.getString("apelidos", "").orEmpty())
        set(m) = dados.edit { putString("apelidos", ai.kouran.pessoal.acao.Apelidos.escrever(m)) }
    var flutuanteX
        get() = dados.getInt("flutuanteX", 0)
        set(v) = dados.edit { putInt("flutuanteX", v) }
    var flutuanteY
        get() = dados.getInt("flutuanteY", 500)
        set(v) = dados.edit { putInt("flutuanteY", v) }

    /** Entender a fala só dentro do celular. */
    var ouvirAqui
        get() = dados.getBoolean("ouvirAqui", false)
        set(sim) = dados.edit { putBoolean("ouvirAqui", sim) }
    var trancado
        get() = dados.getBoolean("trancado", false)
        set(sim) = dados.edit { putBoolean("trancado", sim) }
    /** O único jeito de parar o núcleo é este ajuste do dono. */
    var nucleoParado
        get() = dados.getBoolean("nucleoParado", false)
        set(sim) = dados.edit { putBoolean("nucleoParado", sim) }

    var voz
        get() = dados.getString("voz", "").orEmpty()
        set(texto) = dados.edit { putString("voz", texto) }
    var velocidade
        get() = dados.getFloat("velocidade", 1f)
        set(valor) = dados.edit { putFloat("velocidade", valor) }
    var leitura
        get() = Leitura.entries.firstOrNull { it.name == dados.getString("leitura", null) } ?: Leitura.QUANDO_FALO
        set(valor) = dados.edit { putString("leitura", valor.name) }

    /** Última medição completa deste celular. */
    var medicao
        get() = dados.getString("medicao", "").orEmpty()
        set(texto) = dados.edit { putString("medicao", texto) }

    fun registrarAbertura(codigo: Int, nome: String) = dados.edit {
        putInt("aberturas", aberturas + 1)
        putString("versoes", comVersao(versoes, "$nome ($codigo)").joinToString("\n"))
    }

    companion object {
        fun comVersao(antes: List<String>, atual: String) = if (antes.lastOrNull() == atual) antes else (antes + atual).takeLast(20)
    }
}
