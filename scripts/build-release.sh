#!/bin/sh
# Build a Play bundle using an owner-provided upload key, or an explicit unsigned review build.
set -eu
SANTACRUZ_PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$SANTACRUZ_PROJECT_DIR"
if [ "${1:-}" = --unsigned ]; then
    shift
    export BSC_UNSIGNED_RELEASE=1
else
    unset BSC_UNSIGNED_RELEASE
    : "${BSC_UPLOAD_KEYSTORE:?Set the path to your upload keystore, or use --unsigned for local review}"
    : "${BSC_UPLOAD_STORE_PASSWORD:?Set the upload keystore password}"
    : "${BSC_UPLOAD_KEY_ALIAS:?Set the upload key alias}"
    : "${BSC_UPLOAD_KEY_PASSWORD:?Set the upload key password}"
    [ -f "$BSC_UPLOAD_KEYSTORE" ] || { printf '%s\n' 'Upload keystore not found.' >&2; exit 1; }
fi
./gradlew --console=plain :app:bundleRelease :app:assembleRelease :app:lintRelease "$@"
python3 scripts/check-play-release.py
