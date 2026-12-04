#!/usr/bin/env python3
"""Keep full archives as drafts and approve verified bytes for public website releases."""
import argparse
import base64
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
from common import ROOT, PACKAGE, digest, module, policy, read, run, sdk, version, write, gradle, consumed_versions, EXPECTED_REJECTIONS

REPO = 'bluegrain-llc/bsc'
REPO_ID = 1422669658
HISTORICAL_REPOSITORIES = {REPO, 'bluegrain-private/bsc', 'dk-bluegrain/bsc'}
updater = module('release_updater', 'scripts/update-app.py')
packaging = module('release_packaging', 'scripts/check-play-release.py')


def api(endpoint, method='GET', value=None):
    if method in ('POST', 'PATCH', 'PUT') and re.fullmatch(r'releases(?:/\d+)?', endpoint):
        if not isinstance(value, dict) or value.get('draft') is not True:
            raise ValueError('Full release archives must remain private drafts; publish only the website payload.')
        tag = value.get('tag_name')
        if not isinstance(tag, str) or not (tag == 'upgrade-baselines' or re.fullmatch(r'v\d+\.\d+\.\d+', tag)):
            raise ValueError('Archive metadata writes require their explicit immutable tag_name.')
    command = ['gh', 'api', 'repos/' + REPO + '/' + endpoint, '--method', method]
    if value is None:
        return json.loads(run(command))
    with tempfile.TemporaryDirectory(prefix='bsc-api-') as temp:
        path = Path(temp) / 'request.json'
        write(path, value)
        return json.loads(run(command + ['--input', path]))


def pages(endpoint, key=None):
    result = []
    for page in json.loads(run(['gh', 'api', '--paginate', '--slurp', 'repos/' + REPO + '/' + endpoint])):
        rows = page[key] if key else page
        if not isinstance(rows, list):
            raise ValueError('GitHub pagination did not return the expected item list.')
        result.extend(rows)
    return result


def find_release(tag):
    # GitHub's by-tag endpoint exposes published releases; drafts are listed by
    # authenticated repository writers and addressed by their immutable release ID.
    matches = [r for r in pages('releases?per_page=100') if r['tag_name'] == tag]
    if len(matches) != 1:
        raise ValueError('Required unique private release archive was not found.')
    return matches[0]


def trusted_repository():
    info = json.loads(run(['gh', 'api', 'repos/' + REPO]))
    if (info.get('id') != REPO_ID or info.get('full_name') != REPO or info.get('default_branch') != 'main'
            or os.environ.get('GITHUB_REPOSITORY', REPO) != REPO
            or os.environ.get('GITHUB_REPOSITORY_ID', str(REPO_ID)) != str(REPO_ID)):
        raise ValueError('Release operations require the configured repository identity and main branch.')
    return info


def private_archive(record):
    if (record.get('draft') is not True or not isinstance(record.get('tag_name'), str)
            or not (record['tag_name'] == 'upgrade-baselines' or re.fullmatch(r'v\d+\.\d+\.\d+', record['tag_name']))):
        raise ValueError('Full release and baseline archives must remain private drafts.')
    return record


def source_metadata(source, directory):
    """Load the immutable source's policy/version while retaining the current signing identity."""
    if not re.fullmatch('[0-9a-f]{40}', source):
        raise ValueError('A full immutable app source commit is required.')
    for name in ('release/baselines.json', 'release/version.json'):
        target = directory / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(run(['git', 'show', source + ':' + name], cwd=ROOT))
    selected = policy(directory)
    if selected['certificateSha256'] != policy()['certificateSha256']:
        raise ValueError('Website publication must preserve the existing distribution certificate.')
    return selected, version(directory)


def approval_body(source, expected, stable):
    return dict(schema=1, status='approved-for-website', sourceSha=source,
        manifestSha256=expected, stable=stable)


