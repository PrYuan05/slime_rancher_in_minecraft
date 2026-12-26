"""Terrarium 6, the foyer hallway between the museum and the gazebo (SR2 zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_FoyerHallway) at 70%:
a passage between two doors that light opens, cypresses behind a curved pane along its north side, and through an unstable wall in the south
the small round-ended room of the stabilizing gate.

Run from the root of the repo, after the museum: python -I scripts/sr2/terr_foyer_70.py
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
import terr_kit as terr
import terr_museum_70 as mus
import terr_wall_70 as wall
import terr_trees as trees
from dream_kit import G, HERE, L, LOG_ as log, MOSS, SMOOTH, TEAL
from terr_gate_70 import CLEAR, grow, polygon
from terr_hall_70 import LIGHT, POT, TUFT, X, Z, parts
from terr_wall_70 import POPPY, UP

NAME = 'terr_foyer'
FEET, TOP, LOW = 155, 165, 163                                                             # the floor one stands on; the ceilings of the hallway and of the room
TRIMS, STONES = (json.load(open(f'{HERE}/{NAME}_{k}.json', encoding='utf-8')) for k in ('trims', 'stones'))
HALL = {(x, z) for x in range(452, 475) for z in range(-177, -162)}
BED = {(x, z) for x, z in HALL if z < -172}                                                 # behind the pane
ENDS = {(x, z) for x, z in BED if x < 453 or x > 472}                                       # stone at both ends of it, curved like the pane
SW, SE = ((460.2, -143.2), 4.2, 4.2, 180, 90, 0, FEET, LOW - 1, False), ((463.8, -143.2), 4.2, 4.2, 90, 0, 0, FEET, LOW - 1, False)
ROOM = polygon([(456, -160), (456, -143.2)] + mus.bow(*SW[:5]) + mus.bow(*SE[:5]) + [(468, -143.2), (468, -160)])
HOLE = [(x, y) for x in range(460, 466) for y in range(FEET, FEET + 6)]                     # the unstable wall's
PANE = (-180.0, 158.0, 7.5)                                                                 # middle (z, y) and radius of the pane's curve


def air(p):
    """whether that point is in the hallway or the room"""
    x, y, z = p
    q = (int(np.floor(x)), int(np.floor(z)))
    if q in HALL:
        return FEET - .3 <= y < TOP and (z > -172.5 or q not in ENDS)
    return q in ROOM and FEET - .3 <= y < LOW


mus.air = air


def curve():
    """[(z, y)] along the pane, from the floor up to the ceiling"""
    z, y, r = PANE
    return [(z + r, FEET + k) for k in range(3)] + [(z + r * np.cos(a), y + r * np.sin(a)) for a in np.linspace(0, np.arcsin((TOP - y) / r), 9)]


def shell():
    kit.lay(HALL | ROOM | {(x, z) for x, _ in HOLE for z in (-161, -162)}, (FEET - 3, FEET - 2, FEET - 1), SMOOTH)
    hall.walls(HALL, FEET - 3, TOP + 1)
    inside = {(x, z) for x, z in HALL if z > -165}
    for x, z in grow(grow(ROOM, 1), 1) - ROOM - HALL:
        for y in range(FEET - 3, LOW + 2):
            if (x, z) not in inside:
                G[x, y, z] = SMOOTH
    for cells, y in ((grow(HALL, 1), TOP), (grow(ROOM, 1), LOW)):
        for x, z in cells:
            for h in (y, y + 1):
                if (x, z) not in HALL or y == TOP:
                    G[x, h, z] = SMOOTH
    for b in (SW, SE):
        mus.curve(b)
    for x, y in HOLE:
        for z in (-161, -162):
            G.pop((x, y, z), None)
            CLEAR.add((x, y, z))
    CLEAR.update((x, y, z) for x in range(459, 467) for z in range(-152, -146) for y in range(FEET, FEET + 6))   # where the stabilizing gate stands
    CLEAR.update((x, y, z) for x in range(452, 475) for z in range(-169, -164) for y in range(FEET, FEET + 5))


def display():
    line = curve()
    for x, z in BED:
        G[x, FEET - 1, z] = MOSS
    for (z0, y0), (z1, y1) in zip(line, line[1:]):
        up, long = np.array([0, y1 - y0, z1 - z0]), np.hypot(y1 - y0, z1 - z0)
        out = np.cross(X, up) * (1 if np.cross(X, up)[2] > 0 else -1)
        for x in range(452, 475):
            m = np.array([x + .5, (y0 + y1) / 2, (z0 + z1) / 2])
            if (x, -174) in ENDS:
                d = trim.unit(out)
                trim.box(m - d * .0625, X, up, d, (.506, long / 2 + .012, .0625), 'wall%d' % (80 if d[2] > .8 else 70), (0, 0, 0, 0, 0, 1))
            else:
                trim.pane(m, X, up, out, 1, long)
    z, y, r = PANE
    for x, k in ENDS:
        for h in range(FEET, TOP):
            if np.hypot(k + 1 - z, max(0, h + 1 - y)) < r - .1:
                G[x, h, k] = SMOOTH
    for x in range(452, 475):                                                               # the step under the pane
        G[x, FEET - 1, -173] = SMOOTH
    log['curved panes'] += 1


def stones():
    skip = re.compile('labyBlock_Arch_B_01|VistaTower|Vista')
    for flat in (True, False):
        for t in STONES:
            t = dict(t)
            if t['at'][1] > 162 and t['at'][2] > -160:                                       # the small room's ceiling: a beam of our own, see rings()
                continue
            if t['at'][0] < 451:                                                            # on the museum's wall, which stands a little further in than SR2's
                t['at'] = [t['at'][0] + 2, *t['at'][1:]]
            if not skip.search(t['path']) and t['kind'] in mus.ARCS and not flat:
                mus.stone_arc(t)
            elif not skip.search(t['path']) and t['kind'] not in mus.ARCS and flat:
                mus.stone_block(t)


def lay_trims(trims, floors, near=lambda t, m: None):
    """SR2's trims in this building; floors: [(lowest, highest, feet)] lines in the floor come up so that their top shows"""
    for t in trims:
        a, b = trim.ends(t) if not t['kind'].startswith('archCurved') else [np.array(t['at'], float)] * 2
        m = (a + b) / 2
        t = dict(t)
        move = near(t, m)
        if move is not None:
            t['at'] = [p + q for p, q in zip(t['at'], move)]
            a, b, m = a + move, b + move, m + move
        if not any(air(v + UP * .3 + np.array([i, 0, j])) for v in (a, b, m) for i in (-.5, 0, .5) for j in (-.5, 0, .5)):
            continue
        M = np.array(t['m'])
        if abs(M[1, 1]) > .9 * np.linalg.norm(M[:, 1]):
            for lo, hi, feet in floors:
                if lo < t['at'][1] < hi and not t['kind'].startswith('archCurved'):
                    kind = trim.KINDS.get(t['kind']) or trim.BOXES.get(t['kind'])
                    tall = np.linalg.norm(M[:, 1]) * kind[-1]
                    t['at'] = [t['at'][0], feet + (.09 if t['kind'].startswith('box') else .12) - tall, t['at'][2]]
        trim.sr2(t)
        log['trims of SR2'] += 1


