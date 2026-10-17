#!/usr/bin/env python3
"""Validate offline translations, translator context and Android locale declaration.

See TRANSLATIONS.md. This checks structure, not linguistic or legal correctness.
"""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

RES = Path(__file__).resolve().parents[1] / 'app/src/main/res'
LANGUAGES = ('es', 'en', 'de', 'fr', 'ru', 'uk', 'pt')

FORMAT = re.compile(r'%(\d+)\$([dsf])')

def placeholders(value):
    value = value.replace('%%', '')
    result = sorted(FORMAT.findall(value))
    assert '%' not in FORMAT.sub('', value), f'Use numbered placeholders or %%: {value}'
    return result

def catalog(folder):
    result = {}
    for path in folder.glob('*.xml'):
        parser = ET.XMLParser(target=ET.TreeBuilder(insert_comments=True))
        previous = None
        for node in ET.parse(path, parser=parser).getroot():
            if node.tag is ET.Comment:
                previous = node
                continue
            if node.tag not in ('string', 'plurals'):
                previous = None
                continue
            context = previous.text if previous is not None else ''
            previous = None
            key = (node.tag, node.attrib['name'])
            assert context and 'Context:' in context and 'Display:' in context, f'{path}: missing UI context comment for {key}'
            assert re.search(r'\bSource:\s*(?:unused\b|[\w./-]+\.[A-Za-z]+:\d+\b)', context), f'{path}: missing source guidance for {key}; document a file:line call site, manifest-only use or explicit unused status'
            texts = [node.text or ''] if node.tag == 'string' else [item.text or '' for item in node if item.tag == 'item']
            for text in texts:
                for number, kind in placeholders(text):
                    assert f'%{number}${kind} =' in context, f'{path}: undocumented placeholder %{number}${kind} in {key}'
                assert '\u200b' not in text, f'{path}: zero-width extraction artifact in {key}'
                assert not (text.startswith(' ') or text.endswith(' ')), f'{path}: quote intentional boundary spaces in {key}'
            if node.get('translatable') == 'false':
                continue
            assert key not in result, f'{path}: duplicate {key}'
            result[key] = (node, context.strip())
    return result

def validate(res=RES):
    base = catalog(res / 'values')
    for lang in LANGUAGES:
        translated = catalog(res / ('values' if lang == 'es' else 'values-' + lang))
        assert base.keys() == translated.keys(), f'{lang}: missing {base.keys() - translated.keys()}, extra {translated.keys() - base.keys()}'
        for key, (original, context) in base.items():
            node, translated_context = translated[key]
            assert context == translated_context, f'{lang}: context differs from Spanish source for {key}'
            texts = [node.text or ''] if node.tag == 'string' else [item.text or '' for item in node if item.tag == 'item']
            expected = placeholders(original.text or '') if node.tag == 'string' else placeholders(original.find("item[@quantity='other']").text or '')
            for text in texts:
                assert text.strip().strip('"').strip(), f'{lang}: empty {key}'
                assert placeholders(text) == expected, f'{lang}: placeholder mismatch in {key}: {text}'
                assert not re.search(r'ZXQ|QXZ|⟦|⟧|ResourceText\(', text), f'{lang}: translation artifact in {key}'
            if node.tag == 'plurals':
                required = {'one', 'few', 'many', 'other'} if lang in ('ru', 'uk') else {'one', 'many', 'other'} if lang in ('es', 'fr', 'pt') else {'one', 'other'}
                quantities = [item.attrib['quantity'] for item in node if item.tag == 'item']
                assert len(quantities) == len(set(quantities)), f'{lang}: duplicate plural categories in {key}'
                assert required <= set(quantities), f'{lang}: missing plural categories in {key}'

    android_name = '{http://schemas.android.com/apk/res/android}name'
    assert [item.attrib[android_name] for item in ET.parse(res / 'xml/locales_config.xml').getroot()] == list(LANGUAGES)
    if (res / 'values-es').exists():
        assert catalog(res / 'values-es').keys() == base.keys()
    print(f'Validated {len(base)} entries, UI context, placeholders and plurals in all {len(LANGUAGES)} languages.')

if __name__ == '__main__':
    validate()
