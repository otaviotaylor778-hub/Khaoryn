# Estado

**Etapa 1, fundação.** Versões 0.1.0 e 0.1.1 publicadas com a chave do dono. Falta a aprovação no celular.

- App nativo com anotação de teste, histórico de versões, registro de quedas e "Copiar diagnóstico".
- `provas/instalar_e_atualizar.py` roda em um Android emulado a cada mudança.
- Mudar o `versionName` no ramo `principal` compila, prova, assina com o segredo `KOURAN_ASSINATURA` e publica o APK. Autorizado pelo dono em 31/12/2026. Depois da primeira, a impressão digital da chave vai para `assinatura/certificado.txt`, e outra chave passa a ser recusada.
