"""Terrarium 13, the jungle playroom (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_TheJunglePlayroom) at 70%: the open court north of the jungle
building. In the west cliffs with a round tower on them, in the north-west the great glass wall in its wavy stone frame, in the north-east the hollow front with
two arches, the slimes' heads in their round frames, a second wavy window over them, in the south-east the iced cliff with the lit show case.

SR2's stone arcs and blocks and its bronze trims come one by one from terr_play_stones.json and terr_play_trims.json. The two straight walls stand 27.3
degrees askew there and 26.6 here (two cells to one), so that their parts repeat; the arches' walls stand square and at 45 degrees.

Run from the root of the repo, after building 12: python -I scripts/sr2/terr_play_70.py
"""
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import terr_hall_70 as hall
import terr_weeds_70 as weeds
from dream_kit import G, LOG_ as log, MOSS, ROCK, SMOOTH
from stone_measure import ARCS, BLOCKS
from terr_gazebo_70 import LIGHT, SLAB
from terr_hall_70 import TUFT, X, Z, parts
from terr_wall_70 import UP

NAME = 'terr_play'
FEET = 143
load = lambda kind: json.load(open(f'{kit.HERE}/{NAME}_{kind}.json', encoding='utf-8'))
R5 = 5 ** .5
E_ALONG, E_OUT = np.array([1, 0, 2]) / R5, np.array([-2, 0, 1]) / R5                          # the north-east wall: along it to the south-east, out into the court
W_ALONG, W_OUT = np.array([2, 0, -1]) / R5, np.array([1, 0, 2]) / R5                          # the north-west wall: along it to the north-east, out into the court
CORNER = np.array([437.3, 0, -97.2])
CF, RF, A0, A1 = np.array([426.6, 0, -72.5]), 22.2, -78, 13                                   # the hollow front: middle, radius, from and to
ROOF = 171                                                                                   # its top
ARCH1, N1 = np.array([440.2, 0, -88.8]), np.array([-1, 0, 1]) / 2 ** .5                       # the two arches: middle of the wall in them, the way they look
ARCH2, N2 = np.array([448.0, 0, -74.0]), np.array([-1., 0, 0])
BASTION, RB = np.array([420.2, 0, -100.1]), 15.65                                             # the planted bastion before the north-west wall
TOWER, RT = np.array([393.4, 0, -62.6]), 6.9
ICE, SNOW = 'mcslime:labyrinth_glacier_ice', 'mcslime:sr2_snow'
HARD = {*kit.FULL, ICE, SNOW}
unit = trim.unit


def turn(deg):
    c, s = np.cos(np.radians(deg)), np.sin(np.radians(deg))
    return np.array([[c, 0, -s], [0, 1, 0], [s, 0, c]])


def bearing(v):
    return np.degrees(np.arctan2(v[2], v[0]))


SNAP = turn(bearing(E_OUT) - bearing(np.array([-.8886, 0, .4587])))
CASE, CR = CORNER + SNAP @ (np.array([461.9, 0, -61.4]) - CORNER), 5.0                      # the show case's round corner
GROUPS = ((ARCH1, np.array([440.3, 0, -88.6]), turn(bearing(N1) - bearing(np.array([-.64, 0, .768])))),
          (ARCH2, np.array([447.8, 0, -74.0]), turn(bearing(N2) - bearing(np.array([-.996, 0, .087])))))


def set_straight(t):
    """that stone or trim in our frame: with the wall it stands in"""
    at, M = np.array(t['at'], float), np.array(t['m'], float)
    flat = [unit(c) for c in M.T if abs(unit(c)[1]) < .3]
    if re.search(r'archway|pillar1', t['path']):
        new, old, R = GROUPS[int(at[2] > -82)]
        return dict(t, at=(new + R @ (at - old)).tolist(), m=(R @ M).tolist())
    if at[0] > 394 and any(abs(abs(c @ np.array([-.8886, 0, .4587])) - k) < .02 for c in flat for k in (1,)) or at[0] > 394 and any(abs(abs(c @ np.array([.4587, 0, .8886])) - 1) < .02 for c in flat):
        return dict(t, at=(CORNER + SNAP @ (at - CORNER)).tolist(), m=(SNAP @ M).tolist())
    return dict(t, at=at.tolist(), m=M.tolist())


STONES, TRIMS = [set_straight(t) for t in load('stones')], [set_straight(t) for t in load('trims')]
snap = lambda x, z: CORNER + SNAP @ (np.array([x, 0, z]) - CORNER)
E0, W0 = float(snap(444.25, -85.15) @ E_OUT), float(snap(421.7, -88.7) @ W_OUT)               # where the two walls' planes lie


def far(p, c):
    return np.hypot(p[0] - c[0], p[2] - c[2])


def corners(x, z):
    return [np.array([a, 0, b]) for a in (x + .01, x + .99) for b in (z + .01, z + .99)]


