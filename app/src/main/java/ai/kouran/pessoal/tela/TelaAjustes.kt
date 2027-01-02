package ai.kouran.pessoal.tela

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.BuildConfig
import ai.kouran.pessoal.Destino
import ai.kouran.pessoal.Guardado
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.voz.Falante
import ai.kouran.pessoal.voz.Leitura
import ai.kouran.pessoal.voz.SemSom
import ai.kouran.pessoal.voz.VozPossivel

@Composable
fun TelaAjustes(nome: String, guardarNome: (String) -> Unit, modelo: String, guardado: Guardado, falante: Falante, voltar: () -> Unit, ir: (Destino) -> Unit) {
    val campo = rememberTextFieldState(nome)
    var salvo by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Cabecalho("Configurações", voltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            Cartao("Seu perfil") {
                Text("Como o Khaoryn deve te chamar. O nome vai junto das perguntas para o modelo que responde.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                OutlinedTextField(campo, Modifier.fillMaxWidth(), label = { Text("Seu nome") }, lineLimits = TextFieldLineLimits.SingleLine, inputTransformation = InputTransformation.maxLength(40),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                Button({ guardarNome(campo.text.toString().trim()); salvo = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(if (salvo) "Nome guardado" else "Guardar nome") }
            }
            Secao("Aparência") {
                LinhaDeMenu(Icones.brilho, "Aparência e personalidade", "${Paleta.nome(guardado.tom, guardado.vivo)}, ${ai.kouran.pessoal.conversa.Personalidade.PRONTAS.firstOrNull { it.second == guardado.personalidade }?.first ?: "do seu jeito"}") { ir(Destino.PERSONALIZAR) }
                var parado by remember { mutableStateOf(guardado.nucleoParado) }
                Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Núcleo em movimento", color = Cores.branco, fontSize = 17.sp); Text("Não segue a opção “animações desligadas” do Android", color = Cores.suave, fontSize = 13.sp) }
                    Switch(!parado, { sim -> parado = !sim; guardado.nucleoParado = !sim; if (sim) guardado.quieto = false; Sinais.parado = !sim }, Modifier.semantics { contentDescription = "Núcleo em movimento" })
                }
            }
            Secao("Inteligência") {
                LinhaDeMenu(Icones.modelo, "Modelos de IA", modelo) { ir(Destino.MODELOS) }
                LinhaDeMenu(Icones.memoria, "Memória", "O que ele sabe sobre você") { ir(Destino.MEMORIA) }
                LinhaDeMenu(Icones.camadas, "Agentes e habilidades", "Especialistas e instruções prontas") { ir(Destino.AGENTES) }
            }
            Secao("Voz") {
                var aberta by remember { mutableStateOf(false) }
                LinhaDeMenu(Icones.som, "Leitura e velocidade", "Quando ele fala e com qual voz") { aberta = !aberta }
                if (aberta) Column(Modifier.padding(horizontal = 10.dp), Arrangement.spacedBy(12.dp)) { AjustesDaVoz(guardado, falante) }
                LinhaDeMenu(Icones.microfone, "Vozes naturais e escuta", "Baixar vozes e entender a fala sem internet") { ir(Destino.VOZES) }
            }
            Secao("No celular") {
                LinhaDeMenu(Icones.celular, "Fora do app", "Núcleo flutuante, widget e leitura de tela") { ir(Destino.FORA) }
                LinhaDeMenu(Icones.brilho, "Funções e botões", "Crie as suas, e tudo que se liga pela voz") { ir(Destino.FUNCOES) }
                LinhaDeMenu(Icones.sino, "Lembretes e rotinas", "O que ele faz na hora marcada") { ir(Destino.AGENDA) }
            }
            Secao("Segurança e sistema") {
                LinhaDeMenu(Icones.chave, "Proteção e cópia", "Tranca, cópia de segurança e apagar tudo") { ir(Destino.GUARDA) }
                LinhaDeMenu(Icones.grafico, "Este aparelho", "Medições e diagnóstico") { ir(Destino.APARELHO) }
            }
            Text("Khaoryn ${BuildConfig.VERSION_NAME}. Conversas e chaves ficam só neste celular.", color = Cores.suave, fontSize = 13.sp)
        }
    }
}

/** O nome do assunto fora do cartão, e dentro dele só as linhas. */
@Composable
private fun Secao(nome: String, conteudo: @Composable () -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    Text(nome, Modifier.padding(start = 6.dp).semantics { heading() }, Cores.violeta, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Cartao { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { conteudo() } }
}

@Composable
private fun AjustesDaVoz(guardado: Guardado, falante: Falante) {
    var leitura by remember { mutableStateOf(guardado.leitura) }
    var escolhida by remember { mutableStateOf(guardado.voz) }
    var velocidade by remember { mutableFloatStateOf(guardado.velocidade) }
    var vozes by remember { mutableStateOf<List<VozPossivel>?>(null) }
    var erro by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { try { vozes = falante.vozes() } catch (falha: SemSom) { erro = falha.message.orEmpty() } }
    Text("Ler as respostas em voz alta", color = Cores.suave, fontSize = 15.sp)
    Leitura.entries.forEach { l -> Opcao(l.nome, "", l == leitura) { leitura = l; guardado.leitura = l } }
    Text("Voz", color = Cores.suave, fontSize = 15.sp)
    vozes?.forEachIndexed { i, v -> Opcao(v.nome, "", v.id == escolhida || escolhida.isEmpty() && i == 0) { escolhida = v.id; guardado.voz = v.id; falante.ler(-2, "Olá! Eu sou o Khaoryn. Esta é a minha voz.") } }
    if (vozes?.isEmpty() == true) Text("Nenhuma voz em português instalada neste celular.", color = Cores.suave, fontSize = 14.sp)
    if (erro.isNotEmpty()) Text(erro, color = Cores.perigo, fontSize = 14.sp)
    Text("Velocidade", color = Cores.suave, fontSize = 15.sp)
    Slider(velocidade, { velocidade = it; guardado.velocidade = it }, valueRange = .7f..1.6f)
    Text("Ao perguntar por voz, a gravação vai para o serviço que transforma fala em texto (Groq, Gemini ou o do Android) e não fica guardada no app.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
}
