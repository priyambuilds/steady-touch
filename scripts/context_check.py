"""Run only with SteadyTouch open on an idle, authorized phone. Fictional prompts."""
from v6_check import test, pad_state, adb, guard
cases = [
    ("can you meet me in the meeting","can you meet me in the meeting"),
    ("caan yoiu meeet mee inn tje meeetinng","can you meet me in the meeting"),
    ("can yoi mert ne im tge meeying","can you meet me in the meeting"),
    ("can you mee me in the meetin ","can you meet me in the meeting "),
    ("at the inn the food is good ","at the inn the food is good "),
    ("the worl is here. open the atlas","the world is here. open the atlas"),
]
results=[]
for sample,expected in cases:
    results.append(test(sample,expected,True))
results.append(test("owrld","world",True,True))
assert pad_state()==("—","—")
print("Exact",sum(results),"of",len(results))
print(adb("shell",guard+" && dumpsys activity dev.steadytouch/.MainActivity | grep -E '^ +(practice contacts|spelling live|decoder samples|context earlier)='"))
if not all(results):
    raise SystemExit("Review failed fixture(s)")
