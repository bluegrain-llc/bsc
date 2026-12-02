"""Only complete passing API-specific test evidence may update balancing weights."""
from copy import deepcopy
from pathlib import Path
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
from common import read, write
from refresh_offline_timings import profile


class TimingRefreshTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.folder = Path(temp.name)
        self.inventory = dict(tests=['Large#one', 'Large#two', 'Other#one'], minimumApi={'Other#one': 33})
        for index, selected in enumerate([['Large#one'], ['Large#two', 'Other#one']]):
            folder = self.folder / str(index)
            write(folder / 'offline.json', dict(api=35, selected=selected, shard=dict(index=index, count=2),
                outcomes=dict(passed=len(selected), failed=0, skipped=0),
                batchTimings=[dict(tests=[test], seconds=2) for test in selected]))
            xml = ET.Element('testsuite')
            for test in selected:
                name, method = test.split('#')
                ET.SubElement(xml, 'testcase', classname='com.santacruz.modern.' + name, name=method, time='1.5')
            ET.ElementTree(xml).write(folder / 'junit.xml')
        self.source = 'https://github.com/bluegrain-llc/bsc/actions/runs/123'

    def refresh(self, api=35):
        return profile(self.folder, api, self.source, self.inventory)

    def test_complete_reports_retain_method_and_combined_class_costs(self):
        result = self.refresh()
        self.assertEqual(self.source, result['source'])
        self.assertEqual({'Large': dict(methods=2, seconds=4, batches=2), 'Other': dict(methods=1, seconds=2, batches=1)}, result['classes'])
        self.assertEqual({test: 1.5 for test in self.inventory['tests']}, result['tests'])

    def test_missing_duplicate_failed_or_mixed_api_shards_cannot_refresh(self):
        path = self.folder / '0/offline.json'
        original = read(path)
        for change in [dict(api=26), dict(shard=dict(index=1, count=2)), dict(shard=dict(index=0, count=3)),
                       dict(outcomes=dict(passed=0, failed=1, skipped=0)), dict(selected=[])]:
            with self.subTest(change=change):
                write(path, original | change)
                with self.assertRaises(ValueError):
                    self.refresh()
        path.unlink()
        with self.assertRaises(ValueError):
            self.refresh()

    def test_failed_skipped_duplicate_missing_or_invalid_junit_cases_cannot_refresh(self):
        path = self.folder / '0/junit.xml'
        original = ET.parse(path).getroot()
        for mode in ['failure', 'skipped', 'duplicate', 'missing', 'nan', 'negative']:
            root = deepcopy(original)
            if mode in ['failure', 'skipped']:
                ET.SubElement(root[0], mode)
            elif mode == 'duplicate':
                root.append(deepcopy(root[0]))
            elif mode == 'missing':
                root.remove(root[0])
            else:
                root[0].set('time', 'nan' if mode == 'nan' else '-1')
            ET.ElementTree(root).write(path)
            with self.subTest(mode=mode), self.assertRaises(ValueError):
                self.refresh()

    def test_batches_and_api_specific_inventory_cannot_drop_cases(self):
        with self.assertRaises(ValueError):
            self.refresh(api=26)
        path = self.folder / '0/offline.json'
        value = read(path)
        write(path, value | {'batchTimings': []})
        with self.assertRaisesRegex(ValueError, 'batches'):
            self.refresh()
