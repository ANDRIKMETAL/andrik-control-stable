import argparse, fcntl, json, os, signal, stat, subprocess, tempfile, time, hashlib, re, shutil
from pathlib import Path
from urllib.request import urlopen
PATCHES={
  "ops/radio/server.mjs": [
    [
      "  let highSamplesR1635=0,pausedR1635=false;\n  const onGuard=livePrepThrottleR1129&&!stationInsert?child=>{\n    const {cpu}=vpsPressureR1528();\n    if(cpu===null)return;\n    highSamplesR1635=cpu>=90?highSamplesR1635+1:0;\n    try{\n      if(!pausedR1635&&highSamplesR1635>=2&&child.kill('SIGSTOP')){pausedR1635=true;clipProgressR1634.paused=true;}\n      else if(pausedR1635&&cpu<78&&child.kill('SIGCONT')){pausedR1635=false;clipProgressR1634.paused=false;}\n    }catch(_){}\n  }:null;\n",
      "  const guard=makeClipGuard(clipProgressR1634);\n  const onGuard=livePrepThrottleR1129&&!stationInsert?child=>guard.tick(child,vpsPressureR1528().cpu):null;\n  if(onGuard)activeClipGuard=guard;\n"
    ],
    [
      "        continuityDiagnosticR1643('r1400-master-video-continuity-hold',{gapMs,current:shortText(state.current?.title||'',52),clip:Boolean(clipActive)});\n",
      "        if(!clipActive && state.current?.type==='track')activeClipGuard?.hold(gapMs);\n        continuityDiagnosticR1643('r1400-master-video-continuity-hold',{\n          gapMs,current:shortText(state.current?.title||'',52),clip:Boolean(clipActive),\n          preparing:liveMusicClipBuildR1528,paused:state.clipPrepCurrentR1634?.pauseReason||null,\n          encodedFrames:progressR1422.frame,heartbeatAgeMs:progressR1422.seen?now-progressR1422.lastFrameAt:null\n        });\n"
    ],
    [
      "let liveMusicClipBuildR1528=false;",
      "let activeClipGuard=null;\n// Sample every 3 s. Limit extra pauses to 10 x 6 s within the build deadline.\nfunction makeClipGuard(progress){\n  let high=0,holds=0,pauses=0,resumeAt=0;\n  return {\n    hold(gap){\n      if(!progress.paused)holds+=gap>=250?2:1;\n    },\n    tick(child,cpu,now=Date.now()){\n      const pressure=holds>=2 && pauses<10;\n      holds=0;\n      if(cpu!=null)high=cpu>=90?high+1:0;\n      try{\n        if(!progress.paused && (pressure||high>=2)){\n          if(!child.kill('SIGSTOP'))return;\n          progress.paused=true;\n          progress.pauseReason=high>=2?'cpu':'frames';\n          if(progress.pauseReason==='frames'){\n            pauses++;\n            resumeAt=now+6000;\n          }\n        }else if(progress.paused){\n          if(progress.pauseReason==='frames'){\n            if(now<resumeAt)return;\n            if(high>=2)progress.pauseReason='cpu';\n          }\n          if(progress.pauseReason==='cpu' && !(cpu!=null && cpu<78))return;\n          if(child.kill('SIGCONT')){\n            progress.paused=false;\n            progress.pauseReason=null;\n          }\n        }\n      }catch(_){}\n    }\n  };\n}\n\nlet liveMusicClipBuildR1528=false;"
    ],
    [
      "    if(!stationInsert){liveMusicClipBuildR1528=false;",
      "    if(activeClipGuard===guard)activeClipGuard=null;\n    if(!stationInsert){liveMusicClipBuildR1528=false;"
    ],
    [
      "  version: 'R1640-SELECTABLE-ROTATION+",
      "  version: 'R1640-SELECTABLE-ROTATION+FRAME-GUARD+"
    ]
  ]
}
TARGETS = {
 "ops/radio/server.mjs": Path("/opt/andrik-radio/radio247/server.mjs")
}
RADIO="andrik-radio.service"
AGENT=None
CACHE=Path("/var/cache/andrik-radio-r622/clips")
CONFIG=Path("/etc/andrik-radio/clip-sync-ms")
BACKUPS=Path("/var/backups/andrik-radio-frame-guard")
EXPECTED_SYNC=None
EXPECTED_MIX={"mp3":3,"clips":1}
def log(*a): print(*a,flush=True)
def patch(data,pairs):
    if 'function backgroundGuardStateR1671(' in data:
        # Preserve the VPS CPU policy, including its consecutive cool samples.
        anchor="  let coolSamplesR1671=0,pausedR1635=false;"
        decision="    coolSamplesR1671=decision.streak;"
        pause="      if(decision.action==='pause'&&child.kill('SIGSTOP')){pausedR1635=true;clipProgressR1634.paused=true;}"
        resume="      else if(decision.action==='resume'&&child.kill('SIGCONT')){pausedR1635=false;clipProgressR1634.paused=false;coolSamplesR1671=0;}"
        pairs=[
          (anchor,anchor+"""
  const guard={
    holds:0,pauses:0,until:0,
    hold(ms){if(!pausedR1635)this.holds+=ms>=250?2:1;}
  };
  if(livePrepThrottleR1129&&!stationInsert)activeClipGuard=guard;"""),
          (decision,decision+"""
    const framePause=!pausedR1635 && guard.holds>=2 && guard.pauses<10 && decision.action!=='pause';
    guard.holds=0;"""),
          (pause,"""      if((decision.action==='pause'||framePause)&&child.kill('SIGSTOP')){
        pausedR1635=true;clipProgressR1634.paused=true;
        clipProgressR1634.pauseReason=framePause?'frames':'cpu';
        if(framePause){guard.pauses++;guard.until=Date.now()+6000;}
      }"""),
          (resume,"""      else if(decision.action==='resume'&&Date.now()>=guard.until&&child.kill('SIGCONT')){
        pausedR1635=false;clipProgressR1634.paused=false;coolSamplesR1671=0;
        clipProgressR1634.pauseReason=null;
      }"""),
          (pairs[1][0].strip(),pairs[1][1].strip()),
          (pairs[2][0],"let activeClipGuard=null;"+chr(10)+pairs[2][0]),
          *pairs[3:]]
    for old,new in pairs:
        if data.count(new)==1: continue
        if data.count(old)!=1: raise RuntimeError("Compatibility anchor missing: "+old.splitlines()[0][:100])
        data=data.replace(old,new,1)
    return data
