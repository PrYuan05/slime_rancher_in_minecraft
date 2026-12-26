"""主世界四區的戶外樹：圓的樹幹、樹枝、樹根（樹葉用原本的樹葉方塊）。

繪製前設定卡
1. 這是什麼：四區野生樹的木頭部分，每個樹形拆成一格一格的方塊，每格一個模型，可以單獨砍。
2. 特性：樹皮順著樹幹走的直紋，腳邊粗、梢頭細，彎的地方是斜放的長條，不是階梯。
3. 參照：SR2 場景檔的樹（FieldsTree、fieldsTreeBonsai、magmaTree、overgrownTree、icetree、magmaPalmTree），70%，1 m = 11.2 px。
   中心線和樹冠佔到的格子存在 trees.json。
4. 原版基準：粗細只用原版的三種寬度：1 格（16 px）、半格（8 px）、柵欄寬（4 px）。
樹皮和葉子：bark.py（工法 H），16 texel／格。原木方塊（rf_bonsai_log 等）的側面和切面也由這裡用同一套筆觸畫。
棕櫚：樹幹是一節一節的環，葉子是薄片，每片照 SR2 模型的位置、長寬和彎度（trees.json 的 fronds：每一站的中線、左緣、右緣）。

    python docs/art_spec_v7/overworld_trees/build_trees.py [--check]
"""
import json
import math
import re
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path[:0] = [str(HERE.parent / 'labyrinth'), str(HERE)]
import bark as paint  # noqa: E402
import big  # noqa: E402
import sky_kit as kit  # noqa: E402
import tight  # noqa: E402
from sky_kit import El, flicker, rot, save  # noqa: E402

JAVA = ROOT / 'src/main/java/com/pryuan/mcslime/world/terrain/TreeShapesData.java'
# block: (its log, its bark, [shapes]); the shapes' order is the order of the block's parts
KINDS = {
    'rf_bonsai_tree': ('rf_bonsai_log', 'bonsai', ['bonsai_1', 'bonsai_2', 'bonsai_3']),
    'ev_charwood_tree': ('ev_charwood_log', 'charwood', ['ash_1', 'ash_2']),
    'ss_umbrella_tree': ('ss_mangrove_wood', 'strand', ['umbrella_1', 'umbrella_2', 'umbrella_3']),
    'crimson_spruce_tree': ('crimson_spruce_log', 'ice', ['spruce_1', 'spruce_2', 'spruce_3', 'spruce_4']),
    'rf_cypress_tree': ('rf_cypress_log', 'cypress', ['cypress_1', 'cypress_2', 'cypress_3',
                                                     'straight_1', 'straight_2', 'laby_1', 'laby_2']),    # the last four: only the labyrinth's (mod_trees.py)
    'ev_amber_tree': ('ev_amber_log', 'amber', ['cypress_1', 'cypress_2', 'cypress_3']),
    'ev_palm_tree': ('ev_palm_log', 'palm', ['palm_1', 'palm_2']),
    'magma_palm_tree': ('magma_palm_log', 'palm', ['palm_3', 'palm_4', 'dwarf_1']),
    'redwood_tree': ('redwood_log', 'redwood', ['spire_1', 'spire_2', 'round_1', 'round_2']),
    'aurora_pine_tree': ('aurora_pine_log', 'aurora', ['aurora_1', 'laby_3']),                    # the last one: the dream's great round tree
    'ss_great_tree': ('ss_mangrove_wood', 'hero', ['great_1']),        # these three: big.py
    'ss_midday_tree': ('ss_mangrove_wood', 'strand', ['midday_1', 'midday_2']),
    'ss_mangrove_tree': ('ss_mangrove_wood', 'strand', ['mangrove_1', 'mangrove_2', 'mangrove_3']),
}
DROPS = {'ss_umbrella_tree': 'ss_puffball_log'}                       # the others drop the log they are painted after
SOLID = {'ev_charwood_tree'}                                      # their leaves hide each other's faces already
ONE_WAY = 'ss_great_tree'                                          # there is only one of it, it never turns: a quarter of the states
FROND = 1                                                           # the width of a cell that holds only a palm's leaves


def shelves(cubes, els):
    """The kit's atlas, packed in rows: a place of its own for every face with a frame 1 px wide, and room for a palm's leaves."""
    items = sorted(((c, f, *(max(1, int(round(v))) for v in kit.sb.face_size(c, f))) for c in cubes for f in c.faces), key=lambda t: (-t[3], -t[2], t[0].idx, t[1]))
    for W, H in ((32, 32), (64, 32), (64, 64), (128, 64), (128, 128), (256, 128), (256, 256), (512, 256), (512, 512), (1024, 512), (1024, 1024), (2048, 1024)):
        x = y = row = 0
        rects = []
        for c, f, w, h in items:
            if x + w + 2 > W:
                x, y, row = 0, y + row, 0
            if y + h + 2 > H or w + 2 > W:
                break
            rects.append(kit.sb.FaceRect(c, f, x + 1, y + 1, w, h))
            x, row = x + w + 2, max(row, h + 2)
        else:
            return rects, W, H
    raise SystemExit('too many faces for a 2048 x 1024 sheet')


kit.pack = shelves


class Tree(kit.Thing):
    def paint(self):
        """Nothing yet: dressed() paints it, once every face has its place."""
        self.cut = np.zeros((self.th, self.tw), bool)


