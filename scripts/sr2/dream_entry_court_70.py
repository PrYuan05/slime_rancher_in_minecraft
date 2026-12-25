"""Dreamland 3, the entry court (SR2 zoneLabyrinthDreamland/cellEntryTransitionCourtyard) at 70%: the bent hall behind the gate with its two
flights of stairs, the round room and the vault one drops out of, the terrace with the fountain back up and the arch to the main court, and
the drums, the stone dome and the tower with the glass dome over it all.

The hall runs between two of SR2's own circles (middle HALL, 18 and 33.5 blocks out). At its south end it opens into a round lobby behind our
gate, which stands straight and 5 blocks west of SR2's (dream_gate_70.py); at its north end SR2's vault leaves at 45 degrees, ours goes north.
What the game puts there is in dream_entry_court_mechs.json.

Run from the root of the repo, after dream_gate_70.py: python -I scripts/sr2/dream_entry_court_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import dream_gate_70 as gate
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, PAVING, COPPER, LILAC, ROCK, GLASS, PURPLE, VIOLET, COBALT, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_entry_court'
LOW, MID, HIGH, ROOF, LAWN = 138, 142, 144, 151, 135             # feet in the hall, on its two upper floors; the row of the ceiling; feet outside
HALL, IN, OUT = (-91, -99), 18, 33.5
LOBBY, LOBBY_R = gate.FLOOR, 11
ROOM, ROOM_R = (-69.5, -114.5), 8.5
WEST, EAST = ((-79, -100.5), 8), ((-58, -101), 7.5)              # two round stages of the middle floor
VAULT, EDGE, MOUTH = -69.5, -121, -129                           # the vault's middle, where the upper floor ends, its last row
WELL = (-70, LAWN, -125)                                         # the fountain
ARCH = (-96, -137)                                               # the arch to the main court
DOOR = -98.5                                                     # the stone door in the east wall
BIG, TOP = (-62, -102), (-44, -100)                              # the drum over the hall; the tower


def inside(x, z):
    if z > -85:
        return False
    r = far(x, z, HALL)
    return IN < r < OUT and z >= -113 and x > HALL[0] or far(x, z, LOBBY) <= LOBBY_R or far(x, z, ROOM) <= ROOM_R


def feet(x, z):
    if far(x, z, ROOM) <= ROOM_R and z <= -109 or z <= -110:
        return HIGH
    return MID if z <= -100 or any(far(x, z, m) <= r for m, r in (WEST, EAST)) else LOW


# --- 1 bodies ---

def masses():
    """the drums, whole; nothing in front of the gate's back"""
    hall = {(x, z) for x in span(-105, -45) for z in span(-126, -85) if inside(x, z)}
    grid = np.ones((80, 80), bool)
    for x, z in hall:
        grid[x + 115, z + 135] = False
    away = ndimage.distance_transform_edt(grid)
    shell = [(i - 115, k - 135) for i, k in np.argwhere(away <= 4).tolist() if k - 135 <= -85]
    lay(shell, span(131, ROOF - 1), COURSING)
    lay(shell, (ROOF,), SMOOTH)
    back = lambda x, z: z <= -85
    fill = [(x, z) for x in span(-104, -75) for z in span(-113, -85) if far(x, z, HALL) <= IN]
    lay(fill, span(131, ROOF), COURSING)                                                 # between the hall and the drum in the west
    kit.drum((-69, -102), 16, 106, 131, where=back)
    kit.drum((-103, -99.5), 16.5, 93, 156, where=back)
    kit.drum(BIG, 19.6, ROOF + 1, 175, where=back)
    kit.drum((-78, -106.5), 14, ROOF + 1, 159, where=back)
    lay(disc((-78, -106.5), 15), (160, 161), SMOOTH)
    kit.dome((-78, -106.5), 14, 162, 8.6)
    lay([(x, z) for x in span(-104, -87) for z in span(-97, -85)], span(ROOF + 1, 157), COURSING)           # under the gate's stone block
    return hall


def tower():
    """the broken ring, the round tower with its bands and slim windows, the glass dome with copper ribs"""
    top = lambda x, z: 189 + 3.2 * np.sin(np.radians(bearing(x, z, TOP) * 2 + 40)) + 1.6 * np.sin(np.radians(bearing(x, z, TOP) * 5))
    for x, z in disc(TOP, 17.6):
        lay([(x, z)], span(174, int(top(x, z))), COURSING)
    kit.drum(TOP, 16, 176, 206, top=PAVING)
    for ys, r in (((191,), 17), ((203,), 17), ((206, 207), 17)):
        for y in ys:
            lay([c for c in disc(TOP, r) if far(*c, TOP) > 15.6], (y,), COPPER)
    kit.slits(TOP, 16, [(p['mid'][0], p['mid'][2]) for p in parts('labyrinthWindow01')], 198, frame=COPPER)
    kit.dome(TOP, 15.6, 208, 11, GLASS, shell=1, ribs=COPPER)