def window(c, n, w=1.05, h=1.2):
    """labyrinthWindow01: a steel frame with a round top on the wall; c its middle, n the way it faces"""
    n = trim.unit(n)
    c, t = np.asarray(c, float) + n * .1, np.cross(UP, n)
    trim.arc(c + UP * (h - w), t * (w - .2), UP * (w - .2), n, 0, 180, .4, .36, 'steel', step=.8)
    for k in (-1, 1):
        trim.bar(c + t * k * (w - .2) - UP * h, c + t * k * (w - .2) + UP * (h - w), n, .4, .36, 'steel', step=1.4)
    trim.bar(c - t * w - UP * h, c + t * w - UP * h, n, .4, .4, 'steel')
    trim.bar(c - UP * h, c + UP * h, n, .16, .2, 'steel', step=1.4)
    log['windows'] += 1


def rings():
    """round the way out to the east: a stone arch for the door that light opens (the west one has SR2's own half arch and lintel);
    and the stone beam that bends across the small room's ceiling"""
    m = np.array([475.0, 158.0, -166.5])
    for r, wide, deep in ((3.4, 1.0, .5), (4.3, .8, .3)):
        trim.arc(m - X * deep / 2, Z * r, UP * r, X, 0, 180, wide, deep, 'stone', step=1.2)
        for k in (-1, 1):
            trim.bar(m - X * deep / 2 + Z * k * r - UP * 3, m - X * deep / 2 + Z * k * r, X, wide, deep, 'stone', step=1.5)
    log['door arches'] += 1
    y = LOW - .25
    trim.bar((468, y, -147.8), (464.3, y, -147.8), UP, .9, .5, 'stone', step=1.5)
    trim.arc((464.3, y, -152.0), Z * 4.2, -X * 4.2, UP, 0, 90, .9, .5, 'stone', step=1.2)
    trim.bar((460.1, y, -152.0), (460.1, y, -160), UP, .9, .5, 'stone', step=1.5)


