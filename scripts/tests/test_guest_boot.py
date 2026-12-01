import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import guest_boot


class GuestBootTest(unittest.TestCase):
    def setUp(self):
        self.elapsed = 0
        self.guest = Mock()
        self.guest.poll.return_value = None
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.folder = Path(self.temp.name)
        (self.folder / 'emulator.log').write_text('guest startup diagnostics')
        self.clock = patch.object(guest_boot.time, 'monotonic', side_effect=lambda: self.elapsed)
        self.sleep = patch.object(guest_boot.time, 'sleep', side_effect=self.advance)
        self.clock.start(); self.sleep.start()
        self.addCleanup(self.clock.stop); self.addCleanup(self.sleep.stop)

    def advance(self, seconds):
        self.elapsed += seconds

    def wait(self, timeout=300):
        guest_boot.wait_for_boot(Path('/sdk/adb'), 'emulator-5590', self.guest, self.folder, timeout)

    def test_slow_probe_recovers_within_original_boot_deadline(self):
        calls = []
        def probe(command, **kwargs):
            calls.append((command, kwargs['timeout']))
            if len(calls) == 1:
                self.advance(kwargs['timeout'])
                raise subprocess.TimeoutExpired(command, kwargs['timeout'])
            return SimpleNamespace(returncode=0, stdout='1\n')
        with patch.object(guest_boot.subprocess, 'run', side_effect=probe):
            self.wait()
        self.assertEqual(17, self.elapsed)
        self.assertEqual(2, len(calls))
        self.assertEqual(['/sdk/adb', '-s', 'emulator-5590', 'shell', 'getprop', 'sys.boot_completed'], calls[0][0])

    def test_hanging_probes_cannot_extend_overall_deadline(self):
        timeouts = []
        def hang(command, **kwargs):
            timeouts.append(kwargs['timeout'])
            self.advance(kwargs['timeout'])
            raise subprocess.TimeoutExpired(command, kwargs['timeout'])
        with patch.object(guest_boot.subprocess, 'run', side_effect=hang):
            with self.assertRaisesRegex(RuntimeError, 'boot timed out'):
                self.wait(timeout=20)
        self.assertEqual([15, 3], timeouts)
        self.assertEqual(20, self.elapsed)

    def test_offline_or_incomplete_probe_is_not_boot_success(self):
        outcomes = [SimpleNamespace(returncode=1, stdout='1'), SimpleNamespace(returncode=0, stdout='0'),
                    SimpleNamespace(returncode=0, stdout='1')]
        with patch.object(guest_boot.subprocess, 'run', side_effect=outcomes) as run:
            self.wait()
        self.assertEqual(3, run.call_count)
        self.assertEqual(4, self.elapsed)

    def test_dead_guest_fails_immediately_with_startup_diagnostics(self):
        self.guest.poll.return_value = 1
        with patch.object(guest_boot.subprocess, 'run') as run:
            with self.assertRaisesRegex(RuntimeError, 'exited during boot.*') as error:
                self.wait()
        self.assertIn('guest startup diagnostics', str(error.exception))
        run.assert_not_called()
        self.assertEqual(0, self.elapsed)
