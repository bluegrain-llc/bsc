#!/usr/bin/env python3
"""Publish an allowlisted copy of an immutable verified release to the APK website."""
import argparse
import json
import os
from pathlib import Path
import re
import shutil
import sys
import tempfile

from common import ROOT, PACKAGE, digest, read, run, write
import release

LANGUAGES = ('es', 'en', 'de', 'fr', 'ru', 'uk', 'pt')


def source_metadata(source, directory):
    return release.source_metadata(source, directory)


def export_privacy(source, directory):
    for language in LANGUAGES:
        values = 'values' if language == 'es' else 'values-' + language
        name = 'app/src/main/res/' + values + '/publishing.xml'
        target = directory / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(run(['git', 'show', source + ':' + name], cwd=ROOT))
    # Run the reviewed exporter against the released strings in an isolated tree.
    exporter = directory / 'scripts/export-privacy-policy.py'
    exporter.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(ROOT / 'scripts/export-privacy-policy.py', exporter)
    run([sys.executable, exporter], cwd=directory)
    return directory / 'publishing/privacy'


def public_payload(private, destination, manifest):
    """Never copy private instrumentation, upgrade reports or signing inputs."""
    apk = manifest['apk']
    if Path(apk).name != apk or not re.fullmatch(r'[A-Za-z0-9_.-]+\.apk', apk):
        raise ValueError('Unsafe public APK filename.')
    destination.mkdir(parents=True)
    assets = {}
    for name in (apk, 'RELEASE-NOTES.md'):
        shutil.copyfile(private / name, destination / name)
        assets[name] = digest(destination / name)
        if assets[name] != manifest['assets'][name]:
            raise ValueError('Public copy differs from the verified private release bytes.')
    public = dict(schema=1, status='verified', distribution='website', sourceSha=manifest['sourceSha'],
        version=manifest['version'], package=PACKAGE, apk=apk, certificates=manifest['certificates'],
        tag='v' + manifest['version']['versionName'], assets=assets)
    write(destination / 'release-manifest.json', public)
    manifest_hash = digest(destination / 'release-manifest.json')
    sums = assets | {'release-manifest.json': manifest_hash}
    (destination / 'SHA256SUMS').write_text(''.join(f'{value}  {name}\n' for name, value in sorted(sums.items())))
    if {p.name for p in destination.iterdir()} != {apk, 'RELEASE-NOTES.md', 'release-manifest.json', 'SHA256SUMS'}:
        raise ValueError('Public release payload contains an unexpected file.')
    return manifest_hash


def website_environment():
    # Public source tools receive only the same-repository publishing credential.
    env = {k: v for k, v in os.environ.items()
        if not k.startswith('BSC_') and k not in ('GH_TOKEN', 'GITHUB_TOKEN', 'GH_WEBSITE_TOKEN')}
    token = os.environ.get('GH_TOKEN')
    if os.environ.get('GITHUB_ACTIONS') == 'true' and not token:
        raise ValueError('The workflow requires its same-repository GH_TOKEN publishing credential.')
    if token:
        env['GH_TOKEN'] = token
    env['GITHUB_REPOSITORY'] = release.REPO
    return env


def check_website(checkout, configuration, env):
    origin = run(['git', 'remote', 'get-url', 'origin'], cwd=checkout, env=env).strip().removesuffix('.git')
    if origin not in ('git@github.com:' + configuration['repository'], 'https://github.com/' + configuration['repository']):
        raise ValueError('Website checkout does not belong to the configured public repository.')
    if run(['git', 'status', '--porcelain'], cwd=checkout, env=env).strip():
        raise ValueError('Use a clean website checkout; preserve existing edits.')
    head = run(['git', 'rev-parse', 'HEAD'], cwd=checkout, env=env).strip()
    remote = run(['git', 'ls-remote', 'origin', 'refs/heads/' + configuration['branch']], cwd=checkout, env=env).split()
    if len(remote) != 2 or remote[0] != head:
        raise ValueError('Website checkout must match the current published main before preparing a handoff.')


