#!/usr/bin/env python3
"""Reversible one-clip 500 ms audio delay; no service or publisher restarts."""
import argparse, fcntl, json, os, shutil, stat, subprocess, tempfile
from pathlib import Path
from urllib.request import urlopen

ROOT = Path("/var/cache/andrik-radio-r622/clips")
SUFFIX = ".r787-ready.mp4"
BACKUP = ".r1637-sync500-original"
MARKER = ".r1637-sync500.json"
MUSIC = ".music-r1135-avsync-zero-pts"

def side(p, suffix):
    return Path(str(p) + suffix)

def status():
    with urlopen("http://127.0.0.1:8080/status", timeout=5) as r:
        return json.load(r)

def guard():
    s = status()
    r = s.get("runtimeMetricsR1160K", {})
    prep = r.get("rotationAudit", {}).get("preparation", {})
    c = s.get("clipCpuGuardR1528", {})
    pending = s.get("clipPreparationR1469", {})
    cpu = prep.get("cpu")
    if (s.get("ok") is not True or s.get("publisherRunning") is not True
        or s.get("transportHealthy") is not True
        or (s.get("current") or {}).get("type") != "track"
        or s.get("clipActive") or s.get("stationHandoffActiveR804")
        or prep.get("current") or c.get("encoding") or c.get("downloadingClip")
        or pending.get("pending") or pending.get("tickerRefresh")
        or not isinstance(cpu, (int,float)) or not 0 <= cpu < 75
        or r.get("videoPipeNeedsDrain") or r.get("audioPipeNeedsDrain")):
        raise RuntimeError("Radio busy or not playing MP3; no changes made. Retry during MP3.")
    return s

def run(args, timeout=120):
    return subprocess.run(["nice","-n","19","ionice","-c","3",*args],
        capture_output=True,text=True,check=True,timeout=timeout)

def probe(p):
    data = json.loads(run(["ffprobe","-v","error","-show_entries",
        "stream=codec_type,codec_name,start_time,duration,nb_frames,width,height:format=duration",
        "-of","json",str(p)], 15).stdout)
    v = [x for x in data["streams"] if x.get("codec_type")=="video"]
    a = [x for x in data["streams"] if x.get("codec_type")=="audio"]
    if len(v)!=1 or len(a)!=1:
        raise RuntimeError("Expected one video and one audio stream")
    return v[0], a[0], float(data["format"]["duration"])

def stamp(p):
    s = p.stat()
    return s.st_dev,s.st_ino,s.st_size,s.st_mtime_ns

def in_use(p):
    inode = stamp(p)[:2]
    for proc in Path("/proc").iterdir():
        if not proc.name.isdecimal():
            continue
        try:
            if (proc/"comm").read_text().strip()!="ffmpeg":
                continue
            for fd in (proc/"fd").iterdir():
                try:
                    st = fd.stat()
                    if (st.st_dev,st.st_ino)==inode:
                        return True
                except (FileNotFoundError, ProcessLookupError, PermissionError):
                    pass
        except (FileNotFoundError, ProcessLookupError):
            pass
    return False

def choices():
    for p in sorted(ROOT.glob("*"+SUFFIX)):
        if p.is_symlink() or not p.is_file() or not side(p,MUSIC).is_file():
            continue
        if side(p,".station-r917b-avsync-zero-pts").exists():
            continue
        t = side(p,".title.txt")
        if not t.is_file():
            continue
        name = t.read_text(encoding="utf-8").strip()
        if not name.startswith("КЛИП • ANDRIK — "):
            continue
        yield p,name.removeprefix("КЛИП • ANDRIK — ")

