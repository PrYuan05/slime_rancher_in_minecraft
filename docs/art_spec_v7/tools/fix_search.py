"""Pass 4: for each pair still sharing a plane, try moving either part 0.5 or 1 px either way along the shared
normal and keep the first move that lowers the model's count (greedy, until none helps)."""
import json, os, sys, glob, importlib.util, copy
here = os.path.dirname(os.path.abspath(__file__))
sys.argv = [sys.argv[0], 'src/main/resources/assets/mcslime'] + sys.argv[1:]
spec = importlib.util.spec_from_file_location('cp', os.path.join(here, 'coplanar_check.py')); cp = importlib.util.module_from_spec(spec); spec.loader.exec_module(cp)
def is_layer(r, f):
    """A deliberate layer (a tinted overlay like the grass block's side, or a texture named *overlay*): never drop or move it."""
    fd = r['elements'][f['el']]['faces'].get(f['dir'], {})
    return 'tintindex' in fd or 'overlay' in fd.get('texture', '')
def count(m, r): cp.READ[m] = r; return cp.check(cp.faces(m))
total = 0
for pat in sys.argv[2:]:
    for p in sorted(glob.glob(os.path.join(cp.MODELS, pat + '.json'))):
        m = os.path.relpath(p, cp.MODELS).replace('\\', '/')[:-5]
        cp.READ.pop(m, None); r = cp.read(m); bad = cp.check(cp.faces(m)); changed = False
        while bad:
            best = None
            for pair in bad:
                sides = [{'el': int(x.split()[0][1:]), 'dir': x.split()[1]} for x in pair.split(' / ')]
                if any(is_layer(r, f) for f in sides): continue
                for side in pair.split(' / '):
                    el, d = int(side.split()[0][1:]), side.split()[1]
                    n = cp.N[d]
                    for step in (0.5, -0.5, 1.0, -1.0):
                        t = copy.deepcopy(r); e = t['elements'][el]
                        if 'rotation' in e: continue_ok = True
                        dv = [c * step for c in n]
                        for k in ('from', 'to'): e[k] = [round(e[k][i] + dv[i], 4) for i in range(3)]
                        if 'rotation' in e: e['rotation']['origin'] = [round(e['rotation']['origin'][i] + dv[i], 4) for i in range(3)]
                        if any(not -16 <= e[key][i] <= 32 for key in ('from', 'to') for i in range(3)): continue
                        nb = count(m, t)
                        if len(nb) < len(bad) and (best is None or len(nb) < len(best[1])): best = (t, nb)
                    if best and not best[1]: break
                if best and not best[1]: break
            if not best: break
            r, bad = best; changed = True
        cp.READ[m] = r
        if changed:
            l2 = open(p, encoding='utf-8').read().replace('\r\n', '\n').split('\n')[1]; ind = len(l2) - len(l2.lstrip(' '))
            s = json.dumps(r, indent=ind) + '\n'
            if b'\r\n' in open(p, 'rb').read(): s = s.replace('\n', '\r\n')
            open(p, 'w', encoding='utf-8', newline='').write(s)
        total += len(bad)
        if bad: print(m, len(bad), bad[:3])
print('LEFT', total)
