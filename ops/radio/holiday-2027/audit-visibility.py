import json,time,hashlib
from pathlib import Path
from urllib.request import urlopen
print('SOURCE_SHA',hashlib.sha256(Path('/opt/andrik-radio/radio247/server.mjs').read_bytes()).hexdigest())
for i in range(12):
 with urlopen('http://127.0.0.1:8080/status',timeout=6) as r:s=json.load(r)
 m=s['runtimeMetricsR1160K'];g=s['watchdogR1293']['r792'];p=m['rotationAudit']['preparation'];c=s.get('current') or {}
 print('SAMPLE',json.dumps(dict(currentType=c.get('type'),currentTitle=c.get('title'),cpu=p.get('cpu'),load=p.get('load'),prep=bool(p.get('current')),overlay=s.get('holidayOverlayR2027'),actualVideoFrames=m.get('actualVideoFramesSubmitted'),audioBytes=m.get('audioBytesSubmitted'),publisherPid=m.get('publisherPid'),lanes=g.get('lanes'),healthy=s.get('transportHealthy'),locks={k:m.get(k) for k in m if 'transition' in k.lower() or 'continuityactive' in k.lower()}),ensure_ascii=False),flush=True)
 if i<11:time.sleep(5)