def status():
    with urlopen("http://127.0.0.1:8080/status",timeout=5) as r: return json.load(r)
def run(*a,timeout=100): subprocess.run(a,check=True,timeout=timeout)
def system(*a): run("systemctl",*a)
def check(path,data):
    with tempfile.NamedTemporaryFile(suffix=".mjs",dir=path.parent,mode="w",encoding="utf-8") as f:
        f.write(data);f.flush();run("node","--check",f.name,timeout=30)
def replace(path,old,new,meta):
    fd,name=tempfile.mkstemp(prefix=".r1638-",dir=path.parent)
    try:
        with os.fdopen(fd,"w",encoding="utf-8") as f:
            f.write(new);f.flush();os.fchown(f.fileno(),meta.st_uid,meta.st_gid);os.fchmod(f.fileno(),stat.S_IMODE(meta.st_mode));os.fsync(f.fileno())
        if path.is_symlink() or path.read_text()!=old: raise RuntimeError("Concurrent source edit")
        os.replace(name,path)
    finally: Path(name).unlink(missing_ok=True)
def verify(want_new,old_pid=None):
    until=time.monotonic()+120;prev=None
    while time.monotonic()<until:
        try:
            s=status();r=s["runtimeMetricsR1160K"];p=r.get("musicClipR1480") or {}
            row=(r["publisherPid"],r["audioBytesSubmitted"],r["actualVideoFramesSubmitted"])
            ok=s.get("publisherRunning") is True and s.get("transportHealthy") is True and row[0]>0
            ok=ok and (not want_new or ("FRAME-GUARD" in str(s.get("version","")) and "R1643-DIAG-PACING" in str(s.get("version","")) and r.get("continuityDiagnosticR1643",{}).get("version")=="R1643" and p.get("supported") is True and p.get("maxMs")==2000 and p.get("stepMs")==10 and p.get("advanceMs")==EXPECTED_SYNC and p.get("primeMs")==2000-EXPECTED_SYNC and r.get("rotationControlR1640",{}).get("supported") is True and r["rotationControlR1640"].get("active")==EXPECTED_MIX and r["rotationControlR1640"].get("desired")==EXPECTED_MIX and r["rotationAudit"]["policy"]==f"shuffle-{EXPECTED_MIX['mp3']}-tracks-{EXPECTED_MIX['clips']}-clip"))
            if ok and prev and prev[0]==row[0] and row[1]>prev[1] and row[2]>prev[2] and row[0]!=old_pid:
                log("LIVE VERIFIED",s.get("version"),"publisher",row[0],"sync",p.get("advanceMs"),"PCM and video progressing")
                return row[0]
            prev=row if ok else None
        except (OSError,ValueError,TypeError,KeyError): prev=None
        time.sleep(2)
    raise RuntimeError("Radio health verification timeout")
