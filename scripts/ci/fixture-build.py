#!/usr/bin/env python3
"""Build previous committed source and candidate with fictional config and a temporary key."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
from common import ROOT, digest, policy, run, write, gradle

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--output', type=Path, required=True)
a = p.parse_args()
folder = a.output.resolve()
if folder.exists():
    p.error('Use a fresh output directory.')
folder.mkdir(parents=True, mode=0o700)
key = folder / 'test.p12'
run([Path(os.environ['JAVA_HOME']) / 'bin/keytool', '-genkeypair', '-keystore', key, '-storepass', 'android', '-keypass', 'android',
    '-alias', 'androiddebugkey', '-keyalg', 'RSA', '-dname', 'CN=Fictional CI Upgrade', '-validity', '2'])
config = folder / 'fixture.json'
write(config, {'appId': 'upgrade-fixture-app', 'signingSecret': 'upgrade-fixture-secret'})
env = dict(os.environ, BSC_BANK_INTEGRATION_CONFIG=str(config), BSC_TEST_KEYSTORE=str(key))
for name in list(env):
    if name.startswith(('BSC_DISTRIBUTION_', 'BSC_UPLOAD_', 'BSC_SIDELOAD_')):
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
seen = set()
for baseline in policy()['baselines']:
    source = baseline['fixtureSource']
    if source in seen:
        continue
    seen.add(source)
    with tempfile.TemporaryDirectory(prefix='bsc-previous-source-') as temp:
        previous = Path(temp)
        archive = folder / 'source.tar'
        with archive.open('wb') as output:
            subprocess.run(['git', 'archive', source], cwd=ROOT, stdout=output, check=True)
        with tarfile.open(archive) as content:
            content.extractall(previous, filter='data')
        archive.unlink()
        run(gradle('--no-daemon', '--no-build-cache', '--console=plain', '-I', init, ':app:assembleDebug', root=previous), cwd=previous, env=env)
        shutil.copyfile(previous / 'app/build/outputs/apk/debug/app-debug.apk', folder / (source + '.apk'))
run(gradle('--no-build-cache', '--console=plain', '-I', init, ':app:assembleDebug', ':app:assembleDebugAndroidTest'), cwd=ROOT, env=env)
shutil.copyfile(ROOT / 'app/build/outputs/apk/debug/app-debug.apk', folder / 'candidate.apk')
shutil.copyfile(ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk', folder / 'test.apk')
write(folder / 'fixtures.json', {'sources': sorted(seen), 'candidateSha256': digest(folder / 'candidate.apk')})
print('Previous-source fixtures built with fictional configuration and a temporary signing key.')
