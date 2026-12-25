"""The labyrinth's bronze door (SR2 labyDoorSolid_bronze): a stone arch in a wall two blocks thick, shut by one leaf of dark bronze.

Step 0:
  what      the way out of the switch room's well, to the long road and the core: shut until the switch far above it is pressed, then the leaf goes
            down behind the sill and stays there; one walks through the arch
  made of   the arch: the tower's own pale stone, matt, worn light along both its edges; the leaf: cast bronze gone dark, plum brown with a
            little red and a little verdigris, half round bars raised on it; the sill: lilac grey stones with moss along the leaf
  like      an old church's bronze door in its stone arch; the bars like bent organ pipes
  vanilla   polished_andesite (soft stone), exposed_copper (the bronze's few warm steps, much darker), mossy_cobblestone (moss in clumps)
  frames    the user's play5 seg_001 2:54 - 2:57: the shut door from outside, from the left, the right and near by; play4: the empty arch from afar
  shape     SR2's mesh at 70 %, px: arch 28.4 - 41.2 round a point 37 over the floor, 3 before the wall, its edges cut off; leaf's band 22.2 - 31.6,
            its front 4 behind the arch's; the bars 4.4 wide and 2.4 high: two bent outwards at 26, 6.9 from the middle, two smaller ones at 10, 13.5
            from the middle, half a ring hanging from the band's top; the sill 84 wide, 6 high, 5 before the arch. Both sides are alike
  chosen    the way the leaf opens (SR2's own was in no recording): down, as the round door and the copper gate do

All in px: x from the door's middle, y from the hole's foot, z = 0 in the middle of the wall, the front to +z (the wall's front is 16).

Writes textures/block/labyrinth_bronze_door.png, models/block/labyrinth_bronze_door/ (shut_<part>, open_<part>, empty), the block state
(LabyrinthBronzeDoorBlock; what of the wall round the arch lies in the door's cells comes from the stone beside it, DoorInWallModel), the
item, and models/part/labyrinth_bronze_door_leaf for the renderer that draws the leaf on its way down.

Usage: python -I docs/art_spec_v7/labyrinth/build_bronze_door.py [--check] [--to <assets folder>]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit  # noqa: E402
from sky_kit import STEP, T16, El, Thing, fine, flicker, hexes, num, rot, save, within  # noqa: E402

NAME = 'labyrinth_bronze_door'
FOOT = -32.0                                                   # the hole's foot in the kit's px: the door's middle, 40 over it, lies at 8 8 8
WALL, FRONT = 16.0, 19.0                                       # half the wall, the arch's front
ARCH, IN, OUT = 37.0, 28.4, 41.2                               # the arch: its middle's height, its inner and its outer edge
SILL = 6.0
LEAF = 11.0                                                    # the leaf's middle lies this far before the wall's
BAND, BACK, RIM = 22.2, 24.2, 30.0                             # the leaf's band: where it begins, where it is flat, its edge in the arch's groove
HIGH, LOW, FLAT = 3.4, 2.1, 1.0                                # half as thick: the leaf at a bar's top, where the bar begins to slope, between the bars
WIDE, TOP = 2.2, 0.9                                           # half a bar's width, and half its flat top's
MORE = 0.12

STONE = hexes('#8f8d96', '#a19fa8', '#b3b1b9', '#c0bdc4', '#c8c6cd', '#d1ced5', '#dad7dd', '#e4e1e6', '#ece8e8')      # labyrinth_sky_smooth's own, and a worn edge
LILAC = hexes('#5a556d', '#6d6782', '#7f7994', '#8f89a3', '#9c95ae', '#aaa3bb', '#bbb2c8', '#cfc4d6', '#e4d8e2')      # the round door's stone
MOSS = hexes('#45463a', '#555741', '#666949', '#787b53', '#8a8d5f', '#9d9f6f', '#b1b184', '#c5c39c', '#d8d3b5')
# the bronze as the recordings show it: H 340 - 356, S 0.25 - 0.35, V 0.38 - 0.44; its verdigris is hardly green, S 0.07 - 0.11
PLUM = hexes('#33262c', '#43323a', '#553f46', '#674c51', '#785a5c', '#8b6b67', '#a07f75', '#bc9c8a', '#dabfa6')
RUST = hexes('#38242a', '#492f34', '#5c3b3f', '#6f484a', '#825754', '#956962', '#a97e71', '#c39b86', '#dfbea3')
JADE = hexes('#2c2d31', '#3a3d40', '#494e4f', '#595f5d', '#6a716c', '#7d857d', '#939b90', '#b0b5a6', '#d0d1bf')

rad = math.radians
at_ = lambda x, y, z: np.array([8 + x, y + FOOT, 8 + z])


def put(out, c, size, m, mat, faces, tag, a=0.0, rm=0.0, of=(0.0, ARCH)):
    e = El(c, size, m, mat, faces, tag=tag)
    e.true, e.a, e.rm, e.round = True, a, rm, of
    out.append(e)
    return e


def bars(spans, r0, r1, z0, z1, tag, faces, mat, of=(0.0, ARCH), flush=False, ends=False):
    """Bars round of, r0 to r1 from it. spans: (degrees clockwise from the top, from, to along the bar) or degrees alone, for one of sixteen sides. Every
    other one's front and back lie deeper, so that no two that overlap lie in one plane; ends: the others' ends close the hair between them."""
    out, w = [], r1 * T16
    for s in spans:
        a, t0, t1 = s if isinstance(s, tuple) else (s, -w, w)
        t0, t1 = -w if t0 is None else t0, w if t1 is None else t1
        d = 0.0 if flush else STEP * (round(a / 22.5) % 2)
        m = rot(z=-a)
        put(out, at_(*of, 0) + m @ np.array([(t0 + t1) / 2, (r0 + r1) / 2, 0]) + np.array([0, 0, (z0 + z1) / 2]), (t1 - t0, r1 - r0, z1 - z0 - 2 * d), m, mat,
            faces + ' east west' * (ends and not d), tag, a, (r0 + r1) / 2, of)
    return out


def slopes(spans, r0, z0, r1, z1, tag, mat, of=(0.0, ARCH)):
    """The slanted faces from r0, z0 to r1, z1 of such bars, looking to the front, and a hair more at both edges: no slit there."""
    # every other one lies STEP deeper, so the line where two meet lies half a px beside the middle: those that look inwards reach on under each other
    out, w = [], max(r0, r1) * T16 + 0.55 * (z1 > z0)
    tr, tz = r1 - r0, z1 - z0
    ln = math.hypot(tr, tz)
    r0, z0, r1, z1, ln = r0 - MORE * tr / ln, z0 - MORE * tz / ln, r1 + MORE * tr / ln, z1 + MORE * tz / ln, ln + 2 * MORE
    n = np.array([0.0, -tz, tr]) / math.hypot(tr, tz)
    for s in spans:
        a, t0, t1 = s if isinstance(s, tuple) else (s, -w, w)
        t0, t1 = -w if t0 is None else t0, w if t1 is None else t1
        m = rot(z=-a)
        c = np.array([(t0 + t1) / 2, (r0 + r1) / 2, (z0 + z1) / 2 - STEP * (round(a / 22.5) % 2)]) - 0.5 * n
        put(out, at_(*of, 0) + m @ c, (t1 - t0, ln, 1), m @ rot(x=math.degrees(math.atan2(-n[1], n[2]))), mat, 'south', tag, a, (r0 + r1) / 2, of)
    return out


def box(x0, x1, y0, y1, z0, z1, tag, faces, mat, lean=0.0):
    out = []
    put(out, at_((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2), (x1 - x0, y1 - y0, z1 - z0), rot(y=lean), mat, faces, tag)
    return out


def turned(els, z=0.0):
    """The same things on the other side, half a turn about the upright line at z, with the same texels."""
    out = []
    for e in els:
        c = El((16 - e.c[0], e.c[1], 16 + 2 * z - e.c[2]), 2 * e.h, rot(y=180) @ e.m, e.mat, ' '.join(e.faces), tag=e.tag + '_b')
        c.true, c.a, c.rm, c.round, c.of = True, -e.a, e.rm, e.round, e
        out.append(c)
    return out


def legs(foot, of=ARCH):
    """Both straight sides of an arch, from its round part down to foot: along a bar, + is down on the right side and up on the left."""
    return [(90, None, of - foot), (-90, foot - of, None)]


HALF = [22.5 * i for i in range(-3, 4)]                        # the round part between them


def frame():
    s = HALF + legs(SILL - 0.5)
    front = bars(s, IN + 2, OUT - 3, FRONT - 1, FRONT, 'arch', 'south', 'wall', ends=True) + slopes(s, OUT - 3, FRONT, OUT, WALL + 0.05, 'outside', 'wall') \
        + slopes(s, IN, FRONT - 1.95, IN + 2, FRONT, 'inside', 'wall') + bars(s, IN, IN + 1, 0, FRONT - 1.95, 'way', 'down', 'wall', flush=True)
    # its stones: the outer two lean by a hair, for the game lights a side that lies exactly along the blocks, outside its own cell, like the next
    # cell, here the inside of the wall
    x = (-42, -20.5, -1.5, 19.5, 42)
    for i, (a, b) in enumerate(zip(x, x[1:])):
        side = (' west east', '', ' west east', ' east')[i]
        front += box(a, b, 0, SILL - 0.3 * (i % 2), 13.5, 24 - 0.4 * (i % 2), 'sill', 'south up' + side, 'wall', 0.2 * bool(side))
    return front + turned(front) + box(-29, 0, 0, SILL - 0.45, -14, 14, 'step', 'up', 'wall') + box(0, 29, 0, SILL - 0.45, -14, 14, 'step', 'up', 'wall')


def pipe(spans, r, of):
    """A half round bar on either side of the leaf, r px from the point it bends round."""
    front = slopes(spans, r + TOP, LEAF + HIGH, r + WIDE, LEAF + LOW, 'curve', 'copper', of) + slopes(spans, r - WIDE, LEAF + LOW, r - TOP, LEAF + HIGH, 'curve', 'copper', of)
    return bars(spans, r - TOP, r + TOP, LEAF - HIGH, LEAF + HIGH, 'top', 'south north', 'copper', of) \
        + bars(spans, r - WIDE, r + WIDE, LEAF - LOW, LEAF + LOW, 'root', 'up down', 'copper', of, flush=True) + front + turned(front, LEAF)


def leaf():
    s = HALF + legs(1)
    slope = slopes(s, BAND, LEAF + LOW + 0.1, BACK, LEAF + HIGH + 0.75, 'curve', 'copper')
    o = bars(s, BACK, RIM, LEAF - HIGH - 0.8, LEAF + HIGH + 0.8, 'band', 'south north', 'copper') + slope + turned(slope, LEAF) \
        + bars(s, BAND, BACK, LEAF - LOW, LEAF + LOW, 'root', 'down', 'copper', flush=True) + bars(HALF, RIM - 1, RIM, LEAF - HIGH - 0.8, LEAF + HIGH + 0.8, 'rim', 'up', 'copper', flush=True)
    for side in (-1, 1):
        for y, r in ((26, 15.6), (10, 9.0)):                   # the bars bend round points in the band's inner edge
            o += pipe([side * -22.5 * i for i in range(4)] + [(90, None, y - 1) if side < 0 else (-90, 1 - y, None)], r, (side * 22.5, y))
    o += pipe([180, 157.5, -157.5, 135, -135, 112.5, -112.5], 8.35, (0.0, ARCH + BAND))
    # the plate behind them, its corners under the band
    for x, y0, y1 in ((23, 1, 33), (23, 33, 54), (14.6, 54, 60.5)):
        o += box(-x, x, y0, y1, LEAF - FLAT, LEAF + FLAT, 'plate', 'south north', 'copper')
    return o


STAYS = ('arch', 'outside', 'inside', 'way', 'sill', 'step')
stays = lambda e: e.tag.removesuffix('_b') in STAYS


# ------------------------------------------------------------------------------------------------ paint

class Door(Thing):
    def patch(self, cell, share, k=0):
        """-1, 0 or 1 in clumps that run on from face to face."""
        P = self.cv.pos + np.array([7.3, 3.1, 5.7]) * k
        q = [np.floor((P[..., i] + 0.37 * P[..., (i + 1) % 3]) / c).astype(np.int64) for i, c in enumerate((cell[0], cell[1], cell[0]))]
        v = (q[0] * 73856093) ^ (q[1] * 19349663) ^ (q[2] * 83492791) ^ (self.seed * 2654435761)
        r = ((v >> 5) & 0xFFFF) / 65535.0
        return np.where(r < share, 1.0, 0.0) - np.where(r > 1 - share, 1.0, 0.0)

    def paint(self):
        cv, N, m = self.cv, self.cv.nrm, self.cv.mask
        pad = self.els + [None]
        get = lambda f, none: np.array([none if e is None else f(e) for e in pad])[cv.owner]
        tags = np.array([e.tag for e in self.els] + [''], object)[cv.owner].astype(str)
        x, y, z = self.cv.pos[..., 0] - 8, self.cv.pos[..., 1] - FOOT, self.cv.pos[..., 2] - 8
        C, H, M = get(lambda e: e.c, np.zeros(3)), get(lambda e: e.h, np.ones(3)), get(lambda e: e.m, np.eye(3))
        L = np.einsum('...i,...ij->...j', self.cv.pos - C, M)
        out = L[..., 1] + get(lambda e: e.rm, 0.0)             # how far from the point a bar goes round, along the bar all the same
        is_ = lambda *t: np.isin(tags, t)
        patch = self.patch
        lit = -0.55 * N[..., 0] + 0.83 * N[..., 1]             # the light comes from the upper left
        front = np.abs(N[..., 2]) > 0.9
        self.cut = np.zeros(m.shape, bool)

        def tone(ramp, where, level):
            cv.paint_ramp(fine(ramp), m & where, 0, np.round(2 * np.broadcast_to(level, m.shape) + 1e-6).astype(int))

        # the arch: the wall's stone, a little darker, its cut edges worn light
        grain = 0.5 * patch((8, 5), 0.2) + 0.5 * patch((4, 3), 0.1, 2)
        w = is_('arch')
        tone(STONE, w & front, 3.2 + grain - np.select([out > OUT - 4, out < IN + 3], [0.7, 0.5], 0))
        tone(STONE, w & ~front, np.where(N[..., 1] > 0.5, 1.5, 7.6))   # the hair between two of its stones: the game darkens it, so that it shows no line
        chip = patch((3, 3), 0.12, 5) < 0
        side = np.abs(L[..., 1])                               # across the slanted edge
        w = is_('outside')
        tone(STONE, w, 6.8 + 0.9 * lit + 0.5 * patch((5, 3), 0.15, 3) - np.where(chip & (side > 0.8), 1.6, 0) - np.where((out > OUT - 1.55) & (lit < 0.2), 1.0, 0))
        w = is_('inside')
        tone(STONE, w, 6.9 + 0.6 * lit + 0.5 * patch((5, 3), 0.15, 4) - np.where(chip & (side > 0.6), 1.6, 0))
        w = is_('way')
        tone(STONE, w, 3.9 + grain - np.where(np.abs(z - LEAF) < HIGH + 1.6, 1.2, 0))
        # the sill: a light edge all round every stone, so that the joints are light too; moss next to the leaf
        w = is_('sill', 'step')
        end = H[..., 0] - np.abs(L[..., 0]) < 1.0
        s = 4.0 + 0.5 * patch((6, 4), 0.2, 6) + 0.5 * patch((3, 2), 0.12, 7)
        tone(LILAC, w & ~front, s + 0.9 * (N[..., 1] > 0.5) - 0.4 * (np.abs(N[..., 0]) > 0.5) + np.where(is_('sill') & end & (N[..., 1] > 0.5), 1.2, 0)
             + np.where(is_('sill') & (z > 22.6), 1.4, 0))
        tone(LILAC, w & front, s - 0.5 + np.select([end, y > SILL - 1.3, y < 1], [2.0, 1.8, -1.0], 0))
        near = np.where(is_('step'), 0.9 - np.clip((np.abs(z - LEAF) - 5) / 26, 0, 1), 0.95 - np.clip((z - 17.5) / 6.5, 0, 1))
        grow = 0.5 + 0.28 * np.sin(x * 0.31 + 0.8) * np.sin(z * 0.27 + 2.0) + 0.25 * np.sin(x * 0.17 + z * 0.21) + 0.13 * patch((3, 3), 0.3, 8)
        moss = w & (N[..., 1] > 0.5) & (grow < near)
        tone(MOSS, moss, 4.2 + 0.7 * patch((4, 3), 0.25, 9) + 0.5 * patch((2, 2), 0.15, 10) - np.where(grow > near - 0.1, 0.8, 0))
        tone(MOSS, w & front & (y > SILL - 2.3 - patch((3, 9), 0.3, 11)) & (np.sin(x * 0.23 + 0.5) + 0.5 * np.sin(x * 0.61) > 0.55), 3.9 + 0.5 * patch((3, 2), 0.3, 12))

        # the bronze: plum brown, slow clouds of red and of verdigris in it, each with an edge between the two
        cloud = np.sin(x * 0.13 + 1.7) + np.sin(y * 0.11 + 0.6) + np.sin((x + y) * 0.083 + 2.9) + np.sin((x - 1.4 * y) * 0.097 + 0.4) + 0.4 * patch((4, 3), 0.25, 13)
        damp = np.sin(x * 0.21 + 4.0) + np.sin(y * 0.16 + 2.2) + np.sin((x - y) * 0.12 + 1.0) + 0.5 * patch((4, 3), 0.25, 14)
        rust, jade = cloud > 1.25, damp > 1.75
        mix = lambda a, b: [tuple((u + v) / 2 for u, v in zip(p, q)) for p, q in zip(a, b)]

        def bronze(where, level):
            tone(PLUM, where, level)
            tone(mix(PLUM, RUST), where & (cloud > 0.55), level)
            tone(RUST, where & rust, level)
            tone(mix(PLUM, JADE), where & (damp > 1.15), level)
            tone(JADE, where & jade, level)

        rub = 0.5 * patch((5, 3), 0.18, 15) + 0.5 * patch((3, 2), 0.08, 16)
        d = self.off(x, y)                                     # how far a place on the plate is from the next bar or the band
        bronze(is_('plate'), 2.9 + rub - np.select([d < 1.0, d < 2.2], [1.1, 0.5], 0) + 0.5 * (patch((9, 6), 0.2, 17) > 0))
        bronze(is_('band') & front, 3.3 + 0.5 * rub - np.select([out > IN - 1.2, out > IN - 2.3], [1.2, 0.5], 0) + np.where(out < BACK + 1, 0.9, 0))
        bronze(is_('top'), 3.9 + 0.6 * rub)
        bronze(is_('curve'), 3.6 + 2.0 * lit + 0.4 * rub + np.where((lit > 0.25) & (np.abs(L[..., 1]) < 0.6), 0.9, 0))
        bronze(is_('root'), 2.3 + 0.9 * lit)
        bronze(is_('rim'), 3.4 + 1.2 * N[..., 1] + rub - np.where(np.abs(z - LEAF) > HIGH - 0.2, -0.9, 0))
        cv.share_horizontal(0.45, 0.05, self.seed, m)

    @staticmethod
    def off(x, y):
        ax = np.abs(x)
        d = np.where(y > ARCH, BAND - np.hypot(x, y - ARCH), BAND - ax)
        for cy, r in ((26, 15.6), (10, 9.0)):
            d = np.minimum(d, np.where(y > cy, np.abs(np.hypot(ax - 22.5, y - cy) - r), np.abs(22.5 - ax - r)) - WIDE)
        return np.minimum(d, np.where(y < ARCH + BAND, np.abs(np.hypot(x, y - ARCH - BAND) - 8.35) - WIDE, 99))


# ------------------------------------------------------------------------------------------------ put together

CELLS = [(x, y, z) for z in (0, -1) for y in range(2, -3, -1) for x in range(-2, 3)]                # front layer first; z = 0: the wall's front block


def partner(e, els):
    """The leaf's box on the other side of its middle line: a box's back looks like that one's front."""
    return min((o for o in els if o.tag == e.tag), key=lambda o: np.abs(o.c - (16 - e.c[0], e.c[1], e.c[2])).sum() + abs((o.a + e.a + 180) % 360 - 180) + np.abs(o.h - e.h).sum())


