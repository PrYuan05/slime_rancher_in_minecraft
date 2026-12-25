"""Dreamland 15, the way up to the wind farm (SR2 zoneLabyrinthDreamland_C/cellGardenWing_WindFarm_Transition) at 70%: a round floor with a great tree on
its mound, a smaller one beside it, three domed towers, and a white hill whose lilac back climbs on to the north-west.

One comes over the back of a big pipe that leads here from the western way out of the bells' house (building 9), and leaves over the hill.

Feet: the pipe 158, both floors 159, the top of the steps 161, the hill 161 to 166.
Run from the root of the repo, after dream_bells_70.py: python -I scripts/sr2/dream_windfarm_front_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COPPER, ROCK, LILAC, PURPLE, VIOLET, FULL, add, box, span, disc, far, bearing, lay, parts

NAME = 'dream_windfarm_front'
CORNER, BAND, SLAB = L + 'sky_round_corner', COPPER + '_round_corner', SMOOTH + '_slab[type=bottom]'
FLOOR, SMALL = (-340.5, -371.5), (-325.5, -367.5)                # the two round floors
WEST, MIDDLE, EAST = (-346.5, -352.5), (-331.5, -357.5), (-330.5, -343.5)                      # the three towers
BELLS = (-301.5, -340.5)                                         # the house of building 9 the pipe comes from
FEET, PIPE = 159, 158
STEPS = (206, 252)                                               # the steps up to the hill: from which bearing to which
TREE = (-342, -372)
RUBBLE = ('ruinStairsRockRub', 'ruinRockRubble', 'ruinBlockPile')


def bowl(mid, r, top, deep):
    """the round underside of a floor, from the row `top` down"""
    for h in range(deep):
        kit.rounded(disc(mid, r * np.sqrt(1 - (h / deep) ** 2)), top - h, SMOOTH, CORNER)


def masses():
    kit.body(FLOOR, ((12.8, 146, 158),))
    bowl(FLOOR, 13, 146, 12)
    kit.body(SMALL, ((7, 155, 158),))
    bowl(SMALL, 7.6, 154, 7)
    for mid, rows, r, top, high in ((WEST, ((8.6, 95, 141), (9.8, 142, 142, 142), (9.6, 143, 148), (9.2, 149, 157), (9.6, 158, 162), (9.8, 163, 163, 163)), 10, 164, 8.3),
                                    (MIDDLE, ((5.2, 104, 150), (7.4, 151, 154), (7, 155, 165)), 7.6, 166, 6.6),
                                    (EAST, ((10.1, 104, 160), (11.4, 161, 167), (10.9, 168, 177), (11.5, 178, 178, 178), (11.3, 179, 184)), 11.9, 185, 9.35)):
        kit.body(mid, rows)
        for y in (top, top + 1):                                 # the dome stands on a rim of two rows
            kit.rounded(disc(mid, r), y, SMOOTH, CORNER)
        kit.dome(mid, r - .3, top + 2, high)


def steps():
    """the arcs of the steps from the great floor up to the hill, half a block each"""
    for x, z in disc(FLOOR, 13.4):
        r = far(x, z, FLOOR)
        if STEPS[0] < bearing(x, z, FLOOR) < STEPS[1] and r > 8.4:
            h = min(4, int((r - 8.4) / .95) + 1)
            for y in span(FEET, FEET + h // 2 - 1):
                G[x, y, z] = SMOOTH
            if h % 2:
                G[x, FEET + h // 2, z] = SLAB
            KEEP.update((x, y, z) for y in span(FEET + h // 2 + h % 2, FEET + 4))


def mound():
    """the earth the great tree stands in"""
    for x, z in disc((TREE[0] + .5, TREE[1] + .5), 4.4):
        for y in span(FEET, FEET + (1 if far(x, z, (TREE[0] + .5, TREE[1] + .5)) < 2.6 else 0)):
            G[x, y, z] = LILAC


def pipes():
    """the big pipe one walks on, the one under it that pours out water, and two broken pieces in the air. The mod's have no bends: housings of copper"""
    def ends(cells):                                             # what closes a pipe where it goes into a wall
        for p in cells:
            G[p] = SMOOTH
    ends(box((-312, -310), (154, 156), (-357, -357)))
    kit.pipe('z', span(-376, -358), (-311, 155), rings=(-376, -375, -374, -365, -364, -359, -358))
    kit.pipe('x', span(-318, -314), (155, -369), rings=(-318, -317, -314))
    ends(box((-319, -319), (154, 156), (-370, -368)))
    for p in box((-312, -310), (154, 156), (-376, -376)):        # its northern end is shut by a grate
        G[p] = L + 'sky_copper_grate'
    for z in span(-371, -367):                                   # where the branch leaves it
        for y in span(153, 157):
            if (-313, y, z) not in G:
                G[-313, y, z] = COPPER

    ends(box((-332, -332), (145, 147), (-363, -361)))
    kit.pipe('x', span(-331, -318), (146, -362), rings=(-329, -328, -323, -318))
    kit.pipe('z', span(-358, -357), (-314, 146), rings=(-358,))
    kit.joint(-314, 146, -362)
    kit.pipe('x', span(-310, -310), (146, -362))
    kit.joint(-306, 146, -362)
    kit.pipe('z', span(-369, -366), (-306, 146), rings=(-369, -368))
    for p in box((-318, -302), (145, 147), (-363, -361)):        # open from one end to the other
        if far(p[0], p[2], BELLS) > 20.5 and p[0] < -304:
            G.pop(p, None)
            KEEP.add(p)
    for x in span(-307, -305):
        for y in span(145, 147):
            for z in (-365, -364):
                G.pop((x, y, z), None)
                KEEP.add((x, y, z))
        for i, z in enumerate(span(-370, -363)[::-1]):
            G[x, 145, z] = f'minecraft:water[level={i}]' if i else 'minecraft:water'
        for y in span(119, 144):
            G[x, y, -370] = 'minecraft:water[level=8]'

    kit.pipe('y', span(109, 142), (-311, -373), rings=(109, 110, 126, 127, 142))
    kit.joint(-311, 146, -373)
    kit.pipe('x', span(-316, -315), (146, -373), rings=(-316,))
    for p in box((-316, -316), (145, 147), (-374, -372)):
        G[p] = L + 'sky_copper_grate'
    kit.pipe('z', span(-388, -381), (-309, 146), rings=(-388, -387, -383))
    for x, y, z in box((-311, -307), (144, 148), (-381, -381)):  # the end where it broke off
        if y > 146:
            G.pop((x, y, z), None)


