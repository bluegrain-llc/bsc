"""Build-only worker selection must retain the guest-safe default and memory bound."""
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import common

wrapper = common.module('ci_gradle_wrapper', 'scripts/ci/gradle.py')


class GradleWorkersTest(unittest.TestCase):
    def test_opt_in_changes_only_the_worker_limit(self):
        with patch.object(wrapper.subprocess, 'call', return_value=0) as call:
            self.assertEqual(0, wrapper.main(['--console=plain', ':app:assembleDebug']))
            original = call.call_args.args[0]
            self.assertEqual(0, wrapper.main(['--build-workers=4', '--console=plain', ':app:assembleDebug']))
            selected = call.call_args.args[0]
        self.assertEqual('--max-workers=2', original[1])
        self.assertEqual('--max-workers=4', selected[1])
        self.assertEqual(original[:1] + original[2:], selected[:1] + selected[2:])
        self.assertIn('-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8', selected)
        self.assertEqual(1, sum(arg.startswith('--max-workers=') for arg in selected))

    def test_invalid_worker_limits_never_launch_gradle(self):
        with patch.object(wrapper.subprocess, 'call') as call:
            for value in ['0', '5', 'many']:
                with self.subTest(value=value), self.assertRaises(SystemExit):
                    wrapper.main(['--build-workers=' + value])
            call.assert_not_called()
        for value in [0, 5, True, '4']:
            with self.subTest(value=value), self.assertRaises(ValueError):
                common.gradle(workers=value)
