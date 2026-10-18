import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile


spec = importlib.util.spec_from_file_location('check_live_apk', Path(__file__).resolve().parents[1] / 'check-live-apk.py')
checker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checker)


class LiveApkTest(unittest.TestCase):
    def check(self, entries):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / 'fictional.apk'
            with zipfile.ZipFile(path, 'w') as apk:
                for name, value in entries.items():
                    apk.writestr(name, value)
            checker.check_live_apk(path)

    def test_missing_configuration_is_rejected(self):
        with self.assertRaisesRegex(ValueError, 'no bank connection configuration'):
            self.check({})

    def test_malformed_configuration_is_rejected_without_disclosing_values(self):
        for value in ['{"appId":"fake-sensitive"}', '{"appId":"fake-sensitive","signingSecret":" "}', 'fake-sensitive', '[]']:
            with self.subTest(value=value), self.assertRaisesRegex(ValueError, '^APK bank connection configuration is invalid\\.$'):
                self.check({'assets/bank-integration.json': value})

    def test_configured_apk_passes(self):
        self.check({'assets/bank-integration.json': '{"appId":"fictional-app","signingSecret":"fictional-secret"}'})

    def test_legacy_asset_is_rejected(self):
        with self.assertRaisesRegex(ValueError, 'Legacy client configuration'):
            self.check({'assets/client-config.json': '{}'})


if __name__ == '__main__':
    unittest.main()
