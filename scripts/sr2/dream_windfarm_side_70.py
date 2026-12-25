"""Dreamland 16, the side way of the wind farm (SR2 zoneLabyrinthDreamland_C/cellGardenWing_WindFarm_Offshoot and cellGardenWing_TerraceOfClouds) at 70%:
a white rock in three steps on a round base, a slim lookout tower at its side, and a viaduct that runs north to a teleporter. Under it lies a round hall
nobody sees from above.

One jumps down from the wind farm's way up (building 15) on to the southern tower. From there: steps to the middle floor, the slope round the east on to
the top; over the edge to the lower walk and the arcade under the middle floor; north over the viaduct to the teleporter. The hall is behind an unstable
wall on the ledge below the north-eastern edge; geysers bring one up again.

Feet: southern tower 158, middle floor 161, the top 162 to 170, lower walk and arcade 151, teleporter 152, hall and its ledge 130, the tower's room 172.
Run from the root of the repo, after dream_windfarm_front_70.py and dream_stabilizer_70.py: python -I scripts/sr2/dream_windfarm_side_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, PURPLE, VIOLET, COBALT, FULL, add, box, span, disc, far, bearing, lay, parts, post

NAME, UNDER = 'dream_windfarm_side', 'dream_cloud_terrace'
CORNER = L + 'sky_round_corner'
BASE, R = (-315.5, -405.5), 22.9                                 # the round base; the lower walk is its roof, the hall is cut into it
MIDDLE, SOUTH, TOWER = (-317.5, -398.5), (-319.5, -381.5), (-333.5, -399.5)
HALL, INSIDE = (-315.5, -406.5), 13.5
WALK, TOP, LOW, PORTAL_FEET, ROOM = 151, 161, 130, 152, 172
WAY = -320.5                                                     # the middle of the viaduct; SR2's is 12 degrees askew
PORTAL = (-321, -454)
DOOR = [(x, y, z) for x in span(-307, -303) for y in span(LOW, LOW + 4) for z in (-420, -419)]                 # the unstable wall
GEYSERS = {(-307, LOW, -430): WALK + 1, (-313, WALK, -422): 169, (-303, WALK, -389): 165, (-327, 0, -403): ROOM + 1, (-322, 0, -409): ROOM + 1, (-315, 0, -405): ROOM + 1}
HEAPS = ('ruinStairsRockRub', 'ruinRockRubble')


def of(*starts):
    return [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(starts)]


def whole(name, wanted):
    """the cells SR2's own pieces fill"""
    for x, z, y0, y1, _, i in np.load(f'{kit.HERE}/{name}_rocks.npz')['spans'].tolist():
        if i in wanted:
            for y in range(y0, y1):
                yield x, y, z


# --- what carries the rest ---

def masses():
    G.update(kit.rocks(NAME, [i for i in range(len(kit.PARTS)) if i not in set(of('cliffBase', 'areaCrag', 'mtnRock'))]))
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    kit.body(BASE, ((R, 110, 129), (R, 138, 141), (R - .7, 142, 146), (R, 147, 150)))
    kit.body(MIDDLE, ((14, 156, 160),))
    kit.body(SOUTH, ((5.6, 104, 143), (6.2, 144, 147), (5.6, 148, 151), (6.2, 152, 157)))
    kit.body(TOWER, ((5.2, 147, 150), (3.7, 151, 166), (4.2, 167, 170, 169), (3.7, 171, 171)))


def lookout():
    """the slim tower: over the top's western end a small room with an opening to each side, copper hoops, a dome"""
    ring = [c for c in disc(TOWER, 3.7) if far(*c, TOWER) > 2.6]
    for x, z in ring:
        across = min(abs(x + .5 - TOWER[0]), abs(z + .5 - TOWER[1]))
        for y in span(ROOM, ROOM + 7):
            if across > 1.2 or y > ROOM + 4:
                G[x, y, z] = SMOOTH
    kit.whole_corners()
    kit.soffit([(x, y, z) for x, z in ring for y in (ROOM + 4,)])
    kit.body(TOWER, ((4.2, ROOM + 8, 189, ROOM + 8, 189),))
    kit.dome(TOWER, 4.2, 190, 4.3)


