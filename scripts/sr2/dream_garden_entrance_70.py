"""Dreamland 7, the entrance of the garden wing (SR2 zoneLabyrinthDreamland/cellGardenWing_Entrance) at 70%: a round lawn behind low walls, a
pergola with a roof of hedge before the bronze beam door, and behind it the tall hall with the round window, the long pool and its two geysers,
under a cluster of four round towers with stone domes.

The beam door is opened from inside. One gets in as in SR2: up to the balcony of the round tower in the southeast (feet 162), through the big
pipe that starts there, down into the round basin in the west, and through the round opening into the hall.

What the game puts there is in dream_garden_entrance_mechs.json.

Run from the root of the repo: python -I scripts/sr2/dream_garden_entrance_70.py
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, LILAC, ROCK, PURPLE, VIOLET, COBALT, GLASS, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_garden_entrance'
DOOR = 'src/main/java/com/pryuan/mcslime/block/StrandBeamDoorData.java'
CORNER = L + 'sky_round_corner'
FEET, BELT, CORNICE, SPRING, ROOF = 143, 155, 158, 167, 174       # the floor, the copper row, the ledge, where the vault begins, the roof's last row
X0, Z0 = -204, -204                                              # the beam door's middle cell
T1, T2, T3, T4 = (-190, -211), (-201, -205.5), (-212, -202.5), (-200, -213)      # the round towers
LEFT, RIGHT = (-208.7, -197.6), (-199, -208.5)                   # what the two curved wings beside the door turn round
BALCONY = 162
PIPE = (163, -211, -206, -231)                                   # the pipe's middle: its height, z of its first leg, x of its second, z of its third
DRAIN = (-195, 128, -231)                                        # the round hole in the floor: x, the height it leaves the wall at, z
APSE = (-226.5, -230.5)
POOL = [(x, z) for x in span(-221, -198) for z in span(-234, -228) if np.hypot(max(0, x + .5 + 201.5, -217.5 - x - .5), z + .5 + 230.5) <= 3.7]
GEYSERS = ((-212, FEET, -231), (-204, FEET, -231))
SOURCE, ORB = (-216, FEET, -227), (-197, FEET, -208)
PROJECTORS = ((-216, FEET, -238), (-201, FEET, -238), (-201, FEET, -222))       # one way to lead the light; the player sets them up


# --- the shapes of the rooms ---

def inside(x, y, z):
    """the hall: an L, its corners round, narrower above the ledge, under a vault"""
    a, b = x + .5, z + .5
    main, south = -220 <= x <= -193 and -241 <= z <= -225, -209 <= x <= -193 and -224 <= z <= -206
    if not (main or south):
        corner = x <= -209 and z >= -224 and a > -211.8 and b < -221.2 and np.hypot(a + 211.8, b + 221.2) > 2.8
        niche = z == -242 and np.hypot(a + 204, y - FEET) <= 10.6                  # the great blind arch in the north wall
        return corner or niche
    if a < -214.5 and b < -235 and np.hypot(a + 214.5, b + 235) > 6:
        return False
    if far(x, z, T1) <= 5.95 or a > RIGHT[0] and b > RIGHT[1] and far(x, z, RIGHT) > 3.7:
        return False
    if y >= CORNICE and (x > (-195 if z < -218 else -197) or a > -201 and b < -234 and np.hypot(a + 201, b + 234) > 7):
        return False
    return True


def vaulted(plan, radius, spring, top):
    """{(x, y, z)} of a plan whose edge turns in with a round above `spring`"""
    xs, zs = [x for x, _ in plan], [z for _, z in plan]
    V = np.zeros((max(xs) - min(xs) + 3, max(zs) - min(zs) + 3), bool)
    for x, z in plan:
        V[x - min(xs) + 1, z - min(zs) + 1] = True
    edge = ndimage.distance_transform_edt(V) - .5
    out = []
    for y in span(spring, top):
        h = min(radius, y - spring + .5)
        need = radius - np.sqrt(radius ** 2 - h ** 2)
        out += [(x, y, z) for x, z in plan if edge[x - min(xs) + 1, z - min(zs) + 1] >= need]
    return out


# --- masses ---

def below():
    """the block it all stands on: SR2's goes down to 107; its foot is drawn in a little"""
    for y in span(105, FEET - 1):
        i = max(0, 110 - y)
        lay([(x, z) for x in span(-222 + i, -191 - i) for z in span(-243 + i, -181 - i)], (y,), SMOOTH if y == FEET - 1 else COURSING)


