#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/fixtures"
javac -encoding UTF-8 -d "$tmp" code/TrackLoudness.java tests/TrackLoudnessTest.java
java -cp "$tmp" com.andrikmetal.eyelocal.TrackLoudnessTest "$tmp/fixtures"
if command -v ffmpeg >/dev/null; then
 for wav in "$tmp"/fixtures/*.wav; do
  report=$(ffmpeg -nostdin -hide_banner -i "$wav" -af ebur128=peak=true -f null - 2>&1 | sed -n '/Summary:/,$p')
  read -r lufs peak < <(awk '/I: +[-.0-9]+ LUFS/{l=$2} /Peak: +[-.0-9]+ dBFS/{p=$2} END {print l,p}' <<<"$report")
  expected="-${wav##*_}"; expected="${expected%LUFS.wav}"
  awk -v t="$expected" -v l="$lufs" -v p="$peak" -v f="$(basename "$wav")" 'BEGIN{if(l==" " || l=="" || p=="" || l < t-.3 || l > t+.3 || p > -1){print f ": " l " LUFS (target " t "), " p " dBTP";exit 1}}'
 done
 echo "FFmpeg EBU R128: all exported fixtures are −14/−15/−16 ±0.3 LUFS, peaks ≤−1 dBTP."
fi
