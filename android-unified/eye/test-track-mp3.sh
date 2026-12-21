#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${LAME_INCLUDE:?Set LAME_INCLUDE to the directory containing upstream lame.h}"
: "${LAME_HOST_LIBRARY:?Set LAME_HOST_LIBRARY to the shared Host LAME 3.100 library}"
: "${JAVA_HOME:?Set JAVA_HOME to Linux JDK}"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/fixtures"
cc -shared -fPIC -O2 -Wall -Wextra -Werror \
 -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" -I"$LAME_INCLUDE" \
 native/andrik_mp3_jni.c "$LAME_HOST_LIBRARY" -o "$tmp/libandrik_mp3.so"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$tmp" code/{TrackLoudness,TrackMp3}.java tests/{TrackLoudnessTest,TrackMp3Test}.java
"$JAVA_HOME/bin/java" -cp "$tmp" com.andrikmetal.eyelocal.TrackLoudnessTest "$tmp/fixtures"
"$JAVA_HOME/bin/java" -Djava.library.path="$tmp" -cp "$tmp" com.andrikmetal.eyelocal.TrackMp3Test "$tmp/fixtures"
for f in "$tmp"/fixtures/*.mp3; do
 bit=$(ffprobe -v error -select_streams a:0 -show_entries stream=codec_name,bit_rate -of csv=p=0 "$f")
 [[ $bit == mp3,320000 ]] || { echo "$f: $bit"; exit 1; }
 rp=$(ffmpeg -hide_banner -nostdin -i "$f" -af ebur128=peak=true -f null - 2>&1 | sed -n '/Summary:/,$p')
 read -r lufs peak < <(awk '/I: +[-.0-9]+ LUFS/{l=$2} /Peak: +[-.0-9]+ dBFS/{p=$2} END {print l,p}' <<<"$rp")
 expected="-${f##*_}"; expected="${expected%LUFS.mp3}"
 awk -v t="$expected" -v l="$lufs" -v p="$peak" -v f="$(basename "$f")" 'BEGIN{if(l=="" || p=="" || l < t-.3 || l > t+.3 || p > -1){print f ": " l " LUFS (target " t "), " p " dBTP";exit 1}}'
done
echo "FFmpeg/FFprobe: all fixture MP3 files are 320 kbps at −14/−15/−16 ±0.3 LUFS, peaks ≤−1 dBTP."
