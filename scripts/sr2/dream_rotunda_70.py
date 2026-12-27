"""Dreamland 23, the rotunda (SR2 zoneLabyrinthDreamland_B/cellSkyBridges_TheRotunda and Lighthouse_Pavilion) at 70%: a floating island behind the great wall
with the bronze door. West of its lawn broad stairs in three flights go up to a paved terrace, two stone slimes in round beds at their head. In the east
water falls from a pipe through two bowls into a round pool, and a paved way climbs past them to a pavilion on a tower of its own: a dome on five
pillars, glass all along its eastern half, a plort collector in the middle.

SR2's outer flights bend back a little: here they step back two blocks in five. The wall hangs four blocks over the ground in SR2: here it stands on it.
Feet: the lawn 149, the terrace 153, the pavilion 155, before its collector 156.
Run from the root of the repo, after dream_lighthouse_landing_70.py: python -I scripts/sr2/dream_rotunda_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, GLASS, COBALT, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_rotunda'
CORNER, BAND, SLAB = L + 'sky_round_corner', COPPER + '_round_corner', SMOOTH + '_slab[type=bottom]'
LAWN, TERRACE, HALL = 149, 153, 155                                                    # feet
DOOR, DOOR_Z = (-341, -337), (-75, -74)                                                # the bronze door: 5 wide, 5 high, 2 deep
WALL_X, WALL_TOP, BAYS = (-360, -329), 170, (-352.5, -338.5)                           # the great wall, its cornice, the middles of its two blind arches
PILLARS = ((-345, -74), (-332, -74))
FLIGHTS, FOOT = (-51, -16), -345                                                       # rows of the stairs, x of their lowest step
FLANKS = (-41, -26)                                                                    # the walls between the three flights
BEDS = ((-354.5, -40.5), (-354.5, -25.5))                                              # the beds with the stone slimes
PLANTERS = ((-359.5, -51.5), (-358.5, -11.5))                                          # those with the tall cypresses
POOL, BOWL, UPPER = (-326, -45), (-320, -41), (-318.5, -46)                            # the two bowls 2 further south than in SR2, clear of building 22's rock
HOUSE = (-291.5, -55.5)                                                                # the pavilion
COLUMNS = (-22.7, 34.5, -93.5, 119.5, 177)                                             # bearings of its pillars
COLLECTOR = (-293, HALL + 2, -57)                                                      # its north-western lower cell


def ledge(z):
    """how far the foot of the stairs stands back in a row"""
    return int(round(max(0, FLANKS[0] - z, z - FLANKS[1]) * .4))


# --- the great wall ---

def great_wall():
    x0, x1 = WALL_X
    niche = lambda x, y: any(abs(x + .5 - c) < 4.6 and y + .5 < 162.5 + np.sqrt(4.6 ** 2 - (x + .5 - c) ** 2) for c in BAYS)
    for x in span(x0, x1):
        for y in span(LAWN - 1, WALL_TOP - 1):
            for z in DOOR_Z:
                G[x, y, z] = COURSING if niche(x, y) and y > LAWN else SMOOTH
            if not niche(x, y):
                for z in (DOOR_Z[0] - 1, DOOR_Z[1] + 1):
                    G[x, y, z] = SMOOTH
    lay([(x, z) for x in span(x0 - 1, x1 + 1) for z in span(DOOR_Z[0] - 2, DOOR_Z[1] + 2)], (WALL_TOP,), SMOOTH)
    for c in PILLARS:
        for y in span(LAWN - 1, WALL_TOP + 1):
            r = 3.9 if y < LAWN + 2 or y > WALL_TOP - 2 else 2.95 if y < 160 or y > WALL_TOP - 4 else 2.3
            kit.rounded(disc(c, r), y, SMOOTH, CORNER)
        log['round pillars'] += 1
    mids = {'south': DOOR_Z[1] + 1, 'north': DOOR_Z[0] - 1}
    for way, z in mids.items():                                  # the copper arch over the door and the curves that wind over the wall, as far as the pillars let one see them
        kit.bows('z', z, way, ((9, (-338.5, 151.5), 0, 180), (17, (-342.5, 152.5), 20, 82), (9, (-345.5, 160.5), 5, 180), (15, (-354.5, 154.5), 20, 111)),
                 [(9, 'left', (-350, -350), (LAWN, 159))])
    for x in span(*DOOR):
        for z in span(DOOR_Z[0] - 3, DOOR_Z[1] + 3):
            for y in span(LAWN, LAWN + 4):
                G.pop((x, y, z), None)
                KEEP.add((x, y, z))


# --- the terrace and its stairs ---

def terrace(paved):
    """paved: the columns SR2 has in grey stone"""
    for x, z in paved:
        if (x, TERRACE - 1, z) in G and (x, TERRACE, z) not in G:
            G[x, TERRACE - 1, z] = SMOOTH
    for x, z in paved:                                           # its edge towards the grass is a wall of cut stone
        if (x, TERRACE - 1, z) in G and any((x + a, TERRACE - 1, z + b) not in G for a, b in kit.FLAT):
            for y in span(LAWN - 1, TERRACE - 2):
                if (x, y, z) in G:
                    G[x, y, z] = SMOOTH
    z0, z1 = FLIGHTS
    for z in span(z0, z1):
        foot = FOOT - ledge(z)
        for k in range(8):
            x, top = foot - k, 2 * LAWN + k + 1                  # in half blocks
            for y in span(LAWN, TERRACE + 4):
                G.pop((x, y, z), None)
            lay([(x, z)], span(LAWN - 2, top // 2 - 1), SMOOTH)
            if top % 2:
                G[x, top // 2, z] = SLAB
            KEEP.update((x, y, z) for y in span(LAWN, TERRACE + 2))
        for x in range(foot - 8, foot - 20, -1):                 # up to the terrace
            if (x, TERRACE - 1, z) in G:
                break
            lay([(x, z)], span(LAWN - 2, TERRACE - 1), SMOOTH)
        for x in range(foot - 1, foot - 14, -1):
            for y in span(TERRACE, TERRACE + 3):
                if G.get((x, y, z)) in (ROCK, LILAC):
                    del G[x, y, z]
    for z, x0, x1 in ((FLANKS[0], -352, -344), (FLANKS[1], -352, -344), (z0 - 1, -358, -348), (z1 + 1, -357, -340)):
        for x in span(x0, x1):
            lay([(x, z)], span(LAWN - 1, TERRACE - 1), SMOOTH)
            G[x, TERRACE, z] = SLAB
        log['flanks of the stairs'] += 1
    for (x, z), top in (((-344, FLANKS[0]), 154), ((-344, FLANKS[1]), 154), ((-348, z0 - 1), 153), ((-340, z1 + 1), 153)):                     # what is left of square pillars
        for q in box((x, x + 1), (LAWN, top), (z, z + 1) if z in (FLANKS[1], z1 + 1) else (z - 1, z)):
            G[q] = SMOOTH
    for c, r in (((-345.5, -33), 10.3), ((-349, -19.8), 5.9), ((-349.5, -47.3), 5.9)):                                                         # the paved half rounds at their foot
        for x, z in disc(c, r):
            if G.get((x, LAWN - 1, z)) in (LILAC, ROCK) and (x, LAWN, z) not in G:
                G[x, LAWN - 1, z] = SMOOTH
    for c in BEDS:
        for x, z in disc(c, 3.4):
            if (x, TERRACE - 1, z) in G or far(x, z, c) <= 2.6:
                lay([(x, z)], span(LAWN - 1, TERRACE - 2), SMOOTH)
                G[x, TERRACE - 1, z] = COPPER if far(x, z, c) > 2.6 else SMOOTH
        for x, z in disc(c, 2.6):
            for y in span(TERRACE, TERRACE + 3):
                G.pop((x, y, z), None)
            if far(x, z, c) > 1.6:
                G[x, TERRACE, z] = SLAB
    for c in PLANTERS:
        for x, z in disc(c, 3.6):
            if (x, TERRACE - 1, z) not in G or (x, TERRACE, z) in G and G[x, TERRACE, z] not in (ROCK, LILAC):
                continue
            for y in span(TERRACE, TERRACE + 3):
                if G.get((x, y, z)) in (ROCK, LILAC):
                    del G[x, y, z]
            G[x, TERRACE - 1, z] = SMOOTH if far(x, z, c) > 2.5 else LILAC
            if far(x, z, c) > 2.5:
                G[x, TERRACE, z] = SLAB


# --- the water ---

def water():
    wet = 'minecraft:water'
    hill = {(x, z) for x, z in disc(POOL, 8.9) if (x, LAWN, z) in G}
    rim = [c for c in disc(POOL, 8.9) if c not in hill and far(*c, POOL) > 7.7]
    kit.rounded(rim + [c for c in disc(POOL, 7.7)], LAWN, COPPER, BAND)
    for x, z in disc(POOL, 7.7):
        G[x, LAWN - 1, z] = SMOOTH
        G[x, LAWN, z] = ROCK if (x, z) in hill else wet
    for x, z in hill:
        if G.get((x, LAWN, z)) not in (ROCK, LILAC, wet):
            G[x, LAWN, z] = LILAC if (x, LAWN + 1, z) not in G else ROCK
    lay(rim, (LAWN - 1,), SMOOTH)
    for c, rows in ((BOWL, ((3.9, 148, 150), (4.9, 151, 154, 154))), (UPPER, ((2.2, 150, 152), (2.95, 153, 156, 156)))):
        r, _, top, _ = rows[-1]
        for x, z in disc(c, r):
            for y in span(rows[1][1], top + 4):
                G.pop((x, y, z), None)
        kit.body(c, rows)
        for x, z in disc(c, r - 1.05):
            G[x, top, z] = wet
            G.pop((x, top - 1, z), None)
            G[x, top - 1, z] = SMOOTH
        KEEP.update((x, top + h, z) for x, z in disc(c, r) for h in (1, 2))
    kit.pipe('z', span(-52, -49), (-319, 158), rings=(-49, -51))                         # out of the rock, over the rim of the upper bowl
    del G[-317, 156, -52]                                       # its end came out on the other side of the rock with this one cell
    for x in span(-320, -318):
        G[x, 157, -49] = wet
        G[x, 157, -48] = 'minecraft:water[level=1]'
    for x in (-320, -319):                                       # from the upper bowl into the lower one
        G[x, 156, -44] = 'minecraft:water[level=1]'
        G[x, 156, -43] = 'minecraft:water[level=2]'
        G[x, 155, -43] = 'minecraft:water[level=8]'
    for z in (-42, -41):                                         # and from that into the pool
        G[-325, 154, z] = 'minecraft:water[level=1]'
        G[-326, 154, z] = 'minecraft:water[level=2]'
        for y in span(LAWN + 1, 153):
            G[-326, y, z] = 'minecraft:water[level=8]'


# --- the pavilion ---

def pavilion():
    kit.body(HOUSE, ((11.4, 103, 136), (11.9, 137, 138, 137), (11.4, 139, 147), (11.9, 148, 148, 148), (12.4, 149, 150), (13, 151, 151), (13.5, 152, 152), (13.9, 153, 153)))
    kit.rounded(disc(HOUSE, 13.9), HALL - 1, COPPER, BAND)
    kit.rounded(disc(HOUSE, 13.9), 165, COPPER, BAND)
    for y, r in ((HALL - 1, 13), (165, 12.4)):
        for c in disc(HOUSE, r):
            G[c[0], y, c[1]] = COPPER if 8 < far(*c, HOUSE) <= 9.1 else SMOOTH
    for y in span(HALL, 164):
        for c in disc(HOUSE, 13.9):
            G.pop((c[0], y, c[1]), None)
        for c in disc(HOUSE, 13.4):
            if far(*c, HOUSE) > 12.35 and (bearing(*c, HOUSE) + 96) % 360 <= 180:
                G[c[0], y, c[1]] = GLASS
    for a in COLUMNS:
        c = tuple(int(round(HOUSE[i] + 12.2 * f(np.radians(a)))) for i, f in ((0, np.cos), (1, np.sin)))
        for q in box((c[0] - 2, c[0] + 1), (HALL, 164), (c[1] - 2, c[1] + 1)):
            if G.get(q) != GLASS:
                G.pop(q, None)
        kit.post(c, HALL, 164)
    kit.dome(HOUSE, 13.6, 166, 10.6, shell=2.5)
    top = max(y for (x, y, z), v in G.items() if (x, z) == (-292, -56))
    log[f'top of the dome {top}'] += 1
    kit.slits(HOUSE, 11.4, [(p['mid'][0], p['mid'][2]) for p in parts('labyrinthWindow01.*')], 141, high=4)
    for c in disc(HOUSE, 5.4):                                   # the steps up to the collector
        r = far(*c, HOUSE)
        G[c[0], HALL, c[1]] = SLAB if r > 4.4 else COPPER if r > 3.4 else SMOOTH
    kit.rounded(disc(HOUSE, 2.6), HALL + 1, SMOOTH, CORNER)
    KEEP.update(box((COLLECTOR[0] - 2, COLLECTOR[0] + 4), (HALL + 1, HALL + 5), (COLLECTOR[2] - 2, COLLECTOR[2] + 4)))
    for c in disc(HOUSE, 13.4):                                  # what is left of its wall in the north
        if far(*c, HOUSE) > 12.35 and 247 < bearing(*c, HOUSE) % 360 < 262:
            lay([c], span(HALL, 164), SMOOTH)
    kit.rim(HOUSE, 13.4, HALL, (92, 114), more=((103, 7, 9),))


def path():
    """ruinCube01: the paved square before the pavilion"""
    t = np.radians(34)
    for x in span(-316, -296):
        for z in span(-57, -36):
            a, b = x + .5 + 306.3, z + .5 + 46.3
            if max(abs(a * np.cos(t) + b * np.sin(t)), abs(b * np.cos(t) - a * np.sin(t))) < 5.4 and far(x, z, HOUSE) > 13.9:
                low = next((y for y in range(HALL + 1, HALL - 8, -1) if G.get((x, y, z)) in FULL), HALL - 4)
                for y in span(low + 1, HALL - 1):
                    G[x, y, z] = SMOOTH
                for y in span(HALL, HALL + 1):
                    if G.get((x, y, z)) in (ROCK, LILAC):
                        del G[x, y, z]
                G[x, HALL - 1, z] = SMOOTH


def flagstones():
    for p in parts('decoRuinBlockPath0[1-4]', lambda p: p['wide'] > 1.9):
        w = 2 if p['wide'] < 2.9 else 3
        x0, z0 = (int(round(p['mid'][k] - w / 2)) for k in (0, 2))
        for x in span(x0, x0 + w - 1):
            for z in span(z0, z0 + w - 1):
                y = next((h for h in range(p['feet'] + 2, p['feet'] - 3, -1) if (x, h, z) in G), None)
                if y is not None and G[x, y, z] in (LILAC, ROCK) and (x, y, z) not in kit.NEAR:
                    G[x, y, z] = SMOOTH


# --- low walls, slimes, lamps, plants ---

def old_wall(p):
    """ruinWall04: a wall that still stands three to five blocks high, square to the grid or along its diagonal"""
    a, b = p['look'][0], p['look'][2]
    way = max(((1, 0), (0, 1), (.7, .7), (.7, -.7)), key=lambda d: abs(d[0] * -b + d[1] * a))
    long = np.hypot(p['size'][0], p['size'][2])
    cells = {(int(np.floor(p['mid'][0] + way[0] * t + u)), int(np.floor(p['mid'][2] + way[1] * t))) for t in np.linspace(-long / 2 + .5, long / 2 - .5, 60) for u in ((0, .5) if way[0] * way[1] else (0,))}
    top = int(round(p['hi'][1]))
    for x, z in cells:
        low = next((h for h in range(top, top - 9, -1) if G.get((x, h, z)) in FULL), None)
        if low is not None:
            for y in span(low + 1, top - 1):
                G[x, y, z] = SMOOTH
    log['old walls'] += 1


def walls():
    for z, x0, x1 in ((-30, -330, -323),):
        for x in span(x0, x1):
            low = next(h for h in range(156, 140, -1) if G.get((x, h, z)) in FULL)
            for y in span(low + 1, 152):
                G[x, y, z] = SMOOTH
            if low < 153:
                G[x, 153, z] = SLAB
    old_wall(next(p for p in parts('ruinWall04', lambda p: abs(p['mid'][0] + 311) < 1 and abs(p['mid'][2] + 33.8) < 1)))
    for p in parts('ruinBlockRailing01'):
        kit.low_wall(p)
    for p in parts('ruinPillar02', lambda p: p['mid'][0] > -335):
        kit.cube(p, high=4, wide=2)


def slimes():
    kit.slimes(lambda p: next(((int(np.floor(c[0])), TERRACE, int(np.floor(c[1]))) for c in BEDS if far(p['mid'][0] - .5, p['mid'][2] - .5, c) < 2), None))


def fittings():
    lamp = lambda x, y, z, turn: [G.__setitem__((x, y + h, z), f'{L}niche_lamp[part={h},rotation={turn}]') for h in range(3)]
    for (x, y, z), turn in (((-343, LAWN, -43), 12), ((-343, LAWN, -24), 12), ((-367, TERRACE, -42), 12), ((-367, TERRACE, -19), 12), ((-347, LAWN, -54), 10), ((-347, LAWN, -17), 11)):
        at = spot((x, y, z), lambda q: kit.ground(q) and all(add(q, (0, h, 0)) not in G for h in (1, 2)), r=3)
        if at:
            lamp(*at, turn)
        log['slim lamps' if at else 'no place for a slim lamp'] += 1
    kit.staffs()
    kit.hangings(lambda p: True, 165, lambda x, z: tuple(m + (v - m) * min(1, 11 / far(x - .5, z - .5, HOUSE)) for v, m in zip((x, z), HOUSE)))          # SR2 has some of them in the glass
    for p in parts('labyLampHanging02'):                         # the other hanging lamps: the same as the first kind
        x, z = (int(np.floor(p['mid'][k])) for k in (0, 2))
        if not any((x, y, z) in G or (x, y, z) in KEEP for y in range(159, 165)):
            kit.strand(x, 161, z, 'lamp_chain', [f'{L}hanging_lamp[part={h},rotation=0]' for h in (1, 0)])
    for p, shape, plant in (((-288, HALL, -45), 'round', 'dream'), ((-290, HALL, -67), 'low', 'blue'), ((-302, HALL, -46), 'tall', 'dream'), ((-303, HALL, -56), 'round', 'pink')):
        kit.pot(shape, p, plant)


def plants():
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    trunks = parts('labyTree01[ab]_LOD00')
    for p in parts('labyTree01b?_leaves.*'):
        kit.grow(p, trunks)
    for p in parts('FieldsTree0[123].*'):
        kit.cypress(at(p), int(p['size'][1]), p['wide'], COBALT, sharp=p['size'][1] > 9)
    for p in parts('fieldsBush0[12].*'):
        kit.bush(at(p), min(2.4, p['wide']), COBALT)
    for p in parts('rockFields0[1-9].*', lambda p: 1.5 < p['wide'] < 5):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.2)
    for p in [p for p, v in G.items() if 'leaves' in v and p not in kit.NEAR and p not in kit.CROWNED and not any(add(p, d) in G for d in kit.SIX)]:
        del G[p]
        log['lone leaves taken away'] += 1


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .08 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(23)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_lighthouse_landing', lambda x, y, z: z > -110)
    for p in kit.NEAR:
        del G[p]
    masonry = [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(('laby', 'ruin', 'Design', 'area'))]
    grey = {i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith('cliffCurved01C') and p['hi'][1] > 152 and p['lo'][0] + p['hi'][0] < -720}
    sheet = kit.rocks(NAME, [i for i in range(len(kit.PARTS)) if i not in grey])
    G.update(kit.rocks(NAME, masonry))
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    terrace({(x, z) for x, y, z in sheet if y == TERRACE - 1})
    great_wall()
    path()
    water()
    pavilion()
    kit.hollow()
    G.update(kit.NEAR)
    slimes()
    flagstones()
    walls()
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)
    for p in box((-350, -348), (LAWN, LAWN + 1), (-69, -67)):      # a gap in the low garden wall: the way back from the grass round the terrace
        if 'sky_smooth' in G.get(p, ''):
            del G[p]
            log['gap in the low wall'] += 1
    kit.no_pits(shut=False)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    for start, name, goals in (((-339, LAWN, -79), 'before the bronze door', {'the lawn': (-339, LAWN, -60), 'the terrace': (-364, TERRACE, -33), 'the northern flight': (-360, TERRACE, -45), 'the southern flight': (-360, TERRACE, -20),
                                                                              'the pavilion': (-300, HALL, -50), 'its collector': (-289, HALL + 1, -56), 'the grass west of the terrace': (-380, LAWN, -36), 'the pool': (-331, LAWN + 1, -47)}),):
        seen, lost = kit.reach(start)
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
            log[f"from {name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY from {name} to {what}'] += 1
    wet = {p for p, v in G.items() if v.startswith('minecraft:water')}
    print('water that runs out', [p for p in wet if any(add(p, d) not in G for d in kit.SIX if d[1] < 1) and not ('level=' in G[p])][:10], len(wet))
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])
    print('stone slimes', kit.SLIMES)


def lists():
    mid = lambda p: tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi']))
    node = lambda key: sorted({mid(p) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkyBridges_TheRotunda、cellSkyBridges_Lighthouse_Pavilion',
        'build_note': 'scripts/sr2/dream_rotunda_70.py。草地 149，鋪石平台 153，圓頂亭 155，收集器前 156。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放燈塔降落台（第 22 棟），再放這一棟。',
        'joints': {'北': f'大牆上的銅門（x {DOOR[0]}..{DOOR[1]}，z {DOOR_Z[0]}..{DOOR_Z[1]}，腳高 {LAWN}）接燈塔降落台的坡頂（z -76）。',
                   '西': '鋪石平台的西緣直接接迷宮（第 24 棟）的東門（x -370..-368，z -33..-29，腳高 153）。'},
        'mechs': [{'kind': 'labyrinth_bronze_door（拱形銅門 5×5×2）', 'sr2_node': 'labyDoorSimple_bronze_0（在 cellSkyBridges_LighthouseLanding 裡）', 'at': (DOOR[0], LAWN, DOOR_Z[0]), 'sr2_centre_mod': [-339.0, 152.0, -74.0], 'facing': 'north',
                   'block': 'mcslime:labyrinth_bronze_door（PR 299，還沒合進 main）', 'cells': f'x {DOOR[0]}..{DOOR[1]}，y {LAWN}..{LAWN + 4}，z {DOOR_Z[0]}..{DOOR_Z[1]}；門洞已經留空，可以整組放。',
                   'links_to': '不確定，推論是燈塔降落台（第 22 棟）西邊涼亭裡的圓按鈕。',
                   'flag': 'switch:dream_rotunda', 'flag_note': 'RisingRoute.DREAM_ROTUNDA：降落台的圓按鈕開圓廳的銅門（推論）。'},
                  {'kind': 'shadow_plort_collector（寶石收集器）', 'sr2_node': 'objLabyShadowPlortCollector / ShadowPlortDial', 'at': COLLECTOR, 'sr2_centre_mod': [-291.4, 158.5, -55.6], 'facing': 'east',
                   'block': 'mcslime:shadow_plort_collector[claimed=false,facing=east,fill=0,small=true]', 'cells': '3×3×3；mod／struct 是西北下角。', 'links_to': '待查（和塔 C 的收集器一樣）'}],
        'not_built': {'寶箱 nodeCrate': node('nodeCrate')[::4], '環尾雕像的觸發點 nodeRingtailStatueTrigger': sorted({mid(p) for p in kit.PARTS if p['mesh'] == 'nodeRingtailMesh'}),
                      '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': sorted({mid(p) for p in kit.PARTS if p['mesh'] == 'Sphere'}),
                      '彩虹火牆 PrismaBarrier（只記中心；高 10）': sorted({tuple(round(v) for v in mid(p)) for p in kit.PARTS if 'PrismaBarrierPlane' in p['mesh']})},
        'decor': {'改過的': ['大牆在 SR2 底下懸空四格，這裡一路接到地面；牆上的銅線嵌在牆面裡。', '寬階梯兩側的兩段原本彎向後面，改成每五排退兩格。', '階梯邊和涼亭邊的碎石堆沒有做（靠在矮牆旁邊會很亂）。',
                          '兩種吊燈都用同一種 labyrinth_hanging_lamp。', '水管口的漩渦鐵蓋沒有做。', '兩個水盆比 SR2 往南 2 格，避開第 22 棟的岩壁，水管才露得出來。']}}


def main():
    build()
    check()
    print({k: v for k, v in log.items() if v})
    kit.out()
    for n, p in kit.pieces(12):                                  # slivers of rock that hang in the air
        if n == 1 and 'slime' not in G[p]:                       # what building 22's rock has cut off
            del G[p]
        elif G[p] in (ROCK, LILAC, SMOOTH):
            todo = [p]
            while todo:
                q = todo.pop()
                if G.pop(q, None):
                    todo += [add(q, d) for d in kit.SIX if G.get(add(q, d)) in (ROCK, LILAC, SMOOTH)]
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
