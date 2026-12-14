import sys
exec(open(sys.argv[2],encoding='utf-8').read().split("pal=root")[0])
pal=root["palette"]; names=[q.get('Name',q.get('id')) for q in pal]
grid={tuple(b['pos']):names[b['state']] for b in root['blocks']}
for a in sys.argv[3:]:
    x,y,z=map(int,a.split(',')); print(a, grid.get((x,y,z)), 'below:',grid.get((x,y-1,z)))
# hall extent at walking level y3..y20: air columns
air=[p for p,n in grid.items() if n=='minecraft:cave_air' and p[2]<=12]
print('hall air x',min(p[0] for p in air),max(p[0] for p in air),'y',min(p[1] for p in air),max(p[1] for p in air),'z',min(p[2] for p in air),max(p[2] for p in air))
