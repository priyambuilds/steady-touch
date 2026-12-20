"""Fictional V4 calibration on an explicitly selected device. Never saves a profile."""
import re
import subprocess
import sys
from time import sleep
from xml.etree import ElementTree as ET

serial=sys.argv[1]
def adb(*args):
    return subprocess.check_output(["adb","-s",serial,*args],text=True,timeout=35)
guard="dumpsys window | grep mCurrentFocus | grep -q dev.steadytouch/.*MainActivity"

def screen():
    if adb("shell",guard+" && echo ready").strip()!="ready":
        raise RuntimeError("SteadyTouch must be unlocked and foreground")
    raw=adb("exec-out","uiautomator","dump","/dev/tty")
    nodes=ET.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>")+12])
    controls={}
    for n in nodes.iter():
        if n.get("package")!="dev.steadytouch": continue
        l,t,r,b=map(int,re.findall(r'\d+',n.get("bounds")))
        controls[n.get("text")]=((l+r)//2,(t+b)//2)
    return controls

def play(points):
    commands=[guard+f" || exit 1; input tap {x} {y}" for x,y in points]
    adb("shell","; ".join(commands))
    sleep(.4)

def line(keys,text,train=False):
    pitch=keys["x"][0]-keys["z"][0]
    points=[]
    for c in text:
        x,y=keys["space" if c==" " else c]
        shift=0 if c==" " else -.28 if train else -.55 if c=="x" else 0
        points.append((round(x+shift*pitch),y))
    return points

home=screen()
if "Personalize first" in home:
    play([home["Personalize first"]])
elif "Your touch profile" in home:
    play([home["Your touch profile"]])
    play([screen()["Learn my touch again"]])
elif "Personalize" in home and "Learn my touch" not in home:
    play([home["Personalize"]])
play([screen()["Learn my touch"]])
keys=screen()
if "quick brown" not in keys or "Next" not in keys or "Type here" not in keys:
    raise RuntimeError("Exercise already started or unavailable")
targets=["quick brown","fox jumps","lazy dog","six blue hats","zvxp","coffee","kal milte hai"]
for i in range(7):
    prompt=next((x for x in targets if x in keys),None)
    assert prompt, "No active fictional exercise"
    button="Next" if "Next" in keys else "See results"
    play(line(keys,prompt,prompt in targets[:4])+[keys[button]])
    if button=="See results": break
    result=adb("shell","dumpsys activity dev.steadytouch/.MainActivity | grep 'trial submitted='")
    if f"submitted={i+1} " not in result: raise RuntimeError("Sample did not advance")
    print("Submitted",i+1,flush=True)
    keys=screen()
    if "Your fit" in keys: break
scores=screen()
assert "Your fit" in scores and "Try my own text" in scores

play([scores["Try my own text"]])
pad=screen()
assert "New touch map" in pad
play(line(pad,"xvzx"))
proof=screen()
assert "zvzz" in proof and "xvzx" in proof, "Wrong raw or predicted sequence"
play([pad["Clear"],pad["Back to results"]])
assert "Your fit" in screen()
print("Verified free typing and return without saving")
