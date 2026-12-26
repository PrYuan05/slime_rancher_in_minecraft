"""What lies and stands in the connection beside its round walls, out of turned elements: more parts of labyrinth_round_lining
(round_lining_model.py), which connection_70.py lays.

  slabs      blocks that fell from the ruin, each lying as SR2's lies (ruinBlockPile03, 04, ruinPillar03, ruinBlock02, 04)
  dunes      SR2's mounds of sand (moundSand01 to 03b) as flat pieces of 8 px that touch one smooth surface, so sand rises and falls
             without steps; where it runs out it dips under the floor, which draws its edge
  kerb       the low stones along the foot of a wall (labyBlock_Block01), or the hall's dark bar (labyTrim_box02)
  pilaster   the foot and the head of a square pillar (labyPillar_Base03)
  column     the same of a round one, two cells wide (labyPillar_Base01, 02, 04, 05)
  sunk       the violet boulders' own models, in water

A part has a number of its own (a) and how high it stops one, px (q): 0 is walked through. Light is painted in, as on the round walls.
"""
import json
import math

import numpy as np

import bridge_arch_model as arches
import round_lining_model as lining

KNOWN = {}
SUN = np.array([0.30, 0.90, -0.32])     # where the light on the sand comes from: above, a little from one side, so that the slopes show


def part(name, what, high):
    """the block state that shows `what`; the same thing twice is one part"""
    key = name, high, json.dumps(what)
    if key not in KNOWN:
        lining.MADE.setdefault(name, []).append(what)
        KNOWN[key] = len(lining.MADE[name]) - 1
    return lining.part(name, '', 'z', KNOWN[key], high)


def turn(angles):
    """the game's own: first about x, then y, then z"""
    x, y, z = np.radians(angles)
    a = np.array([[1, 0, 0], [0, np.cos(x), -np.sin(x)], [0, np.sin(x), np.cos(x)]])
    b = np.array([[np.cos(y), 0, np.sin(y)], [0, 1, 0], [-np.sin(y), 0, np.cos(y)]])
    c = np.array([[np.cos(z), -np.sin(z), 0], [np.sin(z), np.cos(z), 0], [0, 0, 1]])
    return c @ b @ a


FULL = 15      # px: how high what fills its cell can be stood on. At 16 the game takes the light of the next cell for each of its faces, and in a wall that is black;
               # for the same reason no upper side here ends at 16 or over it with stone above
