#!/usr/bin/env python3
"""Test one pending/active state path on a fresh offline emulator, using fixture or release APKs."""
import argparse
import importlib.util
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'scripts/ci'))
from common import digest, module, policy, run, sdk, write
updater = module('upgrade_updater', 'scripts/update-app.py')
FICTIONAL = {'appId': 'upgrade-fixture-app', 'signingSecret': 'upgrade-fixture-secret'}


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
        if old.configuration != FICTIONAL or candidate.configuration != FICTIONAL or not a.test_keystore:
            p.error('Fixture mode requires fictional configuration and the temporary test keystore.')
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
            raise RuntimeError('Expected update rejection missing: ' + reason)
        instrument('verify')
        rejections.append(reason)

    run([adb, '-s', a.serial, 'install', '--no-incremental', a.baseline_apk])
    run([adb, '-s', a.serial, 'install', '--no-incremental', a.test_apk])
    instrument('seed')
    with tempfile.TemporaryDirectory(prefix='bsc-negative-') as temp:
        folder = Path(temp)
        other_key = folder / 'other.p12'
        run([Path(os.environ['JAVA_HOME']) / 'bin/keytool', '-genkeypair', '-keystore', other_key,
            '-storepass', 'android', '-keypass', 'android', '-alias', 'fixture', '-keyalg', 'RSA',
            '-dname', 'CN=Fictional Upgrade Rejection', '-validity', '2'])
        signing_env = os.environ.copy()
        key = a.test_keystore if a.mode == 'fixture' else Path(os.environ['BSC_DISTRIBUTION_KEYSTORE'])
        if a.mode == 'fixture':
            signing_env.update(BSC_DISTRIBUTION_STORE_PASSWORD='android', BSC_DISTRIBUTION_KEY_PASSWORD='android')
        for mode, reason in [('missing', 'no bank connection configuration'), ('changed', 'configuration changed'),
                ('signer', 'Signing certificate differs'), ('legacy', 'Legacy client configuration')]:
            unsigned, signed = folder / 'unsigned.apk', folder / 'negative.apk'
            with zipfile.ZipFile(a.candidate_apk) as original, zipfile.ZipFile(unsigned, 'w') as modified:
                for item in original.infolist():
                    if item.filename.startswith('META-INF/') or (item.filename == 'assets/bank-integration.json' and mode != 'signer'):
                        continue
                    # Temporary rejection APKs favor preparation speed over size.
                    modified.writestr(item, original.read(item.filename), compresslevel=1)
                if mode == 'changed':
                    modified.writestr('assets/bank-integration.json', json.dumps(FICTIONAL | {'appId': 'different-fictional-app'}))
                elif mode == 'legacy':
                    modified.writestr('assets/client-config.json', '{}')
            aligned = folder / 'aligned.apk'
            run([sdk() / 'build-tools/36.0.0/zipalign', '-f', '-P', '16', '4', unsigned, aligned])
            run([signer, 'sign', '--ks', other_key if mode == 'signer' else key,
                '--ks-pass', 'pass:android' if mode == 'signer' else 'env:BSC_DISTRIBUTION_STORE_PASSWORD',
                '--key-pass', 'pass:android' if mode == 'signer' else 'env:BSC_DISTRIBUTION_KEY_PASSWORD',
                '--out', signed, aligned], env=signing_env)
            rejected(signed, reason)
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
        run([sys.executable, ROOT / 'scripts/update-app.py', '--serial', a.serial, '--apk', a.candidate_apk,
            '--fixture-test', '--no-launch'])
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
