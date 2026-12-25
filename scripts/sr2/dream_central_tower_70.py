"""Dreamland 10, the central tower (SR2 zoneLabyrinthDreamland/cellSkyBridges_CentralTower) at 70%: the tower on
the main court's drum, open to it below. A round, broken drum; round it three half-bowl terraces with two winding stairs from one to the next; the room with the floor button
and the terrace with the curved bridge to the geyser over it; the wide garden in the north; and on top the gallery, as long as two drums, under
one glass roof. Garlands of purple leaves go from it to the buildings round it.

Feet: terraces 147, 153, 159; the ledge inside and the button's room 162; the geyser's bridge 169, and 162 once the button has let it down; garden and south balcony 176; gallery 194.
From the garden to the gallery one goes over the tree's crown (12 blocks a flight). What the game puts there is in dream_central_tower_mechs.json.

The broken walls are SR2's own (dream_central_tower_rocks.npz: dream_measure.py ... dream_central_tower "labyBuildingCylinder_Broken").
Run from the root of the repo, after dream_switch_hut_70.py: python -I scripts/sr2/dream_central_tower_70.py
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, LILAC, GLASS, PURPLE, VIOLET, COBALT, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_central_tower'
CORNER, BAND = L + 'sky_round_corner', COPPER + '_round_corner'
M, B = (-137.5, -143.5), (-128.5, -161.5)                        # the two ends of the long roof: one across for two along, so its sides step evenly
LONG = float(np.hypot(B[0] - M[0], B[1] - M[1]))
AX = ((B[0] - M[0]) / LONG, (B[1] - M[1]) / LONG)
GARDEN, NORTH, SOUTH = (-131.5, -160.5), (-133.5, -171.5), (-133.5, -132.5)
EAST, FRONT, WEST = (-123.5, -138.5), (-139.5, -129.5), (-151.5, -143.5)        # the terraces at 147, 153, 159
ROOM, JET, BEND = (-126.5, -138.5), (-113.5, -147.5), (-123.5, -143.5)
STAIRS = (((-130.7, -133.2), 0, 113, 147), ((-146.5, -135.4), 72, 196, 153))
BUTTON = (-125, 162, -142)                                       # its north-west lower corner; the middle, (-123, -140), is where SR2 has it
UP, DOWN = 169, 162                                              # feet on the bridge and the round floor with the geyser, before and after the button
HOLE_M, HOLE_B = 11.7, 10.7                                      # the two wells in the gallery's floor


def along(x, z):
    """(how far from M towards B, how far to the side of that line: east is +)"""
    a, b = x + .5 - M[0], z + .5 - M[1]
    return a * AX[0] + b * AX[1], -a * AX[1] + b * AX[0]


def hull(x, z):
    """how far from the line M - B"""
    s, w = along(x, z)
    return float(np.hypot(w, max(0, -s, s - LONG)))


PLAN = [(x, z) for x in span(-156, -110) for z in span(-180, -125) if hull(x, z) <= 17]


def crisp(cells, only, ys, state, corner):
    """a level of `cells` with round outer corners, of which only `only` is laid"""
    only = set(only)
    for y in ys:
        held = {(x, z): G.get((x, y, z)) for x, z in cells if (x, z) not in only}
        kit.rounded(cells, y, state, corner)
        for (x, z), v in held.items():
            if v:
                G[x, y, z] = v
            else:
                del G[x, y, z]


# --- the drums ---

def shards(which, mid, middle, r0, r1, y0, y1, whole=999):
    """a broken wall as SR2 has it: read off along its middle line, cracks closed, laid as a clean ring"""
    spans = np.load(f'{kit.HERE}/{NAME}_rocks.npz')['spans'].astype(int)
    V = {(x, y, z) for x, z, a, b, _, i in spans if i in which for y in range(a, b)}
    T = np.zeros((120, y1 - y0 + 1), bool)
    for i in range(120):
        t = np.radians(3 * i + 1.5)
        at = [(int(np.floor(middle[0] + r * np.cos(t))), int(np.floor(middle[1] + r * np.sin(t)))) for r in ((r0 + r1) / 2 + d for d in (-.7, 0, .7))]
        T[i] = [any((x, y, z) in V for x, z in at) for y in span(y0, y1)]
    W = np.pad(np.concatenate([T, T, T]), ((0, 0), (3, 3)), mode='edge')
    W = ndimage.binary_closing(W, np.ones((4, 3)))[:, 3:-3]
    W = ndimage.median_filter(W.astype(np.uint8), size=(5, 3), mode='nearest')[120:240]
    W[:, max(0, whole - y0):] = 1                                # no slits under what lies on it
    for x, z in disc(mid, r1):
        if far(x, z, mid) > r0:
            for y in span(y0, y1):
                if W[int(bearing(x, z, mid) // 3) % 120, y - y0]:
                    G[x, y, z] = COURSING if far(x, z, mid) > r0 + 1.4 else SMOOTH


def drums():
    ring = lambda mid, r0, r1: [c for c in disc(mid, r1) if far(*c, mid) > r0]
    lay(ring(M, 9.9, 12.4), span(148, 160), COURSING)
    lay(ring(M, 9.9, 11.2), span(148, 160), SMOOTH)
    for y in (148, 157):
        crisp(disc(M, 12.4), ring(M, 11.2, 12.4), (y,), COPPER, BAND)
    shards((795, 796), M, M, 10.3, 13.3, 152, 176)
    shards((803, 804), M, M, 12, 15.2, 173, 186, 184)
    lay(ring(M, 12.2, 15.3), span(186, 190), COURSING)
    lay(ring(M, 12.2, 13.4), span(186, 190), SMOOTH)
    shards((799, 800), B, (-129.7, -160.5), 11.5, 14.5, 181, 187)
    lay(ring(B, 11.5, 14.4), span(188, 191), COURSING)
    lay(ring(B, 11.5, 12.9), span(188, 191), SMOOTH)


def gallery():
    """the long floor on top with its two wells, and what holds its straight sides"""
    well = lambda x, z: far(x, z, M) <= HOLE_M and far(x, z, B) > 14.4 or far(x, z, B) <= HOLE_B and far(x, z, M) > 15.6
    floor = [c for c in PLAN if hull(*c) <= 15.5 and not well(*c)]
    thick = [c for c in floor if far(*c, M) > 12.2 and far(*c, B) > 11.5 or far(*c, M) > 12.2 and far(*c, M) <= 15.6]
    for y in span(188, 193):
        for x, z in floor if y > 191 else thick:
            north = along(x, z)[0] > LONG - 1 and far(x, z, B) > 12 and hull(x, z) > 12
            if y > 189 or far(x, z, M) <= 15.5 or far(x, z, B) <= 14.5:
                G[x, y, z] = SMOOTH if north or hull(x, z) <= 14.4 and (y == 193 or far(x, z, M) < 13.4 or far(x, z, B) < 12.9) else COURSING
    for x, z in PLAN:                                            # labyBlock_Arch_A_01: a quarter of a round arch on either side, on a pier
        s, w = along(x, z)
        if 11.9 < abs(w) <= (16.5 if s < 14 else 15.5) and -.3 <= s <= LONG:     # one block out of the wall, so that one sees it
            for y in span(168, 193):
                r = np.hypot(LONG - s, max(0, y - 174))
                if y < 174 and s <= 4.6 or y >= 174 and LONG - 4.6 < r <= LONG + .4:
                    G[x, y, z] = SMOOTH
    for (x, y, z), v in list(G.items()):                         # what one sees of one drum from inside the other
        if v == COURSING and y > 175 and (12 < far(x, z, M) < 16 and far(x, z, B) < 12.9 or 11 < far(x, z, B) < 15 and far(x, z, M) < 13.4):
            G[x, y, z] = SMOOTH
    outer = [c for c in PLAN if hull(*c) <= 15.5]
    crisp(outer, [c for c in outer if hull(*c) > 14.4], (194,), COPPER, BAND)
    crisp(outer, [c for c in outer if hull(*c) > 14.4 and along(*c)[0] < 8.5], (187,), COPPER, BAND)
    for x, z in outer:                                           # that band has stone behind it
        if 12.2 < hull(x, z) <= 14.4 and along(x, z)[0] < 8.5 and far(x, z, M) > 12.2:
            G[x, 187, z] = COURSING


def vault(h):
    """how wide the glass is, h above its curb"""
    return 15.5 * np.sqrt(max(0, 1 - (h / 15.6) ** 2))


def roof():
    """labyCurvedGlassDomeHalf twice with labyCurvedGlassHalf between: one long vault of glass with copper ribs"""
    rays = [(M, (0, 1)), (M, (-.8, .6)), (B, (0, -1)), (B, (.8, -.6))]
    for y in span(195, 210):
        out, up = vault(y - 195), vault(y - 194)
        for x, z in PLAN:
            d = hull(x, z)
            if not up - 1 < d <= out:
                continue
            s, w = along(x, z)
            rib = abs(s) < .85 or abs(s - LONG) < .85 or 0 < s < LONG and abs(w) < .72
            for mid, way in rays:
                a, b = x + .5 - mid[0], z + .5 - mid[1]
                rib |= a * way[0] + b * way[1] > 0 and abs(a * way[1] - b * way[0]) < .75
            G[x, y, z] = COPPER if rib else GLASS


# --- the terraces and the stairs ---

def bowl(mid, r, feet, deep, reach=0.0, room=lambda x, z: True, rim=COPPER):
    """labyPlatform_01B: a round floor in a copper rim over half a bowl; reach: how far it goes on towards the drum's middle"""
    d = np.hypot(M[0] - mid[0], M[1] - mid[1]) or 1
    to = ((M[0] - mid[0]) / d, (M[1] - mid[1]) / d)

    def off(x, z):
        a, b = x + .5 - mid[0], z + .5 - mid[1]
        s = np.clip(a * to[0] + b * to[1], 0, reach)
        return np.hypot(a - s * to[0], b - s * to[1])
    near = [(x, z) for x in span(int(mid[0] - r - reach) - 1, int(mid[0] + r + reach) + 1) for z in span(int(mid[1] - r - reach) - 1, int(mid[1] + r + reach) + 1)]
    level = lambda q: [c for c in near if off(*c) <= q]
    for h in range(1, int(deep) + 2):
        q = r * np.sqrt(max(0, 1 - ((h - 1) / (deep + .4)) ** 2)) - (.5 if h > 1 else 0)
        cells = level(q)
        if len(cells) > 3:
            crisp(cells, [c for c in cells if room(*c)], (feet - h,), rim if h == 1 else SMOOTH, BAND if h == 1 and rim == COPPER else CORNER)
    lay([c for c in level(r - 1) if room(*c)], (feet - 1,), SMOOTH)
    log['half bowls'] += 1
    return [c for c in level(r) if room(*c)]


