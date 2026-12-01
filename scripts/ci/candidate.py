#!/usr/bin/env python3
"""Trusted candidate stages; private APKs stay in the immutable draft archive."""
import argparse
import base64
import os
from pathlib import Path
import tempfile
from common import digest, policy, read
import candidate_jobs as jobs
import release
from upgrade_rejections import prepare as prepare_rejections


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--source', required=True)
    p.add_argument('--ci-run', required=True)
    p.add_argument('--stage', choices=['all', 'prepare', 'verify', 'seal'], default='all')
    p.add_argument('--api', type=int)
    p.add_argument('--shard-index', type=int, default=0)
    p.add_argument('--shard-count', type=int, default=1)
    p.add_argument('--output', type=Path, help='Sanitized JSON evidence directory for one verification shard.')
    p.add_argument('--reports', type=Path, help='Downloaded JSON evidence from all verification shards.')
    a = p.parse_args()
    baselines = policy()['baselines']
    if a.stage == 'verify':
        if a.output is None:
            p.error('Verification needs an explicit sanitized evidence output directory.')
        try:
            cases = jobs.selection(baselines, a.api, a.shard_index, a.shard_count)
        except ValueError as error:
            p.error(str(error))
    else:
        cases = [case for api in jobs.APIS for case in jobs.selection(baselines, api, 0, 1)]
    with tempfile.TemporaryDirectory(prefix='bsc-release-job-') as temp:
        private = Path(temp)
        private.chmod(0o700)
        archive = private / 'candidate'
        lock = release.prepare(archive, a.source, a.ci_run)
        complete = (archive / 'release-manifest.json').exists()
        if complete:
            release.verify_bundle(archive, digest(archive / 'release-manifest.json'))
            print('Reusing the complete archived candidate and verification evidence; no rebuild or resign.')
        if a.stage == 'prepare':
            with open(os.environ['GITHUB_OUTPUT'], 'a') as output:
                output.write('complete=' + str(complete).lower() + '\n')
            return
        if complete:
            return
        if a.stage == 'seal':
            if a.reports is None:
                p.error('Sealing an unverified candidate requires the complete report matrix.')
            jobs.collect(a.reports, archive, baselines, lock, os.environ['GITHUB_RUN_ID'])
            release.seal(archive)
            return
        key = private / 'distribution.p12'
        key.write_bytes(base64.b64decode(os.environ['BSC_DISTRIBUTION_KEYSTORE_BASE64'], validate=True))
        key.chmod(0o600)
        env = dict(os.environ, BSC_TRUSTED_RELEASE='1', BSC_DISTRIBUTION_KEYSTORE=str(key))
        rejections = prepare_rejections(archive / lock['apk'], private / 'rejections', key, env)
        previous = {}
        for baseline in baselines:
            if not any(case['baseline'] == baseline['id'] for case in cases):
                continue
            folder = private / baseline['id']
            release.download(release.find_release(baseline['releaseTag']), folder, asset=baseline['asset'])
            previous[baseline['id']] = folder / baseline['asset']
            if digest(previous[baseline['id']]) != baseline['sha256']:
                raise ValueError('Required baseline differs from the registered exact APK.')
        # The guard belongs only to these fresh guest invocations. Never launch banking UI.
        jobs.execute(cases, archive / lock['apk'], archive / 'upgrade-test.apk', previous, rejections, archive, env=env)
        if a.stage == 'verify':
            for case in cases:
                baseline = next(b for b in baselines if b['id'] == case['baseline'])
                release.validate_evidence(read(archive / jobs.name(case)), baseline,
                    case['api'], case['phase'], lock, os.environ['GITHUB_RUN_ID'])
            jobs.export(cases, archive, a.output)
        else:
            release.seal(archive)


if __name__ == '__main__':
    main()
