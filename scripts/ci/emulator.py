#!/usr/bin/env python3
"""Run one command on a new disposable emulator with guest networking blocked."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import tempfile
import time
from common import run, sdk
from guest_boot import start_guest

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--api', required=True, type=int, choices=[26, 35, 36])
p.add_argument('--page-size-16k', action='store_true')
p.add_argument('--image-tag', choices=['google_apis', 'default'], default='default')
p.add_argument('--serial', default='emulator-5580')
p.add_argument('--keep-launcher', action='store_true', help='Keep the system home app for separate launcher-dependent checks.')
p.add_argument('--save-clean-template', type=Path, help='Save a local pre-installation snapshot without running a test command.')
p.add_argument('--clean-template', type=Path, help='Clone a locally prepared clean guest before this scenario.')
p.add_argument('--ui', action='store_true', help='Verify framework window focus before installing UI test fixtures.')
p.add_argument('command', nargs=argparse.REMAINDER, help='Replace {serial} in the command with this fresh emulator serial.')
a = p.parse_args()
if a.save_clean_template and (a.clean_template or a.command or a.save_clean_template.exists()):
    p.error('Saving a clean template requires a new directory and no test command or source template.')
port = a.serial.removeprefix('emulator-')
if not a.serial.startswith('emulator-') or not port.isdigit() or int(port) % 2:
    p.error('Use an explicit even emulator port.')
adb = sdk() / 'platform-tools/adb'
if a.serial in run([adb, 'devices']).split():
    p.error('Chosen emulator serial is already in use; refusing to touch it.')
image = f'system-images;android-{a.api};' + ('google_apis_ps16k' if a.page_size_16k else a.image_tag) + ';x86_64'
with tempfile.TemporaryDirectory(prefix='bsc-ci-avd-') as temp:
    folder = Path(temp)
    env = dict(os.environ, ANDROID_AVD_HOME=str(folder), ANDROID_SERIAL=a.serial)
    avd = 'bsc-ci-' + folder.name.removeprefix('bsc-ci-avd-')
    if a.clean_template:
        from clean_snapshots import clone
        avd = clone(a.clean_template, folder, sdk(), a.api, image)
    else:
        run([sdk() / 'cmdline-tools/latest/bin/avdmanager', 'create', 'avd', '-n', avd, '-k', image, '-p', folder / 'guest.avd', '--device', 'pixel_2'], input='no\n', env=env)
        if a.save_clean_template:
            config = folder / 'guest.avd/config.ini'
            lines = [line for line in config.read_text().splitlines() if line.split('=', 1)[0].strip() != 'disk.dataPartition.size']
            config.write_text('\n'.join([*lines, 'disk.dataPartition.size=1G', '']))
    snapshot_args = (['-snapshot', 'bsc-clean', '-no-snapshot-save'] if a.clean_template else
                     ['-no-snapshot-load', '-no-snapshot-save'] if a.save_clean_template else ['-no-snapshot'])
    process = start_guest([str(sdk() / 'emulator/emulator'), '-avd', avd, '-port', port, '-no-window', '-no-audio',
        *(['-partition-size', '1024'] if a.clean_template or a.save_clean_template else []),
        *snapshot_args, '-gpu', 'swiftshader_indirect', '-no-boot-anim', '-memory', '3072', '-cores', '2'],
        adb, a.serial, folder, env, wipe_data=not bool(a.clean_template))
    try:
        if a.clean_template:
            from clean_snapshots import require_restored
            require_restored(folder)
        for attempt in range(5):
            # adbd can disconnect before acknowledging a successful root restart.
            subprocess.run([str(adb), '-s', a.serial, 'root'], capture_output=True, timeout=30)
            run([adb, '-s', a.serial, 'wait-for-device'], timeout=60)
            check = subprocess.run([str(adb), '-s', a.serial, 'shell', 'id', '-u'], capture_output=True, text=True, timeout=20)
            if check.returncode == 0 and check.stdout.strip() == '0':
                break
            time.sleep(1)
        else:
            raise RuntimeError('Disposable guest cannot provide the root access required to block networking.')
        if a.ui:
            from guest_ui import configure_navigation, prepare as prepare_ui
            configure_navigation(adb, a.serial, a.api)
        if not a.keep_launcher:
            # These newly created guests run explicit Activities, not home/recents tests.
            # A launcher ANR can otherwise cover the app and block clipboard/accessibility.
            for launcher in ['com.android.launcher3', 'com.google.android.apps.nexuslauncher']:
                if 'package:' + launcher in run([adb, '-s', a.serial, 'shell', 'pm', 'list', 'packages', launcher]).splitlines():
                    run([adb, '-s', a.serial, 'shell', 'pm', 'disable-user', '--user', '0', launcher])
                    if 'package:' + launcher not in run([adb, '-s', a.serial, 'shell', 'pm', 'list', 'packages', '-d', launcher]).splitlines():
                        raise RuntimeError('Disposable guest launcher was not disabled.')
                    print('Disabled disposable guest home app: ' + launcher, flush=True)
        mobile_data = ['settings put global mobile_data 0']
        phone = run([adb, '-s', a.serial, 'shell', 'service', 'check', 'phone']).strip()
        if phone == 'Service phone: found':
            mobile_data.append('svc data disable')
        elif phone == 'Service phone: not found':
            print('Guest has no phone service; mobile_data=0 and verified IPv4/IPv6 firewall are required.', flush=True)
        else:
            raise RuntimeError('Unexpected guest phone-service status: ' + phone)
        # The firewall is mandatory even when a specialized image lacks telephony.
        for command in ['iptables -I OUTPUT ! -o lo -j REJECT', 'ip6tables -I OUTPUT ! -o lo -j REJECT',
                'iptables -C OUTPUT ! -o lo -j REJECT', 'ip6tables -C OUTPUT ! -o lo -j REJECT',
                'svc wifi disable', *mobile_data, 'settings put global airplane_mode_on 1',
                'settings put global window_animation_scale 0', 'settings put global transition_animation_scale 0',
                'settings put global animator_duration_scale 0', 'input keyevent 82']:
            for attempt in range(5):
                result = subprocess.run([str(adb), '-s', a.serial, 'shell', command], capture_output=True, text=True, timeout=30)
                if result.returncode == 0:
                    break
                time.sleep(1)
            else:
                # Bootstrap commands contain no private inputs; retain actionable diagnostics.
                raise RuntimeError('Guest setup failed: ' + command + '\n' + result.stdout + result.stderr)
        if a.page_size_16k and run([adb, '-s', a.serial, 'shell', 'getconf', 'PAGE_SIZE']).strip() != '16384':
            raise RuntimeError('Guest is not using 16 KB pages.')
        if a.ui:
            readiness = prepare_ui(adb, a.serial)
            env['BSC_GUEST_UI_BOOTSTRAP'] = json.dumps(readiness)
            print('Guest framework UI readiness: ' + json.dumps(readiness, sort_keys=True), flush=True)
        if a.save_clean_template or a.clean_template:
            if run([adb, '-s', a.serial, 'shell', 'pm', 'list', 'packages', 'com.santacruz.modern']).strip():
                raise RuntimeError('Clean snapshot guest already contains app state.')
        if a.save_clean_template:
            saved = run([adb, '-s', a.serial, 'emu', 'avd', 'snapshot', 'save', 'bsc-clean'])
            if 'OK' not in saved.splitlines():
                raise RuntimeError('Emulator did not confirm the clean snapshot save.')
        else:
            command = a.command[1:] if a.command[:1] == ['--'] else a.command
            if not command:
                p.error('A test command is required.')
            subprocess.run([arg.replace('{serial}', a.serial) for arg in command], env=env, check=True)
    finally:
        subprocess.run([str(adb), '-s', a.serial, 'emu', 'kill'], capture_output=True, timeout=20)
        try:
            process.wait(timeout=20)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait()

        # adb may briefly retain an offline transport after qemu has exited.
        deadline = time.monotonic() + 15
        while a.serial in run([adb, 'devices']).split() and time.monotonic() < deadline:
            time.sleep(0.5)
        if a.serial in run([adb, 'devices']).split():
            raise RuntimeError('Disposable emulator transport did not disappear after shutdown.')
    if a.save_clean_template:
        from clean_snapshots import export
        export(folder, a.save_clean_template, avd, sdk(), a.api, image)
        print('Saved clean pre-installation template: ' + str(a.save_clean_template), flush=True)
