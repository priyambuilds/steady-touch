"""On an idle, authorized Motorola. Run from an empty SteadyTouch practice pad."""
from v6_check import hit, p, pad_state, play, adb, guard, sleep
import re

def counts():
    line=adb("shell",guard+" && dumpsys activity dev.steadytouch/.MainActivity | grep 'pause trials='")
    return {k:int(v) for k,v in re.findall(r"([A-Za-z]+)=(\d+)",line)}

def clear():
    play([p["Clear"][0]])
    assert pad_state()==("—","—")

sample="please send me the reeportbefoore lunch"
goal="please send me the report before lunch"
before=counts()
hit(sample,True)
sleep(1.45)
raw,corrected=pad_state()
assert raw==sample[-22:], "injection mismatch"
after=counts()
assert corrected==goal and after['applied']>before['applied'], "pause correction did not apply"
print("Verified automatic pause correction")
hit("⌫",True)
sleep(1.2)
assert pad_state()[1]==sample, "Backspace did not restore pre-review spelling"
assert counts()["applied"]==after["applied"]
print("Verified Backspace restored the earlier word and held after a second pause")
clear()
hit(sample,True)
play([p['Clear'][0]])
sleep(1.2)
assert pad_state()==("—","—")
assert counts()["applied"]==after["applied"]
print("Verified Clear cancelled pending review")
