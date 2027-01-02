import json, os, time, signal, re, unicodedata, fcntl
from pathlib import Path
from urllib.request import urlopen
ROOT=Path('/var/cache/andrik-radio-r622/clips')
# Never change the native protection settings, prepared files, stream or service.
TARGETS={'аsато ма'}
def norm(s):
    if not isinstance(s,str):return ''
    s=unicodedata.normalize('NFKC',s).casefold().strip()
    s=re.sub(r'^клип\s*•\s*','',s)
    s=re.sub(r'^andrik(?:\s+metal)?\s*[-—–:]\s*','',s)
    s=re.sub(r'[«»"!?]', '', s)
    s=re.sub(r'\s+',' ',s).strip()
    if s in ('asato ma','веди меня (asato ma)','веди меня / lead me (asato ma)','асато ма | да будет свет','асато ма (да будет свет)','asato ma | let there be light'):return 'асато ма'
    if s in ('not a personal drama','не личная драма | not a personal drama'):return 'не личная драма'
    return s
def read():
    with urlopen('http://127.0.0.1:8080/status',timeout=6) as f:s=json.load(f)
    m=s['runtimeMetricsR1160K'];a=m['rotationAudit'];p=a.get('preparation',{})
    return s,m,a,p,p.get('current') or {}
def identity(pid,parent):
    try:
        proc=Path('/proc')/str(pid)
        cmd=(proc/'cmdline').read_bytes().split(b'\0')
        st=(proc/'stat').read_text().rsplit(')',1)[1].split()
        if len(st)<20 or int(st[1])!=parent or not cmd or not cmd[0].endswith(b'ffmpeg'):return None
        if b'-progress' not in cmd or b'pipe:1' not in cmd:return None
        inputs=[Path(os.fsdecode(cmd[i+1])) for i,x in enumerate(cmd[:-1]) if x==b'-i']
        sources=[x for x in inputs if x.parent==ROOT and x.suffix=='.mp4' and '.r787-ready' not in x.name and x.is_file() and not x.is_symlink()]
        if len(sources)!=1:return None
        src=sources[0]
        ready=ROOT/(src.stem+'.r787-ready.mp4')
        outs=[x for x in cmd if re.fullmatch(re.escape(os.fsencode(ready))+rb'\.part-[0-9]+-[0-9]+\.mp4',x)]
        if len(outs)!=1 or int(st[16])!=19:return None
        threads=[cmd[i+1] for i,x in enumerate(cmd[:-1]) if x==b'-threads']
        if not threads or any(t!=b'1' for t in threads):return None
        return st[19],st[0],src,ready
    except (OSError,ValueError,IndexError):return None
def locate(parent):
    rows=[]
    for p in Path('/proc').iterdir():
        if p.name.isdigit():
            ident=identity(int(p.name),parent)
            if ident:rows.append((int(p.name),ident))
    return rows[0] if len(rows)==1 else None
def cache_ok(ready):
    source=Path(str(ready).replace('.r787-ready.mp4','.mp4'))
    return ready.is_file() and source.is_file() and ready.stat().st_size>100000 and ready.stat().st_mtime>=source.stat().st_mtime and Path(str(ready)+'.music-r1135-avsync-zero-pts').is_file()
def verified(title):
    hits=[]
    for mark in ROOT.glob('*.r787-ready.mp4.title.txt'):
        if norm(mark.read_text().strip())==title:
            ready=Path(str(mark).removesuffix('.title.txt'))
            if cache_ok(ready):hits.append(ready)
    return hits
def stop(sig,frame):raise SystemExit(128+sig)
signal.signal(signal.SIGTERM,stop);signal.signal(signal.SIGHUP,stop);signal.signal(signal.SIGINT,stop)
lock=open('/run/andrik-asato-exact-title-assist.lock','a')
fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
deadline=time.monotonic()+28*60
last=None; last_log=0; override=None; bound={}; original_pids=None
def restore():
    global override
    if not override:return
    pid,parent,stamp,src,title=override
    ident=identity(pid,parent)
    if ident and ident[0]==stamp and ident[2]==src and ident[1]!='T':
        try:
            s,m,a,p,c=read()
            if m.get('nodePid')==parent and norm(c.get('title'))==title and c.get('paused') is True:
                os.kill(pid,signal.SIGSTOP)
                print('Restored native pause on target',title,flush=True)
        except Exception:
            ident=identity(pid,parent)
            if ident and ident[0]==stamp and ident[2]==src:os.kill(pid,signal.SIGSTOP)
    override=None