def apply(p):
    original = stamp(p)
    if side(p,BACKUP).exists() or side(p,MARKER).exists():
        raise RuntimeError("Already patched or backup exists; no cumulative adjustment.")
    if side(p,".r949-zero.mp4").exists() or list(ROOT.glob(p.name+".r949-audio-*ms")):
        raise RuntimeError("Legacy audio calibration present; inspect before proceeding.")
    source = p.with_name(p.name[:-len(SUFFIX)]+".mp4")
    if not source.is_file() or p.stat().st_mtime_ns < source.stat().st_mtime_ns:
        raise RuntimeError("Original source missing or prepared cache outdated.")
    if in_use(p) or shutil.disk_usage(ROOT).free < 4*1024**3+int(original[2]*1.2):
        raise RuntimeError("Clip open or insufficient disk reserve.")
    v,a,total = probe(p)
    vd,ad = float(v["duration"]),float(a["duration"])
    if (v["codec_name"]!="h264" or a["codec_name"]!="aac" or vd<10
        or abs(float(v.get("start_time",0)))>.06 or abs(float(a.get("start_time",0)))>.06
        or abs(vd-ad)>.10 or abs(total-vd)>.10):
        raise RuntimeError("Unexpected original A/V format or duration.")
    fd,tmp = tempfile.mkstemp(prefix=".r1637-sync-",suffix=".mp4",dir=ROOT)
    os.close(fd)
    tmp = Path(tmp)
    try:
        # Store real silence, not a PTS offset: R1636 resets audio timestamps.
        # Keep every video frame and all audio; R766 live tpad extends last frame.
        run(["ffmpeg","-nostdin","-hide_banner","-loglevel","error","-y","-threads","1",
             "-i",str(p),"-map","0:v:0","-map","0:a:0","-c:v","copy",
             "-af","asetpts=PTS-STARTPTS,adelay=500:all=1,asetpts=N/SR/TB",
             "-c:a","aac","-b:a","160k","-ar","44100","-ac","2","-threads","1",
             "-movflags","+faststart",str(tmp)],180)
        nv,na,nt = probe(tmp)
        if (nv.get("nb_frames")!=v.get("nb_frames") or nv.get("width")!=v.get("width")
            or nv.get("height")!=v.get("height") or abs(float(nv["duration"])-vd)>.04
            or abs(float(na["duration"])-ad-.5)>.08 or not .36<=nt-total<=.65
            or abs(float(na.get("start_time",0)))>.06):
            raise RuntimeError("Output verification failed; original unchanged.")
        guard()
        if stamp(p)!=original or in_use(p):
            raise RuntimeError("Clip changed or is now open; no replacement.")
        st = p.stat()
        os.chown(tmp,st.st_uid,st.st_gid)
        os.chmod(tmp,stat.S_IMODE(st.st_mode))
        os.link(p,side(p,BACKUP))
        if stamp(p)!=original:
            raise RuntimeError("Original changed during backup; no replacement.")
        os.replace(tmp,p)
        side(p,MARKER).write_text(json.dumps({"delayMs":500,"oldDuration":total,"newDuration":nt,
            "backup":side(p,BACKUP).name})+"\n",encoding="utf-8")
        print("APPLIED +500 ms:",p.name,"duration",total,"->",nt)
        print("Original saved:",side(p,BACKUP).name)
    finally:
        tmp.unlink(missing_ok=True)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--apply",action="store_true")
    parser.add_argument("--rollback",action="store_true")
    parser.add_argument("--title",default="BENEATH THE SKIN")
    args = parser.parse_args()
    if os.geteuid()!=0:
        raise SystemExit("Run with sudo.")
    if args.apply and args.rollback:
        raise SystemExit("Choose one operation.")
    with open("/run/andrik-r1637-sync.lock","w") as lock:
        fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        entries = list(choices())
        matches = [(p,t) for p,t in entries if t.casefold()==args.title.casefold()]
        if len(matches)!=1:
            print("Eligible music clips:",*[t for p,t in entries],sep="\n")
            raise SystemExit("Expected one exact title; no changes.")
        p,t = matches[0]
        print("Selected:",t)
        if not (args.apply or args.rollback):
            print("Read-only mode. Backup exists:",side(p,BACKUP).exists())
            return
        s = guard()
        pid = s.get("runtimeMetricsR1160K",{}).get("publisherPid")
        if args.rollback:
            if not side(p,BACKUP).is_file() or not side(p,MARKER).is_file() or in_use(p):
                raise RuntimeError("Rollback backup unavailable or file in use.")
            os.replace(side(p,BACKUP),p)
            side(p,MARKER).unlink()
            print("Original restored.")
        else:
            apply(p)
        after = status()
        print("Publisher PID before/after:",pid,after.get("runtimeMetricsR1160K",{}).get("publisherPid"))
        print("Transport healthy:",after.get("transportHealthy"))
        print("No services restarted by this script.")

if __name__=="__main__":
    try:
        main()
    except (RuntimeError, OSError, ValueError, subprocess.SubprocessError) as e:
        raise SystemExit(str(e))
