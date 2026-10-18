#!/bin/sh
# Legacy entry point: owner installation always consumes a verified release.
set -eu
SANTACRUZ_PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
. "$SANTACRUZ_PROJECT_DIR/scripts/android-env.sh"
exec python3 "$SANTACRUZ_PROJECT_DIR/scripts/update-app.py" "$@"
