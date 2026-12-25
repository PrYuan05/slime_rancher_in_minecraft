"""Dreamland 1, the pathway (SR2 zoneLabyrinthHub_B/cellDreamlandPathway) at 70%: the row of round platforms from Tower C, the spiral
stairs, the puzzle garden on its round drum with the towers round it, the platform that comes down with the fountain, and SR2's hills.

Laid out of whole shapes (dream_kit.py) with SR2's own measures, not voxelised; only the hills and the terraces come column by column
from dream_pathway_rocks.npz. The third platform of the row stands in Tower E's file and is left out here; the second pillar (the
emitter on the gate's floor) goes with building 2. What the game has to put there is in dream_pathway_mechs.json, not in the nbt.

Run from the root of the repo: python -I scripts/sr2/dream_pathway_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_gate_70 as gate
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, PAVING, COPPER, STEEL, MOSS, ROCK, LOG, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, cell, spot
from pipe_lines import Laid

NAME = 'dream_pathway'
FEET = 113                                                       # the garden
DRUM = (-100.7, -8.3)
STAIRS = (-90.45, 24.25)
TOWER, SOUTH, WEST, EAST = (-126.2, 13.3), (-119, 22.4), (-132.6, -.6), (-87.2, -4.9)
#          middle cell, radius, feet, foot of its pillar
DISCS = [((-41, 29), 5.35, 98, 68), ((-38, 46), 4.55, 102, 73), ((-82, 57), 4.6, 103, 74), ((-86, 29), 5.75, 108, 76)]
LIFT, LIFT_UP, LIFT_DOWN = (-97, -35), 127, 118
SOURCE, PROJECTOR, ORB = (-113, FEET, -12), (-113, FEET, -16), (-100, FEET, -29)


# --- 1 ground ---

def drums():
    """the round bodies: the garden's, dark brick; the towers', in courses, with SR2's rings of smooth stone and of old steel"""
    lay(disc(DRUM, 33.35), span(77, 111), PAVING)
    lay(disc(DRUM, 33.35), (112,), MOSS)
    lay([c for c in disc(DRUM, 33.35) if far(*c, DRUM) > 32.3], (112,), SMOOTH)
    for mid, r, y0, y1 in ((SOUTH, 6.4, 79, 119), (WEST, 6.4, 96, 109), (EAST, 5.3, 113, 123), (TOWER, 10.8, 75, 135)):
        lay(disc(mid, r), span(y0, y1), COURSING)
    for mid, r0, r1, ys, top in ((SOUTH, 4.65, 7, (106, 107), 0), (SOUTH, 4.65, 7, (119, 120), 120), (WEST, 4.6, 6.95, (108, 109), 109), (EAST, 3.8, 5.8, (122, 123), 123)):
        lay([c for c in disc(mid, r1) if far(*c, mid) > r0], ys, SMOOTH)
        if top:
            lay([c for c in disc(mid, r0)], (top,), MOSS)
    lay(disc(TOWER, 9.6), (135,), MOSS)
    lay([c for c in disc(TOWER, 11.7) if far(*c, TOWER) > 9.6], (135,), STEEL)
    lay([c for c in disc(TOWER, 11.7) if far(*c, TOWER) > 10.2], (113,), STEEL)


def windows():
    """labyrinthWindow01: slim windows in frames of old steel, three on either side of the tower"""
    glass = L + 'dome_glass'
    for p in parts('labyrinthWindow01'):
        x, z = p['mid'][0], p['mid'][2]
        a = np.arctan2(z - TOWER[1], x - TOWER[0])
        rim = [c for c in disc(TOWER, 10.8) if any(far(c[0] + d[0], c[1] + d[1], TOWER) > 10.8 for d in FLAT)]
        c = min(rim, key=lambda c: abs((np.radians(bearing(*c, TOWER)) - a + np.pi) % (2 * np.pi) - np.pi))
        for y, state in ((129, STEEL), (130, glass), (131, glass), (132, glass), (133, STEEL)):
            G[c[0], y, c[1]] = state
        log['windows'] += 1


