#!/usr/bin/env python3
"""Record or rehearse reviewed fixtures on an explicit fictional-data emulator."""
import argparse
import hashlib
import json
import math
import re
import subprocess
import time
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / 'scripts/capture/video-scripts.json'
PACKAGE = 'com.santacruz.modern'
RUNNER_VERSION = 3
APP_APK = Path('app/build/outputs/apk/debug/app-debug.apk')
TEST_APK = Path('app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
LOGIN_ACTIONS = {'welcome-enter', 'live-login-entry', 'live-use-another-account', 'live-username', 'live-password', 'live-login'}


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def selected_scenes(policy, chapters=None, only_tests=None):
    by_id = {chapter['id']: chapter for chapter in policy['chapters']}
    requested = chapters or list(by_id)
    if len(set(requested)) != len(requested) or set(requested) - by_id.keys():
        raise ValueError('Unknown or repeated chapter')
    scenes = [(chapter, index, scene) for chapter in requested
              for index, scene in enumerate(by_id[chapter]['scenes'], 1)
              if not only_tests or scene['method'] in only_tests or f"{scene['class']}#{scene['method']}" in only_tests]
    matched = {key for _, _, scene in scenes for key in (scene['method'], f"{scene['class']}#{scene['method']}")}
    if not scenes or (only_tests and set(only_tests) - matched):
        raise ValueError('No matching test for every requested --only-test within selected chapters')
    for _, _, scene in scenes:
        if not all(re.fullmatch(r'[A-Za-z_]\w*', scene[key]) for key in ('class', 'method')):
            raise ValueError('Unsupported test identifier')
    return scenes


def load_events(path):
    if not path.is_file():
        raise ValueError('Missing capture events.jsonl')
    events = [json.loads(line) for line in path.read_text().splitlines() if line.strip()]
    if not events or any(not isinstance(event, dict) or not isinstance(event.get('type'), str)
                         or type(event.get('epochMs')) is not int for event in events):
        raise ValueError('Invalid capture event schema')
    if any(first['epochMs'] > second['epochMs'] for first, second in zip(events, events[1:])):
        raise ValueError('Capture event clock moved backwards')
    return events


def validate_result(result, events, chapter, scene, script_hash, rehearsal=False,
                    recording_epoch=None, raw_duration=None, recorder_stopped_early=False, language=None):
    """Return concrete rejection reasons; test success alone never approves a video."""
    errors = []
    if result.returncode != 0:
        errors.append(f'Instrumentation exited {result.returncode}')
    if not re.search(r'\bOK \(1 test\)', result.stdout):
        errors.append('Instrumentation did not report exactly one passing test')
    if len(re.findall(r'^INSTRUMENTATION_STATUS_CODE: 0\s*$', result.stdout, re.M)) != 1:
        errors.append('Missing unique successful test status (skipped tests are invalid)')
    if re.search(r'INSTRUMENTATION_STATUS_CODE: -(?:1|2|3|4)\b|FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed', result.stdout + result.stderr):
        errors.append('Instrumentation reported failure, crash, or skipped test')
    configurations = [event for event in events if event['type'] == 'configuration']
    starts = [event for event in events if event['type'] == 'scene-start']
    ends = [event for event in events if event['type'] == 'scene-end']
    tests = [event for event in events if event['type'] == 'test-finished']
    mode = 'rehearsal' if rehearsal else 'recording'
    if len(configurations) != 1:
        errors.append('Expected exactly one configuration event')
    else:
        config = configurations[0]
        if any(config.get(key) != value for key, value in
               {'recordingMode': mode, 'preferredMedium': 'SMS', 'scriptSha256': script_hash, 'chapter': chapter}.items()):
            errors.append('Configuration mode, chapter, SMS preference, or storyboard hash mismatch')
        if language is not None and config.get('language') != language:
            errors.append('Recorded UI language does not match the requested language')
    if len(starts) != 1 or len(ends) != 1:
        errors.append('Expected exactly one scene-start and scene-end')
    elif starts[0]['epochMs'] > ends[0]['epochMs']:
        errors.append('Scene end does not follow scene start')
    elif not (ends[0].get('preferredMedium') == 'SMS'
              and (chapter == 'first-use' or ends[0].get('smsAssistanceEnabled') is True)):
        errors.append('Scene ended without restored SMS settings')
    expected_test = f"{PACKAGE}.{scene['class']}#{scene['method']}"
    if len(tests) != 1 or tests[0].get('passed') is not True or tests[0].get('test') != expected_test:
        errors.append('Fixture setup/body/cleanup did not complete successfully once')
    elif ends and tests[0]['epochMs'] < ends[-1]['epochMs']:
        errors.append('Test completed before scene end')
    if len(configurations) == len(starts) == 1 and configurations[0]['epochMs'] > starts[0]['epochMs']:
        errors.append('Scene started before capture configuration')
    if any(event['type'] == 'scene-failure' for event in events):
        errors.append('Capture lifecycle reported a failure')
    autofills = [event for event in events if event['type'] == 'sms-autofill']
    if scene.get('requiresSmsAutofill') and not autofills:
        errors.append('Required actual SMS autofill callback marker missing')
    if any(event.get('manualTyping') is not False for event in autofills):
        errors.append('SMS callback does not declare non-manual input')
    forbidden = {'live-challenge-token', 'live-transaction-code', 'live-payment-code', 'live-beneficiaries-code', 'live-card-answer', 'native-token-answer'}
    if any(event['type'] in ('typing', 'paste') and event.get('action') in forbidden for event in events):
        errors.append('Manual bank-code entry recorded')
    if chapter not in ('first-use', 'login', 'verification') and any(event.get('action') in LOGIN_ACTIONS for event in events):
        errors.append('Quiet feature scene contains login input events')
    if starts and ends:
        if any(event['type'] in ('tap', 'swipe', 'typing', 'paste', 'hold', 'semantic-scroll', 'ime-action', 'clear-text', 'system-action', 'system-back')
               and not starts[0]['epochMs'] <= event['epochMs'] <= ends[-1]['epochMs'] for event in events):
            errors.append('Interactive action or hold lies outside scene lifecycle')
        if scene.get('requiresSmsAutofill') and any(not starts[0]['epochMs'] <= event['epochMs'] <= ends[0]['epochMs'] for event in autofills):
            errors.append('SMS autofill marker lies outside scene')
    if not rehearsal:
        if recorder_stopped_early:
            errors.append('screenrecord stopped before instrumentation completed; recording budget exhausted or recorder failed')
        if recording_epoch is None or raw_duration is None or not math.isfinite(raw_duration) or raw_duration <= 0:
            errors.append('Missing playable raw recording')
        elif ends and raw_duration + 0.5 < (ends[-1]['epochMs'] - recording_epoch) / 1000:
            errors.append('Recording ends before scene-end; truncated footage cannot be published')
        if recording_epoch is not None and starts and starts[0]['epochMs'] < recording_epoch:
            errors.append('Scene begins before recorder launch')
    return errors


class Adb:
    def __init__(self, serial):
        if not re.fullmatch(r'emulator-\d+', serial):
            raise ValueError('Select an explicit emulator serial (emulator-NNNN)')
        self.base = [str(Path.home() / '.local/share/santacruz-tools/android-sdk/platform-tools/adb'), '-s', serial]

    def run(self, *args, check=True, timeout=30):
        return subprocess.run(self.base + list(args), check=check, capture_output=True, text=True, timeout=timeout)

    def shell(self, *args, **kwargs):
        return self.run('shell', *args, **kwargs)

    def verify_emulator(self):
        if self.shell('getprop', 'ro.kernel.qemu').stdout.strip() != '1':
            raise ValueError('Explicit serial is not an Android emulator; refusing all device changes')


def check_checkout(checkout, script_hash):
    marker = json.loads((checkout / '.showcase-capture.json').read_text())
    if marker.get('fictional') is not True or marker.get('format') != 1:
        raise ValueError('Checkout was not generated by prepare-showcase-capture.py')
    hashes = {}
    for key, apk in (('captureBuildSha256', APP_APK), ('captureTestBuildSha256', TEST_APK)):
        path = checkout / apk
        with zipfile.ZipFile(path) as archive:
            if any(Path(name).name in ('bank-integration.json', 'client-config.json') for name in archive.namelist()):
                raise ValueError('Capture APK contains private banking configuration')
            if apk == TEST_APK and hashlib.sha256(archive.read('assets/showcase-script.json')).hexdigest() != script_hash:
                raise ValueError('Capture test APK storyboard is stale; rebuild generated checkout')
        hashes[key] = sha256(path)
    return hashes


def instrument(adb, chapter, scene, rehearsal, timeout, language='es'):
    command = adb.base + ['shell', 'am', 'instrument', '-w', '-r', '-e', 'showcaseChapter', chapter,
                          '-e', 'showcaseLanguage', language,
                          '-e', 'showcaseFast', 'true' if rehearsal else 'false', '-e', 'class',
                          f"{PACKAGE}.{scene['class']}#{scene['method']}",
                          PACKAGE + '.test/androidx.test.runner.AndroidJUnitRunner']
    try:
        return subprocess.run(command, capture_output=True, text=True, timeout=timeout)
    except subprocess.TimeoutExpired as error:
        adb.shell('am', 'force-stop', PACKAGE, check=False)
        def decoded(value):
            return value.decode(errors='replace') if isinstance(value, bytes) else value or ''
        return subprocess.CompletedProcess(command, 124, decoded(error.stdout),
                                           decoded(error.stderr) + '\nScene exceeded explicit recording/rehearsal budget. Split the fixture scene or reduce deliberate holds; no complete capture was produced.\n')


def probe_duration(path):
    result = subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', str(path)],
                            capture_output=True, text=True, check=True, timeout=30)
    return float(result.stdout.strip())


