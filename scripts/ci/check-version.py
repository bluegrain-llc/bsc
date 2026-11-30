#!/usr/bin/env python3
"""Validate a version/changelog PR against its base and the registered owner floor."""
import argparse
import json
import subprocess
from common import ROOT, policy, version, consumed_versions

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--base')
a = p.parse_args()
v = version()
floor = max(policy()['ownerBuildFloor'], *(b['versionCode'] for b in policy()['baselines']),
            *(entry['version']['versionCode'] for entry in consumed_versions()))
if v['versionCode'] < floor:
    p.error('Committed version is older than a registered owner/baseline build.')
notes = ROOT / 'release/notes' / (v['versionName'] + '.md')
if not notes.is_file() or not notes.read_text().strip():
    p.error('Add release notes in the version-and-changelog PR.')
if a.base:
    result = subprocess.run(['git', 'show', a.base + ':release/version.json'], capture_output=True, text=True, check=False)
    if result.returncode == 0:
        old = json.loads(result.stdout)
        if old != v and (v['versionCode'] <= floor or v['versionCode'] <= old['versionCode'] or tuple(map(int, v['versionName'].split('.'))) <= tuple(map(int, old['versionName'].split('.')))):
            p.error('Both version name and code must advance together.')
print(f"Committed release version: {v['versionName']} ({v['versionCode']}).")
