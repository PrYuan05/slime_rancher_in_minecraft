"""Dreamland 24, the sky bridges' maze (SR2 zoneLabyrinthDreamland_B/cellSkybridges_TheMaze) at 70%: a square court of purple hedges between two arcades,
on the western edge of the rotunda's terrace. Its eastern wall goes on up in glass and curved copper lines, its northern one is three round panes with white
crags behind; in the south a tall round hall stands against it, a slime on a round pool under a dome of glass, and a Shadow door out of its south-east. West
of the court a small island with a plort collector; five round towers around it all.

Two walls of the Discordance and a stabilizing gate shorten the way through the hedges; one can also walk round them. SR2's Shadow door stands askew by 25
degrees: here it looks due south. SR2's three towers in the north and south-east end in the open: here they go further down.
Feet: 153 everywhere.
Run from the root of the repo, after dream_rotunda_70.py: python -I scripts/sr2/dream_maze_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
import round_pane
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, GLASS, COBALT, PURPLE, VIOLET, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_maze'
PANES = round_pane.Panes(NAME)
CORNER, BAND, SLAB = L + 'sky_round_corner', COPPER + '_round_corner', SMOOTH + '_slab[type=bottom]'
SHOULDER = L + 'sky_arch_corner[turn=%d]'                                              # in an opening along x: 0 west, 4 east; along z: 6 north, 2 south
FEET, HEDGE, EDGE = 153, 159, 162                                                      # the hedges' top rows: in the maze, along its walls
WEST, EAST = (-407, -406, -405), (-368, -369, -370)                                    # the arcades from the outside in
NORTH, SOUTH = -53, -12                                                                # the glass wall, the low wall in the south
GATE = -31                                                                             # the middle row of both gates
BAYS = (-47, -39, -23, -15)                                                            # where the two middle cells of the arcades' arches meet
PILLARS = ((-406, -52), (-406, -10), (-368, -52), (-368, -10))
HEDGES = ((-400, -399, -48, -43), (-395, -394, -45, -37), (-393, -392, -45, -44), (-400, -396, -38, -37), (-400, -399, -36, -18), (-398, -394, -19, -18), (-395, -394, -24, -20),
          (-393, -389, -24, -23), (-390, -383, -26, -25), (-382, -381, -24, -21), (-380, -374, -22, -21), (-376, -375, -20, -16), (-390, -384, -18, -17), (-385, -384, -16, -13),
          (-387, -386, -48, -41), (-390, -388, -42, -41), (-390, -389, -40, -39), (-390, -386, -38, -37), (-387, -386, -36, -36), (-394, -383, -35, -34),
          (-381, -380, -45, -38), (-379, -374, -44, -43), (-376, -375, -42, -37), (-373, -371, -27, -26))
WALLS = ((-382, -30), (-375, -31))                                                     # the two unstable walls: their western cells, the middle row
STABLE = ((-387, -383), (-33, -27))                                                    # room for the small stabilizing gate
HALL, INNER = (-386, 8), 14.4
MOUTH = (-390, -386)                                                                   # the way from the maze into the hall
VAULT, VAULT_Z = (-379, -376), 22                                                      # the Shadow door: 4 x 4
POOL = (-390.5, 16.5)
SLIMES = ((-394, 5), (-383, 5))                                                        # the pillars that stand on stone slimes
TOWERS = (((-364, 9), ((5.9, 130, 192), (6.9, 193, 195, 194, 195), (5.9, 196, 207), (6.9, 208, 220, 211, 212)), 6.9, 221),
          ((-406, -4), ((4.9, 123, 165), (5.9, 166, 181, 167, 168), (6.9, 182, 193, 184, 185)), 6.9, 194),
          ((-409, 9), ((6.9, 130, 178, 150, 151, 154, 155), (7.9, 179, 181, 179)), 7.9, 182),
          ((-379, -63), ((4.9, 146, 180), (5.9, 181, 196, 183), (6.9, 197, 209, 200, 201)), 6.9, 210),
          ((-368, -57), ((4.9, 148, 157), (5.9, 158, 174, 161), (6.9, 175, 199, 177, 178, 199)), 6.9, 200))
DAIS, COLLECTOR = (-420, -31), (-421, FEET + 1, -32)                                   # on the island: the collector's north-western lower cell
CIRCLES = (((-413, -43), (170, 430)), ((-413, -18), (290, 550)))                       # the two rings of old blocks there
SHUT = {}                                                                              # what the game closes: {cell: which}


def leaves(x, y, z):
    """dark below, bright on top, in soft waves"""
    return PURPLE if y > 156.6 + 1.1 * np.sin(x * .55 + z * .35) else VIOLET


def opening(axis, at, wide, ys, corners=True):
    """a doorway: axis: the one its width lies along, at: its rows the other way"""
    for b in at:
        for a in span(*wide):
            for y in span(*ys):
                p = (a, y, b) if axis == 'x' else (b, y, a)
                G.pop(p, None)
                KEEP.add(p)
        for a, turn in zip(wide, (0, 4) if axis == 'x' else (6, 2)):
            p = (a, ys[1], b) if axis == 'x' else (b, ys[1], a)
            if corners and add(p, (0, 1, 0)) in G:
                G[p] = SHOULDER % turn


# --- the court ---

def floor():
    near = kit.NEAR
    for x in span(WEST[0], EAST[0]):
        for z in span(NORTH, SOUTH + 4):
            lay([(x, z)], (FEET - 2, FEET - 1), SMOOTH)
            low = next((y for y in range(FEET - 3, FEET - 14, -1) if (x, y, z) in G or near.get((x, y, z)) in FULL), None)
            if low:
                lay([(x, z)], span(low + 1, FEET - 3), SMOOTH)


def landings():
    """before the two gates half a brass ring on the ground; the eastern one lies on the rotunda's terrace"""
    for x0, way in ((WEST[0], -1), (EAST[0], 1)):
        kit.ring(17, (x0, FEET, GATE), 'up', lambda p: (p[0] - x0) * way > 0)
    for x in span(WEST[0] - 9, WEST[0] - 1):
        lay([(x, z) for z in span(GATE - 1, GATE + 1)], (FEET - 1,), SMOOTH)


