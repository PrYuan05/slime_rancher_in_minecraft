"""The outer walls of the Grey Labyrinth's buildings.

SR2 shows most of these buildings from inside only, so the rebuilt ones were bare shells to anybody who looked back at them
from a bridge or from the air. This script puts an outside before them:
  stone houses (Terrarium, Prisma garden, core hall, bells)   copper bands right round, flat piers with round edges, slit
      windows, copper ribs over the domes, steps inwards under what hangs in the air
  Waterworks   the same bands over wine-coloured stone, lilac piers
  Lava         fluted rock before the flat sides of the caves, and roots of red clay under them
  round buttresses where the back of a stone slime pokes out of an outer wall

Nothing of it stands in a room, before a door, a window, a geyser or anything that moves. It goes into files of its own,
sr2_bld/dress_<building>.nbt, which are laid after all buildings (the list in labyrinth/map.json), so a building can be built
anew without losing its outside; run this again when its walls have changed.

  python -X utf8 -W ignore scripts/sr2/outer_dress.py            write the files and their rows in map.json (about two minutes)
  python -X utf8 -W ignore scripts/sr2/outer_dress.py --list=F   only write the cells to F: [[x, y, z, state, building], ...]
"""
import itertools
import sys, os, json, re, time, glob, collections
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import numpy as np
from scipy import ndimage as nd
import check_building
import check_joins as J
BLD = check_building.BLD
MAP = os.path.join(HERE, '../../src/main/resources/data/mcslime/labyrinth/map.json')
L_='mcslime:labyrinth_'; SMOOTH,COURSE,COPPER=L_+'sky_smooth',L_+'sky_coursing',L_+'sky_copper_band'; ROUND,CROUND=L_+'sky_round_corner',L_+'sky_copper_band_round_corner'; GLASS=L_+'dome_glass'
CAVE,RED='mcslime:sr2_cave_wall','mcslime:sr2_soft_rock_ember'; WW='mcslime:waterworks_'
DIRS=((-1,0),(1,0),(0,-1),(0,1))                                   # x, z
FACING={(1,-1):'north',(1,1):'east',(-1,1):'south',(-1,-1):'west'}  # of a round corner: which side its round edge is on
T0=time.time()
def say(*a): print('%5.0f'%(time.time()-T0),*a,flush=True)

def outdoors(free,r=4):
    """the free cells that a cube of 2r+1 reaches from outside the world: no room behind a door or a window"""
    a=free
    for ax in (0,1,2): a=nd.minimum_filter1d(a.view(np.uint8),2*r+1,axis=ax,mode='constant',cval=1).view(bool)
    s=a[::3,::3,::3]; s=np.pad(s,1,constant_values=True); lab,_=nd.label(s); s=(lab==lab[0,0,0])[1:-1,1:-1,1:-1]; del lab
    big=np.repeat(np.repeat(np.repeat(s,3,0),3,1),3,2)[:a.shape[0],:a.shape[1],:a.shape[2]]; a=a&big; del big
    for ax in (0,1,2): a=nd.maximum_filter1d(a.view(np.uint8),2*r+1,axis=ax).view(bool)
    return a&free

PLUGS=(('lava_gold_tunnel',(406,409,88,89,51,52)),('lava_river',(371,373,74,74,5,6)),('lava_entrance',(398,398,80,110,68,68)),('lava_mid_tunnel',(304,304,91,91,37,37)))
def sh(a,dy=0,dz=0,dx=0,fill=False):
    """the array looked at from a step further: out[p] = a[p + d]"""
    out=np.full_like(a,fill); s=[slice(max(0,d),n+min(0,d)) for d,n in zip((dy,dz,dx),a.shape)]; t=[slice(max(0,-d),n+min(0,-d)) for d,n in zip((dy,dz,dx),a.shape)]; out[tuple(t)]=a[tuple(s)]; return out

def within(own,hard):
    """the free cells with one and the same building over them and on all four sides: inside it, even where its floor is open (the
    Waterworks' outer court hangs over the clouds without one)"""
    first,same=None,~hard
    for ax,back in ((0,True),(1,False),(1,True),(2,False),(2,True)):
        a,h=np.moveaxis(own,ax,0),np.moveaxis(hard,ax,0); hit=np.full(a.shape,255,np.uint8); last=np.full(a.shape[1:],255,np.uint8)
        for i in (range(a.shape[0]-1,-1,-1) if back else range(a.shape[0])): hit[i]=last; last=np.where(h[i],a[i],last)
        hit=np.moveaxis(hit,0,ax)
        if first is None: first=hit; same&=hit<255
        else: same&=hit==first
    return same

def runs(a):
    """how long the vertical run of True is that a cell belongs to"""
    up=np.zeros(a.shape,np.int16); dn=np.zeros(a.shape,np.int16)
    for y in range(a.shape[0]): up[y]=np.where(a[y],(up[y-1] if y else 0)+1,0)
    for y in range(a.shape[0]-1,-1,-1): dn[y]=np.where(a[y],(dn[y+1] if y+1<a.shape[0] else 0)+1,0)
    return np.where(a,up+dn-1,0)

def noise(shape,wave,seed):
    r=np.random.default_rng(seed).standard_normal(shape); r=nd.gaussian_filter(r,wave/2.5,mode='wrap'); return (r/r.std()).clip(-2,2)/2      # -1..1