def lamps():
    for p, side in (((474, 156, -171), 'west'), ((456, 156, -154), 'east'), ((467, 156, -154), 'west')):
        q = (p[0], p[1], p[2])
        if q not in G:
            G[q] = f'{L}capsule_lamp[facing={side}]'
            log['lamps on the walls'] += 1


def glow():
    for cells, ys in ((HALL - ENDS, (157, 163)), (ROOM, (157, 161))):
        for x, z in cells:
            for y in ys:
                if x % 5 == 2 and z % 4 == 0 and (x, y, z) not in G:
                    G[x, y, z] = LIGHT % 14


def plants():
    for p in parts(r'mesh_labyPottery0\dB?'):
        kit.pot(POT[re.search(r'0\d', p['mesh'])[0]], (int(np.floor(p['mid'][0])), FEET, int(np.floor(p['mid'][2]))), 'blue')
    for p in parts(r'FieldsTree0\d', lambda p: p['size'][1] > 3):
        x, z = int(np.floor(p['mid'][0])), min(-175, int(np.floor(p['mid'][2])))
        trees.cypress((x, FEET, z), min(8, round(p['size'][1])), 2.0, p['size'])
    for x, z in ((468, -176), (471, -176)):                                                 # labyTerrariumTree01 with its boughs, until the mod has a tree like it
        trees.cypress((x, FEET, z), 5, 2.0)
    for p in parts(r'fieldsBush0\d(_LOD0)?'):
        kit.bush((int(np.floor(p['mid'][0])), FEET, min(-175, int(np.floor(p['mid'][2])))), 2.0)
    for x, z in sorted(BED - ENDS):
        q = (x, FEET, z)
        if G.get((x, FEET - 1, z)) == MOSS and q not in G and random.random() < .6:
            G[q] = POPPY if random.random() < .15 else TUFT
    for p in parts(r'decoFieldsVines(Thin)?\d\dC?(_\w*)?'):
        if p['size'][1] > 1.2 and p['mid'][2] > -172:
            wide = max(p['size'][0], p['size'][2])
            kit.drape('ivy', max(452, int(np.floor(p['mid'][0]))), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), round(p['size'][1]), 1.4 if 'Thin' in p['mesh'] else max(1.8, wide * .8))
    for p in parts(r'(decoFieldsRock0[1-7]|rockFields(0\d|Grp0\d)).*', lambda p: p['size'][0] > .9 and p['mid'][2] > -172):
        kit.boulder('pebbles', (max(452, int(np.floor(p['mid'][0]))), FEET, int(np.floor(p['mid'][2]))), 1)


