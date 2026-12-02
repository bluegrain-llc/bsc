"""Share only the fictional APKs selected by each upgrade worker."""
import argparse
import errno
import os
from pathlib import Path
import shutil
from common import digest, policy, read
from fixture_selection import partition, scenarios, sources


def selections(baselines, count):
    return [tuple(sorted({case['source'] for case in partition(scenarios(baselines, 35), index, count)}))
            for index in range(count)]


def artifact_selections(baselines, count):
    selected = selections(baselines, count)
    if count < 3:
        raise ValueError('The hosted artifact upload requires at least three workers.')
    return [tuple(sorted({source for index, items in enumerate(selected) if index % 3 == group
                          for source in items})) for group in range(3)]


def group(baselines, index, count):
    # Validate the index with the same partition rules as the test runner.
    partition(scenarios(baselines, 35), index, count)
    artifact_selections(baselines, count)
    return index % 3


def stage(fixtures, output, baselines, count):
    inventory = read(fixtures / 'fixtures.json')
    required = sorted(sources(baselines))
    if inventory['sources'] != required or sorted(inventory['baselineSha256BySource']) != required:
        raise ValueError('Fixture artifact inventory differs from the required historical sources.')
    expected = {'candidate.apk': inventory['candidateSha256'], 'test.apk': inventory['testApkSha256'],
                **{source + '.apk': inventory['baselineSha256BySource'][source] for source in required}}
    for name, checksum in expected.items():
        if digest(fixtures / name) != checksum:
            raise ValueError('Fixture artifact APK bytes differ from the inventory.')
    if {p.name for p in fixtures.glob('*.apk')} != set(expected):
        raise ValueError('Unexpected fixture APK inventory.')
    groups = artifact_selections(baselines, count)
    output.mkdir()
    for index, selected in enumerate(groups):
        folder = output / str(index)
        folder.mkdir()
        for name in ['candidate.apk', 'test.apk', 'test.p12', 'fixtures.json',
                     *(source + '.apk' for source in selected)]:
            try:
                os.link(fixtures / name, folder / name)
            except OSError as error:
                if error.errno != errno.EXDEV:
                    raise
                shutil.copyfile(fixtures / name, folder / name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['stage', 'group'])
    parser.add_argument('--fixtures', type=Path)
    parser.add_argument('--output', type=Path)
    parser.add_argument('--shard-count', type=int, default=15)
    parser.add_argument('--shard-index', type=int)
    args = parser.parse_args()
    baselines = policy()['baselines']
    if args.action == 'group':
        if args.shard_index is None:
            parser.error('Selecting an artifact requires a shard index.')
        print('group=' + str(group(baselines, args.shard_index, args.shard_count)))
    else:
        if args.fixtures is None or args.output is None:
            parser.error('Staging artifacts requires input and output directories.')
        stage(args.fixtures, args.output, baselines, args.shard_count)


if __name__ == '__main__':
    main()
