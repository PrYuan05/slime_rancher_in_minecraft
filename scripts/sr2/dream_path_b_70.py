"""Dreamland 13, path B of the garden wing (SR2 zoneLabyrinthDreamland_C/cellGardenWing_PathB) at 70%: a round court behind a gate under a purple hedge, and
beyond it a wide round floor with a high round terrace on its edge, tied to three slim pillars by bridges.

From the wide gap in the garden hall's outer row of arches (building 8) a bridge leads to the gate. Before the gate winding stairs go down to the road and
the great floor; in the court other stairs wind up to the high terrace. The round house on the terrace is solid, its dome and the platform over the broken
tower beside it are for those who fly.

Feet: the bridge and the court 143, the road and the great floor 136, the terrace and the pillars 149, the tree's bed 151, the dome 163, the platform 167.
What the game puts there is in dream_path_b_mechs.json.
Run from the root of the repo, after dream_garden_hall_70.py: python -I scripts/sr2/dream_path_b_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, LILAC, PURPLE, VIOLET, COBALT, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_path_b'
CORNER, BAND = L + 'sky_round_corner', COPPER + '_round_corner'
COURT, FLOOR, TERRACE, HOUSE = (-199.5, -309.5), (-218.5, -361.5), (-208.5, -347.5), (-199.5, -345.5)
R = {COURT: 12.6, FLOOR: 23.8, TERRACE: 12.6, HOUSE: 6.5}
FEET = {COURT: 143, FLOOR: 136, TERRACE: 149}
BED, SECOND = (-207.5, -322.5), (-203.5, -323)                   # the great tree's bed on its round pillar, and the one behind it
POSTS = {'west': (-243.5, -350.5), 'north': (-222.5, -371.5), 'east': (-189.5, -373.5)}
UP = (-211.5, -319.5)                                            # what the stairs to the terrace wind round
GATE = (-206.9, -300.3)                                          # the middle of the gate; it stands across the bridge, which runs at 45 degrees


def body(mid, rows):
    """a round body, row by row: (radius, first, last, copper rows)"""
    for r, y0, y1, *copper in rows:
        cells = disc(mid, r)
        for y in span(y0, y1):
            band = y in copper
            kit.rounded(cells, y, COPPER if band else SMOOTH if y in (y0, y0 + 1, y1 - 1, y1) else COURSING, BAND if band else CORNER)


def masses():
    body(FLOOR, ((17.4, 92, 132), (23, 132, 132), (23.8, 133, 135, 133, 135)))
    body(TERRACE, ((7.7, 98, 131), (12.6, 131, 148, 138, 146)))
    body(HOUSE, ((5.5, 107, 135), (6.5, 136, 159, 155, 159), (7, 136, 138), (7, 149, 151)))
    kit.dome(HOUSE, 6.6, 160, 3.4)
    body((-195.5, -342.5), ((3.2, 104, 148),))                   # the broken tower beside the house: its drums have slipped, some hang on the house only
    for mid, r, y0, y1 in (((-194.5, -341.5), 2.6, 149, 149), ((-193.5, -341.5), 2.6, 152, 155), ((-194, -341), 2.6, 157, 159), ((-193.5, -341.5), 2.6, 161, 164)):
        body(mid, ((r, y0, y1),))
    for y in (165, 166):                                         # the last one is a wide thin plate
        kit.rounded(disc((-192.5, -341.5), 4), y, SMOOTH, CORNER)
    lay(disc((-192.5, -341.5), 2.6), (166,), LILAC)
    body(COURT, ((6, 88, 133), (12.4, 134, 140), (12.6, 141, 142)))
    body((-197.5, -321.5), ((4, 132, 142),))
    body(BED, ((4, 135, 137), (3.6, 138, 141), (4, 142, 142), (3, 143, 149, 147)))
    body(SECOND, ((4, 139, 147), (2.6, 148, 148)))
    kit.platform((-204, -323), 3.6, 150, LILAC)
    kit.platform((-208, -323), 4.2, 151, LILAC)
    for name, mid in POSTS.items():
        low = {'west': 103, 'north': 136, 'east': 109}[name]
        body(mid, ((2.5 if name == 'north' else 2.3, low, 143), (2.6, 144, 147, 145)))
        kit.platform((int(np.floor(mid[0])), int(np.floor(mid[1]))), 3.6, 149, LILAC)


def beam(through, way, half, ends, trim=0):
    """a bridge at the terrace's height with half an arch under either end. through: a point of its middle line; way: its direction in whole steps, so that
    its sides step evenly; ends: the two round bodies (middle, radius) it goes between; trim: so much narrower on its broken side near the far end"""
    n = np.hypot(*way)
    a, b = way[0] / n, way[1] / n
    line = np.arange(-40, 40, .05)
    on = lambda s: (through[0] + a * s, through[1] + b * s)
    s0 = max(s for s in line if np.hypot(on(s)[0] - ends[0][0][0], on(s)[1] - ends[0][0][1]) < ends[0][1])
    s1 = min((s for s in line if s > s0 and np.hypot(on(s)[0] - ends[1][0][0], on(s)[1] - ends[1][0][1]) < ends[1][1]), default=None)
    assert s1, ('a bridge that ends nowhere', through)
    for x in span(int(min(on(s0)[0], on(s1)[0])) - 8, int(max(on(s0)[0], on(s1)[0])) + 8):
        for z in span(int(min(on(s0)[1], on(s1)[1])) - 8, int(max(on(s0)[1], on(s1)[1])) + 8):
            dx, dz = x + .5 - through[0], z + .5 - through[1]
            s, v = dx * a + dz * b, -dx * b + dz * a
            if not s0 - 2 < s < s1 + 2 or not -half < v < half - (trim if s > (s0 + s1) / 2 else 0):
                continue
            for y in (147, 148):
                if (x, y, z) not in G or y == 148 and G[x, y, z] not in (COPPER, LILAC):
                    G[x, y, z] = SMOOTH
            if abs(v) < 1.3:
                for t in (s - s0, s1 - s):                       # the arch: its foot against the wall, its crown under the bridge
                    for y in span(137, 146) if -1 < t < 6 else ():
                        if ((6 - t) / 4.6) ** 2 + ((y - 137) / 8.6) ** 2 >= 1 and (x, y, z) not in G:
                            G[x, y, z] = SMOOTH
    log['bridges'] += 1


def road(x, z):
    """the way from the foot of the stairs to the great floor: how far to the side of its eastern wall, one across for two along"""
    return ((x + .5 + 215.3) * 2 - (z + .5 + 332.2)) / 5 ** .5


def ways():
    for x in span(-222, -198):                                   # the bridge from the garden hall
        for z in span(-306, -284):
            v = (x + z + 1 + 506.6) / 2 ** .5
            if abs(v) < 4.6 and far(x, z, COURT) > 12:
                lay([(x, z)], (141, 142), SMOOTH)
                if abs(v) < 3.7 and far(x, z, COURT) < 21:
                    G[x, 140, z] = SMOOTH
    kit.winding(COURT, 12.6, 17.4, (209, 146), 136, 7, rails=(0, .9), beyond=0)
    for x in span(-236, -203):
        for z in span(-346, -312):
            v, west = road(x, z), -9.4 if z < -334 else -8.2 if z < -328 else -7.6
            if west < v < .6 and far(x, z, FLOOR) > 23 and far(x, z, COURT) > 12.6 and (far(x, z, COURT) > 17.4 or bearing(x, z, COURT) >= 209) and 6 * x + 5 * z < 6 * -220 + 5 * -321.7 + 80 \
                    and (x + 220.5) * 6.1 - (z + 321.7) * 5 > 0:
                lay([(x, z)], (134, 135), SMOOTH)
    beam((-221, -347.7), (-6, -1), 2.4, ((TERRACE, 12.6), (POSTS['west'], 2.6)))
    beam((-217.5, -363.3), (-1, -2), 2.4, ((TERRACE, 12.6), (POSTS['north'], 2.6)))
    beam((-197.6, -365.2), (1, -1), 2.4, ((TERRACE, 12.6), (POSTS['east'], 2.6)))
    beam((-198.8, -327.4), (1, 2), 3.6, ((TERRACE, 12.6), ((-197.5, -321.5), 4)), 1.6)
    for x, z in disc(UP, 17.4):                                  # the bridge ends where the stairs begin
        if far(x, z, UP) >= 13 and -29 < (bearing(x, z, UP) + 180) % 360 - 180 < 20:
            for y in (147, 148):
                G.pop((x, y, z), None)
    kit.winding(UP, 13, 17.4, (20, -29), 143, 6, beyond=0)
    kit.whole_corners()


def gate():
    """the arch at the end of the bridge, and the hedge that grows over it"""
    for x in span(-218, -194):
        for z in span(-312, -288):
            a, b = x + .5 - GATE[0], z + .5 - GATE[1]
            t, d = abs(a + b) / 2 ** .5, abs(a - b) / 2 ** .5
            for y in span(143, 149):
                if d < 1.2 and t < 4.7 and (t > 2.5 or y > 145 and np.hypot(t, y - 145.5) > 2.6 or y > 147):
                    G[x, y, z] = SMOOTH
            top = 153 - max(0, t - 4) * .55
            for y in span(143, 153):
                if d < 1.5 and t < 7.6 and (t > 4.7 or y > 149) and y < top and (x, y, z) not in G and (y > 143 or G.get((x, 142, z)) in FULL):
                    G[x, y, z] = PURPLE if (x * 3 + y * 5 + z * 7) % 11 < 8 else VIOLET
            if d < 1.6 and t < 2.4:
                KEEP.update((x, y, z) for y in span(143, 147))


def floors():
    """the great floor is paved outside a copper ring and sand inside it; sand in the court and on the terrace too, with SR2's larger flagstones level with it"""
    free = lambda x, y, z: G.get((x, y - 1, z)) in FULL and (x, y, z) not in G
    for x, z in disc(FLOOR, 23):
        if free(x, 136, z):
            G[x, 135, z] = SMOOTH if far(x, z, FLOOR) > 16.8 else COPPER if far(x, z, FLOOR) > 15.8 else LILAC
    for mid, y in ((COURT, 143), (TERRACE, 149)):
        for x, z in disc(mid, 11.2):
            if free(x, y, z):
                G[x, y - 1, z] = LILAC
    for p in parts('decoRuinBlockPath0[1-4]', lambda p: p['wide'] > 1.75):
        w = 2 if p['wide'] < 2.6 else 3
        x, z = (int(round(p['mid'][k] - w / 2)) for k in (0, 2))
        low = int(np.floor(p['lo'][1]))
        cells = [(a, y, b) for a in range(x, x + w) for b in range(z, z + w) for y in (low - 1, low) if G.get((a, y, b)) == LILAC]
        if len(cells) >= w * w - 1:
            for q in cells:
                G[q] = SMOOTH
            log['flagstones'] += 1


