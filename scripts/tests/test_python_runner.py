"""Exercise real child processes, concurrency limits and runner failure propagation."""
from pathlib import Path
import subprocess
import sys
import tempfile
import textwrap
import unittest


RUNNER = Path(__file__).resolve().parents[1] / 'ci/python-tests.py'


class PythonRunnerTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.directory = Path(temporary.name)

    def module(self, name, source):
        (self.directory / name).write_text(textwrap.dedent(source))

    def run_tests(self, workers=2):
        return subprocess.run(
            [sys.executable, str(RUNNER), '--start-directory', str(self.directory),
             '--workers', str(workers)], capture_output=True, text=True, timeout=30)

    def test_two_children_overlap_and_later_modules_wait_for_a_slot(self):
        # Each pair must start together; the second pair may start only after
        # one of the first two modules has exited. No elapsed-time speed assertion.
        for index in range(4):
            self.module(f'test_{index}.py', f'''
                from pathlib import Path
                import time
                import unittest

                class Fixture(unittest.TestCase):
                    def test_overlap(self):
                        root = Path(__file__).parent
                        (root / 'started-{index}').touch()
                        if {index} >= 2:
                            self.assertTrue(any((root / f'done-{{i}}').exists() for i in range(2)))
                        deadline = time.monotonic() + 10
                        while not (root / 'started-{index ^ 1}').exists():
                            if time.monotonic() > deadline:
                                self.fail('peer never ran concurrently')
                            time.sleep(0.01)
                        (root / 'done-{index}').touch()
            ''')
        result = self.run_tests()
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn('4 test modules completed; 0 failed.', result.stdout)

    def test_failed_tests_and_import_errors_fail_without_omitting_other_modules(self):
        for failure in ["self.fail('fixture failure')", "raise RuntimeError('fixture import error')"]:
            with self.subTest(failure=failure):
                source = ('import unittest\nclass Fixture(unittest.TestCase):\n'
                          '    def test_failure(self):\n        ' + failure + '\n')
                if 'import error' in failure:
                    source = failure + '\n'
                self.module('test_a.py', source)
                self.module('test_b.py', '''
                    import unittest
                    class Fixture(unittest.TestCase):
                        def test_success(self):
                            print('second module ran')
                ''')
                result = self.run_tests(workers=1)
                self.assertNotEqual(0, result.returncode)
                self.assertIn('second module ran', result.stdout)
                self.assertIn('2 test modules completed; 1 failed.', result.stdout)
                self.assertIn('fixture failure' if 'self.fail' in failure else 'fixture import error', result.stdout)

    def test_empty_discovery_fails(self):
        result = self.run_tests()
        self.assertEqual(2, result.returncode)
        self.assertIn('No test modules found', result.stderr)

    def test_nonpositive_workers_fail_before_starting_tests(self):
        self.module('test_failure.py', "raise RuntimeError('must not import')\n")
        for workers in [0, -1]:
            with self.subTest(workers=workers):
                result = self.run_tests(workers)
                self.assertEqual(2, result.returncode)
                self.assertIn('workers must be at least 1', result.stderr)
                self.assertNotIn('must not import', result.stdout + result.stderr)