MASON={  # the rows of a band from below (block, its round twin, place over the band's own row), its period, the posts and how far apart
 'terr':dict(least=14,period=18,first=3,band=((COPPER,CROUND),(SMOOTH,ROUND)),post=(SMOOTH,ROUND),step=9,slit=GLASS),
 'sky': dict(least=14,period=16,first=5,band=((COPPER,CROUND),(SMOOTH,ROUND)),post=(SMOOTH,ROUND),step=9,slit=GLASS),
 'ww':  dict(least=26,period=16,first=4,band=((COPPER,CROUND),(WW+'wine_stone',)*2),post=(WW+'lilac_stone',)*2,step=10,slit=None),
}
WHO={'terr_wall':'terr','terr_gate':'terr','terr_gazebo':'terr','terr_museum':'terr','terr_lab':'terr','terr_play':'terr','terr_music':'terr','terr_hall':'terr','terr_tower':'terr','terr_bell':'terr','terr_gold':'terr',
 'terr_weeds':'terr','terr_foyer':'terr','terr_lookout':'terr','terr_secrets':'terr','terr_iceage':'terr','terr_jungle':'terr','prisma_garden':'sky','core_hall':'sky','strand_hub_connection':'sky','dream_bells':'sky',
 'dream_gate':'sky','ww_tower':'ww','ww_strand':'ww','ww_pavilion':'ww','ww_corridor':'ww','ww_courtyard':'ww','ww_lower_a':'ww','ww_lower_b':'ww','ww_lower_c':'ww','ww_upper':'ww','ww_steel':'ww','ww_water':'ww'}
PLAIN={'terr':(SMOOTH,),'sky':(SMOOTH,COURSE),'ww':tuple(WW+k+'_stone' for k in ('pale','grey','blush','lilac','indigo'))}

DOMES=[('terr_music',343.5,-72.5,19,8,()),('core_hall',60.5,-539.5,45,12,(14,30)),('dream_bells',-292.5,-309.,21,8,(20.2,)),('dream_bells',-301.5,-340.5,17,8,(16.2,)),('lava_main_room',240.,87.5,24,8,(12,23))]
LAVA='lava_extractors lava_main_room lava_entrance lava_river lava_falls lava_gold_tunnel lava_corridor lava_exit_tunnel lava_floor_switch lava_bell lava_maze lava_tunnel_a lava_tunnel_b lava_twisted_hall lava_hidden_hall lava_plort_hall lava_cave_b lava_mid_tunnel lava_tiers'.split()
WHO['lava_main_room']='terr'

def boxes(w):
    """the cells nothing may be put in: what is laid besides the buildings, what moves (before and after), doors, geysers"""
    m=json.load(open(MAP,encoding='utf-8')); out=[(p,1) for rows in m['blocks'].values() for r in rows for p in r['at']]
    def spots(v):
        if isinstance(v,dict):
            for k,i in v.items(): yield from [i] if k=='at' and isinstance(i[0],int) else spots(i)
        elif isinstance(v,list):
            for i in v: yield from spots(i)
    for k in ('arrivals','bells','gordos','slimes','forage'): out+=[((p[0],p[1]+h,p[2]),2) for p in spots(m[k]) for h in (0,2)]
    for f in glob.glob(os.path.join(BLD,'*.nbt')):
        n=os.path.basename(f)[:-4]; moved=[m for m in J.MOVED if m[1].split('_lowered')[0]==n.split('_lowered')[0].split('_raised')[0]]; low=moved[0][2] if moved else check_building.origin_of(f)
        if n in ('core_hall_after','core_hall_core_after'): low=next(b['at'] for b in m['buildings'] if b['name']=='core_hall'); moved=[]      # what grows there once the core is calm
        elif low is None or n.startswith('dress_') or n in w.names and not moved and not n.startswith('core_road_bridge'): continue
        P=check_building.load(f)[1]+np.array(low)
        for by in {(0,0,0),*(m[3] for m in moved)}: out+=[(p,1) for p in (P+np.array(by)).tolist()]
    for c in J.DOORS_AT.values(): out+=[(p,1) for p in np.asarray(c).tolist()]
    for _,p,lift in J.GEYSERS: out+=[((p[0],y,p[2]),3) for y in range(int(p[1]),int(p[1]+lift+4))]
    return out

def statues():
    """(where it is from, its size, its block) of every stone slime of the map"""
    out=[]; m=json.load(open(MAP,encoding='utf-8'))
    for g,rows in m['blocks'].items():
        for r in rows:
            k=re.search(r'Scale:([\d.]+)',r.get('data',''))
            if 'plort_statue' in r['state']: out+=[(g,float(k[1]) if k else 1.,p) for p in r['at']]
    for b in m['buildings']:
        if b['name'].startswith('dress_'): continue
        r=check_building.read_nbt(os.path.join(BLD,b['name']+'.nbt')); pal=[p['Name'] for p in r['palette']]
        if isinstance(r['blocks'],tuple) or not any('ruin_slime_statue' in p for p in pal): continue
        out+=[(b['name'],float(q.get('nbt',{}).get('Scale',1)),[int(i+j) for i,j in zip(q['pos'],b['at'])]) for q in r['blocks'] if 'ruin_slime_statue' in pal[q['state']]]
    return out

def reached(w):
    """every place one can get to with all doors open"""
    s,_=J.whole(w); thrown=J.throws(s,J.GEYSERS); got=np.zeros(len(s.node) if hasattr(s,'node') else len(s.row),bool)
    for p in J.STARTS.values():
        st=s.near(p,6,3)[:4]
        if len(st): got|=np.isin(s.node,list(s.fly_from(st,thrown=thrown,is_open=[True]*(len(J.DOORS)+1))))
    return s.xyz[got]

