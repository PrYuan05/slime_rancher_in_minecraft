"""Dreamland 18, the temple behind the wind farm (SR2 zoneLabyrinthDreamland_C/cellGardenWing_WindFarm_Temple) at 70%: one low room full of flower pots, with
stone slimes on either side of the aisle, a plort collector on a round step in the south-west, two pipes in the north-west, and the hills over it.

One comes in through the beam door of the wind farm (building 17) in the east and goes out in the west, through a round arch that a discordant wall shuts,
into the cave of the slime sanctuary (building 19).

SR2's temple stands at 45 degrees. The front of building 17 was turned to look due east about its door, and this room is turned with it: `turned()` moves
SR2's objects. The hills stay where SR2 has them, cut off behind the front.

Feet: 189 all through; the collector's step 190. The room is 7 high.
Run from the root of the repo, after dream_windfarm_70.py: python -I scripts/sr2/dream_windfarm_temple_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COPPER, ROCK, LILAC, PURPLE, VIOLET, GLASS, FULL, add, box, span, disc, far, parts
from pipe_lines import Laid

NAME = 'dream_windfarm_temple'
CORNER = L + 'sky_round_corner'
FEET, TOP = 189, 195                                             # the first and the last free row
AXIS = -421                                                      # the aisle's middle row; x and z of the room's cells:
WEST, EAST, NORTH, SOUTH = -460, -445, -434, -407
PILLARS_X, PILLARS_Z = (-458, -447), (AXIS - 4, AXIS + 4)
ARCH = (-464, -461)                                              # the way out in the west; the discordant wall fills its two middle layers
STEP = (-458.5, -407.5)                                          # the round step the collector stands on
COLLECTOR = (-458, 191, -409)
DAIS = (-453, -427)
S2 = .5 ** .5


def turned():
    """SR2's objects as the turned room has them"""
    for p in kit.PARTS:
        dx, dz = (p['lo'][0] + p['hi'][0]) / 2 + 442, (p['lo'][2] + p['hi'][2]) / 2 + 421
        at = {0: -443 + (dx + dz) * S2, 2: -419.7 - (dx - dz) * S2}
        for k, v in at.items():
            half = (p['hi'][k] - p['lo'][k]) / 2
            p['lo'][k], p['hi'][k] = v - half, v + half
        a, b, c = p['look']
        p['look'] = [(a + c) * S2, b, (c - a) * S2]


def inside(x, z):
    """the room's floor: round corners in the west, and in the east two round walls that lead to the door"""
    if x == EAST + 1:
        return abs(z - AXIS) <= 5
    if not (WEST <= x <= EAST and NORTH <= z <= SOUTH):
        return False
    a, c = x + .5, z + .5
    if a < WEST + 4.5 and abs(c - AXIS - .5) > 9.5 and np.hypot(a - WEST - 4.5, abs(c - AXIS - .5) - 9.5) > 4.7:
        return False
    return np.hypot(a - EAST - 1, c - NORTH) > 7 and np.hypot(a - EAST - 1, c - SOUTH - 1) > 6


ROOM = {(x, z) for x in span(WEST, EAST + 1) for z in span(NORTH, SOUTH) if inside(x, z)}


def through(y, z):
    """the round arch in the west: 7 wide, 7 high"""
    return abs(z - AXIS) <= 3 and FEET <= y <= TOP and (y < FEET + 3 or np.hypot(z - AXIS, y + .5 - FEET - 3) < 3.6)


def cave(x, y, z):
    """room for the cave of building 19, and the way to it"""
    return 187 <= y <= 200 and far(x, z, (-480, -436)) < 18 or 187 <= y <= 198 and x < ARCH[0] and x >= -474 and -428 <= z <= -414


# --- the hills ---

