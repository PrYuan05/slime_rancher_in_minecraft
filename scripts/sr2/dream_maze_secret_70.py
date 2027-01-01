"""Dreamland 25, the maze's secret way (SR2 zoneLabyrinthDreamland_B/cellSkybridges_TheMaze_Secret and TheMaze_SmallRoom) at 70%: out of the Shadow door in the
maze's hall a cave with old stone arches winds down to a room with a small shrine, where a startled slime sits; from there a lower, bare passage goes on to
a last round room with a hole in its floor. Down there is the Waterworks' outer court: the shaft's lower half is in ww_strand (maze_drop.py has the sizes).

SR2's cave is an open shell of single walls: here it is a hollow in one long lump of rock. Its arches stand askew there; here each lies along the grid.
Feet: 153 at the door, 141 in the room, 131 at the hole.
Run from the root of the repo, after dream_maze_70.py: python -I scripts/sr2/dream_maze_secret_70.py
"""
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import maze_drop as drop
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, ROCK, LILAC, COBALT, FULL, add, box, span, disc, far, lay, parts, spot

NAME = 'dream_maze_secret'
CORNER, SLAB, SHOULDER = L + 'sky_round_corner', SMOOTH + '_slab[type=bottom]', L + 'sky_arch_corner[turn=%d]'
WAYS = (((-377.5, 27, 153, 4.6, 6.8), (-376.5, 32, 151.4, 5, 7.5), (-375.5, 35, 150.4, 5, 7.5), (-371, 40, 149, 5, 7.5), (-365, 41.5, 147.6, 5, 7.5), (-361, 41.5, 146.4, 5, 7.5),
         (-354, 43, 144.4, 5, 8), (-347, 43, 142.6, 5, 8), (-340, 42.5, 141.2, 5.6, 8), (-333, 39, 141, 7, 9), (-330, 35.5, 141, 7.6, 9)),
        ((-329, 41, 141, 5, 9), (-327.5, 46, 138.4, 4.8, 9), (-326.5, 50, 136.4, 4.8, 9), (-325, 55, 136, 4.6, 8), (-320.5, 60, 135, 4.6, 7.5), (-316.5, 65, 133, 5, 8), (-315, 69, 132.4, 5, 8.5),
         (-313, 72, 132, 5.2, 9), (-309.5, 77, 131, 5.6, 10)),
        ((-304.5, 78.5, 131, 10, 18), (-304.5, 79.5, 131, 10, 18)))                    # along the middle of the caves: x, z, feet, half the width, height; the last is a round room
ARCHES = ((0, 'z', (29, 30)), (0, 'z', (34, 35)), (0, 'x', (-364, -363)), (0, 'x', (-351, -350)), (0, 'x', (-342, -341)), (1, 'z', (47, 48)), (1, 'z', (54, 55)), (1, 'z', (67, 68)))
SCREEN, NOOK, FEET = -325, ((-324, -318), (29, 35)), 141                               # the shrine beside the room: a wall with an arch, and a small room behind it
BEND = 39
SPIKE = ((-306, 69), 6.2, 126, 153)                                                    # the great spike of rock that hangs beside the last room


def cross(x, z):
    """where a cell lies in the caves: per way (how far from its middle, feet, half width, height, along it)"""
    out, q = [], np.array((x + .5, z + .5))
    for way in WAYS:
        best = None
        for k, (a, b) in enumerate(zip(way, way[1:])):
            p, d = np.array(a[:2]), np.array(b[:2]) - np.array(a[:2])
            raw = (q - p) @ d / (d @ d)
            t = np.clip(raw, 0, 1)
            off = np.linalg.norm(q - p - t * d)
            if best is None or off < best[0]:
                best = (off, *(a[i] + t * (b[i] - a[i]) for i in (2, 3, 4)), k + raw)
        out.append(best)
    return out


def shape(x, y, z, way, more=0.):
    """below 1 inside the cave (or `more` blocks outside it): straight walls, a round roof"""
    off, feet, r, high, _ = way
    r += .3 * np.sin(x * .8 + y * .5) * np.cos(z * .7 - y * .4)
    return (off / (r + more)) ** 2 + (max(0, y + .5 - round(feet) - 3) / (high - 3 + more)) ** 2


# --- the rock and the hollow in it ---

