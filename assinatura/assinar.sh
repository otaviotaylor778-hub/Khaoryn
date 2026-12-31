#!/usr/bin/env bash
# Uso: KOURAN_ASSINATURA no ambiente; bash assinar.sh ENTRADA.apk SAIDA.apk
set -euo pipefail
die() { printf '::error::%s\n' "$*" >&2; exit 1; }
aqui=$(cd "$(dirname "$0")" && pwd)
segredo=$(tr -d '[:space:]' <<< "${KOURAN_ASSINATURA:-}")
[[ -n "$segredo" ]] || die 'Falta o segredo KOURAN_ASSINATURA no repositório.'
IFS=. read -r marca privada certificado sobra <<< "$segredo"
[[ "$marca" == kouran1 && -n "$certificado" && -z "$sobra" ]] || die 'O segredo KOURAN_ASSINATURA está incompleto. Copie o texto inteiro.'
sdk=$(ls -d "${ANDROID_HOME:?}"/build-tools/* | sort -V | tail -1)
pasta=$(mktemp -d); trap 'rm -rf "$pasta"' EXIT
(umask 077; base64 -d <<< "$privada" > "$pasta/chave.pk8"; base64 -d <<< "$certificado" > "$pasta/cert.der") 2>/dev/null || die 'O segredo KOURAN_ASSINATURA está incompleto. Copie o texto inteiro.'
digital=$(sha256sum "$pasta/cert.der" | cut -d' ' -f1)
# Depois da primeira versão, só a mesma chave é aceita: outra impediria a atualização.
esperado="${ESPERADO-$(cat "$aqui/certificado.txt" 2>/dev/null || true)}"
[[ -z "$esperado" || "$esperado" == "$digital" ]] || die "Chave diferente da usada no app instalado ($digital)."
"$sdk/zipalign" -f -P 16 4 "$1" "$pasta/alinhado.apk"
"$sdk/apksigner" sign --key "$pasta/chave.pk8" --cert "$pasta/cert.der" --out "$2" "$pasta/alinhado.apk"
rm -f "$2.idsig"
"$sdk/apksigner" verify --print-certs "$2" | grep -q "$digital" || die 'O APK não ficou com a assinatura esperada.'
printf '::notice title=Assinatura::%s\n' "$digital"
