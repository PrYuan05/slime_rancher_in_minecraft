"""Dreamland 9, the dreams of bells and the big pipes' room (SR2 zoneLabyrinthDreamland/cellGardenWing_DreamsOfBells and _BigPipesRoom) at 70%:
three round houses with domes that run into one another, the great bell of Dreamland in the largest, under a shaft the pipes go up in.

The two are one building, for they share the largest house. The hallway (building 8) leads to its door in the east, which an unstable wall
shuts; the smaller houses are reached from outside, over a bridge on round pillars in the north.

What the game puts there is in dream_bells_mechs.json.

Run from the root of the repo: python -I scripts/sr2/dream_bells_70.py
"""
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, LILAC, COBALT, GLASS, FULL, FLAT, add, box, span, disc, far, lay, parts, spot
from pipe_lines import Laid

NAME = 'dream_bells'
CORNER = L + 'sky_round_corner'
BIG, NW, SMALL = (-292.5, -309.0), (-301.5, -340.5), (-276.5, -336.5)      # the middles of the three houses
ROOM, BELL = (-291.5, -307.5), (-292, 144, -308)                 # the bell's room; the bell's own block, the middle of its lowest layer
FEET, CEILING = 143, 153                                         # the bell's room: the floor, the first row of the ceiling
WIDE, SHAFT, LIP = 14.5, 6, 7.2                                  # the room, the shaft over the bell, its lip
DOOR = -307                                                      # the row of cells in the middle of the way in
SMALL_FEET, NW_FEET = 152, 158
AXES = [(BELL[0] + 3 * a, BELL[2] + 3 * b, a, b) for a in (1, -1) for b in (1, -1)]                 # the four pipes in the shaft


# --- the three houses ---

def house(mid, levels):
    """[(row, row, radius, block)] from below; one house never shows inside another"""
    for y0, y1, r, state in levels:
        cells = set(disc(mid, r))
        if state == COPPER:                                      # a hoop stands out one block all the way round
            cells |= {(x + a, z + b) for x, z in cells for a, b in FLAT}
        for x, z in cells:
            for y in span(y0, y1):
                G.setdefault((x, y, z), state)


def dome(mid, r, y0, high):
    for y in span(y0, int(y0 + high)):
        for x, z in disc(mid, r * np.sqrt(max(0, 1 - ((y - y0) / high) ** 2))):
            G.setdefault((x, y, z), SMOOTH)


def houses():
    house(BIG, [(117, 141, 29.8, COURSING), (142, 142, 30.1, COPPER), (143, 147, 30.1, SMOOTH), (148, 155, 29.1, COURSING), (156, 162, 30.1, SMOOTH), (163, 169, 30.1, COURSING),
                (170, 170, 30.1, COPPER), (171, 174, 30.1, SMOOTH)])
    dome(BIG, 28.6, 175, 19.3)
    house(NW, [(92, 141, 15.1, COURSING), (142, 149, 19.6, COURSING), (150, 150, 19.6, COPPER), (151, 177, 19.6, COURSING), (178, 178, 19.6, COPPER), (179, 181, 20, SMOOTH)])
    dome(NW, 18.3, 182, 9.4)
    house(SMALL, [(75, 141, 9.4, COURSING), (142, 142, 13, COPPER), (143, 149, 13, SMOOTH), (150, 150, 13, COPPER), (151, 151, 13, SMOOTH), (152, 157, 12.6, SMOOTH), (158, 158, 13.3, SMOOTH),
                  (159, 164, 12.6, COURSING), (165, 165, 12.6, COPPER), (166, 167, 13, SMOOTH)])
    dome(SMALL, 11.4, 168, 8.6)


def shields():
    """the round discs of stone that stand over the way in; the hallway's round window hangs before them"""
    for (x, y, z) in box((-270, -260), (153, 172), (-319, -293)):
        r = np.hypot(z + .5 + 305.5, y - 160)
        if y >= 160 and (r <= 12.4 and x <= -261 or r <= 9.5) or y < 160 and r <= 7.5:
            G.setdefault((x, y, z), SMOOTH)


