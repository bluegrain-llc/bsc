"""Reusable negative APKs retain each real rejection input and the exact candidate."""
from pathlib import Path
import json
import os
import shutil
import runpy
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common
import upgrade_rejections as rejections


class UpgradeRejectionTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.folder = Path(temporary.name)
        self.candidate = self.folder / 'candidate.apk'
        with zipfile.ZipFile(self.candidate, 'w') as archive:
            archive.writestr('AndroidManifest.xml', b'fictional manifest')
            archive.writestr('classes.dex', b'unchanged app payload')
            archive.writestr('assets/bank-integration.json', json.dumps(rejections.FICTIONAL))
            archive.writestr('META-INF/OLD.SF', b'replaced signature')
        self.output = self.folder / 'prepared'
        self.commands = []

        def run(command, **kwargs):
            command = list(map(str, command))
            self.commands.append(command)
            if Path(command[0]).name == 'zipalign':
                shutil.copyfile(command[-2], command[-1])
            elif Path(command[0]).name == 'apksigner':
                shutil.copyfile(command[-1], command[command.index('--out') + 1])

        with patch.object(rejections, 'run', side_effect=run), patch.dict(os.environ, JAVA_HOME='/fictional/jdk'):
            rejections.prepare(self.candidate, self.output, self.folder / 'test.p12', {})

    def test_variants_preserve_the_app_and_only_change_the_expected_assets(self):
        prepared = rejections.load(self.candidate, self.output)
        self.assertEqual({name for name, _ in rejections.VARIANTS}, set(prepared))
        for mode, apk in prepared.items():
            with zipfile.ZipFile(apk) as archive:
                names = set(archive.namelist())
                self.assertEqual(b'unchanged app payload', archive.read('classes.dex'))
                self.assertFalse(any(name.startswith('META-INF/') for name in names))
                if mode in ['missing', 'legacy']:
                    self.assertNotIn('assets/bank-integration.json', names)
                else:
                    self.assertEqual(rejections.FICTIONAL if mode == 'signer' else
                        rejections.FICTIONAL | {'appId': 'different-fictional-app'},
                        json.loads(archive.read('assets/bank-integration.json')))
                self.assertEqual(mode == 'legacy', 'assets/client-config.json' in names)

    def test_prepare_signs_four_variants_once_and_load_never_runs_tools(self):
        self.assertEqual(1, sum(Path(c[0]).name == 'keytool' for c in self.commands))
        self.assertEqual(4, sum(Path(c[0]).name == 'zipalign' for c in self.commands))
        signs = [c for c in self.commands if Path(c[0]).name == 'apksigner']
        self.assertEqual(4, len(signs))
        for (mode, _), command in zip(rejections.VARIANTS, signs):
            self.assertEqual('other.p12' if mode == 'signer' else 'test.p12',
                             Path(command[command.index('--ks') + 1]).name)
        with patch.object(rejections, 'run') as tool:
            rejections.load(self.candidate, self.output)
            rejections.load(self.candidate, self.output)
        tool.assert_not_called()

    def test_different_candidate_or_changed_variant_is_rejected(self):
        original = self.candidate.read_bytes()
        self.candidate.write_bytes(original + b'different candidate')
        with self.assertRaisesRegex(ValueError, 'candidate'):
            rejections.load(self.candidate, self.output)
        self.candidate.write_bytes(original)
        (self.output / 'missing.apk').write_bytes(b'changed')
        with self.assertRaisesRegex(ValueError, 'checksum'):
            rejections.load(self.candidate, self.output)

    def test_missing_or_unexpected_variants_are_rejected(self):
        original = common.read(self.output / 'manifest.json')
        for assets in [{}, original['assets'] | {'../outside.apk': '0' * 64}]:
            common.write(self.output / 'manifest.json', original | {'assets': assets})
            with self.assertRaisesRegex(ValueError, 'variants'):
                rejections.load(self.candidate, self.output)

    def test_missing_prepared_apk_fails(self):
        (self.output / 'signer.apk').unlink()
        with self.assertRaises(FileNotFoundError):
            rejections.load(self.candidate, self.output)

    def test_prebuilt_upgrade_still_checks_all_seven_rejections_without_a_signing_key(self):
        updater = common.module('rejection_test_updater', 'scripts/update-app.py')
        baseline = self.folder / 'baseline.apk'
        baseline.write_bytes(b'previous fixture')
        test_apk = self.folder / 'test.apk'
        test_apk.write_bytes(b'guarded test')
        report = self.folder / 'report.json'
        old = updater.Apk(updater.PACKAGE, 1, '1.0.0', frozenset({'fixture-cert'}), rejections.FICTIONAL)
        candidate = updater.Apk(updater.PACKAGE, 2, '1.0.1', old.certificates, old.configuration)
        commands = []

        def run(command, **kwargs):
            command = list(map(str, command))
            commands.append(command)
            if 'ro.kernel.qemu' in command:
                return '1'
            if 'ro.build.version.sdk' in command:
                return '35'
            if '--print-certs' in command:
                return 'Signer #1 certificate SHA-256 digest: fixture-cert'
            if 'instrument' in command:
                return 'OK (1 test)'
            return ''

        reasons = [reason for _, reason in rejections.VARIANTS] + ['version', 'version']
        results = [subprocess.CompletedProcess([], 1, '', reason) for reason in reasons[:4]]
        results += [subprocess.CompletedProcess([], 0, 'Success', '')]
        results += [subprocess.CompletedProcess([], 1, '', reason) for reason in reasons[4:]]
        argv = ['test-upgrade.py', '--mode', 'fixture', '--serial', 'emulator-5590', '--baseline-apk', str(baseline),
                '--candidate-apk', str(self.candidate), '--test-apk', str(test_apk), '--baseline-id', 'previous',
                '--token-phase', 'PROOF', '--report', str(report), '--rejection-apks', str(self.output)]
        with patch.object(sys, 'argv', argv), patch.object(common, 'module', return_value=updater), \
                patch.object(common, 'policy', return_value={'baselines': [{'id': 'previous'}]}), \
                patch.object(common, 'run', side_effect=run), patch.object(updater, 'identity', side_effect=[old, candidate]), \
                patch.object(updater, 'uid', return_value='10001'), patch('subprocess.run', side_effect=results) as guard, \
                patch.object(rejections, 'prepare') as prepare:
            runpy.run_path(str(common.ROOT / 'scripts/test-upgrade.py'), run_name='__main__')
        prepare.assert_not_called()
        self.assertEqual(7, guard.call_count)
        self.assertEqual(9, sum('instrument' in command for command in commands))
        evidence = common.read(report)
        self.assertEqual(common.EXPECTED_REJECTIONS, evidence['rejections'])
        self.assertTrue(evidence['uidPreserved'])


