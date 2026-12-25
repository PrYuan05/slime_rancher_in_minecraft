"""Dreamland 5, small tower A (SR2 zoneLabyrinthDreamland/cellSkyBridges_SmallTowerA) at 70%: the lawn with the big purple tree, the hill
over it, and on the hill the round tower: a room with a pool and the shadow collector, a balcony over its door, windows all round, and on top
eight arches under a glass dome with the stabilizing gate.

One flies here, as in SR2, never more than 12 blocks up at a time: lawn 143, hill 155, balcony 163, top 171.
What the game puts there is in dream_small_tower_mechs.json.

Run from the root of the repo, after dream_main_court_70.py: python -I scripts/sr2/dream_small_tower_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, LILAC, ROCK, GLASS, PURPLE, VIOLET, COBALT, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_small_tower'
X, Z = -166, -111                                                # the tower's middle cell
MID = (X + .5, Z + .5)
WALL, ROOM, POOL = 8.3, 6.6, 4.3                                 # radii
LAWN, HILL, FLOOR, CEILING, BALCONY, TOP, DOME = 143, 155, 156, 163, 163, 171, 178
COLLECTOR = (X, FLOOR + 2, Z - 2)
GATE = (X, TOP, Z)
OPEN, SPRING = 2.35, TOP + 4                                     # the arches on top: half as wide as this, round above that row


def body():
    lay(disc(MID, WALL), span(147, CEILING - 1), COURSING)
    lay(disc(MID, WALL), span(CEILING, TOP - 2), COURSING)
    for y, r in ((CEILING, WALL + .6), (TOP - 1, WALL + .6)):
        kit.rounded(disc(MID, r), y, COPPER, COPPER + '_round_corner')
    lay(disc(MID, WALL - .6), (TOP - 1,), LILAC)
    middle = (MID[0], Z + 6.5)                                   # labyPlatform_02B: the balcony over the door
    half = [c for c in disc(middle, 5.6) if c[1] >= Z + 6]
    kit.rounded(half, CEILING - 2, SMOOTH, L + 'sky_round_corner')
    kit.rounded(half, CEILING - 1, COPPER, COPPER + '_round_corner')
    lay([c for c in half if far(*c, middle) < 4.6 and c not in set(disc(MID, WALL))], (CEILING - 1,), LILAC)
    for x, z in half:                                            # the band round the tower stops where the balcony is
        if far(x, z, MID) > WALL:
            G.pop((x, CEILING, z), None)


def room():
    lay(disc(MID, ROOM), (FLOOR - 1,), SMOOTH)
    kit.carve(disc(MID, ROOM), span(FLOOR, CEILING - 1))
    lay(disc(MID, ROOM), (CEILING,), SMOOTH)
    lay([c for c in disc(MID, ROOM + 1.1) if far(*c, MID) > ROOM], span(FLOOR, CEILING - 1), SMOOTH)
    door = span(X - 2, X + 2)
    kit.arch(MID[0], span(Z + 7, Z + 9), 159, 2.5, 4.2, SMOOTH, 'x', foot=FLOOR)
    for x in door:
        for z in span(Z + 5, Z + 9):
            for y in span(FLOOR, CEILING - 2):
                if y < 159 or np.hypot(x - X, y - 158.6) <= 2.6:
                    kit.carve([(x, z)], (y,))
            G[x, FLOOR - 1, z] = SMOOTH
    for z, state in ((Z + 10, SMOOTH + '_slab[type=bottom]'),):
        for x in door:
            G[x, HILL - 1, z] = SMOOTH
            G[x, HILL, z] = state
    kit.carve([(x, z) for x in span(X - 3, X + 3) for z in span(Z + 10, Z + 13)], span(HILL + 1, 160))
    for x in (MID[0] - 4.5, MID[0] + 4.5):                       # two slim round pillars under the balcony
        c = (x, Z + 10)
        for y in span(HILL, CEILING - 3):
            kit.rounded(disc(c, 2.2 if y in (HILL, CEILING - 3) else 1), y, SMOOTH, L + 'sky_round_corner')
    kit.rounded(disc(MID, POOL + 1.05), FLOOR, COPPER, COPPER + '_round_corner')
    for x, z in disc(MID, POOL):
        G[x, FLOOR, z] = 'minecraft:water'
    for x, z in ((X - 5, Z - 4), (X + 5, Z - 4), (X - 6, Z), (X + 6, Z)):
        c = (x + .5, z + .5)
        for y in span(FLOOR, CEILING - 1):
            kit.rounded(disc(c, 1.5), y, SMOOTH, L + 'sky_round_corner')
        kit.rounded(disc(c, 2.1), FLOOR, SMOOTH, L + 'sky_round_corner')
        kit.rounded(disc(c, 2.1), CEILING - 1, SMOOTH, L + 'sky_round_corner')
    c = COLLECTOR
    kit.rounded(disc((c[0] + .5, c[2] + .5), 1.5), FLOOR, SMOOTH, L + 'sky_round_corner')
    KEEP.update(box((c[0] - 1, c[0] + 1), (c[1] - 1, CEILING - 1), (c[2] - 1, c[2] + 1)))
    KEEP.update((x, y, z) for x in door for y in span(FLOOR, FLOOR + 3) for z in span(Z + 5, Z + 13))


def crown():
    """eight pillars with arches between them, the copper ring and the glass dome"""
    for x, z in disc(MID, WALL - .2):
        r = far(x, z, MID)
        if r > WALL - 1.6:
            t = bearing(x, z, MID)
            off = abs((t + 22.5) % 45 - 22.5)                    # degrees from the nearest pillar
            side = r * np.sin(np.radians(22.5 - off))            # from the middle of the opening
            for y in span(TOP, DOME - 1):
                if side > OPEN or np.hypot(side, max(0, y - SPRING + .5)) > OPEN + .1:
                    G[x, y, z] = SMOOTH
    kit.soffit([(x, y, z) for x, z in disc(MID, WALL - .2) for y in span(SPRING, DOME - 2) if far(x, z, MID) > WALL - 1.6])
    kit.rounded(disc(MID, WALL + .6), DOME, COPPER, COPPER + '_round_corner')
    kit.carve(disc(MID, WALL - 1.6), (DOME,))
    kit.dome(MID, WALL, DOME + 1, 6.4, GLASS, shell=1, ribs=COPPER)
    KEEP.update(box((X - 2, X + 2), (TOP, TOP + 5), (Z - 4, Z + 4)))


def windows():
    kit.slits(MID, WALL, [(p['mid'][0], p['mid'][2]) for p in parts('labyrinthWindow01.*') if p['size'][1] > 3], 165, high=4, frame=COPPER)


def rails():
    """ruinBlockRailing01 along the edge of the lawn"""
    for p in parts('ruinBlockRailing01'):
        for x in span(-179, -149):
            for z in span(-139, -112):
                edge = any((x + a, LAWN - 1, z + b) not in G for a, b in FLAT)
                if edge and G.get((x, LAWN - 1, z)) in (ROCK, LILAC) and (x, LAWN, z) not in G and np.hypot(x + .5 - p['mid'][0], z + .5 - p['mid'][2]) < p['wide'] / 2 + .4:
                    G[x, LAWN - 1, z] = G[x, LAWN, z] = SMOOTH
                    G[x, LAWN + 1, z] = SMOOTH + '_slab[type=bottom]'
                    log['cells of rail'] += 1


def plants():
    foot = lambda x, y, z: spot((x, y, z), r=2)
    kit.tree('ss_umbrella_tree/umbrella_1', foot(-167, 144, -125), (-167.6, -124.7), 4, 149, 157, (PURPLE, VIOLET))
    kit.tree('ss_umbrella_tree/umbrella_2', foot(-174, 156, -105), (-173.2, -103.6), 2.8, 159, 165, (PURPLE, VIOLET))
    kit.bush((-158, LAWN, -131), 2.9, PURPLE)
    for p in parts('fieldsBush0[12].*'):
        kit.bush((round(p['mid'][0]), p['feet'], round(p['mid'][2])), p['wide'], COBALT)
    for p in parts('rockFields(Grp)?0[4-9].*'):
        kit.boulder('boulder_group' if 'Grp' in p['mesh'] else 'boulder' if p['size'][1] < 3 else 'boulder_tall', (round(p['mid'][0]), p['feet'], round(p['mid'][2])))
    for p in parts('mesh_labyPottery04'):
        kit.pot('low', (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), 'dream')
    kit.vines(lambda p: p['size'][1] < 12)
    for n, p in kit.pieces():                                    # leaves that hang on nothing
        if n == 1 and p not in kit.NEAR and G[p] in (PURPLE, VIOLET, COBALT):
            del G[p]


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .12 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


def build():
    random.seed(12)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_main_court', lambda x, y, z: x <= -138 and z >= -140 and y < 150)
    G.update({p: v for p, v in kit.rocks(NAME).items() if p not in G})
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    body()
    room()
    crown()
    kit.hollow()
    G.update(kit.NEAR)
    windows()
    kit.no_pits()
    rails()
    kit.hangings(lambda p: 'Hanging0' in p['mesh'], CEILING)
    plants()
    kit.no_pits()
    fields()


def check():
    kit.stands()
    assert not kit.check_pits.pits(G), kit.check_pits.pits(G)
    for name, start, goals in (('the hill of the main court', (-150, 139, -114), {'the lawn': (-158, LAWN, -124), 'the white rock': (-163, 145, -122)}),
                               ('the hill', (X, HILL, Z + 13), {'the collector': (COLLECTOR[0], FLOOR, COLLECTOR[2] + 2), 'the pool': (X + 3, FLOOR, Z + 1)}),
                               ('the balcony', (X, BALCONY, Z + 10), {}), ('the top', (X, TOP, Z + 5), {'the back of the gate': (X, TOP, Z - 6)})):
        seen, lost = kit.reach(start)
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
            log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellSkyBridges_SmallTowerA',
        'build_note': f'scripts/sr2/dream_small_tower_70.py。圓塔中心格 ({X}, {Z})。照 SR2 要用飛行背包上去：草台 {LAWN} → 白石台 145 → 山頂 {HILL} → 陽台 {BALCONY} → 塔頂 {TOP}，每段不超過 12 格（JetpackBoosterItem.BASE_CLIMB）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。先放 dream_main_court，再放這一棟。',
        'joints': {'東北': f'主庭院的山坡（腳高約 142）接草台 {LAWN}。', '西': '開關小屋（第 6 棟）在 9 格外，用飛的。'},
        'mechs': [
            {'kind': 'shadow_plort_collector（寶石收集器）', 'sr2_node': 'objLabyShadowPlortCollector / ShadowPlortDial', 'at': COLLECTOR, 'sr2_centre_mod': [-166.0, 158.1, -112.8], 'facing': 'south',
             'block': 'mcslime:shadow_plort_collector[claimed=false,facing=south,fill=0,small=true]', 'links_to': '待查（和塔 C 的收集器一樣）'},
            {'kind': 'labyrinth_stabilizing_gate（穩定門）', 'sr2_node': 'Constructs/StabilizingGate', 'at': GATE, 'sr2_centre_mod': [-165.8, 172.3, -110.3], 'facing': 'west',
             'block': 'mcslime:labyrinth_stabilizing_gate[facing=west]', 'place_note': '9 寬（沿 z）、5 深、6 高，整塊放（LabyrinthStabilizingGateBlock.CELLS）。地方已經留空。'}],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner')},
        'decor': {'先用代替品的': '池子用原版的水（SR2 是深色的水）；天花板的四瓣燈沒放'}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
