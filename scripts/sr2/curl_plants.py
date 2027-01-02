"""The Terrarium's curled plants (SR2 objLabyTerrariumTree01 and _branch01): a thick stem that winds up and rolls in, with one flat leaf of five lobes, and
thin shoots that only roll in at the tip.

What it is: a great soft plant of the hot houses. Real likeness: the stipe of a tree fern with its rolled-in crozier (fibres that wind round it), the pad of a
giant water lily with its raised ribs. Vanilla likeness: block/big_dripleaf_stem and big_dripleaf_top, for the density of their lines. Matt and fibrous: soft
steps of light, no shine. Colours: the mod's own stem greens (labyrinth_stem_flat_*); the leaf's rim turns blue, as in SR2.

The shapes were measured from SR2's models: SPINES (x, y, z, radius) along the middle of each stem, the leaf's outline, ribs and height in curl_plant_leaf.json.
A stem is a tube of flat sides whose rings are shared by the pieces above and below, a leaf two bent sheets and the edge between them: no two faces lie in one
plane. Every face has 16 texels to a block, whatever the plant's size. The light is painted on (nine shades), for the game would darken a round stem in steps.

Every plant stands where SR2 has it, as large and turned the same way (curl_plant_places.json, at 70 %). They are cut up into the cells they pass:
labyrinth_curl_plant[part=n]. New buildings come at the end only.
"""
import json
import math
import os
import re

import numpy as np
import copper_trim as trim
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '../../src/main/resources/assets/mcslime')
NAME = 'labyrinth_curl_plant'
UP = np.array([0.0, 1, 0])
LIGHT = np.array([-.42, .8, -.43])
SHADES = 9
TREE = [(-.05, -.5, 0, .72), (-.05, -.15, -.05, .88), (-.02, .3, -.05, .74), (.02, .75, 0, .56), (.02, 1.3, .03, .42), (.05, 1.9, .03, .37), (.07, 2.5, .02, .35),
        (.02, 3.04, .02, .34), (-.08, 3.6, -.06, .32), (-.24, 4.1, -.22, .31), (-.46, 4.6, -.4, .3), (-.78, 5.05, -.5, .29), (-1.2, 5.4, -.66, .28), (-1.62, 5.75, -.95, .27),
        (-1.88, 6.15, -1.2, .27), (-1.92, 6.55, -1.33, .27), (-1.72, 6.88, -1.33, .265), (-1.36, 7.06, -1.18, .26), (-1.0, 7.0, -.92, .25), (-.82, 6.8, -.6, .24),
        (-.92, 6.65, -.3, .23), (-1.22, 6.7, -.1, .22), (-1.5, 6.95, -.05, .21), (-1.65, 7.35, -.04, .2), (-1.6, 7.8, -.02, .19), (-1.35, 8.15, .02, .17), (-1.0, 8.35, .07, .15)]
SHOOT = [(.0, -.25, .02, .17), (.06, .1, .0, .2), (.05, .5, -.12, .19), (.0, .9, -.32, .17), (.02, 1.3, -.42, .165), (.1, 1.7, -.4, .16), (.17, 2.05, -.28, .16), (.2, 2.38, -.08, .155),
         (.1, 2.6, .12, .15), (-.12, 2.66, .28, .145), (-.33, 2.62, .42, .14), (-.5, 2.68, .56, .13), (-.6, 2.88, .62, .115), (-.6, 3.1, .56, .095), (-.52, 3.25, .4, .07), (-.42, 3.28, .24, .03), (-.39, 3.28, .2, 0)]
SIDE = [(.05, 2.1, -.12, .15), (.1, 2.6, -.2, .17), (.22, 3.05, -.32, .16), (.42, 3.4, -.5, .16), (.64, 3.7, -.74, .15), (.8, 3.98, -1.0, .145), (.82, 4.05, -1.28, .135),
        (.76, 4.18, -1.52, .125), (.66, 4.42, -1.62, .11), (.6, 4.66, -1.52, .09), (.6, 4.78, -1.32, .06), (.62, 4.76, -1.16, .03), (.625, 4.75, -1.12, 0)]
