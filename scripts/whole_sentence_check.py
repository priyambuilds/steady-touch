"""Use only on an idle, authorized device with an empty SteadyTouch practice pad."""
from v6_check import p, play, hit, pad_state


def distance(a,b):
    row=list(range(len(b)+1))
    for i,c in enumerate(a):
        nxt=[i+1]
        for j,d in enumerate(b):
            nxt.append(min(nxt[-1]+1,row[j+1]+1,row[j]+(c!=d)))
        row=nxt
    return row[-1]


# First seeded development examples, including errors on context words.
cases=[
    ("cazn yoiou plese hvhelp mmmme wawith ths net meetttting","can you please help me with the next meeting"),
    ("pleaase cawall mme whek ygyou eeach ther stgation","please call me when you reach the station"),
    ("th wold isss hete. kpen tne atmas","the world is here. open the atlas"),
    ("cawn  yoouy  plkease hewlmp mee wqwith tythhe nnewextgmeeeetinng","can you please help me with the next meeting"),
    ("mmmy trraijin willl aarrikivveatttyhve statioonn  soo","my train will arrive at the station soon"),
    ("can you please help me with the next meeting","can you please help me with the next meeting")
]
for i,(sample,goal) in enumerate(cases):
    assert pad_state()==("—","—")
    hit(sample,True)
    raw,out=pad_state()
    assert raw==sample[-22:], "Visible tap suffix did not match"
    print(i,"target length",len(goal),"raw edits",distance(sample,goal),"output edits",distance(out,goal),
          "word edits",distance(out.split(),goal.split()),flush=True)
    play([p["Clear"][0]])
assert pad_state()==("—","—")

# Repeat with off-center starts, small movements and varying contact durations.
# Keep endpoints on the intended injected key so the existing noise is comparable.
import random
from practice_adb import adb, guard

def irregular(sample,seed):
    r=random.Random(seed)
    for start in range(0,len(sample),8):
        commands=[]
        for c in sample[start:start+8]:
            x,y=p['space' if c==' ' else c][0]
            width=p['w'][0][0]-p['q'][0][0]
            height=p['a'][0][1]-p['q'][0][1]
            dx=int(r.uniform(-.34,.34)*width)
            dy=int(r.uniform(-.29,.29)*height)
            ex=dx+int(r.uniform(-.09,.09)*width)
            ey=dy+int(r.uniform(-.09,.09)*height)
            commands.append(guard+f" || exit 1; input swipe {x+dx} {y+dy} {x+ex} {y+ey} {r.randint(42,118)}; sleep {r.uniform(0,.085):.3f}")
        adb("shell","; ".join(commands))

for i in (0,2,3,5):
    sample,goal=cases[i]
    assert pad_state()==("—","—")
    irregular(sample,440+i)
    raw,out=pad_state()
    assert raw==sample[-22:], "Visible tap suffix did not match"
    print("irregular",i,"target length",len(goal),"raw edits",distance(sample,goal),
          "output edits",distance(out,goal),"word edits",distance(out.split(),goal.split()),flush=True)
    play([p["Clear"][0]])
assert pad_state()==("—","—")