def hedges():
    for x0, x1, z0, z1 in HEDGES + ((-404, -371, NORTH + 1, NORTH + 4),):
        for x, y, z in box((x0, x1), (FEET, HEDGE + (z1 == NORTH + 4)), (z0, z1)):
            G[x, y, z] = leaves(x, y, z)
    for x in span(-404, -371):                                   # along the south, behind a low wall
        lay([(x, SOUTH)], (FEET, FEET + 1), SMOOTH)
        G[x, FEET + 2, SOUTH] = SLAB
        for y in span(FEET, EDGE):
            for z in span(SOUTH + 1, SOUTH + 3):
                G[x, y, z] = leaves(x, y - 3, z)


def arcade(side):
    out, mid, inn = side
    way = 'west' if out < inn else 'east'
    holes = []
    for z in span(NORTH + 1, SOUTH + 1):
        a, c = min((abs(z + .5 - c), c) for c in BAYS)
        for y in span(FEET, EDGE + 1):
            open_ = a < 3 and (y in span(FEET + 3, EDGE - 1) or y == EDGE and a < 2 or y == FEET + 1 and a == 1.5)
            for x in side:
                G[x, y, z] = SMOOTH
                if open_:
                    if x == mid:
                        G[x, y, z] = leaves(x, y - 2, z)
                    else:
                        del G[x, y, z]
                        holes.append((x, y, z))
        for x in side:
            G[x, EDGE + 2, z] = COPPER
    kit.soffit(holes)
    for z in (GATE - 4, GATE + 4):
        kit.column((out, z), FEET, EDGE + 1)
    opening('z', side, (GATE - 2, GATE + 2), (FEET, FEET + 4))
    step = -1 if way == 'west' else 1
    kit.ring(7, (out + step, FEET + 2, GATE), way, lambda p: p[1] > FEET + 1, FULL | {SHOULDER % 6, SHOULDER % 2})
    kit.ring(7, (inn - step, FEET + 2, GATE), 'east' if way == 'west' else 'west', lambda p: p[1] > FEET + 1, FULL | {SHOULDER % 6, SHOULDER % 2})


