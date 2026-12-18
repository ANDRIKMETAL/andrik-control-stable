"""Read-only incident/CPU sampling for ANDRIK Radio. No media or credentials in logs."""
from collections import Counter
import hashlib
import json
import os
from pathlib import Path
import re
import time
import subprocess
from urllib.request import urlopen


def log(name, data):
    print(name, json.dumps(data, separators=(',', ':')), flush=True)


def status():
    with urlopen('http://127.0.0.1:8080/status', timeout=5) as response:
        return json.load(response)


def token(value):
    return hashlib.sha256(str(value).encode()).hexdigest()[:10] if value else None


def numbers(row, keys):
    return {k: row[k] for k in keys.split() if isinstance(row.get(k), (int, float))}


def evidence(row):
    row = row or {}
    fields = numbers(row, 'clipActive duration guardMs sentFrames queuedFrames underflows overflowDrops actualFps '
                         'drainMaxMs maxFrameGapMs frameGapsOver80Ms sourceEnded frames gapMs phaseLeadMs '
                         'station audioNeedsDrain videoNeedsDrain code retry rtmps bridged readyMs elapsedMs')
    for key in ('event', 'scope', 'at'):
        if re.fullmatch(r'[A-Za-z0-9.:-]{1,85}', str(row.get(key) or '')):
            fields[key] = row[key]
    if row.get('title') or row.get('current'):
        fields['media'] = token(row.get('title') or row.get('current'))
    reason = str(row.get('reason') or row.get('error') or row.get('line') or '')
    if reason:
        fields['flags'] = re.findall(r'R\d{3,5}[A-Z]?|timeout|\d+ms|not ready|not armed|not promoted|'
                                     r'first.PCM|decoder exited|A/V exit|no live rawvideo feeder|'
                                     r'black bridge|drain|tail|PCM|EOF|cache|broken pipe|SIG\w+|invalid|'
                                     r'failed|corrupt|blocking|visual|audio|video|stall|error|closed|'
                                     r'input|frame|EPIPE|EAGAIN|prepared|prearm|reset|could not|'
                                     r'early|missing|ENOENT|rejected|refused|progress|ready together',
                                     reason, re.I)[:24]
    return fields


def incident_report(s):
    m = s['runtimeMetricsR1160K']
    audit = m['rotationAudit']
    for path in ('/opt/andrik-radio/radio247/server.mjs', '/usr/local/share/andrik-watch-r1532/watch.py'):
        p = Path(path)
        if p.is_file():
            log(p.name, hashlib.sha256(p.read_bytes()).hexdigest())
    log('STATE', dict(utc=time.strftime('%FT%TZ', time.gmtime()), cpus=os.cpu_count(),
                      publisher=s.get('publisherRunning'), healthy=s.get('transportHealthy'),
                      r1646='R1646' in s.get('version',''), uptime=m['nodeUptimeSeconds'],
                      mix=numbers(m.get('rotationControlR1640', {}).get('active', {}), 'mp3 clips'),
                      sync=m.get('musicClipR1480', {}).get('advanceMs'),
                      handoffs=numbers(m['clipMp3HandoffR1488'], 'attempts cleanCount failedCount'),
                      unready=sum(not c.get('ready') for c in audit['clips']),
                      **numbers(s,'normalClipSoftEofCutsR1139 insertRecoveryCount insertAudioStartFailures')))
    log('ROTATION', numbers(s, 'queueLength queuePosition cycle libraryVideos libraryTracks libraryBumpers'))
    log('GUARD_NEXT_PRESENT', bool((audit.get('lastGuard') or {}).get('next')))
    log('BRIDGE_FLAGS', numbers(s, 'youtubeDualIngestEnabled youtubeBackupIngestArmed safeRestartBackupHoldActiveR1287'))
    for prog in ('node', 'ffmpeg'):
        version = subprocess.check_output([prog, '--version' if prog == 'node' else '-version'], timeout=3)
        log(prog, re.findall(r'\d+\.\d+[.\d]*', version.decode().splitlines()[0])[:1])
    for key in ('lastGuard', 'lastRecovery', 'lastCut', 'lastDeferred', 'lastExtended'):
        if audit.get(key):
            log(key, evidence(audit[key]))
    log('LASTCLIP', evidence(m.get('musicClipR1480', {}).get('last')))
    history = Path('/var/lib/andrik-guard-r1531/cpu-history.json')
    if history.is_file():
        log('GUARD', [[t, v] for t, v in json.loads(history.read_text())
                      if isinstance(t, int) and isinstance(v, (int, float))])
    evs = []
    for ext in ('.previous', ''):
        p = Path('/var/cache/andrik-radio-r622/diagnostics/r802-events.ndjson' + ext)
        if p.is_file():
            for line in p.read_bytes().splitlines():
                try:
                    evs.append(json.loads(line))
                except ValueError:
                    pass
    if not evs:
        evs = s['diagnosticsR802']['events']
    if evs:
        log('COVERAGE', [evidence(evs[0]).get('at'), evidence(evs[-1]).get('at'), len(evs)])
    alert = re.compile('failed|soft-eof|stall|retry|recovery|timeout|reject|ffmpeg-error|fatal|not-ready|aborted|skipped')
    counts = Counter(e.get('event','') for e in evs)
    log('COUNTS', {k:v for k,v in counts.items() if re.fullmatch('[a-z0-9-]{1,80}', k)})
    indexes = set()
    for i, ev in enumerate(evs):
        name = ev.get('event','')
        if alert.search(name) and name not in ('ffmpeg-error','r1423-long-insert-mp3-prearm-skipped'):
            indexes.update(range(max(0,i-5), min(len(evs),i+6)))
        if name in ('r1480-music-clip-summary', 'r1661-queue-bridge', 'r1661-queue-continuation', 'r1661-queue-recovery'):
            indexes.add(i)
    for i in sorted(indexes)[-100:]:
        log('EV', evidence(evs[i]))
    for e in [e for e in evs if e.get('event') == 'ffmpeg-error'][-4:]:
        log('FF', evidence(e))


