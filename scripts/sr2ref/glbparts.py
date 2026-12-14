import json,struct,sys,os
import numpy as np
exec(open(os.path.join(os.path.dirname(__file__),'glbbounds.py'),encoding='utf-8').read().split('for f in sys.argv')[0])
for f in sys.argv[1:]:
    b=open(f,'rb').read(); l=struct.unpack('<I',b[12:16])[0]; g=json.loads(b[20:20+l])
    print('==',os.path.basename(f))
    for name,mi,W in nodes_world(g):
        pts=[]
        for p in g['meshes'][mi]['primitives']:
            a=g['accessors'][p['attributes']['POSITION']]
            mn=np.array(a['min']);mx=np.array(a['max'])
            cs=np.array([[x,y,z,1] for x in (mn[0],mx[0]) for y in (mn[1],mx[1]) for z in (mn[2],mx[2])])
            pts.append((W@cs.T).T[:,:3])
        P=np.vstack(pts); mn=P.min(0); mx=P.max(0)
        mats=[g['materials'][p['material']].get('name') for p in g['meshes'][mi]['primitives'] if 'material' in p]
        print(f"  {str(name):38s} x {mn[0]:6.2f}..{mx[0]:6.2f} y {mn[1]:6.2f}..{mx[1]:6.2f} z {mn[2]:6.2f}..{mx[2]:6.2f} {mats}")
