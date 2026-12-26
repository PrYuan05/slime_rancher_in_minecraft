"""Dreamland 29, the huge windmill and its secret (SR2 zoneLabyrinthHub_B/cellHub_HugeWindmill and cellHub_WindmillSecret) at 70%: a round tower 200 high
on the way from Tower C to Dreamland, its three gold blades turning before the dome.

At its foot half a ring of stone, higher and higher blocks and a geyser that throws one up to the door in the east. Inside is a round hall with the mill's
shaft in the middle, three tall pillars and, high above, a gallery with stairs along the wall; the wall in the north-west has fallen, there one comes out
in an open pavilion with a gem collector: the secret.

Feet: the lower ring 93, its rim 95, the blocks 104, 109 and 117, the ledge before the door 119, the hall and the pavilion 121, the gallery 150, the last
landing 183. Mechanisms are not in the nbt; where they go is in dream_huge_windmill_mechs.json. The windmill's hub is in the nbt.
Run from the root of the repo: python -I scripts/sr2/dream_huge_windmill_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from pipe_lines import Laid
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, GLASS, MOSS, ROCK, TEAL, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, cell

NAME = 'dream_huge_windmill'
MID, PAV = (-179.5, -4.5), (-189.5, -15.5)                       # the tower, the pavilion
FLOOR, LEDGE = 121, 119
HALL, WALL = 13.3, 12.9                                          # how wide it is inside, down in the hall and in the shaft
DOOR = (-8, -2)                                                  # by z, in the east
BULGE = (-163.5, -4.5)                                           # a round rib on the tower, under the hub
HUB = (-152, 217, -5)
GALLERY, LANDING = 150, 183
GEYSER = (-154, 93, -9)                                          # SR2's is 0.8 of a block further north, where the stones leave no room
COLLECTOR = (-195, FLOOR + 1, -20)                               # its north-west lower corner
CORNER, BAND = L + 'sky_round_corner', COPPER + '_round_corner'
SLAB, STAIR = SMOOTH + '_slab[type=bottom]', SMOOTH + '_stairs[facing=%s,half=%s,shape=straight,waterlogged=false]'


# --- 1 the tower ---

def levels():
    """row by row from below: the radius, first and last row, copper rows"""
    rows = [(18.3, 36, 92), (21.4, 93, 108), (20.2, 109, 116), (21.2, 117, 118), (20.2, 119, 120), (21.2, 121, 130), (18.1, 131, 133, 132), (16.9, 134, 164),
            (18.1, 165, 165), (16.9, 166, 178), (18.1, 179, 179), (16.9, 180, 187), (18.1, 188, 189, 188), (20, 190, 191), (22, 192, 193), (20, 194, 195),
            (16.9, 196, 206), (18.1, 207, 209, 208), (19.4, 210, 212, 211), (23.8, 213, 218)]
    for r, y0, y1, *copper in rows:
        cells = set(disc(MID, r))
        if 131 <= y0 < 213:
            cells |= {c for c in disc(BULGE, 3.6 + max(0, min(r, 18.1) - 16.9)) if c[0] > -170}
        for y in span(y0, y1):
            band = y in copper
            kit.rounded(cells, y, COPPER if band else SMOOTH if y in (y0, y0 + 1, y1 - 1, y1) else COURSING, BAND if band else CORNER)
    kit.dome(MID, 22.6, 219, 17.6, SMOOTH)


def inside():
    """the hall, the shaft over it and the dome are empty"""
    kit.carve(disc(MID, HALL), span(FLOOR, 130))
    kit.carve(disc(MID, WALL), span(131, 212))
    for y in span(213, 234):
        r = 17.4 if y < 219 else 22.6 * np.sqrt(max(0, 1 - ((y - 218) / 17.6) ** 2)) - 2.2
        if r > 1:
            kit.carve(disc(MID, r), (y,))


def windows():
    """two rows of slim windows, each on its sill, and the arcade under the dome"""
    ring = [c for c in disc(MID, 18.1) if far(*c, MID) > 16.9 and far(*c, BULGE) > 4.4]
    for y in (165, 179):
        for i in range(12):
            t = np.radians(15 + 30 * i)
            if abs((15 + 30 * i + 180) % 360 - 180) < 20:                                    # the rib
                continue
            kit.slits(MID, 16.9, [(MID[0] + 30 * np.cos(t), MID[1] + 30 * np.sin(t))], y + 1, 5, COPPER)
            for h in span(y + 2, y + 4):                                                     # and through the wall behind the glass
                for d in np.arange(WALL - .5, 17.5, .2):
                    c = int(np.floor(MID[0] + d * np.cos(t))), int(np.floor(MID[1] + d * np.sin(t)))
                    if G.get((c[0], h, c[1])) in (SMOOTH, COURSING):
                        del G[c[0], h, c[1]]
    posts = {min(ring, key=lambda c: abs((bearing(*c, MID) - a + 180) % 360 - 180)) for a in np.arange(7.5, 360, 15) if 20 < a < 340}
    lay(posts, span(196, 206), SMOOTH)
    lay([c for c in ring if c not in posts], (206,), SMOOTH)
    kit.soffit([(x, 205, z) for x, z in ring if (x, z) not in posts])
    log['pillars of the arcade'] += len(posts)


def nacelle():
    """what carries the blades: a round housing out of the dome, eastwards"""
    y0, z0 = HUB[1] + .5, HUB[2] + .5
    for x in span(-164, HUB[0] - 1):
        for y in span(HUB[1] - 6, HUB[1] + 6):
            for z in span(HUB[2] - 6, HUB[2] + 6):
                if np.hypot(y + .5 - y0, z + .5 - z0) <= 5.5 and (x, y, z) not in G and far(x, z, MID) > 17.4:
                    G[x, y, z] = COPPER if x in (HUB[0] - 1, HUB[0] - 4) else SMOOTH
    kit.ring(11, (HUB[0], HUB[1], HUB[2]), 'east', on=FULL | {None})                      # its corners reach past the housing
    kit.ring(5, (HUB[0], HUB[1], HUB[2]), 'east')
    G[HUB] = L + 'windmill_hub[facing=east,scale=10]'
    log['windmill'] += 1


# --- 2 round its foot ---

def sector(r0, r1, a0, a1, y0, y1, mid=MID):
    """part of a ring of stone (labyBlock_Arch): between two radii and two bearings, clockwise from above"""
    cells = [c for c in disc(mid, r1) if far(*c, mid) > r0 and (bearing(*c, mid) - a0) % 360 <= a1 - a0]
    for y in span(y0, y1):
        kit.rounded(cells, y, SMOOTH if y in (y0, y0 + 1, y1 - 1, y1) else COURSING, CORNER)
    log['blocks round the foot'] += 1


def foot():
    sector(17, 35, 180, 360, 76, 92)
    sector(27.5, 36.4, 270, 360, 90, 94)
    sector(17, 32.4, 150, 240, 93, 103)
    sector(17, 32, 270, 336, 93, 108)
    sector(17, 26, 270, 326, 109, 116)
    sector(28, 35, 266, 270, 93, 93)                                                         # a step up to the rim, and one within
    sector(26, 27.6, 341, 349, 93, 93)


def pipe():
    """labyPipe02: up along the tower and into its wall"""
    for q in box((-168, -163), (110, 114), (7, 11)):
        G[q] = SMOOTH
    s = Laid()
    s.seat((-162, 112, 9), '+x')
    s.straight((-161, 112, 9), (-161, 112, 9), axis=0)
    s.piece('elbow', (-160, 112, 9), '+x', '-y')
    s.straight((-158, 70, 9), (-158, 109, 9), rings=(72, 89, 105))
    G.update(s)
    log['pipe cells'] += len(s)


# --- 3 the hall ---

def door():
    """in the east, up two steps from the ledge"""
    zs = span(*DOOR)
    kit.carve([(x, z) for x in span(-167, -157) for z in zs], span(FLOOR, 126))
    kit.carve([(x, z) for x in span(-161, -157) for z in zs], (LEDGE, LEDGE + 1))
    for z in zs:
        G[-162, LEDGE + 1, z] = STAIR % ('west', 'bottom')
        G[-161, LEDGE, z] = STAIR % ('west', 'bottom')
    for x in span(-167, -157):
        if (x, 127, DOOR[0]) in G:
            G[x, 126, DOOR[0]], G[x, 126, DOOR[1]] = L + 'sky_arch_corner[turn=6]', L + 'sky_arch_corner[turn=2]'


def hall():
    kit.body(MID, ((3.4, FLOOR, 162, FLOOR, FLOOR + 2, FLOOR + 14, 162),))                   # the shaft of the mill
    for x, z in ((-173, 5), (-170, -13), (-191, -1)):
        kit.column((x, z), FLOOR, 142)
    for y, d in ((139, 17), (144, 11), (155, 13)):                                           # its wheels: SR2 has them turning
        for i in span(4, d // 2 - 1):
            for a, b in FLAT:
                G[-180 + a * i, y, -5 + b * i] = COPPER
        kit.ring(d, (-180, y + 1, -5), 'up', on={*FULL, None})
        log['wheels of the mill'] += 1


def gallery():
    """a ledge high up in the shaft and the stairs that wind up along the wall, once round"""
    lay([c for c in disc(MID, WALL + .6) if far(*c, MID) > 10.2], (GALLERY - 1,), SMOOTH)
    for a, feet, rise in ((180, 150, 8), (90, 158, 8), (0, 166, 8), (-90, 174, 9)):
        kit.winding(MID, 7.6, WALL + .4, (a, a - 90), feet, rise, rails=(.9, 0), beyond=1)
    for x, z in disc(MID, WALL):
        if far(x, z, MID) > 7.6 and 135 < bearing(x, z, MID) <= 181:
            G[x, LANDING - 1, z] = G[x, LANDING - 2, z] = SMOOTH


def lamps():
    """labyLamp-like capsules on the walls: in the hall, on the gallery and up the stairs"""
    for y in (FLOOR + 3, GALLERY + 2, 163, 174, 187, 200):
        for (a, b), side in kit.SIDE.items():
            out = {'east': 'west', 'west': 'east', 'north': 'south', 'south': 'north'}[side]
            for i in range(6, 14):
                p = (-180 + a * i, y, -5 + b * i)
                if p not in G and G.get((p[0] + a, y, p[2] + b)) in FULL and all((p[0], y - h, p[2]) not in G for h in (1, 2)):
                    G[p] = f'{L}capsule_lamp[facing={out}]'
                    log['capsule lamps'] += 1
                    break


# --- 4 the secret ---

def pavilion():
    hold = {p for p in G if far(p[0], p[2], MID) < 21.3}
    keep = {p: G[p] for p in hold}
    for r, y0, y1, *copper in ((5, 113, 114), (7.2, 115, 115), (8.6, 116, 116), (9.6, 117, 117), (10.4, 118, 120, 120), (10.4, 127, 129, 128)):
        for y in span(y0, y1):
            kit.rounded(disc(PAV, r), y, COPPER if y in copper else SMOOTH, BAND if y in copper else CORNER)
    lay(disc(PAV, 9.3), (120,), SMOOTH)
    lay(disc(PAV, 9.3), (127, 128), SMOOTH)
    kit.dome(PAV, 9.6, 130, 8.4, SMOOTH)
    G.update({p: v for p, v in keep.items() if not (p[1] <= 128 and far(p[0], p[2], PAV) < 9.3 and G.get(p) == SMOOTH)})
    way = [c for c in disc(PAV, 9.4) if far(*c, MID) >= HALL - .3 and 189 <= bearing(*c, MID) <= 243]
    kit.carve(way, span(FLOOR, 126))
    kit.carve([c for c in disc(PAV, 9.4) if far(*c, MID) > 21.2], span(FLOOR, 126))
    for c in ((-196, -9), (-198, -15), (-195, -22), (-189, -24), (-182, -13), (-191, -6)):
        kit.post(c, FLOOR, 126)
    kit.rim(PAV, 10.4, FLOOR, (128, 282))
    c = (COLLECTOR[0] + 1.5, COLLECTOR[2] + 1.5)
    kit.rounded(disc(c, 2.9), FLOOR, SMOOTH, CORNER)                                         # the collector's round step
    for x, z in disc(PAV, 9.2):                                                              # grass between the step and the middle
        if (x, FLOOR, z) not in G and 3.6 < far(x, z, (-191.5, -14)) < 6.3 + .8 * np.sin(x * .9 + z * .5) and far(x, z, MID) > 12:
            G[x, FLOOR - 1, z] = MOSS
    for shape, p in (('low', (-191, FLOOR, -24)), ('low', (-198, FLOOR, -12)), ('round', (-198, FLOOR, -18)), ('tall', (-195, FLOOR, -11))):
        kit.pot(shape, p, 'blue')
    for x, z in ((-194, -14), (-190, -20), (-189, -12)):                                     # SR2 has strings of little lamps between the pillars
        kit.strand(x, 125, z, 'lamp_chain', [L + 'hanging_lamp[part=1,rotation=0]', L + 'hanging_lamp[part=0,rotation=0]'])
    log['pavilion'] += 1


# --- 5 what grows ---

def hug(lo, hi):
    """decoFieldsVines01: a curtain of leaves flat on the wall, one block thick, longest in the middle"""
    mid, wide, long = ((lo[0] + hi[0]) / 2, (lo[2] + hi[2]) / 2), max(hi[0] - lo[0], hi[2] - lo[2]) / 2 + .8, hi[1] - lo[1]
    top = int(np.ceil(hi[1])) - 1
    for x, z in disc(mid, wide):
        y1 = top - int(round(1.2 * (far(x, z, mid) / wide) ** 2))
        for y in range(y1, y1 - max(2, round(long * (1 - .55 * (far(x, z, mid) / wide) ** 2) + random.uniform(-1.4, .6))), -1):
            p = (x, y, z)
            if p in KEEP or p in G and G[p] != TEAL or not any(G.get((x + a, y, z + b)) in FULL for a in (-1, 0, 1) for b in (-1, 0, 1)):
                break
            G[p] = TEAL
    log['curtains of leaves'] += 1


def ivy():
    """decoFieldsVines, where SR2 has them: thick leaves on the tower's east side, thin ivy elsewhere"""
    for p in parts('decoFieldsVines01_0'):
        if p['mid'][2] > -27 or p['lo'][1] < 120:
            hug(p['lo'], p['hi'])
    for p in parts(r'decoFieldsVines(0[278]|01B|Thin\d\d)B?(_0)?'):
        wide = max(p['size'][0], p['size'][2])
        kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])) + 1, int(np.floor(p['mid'][2])), max(2, round(p['size'][1])), max(1.4, wide * .8))


