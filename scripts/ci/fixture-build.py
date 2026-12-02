#!/usr/bin/env python3
"""Build previous committed source and candidate with fictional config and a temporary key."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import time
import zipfile
from common import ROOT, digest, policy, read, run, write, gradle, fixture_code, module, version
from release import verify_upgrade_test_apk
from fixture_selection import partition, sources
from fixture_builds import record as record_previous, collect as collect_previous

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--output', type=Path, required=True)
p.add_argument('--key-store', type=Path, help='Use the ephemeral key shared only by this workflow run.')
p.add_argument('--key-only', action='store_true')
p.add_argument('--historical-only', action='store_true')
p.add_argument('--reuse-gradle-daemon', action='store_true', help='Reuse one compiler process within a disposable historical-build job.')
p.add_argument('--candidate-only', action='store_true', help='Compile the candidate concurrently with historical sources.')
p.add_argument('--candidate-fixtures', type=Path, help='Join a prebuilt candidate without invoking Gradle.')
p.add_argument('--previous-fixtures', type=Path, help='Join all historical build shards instead of rebuilding them.')
p.add_argument('--shard-index', type=int, default=0)
p.add_argument('--shard-count', type=int, default=1)
a = p.parse_args()
baselines = policy()['baselines']
try:
    selected = partition(list(sources(baselines)), a.shard_index, a.shard_count)
except ValueError as error:
    p.error(str(error))
if a.reuse_gradle_daemon and not a.historical_only:
    p.error('Gradle daemon reuse is limited to disposable historical-build jobs.')
if ((a.previous_fixtures and (a.historical_only or not a.key_store or a.shard_index != 0))
        or (a.key_only and (a.key_store or a.previous_fixtures or a.historical_only or a.candidate_only or a.candidate_fixtures))
        or (a.candidate_only and (a.previous_fixtures or a.historical_only or a.candidate_fixtures))
        or (a.candidate_fixtures and not a.previous_fixtures)
        or (not (a.historical_only or a.previous_fixtures) and a.shard_count != 1)):
    p.error('Use historical shards, a complete prior shard set, or a standalone complete build.')
folder = a.output.resolve()
if folder.exists():
    p.error('Use a fresh output directory.')
folder.mkdir(parents=True, mode=0o700)
key = folder / 'test.p12'
if a.key_store:
    shutil.copyfile(a.key_store, key)
    key.chmod(0o600)
else:
    run([Path(os.environ['JAVA_HOME']) / 'bin/keytool', '-genkeypair', '-keystore', key, '-storepass', 'android', '-keypass', 'android',
        '-alias', 'androiddebugkey', '-keyalg', 'RSA', '-dname', 'CN=Fictional CI Upgrade', '-validity', '2'])
if a.key_only:
    raise SystemExit(0)
config = folder / 'fixture.json'
write(config, {'appId': 'upgrade-fixture-app', 'signingSecret': 'upgrade-fixture-secret'})
# Only unconfigured compilation outputs may enter the shared Gradle cache.
unconfigured_env = {name: value for name, value in os.environ.items() if not name.startswith('BSC_')}
env = dict(os.environ, BSC_BANK_INTEGRATION_CONFIG=str(config), BSC_TEST_KEYSTORE=str(key))
for name in list(env):
    if name.startswith(('BSC_DISTRIBUTION_', 'BSC_UPLOAD_', 'BSC_SIDELOAD_')) or name == 'BSC_UPGRADE_TEST_SOURCES':
        del env[name]
init = folder / 'test-key.gradle'
# JSON quoting is Gradle/Groovy string quoting, never shell interpolation.
import json
init.write_text('''gradle.beforeProject { p ->
    p.pluginManager.withPlugin('com.android.application') {
        p.extensions.getByName('androidComponents').finalizeDsl { a ->
            a.signingConfigs.getByName('debug').storeFile = new File(%s)
            a.signingConfigs.getByName('debug').storePassword = 'android'
            a.signingConfigs.getByName('debug').keyAlias = 'androiddebugkey'
            a.signingConfigs.getByName('debug').keyPassword = 'android'
        }
    }
}
''' % json.dumps(str(key)))
updater = module('fixture_identity', 'scripts/update-app.py')
_, aapt, signer = updater.tools()
previous_codes = []
codes_by_source = {}
if a.previous_fixtures:
    codes_by_source = collect_previous(a.previous_fixtures, folder, baselines, key, a.shard_count)
    for source, expected_code in codes_by_source.items():
        if updater.identity(folder / (source + '.apk'), aapt, signer).code != expected_code:
            raise ValueError('Historical APK version does not match its build metadata.')
    previous_codes = list(codes_by_source.values())
historical_process = '--daemon' if a.reuse_gradle_daemon else '--no-daemon'
for source in ([] if a.previous_fixtures or a.candidate_only else selected):
    with tempfile.TemporaryDirectory(prefix='bsc-previous-source-') as temp:
        previous = Path(temp)
        archive = folder / 'source.tar'
        with archive.open('wb') as output:
            subprocess.run(['git', 'archive', source], cwd=ROOT, stdout=output, check=True)
        with tarfile.open(archive) as content:
            content.extractall(previous, filter='data')
        archive.unlink()
        started = time.monotonic()
        # This environment has no BSC inputs; retain build/network failures in the public CI log.
        subprocess.run(list(map(str, gradle(historical_process, '--console=plain', ':app:assembleDebug', root=previous))),
            cwd=previous, env=unconfigured_env, check=True, timeout=1800)
        with zipfile.ZipFile(previous / 'app/build/outputs/apk/debug/app-debug.apk') as unconfigured_apk:
            if {'assets/bank-integration.json', 'assets/client-config.json'} & set(unconfigured_apk.namelist()):
                raise ValueError('Unconfigured source build contains connection configuration.')
        unconfigured_seconds = time.monotonic() - started
        started = time.monotonic()
        run(gradle(historical_process, '--no-build-cache', '--console=plain', '-I', init, ':app:assembleDebug', root=previous), cwd=previous, env=env)
        configured_seconds = time.monotonic() - started
        print(f'Built previous source {source}: unconfigured {unconfigured_seconds:.1f}s, '
              f'configured {configured_seconds:.1f}s.', flush=True)
        shutil.copyfile(previous / 'app/build/outputs/apk/debug/app-debug.apk', folder / (source + '.apk'))
        code = updater.identity(folder / (source + '.apk'), aapt, signer).code
        codes_by_source[source] = code
        previous_codes.append(code)
if a.historical_only:
    record_previous(folder, baselines, key, a.shard_index, a.shard_count, codes_by_source)
    raise SystemExit(0)
seen = set(codes_by_source)
if a.candidate_only:
    # Registered versions predict the fixture code; the join checks it against
    # every historical APK's actual version before releasing any test inputs.
    previous_codes = [baseline['versionCode'] for baseline in baselines]
test_code = fixture_code(version()['versionCode'], previous_codes)
if a.candidate_fixtures:
    incoming = read(a.candidate_fixtures / 'fixtures.json')
    if (incoming['sources'] or incoming['baselineSha256BySource'] or incoming['committedVersion'] != version()
            or incoming['fictionalCandidateCode'] != test_code
            or digest(a.candidate_fixtures / 'test.p12') != digest(key)):
        raise ValueError('Prebuilt fixture candidate metadata or signing key differs.')
    for name, field in [('candidate.apk', 'candidateSha256'), ('test.apk', 'testApkSha256')]:
        if digest(a.candidate_fixtures / name) != incoming[field]:
            raise ValueError('Prebuilt fixture candidate APK bytes differ.')
        shutil.copyfile(a.candidate_fixtures / name, folder / name)
    if updater.identity(folder / 'candidate.apk', aapt, signer).code != test_code:
        raise ValueError('Prebuilt fixture candidate APK version differs.')
else:
    test_sources = folder / 'upgrade-test-sources'
    test_sources.mkdir(mode=0o700)
    shutil.copyfile(ROOT / 'app/src/androidTest/java/com/santacruz/modern/UpgradeStateTest.kt', test_sources / 'UpgradeStateTest.kt')
    env['BSC_UPGRADE_TEST_SOURCES'] = str(test_sources)
    candidate_init = folder / 'candidate-fixture.gradle'
    candidate_init.write_text(init.read_text().replace(
        "a.signingConfigs.getByName('debug').storeFile", f"a.defaultConfig.versionCode = {test_code}\n            a.signingConfigs.getByName('debug').storeFile"))
    started = time.monotonic()
    run(gradle('--no-daemon', '--no-build-cache', '--console=plain', '-I', candidate_init, ':app:assembleDebug', ':app:assembleDebugAndroidTest'), cwd=ROOT, env=env)
    print(f'Built configured candidate and guarded test: {time.monotonic() - started:.1f}s.', flush=True)
    shutil.copyfile(ROOT / 'app/build/outputs/apk/debug/app-debug.apk', folder / 'candidate.apk')
    shutil.copyfile(ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk', folder / 'test.apk')
verify_upgrade_test_apk(folder / 'test.apk')
write(folder / 'fixtures.json', {'sources': sorted(seen), 'candidateSha256': digest(folder / 'candidate.apk'),
    'testApkSha256': digest(folder / 'test.apk'), 'keySha256': digest(key),
    'baselineSha256BySource': {source: digest(folder / (source + '.apk')) for source in sorted(seen)},
    'committedVersion': version(), 'fictionalCandidateCode': test_code, 'previousSourceCodes': previous_codes})
print('Previous-source fixtures built with fictional configuration and a temporary signing key.')
