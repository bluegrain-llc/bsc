"""An empty failed reservation consumes its code without becoming an APK archive."""
import base64
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import release
from common import consumed_versions


class ConsumedReservationTest(unittest.TestCase):
    def setUp(self):
        self.entry = dict(version=dict(versionName='1.12.20', versionCode=49), sourceSha='a' * 40,
                          releaseId=1, runId=2, runAttempt=3, jobId=4)
        self.record = dict(id=1, tag_name='v1.12.20', draft=True, assets=[])
        repository = dict(id=release.REPO_ID, full_name=release.REPO)
        self.attempt = dict(id=2, run_attempt=3, head_sha='a' * 40, head_branch='main',
                            path='.github/workflows/candidate.yml', event='workflow_run', status='completed',
                            conclusion='failure', repository=repository, head_repository=repository)
        self.job = dict(id=4, run_id=2, run_attempt=3, head_sha='a' * 40, name='candidate',
                        status='completed', conclusion='failure')
        self.source = dict(encoding='base64', content=base64.b64encode(json.dumps(self.entry['version']).encode()).decode())
        self.forward_version = release.version() | {'versionCode': max(release.policy()['ownerBuildFloor'],
            *(b['versionCode'] for b in release.policy()['baselines']), release.version()['versionCode']) + 1}

    def verify(self, record=None, attempt=None, job=None, source=None):
        with patch.object(release, 'check_tag') as tag, patch.object(release, 'api',
                side_effect=[source or self.source, attempt or self.attempt, job or self.job]) as api:
            result = release.verify_consumed_reservation(record or self.record, self.entry)
            tag.assert_called_once_with('v1.12.20', 'a' * 40)
            self.assertTrue(all(len(call.args) == 1 for call in api.call_args_list))
            return result

    def test_matching_empty_failed_reservation_is_read_only_and_keeps_original_version(self):
        self.assertEqual(self.entry['version'], self.verify())

    def test_failed_prepare_job_can_reconcile_an_empty_reservation(self):
        self.assertEqual(self.entry['version'], self.verify(job=self.job | {'name': 'prepare'}))

    def test_unknown_payload_published_archive_wrong_release_or_tag_cannot_be_reconciled(self):
        for changed in [dict(assets=[{'name': 'partial.apk'}]), dict(draft=False), dict(id=9), dict(tag_name='v1.12.19')]:
            with self.subTest(changed=changed), patch.object(release, 'api') as api, self.assertRaises(ValueError):
                release.verify_consumed_reservation(self.record | changed, self.entry)
            api.assert_not_called()

    def test_failed_attempt_must_match_immutable_source_repository_and_workflow(self):
        for changed in [dict(id=8), dict(run_attempt=2), dict(head_sha='b' * 40), dict(head_branch='feature'),
                        dict(path='.github/workflows/ci.yml'), dict(event='pull_request'), dict(status='in_progress'),
                        dict(conclusion='success'), dict(repository={'id': 0, 'full_name': release.REPO}),
                        dict(head_repository={'id': release.REPO_ID, 'full_name': 'other/repo'})]:
            with self.subTest(changed=changed), self.assertRaises(ValueError):
                self.verify(attempt=self.attempt | changed)

    def test_failed_job_must_be_the_trusted_candidate_in_that_attempt(self):
        for name in ['candidate', 'prepare']:
            for changed in [dict(id=8), dict(run_id=9), dict(run_attempt=2), dict(head_sha='b' * 40),
                            dict(name='compatibility / checks'), dict(status='in_progress'),
                            dict(conclusion='success'), dict(conclusion='skipped'), dict(conclusion='cancelled')]:
                with self.subTest(name=name, changed=changed), self.assertRaises(ValueError):
                    self.verify(job=self.job | {'name': name} | changed)

    def test_original_committed_version_cannot_be_relabelled(self):
        source = dict(encoding='base64', content=base64.b64encode(json.dumps(self.entry['version'] | {'versionCode': 48}).encode()).decode())
        with self.assertRaises(ValueError):
            self.verify(source=source)
        with patch.object(release, 'check_tag', side_effect=ValueError('tag moved')), self.assertRaises(ValueError):
            release.verify_consumed_reservation(self.record, self.entry)

    def test_registry_rejects_duplicate_codes_names_and_malformed_records(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp); (root / 'release').mkdir()
            path = root / 'release/consumed-versions.json'
            path.write_text(json.dumps(dict(schema=1, versions=[self.entry])))
            self.assertEqual([self.entry], consumed_versions(root))
            bad = [self.entry | {'sourceSha': 'short'}, self.entry | {'runAttempt': True},
                   self.entry | {'version': dict(versionName='bad', versionCode=49)}, self.entry | {'unexpected': 1}]
            for entries in [[entry] for entry in bad] + [[self.entry, self.entry],
                    [self.entry, self.entry | {'version': dict(versionName='1.12.21', versionCode=49)}]]:
                path.write_text(json.dumps(dict(schema=1, versions=entries)))
                with self.subTest(entries=entries), self.assertRaises(ValueError):
                    consumed_versions(root)

    def test_consumed_name_or_code_cannot_be_prepared_again(self):
        for version in [self.entry['version'], dict(versionName='1.12.99', versionCode=49)]:
            with patch.object(release, 'trusted_repository'), patch.object(release, 'successful_run'), \
                    patch.object(release, 'run', side_effect=['a' * 40, '']), \
                    patch.object(release, 'version', return_value=version), \
                    patch.object(release, 'consumed_versions', return_value=[self.entry]), \
                    patch.object(release, 'api') as api, self.assertRaisesRegex(ValueError, 'permanently consumed'):
                release.prepare(Path('/unused'), 'a' * 40, '1')
            api.assert_not_called()

    def test_deleted_consumed_archive_blocks_before_any_remote_write(self):
        with patch.object(release, 'trusted_repository'), patch.object(release, 'successful_run'), \
                patch.object(release, 'run', side_effect=['a' * 40, '']), \
                patch.object(release, 'consumed_versions', return_value=[self.entry]), \
                patch.object(release, 'pages', return_value=[]), patch.dict(os.environ, GITHUB_RUN_ID='42'), \
                patch.object(release, 'api') as api, self.assertRaisesRegex(ValueError, 'missing'):
            release.prepare(Path('/unused'), 'a' * 40, '1')
        api.assert_not_called()

    def test_reconciled_empty_reservation_advances_floor_but_never_downloads_or_rebuilds_it(self):
        for code, error in [(49, 'permanently consumed'), (48, 'already used'), (self.forward_version['versionCode'], 'Private release secrets')]:
            with patch.object(release, 'trusted_repository'), patch.object(release, 'successful_run'), \
                    patch.object(release, 'run', side_effect=['a' * 40, '']), \
                    patch.object(release, 'version', return_value=dict(versionName='1.12.21', versionCode=code)), \
                    patch.object(release, 'consumed_versions', return_value=[self.entry]), \
                    patch.object(release, 'pages', return_value=[self.record]), \
                    patch.object(release, 'verify_consumed_reservation', return_value=self.entry['version']), \
                    patch.object(release, 'download') as download, patch.object(release, 'api') as api, \
                    patch.dict(os.environ, {'GITHUB_RUN_ID': '42'}, clear=True), self.assertRaisesRegex(ValueError, error):
                release.prepare(Path('/unused'), 'a' * 40, '1')
            download.assert_not_called(); api.assert_not_called()

    def test_signing_preflight_failure_cannot_reserve_a_tag_or_draft(self):
        retained = dict(tag_name='upgrade-baselines', draft=True,
                        assets=[dict(name=b['asset']) for b in release.policy()['baselines']])
        env = dict(GITHUB_RUN_ID='42', BSC_DISTRIBUTION_KEYSTORE_BASE64='a2V5',
                   BSC_DISTRIBUTION_STORE_PASSWORD='fictional', BSC_DISTRIBUTION_KEY_PASSWORD='fictional',
                   BSC_SIDELOAD_INTEGRATION_JSON=json.dumps(dict(appId='fixture', signingSecret='fixture')))
        with patch.object(release, 'trusted_repository'), patch.object(release, 'successful_run'), \
                patch.object(release, 'run', side_effect=['a' * 40, '']), \
                patch.object(release, 'version', return_value=self.forward_version), \
                patch.object(release, 'consumed_versions', return_value=[]), patch.object(release, 'pages', return_value=[]), \
                patch.object(release, 'find_release', return_value=retained), \
                patch.object(release, 'verify_signing_key', side_effect=ValueError('bad retained key')), \
                patch.object(release, 'api') as api, patch.dict(os.environ, env, clear=True), \
                tempfile.TemporaryDirectory() as temp, self.assertRaisesRegex(ValueError, 'bad retained key'):
            release.prepare(Path(temp) / 'candidate', 'a' * 40, '1')
        api.assert_not_called()


