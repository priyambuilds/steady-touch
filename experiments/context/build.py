"""Build compact English context counts from the Tatoeba CC0 subset only."""
import bz2, hashlib, math, re, struct, sys
from collections import Counter
from pathlib import Path

source = Path(sys.argv[1])
digest = hashlib.sha256(source.read_bytes()).hexdigest()
if digest != "5f618742ccf2485934b2f56573d6b4f61bc7a6ccc6e87e0c12ddb6a47f554cfa":
    raise SystemExit("Different weekly export. Check source, license and rerun held-out tests before updating the digest.")
uni, bi, tri, together = (Counter() for _ in range(4))
lines = []
with bz2.open(source,"rt") as f:
    for line in f:
        _,lang,text,_ = line.split("\t",3)
        assert lang=="eng"
        for clause in re.split("[.!?,;:]", text.lower()):
            w = re.findall("[a-z]+(?:'[a-z]+)*",clause)
            if 2 <= len(w) <= 40:
                lines.append(w)
                uni.update(w)
                bi.update(zip(w,w[1:]))
                tri.update(zip(w,w[1:],w[2:]))
from itertools import combinations
for w in lines:
    content=sorted({s for s in w if len(s)>=3 and 3<=uni[s]<=450})
    together.update(combinations(content,2))
vocab=sorted(w for w,n in uni.items() if n>=2 and len(w)<32)
ids={w:i+1 for i,w in enumerate(vocab)}
assert len(ids)<65536
data={}
def add(tag, words, n):
    if all(w in ids for w in words):
        key=tag<<48
        for i,w in enumerate(words): key |= ids[w]<<(16*i)
        data[key]=min(65535,n)
for k,n in bi.items():
    if n>=2: add(1,k,n)
for k,n in tri.items():
    if n>=2: add(2,k,n)
for (a,b),n in together.items():
    if n>=2 and n*len(lines)>uni[a]*uni[b]*6: add(3,(a,b),n)
out=Path("engine/src/main/resources/context-en.bin")
with out.open("wb") as f:
    f.write(struct.pack(">III",0x53543133,len(ids),len(data)))
    for w in vocab:
        f.write(struct.pack(">H",len(w))+w.encode("ascii")+struct.pack(">H",min(65535,uni[w])))
    for k,n in sorted(data.items()): f.write(struct.pack(">QH",k,n))
print(len(lines),len(vocab),len(data),out.stat().st_size,hashlib.sha256(out.read_bytes()).hexdigest())
