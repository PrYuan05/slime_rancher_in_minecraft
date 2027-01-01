"""Mends the Waterworks' round linings in the finished files (joint_mends.json keeps every cell, so a building made anew gets them again):

  1. The flat sheets that close a partly solid cell (Lining.lids, whole stones, half slabs) touch the curve, and the bricks are flat where the curve is round:
     at the crown and at the joints of the strips a sheet stood up to .8 px before the bricks, as a dark groove along the vault and as dark saw teeth.
     Their px that have a brick close behind them are taken away.
  2. Bricks that fitted no cell, or whose cell another building took, are missing: a dark hole in the vault. `gaps` (json) lists them as ww_lining.Lining.box
     takes them; each goes into a cell near it, a hair further back than its neighbours and a px longer, so that nothing is over anything else.

Run from the root of the repo: python -X utf8 -I scripts/sr2/ww_lining_mend.py [gaps.json] [--dry]
"""
import hashlib, json, math, os, re, sys, tempfile
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import numpy as np
from concurrent.futures import ProcessPoolExecutor

MODEL = 'src/main/resources/assets/mcslime/models/block/labyrinth_waterworks_lining/p%d.json'
DIR = {'west': (0, -1), 'east': (0, 1), 'down': (1, -1), 'up': (1, 1), 'north': (2, -1), 'south': (2, 1)}
NEAR, FAR = .8 / 16, 4 / 16                                     # how far a sheet may stand before a brick to go; how far behind one it may lie
PART = re.compile(r'waterworks_lining\[part=(\d+)')


def turn(r):
    if not r:
        return np.eye(3)
    a = {k: math.radians(r.get(k, 0)) for k in 'xyz'} if 'axis' not in r else {k: math.radians(r['angle']) if k == r['axis'] else 0. for k in 'xyz'}
    (cx, sx), (cy, sy), (cz, sz) = ((math.cos(a[k]), math.sin(a[k])) for k in 'xyz')
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])


_MODELS, _FACES = {}, {}


def model(k):
    if k not in _MODELS:
        _MODELS[k] = json.load(open(MODEL % k, encoding='utf-8'))
    return _MODELS[k]


def more(models):
    """parts that are not on disk yet, for a helper process"""
    _MODELS.update(models)


def bricks(k):
    """the faces of a part's turned pieces: (middle, outward, half one way, half the other) in blocks"""
    if k not in _FACES:
        out = []
        for e in model(k).get('elements', ()):
            if e.get('rotation'):
                R, o, a, b = turn(e['rotation']), np.array(e['rotation']['origin'], float), np.array(e['from'], float), np.array(e['to'], float)
                m, h = (R @ ((a + b) / 2 - o) + o) / 16, (b - a) / 32
                for f in e['faces']:
                    if model(k)['textures'].get(e['faces'][f]['texture'][1:], '').endswith('light_blue_stained_glass'):
                        continue
                    ax, sg = DIR[f]
                    u, v = (i for i in range(3) if i != ax)
                    out.append((m + R[:, ax] * sg * h[ax], R[:, ax] * sg, R[:, u] * h[u], R[:, v] * h[v]))
        _FACES[k] = out
    return _FACES[k]


def rects(M):
    """a mask in as few rectangles as come easily: (a0, a1, b0, b1)"""
    M, out = M.copy(), []
    while M.any():
        a, b = np.argwhere(M)[0]
        b1 = b
        while b1 < M.shape[1] and M[a, b1]:
            b1 += 1
        a1 = a
        while a1 < M.shape[0] and M[a1, b:b1].all():
            a1 += 1
        M[a:a1, b:b1] = False
        out.append((int(a), int(a1), int(b), int(b1)))
    return out


def cut(e, f, keep, us, vs, u, v):
    """what stays of a face: flat pieces with only that face"""
    face, out = e['faces'][f], []
    for a0, a1, b0, b1 in rects(keep):
        n = {k: x for k, x in e.items() if k != 'faces'}
        n['from'], n['to'] = list(e['from']), list(e['to'])
        n['from'][u], n['to'][u], n['from'][v], n['to'][v] = (round(float(x), 3) + 0. for x in (us[a0], us[a1], vs[b0], vs[b1]))
        g = dict(face)
        if 'uv' in g:
            (U, su), (V, sv) = RUNS[f]
            ends = {u: (us[a0], us[a1], us[0], us[-1]), v: (vs[b0], vs[b1], vs[0], vs[-1])}
            part = lambda k, s: ((ends[k][0] - ends[k][2]) / (ends[k][3] - ends[k][2]), (ends[k][1] - ends[k][2]) / (ends[k][3] - ends[k][2])) if s > 0 else ((ends[k][3] - ends[k][1]) / (ends[k][3] - ends[k][2]), (ends[k][3] - ends[k][0]) / (ends[k][3] - ends[k][2]))
            (p0, p1), (q0, q1), (x0, y0, x1, y1) = part(U, su), part(V, sv), g['uv']
            g['uv'] = [round(w, 4) for w in (x0 + (x1 - x0) * p0, y0 + (y1 - y0) * q0, x0 + (x1 - x0) * p1, y0 + (y1 - y0) * q1)]
        n['faces'] = {f: g}
        out.append(n)
    return out


