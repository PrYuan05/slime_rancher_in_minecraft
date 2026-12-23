"""Looks at the labyrinth's round pieces from all round and reports where a face that shows was left out of the model.

A face can be left out only where another part covers it. Rays from many sides go through each whole piece (its cells put
together, a stretch of pipe at every opening): where the first surface a ray meets has no face, one sees through the model.

  python -I scripts/sr2/check_missing_faces.py            every pipe fitting, pot, planter and small geyser
  python -I scripts/sr2/check_missing_faces.py end_cap    only those with this in their name
"""
import glob,importlib.util,json,math,os,re,sys
from concurrent.futures import ProcessPoolExecutor
import numpy as np

ROOT=os.environ.get('MCSLIME_ROOT') or os.path.abspath(os.path.join(os.path.dirname(__file__),'..','..'))
_s=importlib.util.spec_from_file_location('kit',os.path.join(ROOT,'scripts','sr2','labyrinth_pipe_kit.py')); kit=importlib.util.module_from_spec(_s); _s.loader.exec_module(kit)
MODELS=os.path.join(ROOT,'src','main','resources','assets','mcslime','models','block')
FACES=('west','east','down','up','north','south')                     # -x +x -y +y -z +z
FEW=12.0                                                              # px2 seen through one face, all 72 sides together: less is a hairline at a bar's corner
DEEP=2.0                                                              # px: less than this behind the missing face nobody sees


def rot(r):
    if not r: return np.eye(3)
    a=[r.get(k,0.0) for k in 'xyz']
    if 'axis' in r: a=[r['angle'] if k==r['axis'] else 0.0 for k in 'xyz']
    c,s=np.cos(np.radians(a)),np.sin(np.radians(a))
    return np.array([[c[2],-s[2],0],[s[2],c[2],0],[0,0,1]])@np.array([[c[1],0,s[1]],[0,1,0],[-s[1],0,c[1]]])@np.array([[1,0,0],[0,c[0],-s[0]],[0,s[0],c[0]]])


def boxes(elements,cell,tag):
    """(middle, half size, axes, which faces there are, name) of every element, in px of the whole piece"""
    out=[]
    for n,e in enumerate(elements):
        f,t=np.array(e['from'],float),np.array(e['to'],float); r=e.get('rotation'); m=rot(r); o=np.array(r['origin'],float) if r else (f+t)/2
        out.append((o+m@((f+t)/2-o)+16.0*np.array(cell),(t-f)/2,m,[k in e['faces'] for k in FACES],f'{tag}#{n}'))
    return out


def read(name): return json.load(open(os.path.join(MODELS,name+'.json'),encoding='utf-8'))['elements']


def turned(bs,y):
    m=rot({'axis':'y','angle':-y}); return [(m@(c-8)+8,h,m@a,f,n) for c,h,a,f,n in bs]


KIT = {k: v for k, v in kit.build().items() if k != 'next'}


