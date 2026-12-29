#!/usr/bin/env bash
# Build the distinct, offline Studio APK. Signing/distribution stays separate.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Укажи ANDROID_HOME (SDK 35)}"
bt="$ANDROID_HOME/build-tools/35.0.0"
mkdir -p assets
bash fetch-yamnet.sh
if [[ ! -s jni-libs/arm64-v8a/libandrik_mp3.so || ! -s jni-libs/x86_64/libandrik_mp3.so ]]; then bash fetch-build-mp3.sh; fi
"${GRADLE_BIN:-gradle}" --no-daemon --console plain assembleRelease
input="$(find build/outputs/apk/release -maxdepth 1 -name '*-unsigned.apk' -print -quit)"
[[ -f "$input" ]]
perm="$("$bt/aapt" dump permissions "$input")"
if grep -Eq 'android.permission.(INTERNET|RECORD_AUDIO|ACCESS_NETWORK_STATE|USE_BIOMETRIC|MANAGE_EXTERNAL_STORAGE)' <<<"$perm"; then
 echo 'Ошибка: автономная студия запрашивает лишний доступ.' >&2; exit 1
fi
printf 'Готов неподписанный отдельный APK: %s\n' "$input"
sha256sum "$input"
