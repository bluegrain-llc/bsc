import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile

spec = importlib.util.spec_from_file_location('play_release', Path(__file__).parents[1] / 'check-play-release.py')
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)
BASE = '''<manifest xmlns:android="http://schemas.android.com/apk/res/android"><uses-sdk android:targetSdkVersion="36"/><application android:allowBackup="false" android:usesCleartextTraffic="false"><activity android:name=".MainActivity"/></application></manifest>'''

class ReleaseGateTest(unittest.TestCase):
    def archive(self, entries):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'fixture.zip'
            with zipfile.ZipFile(path, 'w') as archive:
                for name, data in entries.items():
                    archive.writestr(name, data)
            module.check_archive(path)

    def test_apk_and_bundle_assets_allow_only_reviewed_inputs(self):
        for prefix in ('assets/', 'base/assets/'):
            self.archive({prefix + 'dexopt/baseline.prof': b'fake-profile'})
            self.archive({prefix + 'bank-integration.json': '{"appId":"synthetic","signingSecret":"fixture"}'})
            for name in ('client-config.json', 'www/original.js', 'original-logo.png'):
                with self.subTest(prefix=prefix, name=name), self.assertRaises(AssertionError):
                    self.archive({prefix + name: b'fixture'})

    def test_malformed_integration_does_not_leak_values(self):
        for content in ('sensitive-invalid-json', '{"appId":"sensitive"}',
                        '{"appId":"sensitive","signingSecret":123}',
                        '{"appId":"sensitive","signingSecret":" "}'):
            with self.assertRaises(AssertionError) as failure:
                self.archive({'assets/bank-integration.json': content})
            self.assertNotIn('sensitive', str(failure.exception))

    def check(self, text):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'AndroidManifest.xml'
            path.write_text(text)
            module.check_manifest(path)

    def test_release_manifest_passes(self):
        self.check(BASE)

    def test_unsafe_manifest_variants_fail(self):
        variants = [
            BASE.replace('targetSdkVersion="36"', 'targetSdkVersion="35"'),
            BASE.replace('<application ', '<application android:debuggable="true" '),
            BASE.replace('allowBackup="false"', 'allowBackup="true"'),
            BASE.replace('usesCleartextTraffic="false"', 'usesCleartextTraffic="true"'),
            BASE.replace('.MainActivity', '.DemoActivity'),
            BASE.replace('</manifest>', '<instrumentation android:name="fixture"/></manifest>'),
        ]
        for permission in ['READ_SMS', 'RECEIVE_SMS', 'SEND_SMS', 'READ_CALL_LOG', 'MANAGE_EXTERNAL_STORAGE', 'QUERY_ALL_PACKAGES']:
            for tag in ['uses-permission', 'uses-permission-sdk-23']:
                variants.append(BASE.replace('<uses-sdk', f'<{tag} android:name="android.permission.{permission}"/><uses-sdk'))
        for value in variants:
            with self.subTest(manifest=value), self.assertRaises(AssertionError):
                self.check(value)

if __name__ == '__main__':
    unittest.main()
