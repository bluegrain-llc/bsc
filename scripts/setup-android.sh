#!/bin/sh
# Install a local, pinned Android SDK. Pass --emulator for the QA device.
set -eu
SANTACRUZ_PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
. "$SANTACRUZ_PROJECT_DIR/scripts/android-env.sh"
mkdir -p "$SANTACRUZ_TOOLS_DIR/downloads" "$ANDROID_HOME" "$ANDROID_AVD_HOME"

if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
    SANTACRUZ_SDK_ZIP="$SANTACRUZ_TOOLS_DIR/downloads/commandlinetools-linux-11076708_latest.zip"
    if ! printf '%s  %s\n' d313adb7aedccf6cf0cfca51ec180f0059f5f8f8 "$SANTACRUZ_SDK_ZIP" | sha1sum -c - >/dev/null 2>&1; then
        curl --fail --location --retry 3 --continue-at - \
            https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip \
            -o "$SANTACRUZ_SDK_ZIP.partial"
        printf '%s  %s\n' d313adb7aedccf6cf0cfca51ec180f0059f5f8f8 "$SANTACRUZ_SDK_ZIP.partial" | sha1sum -c -
        mv "$SANTACRUZ_SDK_ZIP.partial" "$SANTACRUZ_SDK_ZIP"
    fi
    # SHA-1 published in Google's SDK repository2-1.xml for cmdline-tools;12.0.
    printf '%s  %s\n' d313adb7aedccf6cf0cfca51ec180f0059f5f8f8 "$SANTACRUZ_SDK_ZIP" | sha1sum -c -
    SANTACRUZ_SDK_EXTRACT=$(mktemp -d "$SANTACRUZ_TOOLS_DIR/sdk-extract.XXXXXX")
    unzip -q "$SANTACRUZ_SDK_ZIP" -d "$SANTACRUZ_SDK_EXTRACT"
    mkdir -p "$ANDROID_HOME/cmdline-tools"
    mv "$SANTACRUZ_SDK_EXTRACT/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
    rmdir "$SANTACRUZ_SDK_EXTRACT"
fi

# Android SDK licenses are accepted for this local development toolchain.
yes | sdkmanager --sdk_root="$ANDROID_HOME" --licenses >/dev/null
sdkmanager --sdk_root="$ANDROID_HOME" \
    'platform-tools' 'platforms;android-36' 'build-tools;36.0.0' 'build-tools;35.0.0' 'build-tools;34.0.0'
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > "$SANTACRUZ_PROJECT_DIR/local.properties"

if [ "${1:-}" = --emulator ]; then
    sdkmanager --sdk_root="$ANDROID_HOME" 'emulator' 'system-images;android-35;default;x86_64'
    if [ ! -f "$ANDROID_AVD_HOME/santacruz-api35.ini" ]; then
        printf 'no\n' | avdmanager create avd --name santacruz-api35 \
            --package 'system-images;android-35;default;x86_64' --device pixel_6
    fi
fi

printf '\nJDK: %s\nSDK: %s\n' "$JAVA_HOME" "$ANDROID_HOME"
printf '%s\n' 'Run ./scripts/build-debug.sh to build the APK.'