def solid_at(p):
    return G.get(tuple(int(v) for v in np.floor(p))) in HARD


# --- stone after SR2's pieces ---

LAP = .025                                                                                   # how far the pieces of one stone go into each other, so that no seam shows the sky


def chunk(m, axes, half, mat='stone', seen=(1, 1, 1, 1, 1, 1)):
    """a box in pieces of less than two blocks; what lies inside it or against the rock is not drawn"""
    n = [max(1, int(np.ceil(h * 2 / 1.92))) for h in half]
    h = np.array([a / k for a, k in zip(half, n)])
    lap = np.array([LAP if k > 1 else .006 for k in n])
    for i in np.ndindex(*n):
        c = m + sum(axes[k] * h[k] * (2 * i[k] + 1 - n[k]) for k in range(3))
        faces = []
        for k in range(3):
            for s in (-1, 1):
                edge = i[k] == (0 if s < 0 else n[k] - 1)
                q = c + axes[k] * s * (h[k] + .2)
                faces.append(int(bool(edge and seen[2 * k + (s > 0)]) and not all(solid_at(q + axes[(k + 1) % 3] * h[(k + 1) % 3] * u * .8 + axes[(k + 2) % 3] * h[(k + 2) % 3] * v * .8) for u in (-1, 1) for v in (-1, 1))))
        if any(faces):
            trim.box(c, axes[0], axes[1], axes[2], h + lap, mat, order(axes, faces))


def order(axes, faces):
    """trim.box turns its middle direction round when the three are left-handed; the faces go by `across`, so nothing changes"""
    return tuple(faces)


def stone_arc(t):
    c, r0, r1, deg = ARCS[t['kind']]
    at, (A, B, C) = np.array(t['at']), np.array(t['m']).T
    n = np.linalg.norm
    k = (n(A) + n(C)) / 2
    mid, d, high = at + A * c + B * 3, B / n(B), 6 * n(B)
    wide, R1, R0 = (r1 - r0) * k, r1 * k, r0 * k
    bands, layers = max(1, int(np.ceil(wide / 1.94))), max(1, int(np.ceil(high / 1.9)))
    rad = np.radians(deg)
    angle = np.linspace(0, rad, max(3, round(rad * R1 / 1.75)) + 1)
    ray = lambda a: -A / n(A) * np.cos(a) - C / n(C) * np.sin(a)
    for i in range(bands):
        rr = R0 + wide * (i + .5) / bands
        for a, b in zip(angle, angle[1:]):
            p, q = mid + ray(a) * rr, mid + ray(b) * rr
            out = ray((a + b) / 2)
            long = n(q - p) / 2 * (1 + wide / bands / 2 / rr) + 2 * LAP
            for j in range(layers):
                m = (p + q) / 2 + d * high * ((j + .5) / layers - .5)
                seen = [0, 0, i == 0, i == bands - 1, j == 0, j == layers - 1]
                half = (long, wide / bands / 2 + (.012 if bands > 1 else 0), high / layers / 2 + (.02 if layers > 1 else 0))
                for f, v in ((2, -out * half[1]), (3, out * half[1]), (4, -d * half[2]), (5, d * half[2])):
                    seen[f] = int(seen[f] and not solid_at(m + v * 1.25))
                if any(seen):
                    trim.box(m, q - p, out, d, half, 'stone', seen)
    for a, s in ((0, -1), (rad, 1)):                                                         # its two ends, as thin plates
        out = ray(a)
        way = unit(ray(a + s * .02) - out)
        if not solid_at(mid + out * (R0 + R1) / 2 + way * .4):
            chunk(mid + out * (R0 + R1) / 2 - way * .1, (out, d, way), (wide / 2, high / 2, .1), 'stone', (0, 0, 0, 0, 0, 1))
    log['stone arcs'] += 1


def stone_block(t):
    w, h, dp = BLOCKS[t['kind']]
    at, M = np.array(t['at']), np.array(t['m'])
    size = np.linalg.norm(M, axis=0)
    axes = [M[:, k] / size[k] for k in range(3)]
    chunk(at + M[:, 1] * h / 2, axes, (w * size[0], h / 2 * size[1], dp * size[2]))
    log['stone blocks'] += 1




def is_front(t):
    return '/stoneWall' in '/' + t['path'] or t['kind'].startswith('A_') and np.linalg.norm(np.array(t['m'])[:, 0]) > 1.1


def stones(all_=STONES, skip=is_front):
    for t in all_:
        at, M = np.array(t['at']), np.array(t['m'])
        if t['kind'] in ARCS:
            c, r0, r1, _ = ARCS[t['kind']]
            top = (at + M @ np.array([c, 3, 0]))[1] + 3 * abs(M[1, 1])
            if skip(t):
                continue
            if abs(unit(M[:, 1])[1]) > .99 and top < 143.8:
                paving(at, M, t['kind'])
                continue
            stone_arc(t)
        elif not (t['kind'] == 'Cube02' and 'Solid Filler' in t['path']):
            stone_block(t)


