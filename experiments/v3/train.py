"""Generated contacts only. Run from repository root. No device data is read."""
import argparse, json, math, random, hashlib
from pathlib import Path
import numpy as np
import torch
from torch import nn
from sklearn.ensemble import HistGradientBoostingClassifier
from sklearn.linear_model import LogisticRegression

SEED=317
torch.manual_seed(SEED)
torch.set_num_threads(2)
np.random.seed(SEED)
centers={c:((10-len(row))/2+i+.5,j+.5)
         for j,row in enumerate(("qwertyuiop","asdfghjkl","zxcvbnm")) for i,c in enumerate(row)}
names="gap duration distance same offset previousOffset returnDistance previousGap dx dy".split()
abc=" abcdefghijklmnopqrstuvwxyz"

def generate(users,words):
    for person in users:
        user=random.Random(SEED+person)
        bias=user.uniform(-.22,.22),user.uniform(-.14,.14)
        tempo=user.uniform(90,320)
        jitter=user.uniform(.07,.23)
        for session in range(2):
            r=random.Random(SEED*1000+person*2+session)
            for i in range(24):
                kind=("clean","bounce","drift","mixed")[i%4]
                target=r.choice(words) if i%5 else "".join(r.choices(abc[1:],k=7))
                events=[]
                for k in target:
                    x,y=centers[k]
                    sigma=jitter*(1.55 if kind in ("drift","mixed") else 1)
                    point=(r.gauss(x+bias[0],sigma),r.gauss(y+bias[1],sigma))
                    gap=r.lognormvariate(math.log(tempo),.56)
                    events.append((point,gap,r.lognormvariate(4.55,.38),0))
                    if kind in ("bounce","mixed") and r.random()<.34:
                        for _ in range(r.choice((1,1,2,3,4))):
                            loc=(r.gauss(point[0],.31),r.gauss(point[1],.23))
                            events.append((loc,r.lognormvariate(4.34,.57),r.lognormvariate(4.16,.54),1))
                feats=[]; letters=[]; truth=[]
                a=b=None
                for p,g,d,y in events:
                    k=min(centers,key=lambda z: math.dist(p,centers[z]))
                    dist=math.dist(p,centers[k])
                    feats.append([min(g/200,3) if a else 3,min(d/180,2),
                          min(math.dist(p,a),3) if a else 3,int(bool(a) and letters[-1]==k),
                          min(dist,1),prevDist if a else 0,min(math.dist(p,b),3) if b else 3,
                          prevGap if a else 3,max(-.5,min(.5,p[0]-centers[k][0])),
                          max(-.5,min(.5,p[1]-centers[k][1]))])
                    b,a=a,p
                    prevDist=min(dist,1); prevGap=feats[-1][0]
                    letters.append(k);truth.append(y)
                yield kind,target,"".join(letters),feats,truth

def distance(x,y):
    row=list(range(len(y)+1))
    for i,a in enumerate(x):
        out=[i+1]
        for j,b in enumerate(y):
            out.append(min(out[-1]+1,row[j+1]+1,row[j]+(a!=b)))
        row=out
    return row[-1]

def data(rows):
    lengths=torch.tensor([len(x[2]) for x in rows])
    x=torch.zeros(len(rows),max(lengths),10)
    keys=torch.zeros(len(rows),max(lengths),26)
    labels=torch.full(x.shape[:2],-1.)
    for i,(_,target,raw,f,y) in enumerate(rows):
        x[i,:len(raw)]=torch.tensor(f)
        labels[i,:len(raw)]=torch.tensor(y)
        for j,c in enumerate(raw): keys[i,j,abc.index(c)-1]=1
    return x,keys,labels,lengths

class Net(nn.Module):
    def __init__(self,ctc):
        super().__init__()
        self.ctc=ctc
        self.gru=nn.GRU(36 if ctc else 10,48 if ctc else 12,batch_first=True)
        self.head=nn.Linear(self.gru.hidden_size,27 if ctc else 1)
    def forward(self,x,k):
        if self.ctc:
            x=torch.cat((x,k),2).repeat_interleave(2,dim=1)
            x[:,1::2,:]=0 # interleaved blank opportunity for adjacent equal labels
        return self.head(self.gru(x)[0])

def train(rows,d,ctc):
    x,k,y,n=d
    net=Net(ctc)
    opt=torch.optim.Adam(net.parameters(),lr=.009)
    criterion=nn.CTCLoss(blank=0)
    for epoch in range(14 if ctc else 9):
        for idx in torch.randperm(len(rows)).split(96):
            logits=net(x[idx],k[idx])
            if ctc:
                targets=[rows[i][1] for i in idx.tolist()]
                expected=torch.tensor([abc.index(c) for word in targets for c in word])
                loss=criterion(logits.log_softmax(-1).transpose(0,1),expected,n[idx]*2,
                               torch.tensor(list(map(len,targets))))
            else:
                keep=y[idx]>=0
                loss=nn.functional.binary_cross_entropy_with_logits(logits.squeeze(-1)[keep],y[idx][keep])
            opt.zero_grad(); loss.backward(); opt.step()
    return net.eval()

