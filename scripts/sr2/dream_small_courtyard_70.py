"""Dreamland 11, the small courtyard (SR2 zoneLabyrinthDreamland/cellSkyBridges_SmallCourtyard, with cellTinyPlatform) at 70%: an island of rock with a lower and an upper lawn.
In the west a slim round tower with an open room under its head; in the north half a rotunda, two wide openings under a round wall, and a second round wall that
floats over it, tied to the central tower by garlands; on the lawns three round tables of stone in copper rims.

Feet: lower lawn 129 and 130, upper lawn 134 to 136, tables 136, 140, 146, the rotunda's walls 151 and 172, the tower's open room 174.
From the central tower's garden (176) one flies on the level to the floating wall (172), and from there to the tower's room. What the game puts there is in
dream_small_courtyard_mechs.json.

The rocks are SR2's own (dream_small_courtyard_rocks.npz: dream_measure.py ... dream_small_courtyard "rockFields07"; dream_tiny_platform_rocks.npz: without a pattern).
Run from the root of the repo, after dream_central_tower_70.py: python -I scripts/sr2/dream_small_courtyard_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, PURPLE, VIOLET, COBALT, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_small_courtyard'
CORNER, BAND = L + 'sky_round_corner', COPPER + '_round_corner'
T = (-146.5, -197.5)                                             # the tower
R = (-121, -218)                                                 # the rotunda
POSTS = ((-148, -193), (-142, -196), (-145, -202), (-151, -199))
DECK, OPENINGS, ROUND = 174, ((131, 5.4), (56, 6.3)), 4.8        # the rotunda's openings: which way (90 south), half as wide
TABLES = {'eastern': ((-95, -168), 134, 140), 'middle': ((-105, -180), 136, 146), 'low': ((-110, -164), 135, 136)}


def square(x, z):
    """how far from the tower's middle, across the sides of its square slabs: SR2's stand 30 degrees askew, these one across for two along, so their sides step evenly"""
    a, b = x + .5 - T[0], z + .5 - T[1]
    return max(abs(a + 2 * b), abs(b - 2 * a)) / 5 ** .5


def tower():
    shaft = disc(T, 5.9)
    for y in span(104, DECK - 1):
        stone = COPPER if y in (138, 163) else SMOOTH if y in (129, 130, 131, 132, 135, 136, 137, 143, 144, 145, 146, 147, 148, 149, 150) or y > 163 else COURSING
        kit.rounded(shaft, y, stone, BAND if stone == COPPER else CORNER)
    for y in span(167, 169):                                      # the head widens to the slab
        lay([c for c in disc(T, 11) if square(*c) < 7.4 and far(*c, T) < 6.6 + (y - 167) * 1.1], (y,), SMOOTH)
    slab = [c for c in disc(T, 12) if square(*c) < 7.4]
    for y in span(170, DECK - 1):
        kit.rounded(slab, y, SMOOTH if y in (170, DECK - 1) else COURSING, CORNER)
    block = [c for c in disc(T, 10) if square(*c) < 6]
    for y in span(182, 185):
        kit.rounded(block, y, SMOOTH if y in (182, 185) else COURSING, CORNER)
    head = disc(T, 7)
    for y in span(186, 201):
        stone = COPPER if y in (186, 201) else COURSING if 190 < y < 197 else SMOOTH
        kit.rounded(head, y, stone, BAND if stone == COPPER else CORNER)
    kit.dome(T, 7.5, 202, 6.7)


def open_room():
    """four round pillars, and between their heads low arches"""
    for i, c in enumerate(POSTS):
        kit.post(c, DECK, 181)
        d = POSTS[(i + 1) % 4]
        for t in np.linspace(0, 1, 60):
            x, z = c[0] + t * (d[0] - c[0]), c[1] + t * (d[1] - c[1])
            for a, b in ((-.45, -.45), (.45, -.45), (-.45, .45), (.45, .45)):
                q = (int(np.floor(x + a)), int(np.floor(z + b)))
                for y in (181, 180) if min(np.hypot(x - c[0], z - c[1]), np.hypot(x - d[0], z - d[1])) < 2 else (181,):
                    G.setdefault((q[0], y, q[1]), SMOOTH)


def wall(r0, r1, y, state, half=False, where=lambda x, z: True):
    """one course of a round wall, its outer corners round"""
    inner = set(disc(R, r0))
    cells = [c for c in disc(R, r1) if not half or c[1] >= R[1]]
    held = {c: G.get((c[0], y, c[1])) for c in cells if c in inner or not where(*c)}
    kit.rounded(cells, y, state, CORNER)
    for (x, z), v in held.items():
        G.pop((x, y, z))
        if v:
            G[x, y, z] = v


def rotunda():
    lay([(x, z) for x, z in disc(R, 13.4) if z >= R[1] and far(x, z, R) > 9], (127, 128, 129), SMOOTH)        # its footing, level with the lawn: no round corners in the ground
    for y in (130, 131):
        wall(9, 12.5, y, SMOOTH, True)

    def solid(x, z, y):
        t = bearing(x, z, R)
        if not 12 < t < 172:
            return False
        for mid, half in OPENINGS:
            s, foot, head = abs(np.radians(t - mid)) * 11.2, y - 131.5, 141.2 - y        # rounded at all four corners
            if s < half and foot > 0 and head > 0:
                a = s - half + ROUND
                if not (a > 0 and np.hypot(a, max(0, int(ROUND - head), int(ROUND - 1 - foot))) > ROUND):
                    return False
        return True
    for y in span(132, 141):
        wall(9.8, 12.5, y, SMOOTH, True, lambda x, z: solid(x, z, y))
    for y in (142, 143):
        wall(9.8, 12.5, y, SMOOTH, True)
    for y in span(144, 150):
        wall(9.4, 12.5, y, COURSING if 144 < y < 150 else SMOOTH)
    for y in span(165, 171):
        wall(9.4, 12.5, y, COURSING if 165 < y < 171 else SMOOTH)


def tables():
    strands = []
    for name, (c, ground, deck) in TABLES.items():
        mid = (c[0] - .5, c[1] - .5)
        if deck - ground > 2:
            head = ground + (2 if name == 'eastern' else 4)       # the round foot, a copper band under its top
            for y in span(ground - 2, head - 1):
                kit.rounded(disc(c, 2.6), y, COPPER if y == head - 2 else SMOOTH, BAND if y == head - 2 else CORNER)
            for y in span(head, deck - 2):
                kit.rounded(disc(c, 1), y, SMOOTH, CORNER)
        held = {p: G[p] for p in box((c[0] - 5, c[0] + 5), (deck - 2, deck - 1), (c[1] - 5, c[1] + 5)) if p in kit.NEAR}
        kit.platform(mid, 4.2, deck, SMOOTH)
        G.update(held)                                            # the low one lies on the main court's ring
        KEEP.update((x, y, z) for x, z in disc(c, 4.2) for y in (deck, deck + 1))
        KEEP.update((x, y, z) for x, z in disc(c, 6.5) for y in span(deck - 3, deck + 1))        # its vines: only thin strands from the rim
        for x, z in disc(c, 4.2) if deck - ground > 2 else ():
            if (x, deck - 2, z) not in G and np.sin(bearing(x, z, c) / 57 * 2 + deck) > -.2 and (x + z) % 2:
                strands.append((x, deck - 2, z, random.choice((1, 2, 2, 3))))
    for x, y, z, long in strands:
        KEEP.difference_update((x, h, z) for h in span(y - 3, y))
        kit.wisteria(x, y, z, long)


def curbs():
    """ruinPlanter01, sunk into the lawns: arcs of stone level with the grass, only where a good piece of the ring shows"""
    for p in parts('ruinPlanter01_empty', lambda p: 128 < p['hi'][1] < 137 and p['size'][1] < 2.2 and p['wide'] > 6):
        mid, r, top = (round(p['mid'][0]), round(p['mid'][2])), p['wide'] / 2, p['hi'][1]
        inner, arc = set(disc(mid, r - 1)), []
        for x, z in disc(mid, r):
            y = next((y for y in (round(top) - 1, round(top) - 2, round(top)) if G.get((x, y, z)) in (LILAC, ROCK) and (x, y + 1, z) not in G), None)
            if y is not None and (x, z) not in inner and abs(y + 1 - top) < 1.2:
                arc.append((x, y, z))
        while arc:                                               # its pieces, one by one
            piece, todo = [], [arc.pop()]
            while todo:
                q = todo.pop()
                piece.append(q)
                near = [k for k in arc if max(abs(k[0] - q[0]), abs(k[2] - q[2])) <= 1 and k[1] == q[1]]
                todo += near
                arc = [k for k in arc if k not in near]
            if len(piece) >= 9:
                lay([(x, z) for x, _, z in piece], (piece[0][1],), SMOOTH)
                log['arcs of stone in the lawns'] += 1


def fittings():
    for p in parts('ruinBlockRailing01'):
        kit.low_wall(p)
    for p in {round(q['mid'][0] / 3): q for q in parts('labyLamp02')}.values():
        at = spot((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), r=3)
        if at:
            for h in (0, 1):
                G[add(at, (0, h, 0))] = f'{L}staff_lamp[part={h},rotation={(at[0] * 5 + at[2] * 3) % 16}]'
            log['standing lamps'] += 1


def plants():
    for p in sorted(parts('FieldsTree0[123]'), key=lambda p: -p['size'][1]):
        at = spot((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), r=2)
        if at:
            kit.cypress(at, int(p['size'][1]), p['wide'], COBALT, sharp=p['size'][1] > 12)
        else:
            log['no place for a cypress'] += 1
    for p in parts('fieldsBush0[12]'):
        kit.bush((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), p['wide'], COBALT)
    for p in parts('rockFieldsGrp0[2-4]_0'):
        kit.boulder('boulder_group' if p['wide'] > 3 else 'pebbles', (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))))
    head = [p['path'] for p in parts(r'decoFieldsVines.*', lambda p: p['mid'][1] > 172 and far(p['mid'][0] - .5, p['mid'][2] - .5, T) < 12)]
    kit.vines(lambda p: p['size'][1] < 12 and p['path'] not in head[::2])          # round the open room every other one: its pillars stay in sight
    for n, p in kit.pieces():                                    # leaves that hang on nothing
        if n <= 12 and p not in kit.NEAR and G[p] in (PURPLE, VIOLET, COBALT):
            todo = [p]
            while todo:
                q = todo.pop()
                if G.get(q) in (PURPLE, VIOLET, COBALT) and q not in kit.NEAR:
                    del G[q]
                    log['loose leaves'] += 1
                    h = add(q, (0, -1, 0))
                    while 'wisteria' in G.get(h, '') and h not in kit.NEAR:
                        del G[h]
                        h = add(h, (0, -1, 0))
                    todo += [add(q, d) for d in kit.SIX]


def ties():
    """the central tower's garlands go on to the wall they were waiting for"""
    leaves = np.array([p for p, v in kit.NEAR.items() if v in (PURPLE, VIOLET)])
    solid = np.array([p for p, v in G.items() if v in FULL and p not in kit.NEAR and p[1] > 150])
    for end in ((-113.4, 168.6, -205.7), (-142, 166, -189.5)):
        a = leaves[np.argmin(((leaves + .5 - end) ** 2).sum(1))]
        b = solid[np.argmin(((solid - a) ** 2).sum(1))]
        at = a.tolist()
        while at != b.tolist():
            i = max(range(3), key=lambda i: abs(b[i] - at[i]))
            at[i] += int(np.sign(b[i] - at[i]))
            if tuple(at) not in G:
                G[tuple(at)] = PURPLE
                log['leaves between a garland and its wall'] += 1


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .13 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(21)
    kit.EVERY[0] = True
    kit.measured(NAME)
    for name in ('dream_main_court', 'dream_central_tower'):
        kit.beside(name, lambda x, y, z: -176 < x < -84 and z < -148)
    for p in kit.NEAR:
        del G[p]
    G.update(kit.rocks(NAME, leave=[i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith('labyBlock_Arch_A_02_cut') and p['lo'][1] > 138]))
    G.update({p: v for p, v in kit.rocks('dream_tiny_platform').items() if p not in G})
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the buildings beside this one'] += 1
        del G[p]
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    tower()
    rotunda()
    kit.hollow()
    assert not [p for p in G if kit.NEAR.get(p) in FULL], 'in a building beside this one'
    G.update(kit.NEAR)
    curbs()
    tables()
    open_room()
    fittings()
    kit.no_pits(shut=False)
    ties()
    plants()
    fields()


