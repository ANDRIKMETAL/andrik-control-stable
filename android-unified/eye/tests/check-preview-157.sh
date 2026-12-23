#!/usr/bin/env bash
# Requires the normal app build prerequisites, Python 3 and FFmpeg.
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
bash tests/device/make-fixtures.sh "$work"
for color in red blue; do
  ffmpeg -hide_banner -loglevel error -i "$work/$color.mp4" -vn -ac 1 -ar 16000 -t 2.4 -f s16le "$work/$color.pcm"
done
export ANDRIK_PREVIEW_157_DIR="$work"
"${GRADLE_BIN:-gradle}" --no-daemon --console plain "$@" -PeyeRobolectric=true testReleaseUnitTest --rerun-tasks --tests '*157*'
python3 - "$work" <<'PY'
import sys, wave
from pathlib import Path
root = Path(sys.argv[1])
for color, hz in [('red', 440), ('blue', 880)]:
    with wave.open(str(root / f'preview-{hz}.wav'), 'rb') as wav:
        assert (wav.getframerate(), wav.getnchannels(), wav.getnframes()) == (16000, 1, 38400)
        assert wav.readframes(wav.getnframes()) == (root / f'{color}.pcm').read_bytes()
    print(f'PASS {color}: {hz} Hz, 38400 equal PCM frames')
PY
