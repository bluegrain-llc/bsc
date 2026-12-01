#!/usr/bin/env python3
"""Test one pending/active state path on a fresh offline emulator, using fixture or release APKs."""
import argparse
import importlib.util
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'scripts/ci'))
from common import digest, module, policy, run, write
from upgrade_rejections import FICTIONAL, VARIANTS, prepare as prepare_rejections, load as load_rejections
updater = module('upgrade_updater', 'scripts/update-app.py')


def replace_candidate(command, *, fictional):
    result = subprocess.run(list(map(str, command)), capture_output=True, text=True, timeout=1800)
    if result.returncode:
        detail = ('\n' + (result.stdout + result.stderr)[-8000:]) if fictional else ' Private output withheld.'
        raise RuntimeError(f'Candidate replacement failed (exit {result.returncode}).' + detail)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--mode', choices=['fixture', 'release'], required=True)
    p.add_argument('--serial', required=True)
    p.add_argument('--baseline-apk', required=True, type=Path)
    p.add_argument('--candidate-apk', required=True, type=Path)
    p.add_argument('--test-apk', required=True, type=Path)
    p.add_argument('--baseline-id', required=True)
    p.add_argument('--token-phase', required=True, choices=['PROOF', 'ACTIVE'])
    p.add_argument('--report', required=True, type=Path)
    p.add_argument('--test-keystore', type=Path)
    p.add_argument('--rejection-apks', type=Path, help='Reuse checksummed invalid APKs prepared for this exact candidate.')
    a = p.parse_args()
    adb, aapt, signer = updater.tools()
    if not a.serial.startswith('emulator-') or run([adb, '-s', a.serial, 'shell', 'getprop', 'ro.kernel.qemu']).strip() != '1':
        p.error('Upgrade tests require an explicitly selected emulator.')
    api_level = int(run([adb, '-s', a.serial, 'shell', 'getprop', 'ro.build.version.sdk']))
    if run([adb, '-s', a.serial, 'shell', 'pm', 'list', 'packages', updater.PACKAGE]).strip():
        p.error('Use a fresh emulator for EACH baseline and token state; an app already exists.')
    for iptables in ['iptables', 'ip6tables']:
        run([adb, '-s', a.serial, 'shell', iptables + ' -C OUTPUT ! -o lo -j REJECT'])
    baseline = next(b for b in policy()['baselines'] if b['id'] == a.baseline_id)
    old = updater.identity(a.baseline_apk, aapt, signer)
    candidate = updater.identity(a.candidate_apk, aapt, signer)
    updater.validate_transition(old, candidate)
    test_certs = frozenset(__import__('re').findall(r'Signer #\d+ certificate SHA-256 digest: (\S+)', run([signer, 'verify', '--print-certs', a.test_apk])))
    if test_certs != old.certificates:
        p.error('Instrumentation must use the exact target signing certificate.')
    if a.mode == 'fixture':
        if old.configuration != FICTIONAL or candidate.configuration != FICTIONAL or not (a.test_keystore or a.rejection_apks):
            p.error('Fixture mode requires fictional configuration and a test key or prepared rejection APKs.')
    elif (os.environ.get('BSC_TRUSTED_RELEASE') != '1' or digest(a.baseline_apk) != baseline['sha256']
            or old.code != baseline['versionCode'] or old.name != baseline['versionName']
            or old.certificates != {policy()['certificateSha256']}):
        p.error('Release mode requires a trusted job and the registered exact signed baseline.')

    def instrument(phase):
        output = run([adb, '-s', a.serial, 'shell', 'am', 'instrument', '-w',
            '-e', 'class', 'com.santacruz.modern.UpgradeStateTest', '-e', 'upgradePhase', phase,
            '-e', 'upgradeTokenPhase', a.token_phase, 'com.santacruz.modern.test/androidx.test.runner.AndroidJUnitRunner'])
        if 'OK (1 test)' not in output or 'INSTRUMENTATION_STATUS_CODE: -3' in output or 'INSTRUMENTATION_STATUS_CODE: -4' in output:
            raise RuntimeError('Upgrade state instrumentation failed or skipped.' + ('\n' + output if a.mode == 'fixture' else ' Private output withheld.'))

    rejections = []
    def rejected(apk, reason):
        result = subprocess.run([sys.executable, str(ROOT / 'scripts/update-app.py'), '--serial', a.serial,
            '--apk', str(apk), '--check-only', '--fixture-test'], capture_output=True, text=True)
        if result.returncode != 1 or reason not in result.stderr:
            detail = ('\n' + result.stderr[-4000:]) if a.mode == 'fixture' else ' Private output withheld.'
            raise RuntimeError(f'Expected update rejection missing: {reason} (updater exit {result.returncode}).' + detail)
        instrument('verify')
        rejections.append(reason)

    run([adb, '-s', a.serial, 'install', '--no-incremental', a.baseline_apk])
    run([adb, '-s', a.serial, 'install', '--no-incremental', a.test_apk])
    instrument('seed')
    with tempfile.TemporaryDirectory(prefix='bsc-negative-') as temp:
        folder = a.rejection_apks
        if folder is None:
            signing_env = os.environ.copy()
            key = a.test_keystore if a.mode == 'fixture' else Path(os.environ['BSC_DISTRIBUTION_KEYSTORE'])
            if a.mode == 'fixture':
                signing_env.update(BSC_DISTRIBUTION_STORE_PASSWORD='android', BSC_DISTRIBUTION_KEY_PASSWORD='android')
            folder = prepare_rejections(a.candidate_apk, Path(temp) / 'apks', key, signing_env)
        prepared = load_rejections(a.candidate_apk, folder)
        for mode, reason in VARIANTS:
            rejected(prepared[mode], reason)
        # Package mismatch is rejected before any installation, using the same production guard.
        from dataclasses import replace
        try:
            updater.validate_transition(old, replace(candidate, package='com.example.incompatible'))
        except ValueError:
            rejections.append('Package identity differs')
        else:
            raise RuntimeError('Incompatible package was accepted.')
        instrument('verify')
        before_uid = updater.uid(adb, a.serial)
        replace_candidate([sys.executable, ROOT / 'scripts/update-app.py', '--serial', a.serial, '--apk', a.candidate_apk,
            '--fixture-test', '--no-launch'], fictional=a.mode == 'fixture')
        if updater.uid(adb, a.serial) != before_uid:
            raise RuntimeError('APK replacement changed the app UID.')
        instrument('verify')
        rejected(a.candidate_apk, 'version')
        rejected(a.baseline_apk, 'version')
    write(a.report, dict(schema=1, mode=a.mode, status='passed', baseline=a.baseline_id,
        baselineSha256=digest(a.baseline_apk), candidateSha256=digest(a.candidate_apk),
        baselineVersion=dict(versionName=old.name, versionCode=old.code),
        candidateVersion=dict(versionName=candidate.name, versionCode=candidate.code),
        testApkSha256=digest(a.test_apk), tokenPhase=a.token_phase,
        api=api_level,
        uidPreserved=True, networkBlocked=True, rejections=rejections,
        workflowRunId=os.environ.get('GITHUB_RUN_ID', 'local')))
    print('APK replacement, persisted state and seven rejection checks passed. No banking Activity or client started.')


if __name__ == '__main__':
    main()
