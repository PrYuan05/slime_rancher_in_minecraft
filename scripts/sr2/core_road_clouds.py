"""The sea of clouds over the long road to the core, at 70%: core_road_clouds.npz -> data/mcslime/labyrinth/core_road_clouds.bin

Before the rainbow ball outside the switch room's well is pressed only ruins stand out of the clouds; then the clouds go down and the road comes into
sight (user 2027-01-01). SR2 has it so: in zoneLabyrinthHub_Vista, CloudsMover goes from CloudsMover_UP to _DOWN, 82.5 of its units, 57.75 blocks here.
CloudOceanPathToCore-static stays: the banks on both sides of the road and the floor of the channel between them. Nothing of the road itself moves there.

core_road_clouds.npz is what was measured: the height of both, one number for every 2 by 2 blocks, in the coordinates all sr2_bld buildings share
(x = 0.7(SR2x-1378), y = 100+0.7(SR2y-73), z = 20-0.7(SR2z+1059)); 0 where there is none. SR2's shader makes their puffs, so these here are ours.
Where another building stands in them they end, and go down to the clouds that lie under the whole labyrinth.

Run from the root of the repo: python scripts/sr2/core_road_clouds.py [--measure=<folder of SR2's scene .glb files>]
mechanic/rising/CloudSea.java reads the result; step, cells in x and z, low corner x and z; then the
height of what stays and of what goes, in 1/32 blocks, and how bright each of them is, a byte; x before z.
"""
import glob,gzip,json,os,struct,sys
import numpy as np
from scipy import ndimage as nd
HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,HERE)
ROOT=os.path.dirname(os.path.dirname(HERE)); BLD=os.path.join(ROOT,'src/main/resources/data/mcslime/structure/sr2_bld')
STEP=2; DROP=57.75; UNDER=27.0   # the labyrinth's own clouds lie at 28
LOW=(-196,-540); CELLS=(188,266)   # as far as x 180, z -8
STAND=('core_hall','switchroom','terr_pillars')   # they stand in the clouds as SR2 has them
def measure(folder):
    f=open(os.path.join(folder,'zoneLabyrinthHub_Vista.glb'),'rb'); f.read(12); n,_=struct.unpack('<II',f.read(8)); g=json.loads(f.read(n)); f.read(8); base=28+n
    def mat(n):
        if 'matrix' in n: return np.array(n['matrix'],float).reshape(4,4).T
        x,y,z,w=n.get('rotation',[0,0,0,1]); M=np.eye(4); M[:3,3]=n.get('translation',[0,0,0])
        M[:3,:3]=np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])*np.array(n.get('scale',[1,1,1]))
        return M
    def acc(i):
        a=g['accessors'][i]; v=g['bufferViews'][a['bufferView']]; t=np.dtype({5126:'<f4',5123:'<u2',5125:'<u4',5121:'u1'}[a['componentType']]); n={'SCALAR':1,'VEC3':3}[a['type']]
        f.seek(base+v.get('byteOffset',0)+a.get('byteOffset',0)); st=v.get('byteStride') or t.itemsize*n
        return np.ndarray((a['count'],n),t,f.read(st*a['count']),0,(st,t.itemsize)).copy()
    H=np.zeros((2,*CELLS)); XS=LOW[0]+STEP*(np.arange(CELLS[0])+.5); ZS=LOW[1]+STEP*(np.arange(CELLS[1])+.5)
    todo=[(r,np.eye(4),'') for r in g['scenes'][g.get('scene',0)]['nodes']]
    while todo:
        i,M,path=todo.pop(); n=g['nodes'][i]; W=M@mat(n); path+='/'+n.get('name','?'); todo+=[(c,W,path) for c in n.get('children',[])]
        if 'mesh' not in n or not path.endswith('/LOD0') or 'CloudOcean' not in path: continue
        for p in g['meshes'][n['mesh']]['primitives']:
            P=acc(p['attributes']['POSITION']).astype(float)@W[:3,:3].T+W[:3,3]; T=np.stack([.7*(445-P[:,2]-1378),100+.7*(P[:,1]-73),20-.7*(-1425-P[:,0]+1059)],1)[acc(p['indices'])[:,0].reshape(-1,3)]
            h=H[int('/CloudsMover/' in path)]
            for a,b,c in T:
                i0,i1=np.searchsorted(XS,(min(a[0],b[0],c[0]),max(a[0],b[0],c[0]))); k0,k1=np.searchsorted(ZS,(min(a[2],b[2],c[2]),max(a[2],b[2],c[2])))
                d=(b[2]-c[2])*(a[0]-c[0])+(c[0]-b[0])*(a[2]-c[2])
                if i0>=i1 or k0>=k1 or abs(d)<1e-9: continue
                x,z=np.meshgrid(XS[i0:i1],ZS[k0:k1],indexing='ij'); u=((b[2]-c[2])*(x-c[0])+(c[0]-b[0])*(z-c[2]))/d; v=((c[2]-a[2])*(x-c[0])+(a[0]-c[0])*(z-c[2]))/d
                k=(u>=-1e-6)&(v>=-1e-6)&(u+v<=1+1e-6); y=u*a[1]+v*b[1]+(1-u-v)*c[1]; s=h[i0:i1,k0:k1]; s[k]=np.maximum(s[k],y[k])
    np.savez_compressed(os.path.join(HERE,'core_road_clouds.npz'),still=H[0].astype('f4'),moving=H[1].astype('f4'))
