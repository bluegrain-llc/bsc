#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
# Ordinary CI deliberately refuses configured builds.
[[ -z ${BSC_BANK_INTEGRATION_CONFIG:-} && -z ${BSC_SIDELOAD_INTEGRATION_CONFIG:-} && -z ${BSC_DISTRIBUTION_KEYSTORE:-} ]]
python3 scripts/check-feature-specs.py "$@" --report artifacts/ci/feature-specs.json
python3 -m unittest discover -s scripts/tests
python3 scripts/check-translations.py
python3 scripts/ci/check-version.py "$@"
python3 scripts/ci/gradle.py --console=plain :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintRelease :app:assembleRelease :app:bundleRelease
python3 scripts/check-play-release.py
