"""Frames round every window of glass blocks that only met bare stone (the user, 2027-01-02: glass must sit in its frame).

On each side of a wall the edge of the opening is followed once round. A round stretch gets a true arc, a slanted one a slanted bar, both
broad enough to cover the steps of the blocks; a straight one a bar of 4 x 3 pixels. Where the glass lies deeper than the wall, or meets
a floor, a ceiling or another wall, a thin bar runs along its foot as well. Edges that have a bar, a ring or a lattice already are left.
The metal is copper outdoors, like the bands of the outer walls; in a room it is what most of the building's windows have already. outer_dress.py calls this last and keeps
the bars in its own files; the new shapes go into the book of copper_trim.py (run its write() afterwards).
"""
import collections, contextlib, io, re
import numpy as np
from scipy import ndimage as nd
import copper_trim as T

WIDE, HIGH, HALF = 4, 3, .34                                        # a straight bar in pixels: on the stone, out of the wall; half of a round one in blocks
METAL = re.compile(r'copper_trim|brass|ring|lining|lattice|ironwork|bars|grille|frame|steel|copper|bronze|gold')
SOFT = re.compile(r'leaves|moss|vine|plant|flower|grass|water|lava|ivy')
STEPS = ('dream_vista_gate',)                                       # its curves are laid in whole copper blocks: the bars follow those steps too
COLUMNS = ('dream_rotunda',)                                         # its glass stands between round columns: only the bar along its foot
ROUNDED = re.compile(r'round_corner|stairs|slab|_wall$')              # no flat face to lay a bar on: round columns and plinths frame the glass themselves
SIX = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))      # y, z, x
ALONG = {0: (2, 1), 1: (2, 0), 2: (1, 0)}                           # of a wall that looks along this axis: its picture's u and v


def sh(a, d):
    """the value one step towards d"""
    out = np.zeros_like(a); s = [slice(max(0, v), n + min(0, v)) for v, n in zip(d, a.shape)]; t = [slice(max(0, -v), n + min(0, -v)) for v, n in zip(d, a.shape)]; out[tuple(t)] = a[tuple(s)]; return out


def plane(a):
    """neighbours in one plane only"""
    n = np.zeros((3, 3, 3), int); n[1, 1, 1] = 1
    for i in range(3):
        if i != a:
            for d in (0, 2): p = [1, 1, 1]; p[i] = d; n[tuple(p)] = 1
    return n


def rects(m):
    """a picture of 16 x 16 as rectangles that do not overlap: (u0, u1, v0, v1)"""
    m = m.copy(); out = []
    while m.any():
        v, u = np.argwhere(m)[0]; h = v
        while h < 16 and m[h, u]: h += 1
        w = u
        while w < 16 and m[v:h, w].all(): w += 1
        m[v:h, u:w] = False; out.append((u, w, v, h))
    return out


def loops(w):
    """the edges of a picture, each loop once round with the picture on its left: [(u, v, du, dv), …], steps of one block"""
    at = {}
    p = np.pad(w, 1); H, W = p.shape
    for v, u in np.argwhere(p).tolist():
        if not p[v - 1, u]: at.setdefault((u, v), []).append((1, 0))
        if not p[v, u + 1]: at.setdefault((u + 1, v), []).append((0, 1))
        if not p[v + 1, u]: at.setdefault((u + 1, v + 1), []).append((-1, 0))
        if not p[v, u - 1]: at.setdefault((u, v + 1), []).append((0, -1))
    out = []
    while at:
        k = next(iter(at)); d = at[k][0]; one = []
        while True:
            one.append((k[0] - 1, k[1] - 1, *d)); at[k].remove(d)
            if not at[k]: del at[k]
            k = (k[0] + d[0], k[1] + d[1])
            if k not in at: break
            turn = [(-d[1], d[0]), d, (d[1], -d[0])]; d = next((t for t in turn if t in at[k]), None)
            if d is None: break
        out.append(np.array(one))
    return out


