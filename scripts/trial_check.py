"""Run in a fresh foreground SteadyTouch test. Never taps Save or changes settings."""
import re
import sys
import subprocess
from time import sleep
from xml.etree import ElementTree as ET

device=sys.argv[1]
def adb(*args):
    return subprocess.check_output(["adb","-s",device,*args],text=True,timeout=25)

guard="dumpsys window | grep mCurrentFocus | grep -q dev.steadytouch/.*MainActivity"
def require_app():
    assert adb("shell",guard+" && echo ready").strip()=="ready","Unlock and open SteadyTouch"

def screen():
    require_app()
    raw=adb("exec-out","uiautomator","dump","/dev/tty")
    tree=ET.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>")+12])
    controls={}
    for n in tree.iter():
        if n.get("package")!="dev.steadytouch": continue
        l,t,r,b=map(int,re.findall(r'\d+',n.get("bounds")))
        controls[n.get("text")]=f"input tap {(l+r)//2} {(t+b)//2}"
    return controls

def play(commands):
    adb("shell","set -e; "+"; ".join(guard+" || exit 1; "+cmd for cmd in commands))

keys=screen()
if "Developer tools" in keys:
    play([keys["Developer tools"]])
    sleep(.4)
    keys=screen()
if "Test my typing" in keys and "Next" not in keys:
    play([keys["Test my typing"]])
    sleep(.4)
    keys=screen()
assert "map" in keys and "Next" in keys and "—" in keys,"Open a fresh test"
samples=["mmmap","coffee","send a text","quick brown","book time","vxnp","call me soon"]
for i,sample in enumerate(samples):
    commands=[keys["space" if c==" " else c] for c in sample]
    if i==0: commands=[keys["m"],keys["m"],keys["m"],keys["a"],keys["p"]]
    play(commands+[keys["Next"]])
    sleep(.3)
    result=adb("shell","dumpsys activity dev.steadytouch/.MainActivity | grep 'trial submitted='")
    assert f"submitted={i+1} " in result, result
    print("Submitted",i+1,flush=True)
assert "Your results" in screen()
print(result.strip())
print("PASS: guided trial without saving")