def hills():
    big = [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(('areaFieldsHill03', 'areaFieldsHill04'))]
    small = [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith('areaFieldsHill02')]
    every = range(len(kit.PARTS))
    behind = lambda x, z: x < EAST + 1 or z < AXIS - 16          # nothing before the temple's front
    for p, v in kit.rocks(NAME, [i for i in every if i not in big]).items():
        if behind(p[0], p[2]) and p[1] <= 255:
            G[p] = v
    for i in small:                                              # the slender ones that look over the front turn with it
        mid = [(a + b) / 2 for a, b in zip(kit.PARTS[i]['lo'], kit.PARTS[i]['hi'])]
        dx, dz = mid[0] + 442, mid[2] + 421
        first = kit.PARTS[i]['lo'][1] < 190                      # this one stands on the right of the front
        to = (-441, -440) if first else (-446 + (dx + dz) * S2, -419.7 - (dx - dz) * S2)
        sx, sz = round(to[0] - mid[0]), round(to[1] - mid[2])
        for (x, y, z), v in kit.rocks(NAME, [j for j in every if j != i]).items():
            if behind(x + sx, z + sz) and y <= 255:
                G.setdefault((x + sx, y, z + sz), v)
    foot = {(x, z) for x, y, z in G if 196 <= y <= 199}          # under the big hills the rock goes on down and draws in
    xs, zs = zip(*foot)
    x0, z0 = min(xs) - 1, min(zs) - 1
    F = np.zeros((max(xs) - x0 + 2, max(zs) - z0 + 2), bool)
    F[tuple((np.array(list(foot)) - (x0, z0)).T)] = True
    deep = ndimage.gaussian_filter(ndimage.distance_transform_edt(F), 1.5)
    for x, z in foot:
        for y in span(int(197 - 1.15 * deep[x - x0, z - z0]), 197):
            G.setdefault((x, y, z), ROCK)
    for x, y, z in box((WEST - 10, EAST), (166, 199), (NORTH - 8, SOUTH + 6)):       # and round the room there is rock everywhere
        out = np.hypot(max(0, WEST - x), max(0, NORTH - z, z - SOUTH))
        if out <= 5 - max(0, 184 - y) * .6 - max(0, y - 196):
            G.setdefault((x, y, z), ROCK)


# --- the room ---

def wall(x, y, z):
    """stone round the room, with a band of copper along the floor and the ceiling, the corners into the room truly round"""
    out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) in ROOM and (x, z + b) in ROOM]
    beside = any((x + a, z + b) in ROOM for a in (-1, 0, 1) for b in (-1, 0, 1))
    copper = beside and y in (FEET, TOP) and not (x < WEST and abs(z - AXIS) <= 4)
    if len(out) == 1:
        side = {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]
        return f"{COPPER + '_round_corner' if copper else CORNER}[facing={side}]"
    return COPPER if copper else SMOOTH


def shell():
    around = {(x, z) for x in span(ARCH[0], EAST + 1) for z in span(NORTH - 2, SOUTH + 2)}
    for x, z in around:
        for y in span(FEET - 2, TOP + 2):
            if x == EAST + 1 and abs(z - AXIS) <= 5 or x < WEST - 2 and abs(z - AXIS) > 6:
                continue
            if (x, z) in ROOM and FEET <= y <= TOP:
                G.pop((x, y, z), None)
            else:
                G[x, y, z] = SMOOTH if not FEET <= y <= TOP else wall(x, y, z)
    for x, y, z in box((EAST - 1, EAST), (TOP + 1, TOP + 3), (AXIS - 5, AXIS + 5)):    # the door's round frame is 9 high: the ceiling is higher there
        G.pop((x, y, z), None)
        if y == TOP + 3:
            G[x, y, z] = SMOOTH
    for y, z in ((y, z) for y in span(FEET, TOP) for z in span(AXIS - 3, AXIS + 3) if through(y, z)):
        for x in span(*ARCH):
            G.pop((x, y, z), None)
            KEEP.add((x, y, z))
    kit.soffit([(x, y, z) for x in ARCH for y in span(FEET, TOP) for z in span(AXIS - 3, AXIS + 3) if through(y, z)])


def arches():
    """four slim pillars along the aisle, and between them flat arches with round shoulders, along it and across"""
    for x in PILLARS_X:
        for z in PILLARS_Z:
            for y in span(FEET, TOP):
                G[x, y, z] = SMOOTH
    runs = [([(x, z) for x in span(*PILLARS_X)][1:-1], 0, 4) for z in PILLARS_Z] + [([(x, z) for z in span(*PILLARS_Z)][1:-1], 6, 2) for x in PILLARS_X]
    for cells, first, last in runs:                              # the corner piece counts from east by way of north, to where the opening's middle lies
        for x, z in cells:
            G[x, TOP, z] = SMOOTH
        for (x, z), way in ((cells[0], first), (cells[-1], last)):
            G[x, TOP - 1, z] = f'{L}sky_arch_corner[turn={way}]'


def floor():
    for x, z in ROOM:
        soft = far(x, z, (-451, -412.8)) < 4.4 or far(x, z, (-459, -431)) < 5.6 or far(x, z, STEP) < 6.2
        if soft and abs(z - AXIS) > 4:
            G[x, FEET - 1, z] = LILAC


