"""The Labyrinth's walls of rainbow flames (SR2's PrismaBarrier), to data/mcslime/labyrinth/flame_walls.json: read by FlameWalls, they burn while their zone
is disrupted. SR2 has 204 of them. Place, direction and width are SR2's at 70%; the foot is brought to our floor, and the top is nine tenths of SR2's plane (its
upper edge is clear), but no higher than the ceiling. One without a floor of ours under it is left out. The places the user has seen (the first 13, 2026-12-24)
stay as they are.

Run from the root of the repo, after the buildings have changed (the scenes are the main checkout's sr2_resource):
  python -I -X utf8 -W ignore scripts/sr2/flame_walls.py <folder of the scenes' glb files>
"""
import collections
import json
import math
import os
import re
import struct
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import check_joins as J

OUT = os.path.join(HERE, '../../src/main/resources/data/mcslime/labyrinth/flame_walls.json')
# the scenes lie in three frames (SKILL.md of mcslime-sr2-rebuild): which, and the mod's zone
SCENES = {'zoneLabyrinthHub': 'AS', 'zoneLabyrinthHub_B': 'BS', 'zoneLabyrinthHub_C': 'BS', 'zoneLabyrinthDreamland': 'AD', 'zoneLabyrinthDreamland_B': 'BD',
          'zoneLabyrinthDreamland_C': 'BD', 'zoneLabyrinthTerrarium_FoyerGazebo': 'AT', 'zoneLabyrinthTerrarium_JungleGlacier': 'AT', 'zoneLabValleyEntrance': 'AL',
          'zoneLabValleyEntrance_B': 'BL', 'zoneLabStrandEntrance': 'SW'}
ZONES = {'S': 'impossible_sky', 'D': 'dream_land', 'T': 'terrarium', 'L': 'lava_depths', 'W': 'waterworks'}
LARGEST, LOWEST = 31, 3                                                # FlameWall.LARGEST; lower than this it stops nobody


def ours(frame, v):
    fx, fz, y = .7 * (v[0] - 1378), 20 - .7 * (v[2] + 1059), 100 + .7 * (v[1] - 73)
    return np.array({'A': (fz + 67.7, y, fx + 1241), 'B': (-fx - 1498, y, fz - 89.6), 'S': (-fx - 1025, y, fz + 314.7)}[frame])


def matrix(d):
    if 'matrix' in d:
        return np.array(d['matrix'], float).reshape(4, 4).T
    m, (x, y, z, w) = np.eye(4), d.get('rotation', (0, 0, 0, 1))
    m[:3, :3] = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                          [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]) * d.get('scale', (1, 1, 1))
    m[:3, 3] = d.get('translation', (0, 0, 0))
    return m


def sr2(folder):
    """{zone, at, yaw, width, high}: the two planes of each PrismaBarrier"""
    out = []
    for scene, (frame, zone) in SCENES.items():
        with open(f'{folder}/{scene}.glb', 'rb') as f:
            f.read(12)
            g = json.loads(f.read(struct.unpack('<II', f.read(8))[0]))
        nodes, acc = g['nodes'], g['accessors']

        def planes(i, m):
            d = nodes[i]
            m = m @ matrix(d)
            if 'mesh' in d and d.get('name', '').startswith('PrismaBarrierPlane'):
                q = acc[g['meshes'][d['mesh']]['primitives'][0]['attributes']['POSITION']]
                yield np.array([ours(frame, (m @ [*p, 1])[:3]) for p in np.array(np.meshgrid(*zip(q['min'], q['max']))).T.reshape(-1, 3)])
            for c in d.get('children', ()):
                yield from planes(c, m)

        def walk(i, m):
            d = nodes[i]
            if re.fullmatch(r'PrismaBarrier( \(\d+\))?', d.get('name', '')):
                P = list(planes(i, m))[:2]
                if P:
                    one, far = P[-1][:, [0, 2]], 0
                    for Q in P:
                        H = Q[:, [0, 2]]
                        far = max(far, max(np.linalg.norm(a - b) for a in H for b in H))
                    a, b = max(((a, b) for a in one for b in one), key=lambda t: np.linalg.norm(t[0] - t[1]))
                    out.append(dict(zone=ZONES[zone], at=ours(frame, (m @ matrix(d))[:3, 3]), yaw=math.degrees(math.atan2(*(b - a)[::-1])) % 180, width=float(far),
                                    high=float(max(np.ptp(Q[:, 1]) for Q in P))))
            for c in d.get('children', ()):
                walk(c, m @ matrix(d))
        for r in g['scenes'][0]['nodes']:
            walk(r, np.eye(4))
    return out