def floors():
    """bare stone, but for the grass round the great tree"""
    for x, z in disc((TREE[0] + .5, TREE[1] + .5), 6.4):
        if G.get((x, FEET - 1, z)) in FULL and (x, FEET, z) not in G:
            G[x, FEET - 1, z] = LILAC
    for z in span(-371, -367):                                   # half a step from the pipe up to the small floor
        if (-318, PIPE, z) not in G and (-318, PIPE - 1, z) in G:
            G[-318, PIPE, z] = SLAB


def stones():
    kit.rim(FLOOR, 12.8, FEET, (258, 322), ((262, 5, 4), (300, 4, 4), (318, 5, 5)))
    kit.rim(FLOOR, 12.8, FEET, (124, 150), ((146, 5, 5),))
    fallen = [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(RUBBLE)]
    for p in kit.rocks(NAME, [i for i in range(len(kit.PARTS)) if i not in fallen]):
        if p not in G and p not in KEEP:
            G[p] = SMOOTH
            log['fallen stones'] += 1
    kit.trim((SMOOTH,))
    for p in parts(r'ruinRockRubble0\d|ruinBlockPile03|ruinStairsRockRub02', lambda p: p['wide'] > 2.4):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        low = next((y for y in span(p['feet'] - 3, p['feet'] + 3)[::-1] if (x, y, z) not in G and G.get((x, y - 1, z)) in FULL), None)
        here = box(*((int(np.floor(p['lo'][k])), int(np.floor(p['hi'][k]))) for k in range(3)))
        if low is None or sum(G.get(q) == SMOOTH and q[1] >= low for q in here) > 5:
            continue                                             # what is too small for whole cells, on the ground that is there
        p['feet'] = low
        kit.heap(p)


