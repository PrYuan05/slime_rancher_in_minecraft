"""Terrarium 11b, the lookout over the gold room (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GoldRoom, Solid Filler/Outlook) at 70%: behind the
unstable wall in the laboratory's south-west a winding vaulted passage goes up two bent flights of steps to a garden under a half dome of stained glass,
with the glass dome of miniatures in its middle.

The passage follows WAY, the window's bronze lines are read off SR2's window mesh (LINES), stones and trims come from terr_lookout_stones.json and _trims.json.

Run from the root of the repo, after building 14: python -I scripts/sr2/terr_lookout_70.py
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
import terr_play_70 as play
import terr_weeds_70 as weeds
import terr_trees as trees
from dream_kit import G, LOG_ as log, MOSS, ROCK, SMOOTH
from terr_gazebo_70 import LIGHTS, SLAB
from terr_hall_70 import TUFT, X, Z, parts
from terr_play_70 import HARD, unit
from terr_wall_70 import UP

NAME = 'terr_lookout'
IN, HALL, TOP = 155, 158, 162                                                                # feet: at the archway, in the passage, in the garden
W = 2.0                                                                                      # half as wide as the passage
CX, CZ, CY, HALF, R, RISE = 396.1, 25.4, 162.0, 3.93, 10.47, 10.9                            # the window: its middle, half its straight part, radius, height
DOOR, SPRING, RD = 396.5, 165.1, 2.14                                                        # the archway into the garden
POD = np.array([396.5, 0, 30.5])                                                             # the dome of miniatures
load = lambda kind: json.load(open(f'{kit.HERE}/{NAME}_{kind}.json', encoding='utf-8'))


def way():
    """the passage's middle line, a point every tenth of a block: x, z, how far round (for the steps), floor, where the vault begins"""
    out = []

    def bend(c, r, a0, a1, floor, spring):
        n = int(np.radians(abs(a1 - a0)) * r * 10)
        for i in range(n):
            f = i / n
            a = np.radians(a0 + (a1 - a0) * f)
            out.append((c[0] + r * np.cos(a), c[1] + r * np.sin(a), floor(f), spring(f)))

    def straight(p, q, floor, spring):
        n = int(np.hypot(q[0] - p[0], q[1] - p[1]) * 10)
        out.extend((p[0] + (q[0] - p[0]) * i / n, p[1] + (q[1] - p[1]) * i / n, floor, spring) for i in range(n))
    steps = lambda y, n: lambda f: y + min(n, np.floor(f * n) + 1) / 2
    bend((402, -3), 5, 270, 180, steps(IN, 6), lambda f: 164)
    straight((397, -3), (397, 6), HALL, 164)
    bend((402, 6), 5, 180, 90, lambda f: HALL, lambda f: 164 + .5 * f)
    bend((402, 15.5), 4.5, 270, 360, lambda f: HALL, lambda f: 164.5 + 1.5 * f)
    bend((402, 15.5), 4.5, 0, 90, steps(HALL, 8), lambda f: 166 + f)
    straight((402, 20), (400.5, 20), TOP, 167)
    bend((400.5, 24), 4, 270, 180, lambda f: TOP, lambda f: 167)
    return np.array(out)


WAY = way()
GO = np.gradient(WAY[:, :2], axis=0)
GO /= np.linalg.norm(GO, axis=1)[:, None]


def near(x, z):
    """the nearest point of the middle line, how far off it that is"""
    d = np.hypot(WAY[:, 0] - x, WAY[:, 1] - z)
    i = int(d.argmin())
    return i, d[i]