def capture_scene(adb, args, chapter, index, scene, policy, script_hash, hashes):
    dest = args.output / f'{chapter}-{index:02d}'
    # Archive old success too: a stale complete.json must never survive a failed retry/rehearsal.
    if dest.exists():
        attempts = args.output / '.attempts'
        attempts.mkdir(exist_ok=True)
        dest.rename(attempts / f'{dest.name}-{time.time_ns()}')
    dest.mkdir(parents=True)
    info = {'chapter': chapter, 'scenario': index, 'test': scene['class'] + '#' + scene['method'],
            'language': args.language,
            'passed': False, 'emulator': args.serial, 'fictional': True, 'nativeTapOverlay': not args.rehearsal,
            'inputMarkerVersion': 2, 'storyboardRevision': policy['revision'], 'scriptSha256': script_hash,
            'runnerVersion': RUNNER_VERSION, 'recordingBudgetSeconds': args.recording_budget, 'recordingMode': 'rehearsal' if args.rehearsal else 'recording',
            'requiresSmsAutofill': scene.get('requiresSmsAutofill', False), 'manualBankSmsTyping': False,
            'source': 'scripted isolated debug instrumentation; fake bank transports only', **hashes}
    errors = []
    events = []
    recorder = None
    remote = f'/sdcard/showcase-{chapter}-{index}-{time.time_ns()}.mp4'
    recorder_log = None
    try:
        adb.shell('pm', 'clear', PACKAGE)
        adb.shell('cmd', 'locale', 'set-app-locales', PACKAGE, '--user', '0', '--locales', args.language)
        if not args.rehearsal:
            info['recordingStartEpochMs'] = int(adb.shell('date', '+%s%3N').stdout.strip())
            recorder_log = (dest / 'recorder.log').open('w')
            recorder = subprocess.Popen(adb.base + ['shell', 'screenrecord', '--size', '540x1200', '--bit-rate',
                                                   '1800000', '--time-limit', '180', remote],
                                        stdout=subprocess.DEVNULL, stderr=recorder_log)
            time.sleep(0.7)
            if recorder.poll() is not None:
                raise RuntimeError('screenrecord failed to start; inspect recorder.log')
        result = instrument(adb, chapter, scene, args.rehearsal, args.recording_budget, args.language)
        (dest / 'instrumentation.txt').write_text(result.stdout + result.stderr)
        stopped_early = recorder is not None and recorder.poll() is not None
        if recorder is not None:
            stop_recorder(adb, recorder)
            pulled = adb.run('pull', remote, str(dest / 'raw.mp4'), check=False)
            if pulled.returncode:
                errors.append('Could not pull raw recording: ' + pulled.stderr)
        pulled = adb.run('pull', f'/sdcard/Android/data/{PACKAGE}/files/showcase', str(dest / 'captures'), check=False)
        if pulled.returncode:
            errors.append('Could not pull capture evidence: ' + pulled.stderr)
        try:
            events = load_events(dest / 'captures/events.jsonl')
        except (ValueError, OSError) as error:
            errors.append(str(error))
        duration = probe_duration(dest / 'raw.mp4') if (dest / 'raw.mp4').is_file() else None
        info['rawDurationSeconds'] = duration
        errors += validate_result(result, events, chapter, scene, script_hash, args.rehearsal,
                                  info.get('recordingStartEpochMs'), duration, stopped_early, args.language)
    except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
        errors.append(str(error))
    finally:
        if recorder is not None and recorder.poll() is None:
            try:
                stop_recorder(adb, recorder)
            except (OSError, RuntimeError, subprocess.SubprocessError) as error:
                errors.append('Recorder cleanup failed: ' + str(error))
        if recorder_log:
            recorder_log.close()
        if not args.rehearsal:
            try:
                adb.shell('rm', '-f', remote)
            except (OSError, subprocess.SubprocessError) as error:
                errors.append('Remote recording cleanup failed: ' + str(error))
        ends = [event for event in events if event['type'] == 'scene-end']
        info.update({'passed': not errors, 'errors': errors, 'smsPreference': ends[-1].get('preferredMedium') if ends else None,
                     'smsAssistanceEnabled': ends[-1].get('smsAssistanceEnabled') if ends else False,
                     'smsAutofillEvents': sum(event['type'] == 'sms-autofill' for event in events),
                     'scheduledHoldMs': sum(event.get('durationMs', 0) for event in events if event['type'] == 'hold'),
                     'loginInputEvents': sum(event.get('action') in LOGIN_ACTIONS for event in events)})
        filename = 'rehearsal.json' if args.rehearsal else 'complete.json' if not errors else 'failed.json'
        (dest / filename).write_text(json.dumps(info, indent=2) + '\n')
        if errors and args.rehearsal:
            (dest / 'failed.json').write_text(json.dumps(info, indent=2) + '\n')
    print('PASS' if not errors else 'FAILED', dest.name, info['recordingMode'], flush=True)
    for error in errors:
        print('  ' + error, flush=True)
    return not errors