def archive_approval(record, expected, source):
    private_archive(record)
    try:
        approval = json.loads(record.get('body') or '')
    except (json.JSONDecodeError, TypeError):
        raise ValueError('Private archive has no matching website publication approval.') from None
    if (not isinstance(approval, dict) or type(approval.get('stable')) is not bool
            or approval != approval_body(source, expected, approval['stable'])
            or record.get('prerelease') is not (not approval['stable'])):
        raise ValueError('Private archive has no matching website publication approval.')
    return approval['stable']


def required_matrix(sha):
    # Promotion can run from a later checkout whose shard counts have changed.
    matrix = json.loads(run(['git', 'show', sha + ':scripts/ci/matrix.json'], cwd=ROOT))
    if (set(matrix) != {'offlineShards', 'upgradeShards'} or any(
            not isinstance(indices, list) or not indices or any(type(i) is not int for i in indices)
            or indices != list(range(len(indices))) for indices in matrix.values())):
        raise ValueError('Invalid source-pinned CI matrix.')
    return matrix


def successful_run(run_id, sha, workflow, ci_run=None, *, extended=False):
    value = api(f'actions/runs/{int(run_id)}')
    repositories = (value.get('repository', {}), value.get('head_repository', {}))
    if (value['head_sha'] != sha or value['head_branch'] != 'main'
            or any(r.get('id') != REPO_ID or r.get('full_name') not in HISTORICAL_REPOSITORIES for r in repositories)
            or value['path'] != '.github/workflows/' + workflow or value['conclusion'] != 'success'
            or value['status'] != 'completed' or (workflow == 'ci.yml' and value['event'] != 'push')):
        raise ValueError('Required workflow did not succeed for this exact trusted main source.')
    jobs = pages(f'actions/runs/{int(run_id)}/jobs?filter=latest&per_page=100', key='jobs')
    if not jobs or any(j['conclusion'] not in ('success', 'skipped') for j in jobs):
        raise ValueError('Required workflow jobs are incomplete or failed.')
    if not any(j['name'] == 'gate' and j['conclusion'] == 'success' for j in jobs) and workflow == 'ci.yml':
        raise ValueError('CI gate is missing.')
    if extended:
        matrix = required_matrix(sha)
        expected = {'pages16k'} | {f'android ({api}, offline, {index})' for api in [26, 35, 36] for index in matrix['offlineShards']}
        expected |= {f'upgrades ({api}, {index})' for api in [26, 35, 36] for index in matrix['upgradeShards']}
        for name in expected:
            matches = [j for j in jobs if j['name'] == name]
            if len(matches) != 1 or matches[0]['conclusion'] != 'success':
                raise ValueError('Complete extended CI matrix is missing: ' + name)
    if workflow == 'candidate.yml':
        if not any(j['name'] == 'candidate' and j['conclusion'] == 'success' for j in jobs):
            raise ValueError('Candidate signing/upgrade job is missing.')
        # Existing archives retain their original nested compatibility gate.
        if not any(j['name'].endswith(' / gate') and j['conclusion'] == 'success' for j in jobs):
            if ci_run is None or not any(j['name'] == 'compatibility' and j['conclusion'] == 'success' for j in jobs):
                raise ValueError('Candidate extended compatibility evidence is missing.')
            successful_run(ci_run, sha, 'ci.yml', extended=True)
    return value


def ensure_baseline_tag(baseline):
    tag = baseline['releaseTag']
    container = tag == 'upgrade-baselines'
    source = run(['git', 'rev-parse', 'HEAD']).strip() if container else baseline['source'].get('sha')
    if not source or len(source) != 40 or any(c not in '0123456789abcdef' for c in source):
        raise ValueError('A version archive requires its exact registered source commit.')
    ref = next((ref for ref in api('git/matching-refs/tags/' + tag) if ref['ref'] == 'refs/tags/' + tag), None)
    if ref is None:
        api('git/refs', 'POST', {'ref': 'refs/tags/' + tag, 'sha': source})
    elif not container and (ref['object']['type'] != 'commit' or ref['object']['sha'] != source):
        raise ValueError('Existing version tag differs from the registered source; never move it.')


def check_tag(tag, sha):
    if not re.fullmatch(r'v\d+\.\d+\.\d+', tag):
        raise ValueError('Invalid release tag.')
    ref = api('git/ref/tags/' + tag)
    if ref['object']['type'] != 'commit' or ref['object']['sha'] != sha:
        raise ValueError('Existing tag does not point directly to the tested source; never move it.')