def paving(at, M, kind):
    """a ring of broad slabs in the grass"""
    c, r0, r1, deg = ARCS[kind]
    A, C, k = unit(M[:, 0]), unit(M[:, 2]), np.linalg.norm(M[:, 0])
    m = at + M[:, 0] * c
    m[1] = FEET + .04
    n = max(3, round(np.radians(deg) * r1 * k / 1.9))
    for i in range(n):
        for j, (a, b) in enumerate(((0, .48), (.52, 1))):
            f, g = r0 * k + (r1 - r0) * k * a, r0 * k + (r1 - r0) * k * b
            v = np.radians(deg) * (i + .5) / n
            d = -A * np.cos(v) - C * np.sin(v)
            trim.box(m + d * (f + g) / 2, np.cross(UP, d), d, UP, (np.radians(deg) * (f + g) / 2 / n / 2 - .06, (g - f) / 2, .06), 'stone', (1, 1, 1, 1, 0, 1))


def slabs():
    """the loose slabs of the old path"""
    for p in parts(r'decoRuinBlockPath0\d(_0)?', lambda p: p['mid'][1] < 144.2 and max(p['size']) > 1.6):
        a = random.uniform(0, 3.1)
        d = np.array([np.cos(a), 0, np.sin(a)])
        trim.box(np.array([p['mid'][0], FEET + .05, p['mid'][2]]), d, np.cross(UP, d), UP, (.8, .55, .07), 'stone', (1, 1, 1, 1, 0, 1))


# --- the ground ---

def ground():
    """SR2's cliffs, the ice on them"""
    P = json.load(open(f'{kit.HERE}/{NAME}_parts.json', encoding='utf-8'))
    rings = [i for i, p in enumerate(P) if 'labyBlock' in p['mesh'] or p['mesh'].startswith('rockFields')]
    rock = kit.rocks(NAME, rings)
    front = lambda x, z: any(far(q, CF) > RF - .3 and A0 < bearing(q - CF) < A1 for q in corners(x, z))
    for (x, y, z), v in rock.items():
        if y >= 138 and not (front(x, z) and y < ROOF and z < -69) and not show(x, y, z):
            G[x, y, z] = v
    spans = np.load(f'{kit.HERE}/{NAME}_ice.npz')['spans'].astype(int)
    cold = {}
    for x, z, y0, y1, k in spans:
        for y in range(y0, y1):
            if k != 2 and y >= 143 and z < -52 and not show(x, y, z):                        # further south: building 15's
                cold[x, y, z] = SNOW if k == 1 else ICE
    for _ in range(2):                                                                       # no single cells
        cold = {p: v for p, v in cold.items() if sum(kit.add(p, d) in cold or kit.add(p, d) in G for d in kit.SIX) > 2 and sum(kit.add(p, d) in cold for d in kit.SIX) > 1}
    G.update(cold)
    log['ice'] = len(cold)


def show(x, y, z):
    """in the lit show case"""
    p = np.array([x + .5, 0, z + .5])
    return 175 <= y < 181 and x > 451 and z > -73 and p @ E_OUT - CASE @ E_OUT < CR + .7 and p @ E_ALONG - CASE @ E_ALONG < CR + .7 and p @ E_OUT - CASE @ E_OUT > -7


def beds():
    """the planted steps behind the round stone walls"""
    for x in range(396, 440):
        for z in range(-101, -52):
            q = corners(x, z)
            wall = min(p @ W_OUT for p in q) - W0
            if wall > .2 and max(far(p, BASTION) for p in q) < RB - .35 and x > 411:          # the bastion
                for y in range(138, 152):
                    G[x, y, z] = MOSS if y == 151 else ROCK
            c = np.array([400.3, 0, -71.8])
            if max(far(p, c) for p in q) < 11.9 and z > -74 and x > 399:                     # below the cliffs
                for y in range(138, 145):
                    G.setdefault((x, y, z), MOSS if y == 144 else ROCK)
            if wall < 0 and wall > -4 and 403 < x < 437:                                     # below the glass
                for y in range(138, 154):
                    G[x, y, z] = MOSS if y == 153 else ROCK
    for y in range(FEET, 149):                                                               # the bastion's own face, a little behind its stone bands
        for i in range(48):
            a = (i + .5) * 7.5
            d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
            m = BASTION + d * (RB - .25) + UP * (y + .5)
            if 45 < a < 118 and not solid_at(m + d * .5):
                trim.box(m, np.cross(UP, d), UP, d, (RB * np.tan(np.radians(3.75)), .5, .0625), 'wall60', (0, 0, 0, 0, 0, 1))