def pipes():
    """labyPipe02: two pipes up from below, bent into the tower's wall"""
    s = Laid()
    s.seat((-138, 118, 11), '-x')
    s.straight((-139, 118, 11), (-139, 118, 11), axis=0)
    s.piece('elbow', (-140, 118, 11), '-x', '-y')
    s.straight((-142, 72, 11), (-142, 115, 11), rings=(74, 88, 102))
    s.seat((-129, 99, 24), '+z')
    s.straight((-129, 99, 25), (-129, 99, 25), axis=2)
    s.piece('elbow', (-129, 99, 26), '+z', '-y')
    s.straight((-129, 52, 28), (-129, 96, 28), rings=(54, 68, 82))
    G.update(s)
    log['pipe cells'] += len(s)
    return s


# --- 2 the way up ---

def row():
    for mid, r, feet, foot in DISCS:
        hole = min(parts('labyPillar_Center02'), key=lambda p: far(*mid, (p['mid'][0], p['mid'][2])))
        axis = 'x' if abs(hole['look'][0]) > abs(hole['look'][2]) else 'z'
        y = kit.ring_pillar(mid, foot, feet - 3, axis)
        kit.round_hole(mid, y, axis)
        kit.platform(mid, r, feet)
        KEEP.update((x, y, z) for x, z in disc((mid[0] + .5, mid[1] + .5), r) for y in range(feet, feet + 3))


def stairs():
    """labyStairsSpiral_r1_90: ten steps of half a block round a quarter, a stone rail on either side"""
    for x, z in disc(STAIRS, 8.6):
        d, a = far(x, z, STAIRS), bearing(x, z, STAIRS)
        if d < 2.8 or not 78 <= a <= 181 or z < 24:
            continue
        top = 108 + .5 * np.clip(np.floor((a - 81.5) / 8.95), 0, 10)
        rail = d < 3.8 or d > 7.55
        if rail and a > 172 and d < 3.8 or rail and far(x, z, (DISCS[3][0][0] + .5, DISCS[3][0][1] + .5)) < 5.3:
            continue
        if rail:
            top += 1
        y = int(np.floor(top))
        for h in range(y - 4, y):
            G[x, h, z] = SMOOTH
        G.pop((x, y, z), None)
        if top > y:
            G[x, y, z] = SMOOTH + '_slab[type=bottom]'
        for h in range(y + 1, y + 5):
            G.pop((x, h, z), None)
        KEEP.update((x, h, z) for h in range(y, y + 4) if not rail)
        log['cells of stairs'] += 1


# --- 3 the ruins ---

