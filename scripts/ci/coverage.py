"""Run extended coverage for explicit checks and main sources needing a candidate."""
import os
from eligible import candidate_needed


def extended(event, requested, source):
    if requested not in ('true', 'false', ''):
        raise ValueError('Malformed extended-coverage request.')
    if event in ('schedule', 'workflow_dispatch') or requested == 'true':
        return True
    return event == 'push' and candidate_needed(source)


if __name__ == '__main__':
    value = extended(os.environ['CI_EVENT'], os.environ.get('EXTENDED_REQUEST', ''), os.environ['SOURCE_SHA'])
    with open(os.environ['GITHUB_OUTPUT'], 'a') as output:
        output.write('extended=' + str(value).lower() + '\n')
    print('Extended compatibility matrix.' if value else 'Standard API 35 matrix.')
