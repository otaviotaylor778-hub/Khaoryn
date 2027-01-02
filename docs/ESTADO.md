# Estado

**Etapa 1, fundação: aprovada** em 31/12/2026. No POCO, 0.1.0 → 0.1.1 por cima, com os dados mantidos.

**Etapa 2, medições: em andamento.** A 0.2.0 mede animação, microfone, alto-falante, eco e vozes do Android. Falta medir vozes neurais, reconhecimento de fala e modelos de conversa no aparelho.

**Etapas 3 a 14: escritas e provadas no Android emulado, ainda sem teste no POCO.** O dono pediu para seguir e testar no fim.

| Versão | Etapa | O que falta medir no celular |
|---|---|---|
| 0.3.0 | 3, Núcleo Vivo | Fluidez e bateria |
| 0.4.0 a 0.7.0 | 4 a 8: conversa, modelos, voz, chamada, memória | Serviços de verdade com as chaves do dono, microfone, voz, eco do alto-falante |
| 0.8.0 | 9: fotos, arquivos, internet, imagens | Tempo da fila do AI Horde |
| 0.9.0 | 10: modelos no celular (LiteRT-LM) | Se a placa gráfica aceita, velocidade e memória |
| 0.10.0 | 11: agentes, habilidades `.md`, ferramentas | Se os modelos grátis usam bem as ferramentas |
| 0.11.0 | 12: lembretes, rotinas, ações | Se a HyperOS deixa os avisos tocarem |
| 0.12.0 | 13: núcleo flutuante, painel, widget, leitura de tela | Permissões da HyperOS |
| 0.13.0 | 14: tranca, cópia de segurança | Digital do aparelho |
| 0.14.0 | 6 e 10: vozes naturais (Piper, Kokoro) e escuta no celular (Parakeet, Whisper) | Velocidade e qualidade da voz e da escuta |
| 0.15.0 | Correções do primeiro teste: chaves novas do Gemini, WhatsApp, próximo vídeo, agentes e habilidades pela conversa, memória sozinha, continuação | WhatsApp e TikTok de verdade (a prova usa apps de mentira com os mesmos marcadores) |
| 0.16.0 | Núcleo pela tela toda, ligação nova, cores e personalidade | Fluidez do voo |
| 0.17.0 | Janela livre, opções e ativação pelo nome | Acerto com a voz do dono, bateria e se a HyperOS mantém a escuta |
| 0.18.0 | Ordens diretas sem modelo (`acao/Ordens.kt`), conferência, pensar a fundo (até três modelos), caminhos aprendidos, trabalhar sozinho e vigiar | Se as respostas melhoram com as chaves do dono |
| 0.19.0 | Nome Khaoryn, ouvido novo, janela com tamanho livre e todas as opções, mais modelos, imagens pelo Pollinations, notificações, personalidade escrita | Acerto do nome com a voz do dono, Pollinations de verdade, resposta pelas notificações do WhatsApp |
| 0.20.0 | Corpo próprio para cada agente (`nucleo/Forma.kt`, `NucleoDeAgente.kt`), imagem como corpo, vários agentes na conversa, arrastar, 27 expressões | Imagens reais como corpo, fluidez com muitos agentes |
| 0.21.0 | Varredura e melhor modelo por trabalho; entender pela intenção; saída de agentes; relatório de pesquisa e Tavily; imagem pelo contexto; núcleos de agente pela placa gráfica (`nucleo/Vidro.kt`); imagem, arquivo ou link como corpo; menu e configurações por assunto; chamado conferido antes de aparecer, tracinho, mudanças por conversa, apelidos, avisos de mensagem, controles do celular e barreiras de segurança | Provas no Android emulado. **Sem medida no POCO:** fluidez dos núcleos novos, provedores reais, Tavily com a chave do dono, acerto do nome com a voz real, gasto de bateria, escuta durante ligação e painel de controles do HyperOS |
| 0.22.0 | Estado verdadeiro dos modelos e espera do limite, provas mais difíceis, modelo e ritmo na conversa, escuta que espera o dono terminar e emenda a fala, duas escutas, núcleo que fica e balão, quieto, mesma conversa sempre, funções e botões, aviso de contato, agentes em janela própria, foto da tela na conversa | Escuta com a voz do dono e a HyperOS, quantos modelos respondem com as chaves dele, chamado de agente pelo nome |

A 0.20.0 junta a 0.19.0. A cota grátis de janeiro do GitHub Actions acabou em 01/01/2027, e o dono deixou o repositório **público até a cota voltar**; depois ele volta a ser privado.

A 0.7.0 juntou da 0.4.0 em diante. A 0.14.0 junta da 0.9.0 em diante e foi publicada em 01/01/2027, com as três provas aprovadas. **A 1.0 só sai depois da aprovação do dono no POCO.**

**POCO X6 Pro medido** (HyperOS OS3.0.10, Android 16): 7,7 GB de memória com 2,4 livres, tela de até 120 Hz, animações do Android **desligadas** e economia de bateria **ligada**. Por isso o movimento usa o relógio de quadros, nunca as animações do sistema.

- **Ativação por voz (0.19):** trechos do som são projetados pelos pesos de `res/raw/ouvido.bin` e comparados com moldes do dono; o limite sai da leitura dele. Com cinco vozes sintéticas, deixando uma de fora: nome sozinho perto de 100%, dentro de frases difíceis 82%, com 3,5% de engano em frases escolhidas para confundir. O método antigo, nas mesmas condições, acertava cerca de 60% com 12%. Histórico do método antigo: MFCC e alinhamento no tempo. Foram testados antes o detector de palavras do sherpa (1 acerto em 280) e o Whisper (não escreve o nome); por isso o molde. Com cinco vozes sintéticas e quatro moldes: 90 a 94 acertos em 100 e 1 a 2 enganos em 155 frases, das quais metade foi escolhida por soar parecido.
- `provas/` tem cinco roteiros: `instalar_e_atualizar.py`, `conversar.py`, `guardar.py`, `turma.py` (agentes, corpos e aviso escondido) e `mexer.py`, este com um WhatsApp e um TikTok de mentira (`falso/`). O primeiro roda em um Android emulado a cada mudança: instala, guarda, derruba, mede, recusa outra chave e atualiza por cima.
- Mudar o `versionName` no ramo `principal` compila, prova, assina com o segredo `KOURAN_ASSINATURA` e publica o APK. Autorizado pelo dono em 31/12/2026. Só a chave de `assinatura/certificado.txt` é aceita.
