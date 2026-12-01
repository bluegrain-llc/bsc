"""Prepare candidate-bound invalid APKs once; every upgrade still checks their rejection."""
import os
from pathlib import Path
import tempfile
import zipfile
import json
from common import digest, run, sdk, read, write

FICTIONAL = {'appId': 'upgrade-fixture-app', 'signingSecret': 'upgrade-fixture-secret'}
VARIANTS = [('missing', 'no bank connection configuration'), ('changed', 'configuration changed'),
            ('signer', 'Signing certificate differs'), ('legacy', 'Legacy client configuration')]


def prepare(candidate, folder, key, signing_env):
    folder.mkdir(parents=True, mode=0o700)
    with tempfile.TemporaryDirectory(prefix='bsc-rejection-preparation-') as temp:
        working = Path(temp)
        other_key = working / 'other.p12'
        run([Path(os.environ['JAVA_HOME']) / 'bin/keytool', '-genkeypair', '-keystore', other_key,
            '-storepass', 'android', '-keypass', 'android', '-alias', 'fixture', '-keyalg', 'RSA',
            '-dname', 'CN=Fictional Upgrade Rejection', '-validity', '2'])
        for mode, _ in VARIANTS:
            unsigned, aligned, signed = working / 'unsigned.apk', working / 'aligned.apk', folder / (mode + '.apk')
            with zipfile.ZipFile(candidate) as original, zipfile.ZipFile(unsigned, 'w') as modified:
                for item in original.infolist():
                    if item.filename.startswith('META-INF/') or (item.filename == 'assets/bank-integration.json' and mode != 'signer'):
                        continue
                    modified.writestr(item, original.read(item.filename), compresslevel=1)
                if mode == 'changed':
                    modified.writestr('assets/bank-integration.json', json.dumps(FICTIONAL | {'appId': 'different-fictional-app'}))
                elif mode == 'legacy':
                    modified.writestr('assets/client-config.json', '{}')
            run([sdk() / 'build-tools/36.0.0/zipalign', '-f', '-P', '16', '4', unsigned, aligned])
            run([sdk() / 'build-tools/36.0.0/apksigner', 'sign', '--ks', other_key if mode == 'signer' else key,
                '--ks-pass', 'pass:android' if mode == 'signer' else 'env:BSC_DISTRIBUTION_STORE_PASSWORD',
                '--key-pass', 'pass:android' if mode == 'signer' else 'env:BSC_DISTRIBUTION_KEY_PASSWORD',
                '--out', signed, aligned], env=signing_env)
    write(folder / 'manifest.json', dict(schema=1, candidateSha256=digest(candidate),
        assets={mode + '.apk': digest(folder / (mode + '.apk')) for mode, _ in VARIANTS}))
    return folder


def load(candidate, folder):
    manifest = read(folder / 'manifest.json')
    expected = {mode + '.apk' for mode, _ in VARIANTS}
    if (manifest['schema'] != 1 or manifest['candidateSha256'] != digest(candidate)
            or set(manifest['assets']) != expected):
        raise ValueError('Prepared rejection APKs do not match this candidate or the required variants.')
    for name, expected_hash in manifest['assets'].items():
        if digest(folder / name) != expected_hash:
            raise ValueError('Prepared rejection APK checksum differs.')
    return {mode: folder / (mode + '.apk') for mode, _ in VARIANTS}
