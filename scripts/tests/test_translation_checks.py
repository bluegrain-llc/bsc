import importlib.util
from pathlib import Path
import tempfile
import unittest


spec = importlib.util.spec_from_file_location(
    'check_translations', Path(__file__).parents[1] / 'check-translations.py')
checker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checker)


class TranslationSourceGuidanceTest(unittest.TestCase):
    def catalog(self, source, translatable=True):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'strings.xml'
            path.write_text(
                '<resources><!-- Context: Example. Display: Label. '
                + source + ' -->'
                + '<string name="label"'
                + ('' if translatable else ' translatable="false"')
                + '>Example</string></resources>')
            return checker.catalog(Path(directory))

    def test_missing_or_empty_source_guidance_is_rejected(self):
        for source in ('', 'Source: . Args: none.', 'Source: Args: none.',
                       'Source: Check the call site before reuse.'):
            for translatable in (True, False):
                with self.subTest(source=source, translatable=translatable):
                    with self.assertRaisesRegex(AssertionError, 'missing source guidance'):
                        self.catalog(source, translatable)

    def test_unused_and_manifest_only_resources_are_explicit_exceptions(self):
        for source in ('Source: unused; no current production reference.',
                       'Source: app/src/main/AndroidManifest.xml:12 (manifest-only label).',
                       'Source: ui/Example.kt:10.'):
            with self.subTest(source=source):
                self.assertEqual({('string', 'label')}, self.catalog(source).keys())


if __name__ == '__main__':
    unittest.main()
