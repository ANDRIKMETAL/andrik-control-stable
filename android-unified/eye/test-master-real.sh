#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?SDK path required}" "${JAVA_HOME:?JDK path required}" "${LAME_INCLUDE:?directory containing lame.h}" "${LAME_HOST_LIBRARY:?host LAME shared library path}"
a=$(realpath "$1"); b=$(realpath "$2"); T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
orig=$(sha256sum "$a" "$b")
ffmpeg -nostdin -loglevel error -i "$a" -t 45 -ac 2 -ar 44100 -f f32be "$T/a.pcm"
ffmpeg -nostdin -loglevel error -i "$b" -t 45 -ac 2 -ar 44100 -c:a pcm_s24le "$T/source-b.wav"
ffmpeg -nostdin -loglevel error -i "$T/source-b.wav" -f f32be "$T/b.pcm"
cc -shared -fPIC -O2 -Wall -Wextra -Werror -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" -I"$LAME_INCLUDE" \
 native/andrik_mp3_jni.c "$LAME_HOST_LIBRARY" -o "$T/libandrik_mp3.so"
j="$ANDROID_HOME/platforms/android-35/android.jar"
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -cp "$j" -d "$T" code/Compat166.java code/{MasterWav,MasterSignal,MasterBackend,AlbumTags163,MasterPresets,MasterAnalysis,MasterDsp,MasterFormats,MasterContent,AudioMarkerResampler,TrackLoudness,TrackMp3,TrackLevelBatch,TrackLevelDecoder}.java tests/MasteringRealTest.java
"$JAVA_HOME/bin/java" -Djava.library.path="$T" -cp "$T:$j" com.andrikmetal.eyelocal.MasteringRealTest "$T"
metrics(){
 local f=$1
 ffmpeg -hide_banner -nostdin -i "$f" -af ebur128=peak=true -f null - 2>&1 | sed -n '/Summary:/,$p' |
  awk '/I: +[-.0-9]+ LUFS/{l=$2} /Peak: +[-.0-9]+ dBFS/{p=$2} END {print l,p}'
}
for name in single-a.wav single-a-192.mp3 single-a-320.mp3 album-a.flac album-b.flac; do
 read -r l p < <(metrics "$T/$name")
 printf '%s: %s LUFS / %s dBTP\n' "$name" "$l" "$p"
 awk -v peak="$p" 'BEGIN{if(peak=="" || peak>-1)exit 1}'
 if [[ $name == single* ]]; then awk -v lu="$l" 'BEGIN{if(lu=="" || lu< -14.4 || lu> -13.6)exit 1}';fi
done
# Measure album source excerpts using explicit raw input parameters.
raw_i(){ ffmpeg -hide_banner -nostdin -f f32be -ac 2 -ar 44100 -i "$1" -af ebur128 -f null - 2>&1 | sed -n '/Summary:/,$p' | awk '/I: +[-.0-9]+ LUFS/{l=$2} END{print l}'; }
oa=$(raw_i "$T/a.pcm"); ob=$(raw_i "$T/b.pcm")
read -r ea pa < <(metrics "$T/album-a.flac"); read -r eb pb < <(metrics "$T/album-b.flac")
awk -v oa="$oa" -v ob="$ob" -v ea="$ea" -v eb="$eb" 'BEGIN {d=oa-ob-(ea-eb); if(d<-.25 || d>.25)exit 1}'
for k in 192 320; do
 v=$(ffprobe -v error -select_streams a:0 -show_entries stream=codec_name,bit_rate -of csv=p=0 "$T/single-a-$k.mp3");[[ $v == "mp3,${k}000" ]]
done
[[ "$orig" == "$(sha256sum "$a" "$b")" ]]
echo "PASS: real MP3/WAV, adaptive DSP, preset settings roundtrip, MP3/WAV/FLAC, album relative levels, cancellation, originals unchanged."