def hedge():
    """the green ring at the foot of the arcade"""
    for x, z in disc(MID, 19.9):
        if far(x, z, MID) > 17 and (x, 196, z) not in G:
            high = 1.6 + 1.1 * np.sin(bearing(x, z, MID) * .31) + .5 * np.sin(bearing(x, z, MID) * .83) + (.6 if far(x, z, MID) < 19 else -.4)
            for y in span(196, 196 + int(max(0, high))):
                kit.leaf((x, y, z), TEAL)
    log['hedge'] += 1


def garland():
    """the leaves that hang between the tower and the lonely rock in the north-east"""
    a, b = np.array((-166.5, 130.5, -20.5)), np.array((-153.5, 126.5, -43.5))
    last = None
    for t in np.arange(0, 1.001, .01):
        q = a + (b - a) * t
        p = (int(np.floor(q[0])), int(np.floor(q[1] - 4 * np.sin(np.pi * t))), int(np.floor(q[2])))
        while last and last != p:                                                            # face to face, never only by an edge
            i = next(i for i in (1, 0, 2) if last[i] != p[i])
            last = tuple(v + (np.sign(p[k] - v) if k == i else 0) for k, v in enumerate(last))
            last = tuple(int(v) for v in last)
            kit.leaf(last, TEAL)
            for h in range(1, int(1.5 + 5 * np.sin(4 * np.pi * t) ** 2 + random.random())):     # in four bunches
                kit.leaf(add(last, (0, -h, 0)), TEAL)
        last = p
    log['garland'] += 1


