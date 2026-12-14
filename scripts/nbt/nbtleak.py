import sys
exec(open(sys.argv[3],encoding='utf-8').read().split("pal=root")[0])
pal=root["palette"]; names=[q.get('Name',q.get('id')) for q in pal]
sx,sy,sz=root['size']; grid={}
for b in root['blocks']: grid[tuple(b['pos'])]=names[b['state']]
from collections import Counter
leak=[]; cnt=Counter()
for (x,y,z),n in grid.items():
    if n!='minecraft:cave_air': continue
    for d in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
        q=(x+d[0],y+d[1],z+d[2])
        if q not in grid or not (0<=q[0]<sx and 0<=q[1]<sy and 0<=q[2]<sz): leak.append((x,y,z)); break
for (x,y,z),n in grid.items():
    if z<=11: cnt[n]+=1
print('size',root['size'],'cave_air leaking to unset/edge:',len(leak),leak[:12])
print([(k,v) for k,v in cnt.most_common(12)])