def ruins():
    """SR2's cut blocks, walls, broken pillars and fallen stones round the garden"""
    lay([c for c in disc(DRUM, 33.35) if far(*c, DRUM) > 32 and (-111 <= c[0] <= -103 or -99 <= c[0] <= -91) and c[1] < 0], (113, 114), SMOOTH)      # ruinRail01
    lay([c for c in disc((-139.28, -10.4), 13.5) if far(*c, (-139.28, -10.4)) > 12.4 and (bearing(*c, (-139.28, -10.4)) > 316 and bearing(*c, (-139.28, -10.4)) < 340)], (113,), SMOOTH)
    lay([c for c in disc((-123.68, 3.35), 12.7) if far(*c, (-123.68, 3.35)) > 11.6 and 234 < bearing(*c, (-123.68, 3.35)) < 262], (112, 113), SMOOTH)
    for mid, r0, r1, a0, a1 in (((-114, -32.9), 3.4, 5.1, 337, 158), ((-115.15, 17), 4, 5.95, 249, 68)):        # labyBlock_Arch_B_03: the low round kerbs
        lay([c for c in disc(mid, r1) if far(*c, mid) > r0 and (bearing(*c, mid) >= a0 or bearing(*c, mid) <= a1)], (113,), SMOOTH)
        lay([c for c in disc(mid, r0) if G.get((c[0], 113, c[1])) is None], (113,), MOSS)
    lay([(x, z) for x in (-121, -120) for z in span(-4, 4)], span(112, 116), SMOOTH)                                # ruinWall02, before the terrace
    # the tall ruin on the east side: ruinWall01, two CubeArchHalf01 that lean out over it, a block on top
    for q in box((-90, -88), (113, 117), (-26, -17)):
        G[q] = SMOOTH
    for q in box((-93, -88), (118, 121), (-25, -17)):
        G[q] = SMOOTH
    for z in span(-25, -17):                                                             # their arched undersides
        for x, y in ((-93, 118), (-93, 119), (-92, 118)):
            G.pop((x, y, z), None)
        for x, y in ((-93, 120), (-92, 119), (-91, 118)):
            G[x, y, z] = SMOOTH + '_stairs[facing=east,half=top,shape=straight,waterlogged=false]'
    for p in parts('ruinBlock03') + parts('labyBlock_Cube02') + parts('ruinBlock02'):
        if p['path'].startswith('Sector/Solid Filler/ruinBlock03') and p['wide'] > 5 or p['mid'][1] < 111:
            continue                                                                     # the one under the south kerb is the drum's
        kit.cube(p)
    for p in parts('ruinStairsRockRub01'):
        if far(-111, -19, (p['mid'][0], p['mid'][2])) > 3:
            kit.heap(p, COURSING)
    for q in box((-110, -109), (116, 117), (-17, -16)):                                  # that one lies on the cut block: behind it the light has to pass
        G[q] = COURSING
    for p in parts('ruinBlockPile0[234]'):
        kit.heap(p)
    for p in parts('ruinPillar01'):
        x, z = (int(round(p['mid'][k])) for k in (0, 2))
        at = [(x - 1, z - 1), (x, z - 1), (x - 1, z), (x, z)]
        y0 = p['feet']                                                                   # they stand in the terraces' face
        while all(G.get((i, y0 - 1, k)) not in FULL for i, k in at):
            y0 -= 1
        for h in range(6):
            if h in (0, 2, 5):
                lay(at, (y0 + h,), SMOOTH)
            else:
                kit.rounded(at, y0 + h, SMOOTH, L + 'sky_round_corner')
        lamp = min(parts('labyLamp01[bc]'), key=lambda q: far(x - .5, z - .5, (q['mid'][0], q['mid'][2])))
        d = np.array((lamp['mid'][0] - p['mid'][0], lamp['mid'][2] - p['mid'][2]))
        if np.hypot(*d) < 2:
            a, b = max(FLAT, key=lambda f: f @ d)
            i, k = next((i, k) for i, k in at if (i + a, k + b) not in at)
            front = (i + a, y0 + 2, k + b)
            for h in (-1, 0, 1):
                if G.get(add(front, (0, h, 0))) in (ROCK, MOSS):
                    del G[add(front, (0, h, 0))]
            if G.get(front) is None:
                G[front] = f'{L}capsule_lamp[facing={kit.SIDE[a, b]}]'
                log['lamps on pillars'] += 1
        log['broken pillars'] += 1


def lift():
    """the pillar with the hole and its round floor, up as in the scene: labyPillar 1.6 across is the mod's own ringed pillar"""
    mid = (LIFT[0] + .5, LIFT[1] + .5)
    for y in range(FEET, LIFT_UP + 6):
        for x, z in disc(mid, 5):
            if y > FEET or far(x, z, mid) < 2.9:
                G.pop((x, y, z), None)
    kit.rounded(disc(mid, 2.6), FEET, COPPER, COPPER + '_round_corner')
    platform_cells(LIFT_UP, G)
    KEEP.update((x, y, z) for x, z in disc(mid, 6) for y in range(FEET + 1, LIFT_UP + 13))       # it moves: nothing hangs on it
    KEEP.update((x, FEET, z) for x, z in disc(mid, 2.9))


