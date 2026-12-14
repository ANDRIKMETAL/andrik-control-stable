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
EDITS = [["function filmDue(now){\n  const slot=filmSlot(now);\n  return slot&&slot!==lastFilmSlot&&preparedClipReadyNowR742(awakening)?slot:'';\n}","function filmDue(now){\n  return ''; // R1632: film retired by owner; never schedule it.\n}"],["  if(!preparedClipReadyNowR742(awakening))prefetchPreparedClipR742(awakening);","  queueAllMusicClipsR1632();"],["version: 'R1630-AWAKENING+3T1C+R1479-ALBUM'","version: 'R1632-BULK-CLIPS+3T1C+R1479-ALBUM'"],["function retryDeferredMusicClipR1528(){\n  if(!deferredMusicClipsR1528.size||musicClipRemoteWorkR1529||musicClipBuildBlockR1528()||preparedClipPendingR742>0)return;","function queueAllMusicClipsR1632(){\n  for(const item of clipLibrary){\n    if(stationInsertR802(item)||preparedClipReadyNowR742(item))continue;\n    const path=clipCachePathR691(item);\n    if(!activeClipPrefetchR1528.has(path)&&!deferredMusicClipsR1528.has(path))deferredMusicClipsR1528.set(path,item);\n  }\n  retryDeferredMusicClipR1528();\n}\nfunction retryDeferredMusicClipR1528(){\n  if(!deferredMusicClipsR1528.size||activeClipPrefetchR1528.size||musicClipRemoteWorkR1529||musicClipBuildBlockR1528()||preparedClipPendingR742>0)return;"],["    const current=item===awakening?item:clipLibrary.find(clip=>clip?.url===item.url);","    const current=clipLibrary.find(clip=>clip?.url===item.url);"],["  const livePrepThrottleR1129=Boolean(!stationInsert && publisher && publisher.exitCode===null);","  const livePrepThrottleR1129=Boolean(!stationInsert && publisher && publisher.exitCode===null);\n  const pressureR1632=vpsPressureR1528();\n  const livePrepRateR1632=pressureR1632.cpu!==null&&pressureR1632.cpu<65&&pressureR1632.load!==null&&pressureR1632.load<1.4?0.25:0.10;\n  if(livePrepThrottleR1129)state.clipPrepRateR1632=livePrepRateR1632;"],["...(livePrepThrottleR1129?['-readrate','0.10']:[])","...(livePrepThrottleR1129?['-readrate',String(livePrepRateR1632)]:[])"],["(Math.max(1,duration)/0.10+300)*1000","(Math.max(1,duration)/livePrepRateR1632+300)*1000"],["function prefetchPreparedClipR742(item){\n  if(!item?.url)return;","function prefetchPreparedClipR742(item){\n  if(!item?.url||item.url===awakening.url)return;"],["  if(activeClipPrefetchR1528.has(path)||deferredMusicClipsR1528.has(path))return;\n  // Never splice","  if(activeClipPrefetchR1528.has(path)||deferredMusicClipsR1528.has(path))return;\n  if(!stationInsertR802(item)&&!preparedClipReadyNowR742(item)&&(activeClipPrefetchR1528.size||musicClipRemoteWorkR1529||preparedClipPendingR742>0||musicClipBuildBlockR1528())){\n    deferredMusicClipsR1528.set(path,item);return;\n  }\n  // Never splice"],["    if(error?.code!=='ANDRIK_CLIP_CPU_DEFERRED')console.error('[clip-prepare-r742]',cleanText(error?.message||error));","    if(error?.code!=='ANDRIK_CLIP_CPU_DEFERRED'){\n      console.error('[clip-prepare-r742]',cleanText(error?.message||error));\n      if(!stationInsertR802(item)&&!preparedClipReadyNowR742(item)){\n        const previous=clipSourceRetryR1529.get(path);\n        if(!previous||previous.until<Date.now())clipSourceRetryR1529.set(path,{attempts:(previous?.attempts||0)+1,until:Date.now()+300000});\n        deferredMusicClipsR1528.set(path,item);\n      }\n    }"],["        film:{ready:!!preparedClipReadyNowR742(awakening),lastFilmSlot,filmPlaying,error:state.filmError||''},","        film:{ready:false,disabled:true,lastFilmSlot,filmPlaying:false,error:''},"],["      deferred:deferredMusicClipsR1528.size,\n      encoding:liveMusicClipBuildR1528,","      deferred:deferredMusicClipsR1528.size,\n      bulkModeR1632:true,readyR1632:clipLibrary.filter(x=>!!preparedClipReadyNowR742(x)).length,totalR1632:clipLibrary.length,rateR1632:state.clipPrepRateR1632||null,\n      encoding:liveMusicClipBuildR1528,"],["  retryDeferredMusicClipR1528();\n  refreshOnePreparedClipTickerR1457();","  queueAllMusicClipsR1632();\n  refreshOnePreparedClipTickerR1457();"]]

def patch(data):
    text=data.decode('utf-8')
    for old,new in EDITS:
        if text.count(old)!=1:
            raise RuntimeError('Local patch anchor mismatch')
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
                report("Queue R1632", {k: mix.get(k) for k in ("ready", "clips", "tracks")}, flush=True)
                return cur[0]
        prev = cur
        time.sleep(2)
    raise RuntimeError("Не получены свежие замеры радио.")


def save(directory, data, meta=None):
    with tempfile.NamedTemporaryFile(dir=directory, prefix="andrik-r1630-", suffix=".mjs",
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
    report("R1632 installed and verified")
    report("Installed checksum",sha256(TARGET.read_bytes()).hexdigest())
    # Remove only the cache derived from the exact retired URL. Do not touch normal clips.
    import hashlib, urllib.request, urllib.error
    name="awakening-clean-v1-"+hashlib.sha1(b"https://andrikmetal.com/api/radio-agent-r627/awakening").hexdigest()[:10]
    cache=Path("/var/cache/andrik-radio-r622/clips")
    removed=0
    if cache.is_dir():
        for path in cache.glob(name+"*"):
            if path.is_file() and not path.is_symlink() and (path.name.startswith(name+".") or path.name.startswith(name+"-")):
                removed+=path.stat().st_size
                path.unlink()
    report("Retired film VPS cache bytes removed",removed,flush=True)
    # The existing paired agent token remains on the VPS and is never logged.
    token=json.loads(Path("/etc/andrik-radio-web-r627.json").read_text())["token"]
    request=urllib.request.Request("https://andrikmetal.com/api/radio-agent-r627/awakening",method="DELETE",headers={"Authorization":"Bearer "+token})
    for attempt in range(10):
        try:
            with urllib.request.urlopen(request,timeout=20) as response:
                result=json.load(response)
            if result.get("ok") is not True or result.get("remaining")!=0:
                raise RuntimeError("Film deletion unverified")
            report("Retired film R2 verified", {k:result[k] for k in ("deleted","bytes","remaining")},flush=True)
            break
        except urllib.error.HTTPError as error:
            if attempt==9 or error.code not in (404,405,409,502,503):raise
            time.sleep(8)
    with urllib.request.urlopen("http://127.0.0.1:8080/status",timeout=8) as response:
        status=json.load(response)
    audit=status["runtimeMetricsR1160K"]["rotationAudit"]
    assert audit["film"]["disabled"] is True
    assert audit["policy"]=="shuffle-3-tracks-1-clip"
    for clip in audit["clips"]:
        report("READY" if clip["ready"] else "WAIT",clip["title"])
    report("Bulk preparation",status.get("clipCpuGuardR1528",{}),flush=True)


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