def court(start=(414, -53), area=(388, 462, -108, -38), before=('terr_jungle', 'terr_secrets', 'terr_weeds')):
    """grass wherever one can stand between all this"""
    taken = set().union(*(hall.built(n) for n in before))
    free = lambda x, z: all((x, y, z) not in taken and G.get((x, y, z)) not in HARD for y in (143, 144))
    todo, seen = [start], {start}
    while todo:
        x, z = todo.pop()
        for a, b in kit.FLAT:
            q = x + a, z + b
            if q not in seen and free(*q):
                if not (area[0] < q[0] < area[1] and area[2] < q[1] < area[3]):
                    log['the court leaks'] += 1
                    continue
                seen.add(q)
                todo.append(q)
    for x, z in seen:
        for y in range(138, FEET):
            if (x, y, z) not in taken:
                G.setdefault((x, y, z), MOSS if y == FEET - 1 else ROCK)
    log['court'] = len(seen)
    return seen


# --- the hollow front ---

def in_arch(p, y, c, n, more=0.0):
    s = abs((p - c) @ np.cross(UP, n))
    return np.hypot(s, max(0, y - 154)) < 5.5 + more


def front():
    for x in range(425, 460):
        for z in range(-104, -60):
            q = corners(x, z)
            r = [far(p, CF) for p in q]
            a = bearing(np.array([x + .5, 0, z + .5]) - CF)
            if not A0 < a < A1 + 4:
                continue
            for y in range(138, ROOF):
                if min(r) > RF + .02 and max(r) < RF + 5:
                    G[x, y, z] = MOSS if y == ROOF - 1 else SMOOTH
                elif max(r) < RF + 5 and y < 160:
                    for c, n in ((ARCH1, N1), (ARCH2, N2)):
                        if max((p - c) @ n for p in q) < .02 and min(r) > RF - 3 and all(in_arch(p, h, c, n) for p in q for h in (y, y + 1)):
                            G[x, y, z] = SMOOTH
    side = 2 * RF * np.tan(np.pi / 72)
    for i in range(72):                                                                      # the hollow face itself
        a = i * 5 - 177.5
        if A0 < a < A1:
            d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
            m = CF + d * (RF - .0625)
            for y in range(FEET, ROOF):
                if not any(in_arch(m, y + .5, c, n, -.8) and (m - c) @ n < .3 for c, n in ((ARCH1, N1), (ARCH2, N2))) and not solid_at(m + UP * (y + .5) - d * .4):
                    trim.box(m + UP * (y + .5), np.cross(UP, d), UP, -d, (side / 2, .5, .0625), 'wall70', (0, 0, 0, 0, 0, 1))
    for y, r, wide, high in ((158.4, RF - .25, 1.1, 2.8), (169.7, RF - .15, 1.0, 2.7), (143.3, RF - .2, .7, 1.0)):      # cornices and foot
        for a0, a1 in ((A0, A1),) if y > 150 else ((A0, -62), (-33, -18)):
            trim.arc(CF + UP * y, X * r, Z * r, UP, a0, a1, wide, high, 'stone', step=1.8)
    s2 = 2 ** .5
    for i in range(-8, 8):                                                                   # the wall in the slanted arch
        t = np.cross(UP, N1)
        m = ARCH1 + t * (i + .5) * s2 / 2 + N1 * .0625
        for y in range(FEET, 160):
            if in_arch(m, y + .5, ARCH1, N1):
                trim.box(m + UP * (y + .5), t, UP, N1, (s2 / 4, .5, .0625), 'wall70', (0, 0, 0, 0, 0, 1))


CAPS = ((436.2, -92.0, 152.8, 154.0, 1), (444.6, -85.0, 152.8, 154.0, 1), (447.35, -79.35, 152.8, 154.0, 2), (448.35, -68.4, 152.8, 154.0, 2), (393.4, -47.5, 153.1, 157.3, 0))


def drum(p, r, y0, y1):
    for k in range(4):
        d = np.array([np.cos(k * np.pi / 4), 0, np.sin(k * np.pi / 4)])
        chunk(np.asarray(p) + UP * (y0 + y1) / 2, (d, np.cross(UP, d), UP), (r * .924, r * .383, (y1 - y0) / 2), 'stone', (1, 1, 0, 0, 1, 1))


def capsule(m, t, n, half, r, flat='stem'):
    """a window: green behind, a bronze ring round it"""
    k = max(1, int(np.ceil(half / .9)))
    for i in range(k):
        trim.box(m + n * .08 + UP * half * ((2 * i + 1) / k - 1), t, UP, n, (r * .96, half / k, .06), flat, (0, 0, 0, 0, 0, 1))
    for s in (-1, 1):
        for k in range(4):
            a, b = k * np.pi / 4, (k + 1) * np.pi / 4
            w = r * np.cos((a + b) / 2 - np.pi / 2) if k in (0, 3) else r * .72
            trim.box(m + n * (.07 + .004 * k) + UP * s * (half + r * (.18 if k in (0, 3) else .5)), t, UP, n, (w if k in (1, 2) else r * .93, r * (.19 if k in (0, 3) else .48), .06), flat, (0, 0, 0, 0, 0, 1))
        trim.arc(m + n * .16 + UP * s * half, t * r, UP * s * r, n, 0, 180, .26, .3, 'copper', step=.55)
        trim.bar(m + n * .16 + t * s * r - UP * half, m + n * .16 + t * s * r + UP * half, n, .26, .3, 'copper', step=1.4)


