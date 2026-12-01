"""Partition exact signed baselines and collect complete, sanitized upgrade evidence."""
import shutil
import re
import subprocess
import sys
from common import ROOT, read, write
from fixture_selection import partition
import release

APIS = [26, 35, 36]
PHASES = ['PROOF', 'ACTIVE']
# Only these values may leave the private verification directory as CI artifacts.
REPORT_FIELDS = {'schema', 'mode', 'status', 'baseline', 'baselineSha256', 'candidateSha256',
    'baselineVersion', 'candidateVersion', 'testApkSha256', 'tokenPhase', 'api',
    'uidPreserved', 'networkBlocked', 'rejections', 'workflowRunId'}


def selection(baselines, api, index, count):
    if api not in APIS:
        raise ValueError('Signed upgrade verification requires API 26, 35 or 36.')
    return [dict(baseline=b['id'], api=api, phase=phase)
        for b in partition(baselines, index, count) for phase in PHASES]


def name(case):
    return f"upgrade-{case['baseline']}-{case['api']}-{case['phase']}.json"


def execute(cases, candidate, test_apk, previous, rejections, output, *, mode='release', serial='emulator-5580', env=None):
    output.mkdir(parents=True, exist_ok=True)
    for case in cases:
        subprocess.run(list(map(str, [sys.executable, ROOT / 'scripts/ci/emulator.py', '--api', case['api'],
            '--serial', serial, '--', sys.executable, ROOT / 'scripts/test-upgrade.py', '--mode', mode,
            '--serial', '{serial}', '--baseline-id', case['baseline'], '--baseline-apk', previous[case['baseline']],
            '--candidate-apk', candidate, '--test-apk', test_apk, '--rejection-apks', rejections,
            '--token-phase', case['phase'], '--report', output / name(case)])), check=True, env=env)


def export(cases, source, target):
    """Copy only harness report fields; APKs, keys, configuration and logs stay private."""
    target.mkdir(parents=True, exist_ok=True)
    for case in cases:
        report = read(source / name(case))
        if set(report) != REPORT_FIELDS:
            raise ValueError('Unexpected upgrade report fields; do not publish private data.')
        for field in ['baselineVersion', 'candidateVersion']:
            version = report[field]
            if (set(version) != {'versionName', 'versionCode'} or type(version['versionCode']) is not int
                    or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+', version['versionName'])):
                raise ValueError('Unexpected version fields; do not publish private data.')
        write(target / name(case), report)


def collect(reports, destination, baselines, lock, run_id, *, mode='release'):
    expected = {name(case): (b, case) for b in baselines for api in APIS for case in
        [dict(baseline=b['id'], api=api, phase=phase) for phase in PHASES]}
    actual = list(reports.rglob('*.json'))
    if len(actual) != len(expected) or {p.name for p in actual} != set(expected):
        raise ValueError('Missing, duplicate or unexpected signed upgrade reports.')
    for path in actual:
        b, case = expected[path.name]
        report = read(path)
        if set(report) != REPORT_FIELDS:
            raise ValueError('Unexpected upgrade report fields.')
        release.validate_evidence(report, b, case['api'], case['phase'], lock, run_id, mode=mode)
    # Validate the entire matrix before changing the candidate archive directory.
    for path in actual:
        if (destination / path.name).exists():
            raise ValueError('Never overwrite archived verification evidence.')
    destination.mkdir(parents=True, exist_ok=True)
    for path in actual:
        shutil.copyfile(path, destination / path.name)
    return len(actual)
