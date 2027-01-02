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
BOXES = {'box01_a': (42.1, .901, .944), 'box01_b': (14.03, .901, .944), 'box02_a': (42.1, 1.544, 1.605), 'box02_b': (14.03, 1.544, 1.605),
         'box03_a': (42.1, 2.544, 2.605), 'box03_b': (14.03, 2.544, 2.605)}
TONES = ('deep', 'dark', 'mid', 'light', 'hi')
RIB = 'copper_rib'                                                    # the raised middle of a copper band: the metal, its broad faces a tone brighter
FACES = {'east': (0, 1), 'west': (0, -1), 'up': (1, 1), 'down': (1, -1), 'south': (2, 1), 'north': (2, -1)}
GLASS = {'glass': 'labyrinth_dome_glass',                             # whole textures, a block of them to a block
         'glass_plain': 'labyrinth_dome_glass_plain',                  # the same without its rim: bent windows in one skin (glass_weld)
         **{f'wall{k}': f'labyrinth_sky_smooth_shade{k}' for k in (60, 70, 80, 90)}, 'wall100': 'labyrinth_sky_smooth', 'cold': 'ember_ash_rock',
         **{f'glass_{c}': f'labyrinth_stained_glass_{c}' for c in ('pink', 'magenta', 'light_blue', 'yellow', 'orange', 'lime')}}   # the maze's smooth stone as the game shades it on each side
LAID = ('copper', 'brass', 'bronze', 'steel', 'stone')                                      # metal plates whose picture lies on the world (docs/art_spec_v7/labyrinth/paint_trim_metal.py; bronze: bronze_set/build_bronze_trims.py)
#       the common bronze's edge, which the game draws on every face at least 4 px broad (client/model/TrimRims): along its upper edge, along its lower one
RIMS = {'bronze_deep': ('bronze_flat_dark',), 'bronze_dark': ('bronze_flat_mid', 'bronze_flat_deep'), 'bronze_mid': ('bronze_flat_hi', 'bronze_low'),
        'bronze_light': ('bronze_shine', 'bronze_flat_mid'), 'bronze_hi': ('bronze_shine', 'bronze_flat_light')}
EDGES = {**{f'bronze_flat_{t}': f'mcslime:block/labyrinth_bronze_flat_{t}' for t in TONES}, 'bronze_low': 'mcslime:block/labyrinth_trim_bronze_low', 'bronze_shine': 'mcslime:block/labyrinth_trim_bronze_shine'}
MOULD = ('steel', 'stone')                                             # bars of these with slanted edges (moulded) have no drawn edge besides: their faces go by names of their own
for _m in MOULD:
    if _m == 'stone':                                                    # wide white bands are laid of several boxes: an edge round each would cross them
        EDGES |= {f'{_m}x_{t}': f'mcslime:block/labyrinth_trim_{_m}_{t}' for t in TONES}
        continue
    RIMS |= {f'{_m}_deep': (f'{_m}_flat_dark',), f'{_m}_dark': (f'{_m}_flat_light', f'{_m}_flat_deep'), f'{_m}_mid': (f'{_m}_flat_hi', f'{_m}_flat_dark'),
             f'{_m}_light': (f'{_m}_flat_hi', f'{_m}_flat_dark'), f'{_m}_hi': (f'{_m}_flat_hi', f'{_m}_flat_mid')}
    EDGES |= {f'{_m}_flat_{t}': f'mcslime:block/labyrinth_{_m}_flat_{t}' for t in TONES} | {f'{_m}x_{t}': f'mcslime:block/labyrinth_trim_{_m}_{t}' for t in TONES}
PLAIN = {'lamp': 'labyrinth_brass_flat_hi', 'petal': 'labyrinth_petal_flat', 'mauve': 'labyrinth_mauve_flat', 'glow': 'labyrinth_glow_flat', 'cyan': 'labyrinth_cyan_flat', 'violet': 'labyrinth_violet_flat', 'ember': 'labyrinth_ember_flat', 'reef_edge': 'labyrinth_reef_flat_hi', 'anemone': 'labyrinth_anemone_flat', 'anemone_hi': 'labyrinth_anemone_hi_flat'}                              # one colour whichever way it looks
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


