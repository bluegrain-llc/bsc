"""Small shared primitives. Tool failures deliberately omit captured private output."""
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
PACKAGE = 'com.santacruz.modern'
EXPECTED_REJECTIONS = ['no bank connection configuration', 'configuration changed', 'Signing certificate differs',
    'Legacy client configuration', 'Package identity differs', 'version', 'version']


def module(name, path):
    spec = importlib.util.spec_from_file_location(name, ROOT / path)
    result = importlib.util.module_from_spec(spec)
    sys.modules[name] = result
    spec.loader.exec_module(result)
    return result


def run(command, **kwargs):
    result = subprocess.run(list(map(str, command)), capture_output=True, text=True, timeout=kwargs.pop('timeout', 1800), **kwargs)
    if result.returncode:
        raise RuntimeError(f'{Path(str(command[0])).name} failed (exit {result.returncode}); captured output withheld.')
    return result.stdout


def digest(path):
    with Path(path).open('rb') as source:
        return hashlib.file_digest(source, 'sha256').hexdigest()


def read(path):
    return json.loads(Path(path).read_text())


def write(path, value):
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    Path(path).write_text(json.dumps(value, indent=2, sort_keys=True) + '\n')


def version(root=ROOT):
    value = read(root / 'release/version.json')
    import re
    if (set(value) != {'versionName', 'versionCode'} or type(value['versionCode']) is not int
            or not 0 < value['versionCode'] <= 2100000000
            or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+', value['versionName'])):
        raise ValueError('Invalid committed release version.')
    return value


def consumed_versions(root=ROOT):
    """Explicitly consumed empty reservations, never replacement release archives."""
    import re
    path = root / 'release/consumed-versions.json'
    if not path.exists():
        return []
    value = read(path)
    if (not isinstance(value, dict) or set(value) != {'schema', 'versions'} or type(value['schema']) is not int
            or value['schema'] != 1 or not isinstance(value['versions'], list)):
        raise ValueError('Invalid consumed-version registry.')
    names, codes = set(), set()
    fields = {'version', 'sourceSha', 'releaseId', 'runId', 'runAttempt', 'jobId'}
    for entry in value['versions']:
        if not isinstance(entry, dict) or set(entry) != fields:
            raise ValueError('Invalid consumed-version record.')
        v = entry['version']
        if (not isinstance(v, dict) or set(v) != {'versionName', 'versionCode'}
                or not isinstance(v['versionName'], str) or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+', v['versionName'])
                or type(v['versionCode']) is not int or not 0 < v['versionCode'] <= 2100000000
                or not isinstance(entry['sourceSha'], str) or not re.fullmatch('[0-9a-f]{40}', entry['sourceSha'])
                or any(type(entry[key]) is not int or entry[key] < 1 for key in ['releaseId', 'runId', 'runAttempt', 'jobId'])
                or v['versionName'] in names or v['versionCode'] in codes):
            raise ValueError('Invalid or duplicate consumed-version identity.')
        names.add(v['versionName']); codes.add(v['versionCode'])
    return value['versions']


def policy(root=ROOT):
    import re
    value = read(root / 'release/baselines.json')
    if (value['schema'] != 1 or value['package'] != PACKAGE or not value['baselines']
            or not re.fullmatch('[0-9a-f]{64}', value['certificateSha256'])
            or type(value['ownerBuildFloor']) is not int or value['ownerBuildFloor'] < 1):
        raise ValueError('Required upgrade policy is missing or malformed.')
    ids = [b['id'] for b in value['baselines']]
    if len(ids) != len(set(ids)):
        raise ValueError('Upgrade baseline IDs must be unique.')
    for b in value['baselines']:
        if (not re.fullmatch('[a-z0-9][a-z0-9.-]*', b['id'])
                or not re.fullmatch(r'[A-Za-z0-9_.-]+\.apk', b['asset'])
                or not re.fullmatch('[A-Za-z0-9][A-Za-z0-9_.-]*', b['releaseTag'])
                or not re.fullmatch('[0-9a-f]{64}', b['sha256'])
                or not re.fullmatch('[0-9a-f]{40}', b['fixtureSource'])
                or type(b['versionCode']) is not int or b['versionCode'] < 1
                or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+', b['versionName'])
                or b['source']['kind'] not in ('commit', 'uncommitted')):
            raise ValueError('Upgrade baseline identity, source or checksum is malformed.')
    if any(b['baseline'] not in ids for b in value['persistenceBoundaries']):
        raise ValueError('A persistence boundary has no required original APK baseline.')
    return value


def sdk():
    return Path(os.environ.get('ANDROID_HOME', Path.home() / '.local/share/santacruz-tools/android-sdk'))


def gradle(*arguments, root=ROOT, workers=2):
    # Keep the hosted runner's JVM + compiler + guest within its memory budget.
    if type(workers) is not int or not 1 <= workers <= 4:
        raise ValueError('Use one to four Gradle workers.')
    return [root / 'gradlew', f'--max-workers={workers}', '-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8',
        '-Pkotlin.compiler.execution.strategy=in-process', *arguments]


def fixture_code(committed_code, previous_codes):
    """Only fictional, temporary-key APKs may simulate the next Android version."""
    return max(committed_code, max(previous_codes) + 1)