def make():
    els = frame() + leaf()
    lent = {}
    for e in els:
        if getattr(e, 'of', None) is not None:
            for f in e.faces:
                lent[id(e), f] = e.of, f
        elif 'north' in e.faces:
            lent[id(e), 'north'] = partner(e, els), 'south'
    want = {id(e): list(e.faces) for e in els}
    own = [e for e in els if any((id(e), f) not in lent for f in e.faces)]
    for e in own:
        e.faces = [f for f in e.faces if (id(e), f) not in lent]
    t = Door(NAME, [], seed=3)
    t.els = own
    keep, sky_kit.drop_unseen = sky_kit.drop_unseen, lambda q: q
    t.bake()
    sky_kit.drop_unseen = keep
    n = {id(e): i for i, e in enumerate(own)}
    uv = {}
    for e in els:
        e.faces = want[id(e)]
        for f in e.faces:
            o, g = lent.get((id(e), f), (e, f))
            uv[id(e), f] = t.uv[n[id(o)], g]
    return els, uv, t


def model(els, uv):
    """{cell: model json}, each element in the nearest cell that can hold it."""
    out = {c: [] for c in CELLS}
    for e in els:
        for c in sorted(CELLS, key=lambda c: (np.abs(e.c - 8 - 16 * np.array(c) - (0, 0, 8)).max().round(3), c)):
            j = e.json(c, shift=-8)
            if all(-16 <= v <= 32 for v in j['from'] + j['to']) or (j := within(j)):
                break
        else:
            raise SystemExit(f'no cell holds {e.tag} {e.c} {e.h}')
        j['faces'] = {f: {'uv': uv[id(e), f], 'texture': '#0'} for f in e.faces}
        out[c].append(j)
    maps = {'0': f'mcslime:block/{NAME}', 'particle': f'mcslime:block/{NAME}'}
    return {c: {'ambientocclusion': False, 'textures': maps, 'elements': v} for c, v in out.items()}


