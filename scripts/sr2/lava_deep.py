"""Shared by the deep rooms of the Lava Depths (lava_lower_70.py, lava_extractors_70.py, lava_gold_tunnel_70.py): from SR2's own surfaces as cells to rooms.

<group>_rocks.npz holds, for a whole group of rooms that run into each other,
  K  what surface lies in the cell: 0 none, 1 red rock, 2 violet, 3 dark, 4 ruin, 5 sand, 6 lava, 7 bronze, 8 steel
  S  is one inside a room there: 2 surely, 1 perhaps (of 26 directions so many end on the front of a surface), 0 no
The rooms are one space, cut into buildings at the end: a wall goes to the building whose air lies nearest, so that nothing is built twice.
"""
import collections
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from matplotlib.path import Path
from scipy import ndimage as nd
import check_building
import copper_trim as trim
import dream_kit as kit
import lava_flow
import lava_kit as lk
from dream_kit import G, SMOOTH, COURSING, PAVING, STEEL, FULL, disc, span

UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX
RED, CAVE, SAND, COLD, STONE = 'mcslime:ember_clay_red', 'mcslime:ss_cave_rock', 'minecraft:packed_mud', 'minecraft:gray_terracotta', 'mcslime:ember_boulder_rock'
GLASS = kit.L + 'ember_glass'
FULL.update({SMOOTH, COURSING, PAVING, STEEL, RED, CAVE, SAND, COLD, STONE})
ORIGIN = {'lava_corridor': (296, 90, 66), 'lava_entrance': (360, 78, 52), 'lava_plort_hall': (271, 93, 82), 'lava_main_room': (210, 83, 56), 'lava_floor_switch': (296, 82, 27),
          'lava_tiers': (297, 78, 70), 'lava_mid_tunnel': (295, 90, 9), 'lava_falls': (293, 77, -30), 'lava_bell': (318, 95, -49), 'lava_river': (306, 75, -7)}
