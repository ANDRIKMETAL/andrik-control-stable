"""Install the seventh background on the existing R1671 build, retaining local radio fixes."""
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import signal
import stat
import subprocess
import sys
import tempfile
import time
from urllib.request import urlopen

ROOT = Path('/opt/andrik-radio/radio247')
UNIT = 'andrik-radio.service'
REVISION = '+VNE-IMEN'
# The production service includes continuity and resource limits newer than the git snapshot.
PINNED = {
    'album-pingpong-r1473.mjs':'ef57421caac358df1d244e91e7ed55729c7cf6c2d9301c41e0f1c61c86727cb4',
    'visual-controls-r1442.mjs':'e729c38bdd10c639af5b34180c33991c798b6718e86950e9700b915322febb3b',
    'server.mjs':'b0c3b5067bf7c063c8147ad3614cbdfc4482574f98899e3cdf83ca1e742aa221',
}
OWNER = r"""  if(/^albums\/vne-imen\//i.test(key))return 'vne-imen';
  if(!/^albums\//i.test(key) && (String(item.pickerAlbum||item.albumSlug||'').toLowerCase()==='vne-imen' ||
     /^(?:вне им[её]н|vne[-_ ]imen)(?: \(.*\))?$/iu.test(album)))return 'vne-imen';
"""
SCALE = "'scale=1920:1080:flags=lanczos,setsar=1,format=yuv420p'"
# Preserve the aspect of the square fallback. A 1920x1080 custom backdrop uses the entire frame.
NEW_SCALE = """slot==='vne-imen'
        ? 'scale=1920:1080:force_original_aspect_ratio=decrease:force_divisible_by=2:flags=lanczos,pad=1920:1080:(ow-iw)/2:(oh-ih)/2:color=0x060b12,setsar=1,format=yuv420p'
        : """ + SCALE

def log(*args):
    print('RADIO_SLOT', *args, flush=True)

def require(condition, reason):
    if not condition:
        raise RuntimeError(reason)

def once(source, old, new):
    require(source.count(old)==1, 'Expected one source anchor: '+old[:46])
    return source.replace(old,new,1)

def patch(name, source):
    require('vne-imen' not in source, 'Seventh background already present')
    literal = r"""(['"])silent\1\s*,\s*(['"])no-one-to-become\2"""
    source, arrays = re.subn(literal,lambda m:m.group()+",'vne-imen'",source)
    source, patterns = re.subn(r'\|silent\|no-one-to-become', '|silent|no-one-to-become|vne-imen',source)
    log(name, 'slot arrays',arrays,'patterns',patterns)
    if name=='visual-controls-r1442.mjs':
        require(arrays==1 and patterns==0, 'Unknown video selection module')
    elif name=='album-pingpong-r1473.mjs':
        require(arrays+patterns==2, 'Unknown loop builder slot layout')
    elif name=='server.mjs':
        require((arrays,patterns)==(8,7),'Unknown renderer slot layout')
        marker=r"  if(/^albums\/no-one-to-become\//i.test(key)"
        source=once(source,marker,OWNER+marker)
        key="  'no-one-to-become':'https://andrikmetal.com/assets/"
        source=once(source,key,"  'vne-imen':'https://andrikmetal.com/assets/vne-imen-cover.webp',\n"+key)
        source=once(source,SCALE,NEW_SCALE)
        version_end='+R1671-BG-HEADROOM' if '+R1671-BG-HEADROOM' in source else '-MP3-CACHE'
        source=once(source,version_end+"',",version_end+REVISION+"',")
    else:
        raise ValueError(name)
    return source

def health():
    with urlopen('http://127.0.0.1:8080/status',timeout=6) as result:
        s=json.load(result)
    metrics=s['runtimeMetricsR1160K']
    current=s.get('current') or {}
    return dict(
        version=s['version'],node=int(metrics['nodePid']),pub=int(metrics.get('publisherPid') or 0),
        live=s.get('publisherRunning') is True and s.get('transportHealthy') is True,
        lanes=int(s.get('rtmpsEstablishedConnectionsR792') or 0),expected=int(s.get('rtmpsExpectedConnectionsR792') or 0),
        sync=(metrics.get('musicClipR1480') or {}).get('advanceMs'),
        rotation=(metrics.get('rotationControlR1640') or {}).get('desired'),
        kind=current.get('type') if isinstance(current,dict) else None,
        audio=int(metrics.get('audioBytesSubmitted') or 0),
        frames=int(metrics.get('actualVideoFramesSubmitted') or 0)
    )

def live(info):
    return info['live'] and info['lanes']==info['expected']==2 and info['pub']>0 and info['node']>0