def walls():
    outer = [(x, z) for x in span(-222, -191) for z in span(-244, -223)] + [(x, z) for x in span(-211, -191) for z in span(-222, -203)]
    lay(outer, span(FEET, SPRING - 1), COURSING)
    for p in vaulted(outer, 8, SPRING, ROOF):
        G[p] = SMOOTH
    kit.carve([(x, z) for x in span(-194, -191) for z in span(-216, -203)], span(BALCONY, ROOF))                 # the balcony is out in the open
    lay([(x, z) for x in span(-222, -190) for z in span(-245, -216)], span(CORNICE, CORNICE + 2), SMOOTH)       # the ledge outside
    lay([(x, z) for x in span(-194, -190) for z in span(-239, -219)], span(CORNICE + 3, 181), COURSING)          # the tall slab over the window
    lay([(x, z) for x in span(-194, -190) for z in span(-239, -219)], (181,), SMOOTH)
    lay([(-190, z) for z in span(-243, -218)], span(140, 141), SMOOTH)                                           # the sill, the copper rows and the pilaster round it
    lay([(-190, z) for z in span(-240, -218)], (142, 155), COPPER)
    lay([(-190, z) for z in span(-243, -241)], span(142, CORNICE - 1), SMOOTH)
    for y in span(157, 168):                                     # the half drum on the north front
        for x in span(-211, -193):
            if np.hypot(x + .5 + 201.5, max(0, y - 160)) <= 8.8:
                for z in span(-248 if y >= 160 else -246, -245):
                    G[x, y, z] = COPPER if y == 160 else SMOOTH
    lay([(x, z) for x in span(-232, -223) for z in span(-236, -226)], span(FEET - 1, 168), COURSING)              # the basin's round room
    lay([(x, z) for x in span(-231, -223) for z in span(-235, -227)], (169,), SMOOTH)
    for z0, z1 in ((-226, -223), (-239, -236)):
        lay([(x, z) for x in span(-225, -222) for z in span(z0, z1)], span(FEET - 1, 166), COURSING)
        lay([(x, z) for x in span(-225, -222) for z in span(z0, z1)], (166,), SMOOTH)


def wings():
    """the front with the door, and the curved wall to either side of it"""
    lay([(x, z) for x in span(-212, -198) for z in span(-205, -203)], span(FEET, 163), COURSING)
    for mid, sx, sz, r0, r1 in ((LEFT, -1, -1, 4.6, 7.8), (RIGHT, 1, 1, 3.7, 7.3)):
        ring = [(x, z) for x, z in disc(mid, r1) if far(x, z, mid) > r0 and (x + .5 - mid[0]) * sx > -.6 and (z + .5 - mid[1]) * sz > -.6]
        lay(ring, span(FEET, 161), COURSING)
        lay(ring, (161,), SMOOTH)
    lay([(x, z) for x in span(-217, -211) for z in span(-206, -203)], span(FEET, 161), COURSING)                  # what the third tower rests on


def flare(mid, r, ys, state=SMOOTH):
    for y in ys:
        kit.rounded(disc(mid, r), y, state, (COPPER + '_round_corner') if state == COPPER else CORNER)


