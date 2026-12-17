"""API 35 Pixel 6 only. Requires synthetic left calibration and both adaptive controls off."""
import re
from subprocess import check_output
from time import sleep
import xml.etree.ElementTree as ET

def adb(*args):
    return check_output(["adb","-s","emulator-5580",*map(str,args)]).decode()

def shell(cmd):
    return adb("shell",cmd)

def launch():
    shell("am start -S -W -n dev.steadytouch/.MainActivity; ime set dev.steadytouch/.SteadyIME")
    sleep(.8)

def tree():
    sleep(.4)
    raw=adb("exec-out","uiautomator","dump","/dev/tty")
    return ET.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>")+12])

def has(text):
    assert any(n.get("text")==text for n in tree().iter()), text

def settings():
    launch()
    has("Personalized for you")
    for label in ("Settings & privacy","Advanced options"):
        for attempt in range(4):
            node=next((n for n in tree().iter() if n.get("text")==label),None)
            if node is not None: break
            if attempt==1: shell("input swipe 500 1820 500 1250 430")
        assert node is not None,label
        x,y,r,b=map(int,re.findall(r'\d+',node.get("bounds")))
        shell(f"input tap {(x+r)//2} {(y+b)//2}")
    sleep(.5)

def editor():
    settings()
    shell("input swipe 500 1880 500 500 330; sleep .75; input tap 455 1565; sleep .55; input tap 360 920")
    sleep(.7)

def focus(label):
    field=next(n for n in tree().iter() if n.get("text")==label)
    x,y,r,b=map(int,re.findall(r'\d+',field.get("bounds")))
    shell(f"input tap {(x+r)//2} {(y+b)//2}")
    sleep(.55)
    assert any(n.get("text")==label and n.get("focused")=="true" for n in tree().iter())

def sensors(on):
    sleep(.35)
    active="dev.steadytouch.LiveMotion | WakeLockRefCount" in shell("dumpsys sensorservice")
    if active!=on:
        print(shell("dumpsys window | grep mCurrentFocus; settings get secure default_input_method"))
        print([n.get("text") for n in tree().iter() if n.get("text")])
    assert active==on, f"expected motion listeners active={on}"

def rotate(value):
    assert "OK" in adb("emu","sensor","set","gyroscope",f"{value}:0:0")
    sleep(.65)

def cleanup():
    rotate(0)
    settings()
    shell("input swipe 400 1720 400 1150 600")
    sleep(.6)
    root=tree()
    for label in ["Motion guard (beta)","Learn from feedback"]:
        switch=next(n for n in root.iter() if n.get("text")==label)
        if switch.get("checked")=="true":
            x,y,r,b=map(int,re.findall(r'\d+',switch.get("bounds")))
            shell(f"input tap {(x+r)//2} {(y+b)//2}")
    reset=next((n for n in root.iter() if n.get("text")=="Forget feedback"),None)
    if reset is not None:
        x,y,r,b=map(int,re.findall(r'\d+',reset.get("bounds")))
        shell(f"input tap {(x+r)//2} {(y+b)//2}")
    has("Saved feedback   ·   0")
    return root

assert adb("emu","avd","name").splitlines()[0].strip()=="SteadyTouch_API35"
assert "1080x2400" in shell("wm size")
assert "0:0:0" in adb("emu","sensor","get","gyroscope")
if __import__("sys").argv[1:]==["--cleanup"]:
    cleanup()
    print("PASS: restored fixture")
    raise SystemExit
settings()
has("Saved feedback   ·   0")
toggles=[n for n in tree().iter() if n.get("text") in ("Motion guard (beta)","Learn from feedback")]
assert len(toggles)==2 and all(n.get("checked")=="false" for n in toggles)
shell("input tap 904 1750; input tap 904 2130")
try:
    assert sum(n.get("checked")=="true" for n in tree().iter() if n.get("text") in ("Motion guard (beta)","Learn from feedback"))==2
    editor()
    sensors(True)
    rotate(2)
    shell("input tap 805 2118")
    has("n")
    rotate(0)
    shell("input tap 805 2118")
    has("nm")
    shell("input tap 655 1670; sleep .5; input tap 805 2118; sleep .5; input tap 245 1670")
    has("nmn")
    sensors(True)
    editor()
    shell("input tap 805 2118")
    has("n")
    sensors(True)
    focus("Verification code")
    sensors(False)
    focus("Demo password")
    sensors(False)
    print("PASS: live motion, explicit confirm and undo, persistence, sensitive field bypass")
finally:
    root=cleanup()
assert any(n.get("text")=="Saved feedback   ·   2" for n in root.iter())
print("PASS: feedback count, clear feedback and restore controls")