def oak():
    """the great tree: SR2's own trunk with its roots and boughs, in the bark of the mod's aurora pine, under the crown"""
    wood = next(i for i, p in enumerate(kit.PARTS) if p['mesh'] == 'labyTree01a_LOD00')
    cells = {(x, y, z) for x, z, y0, y1, _, i in np.load(f'{kit.HERE}/{NAME}_rocks.npz')['spans'].tolist() if i == wood for y in range(y0, y1) if y >= FEET}
    for y in span(FEET, 166):                                    # nowhere thinner than three blocks
        row = [(x, z) for x, h, z in cells if h == y and far(x, z, (-341, -371.5)) < 3]
        mid = tuple(np.mean(row, 0) + .5)
        cells |= {(x, y, z) for x, z in disc(mid, 1.7 if y > 160 else 2.2)}
    for x, y, z in sorted(cells):                                # no bough hangs on by an edge only
        if y > FEET and not any(add((x, y, z), d) in cells for d in kit.SIX):
            near = [(x + a, y + h, z + b) for h in (-1, 0) for a in (-1, 0, 1) for b in (-1, 0, 1) if (x + a, y + h, z + b) in cells and (a or b)]
            if near:
                cells.add((near[0][0], y, near[0][2]))
    for p in cells:
        if p not in kit.NEAR:
            G[p] = 'mcslime:aurora_pine_log[axis=y]'
    crown = max(parts('labyTree01_leaves.*'), key=lambda p: p['size'][0])
    kit.crown_of((crown['mid'][0], crown['mid'][2]), crown['size'][0] / 2 - .6, 167, 180, (PURPLE, VIOLET), waves=.12)


def hang():
    """the lamps on chains in the great tree"""
    for p in parts('labyLampHanging01.*'):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        low = max(FEET + 2, int(round(p['lo'][1])))
        top = next((y for y in range(low + 2, low + 16) if (x, y, z) in G), None)
        if not top or G[x, top, z] not in (PURPLE, VIOLET):
            log['no bough for a lamp'] += 1
            continue
        for h in (0, 1):
            G[x, low + h, z] = f'{L}hanging_lamp[part={h},rotation=0]'
        for i, y in enumerate(range(top - 1, low + 1, -1)):
            G[x, y, z] = f"{L}lamp_chain[piece={'cap' if i == 0 else 'rod' if i % 2 else 'joint'}]"
        log['lamps in the tree'] += 1


def plants():
    oak()
    hang()
    kit.staffs()
    for p in parts('rockFields0[1-9]', lambda p: p['wide'] > 1.4):
        kit.boulder('boulder_tall' if p['size'][1] > 2.6 else 'boulder', (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))))
    for p in parts('rockFieldsGrp0[1-4]'):
        kit.boulder('boulder_group' if p['wide'] > 2 else 'pebbles', (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))))
    kit.vines(lambda p: p['size'][1] > 1 and p['mid'][1] < 170)


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < (.14 if far(x, z, FLOOR) > 12.8 or y >= FEET else .06) and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


def build():
    random.seed(15)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_bells', lambda x, y, z: x < -286)
    for p in kit.NEAR:
        del G[p]
    leave = [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(('labyBlock_Arch', 'moundSand', 'labyTree', *RUBBLE))]
    G.update({p: v for p, v in kit.rocks(NAME, leave).items() if far(p[0], p[2], BELLS) > 20.5})
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    masses()
    steps()
    kit.hollow()
    KEEP.update(box((-312, -308), (PIPE, PIPE + 5), (-360, -350)))
    pipes()
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the buildings beside this one'] += 1
        del G[p]
    G.update(kit.NEAR)
    floors()
    mound()
    stones()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    seen, lost = kit.reach((-310, PIPE, -355), lambda x, z: x < -304)
    log["from the bells' house: places"] = len(seen)
    for what, (x, y, z) in {'the small floor': (-324, FEET, -366), 'the great floor': (-333, FEET, -374), 'its south-west': (-349, FEET, -368), 'the top of the steps': (-350, 161, -382),
                            'the hill': (-357, 164, -391), 'its north-western end': (-364, 165, -397)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
        log[f"one can walk from the bells' house to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY to {what}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_C/cellGardenWing_WindFarm_Transition',
        'build_note': f'scripts/sr2/dream_windfarm_front_70.py。大水管頂腳高 {PIPE}，兩個圓台 {FEET}，台階頂 161，山坡 161 到 166。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。這一棟沒有機關，mechs 是空的。先放鐘之夢（第 9 棟），再放這一棟。',
        'joints': {'東南': f'鐘之夢西北圓樓的西出口（x -312..-308，腳高 {PIPE}）直接走上大水管的頂，往北、往西走到小圓台。', '西北': '山坡頂端（約 (-364,165,-399)）往風車田（第 17 棟）。', '北': '往風車田岔路（第 16 棟），往下跳。'},
        'mechs': [],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '雞窩': node('/nestChicken'), '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner')},
        'decor': {'先用代替品的': '大水管的彎頭和三通用圓的銅接頭；水從下面那根水管流出來，往下掉到 y 119 就停（SR2 也是流進雲裡）'}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
