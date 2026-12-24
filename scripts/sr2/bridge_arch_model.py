"""The round arches of the two sky bridges (SR2 cellHub_LowerBridge and cellHub_MainBridge), in place of the stepped ones
the converter made. The user's rule: what is round is built of turned elements, not of stairs.

Two kinds, sizes from SR2's meshes (in px, 1/16 block):
- the ring gates standing on the deck (ruinDoorFrame01/02/03): a ring of voussoirs, 8 to a quarter as in SR2's mesh, over
  the feet, whose inner corners are hollowed out by a quarter circle;
- the arches under the deck (labyArchwayPillar01): a quarter circle from each side of a pillar up to the beam.
Each arch is a row of straight sides, 22.5 degrees from one to the next (SIDES): the user found the true circles too round
and chose this from three samples (2026-12-24). The band of sides is 1 or 2 px proud of the wall (neighbours differ, so no
two faces share a plane), and behind it the cells it cuts are filled with flush strips that end inside the band.

One block, labyrinth_bridge_arch: `part` picks the elements a cell draws (0: none), `axis` the way the arch runs. It is a
full cube to walk against, like the blocks it stands in for; only cells left empty under the deck become air. Elements
have whole-pixel sizes and are put in place by the turn's origin. The light is painted in (round_pillar_model.py says why).

The bridges are at 70% of SR2, like the towers. sky_bridges_70.py lays the stone (the gates' feet too) and calls build().
"""
import json
import math
import os

import numpy as np

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources')
ROOT = os.path.join(RES, 'assets', 'mcslime')
NAME = 'labyrinth_bridge_arch'
TEX = 'mcslime:block/' + NAME
SIDE = 64                            # px of the texture: a face may be up to this long at 16 texels a block
LEVELS = (50, 60, 70, 80, 90)
PLAIN = [8.05, 8.05, 8.2, 8.2]       # inside one texel
OPEN = {'mcslime:labyrinth_sky_smooth', 'mcslime:labyrinth_sky_paving', 'mcslime:labyrinth_cream_brick'}     # what an arch may stand in for
ORIGIN = {'lower_bridge': (19, 76, 6), 'main_bridge': (52, 72, 19)}

# ring gates, at 70%. along: the axis the arch runs along; deep: its two cells across; ring: (centre along, centre y, r in, r out, from,
# to degrees from + along towards up) per part; depth: px across, from and to, of the two alternating voussoirs, from the first cell's
# edge; row: from this level up the ring stands on its feet; coves: (centre along, centre y, side of the foot, foot's inner edge)
GATES = [
    dict(b='lower_bridge', along='z', deep=(30, 31), row=103, depth=((1, 31), (2, 30)),
         ring=[(11.9, 103.0, 52, 76, 90, 185), (11.9, 103.0, 49, 73, -5, 90)], coves=[(10, 103, -1, 10), (14, 103, 1, 14)]),
    dict(b='lower_bridge', along='z', deep=(43, 44), row=103, depth=((1, 31), (2, 30)),
         ring=[(11.98, 102.75, 48, 73, 90, 185), (11.98, 102.75, 43, 67, -5, 90)], coves=[(10, 103, -1, 10), (14, 103, 1, 14)]),
    dict(b='lower_bridge', along='z', deep=(20, 21), row=103, depth=((2, 30), (3, 29)),
         ring=[(12.56, 102.77, 46, 69, -5, 67.5)], coves=[(14, 103, 1, 14)]),
    dict(b='main_bridge', along='x', deep=(30, 31), row=114, depth=((3, 29), (4, 28)),
         ring=[(63.74, 114.53, 46, 70, 90, 185), (63.67, 113.83, 45, 67, -5, 67.5)], coves=[(62, 114, -1, 62), (66, 114, 1, 66)]),
    dict(b='main_bridge', along='x', deep=(62, 63), row=114, depth=((5, 27), (6, 26)),
         ring=[(62.95, 114.14, 43, 64, 90, 185), (62.95, 114.14, 46, 70, -5, 90)], coves=[(61, 114, -1, 61), (65, 114, 1, 65)]),
]
COVE = dict(r=17, band=4)
# arches under the deck, one line per opening (in SR2 every pillar carries half of the arch on each side of it): cells across, centre
# along, springing y, radius px, first and last cell along that is part of it, level of what lies on it. The radius is half the opening
# between our whole-block pillars (SR2: 4.17 and 4.66 blocks), the crown is SR2's.
UNDER = [('lower_bridge', 'x', deep, u, 93.0, 64, a0, a1, 97) for deep in ((8, 9), (14, 15)) for u, a0, a1 in ((25, 21, 28), (35, 31, 38), (45, 41, 48), (55, 51, 54))] \
    + [('main_bridge', 'z', deep, u, y, r, a0, a1, top) for deep in ((60, 61), (65, 66))
       for u, y, r, a0, a1, top in ((19, 102.5, 80, 19, 23, 108), (30.5, 103.0, 72, 26, 34, 108), (41.5, 103.0, 72, 37, 41, 107),
                                    (55.5, 103.0, 72, 55, 59, 107), (66.5, 103.0, 72, 62, 70, 108))]
