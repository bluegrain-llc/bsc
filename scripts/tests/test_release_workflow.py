"""Release gates must reject altered bytes, stale checks and missing upgrade evidence."""
import copy
import importlib.util
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import call, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import release
from common import digest, policy, read, write, EXPECTED_REJECTIONS


class ReleaseWorkflowTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.folder = Path(self.temp.name)
        self.env = patch.dict(os.environ, GITHUB_RUN_ID='22', EVIDENCE_RUN_ID='22')
        self.env.start()
        self.addCleanup(self.env.stop)
        self.test_apk_check = patch.object(release, 'verify_upgrade_test_apk')
        self.test_apk_check.start()
        self.addCleanup(self.test_apk_check.stop)
        self.apk_check = patch.object(release, 'verify_apk')
        self.apk_check.start()
        self.addCleanup(self.apk_check.stop)
        self.lock = dict(schema=1, sourceSha='a'*40, version=release.version(), package=release.PACKAGE,
            certificateSha256=policy()['certificateSha256'], apk='candidate.apk', ciRunId='11', buildRunId='22', assets={})
        for name in ['candidate.apk', 'upgrade-test.apk', 'RELEASE-NOTES.md', 'packaging.json']:
            (self.folder / name).write_text('fictional bytes: ' + name)
            self.lock['assets'][name] = digest(self.folder / name)
        write(self.folder / 'candidate-lock.json', self.lock)
        reports = []
        for b in policy()['baselines']:
            for api in [26, 35, 36]:
                for phase in ['PROOF', 'ACTIVE']:
                    name = f"upgrade-{b['id']}-{api}-{phase}.json"
                    reports.append(name)
                    write(self.folder / name, dict(schema=1, mode='release', status='passed', api=api, tokenPhase=phase,
                        baseline=b['id'], baselineSha256=b['sha256'], candidateSha256=self.lock['assets']['candidate.apk'],
                        testApkSha256=self.lock['assets']['upgrade-test.apk'], workflowRunId='22', uidPreserved=True,
                        networkBlocked=True, rejections=EXPECTED_REJECTIONS))
        with patch.object(release, 'trusted_repository'), patch.object(release, 'find_release',
                return_value={'tag_name': 'v' + self.lock['version']['versionName'], 'draft': True, 'assets': []}), \
                patch.object(release, 'run'), patch('builtins.print'):
            release.seal(self.folder)
        self.expected = digest(self.folder / 'release-manifest.json')
        self.report = reports[0]

    def verify(self):
        return release.verify_bundle(self.folder, self.expected)

    def test_complete_bundle_passes_without_building(self):
        with patch.object(release, 'run', side_effect=AssertionError('Must not rebuild')):
            self.assertEqual('verified', self.verify()['status'])

    def test_every_asset_is_hashed(self):
        for name in read(self.folder / 'release-manifest.json')['assets']:
            p = self.folder / name
            original = p.read_bytes()
            p.write_bytes(original + b'altered')
            with self.subTest(name=name), self.assertRaises((ValueError, json.JSONDecodeError)):
                self.verify()
            p.write_bytes(original)

    def test_manifest_pin_rejects_edits(self):
        p = self.folder / 'release-manifest.json'
        p.write_text(p.read_text() + ' ')
        with self.assertRaisesRegex(ValueError, 'SHA-256'):
            self.verify()

    def test_missing_upgrade_evidence_blocks(self):
        (self.folder / self.report).unlink()
        with self.assertRaises(FileNotFoundError):
            self.verify()

    def test_stale_wrong_or_incomplete_upgrade_reports_block(self):
        p = self.folder / self.report
        original = read(p)
        for key, value in [('status', 'skipped'), ('api', 34), ('mode', 'fixture'), ('candidateSha256', 'b'*64),
                ('baselineSha256', 'c'*64), ('testApkSha256', 'd'*64), ('workflowRunId', '21'),
                ('uidPreserved', False), ('networkBlocked', False), ('rejections', [])]:
            write(p, original | {key: value})
            with self.subTest(field=key), self.assertRaises(ValueError):
                release.evidence(self.folder, self.lock)
        write(p, original)

    def test_unlisted_assets_and_checksum_edits_block(self):
        (self.folder / 'private-key.p12').write_bytes(b'never archive keys')
        with self.assertRaisesRegex(ValueError, 'Unexpected'):
            self.verify()
        (self.folder / 'private-key.p12').unlink()
        (self.folder / 'SHA256SUMS').write_text('changed')
        with self.assertRaisesRegex(ValueError, 'SHA256SUMS'):
            self.verify()

    def test_reused_version_or_different_source_conflicts_with_lock(self):
        changed_version = self.lock['version'] | {'versionCode': self.lock['version']['versionCode'] + 1}
        for sha, version in [('b'*40, self.lock['version']), ('a'*40, changed_version)]:
            with self.assertRaisesRegex(ValueError, 'conflicts'):
                release.validate_lock(self.folder, self.lock, sha, version)

    def test_failed_or_wrong_source_checks_block(self):
        run = dict(head_sha='a'*40, head_branch='main', head_repository={'full_name': release.REPO, 'id': release.REPO_ID},
            repository={'full_name': release.REPO, 'id': release.REPO_ID},
            path='.github/workflows/ci.yml', conclusion='success', status='completed', event='push')
        with patch.object(release, 'pages', return_value=[{'name':'gate','conclusion':'success'}]):
            for key, value in [('head_sha', 'b'*40), ('head_branch', 'feature'), ('conclusion','failure'),
                    ('status','in_progress'), ('event','pull_request')]:
                with patch.object(release, 'api', return_value=run | {key:value}), self.assertRaises(ValueError):
                    release.successful_run(11, 'a'*40, 'ci.yml')
            with patch.object(release, 'api', return_value=run):
                release.successful_run(11, 'a'*40, 'ci.yml')

    def test_missing_ci_gate_blocks(self):
        run = dict(head_sha='a'*40, head_branch='main', head_repository={'full_name': release.REPO, 'id': release.REPO_ID},
            repository={'full_name': release.REPO, 'id': release.REPO_ID},
            path='.github/workflows/ci.yml', conclusion='success', status='completed', event='push')
        with patch.object(release, 'api', return_value=run), patch.object(release, 'pages', return_value=[]), self.assertRaises(ValueError):
            release.successful_run(11, 'a'*40, 'ci.yml')

    def test_existing_tag_cannot_move(self):
        for value in [{'type':'tag','sha':'a'*40}, {'type':'commit','sha':'b'*40}]:
            with patch.object(release, 'api', return_value={'object':value}), self.assertRaises(ValueError):
                release.check_tag('v1.12.4','a'*40)

    def test_wrong_private_configuration_blocks_before_packaging(self):
        version = self.lock['version']
        i = release.updater.Apk(release.PACKAGE, version['versionCode'], version['versionName'], frozenset({policy()['certificateSha256']}), {'appId':'wrong','signingSecret':'wrong'})
        self.apk_check.stop()
        with patch.object(release.updater,'identity',return_value=i), self.assertRaisesRegex(ValueError, 'configuration'):
            release.verify_apk(self.folder / 'candidate.apk', release.version(), {'appId':'fixture','signingSecret':'fixture'})
        self.apk_check.start()

    def promotion_patches(self, record):
        return [patch.object(release, 'trusted_repository'), patch.object(release, 'find_release', return_value=record),
            patch.object(release, 'download', side_effect=lambda _, out: __import__('shutil').copytree(self.folder, out, dirs_exist_ok=True)),
            patch.object(release, 'successful_run'), patch.object(release, 'check_tag'),
            patch.object(release, 'source_metadata', return_value=(policy(), self.lock['version']))]

    def test_promotion_rehearsal_and_approved_retry_never_publish_archives(self):
        tag = 'v' + self.lock['version']['versionName']
        for approved, stable in [(False, False), (True, False), (False, True), (True, True)]:
            r = dict(id=123, tag_name=tag, draft=True, prerelease=not stable,
                body=json.dumps(release.approval_body('a'*40, self.expected, stable)) if approved else 'Unapproved draft')
            mocks = self.promotion_patches(r)
            for mock in mocks:
                mock.start()
            try:
                with patch.object(release, 'api') as gh, patch('builtins.print'):
                    release.promote(tag, self.expected, not approved, stable=stable)
                    gh.assert_not_called()
            finally:
                for mock in reversed(mocks):
                    mock.stop()

    def test_promotion_records_approval_only_and_uses_the_original_source_policy(self):
        tag = 'v' + self.lock['version']['versionName']
        for stable in [False, True]:
            r = dict(id=123, tag_name=tag, draft=True, body='Unapproved')
            approved = r | {'prerelease': not stable, 'body': json.dumps(release.approval_body('a'*40, self.expected, stable))}
            with patch.object(release, 'trusted_repository'), patch.object(release, 'find_release', side_effect=[r]) as lookup, \
                    patch.object(release, 'api', side_effect=[approved, approved]) as gh, patch.object(release, 'successful_run') as checks, \
                    patch.object(release, 'download', side_effect=lambda _, out: __import__('shutil').copytree(self.folder, out, dirs_exist_ok=True)), \
                    patch.object(release, 'source_metadata', return_value=(policy(), self.lock['version'])), \
                    patch.object(release, 'check_tag') as tag_check, patch.object(release, 'verify_bundle', wraps=release.verify_bundle) as verify, patch('builtins.print'):
                release.promote(tag, self.expected, False, stable=stable)
                self.assertEqual(2, checks.call_count)
                self.assertEqual(policy(), verify.call_args.kwargs['release_policy'])
                self.assertEqual([call('releases/123', 'PATCH', dict(tag_name=tag, draft=True, prerelease=not stable,
                    name=tag + ' (approved private archive)', body=json.dumps(release.approval_body('a'*40, self.expected, stable), sort_keys=True))),
                    call('releases/123')], gh.call_args_list)
                lookup.assert_called_once_with(tag)
                self.assertEqual([call(tag, 'a'*40), call(tag, 'a'*40)], tag_check.call_args_list)

    def test_approval_readback_rejects_changed_release_id_tag_or_private_approval(self):
        tag = 'v' + self.lock['version']['versionName']
        r = dict(id=123, tag_name=tag, draft=True, body='Unapproved')
        approved = r | {'prerelease': False, 'body': json.dumps(release.approval_body('a'*40, self.expected, True))}
        for changed in ({'id': 124}, {'tag_name': 'untagged-generated'}, {'draft': False},
                {'body': json.dumps(release.approval_body('b'*40, self.expected, True))}):
            mocks = self.promotion_patches(r)
            for mock in mocks:
                mock.start()
            try:
                with self.subTest(changed=changed), patch.object(release, 'api', side_effect=[approved, approved | changed]) as gh, \
                        self.assertRaises(ValueError):
                    release.promote(tag, self.expected, False, stable=True)
                self.assertEqual('releases/123', gh.call_args.args[0])
            finally:
                for mock in reversed(mocks):
                    mock.stop()

    def test_approved_channel_cannot_change_during_a_retry(self):
        tag = 'v' + self.lock['version']['versionName']
        for stable in [False, True]:
            r = dict(tag_name=tag, draft=True, prerelease=stable,
                body=json.dumps(release.approval_body('a'*40, self.expected, not stable)))
            mocks = self.promotion_patches(r)
            for mock in mocks:
                mock.start()
            try:
                with patch.object(release, 'api') as gh, self.assertRaisesRegex(ValueError, 'channel'):
                    release.promote(tag, self.expected, False, stable=stable)
                gh.assert_not_called()
            finally:
                for mock in reversed(mocks):
                    mock.stop()

    def test_stable_promotion_rejects_missing_evidence_before_publishing(self):
        (self.folder / self.report).unlink()
        with patch.object(release, 'trusted_repository'), patch.object(release, 'find_release', return_value={'draft': True, 'tag_name': 'v' + self.lock['version']['versionName']}), \
                patch.object(release, 'api') as gh, \
                patch.object(release, 'download', side_effect=lambda _, out: __import__('shutil').copytree(self.folder, out, dirs_exist_ok=True)), \
                patch.object(release, 'source_metadata', return_value=(policy(), self.lock['version'])), \
                self.assertRaises(FileNotFoundError):
            release.promote('v' + self.lock['version']['versionName'], self.expected, False, stable=True)
        gh.assert_not_called()


