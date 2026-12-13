#!/usr/bin/env python3
"""Install only the R1626 queue changes, retaining unrelated local VPS edits.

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
ORIGINAL = "81e47702482e565476b644d749f079228bd49b79bacf8e2bac31c304f602d66e"
CANDIDATE = "0a83aef3f8db5a330181fbb1be5e148ee2f6a37416bfb2af6fe985ac06a3f276"
EDITS = None


def bundle(paths):
    before, after = [Path(name).read_bytes() for name in paths]
    if sha256(before).hexdigest() != ORIGINAL or sha256(after).hexdigest() != CANDIDATE:
        raise RuntimeError("Unexpected rotation sources")
    a, b = before.splitlines(True), after.splitlines(True)
    edits = []
    for group in SequenceMatcher(None, a, b).get_grouped_opcodes(n=3):
        edits.append((b"".join(a[group[0][1]:group[-1][2]]),
                      b"".join(b[group[0][3]:group[-1][4]])))
    if patch(before, edits) != after:
        raise RuntimeError("Incomplete rotation patch")
    script = Path(__file__).read_bytes()
    sys.stdout.buffer.write(script.replace(b"EDITS = None", b"EDITS = " + repr(edits).encode(), 1))


def patch(data, edits=EDITS):
    if not edits:
        raise RuntimeError("Run --bundle with the pinned sources first")
    nl = b"\r\n" if b"\r\n" in data else b"\n"
    edits = [(old.replace(b"\n", nl), new.replace(b"\n", nl)) for old, new in edits]
    if all(data.count(new) == 1 for _, new in edits):
        return data
    for i, (old, new) in enumerate(edits):
        if data.count(old) != 1:
            raise RuntimeError(f"Local changes in queue block {i+1}. Nothing installed.")
        data = data.replace(old, new, 1)
    return data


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
            if (mix.get("policy") == "shuffle-2-to-1" and type(db) in (float, int) and -96 <= db <= 0 and type(at) is int
                    and 0 <= time.time() * 1000 - at < 10000
                    and 0 < prev[3].get("at", 0) < at):
                report(f"Звук и видео идут. Уровень {db} dBFS.", flush=True)
                report("Queue R1626", {k: mix.get(k) for k in ("ready", "clips", "tracks")}, flush=True)
                return cur[0]
        prev = cur
        time.sleep(2)
    raise RuntimeError("Не получены свежие замеры радио.")


def save(directory, data, meta=None):
    with tempfile.NamedTemporaryFile(dir=directory, prefix="andrik-r1626-", suffix=".mjs",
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
    report("Ротация установлена. Проверка эфира пройдена.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--bundle", nargs=2, metavar=("ORIGINAL", "CANDIDATE"))
    mode.add_argument("--check", action="store_true")
    mode.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    if args.bundle:
        bundle(args.bundle)
        return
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
