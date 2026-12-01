#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
# Ordinary CI deliberately refuses configured builds.
[[ -z ${BSC_BANK_INTEGRATION_CONFIG:-} && -z ${BSC_SIDELOAD_INTEGRATION_CONFIG:-} && -z ${BSC_DISTRIBUTION_KEYSTORE:-} ]]
# Hosted CI assembles these in its independent build-tests job. Local checks
# retain debug APK assembly unless this explicit leading option is supplied.
debug_tasks=(:app:assembleDebug :app:assembleDebugAndroidTest)
static_checks=true
while [[ $# -gt 0 ]]; do
  case "$1" in
    --skip-debug-assembly) debug_tasks=(); shift ;;
    --skip-static-checks) static_checks=false; shift ;;
    *) break ;;
  esac
done
if [[ "$static_checks" == true ]]; then
  bash scripts/ci/static-checks.sh "$@"
fi
python3 scripts/ci/gradle.py --console=plain "${debug_tasks[@]}" :app:testDebugUnitTest :app:lintRelease :app:assembleRelease :app:bundleRelease
python3 scripts/check-play-release.py
