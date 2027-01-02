"""The Prisma Core's hall at 70% (SR2 zoneLabyrinthCoreBase), to sr2_bld/core_hall*.nbt.

core_hall_shape.npz holds the design the user has seen: a grid laid from SR2's measured circles and heights, and the place of every stone,
spring, flower and vine. Its axis runs through the middle of cell 0,0; +x is the way in, +z Gigi's room, -x the wall of pipes.
Here it is turned so that one comes in from the south, set in the great ball behind the long road's portal, and laid in the mod's blocks.

Its files all have the same corner:
  core_hall        the hall as one finds it: bare stone, springs, pipes, Gigi's window. No lamp in the hall, as in SR2; one in Gigi's room
  core_hall_core, core_hall_core_after   the core itself, splashed and round: prisma_core_body.py makes them, after this one
  core_hall_after  what changes when the core is purified: grass, flowers, vines, the hidden lights at 15 (「淨化後才長」)

Run from the root of the repo: python -I scripts/sr2/core_hall_70.py [--out=<folder>]
"""
import collections
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [HERE, os.path.join(HERE, '../../docs/art_spec_v7/labyrinth')]
import numpy as np
import garden_70 as garden
import gen_gigi_window as gigi_window
import mod_trees
import sr2_building
import ww_corridor_70
from tower_a_70 import G, log, L

OUT = 'src/main/resources/data/mcslime/structure/sr2_bld'
MID = (60, 112, -540)                                          # where the design's 0,0,0 lies: the long road's portal has its feet at 114, as here
AIR, WALL, SEAM, PAVE, RIM, DECK, STEP, CORE, PORTAL, GLASS, STEEL, LAMP, BRASS, PIPE = range(14)
GRASS = 25
SMOOTH, COPPER = f'{L}sky_smooth', f'{L}sky_copper_band'
STATE = {WALL: SMOOTH, SEAM: f'{L}sky_coursing', PAVE: f'{L}sky_paving', RIM: COPPER, DECK: SMOOTH, STEP: SMOOTH, BRASS: COPPER, STEEL: garden.STEEL}
WAYS = ('north', 'east', 'south', 'west')
STEPS = ((0, -1), (1, 0), (0, 1), (-1, 0))
CORE_CELLS, AFTER, LIGHTS = {}, {}, []
at = lambda x, y, z: (MID[0] - int(z), MID[1] + int(y), MID[2] + int(x))      # the design's cell in the mod
way = lambda t: WAYS[(t + 1) % 4]                                            # a side of the design (0 north) in the mod
FIGHT = json.load(open(os.path.join(HERE, '../../src/main/resources/data/mcslime/labyrinth/core_fight.json'), encoding='utf-8'))


def read():
    f = np.load(os.path.join(HERE, 'core_hall_shape.npz'))
    return f['hall'], f['lo'], json.loads(f['things'].tobytes())


def hall(grid, lo):
    """the grid's stone; what the design only hints at (window, pipes, shower's ring) is laid below"""
    for i in np.argwhere(grid > 0):
        k = int(grid[tuple(i)])
        p = tuple((i + lo).tolist())
        if k == GRASS:
            AFTER[at(*p)] = 'mcslime:rainbow_grass_block[snowy=false]'
            k = PAVE if p[1] == 1 else DECK
        if k == CORE:
            if p[1] >= 2:
                CORE_CELLS[p] = 'minecraft:barrier'
            else:
                G[at(*p)] = STATE[PAVE if p[1] == 1 else WALL]
        elif k == PORTAL and p[0] > 0:
            x, y, z = at(*p)
            G[x, y, z] = f'{L}prism_curtain[axis=x,col={-x % 8},lit=true,row={(p[1] - 2) % 8},side=false]'
        elif k in STATE and not (p[0] < -26 and k in (BRASS,)):
            G[at(*p)] = STATE[k]