# --- 2 the hall ---

def hall_room(hall):
    for x, z in hall:
        kit.carve([(x, z)], span(LOW, ROOF - 1))
        y = feet(x, z)
        lay([(x, z)], span(LOW - 3, y - 1), SMOOTH)
    for f in (MID, HIGH):                                                                # the stages have a copper rim
        level = {c for c in hall if feet(*c) >= f}
        for x, z in level:
            if any((x + a, z + b) in hall and feet(x + a, z + b) < f for a, b in FLAT):
                G[x, f - 1, z] = COPPER
    for (x, y, z), v in list(G.items()):                                                 # plain walls, and in them the band under the ceiling
        if v == COURSING and LOW <= y < ROOF and (x, z) not in hall and any((x + a, z + b) in hall for a in (-1, 0, 1) for b in (-1, 0, 1)):
            G[x, y, z] = COPPER if y == ROOF - 1 or y == LOW and x < -72 and z > -98 else SMOOTH
    kit.flight(-69, -65, -92, -1, LOW, MID - LOW)
    kit.flight(-67, -63, -105, -1, MID, HIGH - MID)


def vault():
    """labyBuildingCylinder_Quarter: the vault, copper on both its arches, and below it the way out to the terrace"""
    rows = span(MOUTH, EDGE)
    kit.arch(VAULT, rows, 147, 3.9, 6.3, SMOOTH, 'x', foot=LAWN - 2)
    wide = [x for x in span(-80, -60) if abs(x + .5 - VAULT) < 3.9]
    kit.carve([(x, z) for x in wide for z in span(MOUTH - 3, EDGE - 1)], span(LAWN, 146))
    kit.carve([(x, z) for x in wide for z in span(EDGE, -118)], span(HIGH, 146))
    for x in wide:
        for y in range(147, ROOF):
            if np.hypot(x + .5 - VAULT, y - 147) <= 3.9:
                kit.carve([(x, z) for z in span(MOUTH, -118)], (y,))
        lay([(x, z) for z in span(MOUTH - 1, EDGE)], (LAWN - 1,), SMOOTH)
        lay([(x, EDGE), (x, EDGE + 1)], span(LAWN, HIGH - 1), SMOOTH)
        G[x, HIGH - 1, EDGE] = COPPER
    for z in (MOUTH, EDGE):
        kit.arch(VAULT, (z,), 147, 3.9, 5, COPPER, 'x', foot=147 if z == MOUTH else HIGH)
    kit.soffit([(x, y, z) for x in wide for y in span(147, ROOF - 1) for z in span(MOUTH, EDGE)])
    for x in (-75, -65):                                                                 # SR2's tapered pillars, copper at the foot and the head
        kit.column((x, MOUTH), LAWN - 1, 147)
        for y in (LAWN, LAWN + 1, 146, 147):
            kit.rounded(disc((x + .5, MOUTH + .5), 2.6), y, COPPER, COPPER + '_round_corner')
        kit.rounded(disc((x + .5, MOUTH + .5), 1.5), 144, COPPER, COPPER + '_round_corner')


def door():
    """labyrinthDoor_solid: a stone door that never opens, in its arch"""
    r = lambda y, z: np.hypot(z + .5 - DOOR, max(0, y - (MID + 3)))
    face = lambda z: next(x for x in range(-62, -45) if not inside(x, z))
    for z in span(-104, -94):
        for y in span(MID, MID + 8):
            x = face(z)
            if r(y, z) <= 2.6:
                kit.carve([(q, z) for q in span(x, -57)], (y,))
                G[-56, y, z] = COURSING
            elif r(y, z) <= 4.1:
                lay([(q, z) for q in span(x, -56)], (y,), SMOOTH)
                if r(y, z) <= 3.6:
                    G[x, y, z] = COPPER
    kit.ring(3, (-57, MID + 3, int(np.floor(DOOR))), 'west')


def pillars():
    for p in parts('labyrinthPillar0[12]'):
        x, y, z = p['mid']
        c = (int(np.floor(x)), int(np.floor(z)))
        if not inside(*c) or y > ROOF or y < LOW or z > -89:                              # those by SR2's door: ours are below
            continue
        kit.column(c, feet(*c), ROOF - 1)
        KEEP.update((a, h, b) for a, b in disc((c[0] + .5, c[1] + .5), 2.7) for h in span(LOW, ROOF - 1))
    for x in (gate.X0 - 6, gate.X0 + 6):                                                 # SR2 has them on either side of the door
        kit.column((x, -86), LOW, ROOF - 1)


