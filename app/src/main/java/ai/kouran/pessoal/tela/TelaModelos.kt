package ai.kouran.pessoal.tela

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.conversa.Conta
import ai.kouran.pessoal.conversa.Escolha
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.contentDescription
import ai.kouran.pessoal.conversa.Modelo
import ai.kouran.pessoal.conversa.Servico
import ai.kouran.pessoal.conversa.Situacao
import ai.kouran.pessoal.conversa.custo

/** Andamento da verificação de uma chave. {@code texto} explica o que houve quando termina. */
data class Verificacao(val nome: String = "", val feitos: Int = 0, val total: Int = 0, val rodando: Boolean = false, val texto: String = "", val entrou: Boolean = true, val tecnico: String = "", val semServico: String = "", val avisar: Boolean = false)

@Composable
fun TelaModelos(contas: List<Conta>, fixado: String, verificacao: Verificacao, abriu: Boolean, noCelular: @Composable () -> Unit, voltar: () -> Unit, ligar: (String) -> Unit, verificar: (Conta) -> Unit, remover: (Conta) -> Unit, colar: () -> String, escolher: (Servico, String) -> Unit, esquecer: () -> Unit, credito: (Conta, Boolean) -> Unit, trabalhos: @Composable () -> Unit, descansa: (Conta, Modelo) -> Long, fixar: (Conta?, Modelo?) -> Unit) {
    val teclado = LocalSoftwareKeyboardController.current
    val chave = rememberTextFieldState()
    var removendo by remember { mutableStateOf<Conta?>(null) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Cabecalho("Modelos de IA", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            if (!abriu) Text("As chaves guardadas não abriram. Reinicie o celular antes de adicionar outra.", color = Cores.perigo, fontSize = 15.sp)
            Cartao("Quem responde") {
                Opcao("Automático", "Usa o melhor modelo para cada trabalho, medido por provas, e troca sozinho se um falhar.", fixado.isEmpty()) { fixar(null, null) }
            }
            trabalhos()
            Cartao("Adicionar chave") {
                Text("Cole a chave. Eu reconheço o serviço, testo os modelos grátis e guardo a chave cifrada neste celular. A do Tavily, de pesquisa, entra aqui também.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                Button({ val colada = colar(); if (colada.isNotBlank()) { chave.clearText(); teclado?.hide() }; ligar(colada) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), !verificacao.rodando) { Text("Colar chave copiada") }
                OutlinedSecureTextField(chave, Modifier.fillMaxWidth(), label = { Text("Chave de API") }, supportingText = { if (chave.text.isNotEmpty()) Text("${chave.text.length} letras", color = Cores.suave) })
                Button({ teclado?.hide(); ligar(chave.text.toString()); chave.clearText() }, Modifier.fillMaxWidth().heightIn(min = 50.dp), !verificacao.rodando && chave.text.isNotBlank()) { Text("Adicionar e testar") }
                if (verificacao.rodando) {
                    LinearProgressIndicator({ if (verificacao.total == 0) 0f else verificacao.feitos.toFloat() / verificacao.total }, Modifier.fillMaxWidth())
                    Text("Testando ${verificacao.nome}: ${verificacao.feitos} de ${verificacao.total}", color = Cores.suave, fontSize = 14.sp)
                }
                if (verificacao.texto.isNotEmpty()) Text(verificacao.texto, (if (verificacao.entrou || verificacao.avisar) Modifier else Modifier.alvo(ALVO_ERRO)).semantics { liveRegion = LiveRegionMode.Polite }, if (verificacao.entrou) Cores.branco else Cores.perigo, fontSize = 15.sp, lineHeight = 21.sp)
                Text("Onde criar uma chave: " + Servico.TODOS.take(4).joinToString { "${it.nome} (${it.pegarEm})" } + ", Tavily para pesquisas (app.tavily.com). No Gemini, use um projeto sem cobrança ativada.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
            }
            noCelular()
            for (conta in contas) key(conta, fixado, verificacao.rodando, verificar, { removendo = conta }, credito, fixar, descansa, contas.filter { it != conta }.flatMap { c -> c.modelos.filter { it.situacao == Situacao.FUNCIONA && Regex("gpt|o[1345]-", RegexOption.IGNORE_CASE).containsMatchIn(it.nome) }.sortedByDescending { Escolha.qualidade(it.id) }.map { it.nome } }.distinct())
        }
    }
    if (verificacao.semServico.isNotEmpty()) EscolherServico(verificacao.semServico, esquecer) { escolher(it, verificacao.semServico) }
    else if (verificacao.avisar) Recado(if (verificacao.entrou) "Chave adicionada" else "A chave não entrou", verificacao.texto, verificacao.tecnico, esquecer)
    removendo?.let { c -> Confirmar("Remover ${c.nome}?", "A chave e os testes deste serviço saem do celular. Suas conversas continuam.", "Remover", { removendo = null }) { remover(c) } }
}

@Composable
private fun key(conta: Conta, fixado: String, rodando: Boolean, verificar: (Conta) -> Unit, remover: () -> Unit, credito: (Conta, Boolean) -> Unit, fixar: (Conta?, Modelo?) -> Unit, descansa: (Conta, Modelo) -> Long, gratisParecidos: List<String>) = Cartao(conta.nome) {
    var tudo by rememberSaveable(conta.servico) { mutableStateOf(false) }
    var filtro by rememberSaveable(conta.servico) { mutableStateOf("Todos") }
    val busca = rememberTextFieldState()
    val bons = conta.modelos.filter { it.situacao.serve }.sortedWith(compareBy<Modelo> { it.situacao.ordem }.thenByDescending { Escolha.qualidade(it.id) })
    val outros = conta.modelos.filter { !it.situacao.serve }.sortedWith(compareBy<Modelo> { it.situacao.ordinal }.thenByDescending { Escolha.qualidade(it.id) })
    val livres = bons.count { !it.credito }
    Text("$livres de graça, prontos para usar" + (if (bons.size > livres) " · ${bons.size - livres} com o crédito do serviço" else "") + (conta.modelos.count { it.situacao == Situacao.PAGO }.let { if (it > 0) " · $it pagos: o serviço só libera com crédito comprado" else "" }) + ". ${conta.modelos.size} no total.", color = Cores.suave, fontSize = 14.sp, lineHeight = 19.sp)
    if (conta.modelos.isNotEmpty() && bons.isEmpty() && conta.modelos.any { it.situacao == Situacao.PAGO }) Text((if (conta.servico == "openai") "A sua chave entrou. A OpenAI só atende pela API quem comprou crédito nela: a conta do ChatGPT, grátis ou Plus, não vale aqui. " else "A sua chave entrou, mas este serviço só responde com crédito comprado nele. ") +
        "Se você tiver crédito, toque em Mostrar todos e escolha um modelo: ele responde na hora, e só quando você escolher." + (if (gratisParecidos.isEmpty()) "" else " De graça, você já tem: " + gratisParecidos.take(5).joinToString() + "."), color = Cores.branco, fontSize = 14.sp, lineHeight = 20.sp)
    if (conta.modelos.any { it.credito }) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) { Text("Usar meu crédito no automático", color = Cores.branco, fontSize = 15.sp); Text(if (conta.servico != "pollinations") "Estes modelos gastam dinheiro que você pôs neste serviço. Desligado, eles só respondem quando você escolhe um. Ligado, o automático também pode usar." else "O Pollinations dá crédito grátis (Pollen) no painel dele. Com isto ligado, os modelos que gastam esse crédito entram na troca automática. Só chamo os que aceitam o crédito grátis; se você tiver comprado crédito, ele também é gasto.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp) }
        Switch(conta.usaCredito, { credito(conta, it) }, Modifier.semantics { contentDescription = "Usar meu crédito no automático" })
    }
    val procurado = busca.text.toString().trim()
    val mostra = if (!tudo) bons.take(6) else (bons + outros).filter { m -> (procurado.isEmpty() || m.id.contains(procurado, true)) && (filtro == "Todos" || filtro in Escolha.capacidades(m)) }
    if (tudo) {
        OutlinedTextField(busca, Modifier.fillMaxWidth(), label = { Text("Buscar modelo") }, lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (f in listOf("Todos", "Funciona") + Escolha.TIPOS) { val forma = RoundedCornerShape(14.dp); Text(f, Modifier.clip(forma).background(if (f == filtro) Cores.roxo else Cores.cartaoAlto).clickable(role = Role.RadioButton) { filtro = f }.padding(13.dp, 9.dp), Cores.branco, fontSize = 14.sp) }
        }
        if (mostra.isEmpty()) Text("Nenhum modelo assim neste serviço.", color = Cores.suave, fontSize = 14.sp)
    }
    for (m in mostra.take(if (procurado.isEmpty()) 150 else 60)) {
        val porque = (if (m.situacao == Situacao.FUNCIONA) (if (descansa(conta, m) > 0) "No limite agora, volta em ${descansa(conta, m) / 60_000 + 1} min. " else "") + "Respondeu em ${"%.1f".format(java.util.Locale.forLanguageTag("pt-BR"), m.ms / 1000f)} s" else m.situacao.nome) + (m.custo(conta))
        val sabe = Escolha.capacidades(m).filter { it != "Funciona" } + listOfNotNull(if (m.contexto > 0) "${m.contexto / 1_000} mil de contexto" else null)
        Opcao(m.nome, porque + if (sabe.isEmpty()) "" else "\n" + sabe.joinToString(" · "), fixado == conta.servico + "\n" + m.id, m.situacao != Situacao.DESLIGADO && m.situacao != Situacao.OUTRO) { fixar(conta, m) }
    }
    if (tudo && mostra.size > 150 && procurado.isEmpty()) Text("Mostrando 150. Use a busca para achar os outros.", color = Cores.suave, fontSize = 13.sp)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
        if (conta.modelos.size > 6 || outros.isNotEmpty()) TextButton({ tudo = !tudo }) { Text(if (tudo) "Mostrar menos" else "Mostrar todos", color = Cores.lavanda, maxLines = 1) }
        TextButton({ verificar(conta) }, enabled = !rodando) { Text("Testar de novo", color = Cores.lavanda, maxLines = 1) }
        TextButton(remover) { Text("Remover", color = Cores.perigo, maxLines = 1) }
    }
}

@Composable
fun Opcao(nome: String, detalhe: String, escolhida: Boolean, ligada: Boolean = true, aoTocar: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(ligada, role = Role.RadioButton, onClick = aoTocar).semantics { selected = escolhida }.heightIn(min = 52.dp).padding(6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Box(Modifier.size(24.dp).clip(CircleShape).background(if (escolhida) Cores.roxo else Cores.cartaoAlto), Alignment.Center) { if (escolhida) Icon(Icones.certo, null, Modifier.size(14.dp), Cores.branco) }
    Column(Modifier.weight(1f)) {
        Text(nome, color = if (ligada) Cores.branco else Cores.suave, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detalhe.isNotEmpty()) Text(detalhe, color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** Quando o formato da chave não diz de onde ela é, o dono escolhe. */
@Composable
private fun EscolherServico(chave: String, fechar: () -> Unit, escolher: (Servico) -> Unit) = Janela("De onde é esta chave?", fechar) {
    var livre by remember { mutableStateOf(true) }
    val endereco = rememberTextFieldState()
    Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
        Text("Não reconheci o formato (${chave.length} letras, começa com “${chave.take(4)}”). Escolha o serviço que eu tento mesmo assim.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
        for (s in Servico.TODOS + Servico.OUTROS) Opcao(s.nome, "", false) { escolher(s) }
        Text("Outro serviço compatível com OpenAI", Modifier.padding(top = 8.dp), Cores.branco, fontSize = 15.sp)
        OutlinedTextField(endereco, Modifier.fillMaxWidth(), label = { Text("Endereço, como https://api.exemplo.com/v1") }, lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine)
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Este serviço é grátis para mim", Modifier.weight(1f), Cores.branco, fontSize = 15.sp); Switch(livre, { livre = it }) }
        val informado = Servico.informado(endereco.text.toString(), livre)
        Button({ informado?.let(escolher) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), informado != null) { Text("Usar este endereço") }
    }
}
