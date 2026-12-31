# Estado

**Etapa 1, fundação: aprovada** em 31/12/2026. No POCO, 0.1.0 → 0.1.1 por cima, com os dados mantidos.

**Etapa 2, medições: em andamento.** A 0.2.0 mede animação, microfone, alto-falante, eco e vozes do Android. Falta medir vozes neurais, reconhecimento de fala e modelos de conversa no aparelho.

**Etapas 3 a 8: escritas e provadas no Android emulado, ainda sem teste no POCO.**

| Versão | Etapa | O que falta medir no celular |
|---|---|---|
| 0.3.0 | Núcleo Vivo | Fluidez e bateria |
| 0.4.0 | Conversa e modelos grátis com troca automática | Os serviços de verdade, com as chaves do dono |
| 0.5.0 | Perguntar por voz e ouvir | Microfone e voz do aparelho |
| 0.6.0 | Chamada com interrupção | Eco do alto-falante |
| 0.7.0 | Memória autorizada, jeito de falar, busca no passado | Se os modelos sugerem lembranças úteis |

A 0.7.0 junta da 0.4.0 em diante em um só APK.

**POCO X6 Pro medido** (HyperOS OS3.0.10, Android 16): 7,7 GB de memória com 2,4 livres, tela de até 120 Hz, animações do Android **desligadas** e economia de bateria **ligada**. Por isso o movimento usa o relógio de quadros, nunca as animações do sistema.

- `provas/instalar_e_atualizar.py` roda em um Android emulado a cada mudança: instala, guarda, derruba, mede, recusa outra chave e atualiza por cima.
- Mudar o `versionName` no ramo `principal` compila, prova, assina com o segredo `KOURAN_ASSINATURA` e publica o APK. Autorizado pelo dono em 31/12/2026. Só a chave de `assinatura/certificado.txt` é aceita.