def ruins(hall):
    """a few of SR2's cut blocks along the walls"""
    for q in box((-73, -72), (LOW, LOW + 1), (-93, -91)) + box((-73, -72), (LOW, LOW + 3), (-96, -94)) + box((-61, -60), (LOW, LOW), (-90, -88)) + box((-60, -60), (LOW, LOW + 1), (-93, -91)):
        if q[::2] in hall and q not in kit.NEAR and G.get(q) is None:
            G[q] = SMOOTH


# --- 3 the terrace ---

def terrace():
    mid = (-79, -135.7)                                                                  # labyBlock_Arch_A: the tall round wall in the east
    lay([c for c in disc(mid, 16.8) if far(*c, mid) > 13 and (bearing(*c, mid) > 303 or bearing(*c, mid) < 27) and c[1] < MOUTH - 1 + 3 * (c[0] > -64)], span(130, 142), SMOOTH)
    low = [c for c in {(x, z) for x, y, z in G if y == LAWN - 1 and x < -76 and z < -122} if G.get((c[0], LAWN - 1, c[1])) in (LILAC, ROCK)]
    top = {c for c in low if (c[0], LAWN, c[1]) not in G}
    rails = [p for p in parts('ruinBlockRailing01')]
    for x, z in top:                                                                     # the low walls along the edge
        out = any((x + a, h, z + b) not in G for a, b in FLAT for h in (LAWN - 1,) if (x + a, LAWN - 2, z + b) not in G)
        if out and any(p['lo'][0] - 2 <= x <= p['hi'][0] + 2 and p['lo'][2] - 2 <= z <= p['hi'][2] + 2 for p in rails):
            lay([(x, z)], (LAWN, LAWN + 1), SMOOTH)
            log['cells of low wall'] += 1
    x0, z0 = ARCH
    for s in (-1, 1):                                                                    # the arch to the main court, on two pillars with a ring
        z = z0 + 5 * s
        c = (x0 + .5, z + .5)
        for y in range(LAWN - 1, LAWN - 6, -1):
            lay([q for q in disc(c, 2.6) if (q[0], y, q[1]) not in G], (y,), SMOOTH)
        for y, r, v in ((135, 2.6, COPPER), (136, 2.6, COPPER), (137, 1.5, SMOOTH), (141, 1.5, SMOOTH), (142, 2.6, COPPER), (143, 2.6, COPPER)):
            kit.rounded(disc(c, r), y, v, v + '_round_corner' if v == COPPER else L + 'sky_round_corner')
        for q in box((x0 - 1, x0 + 1), (138, 140), (z - 1, z + 1)):
            if q[1:] != (139, z):
                G[q] = COPPER
        KEEP.update((x, 139, z) for x in span(x0 - 3, x0 + 3))
        for x, way in ((x0 - 2, 'west'), (x0 + 2, 'east')):
            kit.ring(3, (x, 139, z), way)
    kit.arch(z0 + .5, span(x0 - 1, x0 + 1), 144, 3.6, 6.4, SMOOTH, 'z')
    kit.carve([(x, z) for x in span(x0 - 1, x0 + 1) for z in span(z0 - 3, z0 + 3)], span(LAWN, 146))
    kit.soffit(box((x0 - 1, x0 + 1), (144, 148), (z0 - 3, z0 + 3)))


def fittings():
    here = lambda p: inside(int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))) and LOW < p['mid'][1] < ROOF + 1
    kit.hangings(here, ROOF)
    for p in parts('labyLamp02'):
        x, y, z = (int(np.floor(v)) for v in p['mid'])
        at, d = kit.against(x, y, z)
        if at:
            G[at] = f'{L}capsule_lamp[facing={kit.SIDE[-d[0], -d[1]]}]'
            log['lamps on walls'] += 1


