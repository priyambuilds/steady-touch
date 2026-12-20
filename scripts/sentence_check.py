"""Full composition inside SteadyTouch's test editor on the dedicated emulator only."""
from subprocess import check_output
import re
from time import sleep
from xml.etree import ElementTree as ET

def adb(*args):
    return check_output(["adb","-s","emulator-5580",*args],text=True,timeout=30)

def shell(cmd):
    return adb("shell",cmd)

def screen():
    sleep(.5)
    xml=adb("exec-out","uiautomator","dump","/dev/tty")
    return ET.fromstring(xml[xml.index("<?xml"):xml.index("</hierarchy>")+12])

def press(label):
    node=next(n for n in screen().iter() if label in (n.get("text"),n.get("hint")))
    l,t,r,b=map(int,re.findall(r'\d+',node.get("bounds")))
    shell(f"input tap {(l+r)//2} {(t+b)//2}")

def expect(text):
    actual=[n.get("text") for n in screen().iter() if n.get("class")=="android.widget.EditText"]
    assert text in actual,actual
    print("Matched",repr(text),flush=True)

keys={" ":(600,2260),".":(850,2260)}
for row,x,y in [("qwertyuiop",54,1820),("asdfghjkl",108,1970),("zxcvbnm",216,2118)]:
    keys.update({k:(x+i*108,y) for i,k in enumerate(row)})
def type_sample(text):
    shell("dumpsys window | grep mCurrentFocus | grep -q dev.steadytouch/.*MainActivity || exit 1; "+
          "; ".join("input tap %d %d"%keys[k] for k in text))

assert adb("emu","avd","name").splitlines()[0].strip()=="SteadyTouch_API35"
assert "1080x2400" in shell("wm size")
shell("am start -S -W -n dev.steadytouch/.MainActivity; ime set dev.steadytouch/.SteadyIME")
press("Privacy & help")
press("Advanced options")
sleep(.5)
shell("input swipe 500 1880 500 500 330")
press("Typing check")
press("Try meet me at five")
sleep(1)
type_sample("can you please help ne")
expect("can you please help me")
type_sample(" ")
expect("can you please help me ")
type_sample("with my nezt")
expect("can you please help me with my next")
type_sample(" ")
expect("can you please help me with my next ")
shell("input tap 1000 2118")
expect("can you please help me with my nezt ")
shell("input tap 1000 2118")
expect("can you please help me with my nezt")
type_sample(" ")
expect("can you please help me with my next ")
print("PASS sentence, Undo, Backspace and continued editing")
type_sample(". the worl is here. open the atlas")
expect("can you please help me with my next . the world is here. open the atlas")
shell("input tap 1000 2118")
expect("can you please help me with my next . the worl is here. open the atlas")
print("PASS retrospective repair and Backspace across sentence boundary")
