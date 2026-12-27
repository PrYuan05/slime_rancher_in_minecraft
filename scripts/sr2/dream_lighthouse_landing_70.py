"""Dreamland 22, the lighthouse's landing (SR2 zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseLanding, _NadoRocks and TinyIsland) at 70%: a floating
island with a broad lawn. One comes from the bridge of building 21, over the tiny island in the north or straight to the foot of the wide stairs, and goes up
between two round towers with pavilions on them. In the western one is a floor button under a slime that hangs from the ceiling. Stairs wind up to a round
balcony in the east; a ramp in the south goes up to the bronze door, which stands in the great wall of building 23. Two whirls of rock rise in the east.

SR2's stairs and the paved terrace beside them run 7 degrees askew, the balcony 37; here all of them run due north and south.
Feet: the lawn 145, the terrace 146, the foot of the stairs 138, the pavilions 154, the balcony 157, before the bronze door 149, the western ledge 133,
the tiny island 132 and 134. Run from the root of the repo, after dream_lighthouse_mid_70.py: python -I scripts/sr2/dream_lighthouse_landing_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, PURPLE, VIOLET, COBALT, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_lighthouse_landing'
CORNER, BAND = L + 'sky_round_corner', COPPER + '_round_corner'
STAIR = SMOOTH + '_stairs[facing=%s,half=bottom,shape=straight,waterlogged=false]'
POST = SMOOTH + '_wall[up=true,north=none,east=none,south=none,west=none,waterlogged=false]'
LAWN, TERRACE, FOOT, PAVILION, BALCONY, SILL = 145, 146, 138, 154, 157, 149            # feet
WEST, EAST = (-349, -121), (-325.5, -109.5)                                            # the round towers
BUTTON = (-351, PAVILION, -123)                                                        # its north-western cell, 4 x 4
STAIRS, MIDDLE, TOP = (-344, -330), -337, -120                                         # x of the wide stairs, their middle cheek, their last row
HUB = (-320, -94)                                                                      # what the winding stairs go round
ISLAND, PLANTER = (-352, -152.5), (-363, -156.5)                                       # on the tiny island: its round floor, the round bed with the tree
GAP = range(-125, -120)                                                                # the opening in the terrace's western wall, to the lighthouse's lane
RING = (-368, -106.5)                                                                  # a round bed level with the lawn


def rounded_box(x, z, r, corners=('nw', 'ne', 'sw', 'se')):
    """the cells of a box whose corners are rounded with the radius r"""
    out = []
    for a in span(*x):
        for b in span(*z):
            i, k = min(a - x[0], x[1] - a) + .5, min(b - z[0], z[1] - b) + .5
            where = ('n' if b - z[0] < z[1] - b else 's') + ('w' if a - x[0] < x[1] - a else 'e')
            if where not in corners or i >= r or k >= r or np.hypot(r - i, r - k) <= r:
                out.append((a, b))
    return out


FLOOR = rounded_box((-365, -346), (-132, -114), 5.5, ('nw', 'ne'))                     # the paved terrace
TUB = sorted({*rounded_box((-326, -311), (-103, -88), 5.5), *disc(HUB, 5.4)})          # the balcony


def edge(cells, wide=1):
    """the outermost cells"""
    cells = set(cells)
    for _ in range(wide):
        inner = {(a, b) for a, b in cells if all((a + i, b + k) in cells for i in (-1, 0, 1) for k in (-1, 0, 1))}
        cells = inner
    return cells


def parapet(cells, feet, where, more=()):
    """ruinBlockRailing01 along the edge of a floor, a block and a half high; more: ((x, z), half as long), where a second stone lies on it"""
    rim = [c for c in cells if c not in edge(cells) and where(*c)]
    high = {c: 5 if any(np.hypot(c[0] - a[0], c[1] - a[1]) < n for a, n in more) else 3 for c in rim}
    held = {}
    for y in span(feet, feet + 2):
        full = [c for c in cells if c not in high or high[c] // 2 > y - feet]
        held = {c: G.get((c[0], y, c[1])) for c in cells}
        kit.rounded(full, y, SMOOTH, CORNER)
        for c in cells:
            if c not in high or high[c] // 2 <= y - feet:
                G.pop((c[0], y, c[1]), None)
                if held[c]:
                    G[c[0], y, c[1]] = held[c]
                elif c in high and high[c] == 2 * (y - feet) + 1:
                    G[c[0], y, c[1]] = SMOOTH + '_slab[type=bottom]'
    log['low walls'] += 1


def under(d, r):
    """how high an arch with 22.5 degree straight sides is `d` blocks from its foot, r its radius"""
    t = np.radians(np.arange(0, 91, 22.5))
    return float(np.interp(d, r * (1 - np.cos(t)), r * np.sin(t)))


# --- the masses ---

def terrace():
    for y in span(139, TERRACE - 2):
        kit.rounded(FLOOR, y, COURSING if 140 < y < 144 else SMOOTH, CORNER)
    kit.rounded(FLOOR, TERRACE - 1, COPPER, BAND)
    lay(edge(FLOOR), (TERRACE - 1,), SMOOTH)
    lay([(x, z) for x in span(-365, -346) for z in span(-115, -114)], (TERRACE - 1,), SMOOTH)
    kit.body((-359, -122), ((3.4, 105, 134), (4.9, 135, 138)))
    for mid in (-359, -349):                                     # brackets under its northern edge
        for z in span(-130, -126):
            for x in span(mid - 3, mid + 2):
                for y in span(int(np.floor(139 - 5 + under(-125.5 - z, 5))), 138):
                    G.setdefault((x, y, z), SMOOTH)
    for p in parts('labyBlock_Cube0[234].*', lambda p: p['mid'][2] < -114 and p['mid'][0] < -350):
        kit.cube(p, feet=TERRACE)


def towers():
    kit.body(WEST, ((3.4, 105, 134), (4.9, 135, 144, 144), (4.9, 145, 153, 153)))
    kit.body(EAST, ((2.6, 131, 131), (3.9, 132, 132), (4.9, 133, 144, 144), (4.9, 145, 153, 153)))
    for mid, d in ((WEST, 2.5), (EAST, 3)):
        lay(disc(mid, 3.9), (PAVILION - 1,), SMOOTH)
        for a in (-d, d):
            for b in (-d, d):
                x, z = int(np.floor(mid[0] + a)), int(np.floor(mid[1] + b))
                for y in span(PAVILION, 160):
                    G[x, y, z] = POST
        kit.rounded(disc(mid, 4.9), 161, COPPER, BAND)
        lay(disc(mid, 3.9), (161,), SMOOTH)
        kit.dome(mid, 4.9, 162, 4)
    lay(disc((-348.5, -120.5), 2.6), (161,), COPPER)             # the copper round the slime that hangs there


def wide_stairs():
    x0, x1 = STAIRS
    for x in span(x0 - 2, x1):                                   # the broken floor at their foot
        for z in span(TOP - 12, TOP - 7):
            k = z - (TOP - 12)
            if k < (0, 2, 1, 0, 1, 3, 1, 0)[(x // 2) % 8] or x < x0 and k < 2:
                continue
            for y in (FOOT - 2, FOOT - 1):
                G[x, y, z] = SMOOTH
    for k in range(7):
        z = TOP - 6 + k
        for x in span(x0, x1):
            lay([(x, z)], span(FOOT + k - 3, FOOT + k - 1), SMOOTH)
            G[x, FOOT + k, z] = SMOOTH if x == MIDDLE else STAIR % 'south'
        G[MIDDLE, FOOT + k + 1, z] = STAIR % 'south'
    for z in (TOP - 8, TOP - 7):
        G[MIDDLE, FOOT, z] = SMOOTH if z == TOP - 7 else SMOOTH + '_slab[type=bottom]'
    lay([(x, z) for x in span(x0 - 1, x1 + 1) for z in span(TOP + 1, -112)], span(LAWN - 4, LAWN - 1), SMOOTH)            # the floor at their head
    for a, b, z0, z1 in ((-344, -339, -120, -110), (-335, -330, -118, -108)):          # the two square piers under it
        for p in box((a, b), (108, 140), (z0, z1)):
            G[p] = SMOOTH if p[1] in (108, 109, 139, 140) else COURSING
    for x in (-329, -328):                                       # what is left of a wall east of them
        for z in span(-120, -111):
            top = 147 if z < -114 else 146
            for y in span(LAWN - 3, top):
                G[x, y, z] = SMOOTH
            if z in (-120, -119, -116, -115):
                G[x, top + 1, z] = SMOOTH + ('' if z in (-120, -119) else '_slab[type=bottom]')


def balcony():
    for y in span(149, BALCONY - 2):
        kit.rounded(TUB, y, COPPER if y == 153 else SMOOTH if y in (149, 150, 155) else COURSING, BAND if y == 153 else CORNER)
    kit.rounded(TUB, BALCONY - 1, COPPER, BAND)
    lay(edge(TUB), (BALCONY - 1,), SMOOTH)
    lay([c for c in disc(HUB, 5.4) if far(*c, HUB) > 4.4], (BALCONY - 1,), COPPER)      # the ring in the floor


def winding():
    """the stairs round the balcony's stem, and the stone they stand on"""
    held = set(G)
    for rail, there in ((.9, lambda x, z: bearing(x, z, HUB) < 150), (0, lambda x, z: 150 <= bearing(x, z, HUB) < 200)):         # no cheek where one steps on
        kit.winding(HUB, 5.4, 9.6, (168, 70), SILL, 8, rails=(0, rail), where=there)
    new = {p for p in G if p not in held and p[1] >= SILL - 4}
    for x, z in {(x, z) for x, _, z in new}:
        ys = [y for a, y, b in new if (a, b) == (x, z)]
        for y in span(max(ys) + 1, max(ys) + 4):
            if G.get((x, y, z)) in (ROCK, LILAC):
                del G[x, y, z]
        KEEP.update((x, y, z) for y in span(max(ys) + 1, max(ys) + 3))
        for y in range(min(ys) - 1, min(ys) - 9, -1):
            if (x, y, z) in G:
                break
            G[x, y, z] = SMOOTH
    a, b = -96, -92                                              # the way up to their foot from the lawn: SR2 has a block and rocks there
    for x in span(-331, -326):
        lay([(x, z) for z in span(a, b)], span(LAWN - 1, SILL - 1), SMOOTH)
    for k in range(4):
        for z in span(a, b):
            lay([(-335 + k, z)], span(LAWN - 1, LAWN + k - 1), SMOOTH)
            G[-335 + k, LAWN + k, z] = STAIR % 'east'
    for x in span(-336, -326):
        for z in span(a, b):
            top = max(y for y in span(LAWN - 1, SILL) if (x, y, z) in G)
            for y in span(top + 1, top + 5):
                if G.get((x, y, z)) in (ROCK, LILAC):
                    del G[x, y, z]
            KEEP.update((x, y, z) for y in span(top + 1, top + 3))
    log['winding stairs'] = 1


