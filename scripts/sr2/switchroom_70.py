"""SR2's switch room at 70% (zoneLabyrinthHub_C, cellHubSwitchRoom), to sr2_bld/switchroom.nbt and switchroom_mechs.json.

Laid from the sizes of SR2's cylinders, rings and domes, as Tower D is, which it stands behind; colours, plants and what is of metal
follow the user's recording (play5 seg_001, from where Tower D's hallway ends).

Frame: x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059); s = SR2's own. South is +z. feet: the height one stands at.

  garden   Tower D's hallway leads into a round garden under glass (feet 146): ledges with trees, the Twin Gordo's portal, the
           stabilizing gate; behind it steps, half round, up to a plaza (feet 151); beside that the ground climbs to 156 at the back
  switch   on the stairs between the two (feet 149): a floor button, the mod's own, in the .nbt as in the button room
  house    round, with a stone dome. The round door in its front (in the .nbt too) opens for the button and stays open
  shaft    behind it, 33 blocks deep: the geyser at its foot throws one up again. The house's floor ends right over the geyser, whose
           draught catches who falls in (LabyrinthGeyserBlockEntity). At the foot the way out to the core road, whose door only the switch opens; it is no part of the .nbt
  outside  one big drum on a foot, the house's half on a slab that two quarter arches hold, planters, six tall pillars, roots

The round linings of the connection, the garden, the button room and Tower D are numbered first, so their files stay good: after any of
those scripts run this one again. Cells that Tower D holds are left to it.

Run from the root of the repo: python -I scripts/sr2/switchroom_70.py [--out=<.nbt>] [--dry]     --dry: no models and no list written
"""
import collections
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import connection_70 as south
import courtyard_70 as court
import garden_70 as garden
import mod_trees
import round_lining_model as lining
import sr2_building
import tower_d_70 as tower_d
from garden_70 import COPPER, DOME_GLASS, FLAT, G, L, LOG, MOSS, PAVING, SIDE, SMOOTH, add, body, box, box2, disc, empty, far, log, ring, span
from tower_d_70 import COURSING, half, lay
from ww_corridor_70 import RING_WIDTH

BLD = court.BLD
OUT = BLD + 'switchroom.nbt'
NEAR = {'tower_d': (37, 59, -35)}
BESIDE = court.BESIDE
ROCK = L + 'violet_rock'
CX = 63
C, BACK = (63.5, -56.5), (63.5, -93.5)  # the middles of the room's two round ends
H, S = (63.5, -89.5), (63.5, -103.5)    # the house's, the shaft's
IN, OUTER = 21.5, 23.9                  # the room's wall
WALL = (10.2, 12.2)                     # the house's
PIT, LEDGE, UP = 6.8, 5.6, (8, 9.9)     # the shaft's radius, that of the hole over it, the wall round the hole
FLOOR, SWITCH, PLAZA, TOP, SILL, FOOT = 146, 149, 151, 156, 153, 118                     # feet
DOOR = (CX, 155, -78)                   # the round door's middle cell, in front
EXIT = (CX, 120, -112)                  # the bronze door's at the foot of the well; it faces north
GEYSER, LIFT = (CX, FOOT, -102), 36
WELL = 127                              # from here up its shaft is round
STAND = (75, FLOOR, -53)                # the stabilizing gate's middle
PROJECTOR = (61, FOOT, -108)             # Gigi's
GORDO = (50.5, -56.5)


def neighbours():
    tower_d.build()                                                                      # its linings, and those of the four before it
    for d in (G, log, BESIDE, garden.KEEP):
        d.clear()
    for name, at in NEAR.items():
        _, P, K, names, _ = check_building.load(BLD + name + '.nbt')
        for p, k in zip((P + np.array(at)).tolist(), K.tolist()):
            BESIDE[tuple(p)] = names[k]
    garden.MID, garden.RADIUS = C, 1000                                                  # the garden's helpers work on all of G
    random.seed(17)


def off(x, z):
    """how far a cell's middle lies from the line between the two middles of the room"""
    return float(np.hypot(x + .5 - C[0], z + .5 - min(max(z + .5, BACK[1]), C[1])))


ALL = [(x, z, off(x, z)) for x in range(36, 92) for z in range(-122, -30)]
oval = lambda r0, r1: [(x, z) for x, z, r in ALL if r0 <= r < r1]
back = lambda cells, z1=-80: [c for c in cells if c[1] < z1]


# --- what carries it ---

#        from, to (feet), outer radius, what: SR2's proud rings are coursed stone, its labyTrim copper
DRUM = [(90, 92, 16.3, COURSING), (92, 105, 15.3, SMOOTH), (105, 111, 24.9, COURSING), (111, 133, OUTER, SMOOTH), (133, 134, 24.9, COPPER), (134, 137, 24.9, COURSING), (137, 142, OUTER, SMOOTH)]
BRACKET = 7.6                           # the radius of the quarter arches under the drum
ARCH = 28.5                             # and of the two big ones that hold the slab


def drum():
    for y0, y1, r, what in DRUM:
        body(disc(C, r), y0, y1, what)
    for k in range(8):                                                                   # lB_Arch round the foot, every 45 degrees
        a = np.radians(45 * k)
        for x, z in ring(C, 15.3, OUTER):
            dx, dz = x + .5 - C[0], z + .5 - C[1]
            out, side = dx * np.cos(a) + dz * np.sin(a), abs(dz * np.cos(a) - dx * np.sin(a))
            if out > 0 and side < 2.1:
                for y in range(97, 105):
                    if np.hypot(out - 23.5, y + .5 - 97) > BRACKET:
                        G[x, y, z] = SMOOTH
    body(oval(0, 24.9), 142, FLOOR, COURSING)                                            # the slab, all of the room's length
    body(back(oval(21.9, OUTER), -88), 137, 142)
    for x, z in oval(16, OUTER):
        if -89 < z < -56 and abs(x + .5 - C[0]) > 16.9:
            for y in range(115, 142):
                if np.hypot(z + .5 + 88.5, y + .5 - 115) > ARCH:
                    G.setdefault((x, y, z), SMOOTH)
    for x0 in (55, 68):                                                                  # two flat strips beside the hallway's arches
        body(box2((x0, x0 + 3), (-36, -33)), 112, 145)


#        middle on the drum's side, half width
PLANTERS = [((43.3, -46.7), 4.6), ((52.1, -36.8), 4.6), ((73.9, -36.3), 4.6), ((83.8, -46.2), 4.6)]


def bell_house():
    """under the drum is the top of the core road's bell house (core_road_70.py): its walls go up into the drum, its dome stays open inside"""
    for y, r in ((90, 13.6), (91, 13.6), (92, 13.6), (93, 12.6), (94, 11.6), (95, 10.6), (96, 8.7), (97, 4.6)):
        empty((x, y, z) for x, z in disc(C, r))


def planters():
    """four half round ones on its front, a corbel under each"""
    for mid, r in PLANTERS:
        own = lambda k: [c for c in disc(mid, r - k) if far(*c, C) > OUTER - .5]
        for y, k in ((130, 3), (131, 2), (132, 1), (133, 1), (134, 0), (135, 0)):
            body(own(k), y, y + 1)
        for x, z in own(0):
            G[x, 136, z] = COPPER if any(far(x + a, z + b, mid) >= r for a, b in FLAT) else MOSS
            garden.KEEP.discard((x, 137, z))


PILLARS = [(45, -37), (81, -37), (38, -59), (88, -59), (38, -93), (88, -93)]


