#!/usr/bin/env python3
"""Trusted candidate job. Only the explicit release folder is archived on GitHub."""
import argparse
import base64
import os
from pathlib import Path
import subprocess
import tempfile
from common import ROOT, digest, policy, read, run, write
import release
from upgrade_rejections import prepare as prepare_rejections

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--source', required=True)
p.add_argument('--ci-run', required=True)
a = p.parse_args()
with tempfile.TemporaryDirectory(prefix='bsc-release-job-') as temp:
    private = Path(temp)
    private.chmod(0o700)
    archive = private / 'candidate'
    lock = release.prepare(archive, a.source, a.ci_run)
    if (archive / 'release-manifest.json').exists():
        release.verify_bundle(archive, digest(archive / 'release-manifest.json'))
        print('Reusing the complete archived candidate and verification evidence; no rebuild or resign.')
        raise SystemExit(0)
    key = private / 'distribution.p12'
    key.write_bytes(base64.b64decode(os.environ['BSC_DISTRIBUTION_KEYSTORE_BASE64'], validate=True))
    key.chmod(0o600)
    env = dict(os.environ, BSC_TRUSTED_RELEASE='1', BSC_DISTRIBUTION_KEYSTORE=str(key))
    rejections = prepare_rejections(archive / lock['apk'], private / 'rejections', key, env)
    for baseline in policy()['baselines']:
        folder = private / baseline['id']
        folder.mkdir()
        run(['gh', 'release', 'download', baseline['releaseTag'], '--repo', release.REPO, '--pattern', baseline['asset'], '--dir', folder])
        previous = folder / baseline['asset']
        if digest(previous) != baseline['sha256']:
            raise ValueError('Required baseline differs from the registered exact APK.')
        for api in [26, 35, 36]:
            for phase in ['PROOF', 'ACTIVE']:
                name = f"upgrade-{baseline['id']}-{api}-{phase}.json"
                subprocess.run(list(map(str, [__import__('sys').executable, ROOT / 'scripts/ci/emulator.py', '--api', api, '--',
                    __import__('sys').executable, ROOT / 'scripts/test-upgrade.py', '--mode', 'release', '--serial', '{serial}',
                    '--baseline-apk', previous, '--candidate-apk', archive / lock['apk'], '--test-apk', archive / 'upgrade-test.apk',
                    '--baseline-id', baseline['id'], '--token-phase', phase, '--report', archive / name,
                    '--rejection-apks', rejections])), env=env, check=True)
    release.seal(archive)