def terraces():
    outside = lambda x, z: far(x, z, M) > 11
    bowl(EAST, 6.2, 147, 5, 5, outside)
    bowl(FRONT, 6.2, 153, 5, 5, outside)
    bowl(WEST, 6.2, 159, 5, 5, outside)
    bowl(SOUTH, 6.2, 176, 5, 0, lambda x, z: far(x, z, M) > 10.6)
    bowl(GARDEN, 11.2, 173, 11, rim=SMOOTH)
    bowl(NORTH, 6.2, 176, 5)
    crisp(disc(GARDEN, 11.2), disc(GARDEN, 11.2), (173,), SMOOTH, CORNER)
    crisp(disc(GARDEN, 12), disc(GARDEN, 12), (174,), SMOOTH, CORNER)
    crisp(disc(GARDEN, 12), disc(GARDEN, 12), (175,), COPPER, BAND)
    lay(disc(GARDEN, 11), (175,), SMOOTH)
    lay(disc(NORTH, 5.2), (175,), SMOOTH)


def room():
    """the button's room: a round floor half in the drum, a round wall with two doors on the outside, a thick round roof one walks on"""
    bowl(ROOM, 6.4, 162, 5)
    bowl(ROOM, 6.75, 162, 5, room=lambda x, z: far(x, z, M) > 12.4)                # outside the drum as far out as the bridge comes when it is down: no gap between them
    for x, z in disc(ROOM, 6.1):
        if far(x, z, ROOM) > 5.05 and far(x, z, M) > 12.2:
            t = bearing(x, z, ROOM)
            for y in span(162, 166):
                gap = min(abs((t - d + 180) % 360 - 180) for d in (-16, 79)) * np.pi / 180 * 5.6
                if np.hypot(gap, max(0, y - 163)) > 2.7:
                    G[x, y, z] = SMOOTH
    down = bridge_cells(DOWN, {})
    for (x, y, z), v in list(G.items()):                         # where the bridge lies against the floor when it is down the floor's edge is square: beside a round one there would be gaps
        if 'round_corner' in v and any((x + a, y, z + b) in down for a, b in FLAT):
            G[x, y, z] = COPPER if v.startswith(COPPER) else SMOOTH
            log['square corners at the bridge'] += 1
    for x, z in ((-121, -137), (-123, -134)):                    # labyTrim_box01: the two copper bars on the wall between the doors
        lay([(x, z)], span(162, 166), COPPER)
    for x, z in ((-128, -135), (-124, -135), (-123, -137), (-124, -143)):                    # labyrinthPillar02, slim ones beside the doors
        for y in span(162, 166):
            G.setdefault((x, y, z), L + 'sky_smooth_wall')
    disk = disc(ROOM, 6.9)
    crisp(disk, disk, (167, 168), SMOOTH, CORNER)
    c, way = (-127.85, -138.8), (.894, .447)                     # labyBlock_CylinderHalf01: half a drum on the roof's inner side, flat towards the outside
    for x, z in disc(c, 5.9):
        if (x + .5 - c[0]) * way[0] + (z + .5 - c[1]) * way[1] <= .3:
            for y in span(169, 174):
                G[x, y, z] = SMOOTH


