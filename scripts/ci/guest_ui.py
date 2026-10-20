"""Prepare UI guests before installing the app; never recover a test failure."""
import re
import time
from common import PACKAGE, run


def configure_navigation(adb, serial, api):
    if api >= 29:
        run([adb, '-s', serial, 'shell', 'cmd', 'overlay', 'enable-exclusive', '--category',
            'com.android.internal.systemui.navbar.threebutton'])
        mode = run([adb, '-s', serial, 'shell', 'cmd', 'overlay', 'lookup', 'android',
            'android:integer/config_navBarInteractionMode']).strip()
        if mode != '0':
            raise RuntimeError('UI guest did not select three-button navigation.')


def prepare(adb, serial):
    if run([adb, '-s', serial, 'shell', 'pm', 'list', 'packages', PACKAGE]).strip():
        raise RuntimeError('UI bootstrap requires a guest with no target app installed.')

    def focused(needles, statusbar_action=None):
        deadline = time.monotonic() + 15
        last = ''
        while time.monotonic() < deadline:
            if statusbar_action:
                run([adb, '-s', serial, 'shell', 'cmd', 'statusbar', statusbar_action], timeout=30)
            windows = run([adb, '-s', serial, 'shell', 'dumpsys', 'window'], timeout=30)
            anrs = set(re.findall(r'Application Not Responding:\s*([A-Za-z0-9_.:]+)', windows))
            if anrs - {'com.android.systemui'}:
                # No target APK exists yet; retain framework diagnostics without recovering.
                try:
                    details = run([adb, '-s', serial, 'shell', 'dumpsys', 'activity', 'lastanr'], timeout=30)
                    if details:
                        print('Fresh guest ANR diagnostics:\n' + details[-12000:], flush=True)
                except Exception:
                    print('Fresh guest ANR diagnostics unavailable.', flush=True)
                raise RuntimeError('Unexpected ANR during guest bootstrap: ' + ', '.join(sorted(anrs)))
            last = next((line for line in windows.splitlines() if 'mCurrentFocus=' in line), '')
            if not anrs and any(needle in last for needle in needles):
                return
            time.sleep(1)
        raise TimeoutError('Guest UI did not respond before app installation: ' + last)

    for attempt in range(2):
        try:
            run([adb, '-s', serial, 'shell', 'am', 'start', '-a', 'android.settings.SETTINGS'], timeout=30)
            focused(['com.android.settings/'])
            focused(['NotificationShade', 'StatusBar', 'com.android.systemui/'], 'expand-notifications')
            focused(['com.android.settings/'], 'collapse')
            return dict(status='ready', navigation='three-button', systemUiRestarted=bool(attempt),
                targetAppAbsent=True, notificationFocusVerified=True)
        except TimeoutError:
            if attempt:
                raise
            # Only a fresh guest's framework process is restarted, before any APK/state exists.
            pids = run([adb, '-s', serial, 'shell', 'pidof', 'com.android.systemui']).split()
            if not pids or not all(re.fullmatch(r'[1-9][0-9]*', pid) for pid in pids):
                raise RuntimeError('Cannot identify the guest System UI process safely.')
            run([adb, '-s', serial, 'shell', 'kill', '-9', *pids])
            print('Restarted guest System UI before installing the target app.', flush=True)
            time.sleep(1)