def panes():
    """the northern wall: three round panes over the hedge, the outer ones half hidden behind the pillars"""
    rounds = ((-387.5, 161.5), (-404.5, 162.5), (-370.5, 162.5))
    edge = 8.5 - kit.RING_WIDTH[17] / 32
    what = lambda a, y: GLASS if any(np.hypot(a - c, y - h) < edge for c, h in rounds) else SMOOTH if y < 163 else ''      # stone where two of them touch; over that one looks out between them
    for x in span(-404, -371):
        lay([(x, NORTH)], span(FEET, 160), SMOOTH)
        for y in span(161, 171):
            if what(x + .5, y + .5):
                G[x, y, NORTH] = what(x + .5, y + .5)
    PANES.cut(G, 'z', NORTH, [round_pane.ring(17, c, -5, 185, free=True) for c in rounds], what, keep=lambda x, y: y > 160 and -405 < x < -370)
    for a, b in rounds:
        for z, way in ((NORTH + 1, 'south'), (NORTH - 1, 'north')):
            for d in (17, 11) if a == -387.5 else (17,):
                kit.ring(d, (int(a - .5), int(b - .5), z), way, lambda p: p[1] > 160 and -405 < p[0] < -370, FULL | {GLASS, None, *PANES.marks()})


def curtain(a, y):
    """the eastern wall over the arcade at a point, z and height: what SR2 has there, its middles and radii measured from its model. '' for nothing"""
    r = lambda c, h: np.hypot(a - c, y - h)
    if y < 172:
        if a > -8:
            return GLASS if a < -3 else ''
        if (r(-48.5, 164) if a > -48.5 else y - 164) < 3.5:      # the quarter round in the north: lines one within the other
            return GLASS
        if (r(-47.5, 164.5) if a > -47.5 else y - 164.5) < MID[13]:
            return SMOOTH
        if a > -35 and a < -25 and 167 <= y < 168:
            return COPPER                                        # the wave in the middle, level: its two bent ends do not lie at one height
        if a < -35.5 and (r(-48, 164.5) if a > -48 else y - 164.5) < 8.9 and r(-35.5, 162.5) > MID[11]:
            return GLASS
        if y >= 168 and -35 < a < -24.5 and (r(-29.7, 174.7) > 5.95 if a > -29.7 else y < 168.75) or a >= -24.5 and r(-24.5, 173.5) < MID[13] and r(-29.7, 174.7) > 5.95:
            return GLASS
        return GLASS if (r(-19.06, 171.5) < 7.41 if y < 171.5 else -20 < a < -11.65) and r(-24.8, 173) > 8.87 else SMOOTH      # a slanting pane
    if y < 178:
        return SMOOTH
    d = lambda w: r(-37.5, 181.5) - w if a > -37.5 and y > 181.5 else max(a + 37.5, y - 181.5) - w                          # the northern pane in its double frame
    if d(MID[17]) < 0:
        return GLASS if d(MID[11]) < 0 else SMOOTH
    if (r(-10.5, 175.5) if a < -10.5 else y - 175.5) < MID[17]:
        return SMOOTH                                            # the low shoulder in the south
    if a > -4 and r(4.5, 184.5) < MID[17]:                       # and the quarter round against the hall
        return SMOOTH
    return GLASS if (r(-23.5, 184.5) if a < -23.5 else y - 184.5) < MID[17] else ''                                          # the great pane, free on its northern and upper side


MID = {d: d / 2 - kit.RING_WIDTH[d] / 32 for d in (11, 13, 17)}  # cells from a ring's middle to the middle of its band: there the wall is cut
ARCS = (((13, (-47.5, 164.5), -4, 90), (11, (-35.5, 162.5), 90, 163), (13, (-24.5, 173.5), 270, 346)),                      # brass rings under the beam and
        ((17, (-37.5, 181.5), 0, 90), (11, (-37.5, 181.5), 0, 90), (17, (-23.5, 184.5), 90, 165), (17, (-10.5, 175.5), 90, 162),    # over it: width, middle, bearings
         (17, (4.5, 184.5), 100, 180), (13, (4.5, 184.5), 100, 180)))
