#!/usr/bin/env python3
"""Build a narrow, content-pinned radio patch. Dry runs never write to the VPS.

  python3 ops/radio/apply-r1661.py --bundle <R1660 server.mjs> > preflight.py
Only the generated file is intended for the existing radio deployment channel.
"""
from datetime import datetime
import argparse
import difflib
import hashlib
import json
import os
from pathlib import Path
import shutil
import stat
import subprocess
import sys
import time
from urllib.request import urlopen


SOURCE = Path('/opt/andrik-radio/radio247/server.mjs')
RADIO = 'andrik-radio.service'
BASE = '90eb753895872383aa9486ead495b1a12e7c5fcb065d43796dfc68a1f68e6b47'
LIVE = '53306e56055b555a0aff0341176e0931bd1674f6230a8b5be0ea41bf08eac38b'
TARGET = None
PACKAGE = None  # bundled only on the runner


def sha(data):
    return hashlib.sha256(data).hexdigest()


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def pieces(before, after):
    """Emit unique exact hunks, no fuzzy patching or line-number guesses."""
    a, b = before.splitlines(keepends=True), after.splitlines(keepends=True)
    for group in difflib.SequenceMatcher(None, a, b, autojunk=False).get_grouped_opcodes(5):
        old = ''.join(a[group[0][1]:group[-1][2]])
        new = ''.join(b[group[0][3]:group[-1][4]])
        require(old and before.count(old) == 1, 'Non-unique source anchor')
        yield old, new


def patch(text, hunks):
    positions = []
    for i, (old, new) in enumerate(hunks):
        require(text.count(old) == 1, 'Incompatible radio source at anchor ' + str(i))
        pos = text.index(old)
        require(not positions or positions[-1][1] <= pos, 'Overlapping radio patches')
        positions.append((pos, pos + len(old), new))
    for pos, end, new in reversed(positions):
        text = text[:pos] + new + text[end:]
    return text


def signatures(src):
    # Top-level declarations only. Use hashes, never expose VPS source in CI.
    names = ('attachVideoFrameRelayR816 attachAudioMasterPacedVideoRelayR1123 '
             'playVideoClipR691 ensureVideoSourceAfterClipR745 startStationToTrackBlackBridgeR885 '
             'buildInsertPrearmR1069 rebalanceClipRotationR905 buildQueue radioLoop '
             'rememberSongR1451 commitPlayedClipR1456 planBumperIntoQueueR943 '
             'h264EncoderArgsR721 startPublisher ensureTrackVisualR1211 '
             'writeStudioOverlayR1321 renderStudioUiR1386 playItem')
    found = {}
    for name in names.split():
        start = src.index('function ' + name + '(')
        end = src.index('\n}', start) + 2
        found[name] = sha(src[start:end].encode())
    return found


def bundle(path):
    old = Path(path).read_bytes()
    require(sha(old) == BASE, 'Unexpected reference source')
    before = old.decode()
    after = Path(__file__).with_name('server.mjs').read_bytes().decode()
    edits = list(pieces(before, after))
    require(edits and patch(before, edits) == after, 'Reconstruction failed')
    data = dict(hunks=edits, functions=signatures(before), revision=sha(after.encode()))
    loader = Path(__file__).read_text()
    print(loader.replace('PACKAGE = None  # bundled only on the runner', 'PACKAGE = ' + repr(data), 1))


def log(name, data):
    print(name, json.dumps(data, separators=(',', ':')), flush=True)


def status():
    with urlopen('http://127.0.0.1:8080/status', timeout=4) as resp:
        return json.load(resp)


def remaining(s):
    cur = s.get('current') or {}
    start = datetime.fromisoformat(cur['startedAt'].replace('Z', '+00:00')).timestamp()
    return float(cur['duration']) - (time.time() - start)


def host_live(s):
    return any(s.get(k) for k in ('hostModeR1319', 'hostRunningR1319', 'hostOutputReadyR1319')) or any(
        (s.get(k) or {}).get(flag) for k in ('hostMicR1396', 'hostAvR1397')
        for flag in ('armed', 'running', 'enabled'))


