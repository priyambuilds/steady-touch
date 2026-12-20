"""Smoke test on a fresh SteadyTouch home screen. Uses only the in-app practice pad."""
import re
import subprocess
import sys
from time import sleep
from xml.etree import ElementTree as ET

serial=sys.argv[1]
guard="dumpsys window | grep mCurrentFocus | grep -q dev.steadytouch/.*MainActivity"

def adb(*args):
    return subprocess.check_output(["adb","-s",serial,*args],text=True,timeout=25)

def screen():
    adb("shell",guard)
    xml=adb("exec-out","uiautomator","dump","/dev/tty")
    nodes=ET.fromstring(xml[xml.index("<?xml"):xml.index("</hierarchy>")+12])
    result={}
    for node in nodes.iter():
        if node.get("package")!="dev.steadytouch": continue
        l,t,r,b=map(int,re.findall(r"\d+",node.get("bounds")))
        result.setdefault(node.get("text"),[]).append(((l+r)//2,(t+b)//2))
    return result

def play(points):
    adb("shell","; ".join(guard+f" || exit 1; input tap {x} {y}" for x,y in points))
    sleep(.35)
