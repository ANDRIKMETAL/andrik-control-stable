#!/usr/bin/env python3
"""Build a bounded, ticker-baked MP3 visual cache on the CI runner, not the live VPS."""
import os, sys, json, re, hashlib, subprocess, tempfile, pathlib, math, time, urllib.request
from pathlib import Path
SLOTS=('illusion','ocean','trika','beyond','silent','no-one-to-become','extras')
ROOT='/var/cache/andrik-radio-r622'
slot=sys.argv[1]
assert slot=="extras"  # R1672 retries only the invalid Extras image fallback
host=os.environ['USER']+'@'+os.environ['HOST']
ssh=['ssh','-i',os.path.expanduser('~/.ssh/id_ed25519'),'-o','BatchMode=yes','-o','StrictHostKeyChecking=yes','-o','ConnectTimeout=15','-o','ServerAliveInterval=10',host,'sudo -n /usr/bin/python3 -I - --apply']
def remote(code, payload=None, output=None):
    if payload is not None:
        # Remote Python code is followed by bytes, all conveyed through SSH stdin.
        import base64
        code='PAYLOAD='+repr(base64.b64encode(payload).decode())+'\n'+code
    return subprocess.run(ssh,input=code.encode(),stdout=output if output is not None else subprocess.PIPE,check=True,timeout=180).stdout
def settings():
    request=urllib.request.Request('https://andrikmetal.com/api/radio/visual-settings-r1442',headers={'User-Agent':'ANDRIK-owner-storage-audit','Cache-Control':'no-cache'})
    with urllib.request.urlopen(request,timeout=20) as r:v=json.load(r)
    assert v['ticker']['enabled'] is True and v['ticker']['albumStyle']=='scroll'
    return v
configured=settings()
inventory=r'''
import os,json,re,hashlib,stat,urllib.request
from pathlib import Path
root=Path('/var/cache/andrik-radio-r622'); visual=root/'visuals'
slot=SLOT
with urllib.request.urlopen('http://127.0.0.1:8080/status',timeout=5) as r:s=json.load(r)
v=CONFIGURED
assert s.get('transportHealthy') is True and s.get('publisherRunning') is True
assert v['ticker']['enabled'] is True and v['ticker']['albumStyle']=='scroll'
text=' '.join((root/'live-ticker.txt').read_text().split())
assert text
h=2166136261
for c in '38|'+text:h=((h^ord(c))*16777619)&0xffffffff
png=root/('r1436-emoji-'+format(h,'x')+'-'+str(len(text.encode()))+'.png')
assert png.is_file() and not png.is_symlink() and png.stat().st_size>500
def sig(p):
 t=p.stat();return {'name':p.name,'size':t.st_size,'mtime':t.st_mtime_ns//1000000}
sources=[]
meta=visual/('album-loop-r1442-'+slot+'.json')
legacy=visual/('album-loop-r1442-'+slot+'.mp4')
wanted=v['albums'][slot]['video']['etag']
if v['albums'][slot]['kind']=='video':
 try:
  d=json.loads(meta.read_text())
  if d.get('normalizer')=='R1520-ALBUM-NATIVE-DURATION-PINGPONG-32S' and d.get('etag')==wanted and d.get('reverse') is True and abs(float(d['seconds'])-2*float(d['inputSeconds']))<.08 and legacy.is_file():sources.append(legacy)
 except (OSError,ValueError,TypeError,KeyError):pass
 if not sources:
  paths=sorted(visual.glob('album-loop-r1473-'+slot+'-*.mp4'))
  # Only the current etag-named ready loop; never pick an ambiguous historical version.
  expected=s['runtimeMetricsR1160K']['albumPingPongR1473']['albums'][slot]
  if expected.get('ready') and expected.get('readyEtag')==wanted:
   for candidate in paths:
    if any(candidate.stem.endswith(hashlib.new(algo,e.encode()).hexdigest()[:16]) for algo in ('sha1','sha256','md5') for e in (wanted,wanted.strip('"'))):sources.append(candidate)
   if not sources and len(paths)==1:sources=paths
# Also support the current static fallback without changing the configured video selection.
image=visual/('album-background-r1211-'+slot+'.jpg')
if (slot=='extras' or v['albums'][slot]['kind']=='image') and image.is_file():sources.append(image)
text_hash=hashlib.sha256(text.encode()).hexdigest()
remaining=[]
for p in sources:
 if p.suffix!='.jpg' or not p.is_file() or p.is_symlink():continue
 entry=sig(p)
 out=visual/('album-scroll-r1646-'+slot+('-image' if p.suffix=='.jpg' else '-video')+'.mp4')
 try:
  m=json.loads(Path(str(out)+'.json').read_text())
  if not out.is_symlink() and m['source']==entry and m['ticker']==sig(png) and m['tickerTextHash']==text_hash and m['outputSize']==out.stat().st_size and m['revision']=='R1646' and abs(m['speed']/110-1)<=.03:
   continue
 except (OSError,ValueError,TypeError,KeyError):pass
 remaining.append(entry)
print(json.dumps({'sources':remaining,'eligible':sum(1 for p in sources if p.suffix=='.jpg' and p.is_file() and not p.is_symlink()),'ticker':sig(png),'tickerTextHash':text_hash,'publisher':s['runtimeMetricsR1160K']['publisherPid']}))
'''
info=json.loads(remote('SLOT='+repr(slot)+'\nCONFIGURED='+repr(configured)+'\n'+inventory))
print('INVENTORY',slot,[(x['name'],x['size']) for x in info['sources']],flush=True)
if not info['sources']:
    if info['eligible']>0:print('CACHE_ALREADY_READY',slot,flush=True);raise SystemExit(0)
    raise SystemExit('No verified source for '+slot)
