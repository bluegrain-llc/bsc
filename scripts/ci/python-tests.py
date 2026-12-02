#!/usr/bin/env python3
"""Run independent unittest modules in bounded asyncio-managed subprocesses."""
import argparse
import asyncio
from pathlib import Path
import sys


ROOT = Path(__file__).resolve().parents[2]


def positive_integer(value):
    number = int(value)
    if number < 1:
        raise argparse.ArgumentTypeError('workers must be at least 1')
    return number


async def run_module(directory, module, semaphore):
    async with semaphore:
        process = await asyncio.create_subprocess_exec(
            sys.executable, '-m', 'unittest', 'discover', '-s', str(directory),
            '-p', module.name, cwd=ROOT,
            stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.STDOUT)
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
        print(f'\n--- {module.name} (exit {process.returncode}) ---', flush=True)
        sys.stdout.buffer.write(output)
        sys.stdout.buffer.flush()
        return process.returncode


async def run(directory, modules, workers):
    semaphore = asyncio.Semaphore(workers)
    results = await asyncio.gather(*(run_module(directory, module, semaphore) for module in modules))
    failed = sum(result != 0 for result in results)
    print(f'{len(modules)} test modules completed; {failed} failed.', flush=True)
    return int(failed != 0)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--workers', type=positive_integer, default=4)
    parser.add_argument('--start-directory', type=Path, default=ROOT / 'scripts/tests')
    args = parser.parse_args()
    directory = args.start_directory.resolve()
    modules = sorted(directory.glob('test*.py'))
    if not modules:
        parser.error(f'No test modules found in {directory}')
    return asyncio.run(run(directory, modules, args.workers))


if __name__ == '__main__':
    raise SystemExit(main())
