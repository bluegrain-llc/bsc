"""Generate capture-only locale data and selector adapters from Android resources."""
import json
import re
from pathlib import Path
from xml.etree import ElementTree as ET

LANGUAGES = ('es', 'en', 'de', 'fr', 'ru', 'uk', 'pt')


def android_text(element):
    value = ''.join(element.itertext())
    if value.startswith('"') and value.endswith('"'):
        value = value[1:-1]
    return re.sub(r'\\([ntr\'"\\@?])', lambda m: {'n': '\n', 't': '\t', 'r': '\r'}.get(m[1], m[1]), value)


def catalogue(root):
    catalogues = {}
    for language in LANGUAGES:
        folder = root / 'app/src/main/res' / ('values' if language == 'es' else f'values-{language}')
        values = {}
        for path in folder.glob('*.xml'):
            for element in ET.parse(path).getroot():
                if element.tag == 'string':
                    values[element.get('name')] = android_text(element)
                elif element.tag == 'plurals':
                    for item in element:
                        values[f'{element.get("name")}/{item.get("quantity")}'] = android_text(item)
        catalogues[language] = values
    fixtures_path = root / 'scripts/capture/fixture-copy.json'
    fixtures = json.loads(fixtures_path.read_text())['phrases'] if fixtures_path.exists() else []
    return {'resources': [{language: catalogues[language].get(key,
                          catalogues[language].get(key.split('/')[0] + '/other', original)) for language in LANGUAGES}
                          for key, original in catalogues['es'].items()],
            'fixtures': {phrase['text']['es']: phrase['text'] for phrase in fixtures}}


def localize_fixture(source, fixtures):
    # The generated adapters translate whole selector arguments, including values
    # assembled with fixture names, formatted counts or runtime amounts.
    replacements = {'onNodeWithText': 'showcaseNodeWithText',
                    'onAllNodesWithText': 'showcaseAllNodesWithText',
                    'hasText': 'showcaseHasText',
                    'onNodeWithContentDescription': 'showcaseNodeWithContentDescription',
                    'assertTextEquals': 'showcaseAssertTextEquals',
                    'assertTextContains': 'showcaseAssertTextContains'}
    for before, after in replacements.items():
        source = re.sub(r'\b' + before + r'\s*(?=\()', after, source)
    source = re.sub(r'(?:java\.util\.)?Locale\.forLanguageTag\("es(?:-DO)?"\)', 'ShowcaseLocale.locale', source)
    source = source.replace('setLocale(locale)', 'setLocale(ShowcaseLocale.locale)')
    # Only fictional transport/document literals are mapped. Production source,
    # bank protocol identifiers, references and numerical data are never rewritten.
    pattern = r'//[^\n]*|/\*[\s\S]*?\*/|"""[\s\S]*?"""|"(?:\\.|[^"\\])*"'
    def literal(match):
        value = match[0]
        if not value.startswith('"'):
            return value
        content = value[3:-3] if value.startswith('"""') else value[1:-1]
        if any(key in content for key in fixtures):
            return 'ShowcaseLocale.text(' + value + ')'
        return value
    return re.sub(pattern, literal, source)
