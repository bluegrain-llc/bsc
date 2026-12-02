#!/usr/bin/env python3
"""Exercise each distinct previous-source fixture, with a fresh guest for each phase."""
import argparse
import os
import tempfile
from pathlib import Path
import subprocess
import sys
from common import ROOT, policy, read, write
from fixture_selection import sources, scenarios, partition
from upgrade_rejections import prepare as prepare_rejections


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--fixtures', required=True, type=Path)
    p.add_argument('--api', required=True, type=int)
    p.add_argument('--output', required=True, type=Path)
    p.add_argument('--clean-snapshots', action='store_true', help='Trial independent clones of one pre-installation guest snapshot per worker.')
    p.add_argument('--shard-index', type=int, default=0)
    p.add_argument('--shard-count', type=int, default=1)
    a = p.parse_args()
    baselines = policy()['baselines']
    try:
        selected = partition(scenarios(baselines, a.api), a.shard_index, a.shard_count)
    except ValueError as error:
        p.error(str(error))
    a.output.mkdir(parents=True, exist_ok=True)
    # Different original signed APKs can share one fictional source build. Only
    # fixture mode may share that result; release mode still tests every APK.
    by_source = sources(baselines)
    write(a.output / 'fixtures.json', read(a.fixtures / 'fixtures.json') | {'baselineIdsBySource': by_source})
    write(a.output / 'selection.json', dict(api=a.api, index=a.shard_index, count=a.shard_count, scenarios=selected))
    with tempfile.TemporaryDirectory(prefix='bsc-fixture-rejections-') as temp:
        # Preparing four APKs here takes seconds and avoids transferring four
        # additional APKs to every shard. The fixture key is deliberately fictional.
        rejections = prepare_rejections(a.fixtures / 'candidate.apk', Path(temp) / 'apks', a.fixtures / 'test.p12',
            dict(os.environ, BSC_DISTRIBUTION_STORE_PASSWORD='android', BSC_DISTRIBUTION_KEY_PASSWORD='android'))
        snapshot_args = []
        if a.clean_snapshots:
            template = Path(temp) / 'clean-template'
            subprocess.run([sys.executable, str(ROOT / 'scripts/ci/emulator.py'), '--api', str(a.api),
                            '--save-clean-template', str(template)], check=True)
            snapshot_args = ['--clean-template', str(template)]
        for case in selected:
            source, baseline_id, phase = case['source'], case['baseline'], case['phase']
            print(f"Testing source {source}, {phase} for baseline IDs: {', '.join(by_source[source])}", flush=True)
            subprocess.run(list(map(str, [sys.executable, ROOT / 'scripts/ci/emulator.py', '--api', a.api, *snapshot_args, '--', sys.executable,
                ROOT / 'scripts/test-upgrade.py', '--mode', 'fixture', '--serial', '{serial}', '--baseline-id', baseline_id,
                '--baseline-apk', a.fixtures / (source + '.apk'), '--candidate-apk', a.fixtures / 'candidate.apk',
                '--test-apk', a.fixtures / 'test.apk', '--token-phase', phase,
                '--rejection-apks', rejections,
                '--report', a.output / f"fixture-{baseline_id}-{a.api}-{phase}.json"])), check=True)


if __name__ == '__main__':
    main()
