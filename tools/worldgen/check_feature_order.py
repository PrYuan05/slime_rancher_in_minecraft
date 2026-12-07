"""Checks that biome feature lists cannot form a FeatureSorter cycle, and (with "write") reorders the
vanilla features in mcslime biomes by vanilla's own order, keeping mcslime features last in each step.

Usage: extract data/minecraft/worldgen/biome/*.json from the 26.3 client jar into <vanilla_dir>, then
  python tools/worldgen/check_feature_order.py <vanilla_dir>/data/minecraft/worldgen/biome src/main/resources/data/mcslime [check|write]
"""
import json,glob,os,sys
from graphlib import TopologicalSorter
vdir,mod,write=sys.argv[1],sys.argv[2],sys.argv[3]=='write'
steps=["raw_generation","lakes","local_modifications","underground_structures","surface_structures","strongholds","underground_ores","underground_decoration","fluid_springs","vegetal_decoration","top_layer_modification"]
vanilla={os.path.basename(f)[:-5]:json.load(open(f))['features'] for f in glob.glob(vdir+'/*.json')}
ts=TopologicalSorter()
for L in vanilla.values():
    flat=[x for st in L for x in st]
    for x in flat: ts.add(x)
    for a,c in zip(flat,flat[1:]): ts.add(c,a)
order={x:i for i,x in enumerate(ts.static_order())}
modb={}
for f in glob.glob(mod+'/worldgen/biome/*.json'):
    d=json.load(open(f)); L=d['features']
    for si,st in enumerate(L):
        van=sorted([x for x in st if not x.startswith('mcslime:')],key=lambda x:order.get(x,10**6))
        L[si]=van+[x for x in st if x.startswith('mcslime:')]
    modb[os.path.basename(f)[:-5]]=L
    if write: json.dump(d,open(f,'w'),indent=2)
# full check: vanilla + mod biomes + biome-modifier appends
def tagvals(t):
    ns,path=t[1:].split(':'); p=f"{mod}/tags/worldgen/biome/{path}.json"; out=[]
    if ns=='mcslime' and os.path.exists(p):
        for v in json.load(open(p))['values']:
            v=v if isinstance(v,str) else v['id']; out+= tagvals(v) if v.startswith('#') else [v]
    return out
allb={'minecraft:'+k:[list(s) for s in v] for k,v in vanilla.items()}
allb.update({'mcslime:'+k:[list(s) for s in v] for k,v in modb.items()})
for f in glob.glob(mod+'/neoforge/biome_modifier/*.json'):
    d=json.load(open(f))
    if d.get('type')!='neoforge:add_features': continue
    bs=tagvals(d['biomes']) if d['biomes'].startswith('#') else [d['biomes']]
    feats=[d['features']] if isinstance(d['features'],str) else d['features']
    si=steps.index(d['step'])
    for b in bs:
        if b in allb:
            while len(allb[b])<=si: allb[b].append([])
            allb[b][si]+=feats
ts2=TopologicalSorter()
for L in allb.values():
    flat=[x for st in L for x in st]
    for x in flat: ts2.add(x)
    for a,c in zip(flat,flat[1:]): ts2.add(c,a)
try:
    ts2.prepare(); print("OK: no feature order cycles")
except Exception as e: print("CYCLE:", e.args[1][:12])
