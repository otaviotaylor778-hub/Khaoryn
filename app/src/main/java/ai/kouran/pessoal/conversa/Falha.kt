package ai.kouran.pessoal.conversa

import java.io.IOException

/** Por que um modelo não respondeu. Uma falha nunca vira texto de resposta: só existe como este tipo. */
enum class Motivo(val explicacao: String, val outroPodeTentar: Boolean = true) {
    SEM_INTERNET("Sem internet. Confira a conexão.", false),
    CHAVE("A chave foi recusada. Confira em Modelos de IA."),
    SEM_SALDO("Este modelo é pago ou o crédito grátis acabou."),
    LIMITE("O limite grátis deste modelo acabou por enquanto."),
    SOBRECARGA("O serviço está sobrecarregado."),
    DESLIGADO("Este modelo não está mais disponível para a sua chave."),
    RECUSOU("O serviço recusou o pedido."),
    VAZIO("O modelo não escreveu nada."),
    DEMOROU("O modelo demorou demais para começar."),
    CAIU("A conexão caiu no meio da resposta."),
    SEM_VISAO("Nenhum dos seus modelos grátis enxerga imagens agora. Uma chave do Gemini resolve.", false),
    LOCAL("O modelo do celular não conseguiu responder."),
    NENHUM("Nenhum modelo grátis disponível agora.", false),
}

/** {@code espera} é em quanto tempo, em milissegundos, o serviço disse que volta a atender. Zero quando não disse. */
class Falha(val motivo: Motivo, val tecnico: String = "", val espera: Long = 0) : IOException(motivo.explicacao) {
    /** O que o dono lê, com a hora de voltar quando se sabe. */
    val explicacao get() = if (motivo != Motivo.LIMITE || espera <= 0) motivo.explicacao else "O limite grátis deste modelo acabou. Ele volta em " + when { espera < 90_000 -> "${(espera / 1000).coerceAtLeast(1)} segundos."; espera < 5_400_000 -> "${espera / 60_000 + 1} minutos."; else -> "cerca de ${(espera + 1_800_000) / 3_600_000} horas." }
}