class Dress:
    def __init__(s,w):
        s.w=w; s.lo=w.pos.min(0)-6; s.hi=w.pos.max(0)+20; s.kind,s.own,s.sid=w.view(s.lo,s.hi); say('world',s.kind.shape)
        s.free=~J.HARD[s.kind]&(s.kind!=J.DOOR); s.O=outdoors(s.free); s.clear=(s.kind==J.AIR)|(s.kind==J.SOFT); say('outdoors',s.O.mean())
        more=s.O
        for _ in range(4):
            g=more.copy()
            for d in DIRS: g|=sh(more,0,d[1],d[0])
            more=g&s.free
            if _==2: s.O=more.copy()                                          # notches three deep are outside whatever they lead to
        leak=more&~s.O; left=s.free&~more; lab,c=nd.label(left); size=np.bincount(lab.ravel()); big=size[lab]>=200; big&=left; del lab; lab,c=nd.label(leak); bad=np.zeros(c+1,bool); bad[np.unique(lab[nd.maximum_filter(big,3)&leak])]=True; s.O|=leak&~bad[lab]; del lab,left,big,more,leak
        inner=within(s.own,~s.free); say('inside with an open floor',dict(collections.Counter(w.names[i] for i in s.own[nd.maximum_filter(inner&s.O,3)&~s.free&(s.own<255)].tolist()).most_common(14))); s.O&=~inner; del inner
        room=s.free&~s.O; lab,c=nd.label(room); P=reached(w)-s.lo; hit=np.zeros(c+1,bool); hit[lab[P[:,1],P[:,2],P[:,0]]]=True; hit[0]=False; s.room=hit[lab]; del lab; say('rooms one comes into',s.room.mean(),hit.sum(),'of',c)
        s.out={}; s.count=collections.Counter(); no=np.zeros_like(s.free)
        for p,r in boxes(w):
            x,y,z=(int(v) for v in np.array(p)-s.lo); no[max(y-1,0):y+2,max(z-r,0):z+r+1,max(x-r,0):x+r+1]=True
        s.clear&=~no; s.air=s.clear&~nd.binary_dilation(s.room,iterations=2,mask=s.free); s.clear&=~nd.binary_dilation(s.room,iterations=3,mask=s.free); s.no=no      # nor just outside an opening of a room (by faces: corner to corner it went through the thin shells of the domes)
        s.trim=nd.binary_dilation(np.isin(s.sid,[i for i,t in enumerate(w.states) if 'copper_trim' in t or 'brass_ring' in t])&(s.own<255),np.ones((3,3,3)))
    def crop(s,n,pad=12):
        a,b=s.w.box[n]; a=np.maximum(a-s.lo-pad,0); b=np.minimum(b-s.lo+pad+1,[s.kind.shape[2],s.kind.shape[0],s.kind.shape[1]]); return (slice(a[1],b[1]),slice(a[2],b[2]),slice(a[0],b[0])),a+s.lo
    def mason(s,n,k):
        q,at=s.crop(n); i=s.w.names.index(n); own,sid,O,free,clear,inside=(v[q] for v in (s.own,s.sid,s.O,s.free,s.clear,s.room)); m=MASON[k]; dark=np.isin(sid,[j for j,t in enumerate(s.w.states) if t.startswith(WW+'indigo')])
        stone=np.isin(sid,[j for j,t in enumerate(s.w.states) if t.split('[')[0] in PLAIN[k]+(ROUND,)])
        W=(own==i)&stone; F={d:W&sh(O,0,d[1],d[0]) for d in DIRS}; seen=np.zeros_like(W)
        for d in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)): seen|=sh(inside,*d)
        ys=np.arange(W.shape[0])+at[1]; r=(ys-m['first'])%m['period']; high=np.zeros(W.shape,np.int16)
        for d in DIRS: high=np.maximum(high,runs(F[d]))
        S=F[DIRS[0]]|F[DIRS[1]]|F[DIRS[2]]|F[DIRS[3]]; tall=S&(high>=7); say(n,'faces',int(S.sum()),'tall',int(tall.sum()))
        room=O&clear                                     # a cell before the wall with air before it
        # a band round the wall: the cells next to it, at one height
        nb=len(m['band']); head=tall&~sh(tall,1); foot=tall&~sh(tall,-1)&sh(O,-1); jobs=[]; taken=np.zeros(W.shape,bool)
        for y in range(1,W.shape[0]-1):
            for t,y0 in ((head[y],y-nb+1),(foot[y],y)):
                if t.sum()>=m['least']: jobs.append((y0,t,m['least']))
        for y in np.flatnonzero(r==0): jobs.append((int(y),tall[y],m['least']-1))
        for y0,t,least in jobs:
          if not t.any() or y0<0 or y0+nb>W.shape[0]: continue
          first=least==m['least']-1
          for g in range(nb):
            y=y0+g; ring=np.zeros_like(t)
            for dz in (-1,0,1):
                for dx in (-1,0,1):
                    if dx or dz: ring|=shift2(t,dz,dx)
            for gg in range(nb): ring&=room[y0+gg]
            if first: ring&=~taken[max(0,y0-5):y0+nb+5].any(0)
            lab,c=nd.label(ring,np.ones((3,3)))
            if c: big=np.bincount(lab.ravel()); ring&=big[lab]>=least
            s.ring(n,ring,y,m['band'][g],~room[y],at); got=ring if g==0 else got|ring
          taken[y0:y0+nb]|=got
        for d in DIRS:
            A=F[d]&sh(clear,0,d[1],d[0])
            for g in (2,3,4): A&=sh(O,0,d[1]*g,d[0]*g)
            A=np.moveaxis(A,2,0) if d[0] else np.moveaxis(A,1,0)            # [plane, y, along]
            T=np.moveaxis(~seen&W,2,0) if d[0] else np.moveaxis(~seen&W,1,0)
            N=np.moveaxis(s.no[q],2,0) if d[0] else np.moveaxis(s.no[q],1,0)
            solid=np.moveaxis(~free,2,0) if d[0] else np.moveaxis(~free,1,0); back=-(d[0] or d[1]); by=np.moveaxis(s.trim[q]|sh(dark,0,-d[1],-d[0]),2,0) if d[0] else np.moveaxis(s.trim[q]|sh(dark,0,-d[1],-d[0]),1,0)   # no post over a copper bar, nor on a dark vault
            for p in np.flatnonzero(A.any((1,2))):
                lab,c=nd.label(A[p])
                for j,box in enumerate(nd.find_objects(lab),1):
                    M=lab[box]==j; h,wd=M.shape
                    if h<9 or wd<8 or M.sum()<90: continue
                    bays=max(1,round((wd-2)/m['step'])); spots=[round(v*(wd-2)/bays) for v in range(bays+1)]
                    for t in spots:
                        two=M[:,t]&M[:,t+1]; no=by[p][box]; two&=~(no[:,t]|no[:,t+1])
                        for y0,y1 in spans(two,7):
                            if y1-y0+1<.7*h: continue
                            for y in range(y0,y1+1):
                                base=y-y0<2 or y==y1
                                for u in (0,1):
                                    st=m['post']; v=st[0]
                                    if 'round_corner' in st[1] and not base:
                                        al=-1 if u==0 else 1; v=st[1]+'[facing=%s]'%FACING[(d[0],al) if d[0] else (al,d[1])]
                                    s.one(n,p,y+box[0].start,t+u+box[1].start,d,1,v,at)
                    if m['slit']:
                        for a,b in zip(spots,spots[1:]):
                            if b-a<7: continue
                            t=(a+b+1)//2; rw=np.arange(h)+box[0].start+at[1]; hh=m['period']//3+1
                            for y in np.flatnonzero((rw-m['first'])%m['period']==m['period']//2-2):
                                if y<2 or y+hh>=h-1 or not M[y-1:y+hh+1,t-1:t+2].all(): continue
                                yy=np.arange(y,y+hh)+box[0].start; tt=t+box[1].start
                                if not T[p][yy,tt].all() or N[p][yy,tt].any() or not (0<=p+back<A.shape[0] and solid[p+back][yy,tt].all()): continue
                                for z,yv in enumerate(yy): s.one(n,p,yv,tt,d,0,COPPER if z in (0,hh-1) else m['slit'],at,True)
    def ring(s,n,ring,y,st,shut,at):
        """a level of cells, its outer corners round"""
        for z,x in zip(*(v.tolist() for v in np.nonzero(ring))):
            o=[(a,b) for a in (1,-1) for b in (1,-1) if free2(ring,shut,z,x+a) and free2(ring,shut,z+b,x)]
            v=st[0] if len(o)!=1 or 'round_corner' not in st[1] else st[1]+'[facing=%s]'%FACING[o[0]]
            c=(int(x+at[0]),int(y+at[1]),int(z+at[2]))
            if c not in s.out: s.count[n]+=1
            s.out[c]=(n,v)
    def dome(s,n,cx,cz,R,ribs,rings,turn=0.,wide=.9):
        """raised ribs of copper over a dome, and rings"""
        q,at=s.crop(n); own=s.own[q]==s.w.names.index(n); free,O=s.free[q],s.O[q]; hard=own&~free; H=np.where(hard.any(0),hard.shape[0]-1-hard[::-1].argmax(0),-1); zz,xx=np.indices(H.shape); dx,dz=xx+at[0]+.5-cx,zz+at[2]+.5-cz; r=np.hypot(dx,dz); rib=np.zeros(H.shape,bool)
        for k in range(ribs):
            a=turn+2*np.pi*k/ribs; rib|=(abs(-np.sin(a)*dx+np.cos(a)*dz)<wide)&(np.cos(a)*dx+np.sin(a)*dz>2.4)
        ring=np.zeros_like(rib)
        for v in rings: ring|=abs(r-v)<.75
        mid=nd.generic_filter(np.where(ring,H,np.nan).astype(float),lambda v: np.nanmedian(v) if (v==v).any() else 0,5); ring&=H>=mid-1       # nor stones of a ring a step below the rest of it
        rib|=ring; rib&=(r<=R)&(H>0); c=0; put=np.zeros_like(rib)
        for z,x in zip(*np.nonzero(rib)): y=H[z,x]+1; put[z,x]=y<H.size and s.clear[q][y,z,x] and O[y,z,x]
        lab,_=nd.label(put&~ring,np.ones((3,3))); size=np.bincount(lab.ravel()); rib&=~(put&~ring&(size[lab]<9))          # no stubs of ribs at a ring
        for z,x in zip(*(v.tolist() for v in np.nonzero(rib))):
            up=max([H[z+b,x+a] for a in (-1,0,1) for b in (-1,0,1) if rib[z+b,x+a] and H[z+b,x+a]-H[z,x]<9]+[H[z,x]+1])
            for y in range(H[z,x]+1,up+1):
                if True:
                    if s.clear[q][y,z,x] and O[y,z,x]: s.out[int(x+at[0]),int(y+at[1]),int(z+at[2])]=(n,COPPER); s.count[n]+=1; c+=1
        left=[p for p,(m,v) in s.out.items() if m==n and v==COPPER and np.hypot(p[0]+.5-cx,p[2]+.5-cz)<=R+1 and p[1]>at[1]+H[H>0].max()-R*1.3]
        if left:                                         # no odd bits of a rib
            P=np.array(left); g=np.zeros(P.max(0)-P.min(0)+1,bool); g[tuple((P-P.min(0)).T)]=True; lab,_=nd.label(g,np.ones((3,3,3))); size=np.bincount(lab.ravel())
            for p,k in zip(left,lab[tuple((P-P.min(0)).T)]):
                if size[k]<14: del s.out[p]; c-=1
        say(n,'dome',c)
    def rock(s,names,tag='lava'):
        """fluted rock before the flat sides of the caves, and roots under them"""
        box=[s.w.box[n] for n in names]; lo=np.min([b[0] for b in box],0)-s.lo-14; hi=np.max([b[1] for b in box],0)-s.lo+15; lo=np.maximum(lo,0); q=(slice(lo[1],hi[1]),slice(lo[2],hi[2]),slice(lo[0],hi[0])); at=lo+s.lo
        own,sid,O,free,clear,room,kind=(v[q] for v in (s.own,s.sid,s.O,s.free,s.clear,s.room,s.kind)); mine=np.isin(own,[s.w.names.index(n) for n in names]); stone=[i for i,t in enumerate(s.w.states) if re.search('sr2_cave_(wall|roof|floor)|sr2_soft_rock_ember|ss_cave_rock|ember_boulder_rock',t)]
        W=mine&np.isin(sid,stone); hard=~free; near=nd.maximum_filter((kind==J.CLEAR)|(kind==J.DOOR)|(kind==J.THIN)|(kind==J.LAVA),3)
        t=1.7+2.3*noise(W.shape[1:],9,5)+1.1*noise(W.shape[1:],4,6); bed=.9*noise((W.shape[0]+40,),5,12); add=np.zeros_like(W); F=np.zeros_like(W); lump=nd.gaussian_filter(np.random.default_rng(13).standard_normal(W.shape).astype(np.float32),(1.6,2.2,2.2)); lump*=1.5/lump.std()
        for d in DIRS: F|=W&sh(O,0,d[1],d[0])
        tall=runs(F)>=4
        for y in range(W.shape[0]):
            if not tall[y].any(): continue
            e=nd.distance_transform_edt(~tall[y]); add[y]=(e<=t+bed[y]+lump[y])&(e>0)
        ok=O&clear&~near; add&=ok
        # roots: from every lowest stone over nothing
        body=(hard&mine)|add; any_=body.any(0); bot=np.where(any_,body.argmax(0),-1); below=np.zeros_like(any_)
        for z,x in zip(*np.nonzero(any_)): y=bot[z,x]; below[z,x]=y>12 and O[y-1,z,x] and not hard[max(0,y-13):y,z,x].any()
        e=nd.distance_transform_edt(np.pad(below,1))[1:-1,1:-1]; h=np.where(below,np.round(np.minimum(e,11)*(.75+.45*noise(below.shape,10,7))+1.6*noise(below.shape,4,8)+.3),0).clip(0,12).astype(int); h=np.where(below,nd.median_filter(h,3),0)
        for z,x in zip(*np.nonzero(h>0)): y=bot[z,x]; add[y-h[z,x]:y,z,x]=True
        # the single stones a cave has on its ceiling, where that ceiling reaches outdoors: level between them
        side=sum(sh(hard,0,a,b).astype(np.int8) for a,b in ((0,1),(0,-1),(1,0),(-1,0)))
        over=np.zeros_like(W); over[:-1]=W[1:]; lone=W&over&(side==0)&sh(O,-1); flat=nd.maximum_filter(lone,(1,7,7))&over&free&sh(O,-1)&sh(O,-2)&~near
        add&=O&clear; add|=flat; body=(hard)|add; s.count['ceiling']+=int(flat.sum())
        # no narrow holes between the rock and the walls that one could fall into
        top=np.zeros_like(add); by=nd.binary_dilation(add,np.ones((3,3,3)))
        for y in range(1,W.shape[0]):
            lab,c=nd.label(~body[y]&O[y]);
            if c: small=np.bincount(lab.ravel())<90; small[0]=False; small&=np.isin(np.arange(c+1),np.unique(lab[by[y]])); top[y]=small[lab]
        fill=top&s.air[q]; add|=fill; body|=fill
        # only what can be seen
        hid=np.ones_like(add)
        for d in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)): hid&=sh(body,*d,fill=True)
        add&=~hid
        # single cells standing out
        nbr=sum(sh(body,*d).astype(np.int8) for d in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))); add&=nbr>=2
        ids=np.array([i for i,t in enumerate(s.w.states) if re.search('sr2_cave_wall|sr2_soft_rock_ember$|ss_cave_rock$',t)]); src=W&np.isin(sid,ids); w3=nd.distance_transform_edt(~src,return_distances=False,return_indices=True); 
        idx=tuple(w3[i][add] for i in range(3)); st=sid[idx]; who=own[idx]; c=np.nonzero(add); red=noise(W.shape[1:],12,11)
        for y,z,x,v,o in zip(*(a.tolist() for a in c),st.tolist(),who.tolist()):
            n=s.w.names[o]; name=s.w.states[v]; name=RED if name==CAVE and y<bot[z,x]-3+3*red[z,x] and bot[z,x]>0 else name; k=(int(x+at[0]),int(y+at[1]),int(z+at[2]))
            if k not in s.out: s.out[k]=(n,name); s.count[n]+=1
        say(tag,'rock',int(add.sum()))
    def pits(s,names,most=90):
        """what is left in the end of narrow holes between the rock and the walls, from below upwards"""
        mine={c:v for c,v in s.out.items() if v[0] in names}; P=np.array(list(mine))-s.lo; a=np.maximum(P.min(0)-2,0); b=P.max(0)+3; q=(slice(a[1],b[1]),slice(a[2],b[2]),slice(a[0],b[0])); at=a+s.lo; body=~s.free[q]; put=np.zeros_like(body); P=P-a; put[P[:,1],P[:,2],P[:,0]]=True; body|=put; ok=s.O[q]&s.air[q]
        for y in range(1,body.shape[0]):
            lab,c=nd.label(~body[y]&s.O[q][y])
            if not c: continue
            n=np.bincount(lab.ravel(),minlength=c+1); shut=np.bincount(lab[body[y-1]&(lab>0)],minlength=c+1); by=np.zeros(c+1,bool); by[np.unique(lab[nd.binary_dilation(put[y])])]=True; good=(n<most)&(shut==n)&by; good[0]=False
            for z,x in np.argwhere(good[lab]&ok[y]).tolist():
                near=[mine[k] for k in ((x+d+at[0],y+h+at[1],z+e+at[2]) for d,h,e in ((0,-1,0),(1,0,0),(-1,0,0),(0,0,1),(0,0,-1))) if k in mine]; v=near[0] if near else (names[0],CAVE); c=(int(x+at[0]),int(y+at[1]),int(z+at[2])); s.out[c]=mine[c]=v; body[y,z,x]=put[y,z,x]=True; s.count['pits']+=1
    def plug(s,boxes):
        """the last small pits check_joins.py found beside the rock: filled to the top"""
        open_=lambda x,y,z: (x,y,z) not in s.out and s.free[y-s.lo[1],z-s.lo[2],x-s.lo[0]]
        for name,(x0,x1,y0,y1,z0,z1) in boxes:
            for y,z,x in itertools.product(range(y0,y1+1),range(z0,z1+1),range(x0,x1+1)):
                if open_(x,y,z) and (y1-y0<5 or sum(open_(x+a,y,z+b) for a,b in ((1,0),(-1,0),(0,1),(0,-1)))<2): s.out[x,y,z]=(name,CAVE); s.count['plugs']+=1
    def tidy(s,odd=True):
        """no stone of the rock that only hangs on one other, and no piece alone in the air"""
        six=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)); body=~s.free; at={c:(c[1]-s.lo[1],c[2]-s.lo[2],c[0]-s.lo[0]) for c in s.out}
        for p in at.values(): body[p]=True
        rock=[c for c,v in s.out.items() if v[1].split('[')[0] in (CAVE,RED) or 'rock' in v[1]]
        for _ in range(8 if odd else 0):
            odd=[c for c in rock if c in s.out and sum(bool(body[at[c][0]+a,at[c][1]+b,at[c][2]+e]) for a,b,e in six)<2]
            for c in odd: body[at[c]]=False; del s.out[c]; s.count['odd stones']+=1
            if not odd: break
        kind={c:s.out[c] for c in rock if c in s.out}; mark=np.zeros_like(body)            # and no hole one sees through: shut on four sides or more
        for c in kind: mark[at[c]]=True
        for _ in range(4):
            n=sum(sh(body,a,b,e).astype(np.int8) for a,b,e in six); m=sum(sh(mark,a,b,e).astype(np.int8) for a,b,e in six); new=np.argwhere(~body&s.O&s.air&(n>=4)&(m>=2)).tolist()
            for y,z,x in new:
                v=next(kind[k] for k in ((x+e+int(s.lo[0]),y+a+int(s.lo[1]),z+b+int(s.lo[2])) for a,b,e in six) if k in kind); c=(x+int(s.lo[0]),y+int(s.lo[1]),z+int(s.lo[2])); s.out[c]=v; at[c]=(y,z,x); s.count['holes']+=1
            for c in [(x+int(s.lo[0]),y+int(s.lo[1]),z+int(s.lo[2])) for y,z,x in new]: kind[c]=s.out[c]; body[at[c]]=mark[at[c]]=True
            if not new: break
        lab,c=nd.label(body,np.ones((3,3,3))); n=np.bincount(lab.ravel(),minlength=c+1); mine=np.bincount([lab[at[k]] for k in s.out],minlength=c+1)
        for k in [k for k in s.out if mine[lab[at[k]]]==n[lab[at[k]]]]: del s.out[k]; s.count['loose']+=1
    def cover(s,statues):
        """a round buttress before every stone slime whose back pokes out of an outer wall, with a foot that tapers"""
        for g,scale,p in statues:
            R=scale/2; c=np.array([p[0]+.5,p[1]+.9*R,p[2]+.5]); base=np.array(p)-s.lo
            if s.O[base[1],base[2],base[0]] or not g.startswith(('lava_','ww_')): continue      # in Dreamland and behind the playroom's glass they are meant to be seen
            a=np.maximum(np.floor(c-R-9).astype(int)-s.lo,0); k=int(2*R+19); q=(slice(a[1],a[1]+k),slice(a[2],a[2]+k),slice(a[0],a[0]+k)); O,clear,free,own,sid=(v[q] for v in (s.O,s.clear,s.free,s.own,s.sid)); at=a+s.lo; yy,zz,xx=np.indices(O.shape)
            dy=yy+at[1]+.5-c[1]; flat=np.hypot(xx+at[0]+.5-c[0],zz+at[2]+.5-c[2]); d=np.hypot(flat,dy); poke=O&(d<R+.1)
            if poke.sum()<4: continue
            if g.startswith('ww_'): s.bay(q,at,p,R); continue
            r=np.where(dy>R+1.2,-1,np.where(dy>=-R-.2,R+1.2,R+1.2+(dy+R+.2)*.8)); put=O&clear&(flat<r); hard=(~free)&(s.kind[q]==J.FULL); near=nd.distance_transform_edt(~hard,return_distances=False,return_indices=True); rows=np.flatnonzero(put.any((1,2))); top=rows.max()
            for y,z,x in zip(*(v.tolist() for v in np.nonzero(put))):
                i=tuple(near[j][y,z,x] for j in range(3)); n=s.w.names[own[i]]; v=s.w.states[sid[i]].split('[')[0]; v=SMOOTH if 'round_corner' in v or 'copper' in v else v
                s.out[int(x+at[0]),int(y+at[1]),int(z+at[2])]=(n,COPPER if y==top-1 or abs(dy[y,z,x]+R+.7)<.5 else v); s.count['buttress']+=1
            say('buttress',g,p,'size',scale,int(poke.sum()),int(put.sum()))
    def bay(s,q,at,p,R):
        """a flat buttress from the foot of the wall up to over the slime, with the wall's own bands"""
        x,z=p[0]-s.lo[0],p[2]-s.lo[2]; k=int(R+1.5); w=(slice(None),slice(z-k,z+k+1),slice(x-k,x+k+1)); top=int(p[1]+1.9*R+2)-s.lo[1]; hard=(s.kind[w]==J.FULL); foot=top
        while foot>1 and (hard[foot-1]&(s.own[w][foot-1]==s.own[w][top-2][hard[top-2]][0])).sum()>k: foot-=1
        m=MASON['ww']; put=s.O[w]&s.clear[w]; put[:foot]=False; put[top:]=False
        for y,b,a in np.argwhere(put).tolist():
            r=(y+s.lo[1]-m['first'])%m['period']; v=m['band'][r][0] if r<2 else m['band'][1-(top-1-y)][0] if y>=top-2 else WW+'pale_stone'; n='ww_strand'
            s.out[int(a+x-k+s.lo[0]),int(y+s.lo[1]),int(b+z-k+s.lo[2])]=(n,v); s.count['bay']+=1
        say('bay',p,'from',foot+s.lo[1],'to',top+s.lo[1],int(put.sum()))
    def grooves(s,names,most=60,wide=5):
        """short grooves in the face of an outer wall, one to five wide and one deep: closed"""
        six=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)); hard=(s.kind==J.FULL)|(s.kind==J.TALL); own=np.isin(s.own,[s.w.names.index(n) for n in names]); plain=hard&own&np.isin(s.sid,[i for i,t in enumerate(s.w.states) if '[' not in t and 'copper' not in t]); fill=np.zeros_like(hard)
        for d in DIRS:
            A=s.O&s.air&sh(plain,0,-d[1],-d[0]); side=(0,d[0]!=0,d[1]!=0); side=(0,int(side[1]),int(side[2]))
            for a in (side,(1,0,0)):
                l=np.zeros_like(A); r=np.zeros_like(A); pl,pr=A,A
                for g in range(1,wide+1): l|=pl&sh(plain,*(-v*g for v in a)); r|=pr&sh(plain,*(v*g for v in a)); pl=pl&sh(A,*(-v*g for v in a)); pr=pr&sh(A,*(v*g for v in a))
                near=np.zeros_like(A)
                for i in range(1,wide+1):
                    for j in range(1,wide+2-i): near|=A&sh(plain,*(-v*i for v in a))&sh(plain,*(v*j for v in a))
                fill|=l&r&near
        lab,c=nd.label(fill); size=np.bincount(lab.ravel(),minlength=c+1); fill&=size[lab]<=most; 
        for y,z,x in np.argwhere(fill).tolist():
            k=next((y+a*g,z+b*g,x+e*g) for g in range(1,wide+1) for a,b,e in six if plain[y+a*g,z+b*g,x+e*g]); c=(int(x+s.lo[0]),int(y+s.lo[1]),int(z+s.lo[2]))
            if c not in s.out: s.out[c]=(s.w.names[s.own[k]],s.w.states[s.sid[k]]); s.count['grooves']+=1
    def dents(s,names):
        """stones missing from the face of an outer wall, one to three together: filled with the stone beside them"""
        six=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)); hard=(s.kind==J.FULL)|(s.kind==J.TALL); n=sum(sh(hard,*d).astype(np.int8) for d in six); deep=s.O&s.air&(n>=4); lab,c=nd.label(deep); size=np.bincount(lab.ravel(),minlength=c+1)
        front=sum((sh(s.free,*d)&(sh(lab,*d)!=lab)).astype(np.int8) for d in six); bad=np.zeros(c+1,bool); bad[np.unique(lab[deep&(front>1)])]=True; ok=deep&(size[lab]<4)&~bad[lab]
        for y,z,x in np.argwhere(ok).tolist():
            near=[(s.w.states[s.sid[y+a,z+b,x+e]],s.w.names[s.own[y+a,z+b,x+e]]) for a,b,e in six if hard[y+a,z+b,x+e] and s.own[y+a,z+b,x+e]<255]; near=[v for v in near if v[1] in names and '[' not in v[0] and 'copper' not in v[0]]
            if near: v,n=collections.Counter(near).most_common(1)[0][0]; s.out.setdefault((int(x+s.lo[0]),int(y+s.lo[1]),int(z+s.lo[2])),(n,v)); s.count['dents']+=1
    def pans(s,names,most=12):
        """small square pits in the face of an outer wall: filled level with it"""
        full=(s.kind==J.FULL)|(s.kind==J.TALL)
        for c in s.out: full[c[1]-s.lo[1],c[2]-s.lo[2],c[0]-s.lo[0]]=True
        ids=[s.w.names.index(n) for n in names]
        for _ in range(3):
            new=[]
            for dx,dz in DIRS:
                back,front=sh(full,0,-dz,-dx),sh(s.free&s.O&~full,0,dz,dx); ax=2 if dx else 1; ok=s.free&s.O&s.air&~full&back&front
                for i in np.unique(np.nonzero(ok)[ax]):
                    cut=(slice(None),slice(None),i) if dx else (slice(None),i); gap=~full[cut]; lab,c=nd.label(gap); n=np.bincount(lab.ravel(),minlength=c+1); good=np.bincount(lab[ok[cut]],minlength=c+1)==n; good&=n<=most; good[0]=False
                    for y,v in np.argwhere(good[lab]&gap).tolist(): new.append((y,v,i) if dx else (y,i,v))
            put=0
            for y,z,x in set(new):
                near=[(s.w.states[s.sid[y+a,z+b,x+e]],s.w.names[s.own[y+a,z+b,x+e]]) for a,b,e in ((0,1,0),(0,-1,0),(0,0,1),(0,0,-1),(1,0,0),(-1,0,0)) if s.own[y+a,z+b,x+e] in ids]; near=[v for v in near if '[' not in v[0] and 'copper' not in v[0] and v[0]!='minecraft:air']
                if near: v,n=collections.Counter(near).most_common(1)[0][0]; s.out.setdefault((int(x+s.lo[0]),int(y+s.lo[1]),int(z+s.lo[2])),(n,v)); full[y,z,x]=True; s.count['pans']+=1; put+=1
            if not put: break
    def flush(s,x,z,y,wide):
        """no ledges round the Dreamland tunnel's mouth above the Waterworks court: one comes down there, not up (24 blocks are in reach of
        the better jetpack), so the bands are set into the wall itself"""
        for c in [c for c in s.out if c[1]>=y and np.hypot(c[0]-x,c[2]-z)<wide]:
            n,v=s.out[c]; p=(c[1]-s.lo[1],c[2]-s.lo[2],c[0]-s.lo[0])
            if not s.free[p]: continue
            del s.out[c]; s.count['flush']+=1
            for dx,dz in DIRS:
                w=(p[0],p[1]+dz,p[2]+dx); o=(c[0]+dx,c[1],c[2]+dz)
                if 'round_corner' in v or s.free[w] or s.w.states[s.sid[w]].split('[')[0] not in PLAIN['ww'] or any(s.room[w[0]+a,w[1]+b,w[2]+e] for a,b,e in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))): continue
                s.out[o]=(s.w.names[s.own[w]],v)
    def keel(s,n,k,cap=5):
        """steps inwards under a house that hangs in the air"""
        q,at=s.crop(n,16); own=s.own[q]==s.w.names.index(n); free,O,clear=s.free[q],s.O[q],s.clear[q]; hard=own&~free; any_=hard.any(0); bot=np.where(any_,hard.argmax(0),-1); under=np.zeros_like(any_)
        for z,x in zip(*np.nonzero(any_)): y=bot[z,x]; under[z,x]=y>14 and O[y-1,z,x] and O[y-14:y,z,x].all()
        for yb in np.unique(bot[under]):
            f=under&(bot==yb); lab,c=nd.label(f,np.ones((3,3)))
            if not c: continue
            big=np.bincount(lab.ravel()); f&=big[lab]>=24; e=nd.distance_transform_cdt(np.pad(f,1),'chessboard')[1:-1,1:-1]
            for g in range(1,cap+1):
                lev=e>g; y=yb-g
                if not lev.any(): break
                deeper=e>g+1
                show=lev&~(nd.binary_erosion(deeper,np.ones((3,3))) if g<cap else np.zeros_like(lev)); st=MASON[k]['band'][0] if g==1 else MASON[k]['band'][1]
                s.ring(n,lev&O[y]&clear[y]&show,y,st,~(O[y]&clear[y])|lev,at)
    def one(s,n,p,y,t,d,g,state,at,over=False):
        x,z=(p+d[0]*g,t) if d[0] else (t,p+d[1]*g); c=(int(x+at[0]),int(y+at[1]),int(z+at[2]))
        if over or c not in s.out: s.out[c]=(n,state); s.count[n]+=1