def ramp():
    """the lawn climbs to the bronze door, which the wall of building 23 holds at z -74"""
    for z in span(-91, -76):
        mid, feet = np.interp(z, (-91, -79), (-345.5, -339.5)), LAWN + int(round(np.interp(z, (-91, -81), (0, 4))))
        for x in span(int(np.floor(mid - 4)), int(np.floor(mid + 4))):
            low = next((y for y in range(LAWN - 1, LAWN - 9, -1) if (x, y, z) in G), LAWN - 5)
            for y in span(low, feet - 2):
                G[x, y, z] = ROCK
            G[x, feet - 1, z] = LILAC
            for y in span(feet, feet + 5):
                if G.get((x, y, z)) in (ROCK, LILAC):
                    del G[x, y, z]
            if abs(x + .5 - mid) < 2.5:
                KEEP.update((x, y, z) for y in span(feet, feet + 2))


def bed():
    """ruinPlanter01_empty: a ring of stone in the grass"""
    for c in disc(RING, 4.3):
        if far(*c, RING) > 2.9 and G.get((c[0], LAWN - 1, c[1])):
            G[c[0], LAWN - 1, c[1]] = SMOOTH
            G[c[0], LAWN, c[1]] = SMOOTH + '_slab[type=bottom]'


def tiny_island():
    for x, z in disc(ISLAND, 4.7):
        for y in span(132, 134):
            if G.get((x, y, z)) in (ROCK, LILAC):
                del G[x, y, z]
        lay([(x, z)], (130, 131), SMOOTH)
    for i, x in enumerate((-354, -355)):                         # the steps up to its higher half
        for z in span(-155, -151):
            lay([(x, z)], span(130, 131 + i), SMOOTH)
            G[x, 132 + i, z] = STAIR % 'west'
            G.pop((x, 133 + i, z), None)
        for z in (-156, -150):
            lay([(x, z)], span(130, 132 + i), SMOOTH)
            G[x, 133 + i, z] = SMOOTH + '_slab[type=bottom]'
    for z in span(-156, -150):
        lay([(-356, z)], span(131, 133), SMOOTH)
    kit.body(PLANTER, ((3.9, 132, 135, 135), (3.1, 136, 136)))
    lay(disc(PLANTER, 2.2), (136,), LILAC)
    for (x, z), y0 in (((-362, -162), 134), ((-359, -146), 132)):                      # two slim round pillars, broken off
        low = next(y for y in range(y0 + 1, y0 - 6, -1) if G.get((x, y, z)) in FULL)
        G[x, low, z] = SMOOTH
        for y in span(low + 1, low + 5):
            G[x, y, z] = POST
        log['slim pillars'] += 1


