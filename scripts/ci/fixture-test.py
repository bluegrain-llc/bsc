#!/usr/bin/env python3
"""Exercise each committed previous-source fixture, with a fresh guest for each phase."""
import argparse
from pathlib import Path
import subprocess
import sys
from common import ROOT, policy, read, write

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--fixtures', required=True, type=Path)
p.add_argument('--api', required=True, type=int)
p.add_argument('--output', required=True, type=Path)
a = p.parse_args()
a.output.mkdir(parents=True, exist_ok=True)
write(a.output / 'fixtures.json', read(a.fixtures / 'fixtures.json'))
for b in policy()['baselines']:
    for phase in ['PROOF', 'ACTIVE']:
        subprocess.run(list(map(str, [sys.executable, ROOT / 'scripts/ci/emulator.py', '--api', a.api, '--', sys.executable,
            ROOT / 'scripts/test-upgrade.py', '--mode', 'fixture', '--serial', '{serial}', '--baseline-id', b['id'],
            '--baseline-apk', a.fixtures / (b['fixtureSource'] + '.apk'), '--candidate-apk', a.fixtures / 'candidate.apk',
            '--test-apk', a.fixtures / 'test.apk', '--test-keystore', a.fixtures / 'test.p12', '--token-phase', phase,
            '--report', a.output / f"fixture-{b['id']}-{a.api}-{phase}.json"])), check=True)
