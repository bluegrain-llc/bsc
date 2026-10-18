#!/usr/bin/env python3
"""Reject unconfigured APKs before installing them for live banking.

Checks packaging only, not credential provenance or bank compatibility.
"""
import argparse
import json
from pathlib import Path
import zipfile


def check_live_apk(path):
    with zipfile.ZipFile(path) as apk:
        if 'assets/client-config.json' in apk.namelist():
            raise ValueError('Legacy client configuration must not be packaged.')
        try:
            value = json.loads(apk.read('assets/bank-integration.json'))
        except KeyError:
            raise ValueError('APK has no bank connection configuration; do not install it for live banking.') from None
        except (ValueError, UnicodeError):
            raise ValueError('APK bank connection configuration is invalid.') from None
        if not (isinstance(value, dict) and set(value) == {'appId', 'signingSecret'}
                and all(isinstance(item, str) and item.strip() for item in value.values())):
            raise ValueError('APK bank connection configuration is invalid.')
        return value


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk', type=Path)
    args = parser.parse_args()
    try:
        check_live_apk(args.apk)
    except (ValueError, OSError, zipfile.BadZipFile) as failure:
        parser.exit(1, f'{failure}\n')
    print('APK bank connection configuration is packaged and valid; values omitted.')


if __name__ == '__main__':
    main()