def towers():
    for y, r in ((90, 3), (91, 4), (92, 5)):                      # the southeastern one hangs far down, with rings of stone and copper round it
        lay(disc(T1, r), (y,), SMOOTH)
    kit.drum(T1, 5.95, 93, 157)
    for y0, y1 in ((112, 116), (118, 120), (131, 137)):
        flare(T1, 6.4, span(y0, y1))
    for y in (126, FEET, BELT):
        flare(T1, 6.4, (y,), COPPER)
    for y in span(154, 157):
        lay([c for c in disc(T1, 6 + .7 * (y - 153)) if max(abs(c[0] + .5 - T1[0]), abs(c[1] + .5 - T1[1])) < 7 and y != BELT], (y,), SMOOTH)
    lay([(x, z) for x in span(-197, -184) for z in span(-218, -205)], span(CORNICE, BALCONY - 1), SMOOTH)
    lay([(x, z) for x in span(-196, -185) for z in span(-217, -206)], span(168, 173), SMOOTH)
    kit.carve([(x, z) for x in span(-196, -185) for z in span(-217, -206) if min(abs(x + .5 - T1[0]), abs(z + .5 - T1[1])) < 2.1], (168,))
    kit.drum(T1, 6.9, 174, 188)
    for y, state in ((174, COPPER), (175, SMOOTH), (176, SMOOTH), (186, SMOOTH), (187, SMOOTH), (189, COPPER)):
        flare(T1, 7.4, (y,), state)
    kit.dome(T1, 7.3, 190, 6.8)

    south = lambda x, z: z >= -206
    for y, r in ((159, 5), (160, 7)):
        lay([c for c in disc(T2, r) if c[1] >= -203], (y,), SMOOTH)
    kit.drum(T2, 8.9, 161, 173, where=south)
    kit.drum(T2, 8.9, 174, 205)
    for y, state in ((161, SMOOTH), (162, SMOOTH), (172, COPPER), (177, SMOOTH), (178, SMOOTH), (189, COPPER), (191, SMOOTH), (192, SMOOTH), (204, SMOOTH)):
        lay([c for c in disc(T2, 9.3) if y > 173 or south(*c)], (y,), state)
    kit.dome(T2, 9.1, 206, 8)

    for y in span(155, 161):                                      # the southwestern one leans out over its wing, wider from row to row
        lay(disc(T3, 5.5 + .95 * (y - 155)), (y,), SMOOTH if y in (155, 158, 161) else COURSING)
    kit.drum(T3, 11.9, 162, 189)
    for y, state in ((162, SMOOTH), (163, SMOOTH), (168, COPPER), (173, SMOOTH), (174, SMOOTH), (182, SMOOTH), (183, SMOOTH), (188, COPPER)):
        lay(disc(T3, 12.3), (y,), state)
    kit.dome(T3, 11.2, 190, 9)

    kit.drum(T4, 9.4, ROOF, 221)                                  # SR2's hangs in the air from 191 up; here it stands on the roof
    for y, state in ((194, SMOOTH), (195, SMOOTH), (200, SMOOTH), (201, SMOOTH), (217, SMOOTH), (218, SMOOTH), (222, COPPER)):
        lay(disc(T4, 9.9), (y,), state)
    kit.dome(T4, 9.8, 223, 9)


def windows():
    look = lambda x0, x1, y: [(p['mid'][0], p['mid'][2]) for p in parts('labyrinthWindow01.*') if x0 < p['mid'][0] < x1 and abs(p['mid'][1] - y) < 1.5 and p['mid'][2] < -188]
    kit.slits(T3, 11.9, look(-212, -202, 177), 175, high=4, frame=COPPER)
    kit.slits(T2, 8.9, look(-200, -192, 181), 179, high=4, frame=COPPER)


# --- rooms ---

def rooms():
    hall = [(x, y, z) for x in span(-222, -193) for z in span(-242, -206) for y in span(FEET, SPRING) if inside(x, y, z)]
    hall += vaulted(sorted({(x, z) for x, y, z in hall if y == SPRING}), 6, SPRING + 1, ROOF - 2)
    room = [(x, z) for x in span(-231, -223) for z in span(-235, -227) if x + .5 > APSE[0] or far(x, z, APSE) <= 4.6]
    basin = [(x, y, z) for x, z in room for y in span(FEET + 3, 167)]
    for p in hall + basin:
        G.pop(p, None)
    air = set(hall) | set(basin)
    for x, y, z in air:                                           # smooth stone round the rooms, the two copper rows
        for d in kit.SIX:
            q = add((x, y, z), d)
            if q in air or G.get(q) not in FULL:
                continue
            side = d[1] == 0
            G[q] = COPPER if side and x > -222 and y in (FEET, BELT) else COURSING if side and q[2] == -243 else SMOOTH
    lay(room, (FEET + 3,), 'minecraft:water')
    return air