LEAF = json.load(open(os.path.join(HERE, 'curl_plant_leaf.json'), encoding='utf-8'))
SHAPES = {'tree01': {'stems': [TREE, SIDE], 'leaves': [{'middle': LEAF['middle'], 'turn': np.eye(3).tolist(), 'size': 1}]}, 'shoot01': {'stems': [SHOOT], 'leaves': []}}
SHAPES |= json.load(open(os.path.join(HERE, 'curl_plant_shapes.json'), encoding='utf-8'))    # the others, measured the same way; every leaf is the first one's, turned
PLACES = json.load(open(os.path.join(HERE, 'curl_plant_places.json'), encoding='utf-8'))      # {building: [[shape, where its origin stands, size, turn]]}, from SR2's scene
unit = lambda v: v / np.linalg.norm(v)


# ---------------------------------------------------------------- colours
def ramp(stops, n=2):
    """the colours with n - 1 more between each two, a cold dark one before them"""
    c = np.array([np.array(stops[0]) * (.68, .72, .86), *stops], float)
    return np.array([c[i] + (c[i + 1] - c[i]) * k / n for i in range(len(c) - 1) for k in range(n)] + [c[-1]])


GREEN = ramp([(26, 82, 66), (34, 106, 78), (46, 134, 92), (62, 160, 104), (100, 190, 126)])   # labyrinth_stem_flat_deep, dark, mid, light, hi
BLUE = ramp([(26, 74, 88), (32, 94, 112), (42, 118, 138), (58, 144, 162), (96, 176, 184)])