def platform_cells(feet, into):
    """the pillar and the platform with its floor at `feet`"""
    mid = (LIFT[0] + .5, LIFT[1] + .5)
    held = dict(G)
    G.clear()
    kit.platform(LIFT, 4.2, feet)
    lay([c for c in disc(mid, 1.5)], (feet - 2,), SMOOTH)
    layers = [0, 1, *span(10, 16), *span(17, 20)][-(feet - 2 - FEET):] if feet < LIFT_UP else [0, 1, *span(10, 16), 17, 18, 19, 20]
    n = feet - 2 - FEET
    layers = ([0, 1, *span(10, 16)] + [2 + i % 8 for i in range(n - 13)] + [17, 18, 19, 20])[-n:]
    for h, layer in enumerate(layers):
        for (a, b), c in kit.sr2_building.PILLAR_CELLS.items():
            G[LIFT[0] + a, FEET + h, LIFT[1] + b] = f'{L}pillar_ringed[cell={c},layer={layer},turn=0]'
    cells = dict(G)
    G.clear()
    G.update(held)
    into.update(cells)
    return cells


def receiver():
    """the little arch over the light orb on its round base with a copper edge"""
    x, y, z = ORB
    mid = (x + .5, z + .5)
    for c in disc(mid, 2.6):
        G[c[0], y - 1, c[1]] = COPPER if far(*c, mid) > 1.6 else SMOOTH
    for q in box((x - 3, x + 3), (y, y + 5), (z - 2, z + 2)):
        G.pop(q, None)
    for a in (-1, 1):
        for h in (0, 1):
            G[x + a, y + h, z] = SMOOTH + '_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]'
        G[x + a, y + 2, z] = SMOOTH + f"_stairs[facing={'west' if a > 0 else 'east'},half=bottom,shape=straight,waterlogged=false]"
    G[x, y + 2, z] = SMOOTH


def beam():
    """the cells the light runs through: north to the projector, from there slanting north-east to the orb"""
    x, y, z = SOURCE
    line = [(x, y + 1, k) for k in range(z - 1, PROJECTOR[2] - 1, -1)]
    line += [(PROJECTOR[0] + i, y + 1, PROJECTOR[2] - i) for i in range(1, ORB[0] - PROJECTOR[0] + 1)]
    assert line[-1] == (ORB[0], ORB[1] + 1, ORB[2]), line[-1]
    return line


# --- 4 what grows, and small things ---

def trees():
    crowns = parts('labyTree01b?c?_leaves')
    for p in crowns:
        r, lo, hi = max(p['size'][0], p['size'][2]) / 2, int(round(p['lo'][1])), int(round(p['hi'][1])) - 1
        trunk = min(parts('labyTree01[abc]'), key=lambda q: np.linalg.norm(np.array(q['mid']) - p['mid']))
        at = (int(np.floor(trunk['foot'][0])), trunk['feet'], int(np.floor(trunk['foot'][2])))
        if 'branchBush' in p['path']:
            continue                                                                     # a second, lower tuft of the same tree
        shape, foot = kit.trunk(at, lo - at[1], 2 * r)
        if not foot:
            log['no place for a tree'] += 1
            print('no place for a tree', at)
            continue
        tall = max(c[1] for c in kit.SHAPES[shape][1])
        lo = min(lo, foot[1] + tall)
        kit.tree(shape, foot, (p['mid'][0], p['mid'][2]), r, lo, max(hi, lo + 3))


def planting():
    for p in parts('FieldsTree0[123]'):
        kit.cypress(cell(p), round(p['size'][1]), min(p['size'][0], p['size'][2]))
    for p in parts('fieldsBush0[12]'):
        kit.bush(cell(p), p['wide'])


def ivy():
    """decoFieldsVines, where SR2 has them"""
    for p in parts(r'decoFieldsVines(Thin)?\d\d(_0)?'):
        thin = 'Thin' in p['mesh']
        wide = max(p['size'][0], p['size'][2])
        kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])) + 1, int(np.floor(p['mid'][2])), max(2, round(p['size'][1])), 1.4 if thin else max(1.4, wide * .8))