def front():
    """the beam door with its frame on both sides"""
    kit.carve([(x, z) for x in span(X0 - 2, X0 + 2) for z in span(-205, -203)], span(FEET, FEET + 4))
    cells = [tuple(map(int, c)) for c in re.findall(r'\{(-?\d+), (\d+)\}', open(DOOR, encoding='utf-8').read())]
    assert len(cells) == 51, len(cells)
    for i, (a, h) in enumerate(cells):
        G[X0 + a, FEET + h, -202] = f'mcslime:strand_beam_door[facing=south,part={i}]'
        G[X0 - a, FEET + h, -206] = f'mcslime:strand_beam_door[facing=north,part={i}]'
    lay([(x, z) for x in span(X0 - 5, X0 + 5) for z in span(-206, -202)], (FEET - 1,), SMOOTH)
    KEEP.update(box((X0 - 3, X0 + 3), (FEET, FEET + 9), (-212, -196)))


def way_north():
    """the arched doorway into the garden hall (building 8)"""
    kit.carve([(x, z) for x in span(-206, -203) for z in (-244, -243)], span(FEET, FEET + 3))
    kit.carve([(x, z) for x in (-205, -204) for z in (-244, -243)], (FEET + 4,))
    for x in span(-207, -202):
        for y in span(FEET, FEET + 5):
            if G.get((x, y, -243)) in FULL and (x in (-207, -202) or y >= FEET + 4) and not (x in (-207, -202) and y > FEET + 4):
                G[x, y, -243] = COPPER
    KEEP.update(box((-207, -202), (FEET, FEET + 5), (-244, -238)))


def window():
    """the long round window in the east wall: glass in a frame of copper, and thin round bows before it, inside and outside"""
    ends = (-235, -224)                                           # the middle cells of its two round ends, 11 across
    for z in span(ends[0] - 6, ends[1] + 6):
        for y in span(FEET, FEET + 10):
            r = np.hypot(max(0, z - ends[1], ends[0] - z), y - 148)
            if r < 5.6:
                flat = ends[0] < z < ends[1] and abs(y - 148) == 5
                G[-191, y, z] = COPPER if r > 4.7 else GLASS
                G.pop((-192, y, z), None)
                if flat:
                    G[-192, y, z] = COPPER
    pane = lambda p: G.get((-191, p[1], p[2])) == GLASS
    for x, way in ((-192, 'west'), (-190, 'east')):
        for z in ends:
            kit.ring(11, (x, 148, z), way, lambda p: (p[2] <= ends[0]) if z == ends[0] else (p[2] >= ends[1]), (COPPER, GLASS))
        for d, y, z in ((13, 144, -241), (11, 155, -236), (11, 143, -218), (13, 150, -220)):
            kit.ring(d, (x, y, z), way, pane, (GLASS,))


def opening():
    """from the basin into the hall: a round hole in the wall in a copper ring, and the water that runs through it down into the pool"""
    _, zc = APSE
    for z in span(-236, -226):
        for y in span(FEET + 1, FEET + 9):
            r = np.hypot(z + .5 - zc, y + .5 - 148.5)
            for x in (-222, -221):
                if r <= 2.7:
                    G.pop((x, y, z), None)
                elif r <= 3.7:
                    G[x, y, z] = COPPER
    for z in (-232, -231, -230):
        G[-222, FEET + 3, z] = 'minecraft:water'
        G[-221, FEET + 3, z] = 'minecraft:water[level=1]'
        G[-220, FEET + 3, z] = 'minecraft:water[level=2]'
        for y in span(FEET, FEET + 2):
            G[-220, y, z] = 'minecraft:water[level=8]'
    kit.ring(7, (-220, 148, -231), 'east')
    KEEP.update(box((-223, -218), (FEET + 3, FEET + 7), (-234, -228)))


def pool():
    edge = {(x + a, z + b) for x, z in POOL for a in (-1, 0, 1) for b in (-1, 0, 1)} - set(POOL)
    lay([c for c in edge if c[0] > -221], (FEET - 1,), COPPER)
    lay(POOL, span(FEET - 3, FEET - 1), 'minecraft:water')
    lay(list(edge) + POOL, (FEET - 4,), SMOOTH)
    lay(edge, (FEET - 3, FEET - 2), SMOOTH)
    for x, _, z in GEYSERS:                                       # two white stones with a geyser on each
        lay(disc((x + .5, z + .5), 2.6), span(FEET - 3, FEET - 1), ROCK)
        KEEP.update(box((x - 1, x + 1), (FEET, FEET + 13), (z - 1, z + 1)))


