"""The lamps of the Lava Depths, where SR2 has them (lava_lamps_parts.json: labyLamp01, 02, labyLampWall03 and the lamps on chains), and SR2's lights
without a lamp (lava_lights_parts.json: over the lava, along its streams, and the warm ones in the caves) as the game's unseen light blocks.

The violet between them is the zone's own ambient light (worldgen/biome/labyrinth_lava_depths.json). SR2's cool lights, and those of flowers that do not
stand yet, are left out. Works on the finished structures; it takes its own lamps, and the plants of lava_glow_70.py,
out first, so that it gives the same result when it runs again.
Run from the root of the repo, after lava_seal_70.py and before lava_rock_70.py and lava_glow_70.py: python -I -X utf8 scripts/sr2/lava_lamps_70.py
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
REACH = 8
FACES = ((231, 96, -44),)                                                     # before the face of the extractors' smaller stone slime, which no lamp reaches
OURS = 'hanging_lamp|lamp_chain|capsule_lamp|staff_lamp|ceiling_lamp|light\\[level=13,|lava_plant|spike_flower|ruby_grass'
UNSEEN = 'minecraft:light[level=13,waterlogged=false]'                       # brighter ones lose the zone's colour: the game's block light turns white near 15
CLEAR = 'lava\\[|copper_trim|round_lining|lamp|chain|pendant|minecraft:light|stairs|slab|glass|door|gate|statue|ring|pebble|shrub|switch|plate|barrier|pipe|pillar|arch|corner|_plant|flower|ruby_grass'


class Zone:
    def __init__(self, keep=False):
        self.rooms, self.home, self.box = {}, {}, {}
        for n in NAMES:
            m = json.load(open(os.path.join(deep.FOLDER, n + '_mechs.json'), encoding='utf-8'))
            deep.ORIGIN[n] = tuple(m['origin_mod_y100'])
            self.box[n] = [(o, o + s - 1) for o, s in zip(deep.ORIGIN[n], m['size'])]
        for n in NAMES:
            W = self.rooms[n] = deep.load_building(n)
            for p in [] if keep else [p for p, v in W.items() if re.search(OURS, v) and p not in KEPT]:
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
        if prop is not None:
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


def unseen(z, q):
    """in the air of the room, near the place it has in SR2; and as those lights reach further than the game's, once more on the floor some way off to
    each side that no wall hides"""
    def room(p):
        return p not in z.home and all(any((p[0], p[1] + s * h, p[2]) in z.home for h in span(1, 40)) for s in (1, -1))
    p, _ = near(z, q['at'], 4, room)
    if p is None or not z.put({p: UNSEEN}, None):
        return False
    for a, b in SIDES.values():
        way = [(p[0] + a * i, p[1], p[2] + b * i) for i in span(1, REACH)]
        if any(c in z.home for c in way):
            continue
        x, y, d = way[-1]
        low = next((y - h for h in span(0, 12) if (x, y - h - 1, d) in z.home), None)
        if low is not None and room((x, low, d)):
            z.put({(x, low + ((x, low + 1, d) not in z.home), d): UNSEEN}, None)
    return True


def main():
    z, log = Zone(), collections.defaultdict(list)
    here = os.path.dirname(os.path.abspath(__file__))
    for file in ('lava_lamps_parts.json', 'lava_lights_parts.json'):
        for q in json.load(open(os.path.join(here, file), encoding='utf-8')):
            done = {'hang': hang, 'staff': staff, 'wall': on_wall, 'lying': staff, 'round': on_wall, 'lava': unseen, 'warm': unseen}[q['kind']](z, q)
            log[('SR2 ' if done else 'no room: ') + q['kind']].append(q['at'])
    for p in FACES:
        log['face' if p in z.home or z.put({p: UNSEEN}, None) else 'no room: face'].append(p)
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
