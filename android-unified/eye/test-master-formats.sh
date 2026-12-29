#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -d "$tmp" code/Compat166.java code/MasterFormats.java tests/MasterFormatsTest.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp "$tmp" com.andrikmetal.eyelocal.MasterFormatsTest "$tmp"
for channels in stereo mono; do
  wav=reference.wav; [[ $channels == stereo ]] || wav=mono.wav
  ffmpeg -v error -i "$tmp/$channels.flac" -codec:a pcm_s24le -f s24le "$tmp/$channels.flac.pcm"
  ffmpeg -v error -i "$tmp/$wav" -codec:a pcm_s24le -f s24le "$tmp/$channels.wav.pcm"
  cmp "$tmp/$channels.flac.pcm" "$tmp/$channels.wav.pcm"
done
assertfmt(){
 [[ $(ffprobe -v error -select_streams a:0 -show_entries stream=codec_name,sample_rate,channels -of csv=p=0 "$tmp/$1") == "$2" ]]
}
assertfmt reference.wav pcm_s24le,48000,2
assertfmt float.wav pcm_f32le,48000,2
assertfmt sixteen.wav pcm_s16le,96000,2
assertfmt down.wav pcm_f32le,44100,1
assertfmt stereo.flac flac,48000,2
assertfmt mono.flac flac,44100,1
for f in stereo.flac float.wav; do
 tags=$(ffprobe -v error -show_entries format_tags=title,artist -of default=nw=1 "$tmp/$f")
 grep -F 'Вне имён' <<<"$tags"
 grep -F 'ANDRIK' <<<"$tags"
done
echo 'FFmpeg independently confirmed FLAC bit identity, all codecs, rates and tags.'