def stairs(grid, lo):
    """the two great stairs round to the balcony go up by half steps; the straight one over in the west has real stairs"""
    for x in range(-33, 34):
        for z in range(-33, 34):
            r, a = np.hypot(x, z), abs(np.degrees(np.arctan2(z, x)))
            if not (22 <= r < 32.5 and 17 <= a <= 48 and abs(z) > 9):
                continue
            tall = 11 - (a - 17.5) * np.pi / 180 * 27 / 1.15
            col = [y for y in range(2, 13) if grid[x - lo[0], y - lo[1], z - lo[2]] in (STEP, WALL, RIM)]
            if not col or (a >= 38 and tall < 5.5):
                continue                                                                       # the ring platform's own
            top = min(11., max(1.5, np.ceil(2 * tall) / 2))
            edge = r < 23.2
            for y in range(2, 13):
                p = at(x, y, z)
                if y <= int(top):
                    G[p] = COPPER if edge and y == int(top) == top else SMOOTH
                elif y == int(top) + 1 and top % 1:
                    G[p] = f'{L}sky_copper_band_slab[type=bottom,waterlogged=false]' if edge else f'{L}sky_smooth_slab[type=bottom,waterlogged=false]'
                else:
                    G.pop(p, None)
            log['great stairs, columns'] += 1
    for k in range(5):
        for z in range(-4, 5):
            G[at(-17 - k, 2 + k, z)] = f'{L}sky_smooth_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]'


# --- Gigi's window: SR2's three lobes and the bell inside them, one model of its own (gen_gigi_window.py) ---
gigi_window.draw()
OPEN = set(gigi_window.CELLS)                                                                # alike on both sides of the middle
PIECES = [c for c in gigi_window.CELLS if gigi_window.els[c]]                                # in the order of the block's cells


def brass(d, middle, facing):
    """a whole brass frame, laid with the waterworks' own helper: {cell: state}"""
    ww_corridor_70.G.clear()
    ww_corridor_70.ring(d, middle, facing)
    out = dict(ww_corridor_70.G)
    ww_corridor_70.G.clear()
    return out


def window():
    out = lambda x, y: min(np.hypot(x - a, y + .5 - b) - r for a, b, r in gigi_window.LOBES)       # how far a cell's middle lies outside the lobes
    room_behind = lambda x, y: abs(x) <= 10 and 7 <= y <= 17
    for x in range(-13, 14):
        for y in range(2, 22):
            for z in range(27, 46):
                p = at(x, y, z)
                room = room_behind(x, y) and 33 <= z <= 42
                if y <= 6:
                    if z >= 30 and abs(x) <= 11 and z <= 43:
                        G[p] = f'{L}sky_paving' if y == 6 and z >= 33 else SMOOTH
                elif z <= 32 and ((x, y) in OPEN or z == 32 and room_behind(x, y) and out(x, y) < .9 if z >= 31 else out(x, y) < .9):   # the glass goes on behind the frame: no corner of stone shows askew
                    G.pop(p, None)
                    if z == 32:
                        G[p] = f'{L}dome_glass'
                elif room:
                    G.pop(p, None)
                elif p in G and z <= 32 or 31 <= z <= 33 or z >= 33 and abs(x) <= 11 and y <= 18 and z <= 43:
                    if z >= 33 or p in G or np.hypot(x, z) >= 31 and y < 19:
                        G[p] = SMOOTH
    for x in range(-11, 12):                                                                 # the sill
        G[at(x, 6, 31)] = COPPER
    for n, (x, y) in enumerate(PIECES):                                                      # x to the right as seen from the hall
        G[at(-x, y, 31)] = f'{L}gigi_window[cell={n},facing=east]'
    for part in (0, 1):
        G[at(0, 16 + part, 38)] = f'{L}ring_lamp[part={part},rotation=4]'


