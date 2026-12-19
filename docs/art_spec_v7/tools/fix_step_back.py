"""Pass 2 (skill G-2: step back 0.5 px): for each same-direction overlapping pair in one plane, move the smaller
element 0.5 px against the shared face's normal (into the larger part), with its rotation origin. Each element moves
at most 3 times; elements with no faces left are dropped. Prints what is left."""
import json, os, sys, glob, importlib.util
here = os.path.dirname(os.path.abspath(__file__))
sys.argv = [sys.argv[0], 'src/main/resources/assets/mcslime'] + sys.argv[1:]
spec = importlib.util.spec_from_file_location('cp', os.path.join(here, 'coplanar_check.py')); cp = importlib.util.module_from_spec(spec); spec.loader.exec_module(cp)
MAXMOVE = int(os.environ.get("MAXMOVE", "3"))
def is_layer(r, f):
    """A deliberate layer (a tinted overlay like the grass block's side, or a texture named *overlay*): never drop or move it."""
    fd = r['elements'][f['el']]['faces'].get(f['dir'], {})
    return 'tintindex' in fd or 'overlay' in fd.get('texture', '')
def indent_of(p):
    l2 = open(p, encoding='utf-8').read().replace('\r\n', '\n').split('\n')[1]
    return len(l2) - len(l2.lstrip(' '))
def vol(e): return (e['to'][0]-e['from'][0])*(e['to'][1]-e['from'][1])*(e['to'][2]-e['from'][2])
left_total = 0
for pat in sys.argv[2:]:
    for p in sorted(glob.glob(os.path.join(cp.MODELS, pat + '.json'))):
        m = os.path.relpath(p, cp.MODELS).replace('\\', '/')[:-5]
        cp.READ.pop(m, None); r = cp.read(m)
        if 'elements' not in r: continue
        r['elements'] = [e for e in r['elements'] if e.get('faces')]
        moved = {}; changed = False
        for _ in range(400):
            fs = cp.faces(m); fs.sort(key=lambda f: (cp.key(f['n']), cp.sgn(f['n'])*f['off'])); hit = None
            for i, a in enumerate(fs):
                for b in fs[i+1:]:
                    if cp.key(b['n']) != cp.key(a['n']) or cp.sgn(b['n'])*b['off'] - cp.sgn(a['n'])*a['off'] > cp.PLANE_EPS: break
                    if cp.dot(a['n'], b['n']) <= 0 or not cp.overlap(a, b): continue
                    if a['flat'] and a['tex'] == b['tex'] and a['noao'] and b['noao']: continue
                    if is_layer(r, a) or is_layer(r, b): continue
                    ea, eb = r['elements'][a['el']], r['elements'][b['el']]
                    cands = sorted([(vol(ea), a['el']), (vol(eb), b['el'])])
                    pick = next((k for _, k in cands if moved.get(k, 0) < MAXMOVE), None)
                    if pick is not None: hit = (pick, a['n']); break
                if hit: break
            if not hit: break
            k, n = hit; e = r['elements'][k]; d = [-c * 0.5 for c in n]
            if any(not -16 <= e[key][i] + d[i] <= 32 for key in ('from', 'to') for i in range(3)): moved[k] = MAXMOVE; continue
            for key in ('from', 'to'): e[key] = [round(e[key][i] + d[i], 4) for i in range(3)]
            if 'rotation' in e: e['rotation']['origin'] = [round(e['rotation']['origin'][i] + d[i], 4) for i in range(3)]
            moved[k] = moved.get(k, 0) + 1; changed = True
        if changed or len(r['elements']) != len(json.load(open(p, encoding='utf-8')).get('elements', [])):
            s = json.dumps(r, indent=indent_of(p)) + '\n'
            if b'\r\n' in open(p, 'rb').read(): s = s.replace('\n', '\r\n')
            open(p, 'w', encoding='utf-8', newline='').write(s)
        cp.READ.pop(m, None); left = cp.check(cp.faces(m)); left_total += len(left)
        if left: print(m, len(left), left[:2])
print('LEFT', left_total)
