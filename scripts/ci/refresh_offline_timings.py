"""Refresh one API's balancing costs from a complete successful offline matrix."""
import argparse
from collections import Counter
import math
from pathlib import Path
import re
import xml.etree.ElementTree as ET
from common import ROOT, read, write


def profile(reports, api, source, inventory):
    if api not in [26, 35, 36] or not re.fullmatch(r'https://github.com/bluegrain-llc/bsc/actions/runs/[0-9]+', source):
        raise ValueError('Use a supported API and an immutable CI run URL.')
    expected = [test for test in inventory['tests'] if api >= inventory['minimumApi'].get(test, 26)]
    selected, batches, durations, indices = [], [], {}, set()
    files = list(reports.rglob('offline.json'))
    for path in files:
        report = read(path)
        index, count = report['shard']['index'], report['shard']['count']
        if (report['api'] != api or index in indices or count != len(files)
                or type(index) is not int or not 0 <= index < count
                or report['outcomes'] != dict(passed=len(report['selected']), failed=0, skipped=0)):
            raise ValueError('Missing, duplicate, mixed-API or unsuccessful timing shard.')
        indices.add(index)
        selected.extend(report['selected'])
        cases = ET.parse(path.with_name('junit.xml')).getroot().findall('testcase')
        actual = []
        for case in cases:
            test = case.attrib['classname'].removeprefix('com.santacruz.modern.') + '#' + case.attrib['name']
            seconds = float(case.attrib['time'])
            if list(case) or not math.isfinite(seconds) or seconds < 0 or test in durations:
                raise ValueError('Failed, skipped, duplicate or invalid test timing.')
            durations[test] = max(seconds, 0.001)
            actual.append(test)
        if Counter(actual) != Counter(report['selected']):
            raise ValueError('JUnit timing inventory differs from the selected tests.')
        batches.extend(report['batchTimings'])
    if not files or Counter(selected) != Counter(expected):
        raise ValueError('Timing reports must cover every available offline test exactly once.')
    if Counter(test for batch in batches for test in batch['tests']) != Counter(expected):
        raise ValueError('Timing batches differ from the complete selected inventory.')
    classes = {}
    for batch in batches:
        names = {test.split('#')[0] for test in batch['tests']}
        if len(names) != 1 or not math.isfinite(batch['seconds']) or batch['seconds'] <= 0:
            raise ValueError('Invalid class batch timing.')
        item = classes.setdefault(names.pop(), dict(methods=0, seconds=0, batches=0))
        item['batches'] += 1
        item['methods'] += len(batch['tests'])
        item['seconds'] += batch['seconds']
    return dict(source=source, classes=classes, tests=durations)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--reports', type=Path, required=True)
    parser.add_argument('--api', type=int, required=True)
    parser.add_argument('--source', required=True)
    parser.add_argument('--timings', type=Path, default=ROOT / 'scripts/ci/offline-timings.json')
    parser.add_argument('--output', type=Path)
    args = parser.parse_args()
    result = profile(args.reports, args.api, args.source, read(ROOT / 'scripts/ci/offline-tests.json'))
    timings = read(args.timings)
    timings.setdefault('apis', {})[str(args.api)] = result
    write(args.output or args.timings, timings)


if __name__ == '__main__':
    main()
