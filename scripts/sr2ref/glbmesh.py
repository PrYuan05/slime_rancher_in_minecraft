import json,struct,sys,os
import numpy as np
from PIL import Image
exec(open(os.path.join(os.path.dirname(__file__),'glbbounds.py'),encoding='utf-8').read().split('for f in sys.argv')[0])
f,want,out=sys.argv[1],sys.argv[2],sys.argv[3]
b=open(f,'rb').read(); l=struct.unpack('<I',b[12:16])[0]; g=json.loads(b[20:20+l])
bin0=20+l; bl=struct.unpack('<I',b[bin0:bin0+4])[0]; BIN=b[bin0+8:bin0+8+bl]
def acc(i):
    a=g['accessors'][i]; v=g['bufferViews'][a['bufferView']]
    n={'SCALAR':1,'VEC2':2,'VEC3':3,'VEC4':4}[a['type']]
    dt={5126:np.float32,5123:np.uint16,5125:np.uint32,5121:np.uint8}[a['componentType']]
    off=v.get('byteOffset',0)+a.get('byteOffset',0); st=v.get('byteStride',0)
    if st and st!=n*np.dtype(dt).itemsize:
        raw=np.frombuffer(BIN,np.uint8,count=st*a['count'],offset=off).reshape(a['count'],st)
        return raw[:,:n*np.dtype(dt).itemsize].copy().view(dt).reshape(a['count'],n)
    return np.frombuffer(BIN,dt,count=a['count']*n,offset=off).reshape(a['count'],n)
tris=[]
for name,mi,Wm in nodes_world(g):
    if name!=want: continue
    for p in g['meshes'][mi]['primitives']:
        P=acc(p['attributes']['POSITION']).astype(float); P=(Wm@np.c_[P,np.ones(len(P))].T).T[:,:3]
        I=acc(p['indices']).ravel().astype(int); tris.append(P[I].reshape(-1,3,3))
T=np.vstack(tris)
# simple z-buffer renders: shaded by normal, views: front(-z), side(+x), top, 3/4
def render(T,R,size=300,scale=110):
    V=T@R.T; n=np.cross(V[:,1]-V[:,0],V[:,2]-V[:,0]); n/=np.linalg.norm(n,axis=1)[:,None]+1e-9
    img=np.full((size,size),0.12); zb=np.full((size,size),-1e9)
    L=np.array([0.4,0.7,0.6]); L/=np.linalg.norm(L)
    for t,nn in zip(V,n):
        if nn[2]<=0: continue
        s=t[:,:2]*scale+[size/2,size/2+40]; s[:,1]=size-s[:,1]
        x0,y0=np.floor(s.min(0)).astype(int); x1,y1=np.ceil(s.max(0)).astype(int)
        x0,y0=max(x0,0),max(y0,0); x1,y1=min(x1,size-1),min(y1,size-1)
        if x1<x0 or y1<y0: continue
        xs,ys=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
        a,bb,c=s; d=(bb[1]-c[1])*(a[0]-c[0])+(c[0]-bb[0])*(a[1]-c[1])
        if abs(d)<1e-9: continue
        w1=((bb[1]-c[1])*(xs-c[0])+(c[0]-bb[0])*(ys-c[1]))/d; w2=((c[1]-a[1])*(xs-c[0])+(a[0]-c[0])*(ys-c[1]))/d; w3=1-w1-w2
        m=(w1>=0)&(w2>=0)&(w3>=0); z=w1*t[0,2]+w2*t[1,2]+w3*t[2,2]
        sub=zb[y0:y1+1,x0:x1+1]; upd=m&(z>sub); sub[upd]=z[upd]
        img[y0:y1+1,x0:x1+1][upd]=0.25+0.7*max(0,nn@L)
    return img
def rot(yaw,pitch):
    cy,sy=np.cos(yaw),np.sin(yaw); cp,sp=np.cos(pitch),np.sin(pitch)
    Ry=np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]]); Rx=np.array([[1,0,0],[0,cp,-sp],[0,sp,cp]]); return Rx@Ry
views=[rot(0,0),rot(np.pi/2,0),rot(0,np.pi/2*0.999),rot(np.pi/4,0.45)]
ims=[render(T,R) for R in views]
im=np.hstack(ims); Image.fromarray((im*255).astype(np.uint8)).save(out)
print(T.shape)