def hall():
    """the terrace of clouds: a round hall in the base, a rock in its middle that spreads under the ceiling, one way in from the ledge"""
    for x, z in disc(BASE, R + 3):
        r = far(x, z, HALL)
        for y in span(LOW, 137):
            if r <= INSIDE:
                G.pop((x, y, z), None)
            elif r <= INSIDE + 2.2:
                G[x, y, z] = SMOOTH
    for x, y, z in box((-309, -301), (LOW, 137), (-420, -416)):  # the front of the way in, straight
        if far(x, z, HALL) > INSIDE:
            G[x, y, z] = SMOOTH
    for x, y, z in box((-307, -303), (LOW, LOW + 4), (-425, -412)):
        if y < LOW + 4 or abs(x + 305) < 2:
            G.pop((x, y, z), None)
            KEEP.add((x, y, z))
    for a in (24, 156, 200, 250):                                # half pillars along the wall
        c = (round(HALL[0] + (INSIDE - .6) * np.cos(np.radians(a))), round(HALL[1] + (INSIDE - .6) * np.sin(np.radians(a))))
        post(c, LOW, 137)
    for y, r in zip(span(LOW, 137), (2.9, 2.3, 2.3, 2.3, 2.3, 2.9, 3.6, 4.3)):    # SR2 calls it a tornado: white and lilac wind up round it
        for x, z in disc(HALL, r):
            G[x, y, z] = LILAC if (bearing(x, z, HALL) - 40 * (y - LOW)) % 180 < 62 else ROCK
    for x, z in disc(HALL, 5.4):
        r = far(x, z, HALL)
        if r > 4.4:
            G[x, 137, z] = COPPER
        G[x, LOW - 1, z] = COPPER if 3 < r <= 4 else LILAC if r > 4 else SMOOTH
    a, c = int(HALL[0] - .5), int(HALL[1] - .5)                  # three stone faces look down from it: ruinSlimeStatue03, 06 and 01
    for (x, y, z), back, face, turn, wide in (((a, LOW + 2, c + 3), (0, -1), 'sleeping', 0, 2.7), ((a, LOW + 3, c - 3), (0, 1), 'cracked', 8, 2.3), ((a + 3, LOW + 4, c), (-1, 0), 'laughing', 12, 2)):
        assert (x, y, z) not in G and G.get((x + back[0], y, z + back[1])) in FULL, ('no wall for the face', x, y, z)
        G[x, y, z] = f'mcslime:ruin_slime_statue_{face}[pose=wall,rotation={turn}]{{id:mcslime:ruin_slime_statue,Scale:{wide},Tilt:-30}}'
        KEEP.update(box((x - 1, x + 1), (y - 1, y + 1), (z - 1, z + 1)))
    wild = kit.rocks(UNDER, [i for i, p in enumerate(kit.measured(UNDER)) if not p['mesh'].startswith(('areaFieldsHill', 'cliffBase'))])
    kit.measured(NAME)
    for (x, y, z), state in wild.items():                        # white rocks along the wall
        if LOW <= y < 138 and 8 < far(x, z, HALL) <= INSIDE and (x, y, z) not in G and far(x, z, (-305, -418)) > 7 and far(x, z, (-319.5, -395.5)) > 3.4:
            G[x, y, z] = state
            log['rocks in the hall'] += 1
    for x, z in disc((-319.5, -395.5), 2.6):                     # a round bed at the southern side
        G[x, LOW, z] = LILAC if far(x, z, (-319.5, -395.5)) < 1.6 else SMOOTH


def arcade():
    """under the middle floor's southern half: a low vault one walks through, with a big arch to the south-east and one to the south-west"""
    for x, z in disc(MIDDLE, 14):
        if z >= -395 and far(x, z, SOUTH) > 6.4:
            for y in span(WALK, 155):
                if far(x, z, MIDDLE) > 12:
                    G[x, y, z] = SMOOTH
                else:
                    G.pop((x, y, z), None)
    vault = []
    for side in (1, -1):
        for x, z in disc(MIDDLE, 17):
            a, b = (x + .5 - MIDDLE[0]) * side, z + .5 - MIDDLE[1]
            deep, beside = (a + b) / 2 ** .5, (b - a) / 2 ** .5
            if not 10.5 < deep <= 15 or z < -395 or far(x, z, SOUTH) <= 6.4 or abs(beside) > 5.4:
                continue
            for y in span(WALK, 158):
                r = np.hypot(beside, max(0, y - 153))
                if r <= 3.6:
                    G.pop((x, y, z), None)
                    vault.append((x, y, z))
                elif r <= 5.4 and 12.5 < deep:
                    G[x, y, z] = SMOOTH
    kit.soffit(vault)


