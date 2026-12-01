"""Ordinary commits must not pay for release-only compatibility coverage."""
from pathlib import Path
import sys
import json
import subprocess
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common
import eligible

coverage = common.module('ci_coverage_matrix', 'scripts/ci/coverage.py')


class CoverageTest(unittest.TestCase):
    def test_prs_and_explicit_extended_checks_do_not_query_releases(self):
        with patch.object(coverage, 'candidate_needed') as needed:
            self.assertFalse(coverage.extended('pull_request', '', 'a' * 40))
            for event, requested in [('schedule', ''), ('workflow_dispatch', ''), ('workflow_call', 'true')]:
                self.assertTrue(coverage.extended(event, requested, 'a' * 40))
            needed.assert_not_called()

    def test_main_coverage_tracks_candidate_eligibility_and_fails_on_api_errors(self):
        with patch.object(coverage, 'candidate_needed', side_effect=[False, True, RuntimeError('API unavailable')]) as needed:
            self.assertFalse(coverage.extended('push', '', 'a' * 40))
            self.assertTrue(coverage.extended('push', '', 'a' * 40))
            with self.assertRaises(RuntimeError):
                coverage.extended('push', '', 'a' * 40)
            self.assertEqual(3, needed.call_count)
            needed.assert_called_with('a' * 40)
        with self.assertRaises(ValueError):
            coverage.extended('push', 'unknown', 'a' * 40)

    def test_eligibility_preserves_reserved_source_and_private_archive_validation(self):
        release = dict(tag_name='v1.2.3')
        with patch.object(eligible, 'trusted_repository'), \
                patch.object(eligible, 'version', return_value=dict(versionName='1.2.3')), \
                patch.object(eligible, 'pages', return_value=[release]) as pages, \
                patch.object(eligible, 'private_archive') as archive, \
                patch.object(eligible, 'tag_ref', return_value=dict(object=dict(type='commit', sha='a' * 40))) as api:
            self.assertTrue(eligible.candidate_needed('a' * 40))
            self.assertFalse(eligible.candidate_needed('b' * 40))
            api.assert_called_with('v1.2.3')
            archive.assert_called_with(release)
            api.return_value = dict(object=dict(type='tag', sha='a' * 40))
            self.assertFalse(eligible.candidate_needed('a' * 40))
            pages.return_value = []
            api.reset_mock()
            archive.reset_mock()
            api.return_value = dict(object=dict(type='commit', sha='b' * 40))
            self.assertFalse(eligible.candidate_needed('a' * 40))
            api.return_value = dict(object=dict(type='commit', sha='a' * 40))
            self.assertTrue(eligible.candidate_needed('a' * 40))
            api.return_value = None
            self.assertTrue(eligible.candidate_needed('a' * 40))
            archive.assert_not_called()
            pages.return_value = [release]
            with self.assertRaisesRegex(ValueError, 'no immutable'):
                eligible.candidate_needed('a' * 40)


class VersionTagLookupTest(unittest.TestCase):
    def response(self, status, body='', code=0):
        return subprocess.CompletedProcess([], code, f'HTTP/2.0 {status}\r\nHeader: value\r\n\r\n{body}', 'captured private diagnostic')

    def test_read_only_visible_tag_and_genuinely_absent_tag(self):
        ref = dict(object=dict(type='commit', sha='a' * 40))
        with patch('subprocess.run', return_value=self.response(200, json.dumps(ref))):
            self.assertEqual(ref, eligible.tag_ref('v1.2.3'))
        with patch('subprocess.run', return_value=self.response(404, code=1)):
            self.assertIsNone(eligible.tag_ref('v1.2.3'))

    def test_auth_rate_limit_service_and_transport_errors_fail_closed(self):
        responses = [self.response(status, code=1) for status in [401, 403, 429, 500, 503]]
        responses += [subprocess.CompletedProcess([], 1, '', 'connection lost')]
        for response in responses:
            with self.subTest(response=response), patch('subprocess.run', return_value=response):
                with self.assertRaisesRegex(RuntimeError, 'API output withheld'):
                    eligible.tag_ref('v1.2.3')

    def test_malformed_reference_is_rejected(self):
        for ref in [{}, dict(object=dict(type='commit', sha='short'))]:
            with patch('subprocess.run', return_value=self.response(200, json.dumps(ref))):
                with self.assertRaises(ValueError):
                    eligible.tag_ref('v1.2.3')
