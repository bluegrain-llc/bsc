"""CPU affinity, visible cgroup quotas and explicit Python test worker policies."""
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import python_workers as policy


class PythonWorkersTest(unittest.TestCase):
    def test_automatic_selection_scales_down_and_obeys_the_cap(self):
        for cpus in [1, 2, 4, 8, 32]:
            with self.subTest(cpus=cpus), patch.object(policy, 'available_cpus', return_value=cpus):
                self.assertEqual(min(cpus, 4), policy.worker_count('auto', 4))
                self.assertEqual(min(cpus, 8), policy.worker_count('auto', 8))

    def test_available_count_uses_the_tightest_detected_limit(self):
        with patch.object(policy.os, 'cpu_count', return_value=64), \
                patch.object(policy.os, 'process_cpu_count', return_value=12, create=True), \
                patch.object(policy.os, 'sched_getaffinity', return_value=set(range(8)), create=True), \
                patch.object(policy, 'quota_limits', return_value=[4, 2]):
            self.assertEqual(2, policy.available_cpus())
        with patch.object(policy.os, 'cpu_count', return_value=64), \
                patch.object(policy.os, 'process_cpu_count', return_value=None, create=True), \
                patch.object(policy.os, 'sched_getaffinity', return_value={0, 1}, create=True), \
                patch.object(policy, 'quota_limits', return_value=[]):
            self.assertEqual(2, policy.available_cpus())

    def test_unknown_cpu_information_falls_back_to_one(self):
        with patch.object(policy.os, 'cpu_count', return_value=None), \
                patch.object(policy.os, 'process_cpu_count', return_value=None, create=True), \
                patch.object(policy.os, 'sched_getaffinity', side_effect=OSError, create=True), \
                patch.object(policy, 'quota_limits', return_value=[]):
            self.assertEqual(1, policy.available_cpus())

    def test_v2_unlimited_leaf_respects_a_fractional_ancestor_quota(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            leaf = root / 'job/leaf'
            leaf.mkdir(parents=True)
            groups = root / 'membership'
            groups.write_text('0::/job/leaf\n')
            (leaf / 'cpu.max').write_text('max 100000\n')
            (leaf.parent / 'cpu.max').write_text('150000 100000\n')
            self.assertEqual([2], list(policy.quota_limits(root, groups)))

    def test_v1_cpu_controller_quota_and_ancestor_are_detected(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            leaf = root / 'cpu,cpuacct/job/leaf'
            leaf.mkdir(parents=True)
            groups = root / 'membership'
            groups.write_text('2:cpu,cpuacct:/job/leaf\n3:memory:/other\n')
            (leaf / 'cpu.cfs_quota_us').write_text('-1')
            (leaf / 'cpu.cfs_period_us').write_text('100000')
            (leaf.parent / 'cpu.cfs_quota_us').write_text('50000')
            (leaf.parent / 'cpu.cfs_period_us').write_text('100000')
            self.assertEqual([1], list(policy.quota_limits(root, groups)))

    def test_missing_malformed_or_unlimited_quotas_do_not_invent_a_limit(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            for quota in ['max 100000', 'invalid values', '100000 0', '-1 100000', '0 100000', '100000']:
                with self.subTest(quota=quota):
                    (root / 'cpu.max').write_text(quota)
                    self.assertEqual([], list(policy.quota_limits(root, root / 'absent')))

    def test_explicit_counts_bypass_automatic_detection_for_benchmarks(self):
        with patch.object(policy, 'available_cpus', side_effect=AssertionError('Explicit override')):
            self.assertEqual(8, policy.worker_count('8', 4))
            self.assertEqual(0, policy.worker_count('0', 4, allow_serial=True))
            for invalid in ['0', '-1', 'many']:
                with self.subTest(value=invalid), self.assertRaises(ValueError):
                    policy.worker_count(invalid, 4)

    def test_environment_controls_auto_cap_and_explicit_override(self):
        with patch.dict(os.environ, {'BSC_PYTHON_TEST_WORKERS': 'auto',
                                    'BSC_PYTHON_TEST_MAX_WORKERS': '2'}), \
                patch.object(policy, 'available_cpus', return_value=16):
            self.assertEqual(2, policy.worker_count())
            with patch.dict(os.environ, BSC_PYTHON_TEST_WORKERS='8'):
                self.assertEqual(8, policy.worker_count())
                self.assertEqual(3, policy.worker_count(3))

    def test_invalid_caps_fail(self):
        for cap in ['0', '-1', 'many']:
            with self.subTest(cap=cap), self.assertRaisesRegex(ValueError, 'worker cap'):
                policy.worker_count('auto', cap)