BARS = (((13, 'top', (-57, -49), (170, 170)),),                  # and what is straight between them
        ((17, 'top', (-57, -39), (189, 189)), (11, 'top', (-57, -39), (186, 186)), (17, 'right', (-30, -30), (178, 180)), (11, 'right', (-33, -33), (178, 180)),
         (17, 'top', (-23, 2), (192, 192)), (17, 'top', (-10, -5), (183, 183))))
E_, L_ = round_pane.edge, round_pane.line
EDGES = [round_pane.ring(*arc, free=arc[1] == (-23.5, 184.5)) for arcs in ARCS for arc in arcs if arc[:2] != (13, (4.5, 184.5))] + [
    L_('h', 171, -57, -47.5, ring=13), E_(3.5, (-48.5, 164), 0, 90), E_(8.9, (-48, 164.5), 11, 57.4), L_('h', 168.75, -35, -29.7), L_('y', -35, 168, 168.75), E_(5.95, (-29.7, 174.7), 270, 333),
    E_(8.87, (-24.8, 173), 281, 353.6), E_(7.41, (-19.06, 171.5), 284, 360), L_('y', -11.65, 171.5, 172),
    L_('h', 190, -57, -37.5, ring=17, free=True), L_('h', 187, -57, -37.5, ring=11), L_('y', -32, 178, 181.5, ring=11), L_('y', -29, 178, 181.5, ring=17),
    L_('h', 193, -23.5, 3, ring=17, free=True), L_('h', 184, -10.5, -4, ring=17)]


def east_wall():
    x = EAST[1]
    for z in span(-57, 2):
        for y in span(EDGE + 3, 193):
            state = curtain(z + .5, y + .5)
            if state:
                G[x, y, z] = state
    PANES.cut(G, 'x', x, EDGES, curtain, keep=lambda z, y: -57 <= z <= 2 and y >= EDGE + 3)
    for arcs, bars in zip(ARCS, BARS):
        for at, way, side in ((x + 1, 'east', '+'), (x - 1, 'west', '-')):
            kit.bows('x', at, way, arcs, bars)
            PANES.mend(G, 'x', x, side, arcs)
    for z in span(-57, 2):
        lay([(x + d, z) for d in (1, 2, 3)], span(172, 177), SMOOTH)                    # the beam on the pillars
        lay([(x + d, z) for d in (1, 2, 3)], (178,), COPPER)


def pillars():
    for c in PILLARS:
        for y in span(FEET - 2, 175):
            r = 3.9 if y < FEET + 1 or y > 172 else 2.95 if y < FEET + 3 or y == 172 else 2.3
            kit.rounded(disc(c, r), y, SMOOTH, CORNER)
        log['round pillars'] += 1


def unstable():
    for k, (x0, mid) in enumerate(WALLS):
        for x in (x0, x0 + 1):
            for z in span(mid - 3, mid + 3):
                lay([(x, z)], span(FEET, FEET + 7), SMOOTH)
        opening('z', (x0, x0 + 1), (mid - 2, mid + 2), (FEET, FEET + 5))
        for c in (mid - 4, mid + 5):
            for y in span(FEET, FEET + 8):
                kit.rounded(disc((x0 + 1, c), 2.2 if y == FEET + 8 else 1), y, SMOOTH, CORNER)
            log['round pillars'] += 1
        for z in span(mid - 2, mid + 2):
            for y in span(FEET, FEET + 5):
                if (x0 + 1, y, z) not in G:
                    SHUT[x0 + 1, y, z] = f'wall {k + 1}'
    for p in box(STABLE[0], (FEET, FEET + 3), STABLE[1]):
        G.pop(p, None)
        KEEP.add(p)
        SHUT[p] = 'gate'


# --- the hall ---

