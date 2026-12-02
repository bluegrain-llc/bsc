"""Website-only skipping must preserve Android gates for all other changes."""
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import changes


class ChangeSelectionTest(unittest.TestCase):
    def test_only_recognized_website_changes_skip_android(self):
        for paths, android in [(['src/content.json', 'docs/en/index.html'], False),
                               (['website/README.md'], False),
                               (['src/content.json', 'app/build.gradle.kts'], True),
                               (['scripts/ci/coverage.py'], True),
                               (['release/version.json'], True),
                               (['AGENTS.md'], True), (['new-file'], True), ([], True)]:
            with self.subTest(paths=paths), patch.object(changes, 'changed_paths', return_value=paths):
                self.assertEqual(android, changes.selection('pull_request', False, 'base', 'head')['android'])

    def test_explicit_checks_and_candidates_always_verify_android(self):
        with patch.object(changes, 'changed_paths', side_effect=AssertionError('Must not narrow explicit coverage')):
            for event, extended in [('workflow_dispatch', True), ('schedule', True),
                                    ('workflow_call', False), ('push', True)]:
                self.assertEqual(dict(android=True, website=True), changes.selection(event, extended, '', ''))

    def test_unknown_base_runs_all_checks_and_git_failure_blocks_selection(self):
        for base in ['', '0' * 40, 'invalid']:
            self.assertEqual(dict(android=True, website=True), changes.selection('push', False, base, 'a' * 40))
        with patch.object(changes.subprocess, 'run', side_effect=subprocess.CalledProcessError(128, ['git'])):
            with self.assertRaises(subprocess.CalledProcessError):
                changes.selection('pull_request', False, 'b' * 40, 'a' * 40)

    def test_android_file_renamed_into_website_is_still_an_android_change(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            def git(*args):
                return subprocess.check_output(['git', '-C', temp, *args], text=True).strip()
            git('init', '-q')
            git('config', 'user.name', 'CI fixture')
            git('config', 'user.email', 'ci@example.invalid')
            (root / 'app').mkdir()
            (root / 'app/source.kt').write_text('fixture')
            git('add', '.')
            git('commit', '-qm', 'Fixture base')
            base = git('rev-parse', 'HEAD')
            (root / 'docs').mkdir()
            (root / 'app/source.kt').rename(root / 'docs/source.kt')
            git('add', '-A')
            git('commit', '-qm', 'Fixture rename')
            source = git('rev-parse', 'HEAD')
            previous = os.getcwd()
            try:
                os.chdir(temp)
                self.assertEqual(['app/source.kt', 'docs/source.kt'], changes.changed_paths(base, source))
                self.assertTrue(changes.selection('pull_request', False, base, source)['android'])
            finally:
                os.chdir(previous)