def passage():
    lo, hi = WAY[:, :2].min(0) - 4, WAY[:, :2].max(0) + 4
    for x in range(int(lo[0]), int(hi[0]) + 1):
        for z in range(int(lo[1]), min(int(hi[1]), 23) + 1):
            q = [near(a, b) for a in (x + .02, x + .5, x + .98) for b in (z + .02, z + .5, z + .98)]
            d0, d1 = min(d for _, d in q), max(d for _, d in q)
            if x >= 402 and z < 4:
                continue                                                                     # before the archway: the laboratory's
            if d0 > W + 1.7:
                continue
            i = q[4][0]
            if d0 < W - .02:                                                                     # floor: as high as the lowest step in this cell
                f = min(WAY[k, 2] for k, d in q if d < W + .3)
                for y in range(153, int(np.floor(f))):
                    G[x, y, z] = SMOOTH
                if f % 1:
                    G[x, int(f), z] = SLAB
                elif f in (HALL, TOP) and all(WAY[k, 2] == f for k, d in q if d < W + .3):
                    G[x, int(f) - 1, z] = MOSS
            spring = WAY[i, 3]
            for y in range(153, 171):
                over = max(0, y + .02 - spring), max(0, y + .98 - spring)
                if np.hypot(d0, over[0]) > (W - .02 if -3 < z < 5 and y < 164 else W + .1) and (x, y, z) not in G and np.hypot(d0, max(0, y - spring)) < W + 1.7:
                    G[x, y, z] = SMOOTH
    k = [0]
    for n in range(1, len(WAY)):                                                             # cut in pieces: about 1.2 long on the middle line
        if n - k[-1] >= 12 and len(WAY) - n > 6:
            k.append(n)
    k.append(len(WAY) - 1)
    for a, b in zip(k, k[1:]):
        m = (a + b) // 2
        t, c, s = np.array([GO[m, 0], 0, GO[m, 1]]), np.array([WAY[m, 0], 0, WAY[m, 1]]), WAY[m, 3]
        side = np.cross(UP, t)
        turn = np.arccos(np.clip(GO[a] @ GO[b], -1, 1))
        long = np.hypot(*(WAY[b, :2] - WAY[a, :2]))
        reach = lambda off: max(.2, long * (1 + off * bow(m)))
        low = min(WAY[a:b + 1, 2]) - .5
        for sgn in (-1, 1):                                                                  # its two walls
            if turn < .02 and abs(t[2]) > .99:
                continue                                                                     # the straight part: whole blocks, their own faces
            rows = max(1, int(np.ceil((s - low) / 1.9)))
            for j in range(rows):
                h = (s - low) / rows
                trim.box(c + side * sgn * (W + .06) + UP * (low + h * (j + .5)), t, UP, -side * sgn, (reach(sgn * W) / 2 + .07, h / 2 + .01, .0625), 'wall70', (0, 0, 0, 0, 0, 1))
        for j in range(6):                                                                   # its vault
            f = np.pi * (j + .5) / 6
            o = side * np.cos(f) + UP * np.sin(f)
            trim.box(c + UP * s + o * (W * np.cos(np.pi / 12) + .06), t, np.cross(o, t), -o, (reach(np.cos(f) * W) / 2 + .07, W * np.sin(np.pi / 12) + .03, .0625), 'wall60', (0, 0, 0, 0, 0, 1))


def bow(m):
    """1 / radius of the middle line there, positive where the side np.cross(UP, t) is the outer one"""
    a, b = max(0, m - 3), min(len(WAY) - 1, m + 3)
    return np.arctan2(GO[a, 0] * GO[b, 1] - GO[a, 1] * GO[b, 0], GO[a] @ GO[b]) / ((b - a) * .1)


def treads():
    """the bent steps: a slab of stone for each, wider to the outside"""
    for c, r, a0, a1, y, n in (((402, -3), 5, 270, 180, IN, 6), ((402, 15.5), 4.5, 0, 90, HALL, 8)):
        w = np.radians(abs(a1 - a0)) / n
        for i in range(n):
            a = np.radians(a0 + (a1 - a0) * (i + .5) / n)
            d, t = np.array([np.cos(a), 0, np.sin(a)]), np.array([-np.sin(a), 0, np.cos(a)])
            for j in range(4):
                q = r - W + W * 2 * (j + .5) / 4
                trim.box(np.array([c[0], y + (i + 1) / 2 - .2 + .012, c[1]]) + d * q, d, t, UP, (W / 4 + .02, (q + W / 4) * np.tan(w / 2) + .03, .2), 'stone', (0, 0, 1, 1, 0, 1))


# --- the garden ---

def off(x, z):
    """how far outside the garden's round plan, 0 on the window"""
    return np.hypot(max(0, abs(x - CX) - HALF), max(0, z - CZ)) - R


