#!/usr/bin/env python3
"""Regression cases for WATCH recovered-handoff classification."""
import importlib.util
import pathlib
import unittest
from datetime import datetime, timezone
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("andrik_watch", pathlib.Path(__file__).with_name("watch.py"))
watch = importlib.util.module_from_spec(spec)
spec.loader.exec_module(watch)
NOW = 1797310800000

def iso(ms):
    return datetime.fromtimestamp(ms / 1000, timezone.utc).isoformat()

def status():
    return {
        "ok": True, "publisherRunning": True, "transportHealthy": True,
        "startedAt": iso(NOW - 600000),
        "current": {"title": "Track", "startedAt": iso(NOW - 10000)},
        "lastVideoFrameAtR816": iso(NOW - 500),
    }

class WatchTests(unittest.TestCase):
    def report(self, sample, previous=None):
        with patch.object(watch, "audio_probe", return_value=({"state": "not-configured"}, {})):
            return watch.classify("active", sample, previous or {}, NOW)[0]

    def test_recovered_soft_eof(self):
        sample = status()
        sample["lastNormalClipSoftEofR1139"] = {"at": iso(NOW - 12000)}
        sample["diagnosticsR802"] = {"events": [{"event":"r1139-normal-clip-soft-eof-cut","at":iso(NOW - 12000)}]}
        self.assertIsNone(self.report(sample)["issue"])

    def test_recovery_without_advance_still_visible(self):
        sample = status()
        sample["lastClipGuardRecovery"] = {"at":iso(NOW - 5000)}
        self.assertEqual(self.report(sample)["issue"], "clip-handoff")

    def test_confirmed_clean_handoff(self):
        sample = status()
        sample["lastClipGuardRecovery"] = {"at":iso(NOW - 5000)}
        sample["clipMp3HandoffR1488"] = {"last":{"phase":"clean","completedAt":iso(NOW - 2000)}}
        self.assertIsNone(self.report(sample)["issue"])

    def test_explicit_handoff_failure_remains(self):
        sample = status()
        sample["diagnosticsR802"] = {"events":[{"event":"r1488-clip-mp3-failed","at":iso(NOW - 12000)}]}
        self.assertEqual(self.report(sample)["issue"], "clip-handoff")

    def test_recovered_network_warning_keeps_counter(self):
        sample = status()
        sample["ffmpegLogCountersR1160K"] = {"master-r816":{"chunks":6,"lastAt":iso(NOW - 10000),"lastLine":"[tls] IO error: Broken pipe"}}
        report = self.report(sample)
        self.assertIsNone(report["issue"])
        self.assertEqual(report["ffmpegErrors"], 6)

    def test_network_warning_without_healthy_transport(self):
        sample = status()
        sample["transportHealthy"] = False
        sample["ffmpegLogCountersR1160K"] = {"master-r816":{"chunks":1,"lastAt":iso(NOW - 10000),"lastLine":"[tls] IO error: Broken pipe"}}
        self.assertEqual(self.report(sample)["issue"], "ffmpeg-error")

    def test_codec_error_remains(self):
        sample = status()
        sample["ffmpegLogCountersR1160K"] = {"master-r816":{"chunks":1,"lastAt":iso(NOW - 10000),"lastLine":"invalid data: corrupt picture"}}
        self.assertEqual(self.report(sample)["issue"], "ffmpeg-error")

    def test_stale_log_ignored(self):
        sample = status()
        sample["lastClipGuardRecovery"] = {"at":iso(NOW - 14400000)}
        self.assertIsNone(self.report(sample)["issue"])

    def test_persistent_stall_remains(self):
        sample = status()
        sample["current"]["startedAt"] = iso(NOW - 60000)
        sample["lastVideoFrameAtR816"] = iso(NOW - 40000)
        previous = {"sampledAt": NOW - 30000, "conditions": {"video-stalled": NOW - 30000}}
        self.assertEqual(self.report(sample, previous)["issue"], "video-stalled")

if __name__ == "__main__":
    unittest.main()
