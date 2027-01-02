"""The slanted glass of a building as one skin. The buildings' scripts lay a bent window in flat rectangles that only nearly meet: at a bend there are slits
between them and places where two lie over each other, and each shows its own rim. Here the rectangles that lie in one plane are joined, corners that nearly
meet become one corner, and the whole is drawn in triangles of one colour that share their corners (copper_trim.triangle), so that no line, slit or doubled
strip is left. Every cell the skin goes through gets a body there, so that nobody walks through a pane that a cell beside it draws.

  python scripts/sr2/glass_weld.py <building>... [--dry]      into the finished nbt and the book of parts

glass_lost.json: 'plants': cells whose bars and panes were lost when a plant was set in them; the panes come back into the skin, the bars to a cell beside them.
'whole': panes that trim_mend brought back in slices, as they were meant; they take the slices' place.
"""
import collections
import json
import os
import re
import sys

import numpy as np
from scipy.spatial import cKDTree

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import copper_trim as trim                                             # noqa: E402
import trim_mend                                                       # noqa: E402

LARGE, NEAR, FOLD = 2.05, .24, np.cos(np.radians(70))
FAR = {'terr_tower': 1.9}                                              # how wide a gap to the wall is closed: beside the tower's petals it is wider
UP = np.array([0., 1, 0])
unit = lambda v: v / max(1e-12, np.linalg.norm(v))


def glassy(e):
    return any(f['texture'].startswith('#glass') for f in e['faces'].values()) if 'faces' in e else False


def lost(name, kind='plants'):
    return json.load(open(os.path.join(trim_mend.HERE, 'glass_lost.json'), encoding='utf-8')).get(name, {}).get(kind, ())


def flat(text):
    """the flat panes of a part: [(material, four corners in blocks)]"""
    out = []
    for e in json.loads(text) if '#glass' in text else ():
        if 'from' not in e or not glassy(e):
            continue
        R, lo, hi = trim.spin(e), np.array(e['from'], float), np.array(e['to'], float)
        o = np.array((e.get('rotation') or {'origin': (lo + hi) / 2})['origin'], float)
        k = int(np.argmin(hi - lo))
        u, v = [q for q in range(3) if q != k]
        q = []
        for a, b in ((0, 0), (1, 0), (1, 1), (0, 1)):
            p = (lo + hi) / 2
            p[u], p[v] = (lo, hi)[a][u], (lo, hi)[b][v]
            q.append(o + R @ (p - o))
        out.append((next(f['texture'][1:] for f in e['faces'].values()), np.array(q) / 16))
    return out


def panes(name):
    """[(cell, material, four corners)], all of the building's flat panes in world blocks, and {cell: part}"""
    book = trim.book()
    at, size, P, C, pal = trim_mend.building(name)
    part = {i: int(m[1]) for i, p in enumerate(pal) if (m := re.match(r'mcslime:labyrinth_copper_trim\[.*?part=(\d+)', p))}
    laid = {}
    for i, k in part.items():
        laid[i] = flat(book[k])
    out, cells = [], {}
    for *p, k in lost(name):
        out += [(tuple(p), m, q + p) for m, q in flat(book[k])]
    for p, c in zip(P.tolist(), C.tolist()):
        if c in part:
            cells[tuple(p)] = part[c]
            out += [(tuple(p), m, q + p) for m, q in laid[c]]
    for m, *q in lost(name, 'whole') if out else ():
        q = np.array(q)
        u, v = q[1] - q[0], q[3] - q[0]
        size = np.array([u @ u, v @ v])
        n = unit(np.cross(u, v))

        def slice_of(m_, r):
            w = (r - q[0]) @ np.array([u, v]).T / size
            edge = .03 / size ** .5
            return m == m_ and (np.abs((r - q[0]) @ n) < .04).all() and (w > -edge).all() and (w < 1 + edge).all()
        mine = [i for i, (_, m_, r) in enumerate(out) if np.linalg.norm(r.mean(0) - q.mean(0)) < 2.2 and slice_of(m_, r)]
        if mine:
            cells_ = out[mine[0]][0]
            out = [x for i, x in enumerate(out) if i not in set(mine)] + [(cells_, m, q)]
    return out, cells