def gigi_tree():
    """the one tree of SR2's hall: labyTree01b in Gigi's room, there before the core is purified too, 5.2 high, 3.4 to 4 wide, at (-9.3, 44.2) with
    fieldsBush02 beside it. Our room ends at 42, so it stands in the same corner, up against the walls"""
    keep = {at(x, y, z) for x in range(-3, 4) for y in range(7, 18) for z in range(33, 43)}      # Gigi, their lamp and the way to them
    t = mod_trees.plant(G, 'ball', at(-7, 7, 40), 5, wide=4, keep=keep)
    log['trees'] += t is not None
    print("Gigi's tree", t and (t['foot'], len(t['leaves'])))
    for x, y, z in ((-9, 7, 42), (-10, 7, 42), (-10, 7, 41), (-9, 7, 41), (-10, 8, 42)):
        G.setdefault(at(x, y, z), 'mcslime:rf_cypress_leaves' + mod_trees.STATE)


# --- the wall where the five zones' pipes meet, and the two pipes up to the shower ---
def thin(p, axis, angle='straight', ring=False):
    G[p] = f'{L}pipe_thin[angle={angle},axis={axis},ring={str(ring).lower()}]'


def five_pipes():
    x, y, z = at(-28, 13, 0)                                                                 # the wall is behind it, north
    for a in range(-4, 5):
        for b in range(-4, 5):
            if np.hypot(a, b) < 3.4:
                G[x + a, y + b, z - 1] = f'{L}dome_glass'
    G.update(brass(7, (x, y, z), 'south'))
    for k in range(4, 8):
        for q, axis, angle in ((((x, y + k, z)), 'y', 'straight'), ((x - k, y, z), 'x', 'straight'), ((x + k, y, z), 'x', 'straight'),
                               ((x - k + 1, y - k + 1, z), 'x', 'slope_pos'), ((x + k - 1, y - k + 1, z), 'x', 'slope_neg')):
            if q not in G:
                thin(q, axis, angle, k == 5)
    for (a, b), hue in zip(((0, 8), (8, 0), (7, -7), (-7, -7), (-8, 0)), ('yellow', 'light_blue', 'magenta', 'purple', 'lime')):
        G[x + a, y + b, z] = f'minecraft:{hue}_stained_glass'


def run(points):
    """a pipe from point to point of the design; a steel box at every corner until there are elbows that turn this way"""
    for a, b in zip(points, points[1:]):
        p, q = np.array(at(*a)), np.array(at(*b))
        n = int(abs(q - p).max())
        d = (q - p) // n
        axis = 'xyz'[int(np.argmax(abs(d) * (1, .5, 1)))] if abs(d).sum() > 1 else 'xyz'[int(np.argmax(abs(d)))]
        angle = 'straight'
        if abs(d).sum() > 1:
            up = d if d[1] > 0 else -d
            angle = 'slope_pos' if (up[2] < 0 if axis == 'z' else up[0] > 0) else 'slope_neg'
        for k in range(1, n):
            c = tuple((p + d * k).tolist())
            if c in G:
                log['pipe cells in stone'] += 1
                continue
            thin(c, axis, angle, k % 5 == 2)
    for c in points[1:-1]:
        G[at(*c)] = garden.STEEL


def pipes():
    run([(22, 6, -20), (22, 25, -20), (13, 34, -20), (13, 34, 0), (7, 40, 0), (2, 40, 0)])
    run([(-27, 6, 12), (-27, 25, 12), (-12, 40, 12), (-12, 40, 0), (-2, 40, 0)])
    for x, z in ((0, 12), (0, -12), (-12, 0)):                                               # SR2 has a slime's face on each of these
        G.update(brass(7, at(x, 7, z), 'up'))


