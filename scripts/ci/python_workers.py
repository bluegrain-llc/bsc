#!/usr/bin/env python3
"""Select Python test processes from available CPUs and an automatic-mode cap."""
import argparse
import os
from pathlib import Path


def read(path):
    try:
        return path.read_text()
    except OSError:
        return ''


def quota_limits(root=Path('/sys/fs/cgroup'), groups=Path('/proc/self/cgroup')):
    # Include visible ancestors: an unlimited leaf can inherit a parent quota.
    directories = {root}
    for line in read(groups).splitlines():
        parts = line.split(':', 2)
        if len(parts) != 3 or '..' in Path(parts[2]).parts:
            continue
        controllers, relative = parts[1:]
        if not controllers:
            bases = [root]
        elif 'cpu' in controllers.split(','):
            bases = [root / name for name in ['cpu', 'cpu,cpuacct', 'cpuacct,cpu']]
        else:
            continue
        for base in bases:
            current = base / relative.lstrip('/')
            while True:
                directories.add(current)
                if current == base:
                    break
                current = current.parent
    for directory in directories:
        values = [read(directory / 'cpu.max').split(),
                  [read(directory / 'cpu.cfs_quota_us'), read(directory / 'cpu.cfs_period_us')]]
        for pair in values:
            try:
                quota, period = map(int, pair)
            except ValueError:
                continue
            if quota > 0 and period > 0:
                # Fractional CPU allocations still need a whole worker process.
                yield (quota + period - 1) // period


def available_cpus():
    limits = [count for count in [os.cpu_count(), getattr(os, 'process_cpu_count', lambda: None)()]
              if count is not None and count > 0]
    try:
        affinity = len(os.sched_getaffinity(0))
        if affinity:
            limits.append(affinity)
    except (AttributeError, OSError):
        pass
    limits.extend(quota_limits())
    return min(limits, default=1)


def worker_count(value=None, cap=None, *, allow_serial=False):
    value = value if value is not None else os.environ.get('BSC_PYTHON_TEST_WORKERS') or 'auto'
    cap = cap if cap is not None else os.environ.get('BSC_PYTHON_TEST_MAX_WORKERS') or '4'
    try:
        cap = int(cap)
        if cap < 1:
            raise ValueError
    except (TypeError, ValueError):
        raise ValueError('worker cap must be a positive integer') from None
    if value == 'auto':
        return min(available_cpus(), cap)
    try:
        selected = int(value)
    except (TypeError, ValueError):
        raise ValueError('workers must be auto or an integer') from None
    if selected < 1 and not (allow_serial and selected == 0):
        raise ValueError('workers must be at least 1')
    # An explicit count is an intentional override for serial debugging or benchmarks.
    return selected


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--allow-serial', action='store_true')
    arguments = parser.parse_args()
    try:
        print(worker_count(allow_serial=arguments.allow_serial))
    except ValueError as error:
        parser.error(str(error))
