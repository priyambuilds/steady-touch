#!/bin/bash
# Sideloadable prototype. Never use this development certificate for production.
set -euo pipefail
cd "$(dirname "$0")/.."
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
out=dist/SteadyTouch/Submission
mkdir -p "$out"
./gradlew :engine:test :app:testReleaseUnitTest :app:assembleRelease :app:lintRelease
apk="$out/SteadyTouch-40.1.apk"
"$tools/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-key-alias androiddebugkey --ks-pass pass:android --v4-signing-enabled false --out "$apk" app/build/outputs/apk/release/app-release-unsigned.apk
STEADY_APK="$apk" scripts/check-package.sh 41
dump=$("$tools/aapt" dump badging "$apk")
if grep -q application-debuggable <<<"$dump"; then exit 1; fi
grep -E "^native-code:|^sdkVersion:|^targetSdkVersion:" <<<"$dump"
shasum -a 256 "$apk"