FOLDER = os.path.join(kit.HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
BOX = nd.generate_binary_structure(3, 3)
SOFT = 'lava\\[|copper_trim|gem_door|bronze_door'


def load_building(name):
    """{cell of the zone: block} of a finished building"""
    _, P, C, pal, _ = check_building.load(os.path.join(FOLDER, name + '.nbt'))
    return {tuple(p): str(pal[c]) for p, c in zip((P + np.array(ORIGIN.get(name) or json.load(open(os.path.join(FOLDER, name + '_mechs.json'), encoding='utf-8'))['origin_mod_y100'])).tolist(), C.tolist())}


class Space:
    def __init__(self, rocks, more=()):
        z = np.load(os.path.join(kit.HERE, rocks))
        self.lo, self.K, self.S = z['lo'], z['K'], z['S']
        self.X, self.Y, self.Z = np.meshgrid(*(np.arange(a, a + n) + .5 for a, n in zip(self.lo, self.K.shape)), indexing='ij')
        self.K[self.K == 8] = 0                                                # the steel pipes are left out for now
        self.air = np.zeros(self.K.shape, bool)                                # what is open
        self.whose = np.zeros(self.K.shape, np.uint8)                          # to which building the air belongs
        self.stay = np.zeros(self.K.shape, bool)                               # air that no smoothing may shut
        self.firm = np.zeros(self.K.shape, bool)                               # ground that no smoothing may open
        self.springs = set()
        self.others = {}
        for name in (*ORIGIN, *more):
            self.others.update({p: s for p, s in load_building(name).items() if self.has(p)})
        self.theirs = np.zeros(self.K.shape, bool)
        for p in self.others:
            self.theirs[self.at(p)] = True

    def off(self, x, y, z):
        """the room of a finished building, behind its door: nothing is to be laid there"""
        self.theirs |= (self.X > x[0]) & (self.X < x[1] + 1) & (self.Y > y[0]) & (self.Y < y[1] + 1) & (self.Z > z[0]) & (self.Z < z[1] + 1)

    def has(self, p):
        return all(0 <= v - a < n for v, a, n in zip(p, self.lo, self.K.shape))

    def at(self, p):
        return tuple(int(v - a) for v, a in zip(p, self.lo))

    def inside(self, poly):
        flat = Path(poly).contains_points(np.stack([self.X[:, 0].ravel(), self.Z[:, 0].ravel()], 1)).reshape(self.K.shape[0], self.K.shape[2])
        return flat[:, None, :]

    def cave(self, who, poly, y0, y1, seed, sure=1, leave=()):
        """a cave as it stands in SR2"""
        free = np.isin(self.K, (0, 5, 6, *leave)) & (self.S >= sure) & self.inside(poly) & (self.Y > y0) & (self.Y < y1) & ~self.theirs & (self.whose == 0)
        lab, _ = nd.label(free)
        cells = np.argwhere(free)
        near = cells[np.abs(cells - np.array(self.at(seed))).sum(1).argmin()]    # the seed itself may lie in a rock
        got = lab == lab[tuple(near)]
        got = nd.binary_opening(got) | got & (nd.uniform_filter(got.astype(float), 3) > .42)
        self.open(got, who)
        return got

    def open(self, mask, who, stay=False):
        mask = mask & ~self.theirs
        self.air |= mask
        self.whose[mask & (self.whose == 0)] = who
        if stay:
            self.stay |= mask

    def way(self, who, points, r=1.3, high=4, ground=None):
        """a way one walks: x, foot, z; one block up or down at a time. ground: what lies under it, else what the cave is made of"""
        cells = {}
        for a, b in zip(points, points[1:]):
            n = max(int(np.hypot(b[0] - a[0], b[2] - a[2]) * 2), abs(b[1] - a[1]) * 2, 1)
            for t in np.linspace(0, 1, n + 1):
                x, y, z = (a[i] + (b[i] - a[i]) * t for i in range(3))
                for p in disc((x + .5, z + .5), r):
                    cells[p] = min(cells.get(p, (99, 0)), (round(float(np.hypot(p[0] - x, p[1] - z)), 2), int(round(y))))
        cells = {p: foot for p, (_, foot) in cells.items()}                    # as high as the way is where it lies nearest
        for (x, z), foot in cells.items():
            i, j, k = self.at((x, foot, z))
            up = np.zeros(self.K.shape, bool)
            up[i, j:j + high, k] = True
            self.open(up, who, True)
            for y in (foot - 1, foot - 2):
                if (x, y, z) not in self.others:
                    self.firm[self.at((x, y, z))] = True
                    if ground:
                        G[x, y, z] = ground
        return cells

    def channel(self, who, points, r, row, high=4):
        """a bed for a river: open from the row of its lava up"""
        for a, b in zip(points, points[1:]):
            for t in np.linspace(0, 1, max(int(np.hypot(b[0] - a[0], b[1] - a[1]) * 2), 1) + 1):
                for x, z in disc((a[0] + (b[0] - a[0]) * t + .5, a[1] + (b[1] - a[1]) * t + .5), r):
                    i, j, k = self.at((x, row, z))
                    self.K[i, j:j + high, k] = 0
                    self.firm[i, j:j + high, k] = False
                    self.air[i, j:j + high, k] = ~self.theirs[i, j:j + high, k]
                    self.whose[i, j:j + high, k] = who

    def level(self, who):
        """no bumps of a single block in the ground"""
        for _ in range(2):
            a = self.air
            solid = ~a
            top = solid[:, :-2] & a[:, 1:-1] & a[:, 2:]                         # a block one stands on
            n = sum(np.roll(a[:, 1:-1] & self.near(who)[:, 1:-1], s, ax) & 1 for ax in (0, 2) for s in (1, -1))
            bump = np.zeros_like(a)
            lone = sum(np.roll(a, s, ax).astype(int) for ax in (0, 2) for s in (1, -1))
            bump[:, :-2] = top & (lone[:, :-2] >= 3)                           # it stands alone, or at the end of a row
            pit = np.zeros_like(a)
            pit[:, 1:-1] = a[:, 1:-1] & solid[:, :-2] & (lone[:, 1:-1] <= 1)
            take = bump & ~self.firm & self.near(who) & (self.K != 4)
            give = pit & ~self.stay & self.near(who)
            self.air = (a | take) & ~give & ~self.theirs
            self.whose[take & self.air & (self.whose == 0)] = who

    def near(self, who):
        return nd.binary_dilation(self.whose == who, BOX)

    def shell(self, deep=2):
        """the rock and the walls round the air"""
        self.air &= ~self.firm | self.stay
        solid = np.isin(self.K, (1, 2, 3, 4))
        kind = self.K[tuple(nd.distance_transform_edt(~solid, return_distances=False, return_indices=True))]
        votes = np.stack([nd.uniform_filter((kind == n).astype(np.float32), 7) for n in (1, 2)])
        votes[1] += nd.uniform_filter((kind == 3).astype(np.float32), 7)
        red = votes[0] > votes[1]
        shell = nd.binary_dilation(self.air, BOX, iterations=deep) & ~self.air & ~self.theirs
        state = np.where(red, RED, CAVE).astype(object)
        state[self.K == 4] = SMOOTH
        below = np.zeros_like(shell)
        below[:, :-1] = self.air[:, 1:]
        state[(self.K == 5) & below] = SAND                                     # sand only where it lies on the ground
        state[(self.K == 4) & below] = COURSING
        for i, j, k in np.argwhere(shell):
            G.setdefault(tuple(int(v + a) for v, a in zip((i, j, k), self.lo)), state[i, j, k])

    def fill(self, mask, state, over=True):
        for i, j, k in np.argwhere(mask & ~self.theirs):
            p = tuple(int(v + a) for v, a in zip((i, j, k), self.lo))
            if over or p not in G:
                G[p] = state

    def pool(self, poly, row, bed=COLD):
        """a level lake; what lies under it is cold lava. One wades nowhere: the ground beside it lies a block higher"""
        r = row - self.lo[1]
        rock = np.isin(self.K, (1, 2, 3, 4)) | self.theirs | self.firm
        got = np.zeros(self.K.shape[::2], bool)
        for i, k in np.argwhere(self.inside(poly)[:, 0, :]):
            up = np.nonzero(self.air[i, r:, k])[0]
            if len(up) and up[0] < 5 and not rock[i, r:r + up[0] + 1, k].any():    # nothing but lava under the lowest air
                got[i, k] = True
        lab, _ = nd.label(got)
        got &= np.bincount(lab.ravel())[lab] >= 8                              # no puddles
        for i, k in np.argwhere(got):
            up = np.nonzero(self.air[i, r:, k])[0][0]
            self.whose[i, r:r + up, k] = self.whose[i, r + up, k]
            self.air[i, r:r + up, k] = True
            x, z = int(i + self.lo[0]), int(k + self.lo[2])
            self.springs.add((x, row, z))
            y = row - 1
            while y >= self.lo[1] and self.air[self.at((x, y, z))]:
                self.air[self.at((x, y, z))] = False
                G[x, y, z] = bed
                y -= 1
        return int(got.sum())

    def run(self):
        """lays the lava as it comes to rest"""
        self.springs = {p for p in self.springs if p not in self.others}
        for p in self.springs:
            G.pop(p, None)
        firm = {p for p, s in {**self.others, **G}.items() if not re.search(SOFT, s)}
        out = lava_flow.settle(firm, self.springs, low=int(self.lo[1]))
        for p, lv in out.items():
            G[p] = f'minecraft:lava[level={lv}]'
        return out

    def split(self, names):
        """{name: {cell: block}}"""
        near = nd.distance_transform_edt(self.whose == 0, return_distances=False, return_indices=True)
        whose = self.whose[tuple(near)]
        out = {n: {} for n in names}
        for p, s in G.items():
            out[names[whose[self.at(p)] - 1]][p] = s
        return out


def statue(s, who, kind, at, size, turn, tilt=0, roll=0):
    """a giant stone slime (RuinStatueMesh: the turned outline, leaning round its middle at .45). What is one block: its belly is filled with barriers,
    rock may stand in its back, nothing before its face. Returns every cell in the statue's own measure: left, up, forward (widths), and how far outside its skin"""
    yaw, tilt_, roll_ = np.radians((turn * 22.5, tilt, roll))
    c, n = np.cos, np.sin
    turn_y = np.array([[c(-yaw), 0, n(-yaw)], [0, 1, 0], [-n(-yaw), 0, c(-yaw)]])
    lean = np.array([[1, 0, 0], [0, c(tilt_), -n(tilt_)], [0, n(tilt_), c(tilt_)]]) @ np.array([[c(roll_), -n(roll_), 0], [n(roll_), c(roll_), 0], [0, 0, 1]])
    d = np.stack([s.X - at[0] - .5, s.Y + .5 - at[1] - .45 * size, s.Z - at[2] - .5], -1)
    if float(s.X.flat[0]) % 1 == 0:                                            # the grids hold corners: measure from the middles
        d[..., 0] += .5
        d[..., 2] += .5
    side, up, front = np.moveaxis(d @ (turn_y @ lean) / size, -1, 0)
    up = up + .45
    r = np.hypot(side, front)
    wide = np.where(up < .40, .24 + .26 * np.sqrt(np.clip(1 - (1 - np.clip(up, 0, .4) / .40) ** 2, 0, 1)), .5 * np.sqrt(np.clip(1 - ((up - .40) / .535) ** 2, 0, 1)))
    out = np.maximum(r - wide, np.maximum(-up, up - .935))                      # below 0: in the body
    face = (front > .1) & (up > .12)
    bare = (out < 1.6 / size) & (face | (s.K == 0))
    s.open(bare, who, True)
    belly = out < -.95 / size
    if kind == 'laughing':
        belly &= ~((front > .2) & (abs(side) < .24) & (up > .27) & (up < .56) & (r > wide - .19))
    for p in np.argwhere(belly & s.air):
        q = tuple(int(v) for v in p + s.lo)
        G[q] = 'minecraft:barrier'
        s.air[tuple(p)] = False
    lean_ = f',Roll:{roll}' if roll else ''
    G[tuple(at)] = f'mcslime:ruin_slime_statue_{kind}[pose=floor,rotation={turn}]' + '{id:mcslime:ruin_slime_statue,Scale:%s,Tilt:%s%s}' % (size, tilt, lean_)
    return side, up, front, out


def frames(s, points, at, wide=2.0):
    """stone portals across a passage: two pillars and a lintel, each a block deep. at: how far along the way they stand"""
    line = [np.array(p, float)[[0, 2]] + .5 for p in points]
    legs = [float(np.linalg.norm(b - a)) for a, b in zip(line, line[1:])]
    for far in at:
        i = 0
        while far > legs[i]:
            far, i = far - legs[i], i + 1
        t = (line[i + 1] - line[i]) / legs[i]
        mid = line[i] + t * far
        along = (s.X - mid[0]) * t[0] + (s.Z - mid[1]) * t[1]
        side = abs((s.X - mid[0]) * -t[1] + (s.Z - mid[1]) * t[0])
        here = s.air & (abs(along) < .75) & (side < 4.5)
        top = here & ~np.roll(s.air, -1, 1)
        s.fill(here & (side > wide), SMOOTH)
        s.fill(top, COURSING)
        gone = here & ((side > wide) | top)
        s.air &= ~gone
        s.stay &= ~gone


def bronze_door(keep, mid, facing):
    """SR2's solid bronze door in its stone arch, shut: 5 x 5 x 2 cells like the round one"""
    lk.gem_door(G, keep, mid, facing)
    for p in list(keep):
        if 'tower_gem_door' in G.get(p, ''):
            G[p] = G[p].replace('labyrinth_tower_gem_door', 'labyrinth_bronze_door')


def walk(space, homes, goals, drop=2, leap=3.2):
    """on foot, one block up at a time and over at most two cells of lava"""
    W = {**space.others, **G}
    solid = lambda p: p in W and not re.search(SOFT, W[p])
    free = lambda p: not solid(p) and 'lava[' not in W.get(p, '')
    stand = lambda p: solid((p[0], p[1] - 1, p[2])) and free(p) and free((p[0], p[1] + 1, p[2]))
    ok = True
    near = lambda p: next((q for q in ((p[0], p[1] + i, p[2]) for i in (0, 1, -1)) if stand(q)), p)
    goals = {n: near(g) for n, g in goals.items()}
    for home in map(near, homes):
        assert stand(home), ('nobody stands at', home, [W.get((home[0], home[1] + i, home[2])) for i in (-1, 0, 1)])
        seen, todo = {home}, [home]
        while todo:
            x, y, z = todo.pop()
            for a in range(-3, 4):
                for b in range(-3, 4):
                    if not 0 < np.hypot(a, b) <= leap:
                        continue
                    for up in range(1, -drop - 1, -1):
                        q = (x + a, y + up, z + b)
                        if q in seen or not space.has(q) or not stand(q):
                            continue
                        line = [(int(np.floor(x + .5 + a * t)), int(np.floor(z + .5 + b * t))) for t in np.linspace(0, 1, 9)]
                        if all(free((i, h, k)) for i, k in line for h in range(max(y, q[1]), max(y, q[1]) + 2)):
                            seen.add(q)
                            todo.append(q)
        far = {n: 0 if g in seen else min(sum(abs(p[i] - g[i]) for i in range(3)) for p in seen) for n, g in goals.items()}
        print('from', home, len(seen), 'cells', far)
        ok &= not any(far.values())
    return ok


def whole_pieces(parts):
    """a crumb cut off from its building by the split goes to the building it hangs on"""
    for name, cells in parts.items():
        left = set(cells)
        while left:
            todo, piece = [left.pop()], []
            while todo:
                p = todo.pop()
                piece.append(p)
                for d in np.argwhere(BOX) - 1:
                    q = (p[0] + int(d[0]), p[1] + int(d[1]), p[2] + int(d[2]))
                    if q in left:
                        left.remove(q)
                        todo.append(q)
            if len(piece) < 25:
                near = collections.Counter(other for p in piece for other, more in parts.items() if other != name for d in np.argwhere(BOX) - 1 if (p[0] + d[0], p[1] + d[1], p[2] + d[2]) in more)
                if near:
                    for p in piece:
                        parts[near.most_common(1)[0][0]][p] = cells.pop(p)
    return parts


def finish(space, names, about, trim_count, keep=()):
    """trims, checks, one structure for each building"""
    for p in [p for p in G if p in space.others]:
        del G[p]
    for p in [p for p in G if not any((p[0] + a, p[1] + b, p[2] + c) in G or (p[0] + a, p[1] + b, p[2] + c) in space.others for a, b, c in kit.SIX)]:
        del G[p]
    lab, _ = nd.label(np.isin(np.arange(space.K.size).reshape(space.K.shape), [np.ravel_multi_index(space.at(p), space.K.shape) for p in (*G, *space.others) if space.has(p)]), BOX)
    size = np.bincount(lab.ravel())
    for p in [p for p in G if size[lab[space.at(p)]] < 25]:                    # crumbs in the air
        del G[p]
    no = set(space.others) | set(keep) | {p for p, s in G.items() if 'lava[' in s}
    G.update(trim.place(G, only=lambda c: c not in no and space.has(c) and space.air[space.at(c)]))
    lk.ensure_trim_crlf_and_write(trim_count)
    lk.check_coplanar(G, FULL)
    parts = whole_pieces(space.split(names))
    whole = dict(G)
    for name, cells in parts.items():
        G.clear()
        G.update(cells)
        print(name, collections.Counter(re.sub(r'\[.*|.*:', '', s) for s in cells.values()).most_common(7))
        kit.write(name, about[name])
    G.clear()
    G.update(whole)
