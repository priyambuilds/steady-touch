"""Read only the foreground debug lab's aggregate counters for up to ten minutes."""
import argparse
import re
import subprocess
import time

FIELDS = "submitted contacts ready characters raw v2 v3 extra missing wrong undo adaptive aExtra aMissing aWrong noDouble noCenter noFallback burstOnly agreementOnly aim aimExtra aimMissing aimWrong".split()
PATTERN = re.compile("lab " + " ".join(
    key + ("=(true|false)" if key == "ready" else r"=([0-9]+)") for key in FIELDS
))

def report(serial):
    result = subprocess.run(["adb", "-s", serial, "shell",
        "dumpsys activity dev.steadytouch/.MainActivity | grep 'lab submitted='"],
        text=True, capture_output=True, timeout=10)
    match = PATTERN.fullmatch(result.stdout.strip())
    if match and result.returncode == 0:
        return dict(zip(FIELDS, match.groups()))

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    serial = parser.parse_args().serial
    end = time.monotonic() + 600
    previous = None
    print("Waiting for Engine Lab", flush=True)
    while time.monotonic() < end:
        counts = report(serial)
        if counts is None and previous:
            break
        if counts and counts != previous:
            print(" ".join(f"{k}={v}" for k, v in counts.items()), flush=True)
            previous = counts
            if counts["submitted"] == "6" or counts["ready"] == "false":
                break
        time.sleep(2)