# --- low walls, slimes, lamps, plants ---

def walls():
    parapet(FLOOR, TERRACE, lambda x, z: z < -119 and not (x > -347 and z > -125) and not (x < -362 and z in GAP), (((-362, -131), 2.6), ((-352, -132), 3)))
    parapet(TUB, BALCONY, lambda x, z: not 50 < bearing(x, z, HUB) < 238, (((-312, -95), 2.6), ((-320, -103), 2.4)))
    for p in parts('ruinBlockRailing01', lambda p: p['mid'][0] < -371 or p['mid'][2] < -143):
        kit.low_wall(p)
    for p in parts('ruinBlockPile03', lambda p: p['mid'][2] > -119):
        kit.heap(p)
    for p in parts('labyBlock_Cube0[234].*', lambda p: p['mid'][2] > -90 and p['mid'][0] < -345):
        kit.cube(p, feet=LAWN)


def slimes():
    kit.slimes(lambda p: (-326, PAVILION, -110) if p['mid'][0] < -326 and 153 < p['mid'][1] < 158 else False if p['mid'][0] < -345 else None)
    at, size = (-349, 160, -121), 3
    G[at] = f'mcslime:ruin_slime_statue_smiling[pose=ceiling,rotation=9]{{id:mcslime:ruin_slime_statue,Scale:{size}.0,Tilt:0}}'
    KEEP.update(q for q in box((at[0] - 2, at[0] + 2), (157, 160), (at[2] - 2, at[2] + 2)) if q != at)
    kit.SLIMES.append((at, 'smiling', size, 0, 9, 'from the ceiling'))


