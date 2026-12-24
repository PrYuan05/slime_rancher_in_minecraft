"""The long road to the Grey Labyrinth's core (SR2 zoneLabyrinthCorePath) at 70%: core_road_shape.npz -> sr2_bld/core_road*.nbt

core_road_shape.npz is what was measured from SR2's scene: solids by kind (hills, crystals, far ruins at whole blocks; masonry,
trim, bridges, pillars, pipes at half blocks), the colour of the ground, the place of every plant, pillar and shard, and the
way across the hills. Here:
  core_road            start, bell tower, islands, ring gates, last hill, hall up to the portal
  core_road_bridge1/2  the two stone bridges; they rise when the rainbow ball outside the switch room's well is pressed, not by the bell tower's button
  core_road_scenery    great crystals and far ruins, only to look at
Stand-ins (gold inlay, ring gates, white crystals, portal frame) wait for their own models; the great ball and the floating shards
are only written down in core_road_mechs.json.

Run from the root of the repo: python -I scripts/sr2/core_road_70.py [--out=<folder>] [--scenery=<file>] [--pickle=<file>]
     --scenery: keeps the crystals there between runs, they take the longest
"""
import glob,json,math,os,re,sys,time
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage as nd
import sr2_building, check_building
HERE=os.path.dirname(os.path.abspath(__file__)); BLD=check_building.BLD
Zf=np.load(os.path.join(HERE,'core_road_shape.npz')); SH=tuple(Zf['shape']); LO=Zf['lo']; PARTS=json.loads(Zf['parts'].tobytes()); COL=Zf['colour']
M='mcslime:'; L=M+'labyrinth_'
STONE=L+'sky_smooth'; BRICK=L+'sky_coursing'; PAVE=L+'cream_brick'; BAND=L+'sky_copper_band'; CLIFF=M+'sr2_soft_rock_light'; FAR=L+'dusk_brick'
GRASS={1:L+'teal_moss',2:L+'teal_moss',3:M+'starlight_blue_grass',4:M+'ruby_grass_block',5:M+'dream_grass_block',6:L+'teal_moss',7:L+'teal_moss'}
MID=60   # x of the axis: cells x and 120-x answer each other
G={}; log={}; HAND=[None]
def full_grid(k): return np.unpackbits(Zf[k])[:SH[0]*SH[1]*SH[2]].reshape(SH).astype(bool)
def half_grid(k): n=[2*s for s in SH]; return np.unpackbits(Zf[k])[:n[0]*n[1]*n[2]].reshape(n).astype(bool)
def two(V): return V.reshape(SH[0],2,SH[1],2,SH[2],2)
def shell(m): return m&~nd.binary_erosion(m,border_value=1)
def at(i): return tuple(int(a+b) for a,b in zip(i,LO))
def ix(x,y,z): return x-LO[0],y-LO[1],z-LO[2]
def mirror(V,h=1):
    """the last hall's terraces are the same on both sides: z < -351, up to 32 blocks from the axis"""
    z1=(-351-LO[2])*h; n=32*h; c=(MID-LO[0])*h+(h-1)*1   # block: i' = 2c-i ; half: h' = 4*120+1-h
    a=np.arange((MID-32-LO[0])*h,(MID+33-LO[0])*h); b=(2*(MID-LO[0])+1)*h-1-a
    W=V.copy(); W[a,:,:z1]=V[a,:,:z1]|V[b,:,:z1]; return W
def tidy(m,keep=None,rounds=2):
    for _ in range(rounds):
        n=sum(np.roll(m,s,a).astype('i1') for a in range(3) for s in(1,-1)); m=(m&(n>1))|(~m&(n>4))
    return m
C1=nd.generate_binary_structure(3,1)
def drop(m,small):
    l,n=nd.label(m); s=np.bincount(l.ravel()); s[0]=0; return m&(s[l]>=small)
def put(mask,block):
    I=np.argwhere(mask)
    for i in I: G[at(i)]=block if isinstance(block,str) else block(tuple(i))
# ---------- scenery: crystals, far ruins
# SR2 names every natural rock mtnRock..: ice, ice with gold edges, plain rock, and all of them look blue violet in the game. Broken arches, towers and
# pillars have other names (Arch.., labyBlock.., labyBuilding.., Pillar.., ruinDoorFrame..): they are in far() and stay stone.
RAMP=[(t,L+f'crystal_rock_{n}') for n,t in enumerate((4,6,8,10,12,15),1)]   # up to which step: foot .. tip
def crystals():
    """one colour runs from the foot of a rock to its tip, in whole bands; tone (1-15) is measured along every rock by itself"""
    tone=Zf['tone']; name=np.array([next(b for t,b in RAMP if i<=t) for i in range(16)])
    for k in(1,2,3):
        m=full_grid(f'crystal{k}'); m[42-LO[0]:79-LO[0],80-LO[1]:125-LO[1],-436-LO[2]:-351-LO[2]]&=False if k==3 else True; m=drop(tidy(m),40)
        if k==3:      # the rock behind the island: the greenhouse's round wall and its pillars stand there now
            l,_=nd.label(m); m&=l!=l[ix(165,60,-120)] if l[ix(165,60,-120)] else True
        s=shell(m)
        i=nd.distance_transform_edt(tone==0,return_distances=False,return_indices=True) if k==1 else i   # cells tidy() has added: as their neighbour
        for c in np.argwhere(s): G[at(c)]=str(name[tone[tuple(i[:,c[0],c[1],c[2]])]])
        log[f'crystal{k}']=int(s.sum())
def far():
    m=full_grid('far'); m[60-LO[0]:88-LO[0],60-LO[1]:90-LO[1],-276-LO[2]:-258-LO[2]]=False; m=drop(tidy(m),60); s=shell(m); put(s,FAR); log['far']=int(s.sum())
# ---------- islands
def hills():
    m=full_grid('hills'); m=drop(m,30); H=np.where(m.any(1),SH[1]-1-np.argmax(m[:,::-1],1),-1)
    # tops: no single bumps or pits
    for _ in range(3):
        N=np.stack([np.roll(H,s,a) for s,a in((1,0),(-1,0),(1,1),(-1,1))]); hi=N.max(0); 
        T=np.where((H>=0)&(H>hi)&(hi>=0),hi,H); near=np.where(abs(N-T)<=2,N,-9); srt=np.sort(near,0); T=np.where((T>=0)&(srt[1]>T),srt[1],T); H=T
    y=np.arange(SH[1])[None,:,None]; col=H[:,None,:]; m=(m|((y<=col)&(y>col-3)&(col>=0)))&(y<=col)
    s=shell(m); c=COL.copy(); 
    near=nd.maximum_filter(H,7); g2=nd.binary_opening((H>=0)&(H>=near-4),np.ones((3,3))); l2,n2=nd.label(g2); sz=np.bincount(l2.ravel()); sz[0]=0; g2=sz[l2]>=40; top=(y==col)&m&g2[:,None,:]; put(s&~top,CLIFF)
    cc=np.zeros_like(c)      # colours: whole patches, no specks
    f=np.stack([nd.gaussian_filter((c==k).astype('f4'),1.6) for k in range(1,8)]); cc=f.argmax(0)+1
    put(top,lambda i:GRASS[int(cc[i[0],i[2]])]); log['hills']=int(s.sum()); return m,H,cc
