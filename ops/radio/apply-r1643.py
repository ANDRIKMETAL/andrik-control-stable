#!/usr/bin/env python3
"""R1643 targeted continuity diagnostics install; preserve media and controls."""
import argparse, fcntl, json, os, signal, stat, subprocess, tempfile, time
from pathlib import Path
from urllib.request import urlopen
PATCHES = {
  "ops/radio/server.mjs": [
    [
      "version: 'R1640-SELECTABLE-ROTATION+R1639-SYNC+R1479-ALBUM'",
      "version: 'R1640-SELECTABLE-ROTATION+R1639-SYNC+R1479-ALBUM+R1643-DIAG-PACING'"
    ],
    [
      "const ffmpegLogCountersR1160K=new Map();",
      "const ffmpegLogCountersR1160K=new Map();\n// R1643: continuity telemetry is not a reason to block the 25fps writer on disk.\n// Preserve exact totals and peak durations; coalesce only these high-frequency events.\nconst continuityDiagR1643=new Map();\nfunction continuityDiagnosticR1643(event,data={},now=Date.now(),record=diagRecordR802){\n  let s=continuityDiagR1643.get(event);\n  if(!s){s={total:0,suppressed:0,pending:0,lastPersisted:null,lastAt:null,peakGapMs:0,peakHeldMs:0,peakFills:0,last:null};continuityDiagR1643.set(event,s);}\n  s.total++;\n  s.lastAt=new Date(now).toISOString();\n  s.last={...data};\n  s.peakGapMs=Math.max(s.peakGapMs,Number(data.gapMs)||0);\n  s.peakHeldMs=Math.max(s.peakHeldMs,Number(data.heldMs)||0);\n  s.peakFills=Math.max(s.peakFills,Number(data.fills)||0);\n  const serious=(Number(data.gapMs)||0)>=250||(Number(data.heldMs)||0)>=250||(Number(data.fills)||0)>=6;\n  if(!serious&&s.lastPersisted!==null&&now>=s.lastPersisted&&now-s.lastPersisted<15000){\n    s.suppressed++;s.pending++;return null;\n  }\n  const rec=record(event,{...data,occurrencesR1643:s.total,coalescedSincePreviousR1643:s.pending,peakGapMsR1643:s.peakGapMs,peakHeldMsR1643:s.peakHeldMs,peakFillsR1643:s.peakFills});\n  if(rec!==null){s.lastPersisted=now;s.pending=0;}\n  return rec;\n}\nfunction continuityDiagnosticStatusR1643(){\n  return {version:'R1643',intervalMs:15000,events:Object.fromEntries([...continuityDiagR1643].map(([key,s])=>[key,{...s,last:s.last?{...s.last}:null}]))};\n}"
    ],
    [
      "diagRecordR802('r1400-master-video-continuity-recovered',",
      "continuityDiagnosticR1643('r1400-master-video-continuity-recovered',"
    ],
    [
      "diagRecordR802('r1402-master-video-continuity-phase-restored',",
      "continuityDiagnosticR1643('r1402-master-video-continuity-phase-restored',"
    ],
    [
      "diagRecordR802('r1400-master-video-continuity-hold',",
      "continuityDiagnosticR1643('r1400-master-video-continuity-hold',"
    ],
    [
      "      rotationControlR1640:rotationStatusR1640(),",
      "      rotationControlR1640:rotationStatusR1640(),\n      continuityDiagnosticR1643:continuityDiagnosticStatusR1643(),"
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
BACKUPS=Path("/var/backups/andrik-radio-r1643")
EXPECTED_SYNC=None
EXPECTED_MIX={"mp3":3,"clips":1}
def log(*a): print(*a,flush=True)
def patch(data,pairs):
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
            ok=ok and (not want_new or ("R1643-DIAG-PACING" in str(s.get("version","")) and r.get("continuityDiagnosticR1643",{}).get("version")=="R1643" and p.get("supported") is True and p.get("maxMs")==2000 and p.get("stepMs")==10 and p.get("advanceMs")==EXPECTED_SYNC and p.get("primeMs")==2000-EXPECTED_SYNC and r.get("rotationControlR1640",{}).get("supported") is True and r["rotationControlR1640"].get("active")==EXPECTED_MIX and r["rotationControlR1640"].get("desired")==EXPECTED_MIX and r["rotationAudit"]["policy"]==f"shuffle-{EXPECTED_MIX['mp3']}-tracks-{EXPECTED_MIX['clips']}-clip"))
            if ok and prev and prev[0]==row[0] and row[1]>prev[1] and row[2]>prev[2] and row[0]!=old_pid:
                log("LIVE VERIFIED",s.get("version"),"publisher",row[0],"sync",p.get("advanceMs"),"PCM and video progressing")
                return row[0]
            prev=row if ok else None
        except (OSError,ValueError,TypeError,KeyError): prev=None
        time.sleep(2)
    raise RuntimeError("Radio health verification timeout")
def fingerprint(path):
    if path.is_symlink() or not path.is_file(): raise RuntimeError("Unexpected cache file type")
    s=path.stat()
    return [s.st_dev,s.st_ino,s.st_size,s.st_mtime_ns]

def prior_cache_plan():
    # R1637 wrote new inodes and retained exact originals as hardlinks.
    # Validate all receipts before making any change. Never encode or copy media.
    groups={}
    for suffix,bksuffix,bkey,rkey in (
        (".r1637-sync.json",".r1637-sync-original","original","result"),
        (".avsync-r1637.json",".avsync-r1637-zero","baseline","output")):
        for record in sorted(CACHE.glob("*"+suffix)):
            if record.is_symlink(): raise RuntimeError("Unexpected receipt symlink")
            p=Path(str(record)[:-len(suffix)])
            if not p.name.endswith(".r787-ready.mp4"): raise RuntimeError("Unexpected media receipt")
            backup=Path(str(p)+bksuffix)
            d=json.loads(record.read_text())
            if d.get("delayMs")!=500 or fingerprint(backup)!=d[bkey]:
                raise RuntimeError("Unverified R1637 backup: "+p.name)
            groups.setdefault(p,[]).append((record,backup,d[bkey],d[rkey]))
    plan=[]
    for p,items in groups.items():
        current=fingerprint(p);initial=current;chain=[]
        remaining=items[:]
        while remaining:
            matching=[x for x in remaining if x[3]==current]
            if len(matching)>1: raise RuntimeError("Ambiguous R1637 receipts: "+p.name)
            if matching:
                x=matching[0];chain.append(x);current=x[2];remaining.remove(x);continue
            already=[x for x in remaining if x[2]==current]
            if already:
                for x in already: remaining.remove(x)
                continue
            raise RuntimeError("Cache generation changed; inspect receipt: "+p.name)
        plan.append((p,initial,chain,items))
    return plan

def restore_prior_cache(plan):
    for p,initial,chain,items in plan:
        if fingerprint(p)!=initial: raise RuntimeError("Cache changed during rollback: "+p.name)
        for record,backup,original,result in chain:
            if fingerprint(p)!=result or fingerprint(backup)!=original:
                raise RuntimeError("R1637 restore fingerprint mismatch")
            # Atomic replacement restores original bytes without reencoding,
            # even if a decoder currently has the old inode open.
            staged=p.with_name(".r1638-restore-"+str(os.getpid())+"-"+p.name)
            try:
                os.link(backup,staged)
                if fingerprint(p)!=result: raise RuntimeError("Concurrent cache replacement")
                os.replace(staged,p)
            finally: staged.unlink(missing_ok=True)
            if fingerprint(p)!=original: raise RuntimeError("R1637 original restore failed")
            log("Restored original without encoding:",p.name)
        for record,backup,original,result in items:
            archive=record.with_name(record.name+".restored-"+str(time.time_ns()))
            os.replace(record,archive)
    log("Previous cache corrections restored/retired:",len(plan),"files; no new encoding.")

def main():
    global AGENT, EXPECTED_SYNC, EXPECTED_MIX
    parser=argparse.ArgumentParser()
    parser.add_argument("--apply",action="store_true")
    args=parser.parse_args()
    if os.geteuid()!=0: raise RuntimeError("Root required")
    signal.signal(signal.SIGHUP,signal.SIG_IGN)
    os.umask(0o077)
    locks=[]
    for p in ("/run/lock/andrik-radio-deploy.lock","/run/andrik-live-clip-sync-r1637.lock","/run/andrik-live-avsync-r1637.lock"):
        f=os.fdopen(os.open(p,os.O_CREAT|os.O_WRONLY|os.O_NOFOLLOW,0o600),"wb")
        fcntl.flock(f,fcntl.LOCK_EX|fcntl.LOCK_NB);locks.append(f)
    restore_plan=prior_cache_plan()
    if restore_plan: raise RuntimeError("Unexpected active cache correction receipts; no changes")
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
    changes=[]
    for key,path in TARGETS.items():
        m=path.lstat()
        if not stat.S_ISREG(m.st_mode) or m.st_nlink!=1: raise RuntimeError("Unexpected source file type")
        old=path.read_text();new=patch(old,PATCHES[key]);check(path,new);changes.append((path,old,new,m))
    log("Exact anchors and Node syntax verified for radio.")
    if not args.apply: return
    if all(old==new for _,old,new,_ in changes) and not restore_plan:
        verify(True);log("Already installed; no restart.");return
    old_pid=verify(False)
    BACKUPS.mkdir(mode=0o700,parents=True,exist_ok=True)
    backup=Path(tempfile.mkdtemp(prefix="r1643-",dir=BACKUPS))
    for path,old,new,meta in changes:
        dest=backup/path.name;dest.write_text(old)
        if dest.read_text()!=old: raise RuntimeError("Backup verification failed")
    log("Backup",backup)
    changed=[];radio_restarted=False;agent_restarted=False
    try:
        for path,old,new,m in changes:
            if old!=new:
                replace(path,old,new,m);changed.append((path,old,new,m))
        radio_restarted=True
        system("restart",RADIO)
        new_pid=verify(True,old_pid)
        log("R1643 INSTALLED: continuity diagnostics paced; sync",EXPECTED_SYNC,"rotation",EXPECTED_MIX,"media and agent untouched.")
    except BaseException:
        log("Installation failed; rolling back source edits.")
        for path,old,new,m in reversed(changed):
            if path.read_text()==new: replace(path,new,old,m)
            else: log("Concurrent edit preserved",path)
        if radio_restarted: system("restart",RADIO);verify(False)
        raise
if __name__=="__main__": main()
