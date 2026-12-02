#!/usr/bin/env python3
"""Exercise the signed-candidate matrix with fictional APKs and no release credentials."""
import argparse
import os
from pathlib import Path
import tempfile
from common import digest, policy, read
import candidate_jobs as jobs
from upgrade_rejections import prepare as prepare_rejections


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--fixtures', required=True, type=Path)
    p.add_argument('--api', type=int)
    p.add_argument('--shard-index', type=int, default=0)
    p.add_argument('--shard-count', type=int, default=8)
    p.add_argument('--output', required=True, type=Path)
    p.add_argument('--reports', type=Path, help='Collect the full rehearsal instead of running a shard.')
    p.add_argument('--serial', default='emulator-5580')
    a = p.parse_args()
    inventory = read(a.fixtures / 'fixtures.json')
    baselines = [b | {'sha256': inventory['baselineSha256BySource'][b['fixtureSource']]}
        for b in policy()['baselines']]
    if a.reports:
        lock = dict(apk='candidate.apk', assets={'candidate.apk': inventory['candidateSha256'],
            'upgrade-test.apk': inventory['testApkSha256']})
        total = jobs.collect(a.reports, a.output, baselines, lock, os.environ['GITHUB_RUN_ID'], mode='fixture')
        print(f'Verified {total} fictional scenarios using the signed-candidate matrix and collector.')
        return
    for name, expected in [('candidate.apk', inventory['candidateSha256']), ('test.apk', inventory['testApkSha256'])]:
        if digest(a.fixtures / name) != expected:
            p.error('Rehearsal inputs differ from the fixture inventory.')
    cases = jobs.selection(baselines, a.api, a.shard_index, a.shard_count)
    previous = {b['id']: a.fixtures / (b['fixtureSource'] + '.apk') for b in baselines}
    for b in baselines:
        if digest(previous[b['id']]) != b['sha256']:
            p.error('Rehearsal baseline differs from its fixture inventory.')
    with tempfile.TemporaryDirectory(prefix='bsc-candidate-rehearsal-') as temp:
        output = Path(temp)
        rejections = prepare_rejections(a.fixtures / 'candidate.apk', output / 'rejections', a.fixtures / 'test.p12',
            dict(os.environ, BSC_DISTRIBUTION_STORE_PASSWORD='android', BSC_DISTRIBUTION_KEY_PASSWORD='android'))
        jobs.execute(cases, a.fixtures / 'candidate.apk', a.fixtures / 'test.apk', previous,
            rejections, output, mode='fixture', serial=a.serial)
        jobs.export(cases, output, a.output)


if __name__ == '__main__':
    main()
