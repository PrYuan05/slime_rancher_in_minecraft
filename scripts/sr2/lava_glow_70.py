"""The glowing plants of the Lava Depths, where SR2 has them (lava_glow_parts.json: decoMagmaGrass, decoMagmaFlower, the pots of labyPottery01_lava, and
the clumps under SR2's flowerLights), and what the rooms get that have none in SR2 (EXTRA: ours, at the foot of the walls, with small pools of lava).

The mod's own plants stand for SR2's: labyrinth_lava_plant (light 10), ember_spike_flower, labyrinth_ruby_grass, potted_lava_plant. It takes its own
plants out first, so that it gives the same result when it runs again.
Run from the root of the repo, after lava_rock_70.py: python -I -X utf8 scripts/sr2/lava_glow_70.py
"""
import collections
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lava_lamps_70 as lamps
import lava_open_70 as opened
from lava_deep import span

PLANT, FLOWER, GRASS, POT = ('mcslime:' + n for n in ('labyrinth_lava_plant', 'ember_spike_flower', 'labyrinth_ruby_grass', 'potted_lava_plant'))
CLUMPS = {'flower': (FLOWER, PLANT), 'clump': (PLANT, GRASS, PLANT, FLOWER), 'tuft': (PLANT,), 'pot': (POT,)}
LAVA = 'minecraft:lava[level=0]'
# rooms that have no glowing plants in SR2: (how many clumps, how many pools)
EXTRA = {'mid_tunnel': (7, 2), 'cave_b': (9, 3), 'tunnel_a': (7, 0), 'gold_tunnel': (9, 0), 'bell': (4, 0)}
SOFT = 'soft_rock_ember|ember_clay|cave_rock|cave_wall|ash_rock|packed_mud|boulder'
SPACE = 5
TERRARIUM = ((389, 100, -27), (398, 156, -1))                                   # terr_gold reaches into the box of the gold tunnel here


def stands(z, p):
    x, y, d = p
    if all(a <= v <= b for v, a, b in zip(p, *TERRARIUM)):
        return False
    return p not in z.home and (x, y + 1, d) not in z.home and z.full((x, y - 1, d)) and any((x, y + h, d) in z.home for h in span(2, 40))


def clump(z, at, blocks, room=None):
    """the first block at the place nearest to `at`, the others beside it"""
    p, _ = lamps.near(z, at, 3, lambda p: stands(z, p) and (room is None or z.home[p[0], p[1] - 1, p[2]] == room))
    if p is None or not z.put({p: blocks[0]}, (p[0], p[1] - 1, p[2])):
        return False
    ring = [(a, b) for a, b in ((1, 0), (0, 1), (-1, 0), (0, -1), (1, 1), (-1, -1))]
    turn = (p[0] * 5 + p[2] * 3) % len(ring)
    left = list(blocks[1:])
    for a, b in ring[turn:] + ring[:turn]:
        c = next(((p[0] + a, p[1] + h, p[2] + b) for h in (0, -1, 1) if stands(z, (p[0] + a, p[1] + h, p[2] + b))), None)
        if left and c and z.put({c: left[0]}, (c[0], c[1] - 1, c[2])):
            left.pop(0)
    return True


def inside(z, room):
    """the free cells of the room that are joined to its lamps and lights"""
    seen = {p for p, n in z.home.items() if n == room and re.search(lamps.OURS, z.at(p))}
    todo = list(seen)
    while todo:
        p = todo.pop()
        for i in range(3):
            for s in (1, -1):
                c = tuple(v + s * (i == k) for k, v in enumerate(p))
                if c not in seen and c not in z.home and all(a <= v <= b for v, (a, b) in zip(c, z.box[room])):
                    seen.add(c)
                    todo.append(c)
    return seen


def feet(z, room, free):
    """the floor cells of clay and rock at the foot of a wall"""
    for p in sorted(p for p, n in z.home.items() if n == room and re.search(SOFT, z.at(p)) and (p[0], p[1] + 1, p[2]) in free and stands(z, (p[0], p[1] + 1, p[2]))):
        if any(z.full((p[0] + a, p[1] + 1, p[2] + b)) and z.full((p[0] + a, p[1] + 2, p[2] + b)) for a, b in lamps.SIDES.values()):
            yield p