class ReusedCompatibilityTest(unittest.TestCase):
    def setUp(self):
        self.ci = dict(head_sha='a' * 40, head_branch='main',
            repository={'full_name': release.REPO, 'id': release.REPO_ID},
            head_repository={'full_name': release.REPO, 'id': release.REPO_ID},
            path='.github/workflows/ci.yml', conclusion='success', status='completed', event='push')
        self.candidate = self.ci | {'path': '.github/workflows/candidate.yml', 'event': 'workflow_run'}
        names = ['gate', 'pages16k']
        names += [f'android ({api}, offline, {index})' for api in [26, 35, 36] for index in range(4)]
        names += [f'upgrades ({api}, {index})' for api in [26, 35, 36] for index in range(6)]
        self.jobs = [dict(name=name, conclusion='success') for name in names]
        self.candidate_jobs = [dict(name=name, conclusion='success') for name in ['compatibility', 'candidate']]

    def verify(self, *, workflow='ci.yml', ci_run=None, extended=True):
        with patch.object(release, 'api', side_effect=lambda path: self.ci if path.endswith('/11') else self.candidate), \
                patch.object(release, 'required_matrix', return_value={'offlineShards': list(range(4)), 'upgradeShards': list(range(6))}), \
                patch.object(release, 'pages', side_effect=lambda path, **kwargs:
                             self.jobs if '/11/' in path else self.candidate_jobs):
            return release.successful_run(11 if workflow == 'ci.yml' else 22, 'a' * 40,
                                          workflow, ci_run, extended=extended)

    def test_complete_main_matrix_is_reused_without_running_tools(self):
        with patch.object(release, 'run') as tools:
            self.assertEqual(self.ci, self.verify())
            self.assertEqual(self.candidate, self.verify(workflow='candidate.yml', ci_run=11, extended=False))
        tools.assert_not_called()

    def test_smaller_job_pages_still_reject_a_failure_on_the_last_page(self):
        jobs = self.jobs + [dict(name=f'preparation-{i}', conclusion='success') for i in range(32)]
        with patch.object(release, 'api', return_value=self.ci), \
                patch.object(release, 'required_matrix', return_value={'offlineShards': list(range(4)), 'upgradeShards': list(range(6))}), \
                patch.object(release, 'run') as request:
            request.return_value = json.dumps([{'jobs': jobs[i:i + 30]} for i in range(0, len(jobs), 30)])
            self.assertEqual(self.ci, release.successful_run(11, 'a' * 40, 'ci.yml', extended=True))
            self.assertIn('actions/runs/11/jobs?filter=latest&per_page=30', request.call_args.args[0][-1])
            jobs[-1]['conclusion'] = 'failure'
            request.return_value = json.dumps([{'jobs': jobs[i:i + 30]} for i in range(0, len(jobs), 30)])
            with self.assertRaisesRegex(ValueError, 'incomplete or failed'):
                release.successful_run(11, 'a' * 40, 'ci.yml', extended=True)

    def test_every_missing_or_skipped_extended_worker_blocks_reuse(self):
        original = self.jobs
        for job in original:
            with self.subTest(worker=job['name']):
                self.jobs = [j for j in original if j is not job]
                with self.assertRaises(ValueError):
                    self.verify()
                self.jobs = [j if j is not job else j | {'conclusion': 'skipped'} for j in original]
                with self.assertRaises(ValueError):
                    self.verify()
        self.jobs = original + [original[1]]
        with self.assertRaisesRegex(ValueError, 'extended CI matrix'):
            self.verify()

    def test_ordinary_api35_ci_stays_valid_but_cannot_supply_extended_evidence(self):
        self.jobs = [j for j in self.jobs if '26,' not in j['name'] and '36,' not in j['name'] and j['name'] != 'pages16k']
        self.verify(extended=False)
        with self.assertRaisesRegex(ValueError, 'extended CI matrix'):
            self.verify()

    def test_candidate_cannot_substitute_a_different_or_missing_ci_source(self):
        with self.assertRaisesRegex(ValueError, 'compatibility evidence'):
            self.verify(workflow='candidate.yml', extended=False)
        self.ci = self.ci | {'head_sha': 'b' * 40}
        with self.assertRaisesRegex(ValueError, 'exact trusted main source'):
            self.verify(workflow='candidate.yml', ci_run=11, extended=False)

    def test_historical_candidate_keeps_its_original_nested_gate_evidence(self):
        self.candidate_jobs = [dict(name=name, conclusion='success') for name in ['candidate', 'compatibility / gate']]
        self.verify(workflow='candidate.yml', extended=False)

    def test_matrix_is_loaded_from_the_verified_source_not_the_current_checkout(self):
        matrix = {'offlineShards': list(range(6)), 'upgradeShards': list(range(6))}
        with patch.object(release, 'run', return_value=json.dumps(matrix)) as git:
            self.assertEqual(matrix, release.required_matrix('a' * 40))
        git.assert_called_once_with(['git', 'show', 'a' * 40 + ':scripts/ci/matrix.json'], cwd=release.ROOT)
        for bad in [{}, matrix | {'offlineShards': []}, matrix | {'offlineShards': [0, 2]},
                    matrix | {'offlineShards': [False]}, matrix | {'upgradeShards': '6'}]:
            with self.subTest(matrix=bad), patch.object(release, 'run', return_value=json.dumps(bad)), \
                    self.assertRaises(ValueError):
                release.required_matrix('a' * 40)

    def test_matrix_metadata_matches_the_workflow_worker_counts(self):
        import re
        workflow = (release.ROOT / '.github/workflows/ci.yml').read_text()
        matrix = read(release.ROOT / 'scripts/ci/matrix.json')
        for job, field in [('android', 'offlineShards'), ('upgrades', 'upgradeShards')]:
            section = workflow.split('  ' + job + ':\n', 1)[1]
            shards = re.search(r'^        shard: (\[[0-9, ]+\])$', section, re.MULTILINE).group(1)
            self.assertEqual(matrix[field], json.loads(shards))


