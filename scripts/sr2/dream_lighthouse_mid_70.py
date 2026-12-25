"""Dreamland 21, the middle tower of the lighthouse (SR2 zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseMidTower) at 70%: a slab of a tower in the sky
with a high thin wall across it and an arched doorway through the wall. South of it a round balcony and a broken landing, north of it a long bridge that goes
west to the lighthouse's landing (building 22). Beside it a stem of rock carries a tilted dish of lawn, held by tilted rings of stone; stone slimes stick
out of the rock. Two round towers stand alone: one with a little pavilion and a smiling slime, one bare, where one lands coming from building 20.

SR2's wall, stairs and bridge run 30 to 38 degrees askew; here they run due east and west. The dish and its rings keep their tilt.
Feet: the landing 140, the balcony 143, the floor by the wall 149, the bridge 143 down to 138, the towers 145 and 154.
Run from the root of the repo, after dream_lighthouse_gate_70.py: python -I scripts/sr2/dream_lighthouse_mid_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, PURPLE, VIOLET, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_lighthouse_mid'
CORNER, BAND = L + 'sky_round_corner', COPPER + '_round_corner'
LAND, ROUND, DECK, LOW = 140, 143, 149, 138                      # feet: landing, balcony, the floor by the wall, the bridge's west end
BASE = ((-295, -271), (-158, -150))                              # the slab of a tower: x, z
WALL = ((-294, -272), (-155, -153))                              # the high wall on it
DOOR = (-284, -279)                                              # the doorway along the wall, 6 wide
BALCONY = (-281, -149)
PIER = ((-280, -277), (-141, -138))                              # what holds the landing up
BRIDGE = (-172, -166)                                            # the bridge's rows
WEST_END, EAST_END = -332, -281
PIERS = ((-322, -320), (-304, -301), (-287, -281))               # the bridge's piers along x; the last one is part of the tower
NORTH_STAIRS, EAST_STAIRS = (-287, -283), (-148, -146)           # x of the stairs from the bridge, z of those from the balcony
BARE, PAVILION = (-277.5, -121.5), (-306, -137)                  # the two round towers
FACES = {1: 'laughing', 2: 'smiling', 3: 'sleeping', 4: 'startled', 6: 'cracked'}
MIDDLE = .45                                                     # RuinStatueMesh.MIDDLE: how high a stone slime's middle is, for one a block wide


def under(d, r):
    """how high an arch with 22.5 degree straight sides is `d` blocks from its foot, r its radius"""
    t = np.radians(np.arange(0, 91, 22.5))
    return float(np.interp(d, r * (1 - np.cos(t)), r * np.sin(t)))


# --- the masses ---

def rings():
    """the tilted rings of stone round the stem of rock, with SR2's copper trims round them"""
    kind = lambda i, what: kit.PARTS[i]['mesh'].startswith(what) and 'Main Nav' in kit.PARTS[i]['path']
    got = {}
    for what in ('labyBlock_Arch_', 'labyTrim_arch01'):
        n = [i for i in range(len(kit.PARTS)) if not kind(i, what)]
        got[what] = set(kit.rocks(NAME, n)) if what.startswith('labyBlock') else trims(n)
    stone, copper = got.values()
    for p in stone:
        G[p] = SMOOTH
    for p in copper:
        on = [q for q in (p, *(add(p, d) for d in kit.SIX if d[1] == 0)) if q in stone]
        if on:
            G[on[0]] = COPPER
            log['copper on the tilted rings'] += 1


def trims(leave):
    spans = np.load(f'{kit.HERE}/{NAME}_rocks.npz')['spans'].astype(int)
    return {(x, y, z) for x, z, y0, y1, _, i in spans[~np.isin(spans[:, 5], leave)].tolist() for y in range(y0, max(y1, y0 + 1))}


