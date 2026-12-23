#!/usr/bin/env bash
# Offline parser tests. No real keystore, APK, package manager or installer is used.
set -euo pipefail
cd "$(dirname "$0")"
tmp="$(mktemp -d)"
trap 'rm -rf -- "$tmp"' EXIT
export HOME="$tmp/home" ANDROID_HOME="$tmp/android"
tools="$ANDROID_HOME/build-tools/35.0.0"
mkdir -p "$tools" "$HOME/storage/downloads"
export PATH="$tools:$PATH"
export EYE_PREVIOUS_APK="$tmp/previous.apk" EYE_KEYSTORE="$tmp/fake.jks"
unset EYE_KEY_ALIAS
touch "$EYE_PREVIOUS_APK" "$EYE_KEYSTORE"
cp termux-update-159.sh "$tmp/install.sh"
name=ANDRIK-Unified-159-unsigned.apk
printf 'fixture' > "$tmp/$name"
(cd "$tmp" && sha256sum "$name" > "$name.sha256")
cat > "$tools/aapt" <<'STUB'
#!/usr/bin/env bash
version=159
if [[ "$3" == "$EYE_PREVIOUS_APK" ]]; then version=158; fi
echo "package: name='com.andrikmetal.eyelocal.v8.preview' versionCode='$version'"
STUB
cat > "$tools/apksigner" <<'STUB'
#!/usr/bin/env bash
set -eu
if [[ "$1" == sign ]]; then
  while [[ "$1" != --out ]]; do shift; done
  printf 'fixture' > "$2"
  exit 0
fi
[[ "$1" == verify && "$2" == --print-certs ]]
if [[ "$3" == "$EYE_PREVIOUS_APK" ]]; then
  printf '%s\n' "$BEFORE"
else
  printf '%s\n' "$AFTER"
fi
exit "$VERIFY_STATUS"
STUB
cat > "$tools/termux-open" <<'STUB'
#!/usr/bin/env bash
touch "$HOME/installer-requested"
STUB
chmod +x "$tools/"*
run(){
  local expected=$1
  export BEFORE=$2 AFTER=$3 VERIFY_STATUS=${4:-0}
  rm -f -- "$HOME/installer-requested"
  if bash "$tmp/install.sh" >"$tmp/log" 2>&1; then
    [[ "$expected" == ok && -f "$HOME/installer-requested" ]] || { cat "$tmp/log"; exit 1; }
  else
    [[ "$expected" == fail && ! -f "$HOME/installer-requested" ]] || { cat "$tmp/log"; exit 1; }
  fi
  if bash check-update.sh "$EYE_PREVIOUS_APK" "$tmp/$name" >"$tmp/log" 2>&1; then
    [[ "$expected" == ok ]] || { cat "$tmp/log"; exit 1; }
  else
    [[ "$expected" == fail ]] || { cat "$tmp/log"; exit 1; }
  fi
}
a=$(printf 'a%.0s' {1..64})
b=$(printf 'b%.0s' {1..64})
legacy="Signer #1 certificate SHA-256 digest: $a"
v2="V2 Signer: certificate SHA-256 digest: $a"
v3="V3.0 Signer: certificate SHA-256 digest: $a"
run ok "$legacy" "$legacy"
run ok "$v3" "$v3"
run ok "V3.0 Signer #1 (minSdkVersion=34, maxSdkVersion=2156483647): certificate SHA-256 digest: $a" "$legacy"
run ok "$legacy" "  V3.1 Signer (minSdkVersion=34, maxSdkVersion=35): certificate SHA-256 digest: $a"
run ok "$legacy" "$v3"
run ok "$v2" "$v3"
run ok "$v2"$'\n'"$v3" "$legacy"
run ok "V3.1 Signer: certificate SHA-256 digest: ${a^^}" "$v3"
run fail "$legacy" "V3.0 Signer: certificate SHA-256 digest: $b"
run fail "$v3" "$v3"$'\n'"Signer #2 certificate SHA-256 digest: $b"
run fail "V3.0 Signer: public key SHA-256 digest: $a" "$legacy"
run fail "Source Stamp Signer: certificate SHA-256 digest: $a" "$v3"
run fail "V3.0 Signer: certificate SHA-256 digest: 123" "$v3"
run fail "" "$legacy"
run fail "$legacy" "$v3" 1
echo 'PASS: installer and update checker accept SDK 35/37 output and reject invalid or mismatched certificates.'