def main(folder):
    w = J.World()
    full = J.HARD[w.kinds[w.sid]] | np.array([s in ('water', 'lava') for s in w.short])[w.sid]      # a flame stands on a pool, not in it
    keys, own = w.key[full], w.own[full]

    def at(x, y, z):
        k = J.pack(np.array([[x, y, z]]))[0]
        i = np.searchsorted(keys, k)
        return i if i < len(keys) and keys[i] == k else None

    was = json.load(open(OUT, encoding='utf-8'))[:13]
    out, none, seeds = list(was), [], collections.Counter(e['seed'] for e in was)
    for o in sr2(folder):
        x, y, z = o['at']
        if any(math.hypot(e['x'] - x, e['z'] - z) < 1 and abs(e['y'] - y) < 3 for e in was):
            continue
        floors, houses, heads = [], collections.Counter(), []
        for t in np.arange(-o['width'] / 2 + .25, o['width'] / 2, .5):
            bx, bz = math.floor(x + t * math.cos(math.radians(o['yaw']))), math.floor(z + t * math.sin(math.radians(o['yaw'])))
            here = [Y for Y in range(math.floor(y) - 4, math.floor(y) + 5) if at(bx, Y - 1, bz) is not None and at(bx, Y, bz) is None]
            if here:
                f = min(here, key=lambda Y: abs(Y - y))
                floors.append(f)
                houses[w.names[own[at(bx, f - 1, bz)]]] += 1
                heads.append(next((k for k in range(f, f + LARGEST) if at(bx, k, bz) is not None), f + LARGEST))
        houses.pop('base', None)
        if not houses or len(floors) < o['width']:                     # (two looks to a block) half of it over nothing
            none.append([*np.round(o['at'], 1).tolist(), o['zone'], round(o['width'], 1), len(floors)])
            continue
        many = collections.Counter(floors)
        mode = max(many, key=lambda f: (many[f], -f))
        foot = min(f for f, n in many.items() if n >= 2 and f >= mode - 2 or f == mode)      # over a step: from the lower side, so that nobody sees under it
        high = min(.9 * o['high'] + mode - foot, sorted(heads)[len(heads) // 2] - foot, LARGEST)
        if high < LOWEST:
            none.append([*np.round(o['at'], 1).tolist(), o['zone'], 'low', round(high, 1)])
            continue
        out.append(dict(building=houses.most_common(1)[0][0], zone='mcslime:labyrinth_' + o['zone'], x=round(float(x), 2), y=foot, z=round(float(z), 2), yaw=round(o['yaw'], 1),
                        width=round(min(o['width'], LARGEST), 2), height=round(high, 1), radius=0, seed=len(out) * 40 % 250))
    with open(OUT, 'w', encoding='utf-8', newline='\n') as f:
        f.write('[\n' + ',\n'.join('  ' + json.dumps(e) for e in out) + '\n]\n')
    print(len(out), 'walls:', dict(collections.Counter(e['zone'][18:] for e in out)))
    print(dict(collections.Counter(e['building'] for e in out)))
    print('left out:', none)


if __name__ == '__main__':
    main(sys.argv[1])