def slab_tower():
    (x0, x1), (z0, z1) = BASE
    for p in box((x0, x1), (113, 144), (z0, z1)):
        G[p] = COURSING
    for p in box((x0 - 1, x1 + 1), (145, DECK - 1), (z0 - 1, z1 + 1)):
        G[p] = SMOOTH
    for y, more in ((113, 0), (114, 0), (143, 0), (144, 0)):
        lay([(x, z) for x in span(x0, x1) for z in span(z0, z1)], (y,), SMOOTH)
    for p in box((PIERS[2][0], PIERS[2][1]), (113, 142), (BRIDGE[0] + 1, z0 - 1)):       # the tower's northern arm, under the stairs
        G[p] = SMOOTH if p[1] in (113, 114, 141, 142) else COURSING


def wall():
    (x0, x1), (z0, z1) = WALL
    top = 168
    for x, y, z in box((x0, x1), (DECK, top), (z0, z1)):
        edge = x in (x0, x1) or y >= top - 1 or DOOR[0] - 2 <= x <= DOOR[1] + 2 and y <= DECK + 8
        G[x, y, z] = SMOOTH if edge else COURSING
    for x, y, z in box(DOOR, (DECK, DECK + 6), (z0 - 1, z1 + 1)):
        G.pop((x, y, z), None)
        KEEP.add((x, y, z))
    for z in (z0, z0 + 1, z1):
        for x, turn in ((DOOR[0], 0), (DOOR[1], 4)):
            G[x, DECK + 6, z] = f'{L}sky_arch_corner[turn={turn}]'


def balcony():
    half = lambda r: [c for c in disc(BALCONY, r) if c[1] >= BASE[1][1]]
    for y, r in ((136, 8.6), (137, 9.6), (138, 10.6), (139, 10.6), (140, 10.6), (141, 10.6)):
        kit.rounded(half(r), y, SMOOTH, CORNER)
    kit.rounded(half(10.6), ROUND - 1, COPPER, BAND)
    lay(half(9.5), (ROUND - 1,), SMOOTH)


def landing():
    """the broken floor south of the balcony, on a pier with half an arch to each side"""
    whole = {(x, z) for x in span(-283, -268) for z in span(-143, -128)}
    whole -= {(x, z) for x, z in whole if x > -270 and z > -131 or x > -269 and z < -137 or x < -281 and z > -130 or x < -282 and z > -134 or z > -129 and x > -273}
    lay(whole, (LAND - 2, LAND - 1), SMOOTH)
    (px0, px1), (pz0, pz1) = PIER
    for p in box((px0, px1), (113, LAND - 2), (pz0, pz1)):
        G.setdefault(p, SMOOTH if p[1] < 115 else COURSING)
    for z in span(BASE[1][1] + 1, -129):
        d = z - pz1 - .5 if z > pz1 else pz0 - z - .5 if pz0 - z < 5 else z - BASE[1][1] - .5
        if pz0 <= z <= pz1:
            continue
        r = 8 if z > pz1 else 4
        for y in span(int(np.floor(LAND - 3 - r + under(d, r))), LAND - 3):
            for x in span(px0, px1):
                G.setdefault((x, y, z), SMOOTH)
        OPEN.extend((x, int(np.floor(LAND - 3 - r + under(d, r))) - 1, z) for x in span(px0, px1))


def floor_of(x):
    """the bridge's floor in half blocks at x"""
    return round(np.interp(x, (-311, -290), (2 * LOW, 2 * ROUND)))


