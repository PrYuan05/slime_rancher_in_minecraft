"""Five old ornaments of the Grey Labyrinth anew, in SR2's shapes: textures, models, block states, item models.

Step 0. Shapes measured from SR2's meshes (metres there, px here: 16 a block), colours from the user's recording and SR2's sheets.
  labyrinth_capsule_lamp     labyLamp01b (1.04 x 1.97 m): an oval ring standing off the wall on an arm, a slim crystal in a cup at
                             its foot. As big as before (8 x 14 px, 6 deep): it stands in many buildings.
                             dull dark metal, the crystal lights the ring's inner sides / wrought iron, salt lamp / lantern
                             RPOdy1XP2WI 9:17:48, 9:10:07 (docs/art_spec_v7/references/labyrinth_entry)
  labyrinth_swirl_medallion  labyPipeConnectorWall_02 (9.67 x 9.67 x 1.76 m) made small: a disc with four round ears, a raised ring,
                             a boss with one arm of the swirl. 14 x 14 px as before.
                             weathered bronze gone green, soft / oxidized_copper / 7:41:05, 7:41:09
  giant_lily_pad             objLabyLilypad01 (5.71 x 5.96 x 0.75 m): five shallow lobes with a thick soft rim, 3 x 3 blocks.
                             leaf, teal with pale veins / Victoria water lily / lily_pad
  terrarium_display          labyPlanter_glass03 (6.81 x 7.77 m) in one block: a bell jar on a round stone foot with a bronze band;
                             in it one of the greenhouse's round trees, small (RPOdy1XP2WI part 2, waterworks_ref 002_282).
                             pale stone, clear glass / Wardian case / glass
  prisma_core_trophy         no such thing in SR2: a turned brass stand in the manner of the labyrinth's, four claws round the gem
                             that PrismaCoreTrophyRenderer draws. brass strips on stone / a monstrance / gold_block, lantern

Usage: python docs/art_spec_v7/labyrinth/build_ornaments.py [--check] [--out DIR]
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit as K  # noqa: E402
from sky_kit import ASSETS, STEP, El, Thing, box, flicker, hexes, rot, save  # noqa: E402

GREEN = hexes('#142c2c', '#1d3d3c', '#2b544e', '#3c6a5f', '#4e8171', '#639883', '#7fb098', '#a2c9b0', '#c9e2c9')
LEAF = hexes('#123f4c', '#17505a', '#1c6266', '#217470', '#298679', '#379a87', '#4fb098', '#76c6ab', '#a6dcc2')
BRASS = hexes('#401813', '#5e2d20', '#804930', '#a36c41', '#b58050', '#c7945a', '#d9af70', '#e6c081', '#f7e6b2')
BRONZE = hexes('#4a211c', '#6b3325', '#87452f', '#a15a37', '#bf7a45', '#d08a4b', '#e09a50', '#f0b05e', '#fbbf6a')     # the greenhouse's
GLASS = hexes('#c3cbe6', '#cfd5ea', '#dbdeed', '#e6e9f3', '#f1f4fa', '#fafcff')
TREE = hexes('#33467c', '#3e5a94', '#4a6fa3', '#4f86a0', '#4f9590', '#5ba383', '#74b37c', '#97c680')                 # SR2's greenhouse trees: blue below, green on top
TURF = hexes('#1d4f5e', '#266069', '#317376', '#418987', '#58a096', '#7bb9a6')
BARK = hexes('#5a3038', '#71403d', '#8a5244', '#a4674f', '#bd8061')
K.MATS.update({'green': (GREEN, -0.6, 3.0, 1.0, 0.35), 'leaf': (LEAF, -0.6, 3.0, 0.5, 0.0), 'brass': (BRASS, 0.2, 3.0, 1.2, 0.35),
               'bronze': (BRONZE, 0.0, 3.0, 0.9, 0.35), 'turf': (TURF, -2.4, 0.0, 0.0, 0.0), 'tree': (TREE, -1.0, 0.0, 0.0, 0.2),
               'bark': (BARK, -1.6, 0.0, 0.0, 0.3), 'glass': (GLASS, -1.6, 0.0, 0.0, 0.0)})
CLEAR, SHINE, FOOT = 56, 130, 120                         # of 255: how much of a pane is there, of a facet that catches the light, and of the glass's thick foot
MEET = 0.002                                               # px that neighbours round a corner reach past it


def bar(c, size, m, mat, faces, tag='', ends=None):
    """A box that need not be whole px wide: its texels stay 16 a block (see El.true)."""
    e = El(c, size, m, mat, faces, tag=tag)
    e.true, e.ends = True, ends
    return e


def ring(n, r0, r1, y0, y1, mat, faces='south up east west', tag='', x=8.0, z=8.0, odd=1, like=(0.0, 1.0, 0.0)):
    """n plates round an upright line, r1 to their flats, that just meet at the corners; every other one is STEP shorter
    (odd 1: the second, fourth...; 0: the first, third...), and the sides of the longer ones close that step,
    lit like their tops (seen from above) or like their fronts."""
    out = []
    for k in range(n):
        m, lo, hi = rot(y=360 / n * k), y0 + STEP * (k % 2 == odd and 'down' in faces), y1 - STEP * (k % 2 == odd and 'up' in faces)
        out.append(bar(m @ np.array([0, 0, (r0 + r1) / 2]) + np.array([x, (lo + hi) / 2, z]), (2 * r1 * math.tan(math.pi / n) + 2 * MEET, hi - lo, r1 - r0), m, mat,
                       ' '.join(f for f in faces.split() if k % 2 != odd or f not in ('east', 'west')), tag, like))
    return out


def wheel(n, r0, r1, z0, z1, mat, faces='south up down east west', tag='', x=8.0, y=8.0, only=None):
    """The same round a line that runs out of the wall; angles from the top towards +x. Every other one is STEP thinner."""
    out = []
    for k in range(n) if only is None else only:
        a, lo, hi = 360 / n * k, z0 + STEP * (k % 2 and 'north' in faces), z1 - STEP * (k % 2)
        t, rm = math.radians(a), (r0 + r1) / 2
        out.append(bar((x + rm * math.sin(t), y + rm * math.cos(t), (lo + hi) / 2), (2 * r1 * math.tan(math.pi / n) + 2 * MEET, r1 - r0, hi - lo), rot(z=-a), mat, faces, tag, (0.0, 0.0, 1.0)))
    return out


def under(r, mat, tag, y=0.0, z=8.0, up=False):
    """What closes a round thing from below at height y (up: from above): four bars across each other, STEP apart."""
    s = -1 if up else 1
    return [bar((8, y + s * STEP * (k + 0.5), z), (2 * r, STEP, 2 * r * math.tan(math.pi / 8)), rot(y=45 * k), mat, 'up' if up else 'down', tag) for k in range(4)]


def plate(y0, r0, y1, r1, n, k, mat, tag, wide=0.5, z=8.0, faces='south'):
    """One of n leaning plates that stand round x = 8 and z, from height y0 and radius r0 to y1, r1. wide: where along it its
    width is right (0 the foot, 1 the top): a box has no slanted sides, so it is where the radius is large."""
    ln, lean = math.hypot(y1 - y0, r0 - r1), math.degrees(math.atan2(r0 - r1, y1 - y0))
    m = rot(y=360 / n * k) @ rot(x=-lean)
    c = rot(y=360 / n * k) @ (np.array([0, (y0 + y1) / 2, (r0 + r1) / 2]) + rot(x=-lean) @ np.array([0, 0, -0.5])) + np.array([8, 0, z])
    return bar(c, (2 * (r0 + (r1 - r0) * wide) * math.tan(math.pi / n) + 2 * MEET, ln, 1), m, mat, faces, tag)


def lamp():
    z, top, low = 4.0, 11.0, 6.6                           # the ring's middle before the wall, its two centres
    side = 4 * math.tan(math.pi / 16)
    e = [bar((x, (8.4 + top + side) / 2, z), (2, top + side - 8.4, 2), rot(), 'metal', 'south north east west', 'ring') for x in (5, 11)]
    e[0].seams = e[1].seams = (True, True)
    e += wheel(16, 2, 4, z - 1, z + 1, 'metal', 'south north up down east west', 'ring', y=top, only=range(-3, 4))
    e += wheel(16, 2.1, 4.3, z - 1.5, z + 1.5, 'metal', 'south north up down east west', 'sleeve', y=low, only=(5, 6, 10, 11))
    side = 4.3 * math.tan(math.pi / 16)
    e += [bar((8 + s * 3.25, (low - side + 8.6) / 2, z), (2.1, 8.6 - low + side, 3), rot(), 'metal', 'south north east west up', 'sleeve') for s in (-1, 1)]
    e[-1].seams = e[-2].seams = (False, True)
    q = z + 0.15
    e += ring(16, 1.1, 2.3, 1.3, 4.5, 'metal', 'south', 'cup', z=q) + under(2.3, 'metal', 'cup', 1.3, q)
    e += [plate(4.5, 2.3, 5.2, 1.3, 16, k, 'metal', 'rim', 0.0, q) for k in range(16)] + under(1.3, 'metal', 'rim', 5.2, q, True)
    e += ring(16, 0.8, 1.8, 0.5, 1.4, 'metal', 'south', 'heel', z=q) + under(1.8, 'metal', 'heel', 0.5, q)
    e += [bar((8, 3.1, (z - 1.6) / 2), (2.4, 1.8, z - 1.6), rot(), 'metal', 'east west up down', 'arm')]
    e += [El((8, 7.6, z), (2, 6, 2), rot(y=45), 'crystal', 'north south east west', tag='up'),
          bar((8, 10.6, z), (1.6, 1.6, 1.6), rot(y=20) @ rot(x=math.degrees(math.atan(math.sqrt(0.5)))) @ rot(z=45), 'crystal', 'north south east west up down', 'up'),
          bar((8, 10.5, z), (1.9, 0.2, 1.9), rot(y=45), 'crystal', 'up', 'up')]

    def tone(P, L, N, tags):                               # the light runs along the ring's outer edge
        r = np.hypot(P[..., 0] - 8, P[..., 1] - np.clip(P[..., 1], low, top))
        flat = np.abs(N[..., 2]) > 0.9
        return np.where(((tags == 'ring') | (tags == 'sleeve')) & flat, np.where(r > 3, 0.9, -0.5), 0) + np.where(tags == 'rim', 0.8, 0)
    return Thing('labyrinth_capsule_lamp', e, 1, [((8, y, z), 0.34) for y in (6, 8.5, 11)], seed=3, reach=3.2, extra=tone)


def medallion():
    e = wheel(16, 3.2, 5.4, 0, 1.7, 'green', 'south north up east west', 'disc') + [box(4.5, 11.5, 4.5, 11.5, 0.4, 0.5, 'green', 'south north', tag='bowl')]
    for q in range(4):                                     # the ears stand round a point 5 px from the middle
        x, y = 8 + 5 * math.sin(math.pi / 2 * q), 8 + 5 * math.cos(math.pi / 2 * q)
        for k, w in enumerate((0, 90, 45, -45)):
            m, ln = rot(z=-90 * q + w), 1.7 if w == 0 else 4    # the one along the ear ends under the disc
            lo, hi = 0.4 * (w == 90), 1.3 - STEP * k
            e.append(bar(np.array([x, y, (lo + hi) / 2]) + m @ np.array([0, (4 - ln) / 2, 0]), (4 * math.tan(math.pi / 8) + 2 * MEET, ln, hi - lo), m, 'green', 'south up down' + (' north' if w == 90 else '') + (' east west' if k < 3 else ''), 'ear', (0.0, 0.0, 1.0)))
    e += wheel(16, 3.0, 4.5, 0.4, 2.6, 'green', tag='ring')
    e += wheel(8, 0.95, 1.95, 0.6, 2.1, 'green', tag='swirl', only=(-4, -3, -2, -1, 0, 1, 2))
    e += [bar((10.32, 8.2, 1.15), (1.5, 1.0, 1.1), rot(z=-14), 'green', 'south up down', 'swirl', (0.0, 0.0, 1.0))]

    def tone(P, L, N, tags):
        r, front = np.hypot(P[..., 0] - 8, P[..., 1] - 8), N[..., 2] > 0.9
        t = np.where(front & (tags == 'bowl'), np.where(r < 0.9, -0.2, -1.6), 0.0)
        t = t + np.where(front & (tags == 'ring'), np.where(r > 4.0, 0.3, 1.0), 0) + np.where(front & (tags == 'swirl'), 1.0, 0)
        return t + np.where(front & (tags == 'disc'), -0.5, 0) + np.where(front & (tags == 'ear'), np.where(r > 6.1, 0.5, -0.2), 0)
    return Thing('labyrinth_swirl_medallion', e, 1, seed=5, extra=tone)


LOBES = ((12, 80), (87, 70), (155, 66), (222, 68), (291, 76))    # the pad's lobes: the way each one points, from +z towards +x, and how wide
FAR, NOTCH, SLIT = 23.6, 19.6, 3.6                                # px from the middle to a lobe's edge and to the notches, half a slit's degrees


def lobe(k):
    """The corners of lobe k's outline from notch to notch, seen from above (x, z)."""
    mid, wide = LOBES[k]
    h = wide / 2 - SLIT
    pts = [(-NOTCH * math.sin(math.radians(h)), NOTCH * math.cos(math.radians(h))), (-FAR * math.tan(math.radians(wide / 5.4)), FAR), (FAR * math.tan(math.radians(wide / 5.4)), FAR),
           (NOTCH * math.sin(math.radians(h)), NOTCH * math.cos(math.radians(h)))]
    c, s = math.cos(math.radians(mid)), math.sin(math.radians(mid))
    return [np.array([x * c + z * s, -x * s + z * c]) for x, z in pts]