def back():
    """the wall behind the garden: the archway, two recesses with lilac glass, the great stone arch round it"""
    def hole(x, y):
        s = abs(x - DOOR)
        return y < SPRING and s < RD or np.hypot(s, y - SPRING) < RD

    def recess(x, y):
        x = 2 * 396.45 - x if x > 396.45 else x
        return y >= 162 and np.hypot(x - 389.5, y - 162) < 2.5 and x > 389.3 and np.hypot(x - 393.7, y - 162) < 4.8
    for x in range(380, 413):
        for y in range(159, 174):
            q = [(a, b) for a in (x + .02, x + .5, x + .98) for b in (y + .02, y + .5, y + .98)]
            if any(np.hypot(max(0, abs(a - 396.45) - 2.75), max(0, b - 161.2)) > 12.2 for a, b in q):
                continue
            for z in (22, 23):
                if (x, y, z) in G and G[x, y, z] != SMOOTH or any(hole(*p) for p in q) and y >= TOP:
                    if any(hole(*p) for p in q) and y >= TOP and z == 23:
                        G.pop((x, y, z), None)
                    continue
                if z == 23 and any(recess(*p) for p in q):
                    G.pop((x, y, z), None)
                    continue
                if z == 22 and near(x + .5, 22.5)[1] < W + .8 and y < 169.2:
                    continue                                                                 # the passage has laid its own there
                G[x, y, z] = SMOOTH
    n = 9                                                                                    # the round frame of the archway
    for i in range(n):
        a = np.pi * (i + .5) / n
        d = np.array([np.cos(a), np.sin(a), 0])
        play.chunk(np.array([DOOR, SPRING, 23.2]) + d * (RD + .42), (Z, np.cross(d, Z), d), (1.15, (RD + .84) * np.tan(np.pi / n / 2), .42), 'stone', (0, 1, 0, 0, 1, 0))
    for s in (-1, 1):
        play.chunk(np.array([DOOR + s * (RD + .42), (161.6 + SPRING) / 2, 23.2]), (Z, UP, X * s), (1.15, (SPRING - 161.6) / 2, .42), 'stone', (0, 1, 0, 0, 1, 0))
        for i in range(2):                                                                   # lilac glass in the recesses, a pointed stone frame round each
            for j in range(2):
                m = np.array([396.45 + s * (396.45 - 390.55) + (i - .5) * 1.5, 162.9 + (j - .5) * 1.7, 23.3])
                trim.box(m, X, UP, Z, (.75, .86, .03), 'glass_magenta', (0, 0, 0, 0, 0, 1))
        c = lambda x: np.array([396.45 + s * (396.45 - x), 162.0, 23.8])
        trim.arc(c(389.5), -X * s * 2.6, UP * 2.6, Z, 0, 92, .5, .95, 'stone', step=.8)
        trim.arc(c(393.7), X * s * 4.95, UP * 4.95, Z, -2, 31, .5, .95, 'stone', step=.8)


def garden():
    cells = [(x, z) for x in range(383, 411) for z in range(24, 37) if max(off(a, b) for a in (x + .02, x + .98) for b in (z + .02, z + .98)) < -.75]
    for x, z in cells:
        for y in (159, 160, 161):
            G[x, y, z] = MOSS if y == 161 else ROCK if y == 160 else SMOOTH
    n = 10                                                                                   # the round stone rim under the window
    for s in (-1, 1):
        for i in range(n):
            a = np.pi / 2 * (i + .5) / n
            d = np.array([s * np.cos(a), 0, np.sin(a)])
            m = np.array([CX + s * HALF, 160.62, CZ - .1]) + d * (R - .42)
            play.chunk(m, (np.cross(d, UP), UP, d), ((R + .1) * np.tan(np.pi / n / 4) + LAP, 1.45, .55), 'stone', (0, 0, 1, 1, 1, 1))
        play.chunk(np.array([CX + s * (HALF + R - .42), 160.62, 24.6]), (Z, UP, X * s), (.75, 1.45, .55), 'stone', (0, 0, 1, 1, 1, 1))
    play.chunk(np.array([CX, 160.62, CZ - .1 + R - .42]), (X, UP, Z), (HALF + LAP, 1.45, .55), 'stone', (0, 0, 1, 1, 1, 1))
    return cells


