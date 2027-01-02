# Extend only the already-installed V3 deadline. No changes to rendering or guard settings.
import os,sys,time,json,stat,hashlib,subprocess,tempfile,fcntl,signal
from pathlib import Path
from urllib.request import urlopen
P=Path('/opt/andrik-radio/radio247/server.mjs')
SERVICE='andrik-radio.service'
EXPECTED='5d69ec818aa57039b3693189f6811dd616861fafb3e2c5ba1740892f6e167923'
MARK=Path('/run/andrik-radio-holiday-2027.disabled')
BACKUPS=Path('/var/backups/andrik-radio-holiday-2027')
def log(*a):print(*a,flush=True)
def digest(b):return hashlib.sha256(b).hexdigest()
def status():
    with urlopen('http://127.0.0.1:8080/status',timeout=6) as r:return json.load(r)
def sample():
    s=status();m=s['runtimeMetricsR1160K'];g=s['watchdogR1293']['r792'];p=m['rotationAudit']['preparation']
    return dict(time=time.monotonic(),pid=m['publisherPid'],node=m['nodePid'],frames=m['actualVideoFramesSubmitted'],pcm=m['audioBytesSubmitted'],cpu=p.get('cpu'),load=p.get('load'),prep=bool(p.get('current')),healthy=s.get('transportHealthy') is True and s.get('publisherRunning') is True,lanes=g.get('lanes'),expected=g.get('expected'),hold=s.get('safeRestartBackupHoldActiveR1287'),overlay=s.get('holidayOverlayR2027'),ticker=s.get('clipPreparationR1469'),version=s.get('version'),currentType=(s.get('current') or {}).get('type'),currentTitle=(s.get('current') or {}).get('title'))
def rate(a,b):
    dt=b['time']-a['time']
    return (b['frames']-a['frames'])/dt,(b['pcm']-a['pcm'])/dt
def lane_ok(s):return s['healthy'] and s['lanes']==s['expected']==2 and s['pid']>0 and not s['hold']
def preflight():
    end=time.monotonic()+420; prev=None;n=0
    while time.monotonic()<end:
        s=sample()
        safe=lane_ok(s) and not s['prep'] and isinstance(s['cpu'],(int,float)) and s['cpu']<75 and isinstance(s['load'],(int,float)) and s['load']<2.8 and s['currentType']=='track'
        if safe and prev and s['pid']==prev['pid'] and s['node']==prev['node']:
            v,a=rate(prev,s);safe=23.5<=v<=26.5 and 155000<=a<=198000
            n=n+1 if safe else 0
        else:n=0
        log('PRECHECK',json.dumps({k:v for k,v in s.items() if k not in ('time','overlay')},ensure_ascii=False),'stable_intervals',n)
        if n>=3:return s
        prev=s if safe else None;time.sleep(4)
    raise RuntimeError('No safe quiet MP3 interval; no restart')
def verify(old_pid,want_overlay):
    until=time.monotonic()+125; prev=None;n=0
    while time.monotonic()<until:
        try:
            s=sample(); ov=s['overlay'] or {}
            ok=lane_ok(s) and s['pid']!=old_pid and (not want_overlay or (ov.get('revision')=='R2027-HOLIDAY-V3' and ov.get('expiresAt')=='2027-01-07T23:00:00.000Z' and (s['ticker'] or {}).get('tickerAutoReencode') is False))
            if ok and prev and s['pid']==prev['pid']:
                v,a=rate(prev,s);ok=23.5<=v<=26.5 and 155000<=a<=198000
                n=n+1 if ok else 0
                log('POSTCHECK',json.dumps({'pid':s['pid'],'fps':round(v,2),'pcmPerSecond':round(a),'cpu':s['cpu'],'lanes':s['lanes'],'healthy':s['healthy'],'overlay':ov,'intervals':n},ensure_ascii=False))
                if n>=4:return s
            else:n=0
            prev=s if ok else None
        except (OSError,ValueError,TypeError,KeyError):prev=None;n=0
        time.sleep(4)
    raise RuntimeError('Live transport and cadence verification timed out')