def within_pad(x, z, less):
    """Which points lie in the pad's outline, less px from its edge."""
    ok = np.hypot(x, z) < NOTCH - 3.5
    for k in range(len(LOBES)):
        p = lobe(k)
        inside = np.ones(np.shape(x), bool)
        for i, (a, b) in enumerate(((p[0], p[1]), (p[1], p[2]), (p[2], p[3]), (p[3], (0, 0)), ((0, 0), p[0]))):
            d = np.array(b, float) - a
            inside &= ((x - a[0]) * d[1] - (z - a[1]) * d[0]) / np.linalg.norm(d) >= (less if i < 3 else -0.05)
        ok = ok | inside
    return ok


def lily():
    e = [El((8 + 16 * (j - 1), 1.0, 8 + 16 * (i - 1)), (16, 1, 16), None, 'leaf', 'up down', tag='plate') for i in range(3) for j in range(3)]
    for k in range(len(LOBES)):
        p = lobe(k)
        for i in range(3):
            d, mid = p[i + 1] - p[i], (p[i] + p[i + 1]) / 2
            m, low = rot(y=math.degrees(math.atan2(-d[1], d[0]))), (0.2, 0.0, 0.4)[i]
            for deep, y0, y1, over, tag in ((3.0, 0.3, 2.6, 0.3, 'rim'), (1.8, -0.4, 3.2, 0.7, 'crest')):      # a rounded rim: a wide low bar and a narrow high one
                e.append(bar(np.array([8 + mid[0], (y0 + y1) / 2 - low, 8 + mid[1]]) + m @ np.array([0, 0, -1.5]), (np.linalg.norm(d) + over, y1 - y0, deep), m, 'leaf', 'south north east west up down', tag))

    def tone(P, L, N, tags):
        x, z = P[..., 0] - 8, P[..., 2] - 8
        r, a = np.hypot(x, z), np.degrees(np.arctan2(x, z))
        near = lambda b: np.abs((a - b + 180) % 360 - 180)
        off = np.min([np.where(near(m + w / 2) < 60, np.radians(near(m + w / 2)) * r, 99) for m, w in LOBES], axis=0)      # px from the nearest notch's line
        up, t = (tags == 'plate') & (N[..., 1] > 0.5), np.zeros(r.shape)
        t = np.where(up & (off < 0.8), 2.0, np.where(up & (off < 1.9), -0.9, t))
        for m, w in LOBES:                                 # in each lobe a drop, pointed towards the middle, and its shadow
            q, b = (np.abs(near(m)) < w / 2) & up & (off >= 1.9), np.radians((a - m + 180) % 360 - 180) * r
            drop = lambda by, more: np.abs(b - by) < more + (w * 0.075) * np.sin(math.pi * np.clip((r - 4.5 + more) / (14.5 + 2 * more), 0, 1) ** 1.7)
            t = np.where(q & drop(0, 1.0) & (r > 4) & (r < 20), -1.2, t)
            t = np.where(q & drop(-0.4, 0.0) & (r > 5) & (r < 19), 0.5, t)
            t = np.where(q & (np.abs(b + 0.4) < 0.5) & (r > 7) & (r < 16.5), 1.4, t)
        t = np.where(up & (r < 2.4), 2.0, t)
        return t + np.where(tags == 'crest', 1.0, 0) + np.where((tags == 'plate') & (N[..., 1] < -0.5), 1.2, 0)
    return Pad('giant_lily_pad', e, 1, seed=7, extra=tone)


