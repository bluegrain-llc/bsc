#!/usr/bin/env python3
"""Require every expected fictional upgrade report from the current CI run."""
import argparse
import os
from pathlib import Path
from common import EXPECTED_REJECTIONS, policy, read
from fixture_selection import scenarios, sources, partition


def verify(folder, inventory, baselines, apis, count, run_id):
    if sorted(sources(baselines)) != inventory['sources']:
        raise ValueError('Fixture inventory does not match the current baseline sources.')
    expected_reports = set()
    expected_selections = set()
    for api in apis:
        cases = scenarios(baselines, api)
        for index in range(count):
            selected = partition(cases, index, count)
            matches = [p for p in folder.rglob('selection.json')
                       if read(p) == dict(api=api, index=index, count=count, scenarios=selected)]
            if len(matches) != 1:
                raise ValueError('Missing, duplicate or incorrect fixture shard selection.')
            selection = matches[0]
            expected_selections.add(selection)
            for case in selected:
                path = selection.parent / f"fixture-{case['baseline']}-{api}-{case['phase']}.json"
                report = read(path)
                if (report['schema'] != 1 or report['mode'] != 'fixture' or report['status'] != 'passed'
                        or report['api'] != api or report['baseline'] != case['baseline']
                        or report['tokenPhase'] != case['phase']
                        or report['baselineSha256'] != inventory['baselineSha256BySource'][case['source']]
                        or report['candidateSha256'] != inventory['candidateSha256']
                        or report['testApkSha256'] != inventory['testApkSha256']
                        or report['workflowRunId'] != run_id
                        or report['uidPreserved'] is not True or report['networkBlocked'] is not True
                        or sorted(report['rejections']) != sorted(EXPECTED_REJECTIONS)):
                    raise ValueError('Missing, stale or incompatible fixture upgrade evidence.')
                expected_reports.add(path)
    if (set(folder.rglob('fixture-*.json')) != expected_reports
            or set(folder.rglob('selection.json')) != expected_selections):
        raise ValueError('Unexpected or duplicate fixture upgrade evidence.')
    return len(expected_reports)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--reports', type=Path, required=True)
    parser.add_argument('--inventory', type=Path, required=True)
    parser.add_argument('--apis', type=int, nargs='+', required=True)
    parser.add_argument('--shard-count', type=int, required=True)
    args = parser.parse_args()
    total = verify(args.reports, read(args.inventory), policy()['baselines'], args.apis,
                   args.shard_count, os.environ['GITHUB_RUN_ID'])
    print(f'Verified {total} fictional upgrade scenarios from this run.')


if __name__ == '__main__':
    main()
