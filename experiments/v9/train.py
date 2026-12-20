"""Generate features first using STEADY_TRAIN=1 ./gradlew :engine:test --tests '*TrainingFixtures' --rerun-tasks"""
import torch
from torch import nn
from pathlib import Path
torch.manual_seed(901)
torch.set_num_threads(3)
rows = torch.tensor([[float(s) for s in line.split()] for line in Path('engine/build/synthetic.tsv').read_text().splitlines()])
train = rows[rows[:,0] < 10500,1:]
test = rows[rows[:,0] >= 10500,1:]
net = nn.Sequential(nn.Linear(14,24),nn.ReLU(),nn.Linear(24,8),nn.ReLU(),nn.Linear(8,1))
opt = torch.optim.AdamW(net.parameters(),lr=.006)
for epoch in range(22):
    for sample in train[torch.randperm(len(train))].split(512):
        opt.zero_grad()
        loss = nn.functional.binary_cross_entropy_with_logits(net(sample[:,:-1]).flatten(),sample[:,-1])
        loss.backward()
        opt.step()
with torch.no_grad():
    target=test[:,-1]
    result=net(test[:,:-1]).flatten().sigmoid()
    print(len(train),len(test),target.mean().item(),((result>.5)==target.bool()).float().mean().item())
    print(net(torch.zeros(14)).sigmoid().item())
with open('engine/src/main/resources/v9-repair.txt','w') as out:
    print('ST9 14 24 8',file=out)
    for param in net.parameters():
        print(*param.detach().flatten().tolist(),file=out)
