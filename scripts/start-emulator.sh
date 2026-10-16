#!/bin/sh
set -eu
SANTACRUZ_PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
. "$SANTACRUZ_PROJECT_DIR/scripts/android-env.sh"
if [ ! -f "$ANDROID_AVD_HOME/santacruz-api35.ini" ]; then
    printf '%s\n' 'Run ./scripts/setup-android.sh --emulator first.' >&2
    exit 1
fi
mkdir -p "$SANTACRUZ_TOOLS_DIR/logs"
exec "$ANDROID_HOME/emulator/emulator" -avd santacruz-api35 \
    -no-window -no-audio -no-snapshot -gpu swiftshader \
    -memory 2048 -cores 2 -port 5554 -netdelay none -netspeed full "$@"