def tall_pillars():
    """six round ones that stand by themselves; a tree on each of the last two"""
    for x, z in PILLARS:
        garden.pillar(x, z, 69, 156)
        for y in (107, 112, 134, 151):                                                   # its copper collars, the last under its capital
            for a, b in box2((-2, 2), (-2, 2)):
                if max(abs(a), abs(b)) == 2:
                    turn = {(-2, -2): 'west', (2, -2): 'north', (2, 2): 'east', (-2, 2): 'south'}.get((a, b))
                    G.setdefault((x + a, y, z + b), f'{COPPER}_round_corner[facing={turn}]' if turn else COPPER)
    for x, z in PILLARS[4:]:
        for i, k in disc((x + .5, z + .5), 2.6):
            G[i, 157, k] = MOSS if far(i, k, (x + .5, z + .5)) < 1.5 else SMOOTH


#        from, to and thickness of SR2's overgrownTreeLog03 and 06 under the slab
ROOTS = [((46, 129, -77, 2.0), (46, 132, -78, 2.6), (44, 136, -77, 1.9), (43, 140, -77, 1.7), (43, 143, -78, 1.7)),
         ((33, 130, -82, 1.3), (37, 130, -84, 1.6), (41, 133, -83, 1.8), (43, 138, -81, 2.2), (46, 141, -80, 2.5), (51, 143, -81, 2.6)),
         ((42, 128, -106, 1.3), (45, 128, -103, 1.6), (46, 131, -100, 1.8), (46, 137, -97, 2.2), (46, 140, -94, 2.5), (50, 141, -91, 2.6)),
         ((81, 131, -75, 1.7), (83, 133, -77, 2.3), (87, 134, -78, 1.7), (89, 135, -79, 1.5), (90, 138, -81, 1.5), (89, 140, -83, 1.7), (86, 143, -84, 2.1)),
         ((73, 129, -75, 1.7), (74, 131, -76, 2.3), (79, 132, -78, 1.7), (81, 134, -79, 1.5), (82, 136, -81, 1.5), (81, 139, -83, 1.7), (79, 142, -84, 2.1))]


def roots():
    for path in ROOTS:
        for a, b in zip(path, path[1:]):
            d = np.subtract(b, a)[:3]
            axis = 'xyz'[int(np.abs(d).argmax())]
            for t in np.linspace(0, 1, 9):
                x, y, z, r = np.add(a, np.subtract(b, a) * t)
                for p in box((int(x - 3), int(x + 3)), (int(y - 3), int(y + 3)), (int(z - 3), int(z + 3))):
                    if np.linalg.norm(np.add(p, .5) - (x + .5, y + .5, z + .5)) < r:
                        G.setdefault(p, LOG % axis)


# --- the room ---

def walls():
    for y0, y1, r0, r1, what in ((FLOOR, 150, IN, OUTER, SMOOTH), (150, 151, IN, 22.9, SMOOTH), (150, 151, 22.9, 24.9, COPPER), (151, 156, IN, 22.9, SMOOTH),
                                 (151, 156, 22.9, OUTER, COURSING), (156, 157, IN, 24.9, COPPER)):        # SR2 has a band of swirls outside, 151 to 156
        body(oval(r0, r1), y0, y1, what)


def dome():
    """glass between copper ribs: half a dome at each end, a barrel between them (labyrinthSkylight, labyCurvedGlass)"""
    h0, y0 = 22, 157
    x, y, z = np.meshgrid(np.arange(36, 92), np.arange(y0 - 1, y0 + 25), np.arange(-122, -30), indexing='ij')
    dx, zz = x + .5 - C[0], z + .5
    dz = zz - np.clip(zz, BACK[1], C[1])
    r = np.hypot(dx, dz)
    on = (r / OUTER) ** 2 + ((y + .5 - y0) / h0) ** 2 < 1
    core = on.copy()
    for a, s in ((0, 1), (0, -1), (1, -1), (2, 1), (2, -1)):
        core &= np.roll(on, s, a)
    skin = on & ~core & (y >= y0)
    rib = np.isin(z, (-57, -58, -70, -71, -93, -94)) | (dz == 0) & (np.abs(dx) < 1) | (y == 166) & (dz == 0)      # across, the ridge, along the sides
    for a in (60, 120, 240, 300):                                                        # and down the two ends
        c, s = np.cos(np.radians(a)), np.sin(np.radians(a))
        rib |= (np.abs(dz * c - dx * s) < .8) & (dx * c + dz * s > 0) & (dz != 0)
    rib |= (dz != 0) & (np.abs(r - 8.6) < .75)                                           # half a ring round either crown
    for c in np.argwhere(skin):
        c = tuple(c)
        G[int(x[c]), int(y[c]), int(z[c])] = COPPER if rib[c] else DOME_GLASS


under_glass = lambda x, y, z: off(x, z) < 20.9 if y < 157 else (off(x, z) / 22.6) ** 2 + ((y + 1 - 157) / 20.6) ** 2 < 1
garden_air = lambda x, y, z: under_glass(x, y, z) and (x, y, z) not in INDOOR
E = (63.5, -33)                         # the middle of the half round steps
ROUND = [(32, 146), (33, 146.5), (34, 147), (35, 147.5), (36.5, 148), (37.5, 148.5), (38.5, 149), (39.5, 149.5), (40.5, 150), (41.5, 150.5), (99, PLAZA)]     # out to, feet
climb = lambda n, most: .5 * min(max(n, 0), most)


def ground(x, z):
    """feet on the ground of the room, in halves; None where the stairs or the house are"""
    dx, o = x - CX, off(x, z)
    if far(x, z, H) < WALL[1] or far(x, z, S) < UP[1] or z < -63 and abs(dx) < 4 and z > -74:
        return None
    if z > -64 and o >= 19.5:
        return 148 if abs(dx) > 7 or z < -60 else FLOOR
    if z > -57:
        return FLOOR
    steps = next(f for r, f in ROUND if far(x, z, E) < r)
    if dx <= -15 or z < -84 and dx < 0:                          # the lane up the west side
        lane = 148 + climb(-73 - z, 10) + climb(-84 - z, 6)
        return min(steps, lane) if z > -74 else lane
    if dx >= 14 or z < -84:                                       # and up the east one
        return steps + climb(-71 - z, 2) + climb(-89 - z, 8) if steps == PLAZA else steps
    return steps


def terrain():
    global FEET
    FEET = {c: f for c in oval(0, IN) if (f := ground(*c)) is not None}
    for (x, z), f in FEET.items():
        for y in range(FLOOR, int(np.ceil(f)) - 1):
            G[x, y, z] = SMOOTH
        if f > FLOOR:
            G[x, int(np.ceil(f)) - 1, z] = SMOOTH if f == int(f) else SMOOTH + '_slab[type=bottom,waterlogged=false]'
    body(disc(H, WALL[1]) + disc(S, UP[1]), FLOOR, PLAZA)


FEET = {}


def ruins():
    """the broken walls beside the plaza"""
    for x, z0, tops in ((49, -82, (153, 154, 155, 155, 154, 154, 153, 153)), (77, -80, (153, 154, 154, 155, 155, 153))):
        for i, top in enumerate(tops):
            body([(x, z0 + i), (x + 1, z0 + i)], FLOOR, top, over=False)


def stairs():
    mid = (63.5, -65.5)
    for x, z in box2((60, 66), (-69, -63)) + disc(mid, 3.6):                             # the round stone the switch is in
        if z > -70:
            body([(x, z)], FLOOR, SWITCH)
    for i in range(5):
        for x, z in ring(mid, 3.6 + i, 4.6 + i):
            if z > -63 and abs(x - CX) < 7 or z > -64 and abs(x - CX) < 4:
                half(x, z, SWITCH - .5 * (i + 1), FLOOR)
    rows = [(-70 - i, SWITCH + .5 * (i + 1)) for i in range(4)] + [(-75 - i, PLAZA + .5 * (i + 1)) for i in range(3)] + [(-80 - i, SILL - .5 * (i + 1)) for i in range(3)]
    for z, top in rows:
        for x in span(59, 67) if z > -78 else span(60, 66):
            for h in range(FLOOR, int(np.ceil(top)) + 3):
                G.pop((x, h, z), None)
            half(x, z, top, FLOOR)
    for x in span(60, 66):                                                               # down from the hallway
        half(x, -38, FLOOR + .5, FLOOR)