# ---------- buildings
def built():
    K={k:mirror(half_grid(f'built{k}'),2) for k in(1,2,4,5,9,10)}; V=np.zeros([2*s for s in SH],'u1')
    for k in(10,9,1,2,5,4): V[K[k]]=k
    tr=mirror(half_grid('trim'),2); B=two(V); n=B.astype(bool).sum((1,3,5)); lo=(B[:,:,:,0]>0).sum((1,3+1-0)) if 0 else (two(V>0)[:,:,:,0].sum((1,4))); up=two(V>0)[:,:,:,1].sum((1,4))
    X=np.arange(SH[0])[:,None,None]+LO[0]; Y=np.arange(SH[1])[None,:,None]+LO[1]; Z_=np.arange(SH[2])[None,None,:]+LO[2]; dx=abs(X-60)
    hand=((X>=14)&(X<=36)&(Z_>=-36)&(Y>=70))|((np.hypot(X-63.5,Z_-(-80.5))<16.5)&(Y>=70)&(Y<88)&(np.hypot(X-63.5,Z_+57)>15.6))|((X>=39)&(X<=54)&(Z_>=-87)&(Z_<=-66)&(Y>=68)&(np.hypot(X-63.5,Z_+57)>15.6))|((np.hypot(X-63.5,Z_-(-80.5))<17)&(Y>=33)&(Y<=70)&(np.hypot(X-63.5,Z_+57)>16.5))
    hall=(Z_<-352)&(dx<=18)&(((Y>86)&(Y<112))|((Y>=112)&(Y<119)&(dx<=10)))&(Z_>-450); gates=((Z_>=-165)&(Z_<=-157)&(((X>=65)&(X<=73))|((X>=45)&(X<=53)))&(Y>=66)&(Y<=87))|((Z_>=-240)&(Z_<=-226)&(X>=54)&(X<=82)&(Y>=60))|((Z_>=-275)&(Z_<=-260)&(X>=62)&(X<=85)&(Y>=62))
    off=hall|gates|hand; HAND[0]=hand; n[off]=0; lo[off]=0; up[off]=0
    full=(n>=5)&(up>=2); full=tidy(full); full=drop(full,8)
    slab=(lo>=3)&(up<=1)&~full&np.roll(full,1,1)
    flat=B.transpose(0,2,4,1,3,5).reshape(*SH,8); kind=flat.max(-1)
    kind=np.where(full&(kind==0),5,kind)
    top=full&~np.roll(full,-1,1)
    NAME={1:STONE,2:BRICK,4:STONE,5:STONE,9:STONE,10:L+'sky_ashlar'}
    t=two(tr).sum((1,3,5)); band=full&(t>=2); s=shell(full); side=s.copy()
    for z0 in range(0,SH[2]):
        pass
    B2=np.zeros_like(band); st=np.ones((3,3),bool); far_=(Z_<-398)&True
    for y in range(SH[1]):      # a band goes all the way round its course or is not there
        a=s[:,y]
        if not band[:,y].any(): continue
        l,c=nd.label(a&~(full[:,y]&nd.binary_erosion(full[:,y])),st); tot=np.bincount(l.ravel(),minlength=c+1); hit=np.bincount(l[band[:,y]],minlength=c+1); ok=(hit>=.4*tot)&(tot>=8); ok[0]=False; B2[:,y]=ok[l]
    band=np.where(np.broadcast_to(far_,band.shape),band,B2)&s
    def what(i):
        k=int(kind[i])
        if band[i]: return BAND
        if top[i] and k in(1,2,4,5): return PAVE
        return NAME[k]
    put(s,what); put(slab,lambda i:(PAVE if kind[i] in(4,5) else STONE)+'_slab[type=bottom,waterlogged=false]')
    log['built']=int(s.sum()); log['slab']=int(slab.sum()); log['band']=int((s&band).sum()); return full,slab
def rails(solid):
    r=two(mirror(half_grid('built6'),2)).sum((1,3,5)).sum(1); foot=two(mirror(half_grid('built6'),2)).any((1,3,5)); on=(r>=3)
    n=0
    for i,k in np.argwhere(on):
        ys=np.flatnonzero(foot[i,:,k]); 
        for y in range(max(ys[0]-1,1),ys[-1]+2):
            if solid[i,y-1,k] and not solid[i,y,k]: G[at((i,y,k))]=STONE; n+=1; break
    log['rail']=n

# ---------- laid by hand from SR2's measures: the hall's terraces, the ring gates, the two bridges
def cells(x0,x1,z0,z1):
    for x in range(x0,x1+1):
        for z in range(z0,z1+1): yield x,z
def rrect(x0,x1,z0,z1,r):
    """how deep a cell's middle lies inside a rounded box, blocks"""
    def f(x,z):
        x+=.5; z+=.5; qx=max(x0+r-x,x-x1+r,0); qz=max(z0+r-z,z-z1+r,0)
        return r-math.hypot(qx,qz) if qx or qz else min(x-x0,x1-x,z-z0,z1-z)
    f.box=(math.floor(x0),math.ceil(x1),math.floor(z0),math.ceil(z1)); return f
def disc(cx,cz,r):
    f=lambda x,z:r-math.hypot(x+.5-cx,z+.5-cz); f.box=(math.floor(cx-r),math.ceil(cx+r),math.floor(cz-r),math.ceil(cz+r)); return f
def clear(f,y0,y1,keep=()):
    for x,z in cells(*f.box):
        if f(x,z)>0:
            for y in range(y0,y1):
                if G.get((x,y,z),'') and not any(k(x,z)>0 for k in keep): G.pop((x,y,z))
def terrace(f,floor,bowl=(0,0,1,1,2,4),gap=None,top=PAVE,rim=True,solid=None):
    """floor: where the feet stand; under it the round-bellied body; a rim one block high with openings"""
    for x,z in cells(*f.box):
        d=f(x,z)
        if d<=0: continue
        G[x,floor-1,z]=BAND if d<=1 else top
        for i,q in enumerate(bowl):
            if d>q: G[x,floor-2-i,z]=STONE
        if solid:
            for y in range(solid,floor-1-len(bowl)):
                if bowl[-1]<d: G[x,y,z]=STONE
        if rim and d<=1 and not (gap and gap(x,z)): G[x,floor,z]=STONE
def basin(cx,cz,r,y,inside,high=1):
    f=disc(cx,cz,r)
    for x,z in cells(*f.box):
        d=f(x,z)
        if d<=0: continue
        for h in range(high+1): 
            if d<=1: G[x,y+h,z]=STONE if h<high else PAVE
            elif h<high: G[x,y+h,z]=inside
def slab(b): return b+'_slab[type=bottom,waterlogged=false]'
def step(x,z,h,block=PAVE,under=STONE,deep=2):
    """a tread whose top is at h (halves allowed)"""
    y=math.floor(h)
    if h-y>=.5: G[x,y,z]=slab(block)
    else: G.pop((x,y,z),None)
    G[x,y-1,z]=block
    for i in range(deep): G.setdefault((x,y-2-i,z),under)
C=60.5
def curved(f0,z_of,lo,hi):
    pass
