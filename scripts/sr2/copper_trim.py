"""SR2's bronze trims out of turned elements: the block labyrinth_copper_trim, one `part` a cell.

A trim runs along a curve in whatever direction SR2 has it: the frame of a round window in a wall that stands 22.5 degrees askew, a wave on a
round wall, the ribs of a dome. It is cut into straight pieces about a block long, each two crossed boxes (so it looks like a tube), and
every piece is drawn by the free cell nearest to it. A window's glass is laid the same way, in flat panes. Cells that draw the same share a part.

The parts are kept in copper_trim_parts.json, new ones only ever go to its end: the numbers in structures written earlier stay right.

  import copper_trim as trim
  trim.sr2(t) / trim.arc(...) / trim.bar(...)   lay a trim: its pieces wait
  trim.pane(...), trim.plate(...)               flat pieces
  cells = trim.place(G)                         {cell: block state}, the pieces shared out among cells that G leaves free
  trim.write()                                  models, block states, LabyrinthCopperTrimData.java
"""
import json
import math
import os

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime')
JAVA = os.path.join(HERE, '..', '..', 'src', 'main', 'java', 'com', 'pryuan', 'mcslime', 'block', 'LabyrinthCopperTrimData.java')
BOOK = os.path.join(HERE, 'copper_trim_parts.json')
NAME = 'labyrinth_copper_trim'
#       degrees it runs, middle of its band from the middle, half its width, its height
KINDS = {'arch01_a': (90, 24.29, .45, .945), 'arch02_a': (90, 23.98, .77, 1.605), 'arch03_a': (90, 23.48, 1.27, 2.605),
         'arch01_b': (90, 8.86, .46, .944), 'arch02_b': (90, 8.545, .775, 1.605), 'arch03_b': (90, 8.045, 1.275, 2.605),
         'ring01_a': (360, 5.76, .45, .944), 'ring02_a': (360, 5.43, .78, 1.605), 'ring03_a': (360, 4.93, 1.285, 2.605)}
BENT = {'archCurved01_a': 13.95, 'archCurved01_b': 7.07}               # a quarter circle of this radius laid on a drum of radius 9.02
BOXES = {'box01_a': (42.1, .901, .944), 'box01_b': (14.03, .901, .944), 'box02_a': (42.1, 1.544, 1.605), 'box02_b': (14.03, 1.544, 1.605)}
TONES = ('deep', 'dark', 'mid', 'light', 'hi')
FACES = {'east': (0, 1), 'west': (0, -1), 'up': (1, 1), 'down': (1, -1), 'south': (2, 1), 'north': (2, -1)}
GLASS = {'glass': 'labyrinth_dome_glass',                             # whole textures, a block of them to a block
         **{f'wall{k}': f'labyrinth_sky_smooth_shade{k}' for k in (60, 70, 80)}}   # the maze's smooth stone as the game shades it on each side
PLAIN = {'lamp': 'labyrinth_brass_flat_hi'}                              # one colour whichever way it looks
WAITING = []                                                          # (middle, axes, half sizes, material, faces to draw)


def unit(v):
    return np.asarray(v, float) / np.linalg.norm(v)


def box(mid, along, across, out, size, mat, faces=(0, 0, 1, 1, 1, 1)):
    """a box round mid, its half sizes along three directions; faces: which of its ends, sides and faces are seen (- + of each)"""
    a = unit(along)
    c = unit(out - np.dot(out, a) * a)
    b = np.cross(c, a)
    if np.dot(b, across) < 0:
        b = -b
    WAITING.append((np.asarray(mid, float), np.array([a, b, c]), np.asarray(size, float), mat, tuple(faces)))


