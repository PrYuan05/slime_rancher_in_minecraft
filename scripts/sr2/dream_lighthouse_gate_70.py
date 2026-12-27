"""Dreamland 20, the gate of the lighthouse (SR2 zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseGate) at 70%: a floating hill with a lawn, a great
round tower on its southern edge and a wall across its upper ledge with a barred gate in it; behind the gate a round floor looks west over the void.

One flies over from the switch hut (building 6). Two lights have to reach the two orbs on the lawn, then the gate sinks. In the middle of the lawn stands a
pillar with a geyser on its platform, out of reach; the hut's floor button lets it down.
SR2's wall runs 15 degrees askew; here it runs due north and south, and so do the half arches on it and the round drum they hold up.

Feet: the lawn 143, the round floor in the west 144, the tower's step 145, the ledge with the gate 152, the geyser's platform 156 (let down: 150), the two
pillars 159 and 160, the wall's top 171. What the game puts there is in dream_lighthouse_gate_mechs.json.
Run from the root of the repo, after dream_switch_hut_70.py: python -I scripts/sr2/dream_lighthouse_gate_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, PURPLE, VIOLET, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_lighthouse_gate'
CORNER, BAND = L + 'sky_round_corner', COPPER + '_round_corner'
LAWN, LEDGE, DECK, STEP = 143, 152, 144, 145                     # feet
TOWER, FOOT = (-232.5, -85.5), (-232.5, -91.5)                   # the great round tower and the wide round step it stands on
WEST = (-250.5, -102.5)                                          # the round floor behind the gate
WALL = (-239, -238, -237)                                        # the wall across the ledge
GATE = -105                                                      # the middle of the gate along the wall, where two cells meet
DRUM = (-237.5, -123.5)                                          # the round drum the half arches hold up
GEYSER = (-221, -111)                                            # the pillar with the geyser on it: its middle cell
UP, DOWN = 156, 150                                              # the feet on its platform
PILLARS = {'north': ((-233, -123), 159), 'south': ((-226, -97), 160)}
BED = (-220.5, -120.5)
SOURCES = {'west': (-210, 144, -133), 'north': (-219, LAWN, -95)}                       # which way each shines
ORBS = {'west': (-229, LAWN, -122), 'north': (-214, LAWN, -103)}
PROJECTORS = {'west': (-222, LAWN, -130), 'north': (-219, LAWN, -98)}                   # one way to solve it
WAYS = {'west': (-1, 0), 'north': (0, -1)}


def room(x, y, z):
    """the way through the wall: five high and as wide as the gate with its frame"""
    return x in WALL and GATE - 3 <= z < GATE + 3 and LEDGE <= y < LEDGE + 6


def tower():
    kit.body(FOOT, ((9.9, 137, STEP - 1),))
    kit.body(TOWER, ((8.75, 110, 149), (8.75, 150, 170), (8.75, 171, 191)))
    for x0, y0, z0, y1 in ((-243, 145, -88, 153), (-243, 156, -88, 164), (-243, 168, -88, 179), (-242, 157, -92, 160), (-247, 151, -85, 154)):       # cut blocks that have slipped down its side
        for p in box((x0, x0 + 3), (y0, y1), (z0, z0 + 3)):
            G[p] = SMOOTH


def round_floor():
    """the floor behind the gate, a bowl of stone in the air, and the cut blocks on it"""
    for y in span(134, DECK - 1):
        r = 12 if y > 140 else 11.2 * np.sqrt(max(0, 1 - ((141 - y) / 8) ** 2))
        kit.rounded(disc(WEST, r), y, SMOOTH, CORNER)
    ring = [c for c in disc(WEST, 11.4) if far(*c, WEST) > 7.4 and 116 < bearing(*c, WEST) < 153]
    for y in span(DECK, DECK + 3):
        kit.rounded(ring, y, SMOOTH, CORNER)
    for x0, z0, w, y1 in ((-250, -112, 4, 152), (-246, -103, 4, 147), (-255, -112, 2, 145)):
        for p in box((x0, x0 + w - 1), (DECK, y1), (z0, z0 + w - 1)):
            G[p] = SMOOTH
    for x, z in disc((-242, -100), 4.2):                         # half a round block at the ledge's foot
        if x < -238:
            lay([(x, z)], span(DECK, 147), SMOOTH)


def wall():
    """the wall with the gate, half a round wall beside it, and the half arches that carry the drum"""
    for z in span(GATE - 5, GATE + 4):
        edge = z in (GATE - 5, GATE + 4)
        for x in WALL:
            lay([(x, z)], span(146, 170), COURSING)
            for y in span(146, 170):
                if edge or y in (169, 170) or y < LEDGE + 8:
                    G[x, y, z] = SMOOTH
    mid = (GATE - 5, 153)                                        # the quarter of a round wall north of it: a thick rim round a thin field
    for z in span(mid[0] - 15, mid[0] - 1):
        for y in span(146, 168):
            r = np.hypot(z + .5 - mid[0], max(0, y + .5 - mid[1]))
            if r < 14:
                for x in span(-240, -236) if r > 10 else WALL:
                    G[x, y, z] = SMOOTH if r > 10 else COURSING
    for z in span(mid[0] - 14, mid[0] - 11):                     # the rim's foot stands on the lawn
        for x in span(-240, -236):
            lay([(x, z)], span(139, 152), SMOOTH)
    for z in span(-119, GATE - 6):                               # half a ring, open to the north, that holds the drum
        for y in span(160, 183):
            if 4.3 < np.hypot(z + .5 + 118, y + .5 - 174) < 8.3:
                lay([(x, z) for x in WALL], (y,), SMOOTH)
    lay([(x, z) for x in WALL for z in span(GATE - 7, GATE - 6)], span(166, 172), SMOOTH)        # no chink between the three of them
    kit.body(DRUM, ((5.8, 168, 181),))
    for z in span(GATE + 5, -92):                                # what is left of the wall between the gate and the tower
        for y in span(140, {0: 158, 1: 158, 2: 157, 3: 157, 4: 157, 5: 156, 6: 156}.get(z - GATE - 5, 155)):
            for x in WALL:
                if (x, y, z) not in G:
                    G[x, y, z] = SMOOTH


def gate():
    """the opening: a deep flat arch with round shoulders, and in the middle of the wall the place of the barred gate, 4 x 4 under a round top"""
    for p in box((WALL[0] - 2, WALL[2] + 2), (LEDGE, LEDGE + 5), (GATE - 3, GATE + 2)):
        if p[0] in WALL or G.get(p) in (ROCK, LILAC):
            G.pop(p, None)
        KEEP.add(p)
    for x in (WALL[0], WALL[2]):
        for z, turn in ((GATE - 3, 6), (GATE + 2, 2)):
            G[x, LEDGE + 5, z] = f'{L}sky_arch_corner[turn={turn}]'
    for y in span(LEDGE, LEDGE + 5):                             # stone round the bars, as SR2's; the two top corners stay empty, the gate draws its round stones there
        for z in span(GATE - 3, GATE + 2):
            if not (GATE - 2 <= z < GATE + 2 and y < LEDGE + 4):
                G[WALL[1], y, z] = SMOOTH
    for p in box((WALL[0] - 3, WALL[2] + 3), (LEDGE - 2, LEDGE - 1), (GATE - 3, GATE + 2)):
        G[p] = SMOOTH
    lay([(WALL[1], z) for z in span(GATE - 2, GATE + 1)], (LEDGE - 1,), COPPER)


def geyser(feet, into):
    """the pillar on the lawn, its platform with the floor at `feet`"""
    held = dict(G)
    G.clear()
    c = (GEYSER[0] + .5, GEYSER[1] + .5)
    if feet > DOWN:
        for y in span(149, feet - 3):
            kit.rounded(disc(c, 1.5), y, SMOOTH, CORNER)
        kit.rounded(disc(c, 2.6), feet - 2, SMOOTH, CORNER)
    lay(disc(c, 2.6), (feet - 1,), SMOOTH)
    ring = disc(c, 3.6)
    kit.rounded(ring, feet - 1, COPPER, BAND)
    lay(disc(c, 2.6), (feet - 1,), SMOOTH)
    into.update(G)
    G.clear()
    G.update(held)
    return into


def pillars():
    c = (GEYSER[0] + .5, GEYSER[1] + .5)
    kit.body(c, ((3.6, 139, 143), (2.6, 144, 147)))
    kit.rounded(disc(c, 2.6), 148, COPPER, BAND)
    G.update(geyser(UP, {}))
    KEEP.update((x, y, z) for x, z in disc(c, 4.4) for y in span(149, UP + 14))       # it moves
    for (x, z), feet in PILLARS.values():
        c = (x + .5, z + .5)
        kit.rounded(disc(c, 3.4), LAWN - 1, SMOOTH, CORNER)
        for y in span(139, feet - 3):
            r = 2.6 if y < LAWN + 2 else 2.3 if y == LAWN + 2 or y > feet - 4 else 1.5
            kit.rounded(disc(c, r), y, SMOOTH, CORNER)
        for a, h in ((a, h) for a in span(-2, 2) for h in span(-2, 2) if np.hypot(a, h) < 2.4):                 # the round plate that shows whether a light has come
            for t in (-1, 0, 1):
                G[x + t, feet - 6 + h, z + a] = SMOOTH
        kit.platform((x, z), 3.6, feet, SMOOTH)
    kit.body(BED, ((2.6, 139, LAWN + 1),))
    lay(disc(BED, 1.9), (LAWN + 2,), ROCK)
    lay(disc(BED, 1.9), (LAWN + 3,), LILAC)


def light():
    """the cells the lights go through: BeamSnap takes hold within 16 blocks and 20 degrees of one of eight directions, a source only of its own"""
    lens = lambda p: np.array(add(p, (0, 1, 0)), float) + .5
    out = []
    for k, way in WAYS.items():
        before = way
        for i, (a, b) in enumerate(((SOURCES[k], PROJECTORS[k]), (PROJECTORS[k], ORBS[k]))):
            d = lens(b) - lens(a)
            ways = [way] if i == 0 else [(u, v) for u in (-1, 0, 1) for v in (-1, 0, 1) if u * before[0] + v * before[1] > 0]
            best = max((d[0] * u + d[2] * v) / np.hypot(u, v) / np.linalg.norm(d) for u, v in ways)
            assert np.linalg.norm(d) <= 16 and best >= np.cos(np.radians(19)), ('the light does not take hold', k, a, b, np.linalg.norm(d), np.degrees(np.arccos(best)))
            for t in np.linspace(0, 1, 400):
                q = tuple(np.floor(lens(a) + t * d).astype(int).tolist())
                if q not in out:
                    out.append(q)
    return out


def stands_free():
    """where the sources, the orbs and the projectors stand"""
    return [add(p, (0, h, 0)) for them in (SOURCES, ORBS, PROJECTORS) for p in them.values() for h in (0, 1)]


# --- floors, walls, fittings, plants ---

def floors():
    for p in parts('decoRuinBlockPath0[1-4].*', lambda p: p['wide'] > 1.6):              # flagstones level with the grass
        w = 2 if p['wide'] < 2.6 else 3
        x, z = (int(round(p['mid'][k] - w / 2)) for k in (0, 2))
        low = int(np.floor(p['lo'][1]))
        cells = [(a, y, b) for a in range(x, x + w) for b in range(z, z + w) for y in (low - 1, low, low + 1) if G.get((a, y, b)) == LILAC and (a, y + 1, b) not in G]
        if len(cells) >= w * w - 1:
            for q in cells:
                G[q] = SMOOTH
            log['flagstones'] += 1
    for k, p in ORBS.items():
        lay(disc((p[0] + .5, p[2] + .5), 1.6), (LAWN - 1,), COPPER)
        G[add(p, (0, -1, 0))] = SMOOTH
    lay(disc((SOURCES['north'][0] + .5, SOURCES['north'][2] + .5), 1.6), (LAWN - 1,), SMOOTH)


def walls():
    kit.rim(WEST, 12, DECK, (44, 116), ((60, 6, 4), (101, 5, 5)))
    kit.rim(WEST, 12, DECK, (153, 166))
    for p in parts('ruinBlockRailing01', lambda p: p['lo'][1] < 143.8 or p['lo'][1] > 150):
        kit.low_wall(p)
    for p in parts('ruinBlock04.*', lambda p: 'trim' not in p['mesh']):
        kit.cube(p, high=2, wide=2, feet=LAWN)
    for p in parts('ruinBlockPile0[34]'):
        x, z = (int(np.floor(p['mid'][k])) for k in (0, 2))
        if any(G.get((x + a, y, z + b), '').startswith(SMOOTH) for a in span(-1, 1) for b in span(-1, 1) for y in span(p['feet'], p['feet'] + 1)):
            log['heaps left out, a wall stands there'] += 1
        else:
            kit.heap(p)


def fittings():
    for x, d, turn in ((WALL[0] - 1, -1, 4), (WALL[2] + 1, 1, 12)):
        for z in (GATE - 4, GATE + 3):                           # labyLamp03, slim lamps on both sides of the gate
            for h in range(3):
                if (x, LEDGE + h, z) not in G:
                    G[x, LEDGE + h, z] = f'{L}niche_lamp[part={h},rotation={turn}]'
                    log['lamps beside the gate'] += h == 0
    for (x, z), feet in PILLARS.values():
        kit.ring(3, (x + 2, feet - 6, z), 'east')
        kit.ring(3, (x - 2, feet - 6, z), 'west')
        KEEP.update(box((x - 4, x + 4), (feet - 8, feet - 4), (z - 2, z + 2)))                      # the plates stay in sight
    kit.slits(TOWER, 8.75, ((-223.9, -91.9), (-225.7, -96.6), (-230.1, -99.7), (-240.2, -96.2), (-242.1, -91.3)), 173)
    kit.staffs()


def plants():
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    for p in parts('rockFields0[1-9].*', lambda p: p['wide'] > 1.5):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.2 and not (p['mid'][0] < -238 and (p['mid'][1] < 150 or p['mid'][2] > -97.5)))
    kit.clump((-240, 155, -96), (1, 1.6, 2.8), 5)                # over the broken wall's edge
    kit.clump((-236, 155, -95), (1, 1.4, 1.8), 4)


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < (.3 if far(x, z, BED) < 2.4 else .1) and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(20)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_switch_hut', lambda x, y, z: x < -196)
    for p in kit.NEAR:
        del G[p]
    KEEP.update(light(), stands_free())
    G.update(kit.rocks(NAME, [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(('labyBlock', 'ruin', 'laby'))]))
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    tower()
    round_floor()
    wall()
    pillars()
    gate()
    for x, y, z in [*light(), *stands_free()]:
        if G.get((x, y, z)) and (x, y, z) not in kit.NEAR:
            del G[x, y, z]
            log['cells taken out of the way of the light'] += 1
    kit.hollow()
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the buildings beside this one'] += 1
        del G[p]
    G.update(kit.NEAR)
    floors()
    walls()
    for p in [*light(), *stands_free()]:
        if p in G and p not in kit.NEAR:
            del G[p]
            log['low walls cut for the light'] += 1
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)
    kit.no_pits(shut=False)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    print('in the way of the light', [(p, G[p]) for p in light() if p in G], 'no ground under', [p for them in (SOURCES, ORBS, PROJECTORS) for p in them.values() if G.get(add(p, (0, -1, 0))) not in FULL])
    for start, name, goals in (((-226, LAWN, -106), 'the lawn', {'the western orb': add(ORBS['west'], (1, 0, 1)), 'the other orb': add(ORBS['north'], (-1, 0, 0)), 'the source': add(SOURCES['north'], (0, 0, 1)), 'its projector': PROJECTORS['north'],
                                                                 "the hut's projector": PROJECTORS['west'], "the tower's step": (-228, STEP, -95)}),
                               ((-234, LEDGE, -105), 'before the gate', {'behind the gate': (-243, LEDGE, -106)}),
                               ((-250, DECK, -103), 'the round floor', {'its northern edge': (-250, DECK, -113)})):
        seen, lost = kit.reach(start)
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
            log[f"from {name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY from {name} to {what}'] += 1
    for a, b, start, goal in (("the hut's western step", 'the lawn', (-210, 144, -131), (-219, LAWN, -127)), ('the lawn', 'the ledge', (-228, LAWN, -108), (-234, LEDGE, -105)), ('the ledge', 'the southern pillar', (-234, LEDGE, -103), (-226, 160, -95)),
                              ('the ledge', 'the northern pillar', (-234, LEDGE, -110), (-233, 159, -121)), ('the round floor', 'behind the gate', (-250, DECK, -103), (-243, LEDGE, -106))):
        log[f'flight from {a} to {b}: {kit.fly(start, goal)} blocks'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    orb = lambda k, sr2, at: {'kind': 'light_orb（受光球）', 'sr2_node': sr2, 'at': ORBS[k], 'sr2_centre_mod': at, 'block': 'mcslime:light_orb[activated=false]', 'opens': '大門：兩顆受光球都亮才開',
                              'solution': {'radiant_projector': PROJECTORS[k], 'note': '離線照 BeamSnap 的 16 格、20 度算過，中間沒有東西擋；沒進遊戲試。'},
                              'gate_id': 'gate:dream_lighthouse_orb_' + ('east' if '(1)' in sr2 else 'west'), 'flag_note': 'RisingRoute.DREAM_LIGHTHOUSE_GATE：兩顆受光球都亮，門才開（推測）。'}
    up, down = geyser(UP, {}), geyser(DOWN, {})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseGate',
        'build_note': 'scripts/sr2/dream_lighthouse_gate_70.py。草地 143，西邊圓台 144，大圓塔的台階 145，大門那一層 152，噴泉柱 156（降下來 150），兩根柱子 159、160，牆頂 171。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放開關小屋（第 6 棟），再放這一棟。',
        'joints': {'東': '開關小屋的西圓台（腳高 144）隔 7 格，用飛的。第一個光源就放在那個圓台上。', '西': '燈塔中塔（第 21 棟）在 15 格外，從西邊圓台（腳高 144）飛過去。'},
        'mechs': [
            {'kind': 'labyrinth_copper_gate（鋼柵門，暫用銅柵門）', 'sr2_node': 'Cliffs/labyDoorSimple_steel', 'at': (WALL[1], LEDGE, GATE + 1), 'sr2_centre_mod': [-236.4, 155.0, -104.3], 'block': 'mcslime:labyrinth_copper_gate[gate=shut,turn=2]',
             'cells': '4 寬 4 高，part = 欄 + 4 × 高，欄從 z -104 往北數；最上面一排的兩端（part 12、15）也要放，圓弧石磚由門自己畫。', 'opens_with': '兩顆受光球都亮（推論：兩根柱子上各有一個受光燈，正好在門的兩邊）',
             'flag': 'gate:dream_lighthouse_gate', 'flag_note': 'RisingRoute.DREAM_LIGHTHOUSE_GATE：兩顆受光球都亮，門才開（推測）。'},
            {'kind': 'light_source（光源）', 'sr2_node': 'Constructs/energyBeamEmitter (1)', 'at': SOURCES['west'], 'sr2_centre_mod': [-210.0, 144.5, -132.3], 'block': 'mcslime:light_source[facing=west]', 'place_note': '在開關小屋的西圓台上。'},
            {'kind': 'light_source（光源）', 'sr2_node': 'Constructs/energyBeamEmitter', 'at': SOURCES['north'], 'sr2_centre_mod': [-218.8, 144.4, -94.8], 'block': 'mcslime:light_source[facing=north]'},
            orb('west', 'Constructs/energyBeamReceiver', [-233.5, 143.8, -124.5]), orb('north', 'Constructs/energyBeamReceiver (1)', [-214.2, 143.8, -103.1]),
            {'kind': 'labyrinth_geyser_small（小噴泉）', 'sr2_node': 'Platform_A/labyGeyser_0', 'at': (GEYSER[0], UP, GEYSER[1]), 'sr2_centre_mod': [-220.6, 156.0, -110.6], 'block': 'mcslime:labyrinth_geyser_small[cell=4,patina=false]',
             'cells': '3×3 一起放：dx、dz 各 -1..1，cell=(dz+1)*3+(dx+1)。', 'moves': '圓台升起時腳高 156，從草地飛不到；開關小屋的地面按鈕按下去以後降到 150（SR2 的 Platform_A_UP、Platform_A_DOWN 差 8.7，換算 6 格）。按鈕開的是它還是大門，不確定。',
             'skip_on_map': True, 'placed_by': 'RisingRoute.DREAM_LIGHTHOUSE_GATE（PR 354）會自己放這座噴泉，也會讓圓台降下來。放機關的時候跳過，不然會有兩座。圓台改了要重跑 scripts/sr2/sinking_platforms.py。',
             'cells_up': len(up), 'cells_down': len(down), 'cells_note': '兩個狀態的方塊由 dream_lighthouse_gate_70.geyser(腳高, {}) 算出來：先清掉升起的那一組，再放降下的那一組。'},
        ],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '雞窩': node('/nestChicken'), '藍莓樹 treeCuberry03': node('treeCuberry03')[:1], '野生作物（地上的小苗）': node('/Dirt'),
                      '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner'), '告示牌 objSign01': node('objSign01')[:1]},
        'decor': {'改過的': ['牆、半圓拱和北邊圓筒原本斜 15 度，改成正南北。', '門和大圓塔中間 SR2 是空的，可以繞過去；這裡補一段斷牆，不然門就沒有用。', '十一扇浮在空中的窗，挑五扇裝到大圓塔的牆上，其他沒做。',
                          '北邊柱子往東移 4 格，才不會卡進拱腳。', '兩顆受光球各移幾格，離牆遠一點。']}}


def main():
    build()
    check()
    print({k: v for k, v in log.items() if v})
    kit.out()
    for n, p in kit.pieces(12):                                  # slivers of rock between this hill and the hut
        if G[p] in (ROCK, LILAC):
            todo = [p]
            while todo:
                q = todo.pop()
                if G.pop(q, None):
                    todo += [add(q, d) for d in kit.SIX if G.get(add(q, d)) in (ROCK, LILAC)]
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
