"""Dreamland 8, the hallway of the garden wing (SR2 zoneLabyrinthDreamland/cellGardenWing_Hallway) at 70%: a quarter of a ring high up in the air,
a row of arches with cypresses on round pillars on either side, and a round roof of glass on ribs of copper over it.

It leads from the garden wing's entrance (building 7) to the great bell (building 9). Everything in it lies on circles round one place, so it is
laid out by the distance from there and the angle: 0 is east, 90 north.

What the game puts there is in dream_garden_hall_mechs.json.

Run from the root of the repo: python -I scripts/sr2/dream_garden_hall_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim
import dream_kit as kit
import round_pane
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, LILAC, COBALT, GLASS, FULL, add, box, span, disc, lay, parts, spot

NAME = 'dream_garden_hall'
CORNER = L + 'sky_round_corner'
FEET, SPRING = 143, 160                                          # the floor, the height the glass roof turns round
CENTRE = (-271.65, -237.08)
INNER, MIDDLE, OUTER = 60.7, 69.3, 78.2                          # the two rows of arches and the middle of the way
PIERS = {INNER: (4.7, 18.3, 31.9, 45.3, 58.9, 72.6), OUTER: (5, 15.5, 26.2, 36.8, 50.9, 61.5, 71.9, 82.5)}       # the outer row leaves a wide gap at 44
RIBS = (7.7, 24.4, 37, 52.2, 66.2, 78.7)                         # the last one stands over the window
BELL = (-292.3, -309)                                            # the round house of the bell stands across the hallway's west end
PANES = round_pane.Panes(NAME)
WINDOW = (-258, 160, -305)                                       # as high as SR2's: its ring just fits under the last rib


def polar(x, z):
    a, b = x + .5 - CENTRE[0], CENTRE[1] - z - .5
    return np.hypot(a, b), np.degrees(np.arctan2(b, a))


def place(r, turn):
    return CENTRE[0] + r * np.cos(np.radians(turn)), CENTRE[1] - r * np.sin(np.radians(turn))


PLAN = {(x, z): polar(x, z) for x in span(-276, -189) for z in span(-321, -244) if np.hypot(x + .5 - BELL[0], z + .5 - BELL[1]) > 29.6}


def ring(r0, r1, t0=-5, t1=95):
    return [c for c, (r, t) in PLAN.items() if r0 <= r <= r1 and t0 <= t <= t1]


def deck():
    """the body of the bridge: SR2's is a thicker block on a narrower one"""
    room = lambda c: c[0] >= -271
    lay([c for c in ring(60.4, 77.8) if room(c)], span(101, 123), SMOOTH)
    lay([c for c in ring(61.6, 76.6) if room(c)], (100,), SMOOTH)
    lay([c for c in ring(59.3, 78.9) if room(c)], span(124, FEET - 1), COURSING)
    for y in (124, 125, FEET - 2, FEET - 1):
        lay([c for c in ring(59.3, 78.9) if room(c)], (y,), SMOOTH)


def gardens():
    """the round pillars outside the arches, each with a round bed on it"""
    for p in parts('ruinPlanter01'):
        mid, size = (p['mid'][0], p['mid'][2]), p['size'][0]
        if size < 6:
            continue
        low = next(q['lo'][1] for q in parts('labyBuildingCylinder_Base_287 .3.') if np.hypot(q['mid'][0] - mid[0], q['mid'][2] - mid[1]) < 1)
        mid = tuple(float(np.floor(v)) + .5 for v in mid)         # on the middle of a cell the circles come out even
        for y in span(round(low), FEET - 2):
            kit.rounded(disc(mid, 3.4), y, SMOOTH, CORNER)
        kit.rounded(disc(mid, 4.5), FEET - 1, COPPER, COPPER + '_round_corner')
        kit.rounded(disc(mid, 4.3), FEET, SMOOTH, CORNER)
        lay(disc(mid, 3.6), (FEET + 1,), SMOOTH + '_slab[type=bottom]')
        for x, z in disc(mid, 2.6):
            G[x, FEET, z] = LILAC
            G.pop((x, FEET + 1, z), None)
        BEDS.append((int(np.floor(mid[0])), FEET + 1, int(np.floor(mid[1]))))
        log['beds'] += 1


BEDS = []


