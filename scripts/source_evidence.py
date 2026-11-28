"""Verify imported historical capture JSON without depending on old Git objects."""
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = '91f22e0031683e2ab6616be70a37abe72720d566'
SOURCE_REPOSITORY = 'https://github.com/bluegrain-private/bsc-pages'
MANIFEST_SHA256 = '0f25e9ce27d38ea5fb4fb7369b68dfda8920c1687633bba53bec31b17ce8afcb'


def load_json(ref, path, *, root=ROOT):
    directory = Path(root) / 'src/historical-media'
    manifest_bytes = (directory / 'manifest.json').read_bytes()
    if hashlib.sha256(manifest_bytes).hexdigest() != MANIFEST_SHA256:
        raise ValueError('Historical capture manifest differs from its reviewed import.')
    manifest = json.loads(manifest_bytes)
    if (manifest['schema'] != 1 or ref != SOURCE or manifest['commit'] != SOURCE
            or manifest['repository'] != SOURCE_REPOSITORY or path not in manifest['files']):
        raise ValueError('Historical capture source or path differs from the reviewed import.')
    item = manifest['files'][path]
    file = directory / item['file']
    if file.is_symlink() or not file.resolve().is_relative_to(directory.resolve()):
        raise ValueError('Historical capture file must stay inside its imported archive.')
    raw = file.read_bytes()
    git_blob = b'blob ' + str(len(raw)).encode('ascii') + b'\0' + raw
    if (hashlib.sha256(raw).hexdigest() != item['sha256']
            or hashlib.sha1(git_blob).hexdigest() != item['gitBlobSha1']):
        raise ValueError('Historical capture JSON differs from its original pinned Git blob.')
    return json.loads(raw)
