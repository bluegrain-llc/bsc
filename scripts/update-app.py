#!/usr/bin/env python3
"""Build or validate a configured, signed update; preserve the installed app's data."""
import argparse
from dataclasses import dataclass, field
import importlib.util
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'com.santacruz.modern'
spec = importlib.util.spec_from_file_location('check_live_apk', ROOT / 'scripts/check-live-apk.py')
checker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checker)


@dataclass
class Apk:
    package: str
    code: int
    name: str
    certificates: frozenset
    configuration: dict | None = field(repr=False)


def version(name):
    match = re.fullmatch(r'(\d+)\.(\d+)\.(\d+)(?:[-+].*)?', name)
    if not match:
        raise ValueError('Unrecognized version name; review the upgrade path explicitly.')
    return tuple(map(int, match.groups()))


def validate_transition(installed, candidate):
    if candidate.package != PACKAGE or installed.package != candidate.package:
        raise ValueError('Package identity differs; this would not update the existing app.')
    if not candidate.certificates or candidate.certificates != installed.certificates:
        raise ValueError('Signing certificate differs; keep the existing signing key.')
    if candidate.code <= installed.code or version(candidate.name) < version(installed.name):
        raise ValueError('Update would reuse or downgrade a version; build a newer compatible version.')
    if not candidate.configuration:
        raise ValueError('Update is missing its bank connection configuration.')
    if installed.configuration and candidate.configuration != installed.configuration:
        raise ValueError('Bank connection configuration changed; review the change before updating.')


def run(command, **kwargs):
    result = subprocess.run(list(map(str, command)), capture_output=True, text=True, **kwargs)
    if result.returncode:
        # Do not expose captured tool output or environment containing private configuration.
        raise RuntimeError(f'{Path(str(command[0])).name} failed; app data has not been cleared.')
    return result.stdout


def tools():
    sdk = Path(os.environ.get('ANDROID_HOME', Path.home() / '.local/share/santacruz-tools/android-sdk'))
    build = sdk / 'build-tools/36.0.0'
    return sdk / 'platform-tools/adb', build / 'aapt', build / 'apksigner'


def identity(path, aapt, signer, allow_missing=False):
    output = run([aapt, 'dump', 'badging', path])
    match = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", output)
    if not match:
        raise ValueError('Cannot read APK package identity.')
    certificates = frozenset(re.findall(r'Signer #\d+ certificate SHA-256 digest: (\S+)',
        run([signer, 'verify', '--print-certs', path])))
    with zipfile.ZipFile(path) as archive:
        missing = 'assets/bank-integration.json' not in archive.namelist()
        if missing and allow_missing and 'assets/client-config.json' in archive.namelist():
            raise ValueError('Legacy bank configuration requires an explicit migration before updating.')
    configuration = None if missing and allow_missing else checker.check_live_apk(path)
    return Apk(match[1], int(match[2]), match[3], certificates, configuration)


def installed_apk(adb, serial, destination):
    paths = run([adb, '-s', serial, 'shell', 'pm', 'path', PACKAGE]).splitlines()
    base = next((line.removeprefix('package:') for line in paths if line.endswith('/base.apk')), None)
    if not base:
        raise ValueError('Existing app not found; this command only performs data-preserving updates.')
    run([adb, '-s', serial, 'pull', base, destination])


def uid(adb, serial):
    match = re.search(r'\b(?:userId|appId)=(\d+)', run([adb, '-s', serial, 'shell', 'dumpsys', 'package', PACKAGE]))
    if not match:
        raise ValueError('Cannot verify the existing app data owner.')
    return match[1]