RUNS = {'up': ((0, 1), (2, 1)), 'down': ((0, 1), (2, -1)), 'north': ((0, -1), (1, -1)), 'south': ((0, 1), (1, -1)), 'west': ((2, 1), (1, -1)), 'east': ((2, -1), (1, -1))}


def sunk(job):
    """the cells of one building whose sheets stand before the bricks: {cell: its elements without those px}"""
    cells, mine = job
    at = {}
    for c, k in cells.items():
        for C, n, U, V in bricks(k):
            C = C + c
            r = np.abs(U) + np.abs(V) + .1
            lo = np.floor(C - r).astype(int)
            for d in np.ndindex(*(np.floor(C + r).astype(int) - lo + 1)):
                at.setdefault(tuple((lo + d).tolist()), []).append((C, n, U, V))
    done, px = {}, 0
    for c in mine:
        els, new, hit = model(cells[c]).get('elements', ()), [], False
        for e in els:
            if e.get('rotation'):
                new.append(e)
                continue
            lo, hi, left = np.array(e['from'], float), np.array(e['to'], float), dict(e['faces'])
            extra = []
            for f, face in e['faces'].items():
                ax, sg = DIR[f]
                u, v = (i for i in range(3) if i != ax)
                if hi[u] - lo[u] < 1e-6 or hi[v] - lo[v] < 1e-6:
                    continue
                plane = (hi if sg > 0 else lo)[ax] / 16 + c[ax]
                near = {}
                a, b = np.floor(lo / 16 + c - .01).astype(int), np.floor(hi / 16 + c + .01).astype(int)
                a[ax] = b[ax] = int(math.floor(plane))
                for w in ((0, 0, 0), tuple(-int(i == ax) for i in range(3))):
                    for d in np.ndindex(*(b - a + 1)):
                        for g in at.get(tuple((a + d + w).tolist()), ()):
                            near[id(g[0])] = g
                near = [g for g in near.values() if g[1][ax] * sg > .05]
                if not near:
                    continue
                us, vs = (np.append(np.arange(lo[k], hi[k] - 1e-6), hi[k]) for k in (u, v))
                C, N, U, V = (np.array([g[i] for g in near]) for i in range(4))
                inset = .03
                def over(pu, pv, deep=0., near=NEAR):
                    P = np.zeros((len(us) - 1, len(vs) - 1, 3))
                    P[..., ax] = plane - sg * deep
                    P[..., u] = (us[:-1] + (us[1:] - us[:-1]) * pu)[:, None] / 16 + c[u]
                    P[..., v] = (vs[:-1] + (vs[1:] - vs[:-1]) * pv)[None] / 16 + c[v]
                    D = P[..., None, :] - C
                    du, dv = (np.abs((D * W).sum(-1)) / np.sqrt((W * W).sum(1)) - np.sqrt((W * W).sum(1)) for W in (U, V))      # how far past the brick's edge
                    dn = (D * N).sum(-1)
                    near_ = (du <= 1 / 16) & (dv <= 1 / 16) & (dn < near) & (dn > -FAR)
                    return dn, (du <= 1e-4) & (dv <= 1e-4) | near_ & (near_.sum(-1, keepdims=True) > 1)                         # in the corner where two bricks meet: hidden by both
                all_, out_ = np.ones((len(us) - 1, len(vs) - 1), bool), np.zeros((len(us) - 1, len(vs) - 1), bool)
                for pu, pv in ((.5, .5), (inset, inset), (inset, 1 - inset), (1 - inset, inset), (1 - inset, 1 - inset)):
                    far = NEAR if pu == .5 else 2 * NEAR              # on a slope one corner of a px stands out further than its middle
                    dn, on = over(pu, pv, near=far)
                    deep = over(pu, pv, 1.5 / 16, near=far)[1]        # the brick goes on behind the sheet's plane: no slit beside its edge
                    all_ &= (on & deep & (dn < far) & (dn > -FAR)).any(-1)
                    out_ |= (on & (dn > .0005) & (dn < NEAR)).any(-1)
                off = all_ & out_
                if not off.any() or face.get('rotation') and not off.all():
                    continue
                hit, px = True, px + int(off.sum())
                del left[f]
                extra += cut(e, f, ~off, us, vs, u, v)
            if left:
                new.append({**e, 'faces': left} if len(left) < len(e['faces']) else e)
            new += extra
        if hit:
            done[c] = new
    return done, px


