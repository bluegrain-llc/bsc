#!/usr/bin/env python3
"""Exercise each distinct previous-source fixture, with a fresh guest for each phase."""
import argparse
from pathlib import Path
import subprocess
import sys
from common import ROOT, policy, read, write


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--fixtures', required=True, type=Path)
    p.add_argument('--api', required=True, type=int)
    p.add_argument('--output', required=True, type=Path)
    a = p.parse_args()
    a.output.mkdir(parents=True, exist_ok=True)
    # Different original signed APKs can share one fictional source build. Only
    # fixture mode may share that result; release mode still tests every APK.
    sources = {}
    for baseline in policy()['baselines']:
        sources.setdefault(baseline['fixtureSource'], []).append(baseline['id'])
    write(a.output / 'fixtures.json', read(a.fixtures / 'fixtures.json') | {'baselineIdsBySource': sources})
    for source, baseline_ids in sources.items():
        baseline_id = baseline_ids[0]
        print(f"Testing source {source} for baseline IDs: {', '.join(baseline_ids)}", flush=True)
        for phase in ['PROOF', 'ACTIVE']:
            subprocess.run(list(map(str, [sys.executable, ROOT / 'scripts/ci/emulator.py', '--api', a.api, '--', sys.executable,
                ROOT / 'scripts/test-upgrade.py', '--mode', 'fixture', '--serial', '{serial}', '--baseline-id', baseline_id,
                '--baseline-apk', a.fixtures / (source + '.apk'), '--candidate-apk', a.fixtures / 'candidate.apk',
                '--test-apk', a.fixtures / 'test.apk', '--test-keystore', a.fixtures / 'test.p12', '--token-phase', phase,
                '--report', a.output / f"fixture-{baseline_id}-{a.api}-{phase}.json"])), check=True)


if __name__ == '__main__':
    main()
