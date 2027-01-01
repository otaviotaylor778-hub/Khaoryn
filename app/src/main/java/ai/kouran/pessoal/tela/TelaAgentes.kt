package ai.kouran.pessoal.tela

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.conversa.Ajudante
import ai.kouran.pessoal.conversa.Ajudantes
import ai.kouran.pessoal.conversa.Cerebro
import ai.kouran.pessoal.conversa.Papel
import kotlinx.coroutines.launch
import java.io.IOException

/** Agentes e habilidades: criar, trazer de um arquivo .md, editar, ligar, compartilhar e apagar. */
@Composable
fun TelaAgentes(todos: List<Ajudante>, cerebro: Cerebro, compartilhar: (String) -> Unit, voltar: () -> Unit, conversar: (Ajudante) -> Unit) {
    var editando by remember { mutableStateOf<Ajudante?>(null) }
    var apagando by remember { mutableStateOf<Ajudante?>(null) }
    var problema by remember { mutableStateOf("") }
    var trazendo by remember { mutableStateOf(Papel.HABILIDADE) }
    val linha = rememberCoroutineScope()
    val arquivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) linha.launch { problema = try { val a = cerebro.lerAjudante(uri, trazendo); if (a == null) "Este arquivo não tem instruções." else { editando = a; "" } } catch (falha: IOException) { falha.message ?: "Não consegui ler o arquivo." } }
    }
    // Um arquivo de fora só vale depois que o dono vê o conteúdo e toca em Guardar.
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as ai.kouran.pessoal.Kouran; val naConversa by app.cerebro.tela.collectAsState()
    var montando by remember { mutableStateOf<Ajudante?>(null) }
    montando?.let { a -> TelaNucleo(app, a.id, a.nome) { montando = null }; return }
    editando?.let { a -> Editar(a, { editando = null }) { cerebro.guardarAjudante(it); editando = null }; return }
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho("Agentes e habilidades", voltar)
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (problema.isNotEmpty()) item { Text(problema, Modifier.alvo(ALVO_ERRO), color = Cores.perigo, fontSize = 15.sp) }
            for (papel in Papel.entries) {
                val agente = papel == Papel.AGENTE
                item(papel.name) {
                    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        Text(if (agente) "Agentes" else "Habilidades", color = Cores.branco, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (agente) "Cada um tem corpo, jeito e função próprios. Chame quantos quiser para a mesma conversa: “chame o Planejador e o Professor”. Para falar com um só, diga o nome dele." else "Uma habilidade entra sozinha quando o assunto combina. Para chamar direto, comece a mensagem com /nome.", color = Cores.suave, fontSize = 14.sp, lineHeight = 20.sp)
                        Row { TextButton({ editando = Ajudante(0, papel, "", "", "") }) { Text(if (agente) "Criar agente" else "Criar habilidade", color = Cores.lavanda) }; TextButton({ trazendo = papel; arquivo.launch(arrayOf("*/*")) }) { Text("Trazer .md", color = Cores.lavanda) } }
                    }
                }
                items(todos.filter { it.papel == papel }, key = { it.id }) { a ->
                    Cartao {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (agente) NucleoDoDono(app, a.id, ai.kouran.pessoal.nucleo.Estado.REPOUSO, Modifier.padding(end = 10.dp).size(92.dp))
                            Column(Modifier.weight(1f)) { Text(a.nome, color = Cores.branco, fontSize = 17.sp, fontWeight = FontWeight.Medium); if (a.descricao.isNotEmpty()) Text(a.descricao, color = Cores.suave, fontSize = 14.sp, lineHeight = 19.sp) }
                            if (!agente) Switch(a.ligada, { cerebro.guardarAjudante(a.copy(ligada = it)) }, Modifier.semantics { contentDescription = "Usar ${a.nome}" })
                        }
                        androidx.compose.foundation.layout.FlowRow {
                            if (agente) TextButton({ montando = a }) { Text("Personalizar", color = Cores.lavanda) }
                            if (agente) TextButton({ conversar(a) }) { Text("Conversar", color = Cores.lavanda) }
                            if (agente && naConversa.conversa != 0L) TextButton({ app.cerebro.turma(a.id, a.id !in naConversa.presentes) }) { Text(if (a.id in naConversa.presentes) "Tirar da conversa" else "Pôr na conversa atual", color = Cores.lavanda) }
                            if (a.deFabrica) TextButton({ editando = a.copy(id = 0, nome = a.nome + " (meu)") }) { Text("Copiar e mudar", color = Cores.lavanda) }
                            else {
                                TextButton({ editando = a }) { Text("Editar", color = Cores.lavanda) }
                                BotaoSolto(Icones.compartilhar, "Compartilhar ${a.nome}") { compartilhar(Ajudantes.escrever(a)) }
                                BotaoSolto(Icones.lixo, "Apagar ${a.nome}") { apagando = a }
                            }
                        }
                    }
                }
            }
            item { Text("", Modifier.padding(8.dp)) }
        }
    }
    apagando?.let { a -> Confirmar("Apagar “${a.nome}”?", "As instruções saem do celular. As conversas continuam.", "Apagar", { apagando = null }) { cerebro.apagarAjudante(a.id); app.formas.esquecer(a.id) } }
}

@Composable
private fun Editar(a: Ajudante, voltar: () -> Unit, guardar: (Ajudante) -> Unit) {
    androidx.activity.compose.BackHandler(onBack = voltar)
    val nome = rememberTextFieldState(a.nome); val descricao = rememberTextFieldState(a.descricao); val instrucoes = rememberTextFieldState(a.instrucoes)
    val agente = a.papel == Papel.AGENTE
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho(if (a.id > 0) "Editar" else if (agente) "Novo agente" else "Nova habilidade", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(nome, Modifier.fillMaxWidth(), label = { Text("Nome") }, lineLimits = TextFieldLineLimits.SingleLine, inputTransformation = InputTransformation.maxLength(60))
            OutlinedTextField(descricao, Modifier.fillMaxWidth(), label = { Text(if (agente) "O que ele faz" else "Quando usar") }, lineLimits = TextFieldLineLimits.MultiLine(1, 4), inputTransformation = InputTransformation.maxLength(300))
            OutlinedTextField(instrucoes, Modifier.fillMaxWidth(), label = { Text("Instruções") }, lineLimits = TextFieldLineLimits.MultiLine(6, 18), inputTransformation = InputTransformation.maxLength(24_000))
        }
        Button({ guardar(a.copy(nome = nome.text.toString().trim(), descricao = descricao.text.toString().trim(), instrucoes = instrucoes.text.toString().trim())) }, Modifier.fillMaxWidth().padding(16.dp, 8.dp).heightIn(min = 52.dp),
            nome.text.isNotBlank() && instrucoes.text.length >= 10) { Text("Guardar") }
    }
}