NORMALS = {'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0), 'south': (0, 0, 1), 'north': (0, 0, -1)}


def stone(n, w, h, seed):
    v = int(round((n[0] ** 2 * 0.6 + n[2] ** 2 * 0.8 + n[1] ** 2 * (1.0 if n[1] > 0 else 0.5)) * 10)) * 10
    u0, v0 = seed * 13 % max(1, int(arches.SIDE - w)), seed * 7 % max(1, int(arches.SIDE - h))
    return {'uv': [round(t / 4, 4) for t in (u0, v0, u0 + w, v0 + h)], 'texture': f'#s{v}'}


def sand(n, w, h, seed):
    k = int(np.abs(lining.SANDS - np.clip(n @ SUN / SUN[1], lining.SANDS[0], lining.SANDS[-1])).argmin())
    u0, v0 = seed if isinstance(seed, tuple) else (seed * 5 % 16, seed * 3 % 16)
    u, v = k % 4 * 4 + u0 % 16 / 8, k // 4 * 4 + v0 % 16 / 8
    return {'uv': [round(t, 4) for t in (u, v, u + min(w, 16) / 8, v + min(h, 16) / 8)], 'texture': '#sand'}


MIDDLE = 38.5  # x of the tube's middle: from there the water is measured


def drowned(at):
    """the look of the ruin's stone in the tank, its middle at `at`: the farther from the glass, the more of it is water"""
    row = int(np.clip(round((abs(at[0] - MIDDLE) * 16 - 60) / 20), 0, 3))

    def look(n, w, h, seed):
        k = int(np.abs(np.array(lining.SUNKEN) - (n[0] ** 2 * 0.6 + n[2] ** 2 * 0.8 + n[1] ** 2 * (1.0 if n[1] > 0 else 0.5))).argmin())
        u0, v0 = seed * 13 % max(1, int(arches.SIDE - w)), seed * 7 % max(1, int(arches.SIDE - h))
        return {'uv': [round(float(t) / 16, 4) for t in (k * 64 + u0, row * 64 + v0, k * 64 + u0 + w, row * 64 + v0 + h)], 'texture': '#sunk'}
    return look


def sea(n, x0, z0, w, h):
    """sand in the tank, w px along x from x0 and h px along z from z0: its own tones, and px for px deeper in the water"""
    k = int(np.abs(lining.SANDS - np.clip(n @ SUN / SUN[1], lining.SANDS[0], lining.SANDS[-1])).argmin())
    a, b = (abs(x - MIDDLE * 16) - lining.NEAR for x in (x0, x0 + w))
    a, b, v = np.clip(a, 0, 128), np.clip(b, 0, 128), k // 2 * 32 + z0 % 16
    return {'uv': [round(float(t) / 16, 4) for t in (k % 2 * 128 + a, v, k % 2 * 128 + b, v + min(h, 16))], 'texture': '#sea'}


def bed(cell, sides=('up',)):
    """a whole cell of that sand"""
    x, _, z = cell
    look = lambda n, w, h, seed: sea(np.array([0.0, 1, 0]), x * 16, z * 16, 16, 16)
    return flat(np.array([16.0, 16, 16]), [0, 0, 0], look, 0, sides)


def lump(at, size, angles, cell, look, seed, faces=NORMALS):
    """one block of `size`, its middle at `at`, both in blocks, turned by `angles`, as an element of the model of `cell`"""
    p, s = (np.array(at) - cell) * 16, np.array(size) * 16
    lo, hi, R = p - s / 2, p + s / 2, turn(angles)
    assert (lo >= -16).all() and (hi <= 32).all(), (at, size, cell)
    e = {'from': [round(float(v), 3) for v in lo], 'to': [round(float(v), 3) for v in hi], 'shade_direction_override': 'up'}
    if any(angles):
        e['rotation'] = {'origin': [round(float(v), 3) for v in p], **{k: round(float(v), 3) for k, v in zip('xyz', angles)}}
    e['faces'] = {}
    for i, f in enumerate(faces):
        k = [t for t in range(3) if not NORMALS[f][t]]                      # across, up of that face
        w, h = (s[k[0]], s[k[1]]) if f in ('north', 'south', 'up', 'down') else (s[2], s[1])
        e['faces'][f] = look(R @ np.array(NORMALS[f], float), w, h, seed + i)
    return e


def slabs(things, free, wet=False):
    """{cell: its elements}. things: (middle, size, angles); a long one is cut in two. free(cell): may a part stand there"""
    out = {}
    for n, (at, size, angles) in enumerate(things):
        at, size, R = np.array(at, float), np.array(size, float), turn(angles)
        k = int(size.argmax())
        halves = [(at, size, None)]
        if size[k] > 2.2:
            step = np.eye(3)[k] * size[k] / 4
            halves = [(at + R @ (step * s), np.where(np.arange(3) == k, size / 2, size), s) for s in (-1, 1)]
        for i, (p, s, side) in enumerate(halves):
            near = [np.floor(p).astype(int) + (x, y, z) for x in (-1, 0, 1) for y in (-1, 0, 1) for z in (-1, 0, 1)]
            near = [c for c in near if free(tuple(c.tolist())) and (np.abs(p - c - 0.5) + s / 2 <= 1.5).all()]
            assert near, ('nothing holds this slab', at, size)
            c = min(near, key=lambda c: float(((p - c - 0.5) ** 2).sum()))
            inner = {None: None, -1: ('east', 'up', 'south')[k], 1: ('west', 'down', 'north')[k]}[side]      # where the halves meet
            out.setdefault(tuple(c.tolist()), []).append(lump(p, s, angles, c, drowned(at) if wet else stone, n * 5 + i, [f for f in NORMALS if f != inner]))
    return out


class Dunes:
    """mounds: (x, z, half its length along x, along z, height over `floor`), blocks. A mound's edge waves a little, no two alike. lid(x, z): no sand over this"""

    def __init__(self, floor, mounds, roots=(), lid=None):
        self.floor, self.mounds, self.pull, self.lid = floor, mounds, [], lid
        for x, z in roots:                                                  # what grows stands on a whole cell: there the sand is that high, or a hair higher
            h = self(x + 0.5, z + 0.5)
            self.pull.append((x + 0.5, z + 0.5, max(0.0, math.floor(h - floor + 0.62)) + floor + 0.12 - h if h > floor else 0.0))

    def __call__(self, x, z):
        best = -1.0
        for n, (cx, cz, rx, rz, h) in enumerate(self.mounds):
            a, d = math.atan2(z - cz, x - cx), math.hypot((x - cx) / rx, (z - cz) / rz)
            d /= 1 + 0.10 * math.sin(3 * a + n * 1.7) + 0.06 * math.sin(5 * a + n * 2.9)
            best = max(best, h * (1 - d * d) if d < 1 else -h * (d * d - 1))
        for px, pz, by in getattr(self, 'pull', ()):
            best += by * math.exp(-((x - px) ** 2 + (z - pz) ** 2) / 0.5)
        return min(self.floor + best, self.lid(x, z)) if self.lid else self.floor + best

    def pieces(self, cells):
        """(middle of its upper side, angles) of each piece that shows over the columns (x, z)"""
        for x, z in sorted(cells):
            for i in (0.25, 0.75):
                for j in (0.25, 0.75):
                    h, e = self(x + i, z + j), 0.25
                    gx, gz = ((self(x + i + e, z + j) - self(x + i - e, z + j)) / (2 * e), (self(x + i, z + j + e) - self(x + i, z + j - e)) / (2 * e))
                    if h + (abs(gx) + abs(gz)) * 0.3 <= self.floor + 0.02:
                        continue
                    n = np.array([-gx, 1, -gz]) / math.sqrt(gx * gx + gz * gz + 1)
                    h -= (4 * i - 1 + j * 2 + (x + z) % 2 * 4) % 4 * 0.0105               # neighbours of one slope a hair apart
                    yield (x + i, h, z + j), (math.degrees(math.asin(n[2])), 0, math.degrees(math.atan2(-n[0], n[1])))


def piece(at, angles, cell, seed, wet=False):
    R = turn(angles)
    wide = [8 / 16 / max(0.5, math.cos(math.radians(angles[k]))) + 2.5 / 16 for k in (2, 0)]                # along its slope it is longer
    size = np.array([wide[0] + int(at[2] * 2) % 2 / 28, 0.22, wide[1] + int(at[0] * 2) % 2 / 28])         # no two neighbours end in one plane
    e = lump(np.array(at) - R @ np.array([0, size[1] / 2, 0]), size, angles, cell, sand, seed, ('up', 'north', 'south', 'east', 'west'))
    up = R @ np.array([0.0, 1, 0])                                          # the sand's picture runs on from piece to piece, and an edge is as light as the top
    for f, (w, h) in {'up': (size[0], size[2]), 'north': (size[0], 0.22), 'south': (size[0], 0.22), 'east': (size[2], 0.22), 'west': (size[2], 0.22)}.items():
        x0, z0 = at[0] * 16 - size[0] * 8, at[2] * 16 - size[2] * 8
        e['faces'][f] = sea(up, x0, z0, w * 16, h * 16) if wet else sand(up, w * 16, h * 16, (x0, z0))
    return e


def flat(size, at, look, seed, faces):
    """an upright box, px in its cell"""
    lo, hi = np.array(at, float), np.array(at, float) + size
    return lump((lo + hi) / 32, (hi - lo) / 16, (0, 0, 0), np.zeros(3), look, seed, faces)


def steel(n, w, h, seed):
    v = 2 + (1 if n[1] > 0.5 else -1 if n[0] else 0)                         # its upper side lighter, two of its sides darker
    return {'uv': [4, 4, 12, 6], 'texture': '#t_' + lining.TONES[v]}


SIDES = {'east': (0, 1), 'west': (0, -1), 'south': (2, 1), 'north': (2, -1)}


def grown(out, y0, y1, look, seed, bottom=False, top=True):
    """a box about the cell, out[side] px beyond it; only sides that stand out are drawn"""
    lo = [-out.get('west', 0), y0, -out.get('north', 0)]
    hi = [16 + out.get('east', 0), y1, 16 + out.get('south', 0)]
    faces = [f for f in SIDES if out.get(f, 0) > 0] + ['up'] * top + ['down'] * bottom
    return flat(np.array(hi, float) - lo, lo, look, seed, faces)


def kerb(open_sides, stones, seed):
    """the wall's lowest cell with a low stone before it, less than 16 px high. open_sides: every side at which the wall
    can be seen (a wall one cell thick has two and more); stones: (facing, out, high, ends, dark), ends being the sides
    at which the row stops"""
    es = [flat(np.array([16.0, 16, 16]), [0, 0, 0], stone, seed + 2, open_sides)]
    for facing, out, high, ends, dark in stones:
        k, s = SIDES[facing]
        lo, hi = [0, 0, 0], [16, high, 16]
        if s > 0:
            lo[k], hi[k] = 16, 16 + out
        else:
            lo[k], hi[k] = -out, 0
        for f in ends:
            a, d = SIDES[f]
            (lo if d < 0 else hi)[a] += 0.5 if d < 0 else -0.5              # a joint between two stones
        es.append(flat(np.array(hi, float) - lo, lo, steel if dark else stone, seed, [facing, 'up', *ends]))
    return part('kerb', es, FULL)


def pilaster(sides, head, seed, lid=False):
    """the foot of a square pillar or its head, drawn round the pillar's cell; sides: where it stands free; lid: nothing stands on it"""
    tiers = ((0, 7, 5), (7, 12, 3), (12, 15.5, 1.5)) if not head else ((0.5, 4, 1.5), (4, 9, 3), (9, 16, 5))
    side = lambda px: {f: px for f in sides}
    core = [flat(np.array([16, 16, 16.0]), [0, 0, 0], stone, seed, list(sides))]
    return part('pilaster', core + [grown(side(px), y0, y1, stone, seed + 3 * i, bottom=head, top=not head or lid and i == 2) for i, (y0, y1, px) in enumerate(tiers)], FULL)


def column(quarter, head):
    """a quarter of a round pillar two cells wide with its foot or its head; quarter: (0 or 1, 0 or 1), its cell in x and in z"""
    tiers = [(0, 7, 23), (7, 12, 20.5), (12, 15.5, 18.5)] if not head else [(0.5, 4, 18.5), (4, 9, 20.5), (9, 16, 23)]
    out = []
    for t, (y0, y1, r) in enumerate([(0, 16, 16)] + tiers):
        w = 2 * r * math.tan(math.radians(11.25)) + 0.6
        for i in range(4):
            phi = 22.5 * i + 11.25 + {(1, 1): 0, (0, 1): 90, (0, 0): 180, (1, 0): 270}[quarter]
            c, s = math.cos(math.radians(phi)), math.sin(math.radians(phi))
            deep, lift = 5.0 if t else 6.0, i % 2 * 0.3                      # neighbours a hair apart, so no two lie in one plane; no deeper than the next tier needs
            at = np.array([(1 - quarter[0]) * 16 + c * (r - deep / 2), 0, (1 - quarter[1]) * 16 + s * (r - deep / 2)])
            at[1] = (y0 + y1) / 2 + (lift if not head else -lift) / 2
            size = np.array([deep, y1 - y0 + lift, w])
            shown = ['east'] + (['up'] if t and not head else ['down'] if t else [])
            out.append(lump(at / 16, size / 16, (0, -phi, 0), np.zeros(3), stone, t * 7 + i * 3, shown))
    return part('column', out, FULL)


def sunk(kind, number):
    """one cell of a violet boulder in water: its own model"""
    return part('sunk', f'mcslime:block/labyrinth_violet_{kind}/{number}', FULL)
