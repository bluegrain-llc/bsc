"""Join small fixture indexes; let consumers verify and download original APKs."""
import argparse
from pathlib import Path
import re
import shutil
from common import digest, fixture_code, module, policy, read, version, write
from fixture_selection import partition, scenarios, sources


def checksum(value):
    return isinstance(value, str) and re.fullmatch('[0-9a-f]{64}', value)


def historical_indexes(folder, baselines, count, *, complete=True):
    required = list(sources(baselines))
    records, indices, key = {}, set(), None
    paths = list(folder.rglob('previous.json'))
    for path in paths:
        data = read(path)
        index = data['index']
        if (data['schema'] != 1 or type(index) is not int or index in indices
                or data['count'] != count or not checksum(data['keySha256'])
                or (key is not None and key != data['keySha256'])
                or set(data['sources']) != set(partition(required, index, count))):
            raise ValueError('Historical index selection or signing key differs.')
        for source, item in data['sources'].items():
            if (type(item['versionCode']) is not int or item['versionCode'] <= 0
                    or not checksum(item['sha256']) or source in records):
                raise ValueError('Historical index version or checksum differs.')
            records[source] = item
        key = data['keySha256']
        indices.add(index)
    if not paths or (complete and (indices != set(range(count)) or set(records) != set(required))):
        raise ValueError('Missing or duplicate historical indexes.')
    return records, key


def inventory(previous, candidate, baselines, count):
    records, key = historical_indexes(previous, baselines, count)
    incoming = read(candidate)
    codes = {source: item['versionCode'] for source, item in records.items()}
    if (incoming['sources'] or incoming['baselineSha256BySource']
            or incoming['committedVersion'] != version()
            or incoming['fictionalCandidateCode'] != fixture_code(version()['versionCode'], codes.values())
            or incoming['keySha256'] != key
            or not all(checksum(incoming[field]) for field in ['candidateSha256', 'testApkSha256'])):
        raise ValueError('Candidate index differs from actual historical versions or signing key.')
    return incoming | dict(sources=sorted(records), previousSourceCodes=list(codes.values()),
        previousCodesBySource=codes,
        baselineSha256BySource={source: item['sha256'] for source, item in records.items()})


def selection_group(baselines, index, count, build_count):
    selected = {case['source'] for case in partition(scenarios(baselines, 35), index, count)}
    all_sources = list(sources(baselines))
    groups = {all_sources.index(source) % build_count for source in selected}
    # If a growing registry assigns multiple producers, download their complete
    # original artifacts. The worker still verifies every received APK below.
    return str(groups.pop()) if len(groups) == 1 else '*'


def worker(previous, candidate, expected, output, baselines, index, count, build_count):
    records, key = historical_indexes(previous, baselines, build_count, complete=False)
    required = {case['source'] for case in partition(scenarios(baselines, 35), index, count)}
    if (expected['sources'] != sorted(sources(baselines)) or key != expected['keySha256']
            or not required.issubset(records)):
        raise ValueError('Worker source inventory or signing key differs.')
    files = set()
    for path in previous.rglob('previous.json'):
        for source, item in read(path)['sources'].items():
            apk = path.parent / (source + '.apk')
            if (item['sha256'] != expected['baselineSha256BySource'][source]
                    or item['versionCode'] != expected['previousCodesBySource'][source]
                    or digest(apk) != item['sha256']):
                raise ValueError('Historical APK bytes or version metadata differ.')
            files.add(apk)
    if set(previous.rglob('*.apk')) != files:
        raise ValueError('Unexpected historical APK inventory.')
    incoming = read(candidate / 'fixtures.json')
    for field in ['candidateSha256', 'testApkSha256', 'keySha256', 'committedVersion', 'fictionalCandidateCode']:
        if incoming[field] != expected[field]:
            raise ValueError('Worker candidate metadata differs.')
    for name, field in [('candidate.apk', 'candidateSha256'), ('test.apk', 'testApkSha256'), ('test.p12', 'keySha256')]:
        if digest(candidate / name) != expected[field]:
            raise ValueError('Worker candidate bytes or signing key differ.')
    if {path.name for path in candidate.glob('*.apk')} != {'candidate.apk', 'test.apk'}:
        raise ValueError('Unexpected candidate APK inventory.')
    updater = module('fixture_worker_identity', 'scripts/update-app.py')
    _, aapt, signer = updater.tools()
    if updater.identity(candidate / 'candidate.apk', aapt, signer).code != expected['fictionalCandidateCode']:
        raise ValueError('Candidate APK version differs from the full historical inventory.')
    for source in required:
        original = next(path for path in files if path.name == source + '.apk')
        if updater.identity(original, aapt, signer).code != expected['previousCodesBySource'][source]:
            raise ValueError('Historical APK version differs from the full inventory.')
    output.mkdir()
    for source in required:
        original = next(path for path in files if path.name == source + '.apk')
        shutil.copyfile(original, output / original.name)
    for name in ['candidate.apk', 'test.apk', 'test.p12']:
        shutil.copyfile(candidate / name, output / name)
    write(output / 'fixtures.json', expected)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['inventory', 'group', 'worker'])
    parser.add_argument('--previous', type=Path)
    parser.add_argument('--candidate', type=Path)
    parser.add_argument('--inventory', type=Path)
    parser.add_argument('--output', type=Path)
    parser.add_argument('--build-count', type=int, default=15)
    parser.add_argument('--shard-count', type=int, default=15)
    parser.add_argument('--shard-index', type=int)
    args = parser.parse_args()
    baselines = policy()['baselines']
    if args.action == 'inventory':
        write(args.output, inventory(args.previous, args.candidate / 'fixtures.json', baselines, args.build_count))
    elif args.action == 'group':
        print('group=' + selection_group(baselines, args.shard_index, args.shard_count, args.build_count))
    else:
        worker(args.previous, args.candidate, read(args.inventory), args.output, baselines,
               args.shard_index, args.shard_count, args.build_count)


if __name__ == '__main__':
    main()
