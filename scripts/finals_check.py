"""On an explicitly selected idle phone. Start with home or empty practice.
No keyboard selection or persistent user settings are modified."""
from practice_adb import screen,play,adb,guard,sleep
import re

def press(label,ui):
    assert label in ui, "Missing control "+label
    play([ui[label][0]])
    return screen()

def home():
    ui=screen()
    if "‹  Home" in ui:
        ui=press("‹  Home",ui)
    assert "Compare typing" in ui
    return ui

ui=press("Device check",home())
assert "Sequence repair · ready" in ui
assert "Neural word ranking · ready" in ui
for n in range(2):
    ui=press("Time local ranking",ui)
    for _ in range(4):
        if not any("Ranking two" in x for x in ui): break
        ui=screen()
    print([x for x in ui if re.match(r"Completed in |App memory |Battery |Qwen verified|Skipped or unavailable|Busy or in",x)],flush=True)
ui=press("Compare typing",home())
for i in range(2):
    ui=press("Play example",ui)
    if i: sleep(5)
    ui=screen()
    ui=press("Compare",ui)
    assert "Next example" in ui
    print([x for x in ui if re.match(r"Original taps +·|Full correction +·|Personalized +·|Touch filter only +·",x)],flush=True)
    if i==0: ui=press("Next example",ui)
home()
