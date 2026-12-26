"""Terrarium 15, the wall of ice (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GlacierWall) at 70%: from the terrace of the laboratory's cliffs a
flight of steps goes up to a great round arch with two bronze lines, and through it a round tunnel of stone leads into the glacier. Over and beside it stand
SR2's blocks of ice, on them, behind the arch, a round stone table.

The stones and trims come one by one from terr_glacier_stones.json and terr_glacier_trims.json, the ice from terr_glacier_ice.npz.

Run from the root of the repo, after the lookout: python -I scripts/sr2/terr_glacier_70.py
"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import terr_hall_70 as hall
import terr_play_70 as play
from dream_kit import G, L, LOG_ as log, SMOOTH
from terr_gazebo_70 import LIGHT, SLAB
from terr_hall_70 import X, Z
from terr_play_70 import HARD, ICE, SNOW
from terr_wall_70 import UP

NAME = 'terr_glacier'
load = lambda kind: json.load(open(f'{kit.HERE}/{NAME}_{kind}.json', encoding='utf-8'))
STONES, TRIMS = load('stones'), load('trims')
AXIS = np.array([157.86, -52.69])                                                            # the tunnel's middle line: y, z
R, FOOT, IN = 3.3, 153, 156                                                                  # its radius, the terrace, the floor in it
FRONT, BACK = 472, 481
TABLE = np.array([478.65, 0, -54.13])


def off(y, z):
    """how far a cell's middle lies from the tunnel's axis"""
    return float(np.hypot(y + .5 - AXIS[0], z + .5 - AXIS[1]))


def clear(x, y, z, more=.55):
    """the way: the steps with air over them, the tunnel, and the glacier's floor behind it"""
    if x < FRONT:
        return x > 463 and y >= FOOT and -57 <= z < -49 and y < 162
    return y >= IN and x < 485 and (off(y, z) < R + more or y + .5 < AXIS[0] and abs(z + .5 - AXIS[1]) < R + more - .3)


def ice():
    cold = {}
    for x, z, y0, y1, k in np.load(f'{kit.HERE}/{NAME}_ice.npz')['spans'].astype(int):
        for y in range(y0, y1):
            if k != 2 and not clear(x, y, z) and not (y in (166, 167, 168) and np.hypot(x + .5 - TABLE[0], z + .5 - TABLE[2]) < 3.3):
                cold[x, y, z] = SNOW if k == 1 else ICE
    for _ in range(2):
        cold = {p: v for p, v in cold.items() if sum(kit.add(p, d) in cold for d in kit.SIX) > 2}
    G.update(cold)
    log['ice'] = len(cold)


def ring(x, y, z):
    """the cells the arch and the tunnel's stones are drawn in"""
    r = off(y, z)
    return FRONT - 1 <= x < 475 and y >= 157 and r < 7.2 or 475 <= x < BACK and r < R + 1.2


def way():
    """steps of half a block, the floor of the tunnel, the arch's two legs"""
    for i in range(6):
        for z in range(-57, -49):
            x, top = FRONT - 6 + i, FOOT + (i + 1) / 2
            for y in range(FOOT, int(top)):
                G[x, y, z] = SMOOTH
            if top % 1:
                G[x, int(top), z] = SLAB
    for x in range(FRONT, BACK + 4):
        for z in range(-57, -48):
            for y in range(FOOT - 1, IN):
                G[x, y, z] = SMOOTH if x < BACK + 1 else SNOW if y == IN - 1 else ICE
    for x in range(FRONT, FRONT + 3):                                                        # beside the steps, up to where the arch springs
        for z in (*range(-60, -56), *range(-49, -45)):
            for y in range(FOOT, 158):
                G[x, y, z] = SMOOTH


