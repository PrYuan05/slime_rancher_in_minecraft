"""Dreamland 17, the wind farm (SR2 zoneLabyrinthDreamland_C/cellGardenWing_WindFarm) at 70%: a round lilac court, a terrace with a curved wall of glass
round its south-west, a slope up to the square in front of the temple, the temple's front with its great stairs, a domed tower and a long viaduct behind.

One comes over the hill of the way up (building 15) from the east on to the court, climbs the slope to the west and the stairs to the beam door. The light
starts on the small round floor in the middle; it has to be led up to the receiver at the foot of the stairs.

SR2's temple stands at 45 degrees. A door cannot, so the front is turned to look due east, about its own door; the temple behind it (building 18) turns with
it. The viaduct runs at 45 degrees instead of 38.

Feet: court 165, terrace 173, square 177 to 181, the light's source 175, stairs up to 189, beam door 189.
Run from the root of the repo, after dream_windfarm_side_70.py: python -I scripts/sr2/dream_windfarm_70.py
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, PURPLE, VIOLET, COBALT, GLASS, FULL, add, box, span, disc, far, bearing, lay, parts

NAME = 'dream_windfarm'
CORNER = L + 'sky_round_corner'
FRAME = 'src/main/java/com/pryuan/mcslime/block/StrandBeamDoorData.java'
COURT, R = (-381.2, -383.9), 19.7
RING, TURNS = (-390.8, -384.3), (65, 176)                        # the terrace and its glass: their middle, from which bearing to which
FEET, HIGH, DOOR_FEET = 165, 173, 189
FRONT, DOOR_Z = -442, -421                                       # the middle layer of the temple's front (it looks east), the middle of its door
TOWER = (-450.5, -402)
SOURCE, ORB = (-400, 175, -394), (-435, 179, -415)
PROJECTORS = ((-415, 171, -395), (-425, 175, -405))              # one way to lead the light; the player sets them up
HEAPS = ('ruinStairsRockRub', 'ruinRockRubble')
LINE, BAY, SLOT = -441 + 363, 30.7, 11                           # the viaduct: x - z of its middle line, from pier to pier, half an opening
HEADS = {}


def of(*starts):
    return [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(starts)]


def whole(wanted):
    """the cells SR2's own pieces fill"""
    for x, z, y0, y1, _, i in np.load(f'{kit.HERE}/{NAME}_rocks.npz')['spans'].tolist():
        if i in wanted:
            for y in range(y0, y1):
                yield x, y, z


# --- the land ---

def later(x, y, z):
    """the rooms of the temple and the cave behind it (buildings 18 and 19): nothing of this one in there"""
    return (187 <= y <= 198 and (-466 <= x <= -445 and -438 <= z <= -403 or -474 <= x <= -464 and -428 <= z <= -414)
            or 187 <= y <= 200 and far(x, z, (-480, -436)) < 18 or 186 <= y <= 210 and far(x, z, (-500, -470)) < 25)


def land():
    hills = of('cliffBase', 'areaCrag', 'areaFields', 'moundSand', 'mtnRock')
    moved = [i for i in hills if kit.PARTS[i]['mesh'].startswith('areaFieldsHill04') or kit.PARTS[i]['mesh'].startswith('areaFieldsHill03') and kit.PARTS[i]['lo'][1] > 190]
    G.update(kit.rocks(NAME, [i for i in range(len(kit.PARTS)) if i not in hills or i in moved]))
    for (x, y, z), v in kit.rocks(NAME, [i for i in range(len(kit.PARTS)) if i not in moved]).items():
        G.setdefault((x + 3, y, z - 9), v)                       # the white hill at the stairs' right steps back from the turned front
    for p in [p for p in G if later(*p)]:
        del G[p]
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()


def court():
    kit.body(COURT, ((R, 157, 164, 158),))
    lay([(x, z) for x, z in disc(COURT, R) if all((x + a, FEET - 1, z + b) in G for a, b in kit.FLAT)], (FEET - 1,), LILAC)