def triangle(p, mat):
    """a flat triangle of one colour (its material is one of GLASS), seen from the side its corners run round against the clock. They are laid on a grid of 1/32 of a pixel, so
    that triangles that share them meet in one edge: no slit, and nothing over anything"""
    p = np.round(np.asarray(p, float) * 512) / 512
    if not np.cross(p[1] - p[0], p[2] - p[0]).any():
        return 0
    WAITING.append(((p.min(0) + p.max(0)) / 2, np.eye(3), (p.max(0) - p.min(0)) / 2, mat, p))
    return 1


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
        half = np.linalg.norm(t) / 2 + max(wide / 2 * math.tan(bend / 2), .02 if n > 1 else 0)     # .02: rounding to an eighth of a pixel leaves no slit at a straight joint
        a, o = np.asarray(across[i], float) + np.asarray(across[(i + 1) % len(across)], float), np.asarray(out[i], float) + np.asarray(out[(i + 1) % len(out)], float)
        shut = (int(not closed and i == 0 and ends[0]), int(not closed and i == n - 1 and ends[1]))
        deep = math.ceil(high / 2.2)                                   # a cell draws no further than the next one: a deep frame in layers
        for k in range(deep):
            m, h, first, last = (p + q) / 2 + unit(o) * high * ((k + .5) / deep - .5), high / deep / 2, int(k == 0), int(k == deep - 1)
            lap = high * .16 if deep == 1 else .12
            box(m + unit(o) * lap / 2 * (first - last), t, a, o, (half, wide / 2, h - lap / 2 * (first + last)), mat, (*shut, 1, 1, first, last))
            if min(wide, high) > .3 and (first or last):
                box(m, t, a, o, (half - .004, wide * .31, h), RIB if mat == 'copper' else mat, (*shut, 1, 1, first, last))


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


def hood(mid, x, z, r, straight, rise, a1=360, mat='steel', rib=.2):
    """an eight sided glass hood on mid, from the direction x towards z: upright for `straight`, then an ellipse `rise` high. The panes of a row are
    as wide as half way up it, so that they hardly pass one another, and thin ribs hide their edges (no pane may be seen to cross another)"""
    mid, x, z = (np.asarray(v, float) for v in (mid, x, z))
    up = np.array([0, 1., 0])
    t = np.pi / 8
    rows = [(r, y) for y in np.linspace(0, straight, max(1, math.ceil(straight / 1.2)) + 1)] if straight > .05 else [(r, 0)]
    n = math.ceil((r - .12) / .33)
    rows += [(q, straight + rise * math.sqrt(max(0, 1 - (q / r) ** 2))) for q in np.linspace(r, .12, n + 1)[1:]]
    way = lambda a: x * math.cos(a) + z * math.sin(a)
    sides = round(a1 / 45)
    for (r0, y0), (r1, y1) in zip(rows, rows[1:]):
        for k in range(sides):
            d = way((2 * k + 1) * t)
            across = np.cross(d, up)
            p, q = d * r0 + up * y0, d * r1 + up * y1
            o = np.cross(across, q - p)
            pane(mid + (p + q) / 2, across, q - p, o if o @ (d + up * .01) > 0 else -o, (r0 + r1) * math.tan(t), np.linalg.norm(q - p))
    for k in range(sides) if a1 >= 360 else range(1, sides):
        d = way(2 * k * t)
        pts = [mid + d * q / math.cos(t) + up * y for q, y in rows]
        side = np.cross(d, up)
        out = []
        for i in range(len(pts)):
            g = pts[min(i + 1, len(pts) - 1)] - pts[max(i - 1, 0)]
            o = np.cross(side, g)
            out.append(unit(o if o @ (d + up * .01) > 0 else -o))
        line(pts, [side] * len(pts), out, rib, rib * .9, mat)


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


def tone(n, mat=''):
    """light from above and a little from the south, painted in"""
    v = 2 + 1.5 * n[1] + .35 * n[2] - (mat == 'brass')
    return TONES[int(np.clip(round(v), 0, 4))]


