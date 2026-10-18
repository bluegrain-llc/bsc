#!/bin/bash
# Free unused preinstalled toolchains only on GitHub's disposable hosts.
set -euo pipefail
if [[ ${GITHUB_ACTIONS:-} != true || ${RUNNER_ENVIRONMENT:-} != github-hosted ]]; then
  echo 'Keeping the local Android SDK intact.'
  exit 0
fi
[[ ${ANDROID_HOME:-} == /usr/local/lib/android/sdk ]]
# Android builds use prebuilt native libraries and do not use these toolchains.
sudo rm -rf -- "$ANDROID_HOME/ndk" "$ANDROID_HOME/cmake" /usr/share/dotnet
df -h "$ANDROID_HOME" "$RUNNER_TEMP"