# --- the pipes one can walk through ---

RIM = {(0, 0): 0, (1, 0): 1, (2, 0): 2, (3, 0): 3, (4, 0): 4, (4, 1): 5, (4, 2): 6, (4, 3): 7, (4, 4): 8, (3, 4): 9, (2, 4): 10, (1, 4): 11, (0, 4): 12, (0, 3): 13, (0, 2): 14, (0, 1): 15}


def pipe(axis, along, mid, rings=()):
    """a stretch of labyrinth_pipe_large, 5 across and 3 inside; mid: its middle in the two other axes. In a wall the stone stays in the corners"""
    for i in along:
        for a in range(5):
            for b in range(5):
                p = {'x': (i, mid[0] - 2 + b, mid[1] - 2 + a), 'y': (mid[0] - 2 + a, i, mid[1] - 2 + b), 'z': (mid[0] - 2 + a, mid[1] - 2 + b, i)}[axis]
                part = RIM.get((a, b))
                if part is None:
                    G.pop(p, None)
                    KEEP.add(p)
                elif part % 4 or G.get(p) not in FULL:
                    G[p] = f"{L}pipe_large[axis={axis},part={part},ring={str(i in rings).lower()}]"
        log['blocks of big pipe'] += 1


def joint(x, y, z, high=2):
    """where two big pipes meet: the mod has no big bends yet, so a round housing in copper"""
    c = (x + .5, z + .5)
    for h in span(-3, 3):
        kit.rounded(disc(c, 3.3 if abs(h) < 3 else 2.6), y + h, SMOOTH if abs(h) == 3 else COPPER, CORNER if abs(h) == 3 else COPPER + '_round_corner')
    for p in box((x - 1, x + 1), (y - 1, y + 1), (z - 1, z + 1)):
        G.pop(p, None)
        KEEP.add(p)


def pipes():
    y, za, xb, zc = PIPE
    lay([(-195, z) for z in span(-215, -207)], span(BALCONY, 167), SMOOTH)                 # the wall behind the balcony, with the pipe's mouth in it
    lay([(-196, z) for z in span(-215, -207)], span(BALCONY, 167), SMOOTH)
    joint(xb, y, za)
    joint(xb, y, zc)
    joint(-198, y, zc)
    pipe('x', span(xb + 4, -195), (y, za), rings=(-195, -197, xb + 4))
    pipe('z', span(zc + 4, za - 4), (xb, y), rings=(zc + 4, -221, za - 4))
    pipe('x', span(-202, -202), (y, zc))
    pipe('x', span(-225, xb - 4), (y, zc), rings=(-225, -223, -220, -215, xb - 4))
    for x, yy, z in ((xb + 2, y, za), (xb + 3, y, za), (xb, y, za - 2), (xb, y, za - 3), (xb, y, zc + 2), (xb, y, zc + 3), (xb + 2, y, zc), (xb + 3, y, zc), (xb - 2, y, zc), (xb - 3, y, zc), (-200, y, zc), (-201, y, zc)):
        across = box((x, x), (yy - 1, yy + 1), (z - 1, z + 1)) if z in (za, zc) and x != xb else box((x - 1, x + 1), (yy - 1, yy + 1), (z, z))
        for p in across:
            G.pop(p, None)
            KEEP.add(p)
    for p in box((-199, -197), (y - 3, y - 2), (zc - 1, zc + 1)):                          # the dead end over the drain, closed by a grate
        G.pop(p, None)
    pipe('y', span(y - 4, y - 4), (-198, zc), rings=(y - 4,))
    lay([(a, b) for a in span(-199, -197) for b in span(zc - 1, zc + 1)], (y - 4,), L + 'sky_copper_grate')
    x, low, z = DRAIN
    kit.rounded(disc((x + .5, z + .5), 2.6), FEET - 1, COPPER, COPPER + '_round_corner')
    lay([(a, b) for a in span(x - 2, x + 2) for b in span(z - 2, z + 2) if (a, FEET - 1, b) not in G], (FEET - 1,), SMOOTH)
    joint(x, low, z)
    pipe('y', span(low + 3, FEET - 2), (x, z))
    for p in box((x - 1, x + 1), (low + 2, FEET - 1), (z - 1, z + 1)) + box((x + 1, x + 4), (low - 1, low + 1), (z - 1, z + 1)):
        G.pop(p, None)
        KEEP.add(p)
    pipe('x', span(x + 4, -190), (low, z), rings=(-191, -190))