class Pad(Thing):
    def soft(self, cell, share):
        return super().soft((3, 2), 0.14)                  # no patches as big as tiles on so wide a leaf

    def bake(self):
        super().bake()
        P = self.cv.pos
        for r in self.rects:
            if self.els[r.cube.idx].tag == 'plate':
                inner = np.s_[r.py:r.py + r.ph, r.px:r.px + r.pw]
                keep = within_pad(P[inner][..., 0] - 8, P[inner][..., 2] - 8, 1.2)
                self.rgba[r.py - 1:r.py + r.ph + 1, r.px - 1:r.px + r.pw + 1, 3] = 255 * np.pad(keep, 1, mode='edge')
        self.cut[:] = self.rgba[..., 3] == 0
        return self

    def cells9(self):
        """{part: its elements' json}: every piece in the cell its middle lies in, or the nearest that can hold it."""
        out = {n: [] for n in range(9)}
        for n, e in enumerate(self.els):
            for part in sorted(out, key=lambda q: abs(e.c[0] - 8 - 16 * (q % 3 - 1)) + abs(e.c[2] - 8 - 16 * (q // 3 - 1))):
                j = e.json((part % 3 - 1, 0, part // 3 - 1))
                if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                    break
            else:
                raise SystemExit(f'no cell holds element {n}')
            j['faces'] = {f: {'uv': self.uv[(n, f)], 'texture': '#0'} for f in e.faces}
            out[part].append(j)
        return out


class Jar(Thing):
    """Its panes are see-through: a plain pale tone; one facet on two sides catches the light from the foot up over the dome, a thin line beside it."""
    def soft(self, cell, share):
        fine = super().soft((2, 2), 0.24)
        return np.where(np.isin(np.array([e.mat for e in self.els] + [''])[self.cv.owner], ('tree', 'turf')), 1.6 * fine, super().soft(cell, share))

    def bake(self):
        super().bake()
        P = self.cv.pos
        for r in self.rects:
            tag = self.els[r.cube.idx].tag
            if self.els[r.cube.idx].mat == 'glass':
                at = np.s_[r.py - 1:r.py + r.ph + 1, r.px - 1:r.px + r.pw + 1]
                y = np.pad(P[r.py:r.py + r.ph, r.px:r.px + r.pw, 1], 1, mode='edge'); mid = np.arange(r.pw + 2)[None] == 1 + r.pw // 2
                lit = (y > 4) & (y < 14) if tag == 'shine' else (y > 5) & (y < 9.4) & mid if tag == 'glint' else np.full(y.shape, tag == 'cap')
                self.rgba[at][..., 3] = np.where(lit, np.round(np.interp(y, (9.4, 14), (SHINE, SHINE * 0.6))), np.where(y < 3.4, FOOT, CLEAR))
                self.rgba[at][..., :3] = np.where((lit | (y < 3.4))[..., None], (248, 253, 253), (214, 228, 232))
        return self


def display():
    n = 16
    e = ring(n, 5.0, 7.2, 0, 1.7, 'stone', 'south up east west', 'foot') + under(7.0, 'stone', 'under')
    e += ring(n, 4.6, 6.8, 1.3, 2.6, 'bronze', 'south up east west', 'band', odd=0)
    for k in range(4):                                     # turf, a low mound
        e.append(bar((8, 2.4 + STEP * k, 8), (11.6, 0.8, 11.6 * math.tan(math.pi / 8) + 2 * MEET), rot(y=45 * k), 'turf', 'up east west', 'turf'))
    e += [bar((8.3, 3.8, 8), (2.4, 1.0, 2.2), rot(y=30), 'bark', 'north south east west up', 'root'), bar((8.1, 5.6, 8), (1.4, 4.4, 1.4), rot(y=30) @ rot(z=7), 'bark', 'north south east west', 'trunk')]
    for y0, y1, half, turn in ((7.0, 8.4, 2.3, 22.5), (8.0, 11.0, 3.5, 0), (8.2, 10.8, 3.5, 45), (10.4, 11.9, 2.9, 22.5), (11.4, 12.6, 1.7, 0)):
        e.append(bar((7.8, (y0 + y1) / 2, 8), (2 * half, y1 - y0, 2 * half), rot(y=turn), 'tree', 'north south east west up down', 'tree'))
    for x, z, turn, lean in ((4.6, 10.2, 20, 14), (11.4, 9.6, 65, -12), (9.6, 4.4, 40, 10), (5.4, 5.6, 5, -10)):
        e.append(bar((x, 3.6, z), (1.2, 1.8, 0.8), rot(y=turn) @ rot(z=lean), 'turf', 'north south east west up', 'tuft'))
    for q in e:
        q.keep = q.mat in ('turf', 'bark', 'tree')         # seen through the panes
    r, y = 6.4, 9.4                                        # the jar: a tube, and half a ball in three steps
    line = [(2.4, r), (y, r)] + [(y + r * math.sin(math.radians(a)), r * math.cos(math.radians(a))) for a in (23, 45, 65, 83)]
    for (y0, r0), (y1, r1) in zip(line, line[1:]):
        e += [plate(y0, r0, y1, r1, n, k, 'glass', {2: 'shine', 4: 'glint'}.get(k % 8, 'pane'), 0.0) for k in range(n)]
    e.append(bar((8, line[-1][0] - 0.3, 8), (1.5, 0.6, 1.5), rot(y=22.5), 'glass', 'up', 'cap'))

    def tone(P, L, N, tags):
        up = np.clip((P[..., 1] - 7.0) / 5.6, 0, 1)
        t = np.where(tags == 'tree', 4.6 * up - 1.6 - 1.4 * N[..., 1], 0) + np.where(tags == 'tuft', 1.2 * (P[..., 1] - 3.4), 0)
        return t + np.where((tags == 'turf') & (np.hypot(P[..., 0] - 8, P[..., 2] - 8) > 4.6), -0.8, 0)
    return Jar('terrarium_display', e, 1, seed=9, extra=tone)


def trophy():
    n = 16
    e = ring(n, 3.4, 5.2, 0, 1.8, 'stone', 'south up east west', 'foot') + under(5.05, 'stone', 'under')
    e += ring(n, 2.0, 4.1, 1.4, 3, 'brass', 'south up east west', 'band', odd=0)
    e += ring(8, 0.6, 1.45, 2.8, 6.6, 'brass', 'south', 'stem')
    for tag, y0, r0, y1, r1 in (('collar', 2.8, 2.5, 3.8, 1.2), ('bead', 3.9, 1.2, 4.6, 2.3), ('bead', 4.6, 2.3, 5.3, 1.2), ('cup', 5.7, 1.2, 6.6, 2.8), ('cup', 6.6, 2.8, 8.0, 3.6)):
        e += [plate(y0, r0, y1, r1, 16, k, 'brass', tag, float(r1 > r0), faces='south north up' if y1 == 8.0 else 'south') for k in range(16)]
    e += [bar((8, 7.2 - STEP * k, 8), (4.3, 0.6, 4.3), rot(y=45 * k), 'brass', 'up', 'floor') for k in range(2)]
    for k in range(4):                                     # four claws hold what floats above
        t = rot(y=45 + 90 * k)
        for lean, h, y, r in ((30, 3, 7.4, 3.9), (-4, 2, 9.9, 5.5)):
            e.append(bar(t @ (np.array([0, y, r]) + rot(x=lean) @ np.array([0, h / 2, -0.5])) + np.array([8, 0, 8]), (1.4 if lean > 0 else 1.0, h, 1), t @ rot(x=lean), 'brass', 'south north east west up' + (' down' if lean > 0 else ''), 'claw'))
    return Thing('prisma_core_trophy', e, 1, seed=11)


def shown(model, flat=False):
    """How an item is lit and held: its light is painted already, so the inventory lights it from the front (from the side it would be dark twice);
    in the hands and in a frame its front, or what lies flat its top, looks at the one who sees it."""
    d, lean = model['display'], 55 if flat else 0
    pose = lambda turn, scale, up=0, out=0: {'rotation': list(turn), 'translation': [0, up, out], 'scale': [scale] * 3}
    P = np.concatenate([(np.array(list(np.ndindex(2, 2, 2))) * (np.array(q['to']) - q['from']) + q['from'] - r.get('origin', 0)) @ rot(*(r.get(a, 0) for a in 'xyz')).T
                        + r.get('origin', 0) - 8 for q in model['elements'] for r in [{k: np.array(v) for k, v in q.get('rotation', {}).items()}]])
    d['firstperson_righthand'] = d['firstperson_lefthand'] = pose((lean, 315, 0), 0.45, 1)
    d['thirdperson_righthand'] = d['thirdperson_lefthand'] = pose((75, 225, 0), 0.4, 2.5)
    turn = (285, 180, 0) if flat else (0, 180, 0)
    back = float((P @ (rot(x=turn[0]) @ rot(y=turn[1])).T)[:, 2].max())            # the frame's back is 1 px behind the item's middle
    d['fixed'] = pose(turn, 1.0, out=round(0.8 - back, 2))
    return {'parent': model['parent'], 'gui_light': 'front', **{k: v for k, v in model.items() if k != 'parent'}}


def files():
    out, note = {}, []
    kept = json.loads((ASSETS / 'models/block/prisma_core_trophy_item.json').read_text(encoding='utf-8'))
    gem = [e for e in kept['elements'] if any(f['texture'] == '#gem' for f in e['faces'].values())]
    for t in (lamp(), medallion(), lily(), display(), trophy()):
        t.bake()
        hits, (els, faces) = flicker(t.els), t.counts()
        note.append(f'{t.name:28s} elements {els:3d}  faces {faces:3d}  atlas {t.tw}x{t.th}  flicker {len(hits)}')
        note += [f'    {t.els[i].tag} {f} / {t.els[j].tag} {g}  {d:.3f} px apart, {a:.2f} px2' for i, f, j, g, d, a in hits[:12]]
        out[f'textures/block/{t.name}.png'] = t.rgba
        block = f'models/block/{t.name}'
        if t.name == 'giant_lily_pad':
            for part, e in t.cells9().items():
                out[f'{block}_{part}.json'] = {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': t.maps(), 'elements': e}
            out[f'models/item/{t.name}.json'] = shown(t.item(16.0, (30, 25, 0)), True)
            continue
        m = t.models((0.0,))[(0, 0)]
        if t.name in ('labyrinth_capsule_lamp', 'labyrinth_swirl_medallion'):
            for q in m['elements']:                           # a back that no one sees on a whole wall
                if 'north' in q['faces'] and q['from'][2] < 0.7:
                    q['faces']['north']['cullface'] = 'north'
            out[f'{block}.json'] = m
            out[f'models/item/{t.name}.json'] = shown(t.item(15.0, (10, 28, 0)))
            out[f'blockstates/{t.name}.json'] = {'variants': {f'facing={d}': {'model': f'mcslime:block/{t.name}', **({'y': y} if y else {})} for d, y in (('north', 180), ('east', 270), ('south', 0), ('west', 90))}}
            continue
        held = {f'firstperson_{side}hand': {'rotation': [0, turn, 0], 'translation': [0, 3, 0], 'scale': [0.4] * 3} for side, turn in (('right', 45), ('left', 225))}
        m = {'parent': 'minecraft:block/block', 'gui_light': 'front', 'display': held, **m}     # tall things: held 3 px higher than a block, so that more than the top shows
        for q in m['elements']:                               # the foot's underside goes when it stands on a whole block
            if set(q['faces']) == {'down'}:
                q['faces']['down']['cullface'] = 'down'
        if t.name == 'terrarium_display':
            m |= {'render_type': 'minecraft:translucent'}
        else:
            out[f'{block}_item.json'] = m | {'textures': {'gem': 'mcslime:block/prisma_gem', **m['textures']}, 'elements': m['elements'] + gem}
        out[f'{block}.json'] = m
    return out, note, hits


if __name__ == '__main__':
    made, lines, _ = files()
    print('\n'.join(lines))
    where = sys.argv[sys.argv.index('--out') + 1] if '--out' in sys.argv else None
    bad = save(made, where)
    sys.exit(bool(bad) and '--check' in sys.argv)
