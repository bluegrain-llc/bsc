#!/usr/bin/env python3
"""Decide whether this committed version needs a candidate; ordinary app commits do not."""
import json
import os
import re
import subprocess
from common import version
from release import REPO, pages, trusted_repository, private_archive

def tag_ref(tag):
    # Read-only Actions tokens can read refs but cannot see private draft releases.
    result = subprocess.run(['gh', 'api', '--include', 'repos/' + REPO + '/git/ref/tags/' + tag],
                            capture_output=True, text=True, timeout=60)
    headers, separator, body = result.stdout.replace('\r\n', '\n').partition('\n\n')
    status = re.match(r'HTTP/\S+ (\d{3})\b', headers)
    if result.returncode and status and status[1] == '404':
        return None
    if result.returncode or not status or status[1] != '200' or not separator:
        raise RuntimeError('Cannot verify the committed version tag; API output withheld.')
    ref = json.loads(body)
    obj = ref.get('object', {})
    if obj.get('type') not in ('commit', 'tag') or not re.fullmatch('[0-9a-f]{40}', obj.get('sha', '')):
        raise ValueError('Invalid version tag reference.')
    return ref


def candidate_needed(source):
    trusted_repository()
    v = version()
    releases = pages('releases?per_page=100')
    existing = next((r for r in releases if r['tag_name'] == 'v' + v['versionName']), None)
    if existing:
        private_archive(existing)
    ref = tag_ref('v' + v['versionName'])
    if ref is None:
        if existing:
            raise ValueError('Existing release has no immutable version tag.')
        return True
    return ref['object']['type'] == 'commit' and ref['object']['sha'] == source


if __name__ == '__main__':
    needed = candidate_needed(os.environ['SOURCE_SHA'])
    with open(os.environ['GITHUB_OUTPUT'], 'a') as output:
        output.write('needed=' + str(needed).lower() + '\n')
    print('Candidate required for this source/version.' if needed else 'Version already reserved by another source; prepare a version-and-changelog PR for a new candidate.')
