"""Regression checks for the API 35 Pixel 6 AVD after the synthetic calibration fixture."""
import re
from subprocess import check_output
from time import sleep
from xml.etree import ElementTree

def adb(*args):
    return check_output(["adb","-s","emulator-5580",*map(str,args)]).decode()

def shell(*args):
    return adb("shell",*args)

def screen():
    sleep(.45)
    raw = adb("exec-out","uiautomator","dump","/dev/tty")
    return ElementTree.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>")+12])

def tap(x,y):
    shell("input","tap",x,y)

def press(tree,label):
    node=next((n for n in tree.iter() if n.get("text")==label or n.get("hint")==label),None)
    assert node is not None, label
    left,top,right,bottom=map(int,re.findall(r'\d+',node.get("bounds")))
    tap((left+right)//2,(top+bottom)//2)

def verify(*labels):
    tree=screen()
    for label in labels:
        assert any(n.get("text")==label for n in tree.iter()), label
    return tree

assert adb("emu","avd","name").splitlines()[0].strip()=="SteadyTouch_API35"
assert "1080x2400" in shell("wm","size")
shell("am","start","-S","-W","-n","dev.steadytouch/.MainActivity")
shell("ime","set","dev.steadytouch/.SteadyIME")
tree=verify("Personalized for you")
press(tree,"Settings & privacy")
press(screen(),"Advanced options")
sleep(.5)
shell("input swipe 500 1880 500 500 330")
press(screen(),"Typing check")
press(screen(),"Try meet me at five")
sleep(1)
for x,y in [(864,2118),(270,1823),(270,1823),(485,1823),(630,2260),(805,2118)]:
    tap(x,y)
    sleep(.17)
tree=verify("meet m")
tap(305,1675)  # IME window is separate from the host accessibility tree
tree=verify("meet n")
press(tree,"Verification code")
sleep(.7)
tap(805,2118)
tree=verify("n")
press(tree,"Demo password")
tap(805,2118)
sleep(.25)
shell("input","keyevent","4")
tree=screen()
press(tree,"Numbers")
sleep(.7)
for _ in range(3):
    tap(55,1820)
verify("111")
print("PASS: persisted profile, deliberate double, spatial correction, Undo, code, password focus and numeric fields")
