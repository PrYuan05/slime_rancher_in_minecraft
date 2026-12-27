"""Terrarium 14, the laboratory (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_JunglePlayroom_Experiments) at 70%: the garden south of the jungle
building. In the south its curved stone wall in two storeys with the round-topped windows, in the south-west the archway to the lookout on its ledge, in the
east the cliffs with the terrace that the geyser lifts one to, and in the ice over it the lit show case with the four statues.

The stones and bronze trims come one by one from terr_lab_stones.json and terr_lab_trims.json, the wall's curve is cut out of SR2's wall meshes (LOW, HIGH).

Run from the root of the repo, after building 13: python -I scripts/sr2/terr_lab_70.py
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
import terr_hall_70 as hall
import terr_play_70 as play
import terr_weeds_70 as weeds
from dream_kit import G, LOG_ as log, MOSS, ROCK, SMOOTH
from terr_gazebo_70 import LIGHT
from terr_hall_70 import X, Z, parts
from terr_play_70 import HARD, ICE, SNOW, unit
from terr_wall_70 import UP

NAME = 'terr_lab'
FEET = 142                                                                                   # the garden; the terrace 153, the ledge in the south-west 155
load = lambda kind: json.load(open(f'{kit.HERE}/{NAME}_{kind}.json', encoding='utf-8'))
STONES, TRIMS = load('stones'), load('trims')
SUNK, POST = (25, 26), 53
# the wall in plan, its face to the garden, from the archway to the east
LOW = [(404.1, -14.0), (404.1, -1.6), (407.5, -1.5), (408.1, -2.7), (409.0, -3.9), (410.2, -5.0), (411.8, -5.8), (413.6, -6.2), (421.6, -8.2), (422.3, -9.5), (423.1, -11.1),
       (424.3, -12.2), (425.7, -12.7), (434.0, -14.75), (436.0, -15.0), (437.6, -14.6), (438.6, -13.9), (443.6, -15.1)]
HIGH = [(407.0, -28.3), (408.9, -28.2), (410.6, -27.3), (412.0, -25.8), (412.9, -24.0), (413.2, -22.0), (413.5, -16.6), (414.1, -14.6), (415.4, -13.0), (417.3, -12.1),
        (436.6, -16.1), (438.6, -16.3), (440.6, -16.0), (442.5, -14.8), (443.4, -12.8)]
DOOR, SPRING, RD = -8.0, 158.3, 2.55                                                         # the archway in the plane x 404.1: z, where its round begins, radius
GLASS = [(464.6, -29.8), (466.5, -39.6), (467.4, -42.0), (469.1, -43.8), (471.3, -44.7), (474.0, -45.2), (482.6, -43.0)]                # the show case, in plan
GY0, GY1 = 164.3, 171.0


def nearest(p, line):
    """how far that point lies from a line in plan, and how far before its face (below 0: behind it)"""
    best = None
    for (ax, az), (bx, bz) in zip(line, line[1:]):
        a, d = np.array([ax, az]), np.array([bx - ax, bz - az])
        t = np.clip((np.array(p) - a) @ d / (d @ d), 0, 1)
        v = np.array(p) - a - d * t
        r = np.hypot(*v)
        if best is None or r < best[0] - 1e-9:
            best = r, d[1] * v[0] - d[0] * v[1], t
    return best[0], np.sign(best[1])


def ground():
    P = json.load(open(f'{kit.HERE}/{NAME}_parts.json', encoding='utf-8'))
    rings = [i for i, p in enumerate(P) if 'labyBlock' in p['mesh'] or p['mesh'].startswith('rockFields')]
    for (x, y, z), v in kit.rocks(NAME, rings).items():
        if y >= 137 and not door(x, y, z) and not case_room(x, y, z):
            G[x, y, z] = v
    cold = {}
    for x, z, y0, y1, k in np.load(f'{kit.HERE}/{NAME}_ice.npz')['spans'].astype(int):
        for y in range(y0, y1):
            if k != 2 and y >= FEET - 1 and not (z < -47 and y < 156) and not case_room(x, y, z):      # the foot of the ice wall in the north-east: building 15's
                cold[x, y, z] = SNOW if k == 1 else ICE
    for _ in range(2):
        cold = {p: v for p, v in cold.items() if sum(kit.add(p, d) in cold or kit.add(p, d) in G for d in kit.SIX) > 2 and sum(kit.add(p, d) in cold for d in kit.SIX) > 1}
    G.update(cold)
    log['ice'] = len(cold)


def door(x, y, z):
    """the archway and three cells behind it"""
    s = abs(z + .5 - DOOR)
    return 155 <= y and 398 <= x < 406 and (s < RD + .4 and y + .5 < SPRING or np.hypot(s, y + .5 - SPRING) < RD + .4)


def case_room(x, y, z):
    """in the show case, before its back wall"""
    r, side = nearest((x + .5, z + .5), GLASS)
    return 164 <= y < 171 and x > 463 and z < -28 and side < 0 and r < 7 or 164 <= y < 171 and x > 463 and -47 < z < -28 and r < .75


def terrace(built):
    """SR2's flat floor up on the cliffs, where the button of door C stands"""
    free = lambda x, z: all((x, y, z) not in built and G.get((x, y, z)) not in HARD for y in (152, 153))
    todo, seen = [(463, -34)], {(463, -34)}
    while todo:
        x, z = todo.pop()
        for a, b in kit.FLAT:
            q = x + a, z + b
            if q not in seen and 446 <= q[0] < 482 and -46 <= q[1] < -10 and free(*q):
                seen.add(q)
                todo.append(q)
    for x, z in seen:
        for y in range(148, 152):
            if (x, y, z) not in built:
                G.setdefault((x, y, z), MOSS if y == 151 else ROCK)
    log['terrace'] = len(seen)


