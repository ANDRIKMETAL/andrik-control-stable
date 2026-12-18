#!/usr/bin/env python3
"""Build a narrow, content-pinned radio patch. Dry runs never write to the VPS.

  python3 ops/radio/apply-r1661.py --bundle <R1660 server.mjs> > preflight.py
For a verified release, explicitly add --activate to the bundle command.
Only the generated file is intended for the existing radio deployment channel.
"""
from datetime import datetime
import argparse
import difflib
import fcntl
import hashlib
import json
import os
from pathlib import Path
import shutil
import signal
import stat
import subprocess
import tempfile
import time
from urllib.request import urlopen


SOURCE = Path('/opt/andrik-radio/radio247/server.mjs')
RADIO = 'andrik-radio.service'
BASE = '90eb753895872383aa9486ead495b1a12e7c5fcb065d43796dfc68a1f68e6b47'
LIVE = '53306e56055b555a0aff0341176e0931bd1674f6230a8b5be0ea41bf08eac38b'
TARGET = 'ac9ba280e78f69db7197b3ae1d73323e50b30802cacd85768718c4e0f48458fe'
REVIEWED = '4d7b9524c4fa09bb202ef458947b75cbe54fc9bd662c778c4964a65405c96492'
BACKUPS = Path('/var/backups/andrik-radio-r1661')
SYNC = Path('/etc/andrik-radio/clip-sync-ms')
MIX = Path('/etc/andrik-radio/rotation-mix-r1640.json')
DEPLOY_LOCK = '/run/lock/andrik-radio-deploy.lock'
QUALITY = [1920, 1080, 25, '6000k', 50, '160k', 44100, 2]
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


def bundle(path, activate=False):
    old = Path(path).read_bytes()
    require(sha(old) == BASE, 'Unexpected reference source')
    before = old.decode()
    after = Path(__file__).with_name('server.mjs').read_bytes().decode()
    edits = list(pieces(before, after))
    require(edits and patch(before, edits) == after, 'Reconstruction failed')
    data = dict(hunks=edits, functions=signatures(before), revision=sha(after.encode()), activate=activate)
    if activate:
        require(data['revision'] == REVIEWED, 'Candidate must pass the in-memory preflight first')
    loader = Path(__file__).read_text()
    print(loader.replace('PACKAGE = None  # bundled only on the runner', 'PACKAGE = ' + repr(data), 1))


def log(name, data):
    # A disconnected SSH control channel must never interrupt rollback.
    try:
        print(name, json.dumps(data, separators=(',', ':')), flush=True)
    except OSError:
        pass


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
    if PACKAGE['activate']:
        require(sha(new) == TARGET and PACKAGE['revision'] == REVIEWED, 'Unexpected patch result')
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


def settings(s):
    p = snapshot(s)
    mix = p['rotation']
    require(p['quality'] == QUALITY and mix == p['saved'], 'Unexpected output or pending rotation change')
    require(type(mix.get('mp3')) is int and 1 <= mix['mp3'] <= 10 and
            type(mix.get('clips')) is int and 1 <= mix['clips'] <= 5, 'Invalid rotation')
    delay = p['advance']
    require(type(delay) is int and 0 <= delay <= 2000 and delay % 10 == 0, 'Invalid clip sync')
    if SYNC.exists():
        require(SYNC.read_text().strip() == str(delay), 'Clip sync changed')
    if MIX.exists():
        saved = json.loads(MIX.read_text())
        require(all(saved.get(k) == v for k, v in mix.items()), 'Rotation changed')
    else:
        require(mix == {'mp3': 3, 'clips': 1}, 'Rotation not persisted')
    return mix, delay


def healthy(s, expected, updated):
    info = snapshot(s)
    return (info['publisher'] is True and info['healthy'] is True and info['fresh'] == updated
            and info['expected'] == info['connected'] == 2 and info['hold'] is False
            and info['quality'] == QUALITY and info['encoded'] > 0 and info['gap'] < 7000
            and s['youtubeDualIngestEnabled'] and s['youtubeBackupIngestArmed']
            and info['rotation'] == info['saved'] == expected[0] and info['advance'] == expected[1])


def counters(s):
    m = s['runtimeMetricsR1160K']
    return (m['nodePid'], m['publisherPid'], m['audioBytesSubmitted'], m['actualVideoFramesSubmitted'],
            s['videoOutputWatchdogR1422']['encodedFrames'])