# --- the way in ---

def portal():
    """the stone about the hallway's end: round above and below, straight between, as at its other end; proud of the wall on both sides"""
    cut, inside = lining.cells('rim120')
    for z in span(-37, -32):
        for y, way in ((151, 1), (146, -1)):
            for a, q in cut | inside:
                p = (CX + a, y + q, z)
                if q * way >= 0 and p not in G and p not in BESIDE and (z > -35 or p[1] >= FLOOR):
                    G[p] = SMOOTH if (a, q) in inside else lining.part('rim120', {-37: 'l', -32: 'h'}.get(z, ''), 'z', a, q)
        body([c for c in box2((56, 70), (z, z)) if (c[0], 147, z) not in BESIDE], FLOOR, 151, over=False)
    empty(box((60, 66), (147, 151), (-37, -34)))
    lay('vault56', 'z', CX, 152, -37, -34, 'lh')
    for z in (-33, -32):                                                                 # what is open in Tower D's last cells
        todo, seen = [(CX, 149, z)], set()
        while todo:
            p = todo.pop()
            if p not in seen and p not in BESIDE:
                assert abs(p[0] - CX) < 6 and 146 < p[1] < 158, "Tower D's hallway is not closed all round"
                seen.add(p)
                todo += [add(p, d) for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0))]
        empty(seen)
    for x in span(60, 66):
        for z in (-37, -36):
            G[x, 146, z] = PAVING


# --- the house and the shaft ---

def vault(mid, r0, h0, y0, ribs):
    """a stone dome one or two thick; gives the cells under it"""
    n = int(r0) + 2
    x, y, z = np.meshgrid(np.arange(-n, n + 1) + int(mid[0]), np.arange(-1, h0 + 2) + y0, np.arange(-n, n + 1) + int(np.floor(mid[1])), indexing='ij')
    dx, dz = x + .5 - mid[0], z + .5 - mid[1]
    r = np.hypot(dx, dz)
    on = (r / r0) ** 2 + ((y + .5 - y0) / h0) ** 2 < 1
    core = on.copy()
    for a, s in ((0, 1), (0, -1), (1, -1), (2, 1), (2, -1)):
        core &= np.roll(on, s, a)
    rib = np.zeros(on.shape, bool)
    for a in ribs:
        c, s = np.cos(np.radians(a)), np.sin(np.radians(a))
        rib |= (np.abs(dz * c - dx * s) < .6) & (dx * c + dz * s > -.6)
    for c in np.argwhere(on & ~core & (y >= y0)):
        c = tuple(c)
        G[int(x[c]), int(y[c]), int(z[c])] = COPPER if rib[c] else SMOOTH
    return {(int(x[tuple(c)]), int(y[tuple(c)]), int(z[tuple(c)])) for c in np.argwhere(core & (y >= y0))}


INDOOR = set()                          # the air in the house: no leaves there


def house():
    for mid, (r0, r1) in ((H, WALL), (S, UP)):
        body(ring(mid, r0, r1), PLAZA, 160)
        body(ring(mid, r1 - 1, r1), PLAZA, PLAZA + 1, COPPER)
        body(ring(mid, r0, r1 + .8), 160, 161, COPPER)
    body(box2((59, 67), (-79, -78)), PLAZA, 160)                                         # flat round the door
    under = vault(H, WALL[1], 10, 161, range(0, 360, 45)) | vault(S, UP[1], 9, 161, ())
    under |= {(x, y, z) for x, z in disc(H, WALL[0]) + disc(S, UP[0]) for y in range(PLAZA, 161)} | box((59, 67), (PLAZA, 159), (-80, -80))
    empty(under)
    INDOOR.update(under)
    for x, y, z in [p for p, v in G.items() if p[1] >= PLAZA and p[2] in (-98, -99) and abs(p[0] - CX) < 8 and v == SMOOTH]:      # the rib where the two domes meet
        if any((x + a, y + b, z) in under for a, b in ((1, 0), (-1, 0), (0, -1))):
            G[x, y, z] = COPPER
    body(disc((63.5, -89.5), 1.9), 171, 172, COPPER)
    for x, y, z in under:                                                                # the wall between the two, open in a round arch
        if z == -98 and y < 162:
            G[x, y, z] = COPPER if y == 161 else SMOOTH
    empty(box((59, 67), (PLAZA, 155), (-98, -98)))
    lay('vault72', 'z', CX, 156, -98, -98, 'lh')
    for z, facing in ((-97, 'south'), (-99, 'north')):
        tower_d.brass(11, (CX, 155, z), facing, lambda cx, cy: cy >= 5, 4)
    for x, z in disc(H, WALL[0]) + disc(S, UP[0]):
        G[x, 150, z] = MOSS if abs(x - CX) > 3 and -96 < z < -82 and far(x, z, H) > 2.6 else PAVING
    for x, z in ((74, -85), (72, -85), (73, -85), (54, -85), (53, -85), (52, -85), (71, -83), (71, -82), (71, -81), (55, -83), (55, -82), (55, -81)):       # labyrinthWindow01b
        for y in span(153, 156):
            if (x, z) in ((73, -85), (53, -85), (71, -82), (55, -82)):
                G[x, y, z] = DOME_GLASS
            else:
                G.pop((x, y, z), None)


def shaft():
    body(disc(S, 7.6), 66, 115)                                                          # its foot
    body(disc(S, UP[1]), 115, FOOT, COURSING)
    body(ring(S, PIT, 9), FOOT, 149)
    for y0, y1 in ((123, 126), (135, 141)):
        body(ring(S, 9, UP[1]), y0, y1, COURSING)
    body(box2((59, 67), (-112, -111)), FOOT, 126)                                        # flat round the way out
    empty((x, y, z) for x, z in disc(S, PIT) for y in range(FOOT, 149))
    hole = [c for c in disc(S, LEDGE) if c[1] <= GEYSER[2] + 2 and abs(c[0] - CX) < 5 and not (c[1] < -107 and abs(c[0] - CX) > 2)]      # not over the thin pillars
    empty((x, y, z) for x, z in hole for y in (149, 150))
    for x, z in disc(S, UP[0]):                                                          # the lip
        if (x, z) not in hole and any((x + a, z + b) in hole for a, b in FLAT):
            G[x, 150, z] = COPPER
    empty(EXIT_CLEAR)                                                                    # the bronze door's own cells
    cut, _ = lining.cells('well108')                                                     # truly round from over the ivy up to the lip, a band of SR2's magenta paint along its lower end and one higher up
    cut = [(63 + a, -104 - q, a, q) for a, q in cut]
    for y in range(WELL, 149):
        for x, z, a, q in cut:
            G[x, y, z] = lining.part('well108', 'l' if y == WELL else 't' if y == 141 else '', 'y', a, q)
    for x, z in disc(S, PIT) + [c[:2] for c in cut]:                                     # under the house's floor its wall comes forward to the lip: who flies up does not end below it
        body([(x, z)] if z >= -99 else [], WELL + 2 + 2 * max(0, -97 - z), 150)
    for x, z in disc(S, PIT):
        G[x, FOOT - 1, z] = PAVING if far(x, z, (63.5, -101.5)) < 3.6 else MOSS
    G.update((p, PAVING) for p in box((61, 65), (FOOT - 1, FOOT - 1), (-112, -111)))
    for y, r in ((112, 3), (113, 4.2), (114, 5.2), (115, 6.2), (116, 6.2), (117, 6.2)):    # the ledge outside
        body([c for c in disc((63.5, -111), r) if c[1] <= -113], y, y + 1, over=False)
    for x, z in disc((63.5, -111), 6.2):
        if z <= -113:
            rim = any((x + a, FOOT - 1, z + b) not in G for a, b in FLAT)
            G[x, FOOT - 1, z] = SMOOTH if rim else PAVING if abs(x - CX) < 2 else MOSS


