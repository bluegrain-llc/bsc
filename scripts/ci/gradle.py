#!/usr/bin/env python3
"""Run the pinned wrapper with bounded hosted-runner memory and compiler concurrency."""
import subprocess
import sys
import argparse
from common import gradle


def main(arguments=None):
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument('--build-workers', type=int, choices=range(1, 5), default=2)
    options, forwarded = parser.parse_known_args(arguments)
    return subprocess.call(list(map(str, gradle(*forwarded, workers=options.build_workers))))


if __name__ == '__main__':
    raise SystemExit(main())