# --- the rooms ---

def wedge(x, z):
    """the bell's room is round and narrows towards its door in the east"""
    dx, dz = x + .5 - ROOM[0], abs(z + .5 - ROOM[1])
    if np.hypot(dx, dz) <= WIDE:
        return True
    a, b = 20.5, 6.2                                             # the door's corner, from the middle of the room
    turn = np.arctan2(b, a) + np.arccos(WIDE / np.hypot(a, b))
    return WIDE * np.cos(turn) < dx <= a and dx * np.cos(turn) + dz * np.sin(turn) <= WIDE


def under_arch(d, y, spring, r):
    return abs(d) <= r and (y <= spring or np.hypot(d, y - spring) <= r)


def bell_room():
    plan = [(x, z) for x in span(-307, -271) for z in span(-323, -292) if wedge(x, z)]
    air = {(x, y, z) for x, z in plan for y in span(FEET, CEILING - 1 if far(x, z, ROOM) <= WIDE else CEILING - 3)}
    air |= {(x, y, z) for x, z in disc(ROOM, SHAFT) for y in span(CEILING, 167)}
    return air


def door():
    """the way in from the hallway, and the square bay before it"""
    return {(x, y, z) for x, y, z in box((-271, -259), (FEET, FEET + 7), (DOOR - 4, DOOR + 4)) if under_arch(z - DOOR, y, 146, 3.6)} | set(box((-264, -258), (FEET, FEET + 10), (DOOR - 5, DOOR + 5)))


def nw_room():
    air = {(x, y, z) for x, z in disc(NW, 14.9) if far(x, z, BIG) > 37.3 for y in span(NW_FEET, NW_FEET + 7)}
    for mid in NW_DOORS:                                         # straight through the round wall, though SR2's look 30 degrees to the side
        for x, z in disc(NW, 21):
            if z < -349:
                air |= {(x, y, z) for y in span(NW_FEET, NW_FEET + 7) if under_arch(x - mid, y, NW_FEET + 4, 2.9) or far(x, z, NW) > 17.2 and abs(x - mid) <= 4}
    return air


NW_DOORS, FACE = (-310, -292), (-302, NW_FEET + 3, -355)


def small_room():
    air = set()
    for x, z in disc(SMALL, 14):
        r, t = far(x, z, SMALL), kit.bearing(x, z, SMALL)
        if far(x, z, BIG) <= 30.6 or far(x, z, NW) <= 20.2:
            continue
        if r <= 10.9:
            air |= {(x, y, z) for y in span(SMALL_FEET, SMALL_FEET + 5)}
            continue
        for a in (14, 318, 288, 259):                            # the open arches, each with a low wall
            d = ((t - a + 180) % 360 - 180) * np.pi / 180 * 11.7
            air |= {(x, y, z) for y in span(SMALL_FEET + 1, SMALL_FEET + 5) if under_arch(d, y, SMALL_FEET + 3, 1.9)}
    air |= {(x, y, z) for x, y, z in box((-268, -261), (SMALL_FEET, SMALL_FEET + 5), (-342, -338)) if under_arch(z + 340, y, SMALL_FEET + 3, 1.9)}        # the way out onto the bridge
    return air


def rooms():
    bell, way, nw, small = bell_room(), door(), nw_room(), small_room()
    air = bell | way | nw | small
    for p in air:
        G.pop(p, None)
    for x, y, z in air:                                          # smooth stone round the rooms, two rows of copper in the north-western one
        for d in kit.SIX:
            q = add((x, y, z), d)
            if q not in air and G.get(q) in FULL:
                inner = (x, y, z) in nw and far(x, z, NW) <= 15 and not d[1] and y in (NW_FEET, NW_FEET + 7)
                G[q] = COPPER if inner else SMOOTH
    return bell, way, nw, small