def joined(raw):
    """the rectangles in one plane, edge to edge, as one, up to LARGE: [[cells, material, corners]]"""
    S = [[[c], m, q] for c, m, q in raw]
    while True:
        n = np.array([unit(np.cross(q[1] - q[0], q[3] - q[0])) for _, _, q in S])
        mid = np.array([q.mean(0) for _, _, q in S])
        used, new = set(), []
        for i, j in sorted(cKDTree(mid).query_pairs(LARGE), key=lambda t: np.linalg.norm(mid[t[0]] - mid[t[1]])):
            if i in used or j in used or abs(n[i] @ n[j]) < .9998 or S[i][1] != S[j][1] or abs((mid[j] - mid[i]) @ n[i]) > .012:
                continue
            q, r = S[i][2], S[j][2]
            u, v = unit(q[1] - q[0]), unit(q[3] - q[0])
            if max(abs(u @ unit(r[1] - r[0])), abs(u @ unit(r[3] - r[0]))) < .9998:
                continue
            a, b = ((c - q[0]) @ np.array([u, v]).T for c in (q, r))
            la, ha, lb, hb = a.min(0), a.max(0), b.min(0), b.max(0)
            for k in (0, 1):
                o = 1 - k
                if abs(la[o] - lb[o]) < .036 and abs(ha[o] - hb[o]) < .036 and max(la[k], lb[k]) - min(ha[k], hb[k]) < .036 and max(ha[k], hb[k]) - min(la[k], lb[k]) < LARGE:
                    lo, hi = np.minimum(la, lb), np.maximum(ha, hb)
                    lo[o], hi[o] = (la[o] + lb[o]) / 2, (ha[o] + hb[o]) / 2
                    new.append([S[i][0] + S[j][0], S[i][1], np.array([q[0] + u * x + v * y for x, y in ((lo[0], lo[1]), (hi[0], lo[1]), (hi[0], hi[1]), (lo[0], hi[1]))])])
                    used |= {i, j}
                    break
        if not new:
            return S
        S = [s for i, s in enumerate(S) if i not in used] + new


def weld(S):
    """corners that nearly meet become one; a corner on another's edge becomes a corner of that one too: [(cells, material, [vertex])], vertices"""
    V = np.concatenate([q for _, _, q in S])
    of = np.repeat(np.arange(len(S)), 4)
    n = np.array([unit(np.cross(q[1] - q[0], q[3] - q[0])) for _, _, q in S])
    short = np.array([min(np.linalg.norm(q[1] - q[0]), np.linalg.norm(q[3] - q[0])) for _, _, q in S])
    head, held = list(range(len(V))), {i: {of[i]} for i in range(len(V))}

    def root(i):
        while head[i] != i:
            head[i] = head[head[i]]
            i = head[i]
        return i

    def meet(who, near, share):
        pairs = sorted(cKDTree(V[who]).query_pairs(near), key=lambda t: np.linalg.norm(V[who[t[0]]] - V[who[t[1]]]))
        for i, j in pairs:
            i, j = int(who[i]), int(who[j])
            a, b = of[i], of[j]
            if a == b or abs(n[a] @ n[b]) < FOLD or np.linalg.norm(V[i] - V[j]) > share * min(short[a], short[b]):
                continue
            i, j = root(i), root(j)
            if i != j and not held[i] & held[j]:
                head[j] = i
                held[i] |= held.pop(j)

    meet(np.arange(len(V)), NEAR, .45)
    for share in (.7, .95):                                            # those still alone, near the top of a dome where the panes are narrow, may go further
        roots = np.array([root(i) for i in range(len(V))])
        alone = {i for e in lone_edges([[0, 0, roots[4 * k:4 * k + 4].tolist()] for k in range(len(S))]) for i in e}
        meet(np.flatnonzero(np.isin(roots, list(alone))), .4, share)
    roots = np.array([root(i) for i in range(len(V))])
    W = {r: np.round(V[roots == r].mean(0) * 512) / 512 for r in set(roots.tolist())}
    polys = [[c, m, roots[4 * k:4 * k + 4].tolist()] for k, (c, m, _) in enumerate(S)]
    for far in (.13, .3, .45, .8):
        zip_rows(polys, W, n, far)
    return polys, W