def fittings():
    lamp = lambda x, y, z, turn: [G.__setitem__((x, y + h, z), f'{L}niche_lamp[part={h},rotation={turn}]') for h in range(3)]
    for (x, y, z), turn in (((-330, LAWN, -116), 4), ((-351, LAWN, -88), 8), ((-356, 134, -156), 12)):          # labyLamp03, slim lamps in stone
        at = spot((x, y, z), lambda q: kit.ground(q) and all(add(q, (0, h, 0)) not in G for h in (1, 2)), r=3)
        if at:
            lamp(*at, turn)
        log['slim lamps' if at else 'no place for a slim lamp'] += 1
    kit.staffs()
    KEEP.update(box((BUTTON[0] - 1, BUTTON[0] + 4), (PAVILION, PAVILION + 2), (BUTTON[2] - 1, BUTTON[2] + 4)))


def plants():
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    trunks = parts('labyTree01[ab]_LOD00')
    for p in parts('labyTree01b?_leaves.*'):
        kit.grow(p, trunks)
    for p in parts('FieldsTree0[12].*'):
        kit.cypress(at(p), int(p['size'][1]), p['wide'], COBALT, sharp=p['size'][1] > 9)
    for p in parts('fieldsBush0[12].*'):
        kit.bush(at(p), min(2.4, p['wide']), COBALT)
    for p in parts('rockFields0[1-9].*', lambda p: 1.5 < p['wide'] < 5):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.2)
    for p in [p for p, v in G.items() if 'leaves' in v and p not in kit.NEAR and p not in kit.CROWNED and not any(add(p, d) in G for d in kit.SIX)]:
        del G[p]
        log['lone leaves taken away'] += 1


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .08 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(22)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_lighthouse_mid', lambda x, y, z: x < -300)
    for p in kit.NEAR:
        del G[p]
    G.update(kit.rocks(NAME, [i for i, p in enumerate(kit.PARTS) if p['mesh'].startswith(('laby', 'ruin'))]))
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    terrace()
    wide_stairs()
    towers()
    balcony()
    winding()
    ramp()
    bed()
    tiny_island()
    kit.hollow()
    G.update(kit.NEAR)
    slimes()
    walls()
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)
    kit.no_pits(shut=False)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    for start, name, goals in (((-340, FOOT, -128), 'the foot of the stairs', {'the lawn': (-355, LAWN, -105), 'the terrace': (-357, TERRACE, -118), 'the balcony': (-316, BALCONY, -96), "the bronze door's place": (-340, SILL, -78), 'the round bed': (-368, LAWN, -107)}),
                               ((-350, 132, -152), 'the tiny island', {'its higher half': (-360, 134, -153)}),
                               ((-349, PAVILION, -125), 'the western pavilion', {'its other side': (-349, PAVILION, -118)})):
        seen, lost = kit.reach(start)
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
            log[f"from {name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY from {name} to {what}'] += 1
    for a, b, start, goal in (("building 21's bridge", 'the tiny island', (-330, FOOT, -168), (-350, 132, -152)), ("building 21's bridge", 'the foot of the stairs', (-330, FOOT, -168), (-334, FOOT, -129)), ('the tiny island', 'the foot of the stairs', (-350, 132, -152), (-341, FOOT, -129)),
                              ('the lawn', 'the western pavilion', (-349, LAWN, -114), (-349, PAVILION, -118)), ('the lawn', 'the eastern pavilion', (-338, LAWN, -112), (-328, PAVILION, -112)), ('the western ledge', 'the lawn', (-380, 133, -102), (-371, LAWN, -101))):
        log[f'flight from {a} to {b}: {kit.fly(start, goal, reach=48)} blocks'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])
    print('stone slimes', kit.SLIMES)


