"""Partition fictional upgrade paths without dropping distinct source/state pairs."""


def sources(baselines):
    result = {}
    for baseline in baselines:
        result.setdefault(baseline['fixtureSource'], []).append(baseline['id'])
    return result


def scenarios(baselines, api):
    return [dict(source=source, baseline=ids[0], api=api, phase=phase)
            for phase in ['PROOF', 'ACTIVE'] for source, ids in sources(baselines).items()]


def partition(cases, index, count):
    if count < 1 or not 0 <= index < count or count > len(cases):
        raise ValueError('Use a positive shard count with an in-range index and at least one case per shard.')
    return cases[index::count]
