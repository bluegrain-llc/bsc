"""Parallel upgrade jobs must cover every source/state and retain exact APK evidence."""
from collections import Counter
from copy import deepcopy
from pathlib import Path
import runpy
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common
from fixture_selection import sources, scenarios, partition

verifier = common.module('fixture_evidence', 'scripts/ci/verify-fixtures.py')


class FixtureShardTest(unittest.TestCase):
    def test_all_apis_partition_every_distinct_source_and_both_states_once(self):
        baselines = common.policy()['baselines']
        for api in [26, 35, 36]:
            cases = scenarios(baselines, api)
            parts = [partition(cases, i, 6) for i in range(6)]
            identity = lambda case: (case['source'], case['api'], case['phase'])
            self.assertEqual(Counter(map(identity, cases)), Counter(identity(c) for part in parts for c in part))
            self.assertEqual(2 * len(sources(baselines)), len(cases))
            self.assertLessEqual(max(map(len, parts)) - min(map(len, parts)), 1)
            self.assertEqual(parts, [partition(cases, i, 6) for i in range(6)])

    def test_fifteen_workers_cover_both_states_of_one_source_each(self):
        baselines = [dict(id=f'baseline-{index}', fixtureSource=f'{index:040x}') for index in range(15)]
        for api in [26, 35, 36]:
            cases = scenarios(baselines, api)
            parts = [partition(cases, index, 15) for index in range(15)]
            self.assertEqual(Counter((case['source'], case['phase']) for case in cases),
                             Counter((case['source'], case['phase']) for part in parts for case in part))
            for part in parts:
                self.assertEqual(1, len({case['source'] for case in part}))
                self.assertEqual({'PROOF', 'ACTIVE'}, {case['phase'] for case in part})

    def test_invalid_and_empty_shards_fail(self):
        for index, count in [(-1, 2), (2, 2), (0, 0), (0, -1), (0, 3)]:
            with self.subTest(index=index, count=count), self.assertRaises(ValueError):
                partition([1, 2], index, count)
        with self.assertRaises(ValueError):
            partition([], 0, 1)

    def test_runner_executes_only_its_selected_cases_with_a_new_guest_each_time(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            common.write(folder / 'fixtures.json', {})
            baselines = common.policy()['baselines']
            argv = ['fixture-test.py', '--fixtures', str(folder), '--api', '35', '--output', str(folder / 'out'),
                    '--shard-index', '2', '--shard-count', '6']
            with patch.object(sys, 'argv', argv), patch('subprocess.run') as process, \
                    patch('upgrade_rejections.prepare', return_value=folder / 'rejections') as prepare:
                runpy.run_path(str(common.ROOT / 'scripts/ci/fixture-test.py'), run_name='__main__')
            prepare.assert_called_once()
            expected = partition(scenarios(baselines, 35), 2, 6)
            self.assertEqual(len(expected), process.call_count)
            for case, call in zip(expected, process.call_args_list):
                command = call.args[0]
                value = lambda option: command[command.index(option) + 1]
                self.assertIn(str(common.ROOT / 'scripts/ci/emulator.py'), command)
                self.assertEqual(case['baseline'], value('--baseline-id'))
                self.assertEqual(case['phase'], value('--token-phase'))
                self.assertEqual('{serial}', value('--serial'))
                self.assertEqual(str(folder / (case['source'] + '.apk')), value('--baseline-apk'))
                self.assertTrue(call.kwargs['check'])
            self.assertEqual(expected, common.read(folder / 'out/selection.json')['scenarios'])


class FixtureEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.folder = Path(self.temporary.name)
        self.baselines = [{'id': 'owner', 'fixtureSource': 'a' * 40},
                          {'id': 'same-source', 'fixtureSource': 'a' * 40},
                          {'id': 'shipped', 'fixtureSource': 'b' * 40}]
        self.inventory = dict(sources=['a' * 40, 'b' * 40], candidateSha256='c' * 64, testApkSha256='d' * 64,
                              baselineSha256BySource={'a' * 40: 'e' * 64, 'b' * 40: 'f' * 64})
        self.report_paths = []
        for api in [26, 35, 36]:
            for index in range(2):
                selected = partition(scenarios(self.baselines, api), index, 2)
                destination = self.folder / f'api{api}-{index}'
                common.write(destination / 'selection.json', dict(api=api, index=index, count=2, scenarios=selected))
                for case in selected:
                    path = destination / f"fixture-{case['baseline']}-{api}-{case['phase']}.json"
                    common.write(path, dict(schema=1, mode='fixture', status='passed', api=api,
                        baseline=case['baseline'], tokenPhase=case['phase'],
                        baselineSha256=self.inventory['baselineSha256BySource'][case['source']],
                        candidateSha256=self.inventory['candidateSha256'], testApkSha256=self.inventory['testApkSha256'],
                        workflowRunId='123', uidPreserved=True, networkBlocked=True, rejections=common.EXPECTED_REJECTIONS))
                    self.report_paths.append(path)

    def verify(self):
        return verifier.verify(self.folder, self.inventory, self.baselines, [26, 35, 36], 2, '123')

    def test_complete_matrix_preserves_source_deduplication_and_passes(self):
        self.assertEqual(12, self.verify())

    def test_missing_report_fails(self):
        self.report_paths[0].unlink()
        with self.assertRaises(FileNotFoundError):
            self.verify()

    def test_missing_shard_fails(self):
        next(self.folder.rglob('selection.json')).unlink()
        with self.assertRaisesRegex(ValueError, 'shard selection'):
            self.verify()

    def test_duplicate_shard_and_unexpected_report_fail(self):
        selection = next(self.folder.rglob('selection.json'))
        duplicate = self.folder / 'duplicate/selection.json'
        common.write(duplicate, common.read(selection))
        with self.assertRaisesRegex(ValueError, 'shard selection'):
            self.verify()
        duplicate.unlink()
        common.write(self.folder / 'duplicate/fixture-extra.json', common.read(self.report_paths[0]))
        with self.assertRaisesRegex(ValueError, 'Unexpected or duplicate'):
            self.verify()

    def test_wrong_run_apks_state_api_or_incomplete_assertions_fail(self):
        path = self.report_paths[0]
        original = common.read(path)
        changes = dict(schema=2, mode='release', status='skipped', api=36, baseline='same-source', tokenPhase='ACTIVE',
            baselineSha256='0' * 64, candidateSha256='0' * 64, testApkSha256='0' * 64,
            workflowRunId='122', uidPreserved=False, networkBlocked=False, rejections=common.EXPECTED_REJECTIONS[:-1])
        for key, value in changes.items():
            with self.subTest(key=key):
                common.write(path, original | {key: value})
                with self.assertRaises(ValueError):
                    self.verify()
        common.write(path, original)
        self.assertEqual(12, self.verify())

    def test_selection_cannot_omit_reorder_or_substitute_a_case(self):
        path = next(self.folder.rglob('selection.json'))
        original = common.read(path)
        for selected in [original['scenarios'][:-1], list(reversed(original['scenarios']))]:
            common.write(path, original | {'scenarios': selected})
            with self.assertRaisesRegex(ValueError, 'shard selection'):
                self.verify()

    def test_stale_source_inventory_fails(self):
        self.inventory = deepcopy(self.inventory)
        self.inventory['sources'].pop()
        with self.assertRaisesRegex(ValueError, 'inventory'):
            self.verify()
