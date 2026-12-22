#!/usr/bin/env bash
# Use only the existing MemePulse signing key. No new debug identity is silently generated.
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
[ -n "$SDK" ] || { echo 'Define ANDROID_HOME o ANDROID_SDK_ROOT.' >&2; exit 1; }
: "${MEMEPULSE_KEYSTORE:?Falta ruta del almacén privado}"
: "${MEMEPULSE_STOREPASS:?Falta contraseña del almacén}"
: "${MEMEPULSE_KEYPASS:?Falta contraseña de la clave}"
: "${MEMEPULSE_KEY_ALIAS:=androiddebugkey}"
BT="$SDK/build-tools/35.0.0"
source_apk=${1:-build/MemePulse-unsigned.apk}
dest_apk=${2:-build/MemePulse.apk}
export MEMEPULSE_STOREPASS MEMEPULSE_KEYPASS MEMEPULSE_KEY_ALIAS
if [ -e "$dest_apk" ]; then echo "El archivo de destino ya existe." >&2; exit 1; fi
"$BT/apksigner" sign --ks "$MEMEPULSE_KEYSTORE" --ks-key-alias "$MEMEPULSE_KEY_ALIAS" \
  --ks-pass env:MEMEPULSE_STOREPASS --key-pass env:MEMEPULSE_KEYPASS --v4-signing-enabled false --out "$dest_apk" "$source_apk"
fingerprint=$("$BT/apksigner" verify --print-certs "$dest_apk" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p')
expected=1587807f700b816160a6e04652531a48b17da76e9d44c0170b3d220a361b22bb
if [ "$fingerprint" != "$expected" ]; then rm -f "$dest_apk"; echo 'Firma distinta de la original: no es una actualización compatible.' >&2; exit 1; fi
echo 'Firma original de MemePulse verificada.'
