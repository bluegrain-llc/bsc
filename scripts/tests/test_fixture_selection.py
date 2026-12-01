"""Fictional source deduplication must preserve each distinct upgrade path."""
from pathlib import Path
import runpy
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common


class FixtureSelectionTest(unittest.TestCase):
    def test_shared_source_runs_once_per_phase_and_distinct_sources_still_run(self):
        baselines = [
            {'id': 'owner', 'fixtureSource': 'a' * 40},
            {'id': 'shipped', 'fixtureSource': 'a' * 40},
            {'id': 'different', 'fixtureSource': 'b' * 40},
        ]
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            fixtures = folder / 'inputs'
            output = folder / 'reports'
            metadata = {'candidateSha256': 'c' * 64, 'committedVersion': {'versionCode': 35}}
            common.write(fixtures / 'fixtures.json', metadata)
            argv = ['fixture-test.py', '--fixtures', str(fixtures), '--api', '35', '--output', str(output)]
            with patch.object(sys, 'argv', argv), patch.object(common, 'policy', return_value={'baselines': baselines}), \
                    patch('subprocess.run') as run, patch('upgrade_rejections.prepare', return_value=fixtures / 'rejections'):
                runpy.run_path(str(common.ROOT / 'scripts/ci/fixture-test.py'), run_name='__main__')
            self.assertEqual(4, run.call_count)
            paths = set()
            for call in run.call_args_list:
                command = call.args[0]
                value = lambda option: command[command.index(option) + 1]
                self.assertTrue(call.kwargs['check'])
                self.assertEqual('fixture', value('--mode'))
                self.assertEqual('35', value('--api'))
                self.assertEqual('{serial}', value('--serial'))
                baseline = value('--baseline-id')
                phase = value('--token-phase')
                source = next(b['fixtureSource'] for b in baselines if b['id'] == baseline)
                self.assertEqual(str(fixtures / (source + '.apk')), value('--baseline-apk'))
                self.assertEqual(str(output / f'fixture-{baseline}-35-{phase}.json'), value('--report'))
                paths.add((baseline, phase))
            self.assertEqual({('owner', 'PROOF'), ('owner', 'ACTIVE'), ('different', 'PROOF'), ('different', 'ACTIVE')}, paths)
            self.assertEqual(metadata | {'baselineIdsBySource': {'a' * 40: ['owner', 'shipped'], 'b' * 40: ['different']}},
                             common.read(output / 'fixtures.json'))

    def test_failed_source_path_stops_the_fixture_gate(self):
        import subprocess
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            common.write(folder / 'fixtures.json', {})
            argv = ['fixture-test.py', '--fixtures', str(folder), '--api', '26', '--output', str(folder / 'reports')]
            with patch.object(sys, 'argv', argv), \
                    patch.object(common, 'policy', return_value={'baselines': [{'id': 'one', 'fixtureSource': 'a' * 40}]}), \
                    patch('subprocess.run', side_effect=subprocess.CalledProcessError(1, ['emulator'])) as run, \
                    patch('upgrade_rejections.prepare', return_value=folder / 'rejections'), \
                    self.assertRaises(subprocess.CalledProcessError):
                runpy.run_path(str(common.ROOT / 'scripts/ci/fixture-test.py'), run_name='__main__')
            self.assertEqual(1, run.call_count)
