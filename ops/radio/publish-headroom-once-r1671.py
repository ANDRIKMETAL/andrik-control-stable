"""Remote runtime preflight, exact staged patch, one requested on-air restart."""
import argparse,base64,os,subprocess
from pathlib import Path
src=Path('ops/radio/stage-mp3-headroom-r1671.py').read_bytes()
assert b'BACKGROUND_START_LIMIT_R1671=72' in src and b'No deployment' in src
remote=r'''
import base64,fcntl,hashlib,json,os,stat,subprocess,sys,tempfile,time,urllib.request
from pathlib import Path
assert os.geteuid()==0
RADIO='andrik-radio.service'
activefile=Path('/opt/andrik-radio/radio247/server.mjs')
assert activefile.resolve()==activefile
lock=os.open('/run/lock/andrik-radio-deploy.lock',os.O_CREAT|os.O_RDWR|os.O_NOFOLLOW,0o600)
fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
def run(*a,timeout=20):
    return subprocess.check_output(a,text=True,timeout=timeout).strip()
def status():
    with urllib.request.urlopen('http://127.0.0.1:8080/status',timeout=5) as r:s=json.load(r)
    m=s['runtimeMetricsR1160K']; rotation=m.get('rotationControlR1640') or {}
    return {'version':s.get('version'),'node':int(m.get('nodePid') or 0),'pub':int(m.get('publisherPid') or 0),'live':s.get('publisherRunning') is True,'healthy':s.get('transportHealthy') is True,'lanes':int(s.get('rtmpsEstablishedConnectionsR792') or 0),'expected':int(s.get('rtmpsExpectedConnectionsR792') or 0),'sync':(m.get('musicClipR1480') or {}).get('advanceMs'),'desired':rotation.get('desired'),'active':rotation.get('active'),'kind':(s.get('current') or {}).get('type') if isinstance(s.get('current'),dict) else None,'ticker':s.get('albumTickerModeR1526')}
def live(s): return s['live'] and s['healthy'] and s['lanes']==s['expected']==2 and s['node']>0 and s['pub']>0
ts=activefile.lstat()
assert stat.S_ISREG(ts.st_mode) and ts.st_nlink==1 and ts.st_size<4*1024*1024 and not ts.st_mode&stat.S_IWOTH
orig=activefile.read_bytes()
assert b'+R1661-CONTINUITY' in orig and b'+R1671-BG-HEADROOM' not in orig
end=time.monotonic()+210
while True:
    old=status()
    if live(old) and old['kind']=='track':break
    if time.monotonic()>=end:raise RuntimeError('No healthy MP3 rotation window found; no live changes or restart')
    time.sleep(4)
assert run('systemctl','is-active',RADIO)=='active'
assert int(run('systemctl','show',RADIO,'-p','MainPID','--value'))==old['node']
proc=Path('/proc')/str(old['node'])
cmd=[os.fsdecode(x) for x in (proc/'cmdline').read_bytes().split(b'\0') if x]
cwd=(proc/'cwd').resolve()
assert any(x.endswith('/server.mjs') or x=='server.mjs' for x in cmd[1:])
assert any((cwd/x).resolve()==activefile for x in cmd[1:] if x.endswith('/server.mjs') or x=='server.mjs')
node=(proc/'exe').resolve()
assert node.name in ('node','nodejs') and node.is_file()
assert isinstance(old['sync'],int) and isinstance(old['desired'],dict)
print('PRE_RESTART',old,flush=True)
backup=Path(tempfile.mkdtemp(prefix='andrik-radio-pre-r1671-',dir='/var/backups'))
(backup/'server.mjs').write_bytes(orig)
candidate_dir=Path(tempfile.mkdtemp(prefix='.r1671-stage-',dir=activefile.parent))
candidate=candidate_dir/'server.mjs'
try:
    stage=base64.b64decode(PATCH,validate=True)
    subprocess.run([sys.executable,'-I','-c',stage.decode('utf-8'),str(activefile),str(candidate)],check=True,timeout=15)
    subprocess.run([str(node),'--check',str(candidate)],check=True,timeout=30)
    assert b'+R1671-BG-HEADROOM' in candidate.read_bytes() and activefile.read_bytes()==orig
    now=status()
    assert live(now) and now['node']==old['node'] and now['pub']==old['pub'] and now['sync']==old['sync'] and now['desired']==old['desired'] and now['kind']=='track'
    os.chown(candidate,ts.st_uid,ts.st_gid);os.chmod(candidate,stat.S_IMODE(ts.st_mode))
    with candidate.open('rb') as f:os.fsync(f.fileno())
    os.replace(candidate,activefile)
    def restore():
        fd,temp=tempfile.mkstemp(prefix='.r1671-rollback-',dir=activefile.parent)
        with os.fdopen(fd,'wb') as f:
            os.fchown(f.fileno(),ts.st_uid,ts.st_gid);os.fchmod(f.fileno(),stat.S_IMODE(ts.st_mode))
            f.write(orig);f.flush();os.fsync(f.fileno())
        os.replace(temp,activefile)
    try:
        print('RESTART_REQUESTED_ONCE',flush=True)
        run('systemctl','restart',RADIO,timeout=100)
        deadline=time.monotonic()+165
        ready=0;last=None
        while time.monotonic()<deadline:
            try:
                last=status()
                good=live(last) and last['node']!=old['node'] and last['pub']!=old['pub'] and last['sync']==old['sync'] and last['desired']==old['desired'] and 'R1671-BG-HEADROOM' in (last['version'] or '')
                ready=ready+1 if good else 0
                if ready==3:
                    print('POST_RESTART_VERIFIED',last,flush=True)
                    break
            except (OSError,ValueError,TypeError):ready=0
            time.sleep(3)
        else:raise RuntimeError('Stable dual ingest not yet verified after the single restart')
    except BaseException:
        restore()
        # If the unit did not start at all, restore service with the old file; never restart a running feed a second time.
        activity=subprocess.run(['systemctl','is-active',RADIO],capture_output=True,timeout=15,text=True).stdout.strip()
        if activity in ('inactive','failed'):
            subprocess.run(['systemctl','start',RADIO],check=False,timeout=100)
        print('Rollback: prior file restored; no second on-air restart requested',flush=True)
        raise
finally:
    candidate.unlink(missing_ok=True)
    candidate_dir.rmdir()
'''
ssh=['ssh','-i',os.path.expanduser('~/.ssh/id_ed25519'),'-o','BatchMode=yes','-o','StrictHostKeyChecking=yes','-o','ConnectTimeout=15','-o','ServerAliveInterval=10',os.environ['USER']+'@'+os.environ['HOST'],'sudo -n /usr/bin/python3 -I - --apply']
subprocess.run(ssh,input=('PATCH='+repr(base64.b64encode(src).decode())+'\n'+remote).encode(),check=True,timeout=540)