def terrace():
    """a ring of stone, and on its outer edge the glass in copper, with great curves of copper in it"""
    ring = lambda r0, r1, turns=TURNS: [c for c in disc(RING, r1) if far(*c, RING) > r0 and turns[0] <= bearing(*c, RING) <= turns[1]]
    for y in span(160, HIGH - 1):
        kit.rounded(ring(20.6, 33.8), y, SMOOTH if y < 162 or y > HIGH - 3 else COURSING, CORNER)
    lay(ring(31.6, 33), (HIGH - 1,), COPPER)
    for x, z in ring(31.6, 33, (67, 185)):
        t = bearing(x, z, RING)
        s = np.radians(t) * 32.3                                 # how far along the wall
        round_ = s - np.radians(175.5) * 32.3                     # where it ends it rises in a round head
        up = 180 + (int(np.sqrt(max(0, 6 ** 2 - round_ ** 2))) if t > 164.8 else 0)
        for y in span(HIGH, up):
            if (x, y, z) in G and t < 176:
                continue
            a, h = (s + 3) % 17 - 8.5, y - HIGH + .5
            curve = 5.7 < np.hypot(a, h) <= 7 or abs(abs(a) - 8.5) < .7
            edge = y > 180 and np.hypot(round_, y - 180) > 4.9 or abs(round_) > 4.7
            G[x, y, z] = COPPER if y == up or (curve if t < 164.8 else edge) or t < 68.4 else GLASS
    for x, z in ring(31.6, 33, (67, 164.8)):                     # a second, thinner row on the rim
        G[x, 181, z] = COPPER + '_slab[type=bottom,waterlogged=false]' if (x, 180, z) in G else None
    for p in [p for p, v in G.items() if v is None]:
        del G[p]


def tower():
    """behind the front, on the left: three bodies, each wider than the one under it, and a dome"""
    kit.body(TOWER, ((9.5, 160, 199, 174, 186), (11.2, 200, 217, 206, 207, 214, 216), (12.4, 218, 219), (13.4, 220, 222, 221), (12.7, 223, 243, 226, 241), (14.1, 244, 245, 245)))
    kit.dome(TOWER, 13.6, 246, 9.7)


def viaduct():
    """a deck on tall piers; between them long openings, round above and below. Its end to the south-east broke off"""
    end = 27
    for x in span(-560, -405):
        for z in span(-480, -325):
            b = (x - z - LINE) / 2 ** .5
            a = ((x + 441) + (z + 363)) / 2 ** .5
            if abs(b) > 8.6 or not -4.45 * BAY < a < end + 5:
                continue
            c = (a + BAY / 2) % BAY - BAY / 2                    # from the middle of the nearest pier
            o = BAY / 2 - abs(c)                                 # from the middle of the opening
            ragged = 13 + (x * 5 + z * 3) % 4
            for y in span(137, 237):
                if y > 231:
                    solid = a < ragged
                elif y > 221:
                    solid = np.hypot(o, y - 221) > SLOT and abs(b) <= 7.3 and a < ragged - 1
                elif y >= 153:
                    solid = o > SLOT and abs(b) <= 7.3 and (a < BAY / 2 or y < 190 + (x + 2 * z) % 5)
                else:
                    solid = (np.hypot(o, y - 153) > SLOT) and (abs(b) <= 7.3 or y < 140)
                if solid:
                    G.setdefault((x, y, z), SMOOTH if y in (137, 138, 139, 232, 236, 237) else COURSING)


# --- the temple's front ---