LAP = play.LAP
# the window's bronze lines in SR2's window mesh, its right half (x as seen from within, mirrored to the other): 'front' (x, y) or 'plan' (x, z), in the picture I drew of it
LINES = [('front', (590, 565), (598, 500), (625, 445), (675, 405), (740, 392)),
         ('front', (672, 402), (664, 355), (690, 317), (740, 305)),
         ('front', (590, 470), (563, 430), (575, 395), (610, 380), (650, 392), (672, 402)),
         ('front', (490, 565), (493, 520), (515, 487), (550, 475), (590, 485)),
         ('front', (488, 522), (400, 490), (300, 450), (240, 390), (200, 340), (182, 285), (190, 240)),
         ('front', (740, 305), (740, 212)),
         ('front', (572, 395), (500, 360), (455, 310), (425, 255), (412, 205), (425, 155)),
         ('front', (250, 390), (245, 330), (275, 270), (330, 240), (412, 240)),
         ('front', (235, 565), (245, 510), (275, 475), (330, 462)),
         ('plan', (190, 960), (180, 890), (192, 815)),
         ('plan', (160, 730), (166, 780), (200, 812), (240, 790), (262, 730)),
         ('plan', (600, 730), (605, 780), (625, 830), (680, 870), (740, 880)),
         ('plan', (500, 730), (505, 780), (530, 820), (570, 830), (610, 815)),
         ('plan', (550, 835), (540, 880), (560, 920), (600, 938), (650, 935)),
         ('plan', (655, 870), (650, 920), (680, 965), (740, 985)),
         ('plan', (552, 925), (543, 970), (580, 1020), (650, 1050), (740, 1062)),
         ('plan', (552, 990), (470, 985), (400, 940), (360, 870), (345, 800), (365, 730))]


def on_glass(x, y=None, z=None):
    """that point brought onto the window: x and y given, or x and z"""
    u = max(0, abs(x - CX) - HALF) / R
    if z is None:
        z = CZ + R * np.sqrt(max(0, 1 - u * u - ((y - CY) / RISE) ** 2))
    else:
        y = CY + RISE * np.sqrt(max(0, 1 - u * u - ((z - CZ) / R) ** 2))
    return np.array([x, y, z])


def outward(p):
    u = np.sign(p[0] - CX) * max(0, abs(p[0] - CX) - HALF)
    return unit(np.array([u / R ** 2, (p[1] - CY) / RISE ** 2, (p[2] - CZ) / R ** 2 + 1e-9]))


def smooth(P, n=8):
    """a curve through these points"""
    P = np.array(P, float)
    P = np.vstack([2 * P[0] - P[1], P, 2 * P[-1] - P[-2]])
    out = []
    for a, b, c, d in zip(P, P[1:], P[2:], P[3:]):
        for t in np.arange(n) / n:
            out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return np.array(out + [P[-2]])


def curves():
    out = []
    for kind, *P in LINES:
        for s in (1, -1):
            q = []
            for a, b in smooth(P):
                x = CX + s * (a - 740) / 49
                q.append(on_glass(x, y=174 - b / 49) if kind == 'front' else on_glass(x, z=24 + (b - 640) / 49))
            out.append(np.array(q))
            if P[0][0] == P[-1][0] == 740:
                break
    return out


def paint(lines):
    """the window seen as one map (how far along its foot, how high), cut in fields by the lines: {field: colour}"""
    from scipy import ndimage
    k = 6
    foot = 2 * HALF + np.pi * R
    size = (int(foot * k) + 1, int(np.pi / 2 * R * k) + 1)
    V = np.zeros(size, bool)
    for q in lines:
        q = np.vstack([q[:1] + .45 * unit(q[0] - q[1]), q, q[-1:] + .45 * unit(q[-1] - q[-2])])      # to the next line for certain
        for a, b in zip(q, q[1:]):
            for t in np.linspace(0, 1, 12):
                i, j = flat(a + (b - a) * t)
                V[min(size[0] - 1, int(i * k)), min(size[1] - 1, int(j * k))] = True
    V = ndimage.binary_dilation(V, iterations=1)
    field, n = ndimage.label(~V)
    near_ = ndimage.distance_transform_edt(field == 0, return_distances=False, return_indices=True)
    return field[tuple(near_)], k, n


def flat(p):
    """where a point of the window lies on that map"""
    u = p[0] - CX
    e = np.arcsin(np.clip((p[1] - CY) / RISE, 0, 1))
    w = max(0, abs(u) - HALF)
    a = np.arctan2(w, max(1e-6, p[2] - CZ))
    mid = HALF + np.pi * R / 2
    return np.clip(mid + np.sign(u) * (min(abs(u), HALF) + a * R), 0, 2 * mid - .01), np.clip(e * R, 0, np.pi / 2 * R - .01)


