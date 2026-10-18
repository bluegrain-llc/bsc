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

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--api', required=True, type=int, choices=[26, 35, 36])
p.add_argument('--page-size-16k', action='store_true')
p.add_argument('--image-tag', choices=['google_apis', 'default'], default='default')
p.add_argument('--serial', default='emulator-5580')
p.add_argument('--keep-launcher', action='store_true', help='Keep the system home app for separate launcher-dependent checks.')
p.add_argument('--ui', action='store_true', help='Verify framework window focus before installing UI test fixtures.')
p.add_argument('command', nargs=argparse.REMAINDER, help='Replace {serial} in the command with this fresh emulator serial.')
a = p.parse_args()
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
    run([sdk() / 'cmdline-tools/latest/bin/avdmanager', 'create', 'avd', '-n', avd, '-k', image, '-p', folder / 'guest.avd', '--device', 'pixel_2'], input='no\n', env=env)
    with (folder / 'emulator.log').open('w') as log:
        process = subprocess.Popen([str(sdk() / 'emulator/emulator'), '-avd', avd, '-port', port, '-no-window', '-no-audio',
            '-no-snapshot', '-gpu', 'swiftshader_indirect', '-no-boot-anim', '-memory', '3072', '-cores', '2'], env=env, stdout=log, stderr=log)
        try:
            deadline = time.monotonic() + 300
            while time.monotonic() < deadline:
                if process.poll() is not None:
                    raise RuntimeError('Disposable emulator exited during boot; free disk bytes: ' + str(__import__('shutil').disk_usage(folder).free) + '\n' + (folder / 'emulator.log').read_text(errors='replace')[-12000:])
                result = subprocess.run([str(adb), '-s', a.serial, 'shell', 'getprop', 'sys.boot_completed'], capture_output=True, text=True, timeout=15)
                if result.stdout.strip() == '1':
                    break
                time.sleep(2)
            else:
                raise RuntimeError('Emulator boot timed out.')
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
