#!/bin/sh
set -eu
SANTACRUZ_PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
. "$SANTACRUZ_PROJECT_DIR/scripts/android-env.sh"
cd "$SANTACRUZ_PROJECT_DIR"
./gradlew --console=plain assembleDebug
adb "$@" install -r app/build/outputs/apk/debug/app-debug.apk
adb "$@" shell am start -n com.santacruz.modern/.MainActivity