def puffs(seed,every,least,most,flat):
    """round heads side by side, as the clouds of SR2 have them: 0 at the top of the largest, less than nothing between them"""
    rng=np.random.default_rng(seed); out=np.full(CELLS,-most*flat); X,Z=np.meshgrid(STEP*(np.arange(CELLS[0])+.5),STEP*(np.arange(CELLS[1])+.5),indexing='ij')
    for x in np.arange(0,CELLS[0]*STEP+every,every):
        for z in np.arange(0,CELLS[1]*STEP+every,every):
            cx,cz=x+rng.uniform(-.45,.45)*every,z+rng.uniform(-.45,.45)*every; r=rng.uniform(least,most)
            i=slice(max(0,int((cx-r)/STEP)-1),max(0,int((cx+r)/STEP)+2)); k=slice(max(0,int((cz-r)/STEP)-1),max(0,int((cz+r)/STEP)+2)); d=r*r-(X[i,k]-cx)**2-(Z[i,k]-cz)**2
            out[i,k]=np.maximum(out[i,k],(np.sqrt(np.maximum(d,0))-most)*flat)
    return out
def columns():
    """of each cell: the top of the road's own ground, and whether another building is in the clouds there"""
    import trim_mend
    top=np.zeros(CELLS); own=np.zeros(CELLS,bool); d=np.load(os.path.join(HERE,'core_road_clouds.npz')); high=np.maximum(d['still'],d['moving'])
    for f in sorted(glob.glob(BLD+'/*.nbt')):
        n=os.path.basename(f)[:-4]
        if n.startswith('_') or n in('core_road_scenery','core_hall_after') or n.startswith(STAND) or not os.path.exists(f'{BLD}/{n}_mechs.json'): continue
        _,_,P,C,pal=trim_mend.building(n); P=P[~np.array([p.split('[')[0].endswith(':air') for p in pal])[C]]
        i,k=(P[:,0]-LOW[0])//STEP,(P[:,2]-LOW[1])//STEP; m=(i>=0)&(k>=0)&(i<CELLS[0])&(k<CELLS[1]); P,i,k=P[m],i[m],k[m]
        if n.startswith('core_road'): np.maximum.at(top,(i,k),P[:,1]+1.)
        else: m=P[:,1]<high[i,k]+2; own[i[m],k[m]]=True
    return top,own