def verified(expected, updated, prev_pid=None, timeout=100):
    started = time.monotonic()
    until = started + timeout
    first = last = None
    while time.monotonic() < until:
        try:
            s = status()
            sample = counters(s)
            ok = (sample[0] != prev_pid and sample[1] > 0 and healthy(s, expected, updated)
                  and s.get('ok') and (s.get('current') or {}).get('startedAt'))
            if not ok:
                first = last = None
            elif last is None or sample[:2] != last[:2] or any(a < b for a, b in zip(sample[2:], last[2:])):
                first = time.monotonic(), sample
                last = sample
                log('DUAL_INGEST_READY', dict(**snapshot(s), since_restart_return=round(first[0]-started, 2)))
            else:
                last = sample
                dt = time.monotonic() - first[0]
                if dt >= 12:
                    pcm, raw, encoded = [(b-a)/dt for a, b in zip(first[1][2:], sample[2:])]
                    if pcm > 100000 and raw > 15 and encoded > 15:
                        require(settings(s) == expected, 'Unexpected controls after restart')
                        log('VERIFIED', dict(**snapshot(s), pcm=round(pcm), raw_fps=round(raw, 2),
                                             encoded_fps=round(encoded, 2), seconds=round(dt, 1)))
                        return s
                    first = time.monotonic(), sample
        except (OSError, KeyError, ValueError, TypeError):
            first = last = None
        time.sleep(2)
    raise RuntimeError('A/V and dual-ingest verification timed out')


def fsync_dir(path):
    fd = os.open(path, os.O_DIRECTORY | os.O_RDONLY | os.O_NOFOLLOW)
    try:
        os.fsync(fd)
    finally:
        os.close(fd)


def backup(original):
    require(shutil.disk_usage('/var/backups').free > 2 * 1024**3, 'Insufficient free space')
    BACKUPS.mkdir(mode=0o700, exist_ok=True)
    require(BACKUPS.is_dir() and BACKUPS.resolve() == BACKUPS and BACKUPS.stat().st_uid == os.geteuid()
            and stat.S_IMODE(BACKUPS.stat().st_mode) == 0o700, 'Unsafe backup directory')
    folder = Path(tempfile.mkdtemp(prefix=time.strftime('%Y%m%dT%H%M%SZ-', time.gmtime()), dir=BACKUPS))
    path = folder / 'server.mjs'
    with path.open('xb') as f:
        f.write(original)
        f.flush()
        os.fsync(f.fileno())
    fsync_dir(folder)
    fsync_dir(BACKUPS)
    require(path.read_bytes() == original and sha(original) == LIVE, 'Backup verification failed')
    log('BACKUP', dict(directory=folder.name, sha256=sha(original)))
    return path


def replace(old, new, meta):
    fd, name = tempfile.mkstemp(prefix='.r1661-', dir=SOURCE.parent)
    try:
        with os.fdopen(fd, 'wb') as f:
            f.write(new)
            f.flush()
            os.fchown(f.fileno(), meta.st_uid, meta.st_gid)
            os.fchmod(f.fileno(), stat.S_IMODE(meta.st_mode))
            os.fsync(f.fileno())
        require(not SOURCE.is_symlink() and SOURCE.read_bytes() == old, 'Concurrent source edit')
        os.replace(name, SOURCE)
        fsync_dir(SOURCE.parent)
        require(SOURCE.read_bytes() == new, 'Atomic replacement verification failed')
    finally:
        Path(name).unlink(missing_ok=True)


def safe_transition(s):
    # R769 persists a specific promised MP3. The normal R978B black hold begins
    # after decoder EOF, with no producer and before that next MP3 consumes it.
    cur = s.get('current') or {}
    nxt = s.get('next') or {}
    future = s.get('upcomingR943') or []
    return (cur.get('type') == nxt.get('type') == 'track' and cur.get('startedAt')
            and nxt.get('title') and s.get('committedNextTitle') == nxt['title']
            and future and future[0].get('type') == 'track' and future[0].get('title') == nxt['title']
            and not host_live(s) and not s.get('facebookRunningR1313') and not s.get('tiktokRunningR1303')
            and not s.get('lastManualQueueMoveR943') and not s.get('clipActive')
            and not (s.get('clipCpuGuardR1528') or {}).get('encoding'))


