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

    def start(self, wait, *, timeout=300, wipe_data=True):
        self.processes = [Mock(), Mock()]
        with patch.object(guest_boot.subprocess, 'Popen', side_effect=self.processes) as launch, \
                patch.object(guest_boot, 'wait_for_boot', side_effect=wait) as boot, \
                patch.object(guest_boot, 'stop_failed_boot') as stop:
            result = guest_boot.start_guest(['emulator', '-no-snapshot'], '/sdk/adb', 'emulator-5590',
                                            self.folder, {'FICTIONAL': '1'}, timeout, wipe_data=wipe_data)
        return result, launch, boot, stop

    def test_healthy_boot_returns_once_without_restarting(self):
        result, launch, boot, stop = self.start([None])
        self.assertIs(result, self.processes[0])
        self.assertEqual(1, launch.call_count)
        self.assertIn('-wipe-data', launch.call_args.args[0])
        self.assertEqual(120, boot.call_args.args[-1])
        stop.assert_not_called()

    def test_snapshot_restore_preserves_clean_disk_and_failed_boot_retries_wiped(self):
        result, launch, boot, stop = self.start([guest_boot.BootError('restore stalled'), None], wipe_data=False)
        self.assertIs(result, self.processes[1])
        self.assertNotIn('-wipe-data', launch.call_args_list[0].args[0])
        self.assertIn('-wipe-data', launch.call_args_list[1].args[0])
        stop.assert_called_once_with('/sdk/adb', 'emulator-5590', self.processes[0])

    def test_only_failed_preinstallation_boot_is_restarted_and_deadline_is_shared(self):
        calls = 0
        def boot(*args):
            nonlocal calls
            calls += 1
            if calls == 1:
                self.advance(args[-1])
                raise guest_boot.BootError('fictional first boot stalled')
        result, launch, waits, stop = self.start(boot)
        self.assertIs(result, self.processes[1])
        self.assertEqual(2, launch.call_count)
        self.assertTrue(all('-wipe-data' in call.args[0] for call in launch.call_args_list))
        self.assertEqual([120, 180], [call.args[-1] for call in waits.call_args_list])
        stop.assert_called_once_with('/sdk/adb', 'emulator-5590', self.processes[0])
        self.assertTrue((self.folder / 'emulator-attempt-1.log').exists())

    def test_second_boot_failure_is_terminal_and_both_processes_are_stopped(self):
        processes = [Mock(), Mock()]
        with patch.object(guest_boot.subprocess, 'Popen', side_effect=processes) as launch, \
                patch.object(guest_boot, 'wait_for_boot', side_effect=guest_boot.BootError('failed')), \
                patch.object(guest_boot, 'stop_failed_boot') as stop:
            with self.assertRaises(guest_boot.BootError):
                guest_boot.start_guest(['emulator'], '/sdk/adb', 'emulator-5590', self.folder, {})
        self.assertEqual(2, launch.call_count)
        self.assertEqual(processes, [call.args[2] for call in stop.call_args_list])

    def test_unexpected_startup_error_is_cleaned_up_without_retry(self):
        with patch.object(guest_boot.subprocess, 'Popen', return_value=self.guest) as launch, \
                patch.object(guest_boot, 'wait_for_boot', side_effect=ValueError('unexpected')), \
                patch.object(guest_boot, 'stop_failed_boot') as stop:
            with self.assertRaisesRegex(ValueError, 'unexpected'):
                guest_boot.start_guest(['emulator'], '/sdk/adb', 'emulator-5590', self.folder, {})
        launch.assert_called_once()
        stop.assert_called_once()

    def test_failed_transport_cleanup_prevents_another_process(self):
        with patch.object(guest_boot.subprocess, 'Popen', return_value=self.guest) as launch, \
                patch.object(guest_boot, 'wait_for_boot', side_effect=guest_boot.BootError('failed')), \
                patch.object(guest_boot, 'stop_failed_boot', side_effect=RuntimeError('transport remains')):
            with self.assertRaisesRegex(RuntimeError, 'transport remains'):
                guest_boot.start_guest(['emulator'], '/sdk/adb', 'emulator-5590', self.folder, {})
        launch.assert_called_once()

    def test_expired_overall_deadline_prevents_second_launch(self):
        def expire(*args):
            self.advance(300)
            raise guest_boot.BootError('failed')
        with patch.object(guest_boot.subprocess, 'Popen', return_value=self.guest) as launch, \
                patch.object(guest_boot, 'wait_for_boot', side_effect=expire), \
                patch.object(guest_boot, 'stop_failed_boot'):
            with self.assertRaises(guest_boot.BootError):
                guest_boot.start_guest(['emulator'], '/sdk/adb', 'emulator-5590', self.folder, {})
        launch.assert_called_once()

    def test_cleanup_waits_for_failed_guest_and_transport_to_disappear(self):
        outcomes = [SimpleNamespace(stdout=''), SimpleNamespace(stdout='emulator-5590 offline'), SimpleNamespace(stdout='')]
        with patch.object(guest_boot.subprocess, 'run', side_effect=outcomes) as run:
            guest_boot.stop_failed_boot('/sdk/adb', 'emulator-5590', self.guest)
        self.guest.wait.assert_called_once_with(timeout=10)
        self.assertEqual(3, run.call_count)
        self.assertEqual(0.5, self.elapsed)