def circle(P):
    """(middle, radius, farthest miss) of the circle through points"""
    A = np.c_[2 * P, np.ones(len(P))]; c = np.linalg.lstsq(A, (P ** 2).sum(1), rcond=None)[0]; r = np.sqrt(max(c[2] + c[0] ** 2 + c[1] ** 2, 0)); return c[:2], r, np.abs(np.hypot(*(P - c[:2]).T) - r).max()


def straight(P):
    """(point, direction, farthest miss) of the line through points"""
    m = P.mean(0); d = np.linalg.svd(P - m, full_matrices=False)[2][0]; d = d if (P[-1] - P[0]) @ d > 0 else -d; return m, d, np.abs((P - m) @ (-d[1], d[0])).max()


def stretches(E):
    """which parts of a loop are round or slanted: [(kind, indices, shape)]; the rest is straight"""
    n = len(E); mid = E[:, :2] + .5 * E[:, 2:]; turn = [i for i in range(n) if tuple(E[i, 2:]) != tuple(E[i - 1, 2:])]; runs = len(turn); got = []
    if n >= 12 and runs >= 8:
        c, r, miss = circle(mid)
        if miss < .62 and r >= 1.8: return [('whole', np.arange(n), (c, r))]
    free = np.ones(n, bool)
    def best():
        top = None
        for s in range(runs):
            last = None
            for k in range(5, runs + 1):
                i = turn[s]; m = (turn[(s + k) % runs] - i) % n or n; ix = (i + np.arange(m)) % n
                if not free[ix].all(): break
                P = mid[ix]; D = E[ix, 2:]; turns = np.array([D[a][0] * D[a + 1][1] - D[a][1] * D[a + 1][0] for a in range(m - 1)]); turns = turns[turns != 0]
                if len(turns) > 2 and (turns[2:] == turns[:-2]).mean() < .7 and abs(turns.sum()) < 2 and len({tuple(t) for t in D.tolist()}) > 2: break
                q, d, miss = straight(P); steep = min(abs(d)) > .2; lengths = np.diff([*[a for a in range(m) if a == 0 or tuple(D[a]) != tuple(D[a - 1])], m])
                if miss < .5 and steep and lengths.max() - min(lengths[1:-1], default=1) <= 2: last = (m, 'slant', ix, (q, d)); continue
                if m >= 7:
                    c, r, miss = circle(P); a = np.unwrap(np.arctan2(*(P - c).T[::-1]))
                    if miss < .55 and 2.2 <= r < 45 and abs(a[-1] - a[0]) > .9: last = (m, 'arc', ix, (c, r)); continue
                if k > 9: break
            if last and (top is None or last[0] > top[0]): top = last
        return top
    while runs >= 5 and (b := best()): got.append(b[1:]); free[b[2]] = False
    return got