class UpgradeInstrumentationInventoryTest(unittest.TestCase):
    def test_guarded_upgrade_class_and_generated_resources_are_allowed(self):
        output = """P d 1 1 1 com.santacruz.modern
C d 1 1 1 com.santacruz.modern.UpgradeStateTest
C d 1 1 1 com.santacruz.modern.UpgradeStateTest$Nested
C d 1 1 1 com.santacruz.modern.test.R$string
M d 1 1 1 com.santacruz.modern.LiveScreenTest referencedOnly()
"""
        self.assertEqual(3, len(release.upgrade_test_classes(output)))

    def test_connection_or_fixture_assets_are_rejected_even_with_the_correct_class(self):
        import zipfile
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / 'test.apk'
            with zipfile.ZipFile(path, 'w') as archive:
                archive.writestr('assets/bank-integration.json', '{}')
            with patch.object(release, 'run', return_value='C d 1 1 1 com.santacruz.modern.UpgradeStateTest'), self.assertRaisesRegex(ValueError, 'test assets'):
                release.verify_upgrade_test_apk(path)

    def test_missing_guard_or_other_state_changing_test_classes_are_rejected(self):
        guarded = 'C d 1 1 1 com.santacruz.modern.UpgradeStateTest\n'
        for output in ['', guarded + 'C d 1 1 1 com.santacruz.modern.BiometricCredentialStoreTest',
                guarded + 'C d 1 1 1 com.santacruz.modern.UpgradeStateTestOther']:
            with self.assertRaises(ValueError):
                release.upgrade_test_classes(output)