def download(entry, directory, dest):
    code='ENTRY='+repr(entry)+'\nDIR='+repr(directory)+r'''
import os,stat,sys,shutil
from pathlib import Path
p=Path(DIR)/ENTRY['name']
assert p.parent==Path(DIR) and p.name==ENTRY['name'] and not p.is_symlink()
with p.open('rb') as f:
 s=os.fstat(f.fileno());assert stat.S_ISREG(s.st_mode) and s.st_size==ENTRY['size'] and s.st_mtime_ns//1000000==ENTRY['mtime']
 shutil.copyfileobj(f,sys.stdout.buffer,1024*1024)
 s=os.fstat(f.fileno());assert s.st_size==ENTRY['size'] and s.st_mtime_ns//1000000==ENTRY['mtime']
'''
    with open(dest,'wb') as f:remote(code,output=f)
    assert dest.stat().st_size==entry['size']
def run(cmd,timeout=600):
    subprocess.run(cmd,check=True,timeout=timeout)
def still_demuxer(path):
    with path.open('rb') as f: magic=f.read(32)
    if magic.startswith(bytes.fromhex('ffd8ff')): return 'jpeg_pipe'
    if magic.startswith(bytes.fromhex('89504e470d0a1a0a')): return 'png_pipe'
    if magic[:4]==b'RIFF' and magic[8:12]==b'WEBP': return 'webp_pipe'
    if magic[:6] in (b'GIF87a',b'GIF89a'): return 'gif'
    if magic[4:8]==b'ftyp' and magic[8:12] in (b'avif',b'avis'): return 'mov'
    raise RuntimeError('Extras image has no supported raster signature')

def probe(path):
    return json.loads(subprocess.check_output(['ffprobe','-v','error','-select_streams','v:0','-show_entries','stream=width,height,pix_fmt,avg_frame_rate,nb_frames,duration','-of','json',str(path)],timeout=25))['streams'][0]