def small(els, uv, k, whole=False):
    """In one piece, k times its size, the door's middle at 8 8 8: a model may not reach past -16..32 px."""
    o = []
    for e in els:
        c, h = 8 + k * (e.c - 8), k * e.h
        j = {'from': [num(v, 5) for v in c - h], 'to': [num(v, 5) for v in c + h]}
        t = [num(v) for v in sky_kit.euler(e.m)]
        if any(t):
            j['rotation'] = {'origin': [num(v, 5) for v in c], 'x': t[0], 'y': t[1], 'z': t[2]}
        if whole:
            j['shade_direction_override'] = 'up'
        j['faces'] = {f: {'uv': uv[id(e), f], 'texture': '#0'} for f in e.faces}
        o.append(j)
    return {'textures': {'0': f'mcslime:block/{NAME}', 'particle': f'mcslime:block/{NAME}'}, 'elements': o}


def state(there):
    """Which model each cell shows: on its way down and down the arch alone. A cell at the hole's edge also shows the stone beside it (DoorInWallModel)."""
    out = {}
    for y, facing in enumerate(('south', 'west', 'north', 'east')):
        for gate, kind in (('shut', 'shut'), ('sinking', 'open'), ('open', 'open')):
            for n, (i, j, _) in enumerate(CELLS):
                name = f'{kind}_{n}' if f'{kind}_{n}' in there else 'empty'
                m = {'model': f'mcslime:block/{NAME}/{name}'} | ({'y': 90 * y} if y and name != 'empty' else {})
                out[f'facing={facing},gate={gate},part={n}'] = {'type': 'mcslime:door_in_wall', 'door': m} if abs(i) == 2 or j == 2 else m
    return {'variants': out}


