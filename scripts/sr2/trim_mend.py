"""Mends the bars that break off at a wall: what copper_trim.place() had to drop, as far as it can be seen.

place() draws a piece from one cell near it and drops the piece when stone fills all of those, though a part of it may still stick out of the wall: a
bar then stops short of the wall or has a gap. Here such a piece is cut up, and each slice that shows is given to a free cell, or to one with bars in
it already. trim_mends.json keeps the result: building -> [x, y, z in its file, part before or -1 for an empty cell, part now].
sr2_building.write_structure puts them in when a building is built anew (again()); this puts them into finished files and leaves everything else in them as it is (terr_museum
and terr_tower no longer come out of their scripts the same).

Run from the root of the repo:
  python scripts/sr2/trim_mend.py drop <building> <lost.pkl>     runs its script without writing anything and keeps what place() dropped
  python scripts/sr2/trim_mend.py look <lost.pkl> <one.pkl>      finds what of it shows and who can draw it
  python scripts/sr2/trim_mend.py settle <building> <one.pkl>    bars of two cells, or a bar and a stone, that lie in one plane and would flicker: one is made a little thinner
  python scripts/sr2/trim_mend.py put <one.pkl> [<another> ...]  the new parts into the book and the finished files (then copper_trim.write() has run)
"""
import collections
import functools
import glob
import gzip
import itertools
import json
import os
import pickle
import re
import runpy
import struct
import time
import sys
import tempfile

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import check_building                                                      # noqa: E402
import copper_trim as trim                                                 # noqa: E402

