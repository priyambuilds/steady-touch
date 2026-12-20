"""Fictional gesture trial. Open the empty built-in gesture practice with another IME selected."""
from practice_adb import screen,play,adb,guard,sleep

def run(cmd):
    adb("shell",guard+" || exit 1; "+cmd)
    sleep(.35)

keys=screen()
assert all(key in keys for key in ("Messages","Set up keyboard","Type a reply","space","⌫"))
def at(key):
    return "%d %d"%keys[key][0]

def check(text):
    assert text in screen(),"Unexpected practice result"

def hold(key,duration):
    run(f"input swipe {at(key)} {at(key)} {duration}")

play([keys[ch][0] for ch in 'abcd'])
check('abcd')
x,y=keys['space'][0]
step=round((keys['s'][0][0]-keys['a'][0][0])*.8)
run(f"input motionevent DOWN {x} {y}; sleep .72; input motionevent MOVE {x-step} {y}; sleep .1; input motionevent UP {x-step} {y}")
play([keys['x'][0]])
check('abxcd')
print("PASS hold Space, move two places, insert without a stray space",flush=True)
hold('e',730)
options=screen()
assert 'é' in options and 'abxcd' in options
play([options['é'][0]])
check('abxécd')
print("PASS long press and explicit accent selection",flush=True)
hold('⌫',980)
check('abcd')
print("PASS bounded hold-delete",flush=True)
run(f"input swipe {x} {y} {x+15} {y} 140")
check('ab cd')
print("PASS small space wobble remains a space",flush=True)