# --- what lies and grows on it ---
def things(items):
    sides = lambda w: ','.join(f'{s}={str(s == w).lower()}' for s in ('east', 'north', 'south', 'up', 'west'))
    for name, x, y, z, turn, _ in items:
        name, _, part = name.partition('/')
        p = at(x, y, z)
        where, short = AFTER, name.replace('labyrinth_', '')
        if name == 'labyrinth_geyser_small':                                                 # where one fills the tank in the last battle: fight()
            assert [x, y, z] in FIGHT['water_stands'], (x, y, z)
            continue
        if 'boulder' in name:
            where, state = G, f'mcslime:{name}[facing={way(turn)},part={part}]'
        elif 'pebbles' in name:
            where, state = G, f'{L}violet_pebbles'
        elif short == 'ivy':
            state = f'{L}ivy[{sides(way(turn))},tip={str(part == "tail").lower()}]'
        elif 'tall_grass' in name:
            state = f'mcslime:rainbow_tall_grass[half={"lower" if name.endswith("bottom") else "upper"}]'
        else:
            state = 'mcslime:' + name.replace('poppy_0', 'poppy').replace('poppy_1', 'poppy')
        if p in G:
            log[f'no room for {short.split("_")[-1]}'] += 1
            continue
        where[p] = state
    slab = [p for p in AFTER if 'grass_block' in AFTER[p] and 'sky_paving' not in G.get(p, '') and G.get(p) != SMOOTH]
    for p in slab:
        del AFTER[p]
    for p in [p for p, v in AFTER.items() if ('grass' in v or 'poppy' in v or 'flower' in v) and 'block' not in v and 'upper' not in v]:
        if 'grass_block' not in AFTER.get((p[0], p[1] - 1, p[2]), ''):
            del AFTER[p]
            AFTER.pop((p[0], p[1] + 1, p[2]), None) if 'tall_grass' in AFTER.get((p[0], p[1] + 1, p[2]), '') else None
            log['plants without ground'] += 1


def fight():
    """the last battle's machines, where core_fight.json has them (CoreFightGround.machines lays them the same way), and free room for what it brings"""
    for x, y, z in FIGHT['water_stands']:
        p = at(x, y, z)
        for i in range(9):
            G[p[0] + i % 3 - 1, p[1], p[2] + i // 3 - 1] = f'mcslime:core_water_stand[part={i}]'
        log['water stands'] += 1
    for intake in FIGHT['intakes']:
        t = WAYS.index(intake['facing'])
        a, c = STEPS[(t - 1) % 4]                                                            # to the right of who stands before it
        x, y, z = intake['at']
        for k in range(3):
            for h in range(4):
                p = at(x + a * k, y + h, z + c * k)
                assert p not in G, f'an intake in {G[p]} at {p}'
                G[p] = f'mcslime:core_plort_intake[facing={way(t)},lit=false,part={h * 2 + k},want=none]' if k < 2 else f'mcslime:core_plort_gauge[facing={way(t)},fill=0,part={h}]'
    x, y, z = FIGHT['sprinkler']
    for p in [(x + a, b, z + c) for a in range(-5, 6) for b in range(y - 7, y + 1) for c in range(-5, 6) if np.hypot(a, c) < 5]:      # the design's column only shows where it hangs
        G.pop(at(*p), None) if 'pipe' not in G.get(at(*p), '') else None
    G[at(x, y, z)] = 'mcslime:core_sprinkler[barrier=false,powered=false]'
    for x, y, z in FIGHT['growths']:
        for p in [at(x + a, y + b, z + c) for a in (-1, 0, 1) for b in (0, 1) for c in (-1, 0, 1)]:
            assert p not in G, f'a growth in {G[p]} at {p}'
            if p in AFTER:                                                                   # nothing grows there when it is purified: a battle can be fought again
                del AFTER[p]
                log['plants where a growth comes'] += 1
    (x0, y0, z0), (x1, y1, z1) = FIGHT['exit']['from'], FIGHT['exit']['to']                  # nor in the way out, which a battle shuts, nor before an intake
    free = [(x, y, z) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1) for z in range(z0, z1 + 1)]
    for intake in FIGHT['intakes']:
        (a, c), (x, y, z) = STEPS[WAYS.index(intake['facing'])], intake['at']
        b, d = STEPS[(WAYS.index(intake['facing']) - 1) % 4]
        free += [(x + a * o + b * k, y + h, z + c * o + d * k) for o in (0, 1, 2, 3) for k in (0, 1, 2) for h in (0, 1, 2, 3)]
    for p in [at(*q) for q in free]:
        if AFTER.pop(p, None):
            log['plants in the way'] += 1


