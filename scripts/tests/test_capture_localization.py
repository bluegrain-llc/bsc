import json
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from capture_localization import catalogue, localize_fixture

ROOT = Path(__file__).resolve().parents[2]


class CaptureLocalizationTests(unittest.TestCase):
    def test_fictional_catalogue_has_all_languages_and_preserves_fixed_data(self):
        phrases = json.loads((ROOT / 'scripts/capture/fixture-copy.json').read_text())['phrases']
        self.assertEqual(len({p['text']['es'] for p in phrases}), len(phrases))
        for phrase in phrases:
            self.assertEqual(set(phrase['text']), {'es', 'en', 'de', 'fr', 'ru', 'uk', 'pt'})
            self.assertTrue(phrase['context'])
            self.assertTrue(all(value.strip() for value in phrase['text'].values()))
            # Bank-independent fixture amounts, identifiers and dates remain exact.
            import re
            numbers = re.findall(r'\d+(?:\.\d+)?', phrase['text']['es'])
            for value in phrase['text'].values():
                self.assertEqual(re.findall(r'\d+(?:\.\d+)?', value), numbers)

    def test_only_explicit_fixture_values_and_selectors_are_adapted(self):
        source = '''
// Ahorro ficticio is a comment.
val route = "/auth/api/auth/init/"
val number = "00123456"
val response = """{"alias":"Ahorro ficticio","amount":"25.75"}"""
compose.onNodeWithText("Ahorro ficticio").assertTextEquals("Ahorro ficticio")
'''
        actual = localize_fixture(source, {'Ahorro ficticio': {}})
        self.assertIn('// Ahorro ficticio is a comment.', actual)
        self.assertIn('val route = "/auth/api/auth/init/"', actual)
        self.assertIn('val number = "00123456"', actual)
        self.assertIn('ShowcaseLocale.text("""{"alias":"Ahorro ficticio","amount":"25.75"}""")', actual)
        self.assertIn('showcaseNodeWithText(', actual)
        self.assertIn('showcaseAssertTextEquals(', actual)

    def test_plural_fallback_uses_translated_other_form(self):
        rows = catalogue(ROOT)['resources']
        row = next(row for row in rows if row['es'] == '%1$d cargados')
        self.assertEqual(row['en'], '%1$d loaded')
        self.assertEqual(row['de'], '%1$d geladen')


if __name__ == '__main__':
    unittest.main()
