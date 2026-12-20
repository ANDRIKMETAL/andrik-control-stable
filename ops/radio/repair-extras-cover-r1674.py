#!/usr/bin/env python3
"""Repair the corrupt Extras fallback from the station's configured public art, not on-air video."""
import base64, hashlib, json, os, re, subprocess, tempfile, time, urllib.parse, urllib.request
from pathlib import Path
cover_url='https://andrikmetal.com/api/media/radio-background-r1211?slot=extras'
def obtain():
    req=urllib.request.Request(cover_url+'&_r1674='+str(time.time_ns()),headers={'Cache-Control':'no-cache','User-Agent':'ANDRIK-Radio-Cache-Repair'})
    with urllib.request.urlopen(req,timeout=25) as r:
        parsed=urllib.parse.urlsplit(r.geturl())
        if parsed.scheme!='https' or parsed.hostname!='andrikmetal.com' or parsed.path!='/api/media/radio-background-r1211':raise RuntimeError('Unexpected station cover redirect')
        etag=r.headers.get('ETag','').strip()
        if not re.fullmatch(r'"[0-9a-f]{32,64}"',etag):raise RuntimeError('Missing source ETag')
        data=r.read(15*1024*1024+1)
        if not 4096<len(data)<=15*1024*1024 or not data.startswith(bytes.fromhex('89504e470d0a1a0a')):raise RuntimeError('The configured Extras artwork is not a verified PNG')
        return etag,data
etag, art=obtain()
with tempfile.TemporaryDirectory() as d:
    src=Path(d)/'origin.png'; src.write_bytes(art)
    dst=Path(d)/'cover.jpg'
    subprocess.run(['ffmpeg','-hide_banner','-v','error','-xerror','-y','-threads','1','-i',str(src),'-vf','scale=1920:1080:flags=lanczos,setsar=1,format=yuv420p','-frames:v','1','-c:v','mjpeg','-q:v','3','-threads','1',str(dst)],check=True,timeout=30)
    p=json.loads(subprocess.check_output(['ffprobe','-v','error','-select_streams','v:0','-show_entries','stream=width,height,codec_name','-of','json',str(dst)],timeout=15))['streams'][0]
    assert (p.get('codec_name'),p.get('width'),p.get('height'))==('mjpeg',1920,1080)
    subprocess.run(['ffmpeg','-hide_banner','-v','error','-xerror','-threads','1','-f','jpeg_pipe','-i',str(dst),'-frames:v','1','-f','null','-'],check=True,timeout=15)
    jpg=dst.read_bytes()
assert 4096<len(jpg)<3*1024*1024 and jpg.startswith(b'\xff\xd8\xff') and jpg.endswith(b'\xff\xd9')
etag2, art2=obtain()
assert etag2==etag and hashlib.sha256(art2).digest()==hashlib.sha256(art).digest(), 'The cover changed during verification'
remote=r'''
import base64,fcntl,hashlib,json,os,stat,tempfile,time,urllib.request
from pathlib import Path
assert os.geteuid()==0
root=Path('/var/cache/andrik-radio-r622/visuals')
assert root.is_dir() and root.resolve()==root
target=root/'album-background-r1211-extras.jpg'
meta=root/'album-background-r1211-extras.meta.json'
lock=os.open('/run/lock/andrik-radio-deploy.lock',os.O_CREAT|os.O_RDWR|os.O_NOFOLLOW,0o600)
fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
def checked(p):
    st=p.lstat()
    assert stat.S_ISREG(st.st_mode) and st.st_nlink==1 and st.st_size<5*1024*1024
    return st
def status():
    with urllib.request.urlopen('http://127.0.0.1:8080/status',timeout=5) as r:s=json.load(r)
    p=s['runtimeMetricsR1160K']['publisherPid']
    assert int(p)>0 and s.get('publisherRunning') is True and s.get('transportHealthy') is True and int(s.get('rtmpsEstablishedConnectionsR792') or 0)>=2
    return p
before=status()
ts=checked(target);ms=checked(meta);orig=target.read_bytes();m0=meta.read_bytes();prior=json.loads(m0)
prefix=orig[:16]
assert len(orig)==30495 and not (prefix.startswith((b'\xff\xd8\xff',b'\x89PNG\r\n\x1a\n',b'GIF87a',b'GIF89a')) or (prefix[:4]==b'RIFF' and prefix[8:12]==b'WEBP')), 'Cached source is no longer the known invalid file'
assert prior.get('slot')=='extras' and prior.get('etag') in ('',ETAG), 'Metadata does not match the currently configured artwork'
new=base64.b64decode(JPEG,validate=True)
assert len(new)<3*1024*1024 and hashlib.sha256(new).hexdigest()==SHA and new.startswith(b'\xff\xd8\xff') and new.endswith(b'\xff\xd9')
def replace(p,b,st):
    fd,tmp=tempfile.mkstemp(prefix='.extras-r1674-',dir=root)
    try:
        with os.fdopen(fd,'wb') as f:
            os.fchown(f.fileno(),st.st_uid,st.st_gid);os.fchmod(f.fileno(),stat.S_IMODE(st.st_mode))
            f.write(b); f.flush(); os.fsync(f.fileno())
        os.replace(tmp,p)
    finally:
        if os.path.exists(tmp):os.unlink(tmp)
def same(p,st):
    now=checked(p)
    return (now.st_ino,now.st_size,now.st_mtime_ns)==(st.st_ino,st.st_size,st.st_mtime_ns)
snapshot=Path(tempfile.mkdtemp(prefix='andrik-extras-original-r1674-',dir='/var/backups'))
(snapshot/'extras.jpg').write_bytes(orig);(snapshot/'extras.meta.json').write_bytes(m0)
nxt=dict(prior,etag=ETAG,normalizedVersionR1214=1,width=1920,height=1080,normalizedAt=time.strftime('%Y-%m-%dT%H:%M:%SZ',time.gmtime()))
assert same(target,ts) and same(meta,ms), 'Cache changed while the cover repair was verified'
replace(target,new,ts)
replace(meta,json.dumps(nxt,ensure_ascii=False).encode(),ms)
assert hashlib.sha256(target.read_bytes()).hexdigest()==SHA and status()==before
print('EXTRAS_SOURCE_REPAIRED',len(new),'publisher_unchanged',before,flush=True)
'''
header='ETAG='+repr(etag)+'\nJPEG='+repr(base64.b64encode(jpg).decode())+'\nSHA='+repr(hashlib.sha256(jpg).hexdigest())+'\n'
ssh=['ssh','-i',os.path.expanduser('~/.ssh/id_ed25519'),'-o','BatchMode=yes','-o','StrictHostKeyChecking=yes','-o','ConnectTimeout=15','-o','ServerAliveInterval=10',os.environ['USER']+'@'+os.environ['HOST'],'sudo -n /usr/bin/python3 -I - --apply']
subprocess.run(ssh,input=(header+remote).encode(),check=True,timeout=60)
