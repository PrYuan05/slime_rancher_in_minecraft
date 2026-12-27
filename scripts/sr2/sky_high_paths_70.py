"""The Impossible Sky's two high paths (SR2 zoneLabyrinthHub_C) at 70%: curved bridges between the towers, each a piece of a ring.

  sky_upper_pathway   cellHub_Right_UpperPathway: from Tower D's eastern terrace to the grass on Tower A, feet at 132
  sky_gigi_path       cellHub_GigiProjector_Path: from Tower C's terrace to Tower D's western wall, feet at 127, with a round platform in the
                      north where Gigi's projector stands

In SR2 the upper pathway has fallen in the middle, seven blocks are missing. Here it goes on: our choice, after the user had
a pipe in the Dreamland joined that broke off in the air. For SR2's gap leave JOIN out of bridge().
Colours as on the right pathway, which has the same stone in SR2: teal grass, orange flowers, pale stone, a bronze band.

Run from the root of the repo: python -I scripts/sr2/sky_high_paths_70.py [name]
"""
import json
import os
import random
import re
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np

import check_building
import dream_kit as kit
from dream_kit import G, KEEP, NEAR, LOG_ as log, L, SMOOTH, COPPER, MOSS, FULL, FLAT, TEAL, add, span, disc, far, bearing, lay, parts

SLAB = SMOOTH + '_slab[type=bottom]'
ORANGE = L + 'amber_poppy'
# rings: (middle, inner and outer radius, bearings from and to); gates: (which way one walks through, middle, first row); corbels: (ring, bearing, which way
# along the ring the bridge goes on); the numbers are fitted to SR2's labyBlock_Arch_A_01
PATHS = {
    'sky_upper_pathway': dict(
        feet=132, deep=3, near=('tower_a', 'tower_d', 'main_bridge'), room=((52, 100), (118, 148), (12, 90)),
        rings=(((66.35, 45.92), 20.7, 27.8, 270, 363), ((67.45, 53.52), 21.7, 29.0, 3, 93)),
        gates=(('x', 74.5, 81),), corbels=((0, 274, 1), (1, 84, -1)),
        start=(64, 132, 23), goals={'the middle': (91, 132, 51), 'the gate': (81, 132, 74), "Tower A's grass": (73, 133, 74)}),
    'sky_gigi_path': dict(
        feet=127, deep=6, near=('tower_c', 'tower_d', 'main_bridge', 'lower_bridge'), room=((-12, 64), (108, 146), (-34, 24)),
        rings=(((28.2, 12.33), 22.5, 29.8, 178, 270), ((25.95, 12.41), 22.5, 29.8, 270, 362)),
        gates=(('z', 4, 2), ('z', 50, 2), ('x', -8, 11), ('x', -8, 41), ('z', 27, -17)), corbels=((0, 196, 1), (1, 344, -1)),
        start=(0, 128, 8), goals={'the platform': (22, 127, -21), "Tower D's wall": (50, 127, 9), 'the middle': (27, 127, -13)}),
}
JOIN = (46.5, 55.5), (90.6, 92.9), 3.55                          # the upper pathway's missing piece: z, its middle line's x at both ends, half its width
HUB, HUB_R, HUB_IN, KNOLL = (26.5, -20.1), 7.8, 6.2, (3.5, 2.4)  # the projector's platform: its edge, its grass, the low ring in the middle
PROJECTOR = (26, 127, -19)


def room(x, y, z):
    return all(a <= v <= b for v, (a, b) in zip((x, y, z), P['room']))


def bridge(x, z, inner=0):
    """a cell of the bridge, `inner` blocks away from its edges"""
    for mid, r0, r1, a, b in P['rings']:
        t = bearing(x, z, mid)
        if r0 + inner <= far(x, z, mid) <= r1 - inner and (a <= t <= b or a <= t + 360 <= b):
            return True
    (z0, z1), (x0, x1), half = JOIN
    return NAME == 'sky_upper_pathway' and z0 <= z + .5 <= z1 and abs(x + .5 - x0 - (z + .5 - z0) * (x1 - x0) / (z1 - z0)) <= half - inner


