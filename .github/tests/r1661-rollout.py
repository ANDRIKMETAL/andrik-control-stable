"""Offline guards for a real deployment. No service manager or external network."""
import importlib.util
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch, Mock

ROOT = Path(__file__).resolve().parents[2]


def module(path):
    spec = importlib.util.spec_from_file_location('fixture', ROOT / path)
    result = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(result)
    return result


radio = module('ops/radio/apply-r1661.py')
watch = module('radio247/watch-r1532/watch.py')
MIX = {'mp3': 3, 'clips': 1}
EXPECTED = MIX, 830


def status(t=0, updated=False, eof=False):
    return dict(ok=True, version='R1646-MP3-CACHE' + ('+R1661-CONTINUITY' if updated else ''),
                current=dict(type='track', title='A', startedAt='2026-12-18T06:55:00Z', duration=206),
                next=dict(type='track', title='B'), committedNextTitle='B',
                upcomingR943=[dict(type='track', title='B')], producerRunning=not eof,
                publisherRunning=True, transportHealthy=True, rtmpsExpectedConnectionsR792=2,
                rtmpsEstablishedConnectionsR792=2, safeRestartBackupHoldActiveR1287=False,
                youtubeDualIngestEnabled=True, youtubeBackupIngestArmed=True,
                streamProfileR819=dict(video=dict(width=1920, height=1080, fps=25, bitrate='6000k', gopFrames=50),
                                       audio=dict(bitrate='160k', sampleRate=44100, channels=2)),
                videoOutputWatchdogR1422=dict(encodedFrames=120+t*25, encodedGapMs=50),
                runtimeMetricsR1160K=dict(rotationControlR1640=dict(active=MIX, desired=MIX),
                                          musicClipR1480=dict(advanceMs=830),
                                          nodePid=200 if updated else 100, publisherPid=123,
                                          producerPid=0 if eof else 999, audioBytesSubmitted=t*176400,
                                          actualVideoFramesSubmitted=t*25))