def cave():
    area = {(x, z): cross(x, z) for x in span(-390, -288) for z in span(26, 95)}
    area = {c: w for c, w in area.items() if min(v[0] - v[2] for v in w) < 4}
    for (x, z), ways in area.items():                            # the lump round the caves, thinner towards its foot
        for i, way in enumerate(ways):
            off, feet, r, high, along = way
            f = round(feet)
            deep = 11 * np.sqrt(max(0, 1 - (off / (r + 2.8)) ** 2)) + 1.5 * np.sin(x * .33) * np.cos(z * .29)
            for y in span(int(f - deep), int(f + high + 4)):
                if y < f - 3 and off < r + 2.8 or y >= f - 3 and shape(x, y, z, way, 2.6) < 1:
                    G.setdefault((x, y, z), ROCK)
    (x0, x1), (z0, z1) = NOOK                                    # and round the small room
    for x, y, z in box((x0 - 4, x1 + 8), (FEET - 12, FEET + 11), (z0 - 8, z1 + 8)):
        e = [abs(x + .5 - (x0 + x1 + 1) / 2) / 7.6, abs(z + .5 - (z0 + z1 + 1) / 2) / 7.8, abs(y + .5 - FEET - 2) / (7.4 if y > FEET + 2 else 12)]
        if sum(v ** 2.8 for v in e) < 1 + .1 * np.sin(x * .7 + z * .5):
            G.setdefault((x, y, z), ROCK)
    c, r, low, top = SPIKE
    for y in span(low, top):
        rr = r * min(1, ((y - low + 1) / (top - low)) ** .62, np.sqrt(max(0, (top + 4 - y) / 9)))
        for x, z in disc(c, rr + .4 * np.sin(y * .9)):
            G.setdefault((x, y, z), ROCK)
    room = {}
    for (x, z), ways in area.items():
        inside = [w for w in ways if w[0] < w[2] + .5]
        if not inside:
            continue
        way = min(inside, key=lambda w: w[0] / w[2])
        f = round(way[1])
        for y in span(f, f + max(11, int(way[3]) + 1)):
            if any(shape(x, y, z, w) < 1 for w in inside if y >= round(w[1])):
                room[x, y, z] = way
    near = lambda p: sum(add(p, d) in room for d in kit.SIX)
    for _ in range(5):                                           # no single holes in the walls, no single stones left standing out of them
        fill = [p for p in room if near(p) < 3]
        dig = [p for p in {add(q, d) for q in room for d in kit.SIX if d[1] >= 0} if p not in room and G.get(p) == ROCK and near(p) > 3]
        for p in fill:
            del room[p]
        for p in dig:
            room[p] = min(cross(p[0], p[2]), key=lambda w: w[0] / w[2])
    for p in room:
        G.pop(p, None)
    for (x, y, z), way in room.items():
        p = (x, y - 1, z)
        if p not in room:
            for h in (1, 2):
                G[x, y - h, z] = ROCK
            G[p] = LILAC if y >= 139 and y == round(way[1]) else ROCK
    for y in span(drop.SEAM, drop.FEET - 1):                     # the hole in the last room's floor, and the rock round it
        for x, z in drop.SHELL:
            G.setdefault((x, y, z), ROCK)
        for x, z in drop.HOLE:
            G.pop((x, y, z), None)
            room[x, y, z] = None
    return room


def arches(room):
    """the old stone arches across the caves: legs and half a ring, two blocks deep, let into the rock"""
    for i, axis, at in ARCHES:
        way, k = np.array(WAYS[i]), 0 if axis == 'x' else 1
        mid, feet, r = (np.interp(at[1], way[:, k], way[:, c]) for c in (1 - k, 2, 3))
        mid, low = np.floor(mid) + .5, min(round(np.interp(a + .5, way[:, k], way[:, 2])) for a in at)
        r0, spring = round(r) - .4, low + 2
        for a in span(int(mid - r0 - 4), int(mid + r0 + 4)):
            for y in span(low, low + 12):
                for b in at:
                    p = (a, y, b) if axis == 'z' else (b, y, a)
                    if np.hypot(a + .5 - mid, max(0, y - spring)) <= r0:
                        if G.get(p) == ROCK and G.get(add(p, (0, -1, 0))) != LILAC:
                            G.pop(p)
                            room[p] = None
                    elif p in room:
                        room.pop(p)
                        G[p] = SMOOTH
        kit.arch(mid, at, spring, r0, r0 + 2.1, SMOOTH, 'x' if axis == 'z' else 'z', foot=low - 1)
        log['stone arches'] += 1
    kit.soffit([p for p in room if p not in G and any((p[2] if axis == 'z' else p[0]) in at for _, axis, at in ARCHES)])