def point(i, j):
    mid = HALF + np.pi * R / 2
    e, u = j / R, i - mid
    a = max(0, abs(u) - HALF) / R
    r = R * np.cos(e)
    return np.array([CX + np.sign(u) * (min(abs(u), HALF) + r * np.sin(a)), CY + RISE * np.sin(e), CZ + r * np.cos(a)])


COLOURS = [((740, 480), 'yellow'), ((740, 350), 'pink'), ((620, 430), 'orange'), ((545, 530), 'pink'), ((640, 280), 'magenta'), ((450, 180), 'magenta'), ((330, 200), 'light_blue'), ((330, 340), 'light_blue'),
           ((450, 430), 'light_blue'), ((90, 350), 'pink'), ((150, 330), 'pink'), ((260, 180), 'light_blue'), ((330, 300), 'pink'), ((300, 520), 'yellow'), ((420, 540), 'magenta'), ((150, 470), 'magenta')]
TINTS = ('pink', 'light_blue', 'yellow', 'magenta', 'lime', 'pink', 'orange')


def window():
    lines = curves()
    field, k, n = paint(lines)
    tint = {}
    for (a, b), c in COLOURS:
        for s in (1, -1):
            i, j = flat(on_glass(CX + s * (a - 740) / 49, y=174 - b / 49))
            tint.setdefault(int(field[int(i * k), int(j * k)]), c)
    size = np.bincount(field.ravel())
    for f in range(1, n + 1):                                                                # the small ones overhead: in turn, both halves alike
        if f not in tint:
            at = np.argwhere(field == f).mean(0)
            tint[f] = 'pink' if size[f] > 1100 else TINTS[int(abs(at[0] - field.shape[0] / 2) / 14 + at[1] / 17) % len(TINTS)]
    foot, tall = 2 * HALF + np.pi * R, np.pi / 2 * R
    rows = 17
    for j in range(rows):
        j0, j1 = tall * j / rows, tall * (j + 1) / rows
        shrink = np.cos((j0 + j1) / 2 / R)
        for lo, hi, thin in ((0, np.pi * R / 2, True), (np.pi * R / 2, foot - np.pi * R / 2, False), (foot - np.pi * R / 2, foot, True)):
            m = max(2, int(np.ceil((hi - lo) * (shrink if thin else 1) / .97)))
            for i in range(m):
                i0, i1 = lo + (hi - lo) * i / m, lo + (hi - lo) * (i + 1) / m
                part = field[int(i0 * k):max(int(i0 * k) + 1, int(i1 * k)), int(j0 * k):int(j1 * k)]
                parts_ = [(i0, i1, j0, j1)]
                if len(np.unique(part)) > 1:
                    im, jm = (i0 + i1) / 2, (j0 + j1) / 2
                    parts_ = [(a, b, c, d) for a, b in ((i0, im), (im, i1)) for c, d in ((j0, jm), (jm, j1))]
                for v, (a, b, c, d) in enumerate(parts_):
                    p, q = point((a + b) / 2, c), point((a + b) / 2, d)
                    e, f = point(a, (c + d) / 2), point(b, (c + d) / 2)
                    o = outward((p + q) / 2)
                    far = (i + j) % 2 * 2 + (v in (1, 2))                                    # neighbours one before the other, and of other sizes: their edges do not lie in one plane
                    broad = (i + j) % 2 * 2 + (len(parts_) > 1 and v in (0, 2))                # of two quarters the lower one, which the dome makes the broader one anyway
                    # all six faces: between two panes one before the other one would see through at a slant
                    trim.box((p + q) / 2 + o * .012 * far, f - e, q - p, o,
                             ((np.linalg.norm(point(b, c) - point(a, c)) + .0175 + .0026 * broad) / 2, (np.linalg.norm(q - p) + .0175 + .0026 * far) / 2, 1 / 64),
                             'glass_' + tint[int(field[min(field.shape[0] - 1, int((a + b) / 2 * k)), min(field.shape[1] - 1, int((c + d) / 2 * k))])], (1, 1, 1, 1, 1, 1))
    log['fields'] = str({f: (tint[f], int(size[f])) for f in tint})
    log['panes of the window'] = len([w for w in trim.WAITING if w[3].startswith('glass_')])
    for q in lines:
        long = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(q, axis=0), axis=1))])
        n = max(2, round(long[-1] / .95))
        q = np.array([[np.interp(s, long, q[:, c]) for c in range(3)] for s in np.linspace(0, long[-1], n + 1)])
        o = [-outward(p) for p in q]
        t = np.gradient(q, axis=0)
        trim.line([p + a * .04 for p, a in zip(q, o)], [np.cross(a, b) for a, b in zip(t, o)], o, .4, .46)      # through the glass: seen from outside too
    foot_ = [point(s, 0) for s in np.linspace(0, foot, 41)]                                  # its bronze foot and the bronze arch in the great stone one
    trim.line([p + UP * .2 for p in foot_], [outward(p) * (1, 0, 1) for p in foot_], [UP] * 41, .5, .42)
    A = np.linspace(0, tall, 18)
    rim = [point(0, a) for a in A] + [point(foot, a) for a in A[::-1]]
    rim = [p + Z * .1 for p in rim]
    trim.line(rim, [np.cross(unit(np.gradient(np.array(rim), axis=0)[i]), Z) for i in range(len(rim))], [Z] * len(rim), .5, .45)


