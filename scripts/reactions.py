"""Generate the three original offline keyboard reaction loops."""
import math
from pathlib import Path
from PIL import Image,ImageDraw

for name,bg,face in [('happy','#FFE7B2','#FFBB33'),('love','#FFE0E6','#FF7795'),('wow','#D0F2FF','#74CFFF')]:
    frames=[]
    for i in range(32):
        t=2*math.pi*i/32
        im=Image.new("RGB",(240,192),bg)
        pen=ImageDraw.Draw(im)
        ink='#171829'
        up=(1-math.cos(t))/2
        x,y=120+int(9*math.sin(t)),110-int(up*36)
        r=56+int(5*up)
        pen.ellipse((70+up*10,162,170-up*10,175),fill='#CFAF9D' if name=='happy' else '#A9A9BA')
        pen.ellipse((x-62,y-r,x+62,y+r),fill=face,outline=ink,width=4)
        for sign in (-1,1):
            cx=x+sign*24
            if name=='love':
                pen.polygon([(cx-12,y-12),(cx-10,y-21),(cx-5,y-22),(cx,y-17),(cx+6,y-22),(cx+11,y-21),(cx+12,y-12),(cx,y+1)],fill=ink)
            else:
                h=2 if i in (2,3) else 10
                pen.ellipse((cx-5,y-11-h,cx+5,y-11+h),fill=ink)
            sx=x+sign*83
            a=int(6+10*up)
            pen.polygon([(sx,y-a),(sx+3,y-3),(sx+a,y),(sx+3,y+3),(sx,y+a),(sx-3,y+3),(sx-a,y),(sx-3,y-3)],fill=ink)
        if name=='wow':
            pen.ellipse((x-12,y+7,x+12,y+22+up*15),fill=ink)
        else:
            pen.arc((x-25,y-10,x+25,y+28),12,168,fill=ink,width=5)
        frames.append(im)
    frames[0].save(Path('app/src/main/res/raw')/('reaction_'+name+'.gif'),save_all=True,append_images=frames[1:],duration=50,loop=0)