class PrivateBuildTest(unittest.TestCase):
    def test_gradle_failure_redacts_private_inputs_and_urls_without_dumping_task_output(self):
        env = dict(BSC_DISTRIBUTION_STORE_PASSWORD='store-password', BSC_DISTRIBUTION_KEY_PASSWORD='key-password',
                   BSC_DISTRIBUTION_KEYSTORE_BASE64='base64-keystore', BSC_DISTRIBUTION_KEYSTORE='/private/key.p12',
                   GH_TOKEN='github-token')
        integration = dict(appId='private-app-id', signingSecret='private-signing-secret')
        message = 'Private task output must stay hidden\nFAILURE: Build failed\n* What went wrong:\n' + ' '.join(
            list(env.values()) + list(integration.values())) + '\nCould not download https://private.example/path?token=another-token\n'
        result = subprocess.CompletedProcess([], 1, stdout=message, stderr='')
        with patch.object(release.subprocess, 'run', return_value=result), self.assertRaises(RuntimeError) as raised:
            release.configured_build(env, integration)
        error = str(raised.exception)
        self.assertIn('Could not download', error)
        for value in list(env.values()) + list(integration.values()) + ['another-token', 'Private task output must stay hidden']:
            self.assertNotIn(value, error)

    def test_unstructured_gradle_output_is_withheld_and_failure_is_bounded(self):
        for message in ['unstructured private stdout', 'FAILURE:' + 'x' * 10000]:
            result = subprocess.CompletedProcess([], 1, stdout=message, stderr='')
            with patch.object(release.subprocess, 'run', return_value=result), self.assertRaises(RuntimeError) as raised:
                release.configured_build({}, {})
            self.assertLess(len(str(raised.exception)), 4100)
            self.assertNotIn('unstructured private stdout', str(raised.exception))

    def test_key_certificate_and_private_key_are_checked_without_literal_password_arguments(self):
        env = dict(JAVA_HOME='/jdk', BSC_DISTRIBUTION_STORE_PASSWORD='private-password')
        certificate = b'fictional DER certificate'
        with patch.object(release.subprocess, 'run', return_value=subprocess.CompletedProcess([], 0, stdout=certificate)), \
                patch.object(release, 'policy', return_value={'certificateSha256': hashlib.sha256(certificate).hexdigest()}), \
                patch.object(release, 'run') as run:
            release.verify_signing_key(Path('/private/key.p12'), env)
            self.assertIn('-certreq', run.call_args.args[0])
            self.assertNotIn('private-password', ' '.join(map(str, run.call_args.args[0])))

    def test_wrong_or_unreadable_certificate_stops_before_using_private_key(self):
        for result in [subprocess.CompletedProcess([], 1, stdout=b''), subprocess.CompletedProcess([], 0, stdout=b'wrong certificate')]:
            with patch.object(release.subprocess, 'run', return_value=result), patch.object(release, 'run') as run, \
                    self.assertRaisesRegex(ValueError, 'no version was reserved'):
                release.verify_signing_key(Path('/private/key.p12'), {'JAVA_HOME': '/jdk'})
            run.assert_not_called()