class DraftReleaseLookupTest(unittest.TestCase):
    def test_paginated_releases_and_nested_job_items_keep_their_actual_shapes(self):
        jobs = [{'id': 1, 'name': 'gate', 'conclusion': 'success'}]
        with patch.object(release, 'run', return_value=json.dumps([{'total_count': 1, 'jobs': jobs}])):
            self.assertEqual(jobs, release.pages('actions/runs/1/jobs', key='jobs'))
            with self.assertRaisesRegex(ValueError, 'item list'):
                release.pages('actions/runs/1/jobs')
        releases = [{'id': 2, 'tag_name': 'v1.12.4', 'draft': True}]
        with patch.object(release, 'run', return_value=json.dumps([releases])):
            self.assertEqual(releases, release.pages('releases'))

    def test_draft_lookup_uses_the_authenticated_inventory_instead_of_by_tag(self):
        draft = {'id': 42, 'tag_name': 'v1.12.4', 'draft': True}
        with patch.object(release, 'pages', return_value=[draft]), patch.object(release, 'api', side_effect=AssertionError('By-tag lookup cannot read a draft')):
            self.assertEqual(draft, release.find_release('v1.12.4'))
            with self.assertRaisesRegex(ValueError, 'not found'):
                release.find_release('v1.12.5')