# --- pillars, stones, the court ---

def fittings():
    for c, top in (((-193, -217), CORNICE - 1), ((-193, -240), CORNICE - 1), ((-219, -238), CORNICE - 1), ((-219, -224), CORNICE - 1)):
        kit.post(c, FEET, top)
    for c in ((-219, -238), (-219, -224)):
        kit.post(c, CORNICE, SPRING - 1)
    for c in ((-194, -215), (-194, -207), (-186, -215), (-186, -207)):
        kit.post(c, BALCONY, 167)
    for p in parts('labyBlock_Cube0[234].*'):                     # the cut blocks that stand in the light's way
        x, y, z = p['mid']
        if 142.4 < p['lo'][1] < 143.6 and p['size'][1] < 4 and -213 < x < -194 and -241.5 < z < -207:
            if -199 < x < -195 and -216 < z < -211:
                p = {**p, 'mid': [x + 1, y, z]}
            kit.cube(p, high=3, feet=FEET)
    for p in parts('labyLamp0[23]'):
        at, d = kit.against(*(int(np.floor(v)) for v in p['mid']), near=2)
        if at and not G.get(add(at, (0, 1, 0))) and at not in KEEP:
            G[at] = f'{L}capsule_lamp[facing={kit.SIDE[-d[0], -d[1]]}]'
            log['lamps on walls'] += 1


POSTS = ((-213, -182), (-202, -182), (-191, -182), (-208, -186), (-196, -186), (-213, -192), (-202, -192), (-191, -192), (-191, -201), (-214, -173), (-222, -159))


def beam(a, b):
    """a stone beam two across from one place to another, on the pillars' heads"""
    n = int(max(abs(b[0] - a[0]), abs(b[1] - a[1])) * 4) + 1
    for t in np.linspace(0, 1, n):
        x, z = a[0] + t * (b[0] - a[0]), a[1] + t * (b[1] - a[1])
        for i in (-1, 0):
            for k in (-1, 0):
                G[int(round(x)) + i, 151, int(round(z)) + k] = SMOOTH


def pergola():
    for c in POSTS:
        kit.post(c, FEET, 150)
        kit.rounded(disc(c, 2.2), FEET + 1, SMOOTH, CORNER)
    for a, b in (((-216, -192), (-191, -192)), ((-215, -182), (-191, -182)), ((-213, -192), (-213, -182)), ((-208, -192), (-208, -182)), ((-202, -192), (-202, -182)), ((-196, -192), (-196, -182)),
                 ((-191, -204), (-191, -182)), ((-213, -192), (-216, -197)), ((-213, -182), (-213, -177)), ((-213, -177), (-214, -173)), ((-214, -173), (-218, -165)), ((-218, -165), (-222, -158))):
        beam(a, b)
    for x in span(-214, -191):                                    # the hedge between the beams
        for z in span(-193, -182):
            if (x, 151, z) not in G:
                G[x, 151, z] = PURPLE if (x * 3 + z * 5) % 7 else VIOLET
    for x, z in ((-211, -182), (-205, -182), (-199, -182), (-194, -182), (-210, -193), (-199, -193), (-194, -193), (-192, -187), (-192, -197), (-214, -187)):
        kit.strand(x, 151, z, 'lamp_chain', [f'{L}hanging_lamp[part={p},rotation=0]' for p in (1, 0)])


def court():
    for p in parts('ruinBlockRailing01'):
        if p['size'][1] > 1.2:
            kit.low_wall(p)
    kit.post((-191, -162), FEET, 149)                             # the pillar that carries nothing
    c = (-202.5, -168.5)                                          # the pillar with the ring in it, a tree on its head
    foot = next(y for y in range(150, 140, -1) if G.get((-203, y, -169)) in FULL) + 1
    for y in span(foot, 147):
        kit.rounded(disc(c, 2.6 if y < foot + 1 else 1.5), y, SMOOTH, CORNER)
    for a in span(-2, 2):
        for h in span(-2, 2):
            for t in (-1, 0, 1):
                if 1.2 < np.hypot(a, h) < 2.6:
                    G[-203 + a, 150 + h, -169 + t] = SMOOTH
    kit.rounded(disc(c, 2.6), 153, SMOOTH, CORNER)
    lay(disc(c, 1.5), (153,), LILAC)
    kit.rounded(disc((-202.5, -186.5), 2.2), FEET - 1, COPPER, COPPER + '_round_corner')          # the round bed in the pergola


