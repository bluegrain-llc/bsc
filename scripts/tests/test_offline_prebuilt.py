"""Prebuilt mode must reject missing or configured artifacts before installation."""
from pathlib import Path
import io
import runpy
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common


class OfflinePrebuiltTest(unittest.TestCase):
    def test_invalid_artifacts_cannot_start_instrumentation_or_install(self):
        for asset in [None, 'assets/bank-integration.json', 'assets/client-config.json']:
            with self.subTest(asset=asset), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                apks = [root / 'app/build/outputs/apk/debug/app-debug.apk',
                        root / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']
                for apk in apks:
                    apk.parent.mkdir(parents=True)
                    with zipfile.ZipFile(apk, 'w') as archive:
                        archive.writestr('AndroidManifest.xml', b'fixture')
                        if asset and apk == apks[0]:
                            archive.writestr(asset, '{}')
                if asset is None:
                    apks[1].unlink()
                commands = []

                def run(command, **kwargs):
                    commands.append(list(map(str, command)))
                    return {'ro.kernel.qemu': '1', 'ro.build.version.sdk': '35'}.get(str(command[-1]), '')

                argv = ['offline.py', '--prebuilt', '--serial', 'emulator-5590', '--output', str(root / 'reports')]
                inventory = {'tests': ['Fixture#test'], 'minimumApi': {}}
                with patch.object(sys, 'argv', argv), patch.object(common, 'ROOT', root), \
                        patch.object(common, 'read', side_effect=lambda path: {'classes': {}} if path.name == 'offline-timings.json' else inventory), \
                        patch.object(common, 'run', side_effect=run), patch.object(common, 'gradle') as gradle, \
                        patch('subprocess.run') as process, patch('sys.stderr', new_callable=io.StringIO) as errors, self.assertRaises(SystemExit):
                    runpy.run_path(str(Path(__file__).resolve().parents[1] / 'ci/offline.py'), run_name='__main__')
                self.assertIn('unconfigured APKs' if asset else 'Build both debug APKs', errors.getvalue())
                gradle.assert_not_called()
                process.assert_not_called()
                self.assertFalse(any('install' in command for command in commands))