def lights():
    """SR2's hall is lit by the core alone: hidden lights a block under its skin, six or more apart"""
    solid = set(CORE_CELLS)
    near = lambda p: [(p[0] + a, p[1] + b, p[2] + c) for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))]
    skin = {p for p in solid if any(q not in solid for q in near(p))}
    for p in sorted(p for p in solid - skin if any(q in skin for q in near(p))):
        if all(sum(abs(a - b) for a, b in zip(p, q)) >= 6 for q in LIGHTS):
            LIGHTS.append(p)
    for p in LIGHTS:
        CORE_CELLS[p] = 'minecraft:light[level=13,waterlogged=false]'
        AFTER[at(*p)] = 'minecraft:light[level=15,waterlogged=false]'


def write_list(lo, size):
    """core_hall_mechs.json: how it is turned, what the game has to put there, what is not built"""
    spot = lambda *p: {'mod': list(at(*p)), 'struct': [a - b for a, b in zip(at(*p), lo)]}
    out = {
        'building': 'core_hall', 'sr2_cell': 'zoneLabyrinthCore/zoneLabyrinthCoreBase', 'origin_mod_y100': lo, 'size': size, 'scale': .7,
        'files': {'core_hall': '剛進來的樣子：石頭、噴泉、水管、琪琪的窗', 'core_hall_core': '核心本體，淨化前濺開的樣子：一顆心臟方塊、看不見的外皮和藏在裡面的光（等級 13）。由 prisma_core_body.py 產生',
                  'core_hall_core_after': '核心本體，淨化後浮著的圓核心（光 15）。不用另外放：心臟方塊看到迷宮淨化了，會照這個檔案自己換',
                  'core_hall_after': '淨化後才放上去的：草、花、藤蔓，藏在核心裡的光變 15。只放在空氣格和自己的地板上；玩家放的方塊不要蓋掉'},
        'place_note': '三個檔案的低角相同。設計稿的中心 (0,0,0) 在 mod (60,112,-540)，轉 90 度，進門朝南；整棟藏在長路大球（中心 (58.5,149.5,-540)，半徑 102）裡，從長路的傳送面進出，高度對齊傳送面（腳高 114）。',
        'mechs': [{'kind': '傳送面（7×7 稜鏡光幕，已經在 nbt 裡），對到長路的傳送門 x 57–63、腳高 114、z -438', **spot(31, 2, 0)},
                  {'kind': '琪琪站的位置（玻璃房裡），跟琪琪說話開戰、給 Nullifier 藍圖', **spot(0, 7, 35)},
                  {'kind': '說話的位置（窗前）', **spot(0, 7, 29)},
                  {'kind': '核心本體的中心（地板高）；心臟方塊在 core_hall_core.nbt 裡', **spot(0, 2, 0)},
                  {'kind': 'Prisma 兌換站（玻璃房旁邊，還沒放）', **spot(12, 7, 27)}],
        'undecided': ['現在核心裡的五座小共鳴器和戰鬥用的能量管線要放哪裡', '琪琪玻璃房的入口：SR2 進得去嗎，不確定，現在是封起來的'],
        'needs_models': ['琪琪的窗格：鐘形弧線現在用 d9 金環拼，左右兩個接點差約半格，要一個整體模型', '圓盤上的史萊姆臉圖案 ×3', '水管的直立彎頭：現在轉角用鋼塊',
                         '五區水管牆：現在是簡化的細管，SR2 是粗的黃銅管；五個彩色端點現在用原版染色玻璃'],
        'biome': '光影要的底光和顏色在 核心大廳_光影.md，只動核心這區的 biome；草色要改成青綠，動手前先問協調 session',
    }
    with open(os.path.join(OUT, 'core_hall_mechs.json'), 'w', encoding='utf-8', newline='') as f:
        f.write((json.dumps(out, ensure_ascii=False, indent=1) + '\n').replace('\n', '\r\n'))