def stones():
    for p in parts('rockFields07_0') + parts('rockFieldsGrp0[234](_0)?') + parts('rockFields05_0'):
        big = p['size'][1] > 1.75
        kit.boulder('boulder_tall' if p['size'][1] > 3 else 'boulder' if big else 'boulder_group', cell(p))
    for p in parts('decoFieldsRock0[67]') + parts('rockFieldsGrp01(_0)?'):
        kit.boulder('pebbles', cell(p), 3)


def fields():
    kit.flowers([p for p, v in G.items() if v == MOSS and add(p, (0, 1, 0)) not in G and p not in kit.NEAR], .12)


# --- 6 all of it ---

def build():
    random.seed(29)
    kit.measured(NAME)
    kit.beside('dream_pathway', lambda x, y, z: x < -128)
    G.update(kit.rocks(NAME))
    kit.tidy_grass()
    foot()
    levels()
    inside()
    windows()
    nacelle()
    pavilion()
    door()
    hall()
    gallery()
    pipe()
    kit.hollow()
    lamps()
    G.update(kit.NEAR)
    KEEP.update(box((COLLECTOR[0], COLLECTOR[0] + 2), (FLOOR, FLOOR + 2), (COLLECTOR[2], COLLECTOR[2] + 2)))
    KEEP.update(box((GEYSER[0] - 1, GEYSER[0] + 1), (GEYSER[1], GEYSER[1] + 32), (GEYSER[2] - 1, GEYSER[2] + 1)))
    KEEP.update(box((-169, -157), (LEDGE, 126), DOOR))
    stones()
    hedge()
    ivy()
    garland()
    kit.no_pits(shut=False)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    goals = {'the hall': (-179, FLOOR, 5), 'the pavilion': (-189, FLOOR, -18), 'before the collector': (-191, FLOOR, -17), 'the ledge': (-160, LEDGE, -5)}
    for name, start, goals in (('from the hall', (-179, FLOOR, 5), goals), ('from the gallery', (-168, GALLERY, -5), {'the last landing': (-190, LANDING, -3)}),
                               ('from the lower ring', (-156, 93, -5), {'the rim': (-147, 95, -8), 'the ring in the west': (-209, 93, -19)})):
        seen, lost = kit.reach(start)
        log['places ' + name] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 2.5 and abs(q[2] - z) < 2.5 and abs(q[1] - y) < 1]
            log[f"{name} {'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    taken = [p for p in box((GEYSER[0] - 1, GEYSER[0] + 1), (GEYSER[1], GEYSER[1] + 32), (GEYSER[2] - 1, GEYSER[2] + 1)) if p in G]
    assert not taken, ('in the geyser or over it', taken)
    for a, b, climb in ((GEYSER, (-159, LEDGE, -5), 30), ((-209, 93, -19), (-206, 104, -5), 12), ((-206, 104, -5), (-158, 109, -21), 12), ((-158, 109, -21), (-168, 117, -22), 12),
                        ((-168, 117, -22), (-159, LEDGE, -5), 12), ((-172, FLOOR, 0), (-173, 143, 5), 24), ((-173, 143, 5), (-168, GALLERY, -5), 12)):
        log[f'by air {a} to {b}, {climb} up at most: {kit.fly(a, b, climb=climb, reach=60)}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthHub_B/cellHub_HugeWindmill、cellHub_WindmillSecret',
        'build_note': f'scripts/sr2/dream_huge_windmill_70.py。塔中心 {MID}，密室圓亭中心 {PAV}。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。會轉的葉片在 nbt 裡（labyrinth_windmill_hub，scale=10）。',
        'joints': {'東': f'從步道的花園（第 1 棟，腳高 113）飛過來，落在塔腳的環狀平台（腳高 93，外圈 95）；間歇泉噴到東門（x -158，z {DOOR[0]}..{DOOR[1]}，門前腳高 {LEDGE}）。',
                   '西北': '密室圓亭，只從大廳進得去（或用飛的）。'},
        'mechs': [
            {'kind': 'labyrinth_geyser_small（小噴泉）', 'sr2_node': 'labyGeyser', 'at': GEYSER, 'sr2_centre_mod': [-153.7, 93.4, -9.3], 'block': 'mcslime:labyrinth_geyser_small[cell=4,patina=false]',
             'cells': '3×3 一起放：dx、dz 各 -1..1，cell=(dz+1)*3+(dx+1)；mod／struct 是中心格。', 'target_y': 122, 'place_note': '噴 29 格高，再往西飄 5 格落在門前。上面 32 格都是空的。'},
            {'kind': 'shadow_plort_collector（寶石收集器）', 'sr2_node': 'objLabyShadowPlortCollector_bronze-AnglerFountain', 'at': COLLECTOR, 'sr2_centre_mod': [-195.3, 122.8, -20.0], 'facing': 'east',
             'block': 'mcslime:shadow_plort_collector[claimed=false,facing=east,fill=0,small=true]', 'cells': '3×3×3；mod／struct 是西北下角，方塊本身放在正中間那格（各加 1）。', 'links_to': '待查（SR2 物件名稱有 AnglerFountain）'}],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '小桌、椅子、園藝工具': node('greenhouseTools'), '燈串': node('greenhouseLightsHanging')},
        'decor': {'改過的': ['葉片朝正東（SR2 往南偏 25 度），撐葉片的那條半圓柱也跟著轉到東邊。', '塔裡的石環在 SR2 會轉，這裡是三個不動的銅輪，用橫桿接在中間的軸上。',
                          '高處的走道比 SR2 寬一格，站得住人。', '大廳裡倒塌的石塊沒有做（靠在牆邊會很亂）。', '環狀平台的端面轉正，對齊正東西向。']}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