def stop_recorder(adb, recorder):
    # Emulator is explicit and fictional. Never kill host recorder processes or target an implicit device.
    adb.shell('pkill', '-2', 'screenrecord', check=False)
    try:
        recorder.wait(timeout=10)
    except subprocess.TimeoutExpired:
        recorder.terminate()
        recorder.wait(timeout=5)
        raise RuntimeError('screenrecord did not finalize after SIGINT')


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--checkout', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--chapter', action='append')
    parser.add_argument('--only-test', action='append')
    parser.add_argument('--language', choices=('es', 'en', 'de', 'fr', 'ru', 'uk', 'pt'), default='es')
    parser.add_argument('--rehearsal', action='store_true', help='Skip deliberate holds and video; write rehearsal.json only on success')
    parser.add_argument('--recording-budget', type=int, default=165,
                        help='Instrumentation deadline in seconds (1..170); screenrecord hard limit is 180. Split longer scenes.')
    args = parser.parse_args(argv)
    try:
        if not 1 <= args.recording_budget <= 170:
            raise ValueError('--recording-budget must be 1..170 seconds, leaving recorder startup/finalization margin')
        adb = Adb(args.serial)
        policy = json.loads(SCRIPT.read_text())
        scenes = selected_scenes(policy, args.chapter, args.only_test)
        script_hash = sha256(SCRIPT)
        hashes = check_checkout(args.checkout.resolve(), script_hash)
        adb.verify_emulator()  # Must precede install, clear, settings, or any other mutation.
        for apk in (APP_APK, TEST_APK):
            adb.run('install', '-r', str(args.checkout / apk), timeout=120)
        adb.shell('wm', 'dismiss-keyguard')
        adb.shell('settings', 'put', 'system', 'screen_off_timeout', '2147483647')
        args.output.mkdir(parents=True, exist_ok=True)
        results = [capture_scene(adb, args, chapter, index, scene, policy, script_hash, hashes)
                   for chapter, index, scene in scenes]
        return 0 if all(results) else 1
    except (OSError, ValueError, KeyError, zipfile.BadZipFile, subprocess.SubprocessError) as error:
        print(f'Capture failed: {error}', flush=True)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
