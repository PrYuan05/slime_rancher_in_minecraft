import gzip,struct,sys
from PIL import Image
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
pal=root["palette"]; names=[q.get('Name',q.get('id')) for q in pal]
sx,sy,sz=root['size']
grid={}
for b in root['blocks']:
    x,y,z=b['pos']; grid[(x,y,z)]=names[b['state']]
col={'wine':(110,50,70),'lilac':(190,165,205),'boulder_rock_dark':(70,62,78),'boulder_rock':(105,95,112),'vine':(60,140,50),'stone_brick':(140,140,150),'ash':(60,58,60),'charwood':(30,25,25),'spike':(240,130,40)}
img=Image.new('RGB',(sx,sy),(150,190,230))
for x in range(sx):
    for y in range(sy):
        for z in range(sz-1,-1,-1):
            n=grid.get((x,y,z))
            if n is None or 'air' in n or n=='minecraft:structure_void': continue
            c=(200,200,200)
            for k,v in col.items():
                if k in n: c=v; break
            dep=(sz-1-z); c=tuple(max(0,int(v*(1-dep*0.015))) for v in c)
            img.putpixel((x,sy-1-y),c); break
img.resize((sx*12,sy*12),Image.NEAREST).save(sys.argv[2])