def sides(p):
    return list(zip(p, p[1:] + p[:1]))


def lone_edges(polys):
    """{edge: its pane} of those that only one pane has"""
    has = collections.defaultdict(list)
    for k, (_, _, p) in enumerate(polys):
        for e in sides(p):
            has[frozenset(e)].append(k)
    return {e: k[0] for e, k in has.items() if len(k) == 1 and len(e) == 2}


def zip_rows(polys, W, n, far):
    """two rows of panes with edges that run along each other but are not parted in the same places: each gets the other's corners in its edge"""
    lone = lone_edges(polys)
    at = collections.defaultdict(set)                                  # {corner: panes with a lone edge there}
    way = collections.defaultdict(list)
    for e, k in lone.items():
        a, b = e
        for i in e:
            at[i].add(k)
            way[i, k].append(unit(W[b] - W[a]))
    if not at:
        return
    ids = np.array(sorted(at))
    tree = cKDTree(np.array([W[i] for i in ids]))
    mid = {k: np.mean([W[i] for i in polys[k][2]], 0) for k in set(lone.values())}
    add = {}
    for e, k in lone.items():
        p = polys[k][2]
        a, b = next(s for s in sides(p) if frozenset(s) == e)
        d = W[b] - W[a]
        long = np.linalg.norm(d)
        if long < .05:
            continue
        out = (W[a] + W[b]) / 2 - mid[k]
        out = unit(out - d * (out @ d) / long ** 2)
        on = []
        for i in ids[tree.query_ball_point((W[a] + W[b]) / 2, long / 2 + far)].tolist():
            t = (W[i] - W[a]) @ d / long ** 2
            if i in p or not .03 < t < .97 or np.linalg.norm(W[a] + d * t - W[i]) > min(far, .6 * long):
                continue
            if any(j != k and abs(n[k] @ n[j]) > FOLD and (mid[j] - W[i]) @ out > -.05 and any(abs(w @ d) > .86 * long for w in way[i, j]) for j in at[i]):
                on.append((t, i))
        if on:
            add[k, a, b] = [i for _, i in sorted(on)]
    for (k, a, b), new in add.items():
        p = polys[k][2]
        x = p.index(a)
        polys[k][2] = p[:x + 1] + [i for i in new if i not in p] + p[x + 1:]


def triangles(poly, W, n):
    """a polygon as triangles, seen from the side of n"""
    p = [W[i] for i in poly]
    if len(p) == 3:
        T = [p]
    elif len(p) == 4:
        T = [[p[0], p[1], p[2]], [p[0], p[2], p[3]]] if np.linalg.norm(p[0] - p[2]) <= np.linalg.norm(p[1] - p[3]) else [[p[0], p[1], p[3]], [p[1], p[2], p[3]]]
    else:
        m = np.round(np.mean(p, 0) * 512) / 512
        T = [[m, a, b] for a, b in zip(p, p[1:] + p[:1])]
    out = []
    for t in T:
        c = np.cross(t[1] - t[0], t[2] - t[0])
        if np.linalg.norm(c) > 1e-5:
            out.append(np.array(t if c @ n > 0 else [t[0], t[2], t[1]]))
    return out


# domes of round rings whose panes lie over each other near the top: (the top, how far out from it a new cap reaches)
TOPS = {'terr_tower': [((423.25, 234.6, -46.5), 2.7)], 'terr_museum': [((441, 190, -182), 2.6), ((441, 190, -152), 2.6), ((400.2, 190, -180), 2.9)],
        'terr_gazebo': [((500.3, 176.2, -194.0), 1.3), ((556.6, 175.1, -151.8), 1.3), ((556.6, 175.1, -181.4), 1.3), ((557.2, 185.6, -166.7), 1.3)]}