def download(release, folder, *, asset=None):
    private_archive(release)
    folder.mkdir(parents=True, exist_ok=True)
    names = [a['name'] for a in release['assets']]
    if len(names) != len(set(names)) or any(Path(n).name != n or not re.fullmatch(r'[A-Za-z0-9_.-]+', n) for n in names):
        raise ValueError('Unsafe or duplicate release asset names.')
    if asset is not None and asset not in names:
        raise ValueError('Required release asset is missing: ' + asset)
    # Only release assets are downloaded, never artifacts from untrusted CI runs.
    command = ['gh', 'release', 'download', release['tag_name'], '--repo', REPO, '--dir', folder]
    if asset is not None:
        command += ['--pattern', asset]
    run(command)


def verify_apk(path, v, configuration=None, *, release_policy=None):
    selected_policy = release_policy or policy()
    _, aapt, signer = updater.tools()
    identity = updater.identity(path, aapt, signer)
    if (identity.package != PACKAGE or identity.name != v['versionName'] or identity.code != v['versionCode']
            or identity.certificates != {selected_policy['certificateSha256']}):
        raise ValueError('Release APK identity differs from the committed release contract.')
    if configuration is not None and identity.configuration != configuration:
        raise ValueError('Release APK does not contain the explicitly supplied configuration.')
    # Read the actual signed APK manifest, rather than trusting a build directory.
    manifest = run([sdk() / 'cmdline-tools/latest/bin/apkanalyzer', 'manifest', 'print', path])
    with tempfile.TemporaryDirectory(prefix='bsc-manifest-') as temp:
        xml = Path(temp) / 'AndroidManifest.xml'
        xml.write_text(manifest)
        packaging.check_manifest(xml)
    packaging.check_archive(path)
    packaging.check_native(path, sdk())
    return identity


def upgrade_test_classes(output):
    """Validate actual defined app classes, not DEX references to target app code."""
    prefix = PACKAGE + '.'
    classes = {row[-1] for line in output.splitlines() if (row := line.split())[:2] == ['C', 'd']
        and row[-1].startswith(prefix)}
    allowed = [prefix + 'UpgradeStateTest', prefix + 'test.R', prefix + 'test.BuildConfig']
    if prefix + 'UpgradeStateTest' not in classes or any(
            not any(name == root or name.startswith(root + '$') for root in allowed) for name in classes):
        raise ValueError('Signed instrumentation must contain only the guarded upgrade test and generated resource classes.')
    return classes


def verify_upgrade_test_apk(path):
    classes = run([sdk() / 'cmdline-tools/latest/bin/apkanalyzer', 'dex', 'packages', '--defined-only', path])
    upgrade_test_classes(classes)
    with __import__('zipfile').ZipFile(path) as archive:
        if any(name.startswith('assets/') and not name.endswith('/') for name in archive.namelist()):
            raise ValueError('Upgrade instrumentation must not package test assets or connection configuration.')


def validate_lock(folder, lock, sha, v, *, release_policy=None):
    selected_policy = release_policy or policy()
    if (lock['schema'] != 1 or lock['sourceSha'] != sha or lock['version'] != v
            or lock['package'] != PACKAGE or lock['certificateSha256'] != selected_policy['certificateSha256']):
        raise ValueError('Archived candidate conflicts with the requested source/version.')
    if set(lock['assets']) != {lock['apk'], 'upgrade-test.apk', 'RELEASE-NOTES.md', 'packaging.json'}:
        raise ValueError('Candidate lock asset inventory is invalid.')
    for name, expected in lock['assets'].items():
        if Path(name).name != name or digest(folder / name) != expected:
            raise ValueError('Archived candidate bytes differ from the immutable lock.')
    verify_apk(folder / lock['apk'], v, release_policy=selected_policy)
    verify_upgrade_test_apk(folder / 'upgrade-test.apk')