def fly(start, goal, climb=12, reach=34):
    """how many steps through the air from one floor to the other for a body of 1 x 2, never more than `climb` over where it starts (None: no way)"""
    clear = lambda p: all(q not in G or any(w in G[q] for w in kit.THROUGH) for q in (p, add(p, (0, 1, 0))))
    seen, now, steps = {start}, [start], 0
    while now and steps < 90:
        steps += 1
        now = [q for q in {add(p, d) for p in now for d in kit.SIX} - seen if q[1] <= start[1] + climb and max(abs(a - b) for a, b in zip(q, start)) <= reach and clear(q)]
        seen.update(now)
        if any(abs(q[0] - goal[0]) < 2 and abs(q[2] - goal[2]) < 2 and 0 <= q[1] - goal[1] < 2 for q in now):
            return steps
    return None


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1])][:8])
    for name, start, goals in (('from the lower lawn', (-130, 129, -203), {'the rotunda': (-114, 130, -204), 'the tower': (-139, 129, -199), 'the upper lawn': (-108, 136, -189), 'the western end': (-140, 129, -217)}),
                               ('from the upper lawn', (-108, 136, -189), {'the low table': (-110, 136, -164), 'the southern lawn': (-114, 135, -160), "the main court's ring": (-121, 135, -171)}),
                               ('in the open room', (-147, DECK, -198), {'the edge': (-140, DECK, -199)})):
        seen, lost = kit.reach(start)
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
            log[f"{name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY {name} to {what}'] += 1
    for a, b, start, goal in (('the lower lawn', 'the upper lawn', (-116, 130, -200), (-108, 136, -189)), ('the upper lawn', 'the eastern table', (-100, 134, -172), (-95, 140, -168)), ('the upper lawn', 'the middle table', (-112, 136, -188), (-105, 146, -180)),
                              ('the middle table', "the rotunda's wall", (-107, 146, -183), (-119, 151, -207)), ("the central tower's garden", 'the floating wall', (-134, 176, -174), (-123, 172, -207)),
                              ('the floating wall', "the tower's open room", (-130, 172, -212), (-141, DECK, -200)), ("the main court's ring", 'the lower lawn', (-140, 135, -176), (-134, 129, -200)), ('the lower lawn', 'the tiny island', (-140, 129, -217), (-165, 128, -225))):
        log[f'flight from {a} to {b}: {fly(start, goal)} blocks'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellSkyBridges_SmallCourtyard、cellTinyPlatform',
        'build_note': 'scripts/sr2/dream_small_courtyard_70.py。低草地 129、130，高草地 134 到 136，三個圓桌 136、140、146，圓亭牆頂 151，浮著的圓環 172，細高塔的柱廳 174。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。這一棟沒有機關，mechs 是空的。先放主庭院和中央塔，再放這一棟。',
        'joints': {'南': '高草地（134、135）直接走上主庭院的外圈（腳高 135）。主庭院東北角下層走廊那一段本來就被岩石堵住，和 SR2 一樣。',
                   '西南': '從中央塔的花園（176）平飛到浮著的圓環（172），再飛到細高塔的柱廳（174）；中央塔的長藤蔓搭在圓環和塔上。',
                   '西北': '小島 TinyPlatform（腳高 128）正對著花園翼入口（第 7 棟）地上圓洞的出口（x -190、z -231、腳高 127），兩邊都飛得到，是花園翼回到小庭院的中繼點。'},
        'mechs': [],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '雞窩 nestPlain01': node('/nestChicken01'), '野生紅蘿蔔 patchCarrot03': node('/Dirt'), 'Pogo 果樹 treePogo03': node('treePogo03_LOD0'),
                      '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner')},
        'decor': {'先用代替品的': '草地上零星的石板 decoRuinBlockPath 沒放（單顆的方塊太雜），只留埋在草地裡的石圈'}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
