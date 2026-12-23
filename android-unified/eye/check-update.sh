#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?Укажи ANDROID_HOME}"
[[ $# -eq 2 ]] || { echo "Использование: $0 ПРЕДЫДУЩИЙ.apk НОВЫЙ.apk" >&2; exit 2; }
bt="$ANDROID_HOME/build-tools/35.0.0"
metadata() { "$bt/aapt" dump badging "$1" | sed -n "s/^package: name='\([^']*\)' versionCode='\([^']*\)'.*/\1 \2/p"; }
fingerprints() {
  "$bt/apksigner" verify --print-certs "$1" |
    sed -nE 's/^[[:space:]]*(V[0-9]+([.][0-9]+)?[[:space:]]+)?Signer([[:space:]]+#[0-9]+)?([[:space:]]+\([^)]*\))?:?[[:space:]]+certificate SHA-256 digest:[[:space:]]+([[:xdigit:]]{64})[[:space:]]*$/\5/p' |
    tr 'A-F' 'a-f' | LC_ALL=C sort -u
}
read -r oldpkg oldver <<< "$(metadata "$1")"
read -r newpkg newver <<< "$(metadata "$2")"
oldsign="$(fingerprints "$1")"; newsign="$(fingerprints "$2")"
[[ -n "$oldsign" && -n "$newsign" ]] || { echo 'Не удалось проверить сертификаты APK.' >&2; exit 1; }
[[ "$oldpkg" == "$newpkg" ]] || { echo "Это разные приложения: $oldpkg и $newpkg. Установятся рядом." >&2; exit 1; }
[[ "$oldsign" == "$newsign" ]] || { echo "Ключи подписи не совпадают. Не удаляй установленный APK." >&2; exit 1; }
[[ "$oldver" =~ ^[0-9]+$ && "$newver" =~ ^[0-9]+$ ]] && (( 10#$newver > 10#$oldver )) || { echo 'Код версии нового APK должен быть выше.' >&2; exit 1; }
echo "APK совместимы для обычного обновления по идентификатору, коду версии и подписи. Проверка установки на Android нужна отдельно."