def plants():
    kit.tree('ss_umbrella_tree/umbrella_2', spot((-80, LAWN, -145), r=2), (-79.5, -144.5), 4.7, 141, 147, (PURPLE, VIOLET))
    for p in parts('FieldsTree0[123]'):
        kit.cypress((int(p['mid'][0]), LAWN, int(p['mid'][2])), 13, 4.6, COBALT)
    for p in parts('fieldsBush0[12]'):
        kit.bush((round(p['mid'][0]), LAWN, round(p['mid'][2])), p['wide'], COBALT)
    for p in parts('rockFields(Grp)?0[0-9]'):
        if p['mid'][2] < -120:
            kit.boulder('boulder_group' if 'Grp' in p['mesh'] else 'boulder' if p['size'][1] < 3 else 'boulder_tall', (round(p['mid'][0]), LAWN, round(p['mid'][2])))
    for p in parts('mesh_labyPottery0[1-4]'):
        x, y, z = p['mid']
        if any(w in p['mesh'] for w in ('01', '04')):
            kit.pot('low' if '04' in p['mesh'] else 'tall', (int(np.floor(x)), p['feet'], int(np.floor(z))), 'dream')
    kit.vines(lambda p: p['mid'][1] < ROOF + 4 and p['mid'][2] < -91)


def garden():
    level = kit.way((WELL[0], LAWN, MOUTH - 1), [(ARCH[0], ARCH[1])])
    for x, z in level:
        if G.get((x, LAWN - 1, z)) == LILAC:
            G[x, LAWN - 1, z] = SMOOTH
    KEEP.update((x, y, z) for x, z in level for y in (LAWN, LAWN + 1))


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .12 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- checks and files ---

def well():
    return [(WELL[0] + a, y, WELL[2] + b) for a in (-1, 0, 1) for b in (-1, 0, 1) for y in range(LAWN, 149)]


def build():
    random.seed(9)
    kit.measured(NAME)
    kit.beside('dream_pathway', lambda x, y, z: -124 <= x <= -18 and z <= -72)
    kit.beside('dream_gate', lambda x, y, z: True)
    KEEP.update(well(), box((gate.X0 - 3, gate.X0 + 3), (LOW, LOW + 5), (-92, -85)))
    G.update({p: v for p, v in kit.rocks(NAME).items() if p not in G})
    G.update(kit.NEAR)
    hall = masses()
    tower()
    hall_room(hall)
    terrace()
    vault()
    door()
    kit.hollow()
    G.update(kit.NEAR)
    pillars()
    ruins(hall)
    G.update(kit.NEAR)
    kit.trim((ROCK, LILAC, SMOOTH))
    kit.tidy_grass()
    kit.no_pits()
    garden()
    fittings()
    plants()
    kit.no_pits()
    fields()
    return hall


def check(hall):
    kit.stands()
    assert not kit.check_pits.pits(G), kit.check_pits.pits(G)
    assert all(p not in G or any(w in G[p] for w in kit.THROUGH) for p in well()), ('in the way of the fountain', [p for p in well() if p in G][:5])
    seen, lost = kit.reach((gate.X0, LOW, -86))
    for what, (x, y, z) in {'the middle floor': (-66, MID, -102), 'the stone door': (-59, MID, -99), 'the round room': (-70, HIGH, -115), 'the terrace': (-82, LAWN, -135), 'the arch': (ARCH[0], LAWN, ARCH[1])}.items():
        ok = any(abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= .5 for q in seen)
        log[f"{'one can walk to' if ok else 'NO WAY TO'} {what}"] += 1
    log['places one can walk to'], log['with no way back but the fountain'] = len(seen), len(lost)
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellEntryTransitionCourtyard',
        'build_note': 'scripts/sr2/dream_entry_court_70.py。室內的弧形廳照 SR2 的兩個圓（中心 (-91, -99)，半徑 18 和 33.5）。大門轉正了，所以南端加一個圓形門廳；北端的拱廊 SR2 斜 45 度，這裡轉正朝北。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。先放 dream_pathway、dream_gate，再放這一棟。',
        'joints': {'南': f'接第 2 棟大門的光束門，腳高 {LOW}。', '西': f'草台上的拱門 {(ARCH[0], LAWN, ARCH[1])} 出去就是主庭院（第 4 棟）。'},
        'mechs': [{'kind': 'labyrinth_geyser_small（小噴泉）', 'sr2_node': 'Constructs/labyGeyser', 'at': WELL, 'sr2_centre_mod': [-69.4, 135.2, -122.8], 'block': 'mcslime:labyrinth_geyser_small[cell=4,patina=false]',
                   'cells': '3×3 一起放：dx、dz 各 -1..1，cell=(dz+1)*3+(dx+1)。', 'target_y': HIGH, 'place_note': f'把人從草台（腳高 {LAWN}）送回室內的上層（腳高 {HIGH}）。上面的拱頂在 y {ROOF}，人會頂到拱頂再往南走上去；最好能設定噴的高度。'}],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime')},
        'decor': {'東牆的石門': f'labyrinthDoor_solid，SR2 也打不開，只是裝飾，在 (-56, {MID}, -99)。'}}


def main():
    hall = build()
    check(hall)
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