def shift2(a,dz,dx):
    return sh(a[None],0,dz,dx)[0]
def free2(ring,shut,z,x):
    return 0<=z<ring.shape[0] and 0<=x<ring.shape[1] and not ring[z,x] and not shut[z,x]
def spans(a,least):
    e=np.flatnonzero(np.diff(np.r_[0,a.astype(np.int8),0])); return [(x,y-1) for x,y in zip(e[::2],e[1::2]) if y-x>=least]

def dress():
    """{(x, y, z): (building, state)}"""
    w=J.World(dress=False); J.door_cells(w); D=Dress(w)
    for n,k in WHO.items(): D.mason(n,k); D.keel(n,k)
    for row in DOMES: D.dome(*row)
    D.rock(LAVA); D.cover(statues()); D.flush(-313,77,103,60); D.dents({*WHO,*LAVA}); D.pans([n for n in WHO if n.startswith('ww_')]); D.grooves([n for n in {*WHO,*LAVA} if n.startswith(('ww_','lava_'))]); D.pans([n for n in WHO if n.startswith('ww_')]); D.pits(LAVA); D.tidy(); D.pits(LAVA); D.tidy(odd=False); D.plug(PLUGS); say(len(D.out),'cells',dict(D.count))
    import window_frames; more,count=window_frames.frames(D,w.names,w.states); D.out.update(more); say('window frames',len(more),count)      # glass that met bare stone
    return D.out

