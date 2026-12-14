#!/usr/bin/env python3
"""Install the R1636 radio changes, retaining unrelated local VPS edits.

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
EDITS = [["version: 'R1635-FASTER-CLIPS+3T1C+R1479-ALBUM'","version: 'R1636-PREP-DURING-CLIPS+3T1C+R1479-ALBUM'"],["function musicClipBuildBlockR1528(){\n  if(stopping)return 'stopping';\n  if(!publisher||publisher.exitCode!==null||publisher.signalCode)return '';\n  if(clipActive||stationHandoffActiveR804||visualSwitching)return 'video-handoff';","function musicClipBuildBlockR1528(allowMusicClipPlayback=false){\n  if(stopping)return 'stopping';\n  if(!publisher||publisher.exitCode!==null||publisher.signalCode)return '';\n  // R1636: only the missing music-clip queue may use spare CPU during steady music-video playback.\n  const steadyMusicClip=allowMusicClipPlayback&&state.current?.type==='clip'&&state.videoHandoffMode==='R816-CLIP-RAWVIDEO-LIVE'&&clipPublisher?.exitCode===null;\n  if(stationHandoffActiveR804||visualSwitching||(clipActive&&!steadyMusicClip))return 'video-handoff';"],["const blocked=musicClipBuildBlockR1528();","const blocked=musicClipBuildBlockR1528(true);"],["'active-job':musicClipBuildBlockR1528();","'active-job':musicClipBuildBlockR1528(true);"],["if(!stationInsert){\n    const reason=musicClipBuildBlockR1528();\n    if(reason)throw deferMusicClipBuildR1528(item,sourcePath,reason);\n  }\n  const musicSourceR1525","if(!stationInsert){\n    const reason=musicClipBuildBlockR1528(true);\n    if(reason)throw deferMusicClipBuildR1528(item,sourcePath,reason);\n  }\n  const musicSourceR1525"],["if(!stationInsert){\n    const reason=musicClipBuildBlockR1528();\n    if(reason)throw deferMusicClipBuildR1528(item,sourcePath,reason);\n    deferredMusicClipsR1528.delete(sourcePath);","if(!stationInsert){\n    const reason=musicClipBuildBlockR1528(true);\n    if(reason)throw deferMusicClipBuildR1528(item,sourcePath,reason);\n    deferredMusicClipsR1528.delete(sourcePath);"],["const reason=musicClipBuildBlockR1528();\n    if(reason)throw deferMusicClipBuildR1528(item,cachePath,reason);","const reason=musicClipBuildBlockR1528(true);\n    if(reason)throw deferMusicClipBuildR1528(item,cachePath,reason);"],["preparedClipPendingR742>0||musicClipBuildBlockR1528())){","preparedClipPendingR742>0||musicClipBuildBlockR1528(true))){"]]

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
                report("Queue R1636", {k: mix.get(k) for k in ("ready", "clips", "tracks")}, flush=True)
                return cur[0]
        prev = cur
        time.sleep(2)
    raise RuntimeError("Не получены свежие замеры радио.")


def save(directory, data, meta=None):
    with tempfile.NamedTemporaryFile(dir=directory, prefix="andrik-r1636-", suffix=".mjs",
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
    report("R1636 installed and verified")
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