def local(r):
    """Where each texel of a face (and of the frame round it) is, from the element's middle along its own axes."""
    v, u = np.mgrid[-1:r.ph + 1, -1:r.pw + 1]
    p = kit.sb.uv_to_local_3d(r.cube, r.face, (np.clip(u, 0, r.pw - 1) + 0.5) / r.pw, (np.clip(v, 0, r.ph - 1) + 0.5) / r.ph)
    return p - (r.cube.frm + r.cube.to) / 2


def dressed(t, kind, seed, foot=0.0):
    """Paints the thing's faces: bark on the wood, the palm's leaves and bud (bark.py)."""
    for r in t.rects:
        e, L = t.els[r.cube.idx], local(r)
        n = e.m @ np.array(kit.sb.FACE_NORMALS[r.face], float)
        at = np.s_[r.py - 1:r.py + r.ph + 1, r.px - 1:r.px + r.pw + 1]
        P = e.c + L @ e.m.T
        g = np.random.default_rng([seed, r.cube.idx, len(r.face)])
        if e.leaf:
            i, a, b, sign, half, long = e.leaf
            along = a + (L[..., 2] / (2 * e.h[2]) + 0.5) * (b - a)
            c, there = paint.leaf(along, sign * np.maximum(L[..., 0] + e.h[0] - 0.4, 0.01), (r.face == 'up') == (e.over > 0), seed * 100 + i, half, long)
            c = c * (0.93 + 0.13 * np.clip(n[1], -1, 1))
            t.rgba[at] = np.dstack([np.clip(c, 0, 255), np.where(there, 255, 0)]).astype(np.uint8)
            continue
        if e.skin:
            a, b, lo, hi, flip, round_, long, rib, sides = e.skin
            s = paint.sheet(kind, round_, 256, seed * 7 + e.line)
            f = np.clip(L[..., 0] / (2 * e.h[0]) + 0.5, 0, 0.999)
            if sides == 4:                                          # a bar: how far round the limb each texel is
                turn = L @ rot(y=45 * e.side).T
                f, a, b, flip = np.arctan2(turn[..., 2], turn[..., 0]) / (2 * math.pi) + 0.5, 0, 2 * math.pi, False
            u = np.floor((a + ((1 - f) if flip else f) * (b - a)) / (2 * math.pi) * round_).astype(int) % round_
            v = np.floor(-(lo + (L[..., 1] / long + 0.5) * (hi - lo))).astype(int) % len(s)
            light = 1.7 * (n @ paint.LIGHT) + 0.25 + 9 * rib - 0.9 * np.clip(1 - (P[..., 1] - foot) / 14, 0, 1)
            t.rgba[at + (np.s_[:3],)] = np.array(paint.RAMPS[kind], np.uint8)[paint.share(paint.shaded(s[v, u], light), g)]
            continue
        light = 1.7 * (n @ paint.LIGHT) - 0.15 - 1.3 * np.clip(1 - (P[..., 1] - foot) / 9, 0, 1)
        if e.bud is not None:
            f = np.clip(e.bud[0] + (L[..., 1] / (2 * e.h[1]) + 0.5) * (e.bud[1] - e.bud[0]), 0, 1)
            c = np.clip(np.round(5.4 * f - 0.4 + 0.8 * (n @ paint.LIGHT)), 0, 5).astype(int)
            t.rgba[at + (np.s_[:3],)] = np.array(paint.BUD, np.uint8)[c]
            continue
        wide = max(1, int(round(math.pi * int(e.tag) / 4)) * 4)
        s = paint.sheet(kind, wide, 96, seed * 7 + e.line)
        turn = L @ rot(y=45 * e.side).T
        u = np.floor(np.arctan2(turn[..., 2], turn[..., 0]) / (2 * math.pi) * wide + 0.5).astype(int) % wide
        v = np.floor(-(e.at + L[..., 1])).astype(int)
        tones = s[v % len(s), u]
        if e.ring:                                                  # a palm's ring: a pale torn lip, dark where it comes out of the one below
            up, down = e.h[1] - L[..., 1], L[..., 1] + e.h[1]
            torn = np.random.default_rng([seed, e.ring]).choice([1.0, 1.0, 2.0, 1.0, 3.6], wide)[u]
            tones = np.where(up < torn, 5.4, np.where((up < 2.4) & (tones < 7), tones - 0.8, tones))
            tones = np.where(down < e.sunk + 1.0, 0.6, np.where(down < e.sunk + 2.2, 1.6, tones))
            if r.face == 'up':
                tones = np.where(np.maximum(np.abs(L[..., 0]), np.abs(L[..., 2])) > e.h[0] - 1.1, 5.0, 1.0)
        if r.face in ('up', 'down') and not e.ring:
            tones = np.full(tones.shape, 2.5)
        idx = paint.share(paint.shaded(tones, light), g)
        t.rgba[at + (np.s_[:3],)] = np.array(paint.RAMPS[kind], np.uint8)[idx]


def width(r):
    """A vanilla width: a whole block, half of one, or a fence post's."""
    return 16 if r >= 6 else 8 if r >= 2.7 else 4


def simple(p, eps):
    """The fewest points that keep the line within eps."""
    if len(p) < 3:
        return p
    a, d = p[0, :3], p[-1, :3] - p[0, :3]
    t = np.clip((p[:, :3] - a) @ d / (d @ d + 1e-9), 0, 1)
    e = np.linalg.norm(p[:, :3] - a - t[:, None] * d, axis=1)
    i = e.argmax()
    return np.array([p[0], p[-1]]) if e[i] < eps else np.r_[simple(p[:i + 1], eps)[:-1], simple(p[i:], eps)]


