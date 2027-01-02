package ai.kouran.pessoal.tela

import ai.kouran.pessoal.Kouran
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** O modelo que vai responder a cada tipo de pedido, e de onde saiu essa escolha. */
@Composable
fun QuemFazOQue(app: Kouran) {
    val contas by app.modelos.contas.collectAsState(); val fichas by app.modelos.fichas.collectAsState(); val fixado by app.modelos.fixado.collectAsState(); val v by app.varredura.estado.collectAsState()
    val melhores = remember(contas, fichas, fixado) { app.modelos.melhores() }; val (emDia, total) = remember(contas, fichas) { app.modelos.progresso() }
    Cartao("Quem faz o quê") {
        if (fixado.isNotEmpty()) Text("Você escolheu um modelo fixo, então ele faz tudo. Toque em Automático para eu voltar a escolher.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
        for ((funcao, quem) in melhores) {
            val nota = fichas[quem.first.servico + "\n" + quem.second.id]?.nota(funcao)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(funcao.nome, color = Cores.suave, fontSize = 13.sp); Text(quem.second.nome, color = Cores.branco, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Text(if (nota == null) "sem prova" else "$nota de 100", color = if (nota == null) Cores.suave else Cores.lavanda, fontSize = 14.sp)
            }
        }
        if (v.rodando && v.total > 0) { LinearProgressIndicator({ v.feitos.toFloat() / v.total }, Modifier.fillMaxWidth()); Text("Examinando ${v.modelo}: ${v.feitos} de ${v.total}", color = Cores.suave, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        else Text("$emDia de $total modelos com prova em dia." + if (emDia < total) " Os outros continuam nas próximas varreduras, para não gastar o seu limite grátis de um dia." else "", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
        if (v.aviso.isNotEmpty() && !v.rodando) Text(v.aviso, color = Cores.perigo, fontSize = 13.sp)
        Button({ app.varredura.comecar(tudo = true) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), !v.rodando) { Text(if (v.rodando) "Examinando…" else "Examinar todos agora") }
        Text("Cada modelo faz uma prova por tipo de trabalho, e quem acerta tudo faz uma segunda, mais difícil. Todas têm resposta conhecida. Varro sozinho quando entra uma chave, quando você abre o app e uma vez por dia. Nada seu vai nas provas, e quando você pede para refazer uma resposta, quem respondeu perde pontos.", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** De onde vêm as pesquisas. */
@Composable
fun CartaoDaBusca(app: Kouran) {
    val chave by app.modelos.busca.collectAsState()
    Cartao("Pesquisa na internet") {
        Text(if (chave.isEmpty()) "Usando o modo aberto do Tavily, que é limitado. Com a sua chave grátis (app.tavily.com, sem cartão) são 1.000 buscas por mês: cole em Adicionar chave." else "Tavily ligado com a sua chave. Uma pesquisa completa gasta de 3 a 4 buscas das 1.000 do mês.", color = Cores.suave, fontSize = 15.sp, lineHeight = 21.sp)
        if (chave.isNotEmpty()) androidx.compose.material3.TextButton({ app.modelos.ligarBusca("") }) { Text("Remover a chave do Tavily", color = Cores.perigo, maxLines = 1) }
    }
}