def pod():
    """the dome of miniatures: a round stone foot in steps, under glass a little town"""
    for x in range(395, 398):
        for z in range(29, 32):
            G[x, 162, z], G[x, 163, z] = SMOOTH, SLAB
    for r, y0, y1, w in ((2.9, 161.9, 162.32, 1.0), (2.5, 162.2, 162.74, .9), (2.3, 162.7, 163.14, .8), (2.16, 163.1, 163.52, .7)):
        trim.arc(POD + UP * (y0 + y1) / 2, X * (r - w / 2), Z * (r - w / 2), UP, 0, 360, w, y1 - y0, 'stone', step=.78)
    trim.arc(POD + UP * 162.72, X * 2.33, Z * 2.33, UP, 0, 360, .2, .12, 'steel', step=.78)
    trim.arc(POD + UP * 163.55, X * 2.0, Z * 2.0, UP, 0, 360, .3, .14, 'steel', step=.78)
    for i in range(3):
        for j in range(3):
            trim.box(POD + np.array([i - 1, 163.53, j - 1]), X, Z, UP, (.5, .5, .03), 'stem', (0, 0, 0, 0, 0, 1))
    town = [(-1.1, .1, .3, .75, 0), (-.75, -.55, .22, 1.05, 0), (.2, .35, .16, .9, 1), (.0, -.2, .13, 1.2, 1), (.75, .25, .3, 1.0, 0), (1.05, -.4, .25, .7, 0), (-.35, .9, .2, .5, 0), (.6, -.95, .22, .75, 0),
            (-.3, -1.05, .14, .9, 1), (.55, .95, .14, .6, 1), (-1.0, .85, .15, .4, 0)]
    for a, b, r, h, spire in town:
        p = POD + np.array([a, 163.55, b])
        for t in (0, 45):
            d = np.array([np.cos(np.radians(t)), 0, np.sin(np.radians(t))])
            trim.box(p + UP * h / 2, d, np.cross(UP, d), UP, (r * .92, r * .38, h / 2), 'steel', (1, 1, 1, 1, 0, 1))
            top = ((.6, .22), (.3, .24)) if spire else ((1.2, .1),)
            y = h
            for w, e in top:
                trim.box(p + UP * (y + e / 2), d, np.cross(UP, d), UP, (r * w * .92, r * w * .38, e / 2), 'steel', (1, 1, 1, 1, 1, 1))
                y += e
    for a, b, h in ((-.5, .3, .45), (.4, -.45, .5), (-.1, .7, .4), (.95, .75, .35), (-.8, -1.0, .4), (.3, 1.2, .3), (-1.35, -.35, .35), (1.3, .1, .35)):
        p = POD + np.array([a, 163.55, b])
        for w, y0, y1 in ((.2, 0, .5), (.13, .5, .8), (.06, .8, 1.1)):
            trim.box(p + UP * h * (y0 + y1) / 2, X, Z, UP, (w, w, h * (y1 - y0) / 2), 'stem', (1, 1, 1, 1, 0, 1))
    trim.hood(POD + UP * 163.56, X, Z, 1.98, .12, 1.95, rib=.07)


