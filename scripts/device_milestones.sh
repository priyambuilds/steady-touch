#!/bin/sh
# Only use on an authorized, idle phone. Leaves settings and saved profiles alone.
set -eu
s=${1:?device}
shift
for v in "$@"; do
  apk="build/milestones/v$v/SteadyTouch-v$v.apk"
  echo "V$v"
  adb -s "$s" install -r "$apk"
  sleep 1
  adb -s "$s" shell am start -W -n dev.steadytouch/.MainActivity >/dev/null
  sleep 1
  adb -s "$s" shell 'sha256sum $(pm path dev.steadytouch|cut -d: -f2)' | grep "$(shasum -a 256 "$apk"|cut -d' ' -f1)"
  (cd scripts; python3 -B -u - "$s" "$v" <<'PY'
import sys
from v6_check import test, pad_state
v=int(sys.argv[2])
for rapid in (True,False):
    raw,goal={7:("coffee","coffee"),8:("mnmn","mnmn"),9:("wwprrld","world"),
        10:("the worl is here. open the atlas","the world is here. open the atlas"),
        11:("hheelllooo","hello"),12:("oowwrld","world")}[v]
    if not test(raw,goal,rapid): raise SystemExit(f"V{v} practice mismatch")
    assert pad_state()==("—","—")
PY
  )
  adb -s "$s" shell 'dumpsys activity dev.steadytouch/.MainActivity|grep -E "practice contacts=|spelling live=|decoder samples="'
done
