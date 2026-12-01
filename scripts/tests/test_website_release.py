"""Public handoff must verify signed bytes and isolate private release inputs."""
import copy
import json
import os
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
from common import digest, module, policy, write

website = module('ci_website_release', 'scripts/ci/publish-website.py')


class PublicPayloadTest(unittest.TestCase):
    def test_only_the_signed_application_and_public_metadata_leave_the_archive(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            private = root / 'private'
            private.mkdir()
            for name in ['candidate.apk', 'RELEASE-NOTES.md', 'upgrade-test.apk', 'private-config.json', 'private-key.p12', 'upgrade-report.json']:
                (private / name).write_text('fixture ' + name)
            manifest = dict(apk='candidate.apk', sourceSha='a' * 40, version={'versionName': '1.2.3', 'versionCode': 9},
                certificates=[policy()['certificateSha256']], workflowRunIds={'ci': 'private provenance'},
                testedBaselines=['private evidence'], assets={name: digest(private / name) for name in ['candidate.apk', 'RELEASE-NOTES.md']})
            public = root / 'public'
            expected = website.public_payload(private, public, manifest)
            self.assertEqual({'candidate.apk', 'RELEASE-NOTES.md', 'release-manifest.json', 'SHA256SUMS'},
                {p.name for p in public.iterdir()})
            value = json.loads((public / 'release-manifest.json').read_text())
            self.assertNotIn('testedBaselines', value)
            self.assertNotIn('workflowRunIds', value)
            self.assertEqual('website', value['distribution'])
            self.assertEqual(digest(private / 'candidate.apk'), value['assets']['candidate.apk'])
            self.assertEqual(digest(public / 'release-manifest.json'), expected)
            self.assertIn(expected + '  release-manifest.json', (public / 'SHA256SUMS').read_text())

    def test_payload_rejects_unsafe_names_before_copying(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            for name in ['../key.apk', '/key.apk', 'key.p12', 'with space.apk']:
                with self.subTest(name=name), self.assertRaises(ValueError):
                    website.public_payload(root, root / 'public', {'apk': name})
            self.assertFalse((root / 'public').exists())

    def test_copy_must_still_match_the_verified_private_manifest(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / 'candidate.apk').write_bytes(b'changed after archive verification')
            with self.assertRaisesRegex(ValueError, 'verified private release bytes'):
                website.public_payload(root, root / 'public', {'apk': 'candidate.apk', 'assets': {'candidate.apk': '0' * 64}})


class CredentialBoundaryTest(unittest.TestCase):
    def test_public_child_receives_only_the_same_repository_credential(self):
        env = {'GH_TOKEN': 'repo-token', 'GITHUB_TOKEN': 'alternate-token', 'GH_WEBSITE_TOKEN': 'obsolete-token',
            'BSC_DISTRIBUTION_KEYSTORE_BASE64': 'private-key', 'BSC_SIDELOAD_INTEGRATION_JSON': 'private-config',
            'GITHUB_ACTIONS': 'true', 'PATH': '/tools'}
        with patch.dict(os.environ, env, clear=True):
            actual = website.website_environment()
        self.assertEqual('repo-token', actual['GH_TOKEN'])
        self.assertEqual(website.release.REPO, actual['GITHUB_REPOSITORY'])
        self.assertEqual('/tools', actual['PATH'])
        self.assertFalse(any(k.startswith('BSC_') for k in actual))
        self.assertNotIn('GITHUB_TOKEN', actual)
        self.assertNotIn('GH_WEBSITE_TOKEN', actual)
        self.assertNotIn('alternate-token', actual.values())
        self.assertNotIn('obsolete-token', actual.values())

    def test_workflow_fails_before_download_when_repository_token_is_missing(self):
        with patch.dict(os.environ, {'GITHUB_ACTIONS': 'true'}, clear=True), self.assertRaisesRegex(ValueError, 'GH_TOKEN'):
            website.website_environment()


class SourcePolicyTest(unittest.TestCase):
    def test_original_source_policy_is_used_without_replacing_current_policy(self):
        previous = copy.deepcopy(policy())
        previous['ownerBuildFloor'] += 1
        outputs = [json.dumps(previous), json.dumps({'versionName': '1.2.3', 'versionCode': 9})]
        with tempfile.TemporaryDirectory() as temp, patch.object(website.release, 'run', side_effect=outputs) as commands:
            selected, version = website.source_metadata('a' * 40, Path(temp))
        self.assertEqual(previous, selected)
        self.assertEqual(9, version['versionCode'])
        self.assertTrue(all(call.args[0][2].startswith('a' * 40 + ':release/') for call in commands.call_args_list))
        self.assertNotEqual(previous['ownerBuildFloor'], policy()['ownerBuildFloor'])

    def test_changed_certificate_and_non_commit_references_are_rejected(self):
        with tempfile.TemporaryDirectory() as temp, self.assertRaises(ValueError):
            website.source_metadata('main', Path(temp))
        previous = copy.deepcopy(policy()) | {'certificateSha256': 'f' * 64}
        with tempfile.TemporaryDirectory() as temp, patch.object(website.release, 'run', side_effect=[json.dumps(previous), '{}']), self.assertRaisesRegex(ValueError, 'certificate'):
            website.source_metadata('a' * 40, Path(temp))


class PublicationBoundaryTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.private = self.root / 'archive'
        self.private.mkdir()
        write(self.private / 'release-manifest.json', {'sourceSha': 'a' * 40})
        self.expected = digest(self.private / 'release-manifest.json')
        self.record = dict(tag_name='v1.2.3', draft=True, prerelease=False,
            body=json.dumps(website.release.approval_body('a' * 40, self.expected, True)))
        self.patches = [patch.object(website, 'website_environment', return_value={}),
            patch.object(website, 'check_website'), patch.object(website.release, 'trusted_repository'),
            patch.object(website.release, 'find_release', return_value=self.record),
            patch.object(website.release, 'download', side_effect=lambda _, folder: shutil.copytree(self.private, folder)),
            patch.object(website, 'source_metadata', return_value=(policy(), {'versionName': '1.2.3', 'versionCode': 9}))]
        for mock in self.patches:
            mock.start()
            self.addCleanup(mock.stop)

    def test_published_archive_is_rejected_before_download(self):
        with patch.object(website.release, 'find_release', return_value=self.record | {'draft': False}), \
                patch.object(website.release, 'download') as download, self.assertRaisesRegex(ValueError, 'private drafts'):
            website.publish('v1.2.3', self.expected)
        download.assert_not_called()

    def test_bad_pin_or_failed_signature_or_upgrade_evidence_prevents_site_execution(self):
        for expected, failure in [('b' * 64, None), (self.expected, ValueError('Signing certificate differs')),
                (self.expected, ValueError('Missing exact-APK upgrade evidence'))]:
            with self.subTest(failure=failure), patch.object(website.release, 'verify_bundle', side_effect=failure) as verify, \
                    patch.object(website, 'run') as site, self.assertRaises(ValueError):
                website.publish('v1.2.3', expected)
            site.assert_not_called()
            if failure is None:
                verify.assert_not_called()

    def test_valid_handoff_checks_ci_before_export_and_preserves_dry_run(self):
        manifest = dict(sourceSha='a' * 40, version={'versionName': '1.2.3', 'versionCode': 9},
            workflowRunIds={'ci': '11', 'verification': '22'})
        events = []
        def site(command, **kwargs):
            events.append(command)
            return ''
        with patch.object(website.release, 'verify_bundle', return_value=manifest) as verify, \
                patch.object(website.release, 'check_tag'), \
                patch.object(website.release, 'successful_run', side_effect=lambda *args: events.append(args)), \
                patch.object(website, 'public_payload', return_value='c' * 64), \
                patch.object(website, 'export_privacy', return_value=self.root / 'privacy'), \
                patch.object(website, 'run', side_effect=site), patch('builtins.print'):
            website.publish('v1.2.3', self.expected, dry_run=True)
        self.assertEqual(('11', 'a' * 40, 'ci.yml'), events[0])
        self.assertEqual(('22', 'a' * 40, 'candidate.yml', '11'), events[1])
        self.assertEqual(policy(), verify.call_args.kwargs['release_policy'])
        self.assertIn('--dry-run', events[-1])
        self.assertIn('--stable', events[-1])
        self.assertFalse(any(isinstance(e, list) and 'push' in e for e in events))

    def test_unapproved_archive_cannot_execute_public_site_tools(self):
        manifest = dict(sourceSha='a' * 40, version={'versionName': '1.2.3', 'versionCode': 9},
            workflowRunIds={'ci': '11', 'verification': '22'})
        with patch.object(website.release, 'find_release', return_value=self.record | {'body': 'Not approved'}), \
                patch.object(website.release, 'verify_bundle', return_value=manifest), patch.object(website.release, 'check_tag'), \
                patch.object(website.release, 'successful_run'), patch.object(website, 'run') as site, \
                self.assertRaisesRegex(ValueError, 'publication approval'):
            website.publish('v1.2.3', self.expected)
        site.assert_not_called()

    def test_approved_channel_cannot_change_and_unapproved_dry_run_is_explicit(self):
        manifest = dict(sourceSha='a' * 40, version={'versionName': '1.2.3', 'versionCode': 9},
            workflowRunIds={'ci': '11', 'verification': '22'})
        with patch.object(website.release, 'verify_bundle', return_value=manifest), patch.object(website.release, 'check_tag'), \
                patch.object(website.release, 'successful_run'), patch.object(website, 'run') as site, \
                self.assertRaisesRegex(ValueError, 'channel differs'):
            website.publish('v1.2.3', self.expected, channel='preview')
        site.assert_not_called()
        with patch.object(website.release, 'find_release', return_value=self.record | {'body': 'Not approved', 'prerelease': True}), \
                patch.object(website.release, 'verify_bundle', return_value=manifest), patch.object(website.release, 'check_tag'), \
                patch.object(website.release, 'successful_run'), patch.object(website, 'public_payload', return_value='c' * 64), \
                patch.object(website, 'export_privacy', return_value=self.root / 'privacy'), patch.object(website, 'run', return_value='') as site, \
                patch('builtins.print'):
            website.publish('v1.2.3', self.expected, dry_run=True, channel='stable')
        self.assertIn('--stable', site.call_args.args[0])
        self.assertIn('--dry-run', site.call_args.args[0])


class CheckoutBoundaryTest(unittest.TestCase):
    def test_preparation_requires_clean_canonical_current_main(self):
        checkout = Path('/temporary/combined')
        configuration = dict(repository=website.release.REPO, branch='main')
        canonical = 'git@github.com:' + website.release.REPO + '.git\n'
        good = [canonical, '', 'a' * 40 + '\n', 'a' * 40 + '\trefs/heads/main\n']
        for output in [[canonical.replace(website.release.REPO, 'other/bsc')], [canonical, ' M src/release.json\n'],
                [canonical, '', 'a' * 40, 'b' * 40 + '\trefs/heads/main\n']]:
            with self.subTest(output=output), patch.object(website, 'run', side_effect=output), self.assertRaises(ValueError):
                website.check_website(checkout, configuration, {})
        with patch.object(website, 'run', side_effect=good):
            website.check_website(checkout, configuration, {})


if __name__ == '__main__':
    unittest.main()
