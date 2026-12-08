import sys, json, struct, numpy as np
from pathlib import Path
sys.path.insert(0, 'docs/art_spec_v7/models')
from render_sr2_nodes import Glb, node_m
SKIP=('Quad','Light','Interaction','Bounds','pulse','Audio','LOD1','LOD2','LOD3','LOD01','LOD02','_COL','collision','Collider','FX','Trigger','Marker','Shadow','decal','Decal','Particle','VFX')
def aabb(path):
    g=Glb(Path(path)); mn=np.full(3,1e9); mx=-mn.copy(); names=[]
    def walk(i,pm):
        n=g.g['nodes'][i]; m=pm@node_m(n); nm=n.get('name','')
        if any(s in nm for s in SKIP): return
        if 'mesh' in n:
            for p in g.g['meshes'][n['mesh']]['primitives']:
                pos=g.acc(p['attributes']['POSITION']); pos=(np.c_[pos,np.ones(len(pos))]@m.T)[:,:3]
                mn[:]=np.minimum(mn,pos.min(0)); mx[:]=np.maximum(mx,pos.max(0)); names.append(nm)
        for c in n.get('children',[]): walk(c,m)
    sc=g.g.get('scenes',[{}])[g.g.get('scene',0)]
    for r in sc.get('nodes',[]): walk(r,np.eye(4))
    return mx-mn, names
root=Path('sr2_resource/Assets')
for a in sys.argv[1:]:
    hits=[p for p in root.rglob(a if a.endswith('.glb') else a+'.glb')]
    for p in hits[:3]:
        try:
            s,n=aabb(p); print(f'{p.relative_to(root)}  W={s[0]:.2f} H={s[1]:.2f} D={s[2]:.2f}  ({len(n)} meshes)')
        except Exception as e: print(p.name,'ERR',e)
