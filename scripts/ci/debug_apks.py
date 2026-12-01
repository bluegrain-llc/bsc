"""Share only unconfigured test APKs built from the exact requested source."""
import argparse
from pathlib import Path
import zipfile
from common import ROOT, digest, read, write

APKS = ('debug/app-debug.apk', 'androidTest/debug/app-debug-androidTest.apk')


def assets(directory, abi=None):
    result = {}
    for name in APKS:
        apk = directory / name
        with zipfile.ZipFile(apk) as archive:
            if {'assets/bank-integration.json', 'assets/client-config.json'} & set(archive.namelist()):
                raise ValueError('Shared debug APKs must be unconfigured.')
            if abi is not None:
                native = {p.split('/')[1] for p in archive.namelist()
                          if p.startswith('lib/') and p.endswith('.so')}
                if native - {abi} or (name == APKS[0] and native != {abi}):
                    raise ValueError('Shared debug APK native libraries differ from the requested ABI.')
        result[name] = digest(apk)
    return result


def inventory(directory, source, abi):
    if abi not in (None, 'x86_64'):
        raise ValueError('Only x86_64 is supported for the CI debug profile.')
    result = dict(schema=1, sourceSha=source, assets=assets(directory, abi))
    if abi is not None:
        result.update(schema=2, abi=abi)
    return result


def record(directory, source, abi=None):
    write(directory / 'ci-debug-apks.json', inventory(directory, source, abi))


def verify(directory, source, abi=None):
    manifest = read(directory / 'ci-debug-apks.json')
    if manifest != inventory(directory, source, abi):
        raise ValueError('Shared debug APKs differ from the expected source or recorded bytes.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['record', 'verify'])
    parser.add_argument('--source', required=True)
    parser.add_argument('--abi', choices=['x86_64'])
    parser.add_argument('--directory', type=Path, default=ROOT / 'app/build/outputs/apk')
    args = parser.parse_args()
    if len(args.source) != 40 or any(c not in '0123456789abcdef' for c in args.source):
        parser.error('Use the full checked-out source SHA.')
    (record if args.action == 'record' else verify)(args.directory, args.source, args.abi)


if __name__ == '__main__':
    main()
