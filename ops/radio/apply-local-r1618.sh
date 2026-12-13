#!/bin/bash
set -Eeuo pipefail
exec 9>/run/lock/andrik-radio-deploy.lock
flock -w 30 9
cd /opt/andrik-radio/radio247
unit=andrik-radio.service
systemctl is-active --quiet "$unit"
test -f server.mjs && test ! -L server.mjs
dir=$(mktemp -d .r1618.XXXXXXXX)
trap 'rm -f "$dir/server.mjs" "$dir/original.mjs"; rmdir "$dir"' EXIT
cp -p server.mjs "$dir/original.mjs"
cp -p server.mjs "$dir/server.mjs"
python3 - "$dir/server.mjs" <<'PY'
import sys,pathlib
p=pathlib.Path(sys.argv[1])
s=p.read_bytes()
changes=[(b'    pre+=`[${inputIndex}:v]fps=${VIDEO_FPS},setpts=PTS-STARTPTS,format=yuva420p[${prefix}src];`;\n', b'    pre+=`[${inputIndex}:v]format=yuva420p,fps=${VIDEO_FPS},setpts=PTS-STARTPTS[${prefix}src];`;\n'), (b'    chain+=`[cta${i}]fade=t=in:st=${st.toFixed(3)}:d=${CTA_FADE_SECONDS_R748.toFixed(2)}:alpha=1,fade=t=out:st=${fadeOutAt.toFixed(3)}:d=${CTA_FADE_SECONDS_R748.toFixed(2)}:alpha=1[ctaf${i}];`;\n', b'    // Keep absolute timestamps, but only run the alpha filters during this window.\n    const end=st+CTA_SHOW_SECONDS_R722;\n    chain+=`[cta${i}]trim=start=${st}:end=${end},fade=t=in:st=${st.toFixed(3)}:d=${CTA_FADE_SECONDS_R748.toFixed(2)}:alpha=1,fade=t=out:st=${fadeOutAt.toFixed(3)}:d=${CTA_FADE_SECONDS_R748.toFixed(2)}:alpha=1[ctaf${i}];`;\n'), (b"    chain+=`[${base}][ctaf${i}]overlay=x=W-w-${CTA_RIGHT_GAP_R767}:y=H-h-${CTA_BOTTOM_GAP_R748}:shortest=0:eval=init:format=yuv420:enable='between(t\\,${enA}\\,${enB})'[${out}];`;\n", b"    chain+=`[${base}][ctaf${i}]overlay=eof_action=pass:x=W-w-${CTA_RIGHT_GAP_R767}:y=H-h-${CTA_BOTTOM_GAP_R748}:shortest=0:eval=init:format=yuv420:enable='between(t\\,${enA}\\,${enB})'[${out}];`;\n"), (b"  const studioUiInputR1386=studioUiReadyR1386?['-thread_queue_size','4','-loop','1','-framerate','1','-i',LIVE_STUDIO_UI_FILE_R1386]:[];\n", b"  const studioUiInputR1386=studioUiReadyR1386?['-thread_queue_size','4','-framerate','1','-i',LIVE_STUDIO_UI_FILE_R1386]:[];\n")]
if all(s.count(new)==1 for old,new in changes):
    sys.exit('R1618 already applied. No restart.')
for old,new in changes:
    if s.count(old)!=1 or new in s:
        sys.exit('Unexpected FFmpeg code. No changes.')
    s=s.replace(old,new,1)
p.write_bytes(s)
PY
node --check "$dir/server.mjs"
backup=/var/backups/andrik-radio-deploy
mkdir -p "$backup"
save=$(mktemp "$backup/before-R1618-XXXXXXXX.mjs")
cat "$dir/original.mjs" > "$save"
echo "Backup: $save"
cmp "$dir/original.mjs" server.mjs
mv "$dir/server.mjs" server.mjs
if systemctl restart "$unit" && sleep 12 && systemctl is-active --quiet "$unit"; then
  echo 'R1618 installed with local changes. Radio active.'
  sha256sum server.mjs
else
  echo 'Restoring previous version'
  mv "$dir/original.mjs" server.mjs
  systemctl restart "$unit"
  exit 1
fi
