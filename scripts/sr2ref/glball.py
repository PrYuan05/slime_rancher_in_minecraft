# Renders every mesh in a .glb (grey shading, 4 views, auto-fit). usage: glball.py <in.glb> <out.png>
import sys, os, numpy as np
src=open(os.path.join(os.path.dirname(__file__),'glbmesh.py'),encoding='utf-8').read()
src=src.replace("f,want,out=sys.argv[1],sys.argv[2],sys.argv[3]","f,out=sys.argv[1],sys.argv[2]; want=None")
src=src.replace("    if name!=want: continue\n","")
src=src.replace("T=np.vstack(tris)","T=np.vstack(tris); c=(T.reshape(-1,3).max(0)+T.reshape(-1,3).min(0))/2; T=T-c; T=T/np.abs(T).max()*1.15")
exec(compile(src,'glbmesh','exec'))