def metrics(rows,outputs,drops=None):
    def cer(idx):
        return round(100*sum(distance(rows[i][1],outputs[i]) for i in idx)/
                     sum(len(rows[i][1]) for i in idx),2)
    stats={"cer":cer(range(len(rows))),"by_condition":{k:cer([i for i,r in enumerate(rows) if r[0]==k])
          for k in ("clean","bounce","drift","mixed")}}
    if drops is not None:
        y=np.concatenate([r[4] for r in rows]).astype(bool)
        stats.update(recall=round(float(drops[y].mean()),4),false_removal=round(float(drops[~y].mean()),4))
    return stats

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--export",action="store_true",help="Write experimental JVM model and fixture")
    args=parser.parse_args()
    splits=[list(generate(range(32),"green noon red letters school train later lamp bookkeeper pen street dog".split())),
            list(generate(range(32,40),"blue class zoo write tomorrow road".split())),
            list(generate(range(40,48),"happy steel apple rain yellow kettle board".split()))]
    tr,va,te=map(data,splits)
    xt=tr[0][tr[2]>=0].numpy(); yt=tr[2][tr[2]>=0].numpy()
    logit=LogisticRegression(max_iter=400).fit(xt,yt)
    tree=HistGradientBoostingClassifier(max_iter=60,random_state=SEED).fit(xt,yt)
    gru=train(splits[0],tr,False)
    ctc=train(splits[0],tr,True)
    report={"seed":SEED,"source":"synthetic","sessions":[64,16,16],"samples":list(map(len,splits))}
    with torch.no_grad():
        def score(net,d):
            x,k,y,_=d
            values=(net.predict_proba(x[y>=0].numpy())[:,1] if net is not gru else
                    net(x,k).squeeze(-1).sigmoid()[y>=0].numpy())
            return values
        rows=splits[-1]
        report["raw"]=metrics(rows,[r[2] for r in rows])
        for name,net in (("logistic",logit),("trees",tree),("gru",gru)):
            v=score(net,va)
            truth=va[2][va[2]>=0].numpy().astype(bool)
            candidates=np.linspace(.25,1,151)
            threshold=min(candidates,key=lambda t:4*((v>=t)&~truth).sum()+((v<t)&truth).sum())
            drops=score(net,te)>=threshold
            offsets=np.cumsum([len(r[2]) for r in rows])[:-1]
            out=["".join(c for c,b in zip(r[2],part) if not b)
                 for r,part in zip(rows,np.split(drops,offsets))]
            report[name]=dict(threshold=round(threshold,4),**metrics(rows,out,drops))
        paths=ctc(te[0],te[1]).argmax(-1)
        outputs=[]
        for path,n in zip(paths,te[3]):
            ids=torch.unique_consecutive(path[:n*2]).tolist()
            outputs.append("".join(abc[c] for c in ids if c))
        report["gru_ctc"]=metrics(rows,outputs)
        if args.export:
            # PyTorch GRU gate order is reset, update, new. Plain text, no executable pickle.
            buf="ST3 1 10 12\n"+" ".join(names)+"\n"
            for t in gru.parameters():
                buf+=" ".join(format(v,".9g") for v in t.flatten().tolist())+"\n"
            folder=Path("engine/src/main/resources")
            folder.mkdir(parents=True,exist_ok=True)
            (folder/"v3-gru.txt").write_text(buf)
            report["sha256"]=hashlib.sha256(buf.encode()).hexdigest()
            folder=Path("engine/src/test/resources")
            folder.mkdir(parents=True,exist_ok=True)
            trees=["ST3 trees 1",str(float(tree._baseline_prediction[0,0]))]
            for predictor in tree._predictors:
                nodes=predictor[0].nodes
                trees.append(str(len(nodes)))
                for node in nodes:
                    trees.append(" ".join(str(node[k]) for k in ("feature_idx","num_threshold","left","right","value","is_leaf")))
            treebuf="\n".join(trees)+"\n"
            Path("engine/src/main/resources/v3-tree.txt").write_text(treebuf)
            report["trees_sha256"]=hashlib.sha256(treebuf.encode()).hexdigest()
            # Fixed simulated probes only, never device observations.
            probes=xt[::37]
            (folder/"v3-tree-golden.txt").write_text("".join(" ".join(map(str,x.tolist()+[p]))+"\n"
                for x,p in zip(probes,tree.predict_proba(probes)[:,1])))
            with (folder/"v3-synthetic.tsv").open("w") as replay:
                for kind,target,raw,features,labels in rows:
                    seq=["%.7f,%.7f,%d,%d"%(x[8],x[9],round(x[0]*200),round(x[1]*180)) for x in features]
                    print(kind,target,raw,*seq,sep="\t",file=replay)
            ref=gru(tr[0][:1],tr[1][:1]).sigmoid()[0,:,0]
            (folder/"v3-golden.txt").write_text("".join(" ".join(map(str,f+[p]))+"\n"
                for f,p in zip(splits[0][0][3],ref.tolist())))
    print(json.dumps(report,indent=2))

if __name__=="__main__":
    main()
