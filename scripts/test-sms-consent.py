#!/usr/bin/env python3
"""Exercise the real Play services one-message prompt with synthetic SMS and fake banking.

Run through scripts/ci/emulator.py --api 35 --image-tag google_apis --ui;
both unconfigured debug APKs must already be assembled from this checkout.
"""
import argparse
import json
from pathlib import Path
import selectors
import subprocess
import sys
import time
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parent / 'ci'))
from common import ROOT, digest, run, sdk, write
from instrumentation import results


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    adb = sdk() / 'platform-tools/adb'
    if not args.serial.startswith('emulator-') or run([adb, '-s', args.serial, 'shell', 'getprop', 'ro.kernel.qemu']).strip() != '1':
        parser.error('Select a disposable emulator explicitly.')
    for table in ['iptables', 'ip6tables']:
        run([adb, '-s', args.serial, 'shell', table + ' -C OUTPUT ! -o lo -j REJECT'])
    if 'package:com.google.android.gms' not in run([adb, '-s', args.serial, 'shell', 'pm', 'list', 'packages', 'com.google.android.gms']):
        parser.error('Use an explicit Google APIs emulator image.')
    if run([adb, '-s', args.serial, 'shell', 'pm', 'list', 'packages', 'com.santacruz.modern']).strip():
        parser.error('Use a fresh emulator without app state.')
    apks = [ROOT / 'app/build/outputs/apk/debug/app-debug.apk', ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']
    for apk in apks:
        with zipfile.ZipFile(apk) as archive:
            if {'assets/bank-integration.json', 'assets/client-config.json'} & set(archive.namelist()):
                parser.error('Only unconfigured debug/test APKs may enter this harness.')
        run([adb, '-s', args.serial, 'install', '--no-incremental', apk])
    args.output.mkdir(parents=True, exist_ok=True)
    command = [adb, '-s', args.serial, 'shell', 'am', 'instrument', '-w', '-r', '-e', 'class',
        'com.santacruz.modern.SmsUserConsentDeviceTest', '-e', 'realSmsUserConsent', 'true',
        'com.santacruz.modern.test/androidx.test.runner.AndroidJUnitRunner']
    process = subprocess.Popen(list(map(str, command)), stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    selector = selectors.DefaultSelector()
    selector.register(process.stdout, selectors.EVENT_READ)
    output = b''
    pending = b''
    delivered = []
    deadline = time.monotonic() + 180
    try:
        while process.poll() is None or selector.get_map():
            if time.monotonic() > deadline:
                raise RuntimeError('Actual SMS prompt test timed out.')
            for key, _ in selector.select(timeout=1):
                chunk = __import__('os').read(key.fd, 8192)
                if not chunk:
                    selector.unregister(key.fileobj)
                    continue
                output += chunk
                pending += chunk
                while b'\n' in pending:
                    line, pending = pending.split(b'\n', 1)
                    if line.startswith(b'INSTRUMENTATION_STATUS: smsConsentReady='):
                        case = line.split(b'=', 1)[1].strip().decode()
                        if case in delivered or case not in ['approval', 'denial']:
                            raise RuntimeError('Unexpected or duplicate synthetic delivery request.')
                        run([adb, '-s', args.serial, 'emu', 'sms', 'send', '+18095550123', 'Banco Santa Cruz: codigo 042719'])
                        delivered.append(case)
        process.wait(timeout=10)
    finally:
        if process.poll() is None:
            process.kill()
            process.wait()
        selector.close()
        (args.output / 'instrumentation.txt').write_bytes(output)
        (args.output / 'logcat.txt').write_text(run([adb, '-s', args.serial, 'logcat', '-d', '-t', '3000']))
    cases = results(output.decode(errors='replace'))
    passed = process.returncode == 0 and len(cases) == 2 and all(case['outcome'] == 'passed' for case in cases) and sorted(delivered) == ['approval', 'denial']
    write(args.output / 'report.json', dict(status='passed' if passed else 'failed',
        serial=args.serial, api=int(run([adb, '-s', args.serial, 'shell', 'getprop', 'ro.build.version.sdk'])),
        networkBlocked=True, syntheticMessages=delivered, cases=cases,
        apkSha256=digest(apks[0]), testApkSha256=digest(apks[1])))
    if passed:
        run([adb, '-s', args.serial, 'pull', '/sdcard/Android/data/com.santacruz.modern/files/sms-consent-qa', args.output / 'screenshots'])
    print('Actual Android SMS consent: ' + ('approval and denial passed.' if passed else 'failed; retained report has details.'))
    return 0 if passed else 1


if __name__ == '__main__':
    sys.exit(main())
