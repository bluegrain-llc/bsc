#!/bin/sh
# Legacy offline test entry point; explicit emulator selection is mandatory.
set -eu
SANTACRUZ_PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
. "$SANTACRUZ_PROJECT_DIR/scripts/android-env.sh"
cd "$SANTACRUZ_PROJECT_DIR"
exec python3 scripts/ci/offline.py "$@"