def ledge():
    """the round stone ledge over door D with its two copper lines, where the button of that door stands"""
    m, wide = np.array([449.5, 151.0, -52.0]), 4.5
    for x in range(450, 455):
        for z in range(-57, -47):
            if max(np.hypot(a - m[0], b - m[2]) for a in (x, x + 1) for b in (z, z + 1)) < wide - .5:
                G.update({(x, y, z): SMOOTH for y in range(149, 153)})
    n = 8
    for i in range(n):
        a = np.pi * (i + .5) / n
        d = np.array([np.sin(a), 0, np.cos(a)])
        play.chunk(m + d * (wide - .8), (UP, np.cross(d, UP), d), (2.05, wide * np.tan(np.pi / n / 2) + .025, .8), 'stone', (1, 1, 0, 0, 0, 1))
    for y in (150.35, 151.7):
        trim.arc(np.array([m[0], y, m[2]]), Z * (wide + .06), X * (wide + .06), UP, 0, 180, .26, .3, 'copper', step=.8)


def band(y):
    """where SR2's stone bands lie on the wall"""
    return 174 <= y < 178 or y >= 189


def walls():
    """the two storeys: whole stone behind, on it the face in flat pieces along the curve"""
    for line, y0, y1 in ((LOW, 153, 177), (HIGH, 176, 193)):
        for x in range(394, 448):
            for z in range(-33, 8):
                q = [nearest((a, b), line) for a in (x + .02, x + .98) for b in (z + .02, z + .98)]
                if all(s < 0 for _, s in q) and min(r for r, _ in q) > .02 and max(r for r, _ in q) < 3.6 and not (line is LOW and x < 401):
                    for y in range(y0, y1):
                        if not door(x, y, z) and (min(r for r, _ in q) > 1 or not band(y)):
                            G[x, y, z] = SMOOTH
        turn = 0
        for (ax, az), (bx, bz) in zip(line, line[1:]):
            a, d = np.array([ax, 0, az]), np.array([bx - ax, 0, bz - az])
            long = np.linalg.norm(d)
            t = d / long
            out = np.array([t[2], 0, -t[0]])
            n = max(1, round(long / 1.031))
            for i in range(n):
                turn += 1                                                                    # every other one a fifth of a pixel forward: they go into each other and never share a plane
                for y in (y for y in range(y0, y1) if not band(y)):
                    m = a + t * long * (i + .5) / n + UP * (y + .5) + out * (.024 + .013 * (turn % 2))
                    if not play.solid_at(m + out * .4) and not (line is LOW and ax == 404.1 == bx and door(404, y, int(np.floor(m[2])))):
                        trim.box(m, t, UP, out, (long / n / 2 + .012, .5, .0625), 'wall70', (0, 0, 0, 0, 0, 1))
    n = 9                                                                                    # the archway: a round frame before the wall, its reveal behind
    for x0, x1, wide in ((400.1, 403.9, .5), (403.9, 404.5, 1.0)):
        m = np.array([(x0 + x1) / 2, SPRING, DOOR])
        for i in range(n):
            a = np.pi * (i + .5) / n
            d = np.array([0, np.sin(a), np.cos(a)])
            play.chunk(m + d * (RD + wide / 2), (X, np.cross(d, X), d), ((x1 - x0) / 2, (RD + wide) * np.tan(np.pi / n / 2), wide / 2), 'stone', (0, 1, 0, 0, 1, 1))
        for s in (-1, 1):
            play.chunk(np.array([m[0], (155 + SPRING) / 2, DOOR + s * (RD + wide / 2)]), (X, UP, Z * s), ((x1 - x0) / 2, (SPRING - 155) / 2, wide / 2), 'stone', (0, 1, 0, 0, 1, 1))
    for x in range(398, 405):
        for z in range(-12, -4):
            for y in (152, 153, 154):
                G.setdefault((x, y, z), SMOOTH)


