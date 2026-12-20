"""Standalone diagnostic using only SteadyTouch's voluntary exercise."""
from practice_adb import screen,play,adb,sleep,guard
import re

def button(label,p):
    assert label in p,label
    play([p[label][0]])
    return screen()

p=screen()
if '‹  Home' in p: p=button('‹  Home',p)
p=button('Device check',p)
p=button('Test chips',p)
for i in range(8):
    if any(x.startswith("CPU  ") for x in p): break
    p=screen()
print([s for s in p if s.startswith("CPU  ")],flush=True)
assert any(x.startswith("CPU  ") for x in p)
p=button('Test sensors',p)
assert "coffee book meeting" in p
sample='coofffee boook mmeeting'
for start in range(0,len(sample),8):
    commands=[]
    for c in sample[start:start+8]:
        x,y=p['space' if c==' ' else c][0]
        commands.append(guard+f" || exit 1; input swipe {x} {y} {x} {y} 98")
    adb('shell','; '.join(commands))
p=button('Compare motion',p)
matches=[s for s in p if s.startswith('Matched taps') and 'Motion off' in s]
print(matches,flush=True)
assert matches and int(re.findall(r'\d+',matches[0])[0])>0
button('‹  Home',p)
