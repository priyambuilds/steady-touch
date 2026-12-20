"""Only synthetic held-out pairs. Report aggregate counts for the aligned heads."""
from train import Flow, test, example, r, letters
import torch, struct
from torch import nn

def load(model,name,tag):
    with open("engine/src/main/resources/"+name,"rb") as f:
        assert f.read(4)==tag
        for p in model.parameters():
            p.copy_(torch.tensor(struct.unpack(">"+str(p.numel())+"f",f.read(p.numel()*4))).reshape_as(p))
        assert not f.read()
    return model.eval()

@torch.no_grad()
def compare():
    emb,gru,head=load(nn.ModuleList([nn.Embedding(28,20),nn.GRU(20,40,batch_first=True,bidirectional=True),nn.Linear(80,56)]),"all-v30.bin",b"ST13")
    flow=load(Flow(),"flow33.bin",b"ST33")
    r.seed(940203)
    torch.set_num_threads(1)
    data=[example(s) for s in test]
    clean=[[letters.index(c) for c in s] for s in test]
    for category,rows in [('mixed',data),('clean',[(x,x,[0]*len(x)) for x in clean])]:
        for name,model in [('V30',lambda x:head(gru(emb(x))[0]).chunk(2,dim=2)),('V33',flow)]:
            total=bad=outside=exact=union=0
            for x,y,z in rows:
                a,b=model(torch.tensor([x]))
                total+=len(x)
                bad+=int((a.argmax(-1)[0]!=torch.tensor(y)).sum())
                outside+=int((a.topk(4).indices[0]!=torch.tensor(y)[:,None]).all(-1).sum())
                predicted=[k for pair in zip(a.argmax(-1)[0].tolist(),b.argmax(-1)[0].tolist()) for k in pair if k]
                target=[k for pair in zip(y,z) for k in pair if k]
                exact+=predicted==target
                union+=predicted==target or x==target
            print(category,name,"first slot",total,"errors",bad,"outside top4",outside,"exact clauses",exact,"oracle plus literal",union)
if __name__=="__main__":compare()
