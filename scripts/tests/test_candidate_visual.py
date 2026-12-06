"""Reject incomplete evidence and unsafe guest/candidate boundaries before publication."""
import importlib.util
from pathlib import Path
import re
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch

CI = Path(__file__).resolve().parents[1] / 'ci'
sys.path.insert(0, str(CI))
spec = importlib.util.spec_from_file_location('candidate_visual_tests', CI / 'candidate-visual.py')
visual = importlib.util.module_from_spec(spec)
spec.loader.exec_module(visual)


class CandidateVisualTest(unittest.TestCase):
    def test_physical_device_or_missing_network_isolation_is_rejected(self):
        rules = '-P OUTPUT ACCEPT\n-A OUTPUT ! -o lo -j REJECT'
        for serial, emulator, v4, v6 in [('owner-phone', '1', rules, rules), ('emulator-5582', '0', rules, rules),
                ('emulator-5582', '1', '', rules), ('emulator-5582', '1', rules, '')]:
            with self.subTest(serial=serial, emulator=emulator, v4=v4, v6=v6), self.assertRaises(ValueError):
                visual.guest_guard(serial, emulator, v4, v6)
        visual.guest_guard('emulator-5582', '1', rules, rules)
        visual.guest_guard('emulator-5582', '1', rules + ' --reject-with icmp-port-unreachable', rules + ' --reject-with icmp6-port-unreachable')

    def test_reject_rule_after_an_accept_cannot_prove_isolation(self):
        isolated = '-P OUTPUT ACCEPT\n-A OUTPUT ! -o lo -j REJECT'
        ineffective = '-P OUTPUT ACCEPT\n-A OUTPUT -j ACCEPT\n-A OUTPUT ! -o lo -j REJECT'
        for v4, v6 in [(ineffective, isolated), (isolated, ineffective)]:
            with self.subTest(v4=v4, v6=v6), self.assertRaisesRegex(ValueError, 'isolation'):
                visual.guest_guard('emulator-5582', '1', v4, v6)

    def test_capture_manifest_requires_all43_states(self):
        self.assertEqual(43, len(visual.expected_images(visual.read(visual.CASES))))
        with tempfile.TemporaryDirectory() as directory, self.assertRaisesRegex(ValueError, 'Incomplete'):
            visual.collect(Path(directory), visual.read(visual.CASES))

    def test_wrong_viewport_and_unexpected_capture_are_rejected(self):
        cases = dict(language='es-DO', variants={'tablet': dict(pixels=[1600, 2560], fontScale=1)},
            cases=['login'], enlargedCases=[])
        with tempfile.TemporaryDirectory() as directory:
            folder = Path(directory); (folder / 'tablet').mkdir()
            image = folder / 'tablet/login.png'
            image.write_bytes(b'\x89PNG\r\n\x1a\n' + b'\0' * 8 + struct.pack('>II', 1120, 2560))
            with self.assertRaisesRegex(ValueError, 'viewport'): visual.collect(folder, cases)
            (folder / 'unexpected.png').write_bytes(image.read_bytes())
            with self.assertRaisesRegex(ValueError, 'unexpected'): visual.collect(folder, cases)

    def test_login_window_geometry_retains_device_viewport_and_rejects_wrong_height(self):
        cases = visual.read(visual.CASES)
        images = visual.expected_images(cases)
        self.assertEqual([780, 1640], images['phone-light/login.png']['pixels'])
        self.assertEqual([390, 820], images['phone-light/login.png']['dp'])
        self.assertEqual([780, 1688], images['phone-light/login.png']['viewportPixels'])
        self.assertEqual([640, 1232], images['narrow-large/login-actions.png']['pixels'])
        self.assertEqual([1600, 2512], images['tablet/login.png']['pixels'])
        self.assertEqual([780, 1688], images['phone-light/home.png']['pixels'])
        # The declared window geometry is exact, not a relaxed height tolerance.
        cases = dict(cases, variants={'phone-light': cases['variants']['phone-light']},
            cases=['login'], enlargedCases=[])
        with tempfile.TemporaryDirectory() as directory:
            folder = Path(directory); (folder / 'phone-light').mkdir()
            image = folder / 'phone-light/login.png'
            for height in [1640, 1688, 1639]:
                image.write_bytes(b'\x89PNG\r\n\x1a\n' + b'\0' * 8 + struct.pack('>II', 780, height))
                if height == 1640:
                    self.assertEqual([780, 1640], visual.collect(folder, cases)[0]['pixels'])
                else:
                    with self.assertRaisesRegex(ValueError, 'viewport'): visual.collect(folder, cases)

    def test_stale_source_stops_before_any_guest_or_signing_call(self):
        with patch.object(visual.archive, 'verify_bundle', return_value={'sourceSha': 'old'}), \
                patch.object(visual, 'run', return_value='new\n') as command, \
                self.assertRaisesRegex(ValueError, 'Stale'):
            visual.capture(Path('archive'), '0' * 64, Path('harness'), 'emulator-5582', Path('output'))
        self.assertEqual([['git', 'rev-parse', 'HEAD']], [call.args[0] for call in command.call_args_list])

    def test_guarded_runner_allowlist_matches_capture_manifest(self):
        runner = (visual.ROOT / 'app/src/androidTest/java/com/santacruz/modern/VisualCandidateRunner.kt').read_text()
        registered = re.findall(r'"com\.santacruz\.modern\.([A-Za-z0-9]+#[A-Za-z0-9]+)"', runner)
        self.assertEqual(sorted(visual.read(visual.CASES)['methods']), sorted(registered))
        self.assertLess(runner.index('requireVisualCandidate()'), runner.index('super.onStart()'))


if __name__ == '__main__': unittest.main()
