#!/bin/sh
set -eu
v="${1:?version}"
dir="build/milestones/v$v"
if [ -f "$dir/SteadyTouch-v$v.apk" ]; then
  echo "Snapshot exists. Keep it intact and use a new milestone for new code." >&2
  exit 1
fi
mkdir -p "$dir"
for run in 1 2; do
  ./gradlew -PsteadyVersion="$v" :engine:test :app:assembleDebug --rerun-tasks > "$dir/run$run.log" 2>&1 || { tail -35 "$dir/run$run.log"; exit 1; }
  python3 - <<'PY'
import xml.etree.ElementTree as et,glob
files=[et.parse(f).getroot() for f in glob.glob("engine/build/test-results/test/*.xml")]
print(sum(int(s.attrib['tests']) for s in files),'tests')
for s in files:
 for l in (s.findtext("system-out") or "").splitlines():
    if "samples=60 " in l: print(l)
PY
  cp engine/build/test-results/test/*WholeSentenceTest.xml "$dir/whole$run.xml"
done
cp app/build/outputs/apk/debug/app-debug.apk "$dir/SteadyTouch-v$v.apk"
shasum -a 256 "$dir/"*.apk