def hall():
    wide=rrect(46,75,-381,-364,5); two_=disc(C,-387.5,10.5); three=disc(C,-401.5,12); wing=rrect(44,77,-420,-404,5); high=rrect(50,71,-426,-410,5)
    pool1=disc(C,-374.5,3.5); pool2=disc(C,-389.5,3.5)
    for f,y in((wide,94),(two_,97),(three,102),(wing,108),(high,112)): clear(f,y,y+9 if f is not wing else 112,(pool1,pool2) if f in(wide,two_,three) else ())
    terrace(wide,95,top=L+'teal_moss',gap=lambda x,z:abs(x-60)<=3 and z>-372 or z<-377 and abs(x-60)<9)
    terrace(two_,98,(0,0,0,0,1,1,1,2),gap=lambda x,z:z>-383 and 4<=abs(x-60)<=9 or z<-389,solid=88)
    terrace(three,103,(0,0,0,0,1,1,1,2,2),top=PAVE,gap=lambda x,z:z>-392 and abs(x-60)<9 or z<-404 or abs(x-60)<=4,solid=90)
    for z in(-362,-363): 
        for x in range(57,64): step(x,z,94+(.5 if z==-363 else 0))
    # wings: planted beds, a wall planter in front
    terrace(wing,109,top=L+'teal_moss',gap=lambda x,z:abs(x-60)<=4)
    terrace(high,113,gap=lambda x,z:abs(x-60)<=4)
    for x,z in cells(48,73,-380,-365):       # the round inlay in the lawn, and the way in
        q=math.hypot(x+.5-C,z+.5+371.5)
        if G.get((x,94,z))==L+'teal_moss':
            if 5.6<=q<6.7: G[x,94,z]=BAND
            elif abs(x-60)<=1 and z>-366 : G[x,94,z]=PAVE
    # curved stairs, one each side: up round the pool from the wide terrace, then round the crystal bed
    def spiral(cz,r0,r1,a0,a1,h0,h1):
        for x,z in cells(44,76,-396,-364):
            u,v=abs(x+.5-C),z+.5-cz; r=math.hypot(u,v)
            if not r0<=r<r1: continue
            a=math.degrees(math.atan2(-v,u))       # 0 at the side, 90 at the back
            if a0<=a<=a1:
                q=(a-a0)/(a1-a0); n=round((h1-h0)*2); h=h0+min(n,int(q*(n+0))+1)/2; step(x,z,h,PAVE,STONE,3)
                for y in range(int(h)+1,int(h)+4): G.pop((x,y,z),None)
            elif a1<a<=a1+45:
                step(x,z,h1,PAVE,STONE,3)
                for y in range(h1,h1+4): G.pop((x,y,z),None)
    spiral(-374.5,4,8,-20,62,95,98)
    spiral(-389.5,4,8,-62,26,98,103)
    basin(C,-374.5,3.5,95,M+'sr2_soft_rock_light'); basin(C,-389.5,3.5,98,M+'sr2_soft_rock_light',2)
    # the great stair: two flights with a wall between, 103 to 113
    for i,z in enumerate(range(-393,-413,-1)):
        h=103+(i+1)/2
        for x in range(56,65):
            if x in(56,60,64):
                top=math.floor(h)+(1 if x!=60 else 0)
                for y in range(102,top+1): G[x,y,z]=STONE
            else:
                step(x,z,h,PAVE,STONE,2)
            for y in range(math.floor(h)+2,math.floor(h)+6): G.pop((x,y,z),None)
    for x,z in cells(56,64,-447,-426):       # gangway to the portal
        G[x,112,z]=BAND if x in(56,64) else PAVE; G[x,111,z]=STONE
    portal()
def portal():
    for z in(-434,-435,-436,-437,-438,-439):
        h=114 if z<=-435 else 113.5
        for x in range(57,64): step(x,z,h,PAVE,STONE,1)
    for z in(-437,-438):
        for x in range(56,65):
            for y in range(114,123):
                d=abs(x-60)
                if y==121 or (y==122 and d<=4): G[x,y,z]=STONE
                elif y<121 and d>=3+(y in(114,115,120)): G[x,y,z]=STONE
                elif d<=4 and z==-438: G[x,y,z]=M+'ss_rift_seal'
def ring_gate(cx,cy,cz,R,r,deep):
    for x in range(int(cx-R)-1,int(cx+R)+2):
        for y in range(int(cy-R)-1,int(cy+R)+2):
            q=math.hypot(x+.5-cx,y+.5-cy)
            if r<=q<R:
                for k in range(deep): G[x,y,cz+k]=BAND if (q>=R-1 or q<r+1) and 0<k<deep-1 else STONE
BR={}
def bridge(name,z0,z1,ends):
    """the deck follows SR2's: middle line and height read slice by slice; stone edges, two inlaid strips, a pale one between"""
    V=half_grid('bridge'); zz=np.arange(z0,z1+1); cx=[];hy=[];ok=[]
    for z in zz:
        k=2*(z-LO[2]); s=V[:,:,k:k+2].any(2); xs=np.flatnonzero(s.any(1))
        if not len(xs): cx.append(np.nan);hy.append(np.nan);continue
        tops=[np.flatnonzero(s[i])[-1] for i in xs]; cx.append((xs[0]+xs[-1]+1)/4+LO[0]); hy.append(np.median(tops)/2+.5+LO[1])
    cx=np.array(cx);hy=np.array(hy); g=~np.isnan(cx); cx=np.interp(zz,zz[g],cx[g]); hy=np.interp(zz,zz[g],hy[g])
    cx=nd.gaussian_filter1d(cx,2.5,mode='nearest'); hy=nd.gaussian_filter1d(hy,2.5,mode='nearest'); sl=np.gradient(cx); b={}
    print(name,[(int(z),round(float(c),1),round(float(h),1)) for z,c,h in zip(zz[::6],cx[::6],hy[::6])])
    hh=np.round(hy*2)/2
    for i,z in enumerate(zz):
        cs=1/math.hypot(1,sl[i])
        for x in range(int(cx[i])-9,int(cx[i])+10):
            d=abs(x+.5-cx[i])*cs
            if d>=5: continue
            h=hh[i]; y=math.floor(h); half=h-y>=.5; bl=STONE if d>=4 else PAVE if d<1.05 else BAND
            if half: b[x,y,z]=slab(bl)
            b[x,y-1,z]=bl if not half else STONE
            if d>=4 : 
                if half: b[x,y,z]=STONE
                else: b[x,y,z]=slab(STONE)
            b[x,y-2,z]=STONE
            if d<4: b[x,y-3,z]=STONE
    BR[name]=b; return b

def down(f,y0,y1,block=STONE):
    """a body: only its outside is laid"""
    for x,z in cells(*f.box):
        if 0<f(x,z)<=1.45:
            for y in range(y0,y1): G[x,y,z]=block
def lay_floor(f,floor,top=PAVE,edge=BAND):
    for x,z in cells(*f.box):
        d=f(x,z)
        if d>0:
            G[x,floor-1,z]=edge if d<=1 else top
            for y in range(floor,floor+3):
                if G.get((x,y,z),'').startswith((L+'teal',M+'sr2_soft',M+'starl',M+'ruby')): G.pop((x,y,z))
def rim(f,floor,gap,block=STONE):
    for x,z in cells(*f.box):
        if 0<f(x,z)<=1 and not gap(x,z): G[x,floor,z]=block