def windows():
    for p in parts(r'(labyTerrariumTower_window|labyrinthWindow01b?_LOD00)( \(\d+\))?'):
        m, h = np.array(p['mid']), p['size'][1]
        if h < 2.85 or len([q for q in log if q == ('window', round(m[0]), round(m[1]))]):
            continue
        log['window', round(m[0]), round(m[1])] = 1
        line = HIGH if m[1] > 176 else LOW
        k = min(range(len(line) - 1), key=lambda i: nearest((m[0], m[2]), line[i:i + 2])[0])
        a, b = (np.array([q[0], 0, q[1]]) for q in line[k:k + 2])
        t = unit(b - a)
        out = np.array([t[2], 0, -t[0]])
        r = 1.0 if h > 7 else .62
        m = a + t * ((m - a) @ t) + UP * m[1] + out * .1
        play.capsule(m, t, out, h / 2 - r - .14, r)
        log['windows'] += 1
    for q in [q for q in log if isinstance(q, tuple)]:
        del log[q]


def case():
    """the lit show case in the ice: bent glass, a stone floor, light"""
    for x in range(462, 484):
        for z in range(-47, -26):
            r, side = nearest((x + .5, z + .5), GLASS)
            if side < 0 and 1.3 < r < 8:
                G[x, 163, z] = SMOOTH
                G.setdefault((x, 171, z), SMOOTH)
            if r < 1.4 and G.get((x, 163, z)) == MOSS:
                G[x, 163, z] = ROCK
            if side < 0 and 7 <= r < 9 and x > 463:
                for y in range(163, 172):
                    G.setdefault((x, y, z), SMOOTH)
    for (ax, az), (bx, bz) in zip(GLASS, GLASS[1:]):
        a, d = np.array([ax, 0, az]), np.array([bx - ax, 0, bz - az])
        long = np.linalg.norm(d)
        n = max(1, int(np.ceil(long / 1.9)))
        for i in range(n):
            for k in range(7):
                m = a + d * (i + .5) / n + UP * (164 + k + .5)
                trim.pane(m, d / long, UP, np.array([d[2], 0, -d[0]]) / long, long / n - .004, .996)
    log['panes of the show case'] = 7


def start_near(p):
    """the free place to stand nearest to that one"""
    near = [(p[0] + a, p[1] + h, p[2] + b) for a in range(-6, 7) for b in range(-6, 7) for h in (0, 1, -1)]
    return min((q for q in near if G.get(kit.add(q, (0, -1, 0))) in HARD and all(kit.add(q, (0, h, 0)) not in G for h in (0, 1))),
               key=lambda q: abs(q[0] - p[0]) + abs(q[2] - p[2]) + 9 * abs(q[1] - p[1]))


INSIDE = lambda x, z: 390 < x < 480 and -62 < z < 6
STARTS = ((425, FEET, -28), (464, 153, -54), (456, FEET, -52), (451, 153, -53), (463, 152, -34), (446, 152, -36), (457, 159, -44), (450, 165, -44), (444, 161, -30), (408, 155, -8))


def stuck(seen, home):
    """the places among these, below the terrace, from which one cannot come (back) to the garden"""
    safe, held = set(home), set()
    for p in sorted(seen):
        if p[1] < 151 and p not in safe and p not in held:
            on, _lost = kit.reach(p, INSIDE)
            (held if safe.isdisjoint(on) else safe).add(p)
    return held