def hall():
    kit.body(HALL, ((18.9, 138, 152), (17.9, 153, 163), (18.9, 164, 165, 164, 165), (17.9, 166, 171), (18.9, 172, 177), (17.9, 178, 184), (18.9, 185, 193), (19.9, 194, 195)))
    kit.rounded(disc(HALL, 18.9), 196, COPPER, BAND)
    for y in span(FEET, 196):
        bare = INNER - (y in span(172, 177) or y in span(185, 193))
        for x, z in disc(HALL, 17.5):
            r = far(x, z, HALL)
            if r <= bare:
                G.pop((x, y, z), None)
            elif r <= INNER + 1.2:
                G[x, y, z] = SMOOTH
    lay(disc(HALL, INNER + 1), (FEET - 1,), SMOOTH)
    kit.dome(HALL, 17.9, 197, 11.2, GLASS, shell=1.2, ribs=COPPER)
    for x, z in disc(HALL, 6.9):
        if far(x, z, HALL) > 5.9:
            G[x, 207, z] = COPPER
    kit.dome(HALL, 5.9, 208, 3.6, GLASS, shell=1.2)


def mouth():
    for x, y, z in box((MOUTH[0] - 2, MOUTH[1] + 2), (FEET, 163), (SOUTH, SOUTH + 7)):
        if far(x, z, HALL) > INNER:
            G[x, y, z] = SMOOTH
    opening('x', span(SOUTH - 1, SOUTH + 8), MOUTH, (FEET, FEET + 5))


def vault():
    """the Shadow door, straight to the south, in a porch between two great blocks"""
    x0, x1 = VAULT
    for q in box((x0 - 4, x1 + 4), (FEET - 2, 161), (20, 26)):
        if far(q[0], q[2], HALL) > INNER:
            G[q] = SMOOTH
    lay([(x, z) for x in span(x0 - 4, x1 + 4) for z in (27, 28)], (FEET - 2, FEET - 1), SMOOTH)
    for bx, bz in (((-392, -385), (22, 28)), ((-373, -366), (10, 17))):
        for x, y, z in box(bx, (FEET, 165), bz):
            if far(x, z, HALL) > INNER + 1.2:
                G[x, y, z] = COURSING if y == 159 else SMOOTH
    opening('x', span(17, 20), (x0 - 1, x1 + 1), (FEET, FEET + 5))
    opening('x', span(24, 28), (x0 - 1, x1 + 1), (FEET, FEET + 5))
    opening('x', span(21, 23), (x0, x1), (FEET, FEET + 3))
    for x in span(x0, x1):
        for y in span(FEET, FEET + 3):
            if (x, y, VAULT_Z) not in G:
                SHUT[x, y, VAULT_Z] = 'Shadow door'


def inside():
    for x, z in SLIMES:
        c = (x + .5, z + .5)
        for y in (*span(FEET, FEET + 2), *span(FEET + 6, FEET + 7)):
            kit.rounded(disc(c, 2.6 if y != FEET + 2 else 2.3), y, SMOOTH, CORNER)
    kit.arch(-388, span(4, 6), 161, 4, 7.1, SMOOTH, 'x')
    r = lambda x, z: far(x, z, POOL)
    room = [c for c in disc(POOL, 4.6) if far(*c, HALL) <= INNER]
    rim = [c for c in room if r(*c) > 3.6]
    kit.rounded(room, FEET, SMOOTH, CORNER)
    lay([c for c in room if r(*c) <= 3.6], (FEET,), 'minecraft:water')
    KEEP.update((x, FEET + 1, z) for x, z in rim)
    for x, z in disc(HALL, INNER):                               # the low hedges along its wall
        b = bearing(x, z, HALL)
        if far(x, z, HALL) > 12.2 and (195 < b < 243 or 297 < b < 345):
            for y in span(FEET, FEET + 2):
                G.setdefault((x, y, z), leaves(x, y + 1.6, z))


def towers():
    for c, rows, r, top in TOWERS:
        kit.body(c, rows)
        kit.dome(c, r, top, 6.2, shell=2.5)
        log['towers'] += 1


# --- the island in the west ---

