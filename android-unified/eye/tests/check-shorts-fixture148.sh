#!/bin/bash
# Non-destructive 60s maximum functional probe. Usage: bash tests/check-shorts-fixture148.sh INPUT.mp4 [FROM_SECONDS [DURATION_SECONDS]]
set -euo pipefail
input=$(realpath "${1:?Pass a widescreen MP4 with sound}")
from=${2:-0}; length=${3:-60}
cd "$(dirname "$0")/.."
temp=$(mktemp -d); trap 'rm -rf -- "$temp"' EXIT
readarray -t wh < <(ffprobe -v error -select_streams v:0 -show_entries stream=width,height -of default=nk=1:nw=1 "$input")
read -r aspect start < <(awk -v w="${wh[0]}" -v h="${wh[1]}" -v t="$from" 'BEGIN{print w/h, int(t*1000)}')
ffmpeg -nostdin -loglevel error -ss "$from" -i "$input" -t "$length" -vf 'fps=20:start_time=0,scale=72:40' -an -pix_fmt rgb24 -f rawvideo "$temp/pixels"
ffmpeg -nostdin -loglevel error -ss "$from" -i "$input" -t "$length" -vn -ac 1 -ar 16000 -f f32le "$temp/audio"
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -d "$temp" code/{ShortsFraming,ShortsComposition,ShortsPunch}.java tests/host/ShortsFixture148.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp "$temp" com.andrikmetal.eyelocal.ShortsFixture148 "$temp/pixels" "$temp/audio" "$aspect" "$start"
