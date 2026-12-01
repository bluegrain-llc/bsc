"""Shared debug artifacts must match the source and remain unconfigured."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common
import debug_apks


class SharedDebugApkTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.folder = Path(temporary.name)
        for name in debug_apks.APKS:
            apk = self.folder / name
            apk.parent.mkdir(parents=True, exist_ok=True)
            with zipfile.ZipFile(apk, 'w') as archive:
                archive.writestr('AndroidManifest.xml', b'fictional manifest')
        debug_apks.record(self.folder, 'a' * 40)

    def test_exact_apks_and_source_pass(self):
        debug_apks.verify(self.folder, 'a' * 40)

    def test_wrong_source_and_altered_apk_fail(self):
        with self.assertRaises(ValueError):
            debug_apks.verify(self.folder, 'b' * 40)
        with (self.folder / debug_apks.APKS[0]).open('ab') as apk:
            apk.write(b'altered')
        with self.assertRaises(ValueError):
            debug_apks.verify(self.folder, 'a' * 40)

    def test_missing_apk_and_missing_manifest_entry_fail(self):
        manifest = self.folder / 'ci-debug-apks.json'
        common.write(manifest, common.read(manifest) | {'assets': {}})
        with self.assertRaises(ValueError):
            debug_apks.verify(self.folder, 'a' * 40)
        (self.folder / debug_apks.APKS[1]).unlink()
        with self.assertRaises(FileNotFoundError):
            debug_apks.verify(self.folder, 'a' * 40)

    def test_either_apk_rejects_current_or_legacy_configuration(self):
        for name in debug_apks.APKS:
            for asset in ['assets/bank-integration.json', 'assets/client-config.json']:
                with self.subTest(apk=name, asset=asset):
                    original = (self.folder / name).read_bytes()
                    with zipfile.ZipFile(self.folder / name, 'a') as archive:
                        archive.writestr(asset, '{}')
                    with self.assertRaisesRegex(ValueError, 'unconfigured'):
                        debug_apks.record(self.folder, 'a' * 40)
                    (self.folder / name).write_bytes(original)

    def test_emulator_profile_requires_native_app_and_binds_manifest(self):
        with self.assertRaisesRegex(ValueError, 'native libraries'):
            debug_apks.record(self.folder, 'a' * 40, 'x86_64')
        with zipfile.ZipFile(self.folder / debug_apks.APKS[0], 'a') as archive:
            archive.writestr('lib/x86_64/libfixture.so', b'fictional native code')
        debug_apks.record(self.folder, 'a' * 40, 'x86_64')
        debug_apks.verify(self.folder, 'a' * 40, 'x86_64')
        with self.assertRaises(ValueError):
            debug_apks.verify(self.folder, 'a' * 40)
        debug_apks.record(self.folder, 'a' * 40)
        with self.assertRaises(ValueError):
            debug_apks.verify(self.folder, 'a' * 40, 'x86_64')

    def test_emulator_profile_rejects_other_abis_in_either_apk(self):
        with zipfile.ZipFile(self.folder / debug_apks.APKS[0], 'a') as archive:
            archive.writestr('lib/x86_64/libfixture.so', b'fictional native code')
        for name in debug_apks.APKS:
            with self.subTest(apk=name):
                original = (self.folder / name).read_bytes()
                with zipfile.ZipFile(self.folder / name, 'a') as archive:
                    archive.writestr('lib/arm64-v8a/libfixture.so', b'fictional native code')
                with self.assertRaisesRegex(ValueError, 'native libraries'):
                    debug_apks.record(self.folder, 'a' * 40, 'x86_64')
                (self.folder / name).write_bytes(original)


class SplitLocalCheckTest(unittest.TestCase):
    def commands(self, args, configured=False):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            shim = folder / 'python3'
            shim.write_text('#!/bin/sh\nprintf "%s\\n" "$*" >> "$CI_CHECK_COMMAND_LOG"\n')
            shim.chmod(0o700)
            log = folder / 'commands.txt'
            env = {name: value for name, value in os.environ.items() if not name.startswith('BSC_')}
            env.update(PATH=str(folder) + os.pathsep + env['PATH'], CI_CHECK_COMMAND_LOG=str(log))
            if configured:
                env['BSC_BANK_INTEGRATION_CONFIG'] = '/fictional/config.json'
            result = subprocess.run(['bash', str(common.ROOT / 'scripts/ci/checks.sh'), *args], env=env, capture_output=True, text=True)
            return result.returncode, log.read_text().splitlines() if log.exists() else []

    def test_default_local_checks_still_assemble_both_debug_apks(self):
        code, commands = self.commands([])
        self.assertEqual(0, code)
        gradle = next(c for c in commands if c.startswith('scripts/ci/gradle.py'))
        self.assertIn(':app:assembleDebug :app:assembleDebugAndroidTest', gradle)

    def test_split_checks_keep_tests_lint_packaging_and_base_forwarding(self):
        code, commands = self.commands(['--skip-debug-assembly', '--base', 'a' * 40])
        self.assertEqual(0, code)
        gradle = next(c for c in commands if c.startswith('scripts/ci/gradle.py'))
        self.assertNotIn(':app:assembleDebug', gradle)
        for task in [':app:testDebugUnitTest', ':app:lintRelease', ':app:assembleRelease', ':app:bundleRelease']:
            self.assertIn(task, gradle)
        for checker in ['check-feature-specs.py', 'ci/check-version.py']:
            self.assertTrue(any(f'scripts/{checker} --base ' + 'a' * 40 in c for c in commands))
        self.assertIn('scripts/check-play-release.py', commands)
        self.assertFalse(any('--skip-debug-assembly' in c for c in commands))

    def test_configured_build_still_fails_before_any_check(self):
        code, commands = self.commands(['--skip-debug-assembly'], configured=True)
        self.assertNotEqual(0, code)
        self.assertEqual([], commands)

    def test_hosted_android_checks_skip_only_the_independent_static_job(self):
        code, commands = self.commands(['--skip-debug-assembly', '--skip-static-checks'])
        self.assertEqual(0, code)
        self.assertEqual(2, len(commands))
        self.assertTrue(commands[0].startswith('scripts/ci/gradle.py'))
        for task in [':app:testDebugUnitTest', ':app:lintRelease', ':app:assembleRelease', ':app:bundleRelease']:
            self.assertIn(task, commands[0])
        self.assertEqual('scripts/check-play-release.py', commands[1])

    def test_static_skip_flag_does_not_remove_local_debug_assembly(self):
        code, commands = self.commands(['--skip-static-checks'])
        self.assertEqual(0, code)
        self.assertIn(':app:assembleDebug :app:assembleDebugAndroidTest', commands[0])
