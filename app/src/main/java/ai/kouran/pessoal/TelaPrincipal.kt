package ai.kouran.pessoal

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import ai.kouran.pessoal.anexo.Anexo
import ai.kouran.pessoal.anexo.NaoAbriu
import ai.kouran.pessoal.conversa.Falha
import ai.kouran.pessoal.conversa.Motivo
import ai.kouran.pessoal.fora.NucleoFlutuante
import ai.kouran.pessoal.conversa.Servico
import ai.kouran.pessoal.conversa.Situacao
import ai.kouran.pessoal.tela.EscolherModelo
import ai.kouran.pessoal.tela.AcoesDaConversa
import ai.kouran.pessoal.tela.AcoesDaImagem
import ai.kouran.pessoal.tela.AcoesDoMenu
import ai.kouran.pessoal.tela.Cores
import ai.kouran.pessoal.tela.Menu
import ai.kouran.pessoal.tela.ModelosNoCelular
import ai.kouran.pessoal.tela.Origem
import ai.kouran.pessoal.tela.Confirmacao
import ai.kouran.pessoal.tela.TelaAgenda
import ai.kouran.pessoal.tela.TelaAgentes
import ai.kouran.pessoal.tela.TelaAjustes
import ai.kouran.pessoal.tela.TelaAparelho
import ai.kouran.pessoal.tela.TelaChamada
import ai.kouran.pessoal.tela.TelaFora
import ai.kouran.pessoal.tela.TelaGuarda
import ai.kouran.pessoal.tela.TelaInicio
import ai.kouran.pessoal.tela.CartaoDaBusca
import ai.kouran.pessoal.tela.QuemFazOQue
import ai.kouran.pessoal.tela.TelaMemoria
import ai.kouran.pessoal.tela.TelaModelos
import ai.kouran.pessoal.tela.TelaTrancada
import ai.kouran.pessoal.nucleo.Sinais
import ai.kouran.pessoal.tela.Turma
import ai.kouran.pessoal.tela.TelaPersonalizar
import ai.kouran.pessoal.tela.TelaVozes
import ai.kouran.pessoal.tela.TemaKouran
import ai.kouran.pessoal.tela.Verificacao
import ai.kouran.pessoal.voz.Fase
import ai.kouran.pessoal.voz.Leitura
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ai.kouran.pessoal.fora.Escuta
import ai.kouran.pessoal.fora.Ouvindo
import ai.kouran.pessoal.nucleo.Estado
import ai.kouran.pessoal.fora.Olho
import ai.kouran.pessoal.tela.TelaEnsinar
import java.io.IOException
import java.lang.ref.WeakReference

enum class Destino { INICIO, MODELOS, AJUSTES, APARELHO, MEDICAO, CHAMADA, MEMORIA, AGENTES, AGENDA, FORA, GUARDA, VOZES, PERSONALIZAR, ENSINAR }