def front():
    """dz: from the middle of the door. Stone up to the threshold; over it a panel with the door, a niche on either side, glass round them in curves of copper"""
    for x, y, z in box((FRONT - 1, FRONT + 1), (172, 188), (DOOR_Z - 14, DOOR_Z + 14)):
        G[x, y, z] = SMOOTH if y > 185 or y < 174 else COURSING
    for z in span(DOOR_Z - 14, DOOR_Z + 14):
        dz = abs(z - DOOR_Z)
        for y in span(DOOR_FEET, 218):
            edge = np.hypot(max(0, dz - 6.5), max(0, y - 210)) if dz > 6.5 and y > 210 else 0
            if edge > 8.2:
                continue
            panel = np.hypot(dz, max(0, y - 198))
            niche = np.hypot(dz - 10, max(0, y - 194))
            great = np.hypot(dz, max(0, y - 200))
            rim = dz == 14 or y == 218 or edge > 7
            state = [None, GLASS, None]                          # from behind to the front
            if panel <= 5.6:
                state = [SMOOTH] * 3
            elif panel <= 6.7:
                state = [SMOOTH, SMOOTH, COPPER]
            elif niche <= 2.5:
                state = [SMOOTH, None, None]
            elif niche <= 3.6:
                state = [SMOOTH, SMOOTH, COPPER]
            elif rim or 12.4 < great <= 13.5 or 8.9 < great <= 9.9 and y > 196:
                state = [None, COPPER, COPPER]
            for x, v in zip(span(FRONT - 1, FRONT + 1), state):
                G.pop((x, y, z), None)
                if v:
                    G[x, y, z] = v
                else:
                    KEEP.add((x, y, z))
    for x, y, z in box((FRONT - 1, FRONT + 1), (DOOR_FEET, DOOR_FEET + 4), (DOOR_Z - 2, DOOR_Z + 2)):
        G.pop((x, y, z), None)
        KEEP.add((x, y, z))
    cells = [tuple(map(int, c)) for c in re.findall(r'\{(-?\d+), (\d+)\}', open(FRAME, encoding='utf-8').read())]
    assert len(cells) == 51, len(cells)
    for i, (a, h) in enumerate(cells):
        G[FRONT + 2, DOOR_FEET + h, DOOR_Z - a] = f'mcslime:strand_beam_door[facing=east,part={i}]'
        G[FRONT - 2, DOOR_FEET + h, DOOR_Z + a] = f'mcslime:strand_beam_door[facing=west,part={i}]'
    lay([(FRONT - 2, z) for z in span(DOOR_Z - 6, DOOR_Z + 6)], (DOOR_FEET - 1,), SMOOTH)


def stairs():
    """the landing, two round pillars with a lamp in the niche behind each, and the great stairs down to the square"""
    x0 = FRONT + 2
    for x, y, z in box((x0, x0 + 2), (170, DOOR_FEET - 1), (DOOR_Z - 6, DOOR_Z + 6)):
        G[x, y, z] = SMOOTH if y > 186 else COURSING
    for side in (-10, 10):
        mid = (x0 + 1.5, DOOR_Z + side + .5)
        for r, y0, y1 in ((2.6, 170, 182), (1.6, 183, 185), (2.1, 186, 186), (2.9, 187, 188)):
            for y in span(y0, y1):
                kit.rounded(disc(mid, r), y, SMOOTH, CORNER)
    kit.whole_corners()
    for k in range(12):
        x = x0 + 3 + k
        for z in span(DOOR_Z - 4, DOOR_Z + 4):
            y = DOOR_FEET - 1 - k
            if G.get((x, y, z)) in FULL and k > 7:
                continue
            for h in span(170, y - 1):
                G[x, h, z] = SMOOTH
            G[x, y, z] = SMOOTH + '_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]'
            for h in span(y + 1, y + 5):
                G.pop((x, h, z), None)
                KEEP.add((x, h, z))
    for x, y, z in box((x0, x0 + 12), (DOOR_FEET, DOOR_FEET + 9), (DOOR_Z - 12, DOOR_Z + 12)):       # nothing grows or falls before the door
        if 'beam_door' not in G.get((x, y, z), ''):
            KEEP.add((x, y, z))


def lamps():
    for side in (-10, 10):
        for h in range(3):
            G[FRONT + 1, DOOR_FEET + h, DOOR_Z + side] = f'{L}niche_lamp[part={h},rotation=12]'
        log['lamps in the niches'] += 1


# --- masonry on the ground ---

