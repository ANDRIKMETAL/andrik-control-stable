import re,hashlib,json,os
from pathlib import Path
from urllib.request import urlopen
p=Path('/opt/andrik-radio/radio247/server.mjs');s=p.read_text();print('SHA',hashlib.sha256(s.encode()).hexdigest())
lines=s.splitlines();sel=set()
for i,l in enumerate(lines):
 if re.search(r'preparedClipTickerStaleR1434|refreshOnePreparedClipTickerR1457|clipTickerRefreshPermitsR1457|preparedClipTickerMarker|preparedClipPathR|clipTickerRefreshWait|clipPreparationR1469',l):
  n=35 if re.search(r'^\s*(?:async\s+)?function (?:preparedClipTickerStaleR1434|refreshOnePreparedClipTickerR1457)',l) else 5
  sel.update(range(max(0,i-5),min(len(lines),i+n)))
for j in sorted(sel):
 l=lines[j]
 if re.search(r'rtmps?://|password|token|secret|streamKey|authorization',l,re.I):l='[redacted]'
 print(f'CODE {j+1}: {l[:600]}')
with urlopen('http://127.0.0.1:8080/status',timeout=6) as r:st=json.load(r)
m=st['runtimeMetricsR1160K'];print('PREPARATION',json.dumps(m['rotationAudit']['preparation'],ensure_ascii=False)[:1000])
print('TICKER',json.dumps(st.get('clipPreparationR1469'),ensure_ascii=False))
