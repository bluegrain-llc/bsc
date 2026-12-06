#!/usr/bin/env python3
"""Capture production composables from an immutable signed candidate using fictional transports."""
import argparse
import json
from pathlib import Path
import re
import struct
from common import ROOT, PACKAGE, digest, read, run, sdk, write
import release as archive

CASES = ROOT / 'scripts/ci/visual-cases.json'


def expected_images(cases):
    expected = {}
    for variant, details in cases['variants'].items():
        for name in cases['cases'] + (cases['enlargedCases'] if details['fontScale'] > 1.2 else []):
            image = dict(details)
            if insets := cases.get('windowInsetsDp', {}).get(name):
                left, top, right, bottom = insets
                width, height = details['dp']
                image.update(viewportPixels=details['pixels'], viewportDp=details['dp'], windowInsetsDp=insets,
                    dp=[width - left - right, height - top - bottom],
                    pixels=[round(details['pixels'][0] * (width - left - right) / width),
                            round(details['pixels'][1] * (height - top - bottom) / height)])
            expected[f'{variant}/{name}.png'] = image
    return expected


def collect(folder, cases):
    expected = expected_images(cases)
    paths = {str(p.relative_to(folder)): p for p in folder.rglob('*.png')}
    if set(paths) != set(expected):
        raise ValueError('Incomplete or unexpected visual capture set')
    media = []
    for name, details in expected.items():
        path = paths[name]
        data = path.read_bytes()
        if data[:8] != b'\x89PNG\r\n\x1a\n' or len(data) < 24 or list(struct.unpack('>II', data[16:24])) != details['pixels']:
            raise ValueError('Visual capture viewport differs: ' + name)
        media.append(dict(path=name, sha256=digest(path), language=cases['language'], **details))
    return media


def guest_guard(serial, emulator, ipv4, ipv6):
    if not re.fullmatch(r'emulator-\d+', serial) or emulator != '1':
        raise ValueError('Visual candidates require an explicitly targeted emulator')
    if any(not re.fullmatch(r'-A OUTPUT ! -o lo -j REJECT(?: --reject-with [a-z0-9-]+)?',
            next((line for line in rules.splitlines() if line.startswith('-A OUTPUT ')), '')) for rules in (ipv4, ipv6)):
        raise ValueError('IPv4 and IPv6 guest network isolation is required')


def prepare(tag, expected, folder):
    if not re.fullmatch(r'v\d+\.\d+\.\d+', tag):
        raise ValueError('Invalid candidate tag')
    source = run(['git', 'rev-parse', 'HEAD']).strip()
    if run(['git', 'status', '--porcelain']).strip():
        raise ValueError('Visual source checkout must be clean')
    archive.check_tag(tag, source)
    archive.download(archive.find_release(tag), folder)
    manifest = archive.verify_bundle(folder, expected)
    if manifest['sourceSha'] != source:
        raise ValueError('Visual instrumentation must use the exact candidate source')
    archive.verify_apk(folder / manifest['apk'], manifest['version'])


def capture(folder, expected, harness, serial, output):
    manifest = archive.verify_bundle(folder, expected)
    if manifest['sourceSha'] != run(['git', 'rev-parse', 'HEAD']).strip():
        raise ValueError('Stale candidate source')
    if run(['git', 'status', '--porcelain']).strip():
        raise ValueError('Visual source checkout must be clean')
    candidate = folder / manifest['apk']
    archive.verify_apk(candidate, manifest['version'])
    adb, _, signer = archive.updater.tools()
    signature = run([signer, 'verify', '--print-certs', harness])
    certificates = re.findall(r'Signer #\d+ certificate SHA-256 digest: (\S+)', signature)
    if certificates != manifest['certificates']:
        raise ValueError('Visual harness certificate differs')
    def shell(*args):
        return run([adb, '-s', serial, 'shell', *args], timeout=180).strip()
    guest_guard(serial, shell('getprop', 'ro.kernel.qemu'), shell('iptables -S OUTPUT'), shell('ip6tables -S OUTPUT'))
    if shell('pm', 'list', 'packages', PACKAGE):
        raise ValueError('Use a fresh guest before candidate installation')
    candidate_hash, harness_hash = digest(candidate), digest(harness)
    run([adb, '-s', serial, 'install', '--no-incremental', candidate])
    run([adb, '-s', serial, 'install', '--no-incremental', harness])
    installed = shell('pm', 'path', PACKAGE).removeprefix('package:')
    if shell('sha256sum', installed).split()[0] != candidate_hash:
        raise ValueError('Installed APK differs from the immutable candidate')
    cases = read(CASES)
    for variant, details in cases['variants'].items():
        shell('wm', 'size', 'x'.join(map(str, details['pixels'])))
        shell('wm', 'density', '320')
        shell('settings', 'put', 'system', 'font_scale', str(details['fontScale']))
        shell('cmd', 'uimode', 'night', 'yes' if details['theme'] == 'dark' else 'no')
        for method in cases['methods']:
            result = shell('am', 'instrument', '-w', '-r', '-e', 'class', 'com.santacruz.modern.' + method,
                '-e', 'captureClassic', 'true', '-e', 'captureVariant', variant, '-e', 'captureEvidence', 'false',
                '-e', 'visualCandidate', 'true', '-e', 'candidateSha256', candidate_hash,
                PACKAGE + '.test/com.santacruz.modern.VisualCandidateRunner')
            if not re.search(r'OK \(\d+ tests?\)', result) or any(x in result for x in ['FAILURES!!!', 'INSTRUMENTATION_FAILED', 'Process crashed']):
                raise ValueError('Candidate visual fixture failed: ' + variant + '/' + method)
    output.mkdir(parents=True, exist_ok=False)
    run([adb, '-s', serial, 'pull', '/sdcard/Android/data/' + PACKAGE + '/files/classic-qa', output])
    if digest(candidate) != candidate_hash or digest(harness) != harness_hash:
        raise ValueError('Candidate or harness changed during capture')
    media = collect(output / 'classic-qa', cases)
    write(output / 'visual-evidence.json', dict(schema=1, status='captured-awaiting-independent-review',
        candidateSha256=candidate_hash, harnessSha256=harness_hash, caseManifestSha256=digest(CASES),
        sourceSha=manifest['sourceSha'], version=manifest['version'], package=manifest['package'],
        certificates=certificates, api=shell('getprop', 'ro.build.version.sdk'), serial=serial,
        guestNetwork='IPv4/IPv6 non-loopback OUTPUT REJECT verified before launch', media=media))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest='command', required=True)
    for name in ['prepare', 'capture']:
        p = sub.add_parser(name)
        p.add_argument('--manifest-sha256', required=True)
        p.add_argument('--directory', type=Path, required=True)
        if name == 'prepare': p.add_argument('--tag', required=True)
        else:
            p.add_argument('--harness', type=Path, required=True)
            p.add_argument('--serial', required=True)
            p.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if args.command == 'prepare': prepare(args.tag, args.manifest_sha256, args.directory)
    else: capture(args.directory, args.manifest_sha256, args.harness, args.serial, args.output)


if __name__ == '__main__':
    main()