def viaduct():
    """two arches on tall piers from the lower walk to the teleporter's round floor"""
    x0, x1 = int(WAY - 3.5), int(WAY + 2.5)
    for z in span(-449, -427):
        for x in span(x0, x1):
            for y in span(148, WALK - 1):
                if (x, y, z) not in G or y == WALK - 1:
                    G[x, y, z] = SMOOTH
        for x in (x0, x1):                                       # a low wall on both sides, broken in places
            if z < -431 and (z * 7 + x) % 11 > 2:
                G[x, WALK, z] = SMOOTH if (z + x) % 9 > 2 else SMOOTH + '_slab[type=bottom]'
    for z in (-427, -438, -449):                                 # the piers, and what joins them above and below: long slots, round at both ends
        for x, y, zz in box((x0 + 1, x1 - 1), (97, 147), (z - 2, z)):
            if z < -427 or (x, y, zz) not in G:
                G[x, y, zz] = SMOOTH if y in (97, 98) else COURSING
    for mid in (-433, -444):
        for z in span(mid - 5, mid + 4):
            for y in (*span(97, 102), *span(142, 147)):
                if np.hypot(z + .5 - mid, y - 142 if y > 120 else 102 - y) > 4.2:
                    for x in span(x0 + 1, x1 - 1):
                        if (x, y, z) not in G:
                            G[x, y, z] = SMOOTH
    for x in (x0 + 1, x1 - 1):
        for z in span(-448, -431):
            if G.get((x, WALK - 1, z)) == SMOOTH:
                G[x, WALK - 1, z] = COPPER                       # a strip of copper along both sides
    kit.arch(WAY, (-432, -431), 153, 2.6, 3.7, SMOOTH, 'x', foot=WALK)
    kit.body((PORTAL[0] + .5, PORTAL[1] + .5), ((4.6, 147, 148), (5.9, 149, 150)))
    kit.platform(PORTAL, 5.9, PORTAL_FEET, SMOOTH)
    lay(disc((PORTAL[0] + .5, PORTAL[1] + .5), 3.4), (PORTAL_FEET - 1,), COPPER)
    for x in span(x0 + 1, x1 - 1):                               # half a step up to it
        z = next(z for z in span(-452, -444)[::-1] if (x, WALK, z) in G)
        G[x, WALK, z + 1] = SMOOTH + '_slab[type=bottom]'


# --- on top ---