def shift(t, m):
    """trims on the museum's wall and at the pane's west end stand on this building's own cells"""
    if m[0] < 452.4 and t['kind'].startswith('arch') and m[2] < -171:
        return np.array([1.25, 0, 0])
    if m[0] < 452.4 and m[2] < -171 and np.array(t['m'])[1, 0] ** 2 > .2 * np.sum(np.array(t['m'])[:, 0] ** 2):
        return np.array([1.25, 0, 0])
    if abs(m[2] + 156.6) < .2 and m[1] > 160:
        return np.array([0, -.5, 0])
    if m[0] < 450.6:
        return np.array([2.0, 0, 0])
    return None


def build():
    random.seed(16)
    kit.measured(NAME)
    built = hall.built('terr_museum')
    shell()
    display()
    mus.tunnel(475, 476, -167, FEET)
    mus.tunnel(450, 451, -167, FEET)                                                        # the same way the museum leaves open
    kit.KEEP.update(CLEAR)
    stones()
    wall.tidy_seams()
    lay_trims(TRIMS, [(153, 155.2, FEET)], shift)
    rings()
    for z in (-156.6, -159.6):
        window((468, 159, z), (-1, 0, 0))
    lamps()
    for p in [p for p in G if p in built]:
        del G[p]
    held = trim.place(G)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    glow()
    while kit.bumps():
        for p in kit.bumps():
            del G[p]
    while holes := walk()[1]:
        for x, y, z in holes:
            G[x, int(y), z] = SMOOTH
            log['slits filled'] += 1
    plants()
    for p in [p for p in G if p in built or p in CLEAR and re.search('_pot_|pebbles', G[p])]:
        del G[p]


def walk():
    """kit.reach, but one walks over the thin lines in the floor: a trim that fills nothing holds nobody"""
    keep = dict(G)
    for p in [p for p, v in G.items() if 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])]))]:
        del G[p]
    out = kit.reach((453, FEET, -167), lambda x, z: 449 < x < 477)
    G.clear()
    G.update(keep)
    return out


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_FoyerHallway（屋頂上的半圓石拱沒做：裡面看不到）',
        'build_note': 'scripts/sr2/terr_foyer_70.py：平面照 SR2 模型量，石弧由 terr_foyer_stones.json 自動擺。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西': '接第 5 棟微縮博物館的東門：x 451/452、z -169..-165、腳高 155。',
                   '東': '拱門接第 7 棟涼亭：x 476/477、z -169..-165、腳高 155。',
                   '南': '不穩定牆後面是穩定門小間，沒有別的出口。'},
        'mechs': [
            {'kind': 'beam_door（光束門，東）', 'sr2_node': 'FoyerHallway', 'at': (475, FEET, -167), 'cells': 'x 475、z -169..-165、y 155..159', 'note': '西邊那扇（x 450）列在第 5 棟。'},
            {'kind': 'unstable_wall（不穩定牆，後面是穩定門小間）', 'sr2_node': 'Constructs/Discordant Wall', 'at': (460, FEET, -162), 'block': 'mcslime:unstable_wall',
             'cells': '6×6 一層：x 460..465、y 155..160、z -162', 'note': '要用大鐘震破。不在主線上。'},
            {'kind': 'stabilizing_gate（SR2 穩定場生成器 StabilizingFieldSpawner）', 'sr2_node': 'StabilizingGate', 'at': (462, FEET, -149), 'block': 'mcslime:labyrinth_stabilizing_gate',
             'note': 'SR2 中心 (462.6, 157.8, -148.9)，圓環直徑 5.6，面向南北。'}]}


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and p[0] > 449 and not any(w in G[p] for w in (*kit.THROUGH, 'brass_ring', 'light['))][:12])
    loose = kit.pieces()
    print('loose pieces', len(loose), [(n, p, G[p][8:44]) for n, p in loose if 'light[' not in G[p] and 'ivy' not in G[p]])
    print('single blocks that stick out', len(kit.bumps()), [(p, G[p][-22:]) for p in kit.bumps()])
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', e)
    seen, lost = walk()
    print('from the museum one can walk to', len(seen), 'and not back from', len(lost), sorted(lost)[:8], 'the gazebo:', any(p[0] > 475 for p in seen), 'the gate room:', any(p[2] > -150 for p in seen))


def main():
    build()
    trees.swap(NAME, lists()['mechs'])
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
