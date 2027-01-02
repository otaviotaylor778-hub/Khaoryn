package ai.kouran.pessoal.tela

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.acao.Chave
import ai.kouran.pessoal.acao.Gatilho
import ai.kouran.pessoal.acao.Regra
import ai.kouran.pessoal.acao.Regras
import ai.kouran.pessoal.fora.Chaves
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** As funções e os botões dele: o dono cria, edita, liga, desliga, testa e apaga. Também mostra tudo que se liga e desliga pela voz. */
@Composable
fun TelaFuncoes(app: Kouran, voltar: () -> Unit) {
    val regras by app.guardado.regrasAgora.collectAsState()
    // Null fechado; um par com a regra antiga, ou com nenhuma, quando é nova.
    var editando by remember { mutableStateOf<Pair<Regra?, Boolean>?>(null) }
    BackHandler { if (editando != null) editando = null else voltar() }
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Cabecalho(if (editando == null) "Funções dele" else if (editando?.first == null) "Nova função" else "Editar função", { if (editando != null) editando = null else voltar() })
        editando?.let { (velha, _) -> Editor(app, velha) { editando = null }; return@Column }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp)) {
            Cartao {
                Text("Escolha quando acontece e escreva, com as suas palavras, o que ele faz. Vale qualquer coisa que você pediria na conversa. Também dá para criar falando: “crie um botão pra…”.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                Button({ editando = null to true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Criar função") }
            }
            for (r in regras.orEmpty()) Cartao {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable(onClickLabel = "Editar") { editando = r to true }) { Text(r.nome, color = Cores.branco, fontSize = 17.sp); Text(r.quando.replaceFirstChar { it.uppercase() }, color = Cores.lavanda, fontSize = 14.sp) }
                    Switch(r.ligada, { sim -> app.guardado.regras = app.guardado.regras.map { if (it == r) it.copy(ligada = sim) else it } }, Modifier.semantics { contentDescription = "Função ${r.nome}" })
                }
                Text(r.fazer, color = Cores.suave, fontSize = 15.sp, lineHeight = 20.sp)
                Row { TextButton({ app.executar(r) }) { Text("Testar", color = Cores.lavanda) }; TextButton({ editando = r to true }) { Text("Editar", color = Cores.lavanda) }; TextButton({ app.guardado.regras = app.guardado.regras - r }) { Text("Apagar", color = Cores.perigo) } }
            }
            Cartao("Ligar e desligar, aqui ou pela voz") {
                Text("Diga “Khaoryn, desative o balão” ou “ligue a memória”.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
                for (c in Chave.entries) {
                    var ligada by remember { mutableStateOf(Chaves.ler(app, c)) }; var dito by remember { mutableStateOf("") }
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(c.nome, color = Cores.branco, fontSize = 16.sp); Text(dito.ifEmpty { c.detalhe }, color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp) }
                        Switch(ligada, { sim -> val r = Chaves.por(app, c, sim); ligada = Chaves.ler(app, c); dito = if (r.length > 50) r else "" }, Modifier.semantics { contentDescription = c.nome })
                    }
                }
            }
        }
    }
}

@Composable
private fun Editor(app: Kouran, velha: Regra?, fim: () -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp)) {
    val nome = rememberTextFieldState(velha?.nome.orEmpty()); val alvo = rememberTextFieldState(velha?.alvo.orEmpty()); val fazer = rememberTextFieldState(velha?.fazer.orEmpty())
    var gatilho by remember { mutableStateOf(velha?.gatilho ?: Gatilho.BOTAO) }; var falta by remember { mutableStateOf("") }
    Cartao("Quando") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (g in Gatilho.entries) { val forma = RoundedCornerShape(16.dp); val esta = g == gatilho
                Text(g.nome.replaceFirstChar { it.uppercase() }, Modifier.clip(forma).background(if (esta) Cores.roxo else Cores.cartaoAlto).border(1.dp, if (esta) Cores.violeta else Cores.borda, forma).clickable(role = Role.RadioButton) { gatilho = g }.semantics { selected = esta }.padding(14.dp, 11.dp), Cores.branco, fontSize = 15.sp) }
        }
        if (gatilho.pede.isNotEmpty()) OutlinedTextField(alvo, Modifier.fillMaxWidth(), label = { Text(gatilho.pede) }, lineLimits = TextFieldLineLimits.SingleLine, inputTransformation = InputTransformation.maxLength(60))
    }
    Cartao("O que ele faz") {
        OutlinedTextField(fazer, Modifier.fillMaxWidth(), label = { Text("Diga como se pedisse a ele") }, placeholder = { Text("Ex.: volte ao formato do Game Turbo. Ou: abra o YouTube e pesquise lo-fi.", color = Cores.suave) }, lineLimits = TextFieldLineLimits.MultiLine(3, 12), inputTransformation = InputTransformation.maxLength(4_000))
        OutlinedTextField(nome, Modifier.fillMaxWidth(), label = { Text("Nome (opcional)") }, lineLimits = TextFieldLineLimits.SingleLine, inputTransformation = InputTransformation.maxLength(28))
        if (falta.isNotEmpty()) Text(falta, color = Cores.perigo, fontSize = 15.sp)
        Button({
            val f = fazer.text.toString().trim(); val a = Regras.alvo(alvo.text.toString())
            falta = if (f.length < 3) "Escreva o que ele deve fazer." else if (gatilho.pede.isNotEmpty() && a.isEmpty()) "Falta preencher: ${gatilho.pede.lowercase()}." else ""
            if (falta.isEmpty()) { app.guardado.regras = Regras.com(app.guardado.regras.filter { it != velha }, Regra(nome.text.toString().trim().ifEmpty { Regras.nomear(f) }, gatilho, if (gatilho.pede.isEmpty()) "" else a, f, velha?.ligada ?: true)); fim() }
        }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Guardar função") }
    }
}