def step():
    """labyPlatform_02 on its copper ring"""
    low, high = ({(x, z) for x, z in disc(STEP, r) if (x, z) in ROOM} for r in (4.1, 2.9))
    for x, z in low - high:
        G[x, FEET, z] = COPPER + '_slab[type=bottom,waterlogged=false]'
    for x, z in high:
        out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) not in high and (x, z + b) not in high and (x + a, z) in ROOM and (x, z + b) in ROOM]
        G[x, FEET, z] = SMOOTH if len(out) != 1 else f"{CORNER}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]"
    KEEP.update(box((COLLECTOR[0] - 1, COLLECTOR[0] + 1), (COLLECTOR[1] - 1, COLLECTOR[1] + 1), (COLLECTOR[2] - 1, COLLECTOR[2] + 1)))
    KEEP.update((x, FEET + h, z) for x, z in disc((-455.5, -411), 1.6) for h in (0, 1))    # one comes up to it here


def windows():
    """labyrinthWindow01, twice in the south wall: two tall narrow panes in one copper frame that stands between the two bands"""
    for x in span(-456, -452):
        for y in span(FEET + 1, TOP - 1):
            G[x, y, SOUTH + 1] = GLASS if x in (-455, -453) and FEET + 2 <= y <= TOP - 2 else COPPER


def pipes():
    """labyPipe01 and labyPipe90_01 in the north-west: one comes down through the ceiling into the floor, one bends into the wall"""
    s = Laid()
    s.straight((-459, FEET, -428), (-459, TOP, -428), rings=(FEET, TOP))
    s.straight((-455, TOP, -432), (-455, TOP, -432), rings=(TOP,), axis=1)
    s.piece('elbow', (-455, TOP - 1, -432), '-y', '-x')
    s.straight((-458, TOP - 3, -432), (-461, TOP - 3, -432), rings=(-459,))
    G.update(s)
    G.pop((-461, TOP - 3, -432), None)                           # the pipe is open inside
    log['pipe cells'] += len(s)


def statues():
    """the five stone slimes on the floor, each looking where SR2's looks"""
    for n, face in ((1, 'laughing'), (2, 'smiling'), (3, 'sleeping'), (4, 'startled'), (6, 'cracked')):
        p, = parts(f'ruinSlimeStatue0{n}')
        x, z = (int(np.floor(p['mid'][k])) for k in (0, 2))
        y, z = FEET, max(NORTH + 1, z)
        if n == 4:
            (x, z), y = DAIS, FEET + 1
            kit.rounded(disc((x + .5, z + .5), 2.3), FEET, SMOOTH, CORNER)
        turn = round(np.degrees(np.arctan2(-p['look'][0], p['look'][2])) / 22.5) % 16
        assert (x, y, z) not in G and G.get((x, y - 1, z)) in FULL, ('no floor for the stone slime', face, x, y, z, G.get((x, y, z)))
        G[x, y, z] = f'mcslime:ruin_slime_statue_{face}[pose=floor,rotation={turn}]{{id:mcslime:ruin_slime_statue,Scale:{round(p["size"][1], 1)},Tilt:0}}'
        KEEP.update((a, y + h, c) for a, c in disc((x + .5, z + .5), 1.9) for h in (0, 1, 2) if (a, y + h, c) != (x, y, z))
        log['stone slimes'] += 1


def small_things():
    kit.staffs()
    kit.hangings(lambda p: True, TOP + 1)
    done = []
    for p in sorted(parts('mesh_labyPottery0[1-4]'), key=lambda p: -p['size'][1]):
        x, z = p['mid'][0], p['mid'][2]
        at = int(np.floor(x)), FEET, int(np.floor(z))
        if (at[0], at[2]) not in ROOM or abs(at[2] - AXIS) < 3 or any(abs(a - x) + abs(b - z) < 1.7 for a, b in done):
            continue
        done.append((x, z))
        shape = 'tall' if p['size'][1] > 1.1 else 'round' if p['size'][1] > .75 else 'low'
        kit.pot(shape, at, random.choice(('dream', 'dream', 'pink', 'blue')))
    for p in parts('rockFields(Grp)?0[1-9].*', lambda p: p['wide'] > 1):
        kit.boulder('pebbles', (int(np.floor(p['mid'][0])), FEET, int(np.floor(p['mid'][2]))))


