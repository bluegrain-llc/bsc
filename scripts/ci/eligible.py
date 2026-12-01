#!/usr/bin/env python3
"""Decide whether this committed version needs a candidate; ordinary app commits do not."""
import os
from common import version
from release import api, pages, trusted_repository, private_archive

def candidate_needed(source):
    trusted_repository()
    v = version()
    releases = pages('releases?per_page=100')
    existing = next((r for r in releases if r['tag_name'] == 'v' + v['versionName']), None)
    if not existing:
        return True
    private_archive(existing)
    ref = api('git/ref/tags/' + existing['tag_name'])
    return ref['object']['type'] == 'commit' and ref['object']['sha'] == source


if __name__ == '__main__':
    needed = candidate_needed(os.environ['SOURCE_SHA'])
    with open(os.environ['GITHUB_OUTPUT'], 'a') as output:
        output.write('needed=' + str(needed).lower() + '\n')
    print('Candidate required for this source/version.' if needed else 'Version already reserved by another source; prepare a version-and-changelog PR for a new candidate.')
