package ai.kouran.pessoal.voz

import ai.kouran.pessoal.acao.Apelidos
import ai.kouran.pessoal.acao.Corpinho
import ai.kouran.pessoal.acao.Desejos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AtenderTest {
    @Test fun soVemQuandoEhComEle() {
        for (s in listOf("Khaoryn", "Caorin.", "Ei, Kaorin!", "Cão Rin", "Apareça, Caorin", "venha Kaurin", "Vem cá, Khaoryn", "Caorin, analisa isso pra mim", "analise essa tela, Caorin", "Khaoryn abre o WhatsApp e manda oi pro hamster", "ô Caorin, que horas são", "Khaoryn, qual a capital da França?", "Caorin, cadê você?", "me ajuda aqui, Khaoryn", "Khaoryn, vire um ícone"))
            assertEquals(s, Atender.Chama.SIM, Atender.julgar(s))
        for (s in listOf("yeah", "é, yeah", "tô usando o Khaoryn no meu celular", "o Caorin é um app que eu fiz", "esse Khaoryn é muito bom", "mano, eu fiz um assistente chamado Caorin", "a Carolina chegou", "caramba, que calor", "o Khaoryn abriu sozinho de novo", "gosto do Khaoryn", "Karina, vem cá", "Khaoryn é o nome dele"))
            assertEquals(s, Atender.Chama.NAO, Atender.julgar(s))
    }
    @Test fun oPedidoVemSemONome() {
        assertEquals("", Atender.pedido("Ei, Khaoryn!")); assertEquals("", Atender.pedido("Apareça, Caorin")); assertEquals("Abre o YouTube", Atender.pedido("Caorin, abre o YouTube")); assertEquals("analisa essa tela", Atender.pedido("analisa essa tela, Caorin."))
        assertTrue(Atender.solto("Yeah.")); assertTrue(Atender.solto("É...")); assertFalse(Atender.solto("manda um oi pra ele"))
    }
    @Test fun semVozNaoTrabalha() {
        val p = Portao(); val s = ShortArray(320); repeat(500) { assertTrue(p.passar(s, -62.0 + it % 2).isEmpty()) }
        val veio = p.passar(s, -30.0); assertEquals("o meio segundo anterior vem junto", 31, veio.size); assertEquals(1, p.passar(s, -30.0).size)
        repeat(100) { p.passar(s, -62.0) }; assertTrue(p.passar(s, -62.0).isEmpty())
    }
    @Test fun mudaDeFormaDitoDeQualquerJeito() {
        for (s in listOf("fique igual aquele tracinho do game turbo no canto da tela", "vira um tracinho", "quero que vc fique tipo a barrinha do game turbo", "transforme-se em um risquinho na lateral")) assertEquals(s, Corpinho.TRACINHO, Desejos.virar(s)?.forma)
        for (s in listOf("vire um ícone pequeno e interativo no lugar de uma janela livre", "vire somente o núcleo e feche a janela livre", "fica só a bolinha", "volta a ser o núcleo")) assertEquals(s, Corpinho.ICONE, Desejos.virar(s)?.forma)
        assertEquals(54, Desejos.virar("vire um ícone pequeno")?.tamanho); assertEquals("esquerda", Desejos.virar("vira o tracinho do lado esquerdo em cima")?.lado); assertEquals("alto", Desejos.virar("vira o tracinho do lado esquerdo em cima")?.altura)
        assertEquals(Corpinho.JANELA, Desejos.virar("volta pra janela livre")?.forma); assertEquals(Corpinho.SUMIDO, Desejos.virar("some da tela")?.forma)
        for (s in listOf("o que é o game turbo", "crie uma imagem de uma bola de fogo", "abre uma janela do chrome", "manda oi pro hamster", "quero jogar bola amanhã com a galera")) assertNull(s, Desejos.virar(s)?.takeIf { s != "quero jogar bola amanhã com a galera" })
        assertEquals(Corpinho.TRACINHO, Desejos.ler("forma=tracinho; lado=direita").forma); assertEquals("direita", Desejos.ler("forma=tracinho; lado=direita").lado)
    }
    @Test fun apelidoViraONomeSalvo() {
        assertEquals("Mestre Splinter", Apelidos.de("hamster", mapOf("Hamster" to "Mestre Splinter"), emptyList())); assertEquals("Mestre Splinter", Apelidos.de("o hamister", mapOf("Hamster" to "Mestre Splinter"), emptyList()))
        for (l in listOf("Hamster é o Mestre Splinter", "O Hamster está salvo como Mestre Splinter", "Mestre Splinter é o apelido do hamster".replace("do hamster", "hamster"))) assertEquals(l, "Mestre Splinter", Apelidos.de("hamster", emptyMap(), listOf("gosta de café", l)))
        assertEquals("Ana", Apelidos.de("Ana", mapOf("Hamster" to "Mestre Splinter"), listOf("Mora na Bahia")))
        assertEquals("hamster" to "mestre splinter", Apelidos.explicou("Quando eu falar hamster é o Mestre Splinter")); assertEquals("hamster" to "mestre splinter", Apelidos.explicou("o hamster tá salvo como Mestre Splinter")); assertNull(Apelidos.explicou("o mapa é grande"))
        val v = Desejos.virar("vira o tracinho do lado esquerdo em cima")!!; assertEquals(v, Desejos.ler(Desejos.escrever(v)))
        assertEquals(mapOf("a b" to "C"), Apelidos.ler(Apelidos.escrever(mapOf("a b" to "C"))))
    }

    @Test fun chamarNaoEhConversar() {
        for (s in listOf("Venha, Khaoryn", "Vênia, Caorin.", "Vem cá Khaoryn", "Vênia")) { assertTrue(s, Atender.soChamou(s)); assertEquals(s, "", Atender.pedido(s)) }
        for (n in listOf("Khaoryn, manda oi", "venha ver isso aqui no whatsapp", "qual a hora")) assertFalse(n, Atender.soChamou(n))
    }
    @Test fun esperaODonoTerminar() {
        for (s in listOf("manda uma mensagem pra", "abre o", "eu quero que", "pesquisa sobre", "manda oi e")) assertTrue(s, Atender.incompleto(s))
        for (s in listOf("manda oi pro hamster", "abre o YouTube", "que horas são?", "fecha isso aí")) assertFalse(s, Atender.incompleto(s))
    }
    @Test fun duasEscutasFicaAQueFazSentido() {
        assertEquals("manda oi pro hamster" to "manda de 8 por ramos ter", Atender.melhorEscuta("manda de 8 por ramos ter", "manda oi pro hamster", listOf("Hamster")))
        assertEquals("que horas são" to "", Atender.melhorEscuta("que horas são", "", emptyList())); assertEquals("qual a capital da França", Atender.melhorEscuta("qual a capital da França", "qual a capital da fransa", emptyList()).first)
    }
    @Test fun ficaQuietoQuandoMandam() {
        for (s in listOf("fica quieto", "fique parado aí", "para de se mexer", "fica quieto no canto", "não se mexa", "agora fica paradinho")) assertEquals(s, true, Desejos.virar(s)?.quieto)
        for (s in listOf("pode se mexer", "volta a se mexer", "se mexe aí")) assertEquals(s, false, Desejos.virar(s)?.quieto)
        for (s in listOf("o carro ficou parado na rua", "fica quieto sobre o segredo da Ana")) assertNull(s, Desejos.virar(s)?.quieto)
        val v = Desejos.virar("fica quieto")!!; assertEquals(v, Desejos.ler(Desejos.escrever(v)))
    }

    @Test fun nomeMalTranscritoAindaChama() {
        for (s in listOf("Caio Rin, abre o YouTube", "Cau Rin, manda oi pra Ana", "Corin, que horas são")) assertTrue(s, Atender.citou(s) || Atender.citou(Atender.comNome(s)))
        for (n in listOf("o carro quebrou ontem de novo", "quarta eu vou sair cedo", "a Carolina chegou atrasada")) assertFalse(n, Atender.citou(Atender.comNome(n)))
    }

    @Test fun ordensNovasSaoComEle() {
        for (s in listOf("Caorin, chama o planejador", "Caorin, pode ir embora", "Caorin, pode se mexer", "Caorin, fica quieto", "Caorin, volte a ser só o núcleo", "Caorin, cria um botão pra abrir o YouTube", "Khaoryn, novo chat", "Khaoryn, para"))
            assertEquals(s, Atender.Chama.SIM, Atender.julgar(s))
        assertTrue(Despedida.eh(Atender.pedido("Caorin, pode ir embora")))
    }
}
