"""Run on an empty practice pad only. Report fixture matches, never screen text."""
from practice_adb import play, screen
home=screen()
if "Touch replay" in home:
    play([home["Touch replay"][0]])
pad=screen()
if "Show changes" in pad:
    play([pad["Show changes"][0]])
    pad=screen()
assert "Try typing" in pad and len(pad.get("—",[]))>=2
def enter(text):
    play([pad["space" if c==" " else c][0] for c in text])
def check(want,both=False):
    current=screen()
    ok=len(current.get(want,[]))>=(2 if both else 1)
    print("Expected",repr(want),"matched",ok,flush=True)
    assert ok
def clear():
    play([pad["Clear"][0]])
enter("can you please help ne")
check("can you please help me")
enter(" with my nezt")
check("can you please help me with my next")
enter("⌫")
check("can you please help me with my nezt")
clear()
enter("hekp")
check("help")
enter(" ")
check("help ")
enter("⌫")
check("hekp ",True)
clear()
enter("can youu pleqse hellp ne")
check("can you please help me")
clear()
enter("coffee book")
check("coffee book",True)
clear()
enter("mmmmmm")
check("m")
clear()
enter("help next")
check("help next",True)
clear()
assert len(screen().get("—",[]))>=2
