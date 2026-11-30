"""Version-floor scans need the immutable lock, not every historical APK."""
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import release


class ReleaseMetadataTest(unittest.TestCase):
    def test_asset_selection_and_complete_archive_download_are_explicit(self):
        record = {'tag_name': 'v1.2.3', 'draft': True, 'assets': [{'name': 'candidate-lock.json'}, {'name': 'candidate.apk'}]}
        with tempfile.TemporaryDirectory() as temp, patch.object(release, 'run') as run:
            folder = Path(temp)
            release.download(record, folder, asset='candidate-lock.json')
            self.assertEqual(['gh', 'release', 'download', 'v1.2.3', '--repo', release.REPO,
                              '--dir', folder, '--pattern', 'candidate-lock.json'], run.call_args.args[0])
            release.download(record, folder)
            self.assertEqual(['gh', 'release', 'download', 'v1.2.3', '--repo', release.REPO,
                              '--dir', folder], run.call_args.args[0])

    def test_missing_unsafe_and_duplicate_assets_fail_before_download(self):
        for names in [['candidate.apk'], ['candidate-lock.json', '../unsafe.apk'],
                      ['candidate-lock.json', 'candidate-lock.json']]:
            with self.subTest(names=names), tempfile.TemporaryDirectory() as temp, \
                    patch.object(release, 'run') as run, self.assertRaises(ValueError):
                release.download({'tag_name': 'v1.2.3', 'draft': True, 'assets': [{'name': name} for name in names]},
                                 Path(temp), asset='candidate-lock.json')
            run.assert_not_called()

    def test_floor_scan_requests_only_the_lock_and_still_rejects_reused_or_unreadable_versions(self):
        current = release.version()
        # A distinct older name with the current code catches code reuse independently.
        older_name = '0.0.1'
        record = {'tag_name': 'v' + older_name, 'draft': True, 'assets': [{'name': 'candidate-lock.json'}, {'name': 'candidate.apk'}]}
        for content, error in [(json.dumps({'version': {'versionName': older_name, 'versionCode': current['versionCode']}}), ValueError),
                               ('malformed', json.JSONDecodeError)]:
            with self.subTest(content=content), tempfile.TemporaryDirectory() as temp:
                requests = []

                def download(record, folder, *, asset=None):
                    requests.append(asset)
                    self.assertEqual('candidate-lock.json', asset)
                    (folder / asset).write_text(content)

                def run(command, **kwargs):
                    if command[:2] == ['git', 'rev-parse']:
                        return 'a' * 40
                    if command[:2] == ['git', 'status']:
                        return ''
                    raise AssertionError('Unexpected external command')

                with patch.object(release, 'trusted_repository'), patch.object(release, 'successful_run'), \
                        patch.object(release, 'consumed_versions', return_value=[]), \
                        patch.object(release, 'run', side_effect=run), patch.object(release, 'pages', return_value=[record]), \
                        patch.object(release, 'download', side_effect=download), patch.object(release, 'api') as api, \
                        patch.dict(os.environ, GITHUB_RUN_ID='42'), self.assertRaises(error):
                    release.prepare(Path(temp) / 'candidate', 'a' * 40, '41')
                self.assertEqual(['candidate-lock.json'], requests)
                api.assert_not_called()
