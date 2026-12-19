"""Pass 1 (skill G-2: delete the covered face): for each same-direction overlapping pair in one plane where one face
lies wholly inside the other, drop the smaller face (the larger draws that surface). Prints what is left."""
import json, os, sys, glob
sys.argv = [sys.argv[0], 'src/main/resources/assets/mcslime'] + sys.argv[1:]
import importlib.util
spec = importlib.util.spec_from_file_location('cp', os.path.join(os.path.dirname(__file__), 'coplanar_check.py')); cp = importlib.util.module_from_spec(spec); spec.loader.exec_module(cp)
def indent_of(p):
    l2 = open(p, encoding='utf-8').read().replace('\r\n', '\n').split('\n')[1]
    return len(l2) - len(l2.lstrip(' '))
def is_layer(r, f):
    """A deliberate layer (a tinted overlay like the grass block's side, or a texture named *overlay*): never drop or move it."""
    fd = r['elements'][f['el']]['faces'].get(f['dir'], {})
    return 'tintindex' in fd or 'overlay' in fd.get('texture', '')
def rect(f):
    n = f['n']; u = [0, -n[2], n[1]] if abs(n[0]) < 0.9 else [n[2], 0, -n[0]]
    import math
    ul = math.sqrt(cp.dot(u, u)); u = [c/ul for c in u]; v = [n[1]*u[2]-n[2]*u[1], n[2]*u[0]-n[0]*u[2], n[0]*u[1]-n[1]*u[0]]
    return [(cp.dot(q, u), cp.dot(q, v)) for q in f['pts']]
def inside(small, big, eps=1e-4):
    # big is a convex quad: every corner of small on the inner side of each big edge
    n = len(big); area = sum(big[i][0]*big[(i+1)%n][1]-big[(i+1)%n][0]*big[i][1] for i in range(n)); s = 1 if area > 0 else -1
    for i in range(n):
        p, q = big[i], big[(i+1)%n]
        for r in small:
            if s*((q[0]-p[0])*(r[1]-p[1])-(q[1]-p[1])*(r[0]-p[0])) < -eps: return False
    return True
def area(poly):
    n = len(poly); return abs(sum(poly[i][0]*poly[(i+1)%n][1]-poly[(i+1)%n][0]*poly[i][1] for i in range(n)))/2
total_left = 0
for pat in sys.argv[2:]:
    for p in sorted(glob.glob(os.path.join(cp.MODELS, pat + '.json'))):
        m = os.path.relpath(p, cp.MODELS).replace('\\', '/')[:-5]
        changed = False
        for _ in range(200):
            cp.READ.pop(m, None)
            fs = cp.faces(m); bad = []
            fs.sort(key=lambda f: (cp.key(f['n']), cp.sgn(f['n'])*f['off']))
            done = False
            for i, a in enumerate(fs):
                for b in fs[i+1:]:
                    if cp.key(b['n']) != cp.key(a['n']) or cp.sgn(b['n'])*b['off'] - cp.sgn(a['n'])*a['off'] > cp.PLANE_EPS: break
                    if cp.dot(a['n'], b['n']) <= 0 or not cp.overlap(a, b): continue
                    if a['flat'] and a['tex'] == b['tex'] and a['noao'] and b['noao']: continue
                    if a['tex'] != b['tex'] or is_layer(cp.READ[m], a) or is_layer(cp.READ[m], b): continue   # only a same-texture face may be dropped
                    ra, rb = rect(a), rect(b)
                    small = b if area(rb) <= area(ra) else a; big = a if small is b else b
                    if inside(rect(small), rect(big)):
                        r = cp.READ[m]; del r['elements'][small['el']]['faces'][small['dir']]
                        done = changed = True; break
                if done: break
            if not done: break
        if changed:
            s = json.dumps(cp.READ[m], indent=indent_of(p)) + '\n'
            raw = open(p, 'rb').read(); s = s.replace('\n', '\r\n') if b'\r\n' in raw else s
            open(p, 'w', encoding='utf-8', newline='').write(s)
        cp.READ.pop(m, None)
        left = cp.check(cp.faces(m)); total_left += len(left)
        if left: print(m, len(left), left[:2])
print('LEFT', total_left)
