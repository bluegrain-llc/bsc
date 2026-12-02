"""Clone only a locally prepared, pre-installation disposable guest snapshot."""
from pathlib import Path
import subprocess
import shutil
from common import digest, read, write


def require_restored(folder):
    log = (folder / 'emulator.log').read_text()
    if (folder / 'emulator-attempt-1.log').exists() or "Snapshot 'bsc-clean' loaded" not in log:
        raise ValueError('Clean snapshot was not restored; cold boot cannot count as a snapshot benchmark.\n' + log[-6000:])


def identity(sdk, api, image):
    return dict(schema=1, api=api, image=image, dataPartitionMiB=1024,
                emulator=digest(sdk / 'emulator/package.xml'),
                systemImage=digest(sdk / image.replace(';', '/') / 'package.xml'))


def copy(source, target):
    target.mkdir(mode=0o700)
    subprocess.run(['cp', '-a', '--reflink=auto', '--sparse=always', str(source) + '/.', str(target)], check=True)
    for path in target.rglob('*.lock'):
        if path.is_dir():
            shutil.rmtree(path)
        else:
            path.unlink()


def export(source, target, avd, sdk, api, image):
    if not (source / 'guest.avd/snapshots/bsc-clean').is_dir():
        raise ValueError('Clean guest snapshot was not saved.')
    copy(source, target)
    write(target / 'clean-template.json', identity(sdk, api, image) | dict(avd=avd))


def clone(template, target, sdk, api, image):
    manifest = read(template / 'clean-template.json')
    if {key: value for key, value in manifest.items() if key != 'avd'} != identity(sdk, api, image):
        raise ValueError('Clean guest template uses a different API, image or emulator revision.')
    avd = manifest['avd']
    if not isinstance(avd, str) or not avd.startswith('bsc-ci-') or Path(avd).name != avd:
        raise ValueError('Invalid disposable guest template name.')
    if not (template / 'guest.avd/snapshots/bsc-clean').is_dir():
        raise ValueError('Clean guest snapshot is missing.')
    # TemporaryDirectory already created the private target directory.
    staging = target / 'snapshot-clone'
    copy(template, staging)
    for path in staging.iterdir():
        path.rename(target / path.name)
    staging.rmdir()
    (target / (avd + '.ini')).write_text('avd.ini.encoding=UTF-8\npath=' + str(target / 'guest.avd') + '\npath.rel=guest.avd\n')
    return avd