class UpgradeReplacementDiagnosticsTest(unittest.TestCase):
    def setUp(self):
        self.replace = common.module('upgrade_diagnostics_test', 'scripts/test-upgrade.py').replace_candidate

    def test_fictional_failure_retains_bounded_output_without_retry(self):
        result = subprocess.CompletedProcess([], 1, 'x' * 9000, 'fixture rejection reason')
        with patch('subprocess.run', return_value=result) as command:
            with self.assertRaises(RuntimeError) as failure:
                self.replace(['python', 'update-app.py'], fictional=True)
        command.assert_called_once()
        self.assertIn('fixture rejection reason', str(failure.exception))
        self.assertLess(len(str(failure.exception)), 8100)

    def test_release_failure_withholds_captured_output(self):
        result = subprocess.CompletedProcess([], 1, 'private stdout', 'private stderr')
        with patch('subprocess.run', return_value=result):
            with self.assertRaises(RuntimeError) as failure:
                self.replace(['python', 'update-app.py'], fictional=False)
        self.assertNotIn('private stdout', str(failure.exception))
        self.assertNotIn('private stderr', str(failure.exception))
        self.assertIn('Private output withheld', str(failure.exception))

    def test_successful_replacement_runs_once(self):
        with patch('subprocess.run', return_value=subprocess.CompletedProcess([], 0, 'Success', '')) as command:
            self.replace(['python', 'update-app.py'], fictional=True)
        command.assert_called_once()