def tunnel():
    """what SR2 draws with one arch mesh: the narrower ring in the middle, and the walls below the spring line"""
    m = np.array([475.2, *AXIS])
    trim.arc(m, Z * (R + .1), UP * (R + .1), X, 0, 180, 2.0, .9, 'stone', step=1.5)
    for s in (-1, 1):
        for x0, x1, r in ((471.95, 474.2, R), (474.2, 476.2, R - .35)):
            n = int(np.ceil((x1 - x0) / 1.9))
            for k in range(n):
                p = np.array([x0 + (x1 - x0) * (k + .5) / n, (IN + AXIS[0]) / 2, AXIS[1] + s * (r + .3)])
                play.chunk(p, (X, UP, Z * s), ((x1 - x0) / n / 2 + .012, (AXIS[0] - IN) / 2 + .02, .3), 'stone', (k == 0, k == n - 1 and x1 > 475, 0, 0, 1, 0))


def lamps(built):
    """SR2's two lamps beside the steps, looking west"""
    for x, y, z in ((471, 157, -48), (467, 153, -59)):
        if not any((x, y + h, z) in built for h in range(3)):
            for h in range(3):
                G[x, y + h, z] = f'{L}niche_lamp[part={h},rotation=12]'
            log['lamps'] += 1


def build():
    kit.measured(NAME)
    kit.KEEP.clear()
    before = ('terr_jungle', 'terr_tower', 'terr_secrets', 'terr_play', 'terr_lab', 'terr_lookout')
    built = set().union(*(hall.built(n) for n in before))
    ice()
    for p in [p for p in G if ring(*p)]:                                                     # the arch and the lining are drawn, not cells
        del G[p]
    way()
    for p in [p for p in G if p in built]:
        del G[p]
    for x in range(FRONT + 1, BACK):                                                         # whole stone round the lining, where no ice stands
        for y in range(IN, 168):
            for z in range(-62, -44):
                if R + 1.2 <= off(y, z) < R + 2.3 and (x, y, z) not in built and not (x < 475 and off(y, z) < 7.2):
                    G.setdefault((x, y, z), SMOOTH)
    play.stones(STONES, lambda t: False)
    tunnel()
    play.drum(TABLE, 2.35, 167.0, 168.45)
    for t in TRIMS:
        trim.sr2(t)
    kit.KEEP.update((x, y, z) for x in range(464, BACK) for z in range(-57, -48) for y in range(FOOT, IN))
    kit.hollow(2)
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
    for n, p in kit.pieces():
        if G.get(p) in HARD:
            todo = [p]
            while todo:
                q = todo.pop()
                if G.pop(q, None):
                    todo += [kit.add(q, d) for d in kit.SIX if kit.add(q, d) in G]
    lamps(built)
    held = trim.place(G, solid=built)
    G.update(held)
    log['cells of trims'] = len(held)
    for p in ((478, 161, -53), (473, 161, -53), (468, 160, -53)):
        G.setdefault(p, LIGHT)
    for p in [p for p in G if p in built]:
        del G[p]


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GlacierWall',
        'build_note': 'scripts/sr2/terr_glacier_70.py。圓拱的石塊和銅線逐件照 SR2 模型檔，冰塊取自模型，顏色照使用者的錄影（play4/seg_010，62、66–68 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西': '實驗室二樓平台，腳高 153，階梯底 (465, −53)。', '東': '隧道出口 (481, 156, −53)，接第 16 棟冰河展區，腳高 156。'},
        'mechs': [{'kind': 'crate（箱子）', 'sr2_node': 'nodeCrate (10)', 'at': (477, 169, -54), 'note': '圓拱後面上方的圓石台，要用噴射背包。'},
                  {'kind': 'crate（箱子）', 'sr2_node': 'nodeCrate (13)', 'at': (479, 169, -53), 'note': '同上。'}]}


def check():
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|copper_trim|lamp', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    keep = dict(G)
    for p, v in keep.items():
        if 'light[' in v or 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    G.update({p: SMOOTH for p in hall.built('terr_lab') if p[1] < 153 and p not in G})
    seen, lost = kit.reach((465, FOOT, -53), lambda x, z: 463 < x < 485 and -58 < z < -47)
    print('one can walk to', len(seen), 'not back from', sorted(lost)[:8], 'heights', sorted({p[1] for p in seen}), 'through', any(p[0] > 482 for p in seen))
    for x in range(471, 485):
        print(x, ' '.join('%5s' % next((b for b in range(IN, 170) if (x, b, z) in G), '.') for z in range(-58, -46)))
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
