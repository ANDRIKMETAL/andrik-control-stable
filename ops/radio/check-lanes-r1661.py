"""Read sanitized A/V and TCP lifetimes on the radio host. No writes or restarts."""
from collections import Counter
import json, re, time, subprocess
from pathlib import Path
from urllib.request import urlopen
from datetime import datetime

def log(k, **fields):
    print(k, json.dumps(fields, separators=(',',':')), flush=True)

def stamp(t):
    return time.strftime('%FT%TZ',time.gmtime(t))

def status():
    with urlopen('http://127.0.0.1:8080/status',timeout=5) as r:
        return json.load(r)

def collect():
    s=status()
    m=s['runtimeMetricsR1160K']
    p=int(m['publisherPid'])
    started=datetime.fromisoformat(s['startedAt'].replace('Z','+00:00')).timestamp()
    watch=s.get('watchdogR1293') or {}
    syswatch=watch.get('r1124Legacy') or {}
    log('PLAYER', utc=stamp(time.time()),started=stamp(started),healthy=s.get('transportHealthy'),
        r1661='R1661' in s.get('version',''), active=s.get('ok'),
        lanes=s.get('rtmpsEstablishedConnectionsR792'), transient=s.get('transportTransientCountR792'),
        last_transient=s.get('lastTransportTransientAtR792'), fatal=s.get('lastTransportFatalAt'),
        probe=syswatch.get('probeAvailable'), probe_lanes=syswatch.get('lanes'), stall_ms=syswatch.get('stallMs'),
        publisher_restarts=(s.get('videoOutputWatchdogR1422') or {}).get('publisherRecoveries'),
        frame=(s.get('videoOutputWatchdogR1422') or {}).get('encodedFrames'),
        failed=m.get('clipMp3HandoffR1488',{}).get('failedCount'),
        clean=m.get('clipMp3HandoffR1488',{}).get('cleanCount'),
        guard=bool(m['rotationAudit'].get('lastGuard')),recovery=bool(m['rotationAudit'].get('lastRecovery')),
        queue=s.get('queueLength'),position=s.get('queuePosition'),active_clips=len(m['rotationAudit'].get('clips',[])))
    # Only the two TLS connections of the verified FFmpeg publisher. Do not print addresses,
    # command lines, titles, process identifiers, tokens or raw ss output.
    if p<=1 or (Path('/proc')/str(p)/'comm').read_text().strip()!='ffmpeg':
        raise RuntimeError('No FFmpeg publisher')
    proc=Path('/proc')/str(p)
    raw=subprocess.check_output(['ss','-tinpeH'],timeout=5,text=True)
    stats=[]
    for record in re.split(r'(?m)(?=^ESTAB\s)',raw):
        if not record.startswith('ESTAB') or not re.search(r':443\b',record.splitlines()[0]):continue
        fd=re.search(r'\bpid='+str(p)+r',fd=(\d+)\b',record)
        if not fd: continue
        def value(key):
            k=re.search(r'\b'+key+r':(\d+)\b',record)
            return int(k.group(1)) if k else None
        link=proc/'fd'/fd.group(1)
        try:
            st=link.stat()
            acknowledged=value('bytes_acked')
            elapsed=time.time()-started
            age=time.time()-st.st_ctime
            log('TLS', inode_time=stamp(st.st_ctime),inode_age_sec=round(age),since_boot_sec=round(elapsed),
                acked=acknowledged,sent=value('bytes_sent'),retransmitted=value('bytes_retrans'),
                mean_kbps_since_start=round(8*acknowledged/elapsed/1000) if acknowledged else None,
                last_ack_ms=value('lastack'), busy_ms=value('busy'),mss=value('mss'))
            stats.append((st.st_ino,acknowledged or 0))
        except OSError:
            log('GONE', count=1)
    return dict(stats)

first=collect()
dateset = ('2026-12-18T11:09','2026-12-18T11:18')
events=[]
for ext in ('.previous',''):
    f=Path('/var/cache/andrik-radio-r622/diagnostics/r802-events.ndjson'+ext)
    if not f.is_file():continue
    for line in f.read_bytes().splitlines():
        try:e=json.loads(line)
        except ValueError:continue
        if not str(e.get('at','')).startswith(dateset):continue
        if str(e.get('at','')).startswith(dateset[0]) or e.get('event')=='ffmpeg-error':
            name=e.get('event','')
            events.append(dict(at=e.get('at'),event=name if re.fullmatch('[a-z0-9-]{1,75}',name) else 'other',
                               lanes=e.get('rtmps'),warning=bool(re.search('thread message queue blocking',str(e),re.I))))
log('WINDOW', events=events[:60])
out=subprocess.run(['journalctl','--quiet','--no-pager','-o','cat','--unit=andrik-radio.service',
                    '--since=2026-12-18 11:03:14 UTC','--until=2026-12-18 11:35:10 UTC'],
                   capture_output=True,text=True,timeout=12)
patterns=['r792-dual-ingest-lane','Broken pipe','Connection reset','connection timed out','TLS error',
          'zero RTMPS','no progress','reconnect','queue blocking','rtmps egress lost','r1124-silent-rtmps-stall',
          'publisher-recycle','invalid data','r749-insert-fallback','r749-video-source-watchdog']
log('TRANSPORT_LOG',checked=out.returncode==0,records=len(out.stdout.splitlines()),
    counts={p:len(re.findall(p,out.stdout,re.I)) for p in patterns})
time.sleep(5)
second=collect()
log('PROGRESS', sockets=len(second),unchanged=set(first)==set(second),
    advancing=sum(second[k]>first[k] for k in first.keys() & second.keys()),
    acknowledged_delta=sorted(second[k]-first[k] for k in first.keys() & second.keys()))