BLD = os.path.join(HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
RES = os.path.join(HERE, '../../src/main/resources/assets/mcslime')
MENDS = os.path.join(HERE, 'trim_mends.json')
TRIM = f'mcslime:{trim.NAME}'
FIRST = 54923                                                          # the parts before this one are on main and never change
CLEAR = re.compile('glass|slab|stairs|wall$|fence|light|water|lava$|leaves|grass|flower|fern|vine|ivy|moss_carpet|pane|bars|chain|lantern|torch|snow$|air$|button|plate|door|ring|trim|lamp|plant|tuft|pot|'
                   'statue|daisy|poppy|curtain|pipe|rail|banner|carpet|coral|kelp|seagrass|pebble|shrub|bush|sapling|barrier|void')


def solid(name):
    return fills(name.split('[')[0])


@functools.lru_cache(None)
def fills(short):
    """whether the block fills its cell and hides what is in it"""
    if short == TRIM:
        return False
    if short == 'mcslime:labyrinth_pillar_tapered':                        # stands where SR2's own panes and bars would be
        return True
    if short.startswith('minecraft:'):
        return not CLEAR.search(short)
    path = f'{RES}/blockstates/{short[8:]}.json'
    if not os.path.exists(path):
        return not CLEAR.search(short)
    text = open(path, encoding='utf-8').read()
    if 'position_tiled' in text:                                           # pictures laid over several blocks
        return '/ctm/cube' in text and not re.search('glass|leaves', short)
    seen = re.findall(r'"model"\s*:\s*"([^"]+)"', text)
    return bool(seen) and not re.search('glass|leaves', short) and all(cube(m) for m in set(seen[:40]))


@functools.lru_cache(None)
def cube(model):
    if model.startswith('minecraft:') or ':' not in model:
        return bool(re.search(r'(^|/|:)(cube|orientable)[a-z_]*$', model))
    path = f'{RES}/models/{model[8:]}.json'
    made = path.replace('/main/resources/', '/generated/resources/')
    path = path if os.path.exists(path) else made
    if not os.path.exists(path):
        return False
    m = json.load(open(path, encoding='utf-8'))
    if 'elements' in m:
        return any(e['from'] == [0, 0, 0] and e['to'] == [16, 16, 16] for e in m['elements']) and 'translucent' not in str(m.get('render_type'))
    return 'parent' in m and cube(m['parent'])


def building(name):
    path = f'{BLD}/{name}.nbt'
    at = np.array(check_building.origin_of(path) if not os.path.exists(f'{BLD}/{name}_mechs.json') else
                  json.load(open(f'{BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100'])
    keep = os.path.join(tempfile.gettempdir(), f'sr2_bld_{name}_{os.stat(path).st_mtime_ns}.npz')      # reading one takes seconds, and each look needs its neighbours
    if not os.path.exists(keep):
        size, P, C, pal, _ = check_building.load(path)
        np.savez(f'{keep}.{os.getpid()}.npz', size=np.array(size), P=np.asarray(P), C=np.asarray(C), pal=np.array([str(p) for p in pal]))
        try:
            os.replace(f'{keep}.{os.getpid()}.npz', keep)
        except PermissionError:                                                # another run has just written the same
            os.remove(f'{keep}.{os.getpid()}.npz')
    for again_ in range(40):                                           # Windows refuses it for a moment while another run puts it there
        try:
            d = np.load(keep)
            break
        except PermissionError:
            time.sleep(.1)
    return at, d['size'], d['P'] + at, d['C'], d['pal'].tolist()


def dropped(name):
    """[(the pieces left out, which cells their script keeps free)], by running the script with nothing written"""
    got, old = [], trim.place

    def place(G, only=None, solid=(), quarter=False):
        lost, was = [], trim.mat_of
        trim.mat_of = lambda p: (lost.append(p), p[3])[1]
        out = old(G, only, solid, quarter)
        trim.mat_of = was
        near = {tuple((np.floor(p[0]).astype(int) + d - 2).tolist()) for p in lost for d in np.ndindex(5, 5, 5)}
        got.append((lost, {c for c in near if c not in solid and (only is None or only(c))}))
        return out

    def stop(*a, **k):
        raise SystemExit

    import sr2_building
    trim.place, trim.write, sr2_building.write_structure = place, lambda *a, **k: None, stop
    sys.argv = [f'{HERE}/{name}_70.py']
    try:
        runpy.run_path(sys.argv[0], run_name='__main__')
    except (SystemExit, AssertionError) as e:
        print(name, 'stopped:', repr(e)[:90])
    return got


def slices(piece):
    """the piece cut along its length, a sheet both ways: [(place in the cut, slice)]"""
    mid, axes, half, mat, seen = piece
    half = np.array(half, float)
    sheet = half[2] < .13 and min(half[:2]) > .28
    long = 0 if tuple(seen[:2]) == (0, 0) and half[0] > .1 else int(np.argmax(half))
    n = [max(1, int(np.ceil(half[k] * 2 / .5 - .05))) if k == long or sheet and k < 2 else max(1, int(np.ceil(half[k] * 2 / .8 - .05))) for k in range(3)]
    for i in np.ndindex(*n):
        h = half / n
        m = mid + sum(axes[k] * h[k] * (2 * i[k] + 1 - n[k]) for k in range(3))
        f = [int(s) for s in seen]
        for k in range(3):
            if i[k] > 0:
                f[2 * k] = 0
            if i[k] < n[k] - 1:
                f[2 * k + 1] = 0
        yield i, (m, axes, h, mat, tuple(f))


def spans(cut, piece, mine):
    """the slices `mine` (indices) of a piece as few pieces"""
    mid, axes, half, mat, seen = piece
    n = [max(i[k] for i in cut) + 1 for k in range(3)]
    boxes = [[list(i), [v + 1 for v in i]] for i in sorted(mine)]
    for k in range(3):
        boxes.sort(key=lambda b: ([b[0][q] for q in range(3) if q != k], b[0][k]))
        out = []
        for b in boxes:
            a = out[-1] if out else None
            if a and a[1][k] == b[0][k] and all(a[0][q] == b[0][q] and a[1][q] == b[1][q] for q in range(3) if q != k):
                a[1][k] = b[1][k]
            else:
                out.append(b)
        boxes = out
    for lo, hi in boxes:
        h = np.array([half[k] * (hi[k] - lo[k]) / n[k] for k in range(3)])
        m = mid + sum(axes[k] * half[k] * ((lo[k] + hi[k]) / n[k] - 1) for k in range(3))
        f = [int(s) for s in seen]
        for k in range(3):
            f[2 * k] *= lo[k] == 0
            f[2 * k + 1] *= hi[k] == n[k]
        yield m, axes, h, mat, tuple(f)


def skin(piece):
    """points just under the surface, where it is drawn"""
    mid, axes, half, _, seen = piece
    g = np.array([-.8, -.3, .3, .8])
    for k in range(3):
        u, v = [q for q in range(3) if q != k]
        for w, on in ((-1, seen[2 * k]), (1, seen[2 * k + 1])):
            if on:
                a, b = np.meshgrid(g, g)
                yield mid + axes[k] * w * max(half[k] - .04, 0) + axes[u] * (a.reshape(-1, 1) * half[u]) + axes[v] * (b.reshape(-1, 1) * half[v])


def drop(name, out):
    got = dropped(name)
    pickle.dump((name, got), open(out, 'wb'))
    print(name, 'dropped', [len(l) for l, _ in got])


def look(lost, out):
    name, got = pickle.load(open(lost, 'rb'))
    at, size, P, C, pal = building(name)
    full = [solid(p) for p in pal]
    cells = {tuple(p): c for p, c in zip(P.tolist(), C.tolist())}
    other, hides = set(), set()
    for f in glob.glob(f'{BLD}/*_mechs.json'):                             # what the neighbours have there
        n = os.path.basename(f)[:-11]
        if n == name or not os.path.exists(f'{BLD}/{n}.nbt') or 'origin_mod_y100' not in (d := json.load(open(f, encoding='utf-8'))):
            continue
        o = np.array(d['origin_mod_y100'])
        s = np.array(d.get('size') or (300, 300, 300))
        if (o > at + size).any() or (o + s < at).any():
            continue
        _, s, Q, D, qal = building(n)
        k = ((Q >= at - 1) & (Q <= at + size)).all(1) & np.array([p != 'minecraft:air' for p in qal])[D]
        other |= set(map(tuple, Q[k].tolist()))
        h = k & np.array([solid(p) for p in qal])[D]
        hides |= set(map(tuple, Q[h].tolist()))
    dark = lambda c: c in hides or c in cells and full[cells[c]]
    book = trim.book()
    new, seen, mended, left, odd, why = {}, 0, 0, [], 0, collections.Counter()
    for lost, may in got:
        for piece in lost:
            if isinstance(piece[4], np.ndarray):
                odd += 1
                continue
            cut, glass, home = dict(slices(piece)), piece[3].startswith('glass'), {}
            shows = 0
            for i, s in cut.items():
                pts = np.concatenate([*skin(s), np.zeros((0, 3))])
                free = [tuple(c) for c in np.floor(pts).astype(int).tolist()]
                free = [c for c in free if not dark(c)]
                if len(free) < .12 * max(1, len(pts)):
                    continue
                shows += 1
                first = ''
                near = {c for c in free} | {tuple((np.floor(s[0]).astype(int) + d).tolist()) for d in np.ndindex(3, 3, 3)} | {tuple((np.floor(s[0]).astype(int) - d).tolist()) for d in np.ndindex(2, 2, 2)}
                for c in sorted(near, key=lambda c: (c not in home.values(), np.abs(s[0] - np.array(c) - .5).max(), c)):
                    a = np.array(c)
                    tell = first or ('outside' if not ((a >= at) & (a < at + size)).all() else 'other building' if c in other else 'kept free' if c not in may else '')
                    first = tell if c in free else first
                    if not ((a >= at) & (a < at + size)).all() or c in other or c not in may:
                        continue
                    here = pal[cells[c]] if c in cells else 'minecraft:air'
                    if not (here == 'minecraft:air' or here.startswith(TRIM)):
                        first = first or c in free and here.split('[')[0]
                        continue
                    if here.startswith(TRIM):
                        t = book[int(re.search(r'part=(\d+)', here)[1])]
                        if glass or '#glass' in t:
                            first = first or c in free and 'glass there'
                            continue
                    if any(q[3].startswith('glass') != glass for q in new.get(c, ())):
                        continue
                    e = trim.element(a, s)
                    if min(e['from']) < -15.5 or max(e['to']) > 31.5:
                        first = first or c in free and 'too far'
                        continue
                    home[i] = c
                    break
                else:
                    why[piece[3], str(first).replace('mcslime:', '')] += 1
            seen += shows > 0
            mended += shows > 0 and len(home) == shows
            if shows > len(home):
                left.append((piece[3], *np.round(piece[0]).astype(int).tolist()))
            for c in sorted(set(home.values())):
                new.setdefault(c, []).extend(spans(cut, piece, [i for i in home if home[i] == c]))
    was = {c: int(re.search(r'part=(\d+)', pal[cells[c]])[1]) if c in cells and pal[cells[c]].startswith(TRIM) else -1 for c in new}
    pickle.dump((name, was, new), open(out, 'wb'))
    print(name, 'dropped', sum(len(l) for l, _ in got), 'of them show', seen, 'mended', mended, 'not wholly', len(left), why.most_common(9), 'triangles', odd, 'cells', len(new), 'empty before', sum(v < 0 for v in was.values()))


def faces(els):
    """[(which, normal, middle, half one way, half the other way, picture)] of a part as it is drawn, in blocks; `which`: the places of its boxes in the
    book that stand there"""
    kept, out = [e for e in els if e['faces']], []
    heart = lambda e: (np.array(e['to'], float) + e['from']) / 2
    mids = [heart(e) if 'from' in e else np.full(3, 999.) for e in els]
    for e in trim.moulded(kept):
        if 'from' not in e:
            continue
        R, m, h = trim.spin(e), heart(e), (np.array(e['to'], float) - e['from']) / 2
        which = tuple(i for i, q in enumerate(mids) if np.abs(q - m).max() < .02)
        o = np.array(e.get('rotation', {}).get('origin', m))
        m = R @ (m - o) + o
        for f, (k, w) in trim.FACES.items():
            if f in e['faces']:
                u, v = [q for q in range(3) if q != k]
                out.append((which, R[:, k] * w, (m + R[:, k] * w * h[k]) / 16, R[:, u] * h[u] / 16, R[:, v] * h[v] / 16, e['faces'][f]['texture']))
    return out


def clashes(faces_, near=.003):
    """pairs of faces of two cells that look one way in one plane, over one another, in two colours. faces_: [(cell, which, normal, middle, half, half, picture)]"""
    if len(faces_) < 2:
        return []
    N, O = np.array([f[2] for f in faces_]), np.array([f[3] for f in faces_])
    U, V = np.array([f[4] for f in faces_]), np.array([f[5] for f in faces_])
    lu, lv = np.linalg.norm(U, axis=1), np.linalg.norm(V, axis=1)
    D = (N * O).sum(1)
    code = {}
    tex = np.array([code.setdefault(f[6], len(code)) for f in faces_])
    home = np.array([code.setdefault(f[0], len(code)) for f in faces_])
    from scipy.spatial import cKDTree
    Q = np.c_[N * 40, D / near, O / 1.5]                                  # alike in direction (1/40), in depth, and not far from one another
    T = cKDTree(Q)
    pairs = T.query_pairs(1.9, output_type='ndarray') if len(Q) else np.zeros((0, 2), int)
    i, j = pairs.T
    k = (tex[i] != tex[j]) & (home[i] != home[j]) & (np.abs(D[i] - D[j]) < near) & ((N[i] * N[j]).sum(1) > .9995)
    i, j = i[k], j[k]
    d, over = O[j] - O[i], np.ones(len(i), bool)
    for ax, l in ((U[i], lu[i]), (V[i], lv[i]), (U[j], lu[j]), (V[j], lv[j])):
        ax = ax / np.maximum(l, 1e-9)[:, None]
        over &= np.abs((d * ax).sum(1)) < sum(np.abs((q * ax).sum(1)) for q in (U[i], V[i], U[j], V[j])) - .006
    return list(zip(i[over].tolist(), j[over].tolist()))


def settle(name, out):
    at, size, P, C, pal = building(name)
    book = trim.book()
    full = [solid(p) for p in pal]
    cells = {tuple(p): c for p, c in zip(P.tolist(), C.tolist())}
    part = {p: int(re.search(r'part=(\d+)', pal[c])[1]) for p, c in cells.items() if pal[c].startswith(TRIM)}
    els = {p: json.loads(book[n]) for p, n in part.items()}
    drawn = {n: faces(json.loads(book[n])) for n in set(part.values())}
    stone = {p for p, c in cells.items() if full[c]}
    put_ = lambda p, F: [(p, w, n, m + p, u, v, t) for w, n, m, u, v, t in F]
    now = {p: put_(p, drawn[n]) for p, n in part.items()}
    by = {tuple(np.add(p, d) - 2) for p in part for d in np.ndindex(5, 5, 5)} & stone
    for p in by:
        now[p] = [(p, (), np.array(n, float), np.array(p) + .5 + np.array(n) / 2, np.roll(np.abs(n), 1) / 2., np.roll(np.abs(n), 2) / 2., 'stone')
                  for n in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)) if tuple(np.add(p, n)) not in stone]
    look_, moved, told = set(now), set(), []
    for turn in range(30):
        F = [f for p in look_ for f in now[p]]
        hits = clashes(F)
        told.append(len(hits))
        if not hits:
            break
        done = set()
        for i, j in hits:
            a, b = F[i], F[j]
            size_ = lambda f: float(np.linalg.norm(f[4]) * np.linalg.norm(f[5]))
            a, b = (b, a) if not a[1] or b[1] and (size_(b) < size_(a)) != (turn % 4 == 3) else (a, b)       # a: the one to give way, never the stone
            if not a[1] or (a[0], a[1]) in done or (b[0], b[1]) in done:
                continue
            done.add((a[0], a[1]))
            wall = b[6] == 'stone'
            for w in a[1]:
                e = els[a[0]][w]
                R = trim.spin(e)
                k = int(np.argmax(np.abs(R.T @ a[2])))
                by_ = (.2 if wall else -.2) * (1 + turn // 3 / 2)                                  # out of the wall; behind the other bar
                lo, hi = e['from'][k] - by_, e['to'][k] + by_
                if hi - lo < .1:
                    lo, hi = e['from'][k] + by_, e['to'][k] - by_
                if min(lo, hi) < -16 or max(lo, hi) > 32:
                    lo, hi = e['from'][k] + .2, e['to'][k] - .2
                e['from'][k], e['to'][k] = round(lo, 3), round(hi, 3)
            moved.add(a[0])
        for p in {d[0] for d in done}:
            now[p] = put_(p, faces(els[p]))
        look_ = {tuple(np.add(d[0], q) - 3) for d in done for q in np.ndindex(7, 7, 7)} & set(now)
    text = {}
    for p in moved:
        t = '[' + ','.join(sorted(json.dumps(f, separators=(',', ':')) for e in els[p] for f in fit(e))) + ']'
        if t != book[part[p]]:
            text[p] = t
    pickle.dump((name, {p: part[p] for p in text}, text), open(out, 'wb'))
    print(name, 'pairs in one plane, by turn', told, 'cells changed', len(text))


PANE = {'#' + g for g in trim.GLASS}                                   # whole pictures, a block of them to a block


def inked(e):
    """a pane's picture as large as the pane, up to a block"""
    for n, v in e['faces'].items():
        if v['texture'] in PANE and 'uv' in v:
            k = trim.FACES[n][0]
            w, h = (abs(e['to'][q] - e['from'][q]) for q in ((2, 1) if k == 0 else (0, 2) if k == 1 else (0, 1)))
            v['uv'] = [0, 0, round(min(w, 16), 2), round(min(h, 16), 2)]
    return e


def fit(e):
    """the game stops at a bar that reaches past 16 px outside its cell, even one that is turned back in: such a one in two, each turned about its own middle"""
    if 'from' not in e or min(e['from'] + e['to']) >= -16 and max(e['from'] + e['to']) <= 32:
        return [e]
    lo, hi = np.array(e['from'], float), np.array(e['to'], float)
    k = int(np.argmax(hi - lo))
    R, o = trim.spin(e), np.array((e.get('rotation') or {'origin': (lo + hi) / 2})['origin'], float)
    out = []
    for w in (0, 1):
        a, b = lo.copy(), hi.copy()
        (b if w == 0 else a)[k] = (lo[k] + hi[k]) / 2
        h, m = (b - a) / 2, (o + R @ ((a + b) / 2 - o)).round(3)
        f = {**e, 'from': (m - h).round(3).tolist(), 'to': (m + h).round(3).tolist(), 'faces': {n: v for n, v in e['faces'].items() if trim.FACES[n] != (k, 1 - 2 * w)}}
        if 'rotation' in e:
            f['rotation'] = {**e['rotation'], 'origin': m.tolist()}
        out += fit(f) if f['faces'] else []
    return out


def abut(els):
    """panes whose faces lie in one plane and lap over each other by a hair: one of them ends where the other begins, or they flicker; of two that are
    turned differently the smaller one draws back a little"""
    panes = [e for e in els if 'from' in e and any(v['texture'] in PANE for v in e['faces'].values())]
    turn = lambda e: [e.get('rotation', {}).get(c, 0) for c in 'xyz']

    def one():
        for i, a in enumerate(panes):
            for b in panes[i + 1:]:
                A, B = (((R := trim.spin(e)), (o := np.array((e.get('rotation') or {'origin': (0, 0, 0)})['origin'], float)), o + R @ ((np.array(e['from'], float) + e['to']) / 2 - o),
                         (np.array(e['to'], float) - e['from']) / 2) for e in (a, b))
                R, d = A[0], B[2] - A[2]
                for n, v in a['faces'].items():
                    for n2, v2 in b['faces'].items():
                        (k, w), (k2, w2) = trim.FACES[n], trim.FACES[n2]
                        N = A[0][:, k] * w
                        if v['texture'] not in PANE or v2['texture'] not in PANE or N @ B[0][:, k2] * w2 < .9999 or abs(N @ d + B[3][k2] - A[3][k]) > .012:
                            continue
                        side = [(Z[0][:, q], Z[3][q]) for Z, kk in ((A, k), (B, k2)) for q in range(3) if q != kk]
                        if any(sum(abs(s @ x) * h for s, h in side) - abs(d @ x) < .004 for x, _ in side):
                            continue
                        if turn(a) != turn(b):
                            e, kk, ww = (a, k, w) if A[3].prod() < B[3].prod() else (b, k2, w2)
                            end = 'to' if ww > 0 else 'from'
                            e[end][kk] = round(float(e[end][kk] - ww * .12), 3)
                            return True
                        c = R.T @ d
                        la, ha, lb, hb = -A[3], A[3], c - B[3], c + B[3]
                        lap = np.minimum(ha, hb) - np.maximum(la, lb)
                        for q, o in sorted((t for t in itertools.permutations(range(3), 2) if k not in t), key=lambda t: lap[t[0]]):
                            for e, le, he, lf, hf in ((a, la, ha, lb, hb), (b, lb, hb, la, ha)):      # the strip across q goes from the one that the other covers all along o
                                if lf[o] <= le[o] + .02 and hf[o] >= he[o] - .02 and lap[q] < .9 * (he - le)[q]:
                                    end, by = ('to', -lap[q]) if he[q] <= hf[q] else ('from', lap[q])
                                    e[end][q] = round(float(e[end][q] + by), 3)
                                    inked(e)
                                    return True
        return False

    for _ in range(40):
        if not one():
            break
    return els


def refit():
    """the parts already in the book that reach too far or lap over themselves; those that other branches have too stay as they are"""
    b, n = trim.book(), 0
    for i, t in enumerate(b):
        if i < FIRST:
            continue
        els = json.loads(t)
        new = abut([f for e in els for f in fit(e)])
        if new != json.loads(t):
            n += 1
            b[i] = '[' + ','.join(sorted(json.dumps(e, separators=(',', ':')) for e in new)) + ']'
    print(n, 'parts cut')
    if '--dry' not in sys.argv:
        trim.write()


def mend(cell, was, pieces):
    """the number of the part that holds both; pieces may also be ('block', its name without properties): a whole block comes there"""
    book = trim.book()
    if pieces is None:                                                     # nothing is left in the cell
        return -1
    if isinstance(pieces, tuple) and pieces[0] == 'block':
        return pieces[1]
    if isinstance(pieces, str):
        if pieces not in trim.book.at:
            trim.book.at[pieces] = len(book)
            book.append(pieces)
        return trim.book.at[pieces]
    els = json.loads(book[was]) if not isinstance(was, str) and was >= 0 else []
    add = [trim.element(np.array(cell), p) for p in pieces]
    els = abut([f for e in trim.apart([e for e in els if 'from' in e] + add) + [e for e in els if 'corners' in e] for f in fit(e)])
    els = sorted(json.dumps(f, separators=(',', ':')) for f in els)
    text = '[' + ','.join(els) + ']'
    if text not in trim.book.at:
        trim.book.at[text] = len(book)
        book.append(text)
    return trim.book.at[text]


def patch(name, cells):
    """the parts into the finished file; cells: {cell: [before, now]}"""
    path, named = f'{BLD}/{name}.nbt', lambda tag, n, body: bytes([tag]) + struct.pack('>H', len(n)) + n + body
    raw = gzip.open(path).read()
    at = json.load(open(f'{BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']
    pal = raw.index(named(9, b'palette', b'\n')) + 11
    count = struct.unpack('>i', raw[pal:pal + 4])[0]
    _, _, _, _, names = building(name)
    assert count == len(names), (name, count, len(names))
    states, last = {n: i for i, n in enumerate(names)}, count             # a palette may name a block twice: count the entries, not the names
    more = b''
    called = lambda k: k if isinstance(k, str) else f'{TRIM}[part={k}]' if k >= 0 else 'minecraft:air'      # a whole block stands under its own name
    string = lambda n, v: named(8, n, struct.pack('>H', len(v)) + v.encode())
    for _, now in cells.values():
        if called(now) not in states:
            states[called(now)], last = last, last + 1
            part = not isinstance(now, str) and now >= 0
            more += string(b'Name', TRIM if part else called(now)) + (named(10, b'Properties', string(b'part', str(now)) + b'\0') if part else b'') + b'\0'
    head = raw.index(named(9, b'blocks', b'\n')) + 10
    end = palette_end(raw, pal + 4, count)
    blocks, n = bytearray(raw[head + 4:]), struct.unpack('>i', raw[head:head + 4])[0]
    tag, left = named(3, b'state', b''), dict(cells)
    for m in re.finditer(re.escape(named(9, b'pos', b'\x03' + struct.pack('>i', 3))) + b'(.{12})', bytes(blocks), re.S):
        c = tuple(a + b for a, b in zip(struct.unpack('>3i', m[1]), at))
        if c not in left:
            continue
        was, now = left.pop(c)
        i = m.end() + len(tag) if blocks[m.end():m.end() + len(tag)] == tag else m.start() - 4       # both orders occur, also within one file
        assert blocks[i - len(tag):i] == tag, (name, c)
        here = names[struct.unpack('>i', blocks[i:i + 4])[0]]
        assert here == called(was) or was == -1 and here.endswith(':air'), (name, c, was, now, here)
        blocks[i:i + 4] = struct.pack('>i', states[called(now)])
    new = b''
    for c, (was, now) in left.items():
        assert was == -1, (name, c, was, now)
        if called(now) != 'minecraft:air':
            new += named(3, b'state', struct.pack('>i', states[called(now)])) + named(9, b'pos', b'\x03' + struct.pack('>i3i', 3, *(a - b for a, b in zip(c, at)))) + b'\0'
            n += 1
    raw = raw[:pal] + struct.pack('>i', last) + raw[pal + 4:end] + more + raw[end:head] + struct.pack('>i', n) + new + bytes(blocks)
    open(path, 'wb').write(gzip.compress(raw, 9, mtime=0))
    print(name, len(cells), 'cells mended')


def palette_end(raw, i, count):
    """where the palette's last entry ends"""
    for _ in range(count):
        depth = 1
        while depth:
            tag = raw[i]
            i += 1
            if tag == 0:
                depth -= 1
                continue
            i += 2 + struct.unpack('>H', raw[i:i + 2])[0]
            if tag == 8:
                i += 2 + struct.unpack('>H', raw[i:i + 2])[0]
            elif tag == 10:
                depth += 1
            else:
                raise ValueError(tag)
    return i


def again(name, extra):
    """a building built anew: {cell in its file: block} with its mends; one whose cell holds something else by now is left out, and counted"""
    mends = json.load(open(MENDS, encoding='utf-8')).get(name, ()) if os.path.exists(MENDS) else ()
    if not mends:
        return extra
    extra, kept = dict(extra or {}), 0
    called = lambda k: k if isinstance(k, str) else f'{TRIM}[part={k}]' if k >= 0 else 'minecraft:air'
    for x, y, z, was, now in mends:
        if isinstance(was, str):                                           # a stone taken out
            extra[x, y, z] = called(now)
            kept += 1
            continue
        here = extra.get((x, y, z), 'minecraft:air')
        if here == called(was):
            extra[x, y, z] = called(now)
            kept += 1
    print('mended bars put back:', kept, 'of', len(mends))
    return extra


def put(files):
    book = json.load(open(MENDS, encoding='utf-8')) if os.path.exists(MENDS) else {}
    for f in files:
        name, was, new = pickle.load(open(f, 'rb'))
        cells = {c: [was[c], mend(c, was[c], new[c])] for c in sorted(new)}
        cells = {c: v for c, v in cells.items() if v[0] != v[1]}
        if cells:
            at = json.load(open(f'{BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']
            patch(name, cells)
            old = {tuple(m[:3]): m[3:] for m in book.get(name, ())}          # mended a second time: from what the script makes to what it is now
            for c, (was, now) in cells.items():
                q = tuple(int(a - b) for a, b in zip(c, at))
                old[q] = [old[q][0] if q in old else was, now]
            book[name] = [[*q, *v] for q, v in sorted(old.items())]
    with open(MENDS, 'w', encoding='utf-8', newline='\n') as f:
        f.write('{\n' + ',\n'.join(f'{json.dumps(k)}: {json.dumps(v)}' for k, v in sorted(book.items())) + '\n}\n')
    trim.write()


if __name__ == '__main__':
    {'drop': drop, 'look': look, 'settle': settle, 'put': lambda *a: put(a), 'refit': refit}[sys.argv[1]](*sys.argv[2:])
