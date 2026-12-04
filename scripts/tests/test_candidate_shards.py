"""Exact-byte candidate shards may seal only one complete current-run matrix."""
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import candidate
import candidate_jobs as jobs
from common import digest, EXPECTED_REJECTIONS, policy, read, write


class CandidateShardsTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.reports = self.root / 'reports'
        self.lock = dict(apk='candidate.apk', assets={'candidate.apk': 'a'*64, 'upgrade-test.apk': 'b'*64})
        self.baselines = policy()['baselines']
        self.all_cases = []
        for api in jobs.APIS:
            for shard in range(8):
                for case in jobs.selection(self.baselines, api, shard, 8):
                    baseline = next(b for b in self.baselines if b['id'] == case['baseline'])
                    write(self.reports / str(api) / str(shard) / jobs.name(case), self.report(case, baseline))
                    self.all_cases.append(case)

    def report(self, case, baseline):
        return dict(schema=1, mode='release', status='passed', api=case['api'], tokenPhase=case['phase'],
            baseline=case['baseline'], baselineSha256=baseline['sha256'], candidateSha256='a'*64,
            testApkSha256='b'*64, workflowRunId='22', uidPreserved=True, networkBlocked=True,
            baselineVersion={'versionName': baseline['versionName'], 'versionCode': baseline['versionCode']},
            candidateVersion={'versionName': '1.12.21', 'versionCode': 50}, rejections=EXPECTED_REJECTIONS)

    def collect(self):
        return jobs.collect(self.reports, self.root / 'archive', self.baselines, self.lock, '22')

    def test_partitions_keep_every_signed_apk_even_when_fixture_sources_match(self):
        self.assertEqual(len(self.baselines)*6, len(self.all_cases))
        self.assertEqual(len(self.all_cases), len({jobs.name(c) for c in self.all_cases}))
        for baseline in self.baselines:
            self.assertEqual(6, sum(c['baseline'] == baseline['id'] for c in self.all_cases))
        self.assertEqual(6 * len(self.baselines), self.collect())
        self.assertEqual(6 * len(self.baselines), len(list((self.root / 'archive').glob('*.json'))))

    def test_candidate_and_rehearsal_workflows_use_the_same_eight_partitions(self):
        import json
        import re
        from common import ROOT
        actual = []
        for name, job in [('candidate.yml', 'verify'), ('ci.yml', 'candidate-rehearsal')]:
            section = (ROOT / '.github/workflows' / name).read_text().split('  ' + job + ':\n', 1)[1]
            actual.append(json.loads(re.search(r'^        shard: (\[[0-9, ]+\])$', section, re.MULTILINE).group(1)))
            self.assertIn('--shard-count 8', section)
        self.assertEqual([list(range(8)), list(range(8))], actual)
        for api in jobs.APIS:
            for index in range(8):
                cases = jobs.selection(self.baselines, api, index, 8)
                self.assertEqual(2 * len(self.baselines[index::8]), len(cases))
                for baseline in {case['baseline'] for case in cases}:
                    self.assertEqual({'PROOF', 'ACTIVE'}, {case['phase'] for case in cases if case['baseline'] == baseline})

    def test_invalid_partitions_fail_before_touching_a_guest(self):
        for api, index, count in [(34, 0, 4), (35, -1, 4), (35, 4, 4), (35, 0, 0), (35, 0, len(self.baselines) + 1)]:
            with self.subTest(api=api, index=index, count=count), self.assertRaises(ValueError):
                jobs.selection(self.baselines, api, index, count)

    def test_missing_duplicate_and_unexpected_reports_prevent_collection(self):
        first = next(self.reports.rglob('*.json'))
        original = first.read_bytes()
        first.unlink()
        with self.assertRaisesRegex(ValueError, 'Missing'):
            self.collect()
        first.write_bytes(original)
        duplicate = self.reports / 'extra' / first.name
        duplicate.parent.mkdir()
        duplicate.write_bytes(original)
        with self.assertRaisesRegex(ValueError, 'duplicate'):
            self.collect()
        duplicate.unlink()
        write(self.reports / 'unexpected.json', {})
        with self.assertRaisesRegex(ValueError, 'unexpected'):
            self.collect()
        self.assertFalse((self.root / 'archive').exists())

    def test_failed_stale_altered_or_incomplete_evidence_prevents_any_copy(self):
        first = next(self.reports.rglob('*.json'))
        report = read(first)
        for key, value in [('mode', 'fixture'), ('workflowRunId', '21'), ('status', 'skipped'), ('api', 34),
                ('tokenPhase', 'OTHER'), ('baselineSha256', 'c'*64), ('candidateSha256', 'c'*64),
                ('testApkSha256', 'c'*64), ('uidPreserved', False), ('networkBlocked', 1), ('rejections', [])]:
            write(first, report | {key: value})
            with self.subTest(field=key), self.assertRaises(ValueError):
                self.collect()
            self.assertFalse((self.root / 'archive').exists())
        write(first, report | {'privateConfiguration': 'must never leave the worker'})
        with self.assertRaisesRegex(ValueError, 'fields'):
            self.collect()

    def test_archived_evidence_is_never_overwritten(self):
        archive = self.root / 'archive'
        archive.mkdir()
        existing = archive / jobs.name(self.all_cases[0])
        existing.write_text('immutable archived evidence')
        with self.assertRaisesRegex(ValueError, 'overwrite'):
            self.collect()
        self.assertEqual('immutable archived evidence', existing.read_text())
        self.assertEqual(1, len(list(archive.iterdir())))

    def test_each_case_has_a_fresh_explicit_guest_and_failures_stop_the_shard(self):
        selected = self.all_cases[:2]
        with patch.object(jobs.subprocess, 'run') as run:
            jobs.execute(selected, Path('candidate.apk'), Path('test.apk'),
                {c['baseline']: Path('baseline.apk') for c in selected}, Path('negatives'), self.root / 'out',
                serial='emulator-5594', env={'BSC_TRUSTED_RELEASE': '1'})
        self.assertEqual(2, run.call_count)
        for call in run.call_args_list:
            command = call.args[0]
            self.assertIn('emulator-5594', command)
            self.assertIn('{serial}', command)
            self.assertEqual('release', command[command.index('--mode') + 1])
            self.assertIn('--rejection-apks', command)
            self.assertTrue(call.kwargs['check'])
        with patch.object(jobs.subprocess, 'run', side_effect=RuntimeError('guest failed')) as run, self.assertRaises(RuntimeError):
            jobs.execute(selected, Path('candidate.apk'), Path('test.apk'),
                {c['baseline']: Path('baseline.apk') for c in selected}, Path('negatives'), self.root / 'out')
        self.assertEqual(1, run.call_count)

    def test_export_copies_only_harness_reports_and_rejects_unknown_fields(self):
        selected = self.all_cases[:1]
        source = next(p.parent for p in self.reports.rglob(jobs.name(selected[0])))
        (source / 'key.p12').write_text('private')
        (source / 'private.log').write_text('private')
        target = self.root / 'export'
        jobs.export(selected, source, target)
        self.assertEqual([jobs.name(selected[0])], [p.name for p in target.iterdir()])
        report = read(source / jobs.name(selected[0]))
        write(source / jobs.name(selected[0]), report | {'private': 'secret'})
        with self.assertRaisesRegex(ValueError, 'private'):
            jobs.export(selected, source, target)

    def test_complete_archives_skip_signing_and_guests_in_every_stage(self):
        def prepare(folder, *_):
            folder.mkdir()
            (folder / 'release-manifest.json').write_text('complete')
            return self.lock
        for stage in ['all', 'prepare', 'verify', 'seal']:
            args = ['candidate.py', '--stage', stage, '--source', 'a'*40, '--ci-run', '11']
            if stage == 'verify':
                args += ['--api', '35', '--output', str(self.root / 'export')]
            with self.subTest(stage=stage), patch.object(sys, 'argv', args), \
                    patch.dict(os.environ, {'GITHUB_OUTPUT': str(self.root / 'output')}, clear=True), \
                    patch.object(candidate.release, 'prepare', side_effect=prepare), \
                    patch.object(candidate.release, 'verify_bundle') as verify, \
                    patch.object(candidate, 'prepare_rejections', side_effect=AssertionError('No signing on retry')), \
                    patch.object(jobs, 'execute', side_effect=AssertionError('No guest on sealed retry')), patch('builtins.print'):
                candidate.main()
                verify.assert_called_once()
        self.assertEqual('complete=true\n', (self.root / 'output').read_text())

    def test_sealing_consumes_reports_without_signing_secrets(self):
        def prepare(folder, *_):
            folder.mkdir()
            return self.lock
        args = ['candidate.py', '--stage', 'seal', '--source', 'a'*40, '--ci-run', '11', '--reports', str(self.reports)]
        with patch.object(sys, 'argv', args), patch.dict(os.environ, {'GITHUB_RUN_ID': '22'}, clear=True), \
                patch.object(candidate.release, 'prepare', side_effect=prepare), \
                patch.object(candidate.release, 'seal') as seal, \
                patch.object(candidate, 'prepare_rejections', side_effect=AssertionError('No signing when sealing')):
            candidate.main()
            seal.assert_called_once()

    def test_verification_downloads_only_selected_original_apks_and_exports_validated_reports(self):
        baselines = [dict(id='baseline-' + str(i), sha256=__import__('hashlib').sha256(str(i).encode()).hexdigest(),
            releaseTag='upgrade-baselines', asset=str(i)+'.apk', versionName='1.0.0', versionCode=i+1)
            for i in range(4)]
        lock = dict(apk='candidate.apk', assets={'candidate.apk': 'a'*64, 'upgrade-test.apk': 'b'*64})
        def prepare(folder, *_):
            folder.mkdir()
            return lock
        def download(record, folder, *, asset):
            folder.mkdir()
            (folder / asset).write_text(asset.split('.')[0])
        def execute(cases, apk, test, previous, negatives, folder, **kwargs):
            self.assertEqual({'baseline-2'}, set(previous))
            self.assertEqual('1', kwargs['env']['BSC_TRUSTED_RELEASE'])
            self.assertEqual('private key', Path(kwargs['env']['BSC_DISTRIBUTION_KEYSTORE']).read_text())
            for case in cases:
                write(folder / jobs.name(case), self.report(case, baselines[2]))
        args = ['candidate.py', '--stage', 'verify', '--source', 'a'*40, '--ci-run', '11', '--api', '35',
            '--shard-index', '2', '--shard-count', '4', '--output', str(self.root / 'export')]
        with patch.object(sys, 'argv', args), patch.dict(os.environ, {
                'GITHUB_RUN_ID': '22', 'BSC_DISTRIBUTION_KEYSTORE_BASE64': 'cHJpdmF0ZSBrZXk='}, clear=True), \
                patch.object(candidate, 'policy', return_value={'baselines': baselines}), \
                patch.object(candidate.release, 'prepare', side_effect=prepare), \
                patch.object(candidate.release, 'download', side_effect=download) as get, \
                patch.object(candidate.release, 'find_release', return_value={'draft': True}), \
                patch.object(candidate, 'prepare_rejections', return_value=self.root / 'negatives') as negatives, \
                patch.object(jobs, 'execute', side_effect=execute):
            candidate.main()
            self.assertEqual(1, get.call_count)
            self.assertEqual(1, negatives.call_count)
            self.assertEqual(2, len(list((self.root / 'export').glob('*.json'))))
