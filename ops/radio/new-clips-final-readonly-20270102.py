import json,time
from urllib.request import urlopen
from pathlib import Path
def read():
    with urlopen('http://127.0.0.1:8080/status',timeout=6) as f:s=json.load(f)
    m=s['runtimeMetricsR1160K'];a=m['rotationAudit'];p=a.get('preparation',{});c=p.get('current') or {}
    g=(s.get('watchdogR1293') or {}).get('r792') or {}
    return {'transport':s.get('transportHealthy'),'running':s.get('publisherRunning'),'publisherPid':m.get('publisherPid'),'nodePid':m.get('nodePid'),'frames':m.get('actualVideoFramesSubmitted'),'audio':m.get('audioBytesSubmitted'),'lanes':g.get('lanes'),'expected':g.get('expected'),'cpu':p.get('cpu'),'current':{k:c.get(k) for k in ('title','stage','percent','paused','pauseReason','actualRate')},'clips':[{'title':x.get('title'),'ready':x.get('ready')} for x in a.get('clips',[])],'tickerAutoReencode':(s.get('clipPreparationR1469') or {}).get('tickerAutoReencode')}
a=read(); t=time.monotonic(); time.sleep(4); b=read(); dt=time.monotonic()-t
print('STATUS',json.dumps(b,ensure_ascii=False),flush=True)
print('RATE',json.dumps({'fps':(b['frames']-a['frames'])/dt,'pcm':(b['audio']-a['audio'])/dt}),flush=True)

import hashlib
root=Path('/var/cache/andrik-radio-r622/clips')
out=[]
for mark in root.glob('*.r787-ready.mp4.title.txt'):
    title=mark.read_text().strip().casefold()
    if not any(t in title for t in ('не личная драма','аsато ма','асато ма')):continue
    ready=Path(str(mark).removesuffix('.title.txt'))
    source=Path(str(ready).replace('.r787-ready.mp4','.mp4'))
    audio=Path(str(ready)+'.music-r1135-avsync-zero-pts')
    out.append({'title':title,'bytes':ready.stat().st_size if ready.is_file() else 0,'audioMarker':audio.is_file(),'cacheValid':ready.is_file() and source.is_file() and audio.is_file() and ready.stat().st_mtime>=source.stat().st_mtime})
print('TARGET_CACHE',json.dumps(out,ensure_ascii=False),flush=True)
print('SOURCE_SHA256',hashlib.sha256(Path('/opt/andrik-radio/radio247/server.mjs').read_bytes()).hexdigest())