def windows():
    for c, n in ((ARCH1, N1), (ARCH2, N2)):
        t = np.cross(UP, n)
        for s in (-1.75, 1.75):
            capsule(c + t * s + UP * 147.9 + n * .13 * (c is ARCH1), t, n, 2.35, .85)
    for x, y, z in ((443.35, 180.2, -84.5), (445.3, 181.1, -80.9), (447.05, 181.9, -77.5), (449.0, 182.4, -73.8)):
        p = snap(x, z)
        p = p + E_OUT * (E0 - p @ E_OUT) + UP * y
        capsule(p + E_OUT * .13, E_ALONG, E_OUT, .45, .42)


# --- the two straight walls ---

def covered(s, y, along, out, base):
    """whether a stone of SR2's lies before that point of a wall"""
    p = along * s + out * base + UP * y
    for t in STONES:
        at, M = np.array(t['at']), np.array(t['m'])
        n = unit(M[:, 1])
        if t['kind'] in ARCS:
            if abs(n @ out) < .97:
                continue
            c, r0, r1, deg = ARCS[t['kind']]
            q = np.linalg.solve(M, p - at) - np.array([c, 0, 0])
            r = np.hypot(q[0], q[2])
            if r0 <= r <= r1 and 0 <= np.degrees(np.arctan2(-q[2], -q[0])) <= deg and abs(q[1] - 3) < 8:
                return True
        else:
            w, h, dp = BLOCKS[t['kind']]
            axes = [abs(unit(M[:, k]) @ out) for k in range(3)]
            if max(axes) < .97:
                continue
            q = np.linalg.solve(M, p - at)
            over = [abs(q[0]) / w, abs(q[1] - h / 2) / (h / 2), abs(q[2]) / dp]
            k = int(np.argmax(axes))
            if all(o <= 1 for j, o in enumerate(over) if j != k) and over[k] < 4:
                return True
    return False


def mask(along, out, base, s0, s1, y0, y1, more=lambda s, y: False, k=.4):
    """the glass of a wall: what no stone covers and no way leads to from outside"""
    S, Y = np.arange(s0, s1, k), np.arange(y0, y1, k)
    shut = np.array([[more(s, y) or covered(s, y, along, out, base) for y in Y] for s in S])
    from scipy import ndimage
    part, n = ndimage.label(~shut)
    edge = set(part[0]) | set(part[-1]) | set(part[:, -1])
    glass = ~shut & ~np.isin(part, list(edge))
    if os.environ.get('PLAY_MASK'):
        from PIL import Image
        Image.fromarray(np.where(glass, 200, np.where(shut, 90, 255)).astype(np.uint8).T[::-1]).resize((len(S) * 5, len(Y) * 5), 0).save(os.environ['PLAY_MASK'] + f'mask_{int(s0)}.png')
    near = ndimage.binary_dilation(glass, iterations=1)
    return lambda s, y: any(near[int((a - s0) / k), int((b - y0) / k)] for a in (s - .4, s, s + .4) for b in (y - .35, y, y + .35) if s0 <= a < s1 - k and y0 <= b < y1 - k)


def opening(s, y, more=0.0):
    """the round-topped opening of the show case in the north-east wall"""
    return y > 175 and np.hypot(min(0, s - snap(453.9, -64.4) @ E_ALONG), y - 175.3) < 9.6 + more