def bridge():
    a, b = BRIDGE
    for x in span(WEST_END, EAST_END):
        h = floor_of(x)
        rows = [z for z in span(a, b) if not (x < WEST_END + 3 and (z < a + 2 + (x - WEST_END) % 2 or x == WEST_END and z > b - 2) or x < WEST_END + 5 and z == b)]
        lay([(x, z) for z in rows], span(h // 2 - 2, h // 2 - 1), SMOOTH)
        if h % 2:
            lay([(x, z) for z in rows], (h // 2,), SMOOTH + '_slab[type=bottom]')
        low = h // 2 - 3
        gaps = [(p1, q0) for (_, p1), (q0, _) in zip(PIERS, PIERS[1:]) if p1 < x < q0]
        if gaps:
            (p, q), = gaps
            r = (q - p - 1) / 2
            crown = floor_of((p + q) / 2) // 2 - 3
            low = min(low, int(np.floor(crown - r + 1 + under(min(x - p, q - x) - .5, r))))
        elif x < PIERS[0][0]:
            low = min(low, int(np.floor(LOW - 3 - 7 + 1 + under(min(PIERS[0][0] - x - .5, 7), 7))))
        else:
            low = 116
        for y in span(low, h // 2 - 3):
            for z in span(a + 1, b - 1):
                G.setdefault((x, y, z), COURSING if low == 116 and 117 < y < h // 2 - 5 else SMOOTH)
        OPEN.extend((x, low - 1, z) for z in span(a + 1, b - 1))


def stairs(cells, way, feet, rise, depth=2):
    """straight stairs, a block to a row; cells(k): the cells of row k; way: where they climb to"""
    for k in range(rise):
        for x, z in cells(k):
            G[x, feet + k, z] = f'{SMOOTH}_stairs[facing={way},half=bottom,shape=straight,waterlogged=false]'
            lay([(x, z)], span(feet + k - depth, feet + k - 1), SMOOTH)
            for h in span(1, 4):
                G.pop((x, feet + k + h, z), None)
            KEEP.update((x, feet + k + h, z) for h in span(1, 3))


def all_stairs():
    x0, x1 = NORTH_STAIRS
    z0 = BASE[1][0] - 1 - 6                                      # from the bridge up to the floor by the wall
    for k in range(6):
        for x in span(x0, x1):
            lay([(x, z0 + k)], span(ROUND - 1, ROUND + k), SMOOTH)
    stairs(lambda k: [(x, z0 + k) for x in span(x0, x1)], 'south', ROUND, 6)
    a, b = EAST_STAIRS                                           # from the balcony up to it, along its southern face
    for k in range(6):
        lay([(-280 + k, z) for z in span(a, b)], span(ROUND, ROUND + k), SMOOTH)
    stairs(lambda k: [(-280 + k, z) for z in span(a, b)], 'east', ROUND, 6)
    for p in box((-274, -270), (ROUND, DECK - 1), (a, b)):
        G[p] = SMOOTH
    stairs(lambda k: [(x, -136 - k) for x in span(-279, -275)], 'north', LAND, 3)        # from the landing up to the balcony
    for x in span(-279, -275):
        lay([(x, z) for z in span(-140, -139)], (ROUND - 1,), SMOOTH)
        for z in span(-140, -139):
            KEEP.update((x, ROUND + h, z) for h in range(3))
    for k in range(3):                                           # the dead end in the west, up to the rings
        for z in span(-147, -144):
            for y in span(ROUND, ROUND + k):
                G.setdefault((-289 - k, y, z), SMOOTH)
            if (-289 - k, ROUND + k + 1, z) not in G:
                G[-289 - k, ROUND + k, z] = f'{SMOOTH}_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]'


def round_towers():
    kit.body(BARE, ((4.9, 117, 134), (4.9, 135, 144, 135, 144)))
    lay(disc(BARE, 3.9), (144,), SMOOTH)
    kit.body(PAVILION, ((4.9, 112, 143), (4.9, 144, 153, 144, 153)))
    lay(disc(PAVILION, 3.9), (153,), SMOOTH)
    for x, z in ((-309, -140), (-304, -140), (-309, -135), (-304, -135)):
        for y in span(154, 160):
            G[x, y, z] = SMOOTH + '_wall[up=true,north=none,east=none,south=none,west=none,waterlogged=false]'
    kit.rounded(disc(PAVILION, 4.9), 161, COPPER, BAND)
    lay(disc(PAVILION, 3.9), (161,), SMOOTH)
    kit.dome(PAVILION, 4.9, 162, 4)


# --- low walls, slimes, plants ---

def low_walls():
    kit.rim(BALCONY, 10.6, ROUND, (16, 62), ((40, 4, 4),))
    kit.rim(BALCONY, 10.6, ROUND, (106, 146), ((120, 5, 5),))
    a, b = BRIDGE

    def rail(x, z, floor2, high=3):
        top = floor2 + high
        if (x, floor2 // 2, z) in KEEP:
            return
        lay([(x, z)], span(floor2 // 2, top // 2 - 1), SMOOTH)
        if top % 2:
            G[x, top // 2, z] = SMOOTH + '_slab[type=bottom]'
    for x in span(-306, EAST_END):
        rail(x, a, floor_of(x))
        if x < NORTH_STAIRS[0]:
            rail(x, b, floor_of(x))
    for z in span(a + 1, b):
        rail(EAST_END, z, 2 * ROUND)
    rail(EAST_END + -1, b, 2 * ROUND)
    (x0, x1), (z0, z1) = BASE
    for x in (*span(x0 + 3, NORTH_STAIRS[0] - 1), *span(NORTH_STAIRS[1] + 1, x1 - 3)):   # along the floor by the wall
        rail(x, z0 - 1, 2 * DECK, 2)
    for x in span(x0 + 3, -276):
        rail(x, z1 + 1, 2 * DECK, 2)


def slimes():
    """the stone slimes: one in the pavilion, the others in the rock under the dish, looking down as SR2's do"""
    for p in parts('ruinSlimeStatue0[1-6].*'):
        face, size = FACES[int(p['mesh'][16])], round(p['size'][1], 1)
        look, mid = p['look'], p['mid']
        tilt = round(float(np.degrees(np.arcsin(-look[1])))) if abs(look[1]) > .3 else 0
        turn = round(np.degrees(np.arctan2(-look[0], look[2])) / 22.5) % 16
        if tilt:
            x, y, z = int(np.floor(mid[0])), int(round(mid[1] - MIDDLE * size)), int(np.floor(mid[2]))
        else:
            x, y, z = -306, 154, -138
        for q in box((x - 4, x + 4), (y - 1, y + 8), (z - 4, z + 4)):                    # no stone inside it
            if np.linalg.norm(np.array(q) + .5 - (x + .5, y + MIDDLE * size, z + .5)) < size * .36 and tilt:
                G.pop(q, None)
        G[x, y, z] = f'mcslime:ruin_slime_statue_{face}[pose=floor,rotation={turn}]{{id:mcslime:ruin_slime_statue,Scale:{size},Tilt:{tilt}}}'
        KEEP.update(q for q in box((x - 3, x + 3), (y - 1, y + 5), (z - 3, z + 3)) if q != (x, y, z) and np.linalg.norm(np.array(q) + .5 - (x + .5, y + MIDDLE * size, z + .5)) < size * .6)
        c, d = np.array((x + .5, y + MIDDLE * size, z + .5)), np.array((look[0], look[1], look[2])) if tilt else np.array((0, 0, 1.))
        sight = [tuple(np.floor(c + d * t).astype(int).tolist()) in G for t in np.arange(.5 * size + .6, size + 5, .5)]
        SLIMES.append(((x, y, z), face, size, tilt, turn, 'stone before its face' if any(sight) else 'in sight'))


SLIMES, OPEN = [], []


def fittings():
    for x in (DOOR[0] - 2, DOOR[1] + 2):                         # labyLamp03, slim lamps on both sides of the doorway
        for z, turn in ((WALL[1][0] - 1, 8), (WALL[1][1] + 1, 0)):
            for h in range(3):
                if (x, DECK + h, z) not in G:
                    G[x, DECK + h, z] = f'{L}niche_lamp[part={h},rotation={turn}]'
                    log['lamps beside the doorway'] += h == 0
    kit.staffs()


def plants():
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    for p in parts('rockFields0[1-9].*', lambda p: p['wide'] > 1.5):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.2)


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .08 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(21)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_lighthouse_gate', lambda x, y, z: x < -236)
    for p in kit.NEAR:
        del G[p]
    G.update(kit.rocks(NAME, [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(('laby', 'ruin'))]))
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    rings()
    kit.trim((SMOOTH,))
    slab_tower()
    balcony()
    landing()
    bridge()
    wall()
    all_stairs()
    round_towers()
    kit.hollow()
    kit.soffit(OPEN)
    G.update(kit.NEAR)
    slimes()
    low_walls()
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
    for start, name, goals in (((-275, LAND, -131), 'the landing', {'the balcony': (-283, ROUND, -142), 'the floor south of the wall': (-277, DECK, -151), 'the doorway': (-281, DECK, -154), 'the floor north of the wall': (-280, DECK, -157),
                                                                   'the bridge': (-291, ROUND, -169), "the bridge's west end": (-329, LOW, -168)}),):
        seen, lost = kit.reach(start)
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
            log[f"from {name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY from {name} to {what}'] += 1
    for a, b, start, goal in (("building 20's round floor", 'the bare tower', (-259, 144, -106), (-276, 145, -121)), ('the bare tower', 'the landing', (-277, 145, -124), (-276, LAND, -130)), ('the landing', 'the bare tower', (-276, LAND, -130), (-277, 145, -123)),
                              ('the balcony', 'the pavilion', (-288, ROUND, -142), (-303, 154, -137))):
        log[f'flight from {a} to {b}: {kit.fly(start, goal)} blocks'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])
    print('stone slimes', SLIMES)


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseMidTower',
        'build_note': 'scripts/sr2/dream_lighthouse_mid_70.py。碎平台 140，圓陽台 143，高牆兩側 149，長橋 143 往西降到 138，圓塔 145（光的）、154（有涼亭的）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。和燈塔大門（第 20 棟）沒有共用的格子，先後都可以。',
        'joints': {'東南': '燈塔大門（第 20 棟）的西圓台（腳高 144）→ 光的圓塔（-277.5, -121.5）腳高 145，飛過來；再往北跳下碎平台 140。',
                   '西': f'長橋西端 x {WEST_END}、腳高 {LOW}、中線 z -169，用飛的到燈塔降落台（第 22 棟）。'},
        'mechs': [],
        'not_built': {'史萊姆生成點': node('/nodeSlime'), '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner'), '彩虹火牆 PrismaBarrier（只記中心）': sorted({tuple(round((a + b) / 2) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if 'PrismaBarrierPlane' in p['mesh']}),
                      '斜靠在岩山上的銅圈（直徑 9）': [[-283.3, 142.9, -119.5]], '倒在光圓塔上的兩根細柱': [[-281, 147.5, -119.7], [-279, 145.4, -123]]},
        'decor': {'改過的': ['高牆、樓梯、陽台外的平台和長橋原本斜 30 到 38 度，改成正東西、正南北；圓盤草地和圍著它的石圈照 SR2 保持歪斜。', '長橋 SR2 往東南彎一點，這裡是直的，靠北邊的樓梯接上高牆。']}}


def main():
    build()
    check()
    print({k: v for k, v in log.items() if v})
    kit.out()
    for n, p in kit.pieces(12):                                  # slivers of rock that hang in the air
        if G[p] in (ROCK, LILAC, SMOOTH):
            todo = [p]
            while todo:
                q = todo.pop()
                if G.pop(q, None):
                    todo += [add(q, d) for d in kit.SIX if G.get(add(q, d)) in (ROCK, LILAC, SMOOTH)]
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
