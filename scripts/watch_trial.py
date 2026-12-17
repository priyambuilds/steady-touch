"""Read only anonymous scores emitted by the foreground debug activity. No file output."""
import re
import subprocess
import sys
import time

def analyze(line):
    rows=[[int(x) for x in re.findall(r'=(\d+)',row)] for row in re.findall(r'Score\(([^)]+)\)',line)]
    if not rows:
        return "Ready for sample 1"
    raw,previous,current,trial,length,skips,changes,taps=rows[-1]
    meaning="fewer edits" if trial<raw else "more edits" if trial>raw else "same edit count"
    report=f"Sample {len(rows)}: {taps} contacts, {skips} grouped, {changes} revisions. Edits raw/old/current/trial {raw}/{previous}/{current}/{trial} ({meaning} vs raw)."
    if len(rows)>4:
        counts=[sum(x) for x in zip(*rows[4:])]
        rates=[round(100*x/counts[4],1) for x in counts[:4]]
        report+=f" Check CER (%) raw/old/current/trial = {rates}."
    if len(rows)==7:
        report+=" Save offered." if "save=true" in line else " Retaining existing profile."
    return report

if __name__=="__main__":
    last=None
    end=time.monotonic()+600
    while time.monotonic()<end:
        result=subprocess.run(["adb","-s",sys.argv[1],"shell",
            "dumpsys activity dev.steadytouch/.MainActivity | grep 'trial submitted='"],
            capture_output=True,text=True,timeout=10)
        line=result.stdout.strip()
        if line and line!=last:
            print(analyze(line),flush=True)
            last=line
            if "submitted=7 " in line: break
        time.sleep(2)