def small_floors():
    """where the light starts and where it has to go, and the empty bowl on the square"""
    for (x, y, z), r in ((SOURCE, 2.5), (ORB, 1.6)):
        c = (x + .5, z + .5)
        for h in span(y - 5, y - 1):
            kit.rounded(disc(c, r), h, COPPER if h == y - 1 else SMOOTH, COPPER + '_round_corner' if h == y - 1 else CORNER)
        lay(disc(c, r - 1), (y - 1,), SMOOTH)
        for p in box((x - 2, x + 2), (y, y + 3), (z - 2, z + 2)):
            G.pop(p, None)
        KEEP.update(box((x - 1, x + 1), (y, y + 2), (z - 1, z + 1)))
    bowl = (-417.5, -412.5)
    for y in (176, 177, 178):
        kit.rounded([c for c in disc(bowl, 4)], y, COPPER if y == 177 else SMOOTH, COPPER + '_round_corner' if y == 177 else CORNER)
    for p in [(x, y, z) for x, z in disc(bowl, 3) for y in span(178, 184)]:
        G.pop(p, None)
    lay(disc(bowl, 3), (177,), LILAC)


def head():
    """the tall stone with the round top where the glass ends"""
    for x, y, z in box((-426, -424), (170, 189), (-394, -388)):
        if y <= 186 or np.hypot(z + 391, y - 186) <= 3.5:
            G[x, y, z] = SMOOTH
    for x, y, z in box((-430, -427), (170, 181), (-392, -389)):
        G[x, y, z] = SMOOTH


def walls():
    """the curved walls between the levels and round the court, the cut blocks, the stones that lie about"""
    mine = lambda p: p['lo'][1] < 186 and p['lo'][0] > -422
    for i in of('labyBlock_Arch', 'labyBlock_Cube0'):
        if mine(kit.PARTS[i]):
            for p in whole({i}):
                if p not in KEEP and p not in kit.NEAR and G.get(p) not in (COPPER, SMOOTH):
                    G[p] = SMOOTH
                    log['curved walls and cut blocks'] += 1
    for x, y, z in box((-406, -401), (163, 172), (-421, -411)):   # tall blocks hold up the square's eastern edge
        if y < 172 or x > -405:
            G[x, y, z] = SMOOTH
    rest = [i for i in range(len(kit.PARTS)) if i in set(of('cliffBase', 'areaCrag', 'areaFields', 'moundSand', 'mtnRock', 'labyBlock', *HEAPS))]
    for p in kit.rocks(NAME, rest):
        if p not in G and p not in KEEP and p[0] > -440:
            G[p] = SMOOTH
            log['fallen stones'] += 1
    for p in parts('ruinBlockRailing01'):
        kit.low_wall(p)
    kit.trim((SMOOTH,))


def path():
    """flat stones in the grass from the slope to the stairs"""
    for p in parts('decoRuinBlockPath0[1-9]'):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        for a in (0, 1, 2):
            for b in (0, 1):
                y = next((h for h in span(p['feet'] - 4, p['feet'] + 4)[::-1] if G.get((x + a, h, z + b)) == LILAC and (x + a, h + 1, z + b) not in G), None)
                if y:
                    G[x + a, y, z + b] = SMOOTH
                    log['flat stones in the grass'] += 1


def heaps():
    for p in parts(r'ruinRockRubble0\d|ruinStairsRockRub0\d.*', lambda p: p['wide'] > 2.4):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        low = next((y for y in span(p['feet'] - 3, p['feet'] + 3)[::-1] if (x, y, z) not in G and G.get((x, y - 1, z)) in FULL), None)
        if low is None or any((x + a, low + 1, z + b) in KEEP for a in (-2, 0, 2) for b in (-2, 0, 2)):
            continue
        p['feet'] = low
        kit.heap(p)


# --- plants, lights ---

