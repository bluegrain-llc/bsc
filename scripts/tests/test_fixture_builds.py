"""Historical compilation shards must join into one complete, consistent fixture set."""
from pathlib import Path
import runpy
import shutil
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common
import release
from fixture_builds import collect, record


class HistoricalBuildTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.inputs = self.root / 'inputs'
        self.output = self.root / 'output'
        self.output.mkdir()
        self.key = self.root / 'test.p12'
        self.key.write_bytes(b'one fictional workflow key')
        self.baselines = [{'id': 'owner', 'fixtureSource': 'a' * 40},
                          {'id': 'same-source', 'fixtureSource': 'a' * 40},
                          {'id': 'shipped', 'fixtureSource': 'b' * 40}]
        for index, source in enumerate(['a' * 40, 'b' * 40]):
            folder = self.inputs / str(index)
            folder.mkdir(parents=True)
            (folder / (source + '.apk')).write_bytes(source.encode())
            record(folder, self.baselines, self.key, index, 2, {source: 32 + index})

    def collect(self):
        return collect(self.inputs, self.output, self.baselines, self.key, 2)

    def test_every_distinct_source_joins_once_with_original_bytes_and_codes(self):
        self.assertEqual({'a' * 40: 32, 'b' * 40: 33}, self.collect())
        self.assertEqual({'a' * 40 + '.apk', 'b' * 40 + '.apk'}, {p.name for p in self.output.iterdir()})
        self.assertEqual(('a' * 40).encode(), (self.output / ('a' * 40 + '.apk')).read_bytes())

    def test_missing_or_duplicate_shard_fails_before_copying(self):
        first = self.inputs / '0/previous.json'
        first.unlink()
        with self.assertRaisesRegex(ValueError, 'shards'):
            self.collect()
        common.write(first, common.read(self.inputs / '1/previous.json'))
        # Both duplicate records must have valid bytes so directory iteration
        # order cannot turn this into the separate missing-APK failure case.
        shutil.copyfile(self.inputs / '1' / ('b' * 40 + '.apk'),
                        self.inputs / '0' / ('b' * 40 + '.apk'))
        with self.assertRaises(ValueError):
            self.collect()
        self.assertEqual([], list(self.output.iterdir()))

    def test_foreign_key_or_changed_assignment_fails(self):
        path = self.inputs / '0/previous.json'
        original = common.read(path)
        for change in [dict(keySha256='0' * 64), dict(count=3), dict(index=1), dict(sources={}), dict(schema=2)]:
            with self.subTest(change=change):
                common.write(path, original | change)
                with self.assertRaises(ValueError):
                    self.collect()
        self.assertEqual([], list(self.output.iterdir()))

    def test_corrupt_missing_or_unexpected_apk_fails(self):
        apk = self.inputs / '0' / ('a' * 40 + '.apk')
        apk.write_bytes(b'altered')
        with self.assertRaisesRegex(ValueError, 'bytes'):
            self.collect()
        apk.unlink()
        with self.assertRaises(FileNotFoundError):
            self.collect()
        apk.write_bytes(('a' * 40).encode())
        (self.inputs / 'unexpected.apk').write_bytes(b'extra')
        with self.assertRaisesRegex(ValueError, 'inventory'):
            self.collect()

    def test_nonpositive_or_noninteger_version_codes_fail(self):
        path = self.inputs / '0/previous.json'
        original = common.read(path)
        for code in [0, -1, '32', True]:
            with self.subTest(code=code):
                common.write(path, original | {'sources': {'a' * 40: dict(sha256=common.digest(self.inputs / '0' / ('a' * 40 + '.apk')), versionCode=code)}})
                with self.assertRaisesRegex(ValueError, 'metadata'):
                    self.collect()

    def test_builder_record_cannot_drop_or_add_a_source(self):
        for codes in [{}, {'a' * 40: 32, 'b' * 40: 33}]:
            with self.assertRaisesRegex(ValueError, 'source shard'):
                record(self.inputs / '0', self.baselines, self.key, 0, 2, codes)

    def test_candidate_builder_rechecks_actual_apk_version_before_building(self):
        updater = SimpleNamespace(tools=lambda: ('adb', 'aapt', 'signer'),
                                  identity=lambda *args: SimpleNamespace(code=999))
        argv = ['fixture-build.py', '--output', str(self.root / 'candidate'), '--key-store', str(self.key),
                '--previous-fixtures', str(self.inputs), '--shard-count', '2']
        with patch.object(sys, 'argv', argv), patch.object(common, 'policy', return_value={'baselines': self.baselines}), \
                patch.object(common, 'module', return_value=updater), patch.object(common, 'run') as tools, \
                self.assertRaisesRegex(ValueError, 'APK version'):
            runpy.run_path(str(common.ROOT / 'scripts/ci/fixture-build.py'), run_name='__main__')
        tools.assert_not_called()

    def test_daemon_reuse_cannot_enter_candidate_or_join_builds(self):
        for mode in [[], ['--candidate-only'], ['--key-only']]:
            argv = ['fixture-build.py', '--reuse-gradle-daemon', '--output', str(self.root / 'invalid'), *mode]
            with self.subTest(mode=mode), patch.object(sys, 'argv', argv), patch('subprocess.run') as process, \
                    patch.object(common, 'run') as tools, patch('sys.stderr'), self.assertRaises(SystemExit):
                runpy.run_path(str(common.ROOT / 'scripts/ci/fixture-build.py'), run_name='__main__')
            tools.assert_not_called()
            process.assert_not_called()
            self.assertFalse((self.root / 'invalid').exists())

    def candidate_input(self):
        folder = self.root / 'prebuilt'
        folder.mkdir()
        for name in ['candidate.apk', 'test.apk']:
            (folder / name).write_bytes(('fictional ' + name).encode())
        shutil.copyfile(self.key, folder / 'test.p12')
        code = common.fixture_code(common.version()['versionCode'], [32, 33])
        common.write(folder / 'fixtures.json', dict(sources=[], baselineSha256BySource={},
            committedVersion=common.version(), fictionalCandidateCode=code,
            candidateSha256=common.digest(folder / 'candidate.apk'), testApkSha256=common.digest(folder / 'test.apk')))
        return folder, code

    def join(self, prebuilt, candidate_code):
        updater = SimpleNamespace(tools=lambda: ('adb', 'aapt', 'signer'), identity=lambda path, *args:
            SimpleNamespace(code=32 if path.stem == 'a' * 40 else 33 if path.stem == 'b' * 40 else candidate_code))
        argv = ['fixture-build.py', '--output', str(self.root / 'joined'), '--key-store', str(self.key),
                '--previous-fixtures', str(self.inputs), '--candidate-fixtures', str(prebuilt), '--shard-count', '2']
        with patch.object(sys, 'argv', argv), patch.object(common, 'policy', return_value={'baselines': self.baselines}), \
                patch.object(common, 'module', return_value=updater), patch.object(common, 'run') as tools, \
                patch.object(release, 'verify_upgrade_test_apk') as guard:
            runpy.run_path(str(common.ROOT / 'scripts/ci/fixture-build.py'), run_name='__main__')
        tools.assert_not_called()
        guard.assert_called_once_with(self.root / 'joined/test.apk')

    def test_join_checks_and_preserves_prebuilt_bytes_without_running_gradle(self):
        folder, code = self.candidate_input()
        self.join(folder, code)
        inventory = common.read(self.root / 'joined/fixtures.json')
        self.assertEqual(['a' * 40, 'b' * 40], inventory['sources'])
        self.assertCountEqual([32, 33], inventory['previousSourceCodes'])
        self.assertEqual(code, inventory['fictionalCandidateCode'])
        for name in ['candidate.apk', 'test.apk']:
            self.assertEqual((folder / name).read_bytes(), (self.root / 'joined' / name).read_bytes())

    def test_join_rejects_changed_bytes_keys_versions_and_foreign_inventory(self):
        folder, code = self.candidate_input()
        path = folder / 'fixtures.json'
        original = common.read(path)
        changes = [dict(candidateSha256='0' * 64), dict(testApkSha256='0' * 64),
                   dict(committedVersion={'versionCode': 1}), dict(fictionalCandidateCode=code + 1),
                   dict(sources=['foreign']), dict(baselineSha256BySource={'foreign': '0' * 64})]
        for change in changes:
            with self.subTest(change=change):
                common.write(path, original | change)
                with self.assertRaises(ValueError):
                    self.join(folder, code)
                shutil.rmtree(self.root / 'joined')
        common.write(path, original)
        with self.assertRaisesRegex(ValueError, 'APK version'):
            self.join(folder, code + 1)
        shutil.rmtree(self.root / 'joined')
        (folder / 'test.p12').write_bytes(b'foreign key')
        with self.assertRaisesRegex(ValueError, 'signing key'):
            self.join(folder, code)

    def test_candidate_only_uses_registered_floor_and_never_builds_historical_sources(self):
        script = common.ROOT / 'scripts/ci/fixture-build.py'
        project = self.root / 'project'
        guarded = project / 'app/src/androidTest/java/com/santacruz/modern/UpgradeStateTest.kt'
        guarded.parent.mkdir(parents=True)
        guarded.write_text('guarded fixture source')
        baselines = [b | {'versionCode': 60 + i} for i, b in enumerate(self.baselines)]
        def build(*args, **kwargs):
            for name in ['debug/app-debug.apk', 'androidTest/debug/app-debug-androidTest.apk']:
                apk = project / 'app/build/outputs/apk' / name
                apk.parent.mkdir(parents=True, exist_ok=True)
                apk.write_bytes(b'fictional built APK')
        updater = SimpleNamespace(tools=lambda: ('adb', 'aapt', 'signer'))
        argv = ['fixture-build.py', '--candidate-only', '--key-store', str(self.key), '--output', str(self.root / 'candidate')]
        with patch.object(sys, 'argv', argv), patch.object(common, 'ROOT', project), \
                patch.object(common, 'policy', return_value={'baselines': baselines}), \
                patch.object(common, 'module', return_value=updater), patch.object(common, 'run', side_effect=build) as run, \
                patch.object(release, 'verify_upgrade_test_apk'), patch('subprocess.run') as historical:
            runpy.run_path(str(script), run_name='__main__')
        historical.assert_not_called()
        self.assertEqual(1, run.call_count)
        inventory = common.read(self.root / 'candidate/fixtures.json')
        self.assertEqual(63, inventory['fictionalCandidateCode'])
        self.assertEqual([], inventory['sources'])