# --- can one walk it ---
THIN = ('ivy', 'grass[', 'grass', 'poppy', 'flower', 'ring_lamp', 'brass_ring', 'pebbles', 'curtain', 'water_stand')
PLACES = {'the portal': (29, 2, 0), 'the battle floor': (15, 2, 12), 'the ring platform': (0, 7, 27), 'before the window': (0, 7, 29), 'the balcony': (26, 12, 0), 'the inner ring': (-13, 7, 0),
          'the other side': (0, 7, -27), 'before the pipes': (-26, 7, 0)}


def height(p):
    v = G.get(p) or ('barrier' if p in BLOCKED else None)
    if v is None or 'grass_block' not in v and any(t in v for t in THIN):
        return 0
    return .5 if 'slab[type=bottom' in v else 1


def reach(start):
    seen, line = {start}, collections.deque([start])
    while line:
        x, y, z = line.popleft()
        for a, c in STEPS:
            for h in range(int(y) + 1, int(y) - 5, -1):
                t = height((x + a, h, z + c))
                if t:
                    f = h + t
                    if f <= y + 1.01 and not any(height((x + a, n, z + c)) for n in range(int(np.ceil(f)), int(np.ceil(f)) + 2)):
                        n = (x + a, f, z + c)
                        if n not in seen:
                            seen.add(n)
                            line.append(n)
                    break
    return seen


BLOCKED = set()


def check():
    BLOCKED.update(at(*p) for p in CORE_CELLS)
    for start in ('the portal', 'the ring platform', 'the balcony'):
        got = {(p[0], round(p[1]), p[2]) for p in reach(at(*PLACES[start]))}
        for name, p in PLACES.items():
            q = at(*p)
            ok = any((q[0] + a, q[1] + b, q[2] + c) in got for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1))
            print(start, 'to', name, 'yes' if ok else 'NO WAY')


def build():
    grid, lo, items = read()
    hall(grid, lo)
    stairs(grid, lo)
    window()
    gigi_tree()
    five_pipes()
    pipes()
    for x in (-6, 6):                                                                        # a hole one block wide behind the fallen stone
        for y in (2, 3):
            G.setdefault(at(x, y, -21), SMOOTH)
    things(items)
    fight()
    lights()
    check()


def main():
    opt = dict(a[2:].partition('=')[::2] for a in sys.argv[1:] if a.startswith('--'))
    build()
    out = opt.get('out', OUT)
    core = {at(*p): v for p, v in CORE_CELLS.items() if at(*p) not in G}
    whole = np.array(list(G) + list(core) + list(AFTER))
    lo, hi = whole.min(0), whole.max(0)
    for name, cells in (('core_hall', G), ('core_hall_after', AFTER)):
        sr2_building.write_structure(np.zeros(tuple(hi - lo + 1), 'u1'), os.path.join(out, name + '.nbt'), {tuple((np.array(p) - lo).tolist()): v for p, v in sorted(cells.items())}, True)
        print(name, len(cells), dict(collections.Counter(v.split('[')[0].split(':')[1] for v in cells.values()).most_common(12)))
    if 'out' not in opt:
        write_list(lo.tolist(), (hi - lo + 1).tolist())
    print('origin', lo.tolist(), 'size', (hi - lo + 1).tolist(), dict(log), 'lights', len(LIGHTS))


if __name__ == '__main__':
    main()