def pockets(built):
    """holes one could fall into and not get out of are filled up"""
    house = {p for p in hall.built('terr_jungle') if p not in G}
    G.update({p: SMOOTH for p in house})
    filled, columns = 0, {(x, z) for x, y, z in hall.built('terr_jungle')}
    fill = lambda x, y, z: (x, z) not in columns                                              # building 12 itself stays
    for _ in range(24):
        home, deep = kit.reach(start_near(STARTS[0]), INSIDE)
        home, deep = set(home) - set(deep), {p for p in deep if p not in built}
        for q in STARTS[1:]:
            seen, _lost = kit.reach(start_near(q), INSIDE)
            deep |= stuck(seen, home)
        if not any(fill(*p) for p in deep):
            break
        for p in {(x, int(np.ceil(y)), z) for x, y, z in deep if fill(x, y, z)}:
            G[p] = MOSS
            if G.get(kit.add(p, (0, -1, 0))) == MOSS:
                G[kit.add(p, (0, -1, 0))] = ROCK
            for y in range(137, p[1]):
                G.setdefault((p[0], y, p[2]), ROCK)
            filled += 1
    for p in house:
        G.pop(p, None)
    log['cells of holes filled'] += filled


def statues():
    for p in parts(r'ruinSlimeStatue0\d(_LOD0)?'):
        look = np.array(p['look'])
        yaw = np.degrees(np.arctan2(-look[0], look[2])) % 360
        q = (int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .3)), int(np.floor(p['mid'][2])))
        while G.get(q) in HARD:
            q = (q[0], q[1] + 1, q[2])
        kind = play.KIND[re.search('0(.)', p['mesh'])[0]]
        G[q] = f"mcslime:ruin_slime_statue_{kind}[pose=floor,rotation={int(round(yaw / 22.5)) % 16}]{{id:mcslime:ruin_slime_statue,Scale:{np.mean(p['size']) * .84:.1f},Tilt:0}}"
        log['statues'] += 1


def bronze():
    for i, t in enumerate(TRIMS):
        if i in SUNK:                                                                        # the big arcs round the upper windows: half inside our wall, so brought forward, and only between the bands
            at, (A, B, C) = np.array(t['at']) + np.array([-.203, 0, -.979]) * .55, np.array(t['m']).T
            deg, r, w, h = trim.KINDS[t['kind']]
            on = [a for a in range(deg + 1) if 178.9 < (at + A * r * np.cos(np.radians(a)) + C * r * np.sin(np.radians(a)))[1] < 189]
            trim.arc(at + B * h / 2, A * r, C * r, B, on[0], on[-1], 2 * w * np.linalg.norm(A), np.linalg.norm(B) * h)
            continue
        if i == POST:                                                                        # goes on behind the upper wall in SR2, where it would show through the seams
            (A, B, C), (long, w, h) = np.array(t['m']).T, trim.BOXES[t['kind']]
            p = np.array(t['at']) + B * h / 2 - C * w / 2
            trim.bar(p, p + A * long * (175.5 - p[1]) / (A[1] * long), B, w * np.linalg.norm(C), h * np.linalg.norm(B))
            continue
        trim.sr2(t)


SKIP = lambda t: False


