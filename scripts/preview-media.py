#!/usr/bin/env python3
"""Make brisk, silent previews from original fake-bank emulator recordings.

Only scripted idle holds and footage outside the scene are cut. Input frames
retain their original speed. Raw captures remain untouched; every export keeps
its source hashes, removed intervals and mapped input events beside the video.
"""
import argparse
import hashlib
import json
import math
from pathlib import Path
import subprocess
import tempfile

FPS = 15
INPUTS = {'tap', 'swipe', 'typing', 'sms-autofill', 'semantic-scroll', 'keyboard-hide'}


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def probe(path):
    return float(subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries',
        'format=duration', '-of', 'csv=p=0', str(path)]))


def hold_target(cue):
    if 'consent' in cue or 'privacy' in cue:
        return 1.8
    if 'receipt' in cue or 'response' in cue or 'accounts-after' in cue:
        return 1.6
    if 'cost' in cue or 'assessment' in cue:
        return 1.5
    if cue == 'sms-filled':
        return 1.1
    if cue == 'sms-wait':
        return .8
    return .7


def timeline(events, metadata, duration, alignment):
    epoch = metadata['recordingStartEpochMs']
    at = lambda event: (event['epochMs'] - epoch) / 1000 + alignment
    begin = max(0, at(next(e for e in events if e['type'] == 'scene-start')))
    end = min(duration, at(next(e for e in reversed(events) if e['type'] == 'scene-end')))
    inputs = [at(e) for e in events if e['type'] in INPUTS]
    cuts = [(0, math.floor(begin * FPS) / FPS, 'Before scene')]
    for event in events:
        if event['type'] != 'hold':
            continue
        a = max(begin, at(event)); b = min(end, a + event['durationMs'] / 1000)
        # Keep both sides of the hold and a full second after every input.
        # The extra guard covers recording-start uncertainty without depending
        # on a transient marker surviving an Android window change.
        left = a + .3
        right = b - .25
        for point in inputs:
            if left < point + 1.05 and right > point - .35:
                if point <= a + .7:
                    left = max(left, point + 1.05)
                else:
                    right = min(right, point - .35)
        removable = max(0, b - a - hold_target(event.get('cue', 'read')))
        right = min(right, left + removable)
        left = math.ceil(left * FPS) / FPS
        right = math.floor(right * FPS) / FPS
        if right > left:
            assert all(not (left <= point < right) for point in inputs)
            cuts.append((left, right, 'Shortened hold: ' + event.get('cue', 'read')))
    cuts.append((math.ceil(end * FPS) / FPS, duration + 1, 'After scene'))
    cuts = [(a, b, reason) for a, b, reason in cuts if b > a]
    assert all(a[1] <= b[0] for a, b in zip(cuts, cuts[1:])), 'Overlapping source cuts'
    return cuts, at


def export(folder, output):
    metadata = json.loads((folder / 'complete.json').read_text())
    assert metadata['passed'] and metadata['fictional']
    assert metadata['recordingMode'] == 'recording'
    assert metadata['emulator'].startswith('emulator-')
    assert not metadata.get('manualBankSmsTyping')
    raw = folder / 'raw.mp4'; events_file = folder / 'captures/events.jsonl'
    events = [json.loads(line) for line in events_file.read_text().splitlines()]
    duration = probe(raw)
    # Epoch timestamps and recording start both come from the same emulator
    # clock. Preserve generous input guards; do not claim marker calibration.
    alignment = 0.0
    cuts, at = timeline(events, metadata, duration, alignment)
    def mapped(point):
        return point - sum(max(0, min(point, b) - a) for a, b, _ in cuts)
    inputs = [dict(e, sourceTimeSeconds=round(at(e), 3),
        timeSeconds=round(mapped(at(e)), 3)) for e in events if e['type'] in INPUTS]
    assert all(not any(a <= at(e) < b for a, b, _ in cuts)
        for e in events if e['type'] in INPUTS), 'An input was removed'
    # Integer frame boundaries avoid decimal rounding removing an extra frame
    # at each hold boundary after fps has established the fixed frame grid.
    excluded = '+'.join(f'gte(n,{round(a * FPS)})*lt(n,{round(b * FPS)})' for a, b, _ in cuts)
    output.mkdir(parents=True, exist_ok=True)
    target = output / (folder.name + '.mp4')
    with tempfile.TemporaryDirectory(prefix='bsc-preview-') as temporary:
        staged = Path(temporary) / 'preview.mp4'
        subprocess.run(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-y',
            '-i', str(raw), '-vf', f"fps={FPS}:start_time=0,select='not({excluded})',setpts=N/({FPS}*TB)",
            '-an', '-c:v', 'libx264', '-preset', 'fast', '-crf', '22', '-pix_fmt',
            'yuv420p', '-movflags', '+faststart', str(staged)], check=True)
        edited_duration = probe(staged)
        expected = duration - sum(max(0, min(duration, b) - a) for a, b, _ in cuts)
        assert abs(edited_duration - expected) < .15, 'Export timeline drifted'
        target.write_bytes(staged.read_bytes())
    info = dict(metadata, export={
        'type': 'brisk silent preview', 'source': str(raw),
        'sourceSha256': digest(raw), 'sourceEventsSha256': digest(events_file),
        'sourceDuration': duration, 'duration': round(edited_duration, 3),
        'sha256': digest(target), 'fps': FPS, 'actionsAtOriginalSpeed': True,
        'eventAlignmentOffset': alignment, 'timing': 'Emulator recording-start epoch; input guards retained',
        'cuts': [dict(start=a, end=min(b, duration), reason=reason) for a, b, reason in cuts],
        'inputs': inputs,
    })
    (output / (folder.name + '.json')).write_text(json.dumps(info, ensure_ascii=False, indent=2) + '\n')
    print(f'{folder.name}: {duration:.1f}s → {edited_duration:.1f}s', flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--captures', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    assert args.captures.resolve() != args.output.resolve()
    for folder in sorted(args.captures.iterdir()):
        if (folder / 'complete.json').exists():
            export(folder, args.output)