def main():
    import check_joins as cj, joint_mend, ww_lining as lin, ww_stones as stones
    names = [a for a in sys.argv[1:] if not a.startswith('--')]
    w = cj.World()
    part = np.array([int(m[1]) if (m := PART.search(str(s))) else -1 for s in w.states])
    k = part[w.sid]
    I = np.flatnonzero(k >= 0)
    cells, own, state = {}, {}, {}
    for p, q, o, s in zip(w.pos[I].tolist(), k[I].tolist(), w.own[I].tolist(), w.sid[I].tolist()):
        cells[tuple(p)], own[tuple(p)], state[tuple(p)] = q, w.names[o], str(w.states[s])
    lin.open_parts()
    rows = [line.split()[1:] for line in open(lin.LIST, encoding='utf-8')]
    els, tex = {}, {}

    # bricks that are missing
    for g in json.load(open(names[0], encoding='utf-8')) if names else ():
        near = {c for d in lin.ROUND_ABOUT for c in [tuple(int(v) for v in np.floor(np.array(g['look']) / 16).astype(int) + d)] if c in cells}
        L = lin.Lining(near)
        L.loose = .55
        Q, size = np.array(g['Q']), list(g['size'])
        ax = DIR[next(iter(g['faces']))]
        back = -Q[:, ax[0]] * ax[1] * g.get('back', .13)
        got = L.box(np.array(g['mid']) + back, Q, size, g['faces'], g['look'], g.get('halves', 2))
        assert got and not L.lost, ('fits nowhere', g)
        for c, _ in got:
            new = L.els[c]
            L.els[c] = []
            if c not in els:
                m = json.loads(json.dumps(model(cells[c])))
                els[c], tex[c] = list(m.get('elements', [])), dict(m['textures'])
            for e in new:
                e['faces'] = {f: dict(v) for f, v in e['faces'].items()}
                for f in e['faces'].values():
                    s, lev = f['texture'][1:].split('@')
                    stone, _, v = s.partition('_')
                    tex[c][f'{s}_{lev}'] = stones.sheet(f'mcslime:block/{lin.STONES[stone]}_ctm{"_" + v if v else ""}' + ('' if lev == '100' else f'_shade{lev}'))
                    f['texture'] = f'#{s}_{lev}'
                els[c].append(e)
    print('bricks put in: cells', len(els))
    new, count = {}, len(lin.PARTS)
    known, lines = {}, []

    def part_of(c, elements, textures):
        nonlocal count
        bits, kind = rows[cells[c]]
        used = {f['texture'][1:] for e in elements for f in e['faces'].values()} | {'particle'}
        m = {**model(cells[c]), 'textures': {a: b for a, b in textures.items() if a in used}, 'elements': elements}
        key = hashlib.sha1(json.dumps(['mend', m, bits, kind], sort_keys=True).encode()).hexdigest()[:16]
        if key not in known:
            if key in lin.PARTS:
                known[key] = lin.PARTS[key]
            else:
                known[key] = count
                new[count] = m
                lines.append(f'{key} {bits} {kind}')
                count += 1
        return known[key]

    after = dict(cells)
    for c in els:                                               # first the bricks: the sheets are measured against them too
        _MODELS[n] = new[n] if (n := part_of(c, els[c], tex[c])) in new else model(n)
        after[c] = n
    base = dict(after)
    groups = {}
    for c in cells:
        groups.setdefault(own[c], []).append(c)
    jobs = []
    for name, mine in groups.items():
        lo, hi = np.min(mine, 0) - 3, np.max(mine, 0) + 3
        here = {c: q for c, q in base.items() if all(a <= v <= b for a, v, b in zip(lo, c, hi))}
        for i in range(n := 1 + len(mine) // 4000):
            jobs.append((name, (here, mine[i::n])))
    with ProcessPoolExecutor(5, initializer=more, initargs=(dict(new),)) as ex:
        for (name, _), (done, px) in zip(jobs, ex.map(sunk, [j for _, j in jobs])):
            print(name, 'cells', len(done), 'px taken away', px, flush=True)
            for c, e in done.items():
                after[c] = part_of(c, e, tex.get(c, model(cells[c])['textures']))
    changed = {c: n for c, n in after.items() if n != cells[c]}
    unused = set(new) - set(changed.values())                     # a part that only stood between: its number must not stay empty
    order = {n: len(rows) + i for i, n in enumerate(sorted(set(new) - unused))}
    print('cells changed', len(changed), 'new parts', len(order), 'in all', len(rows) + len(order), 'most elements', max([len(new[n]['elements']) for n in order] or [0]))
    if '--dry' in sys.argv:
        return
    for n, to in order.items():
        with open(MODEL % to, 'w', encoding='utf-8', newline='') as f:
            f.write(json.dumps(new[n], separators=(',', ':')) + '\n')
    with open(lin.LIST, 'a', encoding='utf-8', newline='') as f:
        f.write(''.join(lines[n - len(rows)] + '\n' for n in order))
    lin.java()
    put = {}
    for c, n in changed.items():
        put.setdefault(own[c], []).append([*c, PART.sub(f'waterworks_lining[part={order.get(n, n)}', state[c])])
    with tempfile.NamedTemporaryFile('w', suffix='.json', delete=False, encoding='utf-8') as f:
        json.dump(put, f)
    joint_mend.put(f.name)
    os.remove(f.name)


if __name__ == '__main__':
    main()
