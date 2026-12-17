"""Synthetic gesture checks on the dedicated portrait Pixel 6 emulator only."""
from subprocess import check_output
from xml.etree import ElementTree
from time import sleep

def adb(*args):
    return check_output(["adb","-s","emulator-5580",*args],text=True)

def shell(cmd):
    adb("shell",cmd)

def labels():
    sleep(.5)
    raw=adb("exec-out","uiautomator","dump","/dev/tty")
    tree=ElementTree.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>")+12])
    return [n.get("text") for n in tree.iter()]

def type_points(points):
    shell("; ".join(f"input tap {x} {y}" for x,y in points))

assert adb("emu","avd","name").splitlines()[0].strip()=="SteadyTouch_API35"
assert "1080x2400" in adb("shell","wm","size")
shell("am start -S -W -n dev.steadytouch/.MainActivity; sleep .8; input tap 450 1060")
assert "Try typing" in labels()
type_points([(x,2118) for x in (822,799,818,794)])
text=labels()
assert "mnmn" in text and "m" in text and "Restore n" in text, text
shell("input tap 905 1670")
type_points([(x,2118) for x in (864,756,864,756)])
text=labels()
assert text.count("mnmn")==2,text
shell("input tap 905 1670")
type_points([(650,1970),(270,1820),(864,1970),(972,1970),(864,1970),(972,1970),(917,1820)])
assert "Use hello" in labels()
shell("input tap 325 1670")
assert "hello" in labels()
shell("input tap 325 1670")
assert labels().count("heklklo")==2
print("PASS: boundary cluster, deliberate centers, mixed spelling, use and undo")