def main():
    global AGENT, EXPECTED_SYNC, EXPECTED_MIX
    parser=argparse.ArgumentParser()
    parser.add_argument("--apply",action="store_true")
    parser.add_argument("--stage",action="store_true")
    args=parser.parse_args()
    if os.geteuid()!=0: raise RuntimeError("Root required")
    signal.signal(signal.SIGHUP,signal.SIG_IGN)
    os.umask(0o077)
    locks=[]
    for p in ("/run/lock/andrik-radio-deploy.lock","/run/andrik-live-clip-sync-r1637.lock","/run/andrik-live-avsync-r1637.lock"):
        f=os.fdopen(os.open(p,os.O_CREAT|os.O_WRONLY|os.O_NOFOLLOW,0o600),"wb")
        fcntl.flock(f,fcntl.LOCK_EX|fcntl.LOCK_NB);locks.append(f)
    s=status()
    EXPECTED_SYNC=s["runtimeMetricsR1160K"]["musicClipR1480"]["advanceMs"]
    if type(EXPECTED_SYNC) is not int or not 0<=EXPECTED_SYNC<=2000 or EXPECTED_SYNC%10:
        raise RuntimeError("Unexpected live sync value")
    if CONFIG.exists() and CONFIG.read_text().strip()!=str(EXPECTED_SYNC):
        raise RuntimeError("Sync configuration differs from live value")
    mixfile=Path("/etc/andrik-radio/rotation-mix-r1640.json")
    if mixfile.exists():
        v=json.loads(mixfile.read_text())
        if type(v.get("mp3")) is not int or not 1<=v["mp3"]<=10 or type(v.get("clips")) is not int or not 1<=v["clips"]<=5:
            raise RuntimeError("Invalid existing rotation configuration")
        EXPECTED_MIX={"mp3":v["mp3"],"clips":v["clips"]}
    log("Preserving sync",EXPECTED_SYNC,"rotation",EXPECTED_MIX)
    if not str(s.get("version","")).startswith("R1640"): raise RuntimeError("Unexpected running radio version")
    system("is-active","--quiet",RADIO)
    log("Running",s.get("version"))
    changes=[]
    for key,path in TARGETS.items():
        m=path.lstat()
        if not stat.S_ISREG(m.st_mode) or m.st_nlink!=1: raise RuntimeError("Unexpected source file type")
        old=path.read_text()
        new=patch(old,PATCHES[key]);check(path,new);changes.append((path,old,new,m))
    log("Exact anchors and Node syntax verified for radio.")
    if not args.apply: verify(False);return
    if all(old==new for _,old,new,_ in changes):
        verify(True);log("Already installed; no restart.");return
    old_pid=verify(False)
    BACKUPS.mkdir(mode=0o700,parents=True,exist_ok=True)
    backup=Path(tempfile.mkdtemp(prefix="frames-",dir=BACKUPS))
    for path,old,new,meta in changes:
        dest=backup/path.name;dest.write_text(old)
        if dest.read_text()!=old: raise RuntimeError("Backup verification failed")
    log("Backup",backup)
    changed=[];radio_restarted=False;agent_restarted=False
    try:
        for path,old,new,m in changes:
            if old!=new:
                replace(path,old,new,m);changed.append((path,old,new,m))
        if args.stage:
            log("Staged without restart");return
        radio_restarted=True
        system("restart",RADIO)
        new_pid=verify(True,old_pid)
        log("Frame guard installed; sync",EXPECTED_SYNC,"rotation",EXPECTED_MIX,"media and agent untouched.")
    except BaseException:
        log("Installation failed; rolling back source edits.")
        for path,old,new,m in reversed(changed):
            if path.read_text()==new: replace(path,new,old,m)
            else: log("Concurrent edit preserved",path)
        if radio_restarted: system("restart",RADIO);verify(False)
        raise
if __name__=="__main__": main()
