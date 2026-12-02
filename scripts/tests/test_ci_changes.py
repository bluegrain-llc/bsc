"""Website-only skipping must preserve Android gates for all other changes."""
import os
import textwrap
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


class SelectedGateTest(unittest.TestCase):
    def gate(self, **changes):
        workflow = (Path(__file__).resolve().parents[2] / '.github/workflows/ci.yml').read_text()
        script = workflow.split('  gate:\n', 1)[1].split('        run: |\n', 1)[1].split('      - uses:', 1)[0]
        values = dict(STATIC='success', COVERAGE='success', ANDROID_REQUIRED='true',
                      CHECKS='success', BUILDS='success', ANDROID='success', FIXTURES='success', UPGRADES='success',
                      EXTENDED='false', PAGES='skipped', REHEARSAL_REQUESTED='false', REHEARSAL='skipped')
        return subprocess.run(['bash', '-e', '-c', textwrap.dedent(script)],
                              env=dict(os.environ, **(values | changes))).returncode

    def test_website_skips_pass_only_when_selection_and_static_checks_pass(self):
        skipped = dict(ANDROID_REQUIRED='false', CHECKS='skipped', BUILDS='skipped',
                       ANDROID='skipped', FIXTURES='skipped', UPGRADES='skipped')
        self.assertEqual(0, self.gate(**skipped))
        for changed in [dict(STATIC='failure'), dict(COVERAGE='failure'), dict(ANDROID_REQUIRED=''),
                        dict(ANDROID_REQUIRED='true'), dict(UPGRADES='failure')]:
            self.assertNotEqual(0, self.gate(**(skipped | changed)))

    def test_full_matrix_still_requires_every_gate_and_explicit_extended_evidence(self):
        self.assertEqual(0, self.gate())
        for field in ['STATIC', 'COVERAGE', 'CHECKS', 'BUILDS', 'ANDROID', 'FIXTURES', 'UPGRADES']:
            for state in ['failure', 'cancelled', 'skipped']:
                with self.subTest(field=field, state=state):
                    self.assertNotEqual(0, self.gate(**{field: state}))
        self.assertNotEqual(0, self.gate(EXTENDED='true'))
        self.assertEqual(0, self.gate(EXTENDED='true', PAGES='success'))
        self.assertNotEqual(0, self.gate(REHEARSAL_REQUESTED='true'))
        self.assertEqual(0, self.gate(REHEARSAL_REQUESTED='true', REHEARSAL='success'))
