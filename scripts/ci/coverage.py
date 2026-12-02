"""Run extended coverage for explicit checks and main sources needing a candidate."""
import os
from eligible import candidate_needed
from changes import selection


def extended(event, requested, source):
    if requested not in ('true', 'false', ''):
        raise ValueError('Malformed extended-coverage request.')
    if event in ('schedule', 'workflow_dispatch') or requested == 'true':
        return True
    return event == 'push' and candidate_needed(source)


if __name__ == '__main__':
    value = extended(os.environ['CI_EVENT'], os.environ.get('EXTENDED_REQUEST', ''), os.environ['SOURCE_SHA'])
    selected = selection(os.environ['CI_EVENT'], value, os.environ.get('BASE_SHA', ''), os.environ['SOURCE_SHA'])
    with open(os.environ['GITHUB_OUTPUT'], 'a') as output:
        output.write('extended=' + str(value).lower() + '\n')
        for name, required in selected.items():
            output.write(name + '=' + str(required).lower() + '\n')
    print('Extended compatibility matrix.' if value else 'Standard API 35 matrix.')