def flight(x0,x1,z0,h0,h1,dz,walls=True):
    """a straight stair along z in half steps from h0 (first tread one half away) to h1; low walls beside it"""
    n=round(abs(h1-h0)*2); s=1 if h1>h0 else -1
    for i in range(n):
        z=z0+dz*i; h=h0+s*(i+(1 if s>0 else 0))/2
        for x in range(x0,x1+1): 
            for y in range(math.floor(h)+(1 if h%1 else 0),math.floor(h)+4): G.pop((x,y,z),None)
            step(x,z,h,PAVE,STONE,3)
        if walls:
            for x in(x0-1,x1+1):
                for y in range(math.floor(h)-4,math.floor(h)+1): G[x,y,z]=STONE
def start():
    s1=disc(26.5,-7,7.5); s2=disc(25,-19.5,8.5); land=rrect(22,34,-1,6,3)
    for f,y in((land,86),(s1,82),(s2,78)): lay_floor(f,y,L+'teal_moss' if f is not land else PAVE); down(f,72 if f is s2 else 76,y-1)
    rim(land,86,lambda x,z:z<0 or z>3 and 24<=x<=31); rim(s1,82,lambda x,z:z>-3 and 22<=x<=31 or z<-11 and 21<=x<=30); rim(s2,78,lambda x,z:z>-14 and 21<=x<=30 or z<-24 and 20<=x<=29)
    flight(23,30,-1,86,82,-1); flight(22,29,-11,82,78,-1); flight(21,28,-26,78,72.5,-1)
def tower():
    """the golden bell's tower: a clean round wall round SR2's own room"""
    cx,cz=63.5,-56.5
    for x in range(46,81):
        for z in range(-74,-40):
            r=math.hypot(x+.5-cx,z+.5-cz)
            if 13.6<=r<15.6:
                door=z<-60 and abs(x-63)<=2
                for y in range(49,105):
                    if door and 78<=y<=84: G.pop((x,y,z),None); continue
                    if r<14.6 and 77<y<100: G[x,y,z]=BAND if y==88 else STONE; continue
                    if r>=14.6 or y in(49,76,77,104): G[x,y,z]=BAND if y in(66,77,90,103) and not(door and y==77) else STONE
    wide=disc(cx,-80.5,15.5); inner=disc(cx,-69,14.5)
    out=lambda x,z:math.hypot(x+.5-cx,z+.5-cz)<15.6
    W=lambda x,z:-1 if out(x,z) else wide(x,z); W.box=wide.box
    for x,z in cells(*wide.box):
        d=W(x,z)
        if d<=0: continue
        for y in range(76,80): 
            if not G.get((x,y,z),'').startswith(L+'violet'): G.pop((x,y,z),None)
        k=inner(x,z)
        if k>1: G[x,76,z]=STONE; G[x,77,z]=PAVE if k>2 else BAND
        elif k>0: G[x,75,z]=STONE; G[x,76,z]=PAVE; G[x,77,z]=slab(PAVE)
        elif k>-1: G[x,75,z]=STONE; G[x,76,z]=PAVE
        elif k>-2: G[x,75,z]=PAVE; G[x,76,z]=slab(PAVE)
        else: G[x,75,z]=BAND if wide(x,z)<=1 else PAVE
        if d<=1.45 and wide(x,z)<=1.45:
            for y in range(46,75): G[x,y,z]=STONE
            G[x,66,z]=BAND
        if wide(x,z)<=1 and z<-86 : G[x,76,z]=STONE
    # up from the blue island: ten half steps toward the tower
    for i in range(10):
        x=39+i; h=71.5+i/2
        for z in range(-81,-72):
            for y in range(math.floor(h),math.floor(h)+5): G.pop((x,y,z),None)
            step(x,z,h,PAVE,STONE,3)
        for z in(-82,-72):
            for y in range(67,math.floor(h)+1): G[x,y,z]=STONE
    for x,z in cells(49,56,-86,-68):
        if not out(x,z) and G.get((x,75,z)) is None: G[x,75,z]=PAVE; G[x,74,z]=STONE
