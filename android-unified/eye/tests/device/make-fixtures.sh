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
# Distinct frame order, directional stripes and a real audio track for the reverse smoke check.
ffmpeg -y -hide_banner -loglevel error \
 -f lavfi -i "color=red:size=320x180:rate=30:duration=1" \
 -f lavfi -i "color=lime:size=320x180:rate=30:duration=1" \
 -f lavfi -i "color=blue:size=320x180:rate=30:duration=1" \
 -f lavfi -i "sine=f=440:r=48000:duration=3" \
 -filter_complex "[0:v][1:v][2:v]concat=n=3:v=1:a=0,drawbox=y=0:w=iw:h=25:color=white:t=fill,drawbox=y=155:w=iw:h=25:color=black:t=fill[v]" \
 -map "[v]" -map 3:a -c:v libx264 -pix_fmt yuv420p -g 30 -color_primaries bt709 -color_trc bt709 -colorspace bt709 \
 -c:a aac -ac 2 "$out/reverse.mp4"
