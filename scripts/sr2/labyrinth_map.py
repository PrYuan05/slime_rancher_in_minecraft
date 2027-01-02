"""The map of the whole Grey Labyrinth: src/main/resources/data/mcslime/labyrinth/map.json, read by LabyrinthMap.

map.json is changed by hand (a building's corner, a statue, a spot where slimes come up). After a change:

    python -W ignore scripts/sr2/labyrinth_map.py zones    # which zone each place is in -> zones.bin, read by LabyrinthZones
    python -W ignore scripts/sr2/labyrinth_map.py check    # that map and buildings fit together

and then the unit test LabyrinthMapTest, which looks at the same things with the game's own blocks.

"blocks" is what stands in the buildings but not in their files: {group: [{"state", "data", "at": [[x, y, z], ...]}]}. Names and
numbers of doors, switches and statues are those of <building>_mechs.json and RisingRoutes.
"""
import collections
import gzip
import json
import os
import re
import struct
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
OUT = os.path.join(HERE, '../../src/main/resources/data/mcslime/labyrinth/')
BUILDINGS = os.path.join(HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld/')
ZONES = ['SKY', 'CORE', 'LAVA', 'WATER', 'DREAM', 'TERRARIUM', 'DREAM_NORTH', 'DREAM_WEST']
# built and then put there by the game, or kept only to compare with
NOT_LAID = {'core_hall_after', 'core_hall_core_after', 'core_road_bridge1', 'core_road_bridge2', 'ww_lower_b_walkway', 'terr_pillars_up', 'terr_pool_emitter', 'terr_ceiling_emitter', 'core_road_bell'}
NEAR = 24    # blocks: farther than this from every building it is the open Sky


def read():
    return json.load(open(OUT + 'map.json', encoding='utf-8'))


def zones():
    """One number per 4 x 4 x 4 cell: the zone of the nearest building."""
    from scipy import ndimage
    import check_joins as cj
    world, of = cj.World(), {b['name']: b['zone'] for b in read()['buildings']}
    kind = np.array([ZONES.index(of[n]) if n in of else -1 for n in world.names])[world.own]
    q = world.pos[kind >= 0] >> 2
    kind = kind[kind >= 0]
    lo, hi = q.min(0) - 8, q.max(0) + 9
    lo[1], hi[1] = 0, 64
    size = hi - lo
    count = np.zeros((len(ZONES),) + tuple(size), np.uint8)
    c = q - lo
    np.add.at(count, (kind, c[:, 0], c[:, 1], c[:, 2]), 1)
    best, some = count.argmax(0).astype(np.uint8), count.any(0)
    far, i = ndimage.distance_transform_edt(~some, return_indices=True)
    lab = best[i[0], i[1], i[2]]
    lab[far * 4 > NEAR] = 0
    raw = struct.pack('>iiiiii', *map(int, lo), *map(int, size)) + lab.transpose(1, 2, 0).astype(np.uint8).tobytes()    # y, z, x
    open(OUT + 'zones.bin', 'wb').write(gzip.compress(raw, 9, mtime=0))
    print('zones.bin: from', (lo * 4).tolist(), 'size', (size * 4).tolist(), {z: int((lab == k).sum()) for k, z in enumerate(ZONES)})


def check():
    m, wrong = read(), []
    names = [b['name'] for b in m['buildings']]
    wrong += [f'{n} is laid twice' for n, k in collections.Counter(names).items() if k > 1]
    for b in m['buildings']:
        if b['zone'] not in ZONES: wrong.append(f"{b['name']}: no zone {b['zone']}")
        f = BUILDINGS + b['name']
        if not os.path.exists(f + '.nbt'): wrong.append(f"{b['name']}: no such file")
        if os.path.exists(f + '_mechs.json'):
            at = json.load(open(f + '_mechs.json', encoding='utf-8')).get('origin_mod_y100')
            if at and list(at) != b['at']: wrong.append(f"{b['name']} stands at {b['at']}, its mechs file says {list(at)}")
    there = {f[:-4] for f in os.listdir(BUILDINGS) if f.endswith('.nbt')}
    unused = sorted(n for n in there - set(names) - NOT_LAID if '_lift_' not in n)
    at = collections.defaultdict(list)
    for g, rows in m['blocks'].items():
        for r in rows:
            for p in r['at']: at[tuple(p)].append((g, r['state']))
    wrong += [f'{p}: {v}' for p, v in at.items() if len(v) > 1]
    # the map's blocks are laid without being told of their neighbours: nothing puts a device's upper half there, and the light goes by over its head
    wrong += [f'{p}: {v[0][1]} without its upper half' for p, v in at.items() if re.match(r'mcslime:(light_orb|light_source|radiant_projector|harmonizer|labyrinth_bell_lamp)\b', v[0][1])
              and 'prisma_upper' not in str(at.get((p[0], p[1] + 1, p[2])))]
    flags = collections.defaultdict(lambda: [0, 0])
    for rows in m['blocks'].values():
        for r in rows:
            d = r.get('data', '')
            if 'GateId:"' in d: flags[d.split('GateId:"')[1].split('"')[0]]['door' in r['state'].split('[')[0]] += len(r['at'])
    print(len(names), 'buildings,', len(at), 'more blocks,', len(m['slimes']), 'places for slimes,', len(m['forage']), 'for forage')
    print('gates, keys and doors:', {k: tuple(v) for k, v in sorted(flags.items())})
    print('files that are not laid:', unused)
    print('wrong:', len(wrong), *wrong, sep='\n  ')
    return bool(wrong)


if __name__ == '__main__':
    sys.exit({'zones': zones, 'check': check}[sys.argv[1]]())
