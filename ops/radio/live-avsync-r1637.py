#!/usr/bin/env python3
"""R1637 live cache-only +500 ms audio delay; never restarts any service."""
import argparse
import fcntl
import json
import os
from pathlib import Path
import shutil
import stat
import subprocess
import tempfile
import time
import urllib.request

ROOT = Path("/var/cache/andrik-radio-r622/clips")
SUFFIX = ".r787-ready.mp4"
DELAY = 500
RESERVE = 2500 * 1024**2
URL = "http://127.0.0.1:8080/status"

def get_status():
    with urllib.request.urlopen(URL, timeout=5) as response:
        s = json.load(response)
    r = s["runtimeMetricsR1160K"]
    if not s.get("publisherRunning") or not s.get("transportHealthy") or not str(s.get("version","")).startswith("R1636"):
        raise RuntimeError("Radio health or version guard failed; no further changes.")
    return s, r

def wait_quiet(expected):
    for _ in range(30):
        s, r = get_status()
        if (r.get("nodePid"), r.get("publisherPid")) != expected:
            raise RuntimeError("Radio process changed; aborting cache work.")
        p = s.get("clipCpuGuardR1528", {})
        c = s.get("clipPreparationR1469", {})
        cpu = p.get("cpuPercent")
        if not p.get("encoding") and not p.get("downloadingClip") and not c.get("pending") and not c.get("tickerRefresh") and isinstance(cpu,(float,int)) and cpu < 85:
            return s, r
        time.sleep(2)
    raise RuntimeError("Background work or CPU pressure; no further changes.")

def probe(path):
    raw = subprocess.check_output(["ffprobe","-v","error","-show_entries",
          "stream=codec_type,codec_name,start_time,duration,nb_frames,width,height,avg_frame_rate,sample_rate,channels:format=duration",
          "-of","json",str(path)], timeout=15)
    data = json.loads(raw)
    v = next(x for x in data["streams"] if x["codec_type"]=="video")
    a = next(x for x in data["streams"] if x["codec_type"]=="audio")
    return v,a,float(data["format"]["duration"])

def stamp(p):
    s=p.stat()
    return [s.st_dev,s.st_ino,s.st_size,s.st_mtime_ns]

def atomic_json(path, data):
    fd, name=tempfile.mkstemp(prefix=".avsync-r1637-",dir=path.parent)
    try:
        with os.fdopen(fd,"w") as out:
            json.dump(data,out)
            out.flush()
            os.fsync(out.fileno())
        os.chmod(name,0o644)
        os.replace(name,path)
    finally:
        Path(name).unlink(missing_ok=True)