def arches():
    half = 7.2                                                    # from the middle of a pier to the top of the arch beside it
    for r0, piers in PIERS.items():
        for (x, z), (r, t) in PLAN.items():
            if abs(r - r0) > 1.15:
                continue
            d = min(abs(t - p) for p in piers) * np.pi / 180 * r0
            between = piers[0] <= t <= piers[-1]
            if d > half and not between:
                continue
            under = SPRING - 7.4 + 6.2 * np.sqrt(max(0, 1 - ((half - min(d, half)) / 6) ** 2))        # how high the opening is here
            for y in span(FEET, SPRING - 2):
                if d <= 1.25 or y + .5 > under:
                    G[x, y, z] = SMOOTH
    for r0, r1, t0, t1 in ((59.5, 62.6, 3, 86), (76.9, 80.2, -3, 92)):                                 # the two long copper beams
        lay(ring(r0, r1, t0, t1), (SPRING - 1, SPRING), COPPER)


def roof():
    """half a tube of glass that follows the bend, round as SR2's: turned panes, turned ribs"""
    log['roof'] = PANES.roof(G, CENTRE, MIDDLE, SPRING - .4, 8.45, 5.2, 81, RIBS, keep=lambda p: p[2] < -243.1,
                             later=[(x, WINDOW[1] + v - 6, WINDOW[2] + u - 6) for x in (WINDOW[0] - 1, WINDOW[0] + 1) for u, v in kit.ring_cells(13)])


def window():
    """the round window that hangs in the west end, straight, though SR2's is turned by 11 degrees"""
    x, y0, z0 = WINDOW
    around, edge = {(y, z): G.get((x, y, z)) for z in span(z0 - 7, z0 + 7) for y in span(y0 - 7, y0 + 7)}, 6.5 - kit.RING_WIDTH[13] / 32
    for y, z in around:
        if np.hypot(z - z0, y - y0) < edge:
            G[x, y, z] = GLASS
    for z in (*span(z0 - 9, z0 - 7), *span(z0 + 7, z0 + 9)):      # what holds it at its sides
        if (x, y0, z) not in G:
            G[x, y0, z] = COPPER
    arcs = ((13, (-304.5, 160.5), 0, 360), (17, (-314.5, 155.5), -7, 60), (15, (-297.5, 165.5), 170, 261), (9, (-309.5, 162.5), -57, 58),
            (11, (-301.5, 154.5), 92, 162), (8, (-301, 154), 61, 175))
    PANES.cut(G, 'x', x, [round_pane.ring(*arcs[0])], lambda z, y: GLASS if np.hypot(z - z0 - .5, y - y0 - .5) < edge else around[int(np.floor(y)), int(np.floor(z))])
    for a, way, side in ((x - 1, 'west', '-'), (x + 1, 'east', '+')):
        for p in [p for p in G if p[0] == a and np.hypot(p[2] - z0, p[1] - y0) < 6.9]:
            del G[p]
        kit.bows('x', a, way, arcs, frame=1)
        PANES.mend(G, 'x', x, side, arcs)


def low_walls():
    """the broken low walls between the beds"""
    for p in parts('ruinBlockPile01'):
        r0, t0 = polar(p['mid'][0] - .5, p['mid'][2] - .5)
        for x, z in ring(r0 - .75, r0 + .75, t0 - 7, t0 + 7):
            if abs(polar(x, z)[1] - t0) * np.pi / 180 * r0 < 2.5 and (x, FEET, z) not in G and (x, FEET - 1, z) in G:
                G[x, FEET, z] = SMOOTH
                G[x, FEET + 1, z] = SMOOTH + '_slab[type=bottom]'