def floor_and_ceiling():
    """the round patterns: copper in the floor round the bell and at the foot of the wall, a ring in the ceiling, the lip of the shaft"""
    for x, z in disc(ROOM, WIDE):
        r = far(x, z, ROOM)
        if 4.6 < r <= 5.6 or 2 < r <= 2.9 or r > WIDE - 1:
            G[x, FEET - 1, z] = COPPER
        if 8.9 < r <= 10:
            G[x, CEILING, z] = COPPER
        if SHAFT < r <= LIP:
            G[x, CEILING - 1, z], G[x, CEILING - 2, z] = SMOOTH, COPPER
    for y in (CEILING + 1, 161):                                 # two wheels of copper across the shaft, the pipes go up between their spokes
        for x, z in disc(ROOM, SHAFT):
            if 1.6 < far(x, z, ROOM) <= 2.4 or x == BELL[0] or z == BELL[2]:
                G[x, y, z] = COPPER
    for y, r0, r in ((CEILING + 2, 1.6, 2.4), (CEILING + 3, 1.6, 2.4), (CEILING + 4, 0, 2.1)):          # the little glass dome over the bell
        lay([c for c in disc(ROOM, r) if far(*c, ROOM) > r0], (y,), GLASS)
    for y in (162, CEILING + 5, BELL[1] + 7):                    # it hangs from the roof of the shaft, through both wheels
        kit.strand(BELL[0], y, BELL[2], 'copper_chain', [])
    G[BELL[0], BELL[1] + 6, BELL[2]] = COPPER + '_slab[type=top,waterlogged=false]'                  # what the bell's seat hangs on
    KEEP.update(box((BELL[0] - 1, BELL[0] + 1), (BELL[1], BELL[1] + 6), (BELL[2] - 1, BELL[2] + 1)))


def pipes():
    """SR2's four large pipes: up out of the floor, level towards the bell, up the shaft"""
    s = Laid()
    way = {(0, 1): '+x', (0, -1): '-x', (1, 1): '+z', (1, -1): '-z'}
    for x, z, a, b in AXES:
        dx = 7 if a > 0 else 5
        fx, fz = x + a * dx, z + b * 5
        s.seat((fx, FEET, fz), '+y')
        s.straight((fx, FEET + 1, fz), (fx, FEET + 3, fz), rings=(FEET + 3,))
        s.piece('elbow', (fx, FEET + 4, fz), '+y', way[0, -a])
        if dx == 7:
            s.straight((fx - 3 * a, FEET + 6, fz), (fx - 4 * a, FEET + 6, fz), rings=(fx - 4 * a,))
        s.piece('elbow', (x + 2 * a, FEET + 6, fz), way[0, -a], way[1, -b])
        s.piece('elbow', (x, FEET + 6, z + 2 * b), way[1, -b], '+y')
        s.straight((x, CEILING - 1, z), (x, 166, z), rings=(CEILING + 2, 163))
        s.seat((x, 167, z), '-y')
    for at, out in (((-286, 151, -294), '-z'), ((-303, 151, -302), '+x'), ((-296, 151, -320), '+z')):        # where SR2's smaller pipes come out of the wall: a mouth with a grate
        d = {'x': (1 if out == '+x' else -1, 0, 0), 'z': (0, 0, 1 if out == '+z' else -1)}[out[1]]
        x, y, z = at
        while (x, y, z) not in G:                                # back to the wall
            x, z = x - d[0], z - d[2]
        o = add((x, y, z), d)
        for i, h in ((i, h) for i in (-1, 0, 1) for h in (-1, 0, 1)):       # a flat piece of wall behind it
            q = add((x, y, z), (abs(d[2]) * i, h, abs(d[0]) * i))
            G.setdefault(q, SMOOTH)
            for n in (1, 2):
                G.pop(add(q, (n * d[0], 0, n * d[2])), None)
        s.piece('round_grate', o, out)
    bad = [p for p in s if p in G]
    assert not bad, ('pipes in something', len(bad), [(p, G[p]) for p in bad[:6]])
    for o, d in s.joints:
        assert G.get(add(o, tuple(-v for v in d))) in FULL, ('a pipe ends on nothing', o, d)
    G.update(s)
    log['pipe cells'] += len(s)


