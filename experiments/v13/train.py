"""Train on public CC0 clauses. Does not read Android data or test fixtures."""
import random, bz2, re, hashlib, struct, time
from pathlib import Path
import torch
from torch import nn
from torch.nn import functional as F

torch.set_num_threads(4)
torch.manual_seed(937)
r=random.Random(9117)
path=Path(".tools/cc0-en.bz2")
assert hashlib.sha256(path.read_bytes()).hexdigest()=="5f618742ccf2485934b2f56573d6b4f61bc7a6ccc6e87e0c12ddb6a47f554cfa"
letters="_ abcdefghijklmnopqrstuvwxyz"
points={c:(i+shift,y) for y,(row,shift) in enumerate(zip(["qwertyuiop","asdfghjkl","zxcvbnm"],[0,.5,1.5])) for i,c in enumerate(row)}
near={k:[v for v,(a,b) in points.items() if 0<(x-a)**2+(y-b)**2<=1.6] for k,(x,y) in points.items()}
data=sorted(set(s for line in bz2.open(path,"rt") for s in re.split("[,.?!;:]",line.split("\t")[2].lower())
                if 12<=len(s)<=66 and re.fullmatch("[a-z]+(?: [a-z]+){2,}",s)))
r.shuffle(data)
test,train=data[:1000],data[1000:]
print("train",len(train),"held out",len(test))

def example(s):
    if r.random()<.22: s=s[:r.randint(8,len(s))]
    x=[];y=[];z=[]
    noise=r.choice([0,.12,.2,.27,.36,.44])
    def add(a,b):
        x.append(letters.index(a)); y.append(letters.index(b)); z.append(0)
    for k in s:
        if r.random()>=noise: add(k,k); continue
        p=r.random()
        if k==" ":
            if p<.26 and x and not z[-1]: z[-1]=1
            else:
                add(k,k)
                if p<.45: add(" ","_")
        elif p<.15 and x and not z[-1]:
            z[-1]=letters.index(k)
        elif p<.40: add(r.choice(near[k]),k)
        elif p<.60:
            add(r.choice(near[k]),"_");add(k,k)
        else:
            add(k,k)
            if p>.91: add(r.choice(near[k]),"_")
            for _ in range(r.randint(1,3)): add(k,"_")
    return x,y,z

def batch(samples):
    rows=[example(s) for s in samples]
    length=max(len(q[0]) for q in rows)
    return [torch.tensor([q[i]+([0 if i==0 else -100]*(length-len(q[i]))) for q in rows]) for i in range(3)]

emb=nn.Embedding(28,20,padding_idx=0)
gru=nn.GRU(20,40,batch_first=True,bidirectional=True)
head=nn.Linear(80,56)
net=nn.ModuleList([emb,gru,head])
def logits(x):
    return head(gru(emb(x))[0]).chunk(2,dim=2)
opt=torch.optim.AdamW(net.parameters(),lr=.006)
weights=torch.ones(28); weights[0]=.07
start=time.time()
for i in range(2200):
    if i==1700: opt.param_groups[0]["lr"]=.002
    x,y,z=batch(r.choices(train,k=48))
    a,b=logits(x)
    loss=F.cross_entropy(a.transpose(1,2),y)+.42*F.cross_entropy(b.transpose(1,2),z,weight=weights)
    opt.zero_grad();loss.backward();nn.utils.clip_grad_norm_(net.parameters(),1.0);opt.step()
    if i%250==0 or i==2199: print(i,round(loss.item(),4),round(time.time()-start,1))
    if i in (999,2199):
        with torch.no_grad():
            raw=bad=total=0
            for j in range(0,len(test),50):
                xx,yy,zz=batch(test[j:j+50])
                aa,bb=logits(xx)
                raw+=int(((xx!=yy)&(yy!=-100)).sum())
                bad+=int(((aa.argmax(2)!=yy)&(yy!=-100)).sum())
                total+=int((yy!=-100).sum())
            print("aligned first-slot mistakes",raw,bad,"of",total)
            line="please briing thhe boook"
            a,b=logits(torch.tensor([[letters.index(c) for c in line]]))
            print("parity",a[0,9,10].item(),b[0,9,1].item())
        target=Path("engine/src/main/resources/context-gru.bin")
        with target.with_suffix(".part").open("wb") as f:
            f.write(b"ST13")
            for p in net.parameters():
                arr=p.detach().flatten().tolist()
                f.write(struct.pack(">"+str(len(arr))+"f",*arr))
        target.with_suffix(".part").replace(target)
