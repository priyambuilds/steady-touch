"""Synthetic alignment training. Run at repository root with torch 2.5.1 CPU."""
import math
import random
from pathlib import Path
import torch
from torch import nn

torch.manual_seed(603)
torch.set_num_threads(3)
rng = random.Random(603)
points = {k: (i+(10-len(row))/2+.5,j+.5)
          for j,row in enumerate(['qwertyuiop','asdfghjkl','zxcvbnm']) for i,k in enumerate(row)}
near = {k:[j for j in points if 0<math.dist(points[j],points[k])<1.5] for k in points}
vocab = [s.split()[0] for s in Path('app/src/main/assets/english.txt').read_text().splitlines()
         if s and not s.startswith('#') and 3<=len(s.split()[0])<=11]
rng.shuffle(vocab)

def example(word):
    xs,ys=[],[]
    last=None
    speed=rng.uniform(.6,1.7)
    noise=rng.uniform(0,.6)
    for key in word:
        count=1+(rng.choice([1,1,2,3,4]) if rng.random()<noise else 0)
        for i in range(count):
            k=rng.choice(near[key]) if rng.random() < (.46 if i else .07) else key
            duration=rng.choice([0,rng.randint(40,145)])
            gap=int(speed*(rng.uniform(10,135) if i else rng.uniform(40,295)))
            x,y=points[k]
            x+=rng.uniform(-.4,.4)
            y+=rng.uniform(-.35,.35)
            prev,px,py=last or ('',x,y)
            xs.append([min(2,gap/200) if last else 2,duration/150,
                       min(3,math.hypot(x-px,y-py)),float(k==prev),
                       min(3,math.dist(points[k],points[prev])) if prev else 3,
                       math.dist(points[k],(x,y)),float(not last)])
            ys.append(float(i>0))
            last=k,x,y
    return torch.tensor(xs),torch.tensor(ys)

def batch(words,n):
    x,y=zip(*(example(rng.choice(words)) for _ in range(n)))
    pad=nn.utils.rnn.pad_sequence
    return pad(x,batch_first=True),pad(y,batch_first=True,padding_value=-1)

gru=nn.GRU(7,16,batch_first=True)
head=nn.Linear(16,1)
opt=torch.optim.Adam([*gru.parameters(),*head.parameters()],lr=.009)
def score(x,y):
    logits=head(gru(x)[0]).squeeze(-1)
    return logits[y>=0],y[y>=0]

for step in range(500):
    logits,y=score(*batch(vocab[2000:],96))
    loss=nn.functional.binary_cross_entropy_with_logits(logits,y)
    opt.zero_grad()
    loss.backward()
    opt.step()
with torch.no_grad():
    x,y=batch(vocab[:2000],1500)
    logits,target=score(x,y)
    print('held out contacts',len(target),'correct',int(((logits>0)==target).sum()),
          'majority baseline',int((target==0).sum()))
    print('parity',x[0,:2].tolist(),head(gru(x[:1,:2])[0]).sigmoid().flatten().tolist())
with Path('engine/src/main/resources/v6-alignment.txt').open('w') as out:
    print('ST6 7 16',file=out)
    for tensor in [*gru.parameters(),*head.parameters()]:
        print(*(format(v,'.9g') for v in tensor.detach().flatten().tolist()),file=out)