def lamps():
    seen = set()
    for p in parts('labyLamp03'):
        r, t = polar(p['mid'][0] - .5, p['mid'][2] - .5)
        key = round(t), r > MIDDLE
        if key in seen:
            continue
        seen.add(key)
        side = 1 if r < MIDDLE else -1                            # it looks towards the middle of the way
        at = place((INNER if side > 0 else OUTER) + side * 1.7, t)
        dx, dz = side * np.cos(np.radians(t)), -side * np.sin(np.radians(t))
        found = [(np.hypot(x + .5 - at[0], z + .5 - at[1]), x, z) for x, z in disc(at, 2.5) if all((x, FEET + h, z) not in G for h in range(3)) and G.get((x, FEET - 1, z)) in FULL
                 and any(G.get((x + a, FEET + 1, z + b)) in FULL for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
        if not found:
            log['no place for a standing lamp'] += 1
            continue
        _, x, z = min(found)
        for h in range(3):
            G[x, FEET + h, z] = f'{L}niche_lamp[part={h},rotation={round(np.degrees(np.arctan2(-dx, dz)) / 22.5) % 16}]'
        log['standing lamps'] += 1


def bed_in_the_middle():
    mid = (-234.5, -294.5)
    kit.rounded(disc(mid, 3.3), FEET - 1, COPPER, COPPER + '_round_corner')
    lay(disc(mid, 2.6), (FEET,), SMOOTH + '_slab[type=bottom]')
    kit.rounded(disc(mid, 1.6), FEET, SMOOTH, CORNER)
    x, z = (int(np.floor(v)) for v in mid)
    for h in range(1, 4):
        G[x, FEET + h, z] = 'mcslime:cuberry_log[axis=y]'
    for a, h, b in box((-2, 2), (3, 5), (-2, 2)):
        if np.hypot(a, b) < (2.3 if h == 4 else 1.5) and (x + a, FEET + h, z + b) not in G:
            G[x + a, FEET + h, z + b] = 'mcslime:cuberry_leaves[age=0]'


def plants():
    for p in BEDS:
        kit.cypress(p, 15, 5, COBALT, sharp=True)
    bare = lambda c: G.get((c[0], FEET - 1, c[1])) in FULL and (c[0], FEET, c[1]) not in G
    lay([c for c in disc((-203, -268.6), 3.9) if bare(c)], (FEET - 1,), LILAC)       # where the moss has grown in
    for p in parts('fieldsBush0[12].*'):
        kit.bush((round(p['mid'][0]), FEET, round(p['mid'][2])), p['wide'], COBALT)
    for p in parts('ruinBlock01'):
        kit.cube(p, high=2, feet=FEET)
    for p in parts('rockFields0[5-9].*'):
        r, t = polar(p['mid'][0], p['mid'][2])
        x, z = place(min(max(r, INNER + 2.5), OUTER - 2.5), t)
        kit.boulder('boulder' if p['size'][1] > 2 else 'boulder_group', (int(np.floor(x)), FEET, int(np.floor(z))))
    for p in parts('rockFieldsGrp0[14].*|decoFieldsRock0.*'):
        kit.boulder('pebbles', (round(p['mid'][0]), FEET, round(p['mid'][2])))
    for x, z in ((-268, -310), (-236, -304), (-202, -269), (-204, -266)):
        at = spot((x, FEET, z))
        if at and G.get(add(at, (0, -1, 0))) == LILAC:
            G[at] = 'mcslime:dream_tuft'


def build():
    random.seed(16)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_garden_entrance', lambda x, y, z: z < -222 and x < -186)
    deck()
    gardens()
    arches()
    roof()
    window()
    kit.hollow()
    G.update(kit.NEAR)
    KEEP.update(box((-207, -202), (FEET, FEET + 4), (-250, -243)), box((-271, -262), (FEET, FEET + 6), (-309, -304)))
    low_walls()
    bed_in_the_middle()
    lamps()
    kit.no_pits(shut=False)
    plants()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1])][:8])
    seen, lost = kit.reach((-205, FEET, -246))
    for what, (x, y, z) in {'the entrance of the garden wing': (-205, FEET, -240), "the bell's door": (-263, FEET, -306), 'the gap in the outer row': (-216, FEET, -290), 'the gap in the inner row': (-216, FEET, -263)}.items():
        near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
        log[f"one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY to {what}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellGardenWing_Hallway',
        'build_note': 'scripts/sr2/dream_garden_hall_70.py。整條走廊都是同一個圓心的弧（圓心 -271.65, -237.08；內排拱 60.7、外排拱 78.2）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。',
        'joints': {'南': f'接花園翼入口（第 7 棟）的拱門：x -206..-203，腳高 {FEET}，它的外牆面在 z -244，兩棟貼著。', '西': f'接大鐘的圓樓（第 9 棟）：腳高 {FEET}，中間 z -307。不穩定牆在 x -267..-266，屬於第 9 棟的牆，跟第 9 棟一起放。',
                   '外排中間的寬缺口': f'角度 37 到 51 度，腳高 {FEET}，接小徑（第 12、13 棟）。', '內排的缺口': f'角度 18 到 32 度，腳高 {FEET}，矮牆在這裡斷開。'},
        'mechs': [],
        'not_built': {'彩虹火焰（PrismaBarrier，用 FlameWall，不是方塊）': [{'mod': [-246.5, 143, -300.6], 'width': 4.8, 'way': '橫過走廊，從圓心往外的方向（68 度）'}, {'mod': [-219.1, 143, -261.1], 'width': 7.7, 'way': '擋住內排 24 度的缺口，沿著弧'}],
                      '史萊姆生成點': node('/nodeSlime'), '野生蔬菜 patch_carrot': node('/Dirt'), '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner'), '牆上花盆和 Pogo 果樹 WallPlanterTree01': node('labyPlanter_TreeWall01')},
        'decor': {'改過的': '西端的圓窗轉正（SR2 斜 11 度），銅環才做得圓。'}}


def main():
    build()
    check()
    print(dict(log))
    print(PANES.write())
    copper_trim.write()
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