def pieces():
    out={}
    pipe=kit.straight()
    for name,(cells,ports) in KIT.items():
        b=[]
        for n,c in enumerate(cells): b+=boxes(read(f'labyrinth_pipe_kit/{name}_{n}'),c,f'{name}_{n}')
        near=[]
        for (c,d) in ports:                                           # two cells of straight pipe going on from every opening
            m=next(t[3] for t in kit.turns() if tuple(t[3][:,1].astype(int))==tuple(d))
            for k in (1,2):
                for q in pipe:
                    mid=m@(q.c-8.0)+8.0+16.0*(np.array(c)+np.array(d)*k); near.append((mid,q.h,m@q.m,[f not in q.skip for f in FACES],'pipe'))
        out[name]=(b,near)
    for p in glob.glob(os.path.join(MODELS,'labyrinth_pot','*.json')):
        k=os.path.relpath(p,MODELS)[:-5].replace(os.sep,'/'); e=json.load(open(p,encoding='utf-8')).get('elements')
        if e: out[k]=(boxes(e,(0,0,0),k),[])
    parts=json.load(open(os.path.join(MODELS,'..','..','blockstates','labyrinth_planter.json'),encoding='utf-8'))['multipart']; b=[]
    for q in parts:                                                   # a planter that stands alone
        if all(v=='false' or v=='none' for v in q.get('when',{}).values()) if 'AND' not in q.get('when',{}) and 'OR' not in q.get('when',{}) else True: b.append(q)
    out['planter alone']=([e for q in b for a in [q['apply'][0] if isinstance(q['apply'],list) else q['apply']] for e in turned(boxes(read(a['model'].split('block/')[1]),(0,0,0),a['model'].split('/')[-1]),a.get('y',0))],[])
    for p in sorted(glob.glob(os.path.join(MODELS,'labyrinth_geyser_small','*.json'))):
        k=os.path.basename(p)[:-5]; m=re.fullmatch(r'(\D+)(\d)',k); e=json.load(open(p,encoding='utf-8')).get('elements')
        if e and m: out.setdefault('labyrinth_geyser_small/'+m[1],([],[]))[0].extend(boxes(e,(int(m[2])%3-1,0,int(m[2])//3-1),k))
    return out


def look(job):
    """{(element, face): (rays, deepest gap)} for one piece"""
    name,(own,near),ground=job; bs=own+near; n=len(own); C=np.array([b[0] for b in bs]); H=np.array([b[1] for b in bs]); M=np.array([b[2] for b in bs]); D=np.array([b[3] for b in bs]); F={}
    ext=np.abs(M[:n])@H[:n,:,None]; lo,hi=(C[:n]-ext[...,0]).min(0),(C[:n]+ext[...,0]).max(0); mid,rad=(lo+hi)/2,np.linalg.norm(hi-lo)/2; step=max(.6,rad/45); rng=np.random.default_rng(5)
    for i in range(72):                                               # directions spread evenly over the sphere
        y=1-2*(i+.5)/72; a=i*math.pi*(3-5**.5); d=np.array([math.cos(a)*math.sqrt(1-y*y),y,math.sin(a)*math.sqrt(1-y*y)])
        if ground and d[1]>-.05: continue                             # stands on a floor: never seen from below
        u=np.cross(d,[0,1,0] if abs(d[1])<.9 else [1,0,0]); u/=np.linalg.norm(u); v=np.cross(d,u); g=np.arange(-rad,rad,step); q=np.stack(np.meshgrid(g,g),-1).reshape(-1,2)+rng.uniform(0,step,(len(g)**2,2))
        P=mid-d*(rad+60)+q[:,:1]*u+q[:,1:]*v
        o=np.einsum('bji,rbj->rbi',M,P[:,None]-C[None]); dd=np.einsum('bji,j->bi',M,d); dd=np.where(abs(dd)<1e-9,1e-9,dd)
        t1=(-np.sign(dd)*H-o)/dd; t2=(np.sign(dd)*H-o)/dd; ax=t1.argmax(2); a0=t1.max(2); hit=(a0<t2.min(2))
        t=np.where(hit,a0,np.inf); fc=ax*2+(np.take_along_axis(np.broadcast_to(dd[None],t1.shape),ax[...,None],2)[...,0]<0); drawn=D[np.arange(len(bs))[None],fc]
        f=t.argmin(1); r=np.arange(len(P)); seen=np.where(drawn,t,np.inf).min(1); bad=np.isfinite(t[r,f])&(f<n)&(seen-t[r,f]>DEEP)
        for k in r[bad]:
            z=(bs[f[k]][4],FACES[fc[k,f[k]]]); w=F.get(z,(0,0.0)); F[z]=(w[0]+1,max(w[1],min(999.0,float(seen[k]-t[k,f[k]]))))
    return name,{k:v for k,v in F.items() if v[0]*step*step>=FEW}


if __name__=='__main__':
    P={k:v for k,v in pieces().items() if len(sys.argv)<2 or any(a in k for a in sys.argv[1:])}; bad=0
    with ProcessPoolExecutor(3) as ex:
        for name,F in ex.map(look,[(k,v,k not in KIT) for k,v in P.items()]):
            tot=sum(v[0] for v in F.values()); bad+=bool(F); kinds={}
            for (e,f),(c,g) in F.items(): kinds[f]=(kinds.get(f,(0,0))[0]+c,max(kinds.get(f,(0,0))[1],g))
            print(f'{name}: {"ok" if not F else f"{tot} rays see through {len(F)} faces"}',{k:(v[0],round(v[1],1)) for k,v in kinds.items()} if F else '',[k[0].split('/')[-1]+' '+k[1] for k in sorted(F,key=lambda k:-F[k][0])[:4]] if F else '',flush=True)
    sys.exit(1 if bad else 0)
