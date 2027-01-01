package ai.kouran.pessoal.acao

import ai.kouran.pessoal.fora.Olho
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.app.SearchManager
import java.text.Normalizer
import java.time.LocalDateTime
import java.time.ZoneId

/** O que o Khaoryn faz no celular quando o dono pede em conversa. Ligações e mensagens abrem prontas: quem toca em enviar é o dono. */
class Celular(private val contexto: Context, private val agenda: () -> Agenda) {
    private fun abrir(i: Intent, feito: String): Feito = try { contexto.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); Feito(feito) } catch (_: ActivityNotFoundException) { Feito("Nenhum app deste celular faz isso.") } catch (erro: SecurityException) { Feito("O Android não permitiu.") }
    private fun partes(dados: String, quantas: Int) = dados.split("|", limit = quantas).map { it.trim() }.let { p -> List(quantas) { p.getOrElse(it) { "" } } }

    val ferramentas = listOf(
        Ferramenta("lembrete", "avisa na hora marcada. Ex.: [[usar: lembrete | 2027-01-05 08:00 | tomar água]] ou [[usar: lembrete | seg a sex 06:45 | acordar as crianças]]", "Marcando o lembrete…") { marcar(it, false) },
        Ferramenta("rotina", "faz um pedido ao Khaoryn sozinho em horário fixo e avisa com a resposta. Ex.: [[usar: rotina | todo dia 07:00 | previsão do tempo e uma frase boa]]", "Criando a rotina…") { marcar(it, true) },
        Ferramenta("trabalhar_sozinho", "faz uma tarefa demorada em segundo plano (pesquisar em várias fontes, comparar, preparar um resumo) e avisa com o resultado; o dono pode fechar o app. Ex.: [[usar: trabalhar_sozinho | pesquise os 3 melhores celulares até 1500 reais e compare]]", "Começando…") { t ->
            if (t.length < 8) Feito("Faltou dizer a tarefa.") else { agenda().jaFazer(t); Feito("Tarefa começou em segundo plano. O resultado chega como notificação e fica nas conversas." + if (Avisos.pode(contexto)) "" else " As notificações estão desligadas: peça ao dono para ligar em Lembretes e rotinas.") }
        },
        Ferramenta("vigiar", "confere algo na internet nos horários marcados e só avisa se acontecer. Ex.: [[usar: vigiar | 08:00, 13:00, 19:00 | o dólar passou de 5,80]]", "Armando a vigia…") { d ->
            val (horas, oque) = partes(d, 2); val certas = horas.split(",").mapNotNull { Quando.ler("todo dia " + it.trim(), LocalDateTime.now()) }.distinct().take(6)
            if (certas.isEmpty() || oque.length < 4) Feito("Preciso dos horários e do que vigiar.") else { certas.forEach { agenda().guardar(Marcado(0, true, VIGIA + oque, it)) }; Feito("Vou conferir ${certas.size} vezes por dia se $oque, e só aviso quando acontecer. Fica em Lembretes e rotinas.") }
        },
        Ferramenta("alarme", "cria um alarme no relógio do celular. Ex.: [[usar: alarme | 06:30 | academia]]", "Criando o alarme…") { d ->
            val (hora, nome) = partes(d, 2); val q = Quando.ler(hora, LocalDateTime.now())
            if (q == null) Feito("Não entendi o horário.") else abrir(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, q.hora.hour).putExtra(AlarmClock.EXTRA_MINUTES, q.hora.minute).putExtra(AlarmClock.EXTRA_MESSAGE, nome).putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .apply { if (q.dias.isNotEmpty()) putExtra(AlarmClock.EXTRA_DAYS, ArrayList(q.dias.map { it % 7 + 1 })) }, "Alarme pedido ao relógio do celular para ${q.hora}.")
        },
        Ferramenta("temporizador", "conta um tempo em minutos. Ex.: [[usar: temporizador | 10 | macarrão]]", "Ligando o temporizador…") { d ->
            val (tempo, nome) = partes(d, 2); val min = Regex("\\d+(?:[.,]\\d+)?").find(tempo)?.value?.replace(',', '.')?.toDoubleOrNull()
            if (min == null || min <= 0 || min > 1_440) Feito("Não entendi quantos minutos.") else abrir(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, (min * 60).toInt()).putExtra(AlarmClock.EXTRA_MESSAGE, nome).putExtra(AlarmClock.EXTRA_SKIP_UI, true), "Temporizador de $tempo minutos pedido ao relógio do celular.")
        },
        Ferramenta("evento", "abre a agenda com um compromisso preenchido. Ex.: [[usar: evento | 2027-01-05 14:00 | dentista | Rua A, 10]]", "Abrindo a agenda…") { d ->
            val (hora, nome, local) = partes(d, 3); val inicio = Quando.ler(hora, LocalDateTime.now())?.proxima(LocalDateTime.now())?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
            if (inicio == null) Feito("Não entendi a data, ou ela já passou.") else abrir(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, inicio).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, inicio + 3_600_000).putExtra(CalendarContract.Events.TITLE, nome).putExtra(CalendarContract.Events.EVENT_LOCATION, local), "Agenda aberta com o compromisso preenchido. Falta o dono salvar.")
        },
        Ferramenta("abrir", "abre um app instalado. Para continuar mexendo nele, siga com as ferramentas de tela. Ex.: [[usar: abrir | YouTube]]", "Abrindo…") { Olho.esquecerTela(); abrirApp(it).let { f -> if (f.texto.endsWith("aberto.")) f.copy(passo = "abrir | $it") else f } },
        Ferramenta("ligar", "abre o telefone com o número pronto. Ex.: [[usar: ligar | 71999990000]]", "Abrindo o telefone…") { d ->
            val numero = d.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            if (numero.length < 3) Feito("Preciso do número. Não tenho acesso aos contatos.") else abrir(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", numero, null)), "Telefone aberto com o número. Falta o dono tocar em ligar.")
        },
        Ferramenta("mensagem", "abre SMS ou e-mail com o texto pronto, sem enviar. Para WhatsApp use whatsapp_enviar. Ex.: [[usar: mensagem | sms | 71999990000 | Chego às 8]]", "Preparando a mensagem…") { mensagem(it) },
        Ferramenta("mapa", "mostra um lugar ou caminho no mapa. Ex.: [[usar: mapa | farmácia perto de mim]]", "Abrindo o mapa…") { abrir(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(it))), "Mapa aberto.") },
        Ferramenta("musica", "toca música no app de música. Ex.: [[usar: musica | Djavan]]", "Procurando a música…") { abrir(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra(SearchManager.QUERY, it), "Pedido enviado ao app de música.") },
        Ferramenta("lanterna", "[[usar: lanterna | ligar]] ou [[usar: lanterna | desligar]]", "Lanterna…") { lanterna(!it.contains("desl", true) && !it.contains("apag", true)) },
        Ferramenta("volume", "volume de mídia de 0 a 100. Ex.: [[usar: volume | 60]]", "Mudando o volume…") { d ->
            val v = Regex("\\d+").find(d)?.value?.toIntOrNull()?.coerceIn(0, 100); val a = contexto.getSystemService(AudioManager::class.java)
            if (v == null) Feito("Diga um número de 0 a 100.") else { a.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(a.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * v / 100f), AudioManager.FLAG_SHOW_UI); Feito("Volume em $v%.") }
        },
        Ferramenta("bateria", "carga da bateria. [[usar: bateria]]", "Vendo a bateria…") { val b = contexto.getSystemService(BatteryManager::class.java); Feito("Bateria em ${b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%" + if (b.isCharging) ", carregando." else ", fora da tomada.") },
        Ferramenta("ajuste", "abre um ajuste do Android: internet, bluetooth, som, tela, bateria ou localização. Ex.: [[usar: ajuste | bluetooth]]", "Abrindo o ajuste…") { d ->
            val t = simples(d)
            abrir(Intent(when { "blue" in t -> Settings.ACTION_BLUETOOTH_SETTINGS; "som" in t || "volume" in t -> Settings.Panel.ACTION_VOLUME; "tela" in t || "brilho" in t -> Settings.ACTION_DISPLAY_SETTINGS; "bateria" in t -> Intent.ACTION_POWER_USAGE_SUMMARY; "local" in t || "gps" in t -> Settings.ACTION_LOCATION_SOURCE_SETTINGS; "internet" in t || "wi" in t || "dados" in t -> Settings.Panel.ACTION_INTERNET_CONNECTIVITY; else -> Settings.ACTION_SETTINGS }), "Ajuste aberto. O Android só deixa o dono mudar.")
        },
    )

    private suspend fun marcar(dados: String, rotina: Boolean): Feito {
        val (hora, texto) = partes(dados, 2)
        val agora = LocalDateTime.now(); val q = Quando.ler(hora, agora)
        if (q == null || texto.isEmpty()) return Feito("Não entendi. Preciso do horário e do texto.")
        if (q.proxima(agora) == null) return Feito("Este horário já passou. Agora são ${agora.toLocalDate()} ${"%02d:%02d".format(agora.hour, agora.minute)}.")
        agenda().guardar(Marcado(0, rotina, texto, q))
        return Feito("${if (rotina) "Rotina criada" else "Lembrete marcado"}: ${q.dizer(agora)}, “$texto”." + if (Avisos.pode(contexto)) "" else " Mas as notificações do Khaoryn estão desligadas: peça ao dono para ligar em Lembretes e rotinas, no menu.")
    }

    private fun mensagem(dados: String): Feito {
        val (por, para, texto) = partes(dados, 3)
        val numero = para.filter(Char::isDigit)
        return when {
            por.contains("mail", true) -> abrir(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(para, "@"))).putExtra(Intent.EXTRA_TEXT, texto), "E-mail aberto com o texto. Falta o dono enviar.")
            por.contains("sms", true) -> abrir(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", numero, null)).putExtra("sms_body", texto), "SMS aberto com o texto. Falta o dono enviar.")
            // Número brasileiro sem o 55 ganha o código do país, que o WhatsApp exige.
            else -> abrir(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + (if (numero.length in 10..11) "55$numero" else numero) + "?text=" + Uri.encode(texto))), "WhatsApp aberto com o texto. Falta o dono escolher ou conferir a pessoa e enviar.")
        }
    }

    private fun abrirApp(nome: String): Feito {
        val gerente = contexto.packageManager
        val todos = gerente.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.ResolveInfoFlags.of(0)).map { it.loadLabel(gerente).toString() to it.activityInfo.packageName }
        val achado = melhor(nome, todos.map { it.first })?.let { n -> todos.first { it.first == n } } ?: return Feito("Não achei o app “$nome” neste celular.")
        return gerente.getLaunchIntentForPackage(achado.second)?.let { abrir(it, "${achado.first} aberto.") } ?: Feito("Não consegui abrir ${achado.first}.")
    }

    private fun lanterna(ligar: Boolean): Feito = try {
        val c = contexto.getSystemService(CameraManager::class.java)
        val qual = c.cameraIdList.firstOrNull { c.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        if (qual == null) Feito("Este celular não tem lanterna.") else { c.setTorchMode(qual, ligar); Feito(if (ligar) "Lanterna ligada." else "Lanterna desligada.") }
    } catch (_: CameraAccessException) { Feito("A câmera está em uso e a lanterna não respondeu.") }

    companion object {
        const val VIGIA = "Vigiar: "
        fun simples(t: String) = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+|[^a-z0-9 ]"), "").trim()
        /** O nome mais parecido, ou null quando nenhum se parece. */
        fun melhor(pedido: String, nomes: List<String>): String? {
            val p = simples(pedido).removePrefix("o ").removePrefix("app ").ifEmpty { return null }
            return nomes.firstOrNull { simples(it) == p } ?: nomes.filter { simples(it).startsWith(p) }.minByOrNull { it.length } ?: nomes.filter { p in simples(it) || simples(it).length >= 4 && simples(it) in p }.minByOrNull { it.length }
                ?: nomes.firstOrNull { simples(it).replace(" ", "") == p.replace(" ", "") } ?: ai.kouran.pessoal.conversa.Entender.qual(p, nomes)
        }
    }
}
