"""Real IME in empty unsent message practice only. Supply first and last letter-grid row centres."""
from field_check import live,geometry,back
from practice_adb import play,screen,sys,sleep,guard,adb
xy,width,height=geometry()
p=screen()
assert "Messages" in p and "Type a reply" in p and "When can we meet?" in p
live()
targets={c:xy((i+(10-len(row))/2+.5)/10,y) for y,row in enumerate(("qwertyuiop","asdfghjkl","zxcvbnm")) for i,c in enumerate(row)}
targets.update({" ":xy(.51,3),"⌫":xy(.925,2),".":xy(.785,3),"⇧":xy(.075,2),"?":xy(.075,3)})
def enter(value):
    live()
    for start in range(0,len(value),8):
        play([targets[ch] for ch in value[start:start+8]])
def check(expected):
    sleep(1.7)
    return expected in screen()
def new():
    live()
    back()
    back()
    p=screen()
    play([p["Try in a message"][0]])
    assert "Type a reply" in screen()
    live()
enter("can you please help ne with my nezt")
print("Live two corrections",check("can you please help me with my next"),flush=True)
new()
enter("coffee book")
print("Intentional doubles",check("coffee book"),flush=True)
new()
enter("mmmmmm")
print("Repeated m reduced to one",check("m"),flush=True)
new()
enter("please send me the reeportbefoore lunch")
print("Pause and spacing",check("please send me the report before lunch"),flush=True)
enter("⌫")
print("Backspace recovery",check("please send me the reeportbefoore lunch"),flush=True)
new()