def main():
    for a in sys.argv[1:]:
        if a.startswith('--measure='): measure(a[10:])
    d=np.load(os.path.join(HERE,'core_road_clouds.npz')); still,moving=d['still'].astype(float),d['moving'].astype(float); top,own=columns()
    puff=np.maximum(puffs(5,11,7.5,11,.72),puffs(7,6.5,3.5,5.5,.72)-2.6)+1.2; rng=np.random.default_rng(9)
    wave=lambda s,a:(lambda n:n*a/np.abs(n).max())(nd.gaussian_filter(rng.normal(size=CELLS),s)); slow=wave(9,2.); ragged=wave(4,9.)
    out=[]; X,Z=np.meshgrid(np.arange(CELLS[0]),np.arange(CELLS[1]),indexing='ij')
    for h,is_still in((still,True),(moving,False)):
        here=(h>UNDER+2)&~nd.binary_dilation(own,iterations=2); l,n=nd.label(here); here&=np.bincount(l.ravel())[l]>400
        # where SR2's clouds end they go down here like the edge of a heap; so they do round the other buildings. At the edge of the map itself they just go on
        rim=nd.distance_transform_edt(np.pad(here,1,mode='edge'))[1:-1,1:-1]*STEP+ragged; t=np.clip(rim/26,0,1)
        # where the other buildings leave only a narrow rest of a high heap it is no higher than the clouds beside it (two needles stood there, 100 blocks high)
        l,n=nd.label(here&(h>UNDER+65)); wide=nd.maximum(nd.distance_transform_edt(np.pad(l>0,1,mode='edge'))[1:-1,1:-1]*STEP,l,np.arange(n+1)); high=nd.maximum(h,l,np.arange(n+1)); h=np.where((l>0)&(wide[l]<24)&(high[l]>UNDER+90),UNDER+52,h)
        foot=np.clip(t/.35,0,1); foot*=foot*(3-2*foot)   # and every edge rises softly out of the clouds below
        y=UNDER+(nd.gaussian_filter(np.where(here,h,UNDER),.8)+puff+slow-UNDER)*np.sqrt(np.clip(1-(1-t)**2,0,1))*foot
        g=np.hypot(*np.gradient(y,STEP)); w=np.clip((nd.maximum_filter(g,3)-1.3)/1.2,0,1); y=y*(1-w)+nd.gaussian_filter(y,1.6)*w   # a steep bank hangs down smooth: the heads' rims would comb it
        if not is_still: y=np.where(t>=1,np.maximum(y,np.minimum(h,nd.maximum_filter(top,3)+1.3)),y)   # where SR2's clouds lie over the road the hollows between our heads do so too
        if is_still: m=(top>60)&(still<top)&(top<moving+30); m=nd.maximum_filter(np.where(m,1,0),3)>0; low=nd.minimum_filter(np.where(top>0,top,999),3); y=np.where(m,np.minimum(y,low-1.5),y)   # never over the ground one walks on
        out.append(np.where(here,np.maximum(y,UNDER),0))
    def light(h):
        """how bright each place is, 0-255: the sun's side of every head, and less of it down between them"""
        H=np.where(h>0,h,UNDER); g=np.gradient(H,STEP); n=np.stack([-g[0],np.ones_like(H),-g[1]],-1); n/=np.linalg.norm(n,axis=-1,keepdims=True)
        deep=np.clip((nd.gaussian_filter(H,3)-H)/5,-.6,1); return np.clip((.25+.75*np.clip(n@np.array([-.42,.78,-.46]),0,1))*(1-.42*deep),0,1)
    lit=[(light(o)*255).round().astype('u1') for o in out]
    raw=struct.pack('>5h',STEP,*CELLS,*LOW)+b''.join((o*32).round().astype('>i2').tobytes() for o in out)+b''.join(l.tobytes() for l in lit)
    p=os.path.join(ROOT,'src/main/resources/data/mcslime/labyrinth/core_road_clouds.bin'); open(p,'wb').write(gzip.compress(raw,9,mtime=0))
    print('clouds',CELLS,[(int((o>0).sum()),round(float(o[o>0].min()),1),round(float(o.max()),1)) for o in out],os.path.getsize(p),'bytes'); return out,lit
if __name__=='__main__': main()