def bridge_cells(feet, into):
    """CenterTower_Geyser, the piece that comes down with the button: the round floor for the geyser and a quarter of a ring to it, one's feet on them at `feet`.
    Where the room's roof is, up there, the ring leaves it out; two columns more lead to the room's eastern door"""
    held = dict(G)
    G.clear()
    for x, z in disc(BEND, 10.7):
        r = far(x, z, BEND)
        if r > 7.9 and 0 <= bearing(x, z, BEND) <= 96 and far(x, z, ROOM) > 7:
            for y in (feet - 2, feet - 1):
                G[x, y, z] = COPPER if y == feet - 1 and (r > 9.8 or r < 8.8) else SMOOTH
    lay([(-120, -138), (-119, -138)], (feet - 2, feet - 1), SMOOTH)
    bowl(JET, 3.8, feet, 2.6)
    into.update(G)
    G.clear()
    G.update(held)
    return into


def bridge():
    """as it stands at first; RisingRoute lets it down (dream_lifts_70.py)"""
    for p, v in bridge_cells(UP, {}).items():
        G.setdefault(p, v)
    KEEP.update((x, y, z) for x, z in disc(BEND, 10.7) if far(x, z, BEND) > 7.9 and 0 <= bearing(x, z, BEND) <= 96 for y in span(UP, UP + 2))
    KEEP.update((x, y, z) for x, z in disc(JET, 2.2) for y in span(UP, 182))