def cap(polys, W, n, top, far):
    """the panes within `far` of a dome's top away, and a fan of triangles from the ring that is left, with a ring between so that it stays round"""
    mid = [np.mean([W[i] for i in p], 0) for _, _, p in polys]
    gone = [k for k, m in enumerate(mid) if np.hypot(*(m - top)[[0, 2]]) < far and abs(m[1] - top[1]) < 1.6]
    if not gone:
        return polys, n
    cells, mat = sum((list(polys[k][0]) for k in gone), []), polys[gone[0]][1]
    cut = {frozenset(e) for k in gone for e in sides(polys[k][2])}
    keep = [k for k in range(len(polys)) if k not in set(gone)]
    ring = [tuple(e) for e in lone_edges([polys[k] for k in keep]) if e in cut]
    new, ways = [], []
    tip = max(W) + 1
    W[tip] = np.round(np.asarray(top, float) * 512) / 512
    half = {}
    for e in ring:
        a, b = e
        for i in e:
            if i not in half:
                half[i] = max(W) + 1
                d = W[i] - top
                W[half[i]] = np.round((top + d * [.5, .25, .5]) * 512) / 512
        for p in ([a, b, half[b], half[a]], [half[a], half[b], tip]):
            new.append([cells, mat, p])
            q = [W[i] for i in p]
            k = unit(np.cross(q[1] - q[0], q[2] - q[0]))
            ways.append(k if k[1] > 0 else -k)
    return [polys[k] for k in keep] + new, [n[k] for k in keep] + ways


def reach(name, polys, W, n):
    """edges that stop short of the wall or the bar beside them go on into it"""
    from glass_near import Near
    near = Near(name)
    for _ in range(2):
        pull = collections.defaultdict(list)
        for e, k in lone_edges(polys).items():
            a, b = e
            d = unit(W[b] - W[a])
            out = (W[a] + W[b]) / 2 - np.mean([W[i] for i in polys[k][2]], 0)
            out = unit(out - d * (out @ d))
            far = [near.first(W[a] + (W[b] - W[a]) * f, out, FAR.get(name, .8)) for f in (.1, .3, .5, .7, .9)]
            hit = [f for f in far if f is not None]
            go = [0, 0]
            if len(hit) >= 3 and max(hit) > .004:
                m = (W[a] + W[b]) / 2 + out * np.median(hit) / 2           # the middle of the gap: with a bar or a wall right before or behind it, or walls all round, no sky shows
                if np.median(hit) < .1 or all(near.first(m, w * n[k], .5) is None for w in (-1, 1)) and any(near.first(m, w * n[k], 6, .2) is None for w in (-1, 1)):
                    go = [(max(hit) if max(hit) - min(hit) < .25 else np.median(hit)) + .03] * 2
                    if len(hit) == 5 and max(hit) - min(hit) >= .25:       # a wedge: each end by its own way
                        t, v = np.polyfit((.1, .3, .5, .7, .9), far, 1)
                        go = [max(0, v) + .05, max(0, v + t) + .05]
            for i, g in zip((a, b), go):
                pull[i].append((out, g))
        for i, c in pull.items():
            if not any(g for _, g in c):
                continue
            (o, g), *more = sorted(c, key=lambda t: -t[1])
            move = o * g
            for o2, g2 in more:
                short_ = g2 - move @ o2
                side = o2 - o * (o2 @ o)
                if short_ > .002 and np.linalg.norm(side) > .3:
                    move = move + side * short_ / (side @ o2)
            if np.linalg.norm(move) < 2:
                W[i] = np.round((W[i] + move) * 512) / 512