def pillars():
    for x, z, y0, y1 in ((58, -65, FLOOR, 152), (68, -65, FLOOR, 152), (48, -71, 148, 158), (79, -71, 151, 159), (78, -89, 152, 159), (CX, -90, PLAZA, 169), (56, -96, PLAZA, 159), (70, -96, PLAZA, 159),
                         (57, -101, FOOT, 148), (69, -101, FOOT, 148), (59, -109, FOOT, 148), (67, -109, FOOT, 148), (CX, -98, FOOT, 124)):
        for p in box((x - 1, x + 1), (y0, y1), (z - 1, z + 1)):
            G.pop(p, None)
        garden.pillar(x, z, y0, y1)
        body([c for c in box2((x - 1, x + 1), (z - 1, z + 1)) if (c[0], y0 - 1, c[1]) not in G], y0 - 1, y0)
        for c in box2((x - 2, x + 2), (z - 2, z + 2)):                                   # no ground as high as the edge of its foot
            if G.get((c[0], y0, c[1])) == SMOOTH and (c[0], y0 + 1, c[1]) not in G and y0 not in (FOOT, PLAZA):
                G[c[0], y0, c[1]] = SMOOTH + '_slab[type=bottom,waterlogged=false]'
    for a in (64.5, 115.5, 28, 152, -13, 193):                                           # half in the room's wall, on the ledge
        x, z = int(np.floor(C[0] + 21.3 * np.cos(np.radians(a)))), int(np.floor(C[1] + 21.3 * np.sin(np.radians(a))))
        garden.pillar(x, z, 148, 155)


