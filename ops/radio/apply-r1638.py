#!/usr/bin/env python3
"""R1638 targeted install: one authorized radio restart, no media processing."""
import argparse, fcntl, json, os, signal, stat, subprocess, tempfile, time
from pathlib import Path
from urllib.request import urlopen
PATCHES = {
  "ops/radio/server.mjs": [
    [
      "  return Number.isFinite(value)?Math.max(0,Math.min(1000,Math.round(value))):330;\n})();\n",
      "  return Number.isFinite(value)?Math.max(0,Math.min(1000,Math.round(value))):330;\n})();\n// R1638: read an optional bounded phase setting at each clip boundary.\n// Missing/invalid configuration uses the R1638 initial calibration (830 ms).\nconst MUSIC_CLIP_SYNC_FILE_R1638 = '/etc/andrik-radio/clip-sync-ms';\nfunction musicClipPhaseR1638(){\n  let advanceMs=830;\n  try{\n    const raw=readFileSync(MUSIC_CLIP_SYNC_FILE_R1638,'utf8').trim();\n    if(/^\\d{1,4}$/.test(raw)){\n      const n=Number(raw);\n      if(n>=0 && n<=1000)advanceMs=n;\n    }\n  }catch(_){}\n  return {supported:true,advanceMs,primeMs:MUSIC_CLIP_AUDIO_PRIME_MS_R1135+950-advanceMs};\n}\n"
    ],
    [
      "  version: 'R1636-PREP-DURING-CLIPS+3T1C+R1479-ALBUM',\n",
      "  version: 'R1638-LIVE-CLIP-PHASE+3T1C+R1479-ALBUM',\n"
    ],
    [
      "  state.clipAvStartR1300=`R1480-ACTIVE-${MUSIC_CLIP_ACTIVE_PRIME_MS_R1300}MS-REALFRAME-PRIME+CLIP-VIDEO-ADVANCE-${MUSIC_CLIP_SYNC_ADVANCE_MS_R1478}MS`;\n",
      "  state.clipAvStartR1300=`R1638-DYNAMIC-${musicClipPhaseR1638().primeMs}MS-REALFRAME-PRIME+CLIP-VIDEO-ADVANCE-${musicClipPhaseR1638().advanceMs}MS`;\n"
    ],
    [
      "    // use their separate branch above and never use this correction.\n",
      "    // use their separate branch above and never use this correction.\n    // Snapshot once: a change during the clip is applied only at the next boundary.\n    const phaseR1638=musicClipPhaseR1638();\n"
    ],
    [
      "      MUSIC_CLIP_ACTIVE_PRIME_MS_R1300\n",
      "      phaseR1638.primeMs\n"
    ],
    [
      "      requestedMs:MUSIC_CLIP_ACTIVE_PRIME_MS_R1300,\n      referencePrimeMs:MUSIC_CLIP_AUDIO_PRIME_MS_R1135+950,\n      videoAdvanceMsR1478:MUSIC_CLIP_SYNC_ADVANCE_MS_R1478,\n",
      "      requestedMs:phaseR1638.primeMs,\n      referencePrimeMs:MUSIC_CLIP_AUDIO_PRIME_MS_R1135+950,\n      videoAdvanceMsR1478:phaseR1638.advanceMs,\n"
    ],
    [
      "    state.videoHandoffMode=stationInsert?'R821-STATION-RAWVIDEO-LIVE-NO-DRAIN':'R816-CLIP-RAWVIDEO-LIVE';\n",
      "    state.videoHandoffMode=stationInsert?'R821-STATION-RAWVIDEO-LIVE-NO-DRAIN':'R816-CLIP-RAWVIDEO-LIVE';\n    if(!stationInsert){\n      const p=state.lastMusicClipActivePrimeR1300;\n      if(p)state.lastMusicClipPhaseR1638={at:new Date().toISOString(),title:shortText(item.title||'VIDEO',52),advanceMs:p.videoAdvanceMsR1478,primeMs:p.requestedMs};\n    }\n"
    ],
    [
      "        advanceMs:MUSIC_CLIP_SYNC_ADVANCE_MS_R1478,primeMs:MUSIC_CLIP_ACTIVE_PRIME_MS_R1300,\n",
      "        ...musicClipPhaseR1638(),lastApplied:state.lastMusicClipPhaseR1638||null,\n"
    ],
    [
      "      musicClipActivePrimeMsR1300:MUSIC_CLIP_ACTIVE_PRIME_MS_R1300,\n      musicClipSyncVideoAdvanceMsR1478:MUSIC_CLIP_SYNC_ADVANCE_MS_R1478,\n",
      "      musicClipActivePrimeMsR1300:musicClipPhaseR1638().primeMs,\n      musicClipSyncVideoAdvanceMsR1478:musicClipPhaseR1638().advanceMs,\n"
    ]
  ],
  "radio247/vm-lite/andrik-radio-web-agent-r803.mjs": [
    [
      "      runtimeMetricsR1160K:d.runtimeMetricsR1160K||null,\n",
      "      runtimeMetricsR1160K:d.runtimeMetricsR1160K||null,\n      clipSyncControlR1638:true,\n"
    ],
    [
      "    }catch(e){return {ok:false,output:`FULL FRAME FIT ❌\\n${e.message||e}`};}\n  }\n",
      "    }catch(e){return {ok:false,output:`FULL FRAME FIT ❌\\n${e.message||e}`};}\n  }\n  if(action==='clip-sync-r1638'){\n    const ms=command.advanceMs;\n    if(!Number.isInteger(ms)||ms<0||ms>1000||ms%10!==0)return {ok:false,output:'R1638 invalid value'};\n    const dir='/etc/andrik-radio',file=dir+'/clip-sync-ms';\n    let temp='';\n    try{\n      const before=await jsonFetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(3000)});\n      const r=before.runtimeMetricsR1160K;\n      if(r?.musicClipR1480?.supported!==true||!before.publisherRunning||before.transportHealthy!==true||!r.nodePid||!r.publisherPid)throw new Error('R1638 radio not ready; no changes');\n      fs.mkdirSync(dir,{recursive:true,mode:0o755});\n      if(!fs.lstatSync(dir).isDirectory()||fs.lstatSync(dir).isSymbolicLink())throw new Error('unsafe config directory');\n      temp=dir+'/.clip-sync-ms-'+process.pid+'-'+Date.now();\n      fs.writeFileSync(temp,String(ms)+'\\n',{mode:0o644,flag:'wx'});\n      fs.chmodSync(temp,0o644);\n      fs.renameSync(temp,file);\n      temp='';\n      const after=await jsonFetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(3000)});\n      const a=after.runtimeMetricsR1160K;\n      if(a?.musicClipR1480?.advanceMs!==ms||a.nodePid!==r.nodePid||a.publisherPid!==r.publisherPid||!after.publisherRunning||after.transportHealthy!==true)throw new Error('Saved setting; live verification failed, inspect status');\n      return {ok:true,output:'R1638 saved '+ms+' ms; applies at next music clip. Same node/publisher PID; no media writes or restart.'};\n    }catch(e){return {ok:false,output:'R1638: '+String(e?.message||e)};}\n    finally{if(temp){try{fs.unlinkSync(temp)}catch(_){}}}\n  }\n"
    ]
  ]
}
TARGETS = {
 "ops/radio/server.mjs": Path("/opt/andrik-radio/radio247/server.mjs"),
 "radio247/vm-lite/andrik-radio-web-agent-r803.mjs": Path("/usr/local/lib/andrik-radio-web-agent-r803.mjs")
}
RADIO="andrik-radio.service"
AGENT=None
CACHE=Path("/var/cache/andrik-radio-r622/clips")
CONFIG=Path("/etc/andrik-radio/clip-sync-ms")
BACKUPS=Path("/var/backups/andrik-radio-r1638")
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
            ok=ok and (not want_new or (str(s.get("version","")).startswith("R1638") and p.get("supported") is True and p.get("advanceMs")==830 and p.get("primeMs")==1170 and r["rotationAudit"]["policy"]=="shuffle-3-tracks-1-clip"))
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
    global AGENT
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
    log("Verified prior R1637 cache receipts:",len(restore_plan))
    if CONFIG.exists() and CONFIG.read_text().strip()!="830":
        raise RuntimeError("Existing calibration file is not 830; no changes made.")
    s=status()
    if not str(s.get("version","")).startswith(("R1636","R1638")): raise RuntimeError("Unexpected running radio version")
    system("is-active","--quiet",RADIO)
    candidates=[u for u in ("andrik-radio-web-control.service","andrik-radio-web-agent.service")
                if subprocess.run(["systemctl","is-active","--quiet",u]).returncode==0]
    if len(candidates)!=1: raise RuntimeError("Cannot uniquely identify active web agent")
    AGENT=candidates[0]
    exec_start=subprocess.check_output(["systemctl","show",AGENT,"-p","ExecStart","--value"],text=True)
    if str(TARGETS["radio247/vm-lite/andrik-radio-web-agent-r803.mjs"]) not in exec_start:
        raise RuntimeError("Active agent uses a different source path")
    log("Active web agent:",AGENT)
    changes=[]
    for key,path in TARGETS.items():
        m=path.lstat()
        if not stat.S_ISREG(m.st_mode) or m.st_nlink!=1: raise RuntimeError("Unexpected source file type")
        old=path.read_text();new=patch(old,PATCHES[key]);check(path,new);changes.append((path,old,new,m))
    log("Exact anchors and Node syntax verified for radio and agent.")
    if not args.apply: return
    if all(old==new for _,old,new,_ in changes) and not restore_plan:
        verify(True);log("Already installed; no restart.");return
    old_pid=verify(False)
    BACKUPS.mkdir(mode=0o700,parents=True,exist_ok=True)
    backup=Path(tempfile.mkdtemp(prefix="r1638-",dir=BACKUPS))
    for path,old,new,meta in changes:
        dest=backup/path.name;dest.write_text(old)
        if dest.read_text()!=old: raise RuntimeError("Backup verification failed")
    log("Backup",backup)
    changed=[];radio_restarted=False;agent_restarted=False
    try:
        restore_prior_cache(restore_plan)
        for path,old,new,m in changes:
            if old!=new:
                replace(path,old,new,m);changed.append((path,old,new,m))
        radio_restarted=True
        system("restart",RADIO)
        new_pid=verify(True,old_pid)
        agent_restarted=True
        system("restart",AGENT)
        system("is-active","--quiet",AGENT)
        time.sleep(3)
        if status()["runtimeMetricsR1160K"]["publisherPid"]!=new_pid: raise RuntimeError("Unexpected publisher change after agent restart")
        system("is-active","--quiet",AGENT)
        log("R1638 INSTALLED: 830 ms, media untouched, one authorized radio restart.")
    except BaseException:
        log("Installation failed; rolling back source edits.")
        for path,old,new,m in reversed(changed):
            if path.read_text()==new: replace(path,new,old,m)
            else: log("Concurrent edit preserved",path)
        if radio_restarted: system("restart",RADIO);verify(False)
        if agent_restarted: system("restart",AGENT);system("is-active","--quiet",AGENT)
        raise
if __name__=="__main__": main()