def lists():
    mid = lambda p: tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi']))
    node = lambda key: sorted({mid(p) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseLanding、cellSkyBridges_LighthouseLanding_NadoRocks、cellSkyBridges_TinyIsland',
        'build_note': 'scripts/sr2/dream_lighthouse_landing_70.py。草地 145，鋪石平台 146，寬樓梯底 138，兩座涼亭 154，圓陽台 157，銅門前 149，西邊低台 133，小島 132 和 134。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放燈塔中塔（第 21 棟），再放這一棟。',
        'joints': {'東北': '燈塔中塔的長橋西端（x -332、腳高 138）→ 小島（腳高 132）或直接到寬樓梯底（腳高 138），用飛的。',
                   '南': f'坡頂腳高 {SILL}，中線 x -339，走到 z -76。銅門裝在圓頂廳（第 23 棟）的大牆上（SR2 -339, 149, -74），由第 23 棟放。',
                   '西': '燈塔步道（第 26 棟）的圓台接在鋪石平台西牆的缺口外（x -365，z -125..-121，腳高 146；圓台 145）。'},
        'mechs': [{'kind': 'labyrinth_floor_button（地面圓按鈕）', 'sr2_node': 'switchGroup/objLabySwitchSimple', 'at': BUTTON, 'sr2_centre_mod': [-349.4, 154.0, -120.8], 'facing': 'north',
                   'block': 'mcslime:labyrinth_floor_button[facing=north,press=up]', 'cells': '4×4 一層，上面中間 2×2，共 20 格一起放；mod／struct 是西北下角（part=x+4z，上層 16+(x-1)+2(z-1)）。',
                   'links_to': '不確定，推論是南邊的銅門 labyDoorSimple_bronze_0（同一個場景裡只有這一顆按鈕和這一扇門）。',
                   'middle_mod': [BUTTON[0] + 2, BUTTON[1], BUTTON[2] + 2], 'flag': 'switch:dream_rotunda', 'flag_note': 'RisingRoute.DREAM_ROTUNDA：降落台的圓按鈕開圓廳的銅門（推論）。'}],
        'not_built': {'史萊姆生成點': node('/nodeSlime'), '雞窩': node('/nestPlain01'), '芒果樹 treeMango02': node('treeMango02')[:1], '野生作物（地上的小苗）': node('Sprout')[:4], '告示牌 objSign01': node('objSign01')[:1],
                      '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': sorted({mid(p) for p in kit.PARTS if p['mesh'] == 'Sphere'}),
                      '彩虹火牆 PrismaBarrier（只記中心；高 12）': sorted({tuple(round(v) for v in mid(p)) for p in kit.PARTS if 'PrismaBarrierPlane' in p['mesh']})},
        'decor': {'改過的': ['寬樓梯和鋪石平台原本斜 7 度、圓陽台斜 37 度，改成正南北。', '螺旋梯底下 SR2 是一塊四格高的石頭，要跳上去；這裡加四階樓梯。', '涼亭天花板上那顆倒掛的石雕史萊姆，SR2 是半顆嵌在天花板裡、直徑 3.6，這裡整顆掛著、寬 3。', '島上大樹的吊飾沒做。']}}


def main():
    build()
    check()
    print({k: v for k, v in log.items() if v})
    kit.out()
    for n, p in kit.pieces(12):                                  # slivers of rock that hang in the air
        if G[p] in (ROCK, LILAC, SMOOTH):
            todo = [p]
            while todo:
                q = todo.pop()
                if G.pop(q, None):
                    todo += [add(q, d) for d in kit.SIX if G.get(add(q, d)) in (ROCK, LILAC, SMOOTH)]
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
