"""Dreamland 2, the gate (SR2 zoneLabyrinthDreamland/cellSkyBridgesEntry) at 70%: the purple terrace the pathway's fountain throws one up to,
the fan of stairs, the bronze mural with its sleeping face round the beam door, and the window of tracery under the great stone arch.

SR2's gate stands 30 degrees off the grid. Here it faces south, so that its rings, its face and the mod's beam door come out round and
clean; its middle is 5 blocks west of SR2's, where the terrace (which stays where SR2 has it) lies straight in front of it. The pathway's
hills keep clear of it: see room(), which dream_pathway_70.py asks. What the game puts there is in dream_gate_mechs.json.

Run from the root of the repo, after dream_pathway_70.py: python -I scripts/sr2/dream_gate_70.py
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, PAVING, COPPER, LILAC, ROCK, GLASS, PURPLE, VIOLET, COBALT, FULL, add, box, span, disc, far, lay, parts, spot

NAME = 'dream_gate'
X0, Z0 = -77, -82                                                # the door's middle cell
FEET, LOW = 138, 134                                             # before the door, on the terrace
RING = 141                                                       # the row of the middle of the rings round the door
FLOOR = (X0 + .5, -79.5)                                         # the middle of the round bronze floor
PILLAR, UP, DOWN = (-91, -61), 147, 138                          # the light's pillar, and one's feet on it before and after it has come down
SOURCE, ORB = (PILLAR[0], UP, PILLAR[1]), (-68, FEET + 1, -73)
PROJECTOR, AIM = (-77, 135, -64), (1, -1)                        # on the stairs, facing northeast: one of the places from which the light reaches the receiver
LEDGE = 142                                                      # feet on the ledge in the hill across
SOLVED = {}                                                      # what check() finds: where a projector opens the door, and which way it faces
DOOR = 'src/main/java/com/pryuan/mcslime/block/StrandBeamDoorData.java'


def room(x, y, z):
    """where the pathway's hills make way: for the gate and its stairs, and for a ledge across from the pillar"""
    if y < LOW or not -100 <= x <= -57 or not -90 <= z <= -48:
        return False
    if z <= -66:
        return x < (-61 if z <= -70 else -63)
    if x >= -70 and z <= -57:
        return y >= LEDGE and x <= -64
    return x < -70 - .8 * max(0, z + 57)


def level_of(y):
    """how the ground looks where room() has cut a hill off"""
    return LILAC if y + 1 in (LOW, LEDGE) else ROCK


# --- 1 ground, floor and stairs ---

def terrace():
    G.update({p: v for p, v in kit.rocks(NAME, leave=[i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith('areaFieldsHill05')]).items() if p not in G})


def floor():
    """labyTrim_ring01 and 03: a round floor of bronze in steps, half before the door and half behind it"""
    corner = COPPER + '_round_corner'
    for y, r in ((137, 10.2), (136, 10.2), (135, 8.6), (134, 8.6), (133, 7)):
        kit.rounded(disc(FLOOR, r), y, COPPER, corner)