def lift_off(name, polys, W, n):
    """a pane in one plane with a side of a bar would flicker there: a hair's breadth off it"""
    from glass_near import Near
    near = Near(name)
    for turn in range(8):
        move = {}
        for (_, _, p), way in zip(polys, n):
            for T in triangles(p, W, way):
                N = np.cross(T[1] - T[0], T[2] - T[0])
                a = np.linalg.norm(N)
                if a < 1e-6:
                    continue
                k = max(1, int(np.ceil(np.sqrt(a) / .35)))
                S = np.array([T[0] + (T[1] - T[0]) * (i + 1 / 3) / k + (T[2] - T[0]) * (j + 1 / 3) / k for i in range(k) for j in range(k) if i + j < k])
                c = np.array(near.tree.query_ball_point(T.mean(0), 2.6), int)
                if not len(c):
                    continue
                lie = np.abs(np.einsum('nji,j->ni', near.turn[c], N / a))
                for i, w in zip(c[lie.max(1) > .9998], lie.argmax(1)[lie.max(1) > .9998]):
                    L = (S - near.mid[i]) @ near.turn[i]
                    u = [z for z in range(3) if z != w]
                    gap = np.abs(L[:, w]) - near.half[i][w]
                    if ((np.abs(L[:, u]) < near.half[i][u] - .01).all(1) & (np.abs(gap) < .012)).any():
                        side = near.turn[i][:, w] * np.sign(L[0, w])
                        for v in p:
                            move[v] = side
        if not move:
            break
        for v, side in move.items():
            W[v] = W[v] + side * (.02 + .007 * turn)


def skin(name, bare=False):
    """the building's glass: [(cells, material, corners)], {corner: place}, the way each looks"""
    raw = panes(name)[0]
    if name == 'terr_gold':
        raw = gold_roof(raw)
    if name == 'terr_gazebo':
        raw += bay_glass(raw)
    if name == 'terr_museum':
        raw += museum_gable(raw)
    whole = []
    if name == 'terr_tower':
        raw, whole = tower_windows(raw)
    S = joined(raw) + whole
    polys, W = weld(S)
    n = [unit(np.cross(q[1] - q[0], q[3] - q[0])) for _, _, q in S]
    for top, far in TOPS.get(name, ()):
        polys, n = cap(polys, W, n, np.array(top, float), far)
    if not bare:
        reach(name, polys, W, n)
        lift_off(name, polys, W, n)
    return polys, W, n


def gold_roof(raw):
    """the gold room's roof that leans in: eight sides that narrow upwards, laid in rectangles that lay over each other at the corners; here to their true edges"""
    import terr_gold_70 as gold
    m = np.array([383.5, 0, -11.0])
    lean = lambda q: .2 < abs(unit(np.cross(q[1] - q[0], q[3] - q[0]))[1]) < .98 and gold.TOP - .1 < q[:, 1].mean() < gold.ROOF + .4
    old = [r for r in raw if lean(r[2])]
    out = [r for r in raw if not lean(r[2])]
    for (x0, z0), (x1, z1) in zip(gold.ROOM, gold.ROOM[1:] + gold.ROOM[:1]):
        p, q = np.array([x0, 0, z0], float), np.array([x1, 0, z1], float)
        u, v = (m + (c - m) * gold.IN for c in (p, q))
        at = lambda f, g: (p + (u - p) * f) * (1 - g) + (q + (v - q) * f) * g + np.array([0, gold.TOP + (gold.ROOF + .3 - gold.TOP) * f, 0])
        cols = max(1, int(np.ceil(np.linalg.norm(q - p) / 1.9)))
        for i in range(2):
            for j in range(cols):
                c = np.array([at(i / 2, j / cols), at(i / 2, (j + 1) / cols), at((i + 1) / 2, (j + 1) / cols), at((i + 1) / 2, j / cols)])
                near = sorted(old, key=lambda r: np.linalg.norm(r[2].mean(0) - c.mean(0)))[:6]
                out += [(r[0], r[1], c) for r in near[:1]]
    return out


def capsule(m, t, up, half, r):
    """a window with round ends, in pieces of four corners: m its middle, half: how far up and down its straight sides go"""
    at = lambda x, y: m + t * x + up * y
    rows = np.linspace(-half, half, int(np.ceil(2 * half / 2)) + 1)
    out = [np.array([at(x, a), at(x + r, a), at(x + r, b), at(x, b)]) for a, b in zip(rows, rows[1:]) for x in (-r, 0)]
    for s in (-1, 1):
        p = [at(r * np.cos(a), s * (half + r * np.sin(a))) for a in np.radians(np.linspace(0, 180, 9))]
        out += [np.array([at(0, s * half), p[i], p[i + 1], p[i + 2]]) for i in range(0, 8, 2)]
    return out