def ruins():
    """four arches round the bell with low walls between; the eastern one is broken, its other half lies on the floor"""
    x0, _, z0 = BELL
    for axis, at, d in (('x', z0 + 8, -1), ('x', z0 - 8, 1), ('z', x0 - 7, 1), ('z', x0 + 8, -1)):
        mid = (x0 if axis == 'x' else z0)
        for a in span(-3, 3):
            for y in span(FEET, FEET + 5):
                r = np.hypot(a, max(0, y - FEET - 2))
                if 2 < r <= 3.4 and (at != x0 + 8 or a < 0):
                    G[(mid + a, y, at) if axis == 'x' else (at, y, mid + a)] = SMOOTH
        for a in (-3, 3) if at != x0 + 8 else (-3,):
            foot = (mid + a, at + d) if axis == 'x' else (at + d, mid + a)
            for h in range(3):
                G[foot[0], FEET + h, foot[1]] = f"{L}niche_lamp[part={h},rotation={ {('x', -1): 8, ('x', 1): 0, ('z', 1): 12, ('z', -1): 4}[axis, d]}]"
            log['standing lamps'] += 1
    for x, z in disc((x0 + .5, z0 + .5), 8.2):
        t = kit.bearing(x, z, (x0 + .5, z0 + .5)) % 90
        if far(x, z, (x0 + .5, z0 + .5)) > 7 and 29 < t < 61 and (x, FEET, z) not in G:
            G[x, FEET, z] = SMOOTH
            G[x, FEET + 1, z] = SMOOTH + '_slab[type=bottom,waterlogged=false]'
    for x, z in disc((-278.5, -300.5), 4.3):                      # the fallen half
        t = kit.bearing(x, z, (-278.5, -300.5))
        if far(x, z, (-278.5, -300.5)) > 3 and 185 < t < 280 and (x, FEET, z) not in G:
            G[x, FEET, z] = SMOOTH


def post(c, foot, top):
    """a slim pillar that may stand half in a wall"""
    wall = {p: G[p] for p in box((c[0] - 3, c[0] + 3), (foot, top), (c[1] - 3, c[1] + 3)) if p in G}
    kit.post(c, foot, top)
    G.update(wall)


def pillars():
    for p in parts('labyrinthPillar02', lambda p: p['lo'][1] < 146):
        post((round(p['mid'][0]), round(p['mid'][2])), FEET, CEILING - 3)
    for c in ((-315, -339), (-306, -344), (-298, -346), (-288, -346)):
        post(c, NW_FEET, NW_FEET + 7)
    for c in ((-313, -355), (-307, -358), (-295, -357), (-288, -353)):                               # beside the two ways out
        post(c, NW_FEET, NW_FEET + 7)


# --- outside ---

def entrance():
    for y in span(FEET, FEET + 8):                               # the frame of the door stands out into the bay
        for a in span(-5, 5):
            r = np.hypot(a, max(0, y - 146))
            if 3.6 < r <= 4.9 and (-264, y, DOOR + a) not in G:
                G[-264, y, DOOR + a] = SMOOTH
    x, z = -263, -299                                            # the lamp beside it
    for h in range(3):
        if (x, FEET + h, z) not in G:
            G[x, FEET + h, z] = f'{L}niche_lamp[part={h},rotation=12]'


def windows():
    for mid, r, towards, y in ((BIG, 30.1, (34, 46, 58, 70, 82, 331, 343), 165), (NW, 19.6, (227, 250, 273, 296, 320, 343), 172), (SMALL, 12.6, (4, 28, 262, 288, 313, 339), 160)):
        kit.slits(mid, r, [(mid[0] + np.cos(np.radians(t)), mid[1] + np.sin(np.radians(t))) for t in towards], y, 4, COPPER)