def walls():
    step = R5 / 2
    s0, s1 = snap(400, -79) @ W_ALONG, CORNER @ W_ALONG + 1
    s0 = np.floor(s0 / step) * step
    glass = mask(W_ALONG, W_OUT, W0, s0 - 2, s1 + 3, 150, 204, lambda s, y: y < 154.6)
    n = 0
    for i in range(int((s1 - s0) / step) + 1):
        s = s0 + (i + .5) * step
        for y in range(154, 200):
            if glass(s, y + .5):
                trim.pane(W_ALONG * s + W_OUT * W0 + UP * (y + .5), W_ALONG, UP, W_OUT, step, 1.0)
                n += 1
    s0, s1 = CORNER @ E_ALONG - 3, snap(458, -61) @ E_ALONG
    s0 = np.floor(s0 / step) * step
    end = snap(454.2, -66.4) @ E_ALONG
    glass = mask(E_ALONG, E_OUT, E0 - .6, s0 - 3, s1 + 6, 184, 214, lambda s, y: y < 187 or s > end + 2.2 and y < 201)
    for i in range(int((s1 - s0) / step) + 1):
        s = s0 + (i + .5) * step
        for y in range(186, 212):
            if glass(s, y + .5):
                trim.pane(E_ALONG * s + E_OUT * (E0 - .6) + UP * (y + .5), E_ALONG, UP, E_OUT, step, 1.0)
                n += 1
        if s < snap(454.0, -67.5) @ E_ALONG:                                                 # the stone wall with the small windows
            for y in range(ROOF, 186):
                m = E_ALONG * s + E_OUT * (E0 + .0625) + UP * (y + .5)
                if not solid_at(m + E_OUT * .4) and not opening(s, y + .5):
                    trim.box(m, E_ALONG, UP, E_OUT, (step / 2, .5, .0625), 'wall70', (0, 0, 0, 0, 0, 1))
    for x in range(430, 462):
        for z in range(-106, -60):
            d = [p @ E_OUT - E0 for p in corners(x, z)]
            s = np.array([x + .5, 0, z + .5]) @ E_ALONG
            if max(d) < .02 and min(d) > -3.2 and s0 < s < snap(454.0, -67.5) @ E_ALONG:
                for y in range(ROOF - 1, 186):
                    if not opening(s, y + .5, .6):
                        G[x, y, z] = SMOOTH
    log['panes'] = n


def tower():
    """the round tower on the western cliffs"""
    for x in range(384, 404):
        for z in range(-77, -52):
            r = max(far(p, TOWER) for p in corners(x, z))
            if r < RT - .05:
                for y in range(166, 186):
                    G[x, y, z] = SMOOTH
            if max(far(p, np.array([392.3, 0, -65.65])) for p in corners(x, z)) < 7.0:
                for y in range(185, 189):
                    G[x, y, z] = SMOOTH
    n = 32
    for i in range(n):
        a = (i + .5) * 2 * np.pi / n
        d = np.array([np.cos(a), 0, np.sin(a)])
        for y in range(160, 186):
            m = TOWER + d * (RT + .0625) + UP * (y + .5)
            if not solid_at(m + d * .5):
                trim.box(m, np.cross(UP, d), UP, d, (RT * np.tan(np.pi / n), .5, .0625), 'wall70', (0, 0, 0, 0, 0, 1))
    c = np.array([392.3, 0, -65.65])
    for r0, r1, y0, y1 in ((8.6, 10.2, 189.0, 189.5), (8.6, 10.2, 191.1, 191.6)):            # the railing: two bars and round-topped gaps between posts
        trim.arc(c + UP * (y0 + y1) / 2, X * 9.6, Z * 9.6, UP, -62, 92, .8, y1 - y0, 'stone', step=1.5)
    for a in np.arange(-60, 92, 8.0):
        d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
        trim.box(c + d * 9.6 + UP * 190.3, UP, np.cross(UP, d), d, (.8, .32, .3), 'stone', (0, 0, 1, 1, 1, 1))


def ruins():
    """the broken arch over the path, the low wall in the west"""
    d = unit(np.array([.69, 0, .73]))
    for c in ((420.9, 152.35, -64.9), (416.3, 152.35, -70.4)):
        chunk(np.array(c), (d, np.cross(UP, d), UP), (4.4, .9, .55))
    for p, y in (((423.6, 0, -62.2), 152.2), ((423.2, 0, -60.0), 152.3)):
        chunk(np.array(p) + UP * y, (unit(np.array([.7, .1, .7])), np.cross(UP, d), UP), (1.2, .8, .5))
    chunk(np.array([391.4, 144.2, -47.0]), (Z, X, UP), (5.8, .4, .75))
    for x, z, y0, y1, _ in CAPS:
        drum((x, 0, z), 1.75, y0, y1)


def bronze():
    for i, t in enumerate(TRIMS):
        if t['kind'].startswith('ring') and np.array(t['at'])[1] < 155:                       # round the capitals: see CAPS
            continue
        a, b = trim.ends(t)
        t = dict(t)
        if max(a[1], b[1]) < 153.5 and min(a[1], b[1]) < 140 and abs(a[1] - b[1]) > 10:       # the pillars' long rods end in the ground
            m = (a + b) / 2
            n = N1 if m[2] < -82 else N2
            foot = np.array([a[0], 0, a[2]]) + n * .22
            trim.bar(foot + UP * FEET, foot + UP * 153, n, .4, .44, 'copper', step=1.6)
            continue
        trim.sr2(t)
    for x, z, y0, y1, k in CAPS:
        if k:
            for y, r in ((152.9, 1.95), (153.9, 2.05)):
                trim.arc(np.array([x, y, z]), X * r, Z * r, UP, 0, 360, .34, .4, 'copper', step=1.0)


