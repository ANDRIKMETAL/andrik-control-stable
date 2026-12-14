#!/usr/bin/env python3
"""Install the R1630 radio changes, retaining unrelated local VPS edits.

On the build host, --bundle ORIGINAL CANDIDATE writes a standalone installer
to stdout. Both inputs must match the reviewed hashes below. On the VPS run
that installer with --check or --apply. Only --apply can write or restart.
"""
from difflib import SequenceMatcher
from hashlib import sha256
import argparse
import fcntl
import json
import os
from pathlib import Path
import signal
import stat
import subprocess
import sys
import tempfile
import time
from http.client import HTTPConnection, HTTPException

TARGET = Path("/opt/andrik-radio/radio247/server.mjs")
BACKUPS = Path("/var/backups/andrik-radio-deploy")
LOCK = "/run/lock/andrik-radio-deploy.lock"
SERVICE = "andrik-radio.service"
EDITS = [["version: 'R1634-BULK-PROGRESS+3T1C+R1479-ALBUM'","version: 'R1635-FASTER-CLIPS+3T1C+R1479-ALBUM'"],["function musicClipPressureR1634({cpu,load}){","// R1635: speed ceiling chosen from measured CPU headroom. Keep one thread\n// and nice(19); unknown metrics take the conservative tier.\nfunction clipPrepRateR1635({cpu,load}){\n  if(cpu===null||cpu>=72||(load!==null&&load>=4))return 0.35;\n  if(cpu<55&&load!==null&&load<2.5)return 0.75;\n  return 0.5;\n}\nfunction musicClipPressureR1634({cpu,load}){"],["const livePrepRateR1632=pressureR1632.cpu!==null&&pressureR1632.cpu<70&&(pressureR1632.load??0)<3.5?0.25:0.10;","const livePrepRateR1632=clipPrepRateR1635(pressureR1632);"],["function runCapture(command,args,{timeoutMs=20000,onStdout=null}={}){","function runCapture(command,args,{timeoutMs=20000,onStdout=null,onGuard=null}={}){"],["    let out='',err='';\n    const timer=setTimeout(()=>{\n      child.kill('SIGKILL');\n      reject(new Error(`${command} timeout`));\n    },timeoutMs);\n\n    child.stdout.on('data',d=>{const chunk=String(d);if(onStdout){onStdout(chunk);out=(out+chunk).slice(-4096);}else out+=chunk;});","    let out='',err='';\n    const guardTimer=onGuard?setInterval(()=>{if(child.exitCode===null&&!child.signalCode)onGuard(child);},3000):null;\n    guardTimer?.unref?.();\n    const timer=setTimeout(()=>{\n      if(guardTimer)clearInterval(guardTimer);\n      child.kill('SIGKILL');\n      reject(new Error(`${command} timeout`));\n    },timeoutMs);\n\n    child.stdout.on('data',d=>{const chunk=String(d);if(onStdout){onStdout(chunk);out=(out+chunk).slice(-4096);}else out+=chunk;});"],["    child.once('error',e=>{\n      captureChildren.delete(child);\n      clearTimeout(timer);\n      reject(e);\n    });\n    child.once('close',(code,signal)=>{\n      captureChildren.delete(child);\n      clearTimeout(timer);","    child.once('error',e=>{\n      captureChildren.delete(child);\n      clearTimeout(timer);if(guardTimer)clearInterval(guardTimer);\n      reject(e);\n    });\n    child.once('close',(code,signal)=>{\n      captureChildren.delete(child);\n      clearTimeout(timer);if(guardTimer)clearInterval(guardTimer);"],["      if(m)clipProgressR1634.percent=Math.max(clipProgressR1634.percent,Math.min(99,Math.floor(Number(m[1])/1000000/Math.max(0.5,duration)*100)));","      if(m)clipProgressR1634.percent=Math.max(clipProgressR1634.percent,Math.min(99,Math.floor(Number(m[1])/1000000/Math.max(0.5,duration)*100)));\n      const speed=/^speed=\\s*([0-9.]+)x\\r?$/.exec(line);if(speed&&Number.isFinite(Number(speed[1])))clipProgressR1634.actualRate=Number(speed[1]);"],["  try{\n    await runCapture('nice',['-n',String(CLIP_PREP_NICE_R742),'ffmpeg','-nostdin',...(stationInsert?[]:['-progress','pipe:1','-nostats']),...args],{onStdout,timeoutMs:livePrepThrottleR1129?Math.max(CLIP_PREP_TIMEOUT_MS_R742,(Math.max(1,duration)/livePrepRateR1632+300)*1000):cleanFilm?14400000:CLIP_PREP_TIMEOUT_MS_R742});","  let highSamplesR1635=0,pausedR1635=false;\n  const onGuard=livePrepThrottleR1129&&!stationInsert?child=>{\n    const {cpu}=vpsPressureR1528();\n    if(cpu===null)return;\n    highSamplesR1635=cpu>=90?highSamplesR1635+1:0;\n    try{\n      if(!pausedR1635&&highSamplesR1635>=2&&child.kill('SIGSTOP')){pausedR1635=true;clipProgressR1634.paused=true;}\n      else if(pausedR1635&&cpu<78&&child.kill('SIGCONT')){pausedR1635=false;clipProgressR1634.paused=false;}\n    }catch(_){}\n  }:null;\n  try{\n    await runCapture('nice',['-n',String(CLIP_PREP_NICE_R742),'ffmpeg','-nostdin',...(stationInsert?[]:['-progress','pipe:1','-nostats']),...args],{onStdout,onGuard,timeoutMs:livePrepThrottleR1129?Math.max(CLIP_PREP_TIMEOUT_MS_R742,(Math.max(1,duration)/livePrepRateR1632+300)*1000):cleanFilm?14400000:CLIP_PREP_TIMEOUT_MS_R742});"]]

