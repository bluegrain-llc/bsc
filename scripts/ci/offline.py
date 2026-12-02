#!/usr/bin/env python3
"""Run the reviewed offline allowlist on an explicit emulator; retain real outcomes."""
import argparse
import os
import subprocess
import zipfile
from common import ROOT, read, run, sdk, write, gradle
from instrumentation import batches, junit, results, shard

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--serial', required=True)
p.add_argument('--output', type=__import__('pathlib').Path, required=True)
p.add_argument('--page-size-16k', action='store_true')
p.add_argument('--capture-evidence', action='store_true', help='Retain successful localization screenshots; assertions and failure diagnostics always run.')
p.add_argument('--prebuilt', action='store_true', help='Install APKs already assembled from this checkout without invoking Gradle.')
p.add_argument('--shard-index', type=int, default=0, help='Zero-based index of a test shard.')
p.add_argument('--shard-count', type=int, default=1, help='Number of shards covering the selected test groups.')
p.add_argument('--split-class', action='append', default=[], help='Shard independent methods of this large class across separate guests.')
p.add_argument('--only', action='append', help='Run a subset of reviewed offline classes.')
a = p.parse_args()
adb = sdk() / 'platform-tools/adb'
if not a.serial.startswith('emulator-') or run([adb, '-s', a.serial, 'shell', 'getprop', 'ro.kernel.qemu']).strip() != '1':
    p.error('Select an emulator explicitly.')
api = int(run([adb, '-s', a.serial, 'shell', 'getprop', 'ro.build.version.sdk']))
selection = read(ROOT / 'scripts/ci/offline-tests.json')
selected = [t for t in selection['tests'] if api >= selection['minimumApi'].get(t, 26)]
if a.only:
    available = set(selection['tests']) | {t.split('#')[0] for t in selection['tests']}
    unknown = set(a.only) - available
    if unknown:
        p.error('Unknown offline test selection: ' + ', '.join(sorted(unknown)))
    selected = [t for t in selected if t.split('#')[0] in a.only or t in a.only]
    if not selected:
        p.error('No reviewed tests selected.')
if a.page_size_16k:
    if run([adb, '-s', a.serial, 'shell', 'getconf', 'PAGE_SIZE']).strip() != '16384':
        p.error('This task requires an actual 16 KB guest kernel.')
    selected = ['ReleaseCompatibilityTest#nativeLibrariesLoadWithSixteenKiBPages']
try:
    timing_data = read(ROOT / 'scripts/ci/offline-timings.json')
    profile = timing_data.get('apis', {}).get(str(api), timing_data)
    unknown = set(a.split_class) - {test.split('#')[0] for test in selection['tests']}
    if unknown:
        p.error('Unknown split class: ' + ', '.join(sorted(unknown)))
    selected = shard(selected, a.shard_index, a.shard_count,
                     profile['classes'], a.split_class, profile.get('tests'))
except ValueError as error:
    p.error(str(error))
if os.environ.get('BSC_BANK_INTEGRATION_CONFIG') or os.environ.get('BSC_SIDELOAD_INTEGRATION_CONFIG'):
    p.error('The offline suite uses an unconfigured debug build and fictional transports.')
if run([adb, '-s', a.serial, 'shell', 'pm', 'list', 'packages', 'com.santacruz.modern']).strip():
    p.error('Use a fresh emulator with no existing application state.')
a.output.mkdir(parents=True, exist_ok=True)
if not a.prebuilt:
    with (a.output / 'gradle.txt').open('w') as log:
        subprocess.run(list(map(str, gradle('--no-daemon', '--console=plain', ':app:assembleDebug', ':app:assembleDebugAndroidTest'))),
            cwd=ROOT, env=dict(os.environ, ANDROID_SERIAL=a.serial), stdout=log, stderr=subprocess.STDOUT, check=True)
