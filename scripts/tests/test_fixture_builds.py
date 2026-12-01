"""Historical compilation shards must join into one complete, consistent fixture set."""
from pathlib import Path
import runpy
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common
import release
from fixture_builds import collect, record
from fixture_selection import sources, partition


class HistoricalBuildTest(unittest.TestCase):
    def test_one_builder_per_distinct_source_tracks_registry_changes(self):
        baselines = common.policy()['baselines']
        for selected in [baselines, baselines[:-1], list(reversed(baselines)),
                         baselines + [dict(id='another', fixtureSource='f' * 40)]]:
            required = list(sources(selected))
            assignments = [partition(required, i, len(required)) for i in range(len(required))]
            self.assertEqual([[source] for source in required], assignments)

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
