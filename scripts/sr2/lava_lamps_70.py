"""The lamps of the Lava Depths, where SR2 has them (lava_lamps_parts.json: labyLamp01, 02, labyLampWall03 and the lamps on chains), and none besides.

What lies between them is lit the way SR2 does it, by the violet ambient light of the zone (worldgen/biome/labyrinth_lava_depths.json), not by more lamps.
Works on the finished structures; it takes its own lamps out first, so that it gives the same result when it runs again.
Run from the root of the repo, last of all, after lava_seal_70.py: python -I -X utf8 scripts/sr2/lava_lamps_70.py
"""
import collections
import glob
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import lava_deep as deep
import lava_open_70 as opened
from lava_deep import kit, span

L = kit.L
SIDES = {'south': (0, 1), 'north': (0, -1), 'east': (1, 0), 'west': (-1, 0)}
NAMES = ['lava_' + n for n in ('plort_hall', 'entrance', 'corridor', 'main_room', 'exit_tunnel', 'floor_switch', 'tiers', 'mid_tunnel', 'falls', 'bell', 'river',
                               'hidden_hall', 'maze', 'cave_b', 'tunnel_a', 'tunnel_b', 'extractors', 'twisted_hall', 'gold_tunnel')]
# the wall lamps that the hall of the Plort door, the entrance and the corridor had from the start
KEPT = {(277, 97, 84), (277, 97, 88), (282, 97, 84), (289, 97, 84), (289, 97, 88), (294, 95, 84), (295, 97, 88), (300, 97, 84), (300, 97, 88), (308,
        96, 76), (313, 96, 82), (315, 96, 90), (376, 96, 58), (382, 96, 58), (398, 99, 81), (398, 99, 90)}
OURS = 'hanging_lamp|lamp_chain|capsule_lamp|staff_lamp|ceiling_lamp'
CLEAR = 'lava\\[|copper_trim|round_lining|lamp|chain|pendant|stairs|slab|glass|door|gate|statue|ring|pebble|shrub|switch|plate|barrier|pipe|pillar|arch|corner'


class Zone:
    def __init__(self):
        self.rooms, self.home, self.box = {}, {}, {}
        for n in NAMES:
            m = json.load(open(os.path.join(deep.FOLDER, n + '_mechs.json'), encoding='utf-8'))
            deep.ORIGIN[n] = tuple(m['origin_mod_y100'])
            self.box[n] = [(o, o + s - 1) for o, s in zip(deep.ORIGIN[n], m['size'])]
        for n in NAMES:
            W = self.rooms[n] = deep.load_building(n)
            for p in [p for p, v in W.items() if re.search(OURS, v) and p not in KEPT]:
                del W[p]
            for p in W:
                self.home.setdefault(p, n)
        self.new = collections.defaultdict(dict)

    def at(self, p):
        return self.rooms[self.home[p]][p] if p in self.home else None

    def full(self, p):
        v = self.at(p)
        return v is not None and not re.search(CLEAR, v)

    def owner(self, cells, prop):
        """the building that holds what the lamp is fixed to, else the smallest one that has room for it"""
        fit = [n for n in NAMES if all(a <= v <= b for c in cells for v, (a, b) in zip(c, self.box[n]))]
        fit = [n for n in fit if n == self.home.get(prop)]                     # a lamp stands in the same structure as what holds it
        return min(fit, key=lambda n: (n != self.home.get(prop), np.prod([b - a for a, b in self.box[n]])), default=None)

    def put(self, things, prop):
        n = self.owner(things, prop)
        if n is None or any(p in self.home for p in things):
            return False
        for p, v in things.items():
            self.rooms[n][p] = self.new[n][p] = v
            self.home[p] = n
        return True


def near(z, at, r, test):
    """the cell nearest to `at` that does"""
    c = [int(np.floor(v)) for v in at]
    for a, b, d in sorted(((a, b, d) for a in span(-r, r) for b in span(-r, r) for d in span(-r, r)), key=lambda q: (sum(v * v for v in q), q)):
        p = (c[0] + a, c[1] + b, c[2] + d)
        got = test(p)
        if got:
            return p, got
    return None, None


def wall(z, p):
    if p in z.home or (p[0], p[1] - 1, p[2]) in z.home:
        return None
    return next((s for s, (a, b) in SIDES.items() if z.full((p[0] - a, p[1], p[2] - b)) and (p[0] + a, p[1], p[2] + b) not in z.home), None)


def hang(z, q):
    x, y, d = q['at']
    for a, b in sorted(((a, b) for a in (-1, 0, 1) for b in (-1, 0, 1)), key=lambda v: abs(v[0]) + abs(v[1])):
        c, e = int(np.floor(x)) + a, int(np.floor(d)) + b
        low = int(round(y))
        while any((c, h, e) in z.home for h in (low, low + 1, low + 2)) and low < q['top']:
            low += 1
        top = next((h for h in span(low, low + 40) if (c, h, e) in z.home), None)
        if top is None or top < low + 3 or not z.full((c, top, e)) or sum((c + i, low, e + j) in z.home for i, j in SIDES.values()) > 1:
            continue
        things = {(c, low + h, e): f'{L}hanging_lamp[part={h},rotation={(c * 5 + e * 3) % 16}]' for h in (0, 1)}
        for i, h in enumerate(range(top - 1, low + 1, -1)):
            things[c, h, e] = f"{L}lamp_chain[piece={'cap' if i == 0 else 'rod' if i % 2 else 'joint'}]"
        if z.put(things, (c, top, e)):
            return True
    return False


def staff(z, q):
    def stands(p):
        return p not in z.home and (p[0], p[1] + 1, p[2]) not in z.home and z.full((p[0], p[1] - 1, p[2]))
    p, _ = near(z, q['at'], 3, stands)
    return p is not None and z.put({(p[0], p[1] + h, p[2]): f'{L}staff_lamp[part={h},rotation={(p[0] * 5 + p[2] * 3) % 16}]' for h in (0, 1)}, (p[0], p[1] - 1, p[2]))


def on_wall(z, q):
    if any(abs(p[0] - q['at'][0]) < 3 and abs(p[1] - q['at'][1]) < 4 and abs(p[2] - q['at'][2]) < 3 for p in KEPT):
        return True                                                            # stands there already
    p, way = near(z, q['at'], 3, lambda p: wall(z, p))
    return p is not None and z.put({p: f'{L}capsule_lamp[facing={way}]'}, (p[0] - SIDES[way][0], p[1], p[2] - SIDES[way][1]))


def main():
    z, log = Zone(), collections.defaultdict(list)
    for q in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lava_lamps_parts.json'), encoding='utf-8')):
        done = {'hang': hang, 'staff': staff, 'wall': on_wall, 'lying': staff, 'round': on_wall}[q['kind']](z, q)
        log[('SR2 ' if done else 'no room: ') + q['kind']].append(q['at'])
    for k, v in sorted(log.items()):
        print(k, len(v), v if k.startswith('no') else '')
    for n in NAMES:
        def act(W, n=n):
            for p in [p for p, v in W.items() if re.search(OURS, v) and p not in KEPT]:
                del W[p]
            W.update(z.new[n])
        opened.change(n, act)


if __name__ == '__main__':
    main()