def grow():
    trunks = parts('labyTree01[abc]_LOD00')
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    for p in parts('labyTree01_leaves.*'):
        kit.grow(p, trunks)
    for p in parts('FieldsTree0[123]'):
        kit.cypress(at(p), int(p['size'][1]), p['wide'], COBALT, sharp=p['size'][1] > 9)
    for p in parts('fieldsBush0[12].*'):
        kit.bush(at(p), p['wide'], COBALT)
    kit.staffs()
    for p in parts('decoFieldsRock0[1-9]', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_tall' if p['size'][1] > 2.6 else 'boulder', at(p))
    for p in parts('rockFields0[1-9].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_tall' if p['size'][1] > 3 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.6)


def lone():
    """single blocks that stick out; the glass does not count as a neighbour there, so what is set in it is no such block"""
    return [p for p in kit.bumps() if p not in kit.NEAR and not any(G.get(add(p, d)) == GLASS for d in kit.SIX)]


def tidy():
    for _, p in kit.pieces():                                    # leaves that lost their wall
        bit, todo = {p}, [p]
        while todo:
            q = todo.pop()
            for d in kit.SIX:
                n = add(q, d)
                if n not in bit and G.get(n) in (PURPLE, VIOLET):
                    bit.add(n)
                    todo.append(n)
        if not any('_tree[' in G.get(add(q, d), '') for q in bit for d in kit.SIX):
            for q in bit:
                if q not in kit.NEAR and G.get(q) in (PURPLE, VIOLET):
                    del G[q]
                    log['loose leaves taken away'] += 1
    for p in [p for p, v in G.items() if 'wisteria' in v and p not in kit.NEAR and G.get(add(p, (0, 1, 0))) is None]:
        while 'wisteria' in G.get(p, ''):
            del G[p]
            p = add(p, (0, -1, 0))
    while odd := lone():
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .09 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- the light's way, all of it, checks, files ---

def light():
    """the cells the light goes through: BeamSnap takes hold within 16 blocks and 20 degrees of one of eight directions, the source only of its own"""
    lens = lambda p: np.array(add(p, (0, 1, 0)), float) + .5
    out, stops = [], (SOURCE, *PROJECTORS, ORB)
    for k, (a, b) in enumerate(zip(stops, stops[1:])):
        d = lens(b) - lens(a)
        ways = [(-1, 0)] if k == 0 else [(i, j) for i in (-1, 0, 1) for j in (-1, 0, 1) if i or j]
        best = max((d[0] * i + d[2] * j) / np.hypot(i, j) / np.linalg.norm(d) for i, j in ways)
        assert np.linalg.norm(d) <= 16 and best >= np.cos(np.radians(19)), ('the light does not take hold', a, b, np.linalg.norm(d), np.degrees(np.arccos(best)))
        for t in np.linspace(0, 1, 400):
            q = tuple(np.floor(lens(a) + t * d).astype(int).tolist())
            if q not in out:
                out.append(q)
    return out


def build():
    random.seed(17)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_windfarm_front', lambda x, y, z: x < -340)
    kit.beside('dream_windfarm_side', lambda x, y, z: x < -340)
    for p in kit.NEAR:
        del G[p]
    KEEP.update(light(), [add(p, (0, h, 0)) for p in (SOURCE, ORB, *PROJECTORS) for h in (0, 1)])
    land()
    court()
    terrace()
    tower()
    for p in [p for p in G if later(*p)]:                        # the temple's south side lies in the tower's foot
        del G[p]
    viaduct()
    for x, y, z in light():                                      # the light clears the ground
        if G.pop((x, y, z), None):
            G[x, y - 1, z] = LILAC
    kit.hollow(thin=lambda x, y, z: (y < 158) | (x < -455) | (z < -440))
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the buildings beside this one'] += 1
        del G[p]
    G.update(kit.NEAR)
    front()
    stairs()
    lamps()
    small_floors()
    head()
    walls()
    path()
    kit.no_pits(shut=False)
    heaps()
    grow()
    tidy()
    kit.no_pits(shut=False)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    stops = (SOURCE, *PROJECTORS, ORB)
    print('in the way of the light', [(q, G[q]) for q in light() if q in G and not any(w in G[q] for w in kit.THROUGH)], 'stands on', [G.get(add(p, (0, -1, 0))) for p in stops], 'room', [(G.get(p), G.get(add(p, (0, 1, 0)))) for p in stops])
    here = lambda x, z: x < -340
    for start, name, goals in (((-357, 164, -391), "building 15's hill", {'the court': (-385, FEET, -380), 'the first projector': PROJECTORS[0], 'the second projector': PROJECTORS[1], 'the square': (-420, 179, -418), 'the receiver': ORB, 'the beam door': (-439, DOOR_FEET, DOOR_Z),
                                                                        'the terrace': (-400, HIGH, -360), 'the round place in the south-east': (-368, 167, -366), 'the north of the court': (-392, FEET, -418)}),):
        seen, lost = kit.reach(start, here)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
            print(f"{'one can walk' if near else 'NO WAY'} from {name} to {what}{' and back' if any(q not in lost for q in near) else ''}")
    for a, b in (((-400, FEET, -380), (-400, HIGH, -361)), ((-385, FEET, -380), (-440, DOOR_FEET, DOOR_Z))):
        print('flight', a, b, kit.fly(a, b), 'with the upgrade', kit.fly(a, b, climb=24, reach=70))
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = lone()
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    flames = [{'mod': [round(p['mid'][0], 1), round(p['lo'][1], 1), round(p['mid'][2], 1)], 'width': round(float(np.hypot(p['size'][0], p['size'][2])), 1), 'height': round(p['size'][1], 1), 'box': [round(p['size'][0], 1), round(p['size'][2], 1)]}
              for p in parts('PrismaBarrierPlane 0 A')]
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_C/cellGardenWing_WindFarm',
        'build_note': f'scripts/sr2/dream_windfarm_70.py。腳高：圓場 {FEET}、玻璃牆的平台 {HIGH}、神殿前廣場 177 到 181、光源 {SOURCE[1]}、光束門 {DOOR_FEET}。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。先放風車田前段（第 15 棟）和岔路（第 16 棟），再放這一棟；神殿（第 18 棟）和聖所（第 19 棟）的空間這裡已經留空。',
        'joints': {'東': '風車田前段（第 15 棟）山坡頂端約 (-364,165,-397) 走進圓場。', '西': f'光束門（{FRONT},{DOOR_FEET},{DOOR_Z}）進風車神殿（第 18 棟）。'},
        'mechs': [
            {'kind': 'plort_door（光束門，labyDoorEnergyBeam_bronze）', 'sr2_node': 'Constructs/labyDoorEnergyBeam_bronze_0', 'at': (FRONT, DOOR_FEET, DOOR_Z), 'block': 'mcslime:plort_door[axis=z]', 'width': 5, 'height': 5, 'bronze': True,
             'sr2_centre_mod': [-440.4, 189.2, -420.5], 'gate_id': 'labyrinth:dream_windfarm', 'place_note': '門框 strand_beam_door 已經在 nbt 裡，門的東西兩面都有。'},
            {'kind': 'light_source（光源）', 'sr2_node': 'Constructs/energyBeamEmitter', 'at': SOURCE, 'sr2_centre_mod': [-399.6, 176.4, -393.5], 'block': 'mcslime:light_source[facing=west]'},
            {'kind': 'light_orb（受光球）', 'sr2_node': 'Constructs/energyBeamReceiver', 'at': ORB, 'sr2_centre_mod': [-430.1, 179.9, -418.9], 'block': 'mcslime:light_orb[activated=false]', 'opens': '光束門',
             'solution': {'radiant_projector': [list(p) for p in PROJECTORS], 'note': '光源朝西，照上坡：第一個投影器在坡上，第二個在廣場邊，兩個都朝西北，最後自己吸到受光球。整條線離線檢查過是空的。'}}],
        'not_built': {'彩虹火焰（PrismaBarrier，用 FlameWall，不是方塊）': flames, '寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '雞窩': node('nestChicken'), '野生蔬菜 patchCarrot': node('patchCarrot'),
                      '高架橋東南端飄在空中的碎石': 'SR2 有六七塊浮在半空，沒有蓋'},
        'decor': {'改過的': ['神殿正面原本斜 45 度，改成朝正東（門才放得進去）；第 18 棟要跟著轉。', '高架橋從 38 度改成 45 度。', '大圓塔的頂從 y 260 壓到 255（世界高度上限）。', '受光球從樓梯右腳移到左腳，因為樓梯轉了方向。']}}


def main():
    build()
    check()
    print(dict(log))
    G.update(kit.NEAR)                                           # where a stone of this one lies in a wall beside it, the wall stays
    kit.out()
    for n, p in kit.pieces(12):                                  # slivers of rock that only touch the hill beside
        todo = [p] if G.get(p) == ROCK else []
        while todo:
            q = todo.pop()
            if G.get(q) == ROCK:
                del G[q]
                todo += [add(q, d) for d in kit.SIX]
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
