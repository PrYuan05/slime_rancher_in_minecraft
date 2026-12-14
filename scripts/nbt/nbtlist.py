import gzip,struct,sys
d=gzip.open(sys.argv[1]).read(); p=0
def rd(n):
    global p; r=d[p:p+n]; p+=n; return r
def payload(t):
    if t==1: return rd(1)[0]
    if t==2: return struct.unpack('>h',rd(2))[0]
    if t==3: return struct.unpack('>i',rd(4))[0]
    if t==4: return struct.unpack('>q',rd(8))[0]
    if t==5: return struct.unpack('>f',rd(4))[0]
    if t==6: return struct.unpack('>d',rd(8))[0]
    if t==7: n=struct.unpack('>i',rd(4))[0]; return rd(n)
    if t==8: n=struct.unpack('>H',rd(2))[0]; return rd(n).decode('utf-8','replace')
    if t==9:
        et=rd(1)[0]; n=struct.unpack('>i',rd(4))[0]; return [payload(et) for _ in range(n)]
    if t==10:
        o={}
        while True:
            tt=rd(1)[0]
            if tt==0: return o
            nm=payload(8); o[nm]=payload(tt)
    if t==11: n=struct.unpack('>i',rd(4))[0]; return [struct.unpack('>i',rd(4))[0] for _ in range(n)]
    if t==12: n=struct.unpack('>i',rd(4))[0]; return [struct.unpack('>q',rd(8))[0] for _ in range(n)]
t=rd(1)[0]; payload(8); root=payload(t)
pal=root["palette"] if "palette" in root else root["palettes"][0]
print(list(root.keys()), pal[0] if isinstance(pal,list) else type(pal))
names=[q.get('Name',q.get('id')) for q in pal]
want=sys.argv[2:]
from collections import defaultdict
pts=defaultdict(list)
for b in root['blocks']:
    nm=names[b['state']]
    for w in want:
        if w in nm: pts[w].append(b['pos'])
print('size',root['size'])
for w,l in pts.items():
    xs=[q[0] for q in l]; ys=[q[1] for q in l]; zs=[q[2] for q in l]
    print(w,len(l),sorted(map(tuple,l)))