def element(cell, piece):
    mid, axes, half, mat, seen = piece
    if isinstance(seen, np.ndarray):                                       # a triangle: its corners
        return {'corners': ((seen - cell) * 16).tolist(), 'faces': {'up': {'texture': '#' + mat}}}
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
            e['faces'][f] = {'uv': [4, 4, 12, 12], 'texture': '#' + (mat if mat in PLAIN else f'{"copper" if mat == RIB else mat}_{tone(n, mat)}')}
            if mat == RIB and p[k] == 2:                               # worn bright there, as in SR2
                name = e['faces'][f]['texture'][8:]
                e['faces'][f]['texture'] = '#copper_' + TONES[min(4, TONES.index(name) + 1)]
    return e


def place(G, only=None, solid=(), quarter=False):
    """{cell: block state} for all that waits. G: cells taken (solid: cells that may not be drawn from either; quarter: a pane that would have to share a
    bar's cell, and make the bar as clear as glass, is cut in four first)"""
    held, lost, mixed = {}, [], 0
    clear = lambda piece: piece[3].startswith('glass')
    todo = sorted(WAITING, key=clear)
    for piece in todo:                             # the glass last: a cell with glass in it is drawn as glass, all of it, so it gets cells of its own
        mid, axes, half = piece[:3]
        home = np.floor(mid).astype(int)
        around = [home + (a, b, c) for a in (0, 1, -1) for b in (0, 1, -1) for c in (0, 1, -1)]
        near = [c for c in around if ((mid - c - half.max()) >= -.99).all() and ((mid - c + half.max()) <= 1.99).all()]
        if not any(tuple(int(v) for v in c) not in G for c in near):     # broad and flat: each of the model's directions by its own size
            h = half[list(turned(axes)[0])]
            near = [c for c in around if ((mid - c - h) >= -.99).all() and ((mid - c + h) <= 1.99).all()]
        near = sorted(near, key=lambda c: (round(float(np.abs(mid - c - .5).max()), 3), tuple(c)))
        may = [c for c in (tuple(int(v) for v in c) for c in near) if c not in G and c not in solid and (only is None or only(c))]
        c = next((c for c in may if not clear(piece) or all(clear(q) for q in held.get(c, ()))), may[0] if may else None)
        if quarter and clear(piece) and half[:2].max() > .3 and (c is None or not all(clear(q) for q in held.get(c, ()))):
            for i in (-.5, .5):
                for j in (-.5, .5):
                    todo.append((mid + axes[0] * half[0] * i + axes[1] * half[1] * j, axes, half * (.5, .5, 1), *piece[3:]))
            continue
        mixed += c is not None and clear(piece) and not all(clear(q) for q in held.get(c, ()))
        if c is None:
            lost.append((mat_of(piece), *np.round(mid).astype(int).tolist()))
            continue
        held.setdefault(c, []).append(piece)
    WAITING.clear()
    if mixed:
        print('trims: panes in one cell with bars:', mixed, [c for c, ps in held.items() if 0 < sum(map(clear, ps)) < len(ps)][:20])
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
        if 'corners' in e:
            a, b, c = np.array(e['corners'])
            n = unit(np.cross(b - a, c - a))
            side = [unit(np.cross(n, q - p)) @ (g - p).T for p, q in ((a, b), (b, c), (c, a))]
            ice = e['faces'] and e['faces']['up']['texture'].startswith('#ice')
            m = 1.2 if ice else 2.05                                     # a pane (glass_weld) is flat: nobody may slip through between two points
            on |= (np.abs((g - a) @ n) < m) & (np.min(side, 0) > -m)
            continue
        lo, hi = np.array(e['from']), np.array(e['to'])
        r = e.get('rotation')
        q = g
        if r:
            x, y, z = (math.radians(r[k]) for k in 'xyz')
            Rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
            Ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
            Rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
            q = (g - r['origin']) @ (Rz @ Ry @ Rx) + r['origin']
        pane = any(f['texture'][1:] in GLASS for f in e['faces'].values())     # a pane is thinner than the way from one point to the next: it may not slip through
        m = np.where(hi - lo < 1.7, 2.05 - (hi - lo) / 2, 1.2) if pane else 1.2
        on |= ((q > lo - m) & (q < hi + m)).all(1)
    return sum(1 << int(x // 4 + 4 * (z // 4) + 16 * (y // 4)) for (x, y, z), o in zip(g, on) if o)


_book = None


def book():
    global _book
    if _book is None:
        _book = json.load(open(BOOK, encoding='utf-8')) if os.path.exists(BOOK) else []
        book.at = {t: i for i, t in enumerate(_book)}
    return _book


def spin(e):
    r = e.get('rotation')
    if not r:
        return np.eye(3)
    (cx, sx), (cy, sy), (cz, sz) = ((math.cos(math.radians(r[k])), math.sin(math.radians(r[k]))) for k in 'xyz')
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])