def stones():
    for p in parts('rockFields07') + parts('rockFieldsGrp0[234]') + parts('rockFields06'):
        big = p['size'][1] > 1.75
        kit.boulder('boulder_tall' if p['size'][1] > 3 else 'boulder' if big else 'boulder_group', cell(p))
    for p in parts('decoFieldsRock0[267]') + parts('ruinStairsRockRub03'):
        kit.boulder('pebbles' if p['size'][1] < 1 else 'boulder', cell(p), 3)
    plants = {'mesh_labyPottery01': ('low', 'pink'), 'mesh_labyPottery01B': ('low', 'dream'), 'mesh_labyPottery02': ('round', 'pink'), 'mesh_labyPottery03': ('round', 'dream')}
    for mesh, (shape, plant) in plants.items():
        for p in parts(mesh):
            kit.pot(shape, cell(p), plant)


def statues():
    for p, kind, wide in ((parts('ruinSlimeStatue01')[0], 'laughing', 3.3), (parts('ruinSlimeStatue02')[0], 'smiling', 3.2)):
        at = spot(cell(p), lambda q: q not in G and G.get(add(q, (0, -1, 0))) in FULL, r=1)
        yaw = np.degrees(np.arctan2(-p['look'][0], p['look'][2]))
        G[at] = f"mcslime:ruin_slime_statue_{kind}[pose=floor,rotation={int(round(yaw / 22.5)) % 16}]{{id:mcslime:ruin_slime_statue,Scale:{wide},Tilt:0}}"
        KEEP.update(box((at[0] - 1, at[0] + 1), (at[1], at[1] + 3), (at[2] - 1, at[2] + 1)))
        log['statues'] += 1


def lamps():
    for p, (x, y, z), turn in ((parts('labyLamp04')[0], (-91, FEET, -21), 4), (parts('labyLamp04', lambda q: q['lo'][1] < 110)[0], (-89, 108, 26), 14)):
        for h in range(4):
            G.pop((x, y + h, z), None)
            G[x, y + h, z] = f'{L}arch_lamp[part={h},rotation={turn}]'
        KEEP.update(box((x - 1, x + 1), (y, y + 3), (z - 1, z + 1)))
        log['standing lamps'] += 1


def garden():
    """the paved way through the grass, and the flowers"""
    level = kit.way((-96, FEET, 22), [(-113, -14), (-102, -31), (-97, -31)])
    for x, z in level:
        if G.get((x, FEET - 1, z)) == MOSS:
            G[x, FEET - 1, z] = PAVING
    log['cells of the paved way'] = len(level)
    KEEP.update((x, y, z) for x, z in level for y in (FEET, FEET + 1))
    KEEP.update(box((SOURCE[0] - 1, SOURCE[0] + 1), (FEET, FEET + 2), (SOURCE[2] - 1, SOURCE[2] + 1)))
    KEEP.update(beam())


def fields():
    top = [p for p, v in G.items() if v in (MOSS, kit.LILAC) and add(p, (0, 1, 0)) not in G]
    kit.flowers([p for p in top if p[1] == FEET - 1 and far(p[0], p[2], DRUM) < 33], .7)
    kit.flowers([p for p in top if p[1] != FEET - 1 and FEET - 4 < p[1] < 137 and p[0] < -86], .22)
    kit.flowers([p for p in top if p[1] < FEET - 3 or p[1] > 136 or p[0] >= -86], .02)


# --- 5 the lists ---