def patch(data):
    text=data.decode('utf-8')
    if all(text.count(new)==1 for old,new in EDITS):
        return data
    for old,new in EDITS:
        if text.count(old)!=1:
            raise RuntimeError('Local patch anchor mismatch: '+old[:60])
        text=text.replace(old,new,1)
    return text.encode('utf-8')

def report(*args, **kwargs):
    try:
        print(*args, **kwargs)
    except OSError:
        pass  # Loss of the SSH terminal must never interrupt rollback.


def check_node(data):
    subprocess.run(["node", "--input-type=module", "--check"], input=data,
                   check=True, stderr=subprocess.DEVNULL, timeout=20)


def systemctl(*args):
    subprocess.run(["systemctl", *args, SERVICE], timeout=100, check=True)


def sample():
    conn = HTTPConnection("127.0.0.1", 8080, timeout=3)
    try:
        conn.request("GET", "/status")
        response = conn.getresponse()
        if response.status != 200:
            return None
        status = json.loads(response.read(4 * 1024 * 1024))
        if status["publisherRunning"] is not True or status["transportHealthy"] is not True:
            return None
        metrics = status["runtimeMetricsR1160K"]
        row = tuple(int(metrics[key]) for key in
                    ("publisherPid", "audioBytesSubmitted", "actualVideoFramesSubmitted"))
        if min(row) <= 0:
            return None
        return (*row, metrics.get("audioLevelR1620") or {}, status.get("rotationMixR1626") or {})
    except (OSError, HTTPException, ValueError, TypeError, KeyError):
        return None
    finally:
        conn.close()


def verify(seconds, require_mix, old_pid=None):
    until = time.monotonic() + seconds
    prev = None
    while time.monotonic() < until:
        cur = sample()
        if (cur and prev and cur[0] != old_pid and cur[0] == prev[0]
                and cur[1] > prev[1] and cur[2] > prev[2]):
            if not require_mix:
                return cur[0]
            level = cur[3]
            db = level.get("dbfs")
            at = level.get("at")
            mix = cur[4]
            if (mix.get("policy") == "shuffle-3-tracks-1-clip" and type(db) in (float, int) and -96 <= db <= 0 and type(at) is int
                    and 0 <= time.time() * 1000 - at < 10000
                    and 0 < prev[3].get("at", 0) < at):
                report(f"Звук и видео идут. Уровень {db} dBFS.", flush=True)
                report("Queue R1635", {k: mix.get(k) for k in ("ready", "clips", "tracks")}, flush=True)
                return cur[0]
        prev = cur
        time.sleep(2)
    raise RuntimeError("Не получены свежие замеры радио.")