def clumps(h, w, seed, wide=3, high=3):
    """soft noise in clumps of a few pixels that goes on over the edges, -1..1"""
    r = np.random.default_rng(seed)
    g = r.random((h // high, w // wide))
    a = np.repeat(np.repeat(g, high, 0), wide, 1)
    a = np.pad(a, ((0, h - a.shape[0]), (0, w - a.shape[1])), 'wrap')
    return (a + np.roll(a, (1, 1), (0, 1)) + np.roll(r.random((h, w)), 1, 0) * .5) / 1.25 - 1


def stem_picture(shade):
    """fibres that wind round the stem, one pixel to the side every three: a few deep folds with a pale lip, long soft strands between them. Repeats after 64."""
    v, u = np.mgrid[0:64, 0:64]
    w = (u + (v * 21 // 64)) % 64                                                            # 21 to the side in 64 rows, and the same again above
    line = np.zeros(64)
    for at, deep in ((3, 1), (19, .8), (31, 1), (50, .9)):
        for d, t in ((-2, -.5), (-1, -1.5), (0, -2.7), (1, .3), (2, 1.5), (3, .7)):
            line[(at + d) % 64] += t * deep
    r = np.random.default_rng(5)
    strand = np.zeros((64, 64))
    for _ in range(210):                                                                      # strands of 7 to 16 rows, one or two pixels wide
        c, a, n, t = r.integers(64), r.integers(64), r.integers(7, 17), r.choice((-1.5, -1, -.7, .7, 1, 1.5))
        strand[(a + np.arange(n)) % 64, c] = t
        if r.random() < .45:
            strand[(a + 1 + np.arange(n - 2)) % 64, (c + 1) % 64] = t
    f = line[w] * (1 + .5 * clumps(64, 64, 8, 4, 8)) + strand[v, w] + clumps(64, 64, 17, 2, 4) * .8
    k = np.clip(np.round(5.1 + (shade - 4) * .62 + f), 0, len(GREEN) - 1).astype(int)
    return np.tile(GREEN[k], (2, 2, 1))


def near(P, line):
    """how far the points are from a line of corners, and on which side"""
    best, side = np.full(P.shape[:-1], 9.0), np.zeros(P.shape[:-1])
    for a, b in zip(line[:-1], line[1:]):
        a, b = np.array(a), np.array(b)
        t = np.clip(((P - a) @ (b - a)) / ((b - a) @ (b - a)), 0, 1)
        q = P - a - t[..., None] * (b - a)
        d = np.linalg.norm(q, axis=-1)
        s = np.sign((b - a)[0] * q[..., 1] - (b - a)[1] * q[..., 0])
        side, best = np.where(d < best, s, side), np.minimum(d, best)
    return best, side


def bend(line, n=5):
    """a line of a few corners made round (Catmull-Rom)"""
    p = np.array(line, float)
    p = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    out = [.5 * (2 * p[i] + (p[i + 1] - p[i - 1]) * t + (2 * p[i - 1] - 5 * p[i] + 4 * p[i + 1] - p[i + 2]) * t * t + (3 * p[i] - p[i - 1] - 3 * p[i + 1] + p[i + 2]) * t ** 3)
           for i in range(1, len(p) - 2) for t in np.arange(n) / n]
    return np.array(out + [p[-2]])


def leaf_side(size):
    """pixels to the side of the leaf's picture: 16 to a block, a power of two, four rows of the edge at the bottom"""
    return 2 ** math.ceil(math.log2(3.62 * 16 * size + 6))


def edge_rows(size):
    """how many rows at the bottom of the picture are the leaf's edge: the largest leaf is thicker than four pixels"""
    return 4 if size < 2 else 6


def leaf_picture(size, under):
    """ribs from the stalk between the lobes, thin veins off them, a rim round each hole, blue towards the edge"""
    n, k = leaf_side(size), 16 * size
    j, i = np.mgrid[0:n, 0:n] + .5
    P = np.stack([(i - 1) / k + LEAF['low'][0], (j - 1) / k + LEAF['low'][1]], -1)
    rim = np.min([near(P, np.vstack([o, o[:1]]))[0] for o in map(np.array, LEAF['outline'][:1])], 0)
    hole = np.min([near(P, np.vstack([o, o[:1]]))[0] for o in map(np.array, LEAF['outline'][1:])], 0)
    px = 1 / k                                                                               # one pixel in the leaf's own measure
    tone = clumps(n, n, 21, 3, 3) * 1.1
    ribs = [bend(r) for r in LEAF['ribs']]
    d, side = min_side([near(P, r) for r in ribs])
    away = np.linalg.norm(P - np.array(LEAF['stalk']), axis=-1)
    wide = np.clip(1.5 - .3 * away, .75, 1.5) * px                                          # the ribs grow thin on their way out
    fine = np.zeros((n, n), bool)
    for r in ribs:                                                                           # veins that leave the ribs aslant, every few pixels
        way = np.gradient(r, axis=0)
        long = np.r_[0, np.cumsum(np.linalg.norm(np.diff(r, axis=0), axis=1))]
        for s in np.arange(5 * px, long[-1], 6.5 * px):
            c = np.array([np.interp(s, long, r[:, 0]), np.interp(s, long, r[:, 1])])
            t = unit(np.array([np.interp(s, long, way[:, 0]), np.interp(s, long, way[:, 1])]))
            for q in (-1, 1):
                e = unit(t * .8 + np.array([-t[1], t[0]]) * q)
                fine |= near(P, np.array([c, c + e * .5]))[0] < .5 * px
    tone += np.where(fine & (d > wide), .9, 0) + np.where((d > wide) & (d < wide + 1.6 * px), -1.7, 0)
    tone = np.where(d <= wide, 2.4 - (side > 0) * (d > wide - px) * .8, tone)
    tone += np.where(hole < 1.3 * px, 1.6, np.where(hole < 2.6 * px, -.9, 0)) + np.where(rim < 1.2 * px, 1.2, 0)
    high = np.array(LEAF['high'])                                                            # the lobes' slopes, lit from the same side as the stems
    gy, gx = np.gradient(high)
    a, b = ((P[..., m] - LEAF['low'][m]) * LEAF['per'] for m in (0, 1))
    at = lambda g: g[np.clip(b, 0, g.shape[0] - 1).astype(int), np.clip(a, 0, g.shape[1] - 1).astype(int)] * LEAF['per']
    tone += np.clip(-(at(gx) * .5 + at(gy) * .8) * 2.2, -1.3, 1.3)
    c = np.clip(np.round((3.6 if under else 6) + tone * (.8 if under else 1)), 0, len(GREEN) - 1).astype(int)
    edge = np.minimum(rim, hole * 1.7) + clumps(n, n, 33, 4, 4) * .09
    out = np.where((edge < .24)[..., None], BLUE[c], np.where((edge < .4)[..., None], (BLUE[c] + GREEN[c]) / 2, GREEN[c]))
    rows = edge_rows(size)
    tones = np.clip(np.round(np.interp(np.linspace(0, 3, rows), range(4), (3.4, 5.4, 6.4, 4.4)) + clumps(n, rows, 40, 2, 3)), 0, len(BLUE) - 1).astype(int)       # the edge between the two sheets, light above
    out[n - rows:] = BLUE[tones].transpose(1, 0, 2)
    return out


def min_side(all_):
    d = np.array([a for a, _ in all_])
    s = np.array([b for _, b in all_])
    w = d.argmin(0)
    return np.take_along_axis(d, w[None], 0)[0], np.take_along_axis(s, w[None], 0)[0]


# ---------------------------------------------------------------- shapes
def tube(line, put, sides, step=.5, tip=False):
    """a round stem of flat sides. line: world places and radii; put(corners, uv, texture)"""
    L = bend(line, 8)
    long = np.r_[0, np.cumsum(np.linalg.norm(np.diff(L[:, :3], axis=0), axis=1))]
    n = max(3, round(long[-1] / step))
    turn = np.r_[0, np.cumsum(np.linalg.norm(np.diff(np.gradient(L[:, :3], long, axis=0), axis=0), axis=1))]
    way = long / step + turn / math.radians(20)                                             # more rings where it bends
    n = max(4, round(way[-1]))
    s = np.interp(np.linspace(0, way[-1], n + 1), way, long)
    C = np.stack([np.interp(s, long, L[:, i]) for i in range(4)], 1)
    T = np.gradient(C[:, :3], s, axis=0)
    a, rings = unit(np.cross(T[0], (.3, .1, 1))), []
    for c, t in zip(C, T):
        a = unit(a - t * (a @ t) / (t @ t))
        b = unit(np.cross(t, a))
        rings.append([c[:3] + (a * math.cos(w) + b * math.sin(w)) * c[3] for w in np.arange(sides) * 2 * math.pi / sides])
    mean = 32 * float(np.median(C[:, 3])) * math.sin(math.pi / sides)                      # neighbours' fibres meet where the stem is as thick as it mostly is
    down = np.zeros(sides)                                                                   # each side counts its own way: the inside of a bend is shorter
    for i in range(n):
        w0, w1 = (32 * C[m][3] * math.sin(math.pi / sides) for m in (i, i + 1))
        mid = (C[i, :3] + C[i + 1, :3]) / 2
        for k in range(sides):
            m = (k + 1) % sides
            q = [rings[i][m], rings[i][k], rings[i + 1][k], rings[i + 1][m]]
            out = unit(sum(q) / 4 - mid)
            v0 = down[k] % 64
            v1 = v0 + np.linalg.norm(q[2] + q[3] - q[0] - q[1]) * 8
            down[k] += v1 - v0
            u = (-k * mean) % 64 + 16
            put(q[::-1], [(u - w1 / 2, v1), (u + w1 / 2, v1), (u + w0 / 2, v0), (u - w0 / 2, v0)], f'stem{shade(out)}', 128, out)


def shade(n):
    return int(np.clip(round((SHADES - 1) * (.5 + .56 * float(n @ LIGHT))), 0, SHADES - 1))


def leaf(place, size, put, name):
    """two bent sheets and the edge between them. place: the leaf's own measure (along, across, high) to the world"""
    n, k = leaf_side(size), 16 * size
    P, T = np.array(LEAF['points']), LEAF['triangles']
    uv = [((x - LEAF['low'][0]) * k + 1, (y - LEAF['low'][1]) * k + 1) for x, y, _, _ in P]
    top, low = ([place((x, y, h + z * t)) for x, y, h, t in P] for z in (.5, -.5))
    up = unit(place((0, 0, 1)) - place((0, 0, 0)))
    for a, b, c in T:
        put([top[a], top[b], top[c]], [uv[a], uv[b], uv[c]], f'leaf{name}', n, up)
        put([low[a], low[b], low[c]], [uv[a], uv[b], uv[c]], f'under{name}', n, -up)
    for ring in LEAF['rings']:
        s = 0.0
        for a, b in zip(ring, ring[1:] + ring[:1]):
            w = np.linalg.norm(top[a] - top[b]) * 16
            if s + w > n - 1:
                s = 0.0
            r = edge_rows(size)
            h = min(r - .5, np.linalg.norm(top[a] - low[a]) * 16)
            put([top[b], top[a], low[a], low[b]], [(s + w, n - r), (s, n - r), (s, n - r + h), (s + w, n - r + h)], f'leaf{name}', n, None)
            s += w


def leaf_size(size, v):
    """tenths of a block to SR2's one: leaves of about one size share a picture"""
    return round(size * v['size'], 1)


def plant(kind, foot, size, turn=np.eye(3), cells=None, solid=None):
    """{cell: (its faces, what of its 4 x 4 x 4 small cubes is solid)} of one plant, or with those of the plants before it.
    foot: where the model's origin stands; turn: its directions"""
    cells, solid = {} if cells is None else cells, {} if solid is None else solid
    turn = np.asarray(turn, float)
    to = lambda q: np.asarray(foot, float) + turn @ np.asarray(q, float) * size

    def put(corners, uv, picture, side, out):
        corners = [np.asarray(c, float) for c in corners]
        n = np.cross(corners[2] - corners[0], corners[-1] - corners[1]) if len(corners) == 4 else np.cross(corners[1] - corners[0], corners[2] - corners[0])
        if np.linalg.norm(n) < 1e-7:
            return
        if out is not None and n @ out < 0:
            corners, uv = corners[::-1], uv[::-1]
        c = tuple(int(v) for v in np.floor(sum(corners) / len(corners)))
        cells.setdefault(c, []).append({'corners': [[round(float(v), 2) for v in (q - c) * 16] for q in corners], 'uv': [[round(float(a / side), 4), round(float(b / side), 4)] for a, b in uv],
                                        'texture': '#' + picture})

    def fill(points):
        for q in np.unique(np.floor(points * 4).astype(int), axis=0):
            c, b = q // 4, q % 4
            solid[tuple(int(v) for v in c)] = solid.get(tuple(int(v) for v in c), 0) | 1 << int(b[0] + 4 * b[2] + 16 * b[1])

    def stem(S, sides, **more):
        S = [(*to(q[:3]), q[3] * size) for q in S]
        tube(S, put, sides, **more)
        L = bend(S, 24)
        for q in L[::2]:
            g = np.arange(-q[3], q[3] + .01, .125)
            b = np.stack(np.meshgrid(g, g, g), -1).reshape(-1, 3)
            b = b[np.linalg.norm(b, axis=1) <= max(q[3] * .92, .05)]
            if len(b) and q[3] > .1:
                fill(q[:3] + b)
    for S in SHAPES[kind]['stems']:
        thick = max(q[3] for q in S[2:]) * size
        stem(S, 10 if thick > .42 else 8 if thick > .23 else 6, step=.5 if thick > .42 else .35)
    a, b, n = (np.array(LEAF[k]) for k in ('along', 'across', 'normal'))
    for v in SHAPES[kind]['leaves']:
        big = leaf_size(size, v)
        o, M = np.array(v['middle']), np.array(v['turn'])
        place = lambda q: to(o + M @ (a * q[0] + b * q[1] + n * q[2]) * big / size)
        leaf(place, big, put, round(big * 10))
        P = np.array(LEAF['points'])
        w = np.array([(i, j, 8 - i - j) for i in range(9) for j in range(9 - i)]) / 8
        fill(np.array([place(q) for t in LEAF['triangles'] for q in w @ P[t][:, :3]]))
    return {c: (cells.get(c, []), solid.get(c, 0)) for c in sorted(set(cells) | set(solid))}


# ---------------------------------------------------------------- the block
def parts():
    """[(faces, solid)], {building: {cell: part}}. The plants of one building are cut up together: two that pass one cell share it."""
    out, where = [], {}
    for name, all_ in PLACES.items():
        cells, solid = {}, {}
        for kind, foot, size, turn in all_:
            both = plant(kind, foot, size, turn, cells, solid)
        where[name] = {}
        for c, v in both.items():
            where[name][c] = len(out)
            out.append(v)
    return out, where


_where = {}


def cells(building):
    """{cell: block state} of a building's plants, in the world's places"""
    if not _where:
        _where.update(json.load(open(os.path.join(HERE, 'curl_plants_parts.json'), encoding='utf-8')))
    return {(x, y, z): f'mcslime:{NAME}[part={n}]' for x, y, z, n in _where[building]}


SOFT = re.compile(r'light\[|tuft|ivy|poppy|pebbles|petal|bush|cypress_leaves|lily')            # what gives way to a plant
_full = {}
MEETS = os.path.join(HERE, 'curl_plant_meets.json')     # {building: [[x, y, z, the trim or slab in a plant's cell]]}, written by the buildings' scripts


def full(state):
    """a whole cube, which hides what of a plant is inside it"""
    name = state.split('[')[0].split(':')[-1]
    if name not in _full:
        f = os.path.join(RES, 'blockstates', name + '.json')
        _full[name] = not re.search('trim|pane|glass|stair|slab|lamp|pot|chain|water|ring|door|tree|vine|log|collector|head', name) and os.path.exists(f)
    return _full[name]


def grow(G, building, keep=(), inside=lambda p: True):
    """the building's plants into G, last of all: stone hides what is in it, small things give way, bars and panes stay. What was in the way"""
    met, both = {}, {}
    for q, state in cells(building).items():
        was = G.get(q)
        name = (was or '').split('[')[0].split(':')[-1]
        if q in keep or not inside(q):
            met.setdefault('kept free', []).append(q)
        elif was is None or SOFT.search(was):
            G[q] = state
        elif 'water[' in was:
            G[q] = state[:-1] + ',waterlogged=true]'
        elif name == 'labyrinth_copper_trim' or name.endswith('_slab') and 'double' not in was:
            both[q] = was
            G[q] = state
        else:
            met.setdefault('stone' if full(was) else name, []).append(q)
    old = json.load(open(MEETS, encoding='utf-8')) if os.path.exists(MEETS) else {}
    old[building] = [[*q, v] for q, v in sorted(both.items())]
    with open(MEETS, 'w', encoding='utf-8', newline='\n') as f:
        f.write('{\n' + ',\n'.join(f'"{b}": ' + json.dumps(v, separators=(',', ':')) for b, v in sorted(old.items())) + '\n}\n')
    return met


def beside(state, book, trims):
    """what already stands in a plant's cell, drawn by the plant's part: (elements, {slot: texture}, the slots that lie on the world)"""
    if 'copper_trim' in state:
        els = json.loads(book[int(re.search(r'part=(\d+)', state)[1])].replace("'", '"'))
        used = {e['texture'][1:] for e in els if 'uv' in e} | {f['texture'][1:] for e in els for f in e.get('faces', {}).values()}
        return els, {k: trims['textures'][k] for k in used}, used & set(trims.get('laid', ()))
    name = state.split('[')[0].split(':')[-1]
    picture = json.load(open(os.path.join(RES, 'models/block', name + '.json'), encoding='utf-8'))['textures']['side']
    y = 8 if 'type=top' in state else 0
    at = {'texture': '#' + name}
    box = {'from': [0, y, 0], 'to': [16, y + 8, 16], 'faces': {k: at | {'uv': [0, 0, 16, 16] if k in ('up', 'down') else [0, 8 - y, 16, 16 - y]} for k in ('up', 'down', 'north', 'south', 'east', 'west')}}
    return [box], {name: picture}, set()


def write():
    P, where = parts()
    folder = os.path.join(RES, 'textures/block')
    tex = {}
    for k in range(SHADES):
        tex[f'stem{k}'] = stem_picture(k)
    for size in sorted({leaf_size(q[2], v) for all_ in PLACES.values() for q in all_ for v in SHAPES[q[0]]['leaves']}):
        tex[f'leaf{round(size * 10)}'], tex[f'under{round(size * 10)}'] = leaf_picture(size, False), leaf_picture(size, True)
    for k, a in tex.items():
        a = np.clip(np.round(a), 0, 255).astype('u1')
        Image.fromarray(a).save(os.path.join(folder, f'{NAME}_{k}.png'))
    names = {k: f'mcslime:block/{NAME}_{k}' for k in tex}
    laid = set()
    if os.path.exists(MEETS):                                                    # run this again after a building's script has written its list
        trims = json.load(open(os.path.join(RES, 'blockstates/labyrinth_copper_trim.json'), encoding='utf-8'))
        for b, rows in json.load(open(MEETS, encoding='utf-8')).items():
            for x, y, z, state in rows:
                n = where[b].get((x, y, z))
                if n is None:                                                    # the plant has been moved since: run the building's script
                    continue
                els, more, on = beside(state, trim.book(), trims)
                solid = trim.mask(els)
                els = [e for e in els if not any(f['texture'].startswith('#glass') for f in e.get('faces', {}).values())]   # the window's own glass goes on past the plant (glass_weld, glass_gaps)
                P[n] = P[n][0] + els, P[n][1] | solid
                names |= more
                laid |= on
    text = [json.dumps(f, separators=(',', ':')).replace('"', "'") for f, _ in P]
    with open(os.path.join(RES, 'blockstates', NAME + '.json'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('{"neoforge:definition_type": "mcslime:parts", "property": "part",\n"textures": ' + json.dumps({'particle': names['stem4']} | names)
                + (',\n"laid": ' + json.dumps(sorted(laid)) if laid else '') + ',\n"parts": [\n' + ',\n'.join(f'"{t}"' for t in text) + '\n]}\n')
    rows = [''.join(f'{m:016x}' for _, m in P[i:i + 6]) for i in range(0, len(P), 6)]
    java = ['package com.pryuan.mcslime.block;', '', '/** Written by scripts/sr2/curl_plants.py: what each part of {@link LabyrinthCurlPlantBlock} fills. */', 'final class LabyrinthCurlPlantData {',
            '    /** 16 hex digits a part: a bit for each of its 4 x 4 x 4 small cubes, x fastest, then z, then y. */', '    static final String SOLID = ""']
    java += [f'            + "{r}"' for r in rows]
    java[-1] += ';'
    java += ['', '    private LabyrinthCurlPlantData() {}', '}', '']
    with open(os.path.join(HERE, '../../src/main/java/com/pryuan/mcslime/block/LabyrinthCurlPlantData.java'), 'w', encoding='utf-8', newline='') as f:
        f.write('\r\n'.join(java))
    json.dump({n: [[*c, k] for c, k in w.items()] for n, w in where.items()}, open(os.path.join(HERE, 'curl_plants_parts.json'), 'w', newline='\n'), separators=(',', ':'))
    print(NAME, len(P), 'parts,', sum(len(f) for f, _ in P), 'faces, the most in one', max(len(f) for f, _ in P), {n: len(w) for n, w in where.items()})


if __name__ == '__main__':
    write()
