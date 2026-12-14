import json,struct,sys,glob,os
import numpy as np
def nodes_world(g):
    # compute world matrices
    import numpy as np
    def mat(n):
        if 'matrix' in n: return np.array(n['matrix']).reshape(4,4).T
        T=np.eye(4); 
        t=n.get('translation',[0,0,0]); r=n.get('rotation',[0,0,0,1]); s=n.get('scale',[1,1,1])
        x,y,z,w=r
        R=np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])
        M=np.eye(4); M[:3,:3]=R@np.diag(s); M[:3,3]=t; return M
    out=[]
    def walk(i,P):
        n=g['nodes'][i]; W=P@mat(n)
        if 'mesh' in n: out.append((n.get('name'),n['mesh'],W))
        for c in n.get('children',[]): walk(c,W)
    sc=g['scenes'][g.get('scene',0)]
    for r in sc['nodes']: walk(r,np.eye(4))
    return out
for f in sys.argv[1:]:
    b=open(f,'rb').read()
    l=struct.unpack('<I',b[12:16])[0]; g=json.loads(b[20:20+l])
    pts=[]
    for name,mi,W in nodes_world(g):
        for p in g['meshes'][mi]['primitives']:
            a=g['accessors'][p['attributes']['POSITION']]
            mn=np.array(a['min']);mx=np.array(a['max'])
            cs=np.array([[x,y,z,1] for x in (mn[0],mx[0]) for y in (mn[1],mx[1]) for z in (mn[2],mx[2])])
            pts.append((W@cs.T).T[:,:3])
    if not pts: print(os.path.basename(f),'no mesh'); continue
    P=np.vstack(pts); mn=P.min(0); mx=P.max(0)
    print(f"{os.path.basename(f):45s} x {mn[0]:6.2f}..{mx[0]:6.2f} y {mn[1]:6.2f}..{mx[1]:6.2f} z {mn[2]:6.2f}..{mx[2]:6.2f}")