def pool(z, room, p):
    """up to five cells of the floor turn to lava, each with full blocks under it and round it"""
    def holds(c, own):
        x, y, d = c
        return z.home.get(c) == room and z.full(c) and stands(z, (x, y + 1, d)) and z.full((x, y - 1, d)) and all(
            (x + a, y, d + b) in own or z.full((x + a, y, d + b)) for a, b in lamps.SIDES.values())
    own = [p]
    if not holds(p, own):
        return None
    for a, b in ((1, 0), (0, 1), (-1, 0), (0, -1)):
        c = (p[0] + a, p[1], p[2] + b)
        if holds(c, own):
            own.append(c)
    # room to walk round it
    free = sum(stands(z, (p[0] + a, p[1] + 1 + h, p[2] + b)) for a in span(-4, 4) for b in span(-4, 4) for h in (-1, 0, 1))
    return own if len(own) >= 3 and free >= 30 else None


def apart(p, taken, r):
    return all(max(abs(p[i] - q[i]) for i in range(3)) >= r for q in taken)


def main():
    z, log = lamps.Zone(keep=True), collections.Counter()
    gone = collections.defaultdict(list)
    for p, n in list(z.home.items()):
        if z.at(p).split('[')[0] in (PLANT, FLOWER, GRASS, POT):
            gone[n].append(p)
            del z.rooms[n][p], z.home[p]
    here = os.path.dirname(os.path.abspath(__file__))
    taken, stood = collections.defaultdict(list), []
    for q in sorted(json.load(open(os.path.join(here, 'lava_glow_parts.json'), encoding='utf-8')), key=lambda q: q['kind'] != 'pot'):   # the grass grows in the pots
        at = list(q['at'])
        if q['name'].startswith('flowerLight'):                                # the light hangs over its flowers
            x, y, d = (int(v // 1) for v in at)
            at[1] = next((y - h for h in span(0, 9) if (x, y - h - 1, d) in z.home), y)
        if not apart(at, stood, 2):                                            # SR2 packs its beds tighter than whole blocks can
            log['beside another'] += 1
            continue
        stood.append(at)
        log[('SR2 ' if clump(z, at, CLUMPS[q['kind']]) else 'no room: ') + q['kind']] += 1
    pools = json.load(open(os.path.join(here, 'lava_glow_pools.json'), encoding='utf-8'))
    for name, (plants, lakes) in EXTRA.items():
        room = 'lava_' + name
        free = inside(z, room)
        if name not in pools:
            pools[name] = []
            for p in feet(z, room, free):
                own = len(pools[name]) < lakes and apart(p, [c[0] for c in pools[name]], 9) and pool(z, room, p)
                if own:
                    pools[name].append(own)
        for own in pools[name]:
            taken[name].append(own[0])
            for p in map(tuple, own):
                z.rooms[room][p] = z.new[room][p] = LAVA
        spots = list(feet(z, room, free))
        spots.sort(key=lambda p: ((p[0] * 7919 + p[2] * 104729 + p[1] * 31) % 1009, p))                   # spread over the room, the same every time
        for p in spots:
            if len(taken[name]) - len(pools[name]) < plants and apart(p, taken[name], SPACE) and clump(z, (p[0], p[1] + 1, p[2]), CLUMPS['clump'], room):
                taken[name].append(p)
        log['ours ' + name] = len(taken[name])
    open(os.path.join(here, 'lava_glow_pools.json'), 'w', encoding='utf-8', newline='\n').write(json.dumps(pools) + '\n')
    print(dict(sorted(log.items())))
    for n in lamps.NAMES:
        def act(W, n=n):
            for p in gone[n]:
                del W[p]
            W.update(z.new[n])
        opened.change(n, act)


if __name__ == '__main__':
    main()
