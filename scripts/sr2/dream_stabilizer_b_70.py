"""Dreamland 28, stabilizer tower B (SR2 zoneLabyrinthDreamland_B/cellSkyBridges_StabilizerTowerB) at 70%: the same slim round tower as Dreamland 14, 58 high
and alone in the sky north of the lost lighthouse, with a stabilizing gate on its head between four walls of rainbow flames.

Of its four stone blocks only the southern one still has a piece of its bridge, sagging, towards the lighthouse's broken stairs. One can only fly here.

Feet: the floor 170. The gate and the flames are not in the nbt; where they go is in dream_stabilizer_b_mechs.json.
Run from the root of the repo: python -I scripts/sr2/dream_stabilizer_b_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
import dream_stabilizer_70 as first
from dream_kit import G, KEEP, LOG_ as log, SMOOTH, box, span, lay, parts

NAME = 'dream_stabilizer_b'
X, Z = -410, -232                                                # the middle cell, that of the gate too
MID = (X + .5, Z + .5)
FLOOR = 170
SLAB = first.SLAB
GATE = (X, FLOOR, Z)


def bridge():
    """what is left of the bridge in the south: it sags in the middle and its end is broken"""
    for i, z in enumerate(span(Z + 10, Z + 16)):
        for x in span(X - 2, X + 2):
            if i == 6 and x > X or i == 5 and x == X + 2:
                continue
            half = i > 2                                         # the outer piece lies half a block lower
            for y in span(FLOOR - 3 if not half else FLOOR - 2, FLOOR - 1):
                G[x, y, z] = SLAB if half and y == FLOOR - 1 else SMOOTH
    log['piece of the bridge'] += 1


def ruins():
    """splinters of stone round it"""
    for x, y, z in ((-409, 164, -218), (-412, 171, -244), (-423, 171, -235), (-424, 171, -216)):
        lay([(x, z), (x + 1, z), (x + 1, z + 1)], (y,), SMOOTH)
        G[x, y, z + 1] = SLAB
    for x, y, z in ((-400, 172, -223), (-402, 173, -242), (-422, 173, -231)):
        lay([(x, z), (x, z + 1)], (y,), SMOOTH)
        G[x, y + 1, z], G[x, y + 1, z + 1] = SMOOTH, SLAB
    log['floating stones'] += 7


def build():
    random.seed(28)
    kit.EVERY[0] = True
    kit.measured(NAME)
    KEEP.update(box((X - 4, X + 4), (FLOOR, FLOOR + 5), (Z - 2, Z + 2)))
    kit.beside('dream_lost_lighthouse', lambda x, y, z: -445 < x < -395 and z < -165 and y > 150)
    first.tower(MID, FLOOR, SMOOTH)
    first.arm((0, -1), chipped=((10, 1), (10, 2)), mid=(X, Z), floor=FLOOR)
    first.arm((1, 0), chipped=((10, 1), (10, 2)), mid=(X, Z), floor=FLOOR)
    first.arm((0, 1), steps=(0,), mid=(X, Z), floor=FLOOR)
    first.arm((-1, 0), mid=(X, Z), floor=FLOOR)
    bridge()
    kit.hollow()
    G.update(kit.NEAR)
    ruins()
    kit.vines(lambda p: 'Vines03' in p['mesh'] and p['mid'][1] < FLOOR - 1)
    for p in parts('decoFieldsRock0[67]'):
        kit.boulder('pebbles', (int(np.floor(p['mid'][0])), FLOOR, int(np.floor(p['mid'][2]))))


def check():
    kit.stands()
    print('pits', kit.check_pits.pits(G)[:8])
    seen, lost = kit.reach((X + 7, FLOOR, Z))
    log['places on the floor'] = len(seen)
    for what, (x, z) in {'the piece of the bridge': (X, Z + 15), 'the back of the gate': (X, Z - 6), 'the western block': (X - 9, Z)}.items():
        near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2]
        log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    for a, b in (((-419, 170, -203), (X, FLOOR, Z + 9)), ((X, FLOOR, Z + 9), (-419, 170, -203))):
        log[f'by air {a} to {b}: {kit.fly(a, b, reach=48)}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    flames = [{'mod': [x, FLOOR, z], 'width': 8.4, 'height': 17, 'way': way}
              for x, z, way in ((X + .5, Z + 8, '東西向'), (X + .5, Z - 7, '東西向'), (X + 8, Z + .5, '南北向'), (X - 7, Z + .5, '南北向'))]
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkyBridges_StabilizerTowerB',
        'build_note': f'scripts/sr2/dream_stabilizer_b_70.py（塔身和第 14 棟共用）。圓塔中心格 ({X}, {Z})，圓台腳高 {FLOOR}，穩定門在正中間。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。周圍 7 塊浮空的碎石是 SR2 就有的，不是漏掉支撐。',
        'joints': {'南': '斷橋（x -412..-408，z -222..-216，腳高 170，外半段 169.5）。從失落燈塔的最後一塊（-419,170,-203）飛過來，中間約 11 格。', '其他三面': '沒有路。'},
        'mechs': [
            {'kind': 'labyrinth_stabilizing_gate（穩定門）', 'sr2_node': 'objLabyStabilizerPrisma', 'at': GATE, 'sr2_centre_mod': [-409.0, 172.9, -231.4], 'facing': 'south',
             'block': 'mcslime:labyrinth_stabilizing_gate[facing=south]', 'place_note': '9 寬（沿 x）、5 深、6 高，整塊放（LabyrinthStabilizingGateBlock.CELLS）。地方已經留空。'}],
        'not_built': {'彩虹火焰（PrismaBarrier，用 FlameWall，不是方塊）': flames, '史萊姆生成點': node('/nodeSlime')},
        'decor': {'改過的': ['四面的石塊在 SR2 斜 15 度，這裡轉正。']}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
