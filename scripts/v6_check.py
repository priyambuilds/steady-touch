"""Fictional input only. Run from home or the empty practice pad."""
from practice_adb import adb, guard, screen, play, sleep, ET

def pad_state():
    adb("shell",guard)
    xml=adb("exec-out","uiautomator","dump","/dev/tty")
    nodes=ET.fromstring(xml[xml.index("<?xml"):xml.index("</hierarchy>")+12])
    labels=[n.get("text","") for n in nodes.iter() if n.get("package")=="dev.steadytouch"]
    assert "Try typing" in labels
    assert not any(x.startswith(("Use ","Check sentence","Meant ","Confirm")) for x in labels)
    return labels[labels.index("Your taps")+1],labels[labels.index("With SteadyTouch")+1]

p=screen()
if "Touch replay" in p:
    play([p["Touch replay"][0]])
    p=screen()
if "Show changes" in p:
    play([p["Show changes"][0]])
    p=screen()
assert pad_state()==("—","—")

def hit(sample,rapid):
    for i in range(0,len(sample),10):
        cmds=[]
        for c in sample[i:i+10]:
            x,y=p["space" if c==" " else c][0]
            command=f"input tap {x} {y}" if rapid else f"input swipe {x} {y} {x} {y} 70; sleep .05"
            cmds.append(guard+" || exit 1; "+command)
        adb("shell","; ".join(cmds))

def test(sample,target,rapid=False,undo=False):
    hit(sample,rapid)
    raw,out=pad_state()
    assert raw==sample[-22:], "injection mismatch"
    ok=out==target
    print("rapid" if rapid else "paced",sample,"match",ok,flush=True)
    if undo:
        hit("⌫",True)
        assert pad_state()[1]==sample
        print("Backspace restored original",flush=True)
    play([p["Clear"][0]])
    return ok

if __name__=="__main__":
    noisy=[("hheelllooo","hello"),("heklklo","hello"),("hello how are yyoouu","hello how are you"),
           ("pleeaasse hheelpp me","please help me"),("coffee book mmeettiinngg ttoommorrrrow","coffee book meeting tomorrow"),
           ("can you pleeaasse heekpp ne","can you please help me"),("help mmee","help me"),
           ("hheelllooo hooww aarree yyoouu","hello how are you")]
    for rapid in (True,False):
        print("noisy exact",sum(test(a,b,rapid) for a,b in noisy),"/",len(noisy),flush=True)
    for s in ["owrld","wrold","woorld","worrld","wprld"]:
        test(s,"world",undo=s=="owrld")
    test("yuouu","u",True)
    test("mnmn","mnmn",True)
    test("coffee book meet me","coffee book meet me")
    test("the worl is here. open the atlas","the world is here. open the atlas")
    test("the office is open. show the worl ","the office is open. show the work ")
    assert pad_state()==("—","—")
    print("No suggestion controls observed")