def tower_windows(raw):
    """the tower's tall windows: their panes were square and lay before the wall, so that they stood out at the round ends; here in the shape of the hole, in the middle of the frame"""
    import terr_tower_70 as tower
    out, new = list(raw), []
    for a, h in tower.WINDOWS:
        d = tower.ray(np.radians(a))
        t = np.cross(UP, d)
        m = tower.C + d * (tower.R - .15) + UP * h
        L = [(r[2].mean(0) - m) @ np.array([t, UP, d]).T for r in out]
        old = [i for i, (x, y, z) in enumerate(L) if abs(x) < 1.1 and abs(y) < 4 and abs(z) < .05]
        if not old:
            print('no pane in the window at', a, h)
            continue
        new += [[[out[old[0]][0]], 'glass', q] for q in capsule(m + d * .31, t, UP, 3.0, 1.1)]
        out = [r for i, r in enumerate(out) if i not in set(old)]
    return out, new


def stones(name, full):
    """whole blocks that stand before the glass in a window of the tower (the house's big arch runs across one of them): they go, the glass closes the hole"""
    if name != 'terr_tower':
        return {}
    import terr_tower_70 as tower
    out = {}
    for a, h in tower.WINDOWS:
        d = tower.ray(np.radians(a))
        t = np.cross(UP, d)
        m = tower.C + d * (tower.R + .16) + UP * h
        for r in np.arange(-1.5, .05, .1):
            for x in np.arange(-.95, 1, .1):
                for y in np.arange(-3.9, 4, .1):
                    c = tuple(np.floor(m + d * r + t * x + UP * y).astype(int).tolist())
                    if np.hypot(x, max(0, abs(y) - 3)) < .95 and trim_mend.solid(full.get(c, 'minecraft:air')):
                        out[c] = full[c]
    return out


def museum_gable(raw):
    """between the end of the museum's north-west dome and the round eave of stone over the way in (terr_museum_70.roof): a narrow gable nobody had laid"""
    A = np.radians(np.linspace(0, 90, 9))[2:7]
    low = [(400.2 - 9.95 * np.cos(a), 182 + 7.75 * np.sin(a)) for a in A]                       # a little inside the dome, whose edge is not quite even
    high = [(x, 184.6 + 4.4 * np.sin(np.arccos(np.clip(1 - (x - 390) / 4.4, 0, 1))) + .12) for x, _ in low]
    mid = np.array([q.mean(0) for _, _, q in raw])
    out = []
    for a, b, c, d in zip(low, low[1:], high[1:], high):
        q = np.array([(x, y, -179.95) for x, y in (a, b, c, d)])
        out.append((raw[int(np.argmin(np.linalg.norm(mid - q.mean(0), axis=1)))][0], 'glass', q))
    return out


def bay_glass(raw):
    """the gazebo's three bays: their half domes begin 3.6 blocks out from the wall, and the glass between (straight sides, round above) was never laid"""
    import terr_gazebo_70 as gazebo
    out = []
    mid = np.array([q.mean(0) for _, _, q in raw])
    for (x, z), r, y, straight, rise in gazebo.BAYS:
        rows = [(r, h) for h in np.linspace(0, straight, int(np.ceil(straight / 1.8)) + 1)]                       # the half dome's own rows (terr_gazebo_70.dome)
        rows += [(r * np.cos(a), straight + rise * np.sin(a)) for a in np.radians(np.linspace(0, 88, max(5, int(np.ceil((r + rise) * .8 / 1.6)))))[1:]]
        line = [(s * a, h) for s, R in ((-1, rows), (1, rows[::-1])) for a, h in R]
        cuts = np.linspace(552.2, x, 3)
        for (a, h), (b, g) in zip(line, line[1:]):
            for u, v in zip(cuts, cuts[1:]):
                f, k = ((r + (.3 if x_ == cuts[0] else 0)) / r for x_ in (u, v))                                   # at the wall a little wider: into the stone arch
                up = lambda h, w: y + (h if h <= straight else straight + (h - straight) * w)
                q = np.array([(u, up(h, f), z + a * f), (v, up(h, k), z + a * k), (v, up(g, k), z + b * k), (u, up(g, f), z + b * f)])
                out.append((raw[int(np.argmin(np.linalg.norm(mid - q.mean(0), axis=1)))][0], 'glass', q))
    return out