apks = [ROOT / 'app/build/outputs/apk/debug/app-debug.apk', ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']
for apk in apks:
    if not apk.is_file():
        p.error('Build both debug APKs before using --prebuilt; missing ' + str(apk))
    with zipfile.ZipFile(apk) as archive:
        if {'assets/bank-integration.json', 'assets/client-config.json'} & set(archive.namelist()):
            p.error('The offline suite requires unconfigured APKs.')
for apk in apks:
    run([adb, '-s', a.serial, 'install', '--no-incremental', apk])
# Test classes use separate instrumentation processes while preserving app data/UID.
# API 26 native PDF errors require additional per-case isolation for PDF classes.
result_code = 0
batch_timings = []
import time
deadline = time.monotonic() + 2400
with (a.output / 'instrumentation.txt').open('w') as log, (a.output / 'logcat-continuous.txt').open('w') as device_log:
    # The emulator/configuration guards above limit this stream to fictional fixtures.
    logger = subprocess.Popen([str(adb), '-s', a.serial, 'logcat', '-v', 'threadtime'],
        stdout=device_log, stderr=subprocess.STDOUT)
    try:
        for batch in batches(selected, api):
            print(f"Running {batch[0].split('#')[0]}: {len(batch)} selected tests", flush=True)
            args = [adb, '-s', a.serial, 'shell', 'am', 'instrument', '-w', '-r', '-e', 'class',
                ','.join('com.santacruz.modern.' + test for test in batch), '-e', 'pageSize16k', str(a.page_size_16k).lower(),
                '-e', 'listener', 'com.santacruz.modern.CiTimingListener',
                '-e', 'captureEvidence', str(a.capture_evidence).lower(),
                'com.santacruz.modern.test/androidx.test.runner.AndroidJUnitRunner']
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                result_code = 1
                break
            try:
                started = time.monotonic()
                result = subprocess.run(list(map(str, args)), stdout=log, stderr=subprocess.STDOUT, timeout=min(900, remaining))
                batch_timings.append(dict(tests=batch, seconds=time.monotonic() - started))
                result_code = result_code or result.returncode
            except subprocess.TimeoutExpired:
                result_code = 1
                break
    finally:
        try:
            logger.terminate()
            try:
                logger.wait(timeout=5)
            except subprocess.TimeoutExpired:
                logger.kill()
                logger.wait(timeout=5)
        except (OSError, subprocess.TimeoutExpired) as error:
            device_log.write(f'Logcat cleanup failed: {error}\n')
cases = results((a.output / 'instrumentation.txt').read_text())
junit(cases, a.output / 'junit.xml')
counts = {key: sum(c['outcome'] == key for c in cases) for key in ['passed', 'failed', 'skipped']}
actual = [c['classname'].removeprefix('com.santacruz.modern.') + '#' + c['name'] for c in cases]
report = dict(api=api, captureEvidence=a.capture_evidence, selected=selected, outcomes=counts, excluded=selection['excluded'], excludedMethods=selection['excludedMethods'], manualChecks=selection.get('manualChecks', {}),
    batchTimings=batch_timings,
    shard=dict(index=a.shard_index, count=a.shard_count, splitClasses=a.split_class),
    unavailableOnApi=[t for t in selection['tests'] if t not in selected and api < selection['minimumApi'].get(t, 26)])
disabled = run([adb, '-s', a.serial, 'shell', 'pm', 'list', 'packages', '-d']).splitlines()
report['disabledGuestLaunchers'] = [name for name in ['com.android.launcher3', 'com.google.android.apps.nexuslauncher'] if 'package:' + name in disabled]
report['uiBootstrap'] = __import__('json').loads(os.environ.get('BSC_GUEST_UI_BOOTSTRAP', '{"status":"not-requested"}'))
write(a.output / 'offline.json', report)
# These locations contain only screenshots and diagnostics from fictional fixtures.
for folder in ['language-qa', 'revision-language-qa', 'publishing-qa', 'publishing-assets', 'login-diagnostics']:
    subprocess.run([str(adb), '-s', a.serial, 'pull', '/sdcard/Android/data/com.santacruz.modern/files/' + folder, str(a.output / folder)], capture_output=True)
print(counts, flush=True)
if result_code or counts['failed'] or counts['skipped'] or sorted(actual) != sorted(selected):
    # Only this fresh, network-blocked guest and fictional fixtures are recorded.
    for name, command in [('logcat.txt', ['logcat', '-d', '-t', '1500']),
            ('windows.txt', ['shell', 'dumpsys', 'window', 'windows']),
            ('processes.txt', ['shell', 'dumpsys', 'activity', 'processes']),
            ('last-anr.txt', ['shell', 'dumpsys', 'activity', 'lastanr'])]:
        diagnostic = subprocess.run([str(adb), '-s', a.serial, *command], capture_output=True, text=True, timeout=30)
        (a.output / name).write_text(diagnostic.stdout + diagnostic.stderr)
    raise SystemExit('Offline test gate failed; inspect reports (skipped checks are never passes).')