CUBES = (54, 97, 165, 192, 227, 251, 283, 311)                   # stone blocks on both sides of every gap in the terrace's wall


def walls():
    keep = {p: v for p, v in G.items() if p[1] in (143, 144, 145, 146) and far(p[0], p[2], UP) > 12.9 and far(p[0], p[2], UP) < 17.5 and p[2] < -314}
    kit.rim(COURT, 12.6, 143, (157, 106), ((100, 7, 5), (56, 9, 5), (6, 11, 6), (30, 5, 4), (300, 8, 5), (333, 13, 8), (262, 6, 4)))
    G.update(keep)
    kit.rim(FLOOR, 23.8, 136, (133, 14))
    kit.rim(TERRACE, 13.5, 136, (140, 236))                      # a low wall round the terrace's foot
    kit.rim(TERRACE, 13.5, 136, (299, 322))
    for turns in ((97, 165), (192, 227), (251, 283), (311, 340)):
        kit.rim(TERRACE, 12.6, 149, turns, (), tuple((a, 4) for a in CUBES if a in turns))
    kit.rim(TERRACE, 12.6, 149, (46, 54), (), ((54, 4),))
    for p in parts('ruinBlockRailing01', lambda p: 134 < p['lo'][1] < 137 and p['mid'][2] > -345 and p['mid'][0] > -229 and p['size'][1] < 2.8 or p['lo'][1] > 142 and p['mid'][2] > -301 and p['mid'][0] < -203):
        kit.low_wall(p)
    for c in ((-187.5, -311.5), (-211, -311), (-194, -299)):     # what stands free of the round pillars of the court
        kit.post(c, 143, 149)
    for x, z in disc((-201.5, -307.3), 4):                       # the bed in the court's middle, long and round at its ends, with a hedge in it
        a, b = x + .5 + 201.5, z + .5 + 307.3
        t, d = (a + b) / 2 ** .5, (a - b) / 2 ** .5
        if np.hypot(max(0, abs(t) - 1.4), d) < 1.75:
            lay([(x, z)], (143, 144), SMOOTH)
            if np.hypot(max(0, abs(t) - 1.2), d) < 1.1:
                G[x, 144, z] = LILAC
                lay([(x, z)], (145, 146, 147), PURPLE)
                if np.hypot(max(0, abs(t) - .5), d) < 1:
                    G[x, 148, z] = VIOLET