def write(out):
    import sr2_building
    for f in glob.glob(os.path.join(BLD,'dress_*.nbt')): os.remove(f)
    by=collections.defaultdict(dict)
    for c,(n,v) in out.items(): by[n][c]=v
    raw=open(MAP,encoding='utf-8',newline='').read(); nl='\r\n' if '\r\n' in raw else '\n'; zone={b['name']:b['zone'] for b in json.loads(raw)['buildings']}; rows=[]
    for n in sorted(by):
        P=np.array(list(by[n])); lo=P.min(0); size=P.max(0)-lo+1
        sr2_building.write_structure(np.zeros(size,np.uint8),os.path.join(BLD,f'dress_{n}.nbt'),{tuple(int(v) for v in np.array(c)-lo):by[n][c] for c in sorted(by[n])})
        rows.append('    {"name": "dress_%s", "at": [%d, %d, %d], "zone": "%s"}'%(n,*lo,zone[n]))
    raw=re.sub(r',\r?\n    \{"name": "dress_[^\r\n]*?\}(?=,?\r?\n)','',raw); i=raw.index(nl+'  ],',raw.index('"buildings": ['))
    open(MAP,'w',encoding='utf-8',newline='').write(raw[:i]+''.join(','+nl+r for r in rows)+raw[i:]); say(len(rows),'files')

if __name__=='__main__':
    to=[a[7:] for a in sys.argv[1:] if a.startswith('--list=')]; out=dress()
    if to: json.dump([[*c,v[1],v[0]] for c,v in sorted(out.items())],open(to[0],'w'))
    else: write(out); import copper_trim; copper_trim.write()
