"""Offline tests of capture preparation, provenance, lifecycle evidence and failure paths."""
import argparse
import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import Mock, patch

SCRIPTS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(SCRIPTS))


def module(name, filename):
    spec = importlib.util.spec_from_file_location(name, SCRIPTS / filename)
    value = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(value)
    return value


prepare = module('prepare_showcase', 'prepare-showcase-capture.py')
capture = module('capture_showcase', 'capture-showcase.py')
SCENE = {'class': 'ExampleTest', 'method': 'works', 'requiresSmsAutofill': False}
POLICY = {'revision': 5, 'chapters': [{'id': 'accounts', 'quietSetup': True, 'scenes': [SCENE]}]}
SUCCESS = subprocess.CompletedProcess([], 0, 'INSTRUMENTATION_STATUS_CODE: 0\nOK (1 test)\n', '')


def events(mode='rehearsal'):
    return [
        {'type': 'configuration', 'epochMs': 1000, 'chapter': 'accounts', 'preferredMedium': 'SMS',
         'recordingMode': mode, 'scriptSha256': 'hash', 'language': 'es'},
        {'type': 'scene-start', 'epochMs': 1100},
        {'type': 'tap', 'epochMs': 1200, 'action': 'balance-privacy', 'x': 20, 'y': 40},
        {'type': 'scene-end', 'epochMs': 2000, 'preferredMedium': 'SMS', 'smsAssistanceEnabled': True},
        {'type': 'test-finished', 'epochMs': 2100, 'passed': True, 'test': 'com.santacruz.modern.ExampleTest#works'},
    ]


class PreparationTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name) / 'source'
        self.root.mkdir()
        self.output = Path(self.temp.name) / 'generated'
        self.write('scripts/capture/video-scripts.json', json.dumps(POLICY))
        self.write('scripts/capture/ShowcaseScript.kt', 'package com.santacruz.modern\n')
        self.write('app/src/main/java/com/santacruz/modern/MainActivity.kt', '''
class MainActivity {
    fun start() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        LiveBankScreen(onExit = { finish() })
    }
}
''')
        self.fixture = self.write(str(prepare.TESTS / 'ExampleTest.kt'), '''
class ExampleTest {
    @Before fun setup() { resetSms(); launch() }
    @After fun arbitraryCleanupName() { resetSms(); closeActivity() }
    @Test fun works() {
        val literal = "@Test fun fake() { .performClick() }"
        // .performClick() is not code
        onNode().performClick()
    }
    @Test fun expression() = helper("}")
}
''')

    def write(self, name, content):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content)
        return path

    def test_generator_keeps_source_and_security_untouched_and_finishes_before_cleanup(self):
        original = self.fixture.read_text()
        self.write('app/src/main/assets/bank-integration.json', 'PRIVATE')
        self.write('app/src/main/assets/client-config.json', 'PRIVATE')
        prepare.prepare(self.root, self.output)
        self.assertEqual(self.fixture.read_text(), original)
        activity = (self.output / 'app/src/main/java/com/santacruz/modern/MainActivity.kt').read_text()
        self.assertIn('window.clearFlags', activity)
        self.assertIn('transport = com.santacruz.modern.network.BankTransport', activity)
        self.assertIn('tokenCode = { _, _, _ -> null }', activity)
        self.assertIn('tokenStoreFactory = { ShowcaseFirstUseTokenStore }', activity)
        generated = (self.output / prepare.TESTS / 'ExampleTest.kt').read_text()
        self.assertEqual(generated.count('ShowcaseScript.enterTest()'), 2)
        self.assertEqual(generated.count('finally { ShowcaseScript.finish() }'), 2)
        self.assertIn('Rule(order = Int.MIN_VALUE)', generated)
        self.assertIn('@After fun arbitraryCleanupName() { resetSms(); closeActivity() }', generated)
        self.assertIn('onNode().showcaseClick()', generated)
        self.assertIn('"@Test fun fake() { .performClick() }"', generated)
        self.assertIn('// .performClick() is not code', generated)
        self.assertFalse((self.output / 'app/src/main/assets/bank-integration.json').exists())
        self.assertFalse((self.output / 'app/src/main/assets/client-config.json').exists())
        self.assertIn('window.addFlags', (self.root / 'app/src/main/java/com/santacruz/modern/MainActivity.kt').read_text())

    def test_missing_method_fails_before_checkout_creation(self):
        self.fixture.write_text(self.fixture.read_text().replace('fun works()', 'fun renamed()'))
        with self.assertRaisesRegex(prepare.PreparationError, 'missing/unsupported.*works'):
            prepare.prepare(self.root, self.output)
        self.assertFalse(self.output.exists())

    def test_secure_dialogs_are_visible_only_in_generated_capture_source(self):
        name = 'app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt'
        source = ('token(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)\n'
                  'login(securePolicy = SecureFlagPolicy.SecureOn)\n')
        path = self.write(name, source)
        prepare.prepare(self.root, self.output)
        self.assertEqual(path.read_text(), source)
        generated = (self.output / name).read_text()
        self.assertEqual(generated.count('SecureFlagPolicy.SecureOff'), 2)
        self.assertNotIn('SecureFlagPolicy.SecureOn', generated)

    def test_new_secure_dialog_is_rejected_before_copying(self):
        self.write('app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt',
                   'token(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)\n'
                   'login(securePolicy = SecureFlagPolicy.SecureOn)\n'
                   'newDialog(policy = SecureFlagPolicy.SecureOn)\n')
        with self.assertRaisesRegex(prepare.PreparationError, 'additional secure dialog'):
            prepare.prepare(self.root, self.output)
        self.assertFalse(self.output.exists())

    def test_unsupported_security_anchor_fails_without_weakening_source(self):
        path = self.root / 'app/src/main/java/com/santacruz/modern/MainActivity.kt'
        path.write_text(path.read_text().replace('window.addFlags', 'protectWindow.addFlags'))
        original = path.read_text()
        with self.assertRaisesRegex(prepare.PreparationError, 'capture window protection'):
            prepare.prepare(self.root, self.output)
        self.assertEqual(path.read_text(), original)
        self.assertFalse(self.output.exists())

    def test_overlapping_or_existing_checkout_rejected(self):
        for output in (self.root, self.root / 'child', self.root.parent):
            with self.subTest(output=output), self.assertRaises(prepare.PreparationError):
                prepare.prepare(self.root, output)
        self.output.mkdir()
        sentinel = self.output / 'keep'
        sentinel.write_text('parent work')
        with self.assertRaisesRegex(prepare.PreparationError, 'existing'):
            prepare.prepare(self.root, self.output)
        self.assertEqual(sentinel.read_text(), 'parent work')

    def test_nested_raw_strings_comments_and_expression_methods_remain_balanced(self):
        source = '''class Sample {
@Test fun one() { val data = """{"nested":{"x":"}"}}"""; /* { /* } */ } */ action() }
@Test fun two() = helper(
    "brace}", { nested() }
)
}'''
        result = prepare.instrument_fixture(source, 'Sample', {'one', 'two'})
        code = prepare.kotlin_code(result)
        self.assertEqual(code.count('{'), code.count('}'))
        self.assertEqual(result.count('ShowcaseScript.enterTest()'), 2)
        self.assertIn('helper(\n    "brace}", { nested() }\n)', result)

    def test_interactions_in_code_only_and_shared_navigation_are_instrumented(self):
        source = '.performTextClearance().performTextInput(".performClick()")\nnode.performScrollTo().performClick()'
        converted = prepare.instrument_interactions(source)
        self.assertIn('.showcaseTextClearance().showcaseTextInput(".performClick()")', converted)
        self.assertIn('node.showcaseScrollTo().showcaseClick()', converted)

    def test_copy_failure_removes_only_partial_generated_output(self):
        with patch.object(prepare.shutil, 'copy2', side_effect=OSError('disk full')):
            with self.assertRaisesRegex(OSError, 'disk full'):
                prepare.prepare(self.root, self.output)
        self.assertFalse(self.output.exists())
        self.assertTrue(self.fixture.exists())


