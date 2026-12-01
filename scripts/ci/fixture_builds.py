"""Record and join exact fictional source APKs produced by independent builders."""
import json
import shutil
from common import digest, policy, read, write
from fixture_selection import partition, sources


def record(folder, baselines, key, index, count, codes):
    selected = partition(list(sources(baselines)), index, count)
    if set(codes) != set(selected):
        raise ValueError('Historical build results do not match their source shard.')
    write(folder / 'previous.json', dict(schema=1, index=index, count=count, keySha256=digest(key),
        sources={source: dict(sha256=digest(folder / (source + '.apk')), versionCode=codes[source]) for source in selected}))


def collect(inputs, output, baselines, key, count):
    required = list(sources(baselines))
    manifests = list(inputs.rglob('previous.json'))
    if len(manifests) != count:
        raise ValueError('Missing or duplicate historical build shards.')
    found, files, indices = {}, set(), set()
    for path in manifests:
        manifest = read(path)
        index = manifest['index']
        if (manifest['schema'] != 1 or manifest['count'] != count or index in indices
                or manifest['keySha256'] != digest(key)
                or set(manifest['sources']) != set(partition(required, index, count))):
            raise ValueError('Historical build source selection or signing key differs.')
        indices.add(index)
        for source, item in manifest['sources'].items():
            apk = path.parent / (source + '.apk')
            if (type(item['versionCode']) is not int or item['versionCode'] <= 0
                    or digest(apk) != item['sha256']):
                raise ValueError('Historical APK bytes or version metadata differ.')
            found[source] = item['versionCode']
            files.add(apk)
    if set(inputs.rglob('*.apk')) != files or set(found) != set(required):
        raise ValueError('Unexpected or incomplete historical APK inventory.')
    for source in required:
        original = next(p for p in files if p.name == source + '.apk')
        shutil.copyfile(original, output / original.name)
    return found


if __name__ == '__main__':
    count = len(sources(policy()['baselines']))
    print('shards=' + json.dumps(list(range(count))))
    print('count=' + str(count))
