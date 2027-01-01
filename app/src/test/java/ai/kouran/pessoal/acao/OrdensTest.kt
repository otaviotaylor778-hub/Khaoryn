package ai.kouran.pessoal.acao

import ai.kouran.pessoal.conversa.Escolha
import ai.kouran.pessoal.conversa.Licao
import ai.kouran.pessoal.conversa.Memoria
import ai.kouran.pessoal.fora.RegrasDoOlho
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrdensTest {
    @Test fun ordensClarasSaemNaHora() {
        for ((t, o) in mapOf(
            "Próximo vídeo" to Ordem("rolar_tela", "baixo | 1"), "passa pro próximo vídeo" to Ordem("rolar_tela", "baixo | 1"), "Rola a tela do TikTok pra baixo pro próximo vídeo" to Ordem("rolar_tela", "baixo | 1"),
            "role para o próximo vídeo" to Ordem("rolar_tela", "baixo | 1"), "rola pra cima 2 vezes" to Ordem("rolar_tela", "cima | 2"), "desce a tela" to Ordem("rolar_tela", "baixo | 1"), "volta a tela" to Ordem("botao_do_celular", "voltar"), "vai pra tela inicial" to Ordem("botao_do_celular", "inicio"),
            "liga a lanterna por favor" to Ordem("lanterna", "ligar"), "apaga a lanterna" to Ordem("lanterna", "desligar"), "coloca o volume em 40%" to Ordem("volume", "40"), "Kouran, abre o YouTube" to Ordem("abrir", "youtube"),
            "entre no meu whatsapp e envie um oi pra mestre splinter" to Ordem("whatsapp_enviar", "mestre splinter | oi"), "manda bom dia pra Ana Paula no zap" to Ordem("whatsapp_enviar", "ana paula | bom dia"),
        )) assertEquals(t, o, Ordens.ler(t))
    }

    @Test fun oQueNaoEOrdemVaiParaAInteligencia() {
        for (t in listOf("abre o youtube e pesquisa forró", "como abre a porta do carro", "abre a porta", "volta", "diga oi para a Ana", "manda uma foto pra Ana no zap", "manda oi no grupo da família no whatsapp", "qual o próximo vídeo do canal?", "o volume da caixa é 50 litros", "envie um oi pra mestre splinter e depois me avise no zap"))
            assertNull(t, Ordens.ler(t))
    }

    @Test fun cobraQuandoDizQueFezOuDesisteSemTentar() {
        assertNotNull(Conferencia.cobrar("me lembre de tomar água às 8", "Pronto! Marquei o lembrete.")); assertNotNull(Conferencia.cobrar("abra o Instagram", "Como uma IA, não consigo abrir aplicativos."))
        for ((p, r) in mapOf("me conte uma história" to "Ele disse: enviei a carta.", "abra o Instagram" to "Qual conta você quer usar?", "o que é lanterna?" to "É uma fonte de luz. Não posso ver a sua.")) assertNull(p, Conferencia.cobrar(p, r))
    }

    @Test fun modoDiretoObedeceMasNaoEscolheAPessoaNemGasta() {
        assertTrue(RegrasDoOlho.mandouPara("avise a Ana Paula que vou atrasar", "Ana Paula")); assertFalse("pessoa que o dono não citou", RegrasDoOlho.mandouPara("avise que vou atrasar", "Ana Paula")); assertFalse(RegrasDoOlho.mandouPara("quem é Ana Paula?", "Ana Paula"))
        assertTrue(RegrasDoOlho.mandouFazer("comente lindo na foto dela", "Publicar")); for (b in listOf("Comprar agora", "Excluir conversa", "Pagar", "Permitir", "Transferir")) assertFalse(b, RegrasDoOlho.mandouFazer("clique em $b", b)); assertFalse("só olhar não aperta nada", RegrasDoOlho.mandouFazer("o que tem na tela", "Enviar"))
    }

    @Test fun lembraDoCaminhoParecido() {
        val l = listOf(Licao("curta o último vídeo da Maria no instagram", "abrir | Instagram → tocar_na_tela | Curtir", 0, 1), Licao("coloque música do Djavan no spotify", "x", 0, 2))
        assertEquals(1L, Memoria.licao("curta o vídeo da Maria no instagram", l)?.id); assertNull(Memoria.licao("qual a capital da França", l))
    }

    @Test fun sabeQuandoVaiFundo() {
        assertTrue(Escolha.dificil("pense bem antes de responder: compro ou alugo?")); assertFalse(Escolha.dificil("compare maçã e pera")); assertTrue(Escolha.dificil("Analise as vantagens e desvantagens de abrir uma loja de roupas no centro da cidade em vez de vender só pela internet, considerando aluguel, estoque e tempo"))
    }

    @Test fun naoInventaHabilidadeDeUmaPalavraSolta() {
        for (t in listOf("Coringa.", "Certo kakak", "Opa.", "kkkkk", "valeu Khaoryn")) assertFalse(t, Conferencia.cabeCriar(t, false))
        for (t in listOf("crie uma skill de legenda", "quero uma legenda curta para este vídeo de receita")) assertTrue(t, Conferencia.cabeCriar(t, false))
        assertFalse(Conferencia.cabeCriar("quero uma legenda curta para este vídeo", true)); assertTrue(Conferencia.cabeCriar("crie um agente de treino", true))
        for (t in listOf("Certo kakak", "ok valeu", "bom dia Khaoryn", "kkkkkk")) assertTrue(t, Conferencia.conversaFiada(t)); assertFalse(Conferencia.conversaFiada("ok abre o tiktok"))
        val uso = "cria. Ex.: [[usar: criar_habilidade | Legendas curtas | quando pedir | Escreva…]]"
        assertTrue(Conferencia.copiou(uso, "Legendas curtas | quando pedir | x", "certo")); assertFalse(Conferencia.copiou(uso, "Legendas curtas | q | x", "crie a skill legendas curtas"))
    }

    @Test fun codigoDeConfirmacaoNuncaELido() {
        assertTrue(ai.kouran.pessoal.fora.RegrasDoCarteiro.ehCodigo("Google", "Seu código de verificação é 482 913")); assertTrue(ai.kouran.pessoal.fora.RegrasDoCarteiro.ehCodigo("WhatsApp", "Your code: 123-456"))
        assertFalse(ai.kouran.pessoal.fora.RegrasDoCarteiro.ehCodigo("Ana", "chego 18h30")); assertFalse(ai.kouran.pessoal.fora.RegrasDoCarteiro.ehCodigo("Ana", "me liga no 71999998888"))
    }

    @Test fun aVozNaoContinuaLendoTextoTrocado() {
        assertTrue(ai.kouran.pessoal.voz.Voz.continua("", "x")); assertTrue(ai.kouran.pessoal.voz.Voz.continua("Oi, tudo", "Oi, tudo bem?")); assertFalse(ai.kouran.pessoal.voz.Voz.continua("Oi, tudo", "")); assertFalse(ai.kouran.pessoal.voz.Voz.continua("O cachorro Coringa", "Certo, não fiz nada."))
    }
}