def choose(frames,width,still):
    nominal=(1920+width)/110*25
    if still:return round(nominal), (1920+width)*25/round(nominal)
    for tolerance in (.02,.03):
        for multiples in range(1,1+min(16,5600//frames)):
            n=frames*multiples
            turns=max(1,round(n/nominal))
            speed=(1920+width)*25*turns/n
            if abs(speed/110-1)<=tolerance:return n,speed
    return None
def upload(path,entry,meta):
    # Upload only a derived cache object. Original video and all live state stay untouched.
    name='album-scroll-r1646-'+slot+('-image' if entry['name'].endswith('.jpg') else '-video')+'.mp4'
    data=path.read_bytes()
    assert len(data)<=350*1024*1024
    meta['outputSha256']=hashlib.sha256(data).hexdigest()
    meta['outputSize']=len(data)
    # Stream bytes through SSH with a tiny fixed header + binary file using base64 in chunks.
    # Python reads the source program via -; transfer via a separate root process using stdin.
    # A local temporary script containing data would cost RAM; instead pipe bytes over an
    # SSH command that explicitly accepts binary on stdin using python -c.
    receiver=r'''
import os,sys,json,hashlib,stat,tempfile,shutil,urllib.request
from pathlib import Path
root=Path('/var/cache/andrik-radio-r622'); directory=root/'visuals'
assert directory.resolve()==directory
name=META['cacheName']; assert name in ['album-scroll-r1646-'+SLOT+'-image.mp4','album-scroll-r1646-'+SLOT+'-video.mp4']
def sig(p):
 t=p.stat();return {'name':p.name,'size':t.st_size,'mtime':t.st_mtime_ns//1000000}
def valid():
 src=directory/META['source']['name']; png=root/META['ticker']['name']
 assert src.parent==directory and png.parent==root and not src.is_symlink() and not png.is_symlink()
 assert sig(src)==META['source'] and sig(png)==META['ticker']
 assert hashlib.sha256(' '.join((root/'live-ticker.txt').read_text().split()).encode()).hexdigest()==META['tickerTextHash']
 v=CONFIGURED
 assert v['ticker']['enabled'] is True and v['ticker']['albumStyle']=='scroll'
valid()
assert shutil.disk_usage('/').free>=5*1024**3+META['outputSize']
target=directory/name; metadata=directory/(name+'.json')
for p in (target,metadata):assert not p.is_symlink()
fd,tmp=tempfile.mkstemp(prefix='.'+name+'.part-',dir=directory)
h=hashlib.sha256();n=0
try:
 with os.fdopen(fd,'wb') as f:
  stage=Path(STAGE)
  assert stage.parent==Path('/tmp') and stage.name.startswith('andrik-r1646-') and not stage.is_symlink()
  with stage.open('rb') as source:
   assert stat.S_ISREG(os.fstat(source.fileno()).st_mode)
   while True:
    b=source.read(1024*1024)
    if not b:break
    n+=len(b)
    if n>META['outputSize']:raise RuntimeError('oversize')
    h.update(b);f.write(b)
  f.flush();os.fsync(f.fileno());os.fchmod(f.fileno(),0o644)
 assert n==META['outputSize'] and h.hexdigest()==META['outputSha256']
 valid()
 os.replace(tmp,target)
 fd,mtemp=tempfile.mkstemp(prefix='.'+name+'.meta-',dir=directory)
 try:
  with os.fdopen(fd,'w') as f:json.dump(META,f);f.flush();os.fsync(f.fileno());os.fchmod(f.fileno(),0o644)
  os.replace(mtemp,metadata)
 finally:Path(mtemp).unlink(missing_ok=True)
 print('CACHE_STAGED',name,n,flush=True)
finally:Path(tmp).unlink(missing_ok=True)
'''
    # Use the same authorized sudo command as the existing VPS maintenance tasks.
    # Transfer to a random, private file as the SSH user, then verify as root.
    import shlex
    meta['cacheName']=name
    stage=subprocess.check_output(ssh[:-1]+['umask 077; mktemp /tmp/andrik-r1646-XXXXXXXXXXXX'],timeout=20).decode().strip()
    if not re.fullmatch(r'/tmp/andrik-r1646-[A-Za-z0-9]+',stage):raise RuntimeError('Unexpected staging path')
    try:
        with open(path,'rb') as f:
            subprocess.run(ssh[:-1]+['umask 077; cat > '+shlex.quote(stage)],stdin=f,check=True,timeout=180)
        current=settings()
        if current['albums'][slot]!=configured['albums'][slot]:raise RuntimeError('Album settings changed during preparation')
        receipt=remote('META='+repr(meta)+'\nSLOT='+repr(slot)+'\nSTAGE='+repr(stage)+'\nCONFIGURED='+repr(current)+'\n'+receiver)
        print(receipt.decode().strip(),flush=True)
    finally:
        subprocess.run(ssh[:-1]+['rm -f -- '+shlex.quote(stage)],check=False,timeout=20)
with tempfile.TemporaryDirectory() as d:
    p=Path(d);png=p/'ticker.png';download(info['ticker'],ROOT,png)
    width=int.from_bytes(png.read_bytes()[16:20],'big')
    assert 20<=width<=30000
    for entry in info['sources']:
        source=p/entry['name'];download(entry,ROOT+'/visuals',source)
        still=source.suffix=='.jpg'
        if not still:raise RuntimeError('Only the Extras image fallback may be rendered')
        frames=1
        demuxer=still_demuxer(source)
        print('CACHE_INPUT_FORMAT',slot,demuxer,entry['size'],flush=True)
        normalized=p/'normalized-cover.png'
        run(['ffmpeg','-hide_banner','-v','error','-xerror','-y','-threads','1','-f',demuxer,'-i',str(source),'-map','0:v:0','-frames:v','1','-an','-threads','1',str(normalized)],timeout=30)
        st=probe(normalized)
        assert 32<=st['width']<=8192 and 32<=st['height']<=8192
        result=choose(frames,width,still)
        if result is None:
            raise RuntimeError('No seamless period within 3 percent: '+entry['name'])
        n,speed=result;out=p/'ready.mp4'
        graph="[0:v]scale=1920:1080:flags=fast_bilinear"+(":in_range=pc:out_range=tv" if still else "")+",setsar=1,setdar=16/9,drawbox=x=0:y=ih-76:w=iw:h=76:color=black@0.58:t=fill,format=yuv420p,loop=loop=-1:size=1:start=0,setpts=N/(25*TB)[b];[1:v]format=yuva420p,setpts=PTS-STARTPTS[t];[b][t]overlay=x='W-mod(t*"+format(speed,'.10f')+r"\,w+W)':y='H-76+(76-h)/2':eof_action=repeat:repeatlast=1:eval=frame:format=yuv420,format=yuv420p[o]"
        if not still:raise RuntimeError('R1672 accepts only the Extras image fallback')
        # Decode and scale the still once; loop its already-converted frame at 25 fps.
        print('CACHE_RENDER_START',slot,n,round(speed,3),flush=True)
        inp=['-framerate','25','-i',str(normalized)]
        run(['ffmpeg','-hide_banner','-loglevel','error','-stats_period','15','-progress','pipe:1','-y','-threads','2','-filter_complex_threads','1',*inp,'-framerate','1','-i',str(png),'-filter_complex',graph,'-map','[o]','-frames:v',str(n),'-an','-sn','-dn','-c:v','libx264','-preset','ultrafast','-crf','18','-maxrate','12M','-bufsize','24M','-g','50','-bf','0','-threads','2','-r','25','-pix_fmt','yuv420p','-color_range','tv','-movflags','+faststart',str(out)])
        st=probe(out)
        print('CACHE_PROBE',slot,st,'expected_frames',n,flush=True)
        assert st['width']==1920 and st['height']==1080 and st['pix_fmt']=='yuv420p' and st['avg_frame_rate']=='25/1' and int(st['nb_frames'])==n
        run(['ffmpeg','-hide_banner','-v','error','-xerror','-threads','2','-i',str(out),'-map','0:v:0','-f','null','-'],timeout=180)
        meta={'revision':'R1646','source':entry,'ticker':info['ticker'],'tickerTextHash':info['tickerTextHash'],'frames':n,'speed':speed,'duration':n/25}
        print('CACHE_RENDERED',slot,entry['name'],n/25,round(speed,3),out.stat().st_size,flush=True)
        upload(out,entry,meta);out.unlink();source.unlink()