def publish(tag, expected, *, dry_run=False, channel=None):
    checkout = ROOT
    configuration = read(ROOT / 'release/website.json')
    if configuration != {'schema': 1, 'repository': release.REPO, 'branch': 'main',
            'url': 'https://bsc.apps.bluegrain.org/'}:
        raise ValueError('Website destination differs from the reviewed release configuration.')
    if not re.fullmatch(r'v\d+\.\d+\.\d+', tag) or not re.fullmatch('[0-9a-f]{64}', expected):
        raise ValueError('Supply the immutable release tag and approved private manifest SHA-256.')
    env = website_environment()
    check_website(checkout, configuration, env)
    release.trusted_repository()
    record = release.find_release(tag)
    release.private_archive(record)
    if channel not in (None, 'stable', 'preview'):
        raise ValueError('Select the stable or preview public release channel.')
    with tempfile.TemporaryDirectory(prefix='bsc-website-release-') as temp:
        directory = Path(temp)
        directory.chmod(0o700)
        private = directory / 'private'
        release.download(record, private)
        if digest(private / 'release-manifest.json') != expected:
            raise ValueError('Private release manifest differs from the approved SHA-256.')
        source = read(private / 'release-manifest.json')['sourceSha']
        metadata = directory / 'source'
        selected, committed_version = source_metadata(source, metadata)
        manifest = release.verify_bundle(private, expected, release_policy=selected)
        if manifest['version'] != committed_version or tag != 'v' + committed_version['versionName']:
            raise ValueError('Published APK version does not match its committed source and tag.')
        release.check_tag(tag, source)
        release.successful_run(manifest['workflowRunIds']['ci'], source, 'ci.yml')
        release.successful_run(manifest['workflowRunIds']['verification'], source, 'candidate.yml', manifest['workflowRunIds']['ci'])
        if dry_run:
            # A promotion rehearsal deliberately does not write an approval.
            stable = channel == 'stable' if channel is not None else not record['prerelease']
        else:
            stable = release.archive_approval(record, expected, source)
            if channel is not None and stable != (channel == 'stable'):
                raise ValueError('Requested public channel differs from the approved private archive.')
        payload = directory / 'public'
        public_hash = public_payload(private, payload, manifest)
        privacy = export_privacy(source, metadata)
        run([sys.executable, checkout / 'scripts/import-release.py', '--directory', payload,
            '--manifest-sha256', public_hash, '--privacy-directory', privacy], cwd=checkout, env=env)
        run([sys.executable, checkout / 'scripts/build.py'], cwd=checkout, env=env)
        run([sys.executable, checkout / 'scripts/check.py'], cwd=checkout, env=env)
        changed = run(['git', 'status', '--porcelain'], cwd=checkout, env=env).strip()
        if changed:
            # Only the importer, deterministic generator and released privacy pages write these paths.
            run(['git', 'add', '--', 'src/release.json', 'src/downloads.json', 'docs', 'RELEASE-NOTES.md'], cwd=checkout, env=env)
            run(['git', '-c', 'user.name=github-actions[bot]', '-c',
                'user.email=41898282+github-actions[bot]@users.noreply.github.com', 'commit', '--no-gpg-sign',
                '-m', 'Publish signed Santa Cruz Modern ' + committed_version['versionName']], cwd=checkout, env=env)
        command = [sys.executable, checkout / 'scripts/publish.py', '--apk-directory', payload]
        if dry_run:
            command.append('--dry-run')
        if stable:
            command.append('--stable')
        output = run(command, cwd=checkout, env=env, timeout=1800)
        print(output.strip())
        print(('Rehearsed' if dry_run else 'Published') + ' verified signed APK to ' + configuration['url'])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tag', required=True)
    parser.add_argument('--manifest-sha256', required=True)
    parser.add_argument('--dry-run', action='store_true')
    parser.add_argument('--channel', choices=('stable', 'preview'), help='Require this public release channel; otherwise derive it from the archive approval.')
    args = parser.parse_args()
    publish(args.tag, args.manifest_sha256, dry_run=args.dry_run, channel=args.channel)


if __name__ == '__main__':
    main()
