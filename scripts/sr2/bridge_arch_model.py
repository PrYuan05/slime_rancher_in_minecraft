"""The round arches of the two sky bridges (SR2 cellHub_LowerBridge and cellHub_MainBridge), in place of the stepped ones
the converter made. The user's rule: what is round is built of turned elements, not of stairs.

Two kinds, sizes from SR2's meshes (in px, 1/16 block):
- the ring gates standing on the deck (ruinDoorFrame01/02/03): a ring of voussoirs, 8 to a quarter as in SR2's mesh, over
  the feet, whose inner corners are hollowed out by a quarter circle (radius 24);
- the arches under the deck (labyArchwayPillar01): a quarter circle from each side of a pillar up to the beam.
A quarter circle is a band of voussoirs along the curve, 1 or 2 px proud of the wall (neighbours differ, so no two faces
share a plane), and behind it the cells the curve cuts are filled with flush strips that end inside the band.

One block, labyrinth_bridge_arch: `part` picks the elements a cell draws (0: none), `axis` the way the arch runs. It is a
full cube to walk against, like the blocks it stands in for; only cells left empty under the deck become air. Elements
have whole-pixel sizes and are put in place by the turn's origin. The light is painted in (round_pillar_model.py says why).

Run: python scripts/sr2/bridge_arch_model.py <folder> [--dry]
     <folder>: the converter's lower_bridge.nbt and main_bridge.nbt, and in noarch/ the same run with the arches left out
     (--without=...|labyArchwayPillar|ruinDoorFrame; .nbt and _parts.json): only cells that are the arches' own are changed
     writes the texture, models, blockstate and both structures, then check_hairlines.py lower_bridge_arches ...
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_building as cb          # noqa: E402
import sr2_building as sb            # noqa: E402

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources')
ROOT = os.path.join(RES, 'assets', 'mcslime')
BLD = os.path.join(RES, 'data', 'mcslime', 'structure', 'sr2_bld')
NAME = 'labyrinth_bridge_arch'
TEX = 'mcslime:block/' + NAME
SIDE = 64                            # px of the texture: a face may be up to this long at 16 texels a block
LEVELS = (50, 60, 70, 80, 90)
PLAIN = [8.05, 8.05, 8.2, 8.2]       # inside one texel
OPEN = {'mcslime:labyrinth_sky_smooth', 'mcslime:labyrinth_sky_paving', 'mcslime:labyrinth_cream_brick'}     # what an arch may stand in for
ORIGIN = {'lower_bridge': (19, 65, 0), 'main_bridge': (73, 59, 17)}

# ring gates. along: the axis the arch runs along; deep: its three cells across; ring: (centre along, centre y, r in, r out, from, to
# degrees from + along towards up) per part; depth: px across, from and to, of the two alternating voussoirs, from the first cell's
# edge; row: from this level up the ring replaces what stands there; coves: (centre along, centre y, side of the foot, foot's inner edge)
GATES = [
    dict(b='lower_bridge', along='z', deep=(43, 45), row=104, depth=((3, 45), (4, 44)),
         ring=[(8.42, 104.32, 74, 108, 90, 185), (8.42, 104.32, 70, 104, -5, 90)], coves=[(6.0, 104.0, -1, 6), (10.5, 102.5, 1, 10)]),
    dict(b='lower_bridge', along='z', deep=(61, 63), row=104, depth=((3, 43), (4, 42)),
         ring=[(8.54, 103.92, 68, 104, 90, 185), (8.54, 103.92, 62, 96, -5, 90)], coves=[(6.25, 104.0, -1, 6), (10.5, 102.5, 1, 10)]),
    dict(b='lower_bridge', along='z', deep=(25, 27), row=104, depth=((6, 42), (7, 41)),
         ring=[(9.37, 103.96, 66, 98, -5, 67.5)], coves=[(11.5, 104.0, 1, 11)]),
    dict(b='main_bridge', along='x', deep=(34, 36), row=120, depth=((8, 44), (9, 43)),
         ring=[(91.06, 120.76, 66, 100, 90, 185), (90.96, 119.76, 64, 95, -5, 67.5)], coves=[(88.5, 119.0, -1, 89), (93.0, 120.0, 1, 93)]),
    dict(b='main_bridge', along='x', deep=(79, 81), row=120, depth=((13, 43), (14, 42)),
         ring=[(89.93, 120.2, 62, 92, 90, 185), (89.93, 120.2, 66, 100, -5, 90)], coves=[(87.75, 118.5, -1, 88), (92.0, 120.0, 1, 92)]),
]
# arches under the deck, one line per opening (in SR2 every pillar carries half of the arch on each side of it): cells across, centre
# along, springing y, radius px, first and last cell along that is part of it, level of what lies on it. The radius is half the opening
# between our whole-block pillars (SR2: 5.96 and 6.66 blocks), the crown is SR2's.
UNDER = [('lower_bridge', 'x', deep, u, 90.5, 88, a0, a1, 96) for deep in ((3, 5), (11, 13))
         for u, a0, a1 in ((35.5, 30, 40), (49.5, 44, 54), (63.5, 58, 68), (77.5, 72, 77))] + [
    ('lower_bridge', 'x', (3, 4), 21.5, 90.5, 88, 26, 26, 96),     # its third row is Tower C's own stone
    ('main_bridge', 'z', (86, 88), 18.5, 105.0, 104, 18, 24, 112), ('main_bridge', 'z', (86, 88), 34.5, 105.0, 104, 28, 40, 112),
    ('main_bridge', 'z', (86, 88), 50.5, 105.0, 104, 44, 50, 108),
    ('main_bridge', 'z', (93, 95), 18.5, 105.0, 104, 18, 24, 112), ('main_bridge', 'z', (93, 95), 34.0, 105.5, 96, 28, 39, 112),
    ('main_bridge', 'z', (93, 95), 49.5, 105.0, 104, 43, 49, 108),
    ('main_bridge', 'z', (85, 87), 70.5, 105.0, 104, 70, 76, 109), ('main_bridge', 'z', (85, 87), 86.0, 105.5, 96, 80, 91, 112),
    ('main_bridge', 'z', (92, 94), 69.5, 105.0, 104, 69, 75, 108), ('main_bridge', 'z', (92, 94), 86.0, 105.5, 96, 80, 91, 112)]
STEP = 11.25                         # degrees a voussoir, SR2's own
RIM = 1                              # px of a voussoir's inner and outer edge drawn apart, for the light of its ends


def load(path):
    root = cb.read_nbt(path)
    pal = [p['Name'] + ('[' + ','.join(f'{k}={v}' for k, v in (p.get('Properties') or {}).items()) + ']' if p.get('Properties') else '') for p in root['palette']]
    b = root['blocks']
    if isinstance(b, tuple):
        rec = [(tuple(p), pal[s]) for p, s in zip(b[0].tolist(), b[1].tolist())]
    else:
        assert not any('nbt' in q for q in b), 'block entities with data'
        rec = [(tuple(q['pos']), pal[q['state']]) for q in b]
    assert not any(NAME in s for _, s in rec), path + ' has the arches already'
    return root['size'], dict(rec)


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

    def stone(self, u, y, phi, w, h, d0, d1, layer, seed, ends, lip, front, back):
        """A block w along the curve and h across it, its middle at (u, y) px, looking phi degrees; d0..d1 px across from the first
        cell's edge; drawn by the nearest of our cells in that layer. ends: 'west'/'east' shown as real ends."""
        near = min((c for c in self.cells if c[2] == layer), key=lambda c: (c[0] * 16 + 8 - u) ** 2 + (c[1] * 16 + 8 - y) ** 2)
        t = math.radians(phi - 90)
        R = np.array([[math.cos(t), -math.sin(t)], [math.sin(t), math.cos(t)]])
        lo = np.array([8 - w // 2, 8 - h // 2])
        mid = lo + np.array([w, h]) / 2
        at = np.array([u - near[0] * 16, y - near[1] * 16])
        org = np.linalg.solve(np.eye(2) - R, at - R @ mid)
        z0, z1 = d0 - layer * 16, d1 - layer * 16
        c, s = math.cos(math.radians(phi)), math.sin(math.radians(phi))
        flat, over, under = self.shade((0, 0, 1)), self.shade((c, s, 0)), self.shade((-c, -s, 0))
        u0, v0 = seed * 13 % (SIDE - w), seed * 7 % (SIDE - h)

        def uv(p, q, pw, ph):
            return [p / 4, q / 4, (p + pw) / 4, (q + ph) / 4]
        # hairs of the ends show at the joints: lit like the curved face beside them within RIM of it, like the front elsewhere
        rows = [(0, RIM, under), (RIM, h - RIM, flat), (h - RIM, h, over)] if not lip else [(0, RIM, under), (RIM, h, flat)]
        for h0, h1, hair in rows:
            e = {'from': [int(lo[0]), int(lo[1]) + h0, z0], 'to': [int(lo[0] + w), int(lo[1]) + h1, z1],
                 'rotation': {'origin': [round(float(org[0]), 3), round(float(org[1]), 3), 8], 'axis': 'z', 'angle': round(phi - 90, 3)},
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
                filled += self.cell(a, q, x, z, (np.hypot(x, z) >= r + band / 2) & (z >= 0), abs(x.mean()) > abs(z.mean()), strip, False, False)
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

    def cove(self, u, y, side, edge, r=24, band=6, strip=2):
        """The hollow in a foot's inner corner: a quarter circle round (u, y) blocks, the foot on `side` of it, up to the foot's
        old edge."""
        a0, a1 = sorted((u + side * (r + band) / 16, edge))
        for a in range(math.floor(a0), math.ceil(a1)):
            for q in reversed(range(math.floor(y - (r + band) / 16), math.ceil(y))):
                x, z = np.meshgrid((np.arange(16) + 0.5 + (a - u) * 16) * side, np.arange(16) + 0.5 + (q - y) * 16)
                m = r + band / 2
                solid = np.where(z > 0, x >= r, np.where(x > 0, np.hypot(x, z) >= m, z <= -m))
                self.cell(a, q, x, z, solid, abs(x.mean()) > abs(z.mean()), strip, True, True)
        d = (edge - u) * side * 16
        n = max(1, round(math.degrees(math.acos(d / r)) / 22.5)) if d > 0 else 4
        lo, hi = (180, 180 + 22.5 * n) if side < 0 else (360 - 22.5 * n, 360)
        self.curve(u * 16, y * 16, r, r + band, lo, hi, ((-1, self.n * 16 + 1), (-2, self.n * 16 + 2)), True, True, step=22.5)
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


def in_the_way(g):
    """[(a, q)] of a gate, along and up: the cells its ring, its opening over the feet and its coves lie in. No whole stone belongs
    there, whatever put it there."""
    out = set()
    for a in range(math.floor(min(r[0] - r[3] / 16 for r in g['ring'])), math.ceil(max(r[0] + r[3] / 16 for r in g['ring']))):
        for q in range(g['row'] - 3, math.ceil(max(r[1] + r[3] / 16 for r in g['ring']))):
            x, z = np.meshgrid(np.arange(16) + 0.5 + a * 16, np.arange(16) + 0.5 + q * 16)
            on = np.zeros((16, 16), bool)
            for u, y, r0, r1, lo, hi in g['ring']:      # each half its own side; a broken ring has no other
                d = (np.degrees(np.arctan2(z - y * 16, x - u * 16)) + 90) % 360 - 90
                on |= (np.hypot(x - u * 16, z - y * 16) <= r1) & (d >= max(lo, 0)) & (d <= min(hi, 180)) & (z >= y * 16)
            for u, y, side, edge in g['coves']:
                s = (x - u * 16) * side
                on |= (z <= y * 16 + 4) & (z >= y * 16 - 24) & (s <= np.sqrt(np.clip(24 ** 2 - np.minimum(z - y * 16, 0) ** 2, 0, None))) & (s >= min(0, (edge - u) * side * 16))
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
    rings = [(*r[:4], r[4] if r[4] >= 0 else -STEP, r[5] if r[5] <= 90 else 180 + STEP, r[4] >= 0, r[5] <= 90) for r in g['ring']]   # one eighth more stands in the foot
    for a in range(math.floor(min(r[0] - r[3] / 16 for r in rings) - 1), math.ceil(max(r[0] + r[3] / 16 for r in rings) + 1)):
        for q in range(g['row'], math.ceil(max(r[1] + r[3] / 16 for r in rings) + 1)):
            x, z = np.meshgrid(np.arange(16) + 0.5 + a * 16, np.arange(16) + 0.5 + q * 16)
            on, near = np.zeros((16, 16), bool), False
            for u, y, r0, r1, lo, hi, *_ in rings:
                r, d = np.hypot(x - u * 16, z - y * 16), (np.degrees(np.arctan2(z - y * 16, x - u * 16)) + 90) % 360 - 90
                on |= (r >= r0) & (r <= r1) & (d >= lo) & (d <= hi)
                near |= r0 - 26 < r.mean() < r1 + 26 and q + 0.5 > y
            for k in range(arch.n):
                if arch.ours(a, q, k) and (a, q, k) not in arch.cells:
                    if on.mean() > 0.1:
                        arch.take(a, q, k)
                    elif near:                          # a step of the old arch that the ring does not reach
                        blocks.pop(arch.pos(a, q, k))
    for u, y, r0, r1, lo, hi, *real in rings:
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


def own_cells(src, b, blocks):
    """The cells (structure frame) that are there only because of the arches: not in the converter's run without them."""
    o = json.load(open(os.path.join(src, 'noarch', b + '_parts.json'), encoding='utf-8'))['origin']
    _, P, *_ = cb.load(os.path.join(src, 'noarch', b + '.nbt'))
    rest = {tuple(p) for p in (P + np.array(o) - np.array(ORIGIN[b])).tolist()}
    return {p for p in blocks if p not in rest}


def build(src):
    """{bridge: (size, blocks, emptied, added)} and {elements: part number}."""
    parts, out = {json.dumps([]): 0}, {}
    for b in ORIGIN:
        size, blocks = load(os.path.join(src, b + '.nbt'))
        own, before, filled = own_cells(src, b, blocks), dict(blocks), 0
        arches = [gate(blocks, own, g) for g in GATES if g['b'] == b]
        for g in UNDER:
            if g[0] == b:
                arches.append(Arch(blocks, own, *g[:3]))
                filled += arches[-1].vault(*g[3:])
        for arch in arches:
            for (a, y, k), els in arch.cells.items():
                n = parts.setdefault(json.dumps(els), len(parts))
                assert NAME not in blocks.get(arch.pos(a, y, k), ''), ('two arches in one cell', b, a, y, k)
                blocks[arch.pos(a, y, k)] = f'mcslime:{NAME}[axis={arch.along},part={n}]'
        gone = [p for p in before if p not in blocks]
        new = [p for p in blocks if p not in before]
        print(b, len(before), 'blocks,', sum(NAME in s for s in blocks.values()), 'arch cells,', len(gone), 'emptied,', len(new), 'added,', filled, 'of them plain stone')
        out[b] = size, blocks, gone, new
    return out, parts


def main():
    out, parts = build(sys.argv[1])
    print(len(parts), 'parts')
    if '--dry' not in sys.argv:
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
        for b, (size, blocks, *_) in out.items():
            sb.write_structure(np.zeros(size, np.int64), os.path.join(BLD, b + '.nbt'), extra=blocks)
    return out


if __name__ == '__main__':
    main()