def system(*args,timeout=80):subprocess.run(['systemctl',*args],check=True,timeout=timeout)
def atomic(old,new,meta):
    fd,name=tempfile.mkstemp(prefix='.holiday-2027-',dir=P.parent)
    try:
        with os.fdopen(fd,'wb') as f:
            f.write(new);f.flush();os.fchown(f.fileno(),meta.st_uid,meta.st_gid);os.fchmod(f.fileno(),stat.S_IMODE(meta.st_mode));os.fsync(f.fileno())
        if P.is_symlink() or P.read_bytes()!=old:raise RuntimeError('Concurrent source edit')
        os.replace(name,P)
        d=os.open(P.parent,os.O_DIRECTORY)
        try:os.fsync(d)
        finally:os.close(d)
    finally:Path(name).unlink(missing_ok=True)
def validate(text):
    old="const expires=Date.parse('2027-01-02T00:00:00+01:00');"
    new="const expires=Date.parse('2027-01-08T00:00:00+01:00');"
    required=['const CLIP_TICKER_AUTO_REENCODE_R2027=false;','if(!CLIP_TICKER_AUTO_REENCODE_R2027)return false;','if(!CLIP_TICKER_AUTO_REENCODE_R2027)return;',"revision:'R2027-HOLIDAY-V3'","if(isFrame&&Buffer.isBuffer(chunk))holidayOverlayR2027.apply(chunk,r1085);"]
    if text.count(old)!=1 or new in text or any(text.count(x)!=1 for x in required):raise RuntimeError('Unexpected live anchor; no changes')
    patched=text.replace(old,new,1)
    if patched.replace(new,old,1)!=text:raise RuntimeError('Nondeadline changes detected')
    return patched.encode()
def audit_cache():
    cache=Path('/var/cache/andrik-radio-r622/clips')
    rows={}
    for titlefile in cache.glob('*.r787-ready.mp4.title.txt'):
      title=titlefile.read_text().strip()
      if not title.startswith('КЛИП • ANDRIK — '):continue
      ready=Path(str(titlefile).removesuffix('.title.txt'))
      source=Path(str(ready).replace('.r787-ready.mp4','.mp4'))
      marker=Path(str(ready)+'.music-r1135-avsync-zero-pts')
      if not (ready.is_file() and source.is_file() and marker.is_file() and ready.stat().st_size>100000 and ready.stat().st_mtime>=source.stat().st_mtime):raise RuntimeError('Invalid cache metadata; no restart')
      rs=ready.stat();ss=source.stat();ms=marker.stat()
      rows[ready.name]=(title,rs.st_size,rs.st_mtime_ns,ss.st_size,ss.st_mtime_ns,ms.st_mtime_ns)
    s=status();clips=s['runtimeMetricsR1160K']['rotationAudit']['clips']
    if len(rows)<24 or len(rows)!=len(clips) or not all(c.get('ready') is True for c in clips):raise RuntimeError('All 24+ clips must be ready before restart')
    log('CACHE_AUDIT',json.dumps({'validMetadata':len(rows),'total':len(clips),'tickerAutoReencode':(s.get('clipPreparationR1469') or {}).get('tickerAutoReencode')},ensure_ascii=False))
    return rows
def verify_paint(live):
    end=time.monotonic()+115
    prev=live
    while time.monotonic()<end:
        time.sleep(4)
        cur=sample()
        v,a=rate(prev,cur)
        ov=cur['overlay'] or {}
        count=ov.get('drawn',0)-(prev['overlay'] or {}).get('drawn',0)
        log('PAINTCHECK',json.dumps({'fps':round(v,2),'pcmPerSecond':round(a),'lanes':cur['lanes'],'cpu':cur['cpu'],'load':cur['load'],'deltaPaint':count,'overlay':ov},ensure_ascii=False))
        if lane_ok(cur) and cur['pid']==prev['pid'] and 23.5<=v<=26.5 and 155000<=a<=198000 and count>=25 and time.time()*1000-ov.get('lastFrameAt',0)<5000:
            log('HOLIDAY_REAL_FRAMES_VERIFIED',ov['drawn'],count)
            return True
        prev=cur
    log('HOLIDAY_UNVERIFIED_WITH_TRANSPORT_RUNNING')
    return False
