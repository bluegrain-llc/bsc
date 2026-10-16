#!/usr/bin/env python3
"""Generate hostable static policy pages from the same seven-language app resources."""
from pathlib import Path
from html import escape
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
LANGUAGES = {'es': 'Español', 'en': 'English', 'de': 'Deutsch', 'fr': 'Français', 'ru': 'Русский', 'uk': 'Українська', 'pt': 'Português'}
for language in LANGUAGES:
    folder = ROOT / 'app/src/main/res' / ('values' if language == 'es' else 'values-' + language)
    strings = {node.get('name'): (node.text or '').replace('\\n', '\n').replace("\\'", "'") for node in ET.parse(folder / 'publishing.xml').getroot() if node.tag == 'string'}
    title = escape(strings['privacy_policy_title'])
    links = ' · '.join(f'<a href="{code}.html" lang="{code}">{label}</a>' for code, label in LANGUAGES.items())
    paragraphs = '\n'.join('<p>' + escape(p) + '</p>' for p in strings['privacy_policy_body'].split('\n\n'))
    html = f'''<!doctype html>
<html lang="{language}"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{title} — Santa Cruz Modern</title>
<style>body{{font:1.1rem/1.65 system-ui,sans-serif;max-width:48rem;margin:auto;padding:2rem;background:#fff;color:#173b2d}}a{{color:#005b46}}p{{white-space:pre-line}}nav{{font-size:.95rem}}</style>
<nav aria-label="Language">{links}</nav><main><h1>{title}</h1>{paragraphs}</main></html>
'''
    target = ROOT / 'publishing/privacy'
    target.mkdir(parents=True, exist_ok=True)
    (target / (language + '.html')).write_text(html)
    if language == 'es': (target / 'index.html').write_text(html)
print('Generated seven-language privacy pages in publishing/privacy; not hosted or published.')
