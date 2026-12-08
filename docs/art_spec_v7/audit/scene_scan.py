"""Scan SR2 scene GLB JSON (no binary) for instances; world AABB from accessor min/max."""
import sys, json, struct, re, numpy as np
from pathlib import Path
from collections import defaultdict
sys.path.insert(0,'docs/art_spec_v7/models')
from render_sr2_nodes import node_m
PAT=re.compile(sys.argv[1], re.I)
SKIP=re.compile(r'LOD[1-9]|_COL|ollider|ollision|FX|VFX|Trigger|Marker|Particle|Decal|Shadow(?!.*Door)|Quad|Proxy|Light ?Probe|Audio', re.I)
res=defaultdict(list)
def js(p):
    with open(p,'rb') as f:
        h=f.read(20); ln=struct.unpack_from('<I',h,12)[0]; return json.loads(f.read(ln))
for p in sys.argv[2:]:
    g=js(p); nodes=g['nodes']; meshes=g.get('meshes',[]); acc=g.get('accessors',[])
    def box(i,m,out):
        n=nodes[i]; mm=m@node_m(n)
        if SKIP.search(n.get('name','')): return
        if 'mesh' in n:
            for pr in meshes[n['mesh']]['primitives']:
                a=acc[pr['attributes']['POSITION']]
                if 'min' not in a: continue
                lo,hi=np.array(a['min']),np.array(a['max'])
                c=np.array([[x,y,z,1] for x in (lo[0],hi[0]) for y in (lo[1],hi[1]) for z in (lo[2],hi[2])])@mm.T
                out.append(c[:,:3])
        for c in n.get('children',[]): box(c,mm,out)
    def walk(i,m):
        n=nodes[i]; mm=m@node_m(n); nm=n.get('name','')
        if PAT.search(nm) and not SKIP.search(nm):
            out=[]; box(i,m,out)
            if out:
                P=np.vstack(out); s=P.max(0)-P.min(0)
                sc=np.linalg.norm(mm[:3,:3],axis=0)
                res[re.sub(r'\s*\(\d+\)$','',nm)].append((s,sc,Path(p).stem))
            return
        for c in n.get('children',[]): walk(c,mm)
    for r in g['scenes'][g.get('scene',0)]['nodes']: walk(r,np.eye(4))
for k,v in sorted(res.items()):
    S_=np.array([x[0] for x in v]); sc=np.array([x[1] for x in v])
    med=np.median(S_,0); print(f'{k:45s} n={len(v):3d}  W={med[0]:.2f} H={med[1]:.2f} D={med[2]:.2f}  Hrange={S_[:,1].min():.2f}-{S_[:,1].max():.2f}  scale~{np.median(sc,0).round(2).tolist()}  [{v[0][2]}]')