class PublicRepositoryBoundaryTest(unittest.TestCase):
    def test_repository_identity_is_pinned_when_public_or_private(self):
        identity = dict(id=release.REPO_ID, full_name=release.REPO, default_branch='main', private=False)
        with patch.dict(os.environ, {}, clear=True):
            for private in (False, True):
                with patch.object(release, 'run', return_value=json.dumps(identity | {'private': private})):
                    release.trusted_repository()
            for changed in ({'id': 1}, {'full_name': 'other/bsc'}, {'default_branch': 'feature'}):
                with patch.object(release, 'run', return_value=json.dumps(identity | changed)), self.assertRaises(ValueError):
                    release.trusted_repository()
            for changed in ({'GITHUB_REPOSITORY': 'other/bsc'}, {'GITHUB_REPOSITORY_ID': '1'}):
                with patch.dict(os.environ, changed), patch.object(release, 'run', return_value=json.dumps(identity)), self.assertRaises(ValueError):
                    release.trusted_repository()

    def test_archive_api_cannot_publish_private_assets(self):
        for endpoint, value in [('releases', {'draft': False}), ('releases/123', {'draft': False}),
                ('releases/123', {'body': 'accidentally omitted privacy flag'})]:
            with self.subTest(endpoint=endpoint), patch.object(release, 'run') as run, self.assertRaisesRegex(ValueError, 'private drafts'):
                release.api(endpoint, 'PATCH', value)
            run.assert_not_called()
        for endpoint in ('releases', 'releases/123'):
            for tag in (None, 'untagged-generated', 'website-v1.2.3'):
                value = {'draft': True}
                if tag is not None:
                    value['tag_name'] = tag
                with self.subTest(endpoint=endpoint, tag=tag), patch.object(release, 'run') as run, \
                        self.assertRaisesRegex(ValueError, 'explicit immutable tag_name'):
                    release.api(endpoint, 'PATCH', value)
                run.assert_not_called()
        for record in [{'draft': False, 'tag_name': 'v1.2.3'}, {'draft': True, 'tag_name': 'website-v1.2.3'},
                {'draft': True, 'tag_name': 'v-not-a-version'}]:
            with self.assertRaisesRegex(ValueError, 'private drafts'):
                release.private_archive(record)

    def test_historical_ci_alias_requires_the_original_repository_id(self):
        run = dict(head_sha='a'*40, head_branch='main', repository={'full_name': release.REPO, 'id': release.REPO_ID},
            head_repository={'full_name': 'bluegrain-private/bsc', 'id': release.REPO_ID},
            path='.github/workflows/ci.yml', conclusion='success', status='completed', event='push')
        with patch.object(release, 'pages', return_value=[{'name': 'gate', 'conclusion': 'success'}]):
            with patch.object(release, 'api', return_value=run):
                release.successful_run('11', 'a'*40, 'ci.yml')
            for head in [{'full_name': 'bluegrain-private/bsc', 'id': 1},
                    {'full_name': 'unrelated/bsc', 'id': release.REPO_ID}]:
                with patch.object(release, 'api', return_value=run | {'head_repository': head}), self.assertRaises(ValueError):
                    release.successful_run('11', 'a'*40, 'ci.yml')

    def test_approval_is_pinned_to_manifest_source_channel_and_private_draft(self):
        expected = 'b'*64
        record = dict(tag_name='v1.2.3', draft=True, prerelease=False,
            body=json.dumps(release.approval_body('a'*40, expected, True)))
        self.assertTrue(release.archive_approval(record, expected, 'a'*40))
        for changed in ({'body': 'unapproved'}, {'draft': False}, {'prerelease': True},
                {'body': json.dumps(release.approval_body('c'*40, expected, True))},
                {'body': json.dumps(release.approval_body('a'*40, 'd'*64, True))}):
            with self.subTest(changed=changed), self.assertRaises(ValueError):
                release.archive_approval(record | changed, expected, 'a'*40)


