#!/usr/bin/env python3
"""Decide whether this committed version needs a candidate; ordinary app commits do not."""
import os
from common import version
from release import api, pages, trusted_repository, private_archive

trusted_repository()
v = version()
releases = pages('releases?per_page=100')
existing = next((r for r in releases if r['tag_name'] == 'v' + v['versionName']), None)
source = os.environ['SOURCE_SHA']
if existing:
    private_archive(existing)
    ref = api('git/ref/tags/' + existing['tag_name'])
    needed = ref['object']['type'] == 'commit' and ref['object']['sha'] == source
else:
    needed = True
with open(os.environ['GITHUB_OUTPUT'], 'a') as output:
    output.write('needed=' + str(needed).lower() + '\n')
print('Candidate required for this source/version.' if needed else 'Version already reserved by another source; prepare a version-and-changelog PR for a new candidate.')