def lists():
    """what the game has to put there, how the puzzle goes together, what SR2 has there and we do not"""
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key(p)})
    return {
        'sr2_cell': 'zoneLabyrinthHub_B/cellDreamlandPathway',
        'build_note': 'scripts/sr2/dream_pathway_70.py 照 SR2 的圓台、圓柱和旋轉梯的尺寸砌；山丘和草台地由 dream_pathway_rocks.npz 一格一格排，裡面是空的，外殼兩格。樹是模組自己的樹種。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'南': '從塔 C 飛過來。圓台依序是 (-41, 98, 29)、(-38, 102, 46)、塔 E 的圓台（在塔 E 的檔案裡，這裡沒有重放）、(-82, 103, 57)、(-86, 108, 29)，然後走旋轉梯上花園。',
                   '北': '噴泉把人送到夢境大門（第 2 棟）的地板，腳高 134，大約 (-90, -54)。那根有發射器的柱子站在大門的地板上，跟第 2 棟一起做。',
                   '山': '大山丘伸進第 2 棟的範圍；放的時候先放這一棟，再放第 2 棟。'},
        'mechs': [
            {'kind': 'light_source（光源，labyrinthEmitter）', 'sr2_node': 'Constructs/energyBeam_emitter', 'at': SOURCE, 'sr2_centre_mod': [-113.2, 112.6, -12.1], 'block': 'mcslime:light_source[facing=north]',
             'place_note': 'SR2 朝 (0.57, -0.82)，也就是北偏東 35 度；我們的只能朝四個方向，所以朝北。光從上半格（y 114）射出去。'},
            {'kind': 'light_orb（受光球，labyrinthReceiver）', 'sr2_node': 'Constructs/energyBeam_receiver', 'at': ORB, 'sr2_centre_mod': [-99.5, 113.2, -29.1], 'block': 'mcslime:light_orb[activated=false]',
             'opens': '升降台降下來', 'gate': 'gate:dream_pathway_platform', 'gate_note': '放進地圖時把受光球的 GateId 設成這個，圓台（RisingRoute.DREAM_PATHWAY）就會降。', 'solution': {'radiant_projector': list(PROJECTOR), 'note': '玩家把光源投影器放在這一格，轉向東北（45 度），光就會沿 y 114 射進受光球。整條線離線檢查過是空的。'}},
            {'kind': 'lift_platform（升降台 DreamlandEntryBooster）', 'sr2_node': 'Constructs/DreamlandEntryBooster', 'at': (LIFT[0], LIFT_UP, LIFT[1]), 'sr2_centre_mod': [-96.6, 127.4, -34.4],
             'state_in_nbt': f'升起（圓台地板的腳高 {LIFT_UP}）', 'after_puzzle': f'降下（腳高 {LIFT_DOWN}）', 'sr2_drop': 9.7,
             'cells_down': '柱子和圓台兩個狀態的方塊由 dream_pathway_70.platform_cells(feet) 算出來：先清掉 x -102..-92、z -40..-30、y 113..127 裡升起的那一組，再放降下的那一組。',
             'moved_by': 'RisingRoute.DREAM_PATHWAY（PR 354）：降 9 格，噴泉降到定位才噴。圓台改了要重跑 scripts/sr2/sinking_platforms.py。'},
            {'kind': 'labyrinth_geyser_small（小噴泉）', 'sr2_node': 'Constructs/DreamlandEntryBooster/labyGeyser', 'at': (LIFT[0], LIFT_DOWN, LIFT[1]), 'sr2_centre_mod': [-96.5, 127.4, -34.4],
             'block': 'mcslime:labyrinth_geyser_small[cell=4,patina=false]', 'cells': '3×3 一起放：dx、dz 各 -1..1，cell=(dz+1)*3+(dx+1)；mod／struct 是降下以後的中心格。升起時在腳高 ' + str(LIFT_UP) + '，玩家搆不到。',
             'reach_note': '降下以後圓台地板還是比花園高 5 格，要用噴射背包或從旁邊的高石台（腳高 122）跳過去，和 SR2 一樣。',
             'skip_on_map': True, 'placed_by': 'RisingRoute.DREAM_PATHWAY（PR 354）會自己放這座噴泉。放機關的時候跳過，不然會有兩座。',
             'target_y': 134, 'place_note': '站上去會被噴到大門那一層，再用噴射背包往北飛約 15 格。'},
        ],
        'not_built': {
            '寶箱': [{'sr2': 'Loot/nodeCrate', 'mod': m} for m in node(lambda p: '/nodeCrate' in p['path'])],
            '史萊姆生成點': [{'sr2': 'Slimes/nodeSlime', 'mod': m} for m in node(lambda p: '/nodeSlime' in p['path'])],
            '資源點': [{'sr2': 'Resources/' + p['path'].split('/')[2], 'mod': [round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])]} for p in {q['path'].split('/')[2]: q for q in kit.PARTS if q['path'].startswith('Sector/Resources')}.values()],
            '進度屏障 PrismaBarrier（SR2 用來擋還沒開放的區域）': [{'mod': m} for m in node(lambda p: 'PrismaBarrierPlane 0 A' in p['mesh'])]},
        'decor': {'石雕史萊姆': '大笑 ×1、微笑 ×1，都是裝飾，不吃 plort', '先用代替品的': '塔上的細長窗（現在是銅鏽框和圓頂玻璃）、受光球的小拱門（現在是石牆柱和樓梯）、牆上的半圓花盆（沒有放）'}}


