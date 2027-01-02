"""The labyrinth's jars (SR2's nodeCrate) to data/mcslime/labyrinth/map.json, group "labyrinth_jar": place as in SR2 at 70%, brought to our floor. One that has
no floor of ours near it, or whose place is taken, is left out; so is one in the way of something that moves. Over a pool it swims.

Run from the root of the repo, after the buildings have changed (the scenes are the main checkout's sr2_resource):
  python -I -X utf8 -W ignore scripts/sr2/labyrinth_jars.py <folder of the scenes' glb files>
"""
import collections
import glob
import gzip
import json
import os
import re
import struct
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import check_joins as J
import flame_walls as F

ROOT = os.path.join(HERE, '../..')
MAP = os.path.join(ROOT, 'src/main/resources/data/mcslime/labyrinth/map.json')
SCENES = {**F.SCENES, 'zoneLabyrinthTerrarium_Entry': 'AT', 'zoneLabStrandEntranceMain_B': 'BW'}
JAR = 'mcslime:labyrinth_jar'


def sr2(folder):
    out = []
    for scene, (frame, zone) in SCENES.items():
        with open(f'{folder}/{scene}.glb', 'rb') as f:
            f.read(12)
            g = json.loads(f.read(struct.unpack('<II', f.read(8))[0]))

        def walk(i, m):
            d = g['nodes'][i]
            m = m @ F.matrix(d)
            if d.get('name', '').startswith('nodeCrate'):
                out.append((F.ZONES[zone], F.ours(frame, m[:3, 3])))
                return
            for c in d.get('children', ()):
                walk(c, m)
        for r in g['scenes'][0]['nodes']:
            walk(r, np.eye(4))
    return out


def moving():
    """the boxes that RisingRoute's buildings sweep: where a jar would be in the way"""
    text = open(os.path.join(ROOT, 'src/main/java/com/pryuan/mcslime/mechanic/rising/RisingRoute.java'), encoding='utf-8').read()
    out = []
    for name, x, y, z, more in re.findall(r'sr2_bld/(\w+)"\), new BlockPos\((-?\d+), (-?\d+), (-?\d+)\)([^;\n]*)', text):
        raw = gzip.open(os.path.join(ROOT, f'src/main/resources/data/mcslime/structure/sr2_bld/{name}.nbt')).read()
        i = raw.index(b'\x09\x00\x04size\x03') + 12
        w, h, d = struct.unpack_from('>3i', raw, i)
        way = max([abs(int(n)) for n in re.findall(r'-?\b\d+\b', more)] or [0])
        out.append((name, int(x) - 1, int(y) - way - 1, int(z) - 1, int(x) + w, int(y) + h + way + 1, int(z) + d))
    return out


def main(folder):
    text = open(MAP, encoding='utf-8', newline='').read()
    nl = '\r\n' if '\r\n' in text else '\n'
    text = re.sub(r'    "labyrinth_jar": \[.*?\],\r?\n', '', text, flags=re.S)
    map_ = json.loads(text)
    w = J.World()
    key = {k: i for i, k in enumerate(w.key.tolist())}
    full = {i for i, k in enumerate(w.kinds) if k == 1}

    def at(x, y, z):
        i = key.get(int(J.pack(np.array([[x, y, z]]))[0]))
        return None if i is None else w.sid[i]
    empty = lambda p: at(*p) is None or w.states[at(*p)].startswith('minecraft:air')
    taken = {tuple(p) for rows in map_['blocks'].values() for r in rows for p in r['at']} | {tuple(s['at']) for s in map_['slimes']} | {tuple(s['at']) for s in map_['forage']}
    wide = [(tuple(b['at']), 2.5) for b in map_['bells']] + [(tuple(g['at']), 3) for g in map_['gordos']] + [(tuple(a['at']), 2.5) for a in map_['arrivals'].values() if isinstance(a, dict) and 'at' in a]
    ways = moving()
    out, left, used = {False: [], True: []}, collections.defaultdict(list), set()
    for zone, (x, y, z) in sr2(folder):
        if zone == 'waterworks' and -214 < x < -191 and 213 < z < 243 and 55 < y < 69:
            x -= 6                                                 # the water sanctuary stands six blocks west of SR2's place (ww_water_70.py)
        why, found = 'no floor', None
        for dx, dz in sorted(((a, b) for a in (-1, 0, 1) for b in (-1, 0, 1)), key=lambda t: abs(t[0]) + abs(t[1])):
            X, Z = int(np.floor(x)) + dx, int(np.floor(z)) + dz
            for Y in sorted(range(int(np.floor(y)) - 3, int(np.floor(y)) + 4), key=lambda v: abs(v - y)):
                p, under = (X, Y, Z), at(X, Y - 1, Z)
                if under is None or not empty(p) or not empty((X, Y + 1, Z)):
                    continue
                swims = w.states[under] in ('minecraft:water', 'minecraft:water[level=0]')
                if not swims and under not in full:
                    continue
                if p in taken or p in used or (X, Y + 1, Z) in taken or (X, Y - 1, Z) in taken or any(np.hypot(X - c[0], Z - c[2]) < r and abs(Y - c[1]) < 6 for c, r in wide):
                    why = 'taken'
                    continue
                if any(a <= X <= d and b <= Y <= e and c <= Z <= f for _, a, b, c, d, e, f in ways):
                    why = 'in the way of what moves'
                    continue
                found = p, swims
                break
            if found:
                break
        if not found:
            left[why].append([zone, *np.round((x, y, z), 1).tolist()])
            continue
        used.add(found[0])
        out[found[1]].append(list(found[0]))
    rows = [f'      {{"state": "{JAR}[afloat={str(s).lower()},broken=false,wild=true]", "at": [{", ".join(json.dumps(p, separators=(",", ":")) for p in sorted(v))}]}}' for s, v in out.items() if v]
    mark = f'  "blocks": {{{nl}'
    assert text.count(mark) == 1, 'blocks'
    text = text.replace(mark, mark + f'    "labyrinth_jar": [{nl}' + f',{nl}'.join(rows) + f'{nl}    ],{nl}')
    json.loads(text)
    open(MAP, 'w', encoding='utf-8', newline='').write(text)
    print(len(out[False]), 'stand,', len(out[True]), 'swim')
    for why, v in left.items():
        print(why, len(v), v)


if __name__ == '__main__':
    main(sys.argv[1])
