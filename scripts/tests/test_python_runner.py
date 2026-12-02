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

    def test_cases_in_one_module_overlap_with_only_two_worker_processes(self):
        methods = []
        for index in range(4):
            methods.append(textwrap.indent(textwrap.dedent(f'''
                def test_{index}(self):
                    root = Path(__file__).parent
                    (root / 'started-{index}').write_text(str(os.getpid()))
                    if {index} >= 2:
                        self.assertTrue(any((root / f'done-{{i}}').exists() for i in range(2)))
                    deadline = time.monotonic() + 10
                    while not (root / 'started-{index ^ 1}').exists():
                        if time.monotonic() > deadline:
                            self.fail('peer never ran concurrently')
                        time.sleep(0.01)
                    (root / 'done-{index}').touch()
            '''), '    '))
        self.module('test_cases.py', 'from pathlib import Path\nimport os, time, unittest\n'
                    'class Fixture(unittest.TestCase):\n' + ''.join(methods))
        result = self.run_tests()
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn('4 tests completed across 2 workers; 0 failed workers.', result.stdout)
        self.assertEqual(2, len({(self.directory / f'started-{i}').read_text() for i in range(4)}))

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
                self.assertIn('2 tests completed across 1 workers; 1 failed workers.', result.stdout)
                self.assertIn('fixture failure' if 'self.fail' in failure else 'fixture import error', result.stdout)

    def test_empty_discovery_fails(self):
        result = self.run_tests()
        self.assertEqual(2, result.returncode)
        self.assertIn('No test modules found', result.stderr)

    def test_a_child_exiting_without_reporting_is_not_a_pass(self):
        self.module('test_exit.py', '''
            import os, unittest
            class Fixture(unittest.TestCase):
                def test_exit(self):
                    os._exit(0)
        ''')
        result = self.run_tests()
        self.assertEqual(1, result.returncode)
        self.assertIn('Test inventory verification failed', result.stderr)

    def test_duplicate_test_ids_are_rejected(self):
        self.module('test_duplicates.py', '''
            import unittest
            class Fixture(unittest.TestCase):
                def test_example(self):
                    pass
            def load_tests(loader, suite, pattern):
                return unittest.TestSuite([Fixture('test_example'), Fixture('test_example')])
        ''')
        result = self.run_tests()
        self.assertEqual(1, result.returncode)
        self.assertIn('execute each exactly once', result.stderr)

    def test_package_tests_are_discovered_and_executed_once(self):
        package = self.directory / 'nested'
        package.mkdir()
        (package / '__init__.py').write_text('')
        (package / 'test_nested.py').write_text(
            'import unittest\nclass Fixture(unittest.TestCase):\n'
            '    def test_example(self):\n        print("nested case ran")\n')
        result = self.run_tests()
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertEqual(1, result.stdout.count('nested case ran'))
        self.assertIn('1 tests completed across 2 workers; 0 failed workers.', result.stdout)

    def test_nonpositive_workers_fail_before_starting_tests(self):
        self.module('test_failure.py', "raise RuntimeError('must not import')\n")
        for workers in [0, -1]:
            with self.subTest(workers=workers):
                result = self.run_tests(workers)
                self.assertEqual(2, result.returncode)
                self.assertIn('workers must be at least 1', result.stderr)
                self.assertNotIn('must not import', result.stdout + result.stderr)