def bell_room():
    """inside the tower: a round floor with a gold ring round the pit the bell hangs over, the button on a dais across from the door, a dome"""
    cx,cz=63.5,-56.5
    for x in range(48,80):
        for z in range(-72,-41):
            r=math.hypot(x+.5-cx,z+.5-cz)
            if r>=13.6: continue
            for y in range(62,104): G.pop((x,y,z),None)
            if r>=6.5: G[x,77,z]=PAVE; G[x,76,z]=STONE
            if 6.5<=r<7.7:
                for y in range(66,76): G[x,y,z]=STONE
                G[x,77,z]=BAND
            if r<7.7: G[x,65,z]=STONE
            h=89+round(9*math.sqrt(max(0,1-(r/14.2)**2))); G[x,h,z]=STONE
            for y in range(h+1,98): 
                if r>11: G[x,y,z]=STONE
            if r>=12.4 : 
                for y in range(h,91): G[x,y,z]=STONE
                if h<=91: G[x,90,z]=BAND
            if r<1.1: G[x,h,z]=BAND
    # out of the pit again on foot: one turn of half steps along its wall, up to the side of the door
    for x in range(56,71):
        for z in range(-64,-49):
            r=math.hypot(x+.5-cx,z+.5-cz)
            if 4.4<=r<6.5:
                t=((math.degrees(math.atan2(x+.5-cx,-(z+.5-cz)))-20)%360)/330; h=min(78,66+round(24*t)/2)
                step(x,z,h,PAVE,STONE,1)
                for y in range(66,math.ceil(h)-1): G[x,y,z]=STONE
    dais=disc(63.5,-47.5,4.6)
    for x,z in cells(*dais.box):
        if dais(x,z)>0 and math.hypot(x+.5-cx,z+.5-cz)<13.6: 
            G[x,77,z]=STONE; G[x,78,z]=BAND if dais(x,z)<=1 else PAVE
    for part in range(20):       # labyrinth_floor_button, 4 x 4 with 2 x 2 over it
        x,z=(1+part%2,1+(part-16)//2) if part>=16 else (part%4,part//4)
        G[62+x,79+part//16,-50+z]=f'{L}floor_button[facing=north,part={part},press=up]'
    # eight half-round piers against the wall
    for k in range(8):
        a=math.radians(22.5+45*k); x,z=math.floor(cx+12.3*math.cos(a)),math.floor(cz+12.3*math.sin(a))
        for y in range(78,90): G[x,y,z]=BAND if y in(78,88) else STONE
    for x in range(61,66):       # the way in
        for z in range(-73,-65):
            G[x,77,z]=PAVE; G[x,76,z]=STONE
            for y in range(78,85): G.pop((x,y,z),None)
def cup_fill(solid):
    """soil and moss in every planter, one below its rim"""
    n=0; busy=np.zeros((SH[0],SH[2]),bool); X=np.arange(SH[0])[:,None]+LO[0]; Zz=np.arange(SH[2])[None]+LO[2]
    busy|=np.hypot(X-63.5,Zz+57)<16.5; busy|=(Zz<-350); busy|=(X<37)&(Zz>-37); up=np.zeros((SH[0],SH[2]),bool)
    for y in range(SH[1]-1,45,-1):
        a=solid[:,y]; h=nd.binary_fill_holes(a)&~a
        l,c=nd.label(h&~up)
        for k,o in enumerate(nd.find_objects(l),1):
            m=l[o]==k; k_=m.sum()
            if 5<=k_<=420 and not busy[o][m].any():
                for i,j in np.argwhere(l==k):
                    p=at((i,y-1,j)); q=at((i,y,j))
                    if q in G and G[q]!=PAVE: continue
                    if p not in G or G[p] in(PAVE,STONE): G[p]=L+'teal_moss'; n+=1
        up|=h
    log['planter soil']=n
RINGED=[]
def pillar3(x,z,y0,y1):
    from_=[0,1]+[2+i%8 for i in range(max(0,y1-y0-6))]+[17,18,19,20]
    if y1-y0<6: from_=[0]+[2]*(y1-y0-3)+[19,20]
    CE={(0,0):'middle',(0,-1):'north',(1,-1):'north_east',(1,0):'east',(1,1):'south_east',(0,1):'south',(-1,1):'south_west',(-1,0):'west',(-1,-1):'north_west'}
    for h,l in enumerate(from_):
        for(a,b),c in CE.items(): G[x+a,y0+h,z+b]=f'{L}pillar_ringed[cell={c},layer={l},turn=0]'
def post(x,z,y0,y1,top=True):
    """a round pillar two blocks across, a copper course under its top"""
    for(a,b),f in{(0,0):'west',(1,0):'north',(1,1):'east',(0,1):'south'}.items():
        for y in range(y0,y1): G[x+a,y,z+b]=f'{L}sky_copper_band_round_corner[facing={f}]' if y==y1-2 and y1-y0>3 else f'{L}sky_round_corner[facing={f}]' if y0<y<y1-1 else STONE
def ring_up(d,x,y,z,facing):
    w={3:4,5:5,7:6}.get(d,5); 
    side={'north':(0,-1),'south':(0,1),'east':(1,0),'west':(-1,0)}[facing]; dx,dz=side; i=0; m=d//2
    n=RW[d]
    for cy in range(d):
        for cx in range(d):
            if any((2*(8*d-n))**2<=((2*(cx*16+u)+1-16*d)**2+(2*(cy*16+v)+1-16*d)**2)<(16*d)**2 for u in range(16) for v in range(16)):
                G.setdefault((x+dz*(cx-m),y-m+cy,z-dx*(cx-m)),f'{L}brass_ring_d{d}[cell={i},facing={facing}]'); i+=1
RW={3:4,4:5,5:6,7:8}
def ground(x,z,y0,y1):
    for y in range(y1,y0,-1):
        if G.get((x,y,z),'')!='' and 'leaves' not in G[x,y,z] and (x,y+1,z) not in G: return y+1
    return None
def pillars():
    D=[]
    for p in PARTS:
        if not re.search('(?i)pillar',p[0]): continue
        x,z=(p[2]+p[5])/2,(p[4]+p[7])/2
        for d in D:
            if abs(d[0]-x)<1 and abs(d[1]-z)<1: d[2]=min(d[2],p[3]); d[3]=max(d[3],p[6]); d[4]|={p[0]}; break
        else: D.append([x,z,p[3],p[6],{p[0]}])
    n=0; F=[(46,75,-381,-364,95),(44,77,-420,-404,109),(50,71,-426,-410,113)]
    for x,z,a,b,k in D:
        h=b-a; X,Zc=int(math.floor(x)),int(math.floor(z))
        if any('LP02' in q or 'labyrinthPillar02' in q for q in k):
            if h<4: continue
            if z<-351: X=57-1 if x<60 else 63; X=X if z>-360 else (55 if x<60 else 65)
            y=ground(X,Zc,int(a)-4,int(a)+3); 
            if y is None: log['post without floor']=log.get('post without floor',0)+1; continue
            post(X,Zc,y,y+max(4,round(h))-1); POSTS.append((X,y+max(4,round(h))-1,Zc)); n+=1
        elif any('Center02' in q for q in k) and h>5:
            if z<-351: X=60+(1 if x>60 else -1)*(7 if z<-411 else 13 if z<-400 else 10)
            y=ground(X,Zc,int(a)-4,int(a)+3)
            if y is None: log['ringed without floor']=log.get('ringed without floor',0)+1; continue
            X-=x<60; post(X,Zc,y,y+4); ring_up(4,X+1,y+6,Zc,'south'); post(X,Zc,y+8,y+10)
            n+=1
        elif h>4.5 and 'ruinPillar01' not in k:
            y0,y1=round(a),round(b)
            if y1-y0<20:
                y=ground(X,Zc,y0-4,y0+3)
                if y is None: log['pillar without floor']=log.get('pillar without floor',0)+1; continue
                y1+=y-y0; y0=y
            else: y0=max(y0,30)
            post(X,Zc,y0,y1); n+=1
    log['pillars']=n
POSTS=[]
LEAF={'green':M+'rf_cypress_leaves','lime':M+'pogofruit_leaves[age=0]','blue':M+'starlight_blue_leaves','purple':M+'starlight_violet_leaves','orange':M+'ember_cypress_leaves','red':M+'crimson_spruce_leaves','rose':M+'rf_bonsai_leaves','spruce':M+'redwood_leaves'}
def colour(m,n):
    if 'Purple' in m or 'Tree02b' in m: return 'purple'
    if 'Orange' in m or 'Gold' in m: return 'orange'
    if 'Magma' in m: return 'red'
    if '_Red' in m: return 'rose'
    if 'Blue' in m: return 'blue'
    return 'green'
def blob(cx,cy,cz,rx,ry,rz,f,low=-1.0):
    for x in range(int(cx-rx)-1,int(cx+rx)+2):
        for y in range(int(cy-ry)-1,int(cy+ry)+2):
            for z in range(int(cz-rz)-1,int(cz+rz)+2):
                u=(x+.5-cx)/rx,(y+.5-cy)/ry,(z+.5-cz)/rz; q=sum(v*v for v in u)
                if q<=1 and u[1]>=low and (x,y,z) not in G and free_way(x,y,z): G[x,y,z]=f(u,q)
WAY=set()
def free_way(x,y,z): return (x,z) not in WAY or y>way_y.get((x,z),0)+4
way_y={}
# ---------- trees: the overworld's round trunks (OutdoorTreeBlock), whose shapes come from the same SR2 trees at 70%
def tree_shapes():
    """TreeShapesData.java -> kind: [(wood x y z .. , leaves x y z, number of the first piece)]; a piece's number counts on through all shapes of its kind"""
    with open(os.path.join(HERE,'../../src/main/java/com/pryuan/mcslime/world/terrain/TreeShapesData.java'),encoding='utf-8') as f: S=re.findall(r'"([^"\\]*)"',f.read())
    C=lambda r:[tuple(int(v) for v in c.split()) for c in r.split(';')] if r else []; O={}; n={}
    for i,a in enumerate(S):
        if re.fullmatch(r'\w+_tree/\w+',a):
            k=a.split('/')[0]; w=C(S[i+1]); O.setdefault(k,[]).append((w,C(S[i+2]),n.get(k,0))); n[k]=n.get(k,0)+len(w)
    return O
TURN=((1,0,0,1),(0,-1,1,0),(-1,0,0,-1),(0,1,-1,0)); FACE=('north','east','south','west')
def soft(p): v=G.get(p); return v is None or 'leaves' in v
CROWNS=set()      # leaves and wood of the trees that stand already
def tree(kind,shape,turn,x,z,want,crown=None):
    """where a tree can stand near (x, z): every piece of its foot on the ground, nothing in the way of its wood, its crown clear of the other
    trees (else the place where they touch least). crown(wood) -> its leaves, if not the shape's own. -> how much it touches, its cells; or None"""
    r=TURN[turn]; wood,leaves,first=SHAPES[kind][shape]; T=lambda c:(r[0]*c[0]+r[1]*c[2],c[1],r[2]*c[0]+r[3]*c[2]); W=[(T(c),first+i) for i,c in enumerate(wood) if c[1]>-90]; foot=[c for c,_ in W if c[1]==0]
    best=None; near=sorted(((a,b) for a in range(-5,6) for b in range(-5,6)),key=lambda q:q[0]**2+q[1]**2); soil={*GRASS.values(),CLIFF}
    for earth,(dx,dz) in [(True,q) for q in near]+[(False,q) for q in near]:      # in the grass if there is some, else on stone
        X,Z=x+dx,z+dz; y=ground(X,Z,want-7,want+5)
        if y is None or earth and not all(G.get((X+a,y-1,Z+c)) in soil for a,_,c in foot): continue
        if not all(solid_ground(X+a,y-1,Z+c) for a,_,c in foot) or not all(((X+a,y+b,Z+c) not in G or (X+a,y+b,Z+c) not in CROWNS and soft((X+a,y+b,Z+c))) and free_way(X+a,y+b,Z+c) for (a,b,c),_ in W): continue
        w=[((X+a,y+b,Z+c),n) for (a,b,c),n in W]; l=[(tuple(u+v for u,v in zip((X,y,Z),T(c))),None) for c in leaves] if crown is None else crown(w)
        if sum(not free_way(*p) for p,_ in l)>len(l)*.06: continue      # the road would cut its crown
        hit=sum(p in CROWNS for p,_ in l)/len(l)
        if best is None or hit<best[0]-.02: best=(hit,(X,y,Z),w,l)
        if hit<=.02: break
    return best
def loose_leaves():
    """no leaves in the air: every bunch hangs on a tree's wood or lies on something"""
    left={p for p,v in G.items() if 'leaves' in v and p not in SC}; n=0
    while left:
        q=[left.pop()]; g=[]; held=False
        while q:
            p=q.pop(); g.append(p)
            for a,b,c in((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
                r=(p[0]+a,p[1]+b,p[2]+c)
                if r in left: left.remove(r); q.append(r)
                elif r in G and 'leaves' not in G[r] and (b==-1 or '_tree[' in G[r]): held=True
        if not held:
            n+=len(g)
            for p in g: del G[p]
    log['loose leaves']=n
def solid_ground(x,y,z): v=G.get((x,y,z)); return v is not None and not any(k in v for k in('leaves','_tree','_slab','ring','water','_wall','button','icicle'))
def plants():
    global SHAPES; SHAPES=tree_shapes(); cnt={}; stood=[]
    for k,m,foot,lo,hi,kind,shape,turn in sorted(json.loads(Zf['trees'].tobytes()),key=lambda t:('ball','flat','ice','column').index(t[0])):
        if math.hypot(foot[0]-63.5,foot[2]+57)<13: continue
        leaf=LEAF['spruce'] if k=='ice' else LEAF[colour(m,'')]; crown=None
        if k=='ball':      # SR2's own round crown, sitting on the ends of the branches: green above, blue below
            h=[(b-a)/2 for a,b in zip(lo,hi)]
            def crown(w):
                top=max(p[1] for p,_ in w); up=[p for p,_ in w if p[1]>=top-1]; n=len(up); c=(sum(p[0]+.5 for p in up)/n,top+h[1]*.66,sum(p[2]+.5 for p in up)/n); q=(h[0]*.97,h[1]*1.02,h[2]*.97); o=[]; own={p for p,_ in w}
                for p in ((x,y,z) for x in range(int(c[0]-q[0])-1,int(c[0]+q[0])+2) for y in range(int(c[1]-q[1])-1,int(c[1]+q[1])+2) for z in range(int(c[2]-q[2])-1,int(c[2]+q[2])+2)):
                    u=[(p[i]+.5-c[i])/q[i] for i in range(3)]
                    if sum(v*v for v in u)<=1 and u[1]>=-.8 and p not in own: o.append((p,leaf if leaf!=LEAF['green'] or u[1]>-.1 else LEAF['blue']))
                return o
        t=None
        for i in range(4):                             # the way SR2's leans, else turned
            q=tree(kind,shape,(turn+i)%4,math.floor(foot[0]),math.floor(foot[2]),round(foot[1]),crown)
            if q and (t is None or q[0]<t[0]-.03): t=(*q,(turn+i)%4)
            if t and t[0]<=.02: break
        if t is None or t[0]>.2: cnt[k+' no place']=cnt.get(k+' no place',0)+1; cnt.setdefault('where',[]).append([k,*(round(v) for v in foot),t and round(t[0],2)]); continue
        hit,(X,y,Z),wood,leaves,turn=t; cnt[k]=cnt.get(k,0)+1; cnt['touching']=cnt.get('touching',0)+(hit>.02); cnt['moved']=cnt.get('moved',0)+(math.hypot(X+.5-foot[0],Z+.5-foot[2])>3)
        for p,n in wood: G[p]=f'{M}{kind}[facing={FACE[turn]},part={n}]'; CROWNS.add(p)
        for p,v in leaves:
            if p not in G and free_way(*p): G[p]=v or leaf; CROWNS.add(p)
        stood.append((k,X,y,Z))
    B=[]
    for p in PARTS:
        if 'Bush' not in p[0]: continue
        lo,hi=np.array(p[2:5]),np.array(p[5:8]); c=(lo+hi)/2; s=hi-lo
        if math.hypot(c[0]-63.5,c[2]+57)<13 or (c[2]<-364 and abs(c[0]-60)<18) or any(np.abs(q-c).max()<2.2 for q in B): continue
        B.append(c); X,Z=math.floor(c[0]),math.floor(c[2]); y=ground(X,Z,int(lo[1])-5,int(lo[1])+4); leaf=LEAF[colour(p[1],p[0])]
        if y is None or (X,Z) in WAY or not solid_ground(X,y-1,Z): cnt['bush no place']=cnt.get('bush no place',0)+1; continue
        r=max(1.2,max(s[0],s[2])/2*.85); h=min(3.4,max(1.2,s[1]*.75)); cnt['bush']=cnt.get('bush',0)+1
        for a in range(int(c[0]-r)-1,int(c[0]+r)+2):
            for b in range(int(c[2]-r)-1,int(c[2]+r)+2):
                d=((a+.5-c[0])/r)**2+((b+.5-c[2])/r)**2; g=next((q for q in(y,y-1,y+1) if solid_ground(a,q-1,b) and (a,q,b) not in G),None)
                if d>1 or g is None: continue                      # a bush stands on the ground with every column: nothing hangs over an edge
                for q in range(g,y+max(1,math.ceil(h*math.sqrt(1-d)))):
                    if (a,q,b) in G or not free_way(a,q,b): break
                    G[a,q,b]=leaf
    log['plants']=cnt; log['trees']=stood
def fountains():
    W='minecraft:water[level=0]'
    for x,z in((76,-173),(47,-150),(55,-261)):
        y=max(v for v in(ground(x+a,z+b,60,84) or 0 for a in(-3,0,3) for b in(-3,0,3)))
        f=disc(x+.5,z+.5,3.6)
        for a,b in cells(*f.box):
            d=f(a,b)
            if d>0:
                for q in range(1,4): 
                    if (a,y-q,b) not in G or '_slab' in G[a,y-q,b]: G[a,y-q,b]=STONE
                G[a,y,b]=STONE if d<=1 else W
        for h in(0,1,2): G[x,y+h,z]=STONE if h<2 else L+'sky_smooth_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]'
def sweep():
    """no block hanging alone, no single block sticking up out of a floor"""
    N=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)); K=(STONE,PAVE,BRICK,BAND,L+'sky_ashlar',L+'teal_moss',M+'starlight_blue_grass',M+'ruby_grass_block',M+'dream_grass_block'); n=0
    for _ in range(2):
        for p in [p for p,v in G.items() if v in K]:
            x,y,z=p; q=[(x+a,y+b,z+c) in G for a,b,c in N]
            if not any(q) or not q[2] and not any(q[i] for i in(0,1,4,5)) and G.get((x,y-1,z)) in K+(CLIFF,): 
                v=G.pop(p); n+=1
                if q[3] and G[x,y-1,z]==CLIFF and v in GRASS.values(): G[x,y-1,z]=v
    log['swept']=n
def crystals_small():
    """the white crystals by the path and in the two beds"""
    n=0
    def spire(cx,cz,y,r,h,lean=0):
        for i in range(h):
            q=r*(1-(i/h)**1.6)+.3
            for x in range(int(cx-r)-2,int(cx+r)+3):
                for z in range(int(cz-r)-2,int(cz+r)+3):
                    if math.hypot(x+.5-cx-lean*i/h,z+.5-cz)<=q and (x,y+i,z) not in G and free_way(x,y+i,z): G[x,y+i,z]=M+'glacier_icicle'
    for dx,dz,h,r_ in((-.9,-.4,7,1.35),(.9,-.4,7,1.35),(-1.9,.8,4,1.0),(1.9,.8,4,1.0),(0,1.6,3,.9)): spire(60.5+dx,-389.5+dz,99,r_,h,dx*1.1)
    for dx,dz,h in((-1.7,-1,5),(1.7,-1,4)): spire(60.5+dx,-374.5+dz,96,1.0,h,dx/3)
    for p in PARTS:
        if p[0].startswith('IceShard'):
            x,z=(p[2]+p[5])/2,(p[4]+p[7])/2; h=p[6]-p[3]; y=ground(int(x),int(z),int(p[3])-4,int(p[3]+h*.6))
            if y is None or h>13: continue
            spire(x,z,y,min(p[5]-p[2],p[7]-p[4])*.32,max(3,round(h*.7))); n+=1
    log['small crystals']=n
    for x in(57,63):                       # no hole between the hall's crystal and its bowl
        for y in(95,96): G.setdefault((x,y,-377),STONE)
FREE=[]
def prisms():
    """SR2's floating shards: only their places, there is no model for them yet"""
    for p in PARTS:
        if p[0].startswith('radiantShard'):
            lo,hi=np.array(p[2:5]),np.array(p[5:8]); FREE.append([round(float(v),1) for v in (lo+hi)/2]+[round(float(np.clip((hi-lo).max()*.62,.6,2.4)),1)])
    log['prisms']=len(FREE)
def hall_beds():
    """rows of round coloured bushes along the rims and in the wings, the same on both sides"""
    R_=('blue','orange','green','red','purple')
    def bed(x,z,y,k,r=1.55,h=1.7):
        for X in(x,121-x):
            if (math.floor(X),y-1,math.floor(z)) in G: blob(X,y,z,r,h,r,lambda u,q:LEAF[R_[k%5]],0)
    for k,(x,z,y) in enumerate(((48.6,-369.5,95),(48.4,-372.5,95),(48.6,-375.5,95),(51.6,-385,98),(51.4,-388,98),(50.6,-396,103),(50.2,-399,103),(50.6,-402,103))): bed(x,z,y,k)
    for k,x in enumerate((46.5,49.5,52.5)):
        bed(x,-407,109,k,1.7,2.6); 
    for k,z in enumerate((-410.5,-414)): bed(46.6,z,109,k+3,1.7,2.6)
def theirs():
    """what the other buildings have already stays theirs"""
    n=0
    for m in sorted(glob.glob(os.path.join(BLD,'*_mechs.json'))):
        name=os.path.basename(m)[:-11]
        if name.startswith('core_road'): continue
        o=check_building.origin_of(m[:-11]+'.nbt'); size,P,*_=check_building.load(m[:-11]+'.nbt')
        for p in P: n+=G.pop(tuple(int(a+b) for a,b in zip(p,o)),None) is not None
    log['left to the other buildings']=n
def finish():
    """last: nothing that touches no other block, no shaft one could fall into beside the tower"""
    for x,z in cells(47,60,-78,-64):       # the island goes up to the underside of the tower's platform
        if (x,74,z) in G and math.hypot(x+.5-63.5,z+.5+56.5)>=15.6:
            for y in range(56,74): G.setdefault((x,y,z),STONE if y>70 else CLIFF)
    for x,y,z in((80,74,-164),(81,74,-164),(53,70,-127),(35,71,-79)):       # holes one block wide behind the bushes
        for h in(0,1): G.setdefault((x,y+h,z),STONE)
    for p in [p for p in G if not any((p[0]+a,p[1]+b,p[2]+c) in G for a,b,c in((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))) and p not in SC]: del G[p]
def hoops():
    ring_up(5,57,81,-293,'east'); ring_up(5,63,76,-282,'south')
def mural(cx,cz,r,only=(L+'teal_moss',PAVE)):
    f=disc(cx,cz,r)
    for x,z in cells(*f.box):
        d=f(x,z); 
        if d<=0: continue
        for y in range(62,100):
            if G.get((x,y,z)) in only and (x,y+1,z) not in G: G[x,y,z]=BAND if d<=1 or r-2.6<d<=r-1.6 and r>4 else PAVE; break
def ramp(z0,z1,xs,h0,h1):
    """the inlaid way up the last hill: half steps, five across, pale in the middle"""
    zz=np.arange(z0,z1-1,-1); c=np.interp(-zz,[309,317,324,336,347,358,363],[64.1,62.4,62,57.9,57.5,60.2,60.5]); g=[]
    for z,x0 in zip(zz,c):
        v=[y+1 for x in range(int(x0)-1,int(x0)+2) for y in range(100,74,-1) if G.get((x,y,z)) in GRASS.values()][:9]; g.append(np.median(v) if v else np.nan)
    g=np.array(g); ok=~np.isnan(g); g=np.interp(np.arange(len(g)),np.flatnonzero(ok),g[ok]); g=nd.gaussian_filter1d(g,3,mode='nearest'); c=nd.gaussian_filter1d(c,3,mode='nearest'); t=np.linspace(0,1,len(g)); g=np.where(t<.06,h0+(g-h0)*0,g); g=np.maximum.accumulate(np.clip(g,h0,h1)); g[-3:]=h1
    h=[h0]
    for v in g[1:]: h.append(min(h[-1]+.5,max(h[-1],round(v*2)/2)))
    print('ramp',list(zip(zz[::5].tolist(),h[::5],c[::5].round(1).tolist())),h[-1])
    for z,x0,q in zip(zz,c,h):
        for x in range(int(x0)-4,int(x0)+5):
            d=abs(x+.5-x0)
            if d>2.6: continue
            for y in range(math.floor(q),math.floor(q)+5): G.pop((x,y,z),None)
            step(x,z,q,PAVE if d<=.7 or d>1.8 else BAND,CLIFF,3); WAY.add((x,z)); way_y[x,z]=int(q)
def path_inlay():
    P=Zf['path']
    for (x0,y0,z0) in P:
        for x in range(int(x0)-3,int(x0)+4):
            for z in range(int(z0)-3,int(z0)+4):
                d=math.hypot(x+.5-x0,z+.5-z0)
                if d<=2.0:
                    WAY.add((x,z)); way_y[x,z]=min(way_y.get((x,z),999),int(y0))
                    if -309<z<-308:
                        for y in range(int(y0)-4,int(y0)+4):
                            if G.get((x,y,z))==L+'teal_moss' and (x,y+1,z) not in G: G[x,y,z]=BAND if d>1.0 else PAVE
def write(name,cells_,cell,note,**more):
    lo=[int(min(p[i] for p in cells_)) for i in range(3)]; size=[int(max(p[i] for p in cells_))-lo[i]+1 for i in range(3)]
    sr2_building.write_structure(np.zeros(size,'u1'),os.path.join(OUT,name+'.nbt'),{tuple(a-b for a,b in zip(p,lo)):v for p,v in sorted(cells_.items())},True)
    for m in more.get('mechs',()): m['struct']=[a-b for a,b in zip(m['mod'],lo)]
    doc={'building':name,'sr2_cell':cell,'origin_mod_y100':lo,'size':size,'scale':.7,'scale_note':'使用者：「用 70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)。還沒放進地圖。',
         'build_steps':['python -I scripts/sr2/core_road_70.py：讀 core_road_shape.npz（從 SR2 場景量出來的形狀），約 40 秒'],'note':note,**more}
    with open(os.path.join(OUT,name+'_mechs.json'),'w',encoding='utf-8',newline='\n') as f: json.dump(doc,f,ensure_ascii=False,indent=1); f.write('\n')
    print(name,lo,size,len(cells_))
if __name__=='__main__':
    t=time.time(); opt=dict(a[2:].split('=',1) for a in sys.argv[1:] if a.startswith('--') and '=' in a); OUT=opt.get('out',BLD)
    import pickle; kept=opt.get('scenery')          # --scenery=<file>: keep the crystals there between runs, they take the longest
    if kept and os.path.exists(kept): G.update(pickle.load(open(kept,'rb')))
    else:
        crystals(); far()
        if kept: pickle.dump(G,open(kept,'wb'))
    SC=dict(G)
    hm,H,cc=hills(); full,sl=built(); G_=None; start(); tower(); bell_room(); rails((full|sl|hm)&~HAND[0]); cup_fill(full|sl|hm); hall(); ring_gate(60.5,79.5,-163,9.7,7.4,3); ring_gate(68.5,76.5,-235,9.7,7.4,4); ring_gate(74.5,76,-270,9.7,7.4,4)
    b1=bridge('bridge1',-233,-194,0); b2=bridge('bridge2',-309,-264,0)
    for b in(b1,b2):
        for (x,y,z) in b:
            for h in range(1,5): 
                if G.get((x,y+h,z),'')!=BAND and (x,y+h,z) not in b: G.pop((x,y+h,z),None)
        G.update(b)
    path_inlay(); ramp(-309,-361,0,80,94); mural(79,-183,6); mural(68,-247,5); sweep(); fountains(); pillars(); crystals_small(); hall_beds(); plants(); hoops(); theirs(); loose_leaves(); finish(); prisms()
    trees=log.pop('trees'); print(log,len(G),round(time.time()-t,1))
    if 'pickle' in opt: pickle.dump(G,open(opt['pickle'],'wb'))
    B={n:{p:G[p] for p in b if p in G} for n,b in BR.items()}; held=set().union(*B.values()); scen={p:v for p,v in G.items() if SC.get(p)==v and p not in held}
    road={p:v for p,v in G.items() if p not in held and p not in scen}
    cell='zoneLabyrinthCorePath'; water=sorted(p for p,v in road.items() if v.startswith('minecraft:water')); pools=[]
    while water:
        got,todo=set(),[water[0]]
        while todo:
            p=todo.pop()
            if p in got: continue
            got.add(p); todo+=[q for a,b in((1,0),(-1,0),(0,1),(0,-1)) if (q:=(p[0]+a,p[1],p[2]+b)) in road and road[q].startswith('minecraft:water')]
        water=[p for p in water if p not in got]; y=p[1]; rim={(a+i,b,c+k) for a,b,c in got for i,k in((1,0),(-1,0),(0,1),(0,-1))}-got
        pools.append({'name':f'水池 {len(pools)+1}','surface_y':round(y+.89,2),'rim_top_y':int(min(b+(2 if (a,b+1,c) in road else 1) for a,b,c in rim)),'cells_mod':[[int(v) for v in p] for p in sorted(got)]})
    write('core_road',road,cell,'核心長路：起點、鐘塔、兩座島、圓石門、最後的山坡、終點大廳到傳送門。兩座石橋和大水晶在另外的檔案。',pools=pools,mechs=[
        {'kind':'labyrinth_floor_button（鐘塔裡的地面圓按鈕，按下去讓大鐘從圓坑的水裡升起來）','mod':[62,79,-50],'block':'mcslime:labyrinth_floor_button[facing=north]，20 格，已經放在 nbt 裡','links_to':'大鐘','sr2_node':'cellTheGoldenBell/Constructs/labySwitchSimple_GoldenBell'},
        {'kind':'portal_switch（彩虹球開關：升起兩座石橋；傳送面推定也是它打開的）','mod':[63,118,-115],'block':'mcslime:portal_switch，還沒放；站在開關房（switchroom）井底出口外的平台上','links_to':'core_road_bridge1、core_road_bridge2、通往核心的傳送門','shown_by':'開關房的地面按鈕按下後才從石座裡升起來','seen':'使用者 2026-12-20 的錄影 play5 seg_008 第 33～41 秒；場景檔比較舊，沒有這個開關，所以位置是照畫面估的'},
        {'kind':'labyrinth_geyser（噴泉；推測是送往溫室謎題塔的活動平台，平台在東邊約 10～20 格、高約 116）','mod':[121,79,-102],'block':'還沒放；凹槽是 3×3，現在只放得下小噴泉','sr2_centre_mod':[121.4,80.3,-101.4],'sr2_node':'cellGoldenPath/Constructs/labyGeyser (1)'},
        {'kind':'大鐘（鐘塔圓坑正上方）','mod':[63,78,-57],'block':'現有的大鐘，還沒放','raised_by':'鐘塔的地面圓按鈕'},
        {'kind':'通往核心的傳送門','mod':[60,113,-448],'block':'暫代：ss_rift_seal','opened_by':'推定是開關房井底出口外的彩虹球開關（錄影沒有拍到打開的那一刻）','note':'z 是傳送面大約的位置，門框要等新零件'},
        {'kind':'大球（圓滑的大模型，使用者決定）','mod':[58,149,-540],'block':'缺','centre_mod':[58.5,149.5,-540],'radius':102}],
        prisms={'note':'漂浮的彩色碎晶：[x, y, z, 大小]，還沒有模型，沒有放進 nbt','at':FREE})
    write('core_road_scenery',scen,cell,'路兩邊的大水晶和遠處的石橋、斷柱。只看不走。')
    for n,b in B.items(): write('core_road_'+n,b,cell,'石橋，按下開關房井底出口外的彩虹球開關才升起來（使用者決定：只有兩座石橋會升，島本來就在）。')