def eligible():
    for path in sorted(ROOT.glob("*"+SUFFIX)):
        if not path.is_file() or path.is_symlink() or "awakening" in path.name.lower():
            continue
        src=path.with_name(path.name[:-len(SUFFIX)]+".mp4")
        title=Path(str(path)+".title.txt")
        marker=Path(str(path)+".music-r1135-avsync-zero-pts")
        if not src.is_file() or not title.is_file() or not marker.is_file():
            continue
        label=title.read_text(encoding="utf-8").strip()
        if not label.startswith("КЛИП • ANDRIK —") or "awakening" in label.lower():
            continue
        if path.stat().st_mtime_ns<src.stat().st_mtime_ns:
            continue
        # The R1446 layout metadata is inode-content dependent; skip valid R1446
        # files rather than introduce a title rendering race on a live boundary.
        layout=Path(str(path)+".layout-r1446")
        if layout.exists():
            try:
                meta=json.loads(layout.read_text())
                st=path.stat()
                if meta.get("revision")=="R1446" and meta.get("size")==st.st_size and abs(float(meta.get("mtimeMs",0))-st.st_mtime_ns/1e6)<1:
                    print("SKIP layout-sensitive",label,flush=True)
                    continue
            except (OSError,ValueError,TypeError):
                continue
        yield path,label

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--apply",action="store_true")
    parser.add_argument("--check",action="store_true")
    args=parser.parse_args()
    if args.apply and os.geteuid()!=0:
        raise RuntimeError("Root required to preserve cache ownership.")
    lock=open("/run/andrik-live-avsync-r1637.lock" if args.apply else "/tmp/andrik-live-avsync-r1637-check.lock","a")
    fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
    s,r=get_status()
    expected=(r.get("nodePid"),r.get("publisherPid"))
    if not all(expected):
        raise RuntimeError("Missing live process identities.")
    files=list(eligible())
    if not files:
        raise RuntimeError("No matching prepared music clips.")
    print("LIVE PIDs",expected,"candidates",len(files),flush=True)
    changed=already=skipped=0
    for path,label in files:
        old=stamp(path)
        backup=Path(str(path)+".avsync-r1637-zero")
        marker=Path(str(path)+".avsync-r1637.json")
        if backup.exists():
            if marker.exists():
                m=json.loads(marker.read_text())
                if m.get("output")==old and m.get("delayMs")==DELAY:
                    print("ALREADY",label,flush=True);already+=1;continue
            if stamp(backup)!=old:
                print("SKIP changed baseline",label,flush=True);skipped+=1;continue
        v,a,duration=probe(path)
        if v.get("codec_name")!="h264" or v.get("width")!=1920 or v.get("height")!=1080 or not 1.5<duration<1200 or abs(float(v.get("start_time",0)))>0.08:
            print("SKIP media format",label,flush=True);skipped+=1;continue
        vd=float(v.get("duration") or duration)
        if abs(vd-duration)>0.25:
            print("SKIP duration mismatch",label,flush=True);skipped+=1;continue
        print("PLAN",label,"delay +500ms",round(vd,3),"seconds",flush=True)
        if not args.apply:
            continue
        wait_quiet(expected)
        if shutil.disk_usage(ROOT).free < RESERVE+path.stat().st_size+32*1024**2:
            raise RuntimeError("Disk reserve reached; no further changes.")
        fd,name=tempfile.mkstemp(prefix=".avsync-r1637-",suffix=".mp4",dir=ROOT)
        os.close(fd)
        tmp=Path(name)
        try:
            cmd=["nice","-n","19","ionice","-c","3","ffmpeg","-nostdin","-hide_banner","-loglevel","error","-xerror","-y",
                 "-threads","1","-i",str(path),"-map","0:v:0","-map","0:a:0","-c:v","copy","-filter_threads","1",
                 "-af",f"asetpts=PTS-STARTPTS,aresample=44100,adelay={DELAY}:all=1,apad,atrim=duration={vd:.6f},asetpts=N/SR/TB",
                 "-c:a","aac","-b:a","160k","-ar","44100","-ac","2","-threads:a","1","-movflags","+faststart",str(tmp)]
            subprocess.run(cmd,check=True,timeout=180)
            nv,na,nd=probe(tmp)
            for key in ("codec_name","width","height","avg_frame_rate","nb_frames"):
                if nv.get(key)!=v.get(key):
                    raise RuntimeError("Video metadata changed: "+key)
            if abs(float(nv.get("duration") or nd)-vd)>0.04 or abs(nd-duration)>0.25:
                raise RuntimeError("Clip duration changed.")
            if na.get("codec_name")!="aac" or abs(float(na.get("start_time",0)))>0.05:
                raise RuntimeError("Audio format invalid.")
            if abs(float(na.get("duration") or nd)-vd)>0.08:
                raise RuntimeError("Audio duration invalid.")
            # Verify actual encoded leading silence, not a container timestamp offset.
            scan=subprocess.run(["nice","-n","19","ffmpeg","-nostdin","-hide_banner","-loglevel","info",
                   "-threads","1","-i",str(tmp),"-map","0:a:0","-t","0.40","-af","silencedetect=n=-48dB:d=0.25",
                   "-f","null","-"],capture_output=True,text=True,check=True,timeout=15)
            if "silence_start:" not in scan.stderr:
                raise RuntimeError("Physical audio-delay verification failed.")
            wait_quiet(expected)
            if stamp(path)!=old:
                print("SKIP concurrently replaced",label,flush=True);skipped+=1;continue
            st=path.stat()
            os.chown(tmp,st.st_uid,st.st_gid)
            os.chmod(tmp,stat.S_IMODE(st.st_mode))
            if not backup.exists():
                os.link(path,backup)
            if stamp(path)!=old or stamp(backup)!=old:
                raise RuntimeError("Cache baseline changed before atomic replacement.")
            atomic_json(marker,{"delayMs":DELAY,"baseline":old,"output":stamp(tmp)})
            os.replace(tmp,path)
            if stamp(path)!=json.loads(marker.read_text())["output"]:
                raise RuntimeError("Unexpected post-commit file identity.")
            get_status()
            changed+=1
            print("APPLIED",label,flush=True)
        finally:
            tmp.unlink(missing_ok=True)
    s,r=get_status()
    assert expected==(r.get("nodePid"),r.get("publisherPid")), "Radio PIDs changed"
    print("RESULT changed",changed,"already",already,"skipped",skipped,"same LIVE PIDs",expected,flush=True)
    if args.apply and changed+already==0:
        raise RuntimeError("No clips updated.")

if __name__=="__main__":
    main()
