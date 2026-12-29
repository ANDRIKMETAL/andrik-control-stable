#!/usr/bin/env bash
# No network or songs; two repeatable filtered-noise, stereo calibration files.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?SDK path required}" "${JAVA_HOME:?JDK path required}" "${LAME_INCLUDE:?directory containing lame.h}" "${LAME_HOST_LIBRARY:?host LAME shared library path}"
T=$(mktemp -d);trap 'rm -rf "$T"' EXIT
for i in 1 2; do
 if [[ $i = 1 ]]; then color=pink; amp=.24; cut=10000; else color=white; amp=.59; cut=7200; fi
 ffmpeg -loglevel error -nostdin -f lavfi -i "anoisesrc=color=$color:sample_rate=44100:amplitude=$amp:duration=5:seed=$i" -af "lowpass=f=$cut" -ac 2 -f f32be "$T/$i.pcm"
done
orig=$(sha256sum "$T"/[12].pcm)
cc -shared -fPIC -O2 -Wall -Wextra -Werror -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" -I"$LAME_INCLUDE" native/andrik_mp3_jni.c "$LAME_HOST_LIBRARY" -o "$T/libandrik_mp3.so"
j="$ANDROID_HOME/platforms/android-35/android.jar"
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -cp "$j" -d "$T" code/Compat166.java code/{AlbumMaster,MasterWav,MasterSignal,MasterBackend,AlbumTags163,MasterPresets,MasterAnalysis,MasterDsp,MasterFormats,MasterContent,AudioMarkerResampler,TrackLoudness,TrackMp3,TrackLevelBatch,TrackLevelDecoder}.java tests/AlbumMaster163Files.java
"$JAVA_HOME/bin/java" -Djava.library.path="$T" -cp "$T:$j" com.andrikmetal.eyelocal.AlbumMaster163Files "$T"
for f in "$T"/[12].{mp3,flac}; do
 read -r l p < <(ffmpeg -hide_banner -nostdin -i "$f" -af ebur128=peak=true -f null - 2>&1 | sed -n '/Summary:/,$p' | awk '/I: +[-.0-9]+ LUFS/{l=$2} /Peak: +[-.0-9]+ dBFS/{p=$2} END{print l,p}')
 printf 'Independent FFmpeg ebur128: %s %s LUFS / %s dBTP\n' "$(basename "$f")" "$l" "$p"
 awk -v t="$(cat "$f.target")" -v l="$l" -v p="$p" 'BEGIN{if(p==""||p> -1.5||l==""||l<t-.5||l>t+.5)exit 1}'
 if [[ $f == *.mp3 ]]; then [[ $(ffprobe -v error -select_streams a:0 -show_entries stream=codec_name,bit_rate -of csv=p=0 "$f") == "mp3,320000" ]]; fi
done
[[ "$orig" == "$(sha256sum "$T"/[12].pcm)" ]]
echo 'PASS: 4 album outputs, LUFS and true peak remeasured, MP3 320 kbps and FLAC, originals unchanged.'