class Release(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        folder = Path(tmp.name)
        env = patch.multiple(radio, SOURCE=folder/'server.mjs', BACKUPS=folder/'backups',
                             SYNC=folder/'sync', MIX=folder/'mix', LIVE=radio.sha(b'old'),
                             TARGET=radio.sha(b'new'), log=Mock(), restart=Mock(), time=Mock())
        env.start()
        self.addCleanup(env.stop)
        self.old = b'old'
        self.new = b'new'
        radio.SOURCE.write_bytes(self.old)
        radio.SOURCE.chmod(0o640)
        self.metadata = radio.SOURCE.stat()
        radio.time.time.return_value = 1797577107.0
        radio.time.strftime.return_value = 'fixture'
        self.clock = 0
        radio.time.monotonic.side_effect = lambda: self.clock
        def advance(seconds):
            self.clock += seconds
        radio.time.sleep.side_effect = advance
        radio.SYNC.write_text('830\n')
        radio.MIX.write_text('{"mp3":3,"clips":1}')

    def test_patch_rejects_missing_overlapping_and_ambiguous_context(self):
        self.assertEqual(radio.patch('A\nB\nC', [('A', 'a'), ('C', 'c')]), 'a\nB\nc')
        for change in [[('D', 'b')], [('A', 'b')], [('AB', 'X'), ('BC', 'Y')]]:
            with self.assertRaises(RuntimeError):
                radio.patch('ABCA', change)

    def test_backup_round_trip_and_success(self):
        with patch.object(radio.shutil, 'disk_usage', return_value=Mock(free=10**10)):
            backup = radio.backup(self.old)
        with patch.object(radio, 'verified', return_value=status(updated=True)):
            radio.install(self.old, self.new, self.metadata, EXPECTED, status(eof=True))
        self.assertEqual(backup.read_bytes(), self.old)
        self.assertEqual(radio.SOURCE.read_bytes(), self.new)
        self.assertEqual(radio.SOURCE.stat().st_mode, self.metadata.st_mode)
        radio.restart.assert_called_once()

    def test_bad_output_restores_original_and_verifies_old_player(self):
        with patch.object(radio, 'verified', side_effect=[RuntimeError('lost backup lane'), status()]) as check:
            with self.assertRaisesRegex(RuntimeError, 'lost backup lane'):
                radio.install(self.old, self.new, self.metadata, EXPECTED, status(eof=True))
        self.assertEqual(radio.SOURCE.read_bytes(), self.old)
        self.assertEqual(radio.SOURCE.stat().st_mode, self.metadata.st_mode)
        self.assertEqual(radio.restart.call_count, 2)
        check.assert_called_with(EXPECTED, False)

    def test_failed_service_restart_rolls_back(self):
        radio.restart.side_effect = [OSError('start failed'), None]
        with patch.object(radio, 'verified', return_value=status()):
            with self.assertRaises(OSError):
                radio.install(self.old, self.new, self.metadata, EXPECTED, status(eof=True))
        self.assertEqual(radio.SOURCE.read_bytes(), self.old)
        self.assertEqual(radio.restart.call_count, 2)

    def test_source_race_never_replaces_operator_edit(self):
        radio.SOURCE.write_bytes(b'other')
        with self.assertRaisesRegex(RuntimeError, 'Concurrent edit'):
            radio.install(self.old, self.new, self.metadata, EXPECTED, status(eof=True))
        self.assertEqual(radio.SOURCE.read_bytes(), b'other')
        radio.restart.assert_not_called()

    def test_wait_for_confirmed_mp3_end(self):
        samples = [status(eof=True), status(1), status(2), status(3, eof=True)]
        with patch.object(radio, 'remaining', return_value=2.2), patch.object(radio, 'status', side_effect=samples):
            self.assertEqual(radio.wait_boundary(EXPECTED, 100), samples[-1])
        for change in [dict(next=dict(type='clip')), dict(hostMicR1396=dict(armed=True)),
                       dict(hostAvR1397=dict(running=True)), dict(hostModeR1319=True),
                       dict(clipActive=True), dict(clipCpuGuardR1528=dict(encoding=True)),
                       dict(lastManualQueueMoveR943={'at': 1}), dict(tiktokRunningR1303=True),
                       dict(committedNextTitle='C'), dict(upcomingR943=[])]:
            self.assertFalse(radio.safe_transition({**status(), **change}))
        with patch.object(radio, 'status', return_value=status()):
            with self.assertRaisesRegex(RuntimeError, 'No safe MP3 boundary'):
                radio.wait_boundary(EXPECTED, 100, limit=4)
        radio.restart.assert_not_called()

    def test_health_checks_both_lanes_video_audio_sync_quality_and_pid(self):
        with patch.object(radio, 'status', side_effect=[status(t, updated=True) for t in range(0, 60, 2)]):
            radio.verified(EXPECTED, True, 100, timeout=100)
        bad = status(1, updated=True)
        for key, value in [('rtmpsEstablishedConnectionsR792', 1), ('transportHealthy', False),
                           ('publisherRunning', False), ('youtubeBackupIngestArmed', False),
                           ('safeRestartBackupHoldActiveR1287', True)]:
            self.assertFalse(radio.healthy({**bad, key:value}, EXPECTED, True))
        self.assertFalse(radio.healthy(bad, (MIX, 900), True))
        bad['streamProfileR819']['video']['fps'] = 24
        self.assertFalse(radio.healthy(bad, EXPECTED, True))
        with patch.object(radio, 'status', return_value=status(1, updated=True)):
            with self.assertRaisesRegex(RuntimeError, 'timed out'):
                radio.verified(EXPECTED, True, 100, timeout=25)
        for field in ('audioBytesSubmitted', 'actualVideoFramesSubmitted', 'encodedFrames'):
            samples = [status(t, updated=True) for t in range(0, 60, 2)]
            for s in samples:
                owner = 'videoOutputWatchdogR1422' if field == 'encodedFrames' else 'runtimeMetricsR1160K'
                s[owner][field] = 123
            with patch.object(radio, 'status', side_effect=samples):
                with self.assertRaisesRegex(RuntimeError, 'timed out'):
                    radio.verified(EXPECTED, True, 100, timeout=25)

    def test_observed_event_and_genuine_failure_still_alert(self):
        now = watch.millis('2026-12-18T06:59:00Z')
        at = '2026-12-18T06:58:27.034Z'
        with patch.object(watch, 'audio_probe', return_value=({'state':'healthy'}, {})):
            for event in [dict(lastClipGuardRecovery={'at':at, 'next':''}),
                          dict(lastInsertRecoveryAt=at),
                          dict(diagnosticsR802={'events':[dict(event='r1488-clip-mp3-failed', at=at)]})]:
                report, _ = watch.classify('active', {**status(), **event}, {}, now)
                self.assertEqual(report['issue'], 'clip-handoff')
                self.assertEqual(report['incidentAt'], watch.millis(at))
            safe = dict(event='r1661-queue-continuation', at=at, nextType='clip')
            report, _ = watch.classify('active', {**status(), 'diagnosticsR802':{'events':[safe]}}, {}, now)
            self.assertIsNone(report['issue'])


if __name__ == '__main__':
    unittest.main()
