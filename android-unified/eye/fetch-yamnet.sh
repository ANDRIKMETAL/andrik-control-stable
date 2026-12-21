#!/usr/bin/env bash
# Build-time provisioning only. The installed Android app never downloads the model.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p assets
model="assets/yamnet.tflite"
sha="4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf"
verify() { printf '%s  %s\n' "$sha" "$1" | sha256sum --status -c -; }
if [[ ! -f "$model" ]] || ! verify "$model"; then
 tmp="$(mktemp assets/yamnet-XXXXXX)"
 trap 'rm -f -- "$tmp"' EXIT
 curl -fsSL --retry 3 --max-time 90 \
  'https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/1/yamnet.tflite' \
  -o "$tmp"
 if ! verify "$tmp"; then
  echo 'Ошибка: контрольная сумма модели YAMNet не совпадает. Сборка остановлена.' >&2
  exit 1
 fi
 mv -f -- "$tmp" "$model"
fi
mkdir -p assets/licenses
cp third_party/yamnet/LICENSE.txt assets/licenses/YAMNet-Apache-2.0.txt
cp third_party/yamnet/NOTICE.txt assets/licenses/YAMNet-NOTICE.txt