def island():
    for x, z in disc((DAIS[0] + .5, DAIS[1] + .5), 3.6):
        for y in range(FEET - 1, FEET - 6, -1):
            G.setdefault((x, y, z), ROCK)
    kit.platform(DAIS, 3.6, FEET + 1, SMOOTH)
    KEEP.update(box((COLLECTOR[0] - 1, COLLECTOR[0] + 3), (COLLECTOR[1], COLLECTOR[1] + 3), (COLLECTOR[2] - 1, COLLECTOR[2] + 3)))
    for c, turns in CIRCLES:
        kit.rim(c, 3.9, FEET, turns, more=(((turns[0] + 60) % 360, 14, 5), ((turns[0] + 190) % 360, 18, 4)))
    for x, top in zip(range(-419, -411), (156, 156, 155, 156, 155, 154, 154, 153)):                                        # what is left of a wall
        lay([(x, -36)], span(FEET, top), SMOOTH)
    log['old walls'] += 1


# --- slimes, lamps, plants ---

def slimes():
    own = {'ruinSlimeStatue01': (-391, FEET - 1, 16), 'ruinSlimeStatue03': (SLIMES[0][0], FEET + 3, SLIMES[0][1]), 'ruinSlimeStatue02': (SLIMES[1][0], FEET + 3, SLIMES[1][1])}
    kit.slimes(lambda p: own[p['mesh'][:17]])


def fittings():
    for (x, y, z), turn in (((-416, FEET, -27), 8),):
        at = spot((x, y, z), lambda q: kit.ground(q) and all(add(q, (0, h, 0)) not in G for h in (1, 2)), r=3)
        if at:
            for h in range(3):
                G[at[0], at[1] + h, at[2]] = f'{L}niche_lamp[part={h},rotation={turn}]'
        log['slim lamps' if at else 'no place for a slim lamp'] += 1
    kit.staffs()


def plants():
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    trunks = parts('labyTree01[ab]_LOD00')
    for p in parts('labyTree01b?_leaves.*'):
        kit.grow(p, trunks)
    for p in parts('FieldsTree0[123].*'):
        kit.cypress(at(p), int(p['size'][1]), p['wide'], COBALT, sharp=p['size'][1] > 9)
    for p in parts('fieldsBush0[12].*'):
        kit.bush(at(p), min(2.4, p['wide']), COBALT)
    for p in parts('rockFields0[1-9].*', lambda p: 1.5 < p['wide'] < 5 and p['mid'][0] < -407):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8 and p['mid'][0] < -407):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    for p in parts('mesh_labyPottery0[1-4].*'):
        kit.pot({'1': 'round', '2': 'tall', '3': 'low', '4': 'round'}[p['mesh'][17]], at(p), ('blue', 'pink')[int(p['mesh'][17]) % 2])
    feet = lambda x, y, z: y < FEET + 4 and any(far(x - .5, z - .5, (a + .5, b + .5)) < 5 for a, b in SLIMES)
    path = lambda x, y, z: y < FEET + 6 and -384 < x < -371 and -38 < z < -24                                                 # before the unstable walls only thin ones
    kit.vines(lambda p: p['size'][1] > 1.2 and not feet(*p['mid']) and not ('Thin' not in p['mesh'] and path(*p['mid'])))
    for p in [p for p, v in G.items() if 'leaves' in v and p not in kit.NEAR and p not in kit.CROWNED and not any(add(p, d) in G for d in kit.SIX)]:
        del G[p]
        log['lone leaves taken away'] += 1


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .08 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def lone():
    """what sticks out by itself; what a pane of glass holds does not"""
    return [p for p in kit.bumps() if not any(G.get(add(p, d)) == GLASS for d in kit.SIX)]


