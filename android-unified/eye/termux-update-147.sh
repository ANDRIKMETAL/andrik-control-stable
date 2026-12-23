#!/data/data/com.termux/files/usr/bin/bash
# Local update of ANDRIK Unified. No key generation, network access or uninstall.
set -euo pipefail
umask 077
unset CDPATH
base="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
app=com.andrikmetal.eyelocal.v8.preview
version=147
name=ANDRIK-Unified-147-unsigned.apk
input="$base/$name"
die(){ printf '\n%s\n' "$*" >&2; exit 1; }
for tool in apksigner aapt sha256sum; do
  command -v "$tool" >/dev/null || die 'Выполни pkg install unzip apksigner aapt и снова запусти скрипт.'
done
[[ -r "$input" && -r "$input.sha256" ]] || die 'Распакуй весь архив вместе с APK и файлом .sha256.'
echo 'Проверяю APK и идентификатор приложения…'
read -r expected entry < "$input.sha256"
[[ "$entry" == "$name" ]] || die 'Контрольная сумма относится к другому файлу.'
[[ "$expected" =~ ^[a-f0-9]{64}$ ]] || die 'Нет корректной контрольной суммы.'
printf '%s  %s\n' "$expected" "$input" | sha256sum -c - || die 'Файл повреждён. Скачай архив заново.'
metadata(){
  aapt dump badging "$1" | sed -n "s/^package: name='\([^']*\)' versionCode='\([^']*\)'.*/\1 \2/p"
}
signer(){
  # Older SDKs print "Signer #1", newer ones "V3.0 Signer:" or "V2 Signer:".
  # Keep the verified certificate hashes only, never the public key or source stamp.
  apksigner verify --print-certs "$1" |
    sed -nE 's/^[[:space:]]*(V[0-9]+([.][0-9]+)?[[:space:]]+)?Signer([[:space:]]+#[0-9]+)?([[:space:]]+\([^)]*\))?:?[[:space:]]+certificate SHA-256 digest:[[:space:]]+([[:xdigit:]]{64})[[:space:]]*$/\5/p' |
    tr 'A-F' 'a-f' | LC_ALL=C sort -u
}
[[ "$(metadata "$input")" == "$app $version" ]] || die 'Ожидался ANDRIK Unified 147. Подпись отменена.'
prior="${EYE_PREVIOUS_APK:-}"
if [[ -z "$prior" && -x /system/bin/pm ]]; then
  prior="$(/system/bin/pm path "$app" 2>/dev/null | sed -n 's/^package:\(.*\/base\.apk\)$/\1/p' || true)"
  [[ -f "$prior" && -r "$prior" ]] || prior=
fi
oldcert=
if [[ -n "$prior" ]]; then
  [[ -f "$prior" && -r "$prior" ]] || die 'Предыдущий APK недоступен. Проверь EYE_PREVIOUS_APK.'
  read -r oldapp oldversion <<<"$(metadata "$prior")"
  [[ "$oldapp" == "$app" && "$oldversion" =~ ^[0-9]+$ ]] || die 'Предыдущий APK относится к другому пакету.'
  (( oldversion < version )) || die "Уже есть версия $oldversion. Для обновления нужен номер выше."
  oldcert="$(signer "$prior")" || die 'Не удалось проверить подпись предыдущего APK.'
  [[ -n "$oldcert" ]] || die 'Не удалось прочитать сертификат предыдущего APK.'
  printf 'Сравню сертификат с версией %s.\n' "$oldversion"
else
  echo 'Прежний APK недоступен Termux. Сравню с ранее проверенным сертификатом ANDRIK.'
  oldcert=317c1a1a3c9153d3fc9e3971b1f1197008315cfb291637e5d63b705c62ca4dcc
fi

ks="${EYE_KEYSTORE:-}"
if [[ -z "$ks" && -r "$HOME/.andrik-unified-preview-signing/identity/owner.p12" ]]; then
  ks="$HOME/.andrik-unified-preview-signing/identity/owner.p12"
  echo "Найден прежний ключ Unified."
