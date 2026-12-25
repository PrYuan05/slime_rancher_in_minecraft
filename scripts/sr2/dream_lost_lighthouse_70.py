"""Dreamland 27, the lost lighthouse (SR2 zoneLabyrinthDreamland_B/cellSkyBridges_LostLighthouse) at 70%: a square house with fat round pillars, a drum on
it, and on that a lantern under a glass dome, with the Shadow collector at its foot. It stands on a paved square; east of it a round bastion climbs in three
rings to a great tree, over a small rotunda that opens on the low garden; west and south lie the hills, north what is left of a bridge.

SR2's square is turned by six degrees; here it is square to the grid.
Feet: the low garden 134, the rotunda 138, the garden in the middle 153, the bastion's walk 157, the paved square 162, the house's roof 172, the lantern 178.
Run from the root of the repo, after dream_lighthouse_lane_70.py: python -I scripts/sr2/dream_lost_lighthouse_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, GLASS, ROCK, LILAC, COBALT, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_lost_lighthouse'
CORNER, BAND, SLAB = L + 'sky_round_corner', COPPER + '_round_corner', SMOOTH + '_slab[type=bottom]'
STAIR = SMOOTH + '_stairs[facing=%s,half=%s,shape=straight,waterlogged=false]'
SQUARE, X, Z = 162, -431, -167                                                         # the paved square's feet; the lantern's middle cell
HOUSE = ((-435, -427), (-171, -155))                                                   # the house's walls
DOOR = (-169, -164)                                                                    # its opening in the east, by z
ROOF, DRUM = 172, 178                                                                  # feet on the house, on the drum
PILLARS = ((-435, -155), (-427, -155), (-435, -171), (-427, -171), (-427, -162))
COLLECTOR = (X - 1, DRUM, Z + 3)                                                       # its north-western lower corner; it looks south
BASTION, RINGS, WALK = (-410.5, -162.5), (-412.5, -162.5), 157                         # the middles of the bastion and of the rings on it
ROTUNDA, LOW = (-413.5, -154.5), 138                                                   # the small one under it
UP = (-407, -406)                                                                      # by x, the stairs in the cliff
TERRACE, CURVE = 164, ((-440.5, -159.5), 15.2, 22.8, (184, 274))                       # the curved terrace in the north-west


def stub(c, foot, top, state=SMOOTH):
    """a round pillar two cells across; c: where its four cells meet"""
    for y in span(foot, top):
        kit.rounded(disc(c, 1.2), y, state, CORNER)


def under(d, r):
    """how high an arch with 22.5 degree straight sides is `d` blocks from its foot, r its radius"""
    t = np.radians(np.arange(0, 91, 22.5))
    return float(np.interp(d, r * (1 - np.cos(t)), r * np.sin(t)))


def climb(cells, way, feet, rise, deep=4):
    """stairs, a whole block to a row; cells(k): the cells of row k; what stood there goes"""
    for k in range(rise):
        for x, z in cells(k):
            for h in span(-2, 6):
                G.pop((x, feet + k + h, z), None)
            for y in span(feet + k - deep, feet + k - 1):
                G.setdefault((x, y, z), SMOOTH)
            G[x, feet + k, z] = STAIR % (way, 'bottom')
            KEEP.update((x, feet + k + h, z) for h in span(1, 3))


def paved(cells, feet, deep=5, clear=8):
    """a floor of stone that thick, and room over it"""
    kit.carve(cells, span(feet, feet + clear))
    lay(cells, span(feet - deep, feet - 1), SMOOTH)


# --- the paved square and what is left north of it ---

def square():
    cells = {(x, z) for x in span(-440, -417) for z in span(-176, -157)} | {(x, z) for x in span(-440, -420) for z in (-156,)}
    cells |= {(x, z) for x in span(-440, -426) for z in (-155, -154)} | {(x, z) for x in span(-434, -418) for z in span(-183, -177)}
    cells -= {(x, z) for x, z in cells if z < -180 and x > -421 or z < -181 and x > -423 and x > -422}
    cells |= {(x, z) for x in span(-416, -411) for z in span(-179, -174)} - {(-411, -179), (-411, -178), (-412, -179)}       # broken slabs over the bastion's north
    paved(cells, SQUARE)
    kit.rounded(disc((-439.5, -153.5), 1.2), SQUARE - 1, SMOOTH, CORNER)
    paved({(x, z) for x in span(-419, -411) for z in span(-156, -153)}, 159)            # the forecourt beside the stairs, a step lower towards the grass
    paved({(x, z) for x in span(-419, -412) for z in span(-152, -150)}, 158)
    climb(lambda k: [(x, -151 - k) for x in span(-425, -420)], 'north', 157, 5)
    log['paved square'] += 1


def curve():
    """labyBlock_Arch_B_01: a quarter of a ring, eight blocks wide and as thick"""
    mid, r0, r1, (a, b) = CURVE
    cells = [c for c in disc(mid, r1) if far(*c, mid) > r0 and a <= bearing(*c, mid) % 360 <= b and c[0] < -436]
    kit.carve(cells, span(TERRACE, TERRACE + 6))
    for y in span(TERRACE - 7, TERRACE - 1):
        lay(cells, (y,), SMOOTH if y in (TERRACE - 1, TERRACE - 7) else COURSING)
    for k, x in enumerate((-435, -436)):                         # two steps down to the square
        for z in span(-182, -177):
            for h in span(0, 6):
                G.pop((x, SQUARE + k + h, z), None)
            lay([(x, z)], span(SQUARE - 5, SQUARE + k - 1), SMOOTH)
            G[x, SQUARE + k, z] = STAIR % ('west', 'bottom')
            KEEP.update((x, SQUARE + k + h, z) for h in span(1, 3))
    tree = (-445.5, -170.5)                                      # ruinPlanter02: a round bed for a tree beside it
    kit.carve(disc(tree, 4.2), span(TERRACE, TERRACE + 6))
    for y in span(TERRACE - 4, TERRACE - 1):
        kit.rounded(disc(tree, 4.2), y, SMOOTH, CORNER)
    lay(disc(tree, 3.1), (TERRACE - 1,), LILAC)


def bridge():
    """what is left of the way north: a flight of stairs that breaks off, and blocks in the air behind it"""
    climb(lambda k: [(x, -184 - k) for x in span(-427, -422)], 'north', SQUARE, 6, deep=4)
    lay([(x, z) for x in span(-427, -422) for z in span(-191, -190)], span(164, 167), SMOOTH)
    lay([(x, -192) for x in span(-427, -424)], span(165, 167), SMOOTH)
    for q in ((-427, 164, -191), (-427, 164, -190), (-426, 164, -191)):
        G.pop(q, None)
    lay([(x, z) for x in span(-423, -420) for z in span(-197, -195)], span(165, 167), SMOOTH)          # a jump on
    climb(lambda k: [(x, -200 - k) for x in span(-421, -417)], 'north', 168, 2, deep=3)
    lay([(x, z) for x in span(-421, -417) for z in span(-204, -202)], span(167, 169), SMOOTH)
    for (xs, zs), ys in ((((-433, -430), (-197, -194)), (153, 155)), (((-431, -429), (-190, -188)), (158, 160)), (((-414, -411), (-186, -183)), (158, 160))):
        lay([(x, z) for x in span(*xs) for z in span(*zs)], span(*ys), SMOOTH)
        log['blocks in the air'] += 1


# --- the bastion, the small rotunda under it ---

def bastion():
    own = lambda c: c[0] > -417 and (c[0], c[1]) not in GONE
    GONE = {(x, z) for x in span(-416, -411) for z in span(-179, -174)}
    for r, y0, y1, *copper in ((14.3, 147, 156, 149, 156),):
        cells = [c for c in disc(BASTION, r) if c[0] > -426]
        for y in span(y0, y1):
            here = [c for c in cells if y < 154 or own(c)]
            kit.rounded(here, y, COPPER if y in copper else SMOOTH if y in (147, 148, 155) else COURSING, BAND if y in copper else CORNER)
    kit.carve([c for c in disc(BASTION, 14.3) if own(c) and not (c[0] < -410 and c[1] > -157)], span(WALK, WALK + 8))
    top = [c for c in disc(BASTION, 13.2) if own(c)]
    lay(top, (WALK - 1,), SMOOTH)
    lay([c for c in top if far(*c, BASTION) < 11], (WALK - 1,), LILAC)
    for r, y0, y1 in ((9.5, 157, 158), (8.2, 159, 160), (3.9, 161, 162)):
        for y in span(y0, y1):
            cells = [c for c in disc(RINGS, r) if own(c)]
            if y < 159:
                cells = [c for c in cells if not (c[1] > -157 and c[0] < -410)]
            kit.rounded(cells, y, SMOOTH, CORNER)
    lay([c for c in disc(RINGS, 6.7) if own(c) and far(*c, RINGS) > 3.9], (160,), LILAC)
    lay(disc(RINGS, 2.9), (162,), LILAC)
    kit.rim(BASTION, 14.3, WALK, (-72, 62))
    log['bastion'] += 1


def rotunda():
    for y, r in ((141, 7.9), (142, 8.4), (143, 8.4), (144, 8.4), (145, 7.9), (146, 7.0), (147, 5.6)):
        cells = disc(ROTUNDA, r)
        kit.rounded(cells, y, COPPER if y == 141 else SMOOTH, BAND if y == 141 else CORNER)
    lay(disc(ROTUNDA, 6.9), (141,), SMOOTH)
    room = disc(ROTUNDA, 7.4)
    kit.carve(room, span(LOW, 140))
    for c in room:
        for y in (LOW - 1, LOW - 2, LOW - 3):
            G.setdefault((c[0], y, c[1]), LILAC if y == LOW - 1 else ROCK)
        if G[c[0], LOW - 1, c[1]] == ROCK:
            G[c[0], LOW - 1, c[1]] = LILAC
    for a in (-62, -28, 6, 40):
        c = tuple(int(round(ROTUNDA[i] + 6.6 * f(np.radians(a)))) for i, f in ((0, np.cos), (1, np.sin)))
        stub(c, LOW - 1, 140)
        log['pillars of the rotunda'] += 1


# --- the lighthouse ---

def house():
    (x0, x1), (z0, z1) = HOUSE
    kit.carve([(x, z) for x in span(x0 - 1, x1 + 1) for z in span(z0 - 1, z1 + 1)], span(SQUARE, 200))
    for x in span(x0, x1):
        for z in span(z0, z1):
            if x in (x0, x1) or z in (z0, z1):
                for y in span(SQUARE, ROOF - 2):
                    G[x, y, z] = COPPER if y == SQUARE else SMOOTH if y in (SQUARE + 1, ROOF - 2) else COURSING
    lay([(x, z) for x in span(x0 - 1, x1 + 1) for z in span(z0 - 1, z1 + 1)], (ROOF - 1,), SMOOTH)
    a, b = DOOR
    gap = [(x1, y, z) for z in span(a, b) for y in span(SQUARE, 170) if y < 165 + under(min(z - a, b - z) + .5, (b - a + 1) / 2) + .3]
    for q in gap:
        G.pop(q, None)
        KEEP.add(q)
    kit.soffit([q for q in gap if q[1] > 165])
    for x, z in PILLARS:
        kit.column((x, z), SQUARE, ROOF - 1)
    for q in box((x1 - 2, x1 + 2), (SQUARE, 164), (a + 1, b - 1)):       # the pillars' feet stay out of the door
        G.pop(q, None)
        KEEP.add(q)
    for x, z in ((x0, -159), (x0, -163), (x0, -167), (x1, -158), (-431, z1), (-431, z0)):       # tall windows, copper over and under them
        for y in span(164, 168):
            G[x, y, z] = GLASS if 164 < y < 168 else COPPER
        log['windows of the house'] += 1


def drum():
    mid, r = (X + .5, Z + 4.5), 4.6
    whole = {(x, z) for x in span(X - 4, X + 4) for z in span(Z - 4, Z + 4)} | set(disc(mid, r))
    for y in span(ROOF, DRUM - 2):
        inner = {c for c in whole if all((c[0] + a, c[1] + b) in whole for a in (-1, 0, 1) for b in (-1, 0, 1))}
        kit.rounded(whole, y, COPPER if y == ROOF else COURSING if y < DRUM - 2 else SMOOTH, BAND if y == ROOF else CORNER)
        if y > ROOF:
            for x, z in inner:
                del G[x, y, z]
    roof = {(x, z) for x in span(X - 5, X + 5) for z in span(Z - 5, Z + 4)} | set(disc(mid, 5.6))
    kit.rounded(roof, DRUM - 1, SMOOTH, CORNER)
    edge = [c for c in whole if any((c[0] + a, c[1] + b) not in whole for a, b in kit.FLAT)]
    for t in (30, 90, 150):                                      # small windows on the copper band
        c = min(edge, key=lambda c: abs((bearing(*c, mid) - t + 180) % 360 - 180) + (c[1] < Z + 4) * 90)
        pane(c)
    for z in (Z - 2, Z + 1):
        for x in (X - 4, X + 4):
            pane((x, z))
    for x in (X - 2, X, X + 2):
        pane((x, Z - 4))
    for x, z, way in ((X - 3, Z, 'east'), (X + 3, Z, 'west')):   # light behind them
        G[x, ROOF + 2, z] = f'{L}capsule_lamp[facing={way}]'


def pane(c):
    for y, v in ((ROOF, COPPER), (ROOF + 1, GLASS), (ROOF + 2, GLASS), (ROOF + 3, COPPER)):
        G[c[0], y, c[1]] = v
    log['windows of the drum'] += 1


def lantern():
    mid = (X + .5, Z + .5)
    for y in span(DRUM, DRUM + 5):
        kit.rounded(disc(mid, 2.5), y, COPPER if y == DRUM else SMOOTH, BAND if y == DRUM else CORNER)
    for x in (X - 2, X + 3):
        for z in (Z - 2, Z + 3):
            stub((x, z), DRUM, 187)
            kit.rounded(disc((x, z), 1.2), DRUM, SMOOTH, CORNER)
    kit.platform((X, Z), 4.5, 190, SMOOTH)
    kit.soffit([(x, y, z) for x in span(X - 3, X + 3) for z in span(Z - 3, Z + 3) for y in (186, 187) if (x, y, z) not in G and (abs(x - X) in (2, 3) or abs(z - Z) in (2, 3))])
    kit.dome(mid, 4.4, 190, 5.3, GLASS, shell=1.3)
    kit.strand(X, 187, Z, 'lamp_chain', [f'{L}hanging_lamp[part={h},rotation=0]' for h in (1, 0)])
    KEEP.update(box((COLLECTOR[0] - 1, COLLECTOR[0] + 3), (DRUM, DRUM + 3), (COLLECTOR[2], COLLECTOR[2] + 5)))
    log[f'top of the dome {max(y for (x, y, z) in G if (x, z) == (X, Z))}'] += 1


# --- smaller things ---

def trough(xs, zs, feet):
    """labyPlanter_Wall01: a long bed in a copper rim"""
    for x in span(*xs):
        for z in span(*zs):
            edge = x in xs or z in zs
            G[x, feet, z] = COPPER if edge else LILAC
            if edge:
                G[x, feet + 1, z] = SLAB
            else:
                G.pop((x, feet + 1, z), None)
    log['beds in copper rims'] += 1


def fittings():
    def lamp(x, y, z, turn):
        assert not any((x, y + h, z) in G for h in range(3)), ('no room for a lamp', x, y, z, [G.get((x, y + h, z)) for h in range(3)])
        for h in range(3):
            G[x, y + h, z] = f'{L}niche_lamp[part={h},rotation={turn}]'
        log['slim lamps'] += 1
    trough((-440, -438), (-167, -158), SQUARE)
    trough((-419, -416), (-156, -154), 159)
    lamp(-424, SQUARE, -162, 12)
    lamp(-424, SQUARE, -171, 12)
    lamp(-427, top_of(-427, -152), -152, 0)
    for shape, plant, p in (('round', 'dream', (-434, ROOF, -156)), ('round', 'dream', (-428, ROOF, -156)), ('tall', 'pink', (-424, SQUARE, -159)), ('round', 'dream', (-424, SQUARE, -157)),
                            ('round', 'dream', (-433, SQUARE, -168)), ('tall', 'pink', (-431, SQUARE, -169)), ('round', 'dream', (-415, 159, -155)), ('tall', 'pink', (-412, 158, -150))):
        kit.pot(shape, p, plant)
    kit.staffs()


def top_of(x, z, start=175):
    return next(y + 1 for y in range(start, 120, -1) if (x, y, z) in G)


def stones():
    """decoRuinBlockPath: stepping stones in the grass"""
    for p in parts('decoRuinBlockPath0.*'):
        x, z = (int(round(p['mid'][k] - 1)) for k in (0, 2))
        for q in ((x, z), (x + 1, z), (x, z + 1), (x + 1, z + 1)):
            y = next((y for y in range(p['feet'] + 3, p['feet'] - 5, -1) if (*q[:1], y, *q[1:]) in G), None)
            if y and G[q[0], y, q[1]] == LILAC:
                G[q[0], y, q[1]] = SMOOTH
        log['stepping stones'] += 1


def blocks():
    for p in parts('labyBlock_Cube02.*', lambda p: p['mid'][0] < -430 or p['mid'][2] > -120):
        kit.cube(p, wide=5 if p['mid'][2] < -140 else None)
    for p in parts('labyBlock_Arch_C_02.*', lambda p: p['mid'][2] < -130):
        kit.cube(p, wide=5)


def way_up():
    """not in SR2: narrow stairs in the cliff, from the low garden back to the one in the middle"""
    climb(lambda k: [(x, -112 - k) for x in span(*UP)], 'north', 134, 19, deep=3)
    log['stairs in the cliff'] += 1


def plants():
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    grass = lambda q: G.get(add(q, (0, -1, 0))) == LILAC
    wood = parts('labyTree01[ab]')
    for p in parts('labyTree01b?_leaves.*'):
        kit.grow(p, wood)
        log['trees'] += 1
    for p in parts('FieldsTree0[123].*'):
        q = spot(at(p), grass, r=4)
        log['cypresses that found a place' if q else 'no place for a cypress'] += 1
        if q:
            kit.cypress(q, int(p['size'][1]) + 1, p['wide'], COBALT, sharp=p['size'][1] > 9)
    for p in parts('fieldsBush0[12].*'):
        q = spot(at(p), grass, r=2)
        log['bushes' if q else 'no place for a bush'] += 1
        if q:
            kit.bush(q, min(2.6, p['wide']), COBALT)
    for p in parts('rockFields0[1-9].*', lambda p: 1.5 < p['wide'] < 5):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 2.6 and not (-429 < p['mid'][0] < -423 and -171 < p['mid'][2] < -162 and p['lo'][1] < 169))       # the door stays open
    for p in [p for p, v in G.items() if 'leaves' in v and p not in kit.NEAR and p not in kit.CROWNED and not any(add(p, d) in G for d in kit.SIX)]:
        del G[p]
        log['lone leaves taken away'] += 1


def lone_grass():
    """a green cell in bare rock becomes rock"""
    green = {p for p, v in G.items() if v == LILAC and p not in kit.NEAR}
    for p in [p for p in green if sum(add(p, (a, h, b)) in green or kit.NEAR.get(add(p, (a, h, b))) == LILAC for a in (-1, 0, 1) for h in (-1, 0, 1) for b in (-1, 0, 1)) < 4]:
        if not any(w in G.get(add(p, (0, 1, 0)), '') for w in ('tuft', 'log', 'tree', 'leaves')):
            G[p] = ROCK
            log['lone green cells'] += 1


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .07 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def over_the_lane():
    """nothing of the hills stands on the lane's floors"""
    top = {}
    for x, y, z in kit.NEAR:
        if kit.NEAR[x, y, z] in FULL or 'stairs' in kit.NEAR[x, y, z] or 'slab' in kit.NEAR[x, y, z]:
            top[x, z] = max(y, top.get((x, z), 0))
    for (x, z), y in top.items():
        if x < -397 and y > 143:
            for h in span(y + 1, y + 9):
                if G.pop((x, h, z), None):
                    log['taken away over the lane'] += 1
                KEEP.add((x, h, z))


