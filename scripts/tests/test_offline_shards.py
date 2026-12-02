"""Sharding must preserve every reviewed test and its class process boundary."""
from collections import Counter
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
from common import ROOT, read
from instrumentation import batches, shard


class OfflineShardTest(unittest.TestCase):
    def test_balances_whole_classes_without_reordering_selected_methods(self):
        selected = ['Tiny#z', 'Large#b', 'Medium#c', 'Large#a', 'Medium#a', 'Large#d', 'Large#c']
        self.assertEqual(['Large#b', 'Large#a', 'Large#d', 'Large#c'], shard(selected, 0, 2))
        self.assertEqual(['Tiny#z', 'Medium#c', 'Medium#a'], shard(selected, 1, 2))
        self.assertEqual(selected, shard(selected, 0, 1))

    def test_every_supported_api_partitions_its_complete_reviewed_inventory(self):
        inventory = read(ROOT / 'scripts/ci/offline-tests.json')
        for api in [26, 35, 36]:
            with self.subTest(api=api):
                selected = [t for t in inventory['tests'] if api >= inventory['minimumApi'].get(t, 26)]
                before = selected.copy()
                parts = [shard(selected, i, 2) for i in range(2)]
                self.assertEqual(Counter(selected), Counter(t for part in parts for t in part))
                self.assertTrue(set(parts[0]).isdisjoint(parts[1]))
                owners = [{t.split('#')[0] for t in part} for part in parts]
                self.assertTrue(owners[0].isdisjoint(owners[1]))
                self.assertEqual(parts, [shard(selected, i, 2) for i in range(2)])
                self.assertEqual(before, selected)
                for part in parts:
                    self.assertEqual(part, [t for t in selected if t in set(part)])

    def test_legacy_pdf_methods_keep_individual_instrumentation_processes(self):
        selected = ['StatementPdfTest#bad', 'StatementPdfTest#good', 'Other#a', 'Other#b', 'Other#c']
        parts = [shard(selected, i, 2) for i in range(2)]
        pdf = next(part for part in parts if 'StatementPdfTest#bad' in part)
        self.assertEqual([['StatementPdfTest#bad'], ['StatementPdfTest#good']], batches(pdf, 26))
        self.assertEqual([['StatementPdfTest#bad', 'StatementPdfTest#good']], batches(pdf, 35))

    def test_invalid_or_empty_shards_fail_instead_of_silently_skipping_tests(self):
        for index, count in [(-1, 2), (2, 2), (0, 0), (0, -1), (0, 3)]:
            with self.subTest(index=index, count=count), self.assertRaises(ValueError):
                shard(['One#a', 'Two#b'], index, count)
        with self.assertRaises(ValueError):
            shard([], 0, 1)
        self.assertEqual(['ReleaseCompatibilityTest#pages'], shard(['ReleaseCompatibilityTest#pages'], 0, 1))

    def test_six_shards_split_only_large_classes_and_keep_every_method_once(self):
        inventory = read(ROOT / 'scripts/ci/offline-tests.json')
        timings = read(ROOT / 'scripts/ci/offline-timings.json')['classes']
        split = ['LiveScreenTest', 'LanguageIntegrationTest', 'AccountSourceScreenTest']
        for api in [26, 35, 36]:
            selected = [t for t in inventory['tests'] if api >= inventory['minimumApi'].get(t, 26)]
            parts = [shard(selected, i, 6, timings, split) for i in range(6)]
            self.assertEqual(Counter(selected), Counter(t for part in parts for t in part))
            for name in {test.split('#')[0] for test in selected}:
                owners = [i for i, part in enumerate(parts) if any(t.split('#')[0] == name for t in part)]
                if name in split:
                    self.assertGreater(len(owners), 1)
                else:
                    self.assertEqual(1, len(owners))
            self.assertEqual(parts, [shard(selected, i, 6, timings, split) for i in range(6)])
            for part in parts:
                self.assertEqual(part, [test for test in selected if test in set(part)])

    def test_measured_method_costs_balance_independently_of_class_average(self):
        selected = ['Large#slow', 'Large#fast', 'Other#one']
        timings = {'Large': dict(methods=2, seconds=12), 'Other': dict(methods=1, seconds=8)}
        methods = {'Large#slow': 11, 'Large#fast': 1}
        self.assertEqual(['Large#slow'], shard(selected, 0, 2, timings, ['Large'], methods))
        self.assertEqual(['Large#fast', 'Other#one'], shard(selected, 1, 2, timings, ['Large'], methods))
        for duration in [-1, 0, float('inf'), float('nan')]:
            with self.assertRaises(ValueError):
                shard(selected, 0, 2, timings, ['Large'], {'Large#slow': duration})

    def test_startup_cost_is_charged_once_per_class_on_each_worker(self):
        selected = ['Large#a', 'Large#b', 'Other#a']
        measured = {'Large': dict(methods=2, seconds=22, batches=1),
                    'Other': dict(methods=1, seconds=3, batches=1)}
        methods = {'Large#a': 1, 'Large#b': 1, 'Other#a': 3}
        self.assertEqual(['Large#a', 'Large#b'], shard(selected, 1, 2, measured, ['Large'], methods))
        self.assertEqual(['Other#a'], shard(selected, 0, 2, measured, ['Large'], methods))
        for count in [0, -1, True, 1.5]:
            measured['Large']['batches'] = count
            with self.subTest(count=count), self.assertRaises(ValueError):
                shard(selected, 0, 2, measured, ['Large'], methods)
