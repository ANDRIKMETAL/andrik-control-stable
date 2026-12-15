#!/usr/bin/env python3
"""Patch only installed WATCH, preserving unrelated local revisions; no radio restart."""
import ast
import datetime
import os
import pathlib
import shutil
import stat
import subprocess
import sys
import tempfile

TARGET = pathlib.Path("/usr/local/share/andrik-watch-r1532/watch.py")
EDITS = [
  [
    "CLIP_EVENTS = {\"r1488-clip-mp3-failed\", \"r1139-normal-clip-soft-eof-cut\"}",
    "CLIP_EVENTS = {\"r1488-clip-mp3-failed\"}\nRECOVERABLE_CLIP_EVENTS = {\"r1139-normal-clip-soft-eof-cut\"}\nNETWORK_RECONNECT = re.compile(r\"\\b(?:tls|rtmps?|tcp)\\b\", re.I)\nNETWORK_FAILURE = re.compile(r\"broken pipe|connection reset|session has been invalidated|error in the push function|timed out\", re.I)\nCODEC_FAILURE = re.compile(r\"invalid data|corrupt|missing picture|conversion failed|no space left\", re.I)"
  ],
  [
    "        if warming and not status[\"ok\"]:",
    "        # A healthy local sample does not prove external YouTube delivery.\n        local_healthy = (active and status[\"ok\"] and status.get(\"publisherRunning\") is True\n                         and status.get(\"transportHealthy\") is True\n                         and report[\"frameAgeMs\"] is not None and report[\"frameAgeMs\"] < 5000)\n        handoff_stats = as_dict(status.get(\"clipMp3HandoffR1488\") or engine.get(\"clipMp3HandoffR1488\"))\n        last_handoff = as_dict(handoff_stats.get(\"last\"))\n        clean_at = millis(last_handoff.get(\"completedAt\")) if last_handoff.get(\"phase\") == \"clean\" else None\n\n        def recovered_transition(at):\n            return (local_healthy and at is not None and\n                    ((item_at is not None and item_at >= at) or\n                     (clean_at is not None and clean_at >= at)))\n\n        def isolated_network_warning(line):\n            return (local_healthy and NETWORK_RECONNECT.search(line) and\n                    NETWORK_FAILURE.search(line) and not CODEC_FAILURE.search(line))\n\n        if warming and not status[\"ok\"]:"
  ],
  [
    "                        FFMPEG_FAILURE.search(str(entry.get(\"lastLine\", \"\")))]",
    "                        FFMPEG_FAILURE.search(str(entry.get(\"lastLine\", \"\"))) and\n                        not isolated_network_warning(str(entry.get(\"lastLine\", \"\")))]"
  ],
  [
    "        clip_events = [\n            millis(as_dict(status.get(\"lastClipGuardRecovery\")).get(\"at\")),\n            millis(status.get(\"lastInsertRecoveryAt\")),\n            millis(as_dict(status.get(\"lastNormalClipSoftEofR1139\")).get(\"at\")),\n        ]\n        events = as_dict(status.get(\"diagnosticsR802\")).get(\"events\")\n        if isinstance(events, list):\n            clip_events.extend(millis(e.get(\"at\")) for e in events[-80:] if isinstance(e, dict)\n                               and e.get(\"event\") in CLIP_EVENTS)\n        times = [at for at in clip_events if recent(at, now)]",
    "        # A soft EOF or fallback is a historical diagnostic once the next\n        # item (or the explicit clean PCM/video handoff) is confirmed locally.\n        # Explicit R1488 failures and persistent stalls still raise incidents.\n        recoverable_events = [\n            millis(as_dict(status.get(\"lastClipGuardRecovery\")).get(\"at\")),\n            millis(status.get(\"lastInsertRecoveryAt\")),\n            millis(as_dict(status.get(\"lastNormalClipSoftEofR1139\")).get(\"at\")),\n        ]\n        clip_events = []\n        events = as_dict(status.get(\"diagnosticsR802\")).get(\"events\")\n        if isinstance(events, list):\n            clip_events.extend(millis(e.get(\"at\")) for e in events[-80:] if isinstance(e, dict)\n                               and e.get(\"event\") in CLIP_EVENTS)\n            recoverable_events.extend(millis(e.get(\"at\")) for e in events[-80:] if isinstance(e, dict)\n                                      and e.get(\"event\") in RECOVERABLE_CLIP_EVENTS)\n        clip_events.extend(at for at in recoverable_events if not recovered_transition(at))\n        times = [at for at in clip_events if recent(at, now)]"
  ]
]

def main():
    if os.geteuid() != 0:
        raise SystemExit("Run with sudo.")
    if not TARGET.is_file() or TARGET.is_symlink():
        raise SystemExit("WATCH source missing or symlink; no changes made.")
    original = TARGET.read_text(encoding="utf-8")
    candidate = original
    for old, new in EDITS:
        if candidate.count(new) == 1 and candidate.count(old) == 0:
            continue
        if candidate.count(old) != 1:
            raise SystemExit("Installed WATCH differs from expected anchors; no changes made.")
        candidate = candidate.replace(old, new, 1)
    ast.parse(candidate, filename=str(TARGET))
    if candidate == original:
        print("WATCH patch already installed.")
        return
    if "--apply" not in sys.argv:
        print("WATCH patch matches installed source; Python syntax OK. No changes made.")
        return
    timestamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
    backup = TARGET.with_name(TARGET.name + ".bak-" + timestamp)
    metadata = TARGET.stat()
    shutil.copy2(TARGET, backup)
    fd, filename = tempfile.mkstemp(prefix=".watch-", dir=TARGET.parent)
    staged = pathlib.Path(filename)
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as file:
            file.write(candidate)
            file.flush()
            os.fsync(file.fileno())
        os.chown(staged, metadata.st_uid, metadata.st_gid)
        os.chmod(staged, stat.S_IMODE(metadata.st_mode))
        if TARGET.read_text(encoding="utf-8") != original:
            raise SystemExit("WATCH changed during patch; aborting.")
        os.replace(staged, TARGET)
    finally:
        staged.unlink(missing_ok=True)
    print("WATCH patched; backup:", backup)
    print("Radio was not restarted. Next WATCH timer run will use patched code.")

if __name__ == "__main__":
    main()