open class TelaPrincipal : ComponentActivity() {
    /** Verdadeiro quando o app aparece como uma folha por cima de outro. */
    protected open val folha get() = false
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        // Chaves e senhas daqui não são logins: o preenchimento automático do Google não precisa ver nem guardar.
        window.decorView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        receber(intent)
        setContent {
            TemaKouran {
                val porta = (application as Kouran).porta
                if (porta.fechada) { TelaTrancada(porta.aviso) { porta.abrir(this) }; LaunchedEffect(Unit) { porta.abrir(this@TelaPrincipal) } } else if (!folha) App(application as Kouran) else Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Fechar") { finish() })
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.78f).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).border(1.dp, Cores.roxo, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))) { App(application as Kouran) }
                }
            }
        }
        NucleoFlutuante.ligar(this); Escuta.ligar(this)
        // Depois que o dono já teve tempo de falar: a varredura nunca disputa a primeira resposta.
        (application as Kouran).varredura.comecar(espera = 25_000)
    }

    /** Conversa pedida por uma notificação. */
    private var pedidoDeFora by mutableStateOf<Long?>(null)
    private fun receber(i: Intent?) {
        // Volta de um trabalho na tela: segue na mesma conversa.
        if (i?.getBooleanExtra("seguir", false) == true) { i.removeExtra("seguir"); saiu = 0 }
        i?.getLongExtra("conversa", 0)?.takeIf { it > 0 }?.let { pedidoDeFora = it }; i?.removeExtra("conversa")
        // Estas telas são públicas, como toda tela inicial. Uma ação pronta só vale se saiu do próprio app.
        val meu = i?.getStringExtra("passe") == (application as Kouran).guardado.passe; i?.removeExtra("passe")
        i?.getStringExtra("acao")?.takeIf { it.isNotEmpty() && meu }?.let { acaoDeFora = it }; i?.removeExtra("acao")
        i?.getStringExtra("destino")?.takeIf { meu }?.let { d -> destinoDeFora = Destino.entries.firstOrNull { it.name == d && it !in listOf(Destino.CHAMADA, Destino.MEDICAO) } }; i?.removeExtra("destino")
        // Texto ou arquivo compartilhado por outro app.
        if (i?.action == Intent.ACTION_SEND || i?.action == Intent.ACTION_SEND_MULTIPLE || i?.action == Intent.ACTION_PROCESS_TEXT) {
            textoDeFora = (i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) ?: i.getCharSequenceExtra(Intent.EXTRA_TEXT))?.toString()?.take(20_000)
            arquivosDeFora = if (i.action == Intent.ACTION_SEND_MULTIPLE) IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java).orEmpty().take(6) else listOfNotNull(IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java))
            // Nenhum app pode pedir que eu abra os meus próprios arquivos guardados.
            arquivosDeFora = arquivosDeFora.filter { it.scheme == "content" && it.authority?.startsWith(packageName) != true }
            i.action = null
        }
    }
    private var acaoDeFora by mutableStateOf("")
    /** Uma tela pedida pela janela flutuante ou por um aviso. */
    private var destinoDeFora by mutableStateOf<Destino?>(null)
    private var textoDeFora by mutableStateOf<String?>(null)
    private var arquivosDeFora by mutableStateOf<List<Uri>>(emptyList())
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); receber(intent) }

    @Composable
    private fun App(app: Kouran) {
        var destino by rememberSaveable { mutableStateOf(Destino.INICIO) }
        // Quem entrou pelas configurações volta para elas; quem entrou pelo menu volta para a conversa.
        var deAjustes by rememberSaveable { mutableStateOf(false) }
        fun sair() { destino = if (deAjustes) Destino.AJUSTES else Destino.INICIO; deAjustes = false }
        var nome by remember { mutableStateOf(app.guardado.nome) }
        val abriu = remember { app.modelos.abrir() }
        val menu = rememberDrawerState(DrawerValue.Closed)
        val linha = rememberCoroutineScope()
        val rascunho = rememberTextFieldState()
        val tela by app.cerebro.tela.collectAsState()
        val conversas by app.cerebro.conversas.collectAsState()
        val ajudantes by app.cerebro.ajudantes.collectAsState()
        val marcados by app.agenda.marcados.collectAsState()
        LaunchedEffect(pedidoDeFora) { pedidoDeFora?.let { app.cerebro.abrir(it); destino = Destino.INICIO; pedidoDeFora = null } }
        val lembrancas by app.cerebro.lembrancas.collectAsState()
        val contas by app.modelos.contas.collectAsState()
        val fixado by app.modelos.fixado.collectAsState()
        val voz by app.voz.estado.collectAsState()
        val lendo by app.voz.falante.falando.collectAsState()
        val avisoDaFala by app.voz.falante.aviso.collectAsState()
        val chamada by app.chamada.estado.collectAsState()
        val frase by app.falante.frase.collectAsState()
        var querLigar by rememberSaveable { mutableStateOf(false) }
        fun falar(ligar: Boolean) { if (ligar) { app.voz.cancelar(); app.voz.calar(); app.cerebro.novaLigacao(); app.chamada.ligar(); destino = Destino.CHAMADA } else app.voz.ouvir() }
        val pedirMicrofone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { deu ->
            if (deu) falar(querLigar) else startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
        LaunchedEffect(avisoDaFala) { if (avisoDaFala.isNotEmpty()) Toast.makeText(this@TelaPrincipal, avisoDaFala, Toast.LENGTH_LONG).show() }
        val anexos = remember { mutableStateListOf<Anexo>() }
        fun dizer(texto: String) = Toast.makeText(this@TelaPrincipal, texto, Toast.LENGTH_LONG).show()
        fun juntar(uris: List<Uri>) { linha.launch { for (uri in uris) try { anexos += app.cerebro.anexar(uri) } catch (falha: IOException) { dizer((falha as? NaoAbriu)?.message ?: "Não consegui abrir o arquivo.") } catch (_: SecurityException) { dizer("O Android não deixou abrir este arquivo.") } } }
        val fotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { juntar(it) }
        val arquivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { uri -> juntar(listOf(uri)) } }
        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tirou -> if (tirou) juntar(listOf(app.gaveta.daCamera())) }
        val imagem = AcoesDaImagem(app.gaveta, { a -> linha.launch { dizer(withContext(Dispatchers.IO) { try { app.gaveta.salvarNaGaleria(a); "Salva na galeria, na pasta Khaoryn." } catch (_: IOException) { "Não consegui salvar a imagem." } }) } },
            { a -> startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, app.gaveta.endereco(a)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)) },
            { link -> try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) } catch (_: ActivityNotFoundException) { dizer("Nenhum navegador instalado.") } },
            { origem -> try { when (origem) {
                Origem.FOTOS -> fotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                Origem.CAMERA -> camera.launch(app.gaveta.paraCamera())
                Origem.ARQUIVO -> arquivo.launch(arrayOf("*/*"))
            } } catch (_: ActivityNotFoundException) { dizer("Este celular não tem um app para isso.") } }, { anexos -= it })
        val doCelular by app.locais.andamento.collectAsState()
        val temQuem = contas.isNotEmpty() || doCelular.values.any { it.pronto }
        LaunchedEffect(textoDeFora) { textoDeFora?.let { t -> rascunho.edit { append(t) }; textoDeFora = null; destino = Destino.INICIO } }
        LaunchedEffect(arquivosDeFora) { if (arquivosDeFora.isNotEmpty()) { juntar(arquivosDeFora); arquivosDeFora = emptyList(); destino = Destino.INICIO } }
        val modelo = fixado.substringAfter('\n', "").substringAfterLast('/').ifEmpty { "Automático" }
        // No automático, o dono vê quem está respondendo, ou quem respondeu por último.
        val emUso = tela.modelo.ifEmpty { tela.mensagens.lastOrNull { it.papel == "assistant" }?.modelo.orEmpty() }.substringAfterLast(" · ").substringAfterLast('/')
        val noAlto = if (fixado.isEmpty() && emUso.isNotEmpty() && (tela.ocupado || tela.mensagens.isNotEmpty())) "$modelo · $emUso" else modelo
        LaunchedEffect(acaoDeFora) {
            val acao = acaoDeFora; acaoDeFora = ""
            if (acao == "falar" || acao == "ligar") { if (!temQuem) destino = Destino.MODELOS else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) falar(acao == "ligar") else { querLigar = acao == "ligar"; pedirMicrofone.launch(Manifest.permission.RECORD_AUDIO) } }
        }
        LaunchedEffect(destinoDeFora) { destinoDeFora?.let { destino = it; destinoDeFora = null } }
        // Chamado pelo nome com o app aberto: ele vem para a conversa e mostra que está ouvindo.
        val deFora by Escuta.estado.collectAsState()
        val ouvindoONome = deFora == Ouvindo.PEDIDO || deFora == Ouvindo.CONVERSANDO
        LaunchedEffect(deFora) { if (deFora == Ouvindo.PEDIDO && destino != Destino.CHAMADA && destino != Destino.INICIO) destino = Destino.INICIO }
        val humor = if (ouvindoONome) Estado.OUVINDO else if (deFora == Ouvindo.ENTENDENDO && !tela.ocupado) Estado.PENSANDO else voz.nucleo ?: tela.estado
        var trocando by rememberSaveable { mutableStateOf(false) }
        var antigas by remember { mutableStateOf(false) }
        fun fecharMenu() { linha.launch { menu.close() } }
        BackHandler(destino != Destino.INICIO && destino != Destino.MEDICAO) { if (destino == Destino.CHAMADA) app.chamada.desligar(); destino = if (destino == Destino.ENSINAR) Destino.FORA else if (destino == Destino.APARELHO || destino == Destino.FORA || destino == Destino.GUARDA || destino == Destino.VOZES || destino == Destino.PERSONALIZAR || deAjustes && destino != Destino.AJUSTES) Destino.AJUSTES else Destino.INICIO; if (destino == Destino.AJUSTES || destino == Destino.INICIO) deAjustes = false }
        BackHandler(menu.isOpen) { fecharMenu() }
        Box(Modifier.fillMaxSize().background(Cores.ambiente)) {
            tela.pergunta?.let { p -> Confirmacao(p.texto) { p.resposta.complete(it) } }
            when (destino) {
                Destino.INICIO -> ModalNavigationDrawer({
                    Menu(nome, conversas, tela.conversa, AcoesDoMenu(::fecharMenu, { app.cerebro.nova(); fecharMenu() }, { app.cerebro.abrir(it); fecharMenu() }, app.cerebro::atualizarLista, { app.cerebro.fixar(it.id, !it.fixada) },
                        { c, titulo -> app.cerebro.renomear(c.id, titulo) }, { app.cerebro.apagar(it.id) }, { deAjustes = false; destino = it; fecharMenu() }))
                }, drawerState = menu, scrimColor = Cores.fundo.copy(alpha = .7f)) {
                    TelaInicio(tela.copy(estado = humor), anexos, rascunho, tela.presentes.mapNotNull { id -> ajudantes.firstOrNull { it.id == id } }.let { l -> if (l.isEmpty()) noAlto else if (l.size < 3) l.joinToString(" e ") { it.nome } + " · $noAlto" else "${l.size} agentes · $noAlto" }, temQuem, voz, lendo, { antigas = it }, AcoesDaConversa(imagem,
                        { if (!temQuem) { rascunho.edit { append(it) }; destino = Destino.MODELOS } else { app.voz.calar(); app.cerebro.enviar(it, anexos.toList()); anexos.clear(); if (app.guardado.leitura == Leitura.SEMPRE) app.voz.acompanhar() } }, { app.voz.calar(); app.cerebro.parar() }, app.cerebro::refazer, app.cerebro::corrigir, { app.cerebro.renomear(tela.conversa, it) },
                        app.cerebro::digitando, ::copiar, ::enviar, { linha.launch { menu.open() } }, { destino = Destino.MODELOS }, app.cerebro::nova,
                        { if (!temQuem) destino = Destino.MODELOS else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) falar(false) else { querLigar = false; pedirMicrofone.launch(Manifest.permission.RECORD_AUDIO) } },
                        { if (!temQuem) destino = Destino.MODELOS else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) falar(true) else { querLigar = true; pedirMicrofone.launch(Manifest.permission.RECORD_AUDIO) } }, app.voz, app.cerebro::desfazerMemoria, { destino = Destino.MEMORIA }, app.cerebro::seguirAqui, app.cerebro::continuarEmOutra, { app.cerebro.abrir(tela.origem) }, { trocando = true }))
                    if (trocando) EscolherModelo(app, { destino = Destino.MODELOS }) { trocando = false }
                }
                Destino.MODELOS -> Modelos(app, abriu) { sair() }
                Destino.PERSONALIZAR -> TelaPersonalizar(app) { destino = Destino.AJUSTES }
                Destino.VOZES -> TelaVozes(app.vozes, app.guardado, app.falante) { destino = Destino.AJUSTES }
                Destino.GUARDA -> TelaGuarda(app, { protegerPrevia(it) }) { destino = Destino.AJUSTES }
                Destino.ENSINAR -> TelaEnsinar { if (app.guardado.escuta) Escuta.ligar(this@TelaPrincipal); destino = Destino.FORA }
                Destino.FORA -> TelaFora(app.guardado, { destino = Destino.ENSINAR }) { destino = Destino.AJUSTES }
                Destino.AJUSTES -> TelaAjustes(nome, { app.guardado.nome = it; nome = it }, modelo, app.guardado, app.voz.falante, { destino = Destino.INICIO }) { deAjustes = true; destino = it }
                Destino.CHAMADA -> TelaChamada(chamada, frase, tela.mensagens.lastOrNull { it.papel == "assistant" }?.modelo.orEmpty(), app.chamada, { falar(true) }) { destino = Destino.INICIO }
                Destino.AGENTES -> TelaAgentes(ajudantes, app.cerebro, ::enviar, { sair() }) { app.cerebro.conversarCom(it); destino = Destino.INICIO }
                Destino.AGENDA -> TelaAgenda(marcados, app.agenda) { sair() }
                Destino.MEMORIA -> TelaMemoria(lembrancas, app.guardado, app.cerebro, temQuem) { sair() }
                Destino.APARELHO -> TelaAparelho(app.guardado, { destino = Destino.AJUSTES }, { Diagnostico.montar(this@TelaPrincipal, display) }, ::copiar, ::enviar, { Som.volumeDeMidia(this@TelaPrincipal) < .4f }) { destino = Destino.MEDICAO }
                Destino.MEDICAO -> Medicao(this@TelaPrincipal) { resultado -> resultado?.let { app.guardado.medicao = it }; destino = Destino.APARELHO }
            }
            // Por cima de todas as telas, para poder chegar a qualquer canto delas.
            // Com o menu aberto, ou a caminho de abrir, nada aparece por cima dele.
            if (!(destino == Destino.INICIO && (menu.isOpen || menu.targetValue == DrawerValue.Open)) && destino != Destino.CHAMADA && destino != Destino.MEDICAO && destino != Destino.PERSONALIZAR)
                Turma(app, tela, humor, destino == Destino.INICIO && (tela.mensagens.isNotEmpty() || tela.ocupado), antigas, Sinais.agito)
        }
    }

    /** Fora da tela, o microfone fecha e a leitura para. A resposta escrita continua chegando. */
    override fun onStop() {
        super.onStop()
        abertas--; NucleoFlutuante.appAberto = abertas > 0
        saiu = if (esperando || Olho.trabalhando) 0 else System.currentTimeMillis(); esperando = false
        if (!isChangingConfigurations) (application as Kouran).run { porta.saiu(); voz.cancelar(); if (Olho.trabalhando) return; if (chamada.estado.value.fase == Fase.FIM) voz.calar() else chamada.pausar() }
    }

    override fun onStart() { super.onStart(); abertas++; NucleoFlutuante.appAberto = true; naFrente = WeakReference(this); (application as Kouran).run { if (saiu > 0 && System.currentTimeMillis() - saiu > (if (folha) 10_000 else 30_000) && chamada.estado.value.fase == Fase.FIM) cerebro.voltou(saiu); saiu = 0; porta.voltou(); protegerPrevia(guardado.trancado); chamada.voltar() } }

    /** Com o app trancado, a lista de apps recentes não mostra a conversa. */
    private fun protegerPrevia(sim: Boolean) { setRecentsScreenshotEnabled(!sim) }

    @Composable
    private fun Modelos(app: Kouran, abriu: Boolean, voltar: () -> Unit) {
        val contas by app.modelos.contas.collectAsState()
        val fixado by app.modelos.fixado.collectAsState()
        val linha = rememberCoroutineScope()
        var verificacao by remember { mutableStateOf(Verificacao()) }
        fun ligar(servico: Servico, chave: String) {
            verificacao = Verificacao(servico.nome, rodando = true)
            linha.launch {
                verificacao = try {
                    val conta = app.modelos.ligar(servico, chave) { feitos, total -> verificacao = verificacao.copy(feitos = feitos, total = total) }
                    app.varredura.comecar()
                    val bons = conta.modelos.count { it.situacao == Situacao.FUNCIONA && !it.credito }
                    val pagos = conta.modelos.count { it.situacao == Situacao.PAGO }
                    Verificacao(avisar = true, texto = if (bons > 0) "${servico.nome}: $bons modelos grátis funcionam." + (conta.modelos.count { it.situacao == Situacao.FUNCIONA && it.credito }.let { n -> if (n == 0) "" else " Mais $n usam o crédito grátis do serviço: toque em um para escolher, ou ligue o crédito no cartão dele." }) else if (pagos == conta.modelos.size) "${servico.nome}: a chave entrou, mas este serviço cobra por todos os modelos. Eu não uso nenhum sozinho. Para usar um, toque nele na lista."
                        else "${servico.nome}: a chave entrou, mas nenhum modelo grátis respondeu agora. Toque em “Testar de novo” mais tarde.")
                } catch (parou: CancellationException) { throw parou
                } catch (falha: Falha) { Verificacao(avisar = true, entrou = false, tecnico = falha.tecnico.replace(chave, "…").take(180), texto = "${servico.nome}: " + if (falha.motivo == Motivo.CHAVE) "o serviço recusou a chave. Crie outra em ${servico.pegarEm.ifEmpty { "sua conta" }} e copie inteira." else falha.motivo.explicacao)
                } catch (erro: Exception) { Verificacao(avisar = true, entrou = false, tecnico = erro.javaClass.simpleName, texto = "${servico.nome}: não consegui guardar a chave.") }
            }
        }
        val doCelular by app.locais.andamento.collectAsState()
        TelaModelos(contas, fixado, verificacao, abriu, { ModelosNoCelular(doCelular, fixado, app.locais, app.modelos) }, voltar, { bruta ->
            val chave = Servico.limpar(bruta)
            val servico = Servico.pela(chave)
            if (Regex("tvly-[\\w-]{8,}").matches(chave)) {
                verificacao = Verificacao("Tavily", rodando = true)
                linha.launch { val problema = app.internet.conferirChave(chave); if (problema == null) app.modelos.ligarBusca(chave); verificacao = Verificacao(avisar = true, entrou = problema == null, texto = problema ?: "Tavily ligado. Agora as pesquisas leem vários sites com a sua cota grátis de 1.000 buscas por mês.") }
            } else if (chave.length < 8) verificacao = Verificacao(avisar = true, entrou = false, texto = "Não há uma chave copiada. Copie a chave no site do serviço e volte aqui.")
            else if (servico == null) verificacao = Verificacao(semServico = chave) else ligar(servico, chave)
        }, { conta -> ligar(Servico.de(conta.servico) ?: Servico.informado(conta.endereco, true) ?: return@TelaModelos, conta.chave) }, { app.modelos.remover(it) },
            { getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty() }, ::ligar, { verificacao = verificacao.copy(avisar = false, semServico = "") }, { c, sim -> app.modelos.usarCredito(c, sim); if (sim) app.varredura.comecar() }, { CartaoDaBusca(app); if (contas.isNotEmpty()) QuemFazOQue(app) }, app.modelos::descansa) { conta, m -> app.modelos.fixar(conta, m) }
    }

    private fun copiar(texto: String) = getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Khaoryn", texto))

    private fun enviar(texto: String) = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null))

    /** Escolher uma foto, compartilhar ou abrir um link não é ir embora: na volta, a conversa é a mesma. */
    @Deprecated("O Android chama aqui para toda tela que o app abre")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) { esperando = true; @Suppress("DEPRECATION") super.startActivityForResult(intent, requestCode, options) }

    companion object {
        /** Quantas telas do app estão visíveis. */
        private var abertas = 0
        private var saiu = 0L
        private var esperando = false
        private var naFrente = WeakReference<TelaPrincipal>(null)
        /** Deixa aparecer o app que estava atrás, sem fechar a conversa. */
        fun sairDaFrente() { naFrente.get()?.takeIf { !it.isFinishing && it !is Painel }?.moveTaskToBack(true) }
    }
}