def verify_consumed_reservation(record, entry):
    """Accept only a pinned, empty draft from a failed trusted signing attempt."""
    private_archive(record)
    tag = 'v' + entry['version']['versionName']
    if record.get('id') != entry['releaseId'] or record['tag_name'] != tag or record.get('assets') != []:
        raise ValueError('Consumed reservation differs from its registered empty private draft.')
    check_tag(tag, entry['sourceSha'])
    source = api('contents/release/version.json?ref=' + entry['sourceSha'])
    if source.get('encoding') != 'base64' or json.loads(base64.b64decode(source['content'])) != entry['version']:
        raise ValueError('Consumed version differs from its original committed source.')
    attempt = api(f"actions/runs/{entry['runId']}/attempts/{entry['runAttempt']}")
    if (attempt.get('id') != entry['runId'] or attempt.get('run_attempt') != entry['runAttempt']
            or attempt.get('head_sha') != entry['sourceSha'] or attempt.get('head_branch') != 'main'
            or attempt.get('path') != '.github/workflows/candidate.yml' or attempt.get('event') != 'workflow_run'
            or attempt.get('status') != 'completed' or attempt.get('conclusion') != 'failure'
            or any(attempt.get(key, {}).get('id') != REPO_ID or attempt.get(key, {}).get('full_name') != REPO
                   for key in ['repository', 'head_repository'])):
        raise ValueError('Consumed reservation has no matching failed trusted workflow attempt.')
    job = api(f"actions/jobs/{entry['jobId']}")
    if (job.get('id') != entry['jobId'] or job.get('run_id') != entry['runId']
            or job.get('run_attempt') != entry['runAttempt'] or job.get('head_sha') != entry['sourceSha']
            or job.get('name') not in {'candidate', 'prepare'} or job.get('status') != 'completed' or job.get('conclusion') != 'failure'):
        raise ValueError('Consumed reservation has no matching failed candidate job.')
    return entry['version']


def verify_signing_key(key, env):
    keytool = Path(env['JAVA_HOME']) / 'bin/keytool'
    command = [str(keytool), '-exportcert', '-keystore', str(key), '-alias', 'bsc-distribution',
               '-storepass:env', 'BSC_DISTRIBUTION_STORE_PASSWORD']
    result = subprocess.run(command, capture_output=True, timeout=60, env=env)
    if result.returncode or __import__('hashlib').sha256(result.stdout).hexdigest() != policy()['certificateSha256']:
        raise ValueError('Retained distribution key cannot be opened or its certificate differs; no version was reserved.')
    # A CSR exercises the private key/password without changing the retained key.
    try:
        run([keytool, '-certreq', '-keystore', key, '-alias', 'bsc-distribution',
             '-storepass:env', 'BSC_DISTRIBUTION_STORE_PASSWORD', '-keypass:env', 'BSC_DISTRIBUTION_KEY_PASSWORD',
             '-file', key.parent / 'key-check.csr'], env=env, timeout=60)
    except RuntimeError:
        raise ValueError('Retained signing key could not sign a verification request; no version was reserved.') from None


def configured_build(env, integration):
    command = gradle('--no-daemon', '--no-build-cache', '--no-configuration-cache', '--console=plain',
                     ':app:assembleLive', ':app:lintLive', ':app:assembleDebugAndroidTest')
    result = subprocess.run(list(map(str, command)), capture_output=True, text=True, timeout=1800, cwd=ROOT, env=env)
    if result.returncode:
        output = result.stdout + '\n' + result.stderr
        # Print only Gradle's failure summary, never arbitrary task output.
        marker = output.rfind('FAILURE:')
        summary = output[marker:] if marker >= 0 else 'No structured Gradle failure summary was available.'
        sensitive = [value for name, value in env.items() if value and
                     (name.startswith('BSC_') or re.search(r'PASSWORD|TOKEN|SECRET|KEY', name))]
        for value in sorted(set(sensitive + list(integration.values())), key=len, reverse=True):
            summary = summary.replace(value, '<redacted>')
        summary = re.sub(r'https?://\S+', '<url>', summary)
        raise RuntimeError(f'Configured Gradle build failed (exit {result.returncode}).\n' + summary[-4000:])