def bent_pipes():
    """the two that come out of the houses and turn down into the open"""
    kit.pipe('x', span(-265, -262), (145, -334), rings=(-263, -262))
    kit.joint(-258, 145, -334)
    kit.pipe('y', span(138, 141), (-258, -334), rings=(138,))
    kit.pipe('z', span(-281, -278), (-285, 145), rings=(-279, -278))
    kit.joint(-285, 145, -274)
    kit.pipe('y', span(138, 141), (-285, -274), rings=(138,))
    for p in box((-262, -258), (144, 146), (-335, -333)) + box((-286, -284), (144, 146), (-278, -274)) + box((-259, -257), (141, 143), (-335, -333)) + box((-286, -284), (141, 143), (-275, -273)):
        G.pop(p, None)


def stand(mid, r, foot, feet):
    """labyPlatform_01 on a pillar: a round floor in a copper rim, two rings lower down"""
    for y0, y1, w, state in ((foot, feet - 7, r - 1, COURSING), (feet - 6, feet - 4, r - .5, SMOOTH), (feet - 3, feet - 3, r - .2, COPPER), (feet - 2, feet - 2, r - .6, SMOOTH), (feet - 1, feet - 1, r + .3, COPPER)):
        for y in span(y0, y1):
            cells = {(x, y, z): G[x, y, z] for x, z in disc(mid, w) if (x, y, z) in G}
            kit.rounded(disc(mid, w), y, state, COPPER + '_round_corner' if state == COPPER else CORNER)
            G.update(cells)
    lay([c for c in disc(mid, r - .9)], (feet - 1,), SMOOTH)
    log['round platforms'] += 1


def path():
    """the bridge out of the small house and the round pillars one climbs to the north-western one by"""
    stand((-254.5, -342.5), 3.4, 94, SMALL_FEET)
    stand((-271.5, -356.5), 4.2, 95, SMALL_FEET)
    stand((-275.5, -358.5), 4.2, 96, SMALL_FEET + 2)
    stand((-290.5, -356.5), 4.2, 100, NW_FEET)
    for x, z in [(x, z) for x in span(-264, -257) for z in span(-341, -339)]:                        # straight out of the door
        for y, state in ((SMALL_FEET - 2, SMOOTH), (SMALL_FEET - 1, SMOOTH)):
            G.setdefault((x, y, z), state)
    mid = (-273.5, -338.5)
    for x, z in disc(mid, 21.6):                                                                      # and on in a quarter of a circle
        t = kit.bearing(x, z, mid)
        if far(x, z, mid) > 17.3 and 277 < t < 347:
            end = min(t - 277, 347 - t) * np.pi / 180 * 19.5
            for y in span(SMALL_FEET - (4 if end < 2.6 else 3 if end < 5 else 2), SMALL_FEET - 1):
                G.setdefault((x, y, z), SMOOTH)
    for x, y, half in ((-268, SMALL_FEET, 1), (-269, SMALL_FEET, 0), (-270, SMALL_FEET + 1, 1), (-271, SMALL_FEET + 1, 0)):      # three steps from one round floor to the next
        for z in span(-359, -357):
            for h in span(SMALL_FEET, y):
                G.setdefault((x, h, z), SMOOTH + '_slab[type=bottom,waterlogged=false]' if half and h == y else SMOOTH)
            KEEP.update((x, h, z) for h in span(y, y + 3))


# --- what grows ---

def statue():
    """the stone face in the wall between the two ways out, half sunk into it (ruinSlimeStatue01)"""
    x, y, z = FACE
    assert all((x + a, y + b, z - 1) in G and (x + a, y + b, z) not in G for a in (-1, 0, 1) for b in (-1, 0, 1)), 'no wall for the face'
    G[FACE] = 'mcslime:ruin_slime_statue_laughing[pose=wall,rotation=0]{id:mcslime:ruin_slime_statue,Scale:3.6,Tilt:-25}'
    KEEP.update(box((x - 2, x + 2), (y - 2, y + 2), (z, z + 1)))