def apart(els, near=.002):
    """no two faces in one plane, or they flicker: one of two bars is made a quarter pixel thinner there. Two bars of one colour may share a
    plane, but not in a cell with glass in it, where the game draws everything as glass"""
    clear = [any(f['texture'].startswith('#glass') for f in e['faces'].values()) for e in els]
    left = set()
    for _ in range(60):
        seen, hit = [], None
        for i, e in enumerate(els):
            R = spin(e)
            mid = np.array(e['rotation']['origin'] if 'rotation' in e else [(a + b) / 2 for a, b in zip(e['from'], e['to'])])
            half = (np.array(e['to']) - e['from']) / 2
            for f, (k, w) in FACES.items():
                if f not in e['faces']:
                    continue
                n = R[:, k] * w
                at, tex = n @ mid + half[k], e['faces'][f]['texture']
                for j, m, d, t in seen:
                    same = abs(n - m).max() < near and abs(at - d) < .15
                    back = abs(n + m).max() < near and abs(at + d) < .15
                    if i != j and not (clear[i] and clear[j]) and (same and (any(clear) or t != tex) or back and any(clear)):
                        thin = (j if clear[i] else i, k if not clear[i] else next(q for q in range(3) if abs(abs(spin(els[j])[:, q] @ n) - 1) < .01))
                        if thin in left:                                   # that one is as thin as it can be: the other then
                            o = i if thin[0] == j else j
                            thin = o, next((q for q in range(3) if abs(abs(spin(els[o])[:, q] @ n) - 1) < .01), k)
                        if thin not in left:
                            hit = thin
                            break
                if hit:
                    break
                seen.append((i, n, at, tex))
            if hit:
                break
        if not hit:
            break
        i, k = hit
        if els[i]["to"][k] - els[i]["from"][k] < .6:                                      # as thin as it can be
            left.add(hit)
            continue
        els[i]['from'][k] = round(els[i]['from'][k] + .25, 3)
        els[i]['to'][k] = round(els[i]['to'][k] - .25, 3)
    return els


def state(cell, pieces):
    els = [element(np.array(cell), p) for p in pieces]
    els = sorted(json.dumps(e, separators=(',', ':')) for e in apart([e for e in els if 'from' in e]) + [e for e in els if 'corners' in e])
    text = '[' + ','.join(els) + ']'
    b = book()
    if text not in book.at:
        book.at[text] = len(b)
        b.append(text)
    return f'mcslime:{NAME}[part={book.at[text]}]'


