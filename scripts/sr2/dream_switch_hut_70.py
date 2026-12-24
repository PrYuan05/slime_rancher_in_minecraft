"""Dreamland 6, the switch hut (SR2 zoneLabyrinthDreamland/cellSkyBridges_LighthouseGate_SwitchRoom) at 70%: a white rock with a lawn, on it a
round pavilion of five pillars under a stone dome with the floor button in its middle, a round stage in the south and one in the west, and the
way up between low walls and cypresses in the northeast.

What the game puts there is in dream_switch_hut_mechs.json.

Run from the root of the repo: python -I scripts/sr2/dream_switch_hut_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, LILAC, ROCK, PURPLE, COBALT, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_switch_hut'
MID = (-200, -134)                                               # the hut's middle, where four cells meet
LAWN, FLOOR, ROOF = 144, 150, 156
FLOOR_R, ROOF_R = 6.7, 6.7
BUTTON = (MID[0] - 2, FLOOR, MID[1] - 2)                          # its north-west cell: 4 x 4, and 2 x 2 on top
PILLARS = ((-4, 4), (-5, -2), (3, 4), (5, -1), (0, -5))
SOUTH, WEST = (-200.5, -126.5), (-209.5, -132.5)                 # two round stages, 149 and 144
#        from, to, feet: what stands broken round the foot of the hut
LEDGES = ((262, 302, 147), (206, 246, 146), (146, 190, 147))
WALLS = ((150, 262), (-14, 42))                                  # low walls between the pillars; open to the south and to the northeast


def base():
    lay(disc(MID, 5.8), span(140, FLOOR - 2), COURSING)
    for a0, a1, feet in LEDGES:
        ring = [c for c in disc(MID, 7.4) if a0 <= bearing(*c, MID) < a1]
        lay(ring, span(LAWN - 2, feet - 2), COURSING)
        lay(ring, (feet - 1,), SMOOTH)
    kit.rounded(disc(MID, FLOOR_R), FLOOR - 1, COPPER, COPPER + '_round_corner')
    lay(disc(MID, FLOOR_R - 1.3), (FLOOR - 1,), SMOOTH)
    lay([c for c in disc(MID, 3.3) if far(*c, MID) > 2.2], (FLOOR - 1,), COPPER)
    lay(disc(SOUTH, 4.2), span(LAWN - 2, 147), COURSING)
    kit.rounded([c for c in disc(SOUTH, 4.6) if c not in set(disc(MID, FLOOR_R))], 148, SMOOTH, L + 'sky_round_corner')
    for y in span(133, LAWN - 1):                                # the western stage hangs on the rock's side, round below
        r = 3.7 if y >= 136 else 3.7 - .9 * (136 - y)
        state = COPPER if y in (136, LAWN - 2) else SMOOTH if y == LAWN - 1 else COURSING
        kit.rounded(disc(WEST, r), y, state, COPPER + '_round_corner' if state == COPPER else L + 'sky_round_corner')
    lay([c for c in disc(WEST, 1.6) if far(*c, WEST) > .5], (LAWN - 1,), COPPER)


def pavilion():
    for a, b in PILLARS:                                         # round pillars two across, square at the foot and the head
        c = (MID[0] + a, MID[1] + b)
        for y in span(FLOOR, ROOF - 1):
            if y in (FLOOR, ROOF - 1):
                lay(disc(c, 1), (y,), SMOOTH)
            else:
                kit.rounded(disc(c, 1), y, SMOOTH, L + 'sky_round_corner')
        log['round pillars'] += 1
    for a0, a1 in WALLS:
        for x, z in disc(MID, 5.9):
            if far(x, z, MID) > 4.7 and (a0 <= bearing(x, z, MID) < a1 or a0 <= bearing(x, z, MID) - 360 < a1) and (x, FLOOR, z) not in G:
                G[x, FLOOR, z] = SMOOTH
                G[x, FLOOR + 1, z] = SMOOTH + '_slab[type=bottom]'
    kit.rounded(disc(MID, ROOF_R), ROOF, COPPER, COPPER + '_round_corner')
    lay(disc(MID, ROOF_R - 1.2), (ROOF,), SMOOTH)
    kit.dome(MID, ROOF_R - .4, ROOF + 1, 4.6)
    kit.ring(3, (MID[0], ROOF - 1, MID[1]), 'down')
    KEEP.update((x, y, z) for x, z in disc(MID, 4.6) for y in span(FLOOR, ROOF - 1))


def rail(p):
    """ruinBlockRailing01: a low wall as long as SR2's, along its middle line, on whatever is under it"""
    (x0, _, z0), (x1, y1, z1) = p['lo'], p['hi']
    a, b = p['look'][0], p['look'][2]
    way = max(((a, b), (-b, a)), key=lambda d: abs(d[0]) * (x1 - x0) + abs(d[1]) * (z1 - z0))
    long = max(2, p['wide'] - .6)
    line = {(int(np.floor(p['mid'][0] + way[0] * t)), int(np.floor(p['mid'][2] + way[1] * t))) for t in np.linspace(-long / 2, long / 2, 40)}
    for x, z in line:
        y = int(round(y1)) - 1
        low = next((h for h in range(y, y - 6, -1) if G.get((x, h, z)) in FULL), None)
        if low is None:
            continue
        for h in range(low + 1, y):
            G[x, h, z] = SMOOTH
        if low < y:
            G[x, y, z] = SMOOTH + '_slab[type=bottom]'
    log['low walls'] += 1