def wait_boundary(expected, pid, limit=1800):
    until = time.monotonic() + limit
    armed = None
    previous_start = None
    while time.monotonic() < until:
        s = status()
        now = counters(s)
        require(now[0] == pid and healthy(s, expected, False), 'Live service or output changed')
        cur = s.get('current') or {}
        start = cur.get('startedAt')
        eligible = bool(safe_transition(s))
        if start != previous_start:
            log('WAIT_BOUNDARY', dict(**snapshot(s), eligible=eligible))
            previous_start = start
        left = remaining(s) if start and cur.get('duration') else 10
        if eligible and s.get('producerRunning') is True:
            armed = (start, s['committedNextTitle'], now)
        elif (eligible and armed and armed[:2] == (start, s['committedNextTitle'])
              and s.get('producerRunning') is False and s['runtimeMetricsR1160K']['producerPid'] == 0
              and -20 < left < 18 and now[:2] == armed[2][:2]):
            require(settings(s) == expected, 'Operator adjusted controls before restart')
            log('MP3_EOF', snapshot(s))
            return s
        else:
            armed = None
        # Only poll more often near a confirmed MP3 -> MP3 boundary.
        delay = 0.1 if eligible and -20 < left < 15 else min(5, max(0.7, left-14))
        time.sleep(delay)
    raise RuntimeError('No safe MP3 boundary, source unchanged')


def restart():
    subprocess.run(['systemctl', 'restart', RADIO], timeout=70, check=True, capture_output=True)


def install(original, new, meta, expected, boundary):
    # No mutations before the actual boundary except the verified backup.
    restarted = False
    old_pid = counters(boundary)[0]
    try:
        replace(original, new, meta)
        restarted = True
        start = time.monotonic()
        restart()
        log('SYSTEMCTL_SECONDS', round(time.monotonic()-start, 2))
        s = verified(expected, True, old_pid)
        require(sha(SOURCE.read_bytes()) == TARGET, 'Source changed during restart')
        log('INSTALLED', dict(sha256=TARGET, next_preserved=bool(
            (s.get('current') or {}).get('title') == boundary.get('committedNextTitle'))))
    except BaseException:
        log('ROLLBACK', 'started')
        require(not SOURCE.is_symlink(), 'Unsafe source during rollback')
        current = SOURCE.read_bytes()
        if current == new:
            replace(new, original, meta)
        else:
            require(current == original, 'Concurrent edit preserved')
        if restarted:
            restart()
            verified(expected, False)
        log('ROLLBACK', 'verified')
        raise


def activate():
    require(os.geteuid() == 0, 'Restricted deployment entry point required')
    os.umask(0o077)
    signal.signal(signal.SIGHUP, signal.SIG_IGN)
    with os.fdopen(os.open(DEPLOY_LOCK, os.O_CREAT | os.O_WRONLY | os.O_NOFOLLOW, 0o600), 'wb') as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        subprocess.run(['systemctl', 'is-active', '--quiet', RADIO], timeout=10, check=True)
        s = status()
        expected = settings(s)
        if not SOURCE.is_symlink() and sha(SOURCE.read_bytes()) == TARGET:
            verified(expected, True)
            log('ALREADY_INSTALLED', True)
            return
        require('R1646-MP3-CACHE' in s['version'] and healthy(s, expected, False),
                'Starting state is not healthy')
        original, new, meta = check_source()
        backup(original)
        boundary = wait_boundary(expected, counters(s)[0])
        # After the boundary, finish the verified switch or roll back even if
        # the caller disconnects during the service restart.
        signal.signal(signal.SIGTERM, signal.SIG_IGN)
        signal.signal(signal.SIGINT, signal.SIG_IGN)
        install(original, new, meta, expected, boundary)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--bundle', metavar='BASELINE')
    parser.add_argument('--apply', action='store_true', help='Existing restricted SSH entry point')
    parser.add_argument('--activate', action='store_true', help='Embed the checked activation mode')
    args = parser.parse_args()
    if args.bundle and PACKAGE is None:
        bundle(args.bundle, args.activate)
    elif args.apply and PACKAGE is not None:
        if PACKAGE.get('activate') is True:
            activate()
        else:
            preflight()
    else:
        parser.error('Generate a bundle for the verified deployment channel')