def stairs():
    """labyStairs_01a round the floor, a half step each block (its rails fan out: ours would be steps of their own, so they are left out)"""
    for x, z in disc(FLOOR, 17.3):
        r, w = far(x, z, FLOOR), z - Z0
        a = np.degrees(np.arctan2(x + .5 - FLOOR[0], z + .5 - FLOOR[1]))
        if r <= 10.2 or w < 3 or a < -50 or a > 40:
            continue
        top = 2 * FEET - 1 - int(r - 10.2)                                                # in half blocks
        lay([(x, z)], span(LOW - 1, top // 2 - 1), SMOOTH)
        if top % 2:
            G[x, top // 2, z] = SMOOTH + '_slab[type=bottom]'
    for p in box((-71, -65), (LOW - 1, FEET - 1), (-76, -70)):                            # the light's receiver has a floor of its own beside the stairs
        if p not in G or G[p] in (ROCK, LILAC) or 'slab' in G[p]:
            G[p] = SMOOTH
    lay(disc((ORB[0] + .5, ORB[2] + .5), 1.6), (FEET,), SMOOTH)


# --- 2 the gate ---

def shape(u, y):
    """what of the gate is at u beside the middle and in row y"""
    r1 = np.hypot(u, max(0, y - RING))                                                    # the lower arch and the mural in it
    r2 = np.hypot(u, max(0, y - 155))                                                     # the great arch
    rose = np.hypot(u, y - 169)
    if r1 <= 13.6:
        return 'mural'
    if r1 <= 17.2:
        return 'lower'
    if rose <= 5.7 or y >= 150 and r2 <= 15.2:
        return 'window'
    if y >= 155 and (r2 <= 20.6 or rose <= 9.2 and y > 169) or 147 <= y < 155 and abs(u) <= min(20.6, 17.6 + .9 * (y - 146)):
        return 'upper'
    return None


def tracery(u, y):
    rose = np.hypot(u, y - 169)
    if rose <= 5.7:
        return rose > 4.6                                                                 # the bows in it: rings()
    return 15.6 <= np.hypot(u, y - 146) <= 17.2 or y < 171 and 10.6 <= np.hypot(u, y - 171) <= 12


def gate():
    for u in span(-21, 21):
        for y in span(LOW, 179):
            kind, x = shape(u, y), X0 + u
            r = np.hypot(u, max(0, y - RING))
            if kind == 'lower':
                lay([(x, z) for z in span(-84, -79)], (y,), SMOOTH)
            elif kind == 'upper':
                lay([(x, z) for z in span(-84, -78)], (y,), SMOOTH)
            elif kind == 'window':
                G[x, y, Z0] = GLASS
                if tracery(u, y):
                    G[x, y, Z0 + 1] = G[x, y, Z0 - 1] = COPPER
                if 15.6 <= np.hypot(u, y - 146) <= 17.2:                                  # the lower bow stands out, the pendants hang from it
                    G[x, y, Z0 + 2] = COPPER
            elif kind == 'mural' and y >= FEET:
                if abs(u) > 2 or y > FEET + 4:
                    lay([(x, z) for z in span(-83, -81)], (y,), COPPER)
                if r > 10.4:
                    G[x, y, -80] = G[x, y, -84] = COPPER


def rings():
    cells = [tuple(map(int, c)) for c in re.findall(r'\{(-?\d+), (\d+)\}', open(DOOR, encoding='utf-8').read())]
    for i, (a, h) in enumerate(cells):                                                    # the mod's beam door: its frame, on both sides of the wall
        G[X0 + a, FEET + h, -80] = f'mcslime:strand_beam_door[facing=south,part={i}]'
        G[X0 - a, FEET + h, -84] = f'mcslime:strand_beam_door[facing=north,part={i}]'
    for u, y, r, d in ((0, 151, 3.6, 0), (-9, 142, 2.6, 5), (9, 142, 2.6, 5)):            # the sleeping face, and a lamp in a ring to either side
        for a, b in disc((X0 + u + .5, y + .5), r):
            G.setdefault((a, b, -80), COPPER)
        if u:
            kit.ring(d, (X0 + u, y, -79), 'south', on=FULL | {None})
            G[X0 + u, y, -79] = L + 'capsule_lamp[facing=south]'
    for z, way in ((-80, 'south'), (-84, 'north')):
        kit.ring(17, (X0, RING, z), way, lambda p: p[1] >= FEET)
    plate = [(X0 - 3 + a, 148 + b) for b in range(7) for a in range(7) if 0 < a < 6 or 0 < b < 6]         # labyFlatSlimeDeco, LabyrinthSlimeFaceBlock.CELLS: frame and face in one
    for i, (x, y) in enumerate(plate):
        behind = G.setdefault((x, y, -80), COPPER)                                       # the wall, or the great ring, which goes on behind the plate
        assert (behind in FULL or behind.startswith(L + 'brass_ring_d17')) and (x, y, -79) not in G
        G[x, y, -79] = f'{L}slime_face[cell={i},facing=south]'
    kit.ring(11, (X0, 169, -80), 'south', on=FULL | {None})
    for z, way in ((Z0 + 1, 'south'), (Z0 - 1, 'north')):                                 # SR2's five bows, measured in the plane of its gate
        kit.bows('z', z, way, ((13, (-82.5, 174.5), 274, 368), (13, (-68.5, 165.5), 114, 199), (9, (-71.5, 171.5), 127, 237), (11, (-79.5, 163.5), 15, 104), (9, (-80.5, 163.5), 8, 112)))
    for d in (17, 11, 5):
        kit.ring(d, (X0, FEET, -80), 'up', lambda p: p[2] >= -79 or p[2] < -84)


def pillars():
    for u in (-12, 12):
        kit.column((X0 + u, -77), FEET, 159)
        for x, z in disc((X0 + u + .5, -76.5), 2.6):                                      # down to the ground
            for y in range(FEET - 1, LOW - 6, -1):
                if (x, y, z) in G:
                    break
                G[x, y, z] = SMOOTH


def fittings():
    """the lamps and the copper pendants before the window, SR2's labyLampHanging01 and labyHanging01 to 05"""
    lamp = [f'{L}hanging_lamp[part={p},rotation=0]' for p in (1, 0)]
    for u, y in ((-11, 163), (-8, 161), (8, 161), (11, 163)):
        kit.strand(X0 + u, y, -78, 'lamp_chain', lamp)
    for u, long, kind, turn in ((-10, 1, 'loop', 1), (-8, 1, 'ring', 0), (-5, 2, 'flower', 1), (-3, 1, 'loop', 2), (-1, 2, 'plate', 0), (4, 2, 'keyhole', 3), (7, 1, 'loop', 1), (9, 1, 'ring', 2)):
        y = next(h for h in range(156, 165) if G.get((X0 + u, h, -80)) == COPPER)
        kit.strand(X0 + u, y - long, -80, 'copper_chain', [f'{L}copper_pendant_{kind}[rotation={turn}]'])


# --- 3 stones, plants ---

def stones():
    lay([(x, z) for x in span(-104, -87) for z in span(-97, -85)], span(158, 173), COURSING)                # labyBlock_Cube03 behind the arch
    lay([(x, z) for x in span(-104, -98) for z in span(-84, -80)], span(158, 173), COURSING)
    for q in box((-93, -91), (135, 146), (-76, -74)) + box((-90, -89), (135, 142), (-74, -73)) + box((-65, -63), (FEET, FEET + 2), (-73, -71)) + box((-64, -63), (FEET + 3, FEET + 3), (-73, -72)):
        if q not in G or G[q] in (ROCK, LILAC):
            G[q] = SMOOTH
    for x, z in disc((-91.5, -84), 4.7):                                                  # the green cap on it, where the topmost tree stands
        for y in span(174, 174 + int(2.6 * (1 - (far(x, z, (-91.5, -84)) / 5) ** 2))):
            if (x, y, z) not in G:
                G[x, y, z] = LILAC


def pillar(feet, into):
    """DreamlandEntryEmitter: a shaft, a ring one sees through, two steps and the round top the light stands on, one's feet on it at `feet`. What would be in the ground is left out"""
    held = dict(G)
    G.clear()
    x0, z0 = PILLAR
    c, corner = (x0 + .5, z0 + .5), L + 'sky_round_corner'
    for y in span(LOW + 1, feet - 9):
        kit.rounded(disc(c, 1.5), y, SMOOTH, corner)
    for a in span(-2, 2):
        for h in span(-2, 2):
            for t in (-1, 0, 1):
                if 1.2 < np.hypot(a, h) < 2.6:
                    G[x0 + a, feet - 6 + h, z0 + t] = SMOOTH
    for y, r in ((feet - 3, 1.5), (feet - 2, 2.6), (feet - 1, 3.3)):
        kit.rounded(disc(c, r), y, SMOOTH, corner)
    into.update({p: v for p, v in G.items() if p[1] > LOW})
    G.clear()
    G.update(held)
    return into


def light():
    """the pillar as it stands at first. RisingRoute lets it down with the light on it (dream_lifts_70.py): only then a projector can catch the light"""
    c = (PILLAR[0] + .5, PILLAR[1] + .5)
    kit.rounded(disc(c, 2.6), LOW, COPPER, COPPER + '_round_corner')
    G.update(pillar(UP, {}))


def plants():
    kit.tree('ss_umbrella_tree/umbrella_2', spot((-90, LOW, -73), r=2), (-91.5, -72.5), 4.7, 139, 146, (PURPLE, VIOLET))
    top = spot((-91, 177, -83), r=2)
    kit.tree('ss_umbrella_tree/umbrella_2', top, (-88.5, -81), 5.2, 179, 187, (PURPLE, VIOLET))
    for foot, r, high in (((-61, 160, -70), 4, 11), ((-60, 172, -63), 2.8, 7), ((-67, 156, -52), 2.8, 7)):
        at = spot(foot, r=3, up=14, down=20)
        shape_, at = kit.trunk(at, high - 5, 2 * r)
        kit.tree(shape_, at, (at[0] + .5, at[2] + .5), r, at[1] + high - 5, at[1] + high, (PURPLE, VIOLET))
    for p in parts('fieldsBush0[12]'):
        if p['mid'][1] < 150:
            kit.bush((round(p['mid'][0]), LOW, round(p['mid'][2])), p['wide'], COBALT)
    for p in ((-94, 176, -84), (-88, 176, -87)):
        kit.bush(p, 3, COBALT)
    for kind, p in (('boulder', (-86, LOW, -57)), ('boulder_group', (-80, LOW, -60)), ('boulder_tall', (-96, LOW, -66)), ('boulder', (-88, LOW, -68)), ('pebbles', (-84, LOW, -61)), ('pebbles', (-93, LOW, -56))):
        kit.boulder(kind, p)


def vines():
    """decoFieldsVines in purple: thick over the left shoulder of the arch, some in the window and on the mural, and over the edge of the terrace"""
    kit.clump((-95, 158, -77), (4.6, 2.2, 1.6), 7)
    kit.clump((-99, 160, -79), (2.6, 1.5, 1.3), 9)
    kit.clump((-91, 170, -77), (2.2, 1.6, 1), 6)
    kit.clump((-70, 166, -80), (1.8, 1.4, .8), 4)
    for u, long in ((-12, 4), (-11, 7), (-10, 5), (-9, 2), (5, 3), (6, 5), (7, 2), (10, 6), (11, 4)):
        y = next(h for h in range(FEET, 170) if (X0 + u, h, -79) in G and G[X0 + u, h, -79] == SMOOTH) - 1
        kit.wisteria(X0 + u, y, -79, long)
    edge = sorted((x, z) for (x, y, z), v in G.items() if y == LOW - 1 and v == LILAC and (x, y + 1, z) not in G and any((x + a, y, z + b) not in G and (x + a, y - 1, z + b) not in G for a, b in kit.FLAT) and z > -72)
    for x, z in ((-88, -54), (-82, -53), (-93, -58), (-97, -64)):
        a, b = min(edge, key=lambda c: np.hypot(c[0] - x, c[1] - z))
        d = next(d for d in kit.FLAT if (a + d[0], LOW - 1, b + d[1]) not in G)
        kit.clump((a + d[0], LOW - 1, b + d[1]), (2.6, 1, 1.4), 11)


def fields():
    KEEP.update(((-94, 136, -85), (-92, 136, -86)))                                       # the entry court's wall stands here (dream_entry_court_70.py)
    ground = [(x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR]
    for x, y, z in sorted(ground):
        if random.random() < .12 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- the light's way, checks, files ---

def lens(p):
    """where the light leaves or meets a device whose lower half stands at p"""
    return add(p, (0, 1, 0))


def hard(p):
    return p in G and not any(w in G[p] for w in kit.THROUGH)


def cells(a, b):
    """what a straight line from the middle of a to the middle of b goes through"""
    a, b = np.array(a, float) + .5, np.array(b, float) + .5
    n = int(np.linalg.norm(b - a) * 16)
    return list(dict.fromkeys(tuple(np.floor(a + (b - a) * i / n).astype(int).tolist()) for i in range(n + 1)))


def meets(a, step, b, back=None):
    """does a beam from lens a along `step` end at lens b? RadiantBeamNetwork and BeamSnap: straight on over 48 blocks, or within 16 blocks and 20 degrees;
    `back`: which way a projector at b throws it on, for that takes no beam from the front"""
    d = np.array(b) - a
    for i in range(1, 49):
        q = tuple((np.array(a) + np.array(step) * i).tolist())
        if q == b:
            return True
        if hard(q) or step[0] and step[2] and hard((q[0], q[1], q[2] - step[2])) and hard((q[0] - step[0], q[1], q[2])):
            break
    long = float(np.linalg.norm(d))
    if not 0 < long <= 16 or d @ step / (long * np.linalg.norm(step)) < np.cos(np.radians(20)) - 1e-9 or back and d @ back < 0:
        return False
    return not any(hard(q) for q in cells(a, b) if q not in (a, b))


def solutions(feet):
    """({places where a projector gets the light when the pillar's top is at `feet`}, {those from which it reaches the receiver: which way it faces})"""
    source, orb, east = lens((SOURCE[0], feet, SOURCE[2])), lens(ORB), (1, 0, 0)
    ground = lambda p: G.get(add(p, (0, -1, 0)), '')
    lit, solved = set(), {}
    for p in box((-125, -45), (LOW, UP + 12), (-100, -30)):
        if hard(p) or hard(lens(p)) or not (ground(p) in FULL or 'slab' in ground(p) or 'round_corner' in ground(p)) or not meets(source, east, lens(p)):
            continue
        lit.add(p)
        ways = [(a, 0, b) for a in (-1, 0, 1) for b in (-1, 0, 1) if (a or b) and meets(source, east, lens(p), (a, 0, b)) and meets(lens(p), (a, 0, b), orb)]
        if ways:
            solved[p] = [(a, b) for a, _, b in ways]
    return lit, solved


def build():
    random.seed(8)
    kit.measured(NAME)
    kit.beside('dream_pathway', lambda x, y, z: -106 <= x <= -44 and -104 <= z <= -40)
    KEEP.update(cells(lens((SOURCE[0], DOWN, SOURCE[2])), lens(PROJECTOR)), cells(lens(PROJECTOR), lens(ORB)), [add(p, (0, h, 0)) for p in (PROJECTOR, ORB) for h in (0, 1)])
    KEEP.update((x, y, z) for x, z in disc((PILLAR[0] + .5, PILLAR[1] + .5), 3.8) for y in span(LOW + 1, UP + 2))              # it moves
    terrace()
    floor()
    gate()
    stairs()
    pillars()
    rings()
    stones()
    light()
    fittings()
    kit.trim((ROCK, LILAC, SMOOTH))
    kit.tidy_grass()
    plants()
    vines()
    fields()


def check():
    kit.stands()
    for x in span(X0 - 2, X0 + 2):
        assert all((x, y, z) not in G for y in span(FEET, FEET + 4) for z in span(-83, -81)), ('the door has no room', x)
    up, down = pillar(UP, {}), pillar(DOWN, {})
    assert down == {(x, y - UP + DOWN, z): v for (x, y, z), v in up.items() if y - UP + DOWN > LOW}, 'not the same piece moved down'
    held = dict(G)
    for state, feet, stands in (('up', UP, up), ('down', DOWN, down)):
        for p in up:
            del G[p]
        assert not [p for p in {*stands, (SOURCE[0], feet, SOURCE[2]), lens((SOURCE[0], feet, SOURCE[2]))} if p in G], ('something where the pillar goes', state)
        G.update(stands)
        seen, lost = kit.reach((-90, LOW, -55))
        for what, (x, y, z) in {'the door': (X0, FEET, -78), 'the receiver': (-70, FEET, -73)}.items():
            ok = any(abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= .5 for q in seen)
            log[f"pillar {state}: {'one can walk to' if ok else 'NO WAY TO'} {what}"] += 1
        lit, solved = solutions(feet)
        walk = {(x, int(np.ceil(y)), z) for x, y, z in seen}
        log[f'pillar {state}: places one can walk to'], log[f'pillar {state}: with no way back'] = len(seen), len(lost)
        log[f'pillar {state}: places where a projector gets the light'], log[f'pillar {state}: from which it opens the door'] = len(lit), len(solved)
        if state == 'up':
            assert not solved, ('the door opens before the pillar has come down', solved)       # only on its own top a projector gets the light then
        else:
            assert AIM in solved.get(PROJECTOR, ()) and len(solved) >= 6 and all(p in walk for p in solved), ('the puzzle has no way', solved)
            SOLVED.update(solved)
        G.clear()
        G.update(held)


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellSkyBridgesEntry',
        'build_note': 'scripts/sr2/dream_gate_70.py。SR2 的大門斜 30 度；這裡轉正朝南，門的中間往西移 5 格，正對草台。草台留在 SR2 的位置。笑臉、銅環和光束門才做得圓。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。先放 dream_pathway，再放這一棟。',
        'joints': {'南': '從步道的噴泉飛過來，草台腳高 134，大約 (-90, -54)。', '北': f'光束門後面是入口庭院（第 3 棟），圓地板腳高 {FEET}，到 z -89。'},
        'mechs': [
            {'kind': 'plort_door（光束門，labyrinthDoor）', 'sr2_node': 'Constructs/labyrinthDoor', 'at': (X0, FEET, Z0), 'block': 'mcslime:plort_door[axis=x]', 'width': 5, 'height': 5, 'bronze': True,
             'gate_id': 'labyrinth:dream_gate', 'place_note': '門框 strand_beam_door 已經在 nbt 裡，門的前後兩面都有。'},
            {'kind': 'light_source（光源，DreamlandEntryEmitter）', 'sr2_node': 'Hub_B Constructs/DreamlandEntryEmitter', 'at': SOURCE, 'sr2_centre_mod': [-90.2, 148.3, -59.0], 'block': 'mcslime:light_source[facing=east]',
             'moved_by': f'RisingRoute：柱子連光源往下降 {UP - DOWN} 格，腳高 {UP} → {DOWN}。兩種狀態的方塊見 scripts/sr2/dream_lifts.json（dream_gate）。',
             'place_note': 'SR2 朝東北 45 度，我們的只能朝四個方向，所以朝東。這裡寫的是還沒降下來的位置。'},
            {'kind': 'light_orb（受光球，labyrinthReceiver）', 'sr2_node': 'Constructs/energyBeam_receiver', 'at': ORB, 'sr2_centre_mod': [-66.8, 138.6, -74.4], 'block': 'mcslime:light_orb[activated=false]', 'opens': '光束門',
             'solution': {'radiant_projector': list(PROJECTOR), 'facing': '東北', 'every_place': [list(p) for p in sorted(SOLVED)],
                          'note': f'柱子在上面（腳高 {UP}）時，光從頭頂射過去，只有柱頂接得到，也轉不到受光球。降下來（{DOWN}）之後，把投影器放在樓梯上，朝東北，光會自己吸過去，再吸到受光球。every_place 是解得開的每一格，都走得到。'}},
        ],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '右後方的大方塊 labyBlock_Cube03': '被大拱和入口庭院擋住，等第 3 棟一起看'},
        'decor': {'先用代替品的': '壁畫上的浮雕花紋（現在是銅環和凹凸）、牆上的紫藤（現在是紫色葉子加垂下的 dream_wisteria）'}}


def main():
    build()
    check()
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
