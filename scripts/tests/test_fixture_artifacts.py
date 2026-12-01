"""Partitioned downloads retain every selected APK and reject corrupt inventory."""
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
from common import digest, policy, read, write
from fixture_artifacts import group, selections, stage
from fixture_selection import partition, scenarios, sources


class FixtureArtifactsTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.fixtures = self.root / 'fixtures'
        self.fixtures.mkdir()
        self.output = self.root / 'groups'
        self.baselines = policy()['baselines']
        required = sorted(sources(self.baselines))
        for name in ['candidate.apk', 'test.apk', 'test.p12', *(s + '.apk' for s in required)]:
            (self.fixtures / name).write_bytes(('fictional bytes for ' + name).encode())
        write(self.fixtures / 'fixtures.json', dict(sources=required,
            candidateSha256=digest(self.fixtures / 'candidate.apk'), testApkSha256=digest(self.fixtures / 'test.apk'),
            baselineSha256BySource={s: digest(self.fixtures / (s + '.apk')) for s in required}))

    def test_every_worker_gets_exactly_its_sources_and_shared_inputs_on_every_api(self):
        stage(self.fixtures, self.output, self.baselines, 6)
        self.assertEqual(3, len(list(self.output.iterdir())))
        for api in [26, 35, 36]:
            for index in range(6):
                folder = self.output / str(group(self.baselines, index, 6))
                selected = {c['source'] + '.apk' for c in partition(scenarios(self.baselines, api), index, 6)}
                self.assertEqual(selected | {'candidate.apk', 'test.apk', 'test.p12', 'fixtures.json'},
                                 {p.name for p in folder.iterdir()})
                for path in folder.iterdir():
                    self.assertEqual(digest(self.fixtures / path.name), digest(path))
                self.assertLess(len(selected), len(sources(self.baselines)))

    def test_groups_follow_selection_after_baseline_addition_removal_and_reordering(self):
        for baselines in [self.baselines[:-2], list(reversed(self.baselines)),
                          self.baselines + [dict(id='another', fixtureSource='f' * 40)]]:
            selected = selections(baselines, 6)
            for index in range(6):
                self.assertEqual(selected[index], list(dict.fromkeys(selected))[group(baselines, index, 6)])

    def test_missing_or_altered_apk_fails_before_staging(self):
        apk = self.fixtures / 'candidate.apk'
        apk.write_bytes(b'changed')
        with self.assertRaisesRegex(ValueError, 'bytes'):
            stage(self.fixtures, self.output, self.baselines, 6)
        apk.unlink()
        with self.assertRaises(FileNotFoundError):
            stage(self.fixtures, self.output, self.baselines, 6)
        self.assertFalse(self.output.exists())

    def test_incomplete_or_unexpected_inventory_fails_before_staging(self):
        path = self.fixtures / 'fixtures.json'
        original = read(path)
        for change in [dict(sources=original['sources'][:-1]), dict(baselineSha256BySource={})]:
            write(path, original | change)
            with self.assertRaisesRegex(ValueError, 'inventory'):
                stage(self.fixtures, self.output, self.baselines, 6)
        write(path, original)
        (self.fixtures / 'extra.apk').write_bytes(b'unexpected')
        with self.assertRaisesRegex(ValueError, 'inventory'):
            stage(self.fixtures, self.output, self.baselines, 6)
        self.assertFalse(self.output.exists())

    def test_invalid_worker_indices_and_unsupported_upload_group_counts_fail(self):
        for index, count in [(-1, 6), (6, 6), (0, 0), (0, 10000)]:
            with self.assertRaises(ValueError):
                group(self.baselines, index, count)
        with self.assertRaisesRegex(ValueError, 'three'):
            stage(self.fixtures, self.output, self.baselines, 4)
        self.assertFalse(self.output.exists())
