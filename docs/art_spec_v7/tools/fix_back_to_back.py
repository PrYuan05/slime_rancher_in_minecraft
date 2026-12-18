"""Pass 3 (models named *_glass, where the check counts back-to-back faces too): a face pointing into a touching part
whose face (back to back, same plane) covers it wholly is hidden inside that part: drop it."""
import json, os, sys, glob, importlib.util
here = os.path.dirname(os.path.abspath(__file__))
sys.argv = [sys.argv[0], 'src/main/resources/assets/mcslime'] + sys.argv[1:]
def load(n):
    spec = importlib.util.spec_from_file_location(n, os.path.join(here, n + '.py')); m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m); return m
cp = load('coplanar_check')
fc = load('fix_covered_faces') if False else None
def rect(f):
    import math
    n = f['n']; u = [0, -n[2], n[1]] if abs(n[0]) < 0.9 else [n[2], 0, -n[0]]
    ul = math.sqrt(cp.dot(u, u)); u = [c/ul for c in u]; v = [n[1]*u[2]-n[2]*u[1], n[2]*u[0]-n[0]*u[2], n[0]*u[1]-n[1]*u[0]]
    return [(cp.dot(q, u), cp.dot(q, v)) for q in f['pts']]
def inside(small, big, eps=1e-4):
    n = len(big); area = sum(big[i][0]*big[(i+1)%n][1]-big[(i+1)%n][0]*big[i][1] for i in range(n)); s = 1 if area > 0 else -1
    return all(s*((big[(i+1)%n][0]-big[i][0])*(r[1]-big[i][1])-(big[(i+1)%n][1]-big[i][1])*(r[0]-big[i][0])) >= -eps for i in range(n) for r in small)
total = 0
for pat in sys.argv[2:]:
    for p in sorted(glob.glob(os.path.join(cp.MODELS, pat + '.json'))):
        m = os.path.relpath(p, cp.MODELS).replace('\\', '/')[:-5]
        cp.READ.pop(m, None); r = cp.read(m); fs = cp.faces(m); drop = set()
        fs.sort(key=lambda f: (cp.key(f['n']), cp.sgn(f['n'])*f['off']))
        for i, a in enumerate(fs):
            for b in fs[i+1:]:
                if cp.key(b['n']) != cp.key(a['n']) or cp.sgn(b['n'])*b['off'] - cp.sgn(a['n'])*a['off'] > cp.PLANE_EPS: break
                if cp.dot(a['n'], b['n']) > 0 or not cp.overlap(a, b): continue
                ra, rb = rect(a), rect(b)
                if inside(ra, rb): drop.add((a['el'], a['dir']))
                if inside(rb, ra): drop.add((b['el'], b['dir']))
        for el, d in drop: r['elements'][el]['faces'].pop(d, None)
        r['elements'] = [e for e in r['elements'] if e.get('faces')]
        if drop:
            l2 = open(p, encoding='utf-8').read().replace('\r\n', '\n').split('\n')[1]; ind = len(l2) - len(l2.lstrip(' '))
            s = json.dumps(r, indent=ind) + '\n'
            if b'\r\n' in open(p, 'rb').read(): s = s.replace('\n', '\r\n')
            open(p, 'w', encoding='utf-8', newline='').write(s)
        cp.READ.pop(m, None); left = cp.check(cp.faces(m)); total += len(left)
        print(m, 'dropped', len(drop), 'left', len(left), left[:3])
print('LEFT', total)