def make_way():
    """no leaves where the bridge goes down, nor in one's way on it when it is down"""
    down = bridge_cells(DOWN, {})
    way = {(x, y, z) for x, y, z in down for y in span(y, y + UP - DOWN)} | {(x, y, z) for x, h, z in down if h == DOWN - 1 for y in span(DOWN, DOWN + 2)}
    way -= set(bridge_cells(UP, {}))
    for p in sorted(p for p in way if p in G and p not in kit.NEAR):
        assert any(w in G[p] for w in ('canopy', 'leaves', 'wisteria')), ('in the way of the bridge', p, G[p])
        del G[p]
        log["leaves out of the bridge's way"] += 1
        h = add(p, (0, -1, 0))
        while 'wisteria' in G.get(h, ''):                        # what hung from it
            del G[h]
            h = add(h, (0, -1, 0))


def stairs():
    """labyStairsSpiral_r1_90, two and a bit quarters each: half a block to a step, a stone rail on the inside, round the half drum they turn about"""
    for mid, a0, a1, feet in STAIRS:
        for x, z in disc(mid, 3.6):
            if far(x, z, M) > 11:
                for y in span(feet - 1, feet + (4 if feet == 147 else 7)):
                    if (x, y, z) not in kit.NEAR:
                        G[x, y, z] = SMOOTH
        for x, z in disc(mid, 9.6):
            d, a = far(x, z, mid), (bearing(x, z, mid) + 60) % 360 - 60
            if d < 3.6 or not a0 - 4 <= a <= a1 + 4 or far(x, z, M) <= 12.4:
                continue
            top = feet + .5 * np.clip(np.floor((a - a0) / (a1 - a0) * 12), 0, 12)
            y = int(np.floor(top))
            rail = d < 4.5 and a < a1 - 6
            if G.get((x, y - 1, z)) in (SMOOTH, COPPER) and top == y and not rail and a > a1 - 14:
                continue                                         # there it is level with the terrace
            for h in range(y - 1, y + (1 if rail else 0)):
                G[x, h, z] = SMOOTH
            for h in span(y + (1 if rail else 0), y + 3):
                G.pop((x, h, z), None)
            if top > y:
                G[x, y + (1 if rail else 0), z] = SMOOTH + '_slab[type=bottom]'
            KEEP.update((x, h, z) for h in span(y, y + 3))
            log['cells of stairs'] += 1


