"""Fictional fixtures only. Motorola portrait full width, pitch 69 dp. No screen files."""
import random
from practice_adb import adb,guard,play,screen,sleep,sys,ET
from field_check import live
emulator=sys.argv[1]=="emulator-5580"
if emulator:
    assert adb('emu','avd','name').splitlines()[0].strip()=='SteadyTouch_API35'
    assert '1080x2400' in adb('shell','wm','size')
else:
    assert adb('shell','getprop ro.product.model').strip().lower()=='motorola edge 70 fusion' and '1272x2772' in adb('shell','wm size')
def read():
    live()
    for _ in range(3):
        xml=adb('exec-out','uiautomator','dump','/dev/tty')
        if '<?xml' in xml and '</hierarchy>' in xml:break
        live()
        sleep(.4)
    else:raise RuntimeError('draft check unavailable')
    nodes=ET.fromstring(xml[xml.index('<?xml'):xml.index('</hierarchy>')+12])
    items=[n for n in nodes.iter() if n.get('package')=='dev.steadytouch']
    assert any(n.get('text')=='Clear draft' for n in items)
    fields=[n for n in items if n.get('class')=='android.widget.EditText' and n.get('focused')=='true']
    assert len(fields)==1
    s=fields[0].get('text','')
    return '' if s=='Start writing…' else s
def distance(a,b):
    row=list(range(len(b)+1))
    for i,x in enumerate(a):
        r=[i+1]
        for j,y in enumerate(b):r.append(min(row[j]+(x!=y),r[-1]+1,row[j+1]+1))
        row=r
    return row[-1]
coords={c:(int(127.2*(i+(10-len(row))/2+.5)),2000+194*y) for y,row in enumerate(('qwertyuiop','asdfghjkl','zxcvbnm')) for i,c in enumerate(row)}
coords.update({' ':(690,2582),'.':(997,2582),'\n':(1162,2582)})
if emulator:
    coords={c:(int(108*(i+(10-len(row))/2+.5)),1796+y*147) for y,row in enumerate(('qwertyuiop','asdfghjkl','zxcvbnm')) for i,c in enumerate(row)}
    coords.update({' ':(584,2238),'.':(845,2238),'\n':(992,2238)})
def type_line(s,rng):
    live()
    for i in range(0,len(s),18):
        commands=[]
        for c in s[i:i+18]:
            x,y=coords[c]
            if rng and c.isalpha():
                x+=rng.randint(-43,43) if emulator else rng.randint(-51,51)
                y+=rng.randint(-44,44) if emulator else rng.randint(-58,58)
                command=f'input swipe {x} {y} {x+rng.randint(-10,10)} {y+rng.randint(-14,14)} {rng.randint(31,86)}'
            else:command=f'input tap {x} {y}'
            commands.append(guard+' || exit 1; '+command)
        adb('shell','; '.join(commands))
cases=[
('noisy A','caan yoiu meeet mee inn tje meeetinng.\nplease send me the reeportbefoore lunch.\ni will briing the cooffee','can you meet me in the meeting.\nplease send me the report before lunch.\ni will bring the coffee'),
('noisy B','wwwe shoukd leavve earlt tomorrrow.\nthe trrain wil arruve at tge statioon.\npllease caall mee whem yoiu reaach home','we should leave early tomorrow.\nthe train will arrive at the station.\nplease call me when you reach home'),
('noisy C','i putt the bluw boook onn tge tablle.\nmyy sistter iss waitting outsude tje librarry.\ncouldd ypu briingg somw waterrto tge kitcgen','i put the blue book on the table.\nmy sister is waiting outside the library.\ncould you bring some water to the kitchen'),
('control','coffee book meeting\nwe will meet tomorrow\nplease do not go',None),
('grammar','they is going home.','they are going home.'),
('cue','the worl is here.\nsee it.\nopen the atlas','the world is here.\nsee it.\nopen the atlas')]
from dense_cases import cases as dense
cases+=dense
from dense_cases import displaced
fresh=['a violin fell from the shelf.\nthe wood cracked in half.\nwe took it for repair',
       'our ferry came in early.\nwe cycled to the pier.\nthe rain began at dusk',
       'my lamp broke this morning.\ni found a spare bulb.\nnow i can read again']
for i,(goal,mode) in enumerate(zip(fresh,['right','bursts','random'])):
    cases.append(('extreme unseen '+mode,displaced(goal,80391+i,mode),goal))
assert not read()
for i in [int(x) for x in sys.argv[2:] if x not in ("--probe","--undo")] or range(len(cases)):
    label,raw,goal=cases[i]
    goal=goal or raw
    rng=random.Random(i+2600) if label.startswith(('noisy','dense','extreme')) else None
    partial=""
    for line in raw.splitlines(keepends=True):
        type_line(line,rng)
        partial+=line
        if label=="cue" and "--probe" in sys.argv and partial!=raw:
            print("literal until later cue",read()==partial,flush=True)
        if label=="control repetition":sleep(1.5)
    sleep(2.9)
    actual=read()
    print(label,'incoming',distance(raw,goal),'remaining',distance(actual,goal),'length',len(actual),'exact',actual==goal,'lines',[distance(a,b) for a,b in zip(actual.splitlines(),goal.splitlines())],flush=True)
    counters=adb('shell',guard+' || exit 1; dumpsys activity dev.steadytouch/.MainActivity | grep -E "^ +(practice contacts|spelling live|decoder samples|context earlier|pause trials)=" || true')
    print(counters or "Practice counters unavailable",flush=True)
    if label=='cue' and actual==goal and '--undo' in sys.argv:
        live()
        play([(999,2090) if emulator else (1176,2388)])
        sleep(1.2)
        actual=read()
        print('immediate Backspace restores previous word',actual==raw,flush=True)
        print('deleted final character',actual==goal[:-1],'unchanged',actual==goal,'length',len(actual),'distance',distance(actual,raw),flush=True)
    p=screen()
    assert actual in p
    play([p['Clear draft'][0]])
    assert not read()