def steps():
    """from the southern tower to the middle floor"""
    for x, z in disc(MIDDLE, 15.6):
        r = far(x, z, MIDDLE)
        if far(x, z, SOUTH) <= 5.8 and z > -389 and abs(x + .5 - SOUTH[0]) < 3.2:
            up = 2 if r > 14.8 else 4 if r > 14 else 6
            for y in span(158, 157 + up // 2):
                G[x, y, z] = SMOOTH


def walls():
    """the broken rings of masonry round the top, the fallen stones, the low walls"""
    high = [i for i in of('labyBlock_Arch') if kit.PARTS[i]['lo'][1] > 159]
    for p in whole(NAME, set(high)):
        if p not in G and p not in KEEP and p[1] >= WALK:
            G[p] = SMOOTH
            log['masonry round the top'] += 1
    cubes = [i for i in of('labyBlock_Cube0') if kit.PARTS[i]['lo'][1] > 155]
    for p in [*whole(NAME, set(cubes)), *kit.rocks(NAME, [i for i in range(len(kit.PARTS)) if i not in set(of(*HEAPS))])]:
        if p not in G and p not in KEEP and p[1] >= WALK:
            G[p] = SMOOTH
            log['fallen stones'] += 1
    for p in parts('ruinBlockRailing01', lambda p: p['mid'][1] > WALK and p['mid'][2] > -430):
        kit.low_wall(p)
    kit.trim((SMOOTH,))


def geysers():
    for x, y, z in list(GEYSERS):
        if not y:
            y = next(h for h in span(155, 175)[::-1] if G.get((x, h - 1, z)) in FULL)
        FEET[x, z] = y
        lay(disc((x + .5, z + .5), 2.6), (y - 1,), SMOOTH)
        for p in box((x - 1, x + 1), (y, y + 6), (z - 1, z + 1)):
            G.pop(p, None)
            KEEP.add(p)


FEET = {}


def grow():
    trunks = parts('labyTree01[abc]_LOD00')
    for p in parts('labyTree01c?b?_leaves.*'):
        try:
            kit.grow(p, trunks)
        except AssertionError as why:
            log[f'no tree: {why}'] += 1
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    for p in parts('fieldsBush0[12].*'):
        kit.bush(at(p), p['wide'], COBALT)
    kit.staffs()
    for p in parts('rockFields0[1-9].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_tall' if p['size'][1] > 3 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.6)


def below():
    """what stands and hangs in the hall"""
    kit.measured(UNDER)
    kit.hangings(lambda p: far(p['mid'][0], p['mid'][2], HALL) < INSIDE - 1, 138)
    kit.staffs()
    kit.vines(lambda p: p['size'][1] > 1 and far(p['mid'][0], p['mid'][2], HALL) < INSIDE)
    for a in (40, 100, 190, 285, 330):
        x, z = int(HALL[0] + 9.5 * np.cos(np.radians(a))), int(HALL[1] + 9.5 * np.sin(np.radians(a)))
        kit.boulder('boulder' if a % 20 else 'boulder_group', (x, LOW, z))
    kit.measured(NAME)


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .08 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(16)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_windfarm_front', lambda x, y, z: True)
    kit.beside('dream_stabilizer', lambda x, y, z: x < -255)
    kit.beside('dream_bells', lambda x, y, z: z < -340)
    for p in kit.NEAR:
        del G[p]
    masses()
    viaduct()
    kit.hollow()
    hall()
    arcade()
    lookout()
    steps()
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the buildings beside this one'] += 1
        del G[p]
    G.update(kit.NEAR)
    walls()
    geysers()
    kit.no_pits(shut=False)
    grow()
    below()
    for _, p in kit.pieces():                                    # leaves that lost their wall
        bit, todo = {p}, [p]
        while todo:
            q = todo.pop()
            for d in kit.SIX:
                n = add(q, d)
                if n not in bit and G.get(n) in (PURPLE, VIOLET):
                    bit.add(n)
                    todo.append(n)
        if not any('_tree[' in G.get(add(q, d), '') for q in bit for d in kit.SIX):
            for q in bit:
                if q not in kit.NEAR and G[q] in (PURPLE, VIOLET):
                    del G[q]
                    log['loose leaves taken away'] += 1
    for p in [p for p, v in G.items() if 'wisteria' in v and p not in kit.NEAR and G.get(add(p, (0, 1, 0))) is None]:
        while 'wisteria' in G.get(p, ''):
            del G[p]
            p = add(p, (0, -1, 0))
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
    here = lambda x, z: x < -285 and z < -372
    for start, name, goals in (((-320, 158, -379), 'the southern tower', {'the middle floor': (-318, TOP, -389), 'the slope': (-300, 164, -400), 'the top': (-320, 169, -404), 'its western end': (-329, 169, -400),
                                                                          'the lower walk': (-300, WALK, -388), 'the arcade': (-318, WALK, -391), 'the teleporter': (PORTAL[0], PORTAL_FEET, PORTAL[1]),
                                                                          'the ledge before the hall': (-305, LOW, -423)}),
                               ((-305, LOW, -423), 'the ledge', {'the hall': (-315, LOW, -396)}),
                               ((-300, WALK, -388), 'the lower walk', {'the arcade': (-318, WALK, -391), 'the teleporter': (PORTAL[0], PORTAL_FEET, PORTAL[1]), 'the west': (-337, WALK, -406), 'the northern geyser': (-311, WALK, -424)})):
        seen, lost = kit.reach(start, here)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
            print(f"{'one can walk' if near else 'NO WAY'} from {name} to {what}{' and back' if any(q not in lost for q in near) else ''}")
    for a, b in (((-319, 169, -404), (-333, ROOM, -400)), ((-313, WALK, -424), (-312, 168, -411)), ((-303, WALK, -387), (-300, 163, -396)), ((-307, LOW, -427), (-311, WALK, -424))):
        print('flight', a, b, kit.fly(a, b), 'with the upgrade', kit.fly(a, b, climb=24))
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    both = [p for name in (UNDER, NAME) for p in list(kit.measured(name))]
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in both if key in p['path']})
    flames = []
    for p in parts('PrismaBarrierPlane 0 A'):
        w, h, d = p['size']
        flames.append({'mod': [round(p['mid'][0], 1), round(p['lo'][1], 1), round(p['mid'][2], 1)], 'width': round(float(np.hypot(w, d)), 1), 'height': round(h, 1),
                       'way': f'從圓心往外約 {round(bearing(p["mid"][0] - .5, p["mid"][2] - .5, MIDDLE))} 度，沿著台地的邊（SR2 的盒子東西 {w:.1f}、南北 {d:.1f}）'})
    geyser = lambda at, to: {'kind': 'labyrinth_geyser_small（小噴泉）', 'sr2_node': 'Constructs/labyGeyser', 'at': (at[0], FEET[at[0], at[2]], at[2]), 'block': 'mcslime:labyrinth_geyser_small[cell=4,patina=false]',
                             'cells': '3×3 一起放：dx、dz 各 -1..1，cell=(dz+1)*3+(dx+1)。', 'target_y': to, 'place_note': '噴多高 SR2 沒有寫在模型裡，先照要送到的那一層。'}
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_C/cellGardenWing_WindFarm_Offshoot + cellGardenWing_TerraceOfClouds',
        'build_note': f'scripts/sr2/dream_windfarm_side_70.py。腳高：南塔 158、中層 {TOP}、頂上 162 到 170、下層走道和拱廊 {WALK}、傳送門 {PORTAL_FEET}、地下圓廳 {LOW}、瞭望塔房間 {ROOM}。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。先放風車田前段（第 15 棟）和花園穩定塔（第 14 棟），再放這一棟。',
        'joints': {'南': '風車田前段（第 15 棟）的小圓台（腳高 159）跳到南塔頂（腳高 158）。'},
        'mechs': [
            {'kind': '傳送門', 'sr2_node': 'Constructs/objLabyrinthPortal_staticDown (1)', 'at': (PORTAL[0], PORTAL_FEET, PORTAL[1]), 'block': 'mcslime:labyrinth_warp_pad', 'cells': '3×3，at 是正中間，腳高那一層。',
             'sr2_centre_mod': [-322.4, 152, -453.1], 'note': '橋從斜 12 度改成正南北，所以位置往東移 1.9 格。SR2 有一隻 Sloomber Gordo 坐在傳送門上，餵飽才開。通到哪裡不確定。'},
            *(geyser(at, to) for at, to in GEYSERS.items()),
            {'kind': '不穩定牆（Discordant Wall）', 'at': list(min(DOOR)), 'block': 'mcslime:unstable_wall', 'cells_mod': [list(p) for p in sorted(DOOR)], 'sr2_centre_mod': [-305.2, 132.8, -419.7],
             'note': '5 寬、5 高、兩層厚，擋在外面的岩台和地下圓廳中間；要有 Nullifier 才打得開。'}],
        'not_built': {'彩虹火焰（PrismaBarrier，用 FlameWall，不是方塊）': flames, 'Sloomber Gordo（坐在傳送門上）': [[PORTAL[0], PORTAL_FEET, PORTAL[1]]], '寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '光輝史萊姆（Radiant）的觸發點，在地下圓廳': node('SORadiant'),
                      '雞窩': node('nestChicken'), '薄荷芒果樹 treeMango03': node('treeMango03'), '旗子和告示牌 objSign01': node('objSign01')},
        'decor': {'石雕史萊姆': 'ruin_slime_statue_sleeping、cracked、laughing 各一，嵌在圓廳中間的岩柱上', '改過的': ['高架橋和傳送門改成正南北（SR2 斜 12 度）。']}}


def main():
    build()
    check()
    print(dict(log))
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
