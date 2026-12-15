#!/usr/bin/env python3
"""R1646 validated offline MP3 cache activation; preserve all existing controls."""
import argparse, fcntl, json, os, signal, stat, subprocess, tempfile, time, hashlib, re, shutil
from pathlib import Path
from urllib.request import urlopen
PATCHES = {
  "ops/radio/server.mjs": [
    [
      "function normalVideoFeederArgsR721(visualPath,eqPath,",
      "// R1646: verified ticker-baked MP3 bed. Original source identity is retained by\n// the feeder owner; cache selection happens only when a new feeder is spawned.\nfunction readyMp3ScrollCacheR1646(sourcePath){\n  try{\n    if(!visualControlsR1442.tickerEnabled||visualControlsR1442.albumStyle!=='scroll'||MP3_TICKER_DISABLED_R1269)return '';\n    if(!String(sourcePath).startsWith(VISUAL_CACHE_DIR+'/'))return '';\n    const name=String(sourcePath).split('/').pop();\n    const m=/^album-background-r1211-(illusion|ocean|trika|beyond|silent|no-one-to-become|extras)\\.jpg$/.exec(name);\n    const v=/^album-loop-(?:r1442-(illusion|ocean|trika|beyond|silent|no-one-to-become|extras)|r1473-(illusion|ocean|trika|beyond|silent|no-one-to-become|extras)-[a-f0-9]{16})\\.mp4$/.exec(name);\n    const slot=m?.[1]||v?.[1]||v?.[2];if(!slot)return '';\n    const path=VISUAL_CACHE_DIR+'/album-scroll-r1646-'+slot+(m?'-image':'-video')+'.mp4';\n    const meta=JSON.parse(readFileSync(path+'.json','utf8')),src=statSync(sourcePath),out=statSync(path);\n    if(meta.revision!=='R1646'||meta.cacheName!==path.split('/').pop()||meta.source?.name!==name||\n       meta.source?.size!==src.size||meta.source?.mtime!==Math.trunc(src.mtimeMs)||\n       meta.outputSize!==out.size||out.size<32000||out.size>350*1024*1024||\n       !Number.isInteger(meta.frames)||meta.frames<25||meta.frames>5600||\n       !Number.isFinite(Number(meta.speed))||Math.abs(Number(meta.speed)/110-1)>0.0300001||\n       meta.tickerTextHash!==createHash('sha256').update(tickerTextR1434()).digest('hex'))return '';\n    if(!/^r1436-emoji-[a-f0-9]+-\\d+\\.png$/.test(meta.ticker?.name||''))return '';\n    const png=statSync(CACHE_DIR+'/'+meta.ticker.name);\n    if(meta.ticker.size!==png.size||meta.ticker.mtime!==Math.trunc(png.mtimeMs))return '';\n    return path;\n  }catch(_){return ''}\n}\n\nfunction normalVideoFeederArgsR721(visualPath,eqPath,"
    ],
    [
      "  const fullWidthTickerR1213=isAlbumBackgroundR1213(visualPath);\n  const preparedAlbumBedR1277=isPreparedAlbumBedR1277(visualPath);",
      "  const fullWidthTickerR1213=isAlbumBackgroundR1213(visualPath);\n  const scrollCacheR1646=readyMp3ScrollCacheR1646(visualPath);\n  if(scrollCacheR1646)visualPath=scrollCacheR1646;\n  const preparedAlbumBedR1277=Boolean(scrollCacheR1646)||isPreparedAlbumBedR1277(visualPath);"
    ],
    [
      "  const fastProfileR1132=staticBackgroundR1214\n    ? {...probedProfileR1214,geometryExact:true,fpsExact:true}\n    : probedProfileR1214;",
      "  const fastProfileR1132=scrollCacheR1646\n    ? {...probedProfileR1214,geometryExact:true,fpsExact:true,pix420:true}\n    : (staticBackgroundR1214?{...probedProfileR1214,geometryExact:true,fpsExact:true}:probedProfileR1214);"
    ],
    [
      "    preparedAlbumBedR1277,\n    studioAlbumBedR1321,",
      "    preparedAlbumBedR1277,\n    bakedScrollCacheR1646:scrollCacheR1646||null,\n    studioAlbumBedR1321,"
    ],
    [
      "    albumTickerModeR1526:state.visualCpuLowR1132?.tickerModeR1246||null,",
      "    albumTickerModeR1526:state.visualCpuLowR1132?.bakedScrollCacheR1646?'R1646-OFFLINE-SCROLL-CACHE':(state.visualCpuLowR1132?.tickerModeR1246||null),"
    ],
    [
      "  version: 'R1640-SELECTABLE-ROTATION+R1639-SYNC+R1479-ALBUM+R1643-DIAG-PACING',",
      "  version: 'R1640-SELECTABLE-ROTATION+R1639-SYNC+R1479-ALBUM+R1643-DIAG-PACING+R1646-MP3-CACHE',"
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
BACKUPS=Path("/var/backups/andrik-radio-r1646")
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
            ok=ok and (not want_new or ("R1646-MP3-CACHE" in str(s.get("version","")) and "R1643-DIAG-PACING" in str(s.get("version","")) and r.get("continuityDiagnosticR1643",{}).get("version")=="R1643" and p.get("supported") is True and p.get("maxMs")==2000 and p.get("stepMs")==10 and p.get("advanceMs")==EXPECTED_SYNC and p.get("primeMs")==2000-EXPECTED_SYNC and r.get("rotationControlR1640",{}).get("supported") is True and r["rotationControlR1640"].get("active")==EXPECTED_MIX and r["rotationControlR1640"].get("desired")==EXPECTED_MIX and r["rotationAudit"]["policy"]==f"shuffle-{EXPECTED_MIX['mp3']}-tracks-{EXPECTED_MIX['clips']}-clip"))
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

def cache_ready():
    root=Path("/var/cache/andrik-radio-r622")
    visual=root/"visuals"
    assert visual.resolve()==visual
    text=" ".join((root/"live-ticker.txt").read_text().split())
    digest=hashlib.sha256(text.encode()).hexdigest()
    assert shutil.disk_usage("/").free>5*1024**3
    expected=[(s,"video") for s in ("illusion","ocean","trika","beyond","silent","no-one-to-become","extras")]+[("extras","image")]
    for slot,kind in expected:
        p=visual/("album-scroll-r1646-"+slot+"-"+kind+".mp4")
        receipt=Path(str(p)+".json")
        if p.is_symlink() or receipt.is_symlink():raise RuntimeError("Unexpected cache symlink")
        d=json.loads(receipt.read_text())
        if d["revision"]!="R1646" or d["cacheName"]!=p.name or d["tickerTextHash"]!=digest or not re.fullmatch(r"[a-f0-9]{64}",d["outputSha256"]):
            raise RuntimeError("Stale receipt: "+p.name)
        if not (32000<=p.stat().st_size==d["outputSize"]<=350*1024**2 and 25<=d["frames"]<=5600 and abs(d["speed"]/110-1)<=.0300001):
            raise RuntimeError("Invalid cache metadata: "+p.name)
        for directory,key in ((visual,"source"),(root,"ticker")):
            name=d[key]["name"]
            q=directory/name
            if q.parent!=directory or q.name!=name or q.is_symlink() or not q.is_file():
                raise RuntimeError("Invalid source: "+name)
            t=q.stat()
            if t.st_size!=d[key]["size"] or t.st_mtime_ns//1000000!=d[key]["mtime"]:
                raise RuntimeError("Changed source: "+name)
        log("CACHE_READY",slot,kind,p.stat().st_size)
    log("CACHE_READY_ALL",len(expected))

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
    cache_ready()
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
    backup=Path(tempfile.mkdtemp(prefix="r1646-",dir=BACKUPS))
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
        log("R1646 INSTALLED: offline MP3 cache enabled; sync",EXPECTED_SYNC,"rotation",EXPECTED_MIX,"media and agent untouched.")
    except BaseException:
        log("Installation failed; rolling back source edits.")
        for path,old,new,m in reversed(changed):
            if path.read_text()==new: replace(path,new,old,m)
            else: log("Concurrent edit preserved",path)
        if radio_restarted: system("restart",RADIO);verify(False)
        raise
if __name__=="__main__": main()