def lamps():
    for x, z in ((-310, -343), (-302, -346), (-294, -347)):       # before the round wall, they look north
        for h in range(3):
            assert (x, NW_FEET + h, z) not in G, (x, h, z, G[x, NW_FEET + h, z])
            G[x, NW_FEET + h, z] = f'{L}niche_lamp[part={h},rotation=8]'
        log['standing lamps'] += 1


def plants():
    bare = lambda c: G.get((c[0], FEET - 1, c[1])) == SMOOTH and (c[0], FEET, c[1]) not in G
    for mid in ((-291.5, -294.5), (-302.5, -301.5), (-291.5, -319.5)):                                # the drifts of sand at the wall
        lay([c for c in disc(mid, 3.4) if bare(c)], (FEET - 1,), LILAC)
    for p in parts('mesh_labyPottery0[124]B?'):
        kit.pot({'1': 'low', '2': 'round', '4': 'tall'}[re.search(r'0(\d)', p['mesh'])[1]], (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), 'dream')
    for p in parts('fieldsBush0[12].*'):
        kit.bush((int(np.floor(p['mid'][0])), min((FEET, SMALL_FEET, NW_FEET), key=lambda y: abs(y - p['lo'][1])), int(np.floor(p['mid'][2]))), p['wide'], COBALT)
    kit.vines(lambda p: True)
    for p in parts('rockFields0[5-9].*'):
        if p['size'][1] < 5.5 or p['mid'][1] > 143.5:
            kit.boulder('boulder' if p['size'][1] > 4 else 'boulder_group', (int(np.floor(p['mid'][0])), FEET, int(np.floor(p['mid'][2]))))
    for p in parts('rockFieldsGrp0[1-4].*'):
        kit.boulder('pebbles', (int(np.floor(p['mid'][0])), round(p['mid'][1]), int(np.floor(p['mid'][2]))))
    for x, z in ((-293, -294), (-289, -295), (-302, -300), (-293, -320), (-290, -319)):
        at = spot((x, FEET, z), r=1)
        if at and G.get(add(at, (0, -1, 0))) == LILAC:
            G[at] = 'mcslime:dream_tuft'


def hangings():
    for ceiling in (CEILING - 2, CEILING, NW_FEET + 8):
        over = lambda p: next((h for h in span(int(p['mid'][1]) + 1, int(p['mid'][1]) + 14) if G.get((int(np.floor(p['mid'][0])), h, int(np.floor(p['mid'][2])))) in FULL), None) == ceiling
        kit.hangings(over, ceiling)


WALL = [(x, y, z) for x in (-267, -266) for y in span(FEET, FEET + 6) for z in span(DOOR - 3, DOOR + 3) if under_arch(z - DOOR, y, 146, 3.6)]


def build():
    random.seed(17)
    kit.EVERY[0] = True
    kit.PARTS[:] = [p for n in ('dream_bells', 'dream_big_pipes') for p in json.load(open(f'{kit.HERE}/{n}_parts.json', encoding='utf-8'))]
    kit.beside('dream_garden_hall', lambda x, y, z: x < -240)
    for p in kit.NEAR:
        del G[p]
    houses()
    shields()
    rooms()
    floor_and_ceiling()
    kit.hollow()
    G.update(kit.NEAR)
    KEEP.update(WALL, box((-275, -262), (FEET, FEET + 5), (DOOR - 3, DOOR + 3)), box((-267, -256), (SMALL_FEET, SMALL_FEET + 3), (-341, -339)))
    KEEP.update(*(box((m - 2, m + 2), (NW_FEET, NW_FEET + 5), (-360, -350)) for m in NW_DOORS))
    entrance()
    pipes()
    ruins()
    pillars()
    windows()
    bent_pipes()
    path()
    statue()
    lamps()
    kit.no_pits(shut=False)
    hangings()
    plants()


