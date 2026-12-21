#!/usr/bin/env bash
# Independent cross-check against the host FFmpeg ebur128 filter on real WAV/MP3 containers.
set -euo pipefail
cd "$(dirname "$0")"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
javac -encoding UTF-8 -d "$TMP" code/MasterAnalysis.java tests/MasterAnalysisTest.java
CLASS=com.andrikmetal.eyelocal.MasterAnalysisTest
java -cp "$TMP" "$CLASS"
command -v ffmpeg >/dev/null
ffmpeg -v error -f lavfi -i "aevalsrc='(0.06+0.44*gte(t,10))*sin(2*PI*997*t)|0.8*(0.06+0.44*gte(t,10))*sin(2*PI*997*t+0.6)':s=48000:d=24" \
 -c:a pcm_f32le "$TMP/program.wav"
ffmpeg -v error -i "$TMP/program.wav" -c:a libmp3lame -b:a 320k "$TMP/program.mp3"
for f in "$TMP/program.wav" "$TMP/program.mp3"; do
 read -r got_i got_s got_lra got_peak < <(ffmpeg -v error -i "$f" -f f32le -acodec pcm_f32le pipe:1 | java -cp "$TMP" "$CLASS" 48000 2)
 reference="$(ffmpeg -nostats -i "$f" -af ebur128=peak=true -f null - 2>&1)"
 read -r want_i want_lra want_peak < <(awk '
  /Summary:/ {s=1}
  s && $1=="I:" {ii=$2}
  s && $1=="LRA:" {lra=$2}
  s && $1=="Peak:" {p=$2}
  END { if (ii==""||lra==""||p=="") exit 1; print ii,lra,p }
 ' <<<"$reference")
 want_s="$(awk '
  / t: / {for(i=1;i<=NF;i++) if($i=="S:"){k=$(i+1)+0;if(!seen||k>m){m=k;seen=1}}}
  END {if(!seen)exit 1;print m}
 ' <<<"$reference")"
 awk -v file="$(basename "$f")" -v i="$got_i" -v s="$got_s" -v l="$got_lra" -v p="$got_peak" \
 -v wi="$want_i" -v ws="$want_s" -v wl="$want_lra" -v wp="$want_peak" '
  function abs(x){return x<0?-x:x}
  BEGIN {
   printf "%s Java / FFmpeg (I, S max, LRA, dBTP): %.2f / %.2f, %.2f / %.2f, %.2f / %.2f, %.2f / %.2f\n",file,i,wi,s,ws,l,wl,p,wp;
   if(abs(i-wi)>.15||abs(s-ws)>.15||abs(l-wl)>.35||abs(p-wp)>.20)exit 1;
  }
 '
done
