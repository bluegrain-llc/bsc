"""Snapshot clones retain the clean source and reject incompatible guests."""
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
from clean_snapshots import clone, export, require_restored
from common import read, write


class CleanSnapshotTest(unittest.TestCase):
    def test_cold_fallback_or_retried_boot_cannot_claim_snapshot_success(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            log = folder / 'emulator.log'
            for text in ['', "Failed to load snapshot 'bsc-clean'", 'Boot completed in 15428 ms']:
                log.write_text(text)
                with self.assertRaises(ValueError):
                    require_restored(folder)
            log.write_text("Snapshot 'bsc-clean' loaded in 1234 ms")
            require_restored(folder)
            (folder / 'emulator-attempt-1.log').write_text('failed boot')
            with self.assertRaises(ValueError):
                require_restored(folder)

    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.sdk = self.root / 'sdk'
        self.image = 'system-images;android-35;default;x86_64'
        for path in ['emulator/package.xml', 'system-images/android-35/default/x86_64/package.xml']:
            file = self.sdk / path
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text('pinned SDK revision')
        self.source = self.root / 'source'
        snapshot = self.source / 'guest.avd/snapshots/bsc-clean'
        snapshot.mkdir(parents=True)
        (snapshot / 'ram.bin').write_bytes(b'clean pre-installation memory')
        (self.source / 'guest.avd/userdata').write_bytes(b'clean disk')
        (self.source / 'guest.avd/hardware-qemu.ini.lock').mkdir()
        (self.source / 'bsc-ci-fixture.ini').write_text('path=/old/guest.avd\n')
        self.template = self.root / 'template'

    def export(self):
        export(self.source, self.template, 'bsc-ci-fixture', self.sdk, 35, self.image)

    def test_independent_clones_rebase_paths_and_do_not_share_guest_writes(self):
        self.export()
        for name in ['first', 'second']:
            target = self.root / name
            target.mkdir(mode=0o700)
            self.assertEqual('bsc-ci-fixture', clone(self.template, target, self.sdk, 35, self.image))
            self.assertEqual(b'clean disk', (target / 'guest.avd/userdata').read_bytes())
            self.assertIn('path=' + str(target / 'guest.avd'), (target / 'bsc-ci-fixture.ini').read_text())
            self.assertFalse((target / 'guest.avd/hardware-qemu.ini.lock').exists())
            (target / 'guest.avd/userdata').write_bytes(b'fictional installed-app state')
        self.assertEqual(b'clean disk', (self.template / 'guest.avd/userdata').read_bytes())

    def test_missing_saved_snapshot_cannot_be_exported(self):
        (self.source / 'guest.avd/snapshots/bsc-clean').rename(self.source / 'guest.avd/snapshots/other')
        with self.assertRaises(ValueError):
            self.export()
        self.assertFalse(self.template.exists())

    def test_api_image_revision_and_unsafe_name_fail_before_cloning(self):
        self.export()
        target = self.root / 'target'
        target.mkdir()
        for api, image in [(26, self.image), (35, 'system-images;android-35;google_apis;x86_64')]:
            with self.subTest(api=api, image=image), self.assertRaises((ValueError, FileNotFoundError)):
                clone(self.template, target, self.sdk, api, image)
        manifest = read(self.template / 'clean-template.json')
        for name in ['../owner', 'bsc-ci-name/other', 'ordinary-device']:
            write(self.template / 'clean-template.json', manifest | {'avd': name})
            with self.assertRaises(ValueError):
                clone(self.template, target, self.sdk, 35, self.image)
        write(self.template / 'clean-template.json', manifest)
        (self.sdk / 'emulator/package.xml').write_text('different emulator')
        with self.assertRaises(ValueError):
            clone(self.template, target, self.sdk, 35, self.image)
        self.assertEqual([], list(target.iterdir()))