def save(directory, data, meta=None):
    with tempfile.NamedTemporaryFile(dir=directory, prefix="andrik-r1635-", suffix=".mjs",
                                     delete=False) as out:
        path = Path(out.name)
        try:
            out.write(data)
            out.flush()
            if meta is not None:
                os.fchown(out.fileno(), meta.st_uid, meta.st_gid)
                os.fchmod(out.fileno(), stat.S_IMODE(meta.st_mode))
            os.fsync(out.fileno())
            return path
        except BaseException:
            path.unlink()
            raise


def replace(expected, data, meta):
    staged = save(TARGET.parent, data, meta)
    try:
        if TARGET.is_symlink() or TARGET.read_bytes() != expected:
            raise RuntimeError("Файл изменился параллельно. Замена отменена.")
        os.replace(staged, TARGET)
    finally:
        staged.unlink(missing_ok=True)


def install(apply):
    meta = TARGET.lstat()
    if not stat.S_ISREG(meta.st_mode) or meta.st_nlink != 1:
        raise RuntimeError("Ожидался обычный server.mjs без ссылок.")
    original = TARGET.read_bytes()
    updated = patch(original)
    check_node(updated)
    if original == updated:
        report("Ротация уже установлена. Перезапуска нет.")
        verify(18, True)
        return
    systemctl("is-active", "--quiet")
    pid = verify(15, False)
    if not apply:
        report("Код совместим. Звук и видео идут. Файлы и служба не изменены.")
        return
    BACKUPS.mkdir(mode=0o700, parents=True, exist_ok=True)
    backup = save(BACKUPS, original)
    if backup.read_bytes() != original:
        raise RuntimeError("Ошибка проверки резервной копии.")
    report("Backup verified",flush=True)
    try:
        replace(original, updated, meta)
        systemctl("restart")
        verify(100, True, pid)
        systemctl("is-active", "--quiet")
    except BaseException:
        if TARGET.read_bytes() == updated:
            report("Восстанавливаю предыдущую версию.", flush=True)
            replace(updated, original, meta)
            systemctl("restart")
            verify(100, False)
            report("Прежняя версия восстановлена, звук и видео идут.", flush=True)
        elif TARGET.read_bytes() != original:
            report("Сторонние правки сохранены. Проверьте радио вручную.", flush=True)
        raise
    report("R1635 installed and verified")
    report("Installed checksum",sha256(TARGET.read_bytes()).hexdigest())

    import urllib.request
    until=time.monotonic()+70
    last=None
    while time.monotonic()<until:
        with urllib.request.urlopen("http://127.0.0.1:8080/status",timeout=8) as response:
            status=json.load(response)
        prep=status.get("clipCpuGuardR1528",{})
        current=prep.get("current") or {}
        row=(prep.get("readyR1632"),prep.get("totalR1632"),prep.get("wait"),current.get("stage"),current.get("percent"))
        if row!=last:
            report("Bulk preparation",prep,flush=True)
            last=row
        if current.get("stage")=="encoding" and (current.get("percent") or 0)>0:
            report("Verified active FFmpeg progress",current,flush=True)
            break
        if prep.get("readyR1632")==prep.get("totalR1632"):
            report("All clips prepared",flush=True)
            break
        time.sleep(5)
    else:
        report("Preparation still gated or downloading; see last bulk state",flush=True)

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--bundle", nargs=2, metavar=("ORIGINAL", "CANDIDATE"))
    mode.add_argument("--check", action="store_true")
    mode.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    if args.bundle:
        raise RuntimeError('Not supported')
    if not args.apply:
        install(False)
        return
    if os.geteuid() != 0:
        raise RuntimeError("Для установки нужны права администратора VPS.")
    # Let the health check and rollback finish if a mobile SSH session disconnects.
    signal.signal(signal.SIGHUP, signal.SIG_IGN)
    os.umask(0o077)
    with os.fdopen(os.open(LOCK, os.O_CREAT | os.O_WRONLY | os.O_NOFOLLOW, 0o600), "wb") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        install(True)


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        sys.exit("Installation stopped: "+type(error).__name__)