def snapshot():
    s = status()
    m = s['runtimeMetricsR1160K']
    processes = {}
    for p in Path('/proc').iterdir():
        if not p.name.isdigit():
            continue
        try:
            name = (p/'comm').read_text().strip()
            if name not in ('node', 'ffmpeg'):
                continue
            stat = (p/'stat').read_text().rsplit(')', 1)[1].split()
            role = next((k for k in ('nodePid','publisherPid','videoPid','producerPid','tiktokPidR1303','facebookPidR1313')
                         if m.get(k) == int(p.name)), name)
            processes[(p.name, stat[19], role)] = int(stat[11]) + int(stat[12])
        except (OSError, ValueError, IndexError):
            pass
    cpu = list(map(int, Path('/proc/stat').read_text().splitlines()[0].split()[1:9]))
    item = s.get('current') or {}
    kind = item.get('type') if item.get('type') in ('track','clip','special','bumper') else '?'
    mode = s.get('albumTickerModeR1526') or ''
    visual = ('studio' if s.get('studioMonitorModeR1321') == 'ACTIVE' else
              'baked' if mode.startswith('R1646') else 'scroll' if 'SCROLL' in mode else
              'pages' if 'PAGE' in mode else 'other')
    identity = [token(item.get('title')), kind, visual if kind=='track' else '-']
    m['fills'] = (m.get('continuityDiagnosticR1643', {}).get('events', {})
                  .get('r1400-master-video-continuity-hold', {}).get('total', 0))
    m['gaps'] = ((m.get('musicClipR1480') or {}).get('current') or {}).get('frameGapsOver80Ms', 0)
    return time.monotonic(), cpu, processes, identity, m, s.get('transportHealthy')


def sample(count, seconds):
    prev = snapshot()
    for _ in range(count):
        time.sleep(seconds)
        try:
            cur = snapshot()
        except (ValueError, KeyError, OSError):
            log('MISSED_STATUS', 1)
            continue
        delta = [b-a for a,b in zip(prev[1],cur[1])]
        total = sum(delta)
        def percent(n):
            return round(100*n/total, 2)
        ticks = Counter()
        for pid, val in cur[2].items():
            if pid in prev[2]:
                ticks[pid[2]] += val-prev[2][pid]
        dt = cur[0]-prev[0]
        def rate(key):
            return round((cur[4][key]-prev[4][key])/dt, 2)
        log('CPU', dict(id=cur[3], stable=prev[3]==cur[3] and prev[4]['publisherPid']==cur[4]['publisherPid'],
                        holds=cur[4]['fills']-prev[4]['fills'], gaps=cur[4]['gaps']-prev[4]['gaps'],
                        healthy=cur[5], idle=percent(delta[3]), steal=percent(delta[7]), iowait=percent(delta[4]),
                        processes={k:percent(v) for k,v in ticks.items()}, fps=rate('actualVideoFramesSubmitted'),
                        pcm=rate('audioBytesSubmitted'), seconds=round(dt,2)))
        prev = cur


if __name__ == '__main__':
    incident_report(status())
    sample(180, 10)
    incident_report(status())
