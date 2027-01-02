package ai.kouran.pessoal.tela

import ai.kouran.pessoal.Kouran
import ai.kouran.pessoal.conversa.Conta
import ai.kouran.pessoal.conversa.Escolha
import ai.kouran.pessoal.conversa.Modelo
import ai.kouran.pessoal.conversa.Ritmo
import ai.kouran.pessoal.conversa.Situacao
import ai.kouran.pessoal.conversa.custo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** O quanto ele pensa antes de responder. Vale a partir da próxima mensagem. */
@Composable
fun EscolherRitmo(app: Kouran) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    var ritmo by remember { mutableStateOf(app.guardado.ritmo) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Cores.cartaoAlto).padding(4.dp), Arrangement.spacedBy(4.dp)) {
        for (r in Ritmo.entries) Text(r.nome, Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(if (r == ritmo) Cores.roxo else Cores.cartaoAlto).clickable(role = Role.RadioButton) { ritmo = r; app.guardado.ritmo = r }
            .semantics { selected = r == ritmo; contentDescription = "Ritmo ${r.nome}" }.padding(vertical = 12.dp), Cores.branco, fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1)
    }
    Text(ritmo.detalhe, color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
}

/** Como um modelo está agora, em palavras. */
fun comoEsta(app: Kouran, conta: Conta, m: Modelo): String {
    val falta = app.modelos.descansa(conta, m)
    return (if (falta > 0) "Volta em " + (if (falta < 90_000) "${falta / 1_000 + 1} s" else if (falta < 5_400_000) "${falta / 60_000 + 1} min" else "${falta / 3_600_000 + 1} h") else if (m.situacao == Situacao.FUNCIONA) "Pronto" else m.situacao.nome) + m.custo(conta)
}

/** Sobe por cima da conversa: ritmo e modelo, sem sair dela. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EscolherModelo(app: Kouran, verTudo: () -> Unit, fechar: () -> Unit) {
    val contas by app.modelos.contas.collectAsState(); val fixado by app.modelos.fixado.collectAsState(); val locais by app.locais.andamento.collectAsState()
    val busca = rememberTextFieldState(); var pagos by remember { mutableStateOf(false) }
    ModalBottomSheet(fechar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Cores.cartao, contentColor = Cores.branco) {
        Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).padding(horizontal = 18.dp), Arrangement.spacedBy(12.dp)) {
            Text("Modelo e ritmo", Modifier.semantics { heading() }, Cores.branco, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            EscolherRitmo(app)
            OutlinedTextField(busca, Modifier.fillMaxWidth(), label = { Text("Buscar modelo") }, lineLimits = TextFieldLineLimits.SingleLine)
            val procurado = busca.text.toString().trim()
            val prontos = contas.flatMap { c -> c.modelos.filter { (it.situacao.serve || pagos && it.situacao == Situacao.PAGO) && (procurado.isEmpty() || it.id.contains(procurado, true) || c.nome.contains(procurado, true)) }.map { c to it } }
                .sortedWith(compareBy<Pair<Conta, Modelo>> { it.second.situacao.ordem }.thenByDescending { Escolha.qualidade(it.second.id) })
            LazyColumn(Modifier.weight(1f, false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (procurado.isEmpty()) item { Opcao("Automático", "O melhor para cada pedido, medido por provas", fixado.isEmpty()) { app.modelos.fixar(null, null); fechar() } }
                items(prontos, key = { it.first.servico + "\n" + it.second.id }) { (c, m) -> Opcao(m.nome, c.nome + " · " + comoEsta(app, c, m), fixado == c.servico + "\n" + m.id) { app.modelos.fixar(c, m); fechar() } }
                if (prontos.isEmpty()) item { Text(if (locais.values.any { it.pronto }) "Só os modelos do celular por enquanto." else "Nenhum modelo assim.", color = Cores.suave, fontSize = 15.sp) }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) { val cobram = contas.sumOf { c -> c.modelos.count { it.situacao == Situacao.PAGO } }; Column(Modifier.weight(1f)) { Text("${prontos.count { it.second.situacao != Situacao.PAGO }} de graça", color = Cores.suave, fontSize = 13.sp); if (cobram > 0) Text(if (pagos) "Esconder os pagos" else "Mostrar os $cobram pagos", Modifier.clickable(role = Role.Button) { pagos = !pagos }, Cores.lavanda, fontSize = 13.sp) }; TextButton({ fechar(); verTudo() }) { Text("Chaves e todos os modelos", color = Cores.lavanda) } }
        }
    }
}