def plants():
    two = (PURPLE, VIOLET)
    at = spot((-206, FEET, -155), r=3)
    kit.tree('ss_umbrella_tree/umbrella_1', at, (-206, -154.2), 4.6, 148, 155, two)
    at = spot((-205, 145, -166), r=3)
    kit.tree('ss_umbrella_tree/umbrella_2', at, (-206, -166.5), 2.6, 149, 153, two)
    for foot, crown, r, lo, hi in (((-219, FEET, -155), (-219.5, -154.4), 1.9, 146, 149), ((-188, FEET, -172), (-187.2, -173), 2.6, 147, 150), ((-199, FEET, -171), (-199, -171.5), 1.9, 148, 151), ((-212, 152, -182), (-212.4, -181.7), 1.8, 154, 156)):
        kind, at = kit.trunk(spot(foot, r=2) or foot, lo - foot[1], 2 * r)
        kit.tree(kind, at, (at[0] + .5 + .5 * (crown[0] - foot[0]), at[2] + .5 + .5 * (crown[1] - foot[2])), r, lo, hi, two)
    kit.bush((-203, 154, -169), 3, PURPLE)
    for p in parts('fieldsBush0[12]'):
        if p['feet'] < 150:
            kit.bush((round(p['mid'][0]), p['feet'], round(p['mid'][2])), p['wide'], COBALT)
    kit.pot('tall', (-203, FEET, -187), 'dream')
    for p in parts('mesh_labyPottery0[14]B?'):
        kit.pot('low' if '04' in p['mesh'] else 'tall', (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), 'dream')
    for p in parts('rockFieldsGrp0[2-4]_0'):
        if p['mid'][1] < 150:
            kit.boulder('boulder_group' if p['size'][0] > 1.8 else 'pebbles', (round(p['mid'][0]), p['feet'], round(p['mid'][2])))
    kit.vines(lambda p: p['size'][1] < 12 and p['size'][0] < 12)
    for n, p in kit.pieces():
        if n <= 12 and p not in kit.NEAR and G[p] in (PURPLE, VIOLET, COBALT):
            log['loose leaves'] += n
            todo = [p]
            while todo:
                q = todo.pop()
                if G.get(q) in (PURPLE, VIOLET, COBALT):
                    del G[q]
                    todo += [add(q, d) for d in kit.SIX]


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .12 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- the light's way, checks, files ---

def light():
    """the cells the light goes through from the source over three projectors to the receiver"""
    lens = lambda p: np.array(add(p, (0, 1, 0)), float) + .5
    out = []
    stops = (SOURCE, *PROJECTORS, ORB)
    for a, b in zip(stops, stops[1:]):
        d = lens(b) - lens(a)
        turn = np.degrees(np.arctan2(d[2], d[0]))
        assert np.linalg.norm(d) <= 16 and abs((turn + 22.5) % 45 - 22.5) <= 20, ('the light does not take hold', a, b, np.linalg.norm(d), turn)
        for t in np.linspace(0, 1, 400):
            q = tuple(np.floor(lens(a) + t * d).astype(int).tolist())
            if q not in out:
                out.append(q)
    return out


def build():
    random.seed(15)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_switch_hut', lambda x, y, z: x < -184 and z < -140)
    below()
    G.update({p: v for p, v in kit.rocks(NAME).items() if p[2] > -203 or p[0] > -190})
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    walls()
    wings()
    towers()
    rooms()
    kit.hollow()
    G.update(kit.NEAR)
    KEEP.update(light(), [add(p, (0, h, 0)) for p in (SOURCE, ORB, *PROJECTORS) for h in (0, 1)])
    kit.carve([(ORB[0], ORB[2])], (FEET, FEET + 1))
    front()
    way_north()
    window()
    pool()
    opening()
    pipes()
    fittings()
    windows()
    court()
    pergola()
    kit.no_pits(shut=False)
    plants()
    fields()