def beds():
    """the round bed on the terrace, and the half-round shelves on the walls"""
    tree = lambda x, y, z, high, r: (lay([(x, z)], span(y, y + high - 1), 'mcslime:pomegranite_log[axis=y]'),
                                     [kit.leaf((x + a, y + high - 1 + h, z + b), 'mcslime:pomegranite_leaves[age=0]') for a, h, b in box((-2, 2), (0, 2), (-2, 2)) if np.hypot(a, b) < (r if h < 2 else r - 1)])
    c = (-210.5, -350.5)
    kit.rounded(disc(c, 1.6), 149, SMOOTH, CORNER)
    kit.rounded(disc(c, 1.6), 150, COPPER, BAND)
    G[-211, 150, -351] = LILAC
    tree(-211, 151, -351, 3, 1.9)
    for (x, z), y, grown in (((-219, -356), 142, False), ((-209, -361), 142, True), ((-220, -374), 141, False), ((-225, -374), 142, True)):
        new = [(a, b) for a, b in disc((x + .5, z + .5), 1.6) if (a, y, b) not in G]
        kit.rounded(new, y, COPPER, BAND)
        if grown:
            tree(x, y + 1, z, 1, 1.5)
        log['shelves on the walls'] += 1


def fittings():
    for p in {round(q['mid'][0] / 3): q for q in parts('labyLamp02')}.values():
        at = spot((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), r=3)
        if at:
            for h in (0, 1):
                G[add(at, (0, h, 0))] = f'{L}staff_lamp[part={h},rotation={(at[0] * 5 + at[2] * 3) % 16}]'
            log['standing lamps'] += 1
    for p in parts('labyLamp01b'):
        at, d = kit.against(*(int(np.floor(v)) for v in p['mid']))
        if at:
            G[at] = f'{L}capsule_lamp[facing={kit.SIDE[-d[0], -d[1]]}]'
        log['lamps on walls' if at else 'no wall for a lamp'] += 1
    for p in parts('mesh_labyPottery01'):
        kit.pot('round', (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), 'dream')


