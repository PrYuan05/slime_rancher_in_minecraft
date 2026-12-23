"""Unstable things (SR2: food and plorts during a Prisma Disruption). One look per class, as in SR2: fruit, veggie, meat, plort
(PrismaDisruptionManager.Look). The user OKed the looks on 2026-12-23 (sheet 50).

    python -I -X utf8 docs/art_spec_v7/unstable/build_unstable.py            writes the files
    python -I -X utf8 docs/art_spec_v7/unstable/build_unstable.py --check    writes nothing, says which are not up to date

Step 0 (minecraft-texture-crafter):
1. What: food or a plort that has gone unstable; it glows and bursts after a while. Grey Labyrinth, at a Prisma Disruption.
2. Look: glowing jelly. Blue-violet above, pale azure below, as if lit from inside; edges nearly white; a little pink on the
   lower edges. Soft clusters, wide rather than high, no single pixels.
3. References (only looked at): SR2's icons (icon*Unstable), its models (*Unstable), the user's recording of 2026-12-20
   (hens on the ground: backs #926ee3..#ab8cf6, bellies #b3d3fb..#d4f0fd). All pictures here are drawn by this script.
4. Anchor: the mod's own food (32 texels a block, boxes) and plorts (one cube, 16 texels a block).

Files: textures/item/unstable_*.png (16x16 slot icons, every pixel set by hand below), textures/item/unstable3d/*.png,
models/item/unstable_*(_3d).json, items/unstable_*.json, textures/entity/chicken/unstable_hen.png (the living hen, in the
layout of SRChickenRenderer.SRRoundHenModel; the meat item is the same hen at half size and has the same picture).
They glow: light_emission 15 for the light, item type mcslime:evenly_lit (EvenlyLitItemModel) so that no side is shaded.
Elements/faces: fruit 17/74, veggie 15/46, meat 17/74, plort 1/6.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / 'src/main/resources/assets/mcslime'
sys.path[:0] = [str(ROOT / 'tools'), str(ROOT / 'docs/art_spec_v7')]
import ssbrush_baker as sb        # noqa: E402
from hand_painted import locked   # noqa: E402

GLOW = 15                                       # light_emission: as bright by night as by day, like the living hen
hx = lambda h: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
# 0 deepest .. 7 nearly white; p pink, q violet
INK = {'0': '#3b3cc0', '1': '#4f59e8', '2': '#6376f9', '3': '#7595ff', '4': '#89baff', '5': '#a1ddff', '6': '#c6f5ff', '7': '#f0feff',
       'a': '#5aaeff', 'b': '#3f8cf4', 'p': '#f3a0f2', 'q': '#a684f6', 'e': '#26266e'}
INK = {k: hx(v) for k, v in INK.items()}
RAMP = [INK[str(i)] for i in range(8)]


def lump(P, cell, seed, share):
    """-1, 0 or 1 in clusters of cell px, that run on from face to face"""
    q = np.floor((P + np.array([0.31, 0.17, 0.43]) * (seed % 7)) / np.array(cell)).astype(np.int64)
    v = (q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791) ^ (seed * 2654435761)
    r = ((v >> 5) & 0xFFFF) / 65535.0
    return np.where(r < share, 1, 0) - np.where(r > 1 - share, 1, 0)


class El:
    def __init__(self, a, b, tag, faces='north south east west up down', rot=None, table=None, like=None):
        self.a, self.b, self.tag, self.faces, self.rot, self.table, self.like = a, b, tag, faces.split(), rot, table, like

    def json(self):
        j = {'from': list(self.a), 'to': list(self.b)}
        if self.rot:
            j['rotation'] = self.rot
        j['faces'] = {f: {} for f in self.faces}
        return j


def turn(o, x=0, y=0, z=0):
    r = {'origin': list(o)}
    n = [(k, v) for k, v in (('x', x), ('y', y), ('z', z)) if v]
    return {**r, 'axis': n[0][0], 'angle': n[0][1]} if len(n) == 1 else {**r, 'x': x, 'y': y, 'z': z}


FOOD = {'thirdperson_righthand': ([15, 45, 0], [0, 3, 1], .5), 'thirdperson_lefthand': ([15, 45, 0], [0, 3, 1], .5),
        'firstperson_righthand': ([0, 45, 0], [1.5, 4, 0], .55), 'firstperson_lefthand': ([0, 45, 0], [1.5, 4, 0], .55),
        'ground': ([0, 20, 0], [0, 2.2, 0], .68), 'gui': ([30, -135, 0], [0, 1.5, 0], .85), 'head': (None, [0, 14.5, 0], .95), 'fixed': (None, [0, 2, 0], .85)}


def display():
    return {k: {**({'rotation': r} if r else {}), 'translation': t, 'scale': [s] * 3} for k, (r, t, s) in FOOD.items()}


def bake(name, els, paint):
    """els -> texture and model, every face its own place in the picture, 32 texels a block"""
    cubes = sb.parse_mc_model({'elements': [e.json() for e in els]})
    gone = set(sb.cull_hidden_faces(cubes))
    first = {}                                                  # elements with the same `like` share one place in the picture
    for c in cubes:
        k = els[c.idx].like
        c.faces = [f for f in c.faces if (c.idx, f) not in gone] if k is None or first.setdefault(k, c.idx) == c.idx else []
    for least in (32, 64):
        try:
            rects, tw, th = sb.pack_unique_uvs(cubes, 2.0, 1, least)
            break
        except RuntimeError:
            continue
    cv = sb.ScreenSpaceCanvas(cubes, rects, tw, th)
    lv = np.zeros((th, tw), int)
    ch = np.full((th, tw), '', object)
    paint(cv, els, lv, ch)
    a = np.zeros((th, tw, 4), np.uint8)
    pal = np.array(RAMP)
    a[..., :3] = pal[np.clip(lv, 0, 7)]
    a[..., 3] = 255
    for k, c in INK.items():
        a[ch == k, :3] = c
    a[ch == '.', 3] = 0
    a[~cv.mask, 3] = 0
    # frame: goes on with each face's edge, so that far mipmaps do not mix in nothing
    for r in rects:
        at = np.s_[max(r.py - 1, 0):r.py + r.ph + 1, max(r.px - 1, 0):r.px + r.pw + 1]
        ys = r.py + np.clip(np.arange(max(r.py - 1, 0), min(r.py + r.ph + 1, th)) - r.py, 0, r.ph - 1)
        xs = r.px + np.clip(np.arange(max(r.px - 1, 0), min(r.px + r.pw + 1, tw)) - r.px, 0, r.pw - 1)
        a[at] = a[np.ix_(ys, xs)]
    uv = {(r.cube.idx, r.face): [round(v, 4) for v in (r.px / tw * 16, r.py / th * 16, (r.px + r.pw) / tw * 16, (r.py + r.ph) / th * 16)] for r in rects}
    out = []
    for i, e in enumerate(els):
        j = e.json()
        j['light_emission'] = GLOW
        k = first.get(e.like, i)
        aside = e.tag == 'bump' and front(e) in ('east', 'west') and front(els[k]) in ('north', 'south')     # its lid and floor lie the other way
        j['faces'] = {f: {'uv': uv[(k, face_like(els[k], e, f))], **({'rotation': 90} if aside and f in ('up', 'down') else {}), 'texture': '#0'}
                      for f in e.faces if (k, face_like(els[k], e, f)) in uv}
        out.append(j)
    m = {'parent': 'minecraft:block/block', 'textures': {'0': f'mcslime:item/unstable3d/{name}', 'particle': f'mcslime:item/{name}'}, 'elements': out, 'display': display()}
    return m, Image.fromarray(a), sum(len(e['faces']) for e in out)


SIDES = ['north', 'east', 'south', 'west']


def opposite(f):
    return {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east', 'up': 'down', 'down': 'up'}[f]


def front(bump):
    """the side a bump sits on: it has no face to the body"""
    return next(d for d in SIDES if opposite(d) not in bump.faces)


def face_like(first, e, f):
    """which face of the first one a face of a like one looks like: a bump on another side of the fruit is the first one turned"""
    if e.tag != 'bump' or f not in SIDES:
        return f
    return SIDES[(SIDES.index(f) - SIDES.index(front(e)) + SIDES.index(front(first))) % 4]


def by_table(cv, els, ch):
    """faces drawn letter by letter: table = {face: rows} or rows for every face of the element"""
    for r in cv.rects:
        t = els[r.cube.idx].table
        t = t.get(r.face) if isinstance(t, dict) else t
        if t is None:
            continue
        assert len(t) == r.ph and all(len(q) == r.pw for q in t), (els[r.cube.idx].tag, r.face, (r.pw, r.ph), [len(q) for q in t], len(t))
        ch[r.py:r.py + r.ph, r.px:r.px + r.pw] = np.array([list(q) for q in t], object)


# ------------------------------------------------------------------------------------------------ fruit
# from the stem to the tip
LEAF = ['..222..', '..222..', '.62226.', '.62126.', '6211126', '6211126', '621112p', '.6212p.', '..62p..', '...p...']
under = lambda t: [r.translate(str.maketrans('012', '233')) for r in t]


def fruit():
    lo, hi = 4.5, 11.5
    ring = 'north south east west '
    els = [El((lo, 1, lo), (hi, 6, hi), 'body'), El((5, 6, 5), (11, 7.5, 11), 'body', ring + 'up'), El((6, 7.5, 6), (10, 8.5, 10), 'body', ring + 'up'), El((5.5, 0, 5.5), (10.5, 1, 10.5), 'body', ring + 'down'),
           El((lo - .5, 2, 5.5), (lo, 5.5, 10.5), 'body', 'north south west up down'), El((hi, 2, 5.5), (hi + .5, 5.5, 10.5), 'body', 'north south east up down'),
           El((5.5, 2, lo - .5), (10.5, 5.5, lo), 'body', 'north east west up down'), El((5.5, 2, hi), (10.5, 5.5, hi + .5), 'body', 'south east west up down')]
    # bumps: (face, along, height); 2 px wide, half a px out; and flat spots of 2 x 2 texels
    bumps = [('south', 7, 4), ('east', 9, 3.5), ('north', 9, 4), ('west', 7, 3.5)]
    spots = [('south', 9.75, 4.75), ('east', 6.25, 4.75), ('north', 6.25, 2.75), ('west', 9.75, 4.25), ('south', 10.75, 2.25), ('west', 5.25, 2.25)]
    for f, u, v in bumps:
        s = {'south': ((u - 1, v - 1, hi + .5), (u + 1, v + 1, hi + 1)), 'north': ((u - 1, v - 1, lo - 1), (u + 1, v + 1, lo - .5)),
             'east': ((hi + .5, v - 1, u - 1), (hi + 1, v + 1, u + 1)), 'west': ((lo - 1, v - 1, u - 1), (lo - .5, v + 1, u + 1))}[f]
        els.append(El(*s, 'bump', ' '.join(q for q in ('north', 'south', 'east', 'west', 'up', 'down') if q != opposite(f)), like='bump'))
    for y in (0, 90, 180, 270):
        els.append(El((6.25, 9.4, 3), (9.75, 9.4, 8), 'leaf', 'up down', turn((8, 9.4, 8), x=-24, y=y + 45), {'up': LEAF[::-1], 'down': under(LEAF)}, 'leaf'))
    els.append(El((7.25, 8.5, 7.25), (8.75, 11.5, 8.75), 'stem', ring + 'up', turn((8, 8.5, 8), z=-22.5)))

    def paint(cv, els, lv, ch):
        P, N = cv.pos, cv.nrm
        tag = np.array([e.tag for e in els] + [''], object)[cv.owner]
        lv[:] = np.clip(np.round(5.3 - 3.7 * P[..., 1] / 8.5).astype(int), 1, 5) + lump(P, (2.5, 1, 2.5), 3, .08)
        lv[N[..., 1] < -.9] = 6
        u = lambda f: P[..., 0] if f in ('north', 'south') else P[..., 2]
        on = lambda f: N @ np.array(sb.FACE_NORMALS[f], float) > .9
        for f, a, v in bumps:
            du, dv = np.abs(u(f) - a), P[..., 1] - v
            m = (tag == 'body') & on(f) & (np.maximum(du, np.abs(dv)) < 1.5) & ~((du > 1) & (np.abs(dv) > 1))
            ch[m] = '6'
            ch[m & (dv < -1)] = 'p'
        for f, a, v in spots:
            ch[(tag == 'body') & on(f) & (np.abs(u(f) - a) + np.abs(P[..., 1] - v) < .6)] = '6'
        m = tag == 'bump'
        ch[m] = '2'
        for f, a, v in bumps:
            q = m & on(f)
            ch[q] = '1'
            ch[q & (P[..., 1] > v + .5)] = '2'
        ch[m & (N[..., 1] > .9)] = '4'
        m = tag == 'stem'
        lv[m] = np.where(P[..., 1] > 10.4, 1, 4)[m]
        ch[m & (N[..., 1] > .9)] = '0'
        by_table(cv, els, ch)
    return bake('unstable_fruit', els, paint)


# ------------------------------------------------------------------------------------------------ veggie
# from the tip to the foot
BLADE = ['..6..', '.616.', '.616.', '61116', '61116', '6112p', '.62p.', '..5..']
STALK = ['65', '54', '54', '43', '43']


def veggie():
    seg = [(.75, 0, 1), (1.5, 1, 2.5), (2.25, 2.5, 5), (2.75, 5, 7.5), (2.0, 7.5, 8.5)]
    els = [El((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), 'seg') for r, y0, y1 in seg]
    for k in range(5):
        yaw, a, b = 72 * k + 14, (36, 24, 40, 28, 34)[k], (100, 122, 96, 126, 110)[k]
        s, c = math.sin(math.radians(yaw)), math.cos(math.radians(yaw))
        els.append(El((7.5, 8.3, 8), (8.5, 10.8, 8), 'blade', 'north south', turn((8, 8.3, 8), x=a, y=yaw), STALK, 'stalk'))
        r, y = 2.45 * math.sin(math.radians(a)), 8.3 + 2.45 * math.cos(math.radians(a))
        o = [round(v, 3) for v in (8 + r * s, y, 8 + r * c)]
        els.append(El((o[0] - 1.25, o[1], o[2]), (o[0] + 1.25, o[1] + 4, o[2]), 'blade', 'north south', turn(o, x=b, y=yaw), {'north': [q[::-1] for q in BLADE], 'south': under(BLADE)}, 'blade'))

    def paint(cv, els, lv, ch):
        P, N = cv.pos, cv.nrm
        row, col, fh, fw = cv.face_rc()
        tag = np.array([e.tag for e in els] + [''], object)[cv.owner]
        lv[:] = np.clip(np.round(5.4 - 3.9 * P[..., 1] / 8.5).astype(int), 1, 5) + lump(P, (2.5, 1, 2.5), 11, .08)
        side = (tag == 'seg') & (np.abs(N[..., 1]) < .5)
        ch[side & (row == 0) & (P[..., 1] < 8) & (P[..., 1] > 1)] = '6'      # the bright grooves between the segments
        m = side & (row == 0) & (P[..., 1] < 8) & (P[..., 1] > 1)
        ch[m & ((col + cv.owner * 2) % 7 < 2)] = '7'
        lv[(tag == 'seg') & (N[..., 1] > .9)] = 3
        lv[(tag == 'seg') & (N[..., 1] < -.9)] = 5
        by_table(cv, els, ch)
    return bake('unstable_veggie', els, paint)


# ------------------------------------------------------------------------------------------------ plort: the mod's cube, 16 texels a block
P_SIDE = ['76666665', '6554433p', '6544332p', '6543322p', '5443222p', '5432223p', '5322234p', 'qpppppp5']
P_SIDE2 = ['66666667', '54433556', '54332456', '43322346', '43222345', '42223445', '32234455', 'qpppppq5']
P_TOP = ['76666666', '65554436', '65544326', '65443226', '64432226', '64322236', '6322234p', '666666pp']
P_BOTTOM = ['65555556', '54444445', '54555545', '54566545', '54566545', '54555545', '54444445', '6555555p']


def plort():
    a = np.zeros((16, 16, 4), np.uint8)
    for (x, y), t in {(0, 0): P_SIDE, (8, 0): P_TOP, (0, 8): P_SIDE2, (8, 8): P_BOTTOM}.items():
        for j, r in enumerate(t):
            assert len(r) == 8 and len(t) == 8, r
            for i, k in enumerate(r):
                a[y + j, x + i] = (*INK[k], 255)
    base = json.loads((ASSETS / 'models/item/pink_plort_3d.json').read_text(encoding='utf-8'))
    m = {'parent': base['parent'], 'textures': {'plort': 'mcslime:item/unstable3d/unstable_plort', 'particle': 'mcslime:item/unstable_plort'},
         'elements': [{**base['elements'][0], 'light_emission': GLOW}], 'display': base['display']}
    return m, Image.fromarray(a), 6


# ------------------------------------------------------------------------------------------------ meat: the round hen (SRChickenRenderer.SRRoundHenModel)
# (texture place, from, size), y down, floor at 24, front to -z
HEN = {'ball': ((0, 0), (-4, 13, -5), (8, 7, 10)), 'wide': ((0, 17), (-5, 14, -4), (10, 5, 8)), 'long': ((0, 30), (-3, 14, -6), (6, 5, 12)), 'top': ((0, 47), (-3, 12, -4), (6, 1, 8)), 'under': ((28, 47), (-3, 20, -4), (6, 1, 8)),
       'head': ((36, 0), (-4.5, 10, -7), (9, 5, 5)), 'beak': ((54, 11), (-1, 12, -9), (2, 2, 2)), 'wattle': ((48, 11), (0, 14, -9), (0, 4, 3)), 'comb': ((36, 11), (0, 5, -8), (0, 6, 6)),
       'tail': ((36, 24), (0, 6, 3.5), (0, 8, 7)), 'fan': ((50, 36), (-3.5, 6, 6.5), (7, 6, 0)), 'wing_l': ((50, 24), (5.5, 14, -3), (0, 5, 7)), 'wing_r': ((50, 24), (-5.5, 14, -3), (0, 5, 7)),
       'leg_l': ((48, 19), (1, 21, 0), (1, 3, 1)), 'leg_r': ((48, 19), (-2, 21, 0), (1, 3, 1)), 'foot_l': ((54, 15), (.5, 23, -2), (2, 1, 3)), 'foot_r': ((54, 15), (-2.5, 23, -2), (2, 1, 3))}
COMB = ['.6aa..', '6aaab.', '6aaaab', 'aaaabb', '.aabb.', '..bb..']         # beak side on the left
WATTLE = ['aab', 'aab', 'ab.', '.b.']
TAIL = ['....66.', '...6326', '..6321.', '.632126', '.62126.', '3221126', '221126.', '22112..']
FAN = ['..666..', '.63236.', '6321236', '6221226', '.22122.', '.22122.']
WING = ['.33322.', '3221116', '2211116', '.32116p', '..66pp.']                 # head side on the left


def box(place, size):
    """the faces of a box in the 64x64 picture: (x, y, w, h)"""
    (u, v), (w, h, d) = place, size
    return {'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}


def hen_picture():
    lv = np.full((64, 64), -1)
    ch = np.full((64, 64), '', object)
    for n, (place, (x0, y0, z0), (w, h, d)) in HEN.items():
        for f, (x, y, fw, fh) in box(place, (w, h, d)).items():
            for j in range(fh):
                for i in range(fw):
                    # where this texel lies on the hen
                    p = {'up': (x0 + i + .5, y0, z0 + d - j - .5), 'down': (x0 + i + .5, y0 + h, z0 + d - j - .5), 'right': (x0, y0 + j + .5, z0 + d - i - .5),
                         'front': (x0 + i + .5, y0 + j + .5, z0), 'left': (x0 + w, y0 + j + .5, z0 + i + .5), 'back': (x0 + w - i - .5, y0 + j + .5, z0 + d)}[f]
                    P = np.array([abs(p[0]) if n in ('ball', 'wide', 'long', 'top', 'under') else p[0], p[1], p[2]])
                    t = (p[1] - 12) / 9.0                      # 0 on the back, 1 at the belly
                    k = 1.2 + 4.9 * np.clip(t, 0, 1) ** .9
                    if f == 'up':
                        k = 1.0
                    if f == 'down':
                        k = 6
                    e = int(lump(P, (2, 1, 2), 5, .16))
                    if f == 'up' and n in ('ball', 'top', 'wide', 'long') and (int(np.floor(p[2])) + int(np.floor(abs(p[0]))) % 2) % 3 == 0 and int(np.floor(abs(p[0]))) % 2 == 0:
                        e = 1                                    # rows of feathers on the back
                    lv[y + j, x + i] = int(round(np.clip(k + e, 1, 6)))

    def put(at, rows, flip=False):
        for j, r in enumerate(rows):
            for i, c in enumerate(r[::-1] if flip else r):
                ch[at[1] + j, at[0] + i] = c

    # flat pieces: right side seen first, left side mirrored
    for n, rows in (('comb', COMB), ('wattle', WATTLE), ('tail', None), ('wing_l', WING)):
        b = box(HEN[n][0], HEN[n][2])
        if n == 'tail':
            put(b['left'][:2], [r[::-1] for r in TAIL], True)
            put(b['right'][:2], TAIL, True)
        else:
            put(b['left'][:2], rows)
            put(b['right'][:2], rows, True)
    b = box(HEN['fan'][0], HEN['fan'][2])
    put(b['front'][:2], FAN)
    put(b['back'][:2], FAN)
    # face: the eyes go round the corner, two texels on the front, two on the side, with a bright ring
    h = box(HEN['head'][0], HEN['head'][2])
    front = ['666...666', 'e76...67e', 'ee6...6ee', '555...555', '.........']
    for j, r in enumerate(front):
        for i, c in enumerate(r):
            if c != '.':
                ch[h['front'][1] + j, h['front'][0] + i] = c
    for f, flip in (('right', True), ('left', False)):
        for j, r in enumerate(['666..', 'ee6..', 'ee6..', '555..', '.....']):
            for i, c in enumerate(r[::-1] if flip else r):
                if c != '.':
                    ch[h[f][1] + j, h[f][0] + i] = c
    for f, (x, y, w, hh) in box(HEN['beak'][0], HEN['beak'][2]).items():
        ch[y:y + hh, x:x + w] = '2' if f == 'up' else '1'
    for n in ('leg_l', 'foot_l'):
        for f, (x, y, w, hh) in box(HEN[n][0], HEN[n][2]).items():
            for j in range(hh):
                for i in range(w):
                    ch[y + j, x + i] = '2' if (i + j) % 3 else '3'
    a = np.zeros((64, 64, 4), np.uint8)
    see = lv >= 0
    a[see, :3] = np.array(RAMP)[np.clip(lv, 0, 7)][see]
    a[see, 3] = 255
    for k, c in INK.items():
        a[ch == k] = (*c, 255)
    a[ch == '.'] = 0
    return Image.fromarray(a)


def meat():
    s, out = .5, []
    for n, (place, (x0, y0, z0), (w, h, d)) in HEN.items():
        b = box(place, (w, h, d))
        # the game turns an entity's x and y round
        a = [8 - (x0 + w) * s, (24 - y0 - h) * s, 8 + z0 * s]
        e = [8 - x0 * s, (24 - y0) * s, 8 + (z0 + d) * s]
        cut = .2 if n == 'long' else 0                          # else its lid would lie in the lid of 'wide'
        a[1] += cut
        e[1] -= cut
        sole = n.startswith('leg')                              # the leg ends on the foot
        if sole:
            a[1] += s
        faces = {}
        for f, k in (('north', 'front'), ('east', 'right'), ('west', 'left'), ('south', 'back'), ('up', 'up'), ('down', 'down')):
            x, y, fw, fh = b[k]
            if fw * fh == 0 or (n.startswith('leg') and f in ('up', 'down')):
                continue
            fh -= sole
            q = [x + fw, y + fh, x, y] if f == 'up' else [x + fw, y, x, y + fh] if f == 'down' else [x, y + cut / s, x + fw, y + fh - cut / s]
            faces[f] = {'uv': [v / 4 for v in q], 'texture': '#0'}
        out.append({'from': a, 'to': e, 'light_emission': GLOW, 'faces': faces})
    m = {'parent': 'minecraft:block/block', 'textures': {'0': 'mcslime:item/unstable3d/unstable_meat', 'particle': 'mcslime:item/unstable_meat'}, 'elements': out, 'display': display()}
    return m, hen_picture(), sum(len(e['faces']) for e in out)


# ------------------------------------------------------------------------------------------------ icons
# 16x16, every pixel set by hand; a white edge is added round them (the sticker look of all food and plort icons)
FRUIT = '''
................
....4443........
....344437.447..
.....334334437..
...5553311437...
..5543322114447.
.55322222221337.
.53355222222137.
.5354352222257..
.5353352255257..
.5335522543557..
.5333222533557..
..53332225557...
...553333357....
.....555577.....
................
'''
VEGGIE = '''
................
....54..........
....5437.557....
....54355447....
..5554337.......
.54444337.......
.53775435557....
....545325437...
...53752543227..
...57.55432257..
......543225437.
.......53254327.
........5543227.
.........533227.
..........55577.
................
'''
MEAT = '''
................
...cc...........
..cccc......557.
..cccc7...55437.
...cc555555437..
...534433333337.
..5366222222237.
.44360251115237.
..4c32251111527.
..5c33325555237.
..553333333337..
...5544444447...
....555555577...
......33.33.....
.....33.33......
................
'''
PLORT = '''
................
......5555......
....55444447....
..554444644437..
.55544444444337.
.53355444433227.
.53333554332227.
.53333335222227.
.53333335222227.
.53333335222227.
.53333335222217.
.53333335222117.
..533333522117..
....53335217....
......5577......
................
'''
ICONS = {'fruit': FRUIT, 'veggie': VEGGIE, 'meat': MEAT, 'plort': PLORT}
ICON_INK = {'0': '#161e66', '1': '#2639b4', '2': '#3450e2', '3': '#4d75f6', '4': '#77a6ff', '5': '#8ff1ff', '6': '#eefdff', '7': '#ff93e6', 'c': '#1b49ee', 'w': '#ffffff'}


def icon(name):
    t = np.array([list(r) for r in ICONS[name].strip().split('\n')], object)
    assert t.shape == (16, 16), (name, t.shape)
    a, see = np.zeros((16, 16, 4), np.uint8), np.pad(t != '.', 1)
    near = np.logical_or.reduce([np.roll(see, d, ax) for ax in (0, 1) for d in (1, -1)])[1:-1, 1:-1]
    a[near] = (*hx(ICON_INK['w']), 255)
    for k, c in ICON_INK.items():
        a[t == k] = (*hx(c), 255)
    return Image.fromarray(a)


# ------------------------------------------------------------------------------------------------ all
def text(d):
    """a json file's text; a model's elements stand one to a line"""
    if 'elements' not in d:
        return json.dumps(d, indent=2) + '\n'
    row = lambda k: ' "elements": [\n' + ',\n'.join('  ' + json.dumps(e) for e in d[k]) + '\n ]' if k == 'elements' else f' {json.dumps(k)}: {json.dumps(d[k])}'
    return '{\n' + ',\n'.join(map(row, d)) + '\n}\n'


def item(name):
    """items/unstable_*.json: the flat icon in slots, the solid thing elsewhere, as the mod's other food and plorts"""
    flat, solid = {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}, {'type': 'mcslime:evenly_lit', 'model': f'mcslime:item/{name}_3d'}
    plort = name.endswith('plort')
    if plort:                                   # with the light edge all plorts have
        edge = {'type': 'mcslime:plort_outline', 'color': int('c8f5ff', 16)}
        solid = {'type': 'minecraft:composite', 'models': [solid, {'type': 'minecraft:special', 'base': solid['model'], 'model': edge}]}
    where = {'when': ['gui', 'on_shelf' if plort else 'fixed'], 'model': flat}
    return {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [where], 'fallback': solid}}