def build():
    random.seed(7)
    kit.measured(NAME)
    G.update(kit.rocks(NAME))
    for x, y, z in [p for p in G if gate.room(*p)]:                                      # building 2 stands here
        del G[x, y, z]
        if (x, y - 1, z) in G and not gate.room(x, y - 1, z):
            G[x, y - 1, z] = gate.level_of(y - 1)
    log['rock cells'] = len(G)
    kit.tidy_grass()
    rock = {p: v for p, v in G.items() if p[1] >= FEET}                                  # the terraces stand on the garden's floor
    drums()
    G.update(rock)
    windows()
    stairs()
    row()
    ruins()
    receiver()
    lift()
    kit.hollow()
    pipes()
    lamps()
    statues()
    kit.no_pits()
    garden()
    trees()
    planting()
    stones()
    ivy()
    kit.no_pits()                                                                        # and once more, now that trees stand in the ways
    fields()


def check():
    kit.stands()
    assert not kit.check_pits.pits(G), kit.check_pits.pits(G)
    line = beam()
    for p in line[:-1]:
        assert p not in G or any(w in G[p] for w in kit.THROUGH), ('in the way of the light', p, G[p])
    for p in (SOURCE, add(SOURCE, (0, 1, 0)), PROJECTOR, add(PROJECTOR, (0, 1, 0)), ORB, add(ORB, (0, 1, 0))):
        assert p not in G, ('a mechanism has no room', p, G[p])
    up, down = platform_cells(LIFT_UP, {}), platform_cells(LIFT_DOWN, {})
    hit = [(p, G[p]) for p in down if p in G and p not in up and p[1] > FEET]
    assert not hit, ('the lowered platform hits something', hit[:10])
    air = [(LIFT[0] + a, y, LIFT[1] + b) for a in (-1, 0, 1) for b in (-1, 0, 1) for y in range(LIFT_DOWN, LIFT_DOWN + 22)]
    assert all(p not in G or p in up for p in air), ('in the way of the fountain', [p for p in air if p in G and p not in up][:10])
    seen, lost = kit.reach((-86, 108, 29))
    for what, (x, y, z) in {'the garden': (-96, 113, 21), 'the light source': (-113, 113, -14), 'the projector': PROJECTOR, 'the orb': (-101, 113, -27), 'the lift': (-97, 113, -31)}.items():
        ok = any(abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= .5 for q in seen)
        log[f"{'one can walk to' if ok else 'NO WAY TO'} {what}"] += 1
    log['places one can walk to'], log['with no way back'] = len(seen), len(lost)
    low = [q for q in lost if q[1] >= 105]
    if low:
        print('no way back from', len(low), sorted(low)[:20])
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20]])
    odd = kit.bumps()
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def main():
    build()
    check()
    print(dict(log))
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