def build():
    random.seed(24)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_rotunda', lambda x, y, z: x < -350 and z > -80)
    for p in kit.NEAR:
        del G[p]
    of = lambda *names: [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(names)]
    hills = set(of('areaFieldsHill'))
    court = lambda x, y, z: WEST[0] <= x <= EAST[0] and NORTH - 1 <= z <= SOUTH + 4 and y >= FEET - 2
    G.update({p: v for p, v in kit.rocks(NAME, of('laby', 'ruin', 'Design', 'area', 'deco')).items() if not court(*p)})
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    floor()
    for (x, y, z), v in sorted(kit.rocks(NAME, [i for i in range(len(kit.PARTS)) if i not in hills]).items()):              # the crags between the maze and the hall, down to the floor
        if far(x, z, HALL) > 17.9 and z > SOUTH + 3:
            G[x, y, z] = v
            for h in range(y - 1, FEET - 2, -1):
                G.setdefault((x, h, z), ROCK)
    hall()
    towers()
    hedges()
    for q in [q for q in G if 'leaves' in G[q] and far(q[0], q[2], HALL) < 17.9]:
        del G[q]
    hall_wall = {q for q in box((-406, -366), (FEET, 163), (-10, 26)) if INNER < far(q[0], q[2], HALL) <= 17.9 and q not in G}
    for q in hall_wall:
        G[q] = SMOOTH
    panes()
    for side in (WEST, EAST):
        arcade(side)
    east_wall()
    pillars()
    unstable()
    mouth()
    vault()
    inside()
    kit.hollow()
    paved = {p: G[p] for p in kit.NEAR if G.get(p) == SMOOTH and p[1] == FEET - 1}
    G.update(kit.NEAR)
    G.update(paved)                                              # the court's floor is one piece, over the terrace's edge too
    landings()
    island()
    slimes()
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in lone() if p not in kit.NEAR]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)
    kit.no_pits(shut=False)
    kit.ring(9, (int(np.floor(POOL[0])), FEET + 1, int(np.floor(POOL[1]))), 'up', on=FULL | {'minecraft:water'} | {f'{CORNER}[facing={w}]' for w in ('north', 'east', 'south', 'west')})
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    goals = {'the corridor behind the eastern gate': (-372, FEET, -31), 'the space between the unstable walls': (-378, FEET, -31), 'the western gate': (-410, FEET, -31), "the island's collector": (-417, FEET, -31),
             'the tree in the middle': (-392, FEET, -31), 'the hall': (-388, FEET, 0), 'the Shadow door': (-378, FEET, 19), 'behind the Shadow door': (-378, FEET, 26)}
    for shut in (True, False):
        if shut:
            assert not [p for p in SHUT if p in G], [(p, G[p]) for p in SHUT if p in G][:5]
            G.update({p: SMOOTH for p in SHUT})
        seen, lost = kit.reach((-360, FEET, -31))
        for p in SHUT if shut else ():
            del G[p]
        name = 'with everything shut' if shut else 'with everything open'
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
            log[f"{name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY {name} to {what}'] += 1
    wet = {p for p, v in G.items() if v.startswith('minecraft:water')}
    print('water that runs out', [p for p in wet if any(add(p, d) not in G for d in kit.SIX if d[1] < 1) and not ('level=' in G[p])][:10], len(wet))
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in lone() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])
    print('stone slimes', kit.SLIMES)