class Frames:
    def __init__(s, D, names, states):
        import check_joins as J
        s.lo, s.states, s.ix, s.names = D.lo, list(states), {v: i for i, v in enumerate(states)}, names; s.sid = np.array(D.sid); s.own = np.array(D.own); s.solid = s.own < 255
        for (x, y, z), (n, v) in D.out.items():
            if v not in s.ix: s.ix[v] = len(s.states); s.states.append(v)
            p = (y - s.lo[1], z - s.lo[2], x - s.lo[0]); s.sid[p] = s.ix[v]; s.solid[p] = True; s.own[p] = names.index(n)
        name = [v.split('[')[0].split(':')[1] for v in s.states]; is_ = lambda f: s.solid & np.array([bool(f(v)) for v in name])[s.sid]; kinds = np.array([J.kind_of(v) for v in s.states])
        book = T.book(); text = [book[int(re.search(r'part=(\d+)', v)[1])] if 'copper_trim' in v else v for v in s.states]; steel = np.array(['steel' in v for v in text]); hard_ = np.array([bool(re.search(r'#(copper|brass|bronze|steel|gold)', t)) or 'copper_trim' not in v for v, t in zip(s.states, text)])
        s.G = is_(lambda v: v.endswith('glass')); s.metal = is_(lambda v: METAL.search(v) and not v.endswith('glass')) & hard_[s.sid]; near = s.metal & nd.binary_dilation(s.G, np.ones((3, 3, 3))); all_, hard = (np.bincount(s.own[m], minlength=256) for m in (near, near & steel[s.sid]))
        s.steel = hard > .5 * np.maximum(all_, 1); s.O = np.asarray(D.O) | ~np.cumsum(s.solid[::-1], 0, dtype=np.int16)[::-1].astype(bool)      # outdoors, or nothing above
        s.stone = s.solid & ((kinds == J.FULL) | (kinds == J.TALL))[s.sid] & ~s.G & ~is_(METAL.search) & ~is_(SOFT.search) & ~is_(ROUNDED.search); s.no = np.asarray(D.no); s.air = ~s.solid & ~s.no; s.out = {}; s.count = collections.Counter(); s.lost = collections.Counter(); s.gaps = []

    def ok(s, k):
        p = (k[1] - s.lo[1], k[2] - s.lo[2], k[0] - s.lo[0]); return all(0 <= i < n for i, n in zip(p, s.air.shape)) and bool(s.air[p]) and k not in s.out

    def side(s, d):
        """every window of the walls that look towards d"""
        a = next(i for i in range(3) if d[i]); u, v = ALONG[a]; back = tuple(-i for i in d); front = sh(s.air, d); near = s.air & sh(s.G, back)       # near: air right before glass
        G0 = s.G & front; w = G0 | (near & front); w |= s.air & sh(near, back) & front; flush = s.stone & front
        lab, c = nd.label(w, plane(a)); foot = collections.defaultdict(list)
        for i, b in enumerate(nd.find_objects(lab), 1):
            q = tuple(slice(max(t.start - 2, 0), t.stop + 2) for t in b); k = b[a].start - q[a].start; st, m = np.take(flush[q], k, a), np.take(lab[q] == i, k, a)
            deep = np.take(s.G[tuple(slice(t.start, t.stop) if j != a else slice(max(min(b[a].start - 2 * d[a], b[a].start), 0), max(b[a].start - 2 * d[a], b[a].start) + 1) for j, t in enumerate(q))].any(a, keepdims=True), 0, a) & m
            if deep.sum() < 2: continue
            if s.names[int(np.bincount(s.own[q][s.G[q]], minlength=1).argmax())] in COLUMNS: continue
            org = [0, 0, 0]; org[a], org[u], org[v] = b[a].start, q[u].start, q[v].start
            own = int(np.bincount(s.own[q][s.G[q]], minlength=1).argmax()); out = np.take(sh(s.O[q], d), k, a)[m].mean() > .5; s.window(m, st, org, a, u, v, d, own, 'copper' if out or not s.steel[own] else 'steel', None if (m & np.take(s.G[q], k, a)).any() else st | np.take((s.metal & front)[q], k, a))
        # along the foot of glass that lies deeper than what is beside it
        for dv, du in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            t = [0, 0, 0]; t[v] = dv; t[u] = du; e = G0 & ~sh(s.G, tuple(t)) & sh(sh(s.stone, tuple(t)), d) & ~sh(s.metal, tuple(t))
            for p in np.argwhere(e).tolist(): foot[tuple(p)].append((dv, du))
        for p, sides in foot.items():
            f = [i + j for i, j in zip(p, d)]; k = (f[2] + int(s.lo[0]), f[0] + int(s.lo[1]), f[1] + int(s.lo[2]))
            if not s.ok(k): continue
            m = np.zeros((16, 16), bool)
            for dv, du in sides:
                if du: m[:, slice(14, 16) if du > 0 else slice(0, 2)] = True
                else: m[slice(14, 16) if dv > 0 else slice(0, 2)] = True
            org = [0, 0, 0]; org[a], org[u], org[v] = p[a], p[u], p[v]; own = int(s.own[tuple(p)]); s.cell(k, 0, 0, m, org, a, u, v, d, 2, own, 'copper' if s.O[tuple(f)] or not s.steel[own] else 'steel'); s.count['foot'] += 1

    def world(s, org, a, u, v, d, pu, pv, out=0.):
        p = [0., 0., 0.]; p[a] = org[a] + (1 if d[a] > 0 else 0) + d[a] * out; p[u] = org[u] + pu; p[v] = org[v] + pv; return np.array([p[2] + s.lo[0], p[0] + s.lo[1], p[1] + s.lo[2]])

    def cell(s, k, cu, cv, m, org, a, u, v, d, high, own, mat):
        vec = lambda i, t=1.: np.array([t if i == 2 else 0., t if i == 0 else 0., t if i == 1 else 0.]); T.WAITING.clear()
        for u0, u1, v0, v1 in rects(m): T.box(s.world(org, a, u, v, d, cu + (u0 + u1) / 32, cv + (v0 + v1) / 32, high / 32), vec(u), vec(v), vec(a, d[a]), ((u1 - u0) / 32, (v1 - v0) / 32, high / 32), mat, (1, 1, 1, 1, 0, 1))
        if T.WAITING: s.out[k] = (s.names[own], T.state(k, list(T.WAITING)))
        T.WAITING.clear()

    def window(s, w, st, org, a, u, v, d, own, mat, rim):
        place = lambda pu, pv, out=0.: s.world(org, a, u, v, d, pu, pv, out); vec = lambda i, t=1.: np.array([t if i == 2 else 0., t if i == 0 else 0., t if i == 1 else 0.])
        front = lambda cu, cv: tuple(int(t) for t in np.floor(place(cu + .5, cv + .5, .5))); H, W = w.shape; high = HIGH if d != (1, 0, 0) else 1; straight_ = np.zeros_like(w); curved = []
        inside = lambda pu, pv: 0 <= int(np.floor(pv)) < H and 0 <= int(np.floor(pu)) < W
        for E in loops(w):
            beyond = np.c_[E[:, 0] + .5 * E[:, 2] + .5 * E[:, 3], E[:, 1] + .5 * E[:, 3] - .5 * E[:, 2]]; cell = np.floor(beyond).astype(int); bare = np.array([0 <= y < H and 0 <= x < W and bool(st[y, x]) for x, y in cell.tolist()])
            if not bare.any() or rim is not None and np.mean([0 <= y < H and 0 <= x < W and bool(rim[y, x]) for x, y in cell.tolist()]) < .7: continue      # a niche in front of a deeper window counts only where its rim runs nearly all round
            done = np.zeros(len(E), bool)
            for kind, ix, shape in stretches(E) if s.names[own] not in STEPS else ():
                if bare[ix].mean() < .5: continue
                V = np.r_[E[ix, :2], E[ix, :2] + E[ix, 2:]].astype(float)
                if kind == 'slant':
                    q, t = shape; n = np.array((t[1], -t[0])); off = ((V - q) @ n).max() + .1 - HALF; P = E[ix, :2] + .5 * E[ix, 2:]; l0, l1 = ((P - q) @ t).min() - .4, ((P - q) @ t).max() + .4; pts = [q + t * l + n * off for l in np.linspace(l0, l1, max(4, int(2 * (l1 - l0))))]
                else:
                    c, r = shape; P = E[ix, :2] + .5 * E[ix, 2:]; far = np.hypot(*(V - c).T); hole = np.median(np.einsum('ij,ij->i', beyond[ix] - P, P - c)) < 0; R = far.min() - .1 + HALF if hole else far.max() + .1 - HALF; ang = np.unwrap(np.arctan2(*(P - c).T[::-1])); more = .35 / r * np.sign(ang[-1] - ang[0]); a0, a1 = (0, 2 * np.pi) if kind == 'whole' else (ang[0] - more, ang[-1] + more); pts = [c + R * np.array((np.cos(t), np.sin(t))) for t in np.linspace(a0, a1, max(8, int(2 * R * abs(a1 - a0))))]
                miss = np.abs(np.hypot(*(P - shape[0]).T) - R).max() - HALF if kind != 'slant' else 0; s.gaps.append((round(float(miss), 2), kind, s.names[own], [round(float(t), 1) for t in place(*P.mean(0))]))
                if miss > .66: s.lost['too far'] += 1; continue
                good = [inside(*p) and (w | st)[int(np.floor(p[1])), int(np.floor(p[0]))] and not s.solid[tuple(s.at(front(int(np.floor(p[0])), int(np.floor(p[1])))))] for p in pts]
                good = np.array(good); runs = [(g[0], g[-1]) for g in np.split(np.arange(len(good)), np.flatnonzero(np.diff(good.astype(int))) + 1) if good[g[0]]] if good.any() else []
                if np.mean(good) >= .97: runs = [(0, len(good) - 1)]
                for g0, g1 in runs:
                    if g1 - g0 < 5 and g1 - g0 < len(good) - 1: s.lost[kind] += 1; continue
                    T.WAITING.clear(); part = (g0, g1) != (0, len(good) - 1)
                    if kind == 'slant': T.bar(place(*pts[g0], .5 / 16 + high / 32), place(*pts[g1], .5 / 16 + high / 32), vec(a, d[a]), HALF, high / 32 + .5 / 16, mat)
                    else: A = np.degrees(np.linspace(a0, a1, len(pts))); T.arc(place(*c, .5 / 16 + high / 32), vec(u, R), vec(v, R), vec(a, d[a]), A[g0], A[g1], HALF, high / 32 + .5 / 16, mat)
                    with contextlib.redirect_stdout(io.StringIO()): got = T.place(_Taken(s))
                    for k, t in got.items(): s.out[k] = (s.names[own], t)
                    line = np.array(pts[g0:g1 + 1]); s.count[kind + (' in part' if part else '')] += 1; curved += list(line)
                    done[ix[np.hypot(*(P[:, None] - line[None]).transpose(2, 0, 1)).min(1) < .75]] = True
            for (x, y), b in zip(cell[~done].tolist(), bare[~done]):
                if b: straight_[y, x] = True
        if not straight_.any(): return
        big = np.kron(w, np.ones((16, 16), bool)); z = nd.maximum_filter(big, 2 * WIDE + 1) & ~big; C = np.array(curved).reshape(-1, 2)
        turn = st & ~nd.maximum_filter(w, footprint=np.array([[0, 1, 0], [1, 1, 1], [0, 1, 0]])) & nd.maximum_filter(w, 3) & nd.maximum_filter(straight_, footprint=np.array([[0, 1, 0], [1, 0, 1], [0, 1, 0]]))
        for cv, cu in np.argwhere(straight_ | turn).tolist():
            if len(C) and np.hypot(*(C - (cu + .5, cv + .5)).T).min() < .6: continue
            k = front(cu, cv)
            if s.ok(k): s.cell(k, cu, cv, z[cv * 16:cv * 16 + 16, cu * 16:cu * 16 + 16], org, a, u, v, d, high, own, mat); s.count['bars'] += 1

    def stubs(s, least=3):
        """one or two bars alone, touching no other metal: left out"""
        near = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if (a, b, c) != (0, 0, 0)]; seen = set()
        for k in list(s.out):
            if k in seen: continue
            one, todo = [k], [k]; seen.add(k); alone = True
            while todo:
                x, y, z = todo.pop()
                for a, b, c in near:
                    q = (x + a, y + b, z + c)
                    if q in s.out:
                        if q not in seen: seen.add(q); one.append(q); todo.append(q)
                    elif s.metal[s.at(q)]: alone = False
            if alone and len(one) < least:
                for q in one: del s.out[q]; s.count['stubs left out'] += 1

    def at(s, k):
        p = (k[1] - int(s.lo[1]), k[2] - int(s.lo[2]), k[0] - int(s.lo[0])); return tuple(min(max(i, 0), n - 1) for i, n in zip(p, s.air.shape))


class _Taken:
    def __init__(s, f): s.f = f
    def __contains__(s, k): return not s.f.ok(tuple(int(v) for v in k))


def frames(D, names, states):
    """{(x, y, z): (building, state)}"""
    f = Frames(D, names, states)
    for d in SIX: f.side(d)
    f.stubs()
    return f.out, {**f.count, 'not drawn': dict(f.lost)}
