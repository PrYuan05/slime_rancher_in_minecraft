"""Dreamland 14, the stabilizer tower of the garden wing (SR2 zoneLabyrinthDreamland_C/cellGardenWing_StabilizerTower) at 70%: a slim pillar 58 high that
stands alone in the sky, on its head a round floor with the stabilizing gate between four walls of rainbow flames.

It was once the middle of a crossing: a block of stone sticks out on each of its four sides, three of them still with the first steps of a bridge, and what
is left of the rest floats round it. One can only fly here.

Feet: the floor 155. The gate and the flames are not in the nbt; where they go is in dream_stabilizer_mechs.json.
Run from the root of the repo: python -I scripts/sr2/dream_stabilizer_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COPPER, LILAC, PURPLE, VIOLET, FULL, box, span, disc, far, lay, parts

NAME = 'dream_stabilizer'
X, Z = -252, -403                                                # the middle cell, that of the gate too
MID = (X + .5, Z + .5)
FLOOR = 155
SLAB = SMOOTH + '_slab[type=bottom]'
GATE = (X, FLOOR, Z)


def tower(mid=MID, floor=FLOOR, inner=LILAC):
    """the round tower itself; stabilizer tower B uses it too"""
    kit.body(mid, ((3.6, floor - 58, floor - 12), (4.1, floor - 30, floor - 26, floor - 30, floor - 26), (4.1, floor - 14, floor - 11, floor - 14),
                   (5.3, floor - 10, floor - 10, floor - 10), (6, floor - 9, floor - 8), (6.8, floor - 7, floor - 7, floor - 7), (8.9, floor - 6, floor - 2)))
    kit.rounded(disc(mid, 9.4), floor - 1, COPPER, COPPER + '_round_corner')
    for x, z in disc(mid, 8.4):
        r = far(x, z, mid)
        G[x, floor - 1, z] = SMOOTH if r > 6.6 else COPPER if r > 5.6 else inner


def arm(way, steps=(), chipped=(), mid=(X, Z), floor=FLOOR):
    """the stone block on one side, on its quarter arch, and the first steps of the bridge that went on from it. way: outwards; steps: for each cell from the
    edge of the floor on, how high it stands over the floor, in half blocks; chipped: (cells out, cells to the side) that have broken off its upper half"""
    at = lambda u, v: (mid[0] + way[0] * u - way[1] * v, mid[1] + way[1] * u + way[0] * v)
    for v in span(-2, 2):
        for u in span(5, 10):
            x, z = at(u, v)
            for y in span(floor - 10, floor - 7):
                if np.hypot(max(0, 10.5 - u), max(0, y + .5 - (floor - 10))) > 4.3 and (x, y, z) not in G and u < 10:
                    G[x, y, z] = SMOOTH
            for y in span(floor - 6, floor - 2):
                if (u, v) in chipped and y > floor - 5:
                    continue
                G[x, y, z] = COPPER if y == floor - 6 else SLAB if y == floor - 2 and u == 10 and not steps else SMOOTH
        for i, h in enumerate(steps):
            x, z = at(10 + i, v)
            if i == len(steps) - 1 and v == 2:                   # its end is broken
                continue
            for y in span(floor - 1, floor + h // 2 - 1):
                if y > floor + h // 2 - 3:
                    G[x, y, z] = SMOOTH
            if h % 2:
                G[x, floor + h // 2, z] = SLAB
    log['stone blocks on its sides'] += 1


def ruins():
    """what floats round it: two large cubes and splinters, some lying, some upright"""
    lay([(x, z) for x in span(-266, -264) for z in span(-415, -413)], span(158, 160), SMOOTH)
    lay([(x, z) for x in span(-268, -265) for z in span(-397, -394)], span(161, 164), SMOOTH)
    for x, y, z in ((-266, 149, -399), (-242, 156, -408), (-254, 156, -416), (-271, 156, -407)):
        lay([(x, z), (x + 1, z), (x + 1, z + 1)], (y,), SMOOTH)
        G[x, y, z + 1] = SLAB
    for x, y, z in ((-259, 157, -392), (-241, 158, -399), (-257, 158, -415), (-273, 160, -406)):
        lay([(x, z), (x, z + 1)], (y,), SMOOTH)
        G[x, y + 1, z], G[x, y + 1, z + 1] = SMOOTH, SLAB
    log['floating stones'] += 10


def plants():
    kit.vines(lambda p: 'Vines03' in p['mesh'] and p['mid'][1] < 154)
    line = [(-262.5, 155.4, -405.5), (-264.5, 157, -405.6), (-266.6, 158.4, -405.9), (-268.6, 160, -405.3), (-271.5, 161.6, -404.8)]
    last = None
    for a, b in zip(line, line[1:]):                             # the vine that climbs from the western steps to the last splinter
        for t in np.arange(0, 1, .02):
            p = tuple(int(np.floor(u + (w - u) * t)) for u, w in zip(a, b))
            if last and sum(abs(u - w) for u, w in zip(p, last)) > 1:
                for i in (0, 2, 1):
                    q = list(last)
                    q[i] = p[i]
                    last = tuple(q)
                    kit.leaf(last, PURPLE if sum(last) % 3 else VIOLET)
            kit.leaf(p, PURPLE if sum(p) % 3 else VIOLET)
            last = p
    for p in parts('decoFieldsRock0[67]'):
        kit.boulder('pebbles', (int(np.floor(p['mid'][0])), FLOOR, int(np.floor(p['mid'][2]))))


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G):
        if random.random() < .12 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


def build():
    random.seed(14)
    kit.EVERY[0] = True
    kit.measured(NAME)
    KEEP.update(box((X - 2, X + 2), (FLOOR, FLOOR + 5), (Z - 4, Z + 4)))
    tower()
    arm((0, -1))
    arm((1, 0), (0, 1, 1), ((10, 1), (10, 2)))
    arm((0, 1), (0, 1, 1), ((10, 2),))
    arm((-1, 0), (1, 2, 2, 3, 3, 3), ((10, -2),))
    kit.hollow()
    ruins()
    plants()
    fields()


def check():
    kit.stands()
    print('pits', kit.check_pits.pits(G)[:8])
    seen, lost = kit.reach((X + 6, FLOOR, Z))
    log['places on the floor'] = len(seen)
    for what, (x, z) in {'the eastern steps': (X + 11, Z), 'the southern steps': (X, Z + 11), 'the western steps': (X - 14, Z), 'the back of the gate': (X - 6, Z)}.items():
        near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2]
        log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20]])
    odd = kit.bumps()
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    flames = [{'mod': [x, FLOOR, z], 'width': 8.4, 'height': 17, 'way': way}
              for x, z, way in ((X + .5, Z + 8, '東西向'), (X + .5, Z - 7, '東西向'), (X + 8, Z + .5, '南北向'), (X - 7, Z + .5, '南北向'))]
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_C/cellGardenWing_StabilizerTower',
        'build_note': f'scripts/sr2/dream_stabilizer_70.py。圓塔中心格 ({X}, {Z})，圓台腳高 {FLOOR}，穩定門在正中間。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。周圍 10 塊浮空的碎石是 SR2 就有的，不是漏掉支撐。',
        'joints': {'四面': '沒有路，只能飛過來。小徑 B（第 13 棟）的北柱頂（149）離圓台邊 32 格、低 6 格，一般背包飛得到；從它的大圓地板（136）離 22 格、低 19 格，要先升級背包（24 格）。'},
        'mechs': [
            {'kind': 'labyrinth_stabilizing_gate（穩定門）', 'sr2_node': 'Constructs/StabilizingGate', 'at': GATE, 'sr2_centre_mod': [-252.0, 157.6, -402.6], 'facing': 'west',
             'block': 'mcslime:labyrinth_stabilizing_gate[facing=west]', 'place_note': '9 寬（沿 z）、5 深、6 高，整塊放（LabyrinthStabilizingGateBlock.CELLS）。地方已經留空。'}],
        'not_built': {'彩虹火焰（PrismaBarrier，用 FlameWall，不是方塊）': flames, '史萊姆生成點': node('/nodeSlime')},
        'decor': {}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