def approach():
    for p in parts('ruinBlockRailing01'):
        if far(p['mid'][0] - .5, p['mid'][2] - .5, MID) > 6.5 and p['hi'][1] > 146:
            rail(p)
    for p in parts('ruinBlock0[1356]'):
        if far(p['mid'][0] - .5, p['mid'][2] - .5, MID) > 6 and p['size'][1] > 1.2:
            kit.cube(p)
    for p in parts('ruinPillar02'):                              # the stump of a square pillar
        kit.cube(p, COURSING, wide=3)


def fittings():
    for p in parts('labyLamp0(1c|2)'):
        at, d = kit.against(*(int(np.floor(v)) for v in p['mid']), near=2)
        if at and not G.get(add(at, (0, 1, 0))):
            G[at] = f'{L}capsule_lamp[facing={kit.SIDE[-d[0], -d[1]]}]'
            log['lamps on walls'] += 1


def plants():
    for p in parts('FieldsTree01'):
        kit.cypress(spot((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), r=2), int(p['size'][1]), p['wide'], COBALT)
    for p in parts('fieldsBush0[12]'):
        kit.bush((round(p['mid'][0]), p['feet'], round(p['mid'][2])), p['wide'], COBALT)
    for p in parts('rockFields(Grp)?0[3-9]'):
        kit.boulder('boulder_group' if 'Grp' in p['mesh'] else 'boulder' if p['size'][1] < 3 else 'boulder_tall', (round(p['mid'][0]), p['feet'], round(p['mid'][2])))
    kept = {p for p in KEEP if p[1] == FLOOR}
    KEEP.difference_update(kept)
    for p in parts('mesh_labyPottery0[14]'):
        x, z = p['mid'][0], p['mid'][2]
        if far(x - .5, z - .5, MID) > 3.4 or p['feet'] < FLOOR:
            kit.pot('low' if '04' in p['mesh'] else 'tall', (int(np.floor(x)), p['feet'], int(np.floor(z))), 'dream')
    KEEP.update(kept)
    kit.vines(lambda p: p['size'][1] < 12)


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G):
        if random.random() < .12 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


def build():
    random.seed(14)
    kit.EVERY[0] = True
    kit.measured(NAME)
    G.update(kit.rocks(NAME))
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    kit.carve(disc(MID, FLOOR_R), span(FLOOR - 1, ROOF + 6))     # the big rock beside the hut leans into it
    base()
    pavilion()
    approach()
    kit.trim((ROCK, LILAC, SMOOTH))
    G[int(WEST[0] - .5), LAWN - 1, int(WEST[1] - .5)] = SMOOTH   # the middle of its copper ring
    for x in (-195, -194, -193):                                 # one more step, so that one can walk up from the lawn
        G[x, LAWN - 1, -145], G[x, LAWN, -145] = ROCK, LILAC
        KEEP.update((x, y, -145) for y in span(LAWN + 1, LAWN + 3))
    KEEP.update((x, y, -144) for x in (-193, -192) for y in span(LAWN + 2, LAWN + 5))
    kit.hollow()
    kit.no_pits()
    fittings()
    plants()
    for n, p in kit.pieces():
        if n == 1 and G[p] in (PURPLE, kit.VIOLET, COBALT):
            del G[p]
    kit.no_pits()
    fields()


def check():
    kit.stands()
    assert not kit.check_pits.pits(G), kit.check_pits.pits(G)
    seen, lost = kit.reach((-190, 148, -141))
    for what, (x, y, z) in {'the button': (BUTTON[0] - 1, FLOOR, BUTTON[2] + 1), 'the southern stage': (-201, 149, -125), 'the western stage': (-210, LAWN, -133), 'the lawn in the north': (-203, LAWN, -143),
                            'the lawn in the south': (-203, LAWN, -122)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
        log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    print('no way back from', sorted(lost)[:12])
    log['places one can walk to'], log['with no way back'] = len(seen), len(lost)
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20]])
    odd = kit.bumps()
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellSkyBridges_LighthouseGate_SwitchRoom',
        'build_note': f'scripts/sr2/dream_switch_hut_70.py。涼亭的中心在四格交會處 {MID}，這樣 4×4 的圓按鈕才會在正中間。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'東': '小塔 A（第 5 棟）在 9 格外，用飛的。', '西': '花園翼入口（第 7 棟）在 7 格外，腳高多 1，用飛的。', '西南': f'燈塔大門（第 20 棟）貼著西邊的圓台，腳高 {LAWN}。'},
        'mechs': [{'kind': 'labyrinth_floor_button（地面圓按鈕）', 'sr2_node': 'LighthouseGate_SwitchRoom 的開關', 'at': BUTTON, 'sr2_centre_mod': [-200.0, 150.0, -134.0], 'facing': 'north',
                   'block': 'mcslime:labyrinth_floor_button[facing=north,press=up]', 'cells': '4×4 一層，上面中間 2×2，共 20 格一起放；mod／struct 是西北下角（part=x+4z，上層 16+(x-1)+2(z-1)）。',
                   'links_to': '燈塔大門（第 20 棟）的門。SR2 的燈塔大門有兩扇門 labyrinthDoor_simple 和一顆 labyPortalSwitch_button；蓋那一棟時再對錄影確認。'}],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '進度屏障 PrismaBarrier': node('PrismaBarrier'), '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner')},
        'decor': {'先用代替品的': '圓頂底下的圓燈用銅環'}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