def retain_apk(directory, source, label):
    directory = directory.resolve()
    if directory.is_relative_to(ROOT):
        raise ValueError('Keep configured APK archives outside the repository.')
    directory.mkdir(mode=0o700, parents=True, exist_ok=True)
    directory.chmod(0o700)
    with source.open('rb') as original:
        digest = hashlib.file_digest(original, 'sha256').hexdigest()
    destination = directory / f'{label}-{digest}.apk'
    if not destination.exists():
        descriptor = os.open(destination, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
        with os.fdopen(descriptor, 'wb') as output, source.open('rb') as original:
            shutil.copyfileobj(original, output)
    with destination.open('rb') as retained:
        if hashlib.file_digest(retained, 'sha256').hexdigest() != digest:
            raise ValueError('Retained APK is incomplete or changed; stop before installing.')
    return destination


def verify_release_manifest(path, expected_hash, apk_path, candidate):
    contents = path.read_bytes()
    if hashlib.sha256(contents).hexdigest() != expected_hash:
        raise ValueError('Release manifest SHA-256 differs from the explicitly approved value.')
    manifest = json.loads(contents)
    if manifest.get('schema') != 1 or manifest.get('status') != 'verified':
        raise ValueError('Release manifest has no verified upgrade evidence.')
    name = manifest['apk']
    if (Path(name).name != name or name != apk_path.name
            or manifest['assets'][name] != hashlib.sha256(apk_path.read_bytes()).hexdigest()
            or manifest['package'] != candidate.package
            or manifest['version'] != {'versionName': candidate.name, 'versionCode': candidate.code}
            or set(manifest['certificates']) != candidate.certificates):
        raise ValueError('Release APK differs from its verified manifest.')
    if not manifest.get('testedBaselines') or not manifest.get('sourceSha') or not manifest.get('workflowRunIds'):
        raise ValueError('Release manifest is missing provenance or required upgrade evidence.')


def update(args):
    adb, aapt, signer = tools()
    if getattr(args, 'fixture_test', False):
        if not args.serial.startswith('emulator-') or run([adb, '-s', args.serial, 'shell', 'getprop', 'ro.kernel.qemu']).strip() != '1':
            raise ValueError('Fixture installation requires an explicit emulator.')
        for command in ['iptables', 'ip6tables']:
            run([adb, '-s', args.serial, 'shell', command + ' -C OUTPUT ! -o lo -j REJECT'])
    elif not args.manifest or not args.expected_manifest_sha256:
        raise ValueError('Owner updates require a verified release manifest and its expected SHA-256.')
    if run([adb, '-s', args.serial, 'get-state']).strip() != 'device':
        raise ValueError('Select an authorized connected device explicitly.')
    with tempfile.TemporaryDirectory(prefix='bsc-update-') as temp:
        folder = Path(temp)
        previous = folder / 'installed.apk'
        installed_apk(adb, args.serial, previous)
        installed = identity(previous, aapt, signer, allow_missing=True)
        candidate_folder = folder / 'candidate'
        candidate_folder.mkdir()
        candidate_path = candidate_folder / args.apk.name
        shutil.copyfile(args.apk, candidate_path)
        candidate_hash = hashlib.sha256(candidate_path.read_bytes()).hexdigest()
        candidate = identity(candidate_path, aapt, signer)
        validate_transition(installed, candidate)
        if not getattr(args, 'fixture_test', False):
            verify_release_manifest(args.manifest, args.expected_manifest_sha256, candidate_path, candidate)
        if args.check_only:
            print('Update checks passed: configuration, package, signing key and version.')
            return
        archive = args.archive_dir
        if not archive and not getattr(args, 'fixture_test', False):
            raise ValueError('Owner installation requires a private archive directory.')
        if archive:
            retain_apk(archive, previous, f'previous-{installed.code}')
            retain_apk(archive, candidate_path, f'candidate-{candidate.code}')
        before_uid = uid(adb, args.serial)
        output = run([adb, '-s', args.serial, 'install', '--no-incremental', '-r', candidate_path])
        if 'Success' not in output:
            raise RuntimeError('Android did not confirm installation; no uninstall or data clear was attempted.')
        installed_apk(adb, args.serial, previous)
        after = identity(previous, aapt, signer)
        if after != candidate or hashlib.sha256(previous.read_bytes()).hexdigest() != candidate_hash or uid(adb, args.serial) != before_uid:
            raise RuntimeError('Post-install identity verification failed; stop and inspect without clearing data.')
        if not args.no_launch:
            output = run([adb, '-s', args.serial, 'shell', 'am', 'start', '-W', '-n', PACKAGE + '/.MainActivity'])
            if 'Status: ok' not in output:
                raise RuntimeError('Update installed but startup failed; preserve data and investigate.')
        print(f'Updated to {candidate.name} ({candidate.code}); configuration, signing key and data owner verified.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--apk', type=Path, required=True)
    parser.add_argument('--manifest', type=Path)
    parser.add_argument('--expected-manifest-sha256')
    parser.add_argument('--fixture-test', action='store_true', help='Only on an explicitly selected, network-blocked emulator.')
    parser.add_argument('--check-only', action='store_true')
    parser.add_argument('--archive-dir', type=Path, help='Retain configured APKs privately outside the repository.')
    parser.add_argument('--no-launch', action='store_true', help='For emulator upgrade tests; do not launch live banking.')
    args = parser.parse_args()
    try:
        update(args)
    except (ValueError, RuntimeError, OSError, KeyError, zipfile.BadZipFile) as failure:
        # KeyError can contain a private configuration field name, never its value.
        parser.exit(1, f'Update stopped: {failure}\n')


if __name__ == '__main__':
    main()
