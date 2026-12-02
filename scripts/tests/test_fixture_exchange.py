"""Direct downloads must preserve the complete producer and upgrade evidence."""
from copy import deepcopy
from pathlib import Path
import shutil
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common
import fixture_exchange as exchange
from fixture_builds import record
from fixture_selection import partition, sources


class FixtureExchangeTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.baselines = [dict(id=f'baseline-{i}', fixtureSource=f'{i:040x}') for i in range(15)]
        self.previous = self.root / 'previous'
        self.indexes = self.root / 'indexes'
        self.candidate = self.root / 'candidate'
        self.candidate.mkdir()
        self.key = self.candidate / 'test.p12'
        self.key.write_bytes(b'one fictional signing key')
        self.codes = {source: 40 + i for i, source in enumerate(sources(self.baselines))}
        for index in range(5):
            folder = self.previous / str(index)
            folder.mkdir(parents=True)
            selected = partition(list(sources(self.baselines)), index, 5)
            for source in selected:
                (folder / (source + '.apk')).write_bytes(source.encode())
            record(folder, self.baselines, self.key, index, 5, {s: self.codes[s] for s in selected})
            common.write(self.indexes / str(index) / 'previous.json', common.read(folder / 'previous.json'))
        for name in ['candidate.apk', 'test.apk']:
            (self.candidate / name).write_bytes(name.encode())
        self.code = common.fixture_code(common.version()['versionCode'], self.codes.values())
        common.write(self.candidate / 'fixtures.json', dict(sources=[], baselineSha256BySource={},
            committedVersion=common.version(), fictionalCandidateCode=self.code,
            candidateSha256=common.digest(self.candidate / 'candidate.apk'),
            testApkSha256=common.digest(self.candidate / 'test.apk'), keySha256=common.digest(self.key)))

    def inventory(self):
        return exchange.inventory(self.indexes, self.candidate / 'fixtures.json', self.baselines, 5)

    def worker(self, previous, output, index=0, expected=None, code=None, build_count=5, count=15):
        updater = SimpleNamespace(tools=lambda: ('adb', 'aapt', 'signer'), identity=lambda path, *args:
            SimpleNamespace(code=(self.code if code is None else code) if path.name == 'candidate.apk'
                            else self.codes[path.stem]))
        with patch.object(exchange, 'module', return_value=updater):
            exchange.worker(previous, self.candidate, expected or self.inventory(), output,
                            self.baselines, index, count, build_count)

    def test_five_workers_cover_all_sources_without_downloading_other_producers(self):
        from fixture_selection import scenarios
        covered = set()
        for index in range(5):
            group = exchange.selection_group(self.baselines, index, 5, 5)
            self.assertEqual(str(index), group)
            output = self.root / f'consolidated-{index}'
            self.worker(self.previous / group, output, index, count=5)
            required = {case['source'] for case in partition(scenarios(self.baselines, 35), index, 5)}
            self.assertEqual(required, {path.stem for path in output.glob('*.apk')} - {'candidate', 'test'})
            self.assertFalse(covered & required)
            covered.update(required)
        self.assertEqual(set(sources(self.baselines)), covered)

    def test_small_indexes_match_every_producer_hash_and_actual_version(self):
        value = self.inventory()
        self.assertEqual(sorted(sources(self.baselines)), value['sources'])
        self.assertEqual(self.codes, value['previousCodesBySource'])
        self.assertEqual(self.code, value['fictionalCandidateCode'])
        self.assertEqual(55, self.code)
        self.assertFalse(list(self.indexes.rglob('*.apk')))

    def test_missing_duplicate_foreign_or_malformed_indexes_cannot_publish_inventory(self):
        path = self.indexes / '0/previous.json'
        original = common.read(path)
        for change in [dict(index=1), dict(index=-1), dict(index=True), dict(count=4),
                       dict(keySha256='f' * 64), dict(sources={}), dict(schema=2)]:
            with self.subTest(change=change):
                common.write(path, original | change)
                with self.assertRaises(ValueError):
                    self.inventory()
        common.write(path, original)
        source = next(iter(original['sources']))
        for item in [dict(versionCode=0, sha256='a' * 64), dict(versionCode=True, sha256='a' * 64),
                     dict(versionCode=40, sha256='invalid')]:
            value = deepcopy(original)
            value['sources'][source] = item
            common.write(path, value)
            with self.assertRaises(ValueError):
                self.inventory()
        path.unlink()
        with self.assertRaises(ValueError):
            self.inventory()

    def test_candidate_code_key_hash_and_committed_identity_must_match_indexes(self):
        path = self.candidate / 'fixtures.json'
        original = common.read(path)
        for change in [dict(fictionalCandidateCode=self.code + 1), dict(keySha256='f' * 64),
                       dict(candidateSha256='invalid'), dict(testApkSha256='invalid'),
                       dict(committedVersion={}), dict(sources=['foreign']), dict(baselineSha256BySource={'foreign': 'a' * 64})]:
            common.write(path, original | change)
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.inventory()

    def test_every_worker_uses_its_original_producer_and_only_stages_required_apks(self):
        for index in range(15):
            group = exchange.selection_group(self.baselines, index, 15, 5)
            self.assertEqual(str(index % 5), group)
            output = self.root / f'worker-{index}'
            self.worker(self.previous / group, output, index)
            source = list(sources(self.baselines))[index]
            self.assertEqual({source + '.apk', 'candidate.apk', 'test.apk', 'test.p12', 'fixtures.json'},
                             {path.name for path in output.iterdir()})
            self.assertEqual(source.encode(), (output / (source + '.apk')).read_bytes())
            self.assertEqual(self.inventory(), common.read(output / 'fixtures.json'))

    def test_fifteen_single_apk_producers_join_and_feed_the_matching_worker(self):
        previous = self.root / 'single-producers'
        for index, source in enumerate(sources(self.baselines)):
            folder = previous / str(index)
            folder.mkdir(parents=True)
            (folder / (source + '.apk')).write_bytes(source.encode())
            record(folder, self.baselines, self.key, index, 15, {source: self.codes[source]})
        expected = exchange.inventory(previous, self.candidate / 'fixtures.json', self.baselines, 15)
        for index in range(15):
            group = exchange.selection_group(self.baselines, index, 15, 15)
            self.assertEqual(str(index), group)
            self.worker(previous / group, self.root / f'single-worker-{index}', index,
                        expected=expected, build_count=15)

    def test_growing_registry_can_select_multiple_original_producers(self):
        extended = self.baselines + [dict(id='another', fixtureSource='f' * 40)]
        self.assertEqual('*', exchange.selection_group(extended, 0, 15, 5))
        for index, count in [(-1, 15), (15, 15), (0, 0), (0, 100)]:
            with self.assertRaises(ValueError):
                exchange.selection_group(self.baselines, index, count, 5)

    def test_corrupt_extra_missing_or_wrong_source_bytes_fail_before_staging(self):
        original = self.previous / '0'
        source = list(sources(self.baselines))[0]
        apk = original / (source + '.apk')
        apk.write_bytes(b'altered')
        output = self.root / 'bad'
        with self.assertRaises(ValueError):
            self.worker(original, output)
        apk.unlink()
        with self.assertRaises(FileNotFoundError):
            self.worker(original, output)
        apk.write_bytes(source.encode())
        (original / 'extra.apk').write_bytes(b'extra')
        with self.assertRaises(ValueError):
            self.worker(original, output)
        (original / 'extra.apk').unlink()
        with self.assertRaises(ValueError):
            self.worker(self.previous / '1', output)
        self.assertFalse(output.exists())

    def test_candidate_bytes_metadata_key_or_actual_version_fail_before_staging(self):
        output = self.root / 'bad'
        expected = self.inventory()
        for name in ['candidate.apk', 'test.apk', 'test.p12']:
            path = self.candidate / name
            original = path.read_bytes()
            path.write_bytes(b'changed')
            with self.subTest(name=name), self.assertRaises(ValueError):
                self.worker(self.previous / '0', output, expected=expected)
            path.write_bytes(original)
        with self.assertRaises(ValueError):
            self.worker(self.previous / '0', output, code=self.code + 1)
        self.assertFalse(output.exists())
