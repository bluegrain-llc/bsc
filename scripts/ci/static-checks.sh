#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
[[ -z ${BSC_BANK_INTEGRATION_CONFIG:-} && -z ${BSC_SIDELOAD_INTEGRATION_CONFIG:-} && -z ${BSC_DISTRIBUTION_KEYSTORE:-} ]]
python3 scripts/check-feature-specs.py "$@" --report artifacts/ci/feature-specs.json
workers=$(python3 scripts/ci/python_workers.py --allow-serial)
python3 -m pytest scripts/tests --quiet --numprocesses "$workers"
python3 scripts/check-translations.py
python3 scripts/ci/check-version.py "$@"