def line(pts, across, out, wide, high, mat='copper', closed=False, ends=(True, True)):
    """a tube along pts: across, out: the two directions square to it at each point; wide, high: all of it, in blocks"""
    n = len(pts) if closed else len(pts) - 1
    at = lambda i: np.asarray(pts[i % len(pts)], float)
    for i in range(n):
        p, q = at(i), at(i + 1)
        t = q - p
        bend = 0
        for r in ((at(i + 2) - q,) if closed or i + 2 < len(pts) else ()) + ((p - at(i - 1),) if closed or i else ()):
            bend = max(bend, math.acos(np.clip(np.dot(unit(t), unit(r)), -1, 1)))
        half = np.linalg.norm(t) / 2 + wide / 2 * math.tan(bend / 2)
        a, o = np.asarray(across[i], float) + np.asarray(across[(i + 1) % len(across)], float), np.asarray(out[i], float) + np.asarray(out[(i + 1) % len(out)], float)
        shut = (int(not closed and i == 0 and ends[0]), int(not closed and i == n - 1 and ends[1]))
        deep = math.ceil(high / 2.2)                                   # a cell draws no further than the next one: a deep frame in layers
        for k in range(deep):
            m, h, first, last = (p + q) / 2 + unit(o) * high * ((k + .5) / deep - .5), high / deep / 2, int(k == 0), int(k == deep - 1)
            lap = high * .16 if deep == 1 else .12
            box(m + unit(o) * lap / 2 * (first - last), t, a, o, (half, wide / 2, h - lap / 2 * (first + last)), mat, (*shut, 1, 1, first, last))
            if min(wide, high) > .3 and (first or last):
                box(m, t, a, o, (half - .004, wide * .31, h), mat, (*shut, 1, 1, first, last))


def arc(mid, x, y, out, a0, a1, wide, high, mat='copper', step=1.0, ends=(True, True)):
    """an arc about mid from the direction x towards y (their lengths are its half axes), out: the direction its height goes"""
    x, y = np.asarray(x, float), np.asarray(y, float)
    n = max(3, round(math.radians(abs(a1 - a0)) * max(np.linalg.norm(x), np.linalg.norm(y)) / step))
    whole = abs(a1 - a0) >= 360
    if whole:
        n = max(8, n // 8 * 8)
    A = np.radians(np.linspace(a0, a1, n + 1))[:n if whole else None]
    ray = [np.cos(a) * x + np.sin(a) * y for a in A]
    line([mid + r for r in ray], ray, [np.asarray(out, float)] * len(ray), wide, high, mat, whole, ends)


def bar(p, q, out, wide, high, mat='copper', step=1.0):
    p, q = np.asarray(p, float), np.asarray(q, float)
    n = max(1, math.ceil(np.linalg.norm(q - p) / step - .2))
    side = np.cross(q - p, out)
    line([p + (q - p) * k / n for k in range(n + 1)], [side] * (n + 1), [np.asarray(out, float)] * (n + 1), wide, high, mat)


def sr2(t, wide=1.0, high=1.0):
    """one trim of <name>_trims.json; wide, high: times SR2's, for thin ones"""
    at, M = np.array(t['at']), np.array(t['m'])
    mat = 'steel' if t['steel'] else 'copper'
    X, Y, Z = M.T
    if t['kind'] in KINDS:
        deg, r, w, h = KINDS[t['kind']]
        k = (np.linalg.norm(X) + np.linalg.norm(Z)) / 2
        arc(at + Y * h / 2, X * r, Z * r, Y, 0, deg, 2 * w * k * wide, np.linalg.norm(Y) * h * high, mat)
    elif t['kind'] in BOXES:
        long, w, h = BOXES[t['kind']]
        p = at + Y * h / 2 - Z * w / 2
        bar(p, p + X * long, Y, w * np.linalg.norm(Z) * wide, h * np.linalg.norm(Y) * high, mat)
    else:
        rho, n = BENT[t['kind']], 24
        f = np.linspace(0, np.pi / 2, n + 1)
        a = rho * np.sin(f) / 9.02
        ray = np.stack([-np.cos(a), np.sin(a), 0 * a], 1)
        side = np.stack([np.sin(f) * np.sin(a), np.sin(f) * np.cos(a), -np.cos(f)], 1)
        pts = at + (ray * 9.02 + np.stack([0 * f, 0 * f, -rho * np.cos(f)], 1)) @ M.T
        long = np.linalg.norm(np.diff(pts, axis=0), axis=1).sum()
        k = np.unique(np.linspace(0, n, max(4, round(long)) + 1).round().astype(int))
        k3 = np.linalg.norm(M) / 3 ** .5
        line(pts[k], side[k] @ M.T, ray[k] @ M.T, .92 * k3 * wide, .92 * k3 * high, mat)


def ends(t):
    """the two ends of a trim's middle line"""
    at, (X, Y, Z) = np.array(t['at']), np.array(t['m']).T
    if t['kind'] in KINDS:
        _, r, _, h = KINDS[t['kind']]
        return at + Y * h / 2 + X * r, at + Y * h / 2 + Z * r
    long, w, h = BOXES[t['kind']]
    p = at + Y * h / 2 - Z * w / 2
    return p, p + X * long


def pane(mid, across, up, out, wide, high, thick=1 / 16, mat='glass'):
    """a flat piece wide x high round mid, only its two faces drawn"""
    box(mid, across, up, out, (wide / 2, high / 2, thick / 2), mat, (0, 0, 0, 0, 1, 1))


def plate(mid, across, up, out, wide, high, thick, mat='copper'):
    box(mid, across, up, out, (wide / 2, high / 2, thick / 2), mat, (1, 1, 1, 1, 1, 1))


# --- cells and parts ---

def turned(axes):
    """the box's three directions given to the model's x, y and z, those that lie nearest, and the turn (degrees about x, then y, then z)"""
    best = None
    for p in ((0, 1, 2), (0, 2, 1), (1, 0, 2), (1, 2, 0), (2, 0, 1), (2, 1, 0)):
        s = [1 if axes[p[k]][k] >= 0 else -1 for k in range(3)]
        fit = sum(abs(axes[p[k]][k]) for k in range(3))
        R = np.array([axes[p[k]] * s[k] for k in range(3)]).T
        if np.linalg.det(R) > 0 and (best is None or fit > best[0]):
            best = fit, p, s, R
    _, p, s, R = best
    y = math.asin(np.clip(-R[2, 0], -1, 1))
    return p, s, R, [math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), y, math.atan2(R[1, 0], R[0, 0]))]


