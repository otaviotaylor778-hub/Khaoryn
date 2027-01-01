package ai.kouran.pessoal

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import android.view.Display
import ai.kouran.pessoal.nucleo.NucleoView

/** Um texto que o dono copia e manda. Só dados do aparelho e do app: nada do que ele escreveu entra aqui. */
object Diagnostico {
    fun montar(contexto: Context, tela: Display?): String {
        val guardado = (contexto.applicationContext as Kouran).guardado
        val memoria = ActivityManager.MemoryInfo().also { contexto.getSystemService(ActivityManager::class.java)?.getMemoryInfo(it) }
        val disco = StatFs(contexto.filesDir.path)
        val animacao = Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val economia = contexto.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        val modos = tela?.supportedModes?.map { Math.round(it.refreshRate) }?.distinct()?.sorted().orEmpty()
        return texto(
            listOf(
                "App" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                "Versões neste celular" to guardado.versoes.joinToString(" → "),
                "Aberturas" to guardado.aberturas.toString(),
                "Anotação guardada" to if (guardado.anotacao.isEmpty()) "não" else "sim, ${guardado.anotacao.length} letras",
                "Celular" to "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})",
                "Android" to "${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT}, ${Build.VERSION.INCREMENTAL}",
                "Chip" to "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}, ${Build.SUPPORTED_ABIS.joinToString()}",
                "Memória" to "${gigas(memoria.availMem)} livres de ${gigas(memoria.totalMem)}",
                "Espaço" to "${gigas(disco.availableBytes)} livres",
                "Tela" to (tela?.mode?.let { "${it.physicalWidth}×${it.physicalHeight}, ${Math.round(it.refreshRate)} Hz agora, aceita ${modos.joinToString("/")}" } ?: "desconhecida"),
                "Animações do Android" to if (animacao == 0f) "DESLIGADAS" else "ligadas (${animacao}×)",
                "Economia de bateria" to if (economia) "LIGADA" else "desligada",
                "Núcleo" to NucleoView.ultimaMedicao.ifEmpty { "ainda não desenhado" },
                "Núcleos dos agentes" to ai.kouran.pessoal.nucleo.Vidro.situacao.ifEmpty { "ainda não desenhados" },
                "Voz natural" to (contexto.applicationContext as Kouran).vozes.medicao.ifEmpty { "ainda não usada" },
                "Escuta no celular" to (contexto.applicationContext as Kouran).vozes.medicaoDoOuvido.ifEmpty { "ainda não usada" },
                "Modelo do celular" to (contexto.applicationContext as Kouran).locais.resumo(),
            ),
            Falhas.encerramentos(contexto), Falhas.ultima(contexto),
        ) + guardado.medicao.let { if (it.isEmpty()) "" else "\n\nMedições\n$it" }
    }

    fun texto(linhas: List<Pair<String, String>>, encerramentos: List<String>, falha: String?) = buildString {
        appendLine("Diagnóstico do Khaoryn")
        linhas.forEach { (nome, valor) -> appendLine("$nome: $valor") }
        appendLine("Quedas recentes: " + if (encerramentos.isEmpty()) "nenhuma" else "")
        encerramentos.forEach { appendLine("- $it") }
        if (falha != null) appendLine("Última falha:").append(falha.trim())
    }.trim()

    private fun gigas(bytes: Long) = String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f GB", bytes / 1e9)
}