def build():
    random.seed(14)
    kit.measured(NAME)
    kit.KEEP.clear()
    play.FEET = FEET
    before = ('terr_jungle', 'terr_tower', 'terr_secrets', 'terr_play')
    built = set().union(*(hall.built(n) for n in before))
    ground()
    walls()
    case()
    play.stones(STONES, SKIP)
    floor = play.court((425, -28), (386, 470, -62, 6), before) | play.court((456, -52), (447, 463, -61, -47), before)
    terrace(built)
    ledge()
    for p in [p for p in G if p in built]:
        del G[p]
    pockets(built)
    play.slabs()
    bronze()
    windows()
    for x, z in ((418, -30), (440, -43), (452, -52)):                                        # before the three gates
        kit.KEEP.update((a, y, b) for a in range(x - 2, x + 3) for b in range(z - 2, z + 3) for y in range(FEET, FEET + 3))
    kit.KEEP.update((a, y, b) for a in range(454, 459) for b in range(-55, -49) for y in range(FEET, FEET + 3))      # the geyser
    kit.KEEP.update((a, y, b) for a in range(464, 473) for b in range(-60, -47) for y in range(153, 158))          # building 15's steps
    kit.hollow(2)
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
    for n, p in kit.pieces():
        if G[p] in HARD:
            todo = [p]
            while todo:
                q = todo.pop()
                if G.pop(q, None):
                    todo += [kit.add(q, d) for d in kit.SIX if kit.add(q, d) in G]
    pockets(built)
    held = trim.place(G, solid=built)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    statues()
    for x, z in sorted(floor):
        if x % 7 == 3 and z % 7 == 3:
            for y in (146, 156, 166):
                if (x, y, z) not in G and (x, y, z) not in built:
                    G[x, y, z] = LIGHT
    for p in ((470, 169, -38), (467, 169, -33), (474, 169, -41)):
        if p not in G:
            G[p] = LIGHT
    play.plants(lambda p: p['mid'][1] < 172)
    for p in [p for p in G if p in built]:
        del G[p]


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_JunglePlayroom_Experiments',
        'build_note': 'scripts/sr2/terr_lab_70.py。石框、石弧、銅線逐件照 SR2 模型檔，牆的弧線從模型的橫剖面取，顏色照使用者的錄影（play4/seg_010，60–67 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'北': '第 12 棟叢林大樓的格柵門 B (418.2, −33.1)、C (440, −46)、D (449, −52)；草地腳高 142。',
                   '西南': '圓拱門 (404, −8)，腳高 155，不穩定牆擋住，後面是瞭望室（11b）。', '東北': '二樓平台腳高 153，往第 15 棟冰牆 (459, −51)。'},
        'mechs': [{'kind': 'geyser（噴泉，送上二樓）', 'sr2_node': 'labyGeyser', 'at': (456, 142, -52), 'note': '往上約 11 格。'},
                  {'kind': 'unstable_wall（不穩定牆）', 'at': (404, 155, -8), 'note': '寬 5、高約 6，圓頂。'},
                  {'kind': 'floor_button（格柵門 D 的按鈕）', 'at': (451, 153, -53), 'block': 'mcslime:labyrinth_floor_button', 'note': '門 D 上方的圓石簷上。', 'flag': 'switch:terr_jungle_d', 'flag_note': 'RisingRoute.TERRARIUM_JUNGLE：每顆按鈕只開自己那扇門。'},
                  {'kind': 'floor_button（格柵門 C 的按鈕）', 'at': (463, 152, -34), 'block': 'mcslime:labyrinth_floor_button', 'note': '岩壁上的平台。', 'flag': 'switch:terr_jungle_c', 'flag_note': 'RisingRoute.TERRARIUM_JUNGLE：每顆按鈕只開自己那扇門。'},
                  {'kind': 'floor_button（格柵門 B 的按鈕）', 'at': (447, 161, -29), 'block': 'mcslime:labyrinth_floor_button', 'note': '石頭上面。', 'flag': 'switch:terr_jungle_b', 'flag_note': 'RisingRoute.TERRARIUM_JUNGLE：每顆按鈕只開自己那扇門。'}]}


def check():
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|leaves|copper_trim|statue|nest|tuft', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    keep = dict(G)
    G.update({p: SMOOTH for p in hall.built('terr_jungle')})
    for p, v in keep.items():
        if 'light[' in v or 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    home, lost = kit.reach(start_near(STARTS[0]), INSIDE)
    print('garden', len(home), 'not back from', lost)
    home = set(home) - set(lost)
    for start in STARTS:
        start = start_near(start)
        seen, lost = kit.reach(start, INSIDE)
        low = sorted(stuck(seen, home))
        print('from', start, 'one can walk to', len(seen), 'stuck', len(low), low[:6], 'heights', sorted({p[1] for p in seen}), 'gates', [any(abs(p[0] - x) < 3 and abs(p[2] - z) < 2 for p in seen) for x, z in ((418, -30), (440, -43), (452, -52))])
    for x, y, z in ((451, 153, -53), (447, 161, -29), (456, 142, -52)):
        print('mech', (x, y, z), 'ground', max((b for a, b, c in G if (a, c) == (x, z) and b <= y + 2 and G[a, b, c] in HARD), default=None))
    G.clear()
    G.update(keep)


def main():
    build()
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
