#!/usr/bin/env python3
"""R1636: reversible +500 ms decoded-audio delay on prepared MUSIC clips only."""
import fcntl
import json
import os
from pathlib import Path
import shutil
import stat
import subprocess
import tempfile
import urllib.request

ROOT = Path("/var/cache/andrik-radio-r622/clips")
RESERVE = 2 * 1024**3
DELAY = 500
MUSIC = ".music-r1135-avsync-zero-pts"
STATION = ".station-r917b-avsync-zero-pts"

def status():
    with urllib.request.urlopen("http://127.0.0.1:8080/status", timeout=5) as r:
        return json.load(r)

def guard():
    s = status()
    g = s.get("clipCpuGuardR1528") or {}
    p = s.get("clipPreparationR1469") or {}
    if not s.get("ok") or not s.get("transportHealthy"):
        raise RuntimeError("Radio not healthy; no further changes.")
    if g.get("encoding") or g.get("downloadingClip") or p.get("pending") or p.get("tickerRefresh"):
        raise RuntimeError("Radio cache preparation active; no further changes.")
    cpu = g.get("cpuPercent")
    if cpu is not None and cpu >= 80:
        raise RuntimeError("CPU >=80%; no further changes.")
    return s

def probe(path):
    return json.loads(subprocess.check_output(["ffprobe","-v","error","-show_entries",
        "format=duration:stream=codec_type,codec_name,start_time,duration,nb_frames",
        "-of","json",str(path)], timeout=15))

def stream(data, kind):
    return next(x for x in data["streams"] if x["codec_type"] == kind)

def fingerprint(path):
    s = path.stat()
    return [s.st_dev, s.st_ino, s.st_size, s.st_mtime_ns]

def atomic_json(path, data):
    fd, name = tempfile.mkstemp(prefix=".sync-state-", dir=path.parent)
    try:
        with os.fdopen(fd,"w") as f:
            json.dump(data,f)
            f.flush()
            os.fsync(f.fileno())
        os.replace(name,path)
    finally:
        Path(name).unlink(missing_ok=True)

def apply(path):
    baseline = Path(str(path)+".r1637-sync-original")
    record = Path(str(path)+".r1637-sync.json")
    if path.is_symlink() or baseline.is_symlink() or record.is_symlink():
        raise RuntimeError("Unexpected symlink.")
    original = fingerprint(path)
    if record.exists():
        saved = json.loads(record.read_text())
        if saved["result"] == original:
            print("Already corrected:",path.name,flush=True)
            return
        if not baseline.exists() or fingerprint(baseline) != original:
            raise RuntimeError("Cache was rebuilt or changed; refusing cumulative delay.")
    if baseline.exists():
        if fingerprint(baseline) != original:
            raise RuntimeError("Baseline mismatch; refusing cumulative delay.")
    else:
        if list(path.parent.glob(path.name+".r949-audio-*ms")):
            raise RuntimeError("Legacy R949 correction present; refusing to stack adjustments.")
    if shutil.disk_usage(path.parent).free < RESERVE + int(path.stat().st_size*1.25) + 32*1024**2:
        raise RuntimeError("Insufficient disk space with 2 GiB reserve.")
    guard()
    if not baseline.exists():
        os.link(path,baseline)
    if fingerprint(baseline) != original:
        raise RuntimeError("Cache changed while saving original.")
    before = probe(baseline)
    v0 = stream(before,"video")
    a0 = stream(before,"audio")
    if abs(float(a0.get("start_time",0))-float(v0.get("start_time",0))) > 0.06:
        raise RuntimeError("Unexpected original audio/video timestamp offset.")
    duration = float(before["format"]["duration"])
    if duration < 2:
        raise RuntimeError("Unexpected short music clip.")
    fd, name = tempfile.mkstemp(prefix=".r1637-sync-",suffix=".mp4",dir=path.parent)
    os.close(fd)
    tmp = Path(name)
    try:
        subprocess.run(["nice","-n","19","ionice","-c","3","ffmpeg","-nostdin",
            "-hide_banner","-loglevel","error","-y","-threads","1","-i",str(baseline),
            "-map","0:v:0","-map","0:a:0","-map_metadata","0","-c:v","copy",
            "-c:a","aac","-b:a","160k","-ar","44100","-ac","2","-threads","1",
            "-af",f"asetpts=PTS-STARTPTS,adelay={DELAY}:all=1,apad,atrim=duration={duration:.6f},asetpts=N/SR/TB",
            "-movflags","+faststart",str(tmp)],check=True,timeout=900)
        after = probe(tmp)
        v1 = stream(after,"video")
        a1 = stream(after,"audio")
        if v0.get("nb_frames") != v1.get("nb_frames") or v0.get("codec_name") != v1.get("codec_name"):
            raise RuntimeError("Video frame count or codec changed.")
        if abs(float(v0["duration"])-float(v1["duration"])) > 0.05:
            raise RuntimeError("Video duration changed.")
        if abs(float(after["format"]["duration"])-duration) > 0.08:
            raise RuntimeError("Container duration changed.")
        if abs(float(a1["duration"])-duration) > 0.08 or abs(float(a1.get("start_time",0))) > 0.06:
            raise RuntimeError("Audio duration or start PTS unexpected.")
        guard()
        if fingerprint(path) != original:
            raise RuntimeError("Cache changed during preparation.")
        meta = baseline.stat()
        os.chown(tmp,meta.st_uid,meta.st_gid)
        os.chmod(tmp,stat.S_IMODE(meta.st_mode))
        with tmp.open("rb") as f:
            os.fsync(f.fileno())
        atomic_json(record,{"delayMs":DELAY,"original":original,"result":fingerprint(tmp)})
        if fingerprint(path) != original:
            raise RuntimeError("Cache changed before commit.")
        os.replace(tmp,path)
        print("Corrected +500 ms:",path.name,flush=True)
    finally:
        tmp.unlink(missing_ok=True)

def main():
    if os.geteuid() != 0:
        raise SystemExit("Run with sudo.")
    with open("/run/andrik-live-clip-sync-r1637.lock","w") as lock:
        fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        s = guard()
        pid = (s.get("runtimeMetricsR1160K") or {}).get("publisherPid")
        files = [p for p in sorted(ROOT.glob("*.r787-ready.mp4"))
                 if Path(str(p)+MUSIC).is_file()
                 and not Path(str(p)+STATION).exists()
                 and Path(str(p)+".title.txt").is_file()
                 and Path(str(p)+".title.txt").read_text().strip().startswith("КЛИП • ANDRIK")]
        if not files:
            raise SystemExit("No eligible prepared music clips; nothing changed.")
        print("Eligible music clips:",len(files),"publisher PID:",pid,flush=True)
        for path in files:
            try:
                apply(path)
            except Exception as e:
                print("STOP:",path.name,str(e),flush=True)
                break
        final = status()
        final_pid = (final.get("runtimeMetricsR1160K") or {}).get("publisherPid")
        print("Publisher PID before/after:",pid,final_pid,"radio OK:",final.get("ok"),flush=True)
        print("No radio service or FFmpeg publisher restart requested.",flush=True)

if __name__ == "__main__":
    main()
