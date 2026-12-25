"""Dreamland 4, the main court (SR2 zoneLabyrinthDreamland/cellSkyBridges_MainCourtyard) at 70%: a round floor that goes down in two steps,
the ring one walks on 12 above it on its pillars, the broken drum in the middle with the tree in it, the tall pillar, and the hills up to it.

Everything is round about MIDDLE, so it is laid in circles with SR2's radii; the edges of the broken drum come from LOWER and UPPER, SR2's
own heights every 15 degrees (0 east, 90 south).

Run from the root of the repo, after dream_entry_court_70.py: python -I scripts/sr2/dream_main_court_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, LILAC, ROCK, PURPLE, VIOLET, COBALT, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_main_court'
MIDDLE = (-137.5, -143.5)
LOW, RING = 121, 135                                             # feet in the middle and on the ring; the two steps between are 122 and 123
IN, OUT = 28, 37.7                                               # the ring
STEPS = (20.2, 28.2)
#         where the broken drum's wall ends: its lower part goes up to LOWER, the upper one begins at UPPER, every 15 degrees from the east
LOWER = (133, 134, 133, 130, 121, 121, 128, 130, 131, 131, 131, 129, 129, 128, 122, 121, 125, 130, 130, 131, 131, 130, 129, 129)
UPPER = (138, 134, 134, 133, 132, 132, 133, 134, 135, 139, 134, 130, 130, 130, 131, 134, 134, 133, 132, 132, 133, 134, 139, 140)
WALL, TOP = (10, 13.3), 147
PILLAR = (-132, -161)
#            from, to: SR2's stone rails, by bearing
INNER_RAILS = ((194, 207), (214, 228), (238, 252), (258, 272), (280, 293), (340, 352), (11, 91))
OUTER_RAILS = ((187, 292), (24, 46), (60, 92))
#            from, to, top row: what is left of the wall round the ring
WALLS = ((33, 40, 138), (40, 47, 136), (54, 62, 136), (62, 68, 137), (68, 81, 138), (87, 97, 137), (97, 111, 142), (111, 124, 144))
GARLANDS = ((215, 141), (265, 141), (300, 142), (135, 140), (85, 141))


def band(r0, r1, a0=0, a1=360):
    return [c for c in disc(MIDDLE, r1) if far(*c, MIDDLE) > r0 and (a0 <= bearing(*c, MIDDLE) < a1 if a0 < a1 else bearing(*c, MIDDLE) >= a0 or bearing(*c, MIDDLE) < a1)]


def rim(cells, y, state=COPPER):
    """the outermost cells of a round body, rounded at the corners"""
    cells = set(cells)
    held = {c: G[c[0], y, c[1]] for c in cells if (c[0], y, c[1]) in G}
    kit.rounded(cells, y, state, state + '_round_corner' if state == COPPER else L + 'sky_round_corner')
    for c in cells:
        if all((c[0] + a, c[1] + b) in cells for a, b in FLAT):
            if c in held:
                G[c[0], y, c[1]] = held[c]
            else:
                del G[c[0], y, c[1]]


def low_floor():
    lay(band(-1, 22.6), span(107, LOW - 1), COURSING)
    lay(band(-1, OUT - .2), span(117, LOW - 1), COURSING)
    lay(band(-1, STEPS[0] + 1), (LOW - 1,), SMOOTH)
    lay(band(STEPS[0], OUT - .2), (LOW,), SMOOTH)
    lay(band(STEPS[1], OUT - .2), (LOW + 1,), SMOOTH)
    for r, y in zip(STEPS, (LOW, LOW + 1)):                                              # the copper rim of a step is half a block: one walks up
        cells = {c for c in band(r - 1.6, r) if (c[0], y, c[1]) not in G}
        lay(cells, (y,), COPPER + '_slab[type=bottom]')
    rim(band(-1, OUT - .2), LOW)
    rim(band(-1, OUT - .2), 117, SMOOTH)


def ring():
    lay(band(IN, OUT), span(128, 133), COURSING)
    lay(band(IN, OUT), (134,), SMOOTH)
    for y in (128, 132):
        rim(band(IN, OUT), y)
    for p in parts('labyrinthPillar02'):
        c = (int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2])))
        for y in span(LOW + 2, 127):
            kit.rounded(disc((c[0] + .5, c[1] + .5), 1.5), y, SMOOTH, L + 'sky_round_corner')
        log['pillars under the ring'] += 1


def rails():
    slab = SMOOTH + '_slab[type=bottom]'
    for r0, r1, rows in ((IN, IN + 1.25, INNER_RAILS), (OUT - 1.25, OUT, OUTER_RAILS)):
        for a0, a1 in rows:
            for x, z in band(r0, r1, a0, a1):
                if G.get((x, RING - 1, z)) in FULL and (x, RING, z) not in G:
                    G[x, RING, z] = SMOOTH
                    G[x, RING + 1, z] = slab
    for a0, a1, top in WALLS:
        lay(band(OUT - 2, OUT, a0, a1), span(RING - 1, top), COURSING)
    for p in parts('ruinBlock0[36]', lambda p: p['mid'][1] > RING and p['wide'] > 1.8):
        if IN < far(p['mid'][0] - .5, p['mid'][2] - .5, MIDDLE) < OUT + 1:
            kit.cube(p)


def drum():
    """labyBuildingCylinder_Broken, twice: what is left of a round tower, broken off below and hanging above"""
    at = lambda table, a: float(np.interp(a, [15 * i + 7.5 for i in range(-1, 25)], [table[i % 24] for i in range(-1, 25)]))
    for x, z in band(*WALL):
        a = bearing(x, z, MIDDLE)
        lo, hi = at(LOWER, a) + .5 * np.sin(np.radians(a * 7)), at(UPPER, a) + .5 * np.sin(np.radians(a * 9))
        lay([(x, z)], span(LOW - 1, int(round(lo)) - 1), COURSING)
        lay([(x, z)], span(int(round(hi)), TOP), COURSING)


def pillar():
    """labyrinthPillar01 from far below: copper rings, a copper head"""
    c = (PILLAR[0] + .5, PILLAR[1] + .5)
    for y in span(72, 154):
        kit.rounded(disc(c, 2.1), y, SMOOTH, L + 'sky_round_corner')
    for y in (LOW, 138):
        kit.rounded(disc(c, 2.9), y, COPPER, COPPER + '_round_corner')
    for y, r in ((155, 2.9), (156, 2.9), (157, 3.6), (158, 2.9), (159, 4.4), (160, 4.4), (161, 4.4)):
        kit.rounded(disc(c, r), y, COPPER, COPPER + '_round_corner')


def garlands():
    """thick strands of leaves from the drum to the ring, each hanging through"""
    for a, y0 in GARLANDS:
        t = np.radians(a)
        end = lambda r: np.array((MIDDLE[0] + r * np.cos(t), MIDDLE[1] + r * np.sin(t)))
        p, q = end(WALL[1] + .4), end(IN + .5)
        line = []
        for s in np.linspace(0, 1, 160):
            x, z = p + s * (q - p)
            y = y0 + (RING + 1.5 - y0) * s - 5 * s * (1 - s) * 1.6
            c = tuple(np.floor((x, y, z)).astype(int).tolist())
            if line and c != line[-1] and sum(abs(i - k) for i, k in zip(c, line[-1])) > 1:      # side by side, so that it hangs together
                line.append((c[0], line[-1][1], line[-1][2]) if c[0] != line[-1][0] else (c[0], line[-1][1], c[2]))
            if not line or c != line[-1]:
                line.append(c)
        for i, c in enumerate(line):
            if c not in G:
                G[c] = PURPLE if i % 5 < 3 else VIOLET
        for i, c in enumerate(line):
            if i % 3 == 1:
                kit.wisteria(c[0], c[1] - 1, c[2], random.randint(1, 3))
        log['garlands'] += 1


def fittings():
    for p in parts('labyLamp03'):
        x, z = p['mid'][0], p['mid'][2]
        if far(x - .5, z - .5, MIDDLE) < WALL[1] - .4 or p['size'][1] < 3:
            continue
        t = np.degrees(np.arctan2(z - MIDDLE[1], x - MIDDLE[0])) % 360
        at = (int(np.floor(MIDDLE[0] + 14.3 * np.cos(np.radians(t)))), LOW, int(np.floor(MIDDLE[1] + 14.3 * np.sin(np.radians(t)))))
        if any(add(at, (0, h, 0)) in G for h in range(4)):
            log['no room for a standing lamp'] += 1
            continue
        for h in range(4):
            G[add(at, (0, h, 0))] = f'{L}arch_lamp[part={h},rotation={int(round(12 + t / 22.5)) % 16}]'
        log['standing lamps'] += 1
    for p in parts('labyLamp02'):
        at, d = kit.against(*(int(np.floor(v)) for v in p['mid']), near=1)
        if at and not any(G.get(add(at, q)) for q in ((0, 1, 0),)):
            G[at] = f'{L}capsule_lamp[facing={kit.SIDE[-d[0], -d[1]]}]'
            log['lamps on walls'] += 1


def plants():
    p = parts('ruinSlimeStatue06')[0]
    at = spot((-136, LOW, -139), r=2)
    G[at] = f"mcslime:ruin_slime_statue_smiling[pose=floor,rotation={int(round(np.degrees(np.arctan2(-p['look'][0], p['look'][2])) / 22.5)) % 16}]{{id:mcslime:ruin_slime_statue,Scale:3.0,Tilt:0}}"
    KEEP.update(box((at[0] - 1, at[0] + 1), (at[1], at[1] + 3), (at[2] - 1, at[2] + 1)))
    kit.tree('ss_umbrella_tree/umbrella_1', spot((-138, LOW, -145), r=2), (-137.3, -144.3), 5.4, 127, 135, (PURPLE, VIOLET))
    for p in parts('FieldsTree0[123]'):
        kit.cypress((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), int(p['size'][1]), p['wide'], COBALT)
    for p in parts('fieldsBush0[12]'):
        kit.bush((round(p['mid'][0]), p['feet'], round(p['mid'][2])), p['wide'], COBALT)
    for p in parts('rockFields(Grp)?0[4-9]'):
        kit.boulder('boulder_group' if 'Grp' in p['mesh'] else 'boulder' if p['size'][1] < 3 else 'boulder_tall', (round(p['mid'][0]), p['feet'], round(p['mid'][2])))
    kit.vines(lambda p: 'Thin04' not in p['mesh'] and p['size'][1] < 12)


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .12 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


def build():
    random.seed(10)
    kit.measured(NAME)
    kit.beside('dream_entry_court', lambda x, y, z: x <= -86)
    G.update({p: v for p, v in kit.rocks(NAME).items() if p not in G})
    hills = {p: v for p, v in G.items() if p[1] >= LOW and p not in kit.NEAR}            # the hills stand on the floors, and cover the ring where SR2's do
    low_floor()
    ring()
    drum()
    G.update({p: v for p, v in hills.items() if G.get(p) != COPPER})
    pillar()
    rails()
    kit.hollow()
    G.update(kit.NEAR)
    kit.trim((ROCK, LILAC, SMOOTH))
    kit.tidy_grass()
    kit.no_pits()
    garlands()
    fittings()
    plants()
    kit.no_pits()
    fields()


def check():
    kit.stands()
    assert not kit.check_pits.pits(G), kit.check_pits.pits(G)
    seen, lost = kit.reach((-97, RING, -137))
    for what, (x, y, z) in {'the ring in the south': (-135, RING, -111), 'the ring in the west': (-170, RING, -143), 'the hill': (-150, 139, -114), 'the low floor': (-155, 122, -143), 'the tree': (-134, LOW, -140)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 2]
        log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    log['places one can walk to'], log['with no way back'] = len(seen), len(lost)
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellSkyBridges_MainCourtyard',
        'build_note': 'scripts/sr2/dream_main_court_70.py。全部照 SR2 的半徑畫圓（中心 (-137.5, -143.5)）；中間破塔的缺口照 SR2 每 15 度量一次的高度。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放 dream_entry_court，再放這一棟。這一棟沒有機關。',
        'joints': {'東': f'入口庭院的拱門出來就是環形步道，腳高 {RING}。', '西南': '山坡走上去腳高約 142，接小塔 A（第 5 棟）。'},
        'mechs': [],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '進度屏障 PrismaBarrier': node('PrismaBarrier')},
        'decor': {'石雕史萊姆': '微笑 ×1，樹下，不吃 plort（SR2 是 06 號，先用微笑的）', '沒有放': '地上的圓形花壇圖案、牆上的半圓花盆'}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