def main():
    if os.geteuid()!=0 or '--apply' not in sys.argv:raise RuntimeError('explicit apply required')
    if time.time()>=1799362800:raise RuntimeError('Holiday extension expired')
    if MARK.exists():raise RuntimeError('Emergency disable marker already exists; no changes')
    signal.signal(signal.SIGHUP,signal.SIG_IGN);os.umask(0o077)
    locks=[]
    for path in ('/run/lock/andrik-radio-deploy.lock','/run/andrik-live-clip-sync-r1637.lock','/run/andrik-live-avsync-r1637.lock'):
        f=os.fdopen(os.open(path,os.O_CREAT|os.O_WRONLY|os.O_NOFOLLOW,0o600),'wb')
        fcntl.flock(f,fcntl.LOCK_EX|fcntl.LOCK_NB);locks.append(f)
    system('is-active','--quiet',SERVICE)
    meta=P.lstat()
    if not stat.S_ISREG(meta.st_mode) or meta.st_nlink!=1:raise RuntimeError('Unsafe source path')
    old=P.read_bytes()
    if digest(old)!=EXPECTED:raise RuntimeError('Live source differs from preflight; no changes')
    new=validate(old.decode())
    with tempfile.NamedTemporaryFile(suffix='.mjs',dir=P.parent) as f:
        f.write(new);f.flush();subprocess.run(['node','--check',f.name],check=True,timeout=15)
    BACKUPS.mkdir(mode=0o700,parents=True,exist_ok=True)
    backup=Path(tempfile.mkdtemp(prefix='r2027-extension-',dir=BACKUPS))/'server.mjs'
    with open(backup,'xb') as f:f.write(old);f.flush();os.fsync(f.fileno())
    if digest(backup.read_bytes())!=EXPECTED:raise RuntimeError('Backup hash incorrect')
    log('BACKUP_VERIFIED',digest(old),'PATCH_SHA',digest(new))
    cache_before=audit_cache()
    baseline=preflight();pid=baseline['pid']
    if audit_cache()!=cache_before:raise RuntimeError('Cache changed during preflight; no restart')
    log('RESTART_AUTHORIZED_PREFLIGHT_OK',pid)
    changed=False;restart_attempted=False
    try:
        atomic(old,new,meta);changed=True
        restart_attempted=True;system('restart',SERVICE)
        live=verify(pid,True);ov=live['overlay'] or {}
        log('LIVE_VERIFIED',json.dumps({'pid':live['pid'],'node':live['node'],'lanes':live['lanes'],'overlay':ov,'ticker':live['ticker'],'cpu':live['cpu']},ensure_ascii=False))
        if not ov.get('drawn',0):
            log('OVERLAY_WAITING_FOR_HEADROOM',ov.get('reason'))
        else:log('HOLIDAY_ACTIVE',ov['drawn'],ov.get('reason'))
    except BaseException as e:
        log('ROLLBACK',type(e).__name__,str(e)[:200])
        if changed and P.read_bytes()==new:atomic(new,old,meta)
        elif changed:raise RuntimeError('Unexpected concurrent source change; refusing blind rollback') from e
        if restart_attempted:
            system('restart',SERVICE);restored=verify(0,False);log('ORIGINAL_SERVICE_RESTORED',restored['pid'])
        raise
    # Cosmetic verification does not trigger an additional restart.
    if audit_cache()!=cache_before:raise RuntimeError('Cache metadata changed unexpectedly; do not restart again')
    if not verify_paint(live):
        log('RECHECK_REQUIRED_NO_FURTHER_RESTART')

if __name__=='__main__':main()