def way_in():
    """from the western terrace up through the gap in the wall to the broken floor inside"""
    ends = (-145, -144, -144, -142, -143, -143, -142, -141, -140, -141, -143)
    for i, z in enumerate(span(-149, -139)):
        for x in span(-147, ends[i]):
            for y in (159, 160, 161) if x < ends[i] else (160, 161):
                G[x, y, z] = SMOOTH
        for k, x in enumerate(span(-152, -148)):
            top = 319 + k                                        # in half blocks
            for y in span(158, top // 2 - 1):
                G[x, y, z] = SMOOTH
            G.pop((x, top // 2, z), None)
            if top % 2:
                G[x, top // 2, z] = SMOOTH + '_slab[type=bottom]'
        KEEP.update((x, y, z) for x in span(-153, -145) for y in span(159, 165))


def pillars():
    """labyrinthPillar01: SR2's in the southwest are half in the wall; a block further out here, so that one sees them"""
    crisp(disc((-144, -131.5), 2.7), [q for q in disc((-144, -131.5), 2.7) if far(*q, M) > 9.9], span(153, 155), SMOOTH, CORNER)
    for c, foot, top in (((-144, -131), 156, 167), ((-149, -151), 157, 167), ((-148, -134), 161, 172), ((-126, -138), 148, 156)):
        kit.post(c, foot, top)


# --- what grows ---

def garlands():
    """SR2's hanging vines, joint by joint: thick strands of leaves out to the buildings round the tower"""
    ropes = {}
    for p in kit.PARTS:
        m = re.search(r'Hanging Vine ?(?:\((\d)\))?/Vine Joints/Vine Joint (\d+)/', p['path'])
        if m:
            ropes.setdefault(m[1] or '0', {}).setdefault(int(m[2]), []).append([(a + b) / 2 for a, b in zip(p['lo'], p['hi'])])
    return {k: [np.mean(v[j], 0) for j in sorted(v)] for k, v in sorted(ropes.items(), key=lambda t: t[0] == '7')}


def hang(ropes):
    solid = np.array([p for p, v in G.items() if v in FULL])
    for name, points in ropes.items():
        for end in (0, -1):                                      # to the nearest wall, if there is one
            p = points[end]
            q = solid[np.argmin(((solid + .5 - p) ** 2).sum(1))] + .5
            if name == '7' and end == -1:
                leaves = np.array([p for p, v in G.items() if v in (PURPLE, VIOLET) and p[0] > -100]) + .5
                q = leaves[np.argmin(((leaves - p) ** 2).sum(1))]
            if np.linalg.norm(q - p) < 7:
                points = [q, *points] if end == 0 else [*points, q]
            else:
                log['garlands that wait for the next building'] += 1
                print('garland', name, 'ends in the air at', p.round(1))
        line = []
        for p, q in zip(points, points[1:]):
            for t in np.linspace(0, 1, 60):
                c = tuple(np.floor(p + t * (q - p)).astype(int).tolist())
                while line and sum(abs(i - k) for i, k in zip(c, line[-1])) > 1:                 # side by side, so that it hangs together
                    last = line[-1]
                    i = next(i for i in (1, 0, 2) if c[i] != last[i])
                    line.append(tuple(c[j] if j == i else last[j] for j in range(3)))
                if not line or c != line[-1]:
                    line.append(c)
        for i, c in enumerate(line):
            if c not in G and c not in KEEP:
                G[c] = PURPLE if i % 7 < 4 else VIOLET
        for i, c in enumerate(line):
            if i % 4 == 1 and G.get(c) in (PURPLE, VIOLET):
                kit.wisteria(c[0], c[1] - 1, c[2], random.choice((1, 1, 2, 3)))
        log['garlands'] += 1


def sand():
    """moundSand01b: the drifts on the gallery's floor and in the garden, with purple grass on them"""
    for (x0, z0), r in (((-120.5, -152.4), 3.6), ((-128.2, -150.4), 3.2), ((-132, -154.6), 4.4), ((-139, -155.4), 3.2), ((-128.5, -174), 2.4), ((-141, -164), 2.4)):
        lay([(x, z) for x, z in disc((x0, z0), r) if (x, 194, z) not in G and all(G.get((x + a, 193, z + b)) in (SMOOTH, COURSING, LILAC) for a in (-1, 0, 1) for b in (-1, 0, 1))], (193,), LILAC)
    lay([c for c in disc(GARDEN, 9.8) if (c[0], 176, c[1]) not in G and hull(*c) < 40], (175,), LILAC)
    lay([c for c in disc(NORTH, 4.2) if (c[0], 176, c[1]) not in G], (175,), LILAC)
    for mid, r, y in ((EAST, 4, 146), (FRONT, 3.4, 152), (WEST, 3.2, 158), (SOUTH, 4, 175)):
        lay([c for c in disc(mid, r) if G.get((c[0], y, c[1])) == SMOOTH and (c[0], y + 1, c[1]) not in G and far(*c, M) > 13.4], (y,), LILAC)


def plants():
    two = (PURPLE, VIOLET)
    kind = lambda p: p['path'].split('/Flora/')[1].split('/')[0]
    trunks = parts('labyTree01[abc]_LOD00')
    grown = {}
    for p in parts('labyTree01b?c?_leaves.*'):
        i = min(range(len(trunks)), key=lambda i: (kind(trunks[i]) != kind(p), np.linalg.norm(np.array(trunks[i]['mid']) - p['mid'])))
        grown.setdefault(i, []).append(p)
    for i, crowns in sorted(grown.items(), key=lambda t: -max(p['wide'] for p in t[1])):
        p, *more = sorted(crowns, key=lambda p: -p['wide'])
        wood = trunks[i]
        r, lo, hi = max(1.8, max(p['size'][0], p['size'][2]) / 2), int(round(p['lo'][1])), int(round(p['hi'][1])) - 1
        at = (int(np.floor(wood['mid'][0])), int(round(wood['lo'][1] + 1)), int(np.floor(wood['mid'][2])))
        shape, foot = kit.trunk(spot(at, r=3, up=3, down=3) or at, lo - at[1], 2 * r)
        if not foot:
            log['no place for a tree'] += 1
            print('no place for a tree', at)
            continue
        _, cells, _, tip = kit.SHAPES[shape]                     # the crown sits on the trunk's top, as near SR2's place as that lets it
        ends = [np.array((foot[0] + w[0] * tip[0] + w[1] * tip[2] + .5, foot[2] + w[2] * tip[0] + w[3] * tip[2] + .5)) for w in kit.TURN.values()]
        mid = np.array((p['mid'][0], p['mid'][2]))
        end = min(ends, key=lambda e: np.linalg.norm(e - mid))
        far_off = np.linalg.norm(mid - end)
        mid = end + (mid - end) * min(1, .5 * r / max(far_off, .01))
        top = foot[1] + max(c[1] for c in cells)
        lo = int(np.clip(lo, top - 2, top))
        kit.tree(shape, foot, tuple(mid.tolist()), r, lo, max(hi, top + 1, lo + 2), two)
        for q in more:                                           # the lower tufts of the same tree
            x, z = q['mid'][0] + mid[0] - p['mid'][0], q['mid'][2] + mid[1] - p['mid'][2]
            h, k = int(round(q['lo'][1])) + lo - int(round(p['lo'][1])), q['wide'] / 2
            tuft = [(i, y, j) for i, j in disc((x, z), k) for y in span(h, h + 2) if np.hypot(far(i, j, (x, z)) / k, (y - h - .8) / 2) < 1]
            if any(G.get(add(c, d)) in two for c in tuft for d in kit.SIX):
                for c in tuft:
                    kit.leaf(c, two[c[1] < h + 1])
    for (x, y, z), v in list(G.items()):                         # none through the glass
        if y >= 195 and v in two and (x, y, z) not in kit.NEAR and hull(x, z) > vault(y - 194) - 1.6:
            del G[x, y, z]
    for *_, ((x, y, z), (_, top, _), _) in [(0, p[1:]) for p in kit.check_pits.pits(G) if p[1][1] > 195]:       # a hole in a crown
        lay([(x, z)], span(y, top - 1), PURPLE)
    for p in parts('fieldsBush0[12].*'):
        kit.bush((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), p['wide'], COBALT)
    for p in parts('rockFields(Grp)?0[1-9].*'):
        kit.boulder('boulder_group' if 'Grp' in p['mesh'] and p['wide'] > 2.4 else 'pebbles' if 'Grp' in p['mesh'] else 'boulder', (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))))
    kit.vines(lambda p: 'Hanging Vine' not in p['path'] and '07' not in p['mesh'] and p['size'][1] > 1.6)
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


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .16 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(20)
    kit.EVERY[0] = True
    kit.measured(NAME)
    ropes = garlands()
    points = np.array([p for v in ropes.values() for p in v])
    for name in ('dream_entry_court', 'dream_main_court', 'dream_small_tower', 'dream_switch_hut'):
        kit.beside(name, lambda x, y, z: -160 < x < -108 and y > 140 and -182 < z < -122 or x > -190 and ((points - (x, y, z)) ** 2).sum(1).min() < 50)
    for p in kit.NEAR:
        del G[p]
    drums()
    gallery()
    terraces()
    room()
    bridge()
    kit.hollow()
    for p in [p for p in G if p in kit.NEAR]:                    # the main court's drum goes up to 147, its pillar under the garden to 161
        if kit.NEAR[p] in FULL or 'round_corner' in kit.NEAR[p]:
            assert p[1] <= 148 or p[1] == 161, ('in a building beside this one', p)
            log['cells left to the main court'] += 1
            del G[p]
        else:
            log["main court's leaves in the way"] += 1
    kept = {p: G[p] for p in G if p in kit.NEAR}
    G.update({**kit.NEAR, **kept})
    way_in()
    stairs()
    pillars()
    roof()
    KEEP.update(box((BUTTON[0], BUTTON[0] + 3), (162, 165), (BUTTON[2], BUTTON[2] + 3)))
    kit.no_pits(shut=False)
    hang(ropes)
    sand()
    plants()
    make_way()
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


def same(a, b):
    """the same block whatever the order of its properties"""
    cut = lambda s: (s.split('[')[0], frozenset(s.partition('[')[2].rstrip(']').split(',')))
    return cut(a) == cut(b)


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1])][:8])
    for name, start, goals in (('from the lowest terrace', (-120, 147, -138), {'the second': (-139, 153, -126), 'the third': (-155, 159, -144), 'the floor inside': (-145, 162, -144)}),
                               ('in the button\'s room', (-127, 162, -137), {'the button': (BUTTON[0], 162, BUTTON[2] + 4), 'the eastern door': (-121, 162, -141)}),
                               ('on its roof', (-122, 169, -134), {'the floor for the geyser': (-114, 169, -145)}),
                               ('in the garden', (-134, 176, -165), {'the northern bowl': (-134, 176, -174)}),
                               ('on the gallery', (-138, 194, -130), {'the far end': (-128, 194, -175), 'the middle': (-135, 194, -152)})):
        seen, lost = kit.reach(start)
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
            log[f"{name} one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY {name} to {what}'] += 1
    for a, b, start, goal in (("the main court's ring", 'the lowest terrace', (-110, 135, -139), (-121, 147, -139)), ("the small tower's foot", 'the second terrace', (-152, 143, -126), (-139, 153, -126)), ('the floor inside', "the button's room", (-145, 162, -144), (-128, 162, -139)),
                              ("the button's room", 'its roof', (-128, 162, -139), (-122, 169, -134)), ('the bridge', 'the garden', (-114, 169, -145), (-123, 176, -161)),
                              ('the garden', 'the south balcony', (-134, 176, -152), (-133, 176, -131)), ('the garden', "the tree's crown", (-134, 176, -161), (-128, 185, -162)),
                              ("the tree's crown", 'the gallery', (-128, 186, -162), (-133, 194, -152))):
        log[f'flight from {a} to {b}: {fly(start, goal)} blocks'] += 1
    held, up, down = dict(G), bridge_cells(UP, {}), bridge_cells(DOWN, {})      # after the button
    jet = [(int(np.floor(JET[0])) + a, int(np.floor(JET[1])) + b) for a in (-1, 0, 1) for b in (-1, 0, 1)]
    assert all((x, y - UP + DOWN, z) in down for x, y, z in up) and len(up) == len(down)
    assert all(same(G[p], v) for p, v in up.items()), 'the bridge does not stand there'
    for p in up:
        del G[p]
    for p in [p for p in G if p[1] == UP and (p[0], UP - 1, p[2]) in up]:       # pebbles
        del G[p]
    assert not [p for p in down if p in G], ('something where the bridge comes down', [(p, G[p]) for p in down if p in G][:6])
    G.update(down)
    assert not [(x, y, z) for x, z in jet for y in span(DOWN, DOWN + 22) if (x, y, z) in G], 'something over the geyser'
    taken = [p for p in box((BUTTON[0], BUTTON[0] + 3), (162, 163), (BUTTON[2], BUTTON[2] + 3)) if p in G]
    assert not taken, ('in the button', taken)
    seen, lost = kit.reach((-127, 162, -137))
    near = [q for q in seen if abs(q[0] - jet[4][0]) < 3 and abs(q[2] - jet[4][1]) < 3 and q[1] == DOWN]
    assert near and any(q not in lost for q in near), "no way from the button's room to the geyser and back"
    log["bridge down: one can walk from the button to the geyser and back"] += 1
    log[f"bridge down: flight from the geyser to the garden after a throw of 14: {fly((jet[4][0], DOWN + 14, jet[4][1]), (-123, 176, -161), 1)} blocks"] += 1
    G.clear()
    G.update(held)
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    jet = (int(np.floor(JET[0])), 169, int(np.floor(JET[1])))
    return {
        'sr2_cell': 'zoneLabyrinthDreamland/cellSkyBridges_CentralTower',
        'build_note': 'scripts/sr2/dream_central_tower_70.py。站在主庭院（第 6 棟）的圓筒頂上，圓心一樣，從 y 148 接上去，裡面上下相通；花園底下接主庭院那根柱子（柱頂 161）。腳高：三個露台 147、153、159，裡面的斷地板和開關室 162，噴泉橋 169（按鈕按下後降到 162，兩種狀態見 scripts/sr2/dream_lifts.json），花園和南陽台 176，頂樓 194。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。先放主庭院、入口庭院、小塔 A、開關小屋，再放這一棟（長藤蔓搭在它們的牆上）。',
        'joints': {'下': '主庭院圓筒的牆頂 y 147。走法在外面：主庭院外圈（腳高 135）飛 12 格到東邊的露台 147。兩棟的圓筒裡面相通，但是中間沒有落腳處，從裡面飛不上來。',
                   '西': '小塔 A 的底（腳高 143）飛到南邊的露台 153。', '北': '兩條長藤蔓伸到小庭院（第 11 棟），蓋那一棟時要有牆讓它們搭著。',
                   '上下': '162 → 169 → 176 → 花園那棵樹的樹冠 → 194，每段不超過 12 格（JetpackBoosterItem.BASE_CLIMB）。'},
        'mechs': [
            {'kind': 'labyrinth_floor_button（地面圓按鈕）', 'sr2_node': 'Constructs/labySwitchSimple_0', 'at': BUTTON, 'sr2_centre_mod': [-123.0, 161.9, -139.6], 'facing': 'north',
             'block': 'mcslime:labyrinth_floor_button[facing=north,press=up]', 'cells': '4×4 一層，上面中間 2×2，共 20 格一起放；mod／struct 是西北下角（part=x+4z，上層 16+(x-1)+2(z-1)）。',
             'middle_mod': [BUTTON[0] + 2, BUTTON[1], BUTTON[2] + 2], 'flag': 'switch:dream_central_tower_bridge',
             'links_to': f'彎橋、圓台和噴泉（Constructs/CenterTower_Geyser）往下降 {UP - DOWN} 格，降到這一間的門口。', 'flag_note': '推測：SR2 的檔案沒寫按鈕開什麼，錄影裡也沒有拍到；同一個場景間裡只有這一組會動。'},
            {'kind': 'labyrinth_geyser_small（小噴泉）', 'skip_on_map': True, 'placed_by': f'RisingRoute（Sink）：腳高 {UP}，按鈕按下後跟著圓台降到 {DOWN} 才開始噴。放進地圖時不要另外放。', 'sr2_node': 'Constructs/CenterTower_Geyser/labyGeyser', 'at': jet, 'sr2_centre_mod': [-113.8, 169.4, -147.2],
             'block': 'mcslime:labyrinth_geyser_small[cell=4,patina=false]', 'cells': '3×3 一起放：dx、dz 各 -1..1，cell=(dz+1)*3+(dx+1)。', 'links_to': f'一般小噴泉推 21.7 格，從 {DOWN} 到得了花園（176）；要 14 格以上。'}],
        'not_built': {'寶箱': node('/nodeCrate'), '史萊姆生成點': node('/nodeSlime'), '穩定場 StabilizingFieldSpawner（球，直徑 2.8）': node('StabilizingFieldSpawner'), '危險告示牌 objSign01': node('objSign01')},
        'decor': {'先用代替品的': '長藤蔓用紫色葉子一格一格接起來，SR2 是連續的粗藤；牆上碎掉的石塊 labyBlock_debris 沒放'}}


def main():
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
