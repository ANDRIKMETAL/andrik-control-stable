import json
from urllib.request import urlopen
with urlopen('http://127.0.0.1:8080/status',timeout=6) as r:s=json.load(r)
def sanitize(x):
 if isinstance(x,dict):return {k:sanitize(v) for k,v in x.items() if not any(z in k.lower() for z in ('key','url','token','secret','password','command','path','file'))}
 if isinstance(x,list):return [sanitize(v) for v in x[:25]]
 if isinstance(x,str):return x[:180]
 return x
m=s['runtimeMetricsR1160K']
print('PREPARATION',json.dumps(sanitize(m['rotationAudit']['preparation']),ensure_ascii=False))
for k,v in s.items():
 if ('prep' in k.lower() or 'ticker' in k.lower()) and not any(z in k.lower() for z in ('key','url','path','token','secret','password','file')):
  print('STATUS',k,json.dumps(sanitize(v),ensure_ascii=False)[:2400])
