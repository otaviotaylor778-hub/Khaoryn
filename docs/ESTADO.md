# Estado

**Etapa 1, fundação.** Versão 0.1.0. Falta a chave do dono e a aprovação no celular.

- App nativo com anotação de teste, histórico de versões, registro de quedas e "Copiar diagnóstico".
- `provas/instalar_e_atualizar.py` roda em um Android emulado a cada mudança.
- Uma tag `vX.Y.Z` compila, prova, assina com o segredo `KOURAN_ASSINATURA` e publica o APK. Depois da primeira, a impressão digital da chave vai para `assinatura/certificado.txt`, e outra chave passa a ser recusada.
