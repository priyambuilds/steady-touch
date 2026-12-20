"""Bundle the retained, tested Android snapshots. Does not rebuild or relabel sources."""
from pathlib import Path
import csv
import hashlib
import os
import shutil
import subprocess
import zipfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
tools = Path(os.environ["ANDROID_HOME"]) / "build-tools" / "35.0.0"
dest = root / "dist/SteadyTouch"
dest.mkdir(parents=True, exist_ok=True)
rows, packages, sums = [], [], []
for v in range(7, 13):
    folder = root / "build/milestones" / f"v{v}"
    apk = folder / f"SteadyTouch-v{v}.apk"
    subprocess.run([tools / "apksigner", "verify", apk], check=True)
    def dump(section):
        return subprocess.check_output([tools / "aapt", "dump", section, apk], text=True)
    meta = dump("badging").splitlines()[0]
    if f"name='dev.steadytouch' versionCode='{v}' versionName='{v}.0'" not in meta:
        raise ValueError(f"Package/version mismatch for {apk.name}")
    if "uses-permission" in dump("permissions"):
        raise ValueError(f"Unexpected requested permission in {apk.name}")
    for run in (1, 2):
        report = ET.parse(folder / f"whole{run}.xml").getroot()
        if ("BUILD SUCCESSFUL" not in (folder / f"run{run}.log").read_text()
            or any(int(report.attrib[k]) for k in ("errors","failures","skipped"))):
            raise ValueError(f"Check build results for V{v} run {run}")
        records = [dict(pair.split("=") for pair in line.split())
                   for line in report.findtext("system-out").splitlines()
                   if line.startswith("mode=") and "samples=60 " in line]
        if [r["mode"] for r in records] != ["0","1","2"]:
            raise ValueError(f"Missing regression results for V{v} run {run}")
        rows.extend(dict(version=v,run=run,**r) for r in records)
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    saved = dest / apk.name
    if saved.exists() and hashlib.sha256(saved.read_bytes()).hexdigest() != digest:
        raise FileExistsError(f"Different snapshot already exists at {saved}")
    shutil.copyfile(apk, saved)
    packages.append(saved)
    sums.append(f"{digest}  {apk.name}\n")

manifest = dest / "SHA256SUMS"
manifest.write_text("".join(sums))
table = dest / "regressions.csv"
with table.open("w",newline="") as out:
    writer = csv.DictWriter(out,fieldnames=list(rows[0]))
    writer.writeheader()
    writer.writerows(rows)
archive = dest / "SteadyTouch-v7-v12.zip"
with zipfile.ZipFile(archive,"w",compression=zipfile.ZIP_DEFLATED) as z:
    for f in packages+[table, manifest]:
        z.write(f,f.name)
    for f in [*sorted((root/"docs").glob("*.md")),
              root/"experiments/v9/README.md",
              root/"engine/src/test/kotlin/dev/steadytouch/WholeSentenceTest.kt"]:
        z.write(f, f.relative_to(root))
with zipfile.ZipFile(archive) as z:
    if z.testzip() is not None:
        raise ValueError("Archive failed validation")
print(archive)