fi
if [[ -z "$ks" ]]; then
  echo 'Нужен прежний ключ Unified, которым подписан установленный ANDRIK.'
  echo 'Введи путь к файлу ключа. Для списка имён хранилищ в Termux введи знак ?'
  IFS= read -e -r -p 'Путь или ? > ' ks || die 'Подпись отменена.'
  if [[ "$ks" == '?' ]]; then
    files=()
    while IFS= read -r -d '' item; do
      files+=("$item")
      printf '  %d) %s\n' "${#files[@]}" "$item"
    done < <(find "$HOME" -maxdepth 5 -type f \( -iname '*.jks' -o -iname '*.keystore' -o -iname '*.p12' -o -iname '*.pfx' \) ! -iname 'debug.keystore' -print0 2>/dev/null)
    if (( ${#files[@]} )); then
      IFS= read -e -r -p 'Номер прежнего ключа или полный путь > ' ks || die 'Подпись отменена.'
      if [[ "$ks" =~ ^[1-9][0-9]{0,3}$ ]]; then
        (( ks<=${#files[@]} )) || die 'Такого номера нет.'
        ks="${files[ks-1]}"
      fi
    else
      IFS= read -e -r -p 'Совпадений нет. Введи полный путь > ' ks || die 'Подпись отменена.'
    fi
  fi
fi
case "$ks" in
  '~/'*) ks="$HOME/${ks:2}" ;;
  '$HOME/'*) ks="$HOME/${ks:6}" ;;
  /*|'') ;;
  *) [[ -f "$ks" ]] || ks="$HOME/$ks" ;;
esac
[[ -f "$ks" && -r "$ks" ]] || die 'Прежний ключ не найден. Не удаляй ANDRIK и не создавай новый ключ.'
[[ "${ks##*/}" != debug.keystore ]] || die 'Нужен прежний ключ Unified. Отладочный ключ не подходит.'
alias_args=()
if [[ -n "${EYE_KEY_ALIAS:-}" ]]; then alias_args=(--ks-key-alias "$EYE_KEY_ALIAS"); fi
printf 'Подписываю локально. Пароль введи только в запросе apksigner.\n'
stage="$(mktemp -d "$base/.sign-XXXXXX")"
signed="$stage/signed.apk"
trap 'rm -f -- "$signed" "$signed.idsig"; rmdir -- "$stage" 2>/dev/null || true' EXIT
if ! apksigner sign --ks "$ks" "${alias_args[@]}" --v4-signing-enabled false --out "$signed" "$input"; then
  die 'Подпись прервана. Проверь пароль. Если в хранилище несколько ключей, укажи EYE_KEY_ALIAS с прежним именем ключа.'
fi
newcert="$(signer "$signed")" || die 'Новый APK не прошёл проверку подписи.'
[[ -n "$newcert" && "$(metadata "$signed")" == "$app $version" ]] || die 'Не удалось подтвердить подпись и номер выпуска.'
[[ -z "$oldcert" || "$oldcert" == "$newcert" ]] || die 'Сертификаты не совпали. Установка остановлена. Сохрани прежний ANDRIK.'
echo 'Подпись APK проверена.'
downloads="$HOME/storage/downloads"
[[ -d "$downloads" && -w "$downloads" ]] || downloads=/sdcard/Download
[[ -d "$downloads" && -w "$downloads" ]] || downloads="$base"
out="$downloads/ANDRIK-Unified-147-signed.apk"
if [[ -e "$out" || -L "$out" ]]; then
  out="$downloads/ANDRIK-Unified-147-signed-$(date +%Y%m%d-%H%M%S)-$$.apk"
fi
(set -C; cat "$signed" > "$out") || die 'Не удалось сохранить копию. Проверь свободное место и доступ к загрузкам.'
srcsum="$(sha256sum "$signed")"
dstsum="$(sha256sum "$out")"
[[ "${srcsum%% *}" == "${dstsum%% *}" ]] || die 'Ошибка проверки сохранённой копии. Не устанавливай этот файл.'
printf '\nГотово. Файл для установки\n%s\n' "$out"
echo 'Если Android предлагает обновить ANDRIK, нажми «Обновить». Старое приложение не удаляй.'
if command -v termux-open >/dev/null; then
  termux-open --view --content-type application/vnd.android.package-archive "$out" ||
    echo 'Открой подписанный APK через «Файлы» → «Загрузки».'
fi
