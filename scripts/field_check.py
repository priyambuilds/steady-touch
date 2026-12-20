"""Check disposable built-in fields only, with SteadyTouch already selected.
Use on a full-width portrait keyboard. Supply the measured first and last row centres.
"""
from practice_adb import screen,guard,adb,play,sleep,sys
import re

def live():
    assert adb("shell","settings get secure default_input_method").strip()=="dev.steadytouch/.SteadyIME"
    adb("shell",guard+" && dumpsys input_method | grep 'mInputShown=true' >/dev/null")

def back():
    adb("shell",guard+" && input keyevent BACK")
    sleep(.55)

def geometry():
    w,h=map(int,re.findall(r'\d+',adb('shell','wm','size'))[-2:])
    first,last=map(int,sys.argv[2:4])
    assert w<h and h*.5<first<last<h and (last-first)>h*.12
    def xy(x,y):
        return (int(x*w),int(first+y*(last-first)/3))
    return xy,w,h

def open_fields():
    p=screen()
    if "Privacy & help" in p:
        play([p["Privacy & help"][0]])
        p=screen()
    if "Try different keypads" not in p:
        assert "Private mode" in p
        w,h=map(int,re.findall(r'\d+',adb('shell','wm','size'))[-2:])
        adb('shell',guard+f" && input swipe {w//2} {h*3//4} {w//2} {h//5} 380")
        sleep(.5)
        p=screen()
    play([p["Try different keypads"][0]])

def check():
    xy,w,h=geometry()
    for field,value,rows in [
        ("Numbers","00111",["123","456","789","_0_"]),
        ("Phone number","+91111",["123+","456*","789#","_0_ "]),
        ("Signed decimal","-12.55",["123-","456+","789.","_0_,"]),
        ("Verification code","001122",["123_","456_","789_","_0__"])]:
        p=screen()
        if value in p and "Demo password" in p:
            print(field,"already matched",flush=True)
            continue
        assert field in p and "Demo password" in p
        play([p[field][0]])
        sleep(.7)
        # Dismiss the Android autofill popup without interacting with any entries.
        if adb("shell","dumpsys window | grep mCurrentFocus | grep -c 'Autofill UI' || true").strip()=="1":
            adb("shell","dumpsys window | grep mCurrentFocus | grep -q 'Autofill UI' && input keyevent BACK")
            sleep(.4)
        live()
        coords={c:xy((i+.5)/len(row),j) for j,row in enumerate(rows) for i,c in enumerate(row)}
        play([coords[c] for c in value])
        ok=value in screen()
        print(field,ok,flush=True)
        back()
        assert ok
if __name__=="__main__":
    if sys.argv[2:]==["open"]:open_fields()
    else:check()
