"""The Impossible Sky's lower courtyard B (SR2 zoneLabyrinthHub/cellHub_LowerCourtyard_B) at 70%: a long bent lawn on half a round drum, below
Tower B, between Tower C, the broken tower and the middle courtyard.

  feet 84   the lawn, with a low wall along its round edge and three stone floors with rings
  feet 87   the lower courtyard A (maze's branch), three blocks up at the north end
  feet 88   a terrace round the foot of the broken tower
  feet 89   and up: large cut stones against Tower B's wall, by which one climbs to the middle courtyard's lower half ring (feet 90)

Run from the root of the repo, after sky_broken_tower_70.py and sky_mid_courtyard_70.py: python -I scripts/sr2/sky_lower_courtyard_b_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np

import dream_kit as kit
import sky_mid_courtyard_70 as mid_yard
from dream_kit import G, KEEP, NEAR, LOG_ as log, L, SMOOTH, COURSING, MOSS, ROCK, TEAL, FULL, FLAT, add, span, disc, far, lay, parts

NAME = 'sky_lower_courtyard_b'
FEET, TERRACE, FOOT = 84, 88, 53
MID, R = (14.6, 61.1), 37.4                                      # labyBuildingCylinder_BaseHalf
FLAT_SIDE = 16                                                   # its flat side, under Tower B and the middle courtyard
#         the terrace round the broken tower: ruinWall02 and 04 are its front
FRONT = ((-13, 42), (-9, 45.5), (-6, 48.5), (-10, 58), (-16.5, 62.4), (-24, 62.4), (-30, 50), (-20, 40))
STEPS = (-18, -16, 63)                                           # x from, x to, the lowest row: the stairs up to it
WAY = ((4, 40.5), (0, 45), (-3.5, 50), (-7.5, 56), (-11, 62), (-12.5, 68), (-12.5, 74), (-9, 80), (-6.5, 85), (-3, 90), (2, 93.5)), ((-11, 62), (-16.5, 65))
FLOORS = ((-19, 68), (-16, 75), (-11, 82))                       # four labyBlock_Cube03 each, with circles carved in them
STONES = ((-22, 68, 2), (-19, 76, 2), (-13, 84, 2))              # ruinRockRubble03 with a small lamp and a small tree
#         x, z, from feet to feet: labyBlock_Cube02 against Tower B, each a step higher
CUBES = (((-8, -2), (72, 77), 89), ((-7, 0), (69, 71), 90), ((-5, 0), (69, 73), 91))
PIER = ((-6, -4), (62, 68))                                      # labyBlock_Cube02 and 03 before the middle courtyard's low wall
LEDGE = (18, 21.3, 179, 203, 88, 90)                             # labyBlock_Arch_A_02_cut on two pillars: radii, bearings, from, to
#         rocksOcean02, twice: pointed stones that grow out of the drum's side. Foot x, z, y; tip x, z, y; how thick
CRAGS = (((6, 97, 69), (7, 99.5, 90), 3.6), ((11, 97, 70), (13, 99.5, 85), 3), ((1.5, 97, 72), (1, 99.5, 84), 2.7), ((9, 99, 66), (10.5, 102.5, 78), 2.6),
         ((-22, 55, 68), (-24, 54, 89), 3.4), ((-22, 59.5, 70), (-24, 60.5, 82), 2.7), ((-22, 51, 71), (-26, 49.5, 83), 2.6))
MOON = ((0, 0), (0, 3), (-1, 2), (1, 2))                         # LabyrinthMoonRingBlock.OFFSETS: to the right, up


def beside():
    room = lambda x, y, z: -38 <= x <= 64 and 46 <= y <= 112 and 0 <= z <= 110
    for name in ('sky_mid_courtyard', 'sky_broken_tower', 'tower_b', 'tower_c', 'tower_e'):
        kit.beside(name, room)
    mid_yard.courtyard(room)
    G.update(NEAR)


def inside(x, z, shape):
    x, z, odd = x + .5, z + .5, False
    for (x0, z0), (x1, z1) in zip(shape, shape[1:] + shape[:1]):
        if (z0 > z) != (z1 > z) and x < x0 + (z - z0) / (z1 - z0) * (x1 - x0):
            odd = not odd
    return odd


drum = lambda x, z, r=R: far(x, z, MID) <= r and x <= FLAT_SIDE
terrace = lambda x, z: inside(x, z, FRONT) and drum(x, z)


def ground():
    """the drum with the lawn, the pale ground where one walks, and the three stone floors"""
    for y in span(FOOT, FEET - 1):
        r = R - max(0, FOOT + 2 - y)
        state = SMOOTH if y <= FOOT + 2 or y in (65, 66, 76, 77) or y >= FEET - 2 else COURSING
        lay([c for c in disc(MID, r) if drum(*c)], (y,), state)
    lay([c for c in disc(MID, R - 1.5) if drum(*c)], (FEET - 1,), MOSS)
    for way in WAY:
        for (x0, z0), (x1, z1) in zip(way, way[1:]):
            for t in np.linspace(0, 1, 60):
                a, b = x0 + t * (x1 - x0), z0 + t * (z1 - z0)
                for c in disc((a, b), 2.3 + .8 * np.sin(a * .55) + .6 * np.sin(b * .8 + a * .23)):
                    if drum(*c, R - 1.5):
                        G[c[0], FEET - 1, c[1]] = SMOOTH
    for x, z in FLOORS:
        lay([(x + a, z + b) for a in span(-2, 2) for b in span(-2, 2)], (FEET - 1,), SMOOTH)


def raised():
    """the terrace, the large stone at its west end, and what lies against the broken tower"""
    top = lambda z: TERRACE if z >= 46 else max(FEET, TERRACE - (46 - z))
    cells = [c for c in disc(MID, R) if terrace(*c)]
    for x, z in cells:
        edge = any(not terrace(x + a, z + b) for a, b in FLAT)
        for y in span(FEET, top(z) - 1):
            G[x, y, z] = (SMOOTH if edge or z < 46 else MOSS) if y == top(z) - 1 else COURSING
    for x, z in cells:                                           # labyBlock_Arch_A_02_cut, straight here: a piece of a round wall
        if far(x, z, MID) > R - 3.6 and 181 <= kit.bearing(x, z, MID) <= 197:
            lay([(x, z)], span(TERRACE - 1, TERRACE + 2), SMOOTH)
        elif x > -19 and z > 48 and any((x + a, TERRACE + 1, z + b) in NEAR for a, b in disc((.5, .5), 2.2)):       # labyBlock_Arch_C_01
            lay([(x, z)], span(TERRACE - 1, TERRACE + 1), SMOOTH)
    x0, x1, z = STEPS
    for k in range(TERRACE - FEET):
        for x in span(x0, x1):
            for y in span(FEET + k, TERRACE + 3):
                G.pop((x, y, z - k), None)
            G[x, FEET + k, z - k] = SMOOTH + '_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]'
            KEEP.update((x, y, z - k) for y in span(FEET + k + 1, TERRACE + 3))


def north_steps():
    """from the lower courtyard A, whose low wall leaves (8, 38..41) open for it, down to the lawn"""
    for x in span(4, 7):                                         # SR2 has two boulders in this corner
        for z in span(35, 38):
            for y in span(FEET, 86):
                G.setdefault((x, y, z), ROCK if y < 86 else MOSS)
    for k, x in enumerate(range(7, 1, -1)):
        high = 2 * 87 - k                                        # in half blocks
        for z in span(39, 41):
            for y in span(FEET, high // 2 - 1):
                G.setdefault((x, y, z), SMOOTH)
            if high % 2:
                G.setdefault((x, high // 2, z), SMOOTH + '_slab[type=bottom]')
            KEEP.update((x, y, z) for y in span(FEET, 90))


def stones():
    """the cut stones in the east: a pier with a carved arch before the middle courtyard, a ledge on two pillars, three large steps against Tower B"""
    for xs, zs, feet in CUBES:
        lay([(x, z) for x in span(*xs) for z in span(*zs)], span(FEET, feet - 1), SMOOTH)
    for k in range(5):                                           # up the lowest of them, from the south
        for x in span(-8, -6):
            for y in span(FEET, FEET + k - 1):
                G[x, y, 82 - k] = SMOOTH
            G[x, FEET + k, 82 - k] = SMOOTH + '_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]'
            KEEP.update((x, y, 82 - k) for y in span(FEET + k + 1, FEET + 8))
    lay([(0, 66)], span(FEET, 90), SMOOTH)                                     # one more step, from the middle courtyard's half ring back up on its low wall
    (x0, x1), (z0, z1) = PIER
    lay([(x, z) for x in span(x0, x1 + 3) for z in span(z0, z1)], span(FEET, 91), SMOOTH)
    lay([(x, z) for x in span(x0, x1) for z in span(z0 + 1, z0 + 3)], (92, 93), SMOOTH)
    for z in span(63, 67):
        for y in span(FEET, FEET + 5):
            del G[x0, y, z]
            G[x0 + 1, y, z] = L + 'sky_ashlar'
    G[x0, FEET + 5, 63], G[x0, FEET + 5, 67] = (f'{L}sky_arch_corner[turn={t}]' for t in (6, 2))
    r0, r1, a0, a1, y0, y1 = LEDGE
    middle = mid_yard.SMALL
    for x, z in disc(middle, r1):
        if far(x, z, middle) > r0 - 1 and a0 <= kit.bearing(x, z, middle) <= a1:
            for y in span(y0, y1):
                G.setdefault((x, y, z), SMOOTH)
    for c in ((-4, 61), (-3, 57)):
        kit.post(c, FEET, y0 - 1)
    for part, (r, u) in enumerate(MOON):                         # labyWater_platformMoon_01 lies on this pier's top in SR2; upright, like Tower B's
        G[x0 + 1, 94 + u, 64 + r] = f'{L}moon_ring[facing=west,part={part}]'


def edge():
    """a low wall along the round edge, as in the middle courtyard, and on it three heaps of stone with a lamp and a small tree"""
    kit.rim(MID, R - .2, FEET, (96, 178), more=((112, 4, 5), (127, 3, 4), (148, 3, 5), (162, 3, 4)))
    kit.rim(MID, R - .2, FEET, (199, 216))


def hidden():
    """the drum runs on inside the hollow middle courtyard and the hollow broken tower, where nobody can see it"""
    free = kit.outdoors()
    own = [p for p in G if p not in NEAR and p[1] > FOOT + 3]
    for p in own:
        if far(p[0], p[2], mid_yard.SMALL) < mid_yard.SMALL_R - 1 and 78 <= p[1] < 89 or not any(free(add(p, (a, b, c))) for a in span(-2, 2) for b in span(-2, 2) for c in span(-2, 2)):
            del G[p]
            log['cells inside the neighbours'] += 1


def crumbs():
    """what the neighbours leave of a wall or a stone: one, two or three cells by themselves on theirs"""
    own = {p for p, v in G.items() if p not in NEAR and v in FULL}
    while own:
        ways = [own.pop()]
        for p in ways:
            for d in kit.SIX:
                q = add(p, d)
                if q in own:
                    own.remove(q)
                    ways.append(q)
        if len(ways) < 4:
            for p in ways:
                del G[p]
                log['crumbs beside the neighbours'] += 1


def heaps():
    for x, z, high in STONES:
        for a, b in ((0, 0), (1, 0), (0, 1), (1, 1), (0, 2), (1, 2)):
            for y in span(FEET, FEET + high - 1):
                G[x + a, y, z + b] = ROCK if y < FEET + high - 1 else MOSS
        for a, b in ((0, 0), (1, 1), (0, 1)):
            G[x + a, FEET + high, z + b] = TEAL
        G[x, FEET + high + 1, z + 1] = TEAL
        G[x + 2, FEET + 1, z + 1] = f'{L}capsule_lamp[facing=east]'
        log['heaps with a lamp'] += 1


def crags():
    for (x0, z0, y0), (x1, z1, y1), thick in CRAGS:
        for y in range(y0, y1, 3):                               # three rows alike, or their sides look like stairs
            t = (y + 1.5 - y0) / (y1 - y0)
            wide = thick * min(1, .62 + t) * min(1, .3 + (1 - t) * 1.9)
            at = [int(np.floor(a + t * (b - a))) + .5 for a, b in ((x0, x1), (z0, z1))]
            for c in disc(at, max(wide, 1.2)):
                for h in range(3):
                    G.setdefault((c[0], y + h, c[1]), ROCK)


def plants():
    trunks = parts('labyTree01c')
    for p in parts('labyTree01c_leaves'):
        kit.grow(p, trunks, (TEAL, kit.BLUE))
    for p in parts(r'fieldsBush0\d'):
        kit.bush((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), p['wide'])
    for p in parts(r'rockFields0[4-7](_0)?'):
        kit.boulder('boulder_group' if p['size'][1] < 2 else 'boulder', (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))))
    on_ledge = lambda p: far(p['mid'][0], p['mid'][2], mid_yard.SMALL) < 23 and p['mid'][2] < 62 and p['mid'][1] > 87       # thin ones there, or they hide the pillars
    for p in parts(r'decoFieldsVines0[12]C?(_0)?'):
        if not on_ledge(p):
            mid_yard.curtain(p)
    for p in parts(r'decoFieldsVines(Thin)?0[3-9]C?(_0)?') + [p for p in parts(r'decoFieldsVines0[12]C?(_0)?') if on_ledge(p) and p['size'][1] > 1]:
        kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])) + 1, int(np.floor(p['mid'][2])), max(2, round(p['size'][1])), max(1.2, p['wide'] * .6))
    chance = random.Random(9)
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS and p not in NEAR and add(p, (0, 1, 0)) not in G and add(p, (0, 1, 0)) not in KEEP):
        n, v = np.sin(x * .7 + 1.2 * np.sin(z * .4)) + np.sin(z * .63), chance.random()
        if v < (.16 if n > .5 else .02):
            G[x, y + 1, z] = L + 'amber_poppy'
            log['orange flowers'] += 1
        elif v < .42:
            G[x, y + 1, z] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


def build():
    random.seed(36)
    kit.EVERY[0] = True
    kit.measured(NAME)
    ground()
    edge()
    raised()
    stones()
    north_steps()
    G.update(NEAR)
    crags()
    kit.trim((COURSING, SMOOTH, MOSS, ROCK))
    kit.whole_corners()
    kit.hollow()
    G.update(NEAR)
    for n, p in kit.pieces():
        if n < 3 and p not in NEAR:
            del G[p]
    hidden()
    crumbs()
    heaps()
    for x, z in FLOORS:
        kit.ring(5, (x, FEET, z), 'up')
        KEEP.update((x + a, y, z + b) for a in span(-2, 2) for b in span(-2, 2) for y in span(FEET, FEET + 2))
    plants()


def check():
    hung = {p: v for p, v in NEAR.items() if any(w in v for w in (*kit.THROUGH, 'hanging_lamp', 'chain'))}         # some hang from what lies outside the room
    for p in hung:
        del G[p]
    kit.stands()
    G.update(hung)
    pits = [pit for pit in kit.check_pits.pits(G, True) if any(p not in NEAR and drum(p[0], p[2]) and p[1] >= FEET - 1 for p in pit)]
    print('pits', len(pits), [pit[0] for pit in pits[:8]], [sorted(pit)[-1] for pit in pits[:3]])
    seen, lost = kit.reach((11, 87, 37))
    for what, (x, y, z) in {'the lawn': (-4, FEET, 50), 'the south end': (2, FEET, 93), 'the terrace': (-17, TERRACE, 59), 'the large stones': (-6, 89, 75),
                            "the middle courtyard's ring": (1, 90, 62)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
        log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in NEAR])
    odd = [p for p in kit.bumps() if p not in NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthHub/cellHub_LowerCourtyard_B',
        'build_note': 'scripts/sr2/sky_lower_courtyard_b_70.py。走法：下層中庭 A 的草地（腳高 87）→ 往西下三格 → 草地（84）→ 沿著圓弧往南；西邊有樓梯上斷塔腳邊的高台（88），東邊有樓梯和大石塊（89、90、91、92）上中層中庭的下半圈（90）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。這一棟要放在塔 B、塔 C、斷塔、下層中庭 A 和中層中庭之後。',
        'joints': {'北（下層中庭 A，PR 297）': '那邊的矮邊在 x 8、z 38..41 留了四格寬的缺口（claude/lower-courtyard-a 的 2fbae78e9），從那裡走下來，樓梯在 x 2..7、z 39..41。',
                   '東（中層中庭）': '大石塊接到中層中庭西邊的石塊（腳高 92），再下到下半圈（90）；(0, 90, 66) 多放一塊當回程的踏腳石。',
                   '中間（斷塔）': '斷塔從高台裡穿出來，重疊的格子都算斷塔的。',
                   '東南（塔 B）': '草地鋪到塔 B 的圓牆邊，不改塔 B。'},
        'mechs': [],
        'not_built': {'穩定力場生成點（StabilizingFieldSpawner）': [[-18.2, 85.3, 68.3], [-16.1, 85.3, 73.9], [-10.5, 84.6, 82.3], [-7.7, 86, 41]],
                      '果樹（pogo、polaricherry）': [[-15, 88, 62.6], [-8.5, 88, 76.7]], '史萊姆生成點': 5, '菜地 ×2（胡蘿蔔）': [[-16.4, 84, 67.8], [-8.7, 84, 80.2]],
                      '可以打破的箱子 ×7': [[-22, 84, 62.4], [-21.4, 86, 68.5], [-9.9, 88, 54], [-5.4, 89, 72.3], [-2.5, 84, 62.8], [-2, 84, 90.2], [6.3, 85, 40.3]]},
        'decor': {'月環': 'labyrinth_moon_ring 立在大石柱上。SR2 是平放在石柱頂邊，我們的月環只能立著，和塔 B 一樣。',
                  '三塊地板的圓圈': 'SR2 是刻在石頭上的同心圓，先用平放的金環代替。',
                  '歪的石塊': 'SR2 這裡的石塊都是斜的，這裡全部擺正。'}}


def main():
    beside()
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
