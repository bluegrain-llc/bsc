#!/usr/bin/env python3
"""Verify retained APKs against committed records; optionally archive privately without rebuilding."""
import argparse
from pathlib import Path
import tempfile
from common import digest, policy, run
from release import REPO, api, download, trusted_repository, private_archive, updater

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--baseline-id', required=True)
p.add_argument('--apk', required=True, type=Path)
p.add_argument('--upload', action='store_true', help='Archive verified original bytes in the private baseline draft.')
a = p.parse_args()
b = next(b for b in policy()['baselines'] if b['id'] == a.baseline_id)
_, aapt, signer = updater.tools()
i = updater.identity(a.apk, aapt, signer)
if (digest(a.apk) != b['sha256'] or i.package != policy()['package'] or i.name != b['versionName']
        or i.code != b['versionCode'] or i.certificates != {policy()['certificateSha256']}):
    p.error('Original baseline does not match its exact committed identity/checksum.')
print('Original baseline checksum, configuration, package, version and certificate verified; source provenance: ' + b['source']['kind'])
if a.upload:
    trusted_repository()
    from release import pages
    existing = next((r for r in pages('releases?per_page=100') if r['tag_name'] == b['releaseTag']), None)
    if existing is None:
        # Baseline container tag denotes the registry source, never the uncommitted APK source.
        api('git/refs', 'POST', {'ref': 'refs/tags/' + b['releaseTag'], 'sha': run(['git', 'rev-parse', 'HEAD']).strip()})
        existing = api('releases', 'POST', {'tag_name': b['releaseTag'], 'name': 'Private upgrade baselines', 'draft': True,
            'body': 'Retained originals. APK provenance is recorded in release/baselines.json; the container tag does not claim reproducible APK source.'})
    private_archive(existing)
    with tempfile.TemporaryDirectory(prefix='bsc-baseline-import-') as temp:
        folder = Path(temp)
        if any(asset['name'] == b['asset'] for asset in existing['assets']):
            run(['gh', 'release', 'download', b['releaseTag'], '--repo', REPO, '--pattern', b['asset'], '--dir', folder])
            if digest(folder / b['asset']) != b['sha256']:
                p.error('Conflicting archived baseline; never overwrite it.')
        else:
            import shutil
            shutil.copyfile(a.apk, folder / b['asset'])
            run(['gh', 'release', 'upload', b['releaseTag'], '--repo', REPO, folder / b['asset']])
    print('Exact baseline bytes retained in the private draft.')