def shrine(room):
    (x0, x1), (z0, z1) = NOOK
    for x, y, z in box((SCREEN - 1, x1 + 1), (FEET - 1, FEET + 6), (z0 - 1, z1 + 1)):
        if (x, y, z) in G or x < x0:
            G[x, y, z] = SMOOTH
            room.pop((x, y, z), None)
    for p in [p for p in room if p[0] >= SCREEN - 1 and p[2] <= BEND]:     # the wall goes on to where the lower passage begins
        G[p] = SMOOTH if p[0] <= SCREEN else ROCK
        del room[p]
    for x, y, z in box((x0, x1), (FEET, FEET + 4), (z0, z1)):
        G.pop((x, y, z), None)
        KEEP.add((x, y, z))
    mid = (z0 + z1) // 2
    for x in (SCREEN - 1, SCREEN):                               # the arch from the room
        for y in span(FEET, FEET + 4):
            for z in span(mid - 2, mid + 2):
                G.pop((x, y, z), None)
                KEEP.add((x, y, z))
        for z, turn in ((mid - 2, 6), (mid + 2, 2)):
            G[x, FEET + 4, z] = SHOULDER % turn
    lay([(x, z) for x in span(x0, x1) for z in span(z0, z1)], (FEET - 1,), LILAC)
    for x, y, z in box((x1 - 1, x1), (FEET, FEET), (mid - 1, mid + 1)):                                                    # the slime's seat, between two pillars, under a flat arch
        G[x, y, z] = SMOOTH
    for z in (mid - 3, mid + 3):
        lay([(x1, z), (x1 - 1, z)], span(FEET, FEET + 4), SMOOTH)
    for z, turn in ((mid - 2, 6), (mid + 2, 2)):
        G[x1, FEET + 4, z] = SHOULDER % turn


def low_walls():
    """along the room's north-western side, with pots on them"""
    for x in span(-338, -329):
        z = 36 if x < -335 else 33 if x < -332 else 31
        z = next((k for k in range(z - 5, z + 3) if (x, FEET, k) not in G and (x, FEET - 1, k) in G and all((x, FEET + h, k) not in G for h in (1, 2))), None)
        if z is not None:
            G[x, FEET, z] = SMOOTH
            G[x, FEET + 1, z] = SLAB
    log['low walls'] += 1


# --- slimes, lamps, plants ---

def fittings():
    mid = sum(NOOK[1]) // 2
    for p in kit.PARTS:
        if p['mesh'].startswith('ruinSlimeStatue04'):
            p['look'] = [-1.0, 0.0, 0.0]
    kit.slimes(lambda p: (NOOK[0][1] - 1, FEET + 1, mid))
    kit.staffs()
    for p in parts('CaveStal0[12].*'):                           # stones that hang from the roof
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        if p['size'][1] > 12 or not (top := next((y for y in span(round(p['lo'][1]) - 2, round(p['hi'][1]) + 4) if (x, y, z) not in G and G.get((x, y + 1, z)) in FULL), None)):
            continue
        floor = next((y for y in range(top, top - 14, -1) if (x, y - 1, z) in G), top)
        long = min(round(p['size'][1] * .7), top - floor - 4)
        for h in range(long):
            for a, b in disc((x + .5, z + .5), 1.6 * (1 - h / long)) or [(x, z)]:
                if G.get((a, top + 1 - h, b)) or h == 0:
                    G.setdefault((a, top - h, b), ROCK)
        log['hanging stones'] += long > 1


def plants():
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    for i, p in enumerate(parts('mesh_labyPottery01.*')):
        kit.pot(('round', 'low')[i % 2], at(p), ('dream', 'blue')[i % 2])
    for p in parts('rockFields0[1-9].*', lambda p: 1.3 < p['wide'] < 5):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.2 and p['mid'][2] > 27)
    door = set(box((SCREEN - 4, SCREEN + 3), (FEET, FEET + 9), (NOOK[1][0], NOOK[1][1])))
    for p in [p for p, v in G.items() if p in door and ('leaves' in v or 'wisteria' in v or 'canopy' in v)]:         # nothing hangs before the shrine's arch
        del G[p]
    for p in [p for p, v in G.items() if 'leaves' in v and p not in kit.NEAR and p not in kit.CROWNED and not any(add(p, d) in G for d in kit.SIX)]:
        del G[p]


