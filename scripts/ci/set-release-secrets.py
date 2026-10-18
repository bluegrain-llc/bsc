#!/usr/bin/env python3
"""Install the existing distribution inputs as private repository Actions secrets (explicit setup)."""
import argparse
import base64
import json
from pathlib import Path
from common import run
from release import REPO, private_repository

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--environment', type=Path, required=True)
a = p.parse_args()
private_repository()
config = json.loads(a.environment.read_text())
values = {
    'BSC_DISTRIBUTION_KEYSTORE_BASE64': base64.b64encode(Path(config['BSC_DISTRIBUTION_KEYSTORE']).read_bytes()).decode(),
    'BSC_DISTRIBUTION_STORE_PASSWORD': config['BSC_DISTRIBUTION_STORE_PASSWORD'],
    'BSC_DISTRIBUTION_KEY_PASSWORD': config['BSC_DISTRIBUTION_KEY_PASSWORD'],
    'BSC_SIDELOAD_INTEGRATION_JSON': Path(config['BSC_SIDELOAD_INTEGRATION_CONFIG']).read_text(),
}
# Values travel over stdin, never command arguments or logs. Existing identity is retained.
for name, value in values.items():
    run(['gh', 'secret', 'set', name, '--repo', REPO], input=value)
print('Distribution key and integration secrets configured; values omitted. Play upload secrets are independent.')
