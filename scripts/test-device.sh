#!/bin/sh
set -eu
SANTACRUZ_PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$SANTACRUZ_PROJECT_DIR"
exec ./gradlew --console=plain :app:testDebugUnitTest :app:connectedDebugAndroidTest "$@"
