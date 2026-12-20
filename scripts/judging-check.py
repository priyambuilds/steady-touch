"""Only the disposable API 35 emulator, starting at first launch."""
from practice_adb import adb,screen,play,sys,sleep
assert sys.argv[1]=="emulator-5580"
assert adb("emu","avd","name").splitlines()[0].strip()=="SteadyTouch_API35"
state=screen()
assert "Skip to setup" in state and "See it in action" in state
# Scripted product tour, then the bundled-engine examples from Home.
play([state["See it in action"][0]])
sleep(1)
state=screen()
assert "See it work" in state
play([state["Skip"][0]])
sleep(1)
state=screen()
assert "Yours alone" in state
play([state["Skip to setup"][0]])
sleep(1)
state=screen()
play([state["Set up later"][0]])
sleep(1)
state=screen()
print("Tour reaches Home",flush=True)
for index,(raw,result) in enumerate([
    ("meeet me","meet me"),
    ("the worl is here.\nsee it.\nopen the atlas","the world is here.\nsee it.\nopen the atlas"),
    ("coffee book meeting","coffee book meeting")
]):
    play([state["Next example" if index else "See an example"][0]])
    sleep(1)
    state=screen()
    assert raw in state and result in state
    if raw==result:assert len(state[raw])==2
    print("Offline example",index+1,"passed",flush=True)
play([state["Try it myself"][0]])
assert "Try typing" in screen()
print("Practice opens before setup",flush=True)
