"""Publish a fully generated media export, restoring prior files if promotion fails."""
import json
import shutil


def write_concat(path, clips):
    """Quote FFmpeg concat paths, including apostrophes in checkout names."""
    path.write_text(''.join("file '" + str(clip).replace("'", "'\\''") + "'\n" for clip in clips))


def publish_media(media, root, manifest, transcripts):
    staging = media.parent
    metadata = [
        ('media.json', manifest, False),
        ('transcripts.json', {'languages': transcripts}, True),
    ]
    outputs = [(media, root / 'docs/media')]
    for name, value, unicode in metadata:
        path = staging / name
        path.write_text(json.dumps(value, ensure_ascii=not unicode, indent=2) + '\n')
        outputs.append((path, root / 'src' / name))
    replaced = []
    try:
        for index, (source, destination) in enumerate(outputs):
            backup = staging / f'previous-{index}'
            existed = destination.exists()
            if existed:
                destination.rename(backup)
            replaced.append((destination, backup, existed))
            source.rename(destination)
    except BaseException:
        for destination, backup, existed in reversed(replaced):
            if destination.is_dir():
                shutil.rmtree(destination)
            elif destination.exists():
                destination.unlink()
            if existed:
                backup.rename(destination)
        raise