def crossed(T, step=.09):
    """{cell: how much of the triangle lies in it}"""
    m = max(2, int(np.ceil(max(np.linalg.norm(T[i] - T[i - 1]) for i in range(3)) / step)))
    a, b = np.meshgrid((np.arange(m) + .5) / m, (np.arange(m) + .5) / m)
    k = a + b < 1
    x = T[0] + a[k][:, None] * (T[1] - T[0]) + b[k][:, None] * (T[2] - T[0])
    return collections.Counter(map(tuple, np.floor(x).astype(int).tolist()))


def put_back(name, free, els):
    """the bars that a plant took with it, each to a free cell beside"""
    from glass_near import Near
    near, done, out = Near(name), 0, 0
    for *o, k in lost(name):
        for e in json.loads(trim.book()[k]):
            if 'from' not in e or not e['faces'] or glassy(e) or next(iter(e['faces'].values()))['texture'].startswith(('#stem', '#lamp')):
                continue                                               # stems and lamps were the old plants' own
            (mid, R, half), = Near.bars(json.dumps([e]))
            i = int(np.argmax(half))
            at = [mid + o + R[:, i] * half[i] * f for f in (-.8, -.4, 0, .4, .8)]
            if sum(near.first(x, R[:, i], .01) is not None for x in at) > 2:
                continue                                               # it stands again since (trim_mend)
            for c in sorted(np.ndindex(5, 5, 5), key=lambda c: np.linalg.norm(np.array(c) - 2 - (mid - .5))):
                c = tuple(int(a + b - 2) for a, b in zip(c, o))
                d = [16 * (a - b) for a, b in zip(o, c)]
                lo, hi = ([a + b for a, b in zip(e[w], d)] for w in ('from', 'to'))
                if free(c) and min(lo) >= -16 and max(hi) <= 32:
                    f = dict(e, **{'from': lo, 'to': hi})
                    if 'rotation' in e:
                        f['rotation'] = dict(e['rotation'], origin=[a + b for a, b in zip(e['rotation']['origin'], d)])
                    els[c].append(f)
                    done += 1
                    break
            else:
                out += 1
    if done or out:
        print(name, 'bars put back beside the plants', done, 'nowhere to put', out)


def cell_of_trim(full, T):
    """the middle of that triangle is not inside a whole block"""
    return not trim_mend.solid(full[tuple(np.floor(T.mean(0)).astype(int).tolist())])