def main():
    files = {}
    for kind, f in (('fruit', fruit), ('veggie', veggie), ('meat', meat), ('plort', plort)):
        name = f'unstable_{kind}'
        model, picture, faces = f()
        files.update({f'textures/item/{name}.png': icon(kind), f'textures/item/unstable3d/{name}.png': picture, f'models/item/{name}_3d.json': model, f'items/{name}.json': item(name),
                      f'models/item/{name}.json': {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'mcslime:item/{name}'}}})
        if kind == 'meat':
            files['textures/entity/chicken/unstable_hen.png'] = picture
        print(name, len(model['elements']), 'elements', faces, 'faces', picture.size)
    check, bad = '--check' in sys.argv, []
    for rel, d in files.items():
        p = ASSETS / rel
        if locked(p):
            continue
        want = text(d).replace('\n', '\r\n').encode() if isinstance(d, dict) else None
        if p.exists() and (p.read_bytes() == want if want else np.array_equal(np.array(Image.open(p).convert('RGBA')), np.array(d))):
            continue
        bad.append(rel)
        if not check:
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(want) if want else d.save(p)
    print(len(files), 'files,', len(bad), f'not up to date: {bad}' if check else 'written')
    return bool(check and bad)


if __name__ == '__main__':
    sys.exit(main())
