#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
[[ ${1:-} =~ ^(14|15|16|17|18|19|20|21|22|23|24|25|26|27|28|29|30|31|32|33|34|35|36|37|38|39|40|41)$ ]] || exit 2
mkdir -p dist/SteadyTouch
./gradlew -PsteadyVersion="$1" :engine:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --rerun-tasks --console=plain
cp app/build/outputs/apk/debug/app-debug.apk "dist/SteadyTouch/SteadyTouch-V$1.apk"
shasum -a 256 "dist/SteadyTouch/SteadyTouch-V$1.apk"