try:
    while time.monotonic()<deadline:
        s,m,a,p,c=read()
        clips=a.get('clips',[])
        by={t:[x for x in clips if norm(x.get('title'))==t] for t in TARGETS}
        if any(len(v)>1 for v in by.values()):raise RuntimeError('Ambiguous catalogue target')
        now=time.monotonic()
        metrics=(m.get('publisherPid'),m.get('nodePid'),m.get('audioBytesSubmitted'),m.get('actualVideoFramesSubmitted'),now)
        if original_pids is None:original_pids=metrics[:2]
        if metrics[:2]!=original_pids:raise RuntimeError('Stream processes changed; stop assisting')
        fps=pcm=0
        if last and metrics[:2]==last[:2] and all(isinstance(z,int) for z in metrics[2:4]+last[2:4]):
            dt=now-last[4]
            fps=(metrics[3]-last[3])/dt
            pcm=(metrics[2]-last[2])/dt
        last=metrics
        cpu=p.get('cpu')
        watchdog=(s.get('watchdogR1293') or {}).get('r792') or {}
        healthy=s.get('transportHealthy') is True and s.get('publisherRunning') is True and watchdog.get('lanes')==watchdog.get('expected')==2 and fps>=23 and pcm>=155000
        done={}
        for t,rows in by.items():
            if rows and rows[0].get('ready') is True:
                hits=verified(t)
                if len(hits)==1:done[t]=hits[0].stat().st_size
        if len(done)==1 and healthy:
            print('READY',json.dumps({'targets':done,'ready':sum(x.get('ready') is True for x in clips),'total':len(clips),'fps':round(fps,2),'cpu':cpu,'transport':True,'nativeGuardUnchanged':True},ensure_ascii=False),flush=True)
            break
        title=norm(c.get('title'));parent=m.get('nodePid')
        paused=c.get('paused') is True
        reason=c.get('pauseReason')
        if not any(norm(x.get('title'))=='не личная драма' and x.get('ready') is True for x in clips) or title not in TARGETS or not by.get(title) or title in done or not isinstance(parent,int) or c.get('stage')!='encoding':
            restore()
        else:
            row=locate(parent)
            if row:
                pid,(stamp,st,src,ready)=row
                # Never assist a refresh of an already valid existing cache.
                if cache_ok(ready):restore();row=None
                else:
                    if title in bound and bound[title]!=(src,ready):raise RuntimeError('Cache source changed')
                    if title not in bound:
                        if any(v[0]==src for v in bound.values()):raise RuntimeError('Shared target source')
                        bound[title]=(src,ready)
                        print('TARGET_CACHE',title,src.name,'source_bytes',src.stat().st_size,flush=True)
                    if not paused:override=None
                    if paused and reason=='cpu' and healthy and isinstance(cpu,(int,float)) and cpu<90 and st=='T':
                        s2,m2,a2,p2,c2=read();i2=identity(pid,parent)
                        if m2.get('nodePid')==parent and norm(c2.get('title'))==title and c2.get('stage')=='encoding' and c2.get('paused') is True and c2.get('pauseReason')=='cpu' and s2.get('transportHealthy') is True and isinstance(p2.get('cpu'),(int,float)) and p2['cpu']<90 and i2==(stamp,'T',src,ready):
                            os.kill(pid,signal.SIGCONT);override=(pid,parent,stamp,src,title)
                    elif override and (reason!='cpu' or not healthy or not isinstance(cpu,(int,float)) or cpu>=94):restore()
            if not row:restore()
        if now-last_log>=15:
            print('PROGRESS',json.dumps({'targetsFound':{t:len(v) for t,v in by.items()},'done':done,'current':c.get('title'),'stage':c.get('stage'),'percent':c.get('percent'),'paused':paused,'reason':reason,'cpu':cpu,'fps':round(fps,2),'pcm':round(pcm),'healthy':healthy,'ready':sum(x.get('ready') is True for x in clips),'total':len(clips),'override':bool(override),'titles':[x.get('title') for x in clips if x.get('ready') is not True]},ensure_ascii=False),flush=True);last_log=now
        time.sleep(2)
    else:print('ASSIST_WINDOW_ENDED native guard unchanged',flush=True)
finally:restore()