def tone(n):
    """light from above and a little from the south, painted in"""
    v = 2 + 1.5 * n[1] + .35 * n[2]
    return TONES[int(np.clip(round(v), 0, 4))]


def element(cell, piece):
    mid, axes, half, mat, seen = piece
    p, s, R, turn = turned(axes)
    glass = mat in GLASS
    at = (mid - cell) * 16
    at = at.round(3) if glass else (at * 4).round() / 4
    h = np.array([half[p[k]] for k in range(3)]) * 16
    h = h.round(3) if glass else np.maximum((h * 8).round() / 8, .25)
    e = {'from': (at - h).round(3).tolist(), 'to': (at + h).round(3).tolist()}
    turn = [round(v, 2) + 0. for v in turn]
    if any(turn):
        e['rotation'] = {'origin': at.tolist(), **dict(zip('xyz', turn))}
    e['shade_direction_override'] = 'up'
    e['faces'] = {}
    for f, (k, w) in FACES.items():
        if not seen[2 * p[k] + (s[k] * w > 0)]:
            continue
        n = R[:, k] * w
        if glass:
            u, v = [q for q in range(3) if q != k]
            size = [min(16, 2 * h[q]) for q in ((u, v) if k != 0 else (2, 1))]
            e['faces'][f] = {'uv': [0, 0, round(size[0], 2), round(size[1], 2)], 'texture': '#' + mat}
        else:
            e['faces'][f] = {'uv': [4, 4, 12, 12], 'texture': '#' + (mat if mat in PLAIN else f'{mat}_{tone(n)}')}
    return e


