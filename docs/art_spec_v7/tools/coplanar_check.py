"""Python port of CoplanarFacesTest (PR #201): same-direction faces in one plane (0.01 px) that overlap.
Usage: coplanar_py.py <assets root> <model glob-ish prefixes...>  -> prints model, count, pairs."""
import json, math, os, sys, glob
from PIL import Image
A = sys.argv[1]; MODELS = os.path.join(A, 'models')
PLANE_EPS, AREA_EPS = 0.01 / 16, 1e-4
READ = {}
def read(m):
    if m not in READ: READ[m] = json.load(open(os.path.join(MODELS, m + '.json'), encoding='utf-8'))
    return READ[m]
def mc(id_):
    if id_.startswith('mcslime:') and os.path.exists(os.path.join(MODELS, id_[8:] + '.json')): return id_[8:]
    return None
def resolve(m, ref):
    for _ in range(32):
        if not ref.startswith('#'): break
        key = ref[1:]; found = None; cur = m
        while cur and found is None:
            r = read(cur)
            if key in r.get('textures', {}): found = r['textures'][key]
            else: cur = mc(r['parent']) if 'parent' in r else None
        if found is None: return ref
        ref = found
    return ref if ':' in ref else 'minecraft:' + ref
ONE = {}
def one_colour(t):
    if t in ONE: return ONE[t]
    ok = False
    if t.startswith('mcslime:'):
        p = os.path.join(A, 'textures', t[8:] + '.png')
        if os.path.exists(p):
            im = Image.open(p).convert('RGBA'); ok = len(set(im.getdata())) == 1
    ONE[t] = ok; return ok
def axis(ax, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return {'x': [[1,0,0],[0,c,-s],[0,s,c]], 'y': [[c,0,s],[0,1,0],[-s,0,c]]}.get(ax, [[c,-s,0],[s,c,0],[0,0,1]])
def mm(a, b): return [[sum(a[i][k]*b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
def mv(m, v): return [sum(m[i][k]*v[k] for k in range(3)) for i in range(3)]
def dot(a, b): return a[0]*b[0]+a[1]*b[1]+a[2]*b[2]
N = {'north': (0,0,-1), 'south': (0,0,1), 'east': (1,0,0), 'west': (-1,0,0), 'up': (0,1,0), 'down': (0,-1,0)}
def corners(d, f, t):
    return {'north': [(f[0],f[1],f[2]),(t[0],f[1],f[2]),(t[0],t[1],f[2]),(f[0],t[1],f[2])],
            'south': [(f[0],f[1],t[2]),(t[0],f[1],t[2]),(t[0],t[1],t[2]),(f[0],t[1],t[2])],
            'west': [(f[0],f[1],f[2]),(f[0],f[1],t[2]),(f[0],t[1],t[2]),(f[0],t[1],f[2])],
            'east': [(t[0],f[1],f[2]),(t[0],f[1],t[2]),(t[0],t[1],t[2]),(t[0],t[1],f[2])],
            'down': [(f[0],f[1],f[2]),(t[0],f[1],f[2]),(t[0],f[1],t[2]),(f[0],f[1],t[2])],
            'up': [(f[0],t[1],f[2]),(t[0],t[1],f[2]),(t[0],t[1],t[2]),(f[0],t[1],t[2])]}[d]
def faces(m):
    r = read(m); out = []
    glass = m.endswith('_glass'); no_ao = r.get('ambientocclusion', True) is False
    for ei, el in enumerate(r.get('elements', [])):
        f, t = el['from'], el['to']; rot = org = None
        if 'rotation' in el:
            ro = el['rotation']; org = ro['origin']
            rot = axis(ro['axis'], ro['angle']) if 'axis' in ro else mm(axis('z', ro.get('z', 0)), mm(axis('y', ro.get('y', 0)), axis('x', ro.get('x', 0))))
        for d, fo in el.get('faces', {}).items():
            p = [list(q) for q in corners(d, f, t)]; n = list(N[d])
            if rot:
                p = [[a + b for a, b in zip(mv(rot, [q[i]-org[i] for i in range(3)]), org)] for q in p]; n = mv(rot, n)
            p = [[c / 16 for c in q] for q in p]
            tex = resolve(m, fo.get('texture', ''))
            out.append(dict(model=m, el=ei, dir=d, pts=p, n=n, off=dot(n, p[0]), tex=tex, flat=one_colour(tex), glass=glass, noao=no_ao))
    return out
def sgn(n):
    for c in n:
        if abs(c) > 1e-6: return math.copysign(1, c)
    return 1
def key(n): s = sgn(n); return tuple(round(c*s*1000)/1000 for c in n)
def overlap(a, b):
    n = a['n']
    u = [0, -n[2], n[1]] if abs(n[0]) < 0.9 else [n[2], 0, -n[0]]
    ul = math.sqrt(dot(u, u)); u = [c/ul for c in u]
    v = [n[1]*u[2]-n[2]*u[1], n[2]*u[0]-n[0]*u[2], n[0]*u[1]-n[1]*u[0]]
    pa = [(dot(q, u), dot(q, v)) for q in a['pts']]; pb = [(dot(q, u), dot(q, v)) for q in b['pts']]
    for poly in (pa, pb):
        for i in range(len(poly)):
            p, q = poly[i], poly[(i+1) % len(poly)]
            ax, ay = -(q[1]-p[1]), q[0]-p[0]; l = math.hypot(ax, ay)
            if l < 1e-9: continue
            ax /= l; ay /= l
            ra = [x*ax+y*ay for x, y in pa]; rb = [x*ax+y*ay for x, y in pb]
            if min(max(ra), max(rb)) - max(min(ra), min(rb)) < AREA_EPS: return False
    return True
def check(fs):
    fs.sort(key=lambda f: (key(f['n']), sgn(f['n'])*f['off'])); bad = []
    for i, a in enumerate(fs):
        ka = key(a['n'])
        for b in fs[i+1:]:
            if key(b['n']) != ka: break
            if sgn(b['n'])*b['off'] - sgn(a['n'])*a['off'] > PLANE_EPS: break
            same = dot(a['n'], b['n']) > 0
            if not a['glass'] and not b['glass']:
                if not same: continue
                if a['flat'] and a['tex'] == b['tex'] and a['noao'] and b['noao']: continue
            if overlap(a, b): bad.append(f"#{a['el']} {a['dir']} / #{b['el']} {b['dir']}")
    return bad
if __name__ == '__main__':
    tot = 0
    for pat in sys.argv[2:]:
        for p in sorted(glob.glob(os.path.join(MODELS, pat + '.json'))):
            m = os.path.relpath(p, MODELS).replace('\\', '/')[:-5]
            b = check(faces(m)); tot += len(b)
            if b: print(m, len(b), b[:3])
    print('TOTAL', tot)