def fields(room):
    for x, y, z in sorted(room):
        if G.get((x, y - 1, z)) == LILAC and (x, y, z) not in G and (x, y, z) not in KEEP and random.random() < .12:
            G[x, y, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


def glow(room):
    """SR2's two lights where the lower passage meets the last room, and one more across the hole; nobody sees what shines there either"""
    for p in ((-313, 134, 70), (-309, 136, 77), (-299, 138, 82)):
        assert p in room and p not in G, p
        G[p] = 'minecraft:light[level=15,waterlogged=false]'
        log['unseen lights'] += 1


def frame():
    """the round frame on the floor about the hole, and the steel lining under it"""
    known = len(trim.book())
    drop.rim(trim)
    held = trim.place(G)
    G.update(held)
    log['cells of the frame round the hole'] = len(held)
    for v in held.values():
        for e in json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])]):
            assert min(e['from']) >= -16 and max(e['to']) <= 32, e                       # the game stops at a bar that reaches further
    if len(trim.book()) > known:
        trim.write()


# --- all of it, checks, files ---

def build():
    random.seed(25)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_maze', lambda x, y, z: x < -355 and z > 6)
    for p in kit.NEAR:
        del G[p]
    ROOM.update(cave())
    arches(ROOM)
    shrine(ROOM)
    kit.trim((ROCK,))
    kit.hollow()
    G.update(kit.NEAR)
    low_walls()
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)
    kit.no_pits(shut=False)
    fields(ROOM)


ROOM = {}


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    seen, lost = kit.reach((-378, 153, 26))
    log['places one can walk to'] = len(seen)
    for what, (x, y, z) in {'the first arch': (-375, 151, 33), 'the bend': (-361, 147, 41), 'the room': (-331, 141, 38), 'the shrine': (-322, 141, 32), 'the lower passage': (-325, 136, 54), 'the last room': (-312, 131, 76), 'the far side of the hole': (-303, 131, 84)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 2]
        log[f"one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY to {what}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), odd[:20])
    print('stone slimes', kit.SLIMES)


def lists():
    mid = lambda p: tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi']))
    node = lambda key: sorted({mid(p) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkybridges_TheMaze_Secret、cellSkyBridges_TheMaze_SmallRoom',
        'build_note': 'scripts/sr2/dream_maze_secret_70.py。腳高：寶石門外 153，石室和小神龕 141，下層通道往南降到最後的圓石室 131，石室地上有豎井口。豎井的位置和大小在 scripts/sr2/maze_drop.py，下半段在 ww_strand。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放天橋迷宮（第 24 棟），再放這一棟。',
        'joints': {'北': '接天橋迷宮暗影寶石門外的門廊（x -380..-375，z 28，腳高 153）；門關著就進不來。', '南': '接水工廠外庭 ww_strand：最後的圓石室（中心 x -304.5、z 79，腳高 131）地上的圓洞（中心 x -303、z 77，直徑 8）往下是岩石豎井，這一棟蓋 y 118..130，ww_strand 接 y 80..117，兩棟沒有共用的格子。只能往下：掉進 y 82.89 的水池，落差 48 格，不受傷，飛不回來。',
                   'SR2 怎麼接': '同一個地方：洞穴最後一間的地板是一根斜的鋼管（粗約 21），穿過外庭天花板的洞通到西北岩台上方，兩端有間歇泉，可以來回（zoneLabStrandEntrance 的 labyPipe01、caveCeilingHole01、labyGeyser (1)、labyGeyser (2)）。使用者決定改成單向，所以做成直的豎井。使用者的錄影只走到洞穴，沒有拍到鋼管。'},
        'mechs': [],
        'not_built': {'寶箱 nodeCrate': node('nodeCrate')[:4], 'Gigi 的投影機 nodeProjector（還沒有方塊）': sorted({mid(p) for p in kit.PARTS if 'GigiProjector' in p['mesh']})},
        'decor': {'改過的': ['SR2 的洞穴是一片一片單面的牆，外面看得到破口；這裡做成一整塊岩石挖空。', '石拱在 SR2 是斜的，這裡轉正，八道。', '小神龕轉正，朝西對著石室。', '碎石塊沒有做。', '小神龕在 SR2 外面看得到它的石背；這裡也包在岩石裡。', '最後的圓石室在 SR2 屬於水工廠那個場景（caveWallCurved02、caveRoof01），這裡和洞穴做成同一塊岩石。', '豎井口的圓框：SR2 在這裡有一圈四段的鋼弧（labyTrim_arch03_b），鋼管下端也有外緣削斜的凸緣，都只有鋼。使用者要好看的邊框，所以分三層，內高外低：青銅凸緣、青鋼平帶和八顆鉚釘、細青銅邊；框下面兩格是青鋼圓襯裡。青銅、鉚釘和襯裡是我們加的。尺寸在 scripts/sr2/maze_drop.py。', '洞口外面東南方一塊飄在半空的岩石沒有做。']}}


def main():
    build()
    check()
    glow(ROOM)
    frame()
    print({k: v for k, v in log.items() if v})
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