def curve(p):
    """A smooth line through the points, one every px or so, with its thickness."""
    q, r = p[:, :3], p[:, 3]
    if len(p) < 3:
        return p
    t = np.r_[0, np.cumsum(np.sqrt(np.linalg.norm(np.diff(q, axis=0), axis=1)))]
    sl, out = np.gradient(q, t, axis=0), []
    for i in range(len(q) - 1):
        f, h = np.linspace(0, 1, 30, endpoint=False)[:, None], t[i + 1] - t[i]
        c = (1 + 2 * f) * (1 - f) ** 2 * q[i] + f * (1 - f) ** 2 * h * sl[i] + f * f * (3 - 2 * f) * q[i + 1] + f * f * (f - 1) * h * sl[i + 1]
        out.append(np.c_[c, r[i] + (r[i + 1] - r[i]) * f])
    return np.vstack(out + [p[-1:]])


for k, v in dict(leaf=None, bud=None, skin=None, ring=0, sunk=0.0, line=0, side=0, at=0.0).items():
    setattr(El, k, v)


def palm(d, seed):
    """A palm: its trunk in rings, each a little thinner than the one under it and coming out of it; its leaves, two thin halves folded
    along the midrib, a few flat pieces long; its bud."""
    out = []
    p = np.array(d['lines'][0], float)
    p[:, 3] = np.minimum(p[:, 3], 10.5)
    s = np.r_[0, np.cumsum(np.linalg.norm(np.diff(p[:, :3], axis=0), axis=1))]
    P = lambda q: np.array([np.interp(q, s, p[:, k]) for k in range(4)])
    n = max(3, round(s[-1] / 12.5))
    cuts = s[-1] * np.linspace(0, 1, n + 1) ** 0.92
    side = np.array([1., 0, 0])
    r = [max(3.6, P((a + b) / 2)[3]) for a, b in zip(cuts, cuts[1:])]
    for k in range(1, n):
        r[k] = min(r[k], r[k - 1] - 0.45)
    for k, (a, b) in enumerate(zip(cuts, cuts[1:])):
        u, v = P(a)[:3], P(b)[:3]
        if k == 0:
            u = u - (0, 6, 0)
        dd = (v - u) / np.linalg.norm(v - u)
        sunk = 3.0 if k else 0.0
        u = u - dd * sunk
        side = side - dd * (side @ dd)
        side /= np.linalg.norm(side)
        m = np.column_stack([side, dd, np.cross(side, dd)])
        w, ln = 2 * r[k] * 0.94, np.linalg.norm(v - u)
        for q in range(2):
            e = El((u + v) / 2 + (8, 0, 8), (w - .3 * q, ln - .3 * q, w - .3 * q), m @ rot(y=45 * q), 'stone', 'north south east west up', tag=str(max(5, round(w))))
            e.at, e.side, e.ring, e.sunk = a, q, k + 1, sunk
            out.append(e)
    hub, axis, neck = p[-1, :3], dd, r[-1]                           # every leaf comes out of one dark sheath on the trunk's top, by a thin stalk
    for lo, hi, w, q in ((-5, 3.2, 2 * neck + 1.6, 0), (-5, 3.0, 2 * neck + 1.4, 45), (2.6, 5.4, 1.5 * neck, 22.5), (2.4, 5.2, 1.5 * neck - .3, 67.5)):
        e = El(hub + axis * (lo + hi) / 2 + (8, 0, 8), (w, hi - lo, w), m @ rot(y=q), 'stone', 'north south east west up' + (' down' if lo < 0 else ''), tag=str(FROND))
        e.bud = (0.0, 0.32) if lo < 0 else (0.12, 0.42)
        out.append(e)
    for i, st in enumerate(d['fronds']):
        st = np.array(st)
        M, A, B = st[:, :3], st[:, 3:6], st[:, 6:]
        go = M[1] - hub
        flat = go - axis * (go @ axis)
        root = hub + flat / np.linalg.norm(flat) * neck * 0.55 + axis * np.clip((go @ axis) * 0.12 + 1.2, -2.5, 4.0)
        M = np.vstack([root, M[1:-1], M[-1] + (M[-1] - M[-2]) * 0.10])
        A, B = A - st[:, :3] + M, B - st[:, :3] + M
        ln = np.linalg.norm(np.diff(M, axis=0), axis=1)
        long, half = ln.sum(), max(np.linalg.norm(A - M, axis=1).max(), np.linalg.norm(B - M, axis=1).max())
        half, at = min(15.0, half), np.r_[0, np.cumsum(ln)] / ln.sum()
        for j in range(len(M) - 1):
            dd = (M[j + 1] - M[j]) / ln[j]
            for sign, E in ((-1, A), (1, B)):
                x = (E[j] - M[j]) + (E[j + 1] - M[j + 1]) if j else E[1] - M[1]
                x = x - dd * (x @ dd)
                x /= np.linalg.norm(x)
                if j and x @ old[sign] < 0.6:                       # a leaf does not twist more than that from one piece to the next
                    x = x + old[sign]
                    x = x - dd * (x @ dd)
                    x /= np.linalg.norm(x)
                old = {**(old if sign == 1 or j else {}), sign: x}
                wide = math.ceil(half * max(paint.leaf_half(np.linspace(at[j], at[j + 1], 9)))) + 1
                lap = lambda k: 0.7 + min(7.0, max(0.0, (30.0 - 1.4 - max(ln)) / 2), max(0.0, -((M[k + 1] - M[k]) / ln[k] - (M[k] - M[k - 1]) / ln[k - 1]) @ x) * 0.5 * wide)
                a = at[j] - (lap(j) / long if j else 0)             # the pieces lap, by more on the outside of a bend, so that no gap shows
                b = at[j + 1] + (lap(j + 1) / long if j + 2 < len(M) else 0)
                y = np.cross(dd, x)
                m = np.column_stack([x, y, dd])
                c = M[j] + dd * (((a + b) / 2 - at[j]) * long) + x * (wide / 2 - 0.4) + (8, 0, 8)   # the halves cross a hair, no slit along the rib
                e = El(c, (wide, 0, (b - a) * long), m, 'stone', 'up down', tag=str(FROND))
                e.leaf, e.over = (i, a, b, sign, half, long), sign
                out.append(e)
                if not j and sign == 1:
                    top = 1 if y[1] > 0 else -1                     # which side of the leaf looks up where it leaves the trunk
        for e in out:
            if e.leaf and e.leaf[0] == i:
                e.over *= top
                e.c = e.c + e.m[:, 1] * (0.2 * e.over * ((e.leaf[1] * 1000 // 1) % 2))   # lapped pieces never lie in one plane
    a, b = np.array(d['bud'])
    dd, ln = (b - a) / np.linalg.norm(b - a), np.linalg.norm(b - a)
    side = np.cross(dd, (0, 0, 1))
    side /= np.linalg.norm(side)
    m = np.column_stack([side, dd, np.cross(side, dd)])
    f = min(1.0, ln / 30)
    for lo, hi, w, q in ((-4 / ln, 0.74, 4, 0), (0.68, 1.0, 7.4 * f + 1, 0), (0.70, 0.98, 7.2 * f + 1, 45)):
        e = El(a + dd * ln * (lo + hi) / 2 + (8, 0, 8), (w, ln * (hi - lo), w), m @ rot(y=q), 'stone', 'north south east west up' + (' down' if lo > 0.5 else ''), tag=str(FROND))
        e.bud = (max(0, lo), hi)
        out.append(e)
    return out


def tube(p, first):
    """Bars along the line: a fence post's width is one square bar, wider ones two crossed ones (eight sides)."""
    c = curve(np.array(p, float))
    c = c[np.r_[True, np.linalg.norm(np.diff(c[:, :3], axis=0), axis=1) > 1e-6]]
    w = [width(r) for r in c[:, 3]]
    if first:                                                       # a trunk only gets thinner on its way up
        for i in range(len(w) - 2, -1, -1):
            w[i] = max(w[i], w[i + 1])
    s = np.r_[0, np.cumsum(np.linalg.norm(np.diff(c[:, :3], axis=0), axis=1))]
    if sum(b - a for a, b, v in zip(s, s[1:], w) if v == 16) < 28:      # a whole block's width for less than a block reads as a stump under a pole
        w = [min(v, 8) for v in w]
    runs, a = [], 0
    for i in range(1, len(c) + 1):
        if i == len(c) or w[i] != w[a]:
            runs.append((w[a], a, min(i, len(c) - 1)))
            a = i
    P, W = [c[0, :3]], []
    for wide, a, b in runs:
        if b <= a:
            continue
        line = simple(c[a:b + 1], 1.2 if wide > 4 else 2.4)
        for u, v in zip(line, line[1:]):
            n = max(1, math.ceil(np.linalg.norm(v[:3] - u[:3]) / (15 if wide > 4 else 27)))
            for k in range(n):
                P.append(u[:3] + (v[:3] - u[:3]) * (k + 1) / n)
                W.append(wide)
    out, side = [], None
    S = np.r_[0, np.cumsum(np.linalg.norm(np.diff(np.array(P), axis=0), axis=1))]
    D = [(P[i + 1] - P[i]) / max(np.linalg.norm(P[i + 1] - P[i]), 1e-9) for i in range(len(W))]
    for i, wide in enumerate(W):
        d, ln = D[i], np.linalg.norm(P[i + 1] - P[i])
        if ln < 0.6:
            continue
        side = (np.cross(d, (0, 0, 1)) if abs(d[2]) < .8 else np.cross(d, (1, 0, 0))) if side is None else side
        side = side - d * (side @ d)
        side /= np.linalg.norm(side)
        m = np.column_stack([side, d, np.cross(side, d)])
        over = wide * 0.3
        L = min(31, math.ceil(ln + over))
        at = P[i] + d * (ln / 2) + (8, 0, 8)
        bend = lambda j: not 0 <= j < len(W) or W[j] != wide or D[j] @ d < 0.985
        faces = 'north south east west' + (' down' if bend(i - 1) and i else '') + (' up' if bend(i + 1) else '')
        thin = 0.35 * (i % 2)                                       # neighbours' faces never lie in one plane
        if wide == 4:
            out.append(El(at, (4 - thin, L, 4 - thin), m, 'stone', faces, tag='4'))
            out[-1].at, out[-1].side = (S[i] + S[i + 1]) / 2, 0      # how far along the line, which of the crossed bars: for the bark
            continue
        a = {8: 7.4, 16: 14.8}[wide] - thin
        for b in range(2):
            out.append(El(at, (a - .3 * b, L - .6 * b, a - .3 * b), m @ rot(y=45 * b), 'stone', faces, tag=str(wide)))
            out[-1].at, out[-1].side = (S[i] + S[i + 1]) / 2, b
    return out


def reach(e):
    """The box round a turned bar."""
    h = np.abs(e.m) @ e.h
    return e.c - h, e.c + h


def joined(leaves, wood, around):
    """The leaves that hold on to the wood, side to side: a sprig that does not is dropped, a bigger piece gets a bridge of leaves."""
    leaves = set(leaves)
    while True:
        on = {c for c in leaves if any(n in wood for n in around(c))}
        new = set(on)
        while new:
            new = {n for c in new for n in around(c) if n in leaves} - on
            on |= new
        loose = leaves - on
        if not loose:
            return leaves
        piece = {min(loose)}
        new = set(piece)
        while new:
            new = {n for c in new for n in around(c) if n in loose} - piece
            piece |= new
        if len(piece) < 4:
            leaves -= piece
            continue
        way, new = {c: None for c in sorted(piece)}, sorted(piece)
        end = None
        while end is None:
            nxt = []
            for c in new:
                for n in around(c):
                    if n[1] < 1 or n in way:
                        continue
                    way[n] = c
                    nxt.append(n)
                    if n in on or n in wood:
                        end = end or n
            new = nxt
        while end is not None:
            if end not in wood:
                leaves.add(end)
            end = way[end]


def close(els):
    """flicker() for hundreds of pieces: only the pairs of faces that look the same way, in one plane and near each other are measured."""
    side = [(i, e.m @ np.array(kit.sb.FACE_NORMALS[f], float), f) for i, e in enumerate(els) for f in e.faces]
    who, n = np.array([s[0] for s in side]), np.array([s[1] for s in side])
    c = np.array([els[i].c + els[i].m @ (np.array(kit.sb.FACE_NORMALS[f], float) * els[i].h) for i, _, f in side])
    near = (n @ n.T > 0.9998) & (np.abs((n * c).sum(1)[:, None] - n @ c.T) < 0.4)
    size = np.array([np.hypot(els[i].h[0], els[i].h[1]) for i in who])
    near &= who[:, None] != who[None]
    near &= np.linalg.norm(c[:, None] - c[None], axis=2) < size[:, None] + size[None]
    bad = []
    for i, j in sorted({(int(who[a]), int(who[b])) for a, b in zip(*np.where(np.triu(near, 1)))}):
        bad += [(i, 0, j, 0)] if flicker([els[i], els[j]]) else []
    return bad


class Big(Tree):
    def bake(self):
        """Only what plates need: a place on the sheet for each, no search for unseen faces (big.py leaves those out itself)."""
        cubes = kit.sb.parse_mc_model({'elements': [e.json() for e in self.els]})
        self.rects, self.tw, self.th = shelves(cubes, self.els)
        self.rgba = np.zeros((self.th, self.tw, 4), np.uint8)
        self.rgba[:] = (*paint.RAMPS[self.bark][2], 255)              # between the plates, for the far-off mipmaps
        self.uv = {(r.cube.idx, r.face): [round(v, 4) for v in (r.px / self.tw * 16, r.py / self.th * 16, (r.px + r.pw) / self.tw * 16, (r.py + r.ph) / self.th * 16)] for r in self.rects}
        return self


def still(els, name):
    """The plates of a big tree, moved a hair where two of them would flicker."""
    for turn in range(40):
        bad = close(els)
        if not bad:
            return els
        for b in {max(b[0], b[2]) for b in bad}:
            if els[b].skin[8] == 4:
                els[b].h = els[b].h - np.array([.1, .07, .1])
            else:
                els[b].c = els[b].c - els[b].m[:, 2] * 0.17
    raise SystemExit(f'{name}: {len(bad)} faces flicker')


def floor(e):
    """The same for a tree on a floor: never a cell of the ground."""
    c = hung(e)
    return c[0], max(0, c[1]), c[2]


def grounded(els):
    """A tree's plates without what is under the ground, and cut in two where one reaches too far down for the cell on the ground to hold it."""
    todo, out = els[::-1], []
    while todo:
        e = todo.pop()
        if reach(e)[1][1] < 0.5:
            continue
        if fits(e.json(floor(e))):
            out.append(e)
        else:
            todo += halves(e)
    return out


def hung(e):
    """The cell a plate hangs on."""
    return tuple(int(v) for v in np.floor((e.c - e.m[:, 2] * (0 if e.skin[8] == 4 else 0.5)) / 16))


def fits(j):
    return min(j['from'] + j['to']) >= -16 and max(j['from'] + j['to']) <= 32


def home(e, cells):
    """The cell among these that a plate can hang on: its own or the nearest; None if it reaches too far from all of them."""
    c = hung(e)
    if c in cells and fits(e.json(c)):
        return c
    x, y, z = c
    near = [q for q in ((x + i, y + j, z + k) for i in (-1, 0, 1) for j in (-1, 0, 1) for k in (-1, 0, 1)) if q in cells and fits(e.json(q))]
    return min(near, key=lambda q: (math.dist(np.array(q) * 16. + 8, e.c), q), default=None)


def halves(e):
    """A plate cut across its longer side, each half with its part of the bark."""
    bar = e.skin[8] == 4
    k = 0 if e.h[0] >= e.h[1] and not bar else 1
    size = 2 * e.h[k]
    one, out = round(size / 2), []
    a, b, lo, hi, flip, *rest = e.skin
    for n, at in ((one, 0), (size - one, one)):
        go = at + n / 2 - size / 2
        full = 2 * e.h
        full[k] = n
        q = El(e.c + e.m[:, k] * go, tuple(full), e.m, 'stone', ' '.join(e.faces), tag=e.tag)
        q.line, q.skin = e.line, e.skin
        if bar:
            q.side = e.side
        if k:
            up = go / rest[1] * (hi - lo)
            q.skin = (a, b, lo + up, hi + up, flip, *rest)
        else:
            f, g = at / size, (at + n) / size
            f, g = (1 - g, 1 - f) if flip else (f, g)
            q.skin = (a + f * (b - a), a + g * (b - a), lo, hi, flip, *rest)
        out.append(q)
    return out


def one_big(job):
    """A big tree (big.py): plates round it, solid wood inside, and what blocks the way between the two."""
    kind, log, bark, name, first = job
    lines, crown, own = big.SHAPES[name]()
    laby = name.startswith('laby_')                                 # stands on a floor: nothing under it, nothing that holds water
    bark = own if laby else bark
    els, runs = big.plates(lines, curve, [] if laby else crown, **({'even': True, 'thin': 9, 'least': 8, 'twist': 0.011} if laby else {}))
    if laby:
        els = grounded(els)
    els = still(els, name)
    place = floor if laby else hung
    out = {}
    for e in els:
        c = place(e)
        o = out.setdefault(c, [[], np.full(3, 16.), np.zeros(3)])
        lo, hi = reach(e)
        base = np.array(c) * 16.
        o[1], o[2] = np.minimum(o[1], np.clip(lo - base, 0, 16)), np.maximum(o[2], np.clip(hi - base, 0, 16))
    if name in big.BARK:                                            # other plates to look at, on the same cells
        els, skins = big.plates(big.BARK[name](lines, curve), curve, crown, True)
        els = still(els, name)
        cells, todo, els = [], els[::-1], []
        while todo:                                                 # what no cell can hold is cut in two
            e = todo.pop()
            c = home(e, out)
            if c is None and 2 * max(e.h) >= 5:
                todo += halves(e)
            elif c is None:                                         # a scrap inside another limb or a block under the ground is not missed
                if big.inside(e.c[None], skins, e.line)[0] > -2 and e.c[1] > -16:
                    raise SystemExit(f'{kind} {name}: a plate finds no cell')
            else:
                els.append(e)
                cells.append(c)
    else:
        cells = [place(e) for e in els]
    t = Big(f'{kind}_{first}', els)
    t.bark = bark
    t.bake()
    dressed(t, bark, first)
    for n, (e, c) in enumerate(zip(t.els, cells)):
        j = e.json(c)
        if not fits(j):
            raise SystemExit(f'{kind} {name}: element {n} does not fit its cell')
        j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
        out[c][0].append(j)
    pts = np.concatenate(runs)
    lo, hi = np.floor((pts[:, :3] - pts[:, 3:]).min(0) / 16).astype(int), np.ceil((pts[:, :3] + pts[:, 3:]).max(0) / 16).astype(int)
    lo[1] = 0 if laby else max(lo[1], -4)
    grid = np.stack(np.meshgrid(*[np.arange(a, b) for a, b in zip(lo, hi)], indexing='ij'), -1).reshape(-1, 3)
    far = np.concatenate([big.inside(q * 16. + 8, runs) for q in np.array_split(grid, max(1, len(grid) // 2000))])
    deep = {tuple(map(int, c)): float(d) for c, d in zip(grid, far)}
    core = sorted(c for c, d in deep.items() if d < -14.5 and c not in out)
    fill = sorted(c for c, d in deep.items() if -14.5 <= d < -1 and c not in out)
    if laby:                                                        # hollow: nobody ever cuts one open
        core, fill = [], sorted(core + fill)
    if name in big.BARK:                                            # the solid wood must not look out of the other bark
        ends = np.array([[(x + a, y + b, z + c) for a in (0, 1) for b in (0, 1) for c in (0, 1)] for x, y, z in core if y >= 0]).reshape(-1, 3) * 16.
        out_ = big.inside(ends, skins).max()
        print(f'{kind} {name}: solid wood ends {-out_:.1f} px under the bark, {sum(not o[0] for o in out.values())} cells without bark')
        if out_ > -0.5:
            raise SystemExit(f'{kind} {name}: solid wood shows')
    files = {f'textures/block/tree/{t.name}.png': t.rgba}
    maps = {'0': f'mcslime:block/tree/{t.name}', 'particle': f'mcslime:block/{log}'}
    cells = []
    for i, (c, (js, a, b)) in enumerate(sorted(out.items(), key=lambda q: (q[0][1], q[0]))):
        files[f'models/block/tree/{kind}/{first}_{i}.json'] = {'ambientocclusion': False, 'textures': maps, 'elements': js} if js else {'textures': {'particle': maps['particle']}}
        a, b = np.floor(a).astype(int), np.ceil(b).astype(int)
        if deep.get(c, 9) < 0:
            a, b = np.zeros(3, int), np.full(3, 16)
        for k in range(3):
            if b[k] - a[k] < 4:
                a[k] = min(a[k], 12)
                b[k] = a[k] + 4
        cells.append([*c, 16, *a.tolist(), *b.tolist()])
    files[f'models/block/tree/{kind}/{first}_{len(cells)}.json'] = {'textures': {'particle': f'mcslime:block/{log}'}}
    wet = [i for i, c in enumerate(cells) if c[1] < 0]             # under the ground's level it may stand in water: those have a twin that holds water
    cells.append([0, -99, 0, 16, 0, 0, 0, 16, 16, 16])              # nothing to see, but it stands in the way (fill)
    cells += [[0, -98, 0, *cells[i][3:]] for i in wet]
    top = lines[0][-1]
    tip = [round(top[0] + .5, 2), round(top[1], 2), round(top[2] + .5, 2)]
    return kind, name, files, cells, [], tip, (*t.counts(), t.tw, t.th), core, fill, [[round(float(v), 1) for v in c] for c in crown], wet


def one(job):
    """One shape in one wood: (its files, its cells [x, y, z, log or not, box], numbers to print)."""
    kind, log, off, name, first = job
    if name in big.SHAPES:
        return one_big(job)
    fronds = kind.endswith('palm_tree')
    d = json.loads((HERE / 'trees.json').read_text(encoding='utf-8'))[name]
    leaves = {tuple(c) for c in d['leaves'] if c[1] >= (2 if name.startswith('cypress') else 1)}
    els = []
    for i, p in enumerate([] if fronds else d['lines']):
        long = sum(math.dist(a[:3], b[:3]) for a, b in zip(p, p[1:]))
        if i and long < (14 if min(q[1] for q in p) < 24 else 32):
            continue                                                # a twig: the leaves hide it, and every bar costs four to six faces
        for e in tube(p, i == 0):
            e.line = i
            els.append(e)
    if fronds:
        els = palm(d, first)
    els = [e for e in els if reach(e)[1][1] > 0.5]                  # what is under the ground is not there
    held = {}                                                       # bars that hang on another cell than the one their middle is in
    spot = lambda p: (lambda c: (c[0], max(0, c[1]), c[2]))(tuple(int(v) for v in np.floor(p / 16)))
    cell = lambda e: held.get(id(e)) or spot(e.c)
    todo = set(leaves)                                              # sprigs of a few leaves that touch nothing are not there
    while todo:
        piece, new = set(), {todo.pop()}
        while new:
            piece |= new
            new = {(x + a, y + b, z + c) for x, y, z in new for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))} & todo
            todo -= new
        if len(piece) < 4:
            leaves -= piece
    around = lambda c: [(c[0] + x, c[1] + y, c[2] + z) for x, y, z in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))]
    wood = {cell(e) for e in els}
    thick = {c for c in wood if any(cell(e) == c and e.tag != '4' for e in els)}
    # inside the crown the leaf stays: where nothing would show, and where thin wood would leave a hole in its outside
    gone = {c for c in wood & leaves if c not in thick or not all(n in leaves or n in wood for n in around(c)) or all(n in leaves for n in around(c))}
    for e in [e for e in els if cell(e) in gone]:                   # a bar that goes on into the leaves belongs to the wood under or over them
        for end in (-1, 1):
            c = spot(e.c + end * e.m[:, 1] * (e.h[1] - 1.5))
            if c in wood - gone and all(-16 <= v <= 32 for v in (*(e.c - e.h - 16. * np.array(c)), *(e.c + e.h - 16. * np.array(c)))):
                held[id(e)] = c
                break
    els = [e for e in els if cell(e) not in gone]
    for turn in range(40):                                          # faces that would flicker: one of the two a little thinner
        bad = flicker(els)
        if not bad:
            break
        for b in {max(b[0], b[2]) for b in bad}:
            els[b].h = np.maximum(els[b].h - np.array([.1, .07, .1]), 0)
    if bad:
        raise SystemExit(f'{kind} {name}: {len(bad)} faces flicker')
    t = Tree(f'{kind}_{first}', els)
    t.bake()
    dressed(t, off, first)
    out = {}
    for n, e in enumerate(t.els):
        c = cell(e)
        j = e.json(c)
        if min(j['from'] + j['to']) < -16 or max(j['from'] + j['to']) > 32:
            raise SystemExit(f'{kind} {name}: element {n} does not fit its cell: {j["from"]} {j["to"]}')
        j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
        lo, hi = reach(e)
        o = out.setdefault(c, [[], 1, np.full(3, 16.), np.zeros(3)])
        o[0].append(j)
        o[1] = max(o[1], int(e.tag))
        base = np.array(c) * 16.
        o[2], o[3] = np.minimum(o[2], np.clip(lo - base, 0, 16)), np.maximum(o[3], np.clip(hi - base, 0, 16))
    files = {f'textures/block/tree/{t.name}.png': t.rgba}
    maps = {'0': f'mcslime:block/tree/{t.name}', 'particle': f'mcslime:block/{log}'}
    cells = []
    for i, (c, (js, wide, lo, hi)) in enumerate(sorted(out.items(), key=lambda q: (q[0][1], q[0]))):
        files[f'models/block/tree/{kind}/{first}_{i}.json'] = {'ambientocclusion': False, **({'render_type': 'minecraft:cutout'} if fronds else {}), 'textures': maps, 'elements': js}
        lo, hi = np.floor(lo).astype(int), np.ceil(hi).astype(int)
        for a in range(3):                                          # never thinner than a fence post
            if hi[a] - lo[a] < 4:
                lo[a] = min(lo[a], 12)
                hi[a] = lo[a] + 4
        cells.append([*c, wide, *lo.tolist(), *hi.tolist()])
    held_up = {tuple(c[:3]) for c in cells}
    leaves = joined(leaves - held_up, held_up, around)
    # a leaf shut in by leaves on all sides is not seen, but where leaves do not hide their neighbours' faces it costs six: left out
    # (one at a time, unless that would cut a piece of the crown loose)
    inner = [] if kind in SOLID or name.startswith('round') else [c for c in sorted(leaves) if all(n in leaves for n in around(c))]
    keep = set(leaves)
    for c in inner:
        if joined(keep - {c}, held_up, around) == keep - {c}:
            keep.remove(c)
    keep = sorted(keep)
    top = max((q for p in d['lines'][:1] for q in p), key=lambda q: q[1])
    return kind, name, files, cells, keep, [round(top[0] / 16 + .5, 2), round(top[1] / 16, 2), round(top[2] / 16 + .5, 2)], (*t.counts(), t.tw, t.th), [], [], [], []


def logs():
    """The log blocks' own pictures, in the same strokes; what they replace is kept in .texture_backups."""
    at = ROOT / 'src/main/resources/assets/mcslime/textures/block'
    for log, bark, names in KINDS.values():
        if names[0] in big.SHAPES:
            continue                                                # the umbrella tree's
        for p in sorted(at.glob(f'{log}*.png')):
            v = re.search(r'_v(\d+)$', p.stem)
            pic = (paint.top if '_top' in p.stem else paint.tile)(bark, int(v[1]) if v else 0)
            if Image.open(p).size != (16, 16):
                raise SystemExit(f'{p.name} is not 16 x 16')
            if not np.array_equal(np.asarray(Image.open(p).convert('RGB')), pic):
                if '--check' in sys.argv:
                    print('not as painted:', p.name)
                else:
                    Image.fromarray(pic).save(p)


def java(kinds):
    q = lambda rows: '"' + ';'.join(' '.join(map(str, r)) for r in rows) + '"'
    body = ',\n'.join(f'        {{"{n}", {q(cells)},\n                {q(leaves)}, "{" ".join(map(str, tip))}"' + (f',\n                {q(core)},\n                {q(fill)},\n                {q(crown)}, {q([wet])}' if crown else '') + '}'
                     for k in kinds.values() for n, cells, leaves, tip, core, fill, crown, wet in k)
    return f'''package com.pryuan.mcslime.world.terrain;

/**
 * The outdoor trees' shapes, written by docs/art_spec_v7/overworld_trees/build_trees.py with their models: change them there.
 * Each row: "block/shape", its wood (x y z, width in px, box from and to in px), its leaves (x y z), where its trunk ends.
 * The big ones also have: the solid wood inside (x y z), what is only in the way (x y z), the crown (x y z, half sizes, in blocks from the
 * foot's middle), and which pieces of wood have a twin that holds water; the twins are the last pieces, before them the one that is in the way.
 */
final class TreeShapesData {{
    static final String[][] ROWS = {{
{body}
    }};

    private TreeShapesData() {{}}
}}
'''


if __name__ == '__main__':
    only = [a for a in sys.argv[1:] if not a.startswith('-')]
    jobs = [(k, log, off, n, i) for k, (log, off, ns) in KINDS.items() for i, n in enumerate(ns) if not only or n in only]
    files, kinds = {}, {}
    with ProcessPoolExecutor(7) as ex:
        for kind, name, fs, cells, leaves, tip, num, core, fill, crown, wet in ex.map(one, jobs):
            files |= fs
            kinds.setdefault(kind, []).append((f'{kind}/{name}', cells, leaves, tip, core, fill, crown, wet))
            print(f'{kind} {name}: {num[0]} elements, {num[1]} faces, {num[2]}x{num[3]}, {len(cells)} wood, {len(leaves)} leaves')
    if not only:
        logs()
    for kind, rows in kinds.items():
        variants, part = {}, 0
        for i, (_, cells, *_, wet) in enumerate(rows):
            for j in [*range(len(cells) - len(wet)), *wet]:
                for face, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)) if kind != ONE_WAY else (('', 0),):
                    variants[(f'facing={face},' if face else '') + f'part={part}'] = {'model': f'mcslime:block/tree/{kind}/{i}_{j}', **({'y': y} if y else {})}
                part += 1
        files[f'blockstates/{kind}.json'] = {'variants': dict(sorted(variants.items()))}
        drop = DROPS.get(kind, KINDS[kind][0])
        files[f'../../data/mcslime/loot_table/blocks/{kind}.json'] = {**json.loads((ROOT / f'src/main/resources/data/mcslime/loot_table/blocks/{drop}.json').read_text(encoding='utf-8')), 'random_sequence': f'mcslime:blocks/{kind}'}
        print(kind, part, 'parts')
    if only:
        sys.exit(0)
    files = tight.tighten(files)                                    # one sheet for each kind of tree, without the unused half
    known = {p.as_posix() for d in ('models', 'textures') for p in (ROOT / f'src/main/resources/assets/mcslime/{d}/block/tree').rglob('*.*')}
    extra = [p for p in known if p.split('assets/mcslime/')[1] not in files]
    want = java(kinds).replace('\n', '\r\n').encode('utf-8')
    same = JAVA.exists() and JAVA.read_bytes() == want
    if '--check' not in sys.argv:
        for p in extra:
            Path(p).unlink()
        if not same:
            JAVA.write_bytes(want)
    elif extra:
        print('left over:', extra[:5])
    sys.exit(1 if (save(files) or extra or not same) and '--check' in sys.argv else 0)
