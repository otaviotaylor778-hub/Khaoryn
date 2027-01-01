package ai.kouran.pessoal.tela

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** A janela de confirmação do app. Só aparece antes de apagar, gastar ou falar com alguém. */
@Composable
fun Confirmar(titulo: String, texto: String, sim: String, fechar: () -> Unit, aoConfirmar: () -> Unit) = Janela(titulo, fechar) {
    Text(texto, color = Cores.suave, fontSize = 16.sp, lineHeight = 23.sp)
    Botoes(sim, true, fechar) { fechar(); aoConfirmar() }
}

/** Uma ação pedida em conversa que só acontece com o sim do dono. */
@Composable
fun Confirmacao(texto: String, responder: (Boolean) -> Unit) = Janela("Posso fazer isso?", { responder(false) }) {
    Text(texto, color = Cores.branco, fontSize = 17.sp, lineHeight = 24.sp)
    Botoes("Pode", false, { responder(false) }) { responder(true) }
}

/** Um resultado que precisa ser visto, mesmo com o teclado aberto. {@code tecnico} ajuda a descobrir a causa. */
@Composable
fun Recado(titulo: String, texto: String, tecnico: String, fechar: () -> Unit) = Janela(titulo, fechar) {
    Text(texto, color = Cores.branco, fontSize = 16.sp, lineHeight = 23.sp)
    if (tecnico.isNotEmpty()) Text("Detalhe: $tecnico", color = Cores.suave, fontSize = 13.sp, lineHeight = 18.sp)
    Button(fechar, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Entendi") }
}

@Composable
fun PedirTexto(titulo: String, inicial: String, sim: String, linhas: Int, fechar: () -> Unit, aoConfirmar: (String) -> Unit) = Janela(titulo, fechar) {
    val campo = rememberTextFieldState(inicial)
    OutlinedTextField(campo, Modifier.fillMaxWidth(), lineLimits = if (linhas == 1) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(2, linhas),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    Botoes(sim, false, fechar) { val texto = campo.text.toString(); if (texto.isNotBlank()) { fechar(); aoConfirmar(texto) } }
}

@Composable
fun Janela(titulo: String, fechar: () -> Unit, conteudo: @Composable () -> Unit) = Dialog(fechar) {
    val forma = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(forma).background(Cores.vidro).border(1.dp, Cores.roxo, forma).padding(22.dp), Arrangement.spacedBy(16.dp)) {
        Text(titulo, color = Cores.branco, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        conteudo()
    }
}

@Composable
private fun Botoes(sim: String, perigo: Boolean, fechar: () -> Unit, aoConfirmar: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    OutlinedButton(fechar, Modifier.weight(1f).heightIn(min = 50.dp)) { Text("Cancelar", color = Cores.branco) }
    Button(aoConfirmar, Modifier.weight(1f).heightIn(min = 50.dp), colors = if (perigo) ButtonDefaults.buttonColors(Cores.perigo, Cores.fundo) else ButtonDefaults.buttonColors()) { Text(sim) }
}

/** Botão só com o ícone, sem fundo, para ações pequenas. */
@Composable
fun BotaoSolto(icone: ImageVector, nome: String, ligado: Boolean = true, aoTocar: () -> Unit) =
    Box(Modifier.size(44.dp).alpha(if (ligado) 1f else .4f).clip(CircleShape).clickable(ligado, onClickLabel = nome, role = Role.Button, onClick = aoTocar), Alignment.Center) {
        Icon(icone, nome, Modifier.size(19.dp), tint = Cores.suave)
    }
