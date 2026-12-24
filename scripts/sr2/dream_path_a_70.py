"""Dreamland 12, path A of the garden wing (SR2 zoneLabyrinthDreamland_C/cellGardenWing_PathA) at 70%: a ruined lookout high up in the air.

From the gap in the garden hall's inner row of arches (building 8) a broken bridge leads to a round pillar, winding stairs go down from there to a
terrace under a great purple tree, and round steps up again to a second terrace and to the third, the highest, with a round bed between broken pillars.

Feet: the bridge and the round pillar 143, the terraces 139, 141 and 143. What the game puts there is in dream_path_a_mechs.json.
Run from the root of the repo, after dream_garden_hall_70.py: python -I scripts/sr2/dream_path_a_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, LILAC, PURPLE, VIOLET, COBALT, FULL, add, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_path_a'
CORNER, SLAB = L + 'sky_round_corner', SMOOTH + '_slab[type=bottom]'
HIGH, NORTH, LOW, PILLAR = (-272.5, -252.5), (-264.5, -262.5), (-260.5, -253.5), (-234.5, -252.5)          # the terraces and the round pillar
R = {HIGH: 11.6, NORTH: 8.9, LOW: 8.9, PILLAR: 4.9}
FEET = {HIGH: 143, NORTH: 141, LOW: 139, PILLAR: 143}
BED = (-272.5, -253.5)
WINDING, TURNS = (-241.5, -253.5), (245, 335)                    # the winding stairs: what they turn round, and from where to where


def across(x, z):
    """the bridge to the garden hall: how far along it and how far to its side (south is more); one across for two along, so its sides step evenly"""
    a, b = x + .5 + 223, z + .5 + 258.7
    return (2 * a - b) / 5 ** .5, (a + 2 * b) / 5 ** .5


def masses():
    """the terraces on their round pillars; where they grow into one another one outline goes round them all"""
    for y in span(109, 142):
        now = []
        for mid, low, foot, r in ((HIGH, 136, 111, 7.9), (NORTH, 134, 134, 0), (LOW, 132, 113, 6.4), (PILLAR, 139, 109, 4)):
            if low <= y < FEET[mid]:
                now += disc(mid, R[mid] - (1 if y == low else 0))
            elif foot <= y < low:
                now += disc(mid, r)
        ledge = any(y in (low, FEET[mid] - 1, FEET[mid] - 2) for mid, low in ((HIGH, 136), (LOW, 132), (PILLAR, 139))) or y in (109, 110, 111, 113, 124, 125, 134, 135)
        kit.rounded(now, y, SMOOTH if ledge else COURSING, CORNER)


def ways():
    """the bridge, the path and the steps between the terraces"""
    for x in span(-240, -212):
        for z in span(-272, -244):
            u, v = across(x, z)
            if abs(v) < 3.4 and -9.5 < u < 9 and not (v < -1.4 and u < -7.4):
                lay([(x, z)], (141, 142), SMOOTH)
                if abs(v) < 2.5 and u < 5:
                    G[x, 140, z] = SMOOTH
    for x in span(-256, -242):                                   # the path from the low terrace, one across for three along
        for z in span(-264, -250):
            v = z + .5 + 258.7 + (x + .5 + 244) / 3
            if abs(v) < 2.9 and (far(x, z, WINDING) > 7.9 or bearing(x, z, WINDING) <= TURNS[0]):
                lay([(x, z)], (137, 138), SMOOTH)
    for x, z in disc(WINDING, 7.9):                              # the winding stairs: eight half steps, a cheek on either side
        t, r = bearing(x, z, WINDING), far(x, z, WINDING)
        k = (t - TURNS[0]) / (TURNS[1] - TURNS[0]) * 8
        if r < 2.6 or not 0 < k < 10.5 or far(x, z, PILLAR) < R[PILLAR]:
            continue
        top = 2 * 139 + int(np.clip(np.floor(k) + 1, 0, 8))      # in half blocks
        rail = r < 3.5 or r > 6.9
        top += 3 if rail else 0
        for y in range((top - (9 if rail else 6)) // 2, top // 2):
            G[x, y, z] = SMOOTH
        if top % 2:
            G[x, top // 2, z] = SLAB
        elif (x, top // 2, z) in G:
            G.pop((x, top // 2, z))
    for mid, turns in ((NORTH, (38, 84)), (HIGH, (284, 326))):   # round steps, half a block each, along the edge of the upper terrace
        for k in (1, 2, 3):
            for x, z in disc(mid, R[mid] + k):
                if far(x, z, mid) > R[mid] + k - 1 and turns[0] < bearing(x, z, mid) < turns[1]:
                    top = 2 * FEET[mid] - k
                    for y in range(FEET[mid] - 3, FEET[mid] + 2):
                        G.pop((x, y, z), None)
                    for y in range(FEET[mid] - 4, top // 2):
                        G[x, y, z] = SMOOTH
                    if top % 2:
                        G[x, top // 2, z] = SLAB
                    KEEP.update((x, y, z) for y in span(FEET[mid] - 2, FEET[mid] + 2))
    for (x, y, z), v in list(G.items()):                          # a round corner where something joins on now is a whole block
        if v.startswith(CORNER) and any((x + a, y, z + b) in G for a, b in OUT[v.split('=')[1][:-1]]):
            G[x, y, z] = SMOOTH


OUT = {'north': ((1, 0), (0, -1)), 'east': ((1, 0), (0, 1)), 'south': ((-1, 0), (0, 1)), 'west': ((-1, 0), (0, -1))}         # the open sides of a round corner


def floors():
    """sand on the terraces, and in it SR2's larger flagstones, level with it"""
    for mid, r in R.items():
        for x, z in disc(mid, r - 1.4):
            if G.get((x, FEET[mid] - 1, z)) in FULL and (x, FEET[mid], z) not in G:
                G[x, FEET[mid] - 1, z] = LILAC
    for p in parts('decoRuinBlockPath0[1-4]', lambda p: p['wide'] > 2):
        w = 2 if p['wide'] < 2.6 else 3
        x, z = (int(round(p['mid'][k] - w / 2)) for k in (0, 2))
        cells = [(a, y, b) for a in range(x, x + w) for b in range(z, z + w) for y in (round(p['hi'][1]) - 1, round(p['hi'][1])) if G.get((a, y, b)) == LILAC]
        if len(cells) >= w * w - 1:
            for q in cells:
                G[q] = SMOOTH
            log['flagstones'] += 1


