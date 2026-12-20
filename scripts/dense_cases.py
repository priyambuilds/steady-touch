"""Every token is damaged independently. Keep targets out of the decoder."""
cases=[
('dense A','csn ypu meey mr im tge meerimg.\nplrase brimg ypur notrs tp tje offuce.\nwr wikl starr aftet lunvh','can you meet me in the meeting.\nplease bring your notes to the office.\nwe will start after lunch'),
('dense B','caan yoiu meeet mee inn tje meeetinng.\npleasse sennd mr tge reporrt befote lunnh.\nii wikl bringg tge cofffee','can you meet me in the meeting.\nplease send me the report before lunch.\ni will bring the coffee'),
('dense C','myy sistwr iss waitimg outsife tje librsry.\ncoild yiu brimg somw watrr tp thr kitchrn.\nww shoukd leavve earlt tomorow','my sister is waiting outside the library.\ncould you bring some water to the kitchen.\nwe should leave early tomorrow')]
for _,raw,goal in cases:
    assert len(raw.split())==len(goal.split()) and all(x!=y for x,y in zip(raw.split(),goal.split()))

import random
rows=('qwertyuiop','asdfghjkl','zxcvbnm')
points={c:(i+(10-len(row))/2,y) for y,row in enumerate(rows) for i,c in enumerate(row)}
def damage(text,seed):
    rng=random.Random(seed)
    out=''
    directions=[(-1,0),(1,0),(0,-1),(0,1)]
    for line in text.splitlines():
        for j,word in enumerate(line.rstrip('.').split()):
            if j:out+=rng.choice([' ',' ',' ',' ',' ',' ',' ','  ',''])
            while True:
                damaged=''
                dx,dy=rng.choice(directions)
                for i,c in enumerate(word):
                    if i and rng.random()<.42:dx,dy=rng.choice(directions)
                    x,y=points[c]
                    near=min((k for k in points if k!=c),key=lambda k:(points[k][0]-x-dx)**2+(points[k][1]-y-dy)**2)
                    r=rng.random()
                    damaged+= ('' if r<.10 else near if r<.36 else c*2 if r<.49 else
                               c+near+c if r<.60 else near+c if r<.70 else c)
                if damaged and sum(a!=b for a,b in zip(word,damaged))+abs(len(word)-len(damaged))>=min(2,len(word)) and word!=damaged:break
            out+=damaged
        out+=('.' if line.endswith('.') else '')+'\n'
    return out.rstrip()
goals=[cases[0][2],'we should take the train to the city.\nmy sister needs a ticket for tomorrow.\nplease call when you get home','the blue book is on the table.\ncould you bring some water to the kitchen.\nwe need to leave before dinner']
cases += [('extreme '+str(i),damage(goal,751+i),goal) for i,goal in enumerate(goals)]
fresh=['my friend found a small dog.\nwe took it to the park.\nplease bring a bowl of water',
       'the bus broke down again.\ni am waiting by the road.\ncan you pick me up soon']
cases += [('extreme fresh '+str(i),damage(goal,9207+i),goal) for i,goal in enumerate(fresh)]

# Every emitted letter differs from its intended source, including rebounds.
def displaced(text,seed,pattern):
    rng=random.Random(seed)
    axes=[(-1,0),(1,0),(0,-1),(0,1)]
    axis=axes[1]
    output=''
    for c in text:
        if c not in points:
            output+=c
            continue
        if pattern=='random' or (pattern=='bursts' and rng.random()<.26):
            axis=rng.choice(axes)
        x,y=points[c]
        order=sorted((k for k in points if k!=c),key=lambda k:(points[k][0]-x-axis[0])**2+(points[k][1]-y-axis[1])**2)
        chunk=order[0]
        if pattern!='right' and rng.random()<.3:
            chunk+=rng.choice([order[0],order[1]+order[0]])
        assert c not in chunk
        output+=chunk
    return output

other=['please call me before lunch.\nwe need to book a table.\ni will bring the cake',
       'the garden gate is open.\nmy dog ran into the street.\nhelp me find him',
       'the bus is late again.\nplease wait at the station.\ni will meet you outside']
cases += [('extreme '+name,displaced(s,3021+i,name),s) for i,(s,name) in enumerate(zip(other,['right','bursts','random']))]
cases.append(('control repetition','please wait wait for me.\ni can i can try again.\nno do not go',None))
