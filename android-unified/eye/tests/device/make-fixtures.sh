#!/usr/bin/env bash
set -euo pipefail
out="${1:?pass an output directory}"
mkdir -p "$out"
for color in red blue; do
 freq=440; [[ $color == red ]] || freq=880
 ffmpeg -y -hide_banner -loglevel error -f lavfi -i "color=$color:size=320x180:rate=25" \
   -f lavfi -i "sine=f=$freq:r=48000" -t 2.4 -c:v libx264 -pix_fmt yuv420p -g 25 \
   -color_primaries bt709 -color_trc bt709 -colorspace bt709 -c:a aac -ac 2 "$out/$color.mp4"
done
