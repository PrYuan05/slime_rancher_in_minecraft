import sys
exec(open(sys.argv[2],encoding='utf-8').read().split("pal=root")[0])
pal=root["palette"]; names=[q.get('Name',q.get('id')).split(':')[1][:6] for q in pal]
grid={tuple(b['pos']):names[b['state']] for b in root['blocks']}
axis=sys.argv[3]; fixed=int(sys.argv[4]); lo,hi=map(int,sys.argv[5].split(','))
ys=range(int(sys.argv[6]),int(sys.argv[7]))
for y in reversed(ys):
    row=[]
    for t in range(lo,hi+1):
        p=(t,y,fixed) if axis=='z' else (fixed,y,t)
        n=grid.get(p,'.'); row.append({'cave_a':' ','air':' '}.get(n,n[0]))
    print(f"{y:2d} "+''.join(row))
print('   '+''.join(str(t%10) for t in range(lo,hi+1)))
