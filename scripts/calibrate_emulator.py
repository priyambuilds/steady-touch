"""Synthetic left-bias test. Run on the first calibration target with default dimensions."""
from io import BytesIO
from subprocess import check_output
from time import sleep
from PIL import Image

def adb(*args):
    return check_output(["adb", "-s", "emulator-5580", *map(str,args)])

assert adb("emu","avd","name").splitlines()[0].strip() == b"SteadyTouch_API35"
assert b"dev.steadytouch" in adb("shell","dumpsys","window").split(b"mCurrentFocus=")[-1][:180]
for step in range(70):
    screen = Image.open(BytesIO(adb("exec-out","screencap","-p"))).convert("RGB")
    assert screen.size == (1080,2400)
    points = []
    for i,row in enumerate(["qwertyuiop","asdfghjkl","zxcvbnm"]):
        for j,key in enumerate(row):
            x,y = 540+108*j-54*(len(row)-1),1827+147*i
            if screen.getpixel((x-24,y-40)) == (52,76,197):
                points.append((x,y))
    assert len(points)==1, (step,points)
    x,y = points[0]
    adb("shell","input","tap",x-28 if step<60 else x,y)
    sleep(.12 if step<60 else .24)
print("Submitted 60 target taps and 5 pairs")