def prepare(folder, sha, ci_run):
    trusted_repository()
    successful_run(ci_run, sha, 'ci.yml')
    if run(['git', 'rev-parse', 'HEAD'], cwd=ROOT).strip() != sha:
        raise ValueError('Checkout is not the exact successful main source.')
    # CI must run from a committed clean checkout; never label local edits as reproducible.
    if run(['git', 'status', '--porcelain', '--untracked-files=no'], cwd=ROOT).strip():
        raise ValueError('Release source has uncommitted changes.')
    v = version()
    consumed = {'v' + entry['version']['versionName']: entry for entry in consumed_versions()}
    if any(v['versionName'] == entry['version']['versionName'] or v['versionCode'] == entry['version']['versionCode']
           for entry in consumed.values()):
        raise ValueError('This version is permanently consumed by an empty failed reservation; use a new version.')
    if not os.environ.get('GITHUB_RUN_ID', '').isdigit():
        raise ValueError('Candidate preparation requires an identified trusted Actions run.')
    tag = 'v' + v['versionName']
    releases = pages('releases?per_page=100')
    if set(consumed) - {record['tag_name'] for record in releases}:
        raise ValueError('A consumed reservation is missing; preserve its original private draft and tag.')
    existing = next((r for r in releases if r['tag_name'] == tag), None)
    if existing:
        private_archive(existing)
        check_tag(tag, sha)
        download(existing, folder)
        if not (folder / 'candidate-lock.json').exists():
            raise ValueError('Version was reserved but no complete archive exists. Use a new version code; do not rebuild.')
        lock = read(folder / 'candidate-lock.json')
        validate_lock(folder, lock, sha, v)
        return lock
    floor = max(policy()['ownerBuildFloor'], *(b['versionCode'] for b in policy()['baselines']))
    # Inspect all drafts/publications; an unreadable/incomplete prior candidate blocks reuse.
    for release in releases:
        if not release['tag_name'].startswith('v'):
            continue
        private_archive(release)
        if release['tag_name'] in consumed:
            old = verify_consumed_reservation(release, consumed[release['tag_name']])
            floor = max(floor, old['versionCode'])
            if tuple(map(int, old['versionName'].split('.'))) >= tuple(map(int, v['versionName'].split('.'))):
                raise ValueError('Version name must exceed all consumed reservations.')
            continue
        with tempfile.TemporaryDirectory(prefix='bsc-version-floor-') as temp:
            previous = Path(temp)
            download(release, previous, asset='candidate-lock.json')
            metadata = previous / 'candidate-lock.json'
            if not metadata.exists():
                raise ValueError('A reserved release has no readable version lock; reconcile it before preparing another.')
            old = read(metadata)['version']
            floor = max(floor, old['versionCode'])
            if tuple(map(int, old['versionName'].split('.'))) >= tuple(map(int, v['versionName'].split('.'))):
                raise ValueError('Version name must exceed all drafted and published candidates.')
    if v['versionCode'] <= floor:
        raise ValueError('Release version code was already used or registered.')
    # Missing private setup must fail before reserving a release or invoking a build.
    required = ['BSC_DISTRIBUTION_KEYSTORE_BASE64', 'BSC_DISTRIBUTION_STORE_PASSWORD',
        'BSC_DISTRIBUTION_KEY_PASSWORD', 'BSC_SIDELOAD_INTEGRATION_JSON']
    if not all(os.environ.get(name) for name in required):
        raise ValueError('Private release secrets are missing; complete the documented setup.')
    integration = json.loads(os.environ['BSC_SIDELOAD_INTEGRATION_JSON'])
    if (not isinstance(integration, dict) or set(integration) != {'appId', 'signingSecret'}
            or not all(isinstance(v, str) and v.strip() for v in integration.values())):
        raise ValueError('Explicit private integration configuration is malformed.')
    if not base64.b64decode(os.environ['BSC_DISTRIBUTION_KEYSTORE_BASE64'], validate=True):
        raise ValueError('Distribution keystore secret is empty.')
    for b in policy()['baselines']:
        retained = find_release(b['releaseTag'])
        private_archive(retained)
        if not any(a['name'] == b['asset'] for a in retained['assets']):
            raise ValueError('Required original baseline has not been imported privately.')
    with tempfile.TemporaryDirectory(prefix='bsc-signing-') as temp:
        private = Path(temp)
        private.chmod(0o700)
        key = private / 'distribution.p12'
        config = private / 'integration.json'
        key.write_bytes(base64.b64decode(os.environ['BSC_DISTRIBUTION_KEYSTORE_BASE64'], validate=True))
        config.write_text(os.environ['BSC_SIDELOAD_INTEGRATION_JSON'])
        key.chmod(0o600)
        config.chmod(0o600)
        expected_config = json.loads(config.read_text())
        test_sources = private / 'upgrade-test-sources'
        test_sources.mkdir(mode=0o700)
        shutil.copyfile(ROOT / 'app/src/androidTest/java/com/santacruz/modern/UpgradeStateTest.kt', test_sources / 'UpgradeStateTest.kt')
        env = dict(os.environ, BSC_DISTRIBUTION_KEYSTORE=str(key), BSC_SIDELOAD_INTEGRATION_CONFIG=str(config),
            BSC_UPGRADE_TEST_SOURCES=str(test_sources))
        env.pop('BSC_BANK_INTEGRATION_CONFIG', None)
        verify_signing_key(key, env)
        # Reserve only after validating the existing signing inputs. Never move tags.
        api('git/refs', 'POST', {'ref': 'refs/tags/' + tag, 'sha': sha})
        release = api('releases', 'POST', {'tag_name': tag, 'target_commitish': sha, 'name': tag + ' (verification pending)',
            'body': 'Private candidate archive. Promotion is blocked until release-manifest.json and upgrade reports exist.', 'draft': True, 'prerelease': True})
        private_archive(release)
        folder.mkdir(parents=True, exist_ok=True)
        # No setup-gradle/cache actions run in this trusted job; task caching is disabled too.
        configured_build(env, expected_config)
        name = f"santa-cruz-modern-{v['versionName']}-{v['versionCode']}-live.apk"
        shutil.copyfile(ROOT / 'app/build/outputs/apk/live/app-live.apk', folder / name)
        identity = verify_apk(folder / name, v, expected_config)
        _, _, signer = updater.tools()
        run([signer, 'sign', '--ks', key, '--ks-key-alias', 'bsc-distribution',
            '--ks-pass', 'env:BSC_DISTRIBUTION_STORE_PASSWORD', '--key-pass', 'env:BSC_DISTRIBUTION_KEY_PASSWORD',
            '--out', folder / 'upgrade-test.apk', ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'], env=env)
    verify_upgrade_test_apk(folder / 'upgrade-test.apk')
    write(folder / 'packaging.json', dict(schema=1, status='passed', sourceSha=sha, candidateSha256=digest(folder / name),
        package=identity.package, version=v, certificates=sorted(identity.certificates),
        nonDebuggable=True, manifestRestrictions=True, configurationCompatible=True, nativeAlignment16k=True))
    shutil.copyfile(ROOT / 'release/notes' / (v['versionName'] + '.md'), folder / 'RELEASE-NOTES.md')
    assets = {n: digest(folder / n) for n in [name, 'upgrade-test.apk', 'RELEASE-NOTES.md', 'packaging.json']}
    lock = dict(schema=1, sourceSha=sha, version=v, package=PACKAGE, certificateSha256=policy()['certificateSha256'],
        apk=name, assets=assets, ciRunId=str(ci_run), buildRunId=os.environ['GITHUB_RUN_ID'])
    write(folder / 'candidate-lock.json', lock)
    private_archive(find_release(tag))
    run(['gh', 'release', 'upload', tag, '--repo', REPO, *(folder / n for n in [*assets, 'candidate-lock.json'])])
    return lock


def validate_evidence(r, baseline, api_level, phase, lock, run_id, *, mode='release'):
    if (r['schema'] != 1 or r['mode'] != mode or r['status'] != 'passed' or r['api'] != api_level
            or r['tokenPhase'] != phase or r['baseline'] != baseline['id'] or r['baselineSha256'] != baseline['sha256']
            or r['candidateSha256'] != lock['assets'][lock['apk']] or r['testApkSha256'] != lock['assets']['upgrade-test.apk']
            or r['workflowRunId'] != run_id or r['uidPreserved'] is not True or r['networkBlocked'] is not True
            or sorted(r['rejections']) != sorted(EXPECTED_REJECTIONS)):
        raise ValueError('Missing, stale or incompatible exact-APK upgrade evidence.')


def evidence(folder, lock, run_id=None, *, release_policy=None):
    reports = []
    for b in (release_policy or policy())['baselines']:
        for api_level in [26, 35, 36]:
            for phase in ['PROOF', 'ACTIVE']:
                name = f"upgrade-{b['id']}-{api_level}-{phase}.json"
                validate_evidence(read(folder / name), b, api_level, phase, lock,
                    run_id or os.environ.get('GITHUB_RUN_ID'))
                reports.append(name)
    return reports


def seal(folder):
    trusted_repository()
    lock = read(folder / 'candidate-lock.json')
    validate_lock(folder, lock, lock['sourceSha'], version())
    reports = evidence(folder, lock)
    assets = {n: digest(folder / n) for n in [*lock['assets'], 'candidate-lock.json', *reports]}
    manifest = dict(schema=1, status='verified', sourceSha=lock['sourceSha'], version=lock['version'], package=PACKAGE,
        apk=lock['apk'], certificates=[policy()['certificateSha256']], assets=assets,
        testedBaselines=policy()['baselines'], workflowRunIds=dict(ci=lock['ciRunId'], build=lock['buildRunId'], verification=os.environ['GITHUB_RUN_ID']))
    write(folder / 'release-manifest.json', manifest)
    # Hash the manifest too; it cannot contain its own hash.
    sums = assets | {'release-manifest.json': digest(folder / 'release-manifest.json')}
    (folder / 'SHA256SUMS').write_text(''.join(f'{value}  {name}\n' for name, value in sorted(sums.items())))
    tag = 'v' + lock['version']['versionName']
    current = find_release(tag)
    private_archive(current)
    names = {a['name'] for a in current['assets']}
    additions = [*reports, 'release-manifest.json', 'SHA256SUMS']
    if names & set(additions):
        # A sealed retry is a byte-for-byte comparison; never overwrite anything.
        with tempfile.TemporaryDirectory(prefix='bsc-seal-retry-') as temp:
            archived = Path(temp)
            download(current, archived)
            for n in additions:
                if n not in names or digest(archived / n) != digest(folder / n):
                    raise ValueError('Partial/conflicting seal. Preserve archived bytes and investigate; never overwrite.')
    else:
        run(['gh', 'release', 'upload', tag, '--repo', REPO, *(folder / n for n in additions)])
    print('Verified private candidate. Promotion manifest SHA-256: ' + digest(folder / 'release-manifest.json'))


def verify_bundle(folder, expected, *, release_policy=None):
    selected_policy = release_policy or policy()
    path = folder / 'release-manifest.json'
    if not re.fullmatch('[0-9a-f]{64}', expected) or digest(path) != expected:
        raise ValueError('Release manifest SHA-256 differs from the explicitly approved value.')
    m = read(path)
    lock = read(folder / 'candidate-lock.json')
    validate_lock(folder, lock, m['sourceSha'], m['version'], release_policy=selected_policy)
    if (m['schema'] != 1 or m['status'] != 'verified' or m['certificates'] != [selected_policy['certificateSha256']]
            or m['testedBaselines'] != selected_policy['baselines'] or m['workflowRunIds']['ci'] != lock['ciRunId']
            or m['workflowRunIds']['build'] != lock['buildRunId'] or m['apk'] != lock['apk'] or m['package'] != PACKAGE):
        raise ValueError('Manifest identity, baseline contract or provenance conflicts.')
    reports = evidence(folder, lock, str(m['workflowRunIds']['verification']), release_policy=selected_policy)
    expected_names = set(lock['assets']) | {'candidate-lock.json', *reports}
    if set(m['assets']) != expected_names:
        raise ValueError('Manifest asset inventory differs from the required evidence.')
    for name, expected_hash in m['assets'].items():
        if Path(name).name != name or digest(folder / name) != expected_hash:
            raise ValueError('Release asset hash differs from the approved manifest.')
    sums = ''.join(f'{value}  {name}\n' for name, value in sorted((m['assets'] | {'release-manifest.json': expected}).items()))
    if (folder / 'SHA256SUMS').read_text() != sums:
        raise ValueError('SHA256SUMS is inconsistent.')
    if {p.name for p in folder.iterdir()} != expected_names | {'release-manifest.json', 'SHA256SUMS'}:
        raise ValueError('Unexpected or missing release assets.')
    return m


def promote(tag, expected, dry_run, stable=False):
    trusted_repository()
    r = find_release(tag)
    private_archive(r)
    with tempfile.TemporaryDirectory(prefix='bsc-promotion-') as temp:
        root = Path(temp)
        folder = root / 'archive'
        download(r, folder)
        if digest(folder / 'release-manifest.json') != expected:
            raise ValueError('Release manifest SHA-256 differs from the explicitly approved value.')
        source = read(folder / 'release-manifest.json')['sourceSha']
        selected, committed_version = source_metadata(source, root / 'source')
        m = verify_bundle(folder, expected, release_policy=selected)
        if tag != 'v' + committed_version['versionName'] or m['version'] != committed_version:
            raise ValueError('Tag and committed release version differ.')
        check_tag(tag, m['sourceSha'])
        successful_run(m['workflowRunIds']['ci'], m['sourceSha'], 'ci.yml')
        successful_run(m['workflowRunIds']['verification'], m['sourceSha'], 'candidate.yml', m['workflowRunIds']['ci'])
        desired = approval_body(source, expected, stable)
        try:
            previous = json.loads(r.get('body') or '')
        except (json.JSONDecodeError, TypeError):
            previous = None
        if isinstance(previous, dict) and previous.get('status') == 'approved-for-website':
            if archive_approval(r, expected, source) is not stable:
                raise ValueError('Existing approval does not match the requested release channel.')
            print('Existing website approval matches the verified bytes; archive remains a private draft.')
        elif dry_run:
            print('Promotion rehearsal passed; draft remains unpublished.')
        else:
            endpoint = 'releases/' + str(r['id'])
            api(endpoint, 'PATCH', {'tag_name': tag, 'draft': True, 'prerelease': not stable,
                'name': tag + ' (approved private archive)', 'body': json.dumps(desired, sort_keys=True)})
            current = api(endpoint)
            if (current.get('id') != r['id'] or current.get('tag_name') != tag
                    or archive_approval(current, expected, source) is not stable):
                raise ValueError('Website approval outcome did not reconcile; inspect the retained draft.')
            check_tag(tag, source)
            print('Approved verified bytes for the website; full archive remains a private draft.')


def main():
    p = argparse.ArgumentParser(description=__doc__)
    sub = p.add_subparsers(dest='command', required=True)
    prepare_p = sub.add_parser('prepare')
    prepare_p.add_argument('--source', required=True)
    prepare_p.add_argument('--ci-run', required=True)
    prepare_p.add_argument('--directory', type=Path, required=True)
    seal_p = sub.add_parser('seal')
    seal_p.add_argument('--directory', type=Path, required=True)
    promote_p = sub.add_parser('promote')
    promote_p.add_argument('--tag', required=True)
    promote_p.add_argument('--manifest-sha256', required=True)
    promote_p.add_argument('--dry-run', action='store_true')
    promote_p.add_argument('--stable', action='store_true', help='Approve the website copy as a stable public release.')
    a = p.parse_args()
    if a.command == 'prepare':
        prepare(a.directory, a.source, a.ci_run)
    elif a.command == 'seal':
        seal(a.directory)
    else:
        promote(a.tag, a.manifest_sha256, a.dry_run, a.stable)


if __name__ == '__main__':
    main()
