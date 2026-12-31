import re,hashlib
from pathlib import Path
s=Path('/opt/andrik-radio/radio247/server.mjs').read_text()
print('SHA',hashlib.sha256(s.encode()).hexdigest())
lines=s.splitlines()
matches=[]
for i,l in enumerate(lines):
 if re.search(r'originalVideoWrite|r1085VideoFollowerWrite|attachVideoFrameRelayR816|actualVideoFramesSubmitted|holidayOverlayR2027.apply',l):
  matches.append(i)
shown=set()
for i in matches:
 for j in range(max(0,i-3),min(len(lines),i+5)):
  if j not in shown:
   shown.add(j);l=lines[j]
   if re.search(r'rtmps?://|password|token|secret|streamKey|authorization',l,re.I):l='[redacted]'
   print(f'{j+1}: {l[:400]}')