def place(G, only=None, solid=()):
    """{cell: block state} for all that waits. G: cells taken (solid: cells that may not be drawn from either)"""
    held, lost = {}, []
    for piece in WAITING:
        mid, axes, half = piece[:3]
        home = np.floor(mid).astype(int)
        around = [home + (a, b, c) for a in (0, 1, -1) for b in (0, 1, -1) for c in (0, 1, -1)]
        near = [c for c in around if ((mid - c - half.max()) >= -.99).all() and ((mid - c + half.max()) <= 1.99).all()]
        if not near:                                                     # broad and flat: each of the model's directions by its own size
            h = half[list(turned(axes)[0])]
            near = [c for c in around if ((mid - c - h) >= -.99).all() and ((mid - c + h) <= 1.99).all()]
        near = sorted(near, key=lambda c: (round(float(np.abs(mid - c - .5).max()), 3), tuple(c)))
        c = next((tuple(int(v) for v in c) for c in near if tuple(int(v) for v in c) not in G and tuple(int(v) for v in c) not in solid and (only is None or only(c))), None)
        if c is None:
            lost.append((mat_of(piece), *np.round(mid).astype(int).tolist()))
            continue
        held.setdefault(c, []).append(piece)
    WAITING.clear()
    if lost:
        print('trims: pieces inside the walls, not drawn:', len(lost), sorted(lost)[::max(1, len(lost) // 40)])
    return {c: state(c, ps) for c, ps in held.items()}


def mat_of(piece):
    return piece[3]


def mask(els):
    """which of the 4 x 4 x 4 small cubes of the cell are solid, x fastest, then z, then y"""
    g = (np.stack(np.meshgrid(*[np.arange(4)] * 3, indexing='ij'), -1).reshape(-1, 3) + .5) * 4
    on = np.zeros(64, bool)
    for e in els:
        lo, hi = np.array(e['from']), np.array(e['to'])
        r = e.get('rotation')
        q = g
        if r:
            x, y, z = (math.radians(r[k]) for k in 'xyz')
            Rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
            Ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
            Rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
            q = (g - r['origin']) @ (Rz @ Ry @ Rx) + r['origin']
        on |= ((q > lo - 1.2) & (q < hi + 1.2)).all(1)
    return sum(1 << int(x // 4 + 4 * (z // 4) + 16 * (y // 4)) for (x, y, z), o in zip(g, on) if o)


_book = None


def book():
    global _book
    if _book is None:
        _book = json.load(open(BOOK, encoding='utf-8')) if os.path.exists(BOOK) else []
        book.at = {t: i for i, t in enumerate(_book)}
    return _book


def state(cell, pieces):
    els = sorted((json.dumps(element(np.array(cell), p), separators=(',', ':')) for p in pieces))
    text = '[' + ','.join(els) + ']'
    b = book()
    if text not in book.at:
        book.at[text] = len(b)
        b.append(text)
    return f'mcslime:{NAME}[part={book.at[text]}]'


def write():
    b = book()
    with open(BOOK, 'w', encoding='utf-8', newline='\n') as f:
        f.write('[\n' + ',\n'.join(json.dumps(t) for t in b) + '\n]\n')
    folder = os.path.join(RES, 'models', 'block', NAME)
    os.makedirs(folder, exist_ok=True)
    masks = []
    for i, text in enumerate(b):
        els = json.loads(text)
        masks.append(mask(els))
        tex = {}
        for m in ('copper', 'steel', 'stone'):
            for t in TONES:
                if f'"#{m}_{t}"' in text:
                    tex[f'{m}_{t}'] = f'mcslime:block/labyrinth_{m}_flat_{t}'
        for m, name in (GLASS | PLAIN).items():
            if f'"#{m}"' in text:
                tex[m] = 'mcslime:block/' + name
        model = {'ambientocclusion': False, **({'render_type': 'minecraft:translucent'} if '"#glass"' in text else {}),
                 'textures': {'particle': 'mcslime:block/labyrinth_copper_flat_mid', **tex}, 'elements': els}
        with open(os.path.join(folder, f'p{i}.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(model, f, separators=(',', ':'))
            f.write('\n')
    os.makedirs(os.path.join(RES, 'blockstates'), exist_ok=True)
    with open(os.path.join(RES, 'blockstates', NAME + '.json'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('{"variants": {\n' + ',\n'.join(f'  "part={i}": {{"model": "mcslime:block/{NAME}/p{i}"}}' for i in range(len(b))) + '\n}}\n')
    rows = [''.join(f'{m:016x}' for m in masks[i:i + 6]) for i in range(0, len(masks), 6)]
    text = ['package com.pryuan.mcslime.block;', '', '/** Written by scripts/sr2/copper_trim.py: what each part of {@link LabyrinthCopperTrimBlock} fills. */', 'final class LabyrinthCopperTrimData {',
            '    /** 16 hex digits a part: a bit for each of its 4 x 4 x 4 small cubes, x fastest, then z, then y. */', '    static final String SOLID = ""'] \
        + [f'            + "{r}"' for r in rows]
    text[-1] += ';'
    text += ['', '    private LabyrinthCopperTrimData() {}', '}', '']
    with open(JAVA, 'w', encoding='utf-8', newline='') as f:
        f.write('\r\n'.join(text))
    print(NAME, len(b), 'parts, most elements in one', max((t.count('"from"') for t in b), default=0))
