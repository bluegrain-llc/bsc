"""Timing telemetry must preserve test outcomes and whole-class coverage."""
from collections import Counter
import json
from pathlib import Path
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
from common import ROOT, read
from instrumentation import junit, results, shard


class InstrumentationTimingTest(unittest.TestCase):
    def status(self, code=0):
        return f'INSTRUMENTATION_STATUS: class=com.example.Check\nINSTRUMENTATION_STATUS: test=case\nINSTRUMENTATION_STATUS_CODE: {code}\n'

    def timing(self, milliseconds=1250):
        timing = dict(classname='com.example.Check', name='case', milliseconds=milliseconds)
        return 'INSTRUMENTATION_STATUS: ciTiming=' + json.dumps(timing) + '\nINSTRUMENTATION_STATUS_CODE: 2\n'

    def test_timing_before_or_after_result_retains_outcome_and_junit_duration(self):
        for output in [self.timing() + self.status(), self.status() + self.timing()]:
            cases = results(output)
            self.assertEqual(1, len(cases))
            self.assertEqual('passed', cases[0]['outcome'])
            self.assertEqual(1.25, cases[0]['seconds'])
            with tempfile.TemporaryDirectory() as temp:
                path = Path(temp) / 'junit.xml'
                junit(cases, path)
                self.assertEqual('1.25', ET.parse(path).find('testcase').get('time'))

    def test_timing_alone_cannot_create_a_pass_or_change_failure_or_skip(self):
        self.assertEqual([], results(self.timing()))
        for code, outcome in [(-2, 'failed'), (-3, 'skipped'), (-4, 'skipped')]:
            cases = results(self.status(code) + self.timing())
            self.assertEqual(outcome, cases[0]['outcome'])

    def test_negative_or_nonfinite_timing_is_rejected(self):
        for duration in [-1, float('nan'), float('inf')]:
            with self.subTest(duration=duration), self.assertRaises(ValueError):
                results(self.status() + self.timing(duration))

    def test_measured_costs_balance_expensive_classes_instead_of_equal_test_counts(self):
        selected = ['Many#a', 'Many#b', 'Many#c', 'Slow#a', 'Medium#a', 'Small#a']
        timings = {'Many': dict(methods=3, seconds=1), 'Slow': dict(methods=1, seconds=10),
                   'Medium': dict(methods=1, seconds=8)}
        def maximum(profile):
            costs = {'Many': 1, 'Slow': 10, 'Medium': 8, 'Small': 2}
            return max(sum(costs[c] for c in {t.split('#')[0] for t in shard(selected, i, 2, profile)})
                       for i in range(2))
        self.assertLess(maximum(timings), maximum(None))

    def test_four_measured_shards_cover_every_available_test_once_on_all_apis(self):
        inventory = read(ROOT / 'scripts/ci/offline-tests.json')
        timings = read(ROOT / 'scripts/ci/offline-timings.json')['classes']
        for api in [26, 35, 36]:
            selected = [t for t in inventory['tests'] if api >= inventory['minimumApi'].get(t, 26)]
            parts = [shard(selected, i, 4, timings) for i in range(4)]
            self.assertEqual(Counter(selected), Counter(t for part in parts for t in part))
            owners = [{t.split('#')[0] for t in part} for part in parts]
            self.assertEqual(sum(map(len, owners)), len(set.union(*owners)))
            self.assertEqual(parts, [shard(selected, i, 4, timings) for i in range(4)])

    def test_invalid_duration_weights_fail(self):
        for duration in [-1, 0, float('nan'), float('inf')]:
            with self.subTest(duration=duration), self.assertRaises(ValueError):
                shard(['Class#case'], 0, 1, {'Class': dict(methods=1, seconds=duration)})
