#!/usr/bin/env python3
"""Partition unittest cases across persistent asyncio-managed worker processes."""
import argparse
import asyncio
import json
from pathlib import Path
import sys
import tempfile
import unittest
from python_workers import worker_count


ROOT = Path(__file__).resolve().parents[2]


def cases(suite):
    for item in suite:
        if isinstance(item, unittest.TestSuite):
            yield from cases(item)
        else:
            yield item


def worker(directory, index, workers, report):
    discovered = sorted(cases(unittest.TestLoader().discover(str(directory))), key=lambda case: case.id())
    executed = []

    class Result(unittest.TextTestResult):
        def startTest(self, test):
            executed.append(test.id())
            super().startTest(test)

    selected = discovered[index::workers]
    result = unittest.TextTestRunner(resultclass=Result).run(unittest.TestSuite(selected))
    report.write_text(json.dumps(dict(discovered=[case.id() for case in discovered], executed=executed)))
    return int(not result.wasSuccessful())


async def run_worker(directory, index, workers, report):
    process = await asyncio.create_subprocess_exec(
        sys.executable, str(Path(__file__).resolve()), '--start-directory', str(directory),
        '--workers', str(workers), '--worker-index', str(index), '--report', str(report),
        cwd=ROOT, stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.STDOUT)
    try:
        output, _ = await process.communicate()
    finally:
        if process.returncode is None:
            process.terminate()
            try:
                await asyncio.wait_for(process.wait(), timeout=5)
            except asyncio.TimeoutError:
                process.kill()
                await process.wait()
    print(f'\n--- worker {index + 1}/{workers} (exit {process.returncode}) ---', flush=True)
    sys.stdout.buffer.write(output)
    sys.stdout.buffer.flush()
    return process.returncode


async def run(directory, workers):
    with tempfile.TemporaryDirectory(prefix='bsc-python-tests-') as temporary:
        reports = [Path(temporary) / f'{index}.json' for index in range(workers)]
        results = await asyncio.gather(*(run_worker(directory, index, workers, report)
                                        for index, report in enumerate(reports)))
        try:
            data = [json.loads(report.read_text()) for report in reports]
            expected = data[0]['discovered']
            executed = sorted(case for report in data for case in report['executed'])
            if (not expected or len(set(expected)) != len(expected) or executed != expected
                    or any(report['discovered'] != expected for report in data)):
                raise ValueError('Workers must discover the same tests and execute each exactly once')
        except (OSError, ValueError, KeyError, TypeError) as error:
            print(f'Test inventory verification failed: {error}', file=sys.stderr)
            return 1
    failed = sum(result != 0 for result in results)
    print(f'{len(expected)} tests completed across {workers} workers; {failed} failed workers.', flush=True)
    return int(failed != 0)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--workers', help='Process count; default auto, limited by the configured cap')
    parser.add_argument('--start-directory', type=Path, default=ROOT / 'scripts/tests')
    parser.add_argument('--worker-index', type=int, help=argparse.SUPPRESS)
    parser.add_argument('--report', type=Path, help=argparse.SUPPRESS)
    args = parser.parse_args()
    try:
        args.workers = worker_count(args.workers)
    except ValueError as error:
        parser.error(str(error))
    directory = args.start_directory.resolve()
    if not any(directory.rglob('test*.py')):
        parser.error(f'No test modules found in {directory}')
    if args.worker_index is not None:
        if not 0 <= args.worker_index < args.workers or args.report is None:
            parser.error('Worker index and report are required for an internal worker')
        return worker(directory, args.worker_index, args.workers, args.report)
    return asyncio.run(run(directory, args.workers))


if __name__ == '__main__':
    raise SystemExit(main())
