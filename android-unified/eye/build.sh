#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Укажи ANDROID_HOME (SDK 35)}"
bt="$ANDROID_HOME/build-tools/35.0.0"
mkdir -p assets
bash fetch-yamnet.sh
if [[ ! -s jni-libs/arm64-v8a/libandrik_mp3.so || ! -s jni-libs/x86_64/libandrik_mp3.so ]]; then bash fetch-build-mp3.sh; fi
base64 -d sample.b64 > assets/test.mp4
for lang in rus eng; do
  if [[ ! -s assets/$lang.traineddata ]]; then
    curl -fsSL --retry 3 "https://raw.githubusercontent.com/tesseract-ocr/tessdata/3.04.00/$lang.traineddata" -o "assets/$lang.traineddata.tmp"
    mv "assets/$lang.traineddata.tmp" "assets/$lang.traineddata"
  fi
done
sha256sum -c <<'HASHES'
c0515c9f1e0c79e1069fcc05c2b2f6a6841fb5e1082d695db160333c1154f06d  assets/eng.traineddata
1800dcaf043e95007269f07168a12258cd8b87bf413769c2b5a3d5451e45cab4  assets/rus.traineddata
HASHES
"${GRADLE_BIN:-gradle}" --no-daemon --console plain assembleRelease
input=build/outputs/apk/release/eye-release-unsigned.apk
[[ -f "$input" ]] || input="$(find build/outputs/apk/release -maxdepth 1 -name '*-unsigned.apk' -print -quit)"
[[ -f "$input" ]]
"$bt/aapt" dump permissions "$input"
if ! "$bt/aapt" dump permissions "$input" | grep -q 'android.permission.INTERNET'; then echo 'Ошибка: для SFTP отсутствует разрешение INTERNET.' >&2; exit 1; fi
if [[ -z "${EYE_KEYSTORE:-}" ]]; then
  printf 'Собран неподписанный APK: %s\n' "$input"
  exit 0
fi
: "${EYE_STORE_PASSWORD:?Задай пароль в переменной EYE_STORE_PASSWORD}"
out="${EYE_OUT_APK:-EYE-Local-8-signed.apk}"
"$bt/apksigner" sign --ks "$EYE_KEYSTORE" --ks-key-alias "${EYE_KEY_ALIAS:-eye-local}" --ks-pass env:EYE_STORE_PASSWORD --out "$out" "$input"
"$bt/apksigner" verify --verbose --print-certs "$out"
sha256sum "$out"
