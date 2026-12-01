"""Share only unconfigured test APKs built from the exact requested source."""
import argparse
from pathlib import Path
import zipfile
from common import ROOT, digest, read, write

APKS = ('debug/app-debug.apk', 'androidTest/debug/app-debug-androidTest.apk')


def assets(directory):
    result = {}
    for name in APKS:
        apk = directory / name
        with zipfile.ZipFile(apk) as archive:
            if {'assets/bank-integration.json', 'assets/client-config.json'} & set(archive.namelist()):
                raise ValueError('Shared debug APKs must be unconfigured.')
        result[name] = digest(apk)
    return result


def record(directory, source):
    write(directory / 'ci-debug-apks.json', dict(schema=1, sourceSha=source, assets=assets(directory)))


def verify(directory, source):
    manifest = read(directory / 'ci-debug-apks.json')
    if manifest != dict(schema=1, sourceSha=source, assets=assets(directory)):
        raise ValueError('Shared debug APKs differ from the expected source or recorded bytes.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['record', 'verify'])
    parser.add_argument('--source', required=True)
    parser.add_argument('--directory', type=Path, default=ROOT / 'app/build/outputs/apk')
    args = parser.parse_args()
    if len(args.source) != 40 or any(c not in '0123456789abcdef' for c in args.source):
        parser.error('Use the full checked-out source SHA.')
    (record if args.action == 'record' else verify)(args.directory, args.source)


if __name__ == '__main__':
    main()