STEP = 11.25                         # degrees a voussoir, SR2's own
SIDES = 22.5                         # degrees from one straight side to the next (sides()); 45: an octagon; 0: round, voussoirs of STEP
RIM = 1                              # px of a voussoir's inner and outer edge drawn apart, for the light of its ends


def reach(x, z, step=0, first=0.0):
    """How far out from an arch's middle points lie, px: the circle through them, or the polygon's circle they are on a side of."""
    if not step:
        return np.hypot(x, z)
    return np.max([x * math.cos(math.radians(a)) + z * math.sin(math.radians(a)) for a in np.arange(first, 360 + first, step)], axis=0)


class Arch:
    """One arch being put into one bridge: local cells (along, y, across) and the elements each draws."""

    def __init__(self, blocks, own, b, along, deep):
        self.blocks, self.own, self.along, self.deep = blocks, own, along, deep
        self.o = ORIGIN[b]
        self.n = self.deep[1] - self.deep[0] + 1
        self.cells = {}                 # (a, y, layer) -> elements

    def pos(self, a, y, k):
        """Layers count so that the model needs no mirror: from the north for an arch along x, from the east for one along z."""
        w = (a, y, self.deep[0] + k) if self.along == 'x' else (self.deep[1] - k, y, a)
        return tuple(int(w[i] - self.o[i]) for i in range(3))

    def at(self, a, y, k):
        return self.blocks.get(self.pos(a, y, k), 'minecraft:air')

    def ours(self, a, y, k):
        """Stone that is there for the arch alone."""
        return self.at(a, y, k) in OPEN and self.pos(a, y, k) in self.own

    def take(self, a, y, k):
        self.cells.setdefault((a, y, k), [])

    def shade(self, n):
        """Texture key for a face looking along n (along, up, across): the game's light, blended between the axes, for an arch
        along x and for one along z."""
        def v(x, z):
            return int(round((x * 0.6 + z * 0.8 + n[1] ** 2 * (1.0 if n[1] > 0 else 0.5)) * 10)) * 10
        return f'#s{v(n[0] ** 2, n[2] ** 2)}_{v(n[2] ** 2, n[0] ** 2)}'

    def stone(self, u, y, phi, w, h, d0, d1, layer, seed, ends, lip, front, back, shut=(), at_px=None):
        """A block w along the curve and h across it, its middle at (u, y) px, looking phi degrees; d0..d1 px across from the first
        cell's edge; drawn by the nearest of our cells in that layer. ends: 'west'/'east' shown as real ends. shut: ends where the
        same side goes on. at_px: where on the texture it begins."""
        near = min((c for c in self.cells if c[2] == layer), key=lambda c: (c[0] * 16 + 8 - u) ** 2 + (c[1] * 16 + 8 - y) ** 2)
        t = math.radians(phi - 90)
        R = np.array([[math.cos(t), -math.sin(t)], [math.sin(t), math.cos(t)]])
        lo = np.array([8 - w // 2, 8 - h // 2])
        mid = lo + np.array([w, h]) / 2
        at = np.array([u - near[0] * 16, y - near[1] * 16])
        if phi == 90:                                   # level: nothing to turn, so to the nearest px, up rather than down
            org = None
            lo = np.array([math.floor(at[0] - w / 2 + 0.5001), math.ceil(at[1] - h / 2 - 0.001)])
        else:
            org = np.linalg.solve(np.eye(2) - R, at - R @ mid)
        z0, z1 = d0 - layer * 16, d1 - layer * 16
        c, s = math.cos(math.radians(phi)), math.sin(math.radians(phi))
        flat, over, under = self.shade((0, 0, 1)), self.shade((c, s, 0)), self.shade((-c, -s, 0))
        u0, v0 = seed * 13 % (SIDE - w) if at_px is None else at_px, seed * 7 % (SIDE - h)

        def uv(p, q, pw, ph):
            return [p / 4, q / 4, (p + pw) / 4, (q + ph) / 4]
        # hairs of the ends show at the joints: lit like the curved face beside them within RIM of it, like the front elsewhere
        rows = [(0, RIM, under), (RIM, h - RIM, flat), (h - RIM, h, over)] if not lip else [(0, RIM, under), (RIM, h, flat)]
        for h0, h1, hair in rows:
            e = {'from': [int(lo[0]), int(lo[1]) + h0, z0], 'to': [int(lo[0] + w), int(lo[1]) + h1, z1],
                 **({} if org is None else {'rotation': {'origin': [round(float(org[0]), 3), round(float(org[1]), 3), 8], 'axis': 'z', 'angle': round(phi - 90, 3)}}),
                 'shade_direction_override': 'up', 'faces': {}}
            assert all(-16 <= v <= 32 for v in e['from'] + e['to']), e
            for f, shown in (('north', front), ('south', back)):
                if shown:
                    e['faces'][f] = {'uv': uv(u0, v0 + h - h1, w, h1 - h0), 'texture': flat}
            if h0 == 0:
                e['faces']['down'] = {'uv': uv(u0, d0 % 16, w, z1 - z0), 'texture': under}
            if h1 == h:
                e['faces']['up'] = {'uv': PLAIN, 'texture': flat} if lip else {'uv': uv(u0, d0 % 16 + 8, w, z1 - z0), 'texture': over}
            for f, g in (('east', 1), ('west', -1)):    # a neighbour's step, or the ring's real end
                if f in shut:
                    continue
                real = f in ends
                e['faces'][f] = {'uv': uv(d0 % 16, v0 + h - h1, z1 - z0, h1 - h0) if real else PLAIN, 'texture': self.shade((g * s, -g * c, 0)) if real else hair}
            self.cells[near].append(e)

    def curve(self, u, y, r0, r1, a0, a1, depth, layered, lip, first=0, step=STEP, real=(False, False)):
        """Voussoirs from a0 to a1 degrees round (u, y), all px. depth: ((from, to), (from, to)) for even and odd ones."""
        n = round((a1 - a0) / step)
        # half widths: one of two neighbours ends short of where they meet and the other reaches over it, or each would stick out
        # of the other by a hair and draw a line
        m = r1 * math.tan(math.radians(step / 2))
        wide = 2 * (math.floor(m) + (1 if m % 1 <= 0.5 else 2)), 2 * math.floor(m)
        assert wide[1] / 2 >= r0 * math.tan(math.radians(step / 2)) - 0.01, (r0, r1)
        for i in range(n):
            phi = a0 + (i + 0.5) * step
            c, s = math.cos(math.radians(phi)), math.sin(math.radians(phi))
            d0, d1 = depth[(i + first) % 2]
            w = wide[(i + first) % 2]
            ends = {f for f, on in (('east', real[0] and i == 0), ('west', real[1] and i == n - 1)) if on}
            cuts = [d0] + [16 * k for k in range(1, self.n)] + [d1] if layered else [d0, d1]
            for k in range(len(cuts) - 1):
                self.stone(u + c * (r0 + r1) / 2, y + s * (r0 + r1) / 2, phi, w, r1 - r0, cuts[k], cuts[k + 1], k if layered else self.n // 2,
                           i + 3 * first, ends, lip, k == 0, k == len(cuts) - 2)

    def sides(self, u, y, r0, r1, depth, layered, lip, kept, real=(False, False)):
        """The arch round (u, y), all px, of straight sides instead: one level at the top, one upright at each foot, SIDES degrees
        between. Their inner faces touch the circle r0, so the way through is nowhere narrower or lower. kept(degrees of the side,
        px along it from its middle) says which px are there. A ring that stands free (no lip) is made a hair wider or narrower
        and moved by less than a px, so that its sides are whole px long and their outer corners meet."""
        m = r1 * math.tan(math.radians(SIDES / 2))
        if not lip:
            m = round(2 * m) / 2
            r0, r1 = m / math.tan(math.radians(SIDES / 2)) - (r1 - r0), m / math.tan(math.radians(SIDES / 2))
            u, y = round(u + m) - m, round(y + r0) - r0
        there = {}
        for i in range(round(180 / SIDES) + 1):
            half = (math.floor(2 * m + 1e-6) if i % 2 or not lip else math.ceil(2 * m)) / 2
            on = [t - half for t in range(int(2 * half)) if kept(i * SIDES, t - half + 0.5)]
            if len(on) > 1:
                there[i] = on
        for i, on in there.items():
            phi = i * SIDES
            c, s = math.cos(math.radians(phi)), math.sin(math.radians(phi))
            t0, t1 = on[0], on[-1] + 1
            assert t1 - t0 == len(on), (phi, on)
            size = len(on)
            d0, d1 = depth[i % 2]
            n = -(-size // 40)                                                      # an element may be 48 px long
            at = [t0 + size * k // n for k in range(n + 1)]
            u0 = i * 13 % max(1, SIDE - size)
            cuts = [d0] + [16 * k for k in range(1, self.n)] + [d1] if layered else [d0, d1]
            for j in range(n):
                t, w = (at[j] + at[j + 1]) / 2, int(at[j + 1] - at[j])
                ends = {f for f, yes in (('east', real[0] and j == 0 and i == min(there)), ('west', real[1] and j == n - 1 and i == max(there))) if yes}
                shut = {f for f, yes in (('east', j > 0), ('west', j < n - 1)) if yes}
                for k in range(len(cuts) - 1):
                    self.stone(u + c * (r0 + r1) / 2 - s * t, y + s * (r0 + r1) / 2 + c * t, phi, w, r1 - r0, cuts[k], cuts[k + 1],
                               k if layered else self.n // 2, i, ends, lip, k == 0, k == len(cuts) - 2, shut, min(int(u0 + t1 - at[j + 1]), SIDE - w))

    def cell(self, a, q, x, z, solid, rows, strip, keep, any_stone):
        """One column of cells across, cut to `solid` (16 x 16 px, up and along). keep: what is left empty stays solid to walk
        against, and nothing is added."""
        filled = 0
        for k in range(self.n):
            was = self.ours(a, q, k) or any_stone and self.at(a, q, k) in OPEN
            air = self.at(a, q, k) == 'minecraft:air'
            if solid.all():
                if air and not keep:
                    self.blocks[self.pos(a, q, k)] = 'mcslime:labyrinth_sky_smooth'
                    filled += 1
            elif not solid.any():
                if was and keep:
                    self.take(a, q, k)
                elif was:
                    self.blocks.pop(self.pos(a, q, k))
            elif was or air and not keep:
                self.take(a, q, k)
                self.strips(a, q, k, solid, rows, strip, keep)
        return filled

    def vault(self, u, y, r, a0, a1, top, band=10, strip=4):
        """The arch round (u, y) blocks, radius r px, over the cells a0..a1, under what begins at level `top`."""
        filled = 0
        for a in range(a0, a1 + 1):
            for q in range(math.floor(y), top):
                x, z = np.meshgrid(np.arange(16) + 0.5 + (a - u) * 16, np.arange(16) + 0.5 + (q - y) * 16)
                filled += self.cell(a, q, x, z, (reach(x, z, SIDES) >= r + band / 2) & (z >= 0), abs(x.mean()) > abs(z.mean()), strip, False, False)
        if SIDES:
            def kept(phi, t):               # over the feet, up to the beam and to the last cell, and a little into what is there
                c, s = math.cos(math.radians(phi)), math.sin(math.radians(phi))
                px, pz = c * (r + band / 2) - s * t, s * (r + band / 2) + c * t
                return 0 <= pz <= (top - y) * 16 + 4 and (a0 - u) * 16 - 4 <= px <= (a1 + 1 - u) * 16 + 4
            self.sides(u * 16, y * 16, r, r + band, ((-1, self.n * 16 + 1), (-2, self.n * 16 + 2)), True, True, kept)
            return filled
        acos = lambda v: math.degrees(math.acos(max(-1, min(1, v * 16 / r))))
        lo, hi = acos(a1 + 1 - u), acos(a0 - u)
        beam = math.degrees(math.asin(min(1, (top - y) * 16 / r)))
        if beam < 89 and a0 > u - r / 16 - 0.1 and a1 + 1 < u + r / 16 - 0.1:     # the half with its foot on the left
            lo = 180 - beam
        elif beam < 89:
            hi = beam
        lo, hi = STEP * math.floor(lo / STEP + 0.3), STEP * math.ceil(hi / STEP - 0.3)
        self.curve(u * 16, y * 16, r, r + band, lo, hi, ((-1, self.n * 16 + 1), (-2, self.n * 16 + 2)), True, True)
        return filled

    def cove(self, u, y, side, edge, r=COVE['r'], band=COVE['band'], strip=1):
        """The hollow in a foot's inner corner: a quarter circle round (u, y) blocks, the foot on `side` of it, up to the foot's
        old edge."""
        turn = max(SIDES, 22.5)
        a0, a1 = sorted((u + side * (r + band) / 16, edge))
        for a in range(math.floor(a0), math.ceil(a1)):
            for q in reversed(range(math.floor(y - (r + band) / 16), math.ceil(y))):
                x, z = np.meshgrid((np.arange(16) + 0.5 + (a - u) * 16) * side, np.arange(16) + 0.5 + (q - y) * 16)
                m = r + band / 2
                solid = np.where(z > 0, x >= r, np.where(x > 0, reach(x, z, SIDES if SIDES > 22.5 else 0, SIDES / 2) >= m, z <= -m))
                self.cell(a, q, x, z, solid, abs(x.mean()) > abs(z.mean()), strip, True, True)
        d = (edge - u) * side * 16
        n = max(1, round(math.degrees(math.acos(d / r)) / turn)) if d > 0 else round(90 / turn)
        lo, hi = (180, 180 + turn * n) if side < 0 else (360 - turn * n, 360)
        self.curve(u * 16, y * 16, r, r + band, lo, hi, ((-1, self.n * 16 + 1), (-2, self.n * 16 + 2)), True, True, step=turn)
        level = math.floor(u + side * d / 32), math.floor(y - r / 16 - 0.01), 0
        if d < 0 and level in self.cells:               # the foot reaches on past the quarter circle: level from there to its edge
            depth = (-1, self.n * 16 + 1) if side < 0 else (-2, self.n * 16 + 2)     # the voussoir beside it has the other
            cuts = [depth[0]] + [16 * k for k in range(1, self.n)] + [depth[1]]
            for k in range(self.n):
                self.stone(u * 16 + side * d / 2, y * 16 - r - band / 2, 270, round(-d) + 2, band, cuts[k], cuts[k + 1], k, 7,
                           {'east' if side < 0 else 'west'}, True, k == 0, k == self.n - 1)

    def strips(self, a, q, k, solid, rows, size, keep):
        """The wall left in a cut cell, flush with it: strips `size` px wide, as long as their middle line is solid."""
        boxes = []
        for s in range(0, 16, size):
            line = solid[s + size // 2] if rows else solid[:, s + size // 2]
            on = np.flatnonzero(line)
            if len(on):
                lo, hi = int(on[0]), int(on[-1]) + 1
                if boxes and boxes[-1][2:] == [lo, hi]:
                    boxes[-1][1] = s + size
                else:
                    boxes.append([s, s + size, lo, hi])
        for s0, s1, lo, hi in boxes:
            x0, x1, y0, y1 = (lo, hi, s0, s1) if rows else (s0, s1, lo, hi)
            faces = {}
            if k == 0:
                faces['north'] = {'uv': [(32 - x1) / 4, (32 - y1) / 4, (32 - x0) / 4, (32 - y0) / 4], 'texture': self.shade((0, 0, 1))}
            if k == self.n - 1:
                faces['south'] = {'uv': [(16 + x0) / 4, (32 - y1) / 4, (16 + x1) / 4, (32 - y0) / 4], 'texture': self.shade((0, 0, 1))}
            if keep:                                    # a foot's side, over and under the cove where no voussoir lies on it
                bare = [self.at(a + d, q, k) in ('minecraft:air', 'minecraft:vine') for d in (-1, 1)]
                for f, on in (('west', bare[0] if x0 == 0 else rows), ('east', bare[1] if x1 == 16 else rows)):
                    if on:
                        faces[f] = {'uv': [4, (32 - y1) / 4, 8, (32 - y0) / 4], 'texture': self.shade((1, 0, 0))}
                if y1 == 16 and (a, q + 1, k) not in self.cells:        # a foot's top round what stands on it
                    faces['up'] = {'uv': [x0 / 4, 4, x1 / 4, 8], 'texture': self.shade((0, 1, 0))}
            if faces:
                self.cells[a, q, k].append({'from': [x0, y0, 0], 'to': [x1, y1, 16], 'shade_direction_override': 'up', 'faces': faces})


def halves(g):
    """The parts of a gate's ring. SR2's two halves of a whole ring differ by 3 to 6 px, which a level side across the top would
    show as a step: with sides they are one, as wide as the wider."""
    h = g['ring']
    if SIDES and len(h) == 2 and h[0][:2] == h[1][:2]:
        r0 = max(q[2] for q in h)
        return [(*h[0][:2], r0, r0 + max(q[3] - q[2] for q in h), min(q[4] for q in h), max(q[5] for q in h))]
    return h


def in_the_way(g):
    """[(a, q)] of a gate, along and up: the cells its ring, its opening over the feet and its coves lie in. No whole stone belongs
    there, whatever put it there."""
    out = set()
    for a in range(math.floor(min(r[0] - r[3] / 16 for r in halves(g))), math.ceil(max(r[0] + r[3] / 16 for r in halves(g)))):
        for q in range(g['row'] - 3, math.ceil(max(r[1] + r[3] / 16 for r in halves(g)))):
            x, z = np.meshgrid(np.arange(16) + 0.5 + a * 16, np.arange(16) + 0.5 + q * 16)
            on = np.zeros((16, 16), bool)
            for u, y, r0, r1, lo, hi in halves(g):      # each half its own side; a broken ring has no other
                d = (np.degrees(np.arctan2(z - y * 16, x - u * 16)) + 90) % 360 - 90
                on |= (reach(x - u * 16, z - y * 16, SIDES) <= r1) & (d >= max(lo, 0)) & (d <= min(hi, 180)) & (z >= y * 16)
            for u, y, side, edge in g['coves']:
                s = (x - u * 16) * side
                on |= (z <= y * 16 + 4) & (z >= y * 16 - COVE['r']) & (s <= np.sqrt(np.clip(COVE['r'] ** 2 - np.minimum(z - y * 16, 0) ** 2, 0, None))) & (s >= min(0, (edge - u) * side * 16))
            if on.mean() > 0.1:
                out.add((a, q))
    return out


def gate(blocks, own, g):
    arch = Arch(blocks, own, g['b'], g['along'], g['deep'])
    # the low walls run into the gates: a stone of theirs in the gate's own room gives way as the arch's own stone does, or it
    # would stand right through the ring and the hollow of the foot
    taken = {arch.pos(a, q, k) for a, q in in_the_way(g) for k in range(arch.n)}
    for p in taken:
        if 'leaves' in blocks.get(p, ''):
            blocks.pop(p)
    for u, y, side, edge in g['coves']:                 # over the hollow, up to where the ring begins: SR2's foot ends at the hollow's side
        for q in range(math.ceil(y), g['row']):
            a = math.floor(u + side * 1.5)
            part = (u + side * 1.5 - a) if side > 0 else (a + 1 - u - side * 1.5)
            for k in range(arch.n):
                if part > 0.5 and blocks.get(arch.pos(a, q, k)) in OPEN:
                    blocks.pop(arch.pos(a, q, k))
    arch.own = own = own | {p for p in taken if blocks.get(p) in OPEN}
    first = 0
    for c in g['coves']:
        arch.cove(*c)
    rings = [(*r[:4], r[4] if r[4] >= 0 else -STEP, r[5] if r[5] <= 90 else 180 + STEP, r[4] >= 0, r[5] <= 90) for r in halves(g)]   # one eighth more stands in the foot
    for a in range(math.floor(min(r[0] - r[3] / 16 for r in rings) - 1), math.ceil(max(r[0] + r[3] / 16 for r in rings) + 1)):
        for q in range(g['row'], math.ceil(max(r[1] + r[3] / 16 for r in rings) + 1)):
            x, z = np.meshgrid(np.arange(16) + 0.5 + a * 16, np.arange(16) + 0.5 + q * 16)
            on = np.zeros((16, 16), bool)
            for u, y, r0, r1, lo, hi, *_ in rings:
                r, d = reach(x - u * 16, z - y * 16, SIDES), (np.degrees(np.arctan2(z - y * 16, x - u * 16)) + 90) % 360 - 90
                on |= (r >= r0) & (r <= r1) & (d >= lo) & (d <= hi)
            for k in range(arch.n):
                if on.mean() > 0.1 and (a, q, k) not in arch.cells and (arch.ours(a, q, k) or arch.at(a, q, k) == 'minecraft:air'):
                    arch.take(a, q, k)
    for u, y, r0, r1, lo, hi, *real in rings:
        if SIDES:
            def kept(phi, t, lo=lo, hi=hi, r=(r0 + r1) / 2):
                if phi + SIDES / 2 <= lo or phi - SIDES / 2 >= hi or lo <= phi - SIDES / 2 and phi + SIDES / 2 <= hi:
                    return lo < phi < hi
                return lo <= phi + math.degrees(math.atan2(t, r)) <= hi
            arch.sides(u * 16, y * 16, r0, r1, g['depth'], False, False, kept, real)
            continue
        arch.curve(u * 16, y * 16, r0, r1, lo, hi, g['depth'], False, False, first=first, real=real)
        first += round((hi - lo) / STEP)
    return arch


def shades(turned):
    t = {}
    for a in LEVELS + (100,):
        for b in LEVELS + (100,):
            v = b if turned else a
            t[f's{a}_{b}'] = TEX + ('' if v == 100 else f'_shade{v}')
    return t


def dump(path, d):
    p = os.path.join(ROOT, *path.split('/'))
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump(d, f, indent=1)
        f.write('\n')


def texture():
    """64 x 64 of the wall's plain stone (the colours of labyrinth_sky_smooth_ctm between its joints): soft wide patches."""
    from PIL import Image
    base, dark, light = (0xc8, 0xc6, 0xcd), (0xc0, 0xbd, 0xc4), (0xd1, 0xce, 0xd5)
    rng = np.random.default_rng(12)
    f = np.zeros((SIDE, SIDE))
    yy, xx = np.mgrid[0:SIDE, 0:SIDE]
    for kx in range(-3, 4):                             # waves that meet themselves at the edges
        for ky in range(-3, 4):
            if kx or ky:
                f += rng.normal() / (kx * kx + ky * ky) * np.cos(2 * math.pi * (kx * (xx // 2 * 2) + ky * (yy // 2 * 2)) / SIDE + rng.uniform(0, 2 * math.pi))
    lo, hi = np.quantile(f, 0.2), np.quantile(f, 0.8)
    a = np.empty((SIDE, SIDE, 3), np.uint8)
    a[:] = base
    a[f < lo], a[f > hi] = dark, light
    a[32:34, 32:34] = base                              # PLAIN
    im = Image.fromarray(a)
    out = os.path.join(ROOT, 'textures', 'block', NAME)
    im.save(out + '.png')
    for v in LEVELS:
        im.point(lambda q: round(q * v / 100)).save(f'{out}_shade{v}.png')


def build(bridges):
    """Puts the arches into {bridge: its cells, structure frame} and writes the block's models. Returns the number of parts."""
    parts = {json.dumps([]): 0}
    for b, blocks in bridges.items():
        before, filled = dict(blocks), 0
        arches = [gate(blocks, set(blocks), g) for g in GATES if g['b'] == b]
        for g in UNDER:
            if g[0] == b:
                arches.append(Arch(blocks, set(), *g[:3]))
                filled += arches[-1].vault(*g[3:])
        for arch in arches:
            for (a, y, k), els in arch.cells.items():
                n = parts.setdefault(json.dumps(els), len(parts))
                assert NAME not in blocks.get(arch.pos(a, y, k), ''), ('two arches in one cell', b, a, y, k)
                blocks[arch.pos(a, y, k)] = f'mcslime:{NAME}[axis={arch.along},part={n}]'
        print(b, len(before), 'blocks,', sum(NAME in s for s in blocks.values()), 'arch cells,', sum(p not in blocks for p in before), 'emptied,', filled, 'plain stone added over the arches')
    return parts


def write(parts):
    texture()
    for f in os.listdir(os.path.join(ROOT, 'models', 'block', NAME)) if os.path.isdir(os.path.join(ROOT, 'models', 'block', NAME)) else []:
        os.remove(os.path.join(ROOT, 'models', 'block', NAME, f))
    variants = {}
    for els, n in parts.items():
        dump(f'models/block/{NAME}/p{n}.json', {'ambientocclusion': False, 'textures': {**shades(False), 'particle': TEX}, 'elements': json.loads(els)} if n else {'textures': {'particle': TEX}})
        variants[f'axis=x,part={n}'] = {'model': f'mcslime:block/{NAME}/p{n}'}
        if n:
            dump(f'models/block/{NAME}/p{n}_turned.json', {'parent': f'mcslime:block/{NAME}/p{n}', 'textures': shades(True)})
        variants[f'axis=z,part={n}'] = {'model': f'mcslime:block/{NAME}/p{n}' + ('_turned' if n else ''), **({'y': 90} if n else {})}
    dump(f'blockstates/{NAME}.json', {'variants': variants})
