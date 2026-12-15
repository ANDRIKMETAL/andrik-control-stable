#!/usr/bin/env python3
"""R1640 targeted install: selectable rotation, one authorized radio restart."""
import argparse, fcntl, json, os, signal, stat, subprocess, tempfile, time
from pathlib import Path
from urllib.request import urlopen
PATCHES = {
  "ops/radio/server.mjs": [
    [
      "  version: 'R1639-LIVE-CLIP-PHASE-2S+3T1C+R1479-ALBUM',\n",
      "  version: 'R1640-SELECTABLE-ROTATION+R1639-SYNC+R1479-ALBUM',\n"
    ],
    [
      "let tracksSinceVideo=0, lastFilmSlot='';\n",
      "let tracksSinceVideo=0, lastFilmSlot='';\nlet clipsInBlockR1640=0;\nconst ROTATION_MIX_FILE_R1640='/etc/andrik-radio/rotation-mix-r1640.json';\nlet rotationActiveR1640={mp3:3,clips:1};\nfunction validRotationMixR1640(v){\n  return Number.isInteger(v?.mp3)&&v.mp3>=1&&v.mp3<=10&&Number.isInteger(v?.clips)&&v.clips>=1&&v.clips<=5;\n}\nfunction desiredRotationMixR1640(){\n  try{\n    const v=JSON.parse(readFileSync(ROTATION_MIX_FILE_R1640,'utf8'));\n    if(validRotationMixR1640(v))return {mp3:v.mp3,clips:v.clips};\n  }catch(_){}\n  return {...rotationActiveR1640};\n}\nfunction rotationProgressR1640(progress,type,mix){\n  if(type==='clip'){\n    const c=progress.c+1;\n    return c>=mix.clips?{n:0,c:0}:{n:mix.mp3,c};\n  }\n  if(type==='track')return {n:Math.min(mix.mp3,progress.n+1),c:0};\n  return {...progress};\n}\nfunction rotationPolicyR1640(mix=rotationActiveR1640){\n  return 'shuffle-'+mix.mp3+'-tracks-'+mix.clips+'-clip';\n}\nfunction rotationStatusR1640(){\n  const desired=desiredRotationMixR1640();\n  return {supported:true,desired,active:{...rotationActiveR1640},pending:desired.mp3!==rotationActiveR1640.mp3||desired.clips!==rotationActiveR1640.clips,progress:{mp3:tracksSinceVideo,clips:clipsInBlockR1640},limits:{mp3:[1,10],clips:[1,5]},appliedAt:state.rotationAppliedAtR1640||null};\n}\n"
    ],
    [
      "    const data={version:1,tracksSinceVideo,lastFilmSlot,recentTracks:recentTrackIdsR726.slice(-TRACK_HISTORY_LIMIT_R726),recentSongs:recentSongKeysR1451.slice(-TRACK_HISTORY_LIMIT_R726),lastClipIdentity:lastClipIdentityR726,lastSong:lastSongKeyR1451,clipBag:clipBagR1451.slice(0,500),playedCycleSongs:[...playedCycleSongsR1456].slice(-2000),clipKnownIds:[...clipKnownIdsR1456].slice(-500),songCycleNumber:songCycleNumberR1456,updatedAt:new Date().toISOString()};\n",
      "    const data={version:1,tracksSinceVideo,clipsInBlockR1640,rotationMixR1640:rotationActiveR1640,lastFilmSlot,recentTracks:recentTrackIdsR726.slice(-TRACK_HISTORY_LIMIT_R726),recentSongs:recentSongKeysR1451.slice(-TRACK_HISTORY_LIMIT_R726),lastClipIdentity:lastClipIdentityR726,lastSong:lastSongKeyR1451,clipBag:clipBagR1451.slice(0,500),playedCycleSongs:[...playedCycleSongsR1456].slice(-2000),clipKnownIds:[...clipKnownIdsR1456].slice(-500),songCycleNumber:songCycleNumberR1456,updatedAt:new Date().toISOString()};\n"
    ],
    [
      "    tracksSinceVideo=Math.min(3,Math.max(0,Number(data.tracksSinceVideo)||0));\n",
      "    tracksSinceVideo=Math.min(rotationActiveR1640.mp3,Math.max(0,Math.floor(Number(data.tracksSinceVideo)||0)));\n    clipsInBlockR1640=Math.max(0,Math.floor(Number(data.clipsInBlockR1640)||0));\n    if(clipsInBlockR1640>=rotationActiveR1640.clips){tracksSinceVideo=0;clipsInBlockR1640=0;}\n    else if(clipsInBlockR1640>0)tracksSinceVideo=rotationActiveR1640.mp3;\n"
    ],
    [
      "  if(!stationInsertR802(item))tracksSinceVideo=item.type==='clip'?0:Math.min(3,tracksSinceVideo+1);\n",
      "  if(!stationInsertR802(item)){\n    const p=rotationProgressR1640({n:tracksSinceVideo,c:clipsInBlockR1640},item.type,rotationActiveR1640);\n    tracksSinceVideo=p.n;clipsInBlockR1640=p.c;\n  }\n"
    ],
    [
      "function rebalanceClipRotationR905(items){\n  const src=Array.isArray(items)?items.slice():[];\n  if(!src.length || src.some(x=>(x?.type!=='track' && x?.type!=='clip') || stationInsertR802(x)))return src;\n",
      "function rebalanceClipRotationR905(items,prefix=[]){\n  const src=Array.isArray(items)?items.slice():[];\n  if(src.some(x=>(x?.type!=='track' && x?.type!=='clip') || stationInsertR802(x)))return src;\n  const mix=rotationActiveR1640;\n"
    ],
    [
      "  let n=tracksSinceVideo, clips=0, count=0;\n  while(tracks.size||n===3){\n    if(n===3 && !(!out.length&&promised)){\n",
      "  let progress={n:tracksSinceVideo,c:clipsInBlockR1640}, clips=0, count=0;\n  for(const item of prefix){\n    if(!item)continue;\n    const key=songKeyR1451(item);\n    if(key&&used.has(key)&&!item.__manualPriorityNextR1155&&!item.__manualSelectedR1155)continue;\n    out.push(item);\n    if(stationInsertR802(item))continue;\n    if(key){used.add(key);tracks.delete(key);}\n    if(item.type==='clip')clips++;else if(item.type==='track')count++;\n    progress=rotationProgressR1640(progress,item.type,mix);\n  }\n  while(tracks.size||progress.n>=mix.mp3||progress.c>0){\n    if((progress.n>=mix.mp3||progress.c>0) && !(!out.length&&promised)){\n"
    ],
    [
      "        out.push(clip);clips++;n=0;\n",
      "        out.push(clip);clips++;progress=rotationProgressR1640(progress,'clip',mix);\n"
    ],
    [
      "    count++;n=Math.min(3,n+1);\n    if(!ready.size&&count>=3)break;\n",
      "    count++;progress=rotationProgressR1640(progress,'track',mix);\n    if(!ready.size&&count>=mix.mp3)break;\n"
    ],
    [
      "  state.rotationMixR1626={policy:'shuffle-3-tracks-1-clip',clips,tracks:count,ready:ready.size};\n",
      "  state.rotationMixR1626={policy:rotationPolicyR1640(mix),clips,tracks:count,ready:ready.size};\n"
    ],
    [
      "  saveRotationHistoryR1451();\n  return out;\n}\n\n",
      "  saveRotationHistoryR1451();\n  return out;\n}\n\n// Apply only between media; keep the already advertised NEXT and owner picks.\n// No current decoder, cache, publisher, or transport is modified.\nfunction applyRotationAtBoundaryR1640(){\n  const next=desiredRotationMixR1640();\n  if(next.mp3===rotationActiveR1640.mp3&&next.clips===rotationActiveR1640.clips)return false;\n  const future=queue.slice(queueIndex);\n  const prefix=future.filter((item,i)=>(i===0||item.__manualPriorityNextR1155||item.__manualSelectedR1155)&&queueSongAllowedR1469(item)&&\n    (item.type!=='clip'||stationInsertR802(item)||preparedClipReadyNowR742(item)));\n  rotationActiveR1640=next;\n  tracksSinceVideo=Math.min(next.mp3,tracksSinceVideo);\n  if(clipsInBlockR1640>=next.clips){clipsInBlockR1640=0;tracksSinceVideo=0;}\n  else if(clipsInBlockR1640>0)tracksSinceVideo=next.mp3;\n  queue=rebalanceClipRotationR905(buildQueue(),prefix);\n  queueIndex=0;\n  state.rotationAppliedAtR1640=new Date().toISOString();\n  saveRotationHistoryR1451();\n  return true;\n}\n\n"
    ],
    [
      "  running=true;\n\n  prepareCacheDir();\n",
      "  running=true;\n\n  prepareCacheDir();\n  rotationActiveR1640=desiredRotationMixR1640();\n"
    ],
    [
      "        if(refreshed.changed && queue.length)reconcileQueueWithLibrary();\n      }\n\n",
      "        if(refreshed.changed && queue.length)reconcileQueueWithLibrary();\n      }\n\n      applyRotationAtBoundaryR1640();\n"
    ],
    [
      "      clipMp3HandoffR1488:{...clipMp3HandoffStatsR1488},\n",
      "      clipMp3HandoffR1488:{...clipMp3HandoffStatsR1488},\n      rotationControlR1640:rotationStatusR1640(),\n"
    ]
  ],
  "radio247/vm-lite/andrik-radio-web-agent-r803.mjs": [
    [
      "const AGENT_VERSION_R803='R1279-FB-GUARD+R1278-TCP+R1269-HOST-MIC-R1396+R1265-R2-GOLD-RESTORE+R1264-FULLSCREEN-CONTROL+R1263-FACEBOOK-SYNC+R1356-RELAY-AWARE+R1319-HOST-PUMP+R1307-TIKTOK-INGEST+R1639-CLIP-SYNC';\n",
      "const AGENT_VERSION_R803='R1279-FB-GUARD+R1278-TCP+R1269-HOST-MIC-R1396+R1265-R2-GOLD-RESTORE+R1264-FULLSCREEN-CONTROL+R1263-FACEBOOK-SYNC+R1356-RELAY-AWARE+R1319-HOST-PUMP+R1307-TIKTOK-INGEST+R1639-CLIP-SYNC+R1640-ROTATION';\n"
    ],
    [
      "  if(action==='clip-sync-r1638'){\n    const ms=command.advanceMs;\n    if(!Number.isInteger(ms)||ms<0||ms>2000||ms%10!==0)return {ok:false,output:'R1638 invalid value'};\n    const dir='/etc/andrik-radio',file=dir+'/clip-sync-ms';\n",
      "  if(action==='rotation-mix-r1640'){\n    const {mp3,clips}=command;\n    if(!Number.isInteger(mp3)||mp3<1||mp3>10||!Number.isInteger(clips)||clips<1||clips>5)return {ok:false,output:'R1640 invalid mix'};\n    const dir='/etc/andrik-radio',file=dir+'/rotation-mix-r1640.json';\n"
    ],
    [
      "      const r=before.runtimeMetricsR1160K;\n",
      "      const r=before.runtimeMetricsR1160K;\n      if(r?.rotationControlR1640?.supported!==true||!before.publisherRunning||before.transportHealthy!==true||!r.nodePid||!r.publisherPid)throw new Error('R1640 radio not ready; no changes');\n      fs.mkdirSync(dir,{recursive:true,mode:0o755});\n      if(!fs.lstatSync(dir).isDirectory()||fs.lstatSync(dir).isSymbolicLink())throw new Error('unsafe config directory');\n      temp=dir+'/.rotation-mix-'+process.pid+'-'+Date.now();\n      fs.writeFileSync(temp,JSON.stringify({mp3,clips})+'\\n',{mode:0o644,flag:'wx'});\n      fs.chmodSync(temp,0o644);\n      fs.renameSync(temp,file);temp='';\n      const after=await jsonFetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(3000)});\n      const a=after.runtimeMetricsR1160K;\n      if(a?.rotationControlR1640?.desired?.mp3!==mp3||a?.rotationControlR1640?.desired?.clips!==clips||a.nodePid!==r.nodePid||a.publisherPid!==r.publisherPid||!after.publisherRunning||after.transportHealthy!==true)throw new Error('Setting saved; live verification failed, inspect status');\n      return {ok:true,output:'R1640 saved '+mp3+' MP3 / '+clips+' clips; boundary application, no restart.'};\n    }catch(e){return {ok:false,output:'R1640: '+String(e?.message||e)};}\n    finally{if(temp){try{fs.unlinkSync(temp)}catch(_){}}}\n  }\n  if(action==='clip-sync-r1638'){\n    const ms=command.advanceMs;\n    if(!Number.isInteger(ms)||ms<0||ms>2000||ms%10!==0)return {ok:false,output:'R1638 invalid value'};\n    const dir='/etc/andrik-radio',file=dir+'/clip-sync-ms';\n    let temp='';\n    try{\n      const before=await jsonFetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(3000)});\n      const r=before.runtimeMetricsR1160K;\n"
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
BACKUPS=Path("/var/backups/andrik-radio-r1640")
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
            ok=ok and (not want_new or (str(s.get("version","")).startswith("R1640") and p.get("supported") is True and p.get("maxMs")==2000 and p.get("stepMs")==10 and p.get("advanceMs")==EXPECTED_SYNC and p.get("primeMs")==2000-EXPECTED_SYNC and r.get("rotationControlR1640",{}).get("supported") is True and r["rotationControlR1640"].get("active")==EXPECTED_MIX and r["rotationControlR1640"].get("desired")==EXPECTED_MIX and r["rotationAudit"]["policy"]==f"shuffle-{EXPECTED_MIX['mp3']}-tracks-{EXPECTED_MIX['clips']}-clip"))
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
    if not str(s.get("version","")).startswith(("R1639","R1640")): raise RuntimeError("Unexpected running radio version")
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
    backup=Path(tempfile.mkdtemp(prefix="r1640-",dir=BACKUPS))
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
        agent_restarted=True
        system("restart",AGENT)
        system("is-active","--quiet",AGENT)
        time.sleep(3)
        if status()["runtimeMetricsR1160K"]["publisherPid"]!=new_pid: raise RuntimeError("Unexpected publisher change after agent restart")
        system("is-active","--quiet",AGENT)
        log("R1640 INSTALLED: rotation",EXPECTED_MIX,"sync preserved",EXPECTED_SYNC,"media untouched, one authorized radio restart.")
    except BaseException:
        log("Installation failed; rolling back source edits.")
        for path,old,new,m in reversed(changed):
            if path.read_text()==new: replace(path,new,old,m)
            else: log("Concurrent edit preserved",path)
        if radio_restarted: system("restart",RADIO);verify(False)
        if agent_restarted: system("restart",AGENT);system("is-active","--quiet",AGENT)
        raise
if __name__=="__main__": main()
