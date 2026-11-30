"""Regression cases for scan-confirmed build, archive and media export failures."""
import hashlib
import json
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

SCRIPTS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(SCRIPTS))
sys.path.insert(0, str(SCRIPTS / 'ci'))
import release
from media_export import publish_media


class ScanRegressionTest(unittest.TestCase):
    def test_jdk_detection_accepts_vm_option_notice_before_version(self):
        with tempfile.TemporaryDirectory() as temp:
            jdk = Path(temp)
            (jdk / 'bin').mkdir()
            java = jdk / 'bin/java'
            java.write_text('#!/bin/sh\nprintf \'Picked up JAVA_TOOL_OPTIONS: -Dfile.encoding=UTF-8\\nopenjdk version "17.0.13" 2024-10-15\\n\' >&2\n')
            java.chmod(0o755)
            result = subprocess.run(['sh', '-c', '. "$1"; printf "%s" "$JAVA_HOME"', 'test', str(SCRIPTS / 'android-env.sh')],
                env=dict(os.environ, JAVA_HOME=str(jdk), JAVA_TOOL_OPTIONS='-Dfile.encoding=UTF-8'),
                text=True, capture_output=True, check=True)
            self.assertEqual(str(jdk), result.stdout)

    def test_version_archive_uses_registered_source_instead_of_current_head(self):
        baseline = dict(releaseTag='v1.2.3', source=dict(kind='commit', sha='a' * 40))
        with patch.object(release, 'api', return_value=[]) as api, patch.object(release, 'run') as run:
            release.ensure_baseline_tag(baseline)
        run.assert_not_called()
        api.assert_any_call('git/refs', 'POST', {'ref': 'refs/tags/v1.2.3', 'sha': 'a' * 40})

    def test_matching_version_tag_is_reused_and_conflicting_tag_is_rejected(self):
        baseline = dict(releaseTag='v1.2.3', source=dict(sha='a' * 40))
        for sha in ['a' * 40, 'b' * 40]:
            ref = dict(ref='refs/tags/v1.2.3', object=dict(type='commit', sha=sha))
            with patch.object(release, 'api', return_value=[ref]) as api:
                if sha == 'a' * 40:
                    release.ensure_baseline_tag(baseline)
                else:
                    with self.assertRaisesRegex(ValueError, 'never move'):
                        release.ensure_baseline_tag(baseline)
            self.assertEqual(1, api.call_count)

    def test_container_tag_retains_its_separate_registry_meaning(self):
        baseline = dict(releaseTag='upgrade-baselines', source=dict(kind='unknown'))
        with patch.object(release, 'api', return_value=[]) as api, patch.object(release, 'run', return_value='b' * 40):
            release.ensure_baseline_tag(baseline)
        api.assert_any_call('git/refs', 'POST', {'ref': 'refs/tags/upgrade-baselines', 'sha': 'b' * 40})

    def test_update_candidate_named_installed_apk_preserves_original_archive(self):
        updater = release.updater
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            apk = root / 'installed.apk'
            apk.write_bytes(b'candidate bytes')
            old = updater.Apk(updater.PACKAGE, 1, '1.0.0', frozenset({'fixture'}), {'appId': 'fixture', 'signingSecret': 'fixture'})
            new = updater.Apk(updater.PACKAGE, 2, '1.0.1', old.certificates, old.configuration)
            pulls = iter([b'original bytes', b'candidate bytes'])
            def pull(adb, serial, path):
                path.write_bytes(next(pulls))
            def command(args):
                if 'getprop' in args:
                    return '1'
                if 'get-state' in args:
                    return 'device'
                return 'Success'
            args = SimpleNamespace(serial='emulator-fixture', fixture_test=True, apk=apk, archive_dir=root / 'archive', check_only=False, no_launch=True)
            with patch.object(updater, 'tools', return_value=('adb', 'aapt', 'signer')), \
                    patch.object(updater, 'run', side_effect=command), patch.object(updater, 'uid', return_value=10001), \
                    patch.object(updater, 'installed_apk', side_effect=pull), \
                    patch.object(updater, 'identity', side_effect=lambda path, *a, **kw: old if path.read_bytes() == b'original bytes' else new):
                updater.update(args)
            self.assertEqual([b'original bytes'], [p.read_bytes() for p in args.archive_dir.glob('previous-*')])
            self.assertEqual([b'candidate bytes'], [p.read_bytes() for p in args.archive_dir.glob('candidate-*')])

    def media_tree(self, root):
        (root / 'docs/media').mkdir(parents=True)
        (root / 'src').mkdir()
        (root / 'docs/media/first-use-01.jpg').write_bytes(b'original screenshot')
        (root / 'src/media.json').write_text('{}')
        (root / 'src/transcripts.json').write_text('original transcript')

    def test_failed_capture_probe_preserves_existing_gallery_and_metadata(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            self.media_tree(root)
            (root / 'scripts').mkdir()
            script = root / 'scripts/process-media.py'
            shutil.copyfile(SCRIPTS / 'process-media.py', script)
            policy = dict(revision=1, chapters=[dict(id='first-use', scenes=[{}])])
            raw = json.dumps(policy).encode()
            (root / 'src/video-scripts.json').write_bytes(raw)
            capture = root / 'captures/scenario'
            capture.mkdir(parents=True)
            (capture / 'complete.json').write_text(json.dumps(dict(passed=True, fictional=True, nativeTapOverlay=True,
                inputMarkerVersion=2, storyboardRevision=1, recordingMode='recording', smsPreference='SMS',
                manualBankSmsTyping=False, chapter='first-use', scenario=1, scriptSha256=hashlib.sha256(raw).hexdigest())))
            def catalog(path):
                return {'languages': {'es': {'chapters': [{'id': 'first-use'}]}}} if path.name == 'content.json' else {'languages': {'es': {}}}
            with patch('translation_catalog.load_catalog', side_effect=catalog), \
                    patch.object(sys, 'argv', [str(script), '--captures', str(root / 'captures')]), \
                    patch('subprocess.check_output', side_effect=RuntimeError('Unreadable capture')):
                with self.assertRaisesRegex(RuntimeError, 'Unreadable capture'):
                    runpy.run_path(str(script), run_name='__main__')
            self.assertEqual(b'original screenshot', (root / 'docs/media/first-use-01.jpg').read_bytes())
            self.assertEqual('{}', (root / 'src/media.json').read_text())

    def test_failed_promotion_restores_gallery_and_both_metadata_files(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            self.media_tree(root)
            staging = root / 'staged'
            media = staging / 'media'
            media.mkdir(parents=True)
            (media / 'new.jpg').write_bytes(b'new')
            rename = Path.rename
            def promote(path, target):
                if path == staging / 'transcripts.json':
                    raise OSError('Promotion failed')
                return rename(path, target)
            with patch.object(Path, 'rename', promote), self.assertRaisesRegex(OSError, 'Promotion failed'):
                publish_media(media, root, {'new': True}, {'es': {}})
            self.assertEqual(b'original screenshot', (root / 'docs/media/first-use-01.jpg').read_bytes())
            self.assertFalse((root / 'docs/media/new.jpg').exists())
            self.assertEqual('{}', (root / 'src/media.json').read_text())
            self.assertEqual('original transcript', (root / 'src/transcripts.json').read_text())
