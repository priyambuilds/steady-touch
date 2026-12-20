"""Synthetic gesture checks on the dedicated portrait Pixel 6 emulator only."""
from subprocess import check_output
from xml.etree import ElementTree
from time import sleep
import re

def adb(*args):
    return check_output(["adb","-s","emulator-5580",*args],text=True)

def shell(cmd):
    adb("shell",cmd)

def labels():
    sleep(.5)
    raw=adb("exec-out","uiautomator","dump","/dev/tty")
    tree=ElementTree.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>")+12])
    return [n.get("text") for n in tree.iter()]

def press(label):
    sleep(.5)
    raw=adb("exec-out","uiautomator","dump","/dev/tty")
    tree=ElementTree.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>")+12])
    n=next(n for n in tree.iter() if n.get("package")=="dev.steadytouch" and n.get("text")==label)
    x,y,r,b=map(int,re.findall(r"\d+",n.get("bounds")))
    shell(f"input tap {(x+r)//2} {(y+b)//2}")

def type_points(points):
    shell("; ".join(f"input tap {x} {y}" for x,y in points))

assert adb("emu","avd","name").splitlines()[0].strip()=="SteadyTouch_API35"
assert "1080x2400" in adb("shell","wm","size")
shell("am start -S -W -n dev.steadytouch/.MainActivity")
press("Touch replay")
press("Show changes")
assert "Try typing" in labels()
type_points([(x,2118) for x in (822,799,818,794)])
text=labels()
assert "mnmn" in text and "m" in text and "Restore n" in text
press("Clear")
type_points([(x,2118) for x in (864,756,864,756)])
text=labels()
assert text.count("mnmn")==2
press("Clear")
type_points([(650,1970),(270,1820),(864,1970),(972,1970),(864,1970),(972,1970),(917,1820)])
text=labels()
assert "hello" in text
# An earlier letter may already have resolved the cluster. Space renews recovery.
shell("input tap 600 2260")
assert "hello " in labels() and "Undo word" in labels()
shell("input tap 1000 2118")
assert labels().count("heklklo ")==2
print("PASS: boundary cluster, deliberate centers, automatic spelling and Backspace")