def moulded(els):
    """the copper, brass, steel and white stone bars of a part as they are drawn: every edge along a bar cut off at a slant, a bright band along its middle, like the round frames
    (labyrinth_brass_band), where the book has one or two square boxes. What stands in the book, and so every number in a structure, stays"""
    out, done = [], set()
    kind = lambda e: {f['texture'][1:].rsplit('_', 1)[0] for f in e['faces'].values()} if 'from' in e else set()
    metal = lambda e: kind(e) in ({'copper'}, {'brass'}, {'steel'}, {'stone'})
    turn = lambda e: json.dumps(e.get('rotation', {}).get('origin') or [round((a + b) / 2, 3) for a, b in zip(e['from'], e['to'])]) + json.dumps([e.get('rotation', {}).get(k, 0) for k in 'xyz'])
    size = lambda e: (np.array(e['to']) - e['from']) / 2
    for i, e in enumerate(els):
        if i in done:
            continue
        rib = next((j for j, r in enumerate(els) if j != i and j not in done and metal(e) and kind(e) == kind(r) and turn(e) == turn(r)), None)
        if not metal(e):
            out.append(e)
            continue
        h = size(e) if rib is None else np.maximum(size(e), size(els[rib]))
        open_ = [q for q in range(3) if sum(FACES[f][0] == q for f in e['faces']) < 2]
        none = [q for q in range(3) if not any(FACES[f][0] == q for f in e['faces'])]
        if len(none) == 1:                                                 # a piece out of the middle of a line has no ends
            l = none[0]
        elif rib is not None:                                              # across the bar the second box is narrower, towards one who looks at it higher
            r = size(els[rib]) / size(e)
            l = 3 - int(np.argmin(r)) - int(np.argmax(r)) if r.min() < .9 and r.max() > 1.02 else -1
        else:
            l = open_[0] if len(open_) == 1 else int(np.argmax(h)) if not open_ and sorted(h)[2] > 1.6 * sorted(h)[1] else -1
        if l < 0 or h[l] < .8:                                             # no telling which way it runs, or a mere slice
            out.append(e)
            continue
        w, k = (q for q in range(3) if q != l)
        if h[w] < h[k]:
            w, k = k, w
        both = {**e['faces'], **(els[rib]['faces'] if rib is not None else {})}
        shut = {f: v for f, v in both.items() if FACES[f][0] == l}
        mat = min(kind(e))
        if any(len([f for f in both if FACES[f][0] == q]) < 2 for q in (w, k)) or h[k] < 1.2 or h[w] > 2.6 * h[k] and rib is None:      # a plate, a stud, a wire
            out.append(e)
            continue
        start, front = len(out), w if rib is not None and size(els[rib])[w] > size(e)[w] + .01 else k
        if rib is not None:
            done.add(rib)
        R, mid = spin(e), np.array(e['rotation']['origin'] if 'rotation' in e else (np.array(e['to']) + e['from']) / 2)
        a = .5 * h[k]                                                      # the slant runs from (h[w], a) to (b, h[k]): both as far from the middle
        b = math.sqrt(h[w] ** 2 + a * a - h[k] ** 2)

        def put(half, about=0., bright=False, long=1.):
            q, n3 = np.zeros(3), np.eye(3)
            q[l], q[w], q[k] = h[l] * long, *half
            c, s_, u, v = math.cos(about), math.sin(about), (l + 1) % 3, (l + 2) % 3
            n3[u, u] = n3[v, v] = c
            n3[u, v], n3[v, u] = -s_, s_
            T = R @ n3
            t = {'from': (mid - q).round(3).tolist(), 'to': (mid + q).round(3).tolist()}
            ang = [round(math.degrees(x), 2) + 0. for x in (math.atan2(T[2, 1], T[2, 2]), math.asin(np.clip(-T[2, 0], -1, 1)), math.atan2(T[1, 0], T[0, 0]))]
            if any(ang):
                t['rotation'] = {'origin': mid.round(3).tolist(), **dict(zip('xyz', ang))}
            t['shade_direction_override'] = 'up'
            t['faces'] = dict(shut)
            for f, (x, g) in FACES.items():
                if x == l or about and x != k:
                    continue
                if f in both or about:
                    n = TONES.index(tone(T[:, x] * g, mat))
                    t['faces'][f] = {'uv': [4, 4, 12, 12], 'texture': f'#{mat}{"x" if mat in MOULD else ""}_' + TONES[max(0, n - 1) if about else min(4, n + 1) if bright and (x == front or rib is None) else n]}
            if t['faces']:
                out.append(t)

        lean = math.atan2(h[k] - a, h[w] - b)
        long = math.hypot(h[k] - a, h[w] - b) / 2
        far = math.hypot((h[w] + b) / 2, (h[k] + a) / 2)
        put((h[w], a), bright=front == w or rib is None)
        for g in (1, -1):
            put((long, far), about=g * lean, long=.999)
        if b > .75 * h[w] and front == k:
            put((b, h[k] - .25), long=.998)
            put((.5 * h[w], h[k]), bright=True, long=.997)
        else:
            put((b, h[k]), bright=True, long=.998)
        if any(min(t['from']) < -16 or max(t['to']) > 32 for t in out[start:]):       # further than a cell may draw: as it was
            out[start:] = [e] + ([els[rib]] if rib is not None else [])
    if out == els:
        return els
    wide = [min(size(e)) for e in out if 'from' in e]
    done = apart([e for e in out if 'from' in e], .006)
    if any(min(size(e)) < .3 < .55 < w for e, w in zip(done, wide)):       # too crowded a cell: nothing left of a bar once all are apart
        return els
    return done + [e for e in out if 'corners' in e]


