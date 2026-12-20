#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
apk="${STEADY_APK:-dist/SteadyTouch/SteadyTouch-V${1:-41}.apk}"
"$tools/apksigner" verify "$apk"
"$tools/zipalign" -c -P 16 4 "$apk"
permissions=$("$tools/aapt" dump permissions "$apk")
echo "$permissions"
test "$(echo "$permissions" | grep uses-permission | grep -v "android.permission.RECORD_AUDIO" || true)" = ""
"$tools/aapt" dump badging "$apk" | grep "^package: name='dev.steadytouch' versionCode='${1:-41}'"
if [[ ${1:-41} -ge 33 ]]; then
    test "$(unzip -p "$apk" flow33.bin | shasum -a 256 | cut -d' ' -f1)" = d28287bb8f3cde8d37c92807c177117383465129b79f8032bf72eb3303f0d9a6
fi
