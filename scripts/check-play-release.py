#!/usr/bin/env python3
"""Validate the release manifest and native packaging. Does not certify Play approval."""
from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET
import zipfile
import tempfile
import json

ROOT = Path(__file__).resolve().parents[1]
ANDROID = '{http://schemas.android.com/apk/res/android}'

def check_archive(path):
    """Keep original-app assets and legacy signing files out of APKs and bundles.

    This allowlist checks our packaged assets, not the provenance of compiled code
    or credentials. New SDK assets need an explicit inventory review before use.
    """
    allowed = {'bank-integration.json', 'dexopt/baseline.prof', 'dexopt/baseline.profm'}
    with zipfile.ZipFile(path) as archive:
        for name in archive.namelist():
            if name.endswith('/'):
                continue
            if name.startswith('assets/'):
                asset = name.removeprefix('assets/')
            elif '/assets/' in name:
                asset = name.split('/assets/', 1)[1]
            else:
                continue
            assert asset in allowed, 'Unreviewed packaged asset (original-app inputs are forbidden)'
            if asset == 'bank-integration.json':
                try:
                    value = json.loads(archive.read(name))
                    valid = (isinstance(value, dict) and set(value) == {'appId', 'signingSecret'}
                             and all(isinstance(v, str) and v.strip() for v in value.values()))
                except (ValueError, UnicodeError):
                    valid = False
                assert valid, 'Invalid independent bank integration configuration'

def check_manifest(path):
    root = ET.parse(path).getroot()
    sdk = root.find('uses-sdk')
    assert sdk is not None and int(sdk.get(ANDROID + 'targetSdkVersion', '0')) >= 36, 'Target API must be at least 36'
    app = root.find('application')
    assert app is not None and app.get(ANDROID + 'debuggable', 'false') == 'false', 'Release must not be debuggable'
    assert app.get(ANDROID + 'allowBackup') == 'false', 'Banking data must not be backed up'
    assert app.get(ANDROID + 'usesCleartextTraffic') == 'false', 'Cleartext traffic must be disabled'
    forbidden = {'READ_SMS', 'RECEIVE_SMS', 'SEND_SMS', 'READ_CALL_LOG', 'MANAGE_EXTERNAL_STORAGE', 'QUERY_ALL_PACKAGES'}
    permissions = {p.get(ANDROID + 'name', '').rsplit('.', 1)[-1] for p in root.findall('uses-permission') + root.findall('uses-permission-sdk-23')}
    assert not permissions & forbidden, 'Unexpected restricted permissions: ' + ', '.join(sorted(permissions & forbidden))
    assert all('DemoActivity' not in a.get(ANDROID + 'name', '') for a in app.findall('activity')), 'Development demo must not be exported in release'
    assert not root.findall('instrumentation'), 'Instrumentation must not be bundled'

def check_native(path, sdk):
    tool = Path(sdk) / 'build-tools/36.0.0/zipalign'
    subprocess.run([str(tool), '-c', '-P', '16', '4', str(path)], check=True, capture_output=True)
    count = 0
    with zipfile.ZipFile(path) as archive, tempfile.TemporaryDirectory() as temp:
        for name in archive.namelist():
            if not name.endswith('.so') or not any('/' + abi + '/' in name for abi in ('arm64-v8a', 'x86_64')):
                continue
            file = Path(temp) / Path(name).name
            file.write_bytes(archive.read(name))
            result = subprocess.run(['readelf', '-lW', str(file)], check=True, capture_output=True, text=True)
            segments = [line.split() for line in result.stdout.splitlines() if line.strip().startswith('LOAD')]
            assert segments and all(int(row[-1], 16) >= 0x4000 for row in segments), 'Native alignment failed: ' + name
            count += 1
    return count


def main():
    import os
    manifest = ROOT / 'app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml'
    check_manifest(manifest)
    sdk = os.environ.get('ANDROID_HOME')
    if not sdk:
        sdk = next(line.split('=', 1)[1] for line in (ROOT / 'local.properties').read_text().splitlines() if line.startswith('sdk.dir='))
    apks = list((ROOT / 'app/build/outputs/apk/release').glob('*.apk'))
    bundles = list((ROOT / 'app/build/outputs/bundle/release').glob('*.aab'))
    assert len(apks) == len(bundles) == 1, 'Expected one release APK and bundle'
    for path in apks + bundles:
        check_archive(path)
    count = check_native(apks[0], sdk)
    print(f'Release manifest, asset inventory, ZIP alignment and {count} 64-bit native libraries passed; signing and live behavior require separate verification.')

if __name__ == '__main__':
    main()