class EvidenceTests(unittest.TestCase):
    def test_recorded_language_cannot_be_relabelled_for_another_page(self):
        self.assertEqual(capture.validate_result(SUCCESS, events(), 'accounts', SCENE,
                                               'hash', rehearsal=True, language='es'), [])
        self.assertIn('Recorded UI language does not match the requested language',
                      capture.validate_result(SUCCESS, events(), 'accounts', SCENE,
                                              'hash', rehearsal=True, language='uk'))

    def validate(self, evidence=None, result=SUCCESS, **kwargs):
        return capture.validate_result(result, evidence if evidence is not None else events(),
                                       'accounts', SCENE, 'hash', rehearsal=True, **kwargs)

    def test_valid_rehearsal_requires_complete_fixture_lifecycle(self):
        self.assertEqual(self.validate(), [])
        for kind in ('configuration', 'scene-start', 'scene-end', 'test-finished'):
            with self.subTest(kind=kind):
                self.assertTrue(self.validate([event for event in events() if event['type'] != kind]))
                duplicate = events()
                duplicate.append(next(event.copy() for event in duplicate if event['type'] == kind))
                self.assertTrue(self.validate(duplicate))

    def test_skips_crashes_nonzero_exit_and_cleanup_failures_cannot_pass(self):
        for result in (subprocess.CompletedProcess([], 1, SUCCESS.stdout, ''),
                       subprocess.CompletedProcess([], 0, SUCCESS.stdout + 'INSTRUMENTATION_STATUS_CODE: -3\n', ''),
                       subprocess.CompletedProcess([], 0, SUCCESS.stdout, 'Process crashed')):
            with self.subTest(result=result):
                self.assertTrue(self.validate(result=result))
        evidence = events()
        evidence[-1]['passed'] = False
        self.assertTrue(self.validate(evidence))
        evidence = events() + [{'type': 'scene-failure', 'epochMs': 2150}]
        self.assertTrue(self.validate(evidence))

    def test_wrong_mode_hash_chapter_sms_or_test_identity_cannot_pass(self):
        for key, value in (('recordingMode', 'recording'), ('scriptSha256', 'stale'), ('chapter', 'login'), ('preferredMedium', None)):
            evidence = events()
            evidence[0][key] = value
            with self.subTest(key=key):
                self.assertTrue(self.validate(evidence))
        evidence = events()
        evidence[-1]['test'] = 'wrong#test'
        self.assertTrue(self.validate(evidence))
        evidence = events()
        evidence[-2]['smsAssistanceEnabled'] = False
        self.assertTrue(self.validate(evidence))

    def test_login_manual_sms_and_outside_scene_inputs_are_invalid(self):
        for action in ('live-login', 'live-username', 'live-transaction-code'):
            evidence = events()
            evidence[2].update(type='typing', action=action)
            with self.subTest(action=action):
                self.assertTrue(self.validate(evidence))
        evidence = events()
        evidence[2]['epochMs'] = 1050
        self.assertTrue(self.validate(evidence))

    def test_required_sms_callback_needs_actual_marker_inside_scene(self):
        scene = {**SCENE, 'requiresSmsAutofill': True}
        validate = lambda value: capture.validate_result(SUCCESS, value, 'accounts', scene, 'hash', rehearsal=True)
        self.assertTrue(validate(events()))
        evidence = events()
        evidence.insert(3, {'type': 'sms-autofill', 'epochMs': 1300, 'manualTyping': False})
        self.assertEqual(validate(evidence), [])
        evidence[3]['manualTyping'] = True
        self.assertTrue(validate(evidence))
        evidence[3].update(manualTyping=False, epochMs=1050)
        self.assertTrue(validate(evidence))

    def test_video_requires_playable_end_and_live_recorder(self):
        evidence = events('recording')
        validate = lambda **kwargs: capture.validate_result(SUCCESS, evidence, 'accounts', SCENE, 'hash', **kwargs)
        self.assertEqual(validate(recording_epoch=900, raw_duration=1.5), [])
        for args in ({'recording_epoch': 900, 'raw_duration': None},
                     {'recording_epoch': 900, 'raw_duration': 0.1},
                     {'recording_epoch': 900, 'raw_duration': float('nan')},
                     {'recording_epoch': 900, 'raw_duration': 2, 'recorder_stopped_early': True}):
            with self.subTest(args=args):
                self.assertTrue(validate(**args))

    def test_event_file_rejects_malformed_or_reordered_evidence(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / 'events.jsonl'
            for content in ('bad json', '{}', '\n', '{"type":"tap","epochMs":2}\n{"type":"tap","epochMs":1}'):
                path.write_text(content)
                with self.subTest(content=content), self.assertRaises(ValueError):
                    capture.load_events(path)


class RunnerTests(unittest.TestCase):
    def test_owner_device_and_invalid_budget_cannot_run_any_adb_command(self):
        for serial, budget in (('owner-phone', '165'), ('emulator-5554', '180')):
            with patch.object(capture.subprocess, 'run') as run:
                status = capture.main(['--serial', serial, '--checkout', '/missing', '--output', '/missing', '--recording-budget', budget])
                self.assertEqual(status, 1)
                run.assert_not_called()

    def test_serial_with_emulator_shape_still_requires_emulator_property_before_mutation(self):
        with tempfile.TemporaryDirectory() as folder:
            policy = Path(folder) / 'storyboard.json'
            policy.write_text(json.dumps(POLICY))
            no_emulator = subprocess.CompletedProcess([], 0, '0\n', '')
            with patch.object(capture, 'SCRIPT', policy), patch.object(capture, 'check_checkout', return_value={}), patch.object(capture.subprocess, 'run', return_value=no_emulator) as run:
                status = capture.main(['--serial', 'emulator-5554', '--checkout', folder, '--output', folder, '--rehearsal'])
            self.assertEqual(status, 1)
            self.assertEqual(run.call_count, 1)
            self.assertEqual(run.call_args.args[0][-3:], ['shell', 'getprop', 'ro.kernel.qemu'])

    def test_selection_rejects_unknown_filters_instead_of_passing_zero_tests(self):
        self.assertEqual(capture.selected_scenes(POLICY, ['accounts'], ['ExampleTest#works']), [('accounts', 1, SCENE)])
        for chapters, tests in ((['unknown'], None), (['accounts', 'accounts'], None), (None, ['missing']), (None, ['works', 'missing'])):
            with self.subTest(chapters=chapters, tests=tests), self.assertRaises(ValueError):
                capture.selected_scenes(POLICY, chapters, tests)

    def test_rehearsal_explicitly_sets_fast_and_timeout_is_failure(self):
        adb = capture.Adb('emulator-5554')
        with patch.object(capture.subprocess, 'run', return_value=SUCCESS) as run:
            capture.instrument(adb, 'accounts', SCENE, True, 30)
        command = run.call_args.args[0]
        self.assertEqual(command[command.index('showcaseFast') + 1], 'true')
        self.assertEqual(command[1:3], ['-s', 'emulator-5554'])
        with patch.object(capture.subprocess, 'run', side_effect=subprocess.TimeoutExpired([], 30, output=b'partial')), patch.object(adb, 'shell') as shell:
            result = capture.instrument(adb, 'accounts', SCENE, False, 30)
        self.assertEqual(result.returncode, 124)
        self.assertIn('Split the fixture scene', result.stderr)
        shell.assert_called_once_with('am', 'force-stop', capture.PACKAGE, check=False)

    def test_rehearsal_never_records_video_or_writes_publication_success(self):
        for successful in (True, False):
            with self.subTest(successful=successful), tempfile.TemporaryDirectory() as folder:
                args = argparse.Namespace(output=Path(folder), serial='emulator-5554', rehearsal=True, recording_budget=30, language='es')
                dest = Path(folder) / 'accounts-01'
                dest.mkdir()
                (dest / 'complete.json').write_text('stale success')
                adb = Mock()
                adb.run.return_value = subprocess.CompletedProcess([], 0, '', '')
                def pull(*command, **kwargs):
                    target = dest / 'captures'
                    target.mkdir()
                    (target / 'events.jsonl').write_text('\n'.join(json.dumps(event) for event in events()))
                    return subprocess.CompletedProcess([], 0, '', '')
                adb.run.side_effect = pull
                result = SUCCESS if successful else subprocess.CompletedProcess([], 1, '', 'failed')
                with patch.object(capture, 'instrument', return_value=result), patch.object(capture.subprocess, 'Popen') as popen:
                    passed = capture.capture_scene(adb, args, 'accounts', 1, SCENE, POLICY, 'hash', {})
                self.assertEqual(passed, successful)
                popen.assert_not_called()
                self.assertFalse((dest / 'complete.json').exists())
                self.assertEqual(json.loads((dest / 'rehearsal.json').read_text())['passed'], successful)
                self.assertEqual((dest / 'failed.json').exists(), not successful)
                self.assertTrue(list((Path(folder) / '.attempts').glob('*/complete.json')))

    def test_apk_storyboard_and_no_private_configuration_are_required(self):
        with tempfile.TemporaryDirectory() as folder:
            checkout = Path(folder)
            (checkout / '.showcase-capture.json').write_text('{"format":1,"fictional":true}')
            for path in (capture.APP_APK, capture.TEST_APK):
                (checkout / path).parent.mkdir(parents=True)
                with zipfile.ZipFile(checkout / path, 'w') as archive:
                    archive.writestr('assets/showcase-script.json', 'storyboard')
            expected = __import__('hashlib').sha256(b'storyboard').hexdigest()
            self.assertIn('captureTestBuildSha256', capture.check_checkout(checkout, expected))
            with self.assertRaisesRegex(ValueError, 'stale'):
                capture.check_checkout(checkout, 'old')
            with zipfile.ZipFile(checkout / capture.APP_APK, 'a') as archive:
                archive.writestr('assets/bank-integration.json', '{}')
            with self.assertRaisesRegex(ValueError, 'private banking'):
                capture.check_checkout(checkout, expected)


if __name__ == '__main__':
    unittest.main()
