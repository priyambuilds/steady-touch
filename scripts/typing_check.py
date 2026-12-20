"""Smoke test from a fresh SteadyTouch home screen."""
from practice_adb import play, screen

home=screen()
assert "Touch replay" in home
play([home["Touch replay"][0]])
pad=screen()
if "Show changes" in pad:
    play([pad["Show changes"][0]])
    pad=screen()
assert "Try typing" in pad and len(pad.get("—",[]))>=2
for sample,expected in [("mmmmmm","m"),("mnmn","mnmn"),("coffee","coffee"),("nezt ","next ")]:
    play([pad["space" if c==" " else c][0] for c in sample])
    current=screen()
    ok=len(current.get(expected,[]))>=(2 if sample==expected else 1)
    print(f"Fictional input {sample!r} expected output matched = {ok}",flush=True)
    if sample=="mmmmmm" and "Restore m" in current:
        play([current["Restore m"][0]])
        print("Restore matched =", "mm" in screen(),flush=True)
    if sample=="nezt " and "Undo word" in current:
        play([current["Undo word"][0]])
        print("Undo matched =",len(screen().get("nezt ",[]))==2,flush=True)
    play([pad["Clear"][0]])
assert len(screen().get("—",[]))>=2
