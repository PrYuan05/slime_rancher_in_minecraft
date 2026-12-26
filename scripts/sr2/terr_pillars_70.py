"""Terrarium 1, the four pillars before the outer wall (SR2 zoneLabyrinthHub_C/cellPuzzleTowerObjects, GameObject_plat_6, PLA11, plat12 and
plat10) at 70%: they stand low in the clouds and come up once the puzzle tower's light is on. The light goes on from platform to platform to
the orb on the fourth; that opens the door in the outer wall (terr_wall_70.py).

Two files with the same cells moved by RISE: terr_pillars (low, how SR2 begins) and terr_pillars_up (how it ends). The solid door, the emitter
and the first receiver of that cell belong to the puzzle tower.

Run from the root of the repo: python -I scripts/sr2/terr_pillars_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
import terr_kit as terr
from dream_kit import G, LOG_ as log, SMOOTH, add, disc, far, lay, parts

NAME = 'terr_pillars'
LOW, RISE, FOOT = 75, 41, 11                                      # feet on the platforms, how far they come up, the pillars' lowest cell
#     middle cell, the way through its round hole, its parapets (degrees round the middle)
PILLARS = {'GameObject_plat_6_UP': ((130, -81), 'x', []),
           'GameObject_PLA11_UP': ((142, -86), 'x', [(177, 250), (47, 129)]),
           'GameObject_plat12_UP': ((140, -102), 'x', [(181, 262), (98, 179)]),
           'GameObject_plat10_UP': ((153, -102), 'x', [(66, 158), (277, 3)])}
#     middles of the round frames of which SR2's floors show an arc (labyTrim_arch01_b), d across
ARCS = {(130, -81): [((130, -86), 11)], (142, -86): [((138, -82), 11)], (140, -102): [((146, -97), 11)], (153, -102): [((153, -102), 5)]}
ORB = (153, -102)
PROJECTORS = [(131, -78), (141, -88), (141, -102)]                # where the player's three may stand: north-east, north, east


def pillar(mid, axis, walls):
    c = (mid[0] + .5, mid[1] + .5)
    y = kit.ring_pillar(mid, FOOT, LOW - 2, axis)
    kit.round_hole(mid, y, axis)
    terr.band(mid, LOW - 5)
    terr.band(mid, LOW - 7)
    kit.platform(mid, 4.55, LOW, SMOOTH)
    for m, d in ARCS[mid]:
        terr.ring(d, (m[0], LOW, m[1]), 'up', lambda p: far(p[0], p[2], c) < 3.6)
    for a0, a1 in walls:
        terr.parapet(c, 4.55, LOW, a0, a1)


def ivy():
    for p in parts(r'decoFieldsVines(Thin)?\d\d', lambda p: p['path'].split('/')[2] in PILLARS):
        if p['size'][1] > 1.2:
            thin = 'Thin' in p['mesh']
            wide = max(p['size'][0], p['size'][2])
            kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), max(2, round(p['size'][1]) + 1), 1.4 if thin else max(2.4, wide * 1.3))


def stones():
    for p in parts('rockFieldsGrp0[1-4]'):
        kit.boulder('boulder_group' if p['size'][0] + p['size'][2] > 4.3 else 'pebbles', (int(np.floor(p['mid'][0])), LOW, int(np.floor(p['mid'][2]))), 2)


def beams(up=0):
    """the cells the light runs through between the platforms, and what stands at the ends"""
    y = LOW + up + 1
    stops = PROJECTORS + [ORB]
    out = []
    for a, b in zip(stops, stops[1:]):
        n = max(abs(b[0] - a[0]), abs(b[1] - a[1]))
        d = ((b[0] - a[0]) // n, (b[1] - a[1]) // n)
        assert (a[0] + d[0] * n, a[1] + d[1] * n) == b, ('not one of the eight ways', a, b)
        out += [(a[0] + d[0] * k, y, a[1] + d[1] * k) for k in range(1, n)]
    return out


def lists(up):
    sr2 = {'GameObject_plat_6_UP': (130.8, 116.0, -80.5), 'GameObject_PLA11_UP': (142.5, 116.3, -85.4), 'GameObject_plat12_UP': (140.3, 116.5, -101.1), 'GameObject_plat10_UP': (153.2, 116.4, -101.7)}
    feet = LOW + RISE * up
    y = LOW + RISE
    return {
        'sr2_cell': 'zoneLabyrinthHub_C/cellPuzzleTowerObjects',
        'build_note': 'scripts/sr2/terr_pillars_70.py 照 SR2 的圓柱、圓台和矮圍牆的尺寸砌。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'state_in_nbt': f"{'升起以後' if up else '一開始（沉在雲裡）'}，圓台腳高 {feet}",
        'other_state': 'terr_pillars' if up else 'terr_pillars_up',
        'joints': {'西南': '從謎題塔的石門（SR2 (117, 115, -27)）飛過來，門是塔那一棟的。', '東北': '第四根的圓台到外牆的入口平台（第 2 棟，腳高 110）：中心相距約 16 格，往下飛。'},
        'mechs': [
            {'kind': 'lift_platform（四根柱子升起）', 'sr2_node': 'GameObject_plat_6_UP、GameObject_PLA11_UP、GameObject_plat12_UP、GameObject_plat10_UP', 'at': (PILLARS['GameObject_plat_6_UP'][0][0], feet, PILLARS['GameObject_plat_6_UP'][0][1]),
             'pillars': [{'mid_mod': [m[0], m[1]], 'sr2_raised_mod': sr2[k]} for k, (m, _, _) in PILLARS.items()], 'feet_low': LOW, 'feet_raised': LOW + RISE,
             'opens_by': '謎題塔的受光球（SR2 (110.5, 126.7, 3.3)，塔那一棟的機關）',
             'needs': '謎題塔的受光球（GateId 就是 flag）亮了以後，RisingRoute.TERRARIUM_PILLARS 讓四根柱子一格一格升起來，停在 terr_pillars_up 的位置。地圖上只放 terr_pillars。', 'flag': 'gate:terr_puzzle_tower'},
            {'kind': 'light_orb（受光球，energyBeamReceiver）', 'sr2_node': 'GameObject_plat10_UP/energyBeamReceiver', 'at': (ORB[0], feet, ORB[1]), 'sr2_centre_mod': [153.0, 116.6, -101.8], 'block': 'mcslime:light_orb[activated=false]', 'gate_id': 'gate:terr_beam_door',
             'placed_by': 'RisingRoute.TERRARIUM_PILLARS 會自己把受光球放在第四根柱子上，跟著升起來；放地圖的時候不用另外放。',
             'opens': '外牆的光束門（第 2 棟 terr_wall）',
             'solution': {'radiant_projectors': [[x, y, z] for x, z in PROJECTORS], 'note': '第一座轉向東北、第二座朝北、第三座朝東。每一段都在 48 格以內，離線檢查過光走的格子是空的。'},
             'needs': '第一段光從謎題塔射到第一根柱子，長約 74 格、方向不是八方位（SR2 是 (0.23, -0.97)）。現在的光束最多 48 格、只走八個方向，所以這一段要另外支援：光源指定一個目標格，或者在塔和柱子中間加一座中繼。'}]}


def build():
    random.seed(11)
    kit.measured(NAME)
    for mid, axis, walls in PILLARS.values():
        pillar(mid, axis, walls)
    kit.KEEP.update(beams())
    kit.KEEP.update((x, LOW + h, z) for x, z in PROJECTORS + [ORB] for h in range(3))
    stones()
    ivy()


def check():
    kit.stands()
    for p in beams():
        assert p not in G or any(w in G[p] for w in kit.THROUGH), ('in the way of the light', p, G[p])
    for x, z in PROJECTORS + [ORB]:
        for h in (0, 1):
            assert (x, LOW + h, z) not in G, ('a mechanism has no room', (x, LOW + h, z), G[x, LOW + h, z])
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20]])
    print('single blocks that stick out', [(p, G[p]) for p in kit.bumps()[:20]])


def main():
    build()
    check()
    print(dict(log))
    kit.write(NAME, lists(0))
    low = dict(G)
    G.clear()
    G.update({add(p, (0, RISE, 0)): v for p, v in low.items()})
    kit.write(NAME + '_up', lists(1))


if __name__ == '__main__':
    main()
