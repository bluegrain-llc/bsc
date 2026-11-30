#!/bin/sh
# Source from project scripts to use Android SDK and a supported JDK.
SANTACRUZ_TOOLS_DIR=${SANTACRUZ_TOOLS_DIR:-"$HOME/.local/share/santacruz-tools"}
SANTACRUZ_JDK_FOUND=
for SANTACRUZ_JDK_CANDIDATE in "${JAVA_HOME:-}" \
    /usr/lib/jvm/java-17-openjdk-amd64 /usr/lib/jvm/java-21-openjdk-amd64 \
    /usr/lib/jvm/java-17-openjdk /usr/lib/jvm/java-21-openjdk \
    "$SANTACRUZ_TOOLS_DIR/jdk-17"; do
    if [ -n "$SANTACRUZ_JDK_CANDIDATE" ] && [ -x "$SANTACRUZ_JDK_CANDIDATE/bin/java" ]; then
        SANTACRUZ_JDK_VERSION=$("$SANTACRUZ_JDK_CANDIDATE/bin/java" -version 2>&1 | sed -n '/^\(openjdk\|java\) version /p')
        case "$SANTACRUZ_JDK_VERSION" in
            *'"17.'*|*'"21.'*)
                JAVA_HOME=$SANTACRUZ_JDK_CANDIDATE
                SANTACRUZ_JDK_FOUND=1
                break
                ;;
        esac
    fi
done
if [ -z "$SANTACRUZ_JDK_FOUND" ]; then
    printf '%s\n' 'JDK 17 or 21 required. Set JAVA_HOME to a compatible JDK.' >&2
    exit 1
fi
ANDROID_HOME=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-"$SANTACRUZ_TOOLS_DIR/android-sdk"}}
ANDROID_SDK_ROOT=$ANDROID_HOME
ANDROID_AVD_HOME=${ANDROID_AVD_HOME:-"$SANTACRUZ_TOOLS_DIR/avd"}
export JAVA_HOME ANDROID_HOME ANDROID_SDK_ROOT ANDROID_AVD_HOME SANTACRUZ_TOOLS_DIR
PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$PATH"
export PATH
