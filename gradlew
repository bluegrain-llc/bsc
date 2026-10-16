#!/bin/sh
# Gradle wrapper with a compatible JDK selected for the Android build.
set -eu
SANTACRUZ_PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
. "$SANTACRUZ_PROJECT_DIR/scripts/android-env.sh"
# Splitting JAVA_OPTS/GRADLE_OPTS matches the standard Gradle wrapper contract.
exec "$JAVA_HOME/bin/java" ${JAVA_OPTS:-} ${GRADLE_OPTS:-} \
    -Dorg.gradle.appname=gradlew \
    -classpath "$SANTACRUZ_PROJECT_DIR/gradle/wrapper/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"
