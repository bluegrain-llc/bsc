"""Framework recovery is allowed only before target installation, never for app failures."""
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ci'))
import guest_ui


class GuestUiTest(unittest.TestCase):
    def fixture(self, unhealthy=False, installed=False, other_anr=False):
        state = dict(phase='settings', unhealthy=unhealthy, now=0)
        commands = []

        def run(command, **kwargs):
            command = list(map(str, command))
            commands.append(command)
            tail = command[4:]
            if tail[:3] == ['pm', 'list', 'packages']:
                return 'package:' + guest_ui.PACKAGE if installed else ''
            if tail[:2] == ['am', 'start']:
                state['phase'] = 'settings'
            if tail == ['cmd', 'statusbar', 'expand-notifications']:
                state['phase'] = 'shade'
            if tail == ['cmd', 'statusbar', 'collapse']:
                state['phase'] = 'settings'
            if tail == ['dumpsys', 'window']:
                if other_anr:
                    return 'Application Not Responding: ' + str(other_anr)
                if state['unhealthy']:
                    return 'Application Not Responding: com.android.systemui'
                return 'mCurrentFocus=Window{1 u0 ' + ('NotificationShade' if state['phase'] == 'shade'
                    else 'com.android.settings/.Settings') + '}'
            if tail == ['pidof', 'com.android.systemui']:
                return '123'
            if tail[:2] == ['kill', '-9']:
                self.assertEqual(['123'], tail[2:])
                state['unhealthy'] = False
            return ''

        def sleep(seconds):
            state['now'] += seconds

        return state, commands, run, sleep

    def exercise(self, **kwargs):
        state, commands, run, sleep = self.fixture(**kwargs)
        with patch.object(guest_ui, 'run', side_effect=run), patch.object(guest_ui.time, 'monotonic', side_effect=lambda: state['now']), \
                patch.object(guest_ui.time, 'sleep', side_effect=sleep):
            result = guest_ui.prepare('/fake/adb', 'emulator-5580')
        return result, commands

    def test_navigation_requires_effective_three_button_mode(self):
        with patch.object(guest_ui, 'run', side_effect=['', '2']), self.assertRaisesRegex(RuntimeError, 'three-button'):
            guest_ui.configure_navigation('/fake/adb', 'emulator-5580', 36)
        with patch.object(guest_ui, 'run') as run:
            guest_ui.configure_navigation('/fake/adb', 'emulator-5580', 26)
            run.assert_not_called()

    def test_healthy_ui_does_not_restart_system_processes(self):
        result, commands = self.exercise()
        self.assertEqual('ready', result['status'])
        self.assertTrue(result['notificationFocusVerified'])
        self.assertFalse(result['systemUiRestarted'])
        self.assertFalse(any('kill' in command for command in commands))

    def test_system_ui_recovery_precedes_install_and_is_reported(self):
        result, commands = self.exercise(unhealthy=True)
        self.assertTrue(result['systemUiRestarted'])
        self.assertTrue(result['targetAppAbsent'])
        self.assertEqual(1, sum('kill' in command for command in commands))
        self.assertFalse(any('install' in command for command in commands))

    def test_installed_target_or_other_anr_is_never_recovered(self):
        for options in [dict(installed=True), dict(other_anr='com.android.settings'),
                dict(other_anr='com.android.systemui:other')]:
            state, commands, run, sleep = self.fixture(**options)
            with self.subTest(options=options), patch.object(guest_ui, 'run', side_effect=run), \
                    patch.object(guest_ui.time, 'monotonic', side_effect=lambda: state['now']), \
                    patch.object(guest_ui.time, 'sleep', side_effect=sleep), self.assertRaises(RuntimeError):
                guest_ui.prepare('/fake/adb', 'emulator-5580')
            self.assertFalse(any('kill' in command for command in commands))
