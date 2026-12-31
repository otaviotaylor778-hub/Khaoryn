package ai.kouran.pessoal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Servico
import ai.kouran.pessoal.conversa.Situacao
import ai.kouran.pessoal.tela.AcoesDaConversa
import ai.kouran.pessoal.tela.AcoesDoMenu
import ai.kouran.pessoal.tela.Cores
import ai.kouran.pessoal.tela.Menu
import ai.kouran.pessoal.tela.TelaAjustes
import ai.kouran.pessoal.tela.TelaAparelho
import ai.kouran.pessoal.tela.TelaInicio
import ai.kouran.pessoal.tela.TelaModelos
import ai.kouran.pessoal.tela.TemaKouran
import ai.kouran.pessoal.tela.Verificacao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class Destino { INICIO, MODELOS, AJUSTES, APARELHO, MEDICAO }

class TelaPrincipal : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContent { TemaKouran { App(application as Kouran) } }
    }

    @Composable
    private fun App(app: Kouran) {
        var destino by rememberSaveable { mutableStateOf(Destino.INICIO) }
        var nome by remember { mutableStateOf(app.guardado.nome) }
        val abriu = remember { app.modelos.abrir() }
        val menu = rememberDrawerState(DrawerValue.Closed)
        val linha = rememberCoroutineScope()
        val rascunho = rememberTextFieldState()
        val tela by app.cerebro.tela.collectAsState()
        val conversas by app.cerebro.conversas.collectAsState()
        val contas by app.modelos.contas.collectAsState()
        val fixado by app.modelos.fixado.collectAsState()
        val modelo = fixado.substringAfter('\n', "").substringAfterLast('/').ifEmpty { "Automático" }
        fun fecharMenu() { linha.launch { menu.close() } }
        BackHandler(destino != Destino.INICIO && destino != Destino.MEDICAO) { destino = if (destino == Destino.APARELHO) Destino.AJUSTES else Destino.INICIO }
        BackHandler(menu.isOpen) { fecharMenu() }
        Box(Modifier.fillMaxSize().background(Cores.ambiente)) {
            when (destino) {
                Destino.INICIO -> ModalNavigationDrawer({
                    Menu(nome, conversas, tela.conversa, AcoesDoMenu(::fecharMenu, { app.cerebro.nova(); fecharMenu() }, { app.cerebro.abrir(it); fecharMenu() }, app.cerebro::atualizarLista, { app.cerebro.fixar(it.id, !it.fixada) },
                        { c, titulo -> app.cerebro.renomear(c.id, titulo) }, { app.cerebro.apagar(it.id) }, { destino = it; fecharMenu() }))
                }, drawerState = menu, scrimColor = Cores.fundo.copy(alpha = .7f)) {
                    TelaInicio(tela, rascunho, modelo, contas.isNotEmpty(), AcoesDaConversa(
                        { if (contas.isEmpty()) { rascunho.edit { append(it) }; destino = Destino.MODELOS } else app.cerebro.enviar(it) }, app.cerebro::parar, app.cerebro::refazer, app.cerebro::corrigir, { app.cerebro.renomear(tela.conversa, it) },
                        app.cerebro::digitando, ::copiar, ::enviar, { linha.launch { menu.open() } }, { destino = Destino.MODELOS }, app.cerebro::nova))
                }
                Destino.MODELOS -> Modelos(app, abriu) { destino = Destino.INICIO }
                Destino.AJUSTES -> TelaAjustes(nome, { app.guardado.nome = it; nome = it }, modelo, { destino = Destino.INICIO }) { destino = it }
                Destino.APARELHO -> TelaAparelho(app.guardado, { destino = Destino.AJUSTES }, { Diagnostico.montar(this@TelaPrincipal, display) }, ::copiar, ::enviar, { Som.volumeDeMidia(this@TelaPrincipal) < .4f }) { destino = Destino.MEDICAO }
                Destino.MEDICAO -> Medicao(this@TelaPrincipal) { resultado -> resultado?.let { app.guardado.medicao = it }; destino = Destino.APARELHO }
            }
        }
    }

    @Composable
    private fun Modelos(app: Kouran, abriu: Boolean, voltar: () -> Unit) {
        val contas by app.modelos.contas.collectAsState()
        val fixado by app.modelos.fixado.collectAsState()
        val linha = rememberCoroutineScope()
        var verificacao by remember { mutableStateOf(Verificacao()) }
        fun ligar(servico: Servico, chave: String) {
            verificacao = Verificacao(servico.nome, rodando = true)
            linha.launch {
                val texto = try {
                    val conta = app.modelos.ligar(servico, chave) { feitos, total -> verificacao = verificacao.copy(feitos = feitos, total = total) }
                    val bons = conta.modelos.count { it.situacao == Situacao.FUNCIONA }
                    if (bons > 0) "${servico.nome}: $bons modelos grátis funcionam." else "${servico.nome}: a chave entrou, mas nenhum modelo grátis respondeu."
                } catch (parou: CancellationException) { throw parou
                } catch (falha: Falha) { "${servico.nome}: ${falha.motivo.explicacao}"
                } catch (erro: Exception) { "${servico.nome}: não consegui guardar a chave." }
                verificacao = Verificacao(texto = texto)
            }
        }
        TelaModelos(contas, fixado, verificacao, abriu, voltar, { chave ->
            val servico = Servico.pela(chave)
            if (servico == null) verificacao = Verificacao(texto = "Não reconheci esta chave. Aceito: " + Servico.TODOS.joinToString { it.nome } + ".") else ligar(servico, chave)
        }, { conta -> Servico.de(conta.servico)?.let { ligar(it, conta.chave) } }, { app.modelos.remover(it) }) { conta, m -> app.modelos.fixar(conta, m) }
    }

    private fun copiar(texto: String) = getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("KouranAI", texto))

    private fun enviar(texto: String) = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null))
}