def laid(name):
    """{cell: [part before or -1, the text of the part it gets or None]}"""
    from glass_near import neighbours
    book = trim.book()
    at, size, P, C, pal = trim_mend.building(name)
    _, cells = panes(name)
    full = {tuple(p): pal[c] for p, c in zip(P.tolist(), C.tolist()) if not pal[c].endswith(':air')}
    gone = stones(name, full)
    for c in gone:
        del full[c]
    other = set()
    for m in neighbours(name):
        _, _, P2, C2, pal2 = trim_mend.building(m)
        k = ((P2 >= at) & (P2 < at + size)).all(1) & ~np.array([p.endswith(':air') for p in pal2])[C2]
        other.update(map(tuple, P2[k].tolist()))
    low, high = tuple(at.tolist()), tuple((at + size).tolist())
    free = lambda c: c in cells or c not in full and c not in other and all(a <= x < b for a, x, b in zip(low, c, high))
    els, shown, body, sad = collections.defaultdict(list), collections.defaultdict(list), collections.defaultdict(list), []
    put_back(name, free, els)
    polys, W, n = skin(name)
    near = [c for c in np.ndindex(5, 5, 5)]

    def drawers(T, on):
        """the cells that can draw it: an element reaches one block out of its cell"""
        lo, hi = T.min(0), T.max(0)
        fits = lambda c: free(c) and (lo >= np.array(c) - 1).all() and (hi <= np.array(c) + 2).all()
        who = [c for c, _ in on.most_common() if fits(c)]
        if not who:
            m = T.mean(0)
            f = np.floor(m).astype(int) - 2
            who = [c for c in (tuple((f + d).tolist()) for d in near) if fits(c)]
            who.sort(key=lambda c: np.linalg.norm(np.array(c) + .5 - m))
        return who

    for _ in range(5):                                                 # a piece nobody can reach whole: its long edges are halved, for the piece beside it as well
        cut = {}
        for (_, _, p), way in zip(polys, n):
            if all(drawers(T, crossed(T)) for T in triangles(p, W, way)):
                continue
            for a, b in sides(p):
                if frozenset((a, b)) not in cut and np.linalg.norm(W[a] - W[b]) > .7:
                    cut[frozenset((a, b))] = k = max(W) + 1
                    W[k] = np.round((W[a] + W[b]) * 256) / 512
        if not cut:
            break
        for q in polys:
            q[2] = [v for a, b in sides(q[2]) for v in ((a, cut[frozenset((a, b))]) if frozenset((a, b)) in cut else (a,))]
    for (_, mat, p), way in zip(polys, n):
        for T in triangles(p, W, way):
            on = crossed(T)
            who = drawers(T, on)
            if who:
                shown[who[0]].append((mat, T))
            elif tuple(np.floor(T.mean(0)).astype(int).tolist()) not in full or cell_of_trim(full, T):
                sad.append(T)                                          # one in the middle of a whole block does not show anyway
            for c, k in on.items():
                if (not who or c != who[0]) and k > 1 and free(c):
                    body[c].append(T)
    new = {}
    for c in set(cells) | set(shown) | set(body) | set(els) | set(gone):
        was = cells.get(c, -1)
        old = json.loads(book[was]) if was >= 0 else []
        keep = [e for e in old if 'from' not in e or not glassy(e)] + els.get(c, [])
        if len(keep) == len(old) and c not in shown and c not in body and c not in els and c not in gone:
            continue
        px = lambda T: [[round(float(x), 5) for x in q] for q in (T - np.array(c)) * 16]
        for mat, T in shown.get(c, ()):
            face = {'up': {'texture': '#glass_plain' if mat == 'glass' else f'#{mat}'}}
            keep += [{'corners': px(T), 'faces': face}, {'corners': px(T[::-1]), 'faces': face}]
        keep += [{'corners': [[round(x, 1) for x in q] for q in px(T)], 'faces': {}} for T in body.get(c, ())]
        new[c] = '[' + ','.join(sorted(json.dumps(f, separators=(',', ':')) for f in keep)) + ']' if keep else None
    print(f'{name:14} panes {len(panes(name)[0])} -> pieces {len(polys)}; cells {len(new)}, of them new {sum(c not in cells for c in new)}, emptied {sum(v is None for v in new.values())},'
          f' only a body {len(set(body) - set(shown))}; triangles nobody can draw {len(sad)}', [np.round(T.mean(0), 1).tolist() for T in sad[:4]], flush=True)
    return name, {c: gone.get(c, cells.get(c, -1)) for c in new}, new


if __name__ == '__main__':
    import pickle
    import tempfile
    from concurrent.futures import ProcessPoolExecutor
    names = [a for a in sys.argv[1:] if not a.startswith('-')]
    with ProcessPoolExecutor(6) as ex:
        got = list(ex.map(laid, names))
    if '--dry' not in sys.argv:
        files = []
        for g in got:
            files.append(os.path.join(tempfile.mkdtemp(), g[0] + '.pkl'))
            pickle.dump(g, open(files[-1], 'wb'))
        trim_mend.put(files)