# --- all of it, checks, files ---

def build():
    random.seed(18)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_windfarm', lambda x, y, z: x < -400 and z < -370)
    for p in kit.NEAR:
        del G[p]
    hills()
    for p in [p for p in G if cave(*p)]:
        del G[p]
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    shell()
    kit.hollow()
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the wind farm'] += 1
        del G[p]
    G.update(kit.NEAR)
    turned()
    floor()
    step()
    windows()
    arches()
    pipes()
    statues()
    small_things()
    kit.no_pits(shut=False)
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < (.3 if y == FEET - 1 else .09) and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


def lone():
    return [p for p in kit.bumps() if p not in kit.NEAR and not any(G.get(add(p, d)) == GLASS for d in kit.SIX)]


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    seen, lost = kit.reach((-436, FEET, AXIS), lambda x, z: -475 < x < -430 and -440 < z < -400)
    for what, (x, y, z) in {'the aisle': (-452, FEET, AXIS), "the collector's step": (-456, FEET + 1, -409), 'the north side': (-455, FEET, -431), 'the south side': (-448, FEET, -411),
                            'the arch in the west': (ARCH[0], FEET, AXIS)}.items():
        near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= .5]
        print(f"{'one can walk' if near else 'NO WAY'} from the great stairs to {what}{' and back' if any(q not in lost for q in near) else ''}")
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = lone()
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])
    holes = [(x, y, z) for x, z in ROOM for y in (TOP + 1,) if (x, y, z) not in G and x < EAST - 1]
    print('holes in the ceiling', holes[:5])
    x, y, z = COLLECTOR
    print('in the collector\'s place', [(p, G[p]) for p in box((x - 1, x + 1), (y - 1, y + 1), (z - 1, z + 1)) if p in G][:4], 'under it', {G.get(p) for p in box((x - 1, x + 1), (y - 2, y - 2), (z - 1, z + 1))})


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    middle = [(x, y, z) for x in (ARCH[0] + 1, ARCH[1] - 1) for y in span(FEET, TOP) for z in span(AXIS - 3, AXIS + 3) if through(y, z)]
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_C/cellGardenWing_WindFarm_Temple',
        'build_note': f'scripts/sr2/dream_windfarm_temple_70.py。腳高：室內 {FEET}、收集器的圓台 {FEET + 1}。室內高 7 格。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。先放風車田（第 17 棟），再放這一棟；史萊姆聖所（第 19 棟）放在後面。',
        'joints': {'東': '風車田（第 17 棟）的光束門 (-442,189,-421)。', '西': f'圓拱 x {ARCH[0]}..{ARCH[1]}、z {AXIS - 3}..{AXIS + 3}，被不穩定牆擋住，後面是史萊姆聖所（第 19 棟）的洞。'},
        'mechs': [
            {'kind': '不穩定牆（Discordant Wall）', 'sr2_node': 'Constructs/Discordant Wall', 'block': 'mcslime:unstable_wall', 'cells_mod': [list(p) for p in middle], 'at': (ARCH[0] + 1, FEET, AXIS), 'opens': '往史萊姆聖所（第 19 棟）'},
            {'kind': 'shadow_plort_collector（寶石收集器）', 'sr2_node': 'objLabyShadowPlortCollector / ShadowPlortDial', 'at': COLLECTOR, 'facing': 'east', 'block': 'mcslime:shadow_plort_collector[claimed=false,facing=east,fill=0,small=true]',
             'links_to': '待查（SR2 檔案沒寫開什麼）', 'place_note': '3×3×3，主格在正中間，站在圓台上（腳高 190）。SR2 的正面朝東北 41 度，方塊只有四個方向，先朝東。'}],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime')},
        'decor': {'石雕史萊姆': '五個都放在地上：laughing、smiling、sleeping、startled（在小圓台上）、cracked，大小和朝向照 SR2。', '改過的': ['整間跟著第 17 棟的門面轉 45 度，朝正東。', '往聖所的洞因此要改成先往西、再往北彎（第 19 棟）。', '上面的大岩山留在 SR2 的位置，切齊在門面後面；門面右邊的瘦岩石移到 (-441,-440)。'],
                  '代用品': ['兩扇窄窗用銅框和圓頂玻璃。', '角落的粗管用 labyrinth_pipe_med（深色，SR2 是綠鏽色）。']}}


def main():
    build()
    check()
    print(dict(log))
    G.update(kit.NEAR)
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
