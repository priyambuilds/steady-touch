"""Fictional input only. Never change IME or leave SteadyTouch practice."""
import random,sys
from v6_check import pad_state,play,p,adb,guard,sleep,hit

def edits(a,b):
    d=list(range(len(b)+1))
    for i,x in enumerate(a):
        r=[i+1]
        for j,y in enumerate(b): r.append(min(d[j]+(x!=y),d[j+1]+1,r[-1]+1))
        d=r
    return d[-1]

cases=[
("caan yoiu meeet mee inn tje meeetinng","can you meet me in the meeting"),
("cazn yoiou plese hvhelp mmmme wawith ths net meetttting","can you please help me with the next meeting"),
("pleaase cawall mme whek ygyou eeach ther stgation","please call me when you reach the station"),
("th wold isss hete. kpen tne atmas","the world is here. open the atlas"),
("cawn  yoouy  plkease hewlmp mee wqwith tythhe nnewextgmeeeetinng","can you please help me with the next meeting"),
("mmmy trraijin willl aarrikivveatttyhve statioonn  soo","my train will arrive at the station soon"),
("couuld ypu brringg somw waterrto tthe kitcgen","could you bring some water to the kitchen"),
("pplleasee seendd mme tje reeportbefoore lunxh","please send me the report before lunch"),
("ii wwiiill briing thhe cooffffee annd tthe boooks tomorrrow","i will bring the coffee and the books tomorrow"),
("we shoukd meeetouutside tge librray aftter schooool","we should meet outside the library after school"),
("can you meet me in the meeting","can you meet me in the meeting"),
("please bring the coffee and the books","please bring the coffee and the books"),
]
# Fresh transfer check written after freezing the APK. Run with "fresh".
fresh=[
("coulldd ypu plwasee briing tge bluw bagg uupstairs","could you please bring the blue bag upstairs"),
("wwe hhave too leavveearlly ffor tge airpportt tomorow","we have to leave early for the airport tomorrow"),
("myy friiendd wwill ppick mme upp outsidr tthe hoteel","my friend will pick me up outside the hotel"),
("plleasee remmber tto turrn offgthe ligjts beffore bedd","please remember to turn off the lights before bed")]
def noisy(sample,seed):
    r=random.Random(379+seed)
    width=p['w'][0][0]-p['q'][0][0]
    height=p['a'][0][1]-p['q'][0][1]
    for i in range(0,len(sample),10):
        commands=[]
        for c in sample[i:i+10]:
            x,y=p["space" if c==" " else c][0]
            dx,dy=int(r.uniform(-.31,.31)*width),int(r.uniform(-.23,.23)*height)
            ex,ey=dx+int(r.uniform(-.09,.09)*width),dy+int(r.uniform(-.08,.08)*height)
            cmd=f"input swipe {x+dx} {y+dy} {x+ex} {y+ey} {r.randint(36,109)}; sleep {r.uniform(.0,.07):.3f}"
            commands.append(guard+" || exit 1; "+cmd)
        adb("shell","; ".join(commands))

transfer=sys.argv[2:]==["fresh"]
if transfer:
    cases=fresh
    indices=list(range(len(cases)))
else:
    indices=list(map(int,sys.argv[2:])) or list(range(len(cases)))
totals=[0,0,0,0]
for i in indices:
    a,b=cases[i]
    if transfer: noisy(a,i+40)
    elif i in (0,4,5,7,9,11): noisy(a,i)
    else: hit(a,True)
    sleep(1.35)
    raw,out=pad_state()
    assert raw==a[-22:], "Injected suffix mismatch, stopping"
    orig,final=edits(a,b),edits(out,b)
    print(i,"incoming",orig,"remaining",final,"word edits",edits(out.split(),b.split()),flush=True)
    if a!=b: totals=[totals[0]+orig,totals[1]+final,totals[2]+int(final==0),totals[3]+int(final>orig)]
    play([p["Clear"][0]])
    assert pad_state()==("—","—")
print("noisy totals incoming, remaining, exact, worse",totals)
print(adb('shell',guard+" && dumpsys activity dev.steadytouch/.MainActivity | grep -E '^ +(practice contacts|spelling live|decoder samples|context earlier|pause trials)='"))
