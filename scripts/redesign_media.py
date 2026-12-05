"""Build the current fictional UI preview family without rewriting historical media."""
from pathlib import Path
import hashlib
import json
import shutil
from translation_catalog import load_catalog

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / 'docs'
MANIFEST = json.loads((ROOT / 'src/redesign-media.json').read_text())


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def timestamp(seconds):
    milliseconds = round(seconds * 1000)
    hours, remainder = divmod(milliseconds, 3600000)
    minutes, remainder = divmod(remainder, 60000)
    secs, milliseconds = divmod(remainder, 1000)
    return f'{hours:02d}:{minutes:02d}:{secs:02d}.{milliseconds:03d}'


def write_captions():
    """Each silent clip has an explicitly labeled, whole-clip summary cue."""
    languages = load_catalog(ROOT / 'src/ux-copy.json')['languages']
    for lang, copy in languages.items():
        folder = DOCS / 'media/redesign/captions' / lang
        folder.mkdir(parents=True, exist_ok=True)
        for clip, info in MANIFEST['clips'].items():
            text = copy['showcase'][info['body']]
            (folder / f'{clip}.vtt').write_text(
                'WEBVTT\n\n00:00:00.000 --> ' + timestamp(info['duration']) + '\n' + text + '\n')


def build():
    target = DOCS / 'media/redesign'
    target.mkdir(parents=True, exist_ok=True)
    for plate in (ROOT / 'assets/plates').glob('*.png'):
        shutil.copy2(plate, target / plate.name)
    shutil.copytree(ROOT / 'assets/fonts', DOCS / 'assets/fonts', dirs_exist_ok=True)
    write_captions()