def decks():
    (x0, x1), _, (z0, z1) = P['room']
    top = FEET - 1
    taken = {(x, z) for x, y, z in NEAR if top - 1 <= y <= top + 2}                       # there a tower has its own floor or wall
    floor.update((x, z) for x in span(x0, x1) for z in span(z0, z1) if bridge(x, z) and (x, z) not in taken)
    if NAME == 'sky_gigi_path':
        hub.update(disc(HUB, HUB_R))
        floor.update(hub)
    for _ in range(2):                                           # no single blocks along a tower's wall
        floor.difference_update([c for c in floor if sum((c[0] + a, c[1] + b) in floor for a, b in FLAT) < 2])
    todo, whole = [min(floor, key=lambda c: far(*c, P['goals']['the middle'][::2]))], set()
    while todo:                                                  # nothing behind a tower's wall
        c = todo.pop()
        if c in floor and c not in whole:
            whole.add(c)
            todo += [(c[0] + a, c[1] + b) for a, b in FLAT]
    floor.intersection_update(whole)
    held = lambda c: c in floor or c in taken
    out = {c for c in floor if any(not held((c[0] + a, c[1] + b)) for a, b in FLAT)}
    edge.update(c for c in out if c not in hub or bridge(*c) and not any(bridge(c[0] + a, c[1] + b, 1) for a, b in FLAT))
    for y in span(FEET - P['deep'], top):
        level = {c for c in floor if (*c[:1], y, c[1]) not in NEAR and (c not in hub or bridge(*c) or y >= FEET - 3 or far(*c, HUB) <= HUB_R - .8)}
        beside_ = lambda x, z: (x, z) in level or (x, y, z) in NEAR
        for x, z in level:
            corner = [(a, b) for a in (1, -1) for b in (1, -1) if not beside_(x + a, z) and not beside_(x, z + b)]
            band = y == top and (x, z) in edge
            state = COPPER if band else SMOOTH
            G[x, y, z] = state if len(corner) != 1 else f"{COPPER if band else L + 'sky'}_round_corner[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[corner[0]]}]"
    for x, z in floor - edge:
        if (x, z) in hub and not bridge(x, z, .5) and far(x, z, HUB) > HUB_IN:
            edge.add((x, z))                                     # the platform's broad edge of stone
        elif G[x, top, z] == SMOOTH:
            G[x, top, z] = MOSS
    kit.carve(floor, span(FEET, FEET + 9))


def corbels():
    """labyBlock_CubeArchHalf01: half an arch under each end, against the tower"""
    R = 5
    for i, at, on in P['corbels']:
        mid, r0, r1, _, _ = P['rings'][i]
        for x, z in floor:
            if r0 + .8 <= far(x, z, mid) <= r1 - .8:
                along = np.radians(((bearing(x, z, mid) - at + 180) % 360 - 180) * on) * (r0 + r1) / 2
                for d in range(R):
                    if -8 < along <= R - np.sqrt(R * R - (R - d - .5) ** 2) + .6:
                        G.setdefault((x, FEET - P['deep'] - 1 - d, z), SMOOTH)


def steps():
    """where a tower's floor is a block higher half a step lies before it; and nothing of a tower's open water may run over the bridge"""
    for x, z in sorted(floor):
        for a, b in FLAT:
            q = x + a, z + b
            v = NEAR.get((q[0], FEET, q[1]), '')
            if 'water' in v:
                G[x, FEET, z] = SMOOTH
                log['walls against water'] += 1
            elif (v in FULL or v.endswith('_brick')) and (q[0], FEET + 1, q[1]) not in NEAR and (q[0], FEET + 2, q[1]) not in NEAR and (x, FEET, z) not in G and (x, z) not in stands:
                G[x, FEET, z] = SLAB
                log['half steps'] += 1