def check():
    kit.stands()
    for p in light():
        assert p not in G or any(w in G[p] for w in kit.THROUGH), ('in the way of the light', p, G[p])
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1])][:8])
    for name, start, goals in (('from the lawn', (-200, FEET, -176), {'the beam door': (X0, FEET, -200), 'the western lawn': (-222, FEET, -168)}),
                               ('from the basin', (-226, FEET + 3, -229), {'the hall': (-207, FEET, -238), 'the beam door from inside': (X0, FEET, -208), 'the way north': (-205, FEET, -243), 'the first projector': PROJECTORS[0], 'the last projector': PROJECTORS[2],
                                                                           'the receiver': ORB}),
                               ('from the balcony', (-189, BALCONY, -211), {'the pipe': (-201, BALCONY, -211), 'the grate': (-198, 160, -231), 'the end of the pipe': (-224, BALCONY, -231)})):
        seen, lost = kit.reach(start)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
            log[f"{name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY {name} to {what}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    geyser = lambda p: {'kind': 'labyrinth_geyser_small（小噴泉）', 'sr2_node': 'Constructs/labyGeyser', 'at': p, 'block': 'mcslime:labyrinth_geyser_small[cell=4,patina=false]', 'cells': '3×3 一起放：dx、dz 各 -1..1，cell=(dz+1)*3+(dx+1)。', 'target_y': 151,
                        'place_note': '水池裡白石頭上的噴泉。噴多高 SR2 沒有寫在模型裡，先噴到圓洞上緣的高度。'}
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellGardenWing_Entrance',
        'build_note': 'scripts/sr2/dream_garden_entrance_70.py。光束門從裡面開；第一次進去走東南圓塔的陽台（腳高 162）→ 大水管 → 西邊圓水池 → 圓洞 → 大廳，和 SR2 一樣。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'東南': f'開關小屋（第 6 棟）在 7 格外，用飛的。庭院腳高 {FEET}。', '北': f'拱門通到花園翼走廊（第 8 棟）：x -206..-203，腳高 {FEET}，外牆面在 z -244。', '東': f'地上的圓洞往下通到牆外，出口腳高 {DRAIN[1] - 1}，外面是空的，要飛。'},
        'mechs': [
            {'kind': 'plort_door（光束門，labyrinthDoor）', 'sr2_node': 'Constructs/labyrinthDoor_energyBeam_bronze', 'at': (X0, FEET, Z0), 'block': 'mcslime:plort_door[axis=x]', 'width': 5, 'height': 5, 'bronze': True,
             'gate_id': 'labyrinth:dream_garden', 'place_note': '門框 strand_beam_door 已經在 nbt 裡，門的前後兩面都有。'},
            {'kind': 'light_source（光源）', 'sr2_node': 'Constructs/energyBeamEmitter', 'at': SOURCE, 'sr2_centre_mod': [-215.6, 144.3, -227.0], 'block': 'mcslime:light_source[facing=north]'},
            {'kind': 'light_orb（受光球）', 'sr2_node': 'Constructs/energyBeamReceiver', 'at': ORB, 'sr2_centre_mod': [-195.5, 143.7, -206.8], 'block': 'mcslime:light_orb[activated=false]', 'opens': '光束門',
             'solution': {'radiant_projector': [list(p) for p in PROJECTORS], 'note': '大廳裡的方石擋住直線，要用三個投影器繞過去：往北、往東、往南，最後一個自己吸到受光球。整條線離線檢查過是空的。'}},
            geyser(GEYSERS[0]), geyser(GEYSERS[1])],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '石雞窩 nestStony': node('/nestChicken01'), '野生蔬菜 patchCarrot03Onion': node('/Dirt'), 'Gigi 投影 nodeProjector': node('nodeProjector'),
                      '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner'), '飄在庭院西邊空中的五扇窗和銅條': 'SR2 少載了一座塔的牆，只剩窗框，沒有蓋'},
        'decor': {'先用代替品的': '大水管的彎頭和三通（現在是圓的銅接頭）、燈串（現在是一盞一盞的吊燈）、方石上的同心圓花紋、水池裡的海草'}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