def rim(mid, turns, more=(), pillars=()):
    """a low wall along the edge between two bearings, a block and a half high; more: (bearing, half as wide, half blocks), where stones still lie on it;
    pillars: (bearing, half blocks), what is left of square pillars, 2 x 2"""
    r, feet = R[mid], FEET[mid]
    whole = disc(mid, r)
    edge = {c: r - far(*c, mid) for c in whole}
    high = {}
    for c, d in edge.items():
        t = bearing(*c, mid)
        near = lambda a: abs((t - a + 180) % 360 - 180)
        if d < 1.3 and (t - turns[0]) % 360 <= (turns[1] - turns[0]) % 360:
            high[c] = max([3] + [n for a, w, n in more if near(a) < w])
    for y in range(feet, feet + max(high.values()) // 2 + 1):
        held = {c: G.get((c[0], y, c[1])) for c in whole}
        now = [c for c in whole if high.get(c, 9) // 2 > y - feet]             # what is not wall counts as full, so only the outside is rounded
        kit.rounded(now, y, SMOOTH, CORNER)
        for c in whole:
            if high.get(c, 0) // 2 <= y - feet:
                G.pop((c[0], y, c[1]), None)
                if held[c]:
                    G[c[0], y, c[1]] = held[c]
                elif high.get(c, 0) == 2 * (y - feet) + 1:
                    G[c[0], y, c[1]] = SLAB
    for a, n in pillars:
        x, z = (int(round(mid[i] + (r - 1.3) * f(np.radians(a)) - 1)) for i, f in ((0, np.cos), (1, np.sin)))
        for i, j in ((0, 0), (1, 0), (0, 1), (1, 1)):
            for h in range(n // 2 + n % 2):
                G[x + i, feet + h, z + j] = SMOOTH if h < n // 2 else SLAB
        log['broken pillars'] += 1
    log['low walls'] += 1


def walls():
    rim(HIGH, (332, 276), ((36, 9, 6), (96, 6, 6), (103, 5, 8), (170, 10, 6), (203, 8, 4), (212, 8, 8), (228, 10, 6)), ((3, 4), (53, 7), (108, 10), (154, 6), (219, 13), (266, 6), (336, 6)))
    rim(NORTH, (196, 20), ((205, 12, 5), (292, 10, 6), (340, 8, 6), (357, 11, 5)))
    rim(LOW, (2, 128), ((66, 5, 5),), ((4, 4),))
    rim(LOW, (292, 325), (), ((324, 4),))
    rim(PILLAR, (37, 212), (), ((205, 5),))
    for x in span(-240, -212):                                   # along the south side of the bridge
        for z in span(-272, -244):
            u, v = across(x, z)
            if 2.35 < v < 3.4 and u < 8.4 and G.get((x, 142, z)) == SMOOTH and (x, 143, z) not in G and far(x, z, PILLAR) > R[PILLAR]:
                G[x, 143, z] = SMOOTH
                G[x, 144, z] = SLAB
    for x, z in disc(BED, 3.6):                                  # the round bed, and what is left of the ring of stones round it
        if far(x, z, BED) > 2.5:
            G[x, 143, z] = SLAB
        else:
            G[x, 142, z] = LILAC
    for x, z in disc(BED, 5.7):
        t = bearing(x, z, BED)
        if far(x, z, BED) > 3.6:
            if any(a <= x < a + 2 and b <= z < b + 2 for a, b in ((-269, -252), (-278, -252), (-275, -259))):
                lay([(x, z)], (143, 144, 145), SMOOTH)
            elif 95 < t < 262 and far(x, z, BED) < 4.9:
                G[x, 143, z] = SMOOTH
                if 120 < t < 165 or 195 < t < 232:
                    G[x, 144, z] = SLAB
    log['round beds'] += 1


def fittings():
    for p in parts('labyLamp03'):                                # lamps in their niches, with their backs to the low walls
        x, z = p['mid'][0], p['mid'][2]
        mid = min((HIGH, NORTH, LOW), key=lambda m: abs(np.hypot(x - m[0], z - m[1]) - R[m] + 1) + 9 * abs(FEET[m] - p['lo'][1]))
        r = R[mid] - 1.9
        d = np.hypot(x - mid[0], z - mid[1])
        at = mid[0] + (x - mid[0]) / d * r, mid[1] + (z - mid[1]) / d * r
        y = FEET[mid]
        found = [(np.hypot(a + .5 - at[0], b + .5 - at[1]), a, b) for a, b in disc(at, 3) if all((a, y + h, b) not in G for h in range(3)) and G.get((a, y - 1, b)) in FULL
                 and any('sky_' in G.get((a + i, y, b + j), '') for i, j in kit.FLAT)]
        if not found:
            log['no place for a lamp in a niche'] += 1
            continue
        _, a, b = min(found)
        dx, dz = mid[0] - a - .5, mid[1] - b - .5
        for h in range(3):
            G[a, y + h, b] = f'{L}niche_lamp[part={h},rotation={round(np.degrees(np.arctan2(-dx, dz)) / 22.5) % 16}]'
        log['lamps in niches'] += 1
    for p in {round(q['mid'][0] / 3): q for q in parts('labyLamp02')}.values():
        at = spot((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), r=3)
        if at:
            for h in (0, 1):
                G[add(at, (0, h, 0))] = f'{L}staff_lamp[part={h},rotation={(at[0] * 5 + at[2] * 3) % 16}]'
            log['standing lamps'] += 1
    kit.pot('round', (-258, 141, -264), 'dream')


def plants():
    two = (PURPLE, VIOLET)
    trunks = parts('labyTree01[ac]_LOD00')
    for p in parts('labyTree01c?_leaves.*'):
        wood = min(trunks, key=lambda q: np.hypot(q['mid'][0] - p['mid'][0], q['mid'][2] - p['mid'][2]))
        r, lo, hi = max(p['size'][0], p['size'][2]) / 2, int(round(p['lo'][1])), int(round(p['hi'][1])) - 1
        at = (int(np.floor(wood['mid'][0])), int(round(wood['lo'][1] + 1)), int(np.floor(wood['mid'][2])))
        shape, foot = kit.trunk(spot(at, r=3, up=3, down=3) or at, lo - at[1], 2 * r if r > 3 else 3)
        assert foot, ('no place for a tree', at)
        _, cells, _, tip = kit.SHAPES[shape]                     # the crown sits on the trunk's top, as near SR2's place as that lets it
        ends = [np.array((foot[0] + w[0] * tip[0] + w[1] * tip[2] + .5, foot[2] + w[2] * tip[0] + w[3] * tip[2] + .5)) for w in kit.TURN.values()]
        mid = np.array((p['mid'][0], p['mid'][2]))
        end = min(ends, key=lambda e: np.linalg.norm(e - mid))
        mid = end + (mid - end) * min(1, .5 * r / max(np.linalg.norm(mid - end), .01))
        top = foot[1] + max(c[1] for c in cells)
        lo = int(np.clip(lo, top - 2, top))
        kit.tree(shape, foot, tuple(mid.tolist()), r, lo, max(hi, top + 1, lo + 2), two)
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    for p in parts('fieldsBush0[12].*'):
        kit.bush(at(p), p['wide'], COBALT)
    for p in parts('rockFields0[5-9]', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_tall' if p['size'][1] > 3 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[2-4]', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.4 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.2)


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < (.35 if far(x, z, PILLAR) < 4 else .07) and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(12)
    kit.EVERY[0] = True
    kit.measured(NAME)
    for name in ('dream_garden_hall', 'dream_garden_entrance'):
        kit.beside(name, lambda x, y, z: x < -204 and z > -290)
    for p in kit.NEAR:
        del G[p]
    masses()
    ways()
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the buildings beside this one'] += 1
        del G[p]
    kit.hollow()
    G.update(kit.NEAR)
    floors()
    walls()
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:  # a wall's lone last stone
        for p in odd:
            del G[p]
    for pit in kit.check_pits.pits(G, True):                     # a hole between the tree's roots and a boulder
        if pit[0] not in kit.NEAR and len(pit) < 3:
            for p in pit:
                kit.leaf(p, COBALT)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    seen, lost = kit.reach((-212, 143, -264), lambda x, z: x > -290 and z > -285)
    log["from the garden hall's floor: places"] = len(seen)
    for what, (x, y, z) in {'the round pillar': (-235, 143, -253), 'the low terrace': (-256, 139, -254), 'the northern terrace': (-262, 141, -265), 'the high terrace': (-267, 143, -257),
                            'its far side': (-281, 143, -254), 'the round bed': (-272, 143, -253)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
        log[f"one can walk from the garden hall to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY to {what}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_C/cellGardenWing_PathA',
        'build_note': 'scripts/sr2/dream_path_a_70.py。橋和圓柱平台腳高 143，三個圓台 139、141、143。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。這一棟沒有機關，mechs 是空的。先放花園翼走廊，再放這一棟。',
        'joints': {'東北': '橋接花園翼走廊（第 8 棟）內排拱的缺口（角度 18 到 32 度），兩邊腳高都是 143，用走的。'},
        'mechs': [],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '雞窩': node('/nestChicken'), '野生作物（地上的小苗）': node('/Dirt'), 'Pogo 果樹 treePogo03（種在圓花盆裡）': node('treePogo03_LOD0'),
                      '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner')},
        'decor': {}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
