"""Fictional taps on the dedicated portrait API 35 test emulator only."""
import subprocess
from time import sleep
from watch_lab import report

SERIAL = "emulator-5580"
FOCUS = "dumpsys window | grep mCurrentFocus | grep -q dev.steadytouch/.*MainActivity"
def adb(*args):
    return subprocess.check_output(["adb", "-s", SERIAL, *args], text=True, timeout=20)

def play(*events):
    adb("shell", "; ".join(FOCUS + " || exit 1; input " + event for event in events))
    sleep(.35)

def check(submitted, contacts):
    counts = report(SERIAL)
    assert counts and counts["ready"] == "true", "Lab unavailable"
    assert int(counts["submitted"]) == submitted and int(counts["contacts"]) == contacts, counts
    assert sum(int(counts[k]) for k in ("extra","wrong","missing")) == int(counts["v3"])
    assert sum(int(counts[k]) for k in ("aExtra","aWrong","aMissing")) == int(counts["adaptive"])
    assert sum(int(counts[k]) for k in ("aimExtra","aimWrong","aimMissing")) == int(counts["aim"])
    return counts

def run():
    if adb("emu","avd","name").splitlines()[0] != "SteadyTouch_API35" or \
            adb("shell","wm size").strip() != "Physical size: 1080x2400":
        raise RuntimeError("Unexpected AVD or screen")
    adb("shell","am start -S -W -n dev.steadytouch/.MainActivity")
    sleep(1)
    play("swipe 480 1780 480 900 400")
    for label in ("Developer tools","Engine Lab"):
        import re
        raw=adb("exec-out","uiautomator","dump","/dev/tty")
        bounds=re.search('text="'+label+r'"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',raw)
        assert bounds,label
        l,t,r,b=map(int,bounds.groups())
        play(f"tap {(l+r)//2} {(t+b)//2}")
    sleep(.8)
    check(0,0)
    play("tap 270 1820","tap 270 1820","swipe 980 1358 105 1358 300")
    check(0,2)
    play("tap 1000 2118")
    check(0,1)
    play("tap 200 1680")
    check(0,0)
    keys = {" ": "tap 600 2260"}
    for row,x,y in [("qwertyuiop",54,1820),("asdfghjkl",108,1970),("zxcvbnm",216,2118)]:
        keys.update({k:f"tap {x+i*108} {y}" for i,k in enumerate(row)})
    for i,sample in enumerate(["meet me","coffee","kal milte hai","vxnp","mnmn","nezt ezzam"]):
        commands = [keys[k] for k in sample]
        if i == 0:
            commands[:1] = ["tap 822 2118","tap 799 2118","tap 818 2118"]
        play(*commands)
        check(i,len(commands))
        play("tap 740 1680")
        counts = check(i+1,0)
        print(counts,flush=True)
        assert counts["raw"] == ("5" if i==5 else "2") and counts["undo"] == "0"
    assert counts["characters"] == "43"
    play("tap 164 244")
    assert report(SERIAL) is None

if __name__ == "__main__":
    run()