def snapshot(s):
    m = s['runtimeMetricsR1160K']
    cur = s.get('current') or {}
    watch = s.get('videoOutputWatchdogR1422') or {}
    profile = s['streamProfileR819']
    controls = m['rotationControlR1640']
    entry = dict(utc=time.strftime('%FT%TZ', time.gmtime()), fresh='R1661-CONTINUITY' in s['version'],
                 host=bool(host_live(s)), facebook=bool(s.get('facebookRunningR1313')),
                 tiktok=bool(s.get('tiktokRunningR1303')), manual=bool(s.get('lastManualQueueMoveR943')),
                 publisher=s['publisherRunning'], healthy=s['transportHealthy'],
                 expected=s['rtmpsExpectedConnectionsR792'], connected=s['rtmpsEstablishedConnectionsR792'],
                 encoded=watch.get('encodedFrames'), gap=watch.get('encodedGapMs'),
                 busy=watch.get('boundaryBusy'), mp3=cur.get('type') == 'track',
                 next_mp3=(s.get('next') or {}).get('type') == 'track',
                 committed=bool(s.get('committedNextTitle')), hold=s.get('safeRestartBackupHoldActiveR1287'),
                 rotation=controls.get('active'), saved=controls.get('desired'),
                 advance=m['musicClipR1480'].get('advanceMs'),
                 quality=[profile['video'][k] for k in ('width', 'height', 'fps', 'bitrate', 'gopFrames')] +
                         [profile['audio'][k] for k in ('bitrate', 'sampleRate', 'channels')])
    if cur.get('startedAt') and cur.get('duration'):
        entry['remaining'] = round(remaining(s), 1)
    return entry


def check_source():
    meta = SOURCE.lstat()
    require(stat.S_ISREG(meta.st_mode) and meta.st_nlink == 1 and SOURCE.resolve() == SOURCE,
            'Unsafe source path')
    raw = SOURCE.read_bytes()
    log('SOURCE', dict(bytes=len(raw), sha256=sha(raw), revision=PACKAGE['revision']))
    require(sha(raw) == LIVE, 'Unexpected VPS revision')
    old = raw.decode()
    live_functions = signatures(old)
    diff = [k for k, v in PACKAGE['functions'].items() if live_functions[k] != v]
    log('FUNCTIONS', dict(checked=len(live_functions), different=diff))
    new = patch(old, PACKAGE['hunks']).encode()
    verify = subprocess.run(['node', '--input-type=module', '--check'], input=new,
                            capture_output=True, timeout=15)
    require(verify.returncode == 0, 'VPS Node syntax check failed')
    log('CANDIDATE', dict(sha256=sha(new), hunks=len(PACKAGE['hunks']), syntax=True))
    require(not diff, 'Review differing function hashes before activation')
    return raw, new, meta


def preflight():
    s = status()
    log('PREFLIGHT', snapshot(s))
    active = subprocess.run(['systemctl', 'is-active', '--quiet', RADIO], timeout=10)
    require(active.returncode == 0, 'Radio not running')
    log('STORAGE', dict(free_mib=shutil.disk_usage('/var/backups').free // (1024**2),
                        node=shutil.which('node') is not None, service=True,
                        hold_unit=Path('/etc/systemd/system/andrik-radio-youtube-backup-hold.service').is_file(),
                        hold_marker=Path('/run/andrik-radio-youtube-backup-hold').exists()))
    check_source()
    log('READ_ONLY', True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--bundle', metavar='BASELINE')
    parser.add_argument('--apply', action='store_true', help='Existing restricted SSH entry point')
    args = parser.parse_args()
    if args.bundle and PACKAGE is None:
        bundle(args.bundle)
    elif args.apply and PACKAGE is not None:
        preflight()
    else:
        parser.error('Generate a bundle for the verified deployment channel')