def plants():
    trunks = parts('labyTree01a_LOD00')
    for p in parts('labyTree01_leaves.*'):
        kit.grow(p, trunks)
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    for p in sorted(parts('FieldsTree0[23]'), key=lambda p: -p['size'][1]):
        q = spot(at(p), r=2)
        if q:
            kit.cypress(q, int(p['size'][1]), p['wide'], COBALT, sharp=p['size'][1] > 9, most=3.1 if p['size'][1] > 15 else 2.4)
        else:
            log['no place for a cypress'] += 1
    for p in parts('HedgeC', lambda p: p['mid'][2] < -314):      # the hedge behind the court's northern wall
        t = np.radians(bearing(p['mid'][0] - .5, p['mid'][2] - .5, COURT))
        for x, z in disc((p['mid'][0], p['mid'][2]), 3.5):
            a, b = x + .5 - p['mid'][0], z + .5 - p['mid'][2]
            if abs(-a * np.sin(t) + b * np.cos(t)) < 2.3 and far(x, z, COURT) > 12.7 and abs(a * np.cos(t) + b * np.sin(t)) < 1.5:
                for y in span(143, 145):
                    if G.get((x, y - 1, z)) in (*FULL, PURPLE, VIOLET):
                        kit.leaf((x, y, z), PURPLE if (x + y + z) % 4 else VIOLET)
    for p in parts('fieldsBush0[12].*'):
        kit.bush(at(p), p['wide'], COBALT)
    for p in parts('rockFields0[1-9]', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_tall' if p['size'][1] > 3 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4]', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.2)