def lists():
    mid = lambda p: tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi']))
    node = lambda key: sorted({mid(p) for p in kit.PARTS if key in p['path']})
    shut = lambda which: sorted(list(p) for p, v in SHUT.items() if v == which)
    x0, x1 = VAULT
    walls = [{'kind': '不穩定牆（Discordant Wall）', 'sr2_node': 'Constructs/Discordant Wall', 'at': (x + 1, FEET, m - 2), 'block': 'mcslime:unstable_wall', 'cells_mod': shut(f'wall {k + 1}'),
              'note': '5 寬 6 高，上面兩個角是圓拱角 labyrinth_sky_arch_corner，不是牆的一部分。'} for k, (x, m) in enumerate(WALLS)]
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkybridges_TheMaze',
        'build_note': 'scripts/sr2/dream_maze_70.py。全部腳高 153；收集器的圓台 154。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放圓頂廳（第 23 棟），再放這一棟：東邊一段地板鋪在第 23 棟的平台上，以這一棟為準。',
        'joints': {'東': f'拱門（x {EAST[2]}..{EAST[0]}，z {GATE - 2}..{GATE + 2}，腳高 {FEET}）接圓頂廳鋪石平台的西邊。',
                   '南': f'Shadow 門外的門廊（x {x0 - 1}..{x1 + 1}，z 24..28，腳高 {FEET}）接迷宮密室（第 25 棟）。'},
        'mechs': [*walls,
                  {'kind': 'stabilizing_gate（SR2 穩定閘門 StabilizingGate）', 'sr2_node': 'objLabyStabilizerPrisma', 'at': (-385, FEET, -30), 'sr2_centre_mod': [-385.0, 153.0, -29.5], 'facing': 'west',
                   'block': 'mcslime:labyrinth_stabilizing_gate_small（PR 332，還沒合進 main）', 'cells': f'x {STABLE[0][0]}..{STABLE[0][1]}，y {FEET}..{FEET + 3}，z {STABLE[1][0]}..{STABLE[1][1]} 已經留空，54 格整組放；mod／struct 是中間那格。'},
                  {'kind': 'door（暗影寶石門 labyDoorShadow_bronze + ShadowPlortDial，餵滿 Shadow plort 才開）', 'sr2_node': 'labyDoorShadow_bronze', 'at': (x0, FEET, VAULT_Z), 'sr2_centre_mod': [-377.0, 156.0, 21.0], 'facing': 'north',
                   'block': 'mcslime:shadow_sundial_door[style=vault_small,axis=x]', 'cells': f'4×4 門圖，part 1..16，左上到右下：part 1 在 ({x0},{FEET + 3},{VAULT_Z})，part 16 在 ({x1},{FEET},{VAULT_Z})。part 1 和 4 是圓拱角，已經在 nbt。放進 layout 時 data 寫 "vault_small:<part>"。',
                   'place_note': 'SR2 斜約 25 度，這裡改成正對南北；轉盤朝大廳裡面。', 'links_to': '它自己的門；後面是迷宮密室（第 25 棟）。'},
                  {'kind': 'shadow_plort_collector（寶石收集器）', 'sr2_node': 'objLabyShadowPlortCollector_bronze-PowerInjector', 'at': COLLECTOR, 'sr2_centre_mod': [-419.9, 154.7, -30.5], 'facing': 'east',
                   'block': 'mcslime:shadow_plort_collector[claimed=false,facing=east,fill=0,small=true]', 'cells': '3×3×3；mod／struct 是西北下角。', 'links_to': '待查（SR2 名字是 PowerInjector）'}],
        'not_built': {'寶箱 nodeCrate': node('nodeCrate')[::4], '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': sorted({mid(p) for p in kit.PARTS if p['mesh'] == 'Sphere'}),
                      '樹下的長椅 ranchHouseBench': sorted({mid(p) for p in kit.PARTS if 'ranchHouseBench' in p['mesh']}), '樹下的燈串 greenhouseLightsHanging': sorted({mid(p) for p in kit.PARTS if 'greenhouseLights' in p['mesh']}),
                      '彩虹火牆 PrismaBarrier（只記中心）': sorted({tuple(round(v) for v in mid(p)) for p in kit.PARTS if 'PrismaBarrierPlane' in p['mesh']})},
        'decor': {'改過的': ['北邊兩座和東南邊一座圓塔在 SR2 底下是空的（y 146、168、176），這裡往下接長到 y 148（第 23 棟的地面）、146、130。', '北牆的大圓環直徑 17（SR2 約 20），模組最大的圓環就是 17。', '玻璃圓頂的銅骨架用十字，SR2 是六條。',
                          '門廊兩邊的細圓柱沒有做（在 SR2 半埋在大石塊裡）。', '大廳的圓水池往北移 1.5 格，銅環才不會卡進牆裡。', '碎石堆沒有做；島上兩圈舊石塊改成矮牆圈。', '兩根踩著石雕史萊姆的柱子，史萊姆上面那段和拱是懸著的，和 SR2 一樣。']}}


def main():
    build()
    check()
    print({k: v for k, v in log.items() if v})
    print(PANES.write())
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
