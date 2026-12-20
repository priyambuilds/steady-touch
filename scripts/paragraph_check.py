"""Dedicated API 35 emulator, full-width 56 dp keyboard, empty Try the keyboard."""
from practice_adb import screen,adb,play,sleep,sys,guard
assert sys.argv[1]=='emulator-5580'
assert adb('emu','avd','name').splitlines()[0].strip()=='SteadyTouch_API35'
assert '1080x2400' in adb('shell','wm','size')
assert 'Clear draft' in screen()
assert adb('shell','settings get secure default_input_method').strip()=='dev.steadytouch/.SteadyIME'
adb('shell',guard+" && dumpsys input_method | grep 'mInputShown=true' >/dev/null")
coords={c:(int(108*(i+(10-len(row))/2+.5)),1796+y*147) for y,row in enumerate(('qwertyuiop','asdfghjkl','zxcvbnm')) for i,c in enumerate(row)}
coords.update({' ':(584,2238),'.':(845,2238),'\n':(992,2238)})
def enter(s):
    # Never add a 350 ms test harness pause in the middle of a double.
    for line in s.splitlines(keepends=True): play([coords[c] for c in line])
    sleep(1.7)
play([screen()['Clear draft'][0]])
enter('the worl is here.\nsee it.\nopen the ')
assert 'the worl is here.\nsee it.\nopen the ' in screen()
print('PASS ambiguous first line left alone until cue',flush=True)
enter('atlas')
p=screen()
assert 'the world is here.\nsee it.\nopen the atlas' in p
print('PASS first line revised from third line',flush=True)
play([(999,2090)])
assert 'the worl is here.\nsee it.\nopen the atlas' in screen()
print('PASS Undo restored earlier word',flush=True)
play([p['Clear draft'][0]])
enter('the worl is here.\n\nopen the atlas')
assert 'the worl is here.\n\nopen the atlas' in screen()
print('PASS blank line preserves prior paragraph',flush=True)

play([screen()['Clear draft'][0]])
enter('caan yoiu meeet mee inn tje meeetinng.\nplease send me the reeportbefoore lunch.\ni will briing the cooffee')
target='can you meet me in the meeting.\nplease send me the report before lunch.\ni will bring the coffee'
p=screen()
print('Noisy three-line exact', target in p,flush=True)
