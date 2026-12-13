#!/usr/bin/env python3
"""ANDRIK R1620. Add only the master PCM level meter to a locally edited server.

Run --check first. Only --apply writes files and restarts the running radio.
Does not change the updater, its recorded SHA, the timer or any credentials.
"""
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
METER = b"""// Read the actual mixed stereo PCM sent to AAC. Retain only a four-second
// RMS measurement, never audio. A new publisher starts with an empty meter.
function observeMasterAudioR1620(master, chunk, now) {
  if (!Buffer.isBuffer(chunk) || !chunk.length || chunk.length % 4) return;
  const meter = master.levelMeter || (master.levelMeter = { sum:0, samples:0, lastAt:now });
  if (now - meter.lastAt > 2000) {
    meter.sum = meter.samples = 0;
    master.audioLevel = null;
  }
  meter.lastAt = now;
  const target = 4 * AUDIO_SAMPLE_RATE * 2;
  for (let offset = 0; offset < chunk.length; offset += 2) {
    const value = chunk.readInt16LE(offset);
    meter.sum += value * value;
    if (++meter.samples === target) {
      const db = 10 * Math.log10(meter.sum / target / (32768 * 32768));
      master.audioLevel = { at:now, dbfs:Math.max(-96, Math.round(db * 10) / 10) };
      meter.sum = meter.samples = 0;
    }
  }
}

"""
CALL = b"    observeMasterAudioR1620(r1085,masterChunkR1396,Date.now());"
FIELD = b"      audioLevelR1620:masterR1160K?.audioLevel || null,"


def report(*args, **kwargs):
    try:
        print(*args, **kwargs)
    except OSError:
        pass  # Loss of the SSH terminal must never interrupt rollback.


def patch(data):
    newline = b"\r\n" if b"\r\n" in data else b"\n"
    meter = METER.replace(b"\n", newline)
    if b"observeMasterAudioR1620" in data or b"audioLevelR1620" in data:
        if all(data.count(part) == 1 for part in (meter, CALL, FIELD)):
            return data
        raise RuntimeError("Обнаружена другая или неполная версия измерителя.")
    markers = (
        b"const AUDIO_SAMPLE_RATE = 44100;",
        b"function startPublisher(){",
        b"    const masterChunkR1396=Buffer.isBuffer(chunk)?mixHostMicIntoMasterR1396(chunk):chunk;",
        b"    const ok=r1085.originalAudioWrite(masterChunkR1396,...args);",
        b"function publicStatus(){",
        b"      audioBytesSubmitted:Number(masterR1160K?.audioBytes||0),",
        b"      actualVideoFramesSubmitted:Number(masterR1160K?.actualVideoFramesR1160K||0),",
    )
    lines = data.splitlines(keepends=True)
    offsets = []
    for key in markers:
        if lines.count(key + newline) != 1:
            raise RuntimeError("Версия сервера несовместима с точечной установкой.")
        offsets.append(lines.index(key + newline))
    _, start, mix, write, _, audio, video = offsets
    if offsets != sorted(offsets) or write != mix + 1 or video != audio + 1:
        raise RuntimeError("Структура вывода звука или статуса изменилась.")
    lines.insert(audio + 1, FIELD + newline)
    lines.insert(write + 1, CALL + newline)
    lines.insert(start, meter)
    return b"".join(lines)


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
        return (*row, metrics.get("audioLevelR1620") or {})
    except (OSError, HTTPException, ValueError, TypeError, KeyError):
        return None
    finally:
        conn.close()


def verify(seconds, meter, old_pid=None):
    until = time.monotonic() + seconds
    prev = None
    while time.monotonic() < until:
        cur = sample()
        if (cur and prev and cur[0] != old_pid and cur[0] == prev[0]
                and cur[1] > prev[1] and cur[2] > prev[2]):
            if not meter:
                return cur[0]
            level = cur[3]
            db = level.get("dbfs")
            at = level.get("at")
            if (type(db) in (float, int) and -96 <= db <= 0 and type(at) is int
                    and 0 <= time.time() * 1000 - at < 10000
                    and 0 < prev[3].get("at", 0) < at):
                report(f"Звук и видео идут. Уровень {db} dBFS.", flush=True)
                return cur[0]
        prev = cur
        time.sleep(2)
    raise RuntimeError("Не получены свежие замеры радио.")


def save(directory, data, meta=None):
    with tempfile.NamedTemporaryFile(dir=directory, prefix="andrik-r1620-", suffix=".mjs",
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
        report("Измеритель уже установлен. Перезапуска нет.")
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
    report("Копия исходного файла:", backup, flush=True)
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
    report("Готово. Для проверки YouTube откройте GUARD.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--check", action="store_true")
    mode.add_argument("--apply", action="store_true")
    args = parser.parse_args()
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
        sys.exit(f"Установка не завершена. {error}")