def gates():
    """ruinDoorFrame01 and 03: the round gate of the main bridge and of the lower bridge, the same size in SR2. They stand square to the grid here"""
    for way, mid, row in P['gates']:
        name, base = ('lower_bridge', (30, 100, 12)) if way == 'x' else ('main_bridge', (63, 111, 62))
        _, C, kind, palette, _ = check_building.load(f'{kit.BLD}/{name}.nbt')
        C = C + json.load(open(f'{kit.BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']
        to = (row, FEET, int(np.floor(mid))) if way == 'x' else (int(np.floor(mid)), FEET, row)
        for (x, y, z), k in zip(C.tolist(), kind.tolist()):
            if (30 <= x <= 31 and 100 <= y <= 107 and 7 <= z <= 16 if way == 'x' else 58 <= x <= 67 and 111 <= y <= 118 and 62 <= z <= 63) and re.search('bridge_arch|sky_smooth$', palette[k]):
                q = x - base[0] + to[0], y - base[1] + to[1], z - base[2] + to[2]
                assert q not in NEAR, ('the gate stands in a tower', q, NEAR[q])
                G[q] = palette[k]
                if q[1] == FEET:
                    lay([(q[0], q[2])], [h for h in span(FEET - 3, FEET - 1) if (q[0], h, q[2]) not in NEAR], SMOOTH)
                stands.add((q[0], q[2]))
        log['round gates'] += 1


def walls():
    """ruinBlockPile and ruinRail02: what is left of the low walls along the edges"""
    rim = [c for c in edge if c not in stands]
    near = lambda x, z: min(rim, key=lambda c: (c[0] + .5 - x) ** 2 + (c[1] + .5 - z) ** 2)
    low, high = set(), set()
    for p in parts('ruinBlockPile0[234]|ruinRail02'):
        a, b = p['look'][0], p['look'][2]
        (x0, _, z0), (x1, _, z1) = p['lo'], p['hi']
        way = max(((a, b), (-b, a)), key=lambda d: abs(d[0]) * (x1 - x0) + abs(d[1]) * (z1 - z0))
        for t in np.linspace(-1.8, 1.8, 24):
            x, z = p['mid'][0] + way[0] * t, p['mid'][2] + way[1] * t
            c = near(x, z)
            if np.hypot(c[0] + .5 - x, c[1] + .5 - z) < 2.2:
                low.add(c)
                if '04' in p['mesh'] and abs(t) < 1.3:
                    high.add(c)
    if NAME == 'sky_upper_pathway':                              # over the piece that SR2 has not: the walls go on, one gap each side
        low |= {c for c in rim if JOIN[0][0] - 1 <= c[1] <= JOIN[0][1] and c[1] % 9 > 1}
    beside_ = lambda c, s: [(c[0] + a, c[1] + b) for a in (-1, 0, 1) for b in (-1, 0, 1) if (a or b) and (c[0] + a, c[1] + b) in s]
    for _ in range(2):                                           # no gaps of one block, no single blocks
        low |= {c for c in rim if len(beside_(c, low)) >= 2 and sum((c[0] + a, c[1] + b) in low for a, b in FLAT) >= 2}
    low = {c for c in low if beside_(c, low)}
    for x, z in sorted(low):                                     # no blocks that touch only with a corner
        for a, b in ((1, 1), (1, -1)):
            two = [(x + a, z), (x, z + b)]
            if (x + a, z + b) in low and not low & set(two):
                low |= set([c for c in two if c in floor and c not in stands][:1])
    for c in low:
        if G.get((c[0], FEET, c[1])) in (None, SLAB):
            G[c[0], FEET, c[1]] = SMOOTH if len(beside_(c, low)) > 1 or beside_(c, stands) else SLAB
    for c in high & low:
        if G.get((c[0], FEET, c[1])) == SMOOTH and len(beside_(c, high)) > 1:
            G.setdefault((c[0], FEET + 1, c[1]), SLAB)
    log['blocks of low wall'] = len(low)


def planters():
    """ruinPlanter01_empty: a ring of stone level with the grass"""
    for p in parts('ruinPlanter01_empty'):
        mid = np.floor(p['mid'][0]) + .5, np.floor(p['mid'][2]) + .5
        for c in disc(mid, 2.5) if p['wide'] < 8 else ():
            if far(*c, mid) > 1.6 and c in floor and G[c[0], FEET - 1, c[1]] == MOSS:
                G[c[0], FEET - 1, c[1]] = SMOOTH
    if hub:
        for c in disc(HUB, KNOLL[0]):                            # ruinPlanter01 round the projector: a step of half a block
            if far(*c, HUB) > KNOLL[1]:
                G[c[0], FEET, c[1]] = SLAB
        KEEP.add(PROJECTOR)
        KEEP.add(add(PROJECTOR, (0, 1, 0)))


def things():
    for p in parts('labyLamp01'):
        x, _, z = p['mid']                                       # on the side where one walks
        found = [(np.hypot(a + .5 - x, b + .5 - z), (a, FEET, b), d) for a, b in floor for d in FLAT
                 if (a, FEET, b) not in G and (a, FEET, b) not in KEEP and G.get((a + d[0], FEET, b + d[1])) == SMOOTH]
        far_, at, d = min(found)
        if far_ < 4:
            G[at] = f'{L}capsule_lamp[facing={kit.SIDE[-d[0], -d[1]]}]'
            log['lamps on walls'] += 1
    kit.staffs()
    cell_ = lambda p: (int(np.floor(p['mid'][0])), FEET, int(np.floor(p['mid'][2])))
    for p in parts('mesh_labyPottery0[1-4]'):
        kit.pot('low' if '04' in p['mesh'] else 'round' if '03' in p['mesh'] or '02' in p['mesh'] else 'tall', cell_(p), 'pink' if int(p['mid'][0]) % 2 else 'blue')
    for p in parts(r'fieldsBush0\d'):
        x, _, z = cell_(p)                                       # in the grass, not on a wall
        free = [(np.hypot(a - x, b - z), a, b) for a, b in floor if all(kit.ground((a + i, FEET, b)) and G.get((a + i, FEET - 1, b)) == MOSS for i in (0, 1))]
        if free and min(free)[0] < 3:
            kit.bush((min(free)[1], FEET, min(free)[2]), min(2, p['wide']), TEAL)
    for p in parts('rockFieldsGrp0[1-4]'):
        kit.boulder('boulder_group' if p['wide'] > 1.9 else 'pebbles', cell_(p))


def plants():
    for p in parts(r'decoFieldsVines(0[1-7]B?|Thin0[1-6])_0'):
        thin = 'Thin' in p['mesh']
        kit.drape('ivy', int(np.floor(p['mid'][0])), min(FEET, int(round(p['hi'][1])) + 1), int(np.floor(p['mid'][2])), max(2, round(p['size'][1])), 1 if thin else 2)
    for p in parts('decoFieldsFlower|decoOvergrownFlower'):
        at = kit.spot((int(np.floor(p['mid'][0])), FEET, int(np.floor(p['mid'][2]))))
        if at:
            G[at] = ORANGE
    chance = random.Random(5)
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS and p not in NEAR and add(p, (0, 1, 0)) not in G and add(p, (0, 1, 0)) not in KEEP):
        n, v = np.sin(x * .7 + 1.2 * np.sin(z * .4)) + np.sin(z * .63), chance.random()
        if v < (.2 if n > .5 else .02):
            G[x, y + 1, z] = ORANGE
        elif v < .45:
            G[x, y + 1, z] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


