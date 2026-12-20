"""Keypop regression for the isolated API 35 test AVD. Only fictional practice input."""
import sys
from practice_adb import adb, play, screen

assert sys.argv[1] == "emulator-5580"
assert adb("emu", "avd", "name").splitlines()[0].strip() == "SteadyTouch_API35"

def choose(label, state=None):
    state = screen() if state is None else state
    assert label in state, label
    play([state[label][0]])

home = screen()
if "Personalize first" in home:
    choose("Personalize first",home)
elif "Your touch profile" in home:
    choose("Your touch profile",home)
    choose("Learn my touch again")
else:
    choose("Personalize",home)
choose("Learn my touch")
keys = screen()
assert "quick brown" in keys
play([keys["c"][0]] * 3)
state = screen()
assert "ccc" in state and "quick brown" in state
choose("Pause",state)
dialog = screen()
choose(next(label for label in dialog if label and label.lower()=="continue"),dialog)
assert "ccc" in screen()
choose("Start over",keys)
print("PASS repeated contacts and pause",flush=True)
for prompt in ["quick brown","fox jumps","lazy dog","six blue hats","zvxp","coffee","kal milte hai"]:
    state = screen()
    if prompt == "six blue hats" and "zvxp" in state:
        continue
    assert prompt in state, "Unexpected calibration step"
    points = [state["space" if ch==" " else ch][0] for ch in prompt]
    play(points + [state["See results" if prompt=="kal milte hai" else "Next"][0]])
result=screen()
assert "Your fit" in result and "Use this fit" not in result, "Clean control should retain the profile"
print("PASS adaptive calibration and no-change outcome")