def build():
    random.seed(27)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_lighthouse_lane', lambda x, y, z: x < -388)
    for p in kit.NEAR:
        del G[p]
    G.update(kit.rocks(NAME, [i for i, p in enumerate(kit.PARTS) if not p['mesh'].startswith(('cliff', 'area'))]))
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    blocks()
    over_the_lane()
    rotunda()
    bastion()
    curve()
    square()
    bridge()
    way_up()
    house()
    drum()
    lantern()
    kit.hollow()
    G.update(kit.NEAR)
    kit.slimes()
    stones()
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)
    kit.no_pits(shut=False)
    lone_grass()
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    seen, lost = kit.reach((-415, 153, -141))
    log['places one can walk to'] = len(seen)
    for what, (x, y, z) in {"the lane's last stairs": (-422, 156, -143), 'the garden in the middle': (-418, 153, -126), 'the foot of the stairs': (-422, 157, -149), 'the paved square': (-421, SQUARE, -166), 'inside the house': (-430, SQUARE, -164),
                            "the bastion's walk": (-399, WALK, -163), "the bastion's tree": (-409, 163, -162), 'the curved terrace': (-455, TERRACE, -175), 'the end of the broken stairs': (-425, 168, -191), 'the last block': (-419, 170, -203),
                            'the hills in the west': (-452, 170, -160), 'the hills in the south': (-435, 163, -122), 'the big block': (-441, 168, -122), 'the low garden in the north': (-402, 134, -150), 'the low garden in the south': (-402, 134, -116), 'the rotunda': (-413, LOW, -154)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
        log[f"one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY to {what}'] += 1
    for a, b in (((-421, SQUARE, -158), (-431, ROOF, -157)), ((-431, ROOF, -157), (-431, DRUM, -160)), ((-418, 153, -126), (-435, 163, -122)), ((-435, 163, -122), (-441, 175, -121)), ((-425, 168, -191), (-419, 170, -203))):
        log[f'by air {a} to {b}: {kit.fly(a, b, reach=48)}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), odd[:20])
    print('stone slimes', kit.SLIMES)


def lists():
    mid = lambda p: tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi']))
    node = lambda key: sorted({mid(p) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkyBridges_LostLighthouse',
        'build_note': 'scripts/sr2/dream_lost_lighthouse_70.py。低花園 134，小圓亭 138，中間的花園 153，圓堡步道 157，鋪石廣場 162，燈塔屋頂 172，燈室 178。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放燈塔步道（第 26 棟），再放這一棟。',
        'joints': {'東': '燈塔步道的上層平台（腳高 153）和最後的樓梯（x -422，腳高 156）接這裡的花園和草坡。', '北': '斷橋最後一塊（x -421..-417，z -204，腳高 170）往穩定塔 B（第 28 棟）飛。'},
        'mechs': [{'kind': 'shadow_plort_collector（寶石收集器）', 'sr2_node': 'objLabyShadowPlortCollector_bronze-GoldTwistedTree / ShadowPlortDial', 'at': COLLECTOR, 'sr2_centre_mod': [-430.8, 180.2, -164.1], 'facing': 'south',
                   'block': 'mcslime:shadow_plort_collector[claimed=false,facing=south,fill=0,small=true]', 'cells': '3×3×3；mod／struct 是西北下角。', 'links_to': '待查（SR2 物件名稱有 GoldTwistedTree，還不知道開什麼）'}],
        'not_built': {'寶箱 nodeCrate': node('nodeCrate')[::4], '史萊姆生成點': node('/nodeSlime'), '雞窩 nestChicken': node('nestChicken'), '野生作物（地上的小苗）': node('/Dirt'),
                      '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': sorted({mid(p) for p in kit.PARTS if p['mesh'] == 'Sphere'}),
                      '彩虹火牆 PrismaBarrier（只記中心；高 12）': sorted({tuple(round(v) for v in mid(p)) for p in kit.PARTS if 'PrismaBarrierPlane' in p['mesh']})},
        'decor': {'改過的': ['SR2 的廣場和燈塔斜 6 度，這裡轉正。', '燈室的玻璃圓頂比 SR2 大一格，四根柱子站得開一點，中間放得下收集器。', '低花園到中間花園多了一道貼著岩壁的窄樓梯（x -407..-406，z -112..-130）；SR2 沒有，只能飛上去。',
                          '圓堡的矮牆只做東半邊有欄杆的那段。', '廣場地上的圓形浮雕、牆上的小樹盆沒有做（要新方塊）。', '燈塔裡面照 SR2 是空房間，沒有樓梯；上屋頂和燈室要飛。']}}


def main():
    build()
    check()
    print({k: v for k, v in log.items() if v})
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