def replace(target,before,after,meta):
    fd,tmp=tempfile.mkstemp(prefix='.vne-imen-',dir=target.parent)
    try:
        with os.fdopen(fd,'wb') as f:
            f.write(after)
            os.fchown(fd,meta.st_uid,meta.st_gid)
            os.fchmod(fd,stat.S_IMODE(meta.st_mode))
            f.flush()
            os.fsync(fd)
        require(not target.is_symlink() and target.read_bytes()==before, 'Concurrent edit: '+target.name)
        os.replace(tmp,target)
    finally:
        Path(tmp).unlink(missing_ok=True)

def verify(old):
    until=time.monotonic()+165
    last=None
    good=0
    while time.monotonic()<until:
        try:
            s=health()
            if (live(s) and s['version']==old['version']+REVISION and s['node']!=old['node']
                and s['pub']!=old['pub'] and s['sync']==old['sync'] and s['rotation']==old['rotation']):
                moving=last and s['pub']==last['pub'] and s['audio']>last['audio'] and s['frames']>last['frames']
                good=good+1 if moving else 1
                last=s
                if good>=3:
                    log('VERIFIED',s['version'],'dual ingest healthy, audio/video advancing, unchanged mix and sync')
                    return
            else:
                last=None
        except (OSError,ValueError,TypeError,KeyError):
            last=None
        time.sleep(3)
    raise RuntimeError('Dual ingest verification timeout')

def main():
    require(sys.argv[1:] in (['--check'],['--activate']),'Use --check or --activate')
    require(os.geteuid()==0 and ROOT.resolve()==ROOT,'Unexpected installation root')
    os.umask(0o077)
    signal.signal(signal.SIGHUP,signal.SIG_IGN)
    lock=os.open('/run/lock/andrik-radio-deploy.lock', os.O_CREAT|os.O_RDWR|os.O_NOFOLLOW,0o600)
    fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
    old=health()
    if old['version'].endswith(REVISION):
        require(live(old),'Service already updated but not healthy')
        log('Already installed. No restart.')
        return
    require(old['version'].endswith('+R1671-BG-HEADROOM'),'Unexpected running version')
    require(isinstance(old['sync'],int) and isinstance(old['rotation'],dict),'Missing live settings')
    proc=Path('/proc')/str(old['node'])
    node=(proc/'exe').resolve()
    require(node.name in ('node','nodejs') and node.is_file(),'Unknown node executable')
    args=[os.fsdecode(p) for p in (proc/'cmdline').read_bytes().split(b'\0') if p]
    require(any(((proc/'cwd').resolve()/a).resolve()==ROOT/'server.mjs' for a in args[1:] if a.endswith('server.mjs')),'Wrong service')
    changes=[]
    for name,pin in PINNED.items():
        path=ROOT/name
        m=path.lstat()
        require(stat.S_ISREG(m.st_mode) and m.st_nlink==1 and not m.st_mode&stat.S_IWOTH,'Unknown module type')
        src=path.read_bytes()
        require(hashlib.sha256(src).hexdigest()==pin,'Unknown production revision: '+name)
        out=patch(name,src.decode()).encode()
        subprocess.run([str(node),'--input-type=module','--check'],input=out,check=True,timeout=20)
        changes.append((path,src,out,m))
    log('Preflight: all three production files match. Syntax OK.')
    if sys.argv[1]=='--check':
        return
    until=time.monotonic()+310
    while True:
        now=health()
        require(all(now[k]==old[k] for k in ('node','pub','sync','rotation','version')),'Live settings changed')
        if live(now) and now['kind']=='track':
            break
        require(time.monotonic()<until,'No healthy MP3 window. Nothing changed.')
        time.sleep(4)
    require(int(subprocess.check_output(['systemctl','show',UNIT,'-p','MainPID','--value']))==old['node'],'Service changed')
    backup=Path(tempfile.mkdtemp(prefix='andrik-radio-pre-vne-imen-',dir='/var/backups'))
    for path,before,after,m in changes:
        dest=backup/path.name
        dest.write_bytes(before)
        require(dest.read_bytes()==before,'Backup verification failed')
    log('Backups verified',backup.name)
    applied=[]
    try:
        for change in changes:
            replace(*change)
            applied.append(change)
        log('One restart requested during a healthy MP3 window')
        subprocess.run(['systemctl','restart',UNIT],check=True,timeout=100)
        verify(old)
    except BaseException:
        for path,before,after,meta in reversed(applied):
            replace(path,after,before,meta)
        log('Original modules restored. Will not interrupt an active stream again.')
        state=subprocess.run(['systemctl','is-active',UNIT],capture_output=True,timeout=15,text=True).stdout.strip()
        if state in ('inactive','failed'):
            subprocess.run(['systemctl','start',UNIT],check=True,timeout=100)
        raise

if __name__=='__main__':
    main()