def case():
    """the lit show case in the iced cliff: bent glass at its corner"""
    c, r = CASE, CR
    a0, a1 = bearing(E_OUT), bearing(E_ALONG)
    a1 = a1 if a1 > 0 else a1 + 360
    A = np.radians(np.linspace(a1, a0, 6))
    for a, b in zip(A, A[1:]):
        d = np.array([np.cos((a + b) / 2), 0, np.sin((a + b) / 2)])
        for y in range(175, 181):
            trim.pane(c + d * r + UP * (y + .5), np.cross(UP, d), UP, d, 2 * r * np.tan(abs(b - a) / 2), 1.0)
    for foot, way, long in ((c + E_OUT * r, -E_ALONG, 10), (c + E_ALONG * r, -E_OUT, 8)):
        o = E_OUT if way @ E_ALONG else E_ALONG
        for i in range(long):
            for y in range(175, 181):
                trim.pane(foot + way * (i + .5) * R5 / 2 + UP * (y + .5), way, UP, o, R5 / 2, 1.0)


KIND = {'01': 'laughing', '02': 'smiling', '03': 'sleeping', '04': 'startled'}


def discs():
    """the backs of the round frames the heads look out of"""
    for c, n, r in ((np.array([438.9, 163.6, -91.9]), unit(np.array([-.53, 0, .85])), 3.4), (snap(445.6, -82.1) + UP * 169.8, E_OUT, 6.2), (snap(448.6, -75.7) + UP * 172, E_OUT, 3.4)):
        t = np.cross(UP, n)
        for k in range(4):
            a = k * np.pi / 4
            d = t * np.cos(a) + UP * np.sin(a)
            chunk(c - n * (.5 + .01 * k), (d, np.cross(n, d), n), (r, r * .414, .2), 'stone', (0, 0, 0, 0, 0, 1))


def statues():
    for p in parts(r'ruinSlimeStatue0\d'):
        look = np.array(p['look'])
        yaw = np.degrees(np.arctan2(-look[0], look[2])) % 360
        wide = np.mean(p['size']) * .84
        m = np.array(p['mid'])
        big = wide > 4
        q = tuple(int(v) for v in np.floor(m if big else np.array([m[0], p['lo'][1] + .3, m[2]])))
        while not big and G.get(q) in HARD:
            q = (q[0], q[1] + 1, q[2])
        G.pop(q, None)
        G[q] = (f"mcslime:ruin_slime_statue_{KIND[re.search('0(.)', p['mesh'])[0]]}[pose={'wall' if big else 'floor'},rotation={int(round(yaw / 22.5)) % 16}]"
                f"{{id:mcslime:ruin_slime_statue,Scale:{wide:.1f},Tilt:{np.degrees(np.arcsin(-look[1] / np.linalg.norm(look))) if big else 0:.0f}}}")
        log['statues'] += 1


def charms():
    """the bronze charms on their chains, in the arches and under the broken arch"""
    tops = [p['mid'] for p in parts('labyHangingTop')]
    low = [(p['mid'], p['mesh']) for p in parts(r'labyHanging0\d')]
    for t in tops:
        t = np.array(t)
        near = [c for c in low if np.hypot(c[0][0] - t[0], c[0][2] - t[2]) < .45 and 0 < t[1] - c[0][1] < 6]
        for c, n in ((ARCH1, N1), (ARCH2, N2)):
            if far(t, c) < 5.5 and (t - c) @ n < .5:
                t = t + n * (.5 - (t - c) @ n)
        e = np.array([t[0], min(near, key=lambda c: abs(c[0][1] - t[1]))[0][1] if near else t[1] - 2.4, t[2]])
        trim.bar(t, e + UP * .35, X, .1, .1, 'copper', step=1.6)
        trim.box(t, X, Z, UP, (.26, .26, .09), 'copper', (1, 1, 1, 1, 1, 1))
        if near and re.search('0[35]', near[0][1]):
            trim.arc(e, X * .26, UP * .26, Z, 0, 360, .14, .12, 'copper', step=.4)
        else:
            trim.box(e, X, UP, Z, (.2, .36, .08), 'copper', (1, 1, 1, 1, 1, 1))
        log['charms'] += 1