def bronze():
    """SR2's grey-green trims: the frames of the archway and the great arch, the rings in the floor"""
    T = load('trims')
    skip = (79, 80, 98, 88, 89, 83, 96, 97, 102, 103)                                        # the garden's rim: laid with it; the passage's rails: half inside its vault
    for i in range(79, 105):
        t = T[i]
        if i in skip:
            continue
        if i in (90, 93, 94, 95):
            t['at'][1] -= .2
        if i == 104:                                                                         # the ring round the planter: under the dome's foot
            continue
        if i in (91, 92, 100, 101):
            t['at'][2] += .1
        trim.sr2(t)
    for r, y in ((R - 1.05, 162.05),):
        for s in (1, -1):
            trim.arc(np.array([CX + s * HALF, y, CZ]), X * s * r, Z * r, UP, 0, 90, .3, .2, 'steel', step=1.2)
        trim.bar(np.array([CX - HALF, y, CZ + r]), np.array([CX + HALF, y, CZ + r]), UP, .3, .2, 'steel', step=1.2)


def stones():
    T = load('stones')
    for i in (3, 4):
        play.stone_arc(T[i])
    play.stone_block(T[26])
    for i in (14, 15):                                                                       # the half round step before the archway, let into the grass
        T[i]['at'][1] -= .22
        play.stone_arc(T[i])


def plants():
    for p in parts('FieldsTree02'):
        q = tuple(int(np.floor(v)) for v in (p['mid'][0], TOP, p['mid'][2]))
        trees.cypress(q, round(p['size'][1]), min(p['size'][0], p['size'][2]))
    for p in parts(r'(rockFields0[3-9]|rockFieldsGrp0\d)', lambda p: p['lo'][1] > 160):
        big = max(p['size'][0], p['size'][2])
        kit.boulder('boulder_group' if big > 2.2 else 'pebbles', (int(np.floor(p['mid'][0])), TOP, int(np.floor(p['mid'][2]))), 2)
    for p in parts(r'fieldsBush0\d(_LOD0)?', lambda p: p['lo'][1] > 160):
        kit.bush((int(np.floor(p['mid'][0])), TOP, int(np.floor(p['mid'][2]))), max(p['size'][0], p['size'][2]))
    for p in parts(r'decoFieldsVines\w*( \(\d+\))?', lambda p: p['size'][1] > 1.4 and p['lo'][1] > 156):
        kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), min(7, round(p['size'][1]) + 1), max(1.6, max(p['size'][0], p['size'][2]) * .7))
    done = []                                                                                # in the bends there is no flat wall for ivy: leaves climb from the floor
    for p in parts(r'decoFieldsVines\w*( \(\d+\))?', lambda p: max(p['size']) > 1.8 and p['lo'][1] > 156 and p['mid'][2] < 23):
        x, z = p['mid'][0], p['mid'][2]
        if any(np.hypot(x - a, z - b) < 1.7 for a, b in done) or -3 < z < 6:
            continue
        done.append((x, z))
        spots = [(np.hypot(a + .5 - x, b + .5 - z), a, b) for a in range(int(x) - 2, int(x) + 3) for b in range(int(z) - 2, int(z) + 3) if W - 1 < near(a + .5, b + .5)[1] < W - .3]
        for _, a, b in sorted(spots)[:2]:
            y = next((y for y in range(165, 154, -1) if G.get((a, y - 1, b)) in (MOSS, SMOOTH, SLAB)), None)
            for h in range(1 + int(_ < .9) + int(p['size'][1] > 2.5)) if y else ():
                if (a, y + h, b) not in G:
                    G[a, y + h, b] = kit.TEAL + '[distance=7,persistent=true,waterlogged=false]'
                    log['leaves in the bends'] += 1
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP:
            continue
        v, n = random.random(), np.sin(x * .55 + 1.3 * np.sin(z * .31)) + np.sin(z * .61 + 1.1 * np.sin(x * .27))
        edge = z > 24 and off(x + .5, z + .5) > -3.4
        if v < (.75 if edge else .6 if n > .2 else .3):
            G[p] = 'mcslime:ss_pink_tuft' if edge and v < .12 else TUFT


def inside_glass():
    """leaves that would reach through the window are taken away"""
    for p, v in list(G.items()):
        if 'leaves' in v and p[2] + 1 > CZ:
            far = [(max(0, abs(p[0] + a - CX) - HALF) / R) ** 2 + (max(0, p[1] + b - CY) / RISE) ** 2 + (max(0, p[2] + c - CZ) / R) ** 2 for a in (-.2, 1.2) for b in (0, 1.2) for c in (-.2, 1.2)]
            if max(far) > .97:
                del G[p]
                log['leaves in the glass'] += 1


