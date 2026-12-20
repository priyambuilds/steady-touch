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
    x=[];y=[];z=[]
    if r.random()<.25:s=s[:r.randint(4,len(s))]
    if r.random()<.23:return [letters.index(k) for k in s],[letters.index(k) for k in s],[0]*len(s)
    def add(a,b):
        x.append(letters.index(a)); y.append(letters.index(b)); z.append(0)
    direction=r.choice([(1,0),(-1,0),(0,1),(0,-1)])
    all_misses=r.random()<.58
    switch=r.choice([.0,.12,.5,1.0])
    for k in s:
        p=r.random()
        if k==" ":
            if p<.10 and x and not z[-1]: z[-1]=1
            else:
                add(k,k)
                if p>.92:add(k,"_")
            continue
        if r.random()<switch:
            direction=r.choice([(1,0),(-1,0),(0,1),(0,-1)])
        dx,dy=direction
        a,b=points[k]
        other=min(near[k],key=lambda v:(points[v][0]-a-dx)**2+(points[v][1]-b-dy)**2)
        if all_misses:
            if p<.06 and x and x[-1]!=1 and not z[-1]:z[-1]=letters.index(k)
            else:
                add(other,k)
                if p>.7:
                    if p>.86:add(r.choice([v for v in near[k] if v!=other]),"_")
                    for _ in range(r.randint(1,2)):add(other,"_")
            continue
        if p<.08 and x and x[-1]!=1 and not z[-1]:z[-1]=letters.index(k)
        elif p<.30:add(other,k)
        elif p<.41:add(other,"_");add(k,k)
        elif p<.51:add(k,k);add(other,"_");add(k,"_")
        elif p<.68:
            add(k,k)
            for _ in range(r.randint(1,2)):add(k,"_")
        else:add(k,k)
    return x,y,z

# Compact two-layer Transformer with aligned edit and insertion heads.
D=48
class Block(nn.Module):
    def __init__(self):
        super().__init__()
        self.qkv=nn.Linear(D,D*3)
        self.project=nn.Linear(D,D)
        self.norm=nn.LayerNorm(D)
        self.up=nn.Linear(D,96)
        self.down=nn.Linear(96,D)
        self.post=nn.LayerNorm(D)
    def forward(self,x,mask):
        b,n,d=x.shape
        q,k,v=self.qkv(x).view(b,n,3,3,16).permute(2,0,3,1,4)
        attention=F.scaled_dot_product_attention(q,k,v,attn_mask=mask)
        h=self.norm(x+self.project(attention.transpose(1,2).reshape(b,n,d)))
        return self.post(h+self.down(F.relu(self.up(h))))
class Flow(nn.Module):
    def __init__(self):
        super().__init__()
        self.emb=nn.Embedding(28,D)
        self.blocks=nn.ModuleList([Block(),Block()])
        self.out=nn.Linear(D,56)
    def forward(self,x):
        # Relative locality bias is independent of the padded sequence length.
        h=self.emb(x)
        indices=torch.arange(x.shape[1])
        delta=indices[:,None]-indices[None,:]
        bias=torch.stack([-(delta-offset).abs().float()*scale for offset,scale in [(-1,1.7),(1,1.7),(0,.15)]])
        mask=bias[None,:,:,:].masked_fill(x[:,None,None,:]==0,-torch.inf)
        for block in self.blocks:h=block(h,mask)
        return self.out(h).chunk(2,dim=2)
def batch(samples):
    rows=[example(s) for s in samples]
    n=max(len(q[0]) for q in rows)
    return [torch.tensor([q[i]+([0 if i==0 else -100]*(n-len(q[i]))) for q in rows]) for i in range(3)]
if __name__=="__main__":
    net=Flow()
    opt=torch.optim.AdamW(net.parameters(),lr=.003)
    weights=torch.ones(28);weights[0]=.09
    for i in range(1600):
        if i==1250:opt.param_groups[0]['lr']=.0008
        x,y,z=batch(r.choices(train,k=32))
        a,b=net(x)
        loss=F.cross_entropy(a.transpose(1,2),y)+.45*F.cross_entropy(b.transpose(1,2),z,weight=weights)
        opt.zero_grad();loss.backward();nn.utils.clip_grad_norm_(net.parameters(),1.0);opt.step()
        if i%200==0:print(i,loss.item())
    with torch.no_grad():
        raw=bad=total=0
        for j in range(0,len(test),25):
            x,y,z=batch(test[j:j+25])
            a,b=net(x)
            raw+=int(((x!=y)&(y!=-100)).sum())
            bad+=int(((a.argmax(2)!=y)&(y!=-100)).sum())
            total+=int((y!=-100).sum())
        print('aligned slot errors',raw,bad,total)
        a,b=net(torch.tensor([[letters.index(c) for c in 'please briing thhe boook']]))
        print('parity',a[0,9,10].item(),b[0,9,1].item())
        with open('.tools/flow33.bin','wb') as f:
            f.write(b'ST33')
            for p in net.parameters():
                vals=p.flatten().tolist()
                f.write(struct.pack('>'+str(len(vals))+'f',*vals))