def item(m):
    show = lambda turn, up, size: {'rotation': turn, 'translation': [0, up, 0], 'scale': [size] * 3}
    return {'gui_light': 'front', 'display': {'gui': show([12, 25, 0], 0, 1.0), 'ground': show([0, 0, 0], 3, 0.6), 'fixed': show([0, 180, 0], 0, 1.0),
                        'thirdperson_righthand': show([75, 45, 0], 2.5, 0.6), 'firstperson_righthand': show([0, 45, 0], 0, 0.6)}, **m}


def files(made):
    els, uv, t = made
    out, there = {f'textures/block/{NAME}.png': t.rgba}, set()
    for kind, some in (('shut', [e for e in els if e.tag != 'rim']), ('open', [e for e in els if stays(e)])):
        for n, m in enumerate(model(some, uv).values()):
            if m['elements']:
                there.add(f'{kind}_{n}')
                out[f'models/block/{NAME}/{kind}_{n}.json'] = m
    out[f'models/block/{NAME}/empty.json'] = {'textures': {'particle': f'mcslime:block/{NAME}'}}
    out[f'models/part/{NAME}_leaf.json'] = small([e for e in els if not stays(e)], uv, 0.25)
    out[f'blockstates/{NAME}.json'] = state(there)
    out[f'models/item/{NAME}.json'] = item(small([e for e in els if e.tag != 'rim'], uv, 0.17, whole=True))
    out[f'items/{NAME}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{NAME}'}}
    return out


if __name__ == '__main__':
    made = make()
    fs = files(made)
    print(f'{NAME}: {made[2].tw}x{made[2].th} ({made[2].area():.0%} full)')
    for k in ('block/' + NAME + '/shut_', 'block/' + NAME + '/open_', 'part/', 'item/'):
        ms = [m for n, m in fs.items() if n.startswith('models/' + k)]
        print(f'  {k:32} {sum(len(m["elements"]) for m in ms)} elements, {sum(len(e["faces"]) for m in ms for e in m["elements"])} faces, {sum(1 for m in ms if m["elements"])} models with something in them')
    for s, some in (('shut', [e for e in made[0] if e.tag != 'rim']), ('leaf', [e for e in made[0] if not stays(e)])):
        bad = flicker(some)
        print(f'  {s}: {len(bad)} pairs of faces that would flicker', [(some[i].tag, f, some[j].tag, g, d, q) for i, f, j, g, d, q in bad[:12]])
    if save(fs, sys.argv[sys.argv.index('--to') + 1] if '--to' in sys.argv else None) and '--check' in sys.argv:
        raise SystemExit(1)
