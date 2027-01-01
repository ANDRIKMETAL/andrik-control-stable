import json,time,hashlib
from pathlib import Path
from urllib.request import urlopen
from datetime import datetime,timezone
def sample():
    with urlopen('http://127.0.0.1:8080/status',timeout=6) as f: s=json.load(f)
    m=s.get('runtimeMetricsR1160K') or {}
    g=(s.get('watchdogR1293') or {}).get('r792') or {}
    p=((m.get('rotationAudit') or {}).get('preparation') or {})
    ov=s.get('holidayOverlayR2027') or {}
    tick=s.get('clipPreparationR1469') or {}
    return {'at':datetime.now(timezone.utc).isoformat(),'mono':time.monotonic(),
        'publisherRunning':s.get('publisherRunning'),'transportHealthy':s.get('transportHealthy'),
        'publisherPid':m.get('publisherPid'),'nodePid':m.get('nodePid'),
        'frames':m.get('actualVideoFramesSubmitted'),'audioBytes':m.get('audioBytesSubmitted'),
        'lanes':g.get('lanes'),'expected':g.get('expected'),'watchdog':{k:g.get(k) for k in ('ok','healthy','state','status','underrunMs','trueUnderrunMs') if k in g},
        'cpu':p.get('cpu'),'load':p.get('load'),'preparing':bool(p.get('current')),
        'overlay':{k:ov.get(k) for k in ('revision','enabled','mode','drawn','skipped','expiresAt','expired','lastFrameAt') if k in ov},
        'ticker':{k:tick.get(k) for k in ('tickerAutoReencode','pending','tickerRefresh','tickerTitle','tickerRevision') if k in tick}}
a=sample()
print('STATUS',json.dumps(a,ensure_ascii=False),flush=True)
for _ in range(2):
    time.sleep(4)
    b=sample();dt=b['mono']-a['mono']
    print('STATUS',json.dumps(b,ensure_ascii=False),flush=True)
    if all(isinstance(z,(int,float)) for z in [a['frames'],b['frames'],a['audioBytes'],b['audioBytes']]):
        print('RATE',json.dumps({'fps':round((b['frames']-a['frames'])/dt,2),'audioBytesPerSecond':round((b['audioBytes']-a['audioBytes'])/dt),'deltaPaint':(b['overlay'].get('drawn',0)-a['overlay'].get('drawn',0))}),flush=True)
    a=b
valid=total=0
beneath=[]
for mark in Path('/var/cache/andrik-radio-r622/clips').glob('*.r787-ready.mp4.title.txt'):
    title=mark.read_text().strip()
    if not title.startswith('КЛИП • ANDRIK — '): continue
    total+=1
    ready=Path(str(mark).removesuffix('.title.txt'))
    source=Path(str(ready).replace('.r787-ready.mp4','.mp4'))
    audio=Path(str(ready)+'.music-r1135-avsync-zero-pts')
    ok=ready.is_file() and source.is_file() and audio.is_file() and ready.stat().st_size>100000 and ready.stat().st_mtime>=source.stat().st_mtime
    valid+=int(ok)
    if 'BENEATH THE SKIN' in title.upper():
        beneath.append({'validMetadata':ok,'mtime':ready.stat().st_mtime if ready.is_file() else None,'size':ready.stat().st_size if ready.is_file() else 0})
print('CACHE',json.dumps({'validMetadata':valid,'total':total,'beneath':beneath}))
s=Path('/opt/andrik-radio/radio247/server.mjs')
print('SOURCE_SHA256',hashlib.sha256(s.read_bytes()).hexdigest())
