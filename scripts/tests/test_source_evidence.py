"""A fresh combined checkout retains verified capture evidence without old history."""
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import source_evidence


class HistoricalCaptureEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.archive = self.root / 'src/historical-media'
        shutil.copytree(source_evidence.ROOT / 'src/historical-media', self.archive)

    def test_fresh_checkout_without_any_git_history_validates_all_original_events(self):
        with patch('subprocess.check_output', side_effect=AssertionError('Historical Git objects are unavailable')):
            media = source_evidence.load_json(source_evidence.SOURCE, 'src/media.json', root=self.root)
            self.assertEqual(14, len(media))
            for chapter in media:
                document = source_evidence.load_json(source_evidence.SOURCE,
                    f'docs/media/events/{chapter}.json', root=self.root)
                self.assertTrue(document['events'])
        self.assertFalse((self.root / '.git').exists())

    def test_changed_json_or_manifest_cannot_replace_original_capture_evidence(self):
        path = self.archive / 'events/first-use.json'
        path.write_bytes(path.read_bytes() + b' ')
        with self.assertRaisesRegex(ValueError, 'original pinned Git blob'):
            source_evidence.load_json(source_evidence.SOURCE, 'docs/media/events/first-use.json', root=self.root)
        manifest = self.archive / 'manifest.json'
        manifest.write_bytes(manifest.read_bytes() + b' ')
        with self.assertRaisesRegex(ValueError, 'reviewed import'):
            source_evidence.load_json(source_evidence.SOURCE, 'src/media.json', root=self.root)

    def test_unpinned_commit_or_path_cannot_supply_capture_evidence(self):
        for ref, path in [('a' * 40, 'src/media.json'), (source_evidence.SOURCE, '../outside.json')]:
            with self.subTest(ref=ref, path=path), self.assertRaises(ValueError):
                source_evidence.load_json(ref, path, root=self.root)


if __name__ == '__main__':
    unittest.main()