BACKS = os.path.join(HERE, 'copper_trim_backs.json')    # {part: [[element, side]]}: SR2 draws its walls from one side; these can be seen from the other, and one looked through them (user 2027-01-01: no holes)


def both_sides(els, backs):
    """the part's elements with the sides that list names drawn as well, each like the side across from it. The book itself stays as the buildings' scripts write it"""
    across = {'east': 'west', 'west': 'east', 'up': 'down', 'down': 'up', 'south': 'north', 'north': 'south'}
    for i, side in backs:
        if i < len(els) and side not in els[i].get('faces', {side}) and across[side] in els[i]['faces']:
            els[i]['faces'][side] = els[i]['faces'][across[side]]
    return els


def write():
    b = book()
    with open(BOOK, 'w', encoding='utf-8', newline='\n') as f:
        f.write('[\n' + ',\n'.join(json.dumps(t) for t in b) + '\n]\n')
    masks = [mask(json.loads(t)) for t in b]
    tex = {'particle': 'mcslime:block/labyrinth_copper_flat_mid', **{f'{m}_{t}': f'mcslime:block/labyrinth_{m}_flat_{t}' for m in ('copper', 'steel', 'stone', 'stem', 'brass', 'reef', 'bronze') for t in TONES},
           **{f'{m}_{t}': f'mcslime:block/labyrinth_trim_{m}_{t}' for m in LAID for t in TONES},
           **{m: name if ':' in name else 'mcslime:block/' + name for m, name in (GLASS | PLAIN).items()}, **EDGES}
    state = os.path.join(RES, 'blockstates', NAME + '.json')
    if os.path.exists(state):                                            # the pictures another building's script has named (ice_smooth's) stay
        was = json.load(open(state, encoding='utf-8'))['textures']
        tex = {k: tex.get(k, v) for k, v in was.items()} | tex
    # all the models in the one blockstate file (client/model/PartsBlockDefinition): 15,000 files took the game 16 seconds more to load
    backs = json.load(open(BACKS, encoding='utf-8')) if os.path.exists(BACKS) else {}
    seen = [json.dumps(moulded([e for e in both_sides(json.loads(t), backs.get(str(i), ())) if e['faces']]), separators=(',', ':')) for i, t in enumerate(b)]    # the game refuses an element of no faces
    with open(state, 'w', encoding='utf-8', newline='\n') as f:
        f.write('{"neoforge:definition_type": "mcslime:parts", "property": "part",\n"textures": ' + json.dumps(tex) + ',\n"laid": ' + json.dumps([f'{m}_{t}' for m in LAID + tuple(m + 'x' for m in MOULD) for t in TONES] + ['bronze_shine']) + ',\n"rims": ' + json.dumps(RIMS) + ',\n"parts": [\n' + ',\n'.join('"' + t.replace('"', "'") + '"' for t in seen) + '\n]}\n')
    rows = [''.join(f'{m:016x}' for m in masks[i:i + 6]) for i in range(0, len(masks), 6)]
    full = 300                                                           # rows to a string: Java takes 65535 characters in one
    text = ['package com.pryuan.mcslime.block;', '', '/** Written by scripts/sr2/copper_trim.py: what each part of {@link LabyrinthCopperTrimBlock} fills. */', 'final class LabyrinthCopperTrimData {',
            '    /** 16 hex digits a part: a bit for each of its 4 x 4 x 4 small cubes, x fastest, then z, then y; 1800 parts to a string. */', '    static final String[] SOLID = {']
    for i in range(0, len(rows), full):
        text += ['            ""'] + [f'                    + "{r}"' for r in rows[i:i + full]]
        text[-1] += ','
    text += ['    };', '', '    private LabyrinthCopperTrimData() {}', '}', '']
    with open(JAVA, 'w', encoding='utf-8', newline='') as f:
        f.write('\r\n'.join(text))
    print(NAME, len(b), 'parts, most elements in one', max((t.count('"faces"') for t in b), default=0))