def build():
    random.seed(115)
    kit.measured(NAME)
    kit.KEEP.clear()
    play.FEET = TOP
    built = set().union(*(hall.built(n) for n in ('terr_gold', 'terr_lab', 'terr_jungle', 'terr_secrets')))
    passage()
    treads()
    cells = garden()
    back()
    for p in [p for p in G if p in built]:
        del G[p]
    pod()
    kit.KEEP.update((x, y, z) for x, z in cells for y in (TOP, TOP + 1) if np.hypot(x + .5 - POD[0], z + .5 - POD[2]) < 3.6 or abs(x + .5 - DOOR) < 2.6 and z < 28)
    line = {(int(np.floor(x)), int(np.floor(z))) for x, z in WAY[:, :2]}
    kit.KEEP.update((x, y, z) for x, z in line for y in range(155, 166))
    first = trim.place(G, solid=built)
    G.update(first)
    plants()
    inside_glass()
    G.pop((399, 159, 11), None)                                                              # or one could not climb out of the nook behind these leaves
    stones()
    bronze()
    window()
    held = trim.place(G, solid=built)
    G.update(held)
    log['cells of trims and panes'] = len(held) + len(first)
    for x, y, z, l in ((397, 162, 0, 6), (402, 162, 10, 5), (406, 164, 15, 6), (400, 166, 20, 7), (396, 168, 30, 13), (388, 166, 28, 12), (405, 166, 28, 12), (399, 160, -7, 5)):
        q = next((q for q in ((x + a, y + c, z + b) for a in (0, 1, -1) for b in (0, 1, -1) for c in (0, 1, -1)) if q not in G and q not in built), None)
        if q:
            G[q] = LIGHTS % l


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GoldRoom（Solid Filler/Outlook）',
        'build_note': 'scripts/sr2/terr_lookout_70.py。走道照模型的平面圖，彩繪玻璃的銅框照窗的模型檔描，顏色照使用者的錄影（play4/seg_010，29–39 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'東北': '第 14 棟實驗室的圓拱門 (404, −8)，腳高 155，不穩定牆擋住。', '下面': '第 11 棟黃金房的天窗在走道西邊下面，不相通。'},
        'mechs': [{'kind': 'crate（獎勵箱）', 'sr2_node': 'nodeCrate (8)', 'at': (391, 162, 25)}, {'kind': 'crate（獎勵箱）', 'sr2_node': 'nodeCrate (9)', 'at': (401, 162, 25)},
                  {'kind': 'patch（胡蘿蔔）', 'sr2_node': 'patchCarrot03', 'at': (403, 162, 32)}, {'kind': 'patch（胡蘿蔔）', 'sr2_node': 'patchCarrot03 (1)', 'at': (389, 162, 32)},
                  {'kind': 'patch（渦輪薯）', 'sr2_node': 'patchTater03', 'at': (407, 162, 29)}, {'kind': 'patch（渦輪薯）', 'sr2_node': 'patchTater03 (1)', 'at': (386, 162, 30)}]}


def check():
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|leaves|copper_trim|tuft', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    keep = dict(G)
    for p, v in keep.items():
        if 'light[' in v or 'copper_trim[' in v and (not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])) or near(p[0] + .5, p[2] + .5)[1] < W - .2 and p[2] < 24 or p[1] == TOP and p[2] > 23):
            del G[p]
    G.update({p: SMOOTH for p in hall.built('terr_lab') if p[1] < 155 and p not in G})
    seen, lost = kit.reach((401, IN + .5, -8), lambda x, z: z > 23 or near(x + .5, z + .5)[1] < W + .5)
    if not any(p[1] == TOP for p in seen):
        for z in range(9, 24):
            print(z, ' '.join('%5s' % next((h + (.5 if 'slab' in G[x, h, z] else 1) for h in range(170, 150, -1) if (x, h, z) in G and h < 163 and near(x + .5, z + .5)[1] < W), '.') for x in range(394, 410)))
    print('from the archway one can walk to', len(seen), 'not back from', sorted(lost)[:8], 'heights', sorted({p[1] for p in seen}), 'by the dome', any(p[1] == TOP and p[2] > 32 for p in seen))
    G.clear()
    G.update(keep)


def main():
    build()
    trees.swap(NAME, lists()['mechs'])
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
