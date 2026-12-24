"""The button room at 70% (SR2 zoneLabyrinthHub, cellHubEntrance_Courtyard), to sr2_bld/strand_exit_courtyard.nbt.

Laid from the sizes of SR2's cylinders, rings and columns, as the garden is; what grows in it follows the user's recording
(play4 seg_003, 3:12 to 3:22).

Frame: x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059); s = SR2's own. South is +z. feet: the height one stands at.

  pavilion   round, its middle (38.5, 124.8), radius 12, feet 108. Its floor and its south half belong to the garden (garden_70.py);
             here are the button, the six columns, the two tall windows, the ring of beams and the roof. Seen from inside the
             ceiling is round_lining_model's: a wall between two steel bars, two rings, a shallow dome with one rib across it
  door       in the north wall, two thick and flat for 9 x 9 round it: the round door (LabyrinthRoundDoorBlock), 5 x 5 x 2 cells, its
             frame 7.75 across; shut, and the button opens it. Like the button it is in the .nbt
  courtyard  two drums, feet 105: the steps, a fountain, two basins against the hills, a low wall along the edge
  north      Tower B's terrace, feet 105, level with it

The round linings of the connection and the garden are numbered first, so their files stay good: after either of those scripts run
this one again. Cells that the garden, the towers or the bridges hold are left to them.

Run from the root of the repo: python -I scripts/sr2/courtyard_70.py [--out=<.nbt>] [--dry]        --dry: no models written
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import connection_70 as south
import garden_70 as garden
import round_lining_model as lining
import sr2_building
from garden_70 import CORNICE, GLASS, G, L, MOSS, PAVING, SIDE, SIX, FLAT, SMOOTH, STEEL, WATER, add, body, box2, disc, empty, log, ring, span

BLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = BLD + 'strand_exit_courtyard.nbt'
NEAR = {'tower_a': (31, 76, 66), 'tower_b': (-26, 52, 46), 'lower_bridge': (19, 76, 6), 'main_bridge': (52, 72, 19)}
GROUND, FLOOR, SILL = 105, 108, 110     # feet: the courtyard, the pavilion, the doorway
PAV = (38.5, 124.8)
DRUMS = [((40.7, 104.2), 16.9, 92, GROUND), ((40.7, 104.2), 16.4, 72, 93), ((37.9, 122), 19.5, 89, GROUND), ((37.9, 122), 18.6, 73, 91)]     # labyBuildingCylinder_Base
FOUNTAIN = (38.5, 97.5)                 # SR2's stands 2 further south, its rim in the last steps
BASINS = [(FOUNTAIN, 5.2), ((23.3, 119.6), 5.1), ((45.3, 114.4), 3.9)]
MOUNDS = [((51.8, 121), 4.2, 109.4), ((31.2, 115.8), 2.9, 107.1), ((48.7, 118), 2.7, 106.2), ((19, 119.3), 2.3, 107.3)]                         # areaFieldsHill01: middle, radius, top
COLUMNS = [(32, 116), (44, 116), (30, 124), (46, 124), (27, 122), (49, 122)]                          # the first two and the last two stand half in the wall
RUINS = [(28, 99, 10), (35, 91, 10)]    # x, z, height
BUTTON = (36, FLOOR, 123)               # its low corner
DOOR = (38, 112)                        # x, y of the round door's middle cell; z 114 and 115, it looks south

BESIDE = {}
far = garden.far


def neighbours():
    garden.build()                                                                       # its linings, and the connection's before them
    BESIDE.update(G)
    BESIDE.update(garden.BESIDE)
    for name, at in NEAR.items():
        _, P, C, names, _ = check_building.load(BLD + name + '.nbt')
        for p, c in zip((P + np.array(at)).tolist(), C.tolist()):
            BESIDE[tuple(p)] = names[c]
    G.clear()
    log.clear()
    garden.LINING.clear()
    garden.KEEP.clear()
    garden.BESIDE = {}                                                                   # its helpers work on all of G from here on
    garden.MID, garden.RADIUS = PAV, 1000
    random.seed(11)


# --- stone ---

def drums():
    for mid, r, y0, y1 in DRUMS:
        body(disc(mid, r), y0, y1)
    body(disc(PAV, 12.1), 102, FLOOR)


def carve(x=(0, 70), y=(68, 112), z=(80, 150), top=101):
    """the drums' sides below the courtyard, worn like the hills beside them (garden_70.carve: user, 「外觀的山請消一下形狀」)"""
    from scipy import ndimage
    P = np.array([p for p in list(G) + list(BESIDE) if x[0] < p[0] < x[1] and y[0] < p[1] < y[1] and z[0] < p[2] < z[1]])
    lo, n = P.min(0) - 3, np.ptp(P, 0) + 7
    on = np.zeros(n, bool)
    on[tuple((P - lo).T)] = True
    deep = ndimage.distance_transform_edt(on, sampling=(1, 2.5, 1))
    rng = np.random.default_rng(7)
    low = ndimage.zoom(rng.random([k // 8 + 2 for k in (n[0], n[2])]), 8, order=3)[:n[0], None, :n[2]]
    cut = on & (deep <= garden.CARVE * np.clip(low * 1.5 - .25, 0, 1)) & (np.arange(n[1])[None, :, None] + lo[1] < top)
    for grow in (2, 5):                                                                  # nothing left one block thin, no hole of one block
        solid = on & ~cut
        near = sum(np.roll(solid, s, a).astype(np.int8) for a in range(3) for s in (1, -1))
        cut = cut | on & (near <= 2) & (np.arange(n[1])[None, :, None] + lo[1] < top) if grow == 2 else cut & ~(near >= 5)
    for c in (np.argwhere(cut) + lo).tolist():
        if G.pop(tuple(c), None):
            log['carved'] += 1


def ours(top=101):
    """the neighbours keep what is theirs; what is left hanging goes"""
    from scipy import ndimage
    for p in BESIDE:
        if G.pop(p, None):
            log["the neighbours'"] += 1
    for _ in range(6):
        there = lambda q: q in G or q in BESIDE
        for p in [p for p in G if sum(there(add(p, d)) for d in SIX) < 2 or p[1] < top and sum(there((p[0] + a, p[1], p[2] + b)) for a, b in FLAT) < 2]:
            del G[p]
            log['loose ends'] += 1
    P = np.array(list(G) + list(BESIDE))
    lo = P.min(0)
    V = np.zeros(np.ptp(P, 0) + 1, bool)
    V[tuple((P - lo).T)] = True
    part, _ = ndimage.label(V)
    most = np.bincount(part[V]).argmax()
    for p in [p for p in G if part[tuple(np.array(p) - lo)] != most]:
        del G[p]
        log['not joined'] += 1


north = lambda r0, r1: ring(PAV, r0, r1, 178, 362)


def roof():
    """the beams round the room, its cornice, two rings, one further in than the other, and the dome over them"""
    body(north(8, 12.2), 117, 118, STEEL)
    body(north(8, 12.2), 118, 120)
    body(ring(PAV, 12.2, 13.6, 183, 357), 119, 120, CORNICE)
    body(ring(PAV, 7, 12.2), 120, 121)
    body(ring(PAV, 5, 12.2), 121, 122)
    n = 14
    x, y, z = np.meshgrid(np.arange(-n, n + 1) + 38, np.arange(-1, 9) + 121, np.arange(-n, n + 1) + 124, indexing='ij')
    on = (np.hypot(x + .5 - PAV[0], z + .5 - PAV[1]) / 12.2) ** 2 + ((y + .5 - 121) / 7.2) ** 2 < 1
    for c in np.argwhere(on & (y > 121)):
        c = tuple(c)
        G[int(x[c]), int(y[c]), int(z[c])] = SMOOTH
    for y, name, ends, last in ((117, 'band152', 'l', 124), (118, 'band152', '', 124), (119, 'band152', 't', 124), (120, 'ring133', 'l', 999), (121, 'ring107', 'lh', 999), (122, 'ring142', '', 999),
                                *((123 + k, f'dome{k}', '', 999) for k in range(lining.DOME['levels']))):
        cut, inside = lining.cells(name)
        for a, q in cut | inside:                                                        # across is x, up is north
            c = int(PAV[0]) + a, y, int(PAV[1]) - q
            if c[2] <= last:
                assert c not in BESIDE, ("the ceiling runs into a neighbour's block", c, BESIDE[c])
                if (a, q) in cut:
                    G[c] = lining.part(name, ends, 'y', a, q)
                else:
                    G.pop(c, None)


def walls():
    body(box2((32, 44), (114, 114)), FLOOR, 117)                                         # round the door, flat outside
    body(box2((31, 45), (115, 115)), FLOOR, 117)                                         # and inside: the two columns beside it stand half in it
    body(ring(PAV, 9.6, 12.1, 178, 198) + ring(PAV, 9.6, 12.1, 342, 362), FLOOR, 117)      # between the columns at its two ends
    body([(28, 121), (48, 121)], FLOOR, 117)                                             # and where the glass meets them
    for x, z in ring(PAV, 10.4, 11.6, 196, 344):                                         # SR2's labyWater_gate01, here a fixed window: its swirls are still to come
        if (x, FLOOR, z) not in G and not 32 <= x <= 44:
            G[x, FLOOR, z] = STEEL
            for y in span(FLOOR + 1, 116):
                G[x, y, z] = GLASS
            log['window columns'] += 1


def door():
    for part in range(50):                                                               # row by row from the top left, the front first (LabyrinthRoundDoorBlock.cell)
        G[DOOR[0] - 2 + part % 5, DOOR[1] + 2 - part // 5 % 5, 115 - part // 25] = f'{L}round_door[facing=south,gate=shut,part={part}]'


def steps():
    rows = [(113 - i, SILL - i / 2, (34, 42)) for i in range(10)] + [(116, 110, (35, 41)), (117, 109.5, (35, 41)), (118, 109, (34, 42)), (119, 108.5, (34, 42))]
    for z, top, across in rows:
        for x in span(*across):
            floor = GROUND if z < 114 else FLOOR
            y = int(np.ceil(top)) - 1
            for h in range(floor, y):
                G[x, h, z] = SMOOTH
            G[x, y, z] = SMOOTH if top == int(top) else SMOOTH + '_slab[type=bottom,waterlogged=false]'
            garden.KEEP.update((x, y + h, z) for h in range(4))


def pillar(x, z, n, y=None):
    """one of the mod's round columns, n high; y: its feet, found when not given. In the pavilion's wall only the side to the room is laid"""
    room = y is not None
    y = y or next(h for h in range(115, 95, -1) if (x, h - 1, z) in G)
    layers = [0, 1] + [2 + i % 8 for i in range(n - 6)] + [17, 18, 19, 20]
    for h, layer in enumerate(layers):
        for (a, b), cell in sr2_building.PILLAR_CELLS.items():
            c, r = (x + a, y + h, z + b), far(x + a, z + b, PAV)
            if c in BESIDE or room and (r > 11.9 or G.get(c) == SMOOTH and r > far(x, z, PAV) - .9):
                continue
            G[c] = f'{L}pillar_ringed[cell={cell},layer={layer},turn=0]'
    log['columns'] += 1


# --- ground ---

def basins():
    solid = lambda x, y, z: (x, y, z) in G and G[x, y, z] != WATER
    for mid, r in BASINS:
        cells = {c for c in disc(mid, r) if (c[0], GROUND, c[1]) not in G and solid(c[0], GROUND - 1, c[1])}
        for x, z in cells:
            wet = all((x + a, z + b) in cells or solid(x + a, GROUND, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1))
            G[x, GROUND, z] = WATER if wet else SMOOTH
            log['water' if wet else 'rims'] += 1
    x, z = int(FOUNTAIN[0]), int(FOUNTAIN[1])                                            # labyrinthFountain01: a slab with a round top
    for a in span(-2, 2):
        for y in (105, 106):
            G[x + a, y, z] = SMOOTH
    cut, full = lining.cells('slab40')
    for a, q in full:
        G[x + a, 107 + q, z] = SMOOTH
    for a, q in cut:
        G[x + a, 107 + q, z] = lining.part('slab40', 'lh', 'z', a, q)


def mounds():
    for mid, r, top in MOUNDS:
        for x, z in disc(mid, r):
            for y in range(GROUND, int(round(top - (top - GROUND) * (far(x, z, mid) / r) ** 2))):
                if (x, y, z) not in G and (x, y - 1, z) in G and G[x, y - 1, z] != WATER and (x, y, z) not in garden.KEEP:
                    G[x, y, z] = SMOOTH
                    TOPS.add((x, y, z))


TOPS = set()


def grass():
    """moss on the lawn and the mounds, a stone rim at the edge, the stone line of the upper drum in it, a low wall along the drop"""
    lawn = [p for p, v in G.items() if p not in BESIDE and v == SMOOTH and add(p, (0, 1, 0)) not in G and (p[1] == GROUND - 1 or p in TOPS)]
    edge = {p for p in lawn if p[1] == GROUND - 1 and any((p[0] + a, p[1], p[2] + b) not in G for a, b in FLAT)}
    line = set(ring((37.9, 122), 18.6, 19.6))
    for p in lawn:
        if p not in edge and not (p[1] == GROUND - 1 and (p[0], p[2]) in line and p[2] < 116):
            G[p] = MOSS
    for p in edge:
        G[add(p, (0, 1, 0))] = SMOOTH
        log['low wall'] += 1
    for x, z in ring(PAV, 9.7, 12.1, 178, 362):                                          # the pavilion's lawn up to its walls
        if (x, FLOOR - 1, z) not in BESIDE and (x, FLOOR, z) not in G:
            G[x, FLOOR - 1, z] = MOSS if far(x, z, PAV) < 10.4 else SMOOTH


# --- what stands in it ---

def button():
    ox, oy, oz = BUTTON
    for part in range(20):
        x, z = (1 + part % 2, 1 + (part - 16) // 2) if part >= 16 else (part % 4, part // 4)
        q = (ox + z, oy + part // 16, oz + 3 - x)                                        # facing=west, as SR2's node looks (LabyrinthFloorButtonBlock.offset)
        assert q not in G and (part >= 16 or (q[0], oy - 1, q[2]) in G), ('in the way of the button', q)
        G[q] = f'{L}floor_button[facing=west,part={part},press=up]'


def lamps():
    for x, z in ((32, 120), (44, 120), (31, 126), (45, 126), (33, 130), (43, 130)):                # under the inner ring, as SR2's
        garden.hang(x, z, 116, f'{L}hanging_lamp[part=1,rotation=8]', f'{L}hanging_lamp[part=0,rotation=8]')


#          x, z, feet, height, width
CYPRESS = [(33, 119, 108, 7, 2.4), (43, 119, 108, 7, 2.4), (32, 120, 108, 5, 2), (44, 120, 108, 5, 2), (34, 133, 108, 7, 2.4), (42, 133, 108, 7, 2.4), (33, 132, 108, 5, 2), (43, 132, 108, 5, 2),
           (26, 102, 105, 7, 2.4), (49, 118, 106, 7, 2.4), (31, 113, 105, 6, 2), (50, 115, 105, 5, 2), (27, 107, 105, 13, 4.3), (20, 117, 106, 11, 3.3)]
SMALL = [(30, 110, 105)]
TREES = [((52, 120), 108, (52.4, 120.1), 3.1, 113, 117, 0)]
BUSH = [(25, 108, 105, 2), (28, 103, 105, 3), (29, 111, 105, 3), (32, 113, 105, 2), (43, 109, 105, 3), (43, 106, 105, 2), (46, 117, 105, 2), (50, 111, 105, 3), (24, 114, 105, 2), (47, 107, 105, 2),
        (31, 127, 108, 3), (45, 127, 108, 3), (30, 128, 108, 2), (46, 128, 108, 2), (32, 122, 108, 2), (45, 121, 108, 2)]
EAVES = [(33, 112), (45, 113), (29, 115), (48, 116), (26, 118), (51, 120)]              # x, z: bushes on the cornice
FLOWERS = [(34, 120), (33, 121), (43, 120), (44, 122), (34, 121), (42, 121), (33, 126), (42, 127), (36, 120), (40, 129), (32, 129), (44, 128), (43, 110), (33, 109), (43, 107), (33, 106)]
ROCKS = [('boulder', 51, 116, 105), ('boulder_tall', 54, 117, 105), ('boulder_group', 27, 114, 105), ('boulder', 21, 112, 105), ('boulder_group', 25, 101, 105), ('boulder_group', 52, 113, 105),
         ('pebbles', 45, 111, 105), ('pebbles', 34, 103, 105), ('pebbles', 25, 111, 105), ('pebbles', 47, 104, 105)]
SEA = [('coral', 25, 118), ('coral_fan', 21, 117), ('anemone', 23, 120), ('coral_fan', 26, 119), ('coral', 46, 113), ('coral_fan', 44, 112), ('anemone', 41, 100), ('coral_fan', 35, 95)]
#      x, top, z, length, wide
VINES = [(28, 119, 114, 4, 2), (48, 119, 114, 4, 2), (33, 116, 113, 5, 2), (43, 113, 113, 4, 2), (30, 119, 112, 3, 2), (38, 119, 110, 2, 3), (45, 119, 112, 3, 2), (34, 107, 112, 3, 2), (50, 107, 116, 2, 2)]
VINES_DOWN = [(31, 119, 113), (32, 119, 112), (45, 119, 112), (44, 119, 112), (27, 119, 116), (49, 119, 116)]     # from the edge of the roof down, past what they hold on to


def ivy_down():
    """ivy that hangs from the cornice in the air, as a vine does"""
    for x, y, z in VINES_DOWN:
        at = [(abs(a) + abs(b), x + a, z + b, d) for a in range(-2, 3) for b in range(-2, 3) for d in FLAT
              if (x + a, y, z + b) not in G and G.get((x + a + d[0], y, z + b + d[1])) == CORNICE and (x + a + 2 * d[0], y, z + b + 2 * d[1]) in G]
        if not at:
            log['no edge for ivy'] += 1
            continue
        _, x, z, d = min(at)
        side = SIDE[d]
        run = [(x, h, z) for h in range(y, y - random.randint(3, 5), -1)]
        for p in run:
            G[p] = f'{L}ivy[' + ','.join(f'{s}={str(s == side).lower()}' for s in ('east', 'north', 'south', 'up', 'west')) + f',tip={str(p == run[-1]).lower()}]'
        log['ivy from the roof'] += 1
    for x, z in EAVES:
        at = garden.spot(x, z, 120, lambda p: p not in G and G.get(add(p, (0, -1, 0))) == CORNICE, 3, 0)
        for c in [(at[0] + a, 120, at[2] + b) for a, b in ((0, 0), (1, 0), (0, 1))]:
            if c not in G and G.get(add(c, (0, -1, 0))) == CORNICE:
                garden.leaf(c, 1)


def plants():
    keep = garden.KEEP
    for x, z in ring((38, 125), 0, 5.3) + box2((35, 41), (120, 137)):                     # the button, its ring, the way to the garden
        keep.update((x, y, z) for y in span(FLOOR, FLOOR + 3))
    for x, z in ring(FOUNTAIN, 5, 6.6) + box2((37, 44), (86, 93)):                        # round the fountain, to Tower B
        keep.update((x, y, z) for y in span(GROUND, GROUND + 3))
    for x in (33, 43):                                                                   # down beside the steps
        keep.update((x, y, z) for z in span(103, 104) for y in span(GROUND, GROUND + 3))
    garden.TREES, garden.SMALL, garden.CYPRESS, garden.BUSH, garden.VINES, garden.POTS, garden.ROCKS = TREES, SMALL, CYPRESS, BUSH, VINES, [], ROCKS
    garden.trees()
    garden.bushes()
    garden.vines()
    ivy_down()
    garden.tufts, tufts = lambda cells: None, garden.tufts
    garden.loose()
    for x, z in FLOWERS:
        at = garden.spot(x, z, FLOOR if z > 116 else GROUND, garden.ground, 2)
        if at:
            G[at] = L + 'amber_poppy'
        log['flowers' if at else 'no place for a flower'] += 1
    for kind, x, z in SEA:
        at = garden.spot(x, z, GROUND, lambda p: G.get(p) == WATER, 2, 0)
        assert at, ('no water for', kind, x, z)
        G[at] = f'{L}{kind}[waterlogged=true]'
    G[38, GROUND, 96] = f'{L}sound[sound=labyrinth_fountain,waterlogged=true]'
    tufts([(p, v) for p, v in G.items() if p not in BESIDE or p[1] == FLOOR - 1 and far(p[0], p[2], PAV) < 9.7])


# --- checks ---

def check():
    for p, v in G.items():
        if p in BESIDE:
            assert v == BESIDE[p], ("a neighbour's block was changed", p, v, BESIDE[p])
        elif v == WATER or 'waterlogged=true' in v:
            assert all(G.get(add(p, d)) for d in SIX if d[1] < 1), ('water runs out', p)
        elif any(w in v for w in ('pot_', 'tuft', 'pebbles', 'poppy')):
            assert G.get(add(p, (0, -1, 0))), ('stands on nothing', p, v)
    garden_side, hub_side = (38, 108, 136), (41, 105, 87)
    places = {'the button': (34, 108, 125), 'the doorway': (38, 110, 114), 'the courtyard': (31, 105, 106), "Tower B's terrace": hub_side, "the garden's arch": garden_side}
    met = lambda seen, p: any(abs(q[0] - p[0]) < 2 and abs(q[2] - p[2]) < 2 and abs(q[1] - p[1]) <= .5 for q in seen)
    there, lost = walk(garden_side, True)
    back, shut_in = walk(hub_side, True)
    assert met(there, places['the button']) and not met(there, places['the courtyard']), 'a way past the shut door, or none to the button'
    assert met(back, places['the courtyard']) and not met(back, places['the button']), 'a way past the shut door from the hub'
    ours_ = lambda q: (q[0], int(np.ceil(q[1])) - 1, q[2]) in G and (q[0], int(np.ceil(q[1])) - 1, q[2]) not in BESIDE
    log['no way back while the door is shut'] = sum(map(ours_, lost | shut_in))
    there, _ = walk(garden_side, False)
    back, lost = walk(hub_side, False)
    for way, seen in (('from the garden', there), ('from the hub', back)):
        for what, p in places.items():
            log[f"{way} {'one can walk to' if met(seen, p) else 'NO WAY TO'} {what}"] += 1
    here = set(filter(ours_, there | back))
    log['places one can walk to'], log['with no way back to the hub'] = len(here), len(here & lost)
    if here & lost:
        print('no way back from', sorted(here & lost)[:40])


def walk(start, shut):
    """garden.reach with the round door shut, or open: then only its corners are in the way"""
    free = [] if shut else [p for p, v in G.items() if 'round_door' in v and (abs(p[0] - DOOR[0]) < 2 or abs(p[1] - DOOR[1]) < 2)]
    held = {p: G.pop(p) for p in free}
    out = garden.reach(start, GROUND - 1)
    G.update(held)
    return out


def build():
    neighbours()
    drums()
    roof()
    carve()
    ours()
    G.update(BESIDE)
    walls()
    door()
    steps()
    for x, z in COLUMNS:
        pillar(x, z, 9, FLOOR)
    basins()
    mounds()
    grass()
    for x, z, n in RUINS:
        pillar(x, z, n)
    south.ring(9, (*DOOR, 113), 'north')                                                 # round the door's frame, a pixel off it
    south.ring(9, (*DOOR, 116), 'south')
    button()
    lamps()
    plants()
    check()
    empty(list(BESIDE))


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if '=' in a)
    build()
    if '--dry' not in sys.argv:
        print('lining: %d parts, up to %d elements' % lining.write())
    lo, hi = np.array(list(G)).min(0), np.array(list(G)).max(0)
    out = opt.get('out', OUT)
    os.makedirs(os.path.dirname(out) or '.', exist_ok=True)
    sr2_building.write_structure(np.zeros(hi - lo + 1, np.int64), out, extra={tuple(int(p[i] - lo[i]) for i in range(3)): v for p, v in G.items()})
    print('origin', lo.tolist(), 'size', (hi - lo + 1).tolist(), len(G), 'blocks', dict(log))


if __name__ == '__main__':
    main()
