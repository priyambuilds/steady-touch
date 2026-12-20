"""CPU feasibility experiment. Character encoder with CTC decoding on synthetic noisy phrases."""
from pathlib import Path
import random, torch
from torch import nn
torch.manual_seed(904)
torch.set_num_threads(4)
r=random.Random(904)
alphabet='_ abcdefghijklmnopqrstuvwxyz'
keys={c:(i+(10-len(row))/2,j) for j,row in enumerate(['qwertyuiop','asdfghjkl','zxcvbnm']) for i,c in enumerate(row)}
near={k:[z for z,(a,b) in keys.items() if 0<(a-x)**2+(b-y)**2<2.01] for k,(x,y) in keys.items()}
words=[s.split()[0] for s in Path('app/src/main/assets/english.txt').read_text().splitlines() if s and not s.startswith('#') and s.split()[0].isalpha()][:6000]
def sample(test=False):
    vocab=words[5000:] if test else words[:5000]
    ref=' '.join(r.choices(vocab,k=3))
    seq=''
    for c in ref:
        x=r.random()
        if c==' ': seq+=r.choice([' ',' ',' ','  ',''])
        elif x<.05: continue
        elif x<.12: seq+=r.choice(near[c])
        elif x<.32: seq+=c*r.randint(2,3)
        elif x<.48: seq+=c+r.choice(near[c])
        else: seq+=c
    return ref,seq
def batch(test=False):
    items=[sample(test) for i in range(64)]
    def encode(s):return torch.tensor([alphabet.index(c) for c in s])
    x=nn.utils.rnn.pad_sequence([encode(s) for _,s in items],batch_first=True)
    y=torch.cat([encode(w) for w,_ in items])
    return items,x,y,torch.tensor([len(s)*2 for _,s in items]),torch.tensor([len(w) for w,_ in items])
class Model(nn.Module):
    def __init__(self):
        super().__init__()
        self.emb=nn.Embedding(len(alphabet),20)
        self.gru=nn.GRU(20,40,batch_first=True,bidirectional=True)
        self.out=nn.Linear(80,len(alphabet)*2)
    def forward(self,x):
        z=self.out(self.gru(self.emb(x))[0])
        return z.reshape(x.size(0),-1,len(alphabet)).log_softmax(-1)
def distance(a,b):
    d=list(range(len(b)+1))
    for i,c in enumerate(a):
        t=[i+1]
        for j,k in enumerate(b): t.append(min(t[j]+1,d[j+1]+1,d[j]+(k!=c)))
        d=t
    return d[-1]
net=Model()
opt=torch.optim.AdamW(net.parameters(),lr=.008)
loss=nn.CTCLoss(zero_infinity=True)
for i in range(1150):
    _,x,y,a,b=batch()
    opt.zero_grad()
    value=loss(net(x).transpose(0,1),y,a,b)
    value.backward()
    opt.step()
    if i%200==0: print(i,value.item(),flush=True)
with torch.no_grad():
    total=before=after=exact=0
    for _ in range(10):
        items,x,_,a,_=batch(True)
        for (w,s),pred,l in zip(items,net(x).argmax(-1),a):
            out=''.join(alphabet[k] for k in torch.unique_consecutive(pred[:l]) if k)
            total+=len(w);before+=distance(s,w);after+=distance(out,w);exact+=out==w
    print('held out',total,before,after,exact,flush=True)
    torch.save(net.state_dict(),'build/sequence.pt')
# Android and JVM use the same big-endian packed weights.
import struct
with open("engine/src/main/resources/sequence-v9.bin","wb") as f:
    for param in net.parameters():
        values=param.detach().flatten().tolist()
        f.write(struct.pack(">"+str(len(values))+"f",*values))