def door():
    x0, y0, z0 = DOOR
    empty(box((61, 65), (SILL, 157), (-79, -78)))
    for part in range(50):                                                               # row by row from the top left, the front first (LabyrinthRoundDoorBlock.cell)
        G[x0 - 2 + part % 5, y0 + 2 - part // 5 % 5, z0 - part // 25] = f'{L}round_door[facing=south,gate=shut,part={part}]'


# --- the ground's look, what stands on it ---

#         middle, radius, top: the rocks SR2's trees stand on, moss on their tops
MOUNDS = [((54.5, -41.5), 2.9, 151), ((73.5, -41.3), 2.7, 150), ((68.6, -57.2), 2.7, 149), ((80.6, -47.6), 2.6, 149), ((53.5, -62.8), 2.9, 151), ((45.6, -48.8), 2.6, 150), ((46.4, -62.7), 2.7, 151), ((81.3, -60.7), 2.5, 149)]
BEDS = [((53.6, -40), 3.4), ((73.4, -40), 3.4)]      # ruinPlanter: round, before the ledge


def beds():
    for mid, r in BEDS:
        for x, z in disc(mid, r):
            if off(x, z) < 19.5:
                body([(x, z)], FLOOR, 148)
                FEET[x, z] = 148
    for mid, r, top in MOUNDS:
        for x, z in disc(mid, r):
            if far(x, z, GORDO) < 5.2:
                continue
            low = FEET.get((x, z), FLOOR)
            for y in range(int(np.ceil(low)), int(round(top - (top - low) * (far(x, z, mid) / r) ** 2.4))):
                if any('pillar' in G.get((x + a, y, z + b), '') for a, b in FLAT):       # no rock as high as the edge of a pillar's foot
                    break
                if (x, y, z) not in G:
                    G[x, y, z] = ROCK
                    TOPS[x, z] = y if y == top - 1 else -1                               # grass on its top only: the rest is one rock


TOPS = {}


def paths():
    """paved: from the way in to the ring round the lawn, on to the stairs; the plaza before the house"""
    out = set(ring((63.5, -51.5), 7.2, 9)) | set(box2((61, 65), (-43, -37))) | set(box2((61, 65), (-61, -58)))
    out |= {c for c in ring(C, 17.6, 19.5) if c[1] > -57}                                # along the ledge
    out |= {c for x, z in ((63, -53), (64, -50), (62, -56), (63, -47)) for c in box2((x, x + 1), (z, z + 1))}
    return out


def surfaces():
    way = paths()
    for (x, z), f in FEET.items():
        y = int(np.ceil(f)) - 1
        if f != int(f) or G.get((x, y, z)) != (COURSING if f == FLOOR else SMOOTH) or (x, y + 1, z) in G:
            continue
        rim = f > FLOOR and any(G.get((x + a, y, z + b)) is None or 'slab' in G[x + a, y, z + b] for a, b in FLAT)
        paved = (x, z) in way and f == FLOOR or far(x, z, GORDO) < 5.6 and f == FLOOR or f == PLAZA and abs(x - CX) < 9
        broad = f in (FLOOR, 148, PLAZA, 152, 153, TOP)
        G[x, y, z] = PAVING if paved else SMOOTH if rim or not broad else MOSS
        if paved and f == FLOOR:
            garden.KEEP.update((x, y + h, z) for h in (1, 2))
    for (x, z), y in TOPS.items():
        if y >= FLOOR + 1 and (x, y + 1, z) not in G:
            G[x, y, z] = MOSS


def flat_ring(d, middle):
    """one of the mod's gold rings that lies on the floor; cells as in LabyrinthBrassRingBlock, the first at the north-east corner, row by row to the west"""
    w, i, m = RING_WIDTH[d], 0, d // 2
    x, y, z = middle
    for cy in range(d):
        for cx in range(d):
            g = [((2 * (cx * 16 + u) + 1 - 16 * d) ** 2 + (2 * (cy * 16 + v) + 1 - 16 * d) ** 2) for u in range(16) for v in range(16)]
            if any((2 * (8 * d - w)) ** 2 <= q < (16 * d) ** 2 for q in g):
                south.put((x + m - cx, y, z - m + cy), f'{L}brass_ring_d{d}[cell={i},facing=up]')
                i += 1


def lamps():
    for x, y, z, side, on in ((58, 149, -38, 'north', (0, 1)), (68, 149, -38, 'north', (0, 1)),
                              (58, 156, -78, 'south', (0, -1)), (68, 156, -78, 'south', (0, -1))):
        wall = G.get((x + on[0], y, z + on[1]), '')     # a lamp falls off anything but a whole block's face: SR2's two on the round pillars are left out
        assert wall.split('[')[0] in (SMOOTH, COURSING) and (x, y, z) not in G, ('no wall for a lamp', x, y, z, wall)
        G[x, y, z] = f'{L}capsule_lamp[facing={side}]'
    for x, z, r in ((54, -87, 12), (72, -87, 4), (54, -93, 12), (72, -93, 4)):
        for h in range(5):
            south.put((x, 153 + h, z), f'{L}wall_lamp[part={h},rotation={r}]')


def statues():
    """ruinSlimeStatue: two faces in the wall, one on each side of the way in, three that lie on the ledge"""
    for x, z, kind, r in ((76, -40, 'laughing', 6), (50, -40, 'smiling', 10)):
        south.statue((x, 153, z), kind, 3.6, 'wall', rotation=r)
    for x, z, kind, r in ((48, -44, 'sleeping', 11), (50, -42, 'cracked', 9), (77, -43, 'sleeping', 6)):
        south.statue((x, 148, z), kind, 2.6, 'floor', rotation=r)


# --- what grows ---

PINK, BLUE = 'mcslime:crimson_spruce_leaves', 'mcslime:starlight_blue_leaves'
COBALT = garden.LEAF[0]
SPECIES = os.path.join(BLD, '../../../../../java/com/pryuan/mcslime/world/terrain/TreeShapesData.java')
#        foot (x, z), kind, how high the ground under it is brought (0: as it is), crowns ((x, z), half width, layers) as wide as SR2's here, leaves
#        overgrownTree is the mod's umbrella tree, stilts and all; labyTree01, brown and round, has the redwood's trunk
UMBRELLA, REDWOOD = [f'ss_umbrella_tree/umbrella_{n}' for n in (1, 2, 3)], [f'redwood_tree/{n}' for n in ('spire_1', 'round_1', 'round_2')]
INDOORS = [((46, -63), UMBRELLA[0], 151, [((48.7, -63), 9, 7)], PINK), ((45, -69), UMBRELLA[1], 0, [((44.6, -68.2), 5, 6)], PINK), ((53, -63), UMBRELLA[0], 151, [((55.8, -63), 7.2, 6)], PINK),
           ((81, -61), UMBRELLA[0], 149, [((77.5, -59.2), 8.4, 7)], PINK), ((68, -57), UMBRELLA[0], 149, [((69.8, -53.4), 6.5, 6)], PINK), ((80, -48), UMBRELLA[1], 149, [((79.3, -50.5), 5.8, 6)], PINK),
           ((54, -42), UMBRELLA[0], 151, [((54.7, -44), 8.2, 6)], BLUE), ((73, -42), UMBRELLA[1], 150, [((72.5, -42.2), 5.8, 6)], BLUE), ((45, -49), UMBRELLA[0], 150, [((48.2, -49.3), 7.4, 7)], BLUE),
           ((49, -86), REDWOOD[0], 0, [((49.5, -84.8), 5.3, 8)], COBALT), ((77, -100), REDWOOD[0], 0, [((76.9, -99), 5.7, 8)], COBALT), ((77, -93), REDWOOD[1], 0, [((76.6, -92.3), 4, 6)], COBALT),
           ((50, -93), REDWOOD[1], 0, [((50.6, -92.8), 4, 6)], COBALT), ((81, -87), REDWOOD[1], 0, [((80.3, -87.3), 3.5, 5)], COBALT), ((43, -80), REDWOOD[1], 0, [((43.5, -80.6), 3.4, 6)], COBALT),
           ((75, -77), REDWOOD[2], 0, [((75.6, -77.2), 3, 5)], COBALT), ((57, -70), REDWOOD[2], 0, [((57.3, -69.7), 1.6, 3)], COBALT)]
OUTDOORS = [((40, -49), UMBRELLA[1], 0, [((39.8, -50.5), 5, 6)], BLUE), ((43, -45), UMBRELLA[2], 0, [((42.2, -43.6), 5, 6)], BLUE), ((49, -36), UMBRELLA[2], 0, [((47.2, -36.2), 5.4, 6)], BLUE),
            ((53, -34), UMBRELLA[1], 0, [((52.6, -33.8), 4.9, 6)], BLUE), ((77, -35), UMBRELLA[1], 0, [((78.8, -35.5), 5.6, 6)], PINK), ((72, -33), UMBRELLA[2], 0, [((72.6, -32.8), 4.4, 6)], PINK),
            ((84, -44), UMBRELLA[2], 0, [((85, -42.6), 5, 6)], PINK), ((86, -48), UMBRELLA[1], 0, [((87.6, -49.2), 4.9, 6)], PINK), ((38, -92), UMBRELLA[0], 0, [((37.7, -89.2), 7.4, 9)], BLUE),
            ((37, -95), UMBRELLA[1], 0, [((37.4, -98), 6, 7)], BLUE), ((88, -93), UMBRELLA[0], 0, [((88.6, -93), 8, 9), ((89.4, -86), 4, 5)], PINK)]
#        x, z, feet, how big: fieldsBush02
BUSH = [(72, -75, 151, 3), (52, -83, 151, 3), (48, -90, 156, 3), (54, -102, 156, 3), (75, -100, 156, 3), (74, -102, 156, 2), (79, -100, 156, 3), (44, -83, 153, 3), (50, -88, 156, 3), (48, -87, 155, 2),
        (77, -87, 152, 3), (76, -85, 151, 2), (83, -88, 152, 3), (81, -79, 152, 3), (83, -68, 150, 3), (82, -72, 151, 3), (51, -89, 156, 2)]
#        what, x, z, feet: ruinBlock, ruinRockRubble, decoFieldsRock
ROCKS = [('boulder_group', 56, -68, 147), ('boulder', 55, -71, 149), ('boulder_tall', 56, -74, 151), ('boulder', 70, -67, 147), ('boulder_group', 71, -70, 149), ('boulder_tall', 69, -75, 151), ('boulder', 76, -45, 146),
         ('boulder', 45, -53, 146), ('boulder', 79, -64, 146), ('boulder_group', 70, -42, 146), ('boulder', 51, -45, 146), ('boulder_group', 57, -39, 146), ('boulder_group', 69, -39, 146), ('boulder_group', 78, -76, 152),
         ('boulder', 74, -72, 150), ('boulder_group', 44, -87, 154), ('boulder', 42, -90, 156), ('boulder_group', 82, -100, 156), ('boulder', 45, -100, 156), ('boulder', 47, -73, 148),
         ('pebbles', 60, -41, 146), ('pebbles', 61, -36, 147), ('pebbles', 69, -53, 146), ('pebbles', 65, -43, 146), ('pebbles', 52, -75, 151), ('pebbles', 77, -69, 148), ('pebbles', 57, -55, 146), ('pebbles', 70, -90, 151),
         ('pebbles', 68, -96, 151), ('pebbles', 57, -93, 151), ('pebbles', 61, -86, 151), ('pebbles', 74, -79, 151)]
FLOWERS = [(56, -60), (57, -57), (55, -52), (52, -49), (54, -48), (47, -53), (57, -46), (60, -45), (67, -45), (70, -47), (68, -61), (72, -63), (75, -61), (71, -43), (62, -61), (58, -61), (50, -62), (77, -46), (47, -60), (66, -54)]
FLOWERS_UP = [(58, -106, FOOT), (68, -106, FOOT), (60, -108, FOOT), (66, -107, FOOT), (58, -98, FOOT), (68, -99, FOOT), (55, -84, PLAZA), (71, -85, PLAZA), (54, -89, PLAZA), (58, -114, FOOT), (60, -115, FOOT), (67, -114, FOOT), (65, -116, FOOT), (55, -78, PLAZA), (71, -78, PLAZA), (53, -76, PLAZA), (73, -76, PLAZA)]
#      x, top, z, length, wide: decoFieldsVines, those with blue berries and those in the shaft; the red ones
IVY = [(43, 156, -59, 6, 3), (43, 156, -57, 2, 5), (43, 156, -76, 10, 9), (43, 156, -69, 9, 8), (43, 156, -53, 8, 6), (44, 156, -48, 5, 3), (45, 156, -83, 4, 4), (48, 156, -43, 2, 3), (50, 156, -41, 6, 4), (50, 160, -86, 4, 4),
       (52, 153, -40, 6, 2), (52, 160, -84, 4, 4), (56, 156, -38, 3, 3), (57, 120, -106, 2, 4), (57, 125, -105, 4, 2), (57, 125, -103, 8, 6), (58, 152, -37, 6, 2), (60, 124, -99, 7, 5), (60, 157, -37, 6, 6), (63, 158, -37, 2, 4),
       (65, 123, -98, 6, 5), (66, 128, -98, 5, 2), (68, 124, -100, 3, 2), (69, 125, -107, 2, 4), (69, 157, -37, 5, 4), (70, 123, -103, 6, 4), (70, 156, -80, 5, 3), (70, 160, -79, 6, 3), (71, 156, -38, 6, 3), (72, 160, -80, 3, 3),
       (73, 160, -82, 3, 4), (75, 156, -40, 4, 3), (77, 160, -88, 4, 4), (83, 156, -69, 6, 4), (83, 156, -65, 6, 3), (83, 156, -62, 4, 2), (57, 125, -107, 3, 4), (59, 125, -109, 6, 2), (61, 125, -110, 3, 2), (65, 125, -110, 5, 4),
       (68, 125, -109, 5, 2), (70, 124, -107, 5, 2)]
RED = [(43, 156, -64, 9, 7), (44, 150, -66, 3, 5), (48, 157, -73, 5, 3), (54, 159, -82, 6, 3), (55, 160, -81, 3, 4), (57, 160, -79, 5, 3), (58, 160, -78, 4, 2), (78, 156, -41, 6, 4), (79, 156, -43, 5, 3), (80, 156, -45, 7, 5),
       (83, 153, -56, 5, 2), (83, 155, -52, 4, 3), (83, 156, -48, 5, 2), (84, 156, -58, 6, 4), (52, 155, -74, 4, 4), (51, 155, -79, 4, 3)]
HOLD = (SMOOTH, MOSS, PAVING, COPPER, COURSING, ROCK)


def crown(mid, r, lo, hi, leaves, free):
    c, high = (lo + hi) / 2 - .4, (hi - lo) / 2 + .7
    for x, z in disc(mid, r + .3):
        for y in span(lo, hi):
            v = (y - c) / high
            if (far(x, z, mid) / (r + .3)) ** 2 + (v if v > 0 else v * 1.3) ** 2 < 1 and free(x, y, z):
                G.setdefault((x, y, z), leaves)


def species():
    """the shapes of the mod's own trees (TreeShapes): {kind/shape: (first part, wood cells, lowest leaves, where the trunk ends)}"""
    text = open(SPECIES, encoding='utf-8').read()
    out, count = {}, collections.Counter()
    for row in re.findall(r'\{((?:\s*"[^"]*"\s*,?)+)\}', re.sub(r'"\s*\+\s*"', '', text[text.index('ROWS'):])):
        name, wood, leaves, tip = re.findall(r'"([^"]*)"', row)[:4]
        kind = name.split('/')[0]
        cells = [tuple(map(int, c.split()[:3])) for c in wood.split(';')]
        out[name] = count[kind], cells, min([int(c.split()[1]) for c in leaves.split(';') if c] or [0]), tuple(map(float, tip.split()))
        count[kind] += len(cells)
    return out


TURN = {'north': (1, 0, 0, 1), 'east': (0, -1, 1, 0), 'south': (-1, 0, 0, -1), 'west': (0, 1, -1, 0)}


def trees():
    shapes = species()
    outside = lambda x, y, z: off(x, z) > OUTER if y < 157 else (off(x, z) / 24.6) ** 2 + ((y - 157) / 23) ** 2 > 1
    grown = []
    for foot, name, _, crowns, leaves, free in [(*t, garden_air) for t in INDOORS] + [(*t, outside) for t in OUTDOORS]:
        (x, z), (first, wood, low, tip) = foot, shapes[name]
        y = next(h for h in range(160, 100, -1) if (x, h - 1, z) in G and (x, h - 1, z) not in garden.KEEP)
        lean = lambda f: np.hypot(*(np.array((TURN[f][0] * tip[0] + TURN[f][1] * tip[2], TURN[f][2] * tip[0] + TURN[f][3] * tip[2])) + foot - crowns[0][0]))
        way = min(TURN, key=lean)                                                        # its top toward the crown's middle
        for i, (a, h, b) in enumerate(wood):
            p = (x + TURN[way][0] * a + TURN[way][1] * b, y + h, z + TURN[way][2] * a + TURN[way][3] * b)
            if p not in G and free(*p) and p not in garden.KEEP:
                G[p] = f"mcslime:{name.split('/')[0]}[facing={way},part={first + i}]"
            else:
                log['tree wood in the way of something'] += 1
        grown.append((crowns, y + low, leaves, free))
        log['trees'] += 1
    for crowns, lo, leaves, free in grown:
        for mid, r, layers in crowns:
            crown(mid, r, lo, lo + layers - 1, leaves, free)


# the bronze door's 5 x 5 x 2 cells, and on the ground a cell more before and behind it, where its sill lies
EXIT_CLEAR = {*box((CX - 2, CX + 2), (FOOT, FOOT + 4), (EXIT[2], EXIT[2] + 1)), *box((CX - 2, CX + 2), (FOOT, FOOT), (EXIT[2] - 1, EXIT[2] + 2))}


def drape(kind, places):
    """ivy on whatever wall is nearest, longest in the middle; it goes on under what stands in its way"""
    for x, top, z, long, wide in places:
        holds = lambda c, y: [d for d in FLAT if G.get((c[0] + d[0], y, c[1] + d[1])) in HOLD]
        near = [(a * a + b * b + 3 * h * h, (x + a, z + b), top - 1 - h) for a in range(-4, 5) for b in range(-4, 5) for h in range(3)
                if not any((x + a, top - 1 - h, z + b) in d for d in (G, BESIDE, EXIT_CLEAR)) and holds((x + a, z + b), top - 1 - h)]
        if not near:
            log['no wall for ivy'] += 1
            continue
        _, at, y0 = min(near)
        for c in box2((at[0] - 5, at[0] + 5), (at[1] - 5, at[1] + 5)):
            t = np.hypot(c[0] - at[0], c[1] - at[1]) / (wide / 2 + .3)
            if t > 1:
                continue
            runs = [[]]
            for y in range(y0, y0 - max(2, round(long * (1 - .5 * t * t) + random.uniform(-.9, .9))), -1):
                on = [SIDE[d] for d in holds(c, y)]
                if any((c[0], y, c[1]) in d for d in (G, BESIDE, EXIT_CLEAR)) or not on:
                    runs.append([])
                else:
                    runs[-1].append(((c[0], y, c[1]), on))
            for run, p, on in [(run, *q) for run in runs for q in run]:
                G[p] = f'{L}{kind}[' + ','.join(f'{s}={str(s in on).lower()}' for s in ('east', 'north', 'south', 'up', 'west')) + f',tip={str(p == run[-1][0]).lower()}]'
            log[f'strands of {kind}'] += any(runs)


def plants():
    keep = garden.KEEP
    for x, z in box2((60, 66), (-83, -57)) + box2((59, 67), (-46, -34)) + box2((STAND[0] - 5, STAND[0] + 5), (STAND[2] - 5, STAND[2] + 4)) + disc(GORDO, 4.6) + box2((61, 65), (-117, -99)):
        keep.update((x, y, z) for y in (*span(FLOOR, SILL + 1), FOOT, FOOT + 1) if not (y == 148 and off(x, z) > 19))
    for x, z in box2((42, 48), (-90, -64)) + box2((78, 84), (-98, -64)):                 # the two lanes: half their width stays open
        if x in (45, 46, 79, 80):
            keep.update((x, y, z) for y in span(147, 157))
    trees()
    garden.TREES, garden.SMALL, garden.CYPRESS, garden.BUSH, garden.POTS, garden.ROCKS = [], [], [], BUSH, [], ROCKS
    garden.leaf = lambda c, kind: garden_air(*c) and G.setdefault(c, garden.LEAF[kind])
    garden.bushes()
    drape('ivy', IVY)
    drape('crimson_ivy', RED)
    garden.tufts = lambda cells: None                                                    # the flowers first
    garden.loose()
    for x, z, y in [(x, z, FLOOR) for x, z in FLOWERS] + FLOWERS_UP:
        at = garden.spot(x, z, y, garden.ground, 2)
        if at:
            G[at] = L + 'amber_poppy'
        log['flowers' if at else 'no place for a flower'] += 1
    for i in range(12):                                                                  # the gold grass that curls from the way out round Gigi's projector
        a = np.radians(20 + 22 * i)
        p = int(np.floor(PROJECTOR[0] + .5 + 2.7 * np.cos(a))), FOOT, int(np.floor(PROJECTOR[2] + .5 + 2.7 * np.sin(a)))
        if p not in G and G.get(add(p, (0, -1, 0))) == MOSS:
            G[p] = 'mcslime:ev_amber_tuft'
            log['gold tufts'] += 1
    for x in (59, 60, 61, 65, 66, 67):                                                   # and teal grass on the step before the round door
        G[x, SILL - 2, -76] = MOSS
        G[x, SILL - 1, -76] = 'mcslime:ember_teal_tuft'
    held = lambda x, z: abs(x - STAND[0]) < 5 and abs(z - STAND[2]) < 3 or far(x, z, GORDO) < 5 or abs(x - GEYSER[0]) < 3 and abs(z - GEYSER[2]) < 3
    tower_d.TUFTS([(p, v) for p, v in G.items() if p not in BESIDE and p[1] != 136 and not held(p[0], p[2])])
    empty(EXIT_CLEAR)


# --- checks and the list of what is left out ---

def walk(start, shut):
    """garden.reach with the round door shut, or open: then only its corners are in the way"""
    free = [] if shut else [p for p, v in G.items() if 'round_door' in v and (abs(p[0] - DOOR[0]) < 2 or abs(p[1] - DOOR[1]) < 2)]
    held = {p: G.pop(p) for p in free}
    out = garden.reach(start, FOOT - 1)
    G.update(held)
    return out


def check():
    for p, v in G.items():
        if p in BESIDE:
            assert v == BESIDE[p], ("a neighbour's block was changed", p, v, BESIDE[p])
        elif any(w in v for w in ('tuft', 'pebbles', 'poppy')):
            assert G.get(add(p, (0, -1, 0))), ('stands on nothing', p, v)
    x, y, z = GEYSER
    for p in box((x - 2, x + 2), (FOOT, 159), (z - 2, z + 2)):
        assert p not in G, ('in the way of the geyser', p, G[p])
    for p in EXIT_CLEAR:
        assert p not in G, ('in the way of the bronze door', p, G[p])
    x, y, z = STAND
    for p in box((x - 4, x + 4), (y, y + 5), (z - 2, z + 2)):
        assert p not in G, ("in the stabilizing gate's cells", p, G[p])
    places = {'the garden': (56, 146, -50), 'the portal': (50, 146, -57), 'the switch': (60, 149, -67), 'the plaza': (71, 151, -78), 'the back, west': (45, 156, -95), 'the back, east': (81, 156, -100),
              'the collector': (81, 152, -75), 'the house': (68, 151, -88), 'the lip': (63, 151, -99)}
    met = lambda seen, p: any(abs(q[0] - p[0]) < 2 and abs(q[2] - p[2]) < 2 and abs(q[1] - p[1]) <= .5 for q in seen)
    ours = lambda lost: sorted(q for q in lost if (q[0], int(np.ceil(q[1])) - 1, q[2]) not in BESIDE)
    seen, lost = walk((CX, 147, -30), True)
    assert not met(seen, places['the house']), 'a way past the shut door'
    if ours(lost):
        print('door shut: no way back from', len(ours(lost)), ours(lost)[:30])
    seen, lost = walk((CX, 147, -30), False)
    for what, p in places.items():
        log[f"{'one can walk to' if met(seen, p) else 'NO WAY TO'} {what}"] += 1
    down = [q for q in ours(lost) if q[1] > FOOT + 2]
    if down:
        print('no way back from', len(down), down[:30])
    foot, _ = walk((CX, FOOT, -108), False)
    for what, p in {'the geyser': (CX, FOOT, -102), 'the way out': (CX, FOOT, -115)}.items():
        log[f"{'one can walk to' if met(foot, p) else 'NO WAY TO'} {what}"] += 1


def write_list(lo, size):
    """switchroom_mechs.json: what the game has to put there, how the switch and the doors go together, what SR2 has there and we do not"""
    at = lambda *m: {'struct': [m[i] - lo[i] for i in range(3)], 'mod': list(m)}
    slimes = lambda kind, spots: [{'sr2': kind, 'mod': list(m)} for m in spots]
    out = {
        'building': 'switchroom', 'sr2_cell': 'zoneLabyrinthHub_C/cellHubSwitchRoom', 'origin_mod_y100': lo, 'size': size, 'scale': .7,
        'scale_note': '照塔 A 的 70%：1.0 的座標 (x,y,z) 換成 (0.7x, 100+0.7(y-100), 20+0.7(z-20))。',
        'build_note': 'scripts/sr2/switchroom_70.py 直接照 SR2 的圓筒、圓頂和拱的尺寸砌，沒有用體素轉換。圓窗、圓肋和拱的 labyrinth_round_lining 編號接在 tower_d_70.py 後面。樹是模組自己的樹種（ss_umbrella_tree、redwood_tree），樹形從 TreeShapesData 讀。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs；按鈕和圓門例外，已經在 nbt 裡。',
        'joints': {'南': '接塔 D 的走廊北端（mod x 60–66、腳高 147、z -33）。塔 D 走廊最北兩排（z -33、-32）和它的地板歸塔 D，這裡沒有重放；兩棟要一起放，牆才是密的。',
                   '北': '井底的出口在 mod (63, 118, -112)，外面是半圓平台（到 z -117）。SR2 從這裡走核心路，路的起點在 (22, 85, -14)；中間還沒有做，現在平台外面是空的。',
                   '底下': '底座（y 90–104）就是核心長路的鐘塔（core_road）往上接的部分，兩邊的牆在同樣的格子。要先放 core_road 再放這一棟；鐘塔圓頂的裡面（y 90–97）這裡已經留空。'},
        'mechs': [
            {'kind': 'portal_switch（按鈕）', 'sr2_node': 'Constructs/labySwitchSimple', **at(61, SWITCH, -68), 'sr2_centre_mod': [63.3, 148.6, -66.0], 'block': 'mcslime:labyrinth_floor_button，20 格，已經放在 nbt 裡',
             'place_note': 'struct／mod 是 4×4 底座的低角。SR2 這一顆是矮矮的圓形機器，不是地上的大按鈕，先用我們的代替。',
             'links_to': '圓門（離約 10 格，LabyrinthFloorButtonBlock.press 會開 24 格內的圓門，現成的）、井底的出口門（離約 55 格，超過 24 格，要另外接線）、核心路的橋（SR2 按了以後升起來）'},
            {'kind': 'round_door（圓門 labyDoorOrnate_bronze）', 'sr2_node': 'Constructs/labyDoorOrnate_bronze', **at(*DOOR), 'sr2_centre_mod': [63.6, 153.8, -78.8], 'facing': 'south',
             'cells': '門洞 5×5×2：x 61–65、y 153–157、z -79–-78，已經放在 nbt 裡（gate=shut）；struct／mod 是正面那一層的中心格（part 12）', 'opened_by': 'portal_switch，打開後一直開著',
             'rule': '門關著的時候沒有別的路進小屋（離線走路檢查過）。'},
            {'kind': 'exit_door（井底的銅拱門 labyDoorSolid_bronze）', 'sr2_node': 'Constructs/labyDoorSolid_bronze', 'sr2_centre_mod': [63.3, 117.9, -111.7], **at(*EXIT), 'facing': 'north',
             'block': 'mcslime:labyrinth_bronze_door[facing=north,gate=shut,part=0..49]，不在 nbt 裡，放進地圖時要另外放。', 'cells': '門洞 5×5×2：x 61–65、y 118–122、z -112–-111，共 50 格；struct／mod 是正面正中央那一格（part 12），每一格用 LabyrinthRoundDoorBlock.cells(中間那格, facing) 取。門檻往前後各伸出 8 px，z -113 和 -110 的地面也空著。',
             'rule': '按了開關房的按鈕才開，之後一直開著。按鈕離它約 55 格，現成的 24 格範圍搆不到，由 RisingRoute 的 doors 打開。沒接好之前門打不開，井底只能搭噴泉回小屋。'},
            {'kind': 'labyrinth_geyser（迷宮大噴泉 5×5，把人往上推回小屋）', 'sr2_node': 'Constructs/labyGeyser', **at(*GEYSER), 'sr2_centre_mod': [63.1, 118.1, -102.4], 'block': 'mcslime:labyrinth_geyser[cell=12,patina=false]',
             'cells': '5×5 一起放：dx、dz 各 -2..2，cell=(dz+2)*5+(dx+2)；mod／struct 是中心格（cell=12）', 'block_entity': {'Lift': LIFT}, 'lift': LIFT, 'target_y': PLAZA, 'clear_to_y': 160,
             'height_note': f'從腳高 {FOOT} 到小屋的地板 {PLAZA}，要升 33 格。中心格要寫 Lift={LIFT}（從格柵頂面算的格數，LabyrinthGeyserBlockEntity）。有寫 Lift 的噴泉也會接住從井口跳下來的人，落在井底哪裡都不扣血。',
             'measured': '離線用原版的飛行算式模擬（生存、無噴射背包，150 種站法和方向）：推 35、36、37 格都是 150 種全部回到小屋。還沒在遊戲裡量。'},
            {'kind': 'stabilizing_gate（穩定門）', 'sr2_node': 'Constructs/StabilizingGate', **at(*STAND), 'sr2_centre_mod': [75.1, 145.9, -53.3], 'cells': 'x 71–79、y 146–151、z -55–-51 都是空的',
             'facing': 'SR2 轉 134°（斜的）；我們的只能朝四個方向，這裡留的空間是長邊沿 x'},
            {'kind': 'twin_gordo', 'sr2_node': 'Slimes/gordoTwin', **at(50, FLOOR, -57), 'sr2_centre_mod': [50.5, 145.9, -56.6], 'place_note': '坐在地上那一圈金環（labyrinth_brass_ring_d9）中間。SR2 那裡是凹下去的青銅傳送盤，吃飽爆開之後露出來。'},
            {'kind': 'shadow_plort_collector', 'sr2_node': 'Resources/objLabyShadowPlortCollector_bronze-GoldTeleporter', **at(82, 152, -74), 'sr2_centre_mod': [82.3, 151.7, -74.4], 'small': True, 'cells': '3×3×3，都是空的'},
            {'kind': 'gigi_projector', 'sr2_node': 'nodeProjector/model_projectorDevice', **at(*PROJECTOR), 'sr2_centre_mod': [61.7, 117.8, -107.2], 'place_note': '井底，一圈金色的草中間。'},
        ],
        'not_built': {
            '寶箱': [{'sr2': 'nodeCrate', 'mod': m} for m in ([45.3, 148.9, -74.1], [46.9, 156.3, -85.1], [73.7, 155.8, -103.3], [75.5, 155.8, -102.3], [51.7, 160.4, -97.3])],
            '資源點': [{'sr2': 'ResourceNodeSpawnerHive_RoyalJelly', 'mod': m} for m in ([55.4, 158.5, -69.2], [70.0, 155.6, -58.3], [68.6, 156.3, -39.7], [80.2, 162.8, -95.8], [73.7, 163.1, -100.3], [77.0, 163.2, -103.6], [48.8, 166.1, -92.7], [46.3, 162.6, -85.0])]
                    + [{'sr2': 'ResourceNodeSpawnerOre_TinPetal/BlackIndigo', 'mod': m} for m in ([73.6, 145.9, -62.8], [51.0, 150.9, -80.0], [79.8, 151.7, -77.2], [83.2, 152.0, -68.2])],
            '史萊姆生成點': slimes('nodeSlime', ([52.8, 156.3, -49.8], [59.5, 156.8, -43.3], [67.3, 155.4, -52.7]))
                      + slimes('nodeSlimeSHADOW', ([78.0, 147.5, -47.2], [51.2, 147.7, -44.1], [63.1, 145.9, -44.0], [59.0, 145.9, -47.3], [68.3, 145.9, -49.6], [59.9, 145.9, -55.4], [52.8, 145.9, -48.5]))},
        'decor': {'石雕史萊姆': '大笑和微笑嵌在南牆兩邊，睡著 ×2、裂痕 ×1 躺在牆邊的台階上；都是裝飾，不吃 plort', '燈': '膠囊燈 6、壁燈 4', '金環': 'labyrinth_brass_ring d9 ×3（圓門兩面、Twin Gordo 的位置）、d13（小屋地上）、d11 的上半加 labyrinth_brass_band（小屋和井之間的拱，兩面）；井身的圓壁有兩圈紫紅漆邊（腳高 127、141，做在 labyrinth_round_lining 裡）',
                  '先用代替品的': '按鈕、井底的銅拱門、有圓孔的柱子（現在是一般柱子）、銅框的窗（現在是圓頂玻璃）、漩渦浮雕帶、平台外的圓形金屬板；清單在交接筆記'}}
    with open(OUT.replace('.nbt', '_mechs.json'), 'w', encoding='utf-8', newline='') as f:
        f.write((json.dumps(out, ensure_ascii=False, indent=1) + '\n').replace('\n', '\r\n'))


def build():
    neighbours()
    for part in (drum, bell_house, planters, tall_pillars, walls, terrain, house, shaft):
        part()
    dome()
    ruins()
    portal()
    empty(p for p in list(G) if p in BESIDE)
    G.update(BESIDE)
    stairs()
    door()
    pillars()
    beds()
    surfaces()
    roots()
    court.BUTTON = (61, SWITCH, -68)
    court.button()
    south.ring(9, (CX, 155, -77), 'south')                                               # round the door's frame, a pixel off it
    south.ring(9, (CX, 155, -80), 'north')
    flat_ring(9, (50, FLOOR, -57))                                                       # where the Twin Gordo sits: SR2's round bronze portal
    flat_ring(13, (CX, PLAZA, -90))
    lamps()
    statues()
    plants()
    check()
    empty(list(BESIDE))


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if '=' in a)
    build()
    log['leaves of crowns'] = mod_trees.mark(G)
    if '--dry' not in sys.argv:
        print('lining: %d parts, up to %d elements' % lining.write())
    lo, hi = np.array(list(G)).min(0), np.array(list(G)).max(0)
    out = opt.get('out', OUT)
    os.makedirs(os.path.dirname(out) or '.', exist_ok=True)
    sr2_building.write_structure(np.zeros(hi - lo + 1, np.int64), out, extra={tuple(int(p[i] - lo[i]) for i in range(3)): v for p, v in G.items()})
    if '--dry' not in sys.argv:
        write_list(lo.tolist(), (hi - lo + 1).tolist())
    print('origin', lo.tolist(), 'size', (hi - lo + 1).tolist(), len(G), 'blocks', dict(log))


if __name__ == '__main__':
    main()
