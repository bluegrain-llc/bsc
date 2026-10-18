import importlib.util
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile


spec = importlib.util.spec_from_file_location('update_app', Path(__file__).resolve().parents[1] / 'update-app.py')
updater = importlib.util.module_from_spec(spec)
sys.modules[spec.name] = updater
spec.loader.exec_module(updater)


class UpdateAppTest(unittest.TestCase):
    def apk(self, code=30, name='1.12.3', certificates=frozenset({'fixture-certificate'}), configuration=None, package=updater.PACKAGE):
        return updater.Apk(package, code, name, certificates,
            {'appId': 'fixture-app', 'signingSecret': 'fixture-secret'} if configuration is None else configuration)

    def test_compatible_update_preserves_configuration(self):
        updater.validate_transition(self.apk(), self.apk(code=31))

    def test_missing_configuration_can_be_repaired(self):
        installed = self.apk()
        installed.configuration = None
        updater.validate_transition(installed, self.apk(code=31))

    def test_missing_or_changed_configuration_is_rejected(self):
        for configuration in ({}, {'appId': 'different-app', 'signingSecret': 'different-secret'}):
            with self.subTest(configuration=bool(configuration)), self.assertRaises(ValueError):
                updater.validate_transition(self.apk(), self.apk(code=31, configuration=configuration))

    def test_signing_or_package_changes_are_rejected(self):
        for candidate in (self.apk(code=31, certificates=frozenset({'other-certificate'})),
                self.apk(code=31, certificates=frozenset()), self.apk(code=31, package='different.package')):
            with self.assertRaises(ValueError):
                updater.validate_transition(self.apk(), candidate)

    def test_code_or_application_version_cannot_go_backwards(self):
        for candidate in (self.apk(code=29), self.apk(code=30), self.apk(code=31, name='1.11.0')):
            with self.assertRaises(ValueError):
                updater.validate_transition(self.apk(), candidate)

    def test_configuration_never_appears_in_identity_logs(self):
        self.assertNotIn('fixture-secret', repr(self.apk()))
        self.assertNotIn('fixture-app', repr(self.apk()))

    def test_legacy_installed_configuration_cannot_silently_disappear(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / 'legacy.apk'
            with zipfile.ZipFile(path, 'w') as archive:
                archive.writestr('assets/client-config.json', '{}')
            output = ["package: name='com.santacruz.modern' versionCode='1' versionName='1.0.0'",
                'Signer #1 certificate SHA-256 digest: fixture-certificate']
            with patch.object(updater, 'run', side_effect=output), self.assertRaisesRegex(ValueError, 'explicit migration'):
                updater.identity(path, 'aapt', 'apksigner', allow_missing=True)

    def test_archive_preserves_candidate_bytes_and_private_permissions(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / 'fixture.apk'
            source.write_bytes(b'fictional configured APK')
            archive = Path(folder) / 'private-archive'
            retained = updater.retain_apk(archive, source, 'candidate-31')
            self.assertEqual(source.read_bytes(), retained.read_bytes())
            self.assertEqual(0o700, archive.stat().st_mode & 0o777)
            self.assertEqual(0o600, retained.stat().st_mode & 0o777)
            self.assertEqual(retained, updater.retain_apk(archive, source, 'candidate-31'))
            retained.write_bytes(b'incomplete copy')
            with self.assertRaisesRegex(ValueError, 'incomplete or changed'):
                updater.retain_apk(archive, source, 'candidate-31')

    def test_configured_archive_cannot_be_written_inside_repository(self):
        with self.assertRaisesRegex(ValueError, 'outside the repository'):
            updater.retain_apk(updater.ROOT / 'artifacts', Path('unused.apk'), 'candidate')


if __name__ == '__main__':
    unittest.main()