def check():
    kit.stands()
    assert not [p for p in WALL if p in G], 'something stands in the unstable wall'
    for p in box((BELL[0] - 1, BELL[0] + 1), (BELL[1], BELL[1] + 5), (BELL[2] - 1, BELL[2] + 1)):
        assert p not in G, ('in the way of the bell', p, G[p])
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1])][:8])
    for name, start, goals in (('from the hallway', (-255, FEET, -306), {'the bell': (-287, FEET, -308), 'behind the bell': (-297, FEET, -308), 'the northern wall': (-291, FEET, -319), 'the southern wall': (-291, FEET, -296), 'the western wall': (-303, FEET, -308)}),
                               ('from the bridge', (-260, SMALL_FEET, -340), {'the small house': (-276, SMALL_FEET, -342), 'the first round floor': (-255, SMALL_FEET, -343), 'the second': (-272, SMALL_FEET, -354), 'the third': (-276, SMALL_FEET + 2, -359)}),
                               ('from the highest round floor', (-287, NW_FEET, -357), {'the statue': (-301, NW_FEET, -352), 'the western way out': (-310, NW_FEET, -357)})):
        seen, lost = kit.reach(start)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
            log[f"{name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY {name} to {what}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    x, y, z = BELL
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellGardenWing_DreamsOfBells + cellGardenWing_BigPipesRoom',
        'build_note': 'scripts/sr2/dream_bells_70.py。兩個 cell 共用中間的大圓樓，所以做成一棟。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。',
        'joints': {'東': f'接花園翼走廊（第 8 棟）：腳高 {FEET}，門中間 z {DOOR}，不穩定牆在門裡面 x -267..-266。', '小圓樓外的橋': f'圓台（-254.5, -342.5）腳高 {SMALL_FEET}，小徑 B（第 13 棟）接到這裡，相差 6 格寬、1 格高。',
                   '圓柱路': f'圓台（-275.5, -358.5）腳高 {SMALL_FEET + 2} → 圓台（-290.5, -356.5）腳高 {NW_FEET}：隔 7 格、高 4 格，照 SR2 用噴射背包過去。',
                   '西北圓樓的西出口': f'x -312..-308，腳高 {NW_FEET}，朝北，外面是空的；SR2 由這裡飛去風車田前段（第 15 棟，腳高 171）。'},
        'mechs': [{'kind': '大鐘（discordantBell，夢境是紫色、月亮符號）', 'at': [x, y, z], 'block': 'mcslime:labyrinth_big_bell[color=violet,active=false,facing=east]',
                   'cells': f'3×6×3，x {x - 1}..{x + 1}、y {y}..{y + 5}、z {z - 1}..{z + 1}，at 是最下層正中間；要用 LabyrinthBigBellBlock.cells(at, VIOLET, EAST) 逐格寫，不能只放主方塊。',
                   'sr2_centre_mod': [-291, 147, -307.4], 'note': '鐘頂的圓座接在 y 150 的銅半磚上，半磚用銅鏈吊到豎井頂；半磚和鏈子都已在 nbt 裡。敲響後的進度沿用 harmonizer:violet。'},
                  {'kind': '不穩定牆（Discordant Wall）', 'at': list(min(WALL)), 'block': 'mcslime:unstable_wall', 'cells_mod': [list(p) for p in sorted(WALL)], 'note': '兩層厚，擋在走廊和鐘房中間；要有 Nullifier 才打得開。'}],
        'not_built': {'史萊姆生成點': node('/nodeSlime'), '雞窩 nestChicken_candied': node('nestChicken'), '沙堆 moundSand01b': '用淡紫苔地代替，方塊裡沒有這種淡色的沙', '細水管的彎頭（兩段 U 形管，x -288..-285 的南北兩邊）': '細水管還沒有彎頭，等材質與模型'},
        'decor': {'改過的': ['大鐘旁的四根大管子改成只走橫直向（SR2 是斜著彎過去），位置和高度照 SR2。', '西北圓樓的兩個出口改成朝正北（SR2 斜 30 度），邊才會直。']}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
