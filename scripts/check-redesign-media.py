#!/usr/bin/env python3
"""Validate real, fictional development captures and their separate silent previews."""
from pathlib import Path
import hashlib
import json
import subprocess
from translation_catalog import load_catalog
from redesign_media import MANIFEST, timestamp

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / 'docs/media/redesign'
INPUTS = {'tap', 'swipe', 'typing', 'sms-autofill', 'semantic-scroll', 'keyboard-hide'}

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

assert set(MANIFEST['clips']) == {'login','transfers','payments','tax','statements','history'}
assert MANIFEST['captureVersion'] == '1.12.22 development debug builds'
catalogue = load_catalog(ROOT / 'src/ux-copy.json')['languages']
for shot in MANIFEST['screenshots']:
    assert shot['fictional'] and shot['type'] == 'emulator screenshot'
    path = ROOT / shot['file']
    assert digest(path) == shot['sha256'], (path, 'Screenshot provenance changed')
    assert digest(DOCS / path.name) == shot['sha256']
for clip, info in MANIFEST['clips'].items():
    evidence = json.loads((ROOT / info['evidence']).read_text())
    export = evidence['export']
    assert evidence['passed'] and evidence['fictional']
    assert evidence['emulator'].startswith('emulator-')
    assert evidence['recordingMode'] == 'recording' and not evidence['manualBankSmsTyping']
    assert evidence['storyboardRevision'] == 7
    assert len(evidence['captureBuildSha256']) == len(evidence['captureTestBuildSha256']) == 64
    events_file = ROOT / 'src/redesign-evidence' / (clip + '.events.jsonl')
    assert digest(events_file) == export['sourceEventsSha256']
    events = [json.loads(line) for line in events_file.read_text().splitlines()]
    inputs = [event for event in events if event['type'] in INPUTS]
    assert len(inputs) == len(export['inputs']) and inputs
    cuts = export['cuts']
    assert export['actionsAtOriginalSpeed'] and export['fps'] == 15
    assert all(0 <= c['start'] < c['end'] <= export['sourceDuration'] for c in cuts)
    assert all(a['end'] <= b['start'] for a,b in zip(cuts,cuts[1:]))
    for source, mapped in zip(inputs, export['inputs']):
        assert all(mapped[key] == value for key,value in source.items())
        at = (source['epochMs'] - evidence['recordingStartEpochMs']) / 1000 + export['eventAlignmentOffset']
        assert abs(at - mapped['sourceTimeSeconds']) < .001
        assert not any(c['start'] <= at < c['end'] for c in cuts), 'Recorded input removed'
        expected = at - sum(max(0,min(at,c['end']) - c['start']) for c in cuts)
        assert abs(mapped['timeSeconds'] - expected) < .001
        assert 0 <= mapped['timeSeconds'] <= info['duration']
    file = DOCS / info['file']
    assert digest(file) == info['sha256'] == export['sha256']
    streams = json.loads(subprocess.check_output(['ffprobe','-v','error','-show_streams','-show_format','-of','json',str(file)]))
    duration = float(streams['format']['duration'])
    assert 5 <= duration <= 40 and abs(duration-info['duration']) < .01
    assert abs(export['sourceDuration']-sum(c['end']-c['start'] for c in cuts)-duration) < .15
    assert [s['codec_type'] for s in streams['streams']] == ['video']
    assert streams['streams'][0]['codec_name'] == 'h264'
    raw = file.read_bytes(); assert raw.index(b'moov') < raw.index(b'mdat')
    assert (DOCS / info['poster']).is_file()
    for lang, copy in catalogue.items():
        vtt = (DOCS / 'captions' / lang / (clip + '.vtt')).read_text()
        assert vtt == 'WEBVTT\n\n00:00:00.000 --> '+timestamp(duration)+'\n'+copy['showcase'][info['body']]+'\n'
print('Six 9–38s silent fictional previews, exact capture inputs, seven-language summary captions and screenshot provenance passed.')
