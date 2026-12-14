import os,sys,math
from collections import Counter
sys.argv=['x',os.environ['N']]
exec(open(os.environ['P'],encoding='utf-8').read().split("pal=root")[0])
names=[q.get('Name',q.get('id')) for q in root['palette']]
grid={tuple(b['pos']):names[b['state']] for b in root['blocks']}
def solid(n):
    return n is not None and n not in ('minecraft:cave_air','minecraft:air') and not any(k in n for k in ('light','flower','vine','lichen','chain','veil','portal','beam'))
eye=tuple(float(v) for v in os.environ.get('EYE','22.5,6.62,10.5').split(','))
for side,cond in (('west',lambda x:x<22),('east',lambda x:x>22)):
    glow=[p for p,n in grid.items() if n=='minecraft:sea_lantern' and cond(p[0])]
    vis=0; why=Counter()
    for gx,gy,gz in glow:
        tx,ty,tz=gx+0.5,gy+0.5,gz+0.5
        # aim at the lantern's face toward the eye
        d=math.dist(eye,(tx,ty,tz)); steps=int(d*20); hit=None
        for i in range(1,steps):
            f=i/steps; q=(math.floor(eye[0]+(tx-eye[0])*f),math.floor(eye[1]+(ty-eye[1])*f),math.floor(eye[2]+(tz-eye[2])*f))
            if q==(gx,gy,gz): break
            n=grid.get(q)
            if solid(n): hit=n; break
        if hit is None: vis+=1
        else: why[hit.split(':')[1].split('[')[0]]+=1
    print(side,'glow',len(glow),'visible',vis,'blocked by',dict(why))
trunks=Counter((p[0],p[2]) for p,n in grid.items() if 'charwood' in n); print('trunks',[k for k,v in trunks.items() if v>=6])
