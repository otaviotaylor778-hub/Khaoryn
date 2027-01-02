package ai.kouran.pessoal.tela

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.kouran.pessoal.Destino
import ai.kouran.pessoal.R
import ai.kouran.pessoal.conversa.Conversa
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

class AcoesDoMenu(
    val fechar: () -> Unit, val nova: () -> Unit, val abrir: (Long) -> Unit, val buscar: (String) -> Unit, val fixar: (Conversa) -> Unit, val renomear: (Conversa, String) -> Unit,
    val apagar: (Conversa) -> Unit, val ir: (Destino) -> Unit,
)

/** As conversas em blocos de tempo, com as fixadas na frente. Bloco vazio não aparece. */
fun porTempo(conversas: List<Conversa>, hoje: java.time.LocalDate, zona: java.time.ZoneId): List<Pair<String, List<Conversa>>> {
    fun nome(c: Conversa): String { if (c.fixada) return "Fixadas"
        val dias = java.time.temporal.ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(c.quando).atZone(zona).toLocalDate(), hoje)
        return if (dias <= 0) "Hoje" else if (dias == 1L) "Ontem" else if (dias <= 7) "Últimos 7 dias" else if (dias <= 30) "Últimos 30 dias" else "Mais antigas" }
    val blocos = conversas.groupBy(::nome)
    return listOf("Fixadas", "Hoje", "Ontem", "Últimos 7 dias", "Últimos 30 dias", "Mais antigas").mapNotNull { n -> blocos[n]?.let { n to it } }
}

@Composable
fun Menu(nome: String, conversas: List<Conversa>, atual: Long, acoes: AcoesDoMenu) {
    val busca = rememberTextFieldState()
    var apagando by remember { mutableStateOf<Conversa?>(null) }
    var renomeando by remember { mutableStateOf<Conversa?>(null) }
    LaunchedEffect(Unit) { snapshotFlow { busca.text.toString() }.collectLatest { delay(200); acoes.buscar(it) } }
    val grupos = remember(conversas) { porTempo(conversas, java.time.LocalDate.now(), java.time.ZoneId.systemDefault()) }
    Column(Modifier.fillMaxHeight().fillMaxWidth(.88f).background(Cores.ambiente).safeDrawingPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Image(painterResource(R.drawable.singularidade), null, Modifier.size(52.dp))
            Text(marca(), Modifier.weight(1f), Cores.branco, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
            BotaoRedondo(Icones.fechar, "Fechar menu", aoTocar = acoes.fechar)
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Cores.aceso).border(1.dp, Cores.lavanda, RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = acoes.nova).heightIn(min = 54.dp).padding(horizontal = 18.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Icon(Icones.lapis, null, Modifier.size(21.dp), Cores.branco); Text("Nova conversa", color = Cores.branco, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        }
        OutlinedTextField(busca, Modifier.fillMaxWidth().padding(vertical = 10.dp), placeholder = { Text("Buscar conversas…", color = Cores.suave) }, leadingIcon = { Icon(Icones.busca, null, Modifier.size(20.dp), Cores.suave) },
            shape = RoundedCornerShape(16.dp), lineLimits = TextFieldLineLimits.SingleLine)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Com a busca em uso, só o que foi encontrado interessa.
        if (busca.text.isBlank()) {
            item { LinhaDeMenu(Icones.brilho, "Agentes e habilidades") { acoes.ir(Destino.AGENTES) } }
            item { LinhaDeMenu(Icones.brilho, "Funções e botões") { acoes.ir(Destino.FUNCOES) } }
            item { LinhaDeMenu(Icones.sino, "Lembretes e rotinas") { acoes.ir(Destino.AGENDA) } }
            item { LinhaDeMenu(Icones.modelo, "Modelos de IA") { acoes.ir(Destino.MODELOS) } }
        }
        if (conversas.isEmpty()) item { Text(if (busca.text.isBlank()) "Suas conversas aparecem aqui." else "Nada encontrado.", Modifier.padding(6.dp), Cores.suave, fontSize = 15.sp) }
        for ((quando, delas) in grupos) {
        item(key = quando) { Text(quando, Modifier.padding(start = 6.dp, top = 14.dp, bottom = 2.dp).semantics { heading() }, Cores.violeta, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
        items(delas, key = { it.id }) { c ->
            var opcoes by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (c.id == atual) Cores.cartaoAlto else androidx.compose.ui.graphics.Color.Transparent).clickable(role = Role.Button) { acoes.abrir(c.id) }.heightIn(min = 50.dp).padding(start = 10.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Icon(Icones.conversa, null, Modifier.size(19.dp), Cores.lavanda)
                Text(c.titulo, Modifier.weight(1f), Cores.branco, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (c.fixada) Icon(Icones.brilho, "Fixada", Modifier.size(14.dp), Cores.violeta)
                Box {
                    BotaoSolto(Icones.pontos, "Opções de ${c.titulo}") { opcoes = true }
                    DropdownMenu(opcoes, { opcoes = false }, containerColor = Cores.cartaoAlto) {
                        DropdownMenuItem({ Text(if (c.fixada) "Desafixar" else "Fixar", color = Cores.branco) }, { opcoes = false; acoes.fixar(c) })
                        DropdownMenuItem({ Text("Renomear", color = Cores.branco) }, { opcoes = false; renomeando = c })
                        DropdownMenuItem({ Text("Apagar", color = Cores.perigo) }, { opcoes = false; apagando = c })
                    }
                }
            }
        }
        }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(18.dp)).background(Cores.vidro).border(1.dp, Cores.borda, RoundedCornerShape(18.dp)).clickable(role = Role.Button) { acoes.ir(Destino.AJUSTES) }.padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(Cores.cartaoAlto), Alignment.Center) { Icon(Icones.pessoa, null, Modifier.size(22.dp), Cores.lavanda) }
            Column(Modifier.weight(1f)) {
                Text(nome.ifBlank { "Seu perfil" }, color = Cores.branco, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Configurações", color = Cores.suave, fontSize = 13.sp)
            }
            Icon(Icones.ajustes, null, Modifier.size(20.dp), Cores.suave)
        }
    }
    apagando?.let { c -> Confirmar("Apagar conversa?", "“${c.titulo}” será apagada deste celular. Não dá para desfazer.", "Apagar", { apagando = null }) { acoes.apagar(c) } }
    renomeando?.let { c -> PedirTexto("Renomear conversa", c.titulo, "Salvar", 1, { renomeando = null }) { acoes.renomear(c, it) } }
}

@Composable
fun Quadro(aoTocar: () -> Unit, conteudo: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Cores.vidro).border(1.dp, Cores.borda, RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = aoTocar).padding(14.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically, conteudo,
)

@Composable
fun LinhaDeMenu(icone: ImageVector, nome: String, detalhe: String = "", aoTocar: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = aoTocar).heightIn(min = 54.dp).padding(horizontal = 10.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
    Icon(icone, null, Modifier.size(23.dp), Cores.lavanda)
    Column(Modifier.weight(1f)) { Text(nome, color = Cores.branco, fontSize = 17.sp); if (detalhe.isNotEmpty()) Text(detalhe, color = Cores.suave, fontSize = 13.sp) }
    Icon(Icones.seta, null, Modifier.size(18.dp), Cores.suave)
}