def build():
    random.seed(41)
    kit.EVERY[0] = True
    kit.measured(NAME)
    for name in P['near']:
        kit.beside(name, room)
    decks()
    corbels()
    gates()
    steps()
    walls()
    planters()
    things()
    plants()


def check():
    hung = {p: v for p, v in NEAR.items() if any(w in v for w in (*kit.THROUGH, 'lamp', 'chain'))}            # of the others: what holds it may lie outside the room
    for p in hung:
        del G[p]
    kit.stands()
    G.update(hung)
    pits = [p for p in kit.check_pits.pits(G) if any((q[0], q[2]) in floor for q in p if isinstance(q, tuple))]
    print('pits', len(pits), pits[:6])
    seen, lost = kit.reach(P['start'])
    for what, (x, y, z) in P['goals'].items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1.5]
        log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:40] if p not in NEAR])
    odd = [p for p in kit.bumps() if p not in NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def node(mesh):
    return sorted({tuple(round(v, 1) for v in p['mid']) for p in parts(mesh)})


def lists():
    note = '結構座標 = mod − origin；錨點 y100、比例 0.7。沒有機關。'
    slimes = {'史萊姆生成點': node('nodeSlime')}
    if NAME == 'sky_upper_pathway':
        return {'sr2_cell': 'zoneLabyrinthHub_C/cellHub_Right_UpperPathway', 'note': note,
                'build_note': 'scripts/sr2/sky_high_paths_70.py。走法：塔 D 東邊的露台（腳高 132）→ 往東的弧形橋 → 圓門 → 塔 A 上的草地（腳高 133，前面有半格高的階）。',
                'joints': {'北（塔 D）': '從塔 D 東邊露台的銅邊接出來，兩邊腳高都是 132。', '南（塔 A）': '接到塔 A 草地的東邊，草地高一格，橋上放了半磚。',
                           '中間': f'SR2 在 z {JOIN[0][0]:.0f}..{JOIN[0][1]:.0f} 斷掉 7 格。這裡接起來，是比照夢境第 15 棟的水管（使用者不要它斷在空中）；這座橋使用者還沒說過要不要接。要留斷口，把腳本的 JOIN 拿掉。'},
                'mechs': [], 'not_built': slimes, 'decor': {'圓門': '和主橋、下層橋同一個。SR2 斜 33 度，這裡轉正。'}}
    return {'sr2_cell': 'zoneLabyrinthHub_C/cellHub_GigiProjector_Path', 'note': note,
            'build_note': 'scripts/sr2/sky_high_paths_70.py。走法：塔 C 東北的露台（腳高 128）→ 弧形橋（127）→ 北邊的圓台 → 弧形橋 → 塔 D 的西牆。',
            'joints': {'西（塔 C）': '接到塔 C 露台的東北邊，露台高一格，橋上放了半磚。', '東（塔 D）': '靠在塔 D 西邊的實心牆上，和塔 D 的銅邊一樣高。塔 D 那裡沒有門，沒有去開。'},
            'mechs': [], 'not_built': {'Gigi 的投影機 nodeProjector（還沒有方塊）': [list(PROJECTOR)], **slimes},
            'decor': {'圓門 ×5': '和主橋、下層橋同一個。圓台入口在 SR2 是兩個半邊的拱，中間沒接起來；這裡是完整的圓門。', '工具和貨櫃': 'SR2 投影機旁邊的農具沒有做。'}}


floor, edge, stands, hub = set(), set(), set(), set()

if __name__ == '__main__':
    if len(sys.argv) < 2:
        for n in PATHS:
            subprocess.run([sys.executable, '-X', 'utf8', '-I', os.path.abspath(__file__), n], check=True)
    else:
        NAME = sys.argv[1]
        P = PATHS[NAME]
        FEET = P['feet']
        build()
        check()
        print(dict(log))
        kit.out()
        kit.write(NAME, lists())