def plants(here=lambda p: p['mid'][2] < -47 and p['mid'][1] < 172):
    weeds.FEET, weeds.AIR, weeds.CLEAR = FEET, Everywhere(), set(kit.KEEP)
    for p in parts(r'magmaPalmTree0\d'):
        shape = 'dwarf_1' if p['size'][1] < 6 else 'palm_4' if round(p['mid'][2]) % 2 else 'palm_3'
        weeds.palm(shape, (int(np.floor(p['at'][0])), int(round(p['at'][1])), int(np.floor(p['at'][2]))))
    for p in parts(r'(rockFields0[3-9]|rockFieldsGrp0\d|decoFieldsRock0\d)(_0)?', lambda p: max(p['size']) > 1.6 and here(p)):
        big = max(p['size'][0], p['size'][2])
        kit.boulder('boulder' if big > 3 and p['size'][1] > 2.2 else 'boulder_group' if big > 2 and p['size'][1] > 1.2 else 'pebbles',
                    (int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .3)), int(np.floor(p['mid'][2]))), 2)
    for p in parts(r'fieldsBush0\d'):
        kit.bush((int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .4)), int(np.floor(p['mid'][2]))), max(p['size'][0], p['size'][2]))
    for p in parts(r'nestChicken01'):
        q = kit.spot((int(np.floor(p['mid'][0])), int(round(p['lo'][1])), int(np.floor(p['mid'][2]))))
        if q:
            G[q] = 'mcslime:chicken_nest'
            log['nests'] += 1
    for p in parts(r'decoFieldsVines\d\dB?C?(_\w*)?', lambda p: p['size'][1] > 1.4):
        kit.drape('blue_ivy' if 'Purple' in p['material'] else 'ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), min(9, round(p['size'][1]) + 1),
                  max(2, max(p['size'][0], p['size'][2]) * .8), hold=(*kit.MASONRY, ROCK, MOSS, ICE))
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP or (x, y + 2, z) in G and G[x, y + 2, z] in HARD:
            continue
        v, n = random.random(), np.sin(x * .55 + 1.3 * np.sin(z * .31)) + np.sin(z * .61 + 1.1 * np.sin(x * .27))
        if v < (.72 if n > .3 else .3 if n > -.8 else .1):
            G[p] = 'mcslime:ss_pink_tuft' if v < .05 else 'mcslime:ember_teal_tuft' if v < .3 else 'minecraft:oxeye_daisy' if n > .9 and v < .36 else TUFT


class Everywhere(set):
    def __contains__(self, p):
        return True


DOORS = ((414.6, -49.8), (436.1, -64.7))


def build():
    random.seed(13)
    kit.measured(NAME)
    kit.KEEP.clear()
    built = set().union(*(hall.built(n) for n in ('terr_jungle', 'terr_tower', 'terr_secrets', 'terr_weeds')))
    ground()
    front()
    beds()
    tower()
    walls()
    stones()
    floor = court()
    G[438, 143, -74] = G[435, 148, -81] = MOSS                                               # pits of one cell
    for p in [p for p in G if p in built]:
        del G[p]
    ruins()
    slabs()
    bronze()
    windows()
    discs()
    case()
    charms()
    for x, z in DOORS:
        kit.KEEP.update((a, y, b) for a in range(int(x) - 2, int(x) + 4) for b in range(int(z) - 5, int(z) + 3) for y in range(FEET, FEET + 3))
    kit.hollow(2)
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
    for n, p in kit.pieces():                                                                # crumbs of rock
        if G[p] in HARD:
            todo = [p]
            while todo:
                q = todo.pop()
                if G.pop(q, None):
                    todo += [kit.add(q, d) for d in kit.SIX if kit.add(q, d) in G]
    held = trim.place(G, solid=built)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    statues()
    kit.KEEP.update(q for p in held if 'part=' in held[p] for q in ())
    for x, z in sorted(floor):
        if x % 7 == 3 and z % 7 == 3:
            for y in (147, 155, 163):
                if (x, y, z) not in G and (x, y, z) not in built:
                    G[x, y, z] = LIGHT
    plants()
    for p in [p for p in G if p in built]:
        del G[p]


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_TheJunglePlayroom',
        'build_note': 'scripts/sr2/terr_play_70.py。石框、石弧、銅線逐件照 SR2 模型檔，岩壁和冰照模型檔轉成方塊，顏色照使用者的錄影（play4/seg_010，14–26 秒、52–60 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'南': '第 12 棟叢林大樓的開著的圓拱 (414.6, −49.8) 和格柵門 A (436.1, −64.7)；草地腳高 143，門口往下兩個半階。',
                   '北': '玻璃牆外面是山坡，走不到。', '東南': '結冰的岩壁後面是第 14 棟實驗室和第 15 棟冰牆，沒有路。'},
        'mechs': [{'kind': 'floor_button（格柵門 A 的按鈕）', 'sr2_node': 'cellTerrarium_JungleSwitchesDoors', 'at': (438, 153, -82), 'block': 'mcslime:labyrinth_floor_button',
                   'note': '在中間那塊高石頭上面。', 'flag': 'switch:terr_jungle_a', 'flag_note': 'RisingRoute.TERRARIUM_JUNGLE：每顆按鈕只開自己那扇門。'}]}


def check():
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|leaves|copper_trim|statue|nest|tuft', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    keep = dict(G)
    G.update({p: SMOOTH for p in hall.built('terr_jungle')})
    for p, v in keep.items():
        if 'light[' in v or 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    seen, lost = kit.reach((414, FEET, -53), lambda x, z: 388 < x < 462 and -106 < z < -38)
    print('one can walk to', len(seen), 'not back from', len(lost), sorted(lost)[:6], 'highest', max(p[1] for p in seen), 'gate A', any(abs(p[0] - 436) < 3 and p[2] == -67 for p in seen))
    G.clear()
    G.update(keep)


def main():
    build()
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