class OfflineInventoryTest(unittest.TestCase):
    def test_every_instrumentation_test_has_an_explicit_offline_or_external_classification(self):
        from common import module, ROOT, read
        checker = module('ci_spec_inventory', 'scripts/check-feature-specs.py')
        selection = read(ROOT / 'scripts/ci/offline-tests.json')
        all_tests = set()
        for path in (ROOT / 'app/src/androidTest/java/com/santacruz/modern').glob('*.kt'):
            methods = checker.TEST_METHOD.findall(checker.kotlin_code(path.read_text()))
            all_tests.update(path.stem + '#' + name for name in methods)
        excluded = {t for t in all_tests if t.split('#')[0] in selection['excluded']} | set(selection['excludedMethods'])
        self.assertEqual(all_tests, set(selection['tests']) | excluded)
        self.assertFalse(set(selection['tests']) & excluded)
        self.assertEqual(len(selection['tests']), len(set(selection['tests'])))
        self.assertFalse(set(selection['minimumApi']) - set(selection['tests']))


class InstrumentationResultsTest(unittest.TestCase):
    def test_ordinary_ci_accepts_the_current_shipped_version(self):
        import runpy
        import common
        value = copy.deepcopy(policy())
        value['ownerBuildFloor'] = release.version()['versionCode']
        with patch.object(common, 'policy', return_value=value), patch.object(sys, 'argv', ['check-version.py']), patch('builtins.print'):
            runpy.run_path(str(common.ROOT / 'scripts/ci/check-version.py'), run_name='__main__')
        value['ownerBuildFloor'] += 1
        with patch.object(common, 'policy', return_value=value), patch.object(sys, 'argv', ['check-version.py']), patch('sys.stderr'), self.assertRaises(SystemExit):
            runpy.run_path(str(common.ROOT / 'scripts/ci/check-version.py'), run_name='__main__')

    def test_fictional_upgrade_code_advances_without_changing_release_metadata(self):
        from common import fixture_code, version
        before = version()
        self.assertGreater(fixture_code(33, [33]), 33)
        self.assertEqual(35, fixture_code(35, [29, 33]))
        self.assertEqual(before, version())

    def test_batches_preserve_every_selection_and_isolate_legacy_pdf_state(self):
        from instrumentation import batches
        selected = ['Example#a', 'Example#b', 'StatementPdfTest#damaged', 'StatementPdfTest#plain', 'Other#x']
        self.assertEqual([['Example#a', 'Example#b'], ['StatementPdfTest#damaged'], ['StatementPdfTest#plain'], ['Other#x']], batches(selected, 26))
        self.assertEqual([['Example#a', 'Example#b'], ['StatementPdfTest#damaged', 'StatementPdfTest#plain'], ['Other#x']], batches(selected, 35))
        for api in [26, 35, 36]:
            self.assertEqual(sorted(selected), sorted(t for group in batches(selected, api) for t in group))

    def test_raw_status_preserves_failures_and_assumption_skips(self):
        from instrumentation import results
        output = """INSTRUMENTATION_STATUS: class=Example
INSTRUMENTATION_STATUS: test=passes
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=Example
INSTRUMENTATION_STATUS: test=passes
INSTRUMENTATION_STATUS_CODE: 0
INSTRUMENTATION_STATUS: class=Example
INSTRUMENTATION_STATUS: test=skips
INSTRUMENTATION_STATUS_CODE: -4
INSTRUMENTATION_STATUS: class=Example
INSTRUMENTATION_STATUS: test=fails
INSTRUMENTATION_STATUS: stack=java.lang.AssertionError
at Example.test(Example.kt:2)
INSTRUMENTATION_STATUS_CODE: -2
"""
        cases = results(output)
        self.assertEqual(['passed', 'skipped', 'failed'], [c['outcome'] for c in cases])
        self.assertIn('Example.kt:2', cases[-1]['stack'])

    def test_truncated_runner_output_cannot_create_a_pass(self):
        from instrumentation import results
        self.assertEqual([], results('INSTRUMENTATION_STATUS: class=Example\nINSTRUMENTATION_STATUS: test=unfinished\nINSTRUMENTATION_STATUS_CODE: 1\n'))


if __name__ == '__main__':
    unittest.main()