def fields():
    lush = lambda x, y, z: y > 145 and min(far(x, z, m) for m in (*POSTS.values(), BED, SECOND, (-192.5, -341.5))) < 4
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < (.3 if lush(x, y, z) else .06) and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(13)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_garden_hall', lambda x, y, z: x > -256 and z < -262)
    for p in kit.NEAR:
        del G[p]
    masses()
    ways()
    gate()
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the buildings beside this one'] += 1
        del G[p]
    kit.hollow()
    G.update(kit.NEAR)
    floors()
    walls()
    beds()
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:  # a wall's lone last stone
        for p in odd:
            del G[p]
    for pit in kit.check_pits.pits(G, True):                     # a hole between plants and stones
        if pit[0] not in kit.NEAR and len(pit) < 3:
            for p in pit:
                kit.leaf(p, COBALT)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    seen, lost = kit.reach((-222, 143, -290), lambda x, z: x > -262 and z < -270)
    log["from the garden hall's floor: places"] = len(seen)
    for what, (x, y, z) in {'the court': (-196, 143, -306), 'the road': (-218, 136, -331), 'the great floor': (-228, 136, -368), 'its far side': (-205, 136, -375), 'the terrace': (-213, 149, -344),
                            'the western pillar': (-243, 149, -350), 'the northern pillar': (-222, 149, -370), 'the eastern pillar': (-190, 149, -373)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
        log[f"one can walk from the garden hall to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY to {what}'] += 1
    for a, b, start, goal in (('the terrace', "the great tree's bed", (-203, 149, -337), (-207, 151, -320)), ('the terrace', 'a drum of the broken tower', (-201, 149, -335), (-193, 156, -340)), ('a drum of the broken tower', "the house's dome", (-192, 156, -340), (-200, 163, -346)), ("the house's dome", 'the platform', (-200, 163, -346), (-193, 167, -342))):
        log[f'flight from {a} to {b}: {kit.fly(start, goal)} blocks'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_C/cellGardenWing_PathB',
        'build_note': 'scripts/sr2/dream_path_b_70.py。橋和圓院子腳高 143，坡道和大圓地板 136，高圓台和三根柱子 149，大樹花台 151，圓塔頂 163，最高的小平台 167。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。這一棟沒有機關，mechs 是空的。先放花園翼走廊，再放這一棟。',
        'joints': {'西南': '橋接花園翼走廊（第 8 棟）外排拱的寬缺口（角度 37 到 51 度），兩邊腳高都是 143，用走的。',
                   '西': '西邊柱子頂（149）到鐘之夢外面的圓台 (-254.5,-342.5)（第 9 棟，腳高 152）隔 7 格、高 3 格，用飛的。', '北': '花園穩定塔（第 14 棟）在 20 格外，高 20 格，用飛的。'},
        'mechs': [],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '雞窩': node('/nestChicken'), '野生作物（地上的小苗）': node('/Dirt'),
                      '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner'), 'Gigi 的投影機 nodeProjector': node('model_projectorDevice_LOD00')},
        'decor': {}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
