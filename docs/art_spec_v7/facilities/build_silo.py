"""The silo and the market link as large as SR2's (使用者 2026-12-26: 「照 SR2，5×5」; sheets 135 and 136, seen by them on 2026-12-27): 10.3 px to one of SR2's
metres, as the machines at the fence. The silo's tank is three blocks wide and 4, 6 or 8 high; a port stands before each side in use. The market link is
2.4 blocks high. Where there is no room for them the small ones stand: silo_p1..4 of build_ranch_machines.py, and market_link_shell here.

    python -B -X utf8 docs/art_spec_v7/facilities/build_silo.py [names] [--check] [--to assets]

Front +z, the silo's axis x = z = 0; a model is put into the cell that draws it when it is written, its front to the north.
Setting card: painted sheet metal, worn at its edges (a farm's fuel tank, a ship's hull): white, two navies, a pale blue; grey cast metal for foot, pipes and
hatches; the same ramps as the other ranch machines. Vanilla: iron_block for how quiet a wall is, cauldron_side for the edges.
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_ranch_machines as B  # noqa: E402
import round_kit as R  # noqa: E402
from build_ranch_machines import El, Group, K, MEET, Machine, N, STEP, box, hump, knob, lathe, plate, pod, rot, slab, turned  # noqa: E402

B.RAMPS |= {
    'teal': (B.hexes('#2f8087', '#3f9b9d', '#57b4b1', '#7bccc7', '#a6e2dc'), -2.0), 'sea': (B.hexes('#1d5a66', '#27707a', '#33868d', '#459c9f', '#66b5b3'), -2.0),
    'red': (B.hexes('#8d2024', '#b92c28', '#dd4433', '#ee6c52', '#f79c80'), -2.0)}
RIM, WAIST, TANK, HOOP = 41.2, 21.1, 20.6, 21.7                 # px: where the base ends; radii of the waist, the drums, the navy hoops
WIDE = 8                                                        # texels across one of the tank's sixteen sides
SEVEN = ('############', '############', '###....#####', '###...#####.', '##....####..', '.....####...', '....#####...',
         '....####...#', '...####...##', '...####...##', '######...###', '#####...####', '#####...####')


def around(Q, M):
    """Which texel round the tank: 0 .. 7 on the front side, on to the viewer's right; and the row."""
    turn = np.round(np.arctan2(M[:, 0], M[:, 2]) / (2 * math.pi / N))
    t = turn * 2 * math.pi / N
    u = np.clip(np.floor(Q[:, 0] * np.cos(t) - Q[:, 2] * np.sin(t) + WIDE / 2 + 1e-3), 0, WIDE - 1)
    return (WIDE * turn + u).astype(int), np.floor(Q[:, 1] + 1e-3).astype(int), np.abs(M[:, 1]) < 0.3


def worn(c, seed, most=2, share=0.3):
    """How many px of paint are chipped off an edge at each texel round the tank: mostly none, here and there a run of a few px, one px high, a second row on some."""
    if (seed, most, share) not in CHIPS:
        r, row = np.random.default_rng(seed), np.zeros(8 * N, int)
        x = int(r.integers(0, 6))
        while x < len(row):
            long = int(r.integers(2, 7))
            if r.random() < share:
                row[x:x + long] = 1
                if most > 1 and long > 3 and r.random() < 0.5:
                    a = int(r.integers(1, long - 2))
                    row[x + a:x + a + 2] = 2
                x += int(r.integers(2, 6))
            x += long
        CHIPS[seed, most, share] = row
    return CHIPS[seed, most, share][np.asarray(c).astype(int) % (8 * N)]


CHIPS = {}


def tube(path, r, mat, n=8, tag='pipe', turn=0.5):
    """A pipe along the points of path, n plates round; at each bend they are as long as the mitre asks. mat: one colour or one a piece."""
    P = [np.array(p, float) for p in path]
    D = [(b - a) / np.linalg.norm(b - a) for a, b in zip(P, P[1:])]
    e, out = np.cross(D[0], (0.0, 0.0, 1.0) if abs(D[0][2]) < 0.9 else (1.0, 0.0, 0.0)), []
    e /= np.linalg.norm(e)
    for i, (a, b, d) in enumerate(zip(P, P[1:], D)):
        if i:                                                   # carried on round the bend without twisting
            v, c = np.cross(D[i - 1], d), D[i - 1] @ d
            V = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
            e = (np.eye(3) + V + V @ V / (1 + c)) @ e
        long = np.linalg.norm(b - a)
        for k in range(n):
            t = 2 * math.pi * (k + turn) / n
            o = math.cos(t) * e + math.sin(t) * np.cross(d, e)
            m, half = np.array([np.cross(d, o), d, o]).T, r * math.tan(math.pi / n)
            lo, hi = 0.0, long
            if i:                                               # the mitre runs aslant over the plate: as far as it goes at its edges, so that no nick stays open
                q = D[i - 1] + d
                lo -= (r * (o @ q) + half * abs(m[:, 0] @ q)) / (d @ q) + MEET
            if i + 1 < len(D):
                q = d + D[i + 1]
                hi += (-r * (o @ q) + half * abs(m[:, 0] @ q)) / (d @ q) + MEET
            out.append(El(a + d * (lo + hi) / 2 + o * (r - 0.1), (2 * r * math.tan(math.pi / n) + 2 * MEET, hi - lo, 0.2), m, mat if isinstance(mat, str) else mat[i], 'south', tag=tag))
            out[-1].true = True
    return out


def bend(a, corner, b, r, n):
    """The points of a round bend of radius r between a and b, n pieces."""
    a, c, b = (np.array(q, float) for q in (a, corner, b))
    d0, d1 = (c - a) / np.linalg.norm(c - a), (b - c) / np.linalg.norm(b - c)
    f = math.acos(np.clip(d0 @ d1, -1, 1))
    s, w = c - d0 * r * math.tan(f / 2), d1 - d0 * (d0 @ d1)
    w /= np.linalg.norm(w)
    return [s + d0 * r * math.sin(f * k / n) + w * r * (1 - math.cos(f * k / n)) for k in range(n + 1)]


def collar(x, z, y0, y1, r, mat='grey'):
    """A toothed ring round an upright pipe: two squares, one turned by 45 degrees and a step lower and higher."""
    out = [box(x - r, x + r, y0, y1, z - r, z + r, mat, tag='collar'), El((x, (y0 + y1) / 2, z), (2 * r, y1 - y0 + 2 * STEP, 2 * r), rot(y=45), mat, tag='collar')]
    for e in out:
        e.true = True
    return out


# ------------------------------------------------------------------------------------------------ the silo

def silo_base():
    """The foot, eight pillars, the hopper between them and the waist: the same under every silo."""
    out = lathe([(21, 0), (21, 2.2), (20.3, 2.6), (20.3, 3.9), (0, 6.0)], N, 'grey', tag='foot')
    for i in range(8):
        els = [box(-2.3, 2.3, 3.5, 29.9, 16.9, 19.4, 'grey', 'north south east west', tag='pillar')]
        for s, f in ((-1, 'west'), (1, 'east')):                # its foot and its head grow wider
            for (xa, ya), (xb, yb), up in (((2.3, 8.4), (4.75, 3.9), 1), ((2.3, 25.4), (4.6, 29.9), -1)):
                t, long = math.degrees(math.atan2(xb - xa, abs(yb - ya))), math.hypot(xb - xa, yb - ya) + 0.3
                m = rot(z=t * s * up)
                els.append(El(np.array([s * (xa + xb) / 2, (ya + yb) / 2, 18.15]) - m @ np.array([s * 1.1, 0, 0]), (2.2, long, 2.5 - 2 * STEP), m, 'grey', f'north south {f}', tag='pillar'))
        els.append(box(-2.6, 2.6, 11.5, 15.1, 16.6, 19.7, 'white', tag='sleeve'))
        for e in els:
            e.true = True
        out += Group(els).put(yaw=22.5 + 45 * i).els
        if i % 2:                                               # hoops only at the four corners: the landings stand in the other gaps
            bars = [box(-5.3, 5.3, 12.2, 14.5, 17.1, 18.9, 'white', 'north south up down', tag='hoop'), box(-5.3, 5.3, 24.1, 25.4, 17.3, 18.5, 'white', 'north south up down', tag='hoop')]
            for e in bars:
                e.true = True
            out += Group(bars).put(yaw=45 * i).els
    out += lathe([(3.7, 5.9), (4.3, 11.2)], 8, 'navy', tag='spout') + lathe([(4.3, 11), (12.8, 21.4), (16.4, 28.9)], 12, 'bowl', tag='hopper')
    out += lathe([(16.3, 29.3), (20.3, 29.8), (20.3, 31.7), (WAIST, 31.9), (WAIST, 36.9), (HOOP, 37.1), (HOOP, 39.7), (WAIST, 39.9), (WAIST, RIM), (20.3, RIM + 0.2)], N,
                 ('grey', 'blue', 'blue', 'white', 'navy', 'navy', 'navy', 'white', 'white'), tag='waist')

    def stuff(Q, M, tags, mat):
        c, y, side = around(Q, M)
        w = (tags == 'waist') & side & (mat == 'white') & (y < 37)
        for row, line, at in ((35, '###.##.#.###', 17), (33, '##.##', 17), (35, '..#..', -50), (34, '.#.#.', -50), (33, '.#.#.', -50), (32, '#####', -50)):      # the print in front, the warning sign behind
            for k, q in enumerate(line):
                mat[w & (y == row) & (c == at + k) & (q == '#')] = 'blue'
        old = 36 - np.array([0, 1, 1, 2, 3, 3, 4, 4, 3, 4, 3, 2, 2, 1, 1, 0, 1, 1, 0, 0, 0, 1, 0, 0])[np.clip(c - 40, 0, 23)]
        mat[w & (c >= 40) & (c < 64) & (y > old)] = 'blue'       # the older paint that shows at the back
        h = (tags == 'waist') & side & (mat == 'navy') & (y == 38)
        mat[h & ((c % 32 == 3) | (c % 32 == 6))] = 'grey'        # rivets
        mat[w & (y == 34) & (c % 32 == 3)] = 'groove'
        return mat
    return Group(out, stuff)


def silo_white():
    """The first drum, from the second level on."""
    out = lathe([(TANK, RIM - 1), (TANK, 66), (HOOP, 66.2), (HOOP, 68.6), (TANK, 68.9)], N, ('white', 'navy', 'navy', 'navy'), tag='drum')

    def stuff(Q, M, tags, mat):
        c, y, side = around(Q, M)
        mat[side & np.isin(y, (48, 57))] = 'groove'
        mat[side & (y == 67) & ((c % 32 == 3) | (c % 32 == 6))] = 'grey'
        return mat
    return Group(out, stuff)


def silo_blue():
    """The second one, from the third level on, with the big 7."""
    out = lathe([(TANK, 68.5), (TANK, 95.1), (HOOP, 95.3), (HOOP, 98), (TANK, 98.3)], N, ('white', 'navy', 'navy', 'navy'), tag='drum')

    def stuff(Q, M, tags, mat):
        c, y, side = around(Q, M)
        d = side & (y < 95)
        for lo, hi, a, b in ((78, 86, 1, 2), (87, 95, 3, 4)):    # two blue bands, their edges chipped
            mat[d & (y >= lo + np.where(y < lo + 3, worn(c, a, 1), 0)) & (y < hi - np.where(y >= hi - 3, worn(c, b), 0))] = 'blue'
        mat[d & (y == 77)] = 'groove'
        for j, line in enumerate(SEVEN):
            for k, q in enumerate(line):
                mat[d & (y == 92 - j) & (c == -28 + k)] = 'white' if q == '#' else 'blue' if j != 6 else 'white'
        mat[d & (y >= 80) & (y < 83) & (c >= -33) & (c < -29)] = 'white'
        mat[d & (y == 86)] = 'white'
        mat[d & (y == 86) & (c % 5 != 2)] = 'groove'
        mat[side & (y == 96) & ((c % 32 == 3) | (c % 32 == 6))] = 'grey'
        return mat
    return Group(out, stuff)


def silo_top():
    """The dome with its cap, chimney, hatch and the strip at the back, as it stands on the smallest silo."""
    c0 = 42.0
    ball = lambda a: (TANK * math.cos(math.radians(a)), c0 + TANK * math.sin(math.radians(a)))
    out = lathe([(TANK, RIM - 1), *[ball(a) for a in (0, 18, 36, 54, 72)]], N, 'navy', tag='dome')
    r, y = ball(72)
    out += lathe([(r + 0.2, y - 0.1), (3.5, y + 1.2)], N, 'grey', tag='flange') + lathe([(3.5, y + 1.1), (2.9, y + 3.1), (0, y + 3.5)], 8, 'grey', tag='cap')
    out += Group(lathe([(1.9, 56.5), (1.9, 65)], 8, 'navy', tag='neck')).put(z=11.6).els + collar(0, 11.6, 64.8, 65.8, 2.2)
    e = 20.0                                                    # the hatch leans on the dome, on the viewer's right
    n = np.array([math.cos(math.radians(e)), math.sin(math.radians(e)), 0])
    out += turned(lathe([(5.15, -2.2), (5.15, 0.9), (4.2, 1.4), (0, 0.9)], 12, 'grey', tag='hatch'), rot(z=e - 90), n * TANK + (0, c0, 0))
    out.append(El((TANK - 0.1, 43.2, 0), (2.0, 8.4, 6.4), rot(z=3), 'grey', 'east north south', tag='stem'))
    out[-1].true = True
    see = [box(-1.5, 1.5, 65.8, 67.2, 10.1, 13.1, 'green', 'up north south east west')]

    def stuff(Q, M, tags, mat):
        c, y, side = around(Q, M)
        d = tags == 'dome'
        mat[d & (y < 42 + np.where(y < 45, worn(c, 5), 0))] = 'white'
        back = d & (np.abs(Q[:, 0]) < 1.0) & (Q[:, 2] < 0)       # the strip
        mat[back & (y < 53)] = 'grey'
        f = tags == 'flange'
        a = np.degrees(np.arctan2(Q[:, 0], Q[:, 2])) % 45
        mat[f & (np.abs(a - 22.5) < 6) & (np.abs(np.hypot(Q[:, 0], Q[:, 2]) - 5.2) < 0.5)] = 'bowl'
        return mat
    return Group(out, stuff, see)


def screen():
    """SR2's silo display, 1.75 m wide: a white board on a grey foot, the hump behind it, three cells one above the other; the one in the middle is the one
    in use, in a green frame."""
    z, w, a, y0, y1, lo, hi, deep = 31.0, 9.3, 6.2, 13.0, 51.0, 21.0, 45.0, 8.4
    out = []
    for s, f in ((-1, 'west'), (1, 'east')):
        i = 'east' if s < 0 else 'west'
        out += [box(*sorted((s * w, s * a)), y0, lo, z - deep, z, 'white', f'south north {f} down', tag='slab'), box(*sorted((s * w, s * a)), lo, y1 - 3, z - deep, z, 'white', f'south north {f} {i}', tag='slab')]
        n = np.array([-s, 1, 0]) / math.sqrt(2)
        out.append(El(np.array([s * a, lo, z - 0.6 - STEP / 2]) + n * (3.2 / math.sqrt(2) - 1.4), (3.2 * math.sqrt(2), 2.8, 1.2 - STEP), rot(z=45 * s), 'white', 'south up', tag='slab'))
        out.append(box(*sorted((s * 3.7, s * 6.6)), 45.6, 48.5, z, z + 0.6, 'white', 'south up down east west', tag='stud'))
    out += [e for e in plate(w, y0, y1, z - deep, z, high=3, faces='south north', tag='slab') if abs(e.m[0, 0]) < 0.99]
    out += [box(3 - w, w - 3, y1 - 3, y1, z - deep, z, 'white', 'south north up', tag='slab'), box(-a, a, hi, y1 - 3, z - deep, z, 'white', 'south north down', tag='slab'), box(-a + 1.2, a - 1.2, hi - 1, hi, z - 1, z, 'white', 'south down east west', tag='slab'),
            box(-a, a, lo, hi, z - 2, z - 1, 'recess', 'south', tag='glass'), box(-a, a, y0, lo, z - deep, z, 'white', 'south up north down', tag='slab'), box(-a, a, lo, hi, z - deep, z - deep + 1, 'white', 'north', tag='slab'),
            box(0.6 - w, w - 0.6, 0, y0, z - deep - 0.05, z - 0.3, 'grey', 'south north east west', tag='foot')]
    front = z - 1 + 0.3                                         # the frame lies on the glass
    for x0, x1, b0, b1 in ((-4, 4, 28, 29), (-4, 4, 37, 38), (-5, -4, 29, 37), (4, 5, 29, 37)):
        out.append(box(x0, x1, b0, b1, z - 1, front, 'green', 'south up down east west', tag='frame'))
    for e in out:
        e.true = True

    def stuff(Q, M, tags, mat):
        x, y = np.floor(Q[:, 0] + 1e-3), np.floor(Q[:, 1] + 1e-3)
        ax = np.where(x < 0, -x - 1, x)                          # 0 1 2 .. from the middle outwards
        near = np.hypot(np.abs(Q[:, 0]) - 5.15, Q[:, 1] - 47.05)
        mat[(M[:, 2] > 0.9) & ((tags == 'slab') & (near < 2.4) | (tags == 'stud') & (near > 1.2))] = 'groove'
        g = (tags == 'glass') & (M[:, 2] > 0.9)
        for b, h, half in ((22, 5, 2), (29, 8, 3), (39, 5, 2)):   # the cells' cards: the icon over the count, as on the other machines
            mat[g & (ax <= half) & (y >= b) & (y < b + h) & ~((ax == half) & ((y == b) | (y == b + h - 1)))] = 'card'
        mat[g & (ax <= 2) & (y >= 31) & (y < 36) & ~((ax == 2) & ((y == 31) | (y == 35)))] = 'icon'
        return mat
    return Group(out, stuff)


def back(z, w, y0, line):
    """What thickens a board's back. line: how deep it is at which height, from the floor up. Each piece reaches down into the one below it and through into the board, so there is no slit at a bend."""
    (ya, da), out = line[0], []
    out.append(box(-w, w, y0, ya, z - da, z, 'grey', 'north east west up', tag='hump'))
    for q, ((ya, da), (yb, db)) in enumerate(zip(line, line[1:])):
        da -= STEP
        t = math.atan2(da - db, yb - ya)
        m, deep = rot(x=math.degrees(t)), da * math.cos(t) + 0.3
        more = deep * math.tan(t)
        at = np.array([0, (ya + yb) / 2, z - (da + db) / 2]) + m @ np.array([0, -more / 2, deep / 2])
        out.append(El(at, (2 * w - 2 * STEP * (1 + q), math.hypot(yb - ya, da - db) + more, deep), m, 'grey', 'north east west' + ' up' * (q == len(line) - 2), tag='hump'))
        out[-1].true = True
    return Group(out)


def port():
    """One landing of the silo: SR2's common body before its display, the pipe on the viewer's left."""
    body = pod(9, hide=6, wall=True, cap='white')
    knobs = knob(-1.6, 1.1, 2.9, 'blue', 'ring', 42, (0, 19.7, 4.6)) + knob(0.8, 2.1, 2.1, 'lime', 'button', 42, (0, 19.7, 4.6))      # its top 1.6 px over the screen's lower edge, as in SR2
    x, z, r = -17.1, 19.1, 2.1
    low = [(x, 17.2, z), *bend((x, 17.2, z), (x, 10.1, z), (-15.8, 10.1, 30.6), 4.6, 3)]
    low += bend((x, 10.1, z), (-15.8, 10.1, 30.6), (-9, 10.1, 30.6), 4.0, 3) + [(-8.9, 10.1, 30.6)]
    pipe = tube(low, r, 'grey') + tube([(x, 17.2, z), (x, 31.5, z)], r, 'navy') + tube([(x, 31.5, z), (x, 34.4, z)], 2.4, 'grey') + tube([(x, 34.4, z), (x, 48, z)], r, 'navy')
    pipe += collar(x, z, 16.4, 17.7, 2.5, 'navy') + collar(x, z, 30.2, 32.2, 2.6) + collar(x, z, 47.2, 49.6, 2.6)
    pipe += turned(lathe([(3.3, 0), (3.3, 1.5), (2.0, 1.9)], 8, 'grey', tag='flange'), rot(z=90), (-8.8, 10.1, 30.6))
    return [body.put(z=30.5), Group(knobs).put(z=30.5), screen(), back(22.6, 5.5, 0, ((18, 6.5), (29, 4.3), (42, 1.7))), Group(pipe)]      # half a px further in: its front stays in the landing's own cell


def cane(top, down=0.0, x=-17.1, z=19.1, r=2.1, reach=19.5):
    """The pipe's upper end: from the collar up and over into the tank. top: its highest px; down: how steeply it dives."""
    out = math.hypot(x, z)
    h = np.array([-x, 0, -z]) / out
    q, y = 4.5, top - r - 4.5
    f = math.radians(90 + down)
    arc = [np.array([x, y, z]) + (0, q * math.sin(f * k / 4), 0) + h * q * (1 - math.cos(f * k / 4)) for k in range(5)]
    d = h * math.cos(math.radians(down)) - np.array([0, math.sin(math.radians(down)), 0])
    away = out - math.hypot(arc[-1][0], arc[-1][2])
    return arc, arc[-1] + d * (out - away - reach) / math.cos(math.radians(down)), d


def first_pipe():
    """The front landing's: its flange lies on the dome of the smallest silo, on the bigger ones it runs into the drum."""
    arc, end, d = cane(56.7, 35, reach=17.4)
    out = tube([(-17.1, 49, 19.1), *arc, end], 2.1, 'grey')
    m = np.array([np.cross(-d, (0, 1.0, 0)) / np.linalg.norm(np.cross(-d, (0, 1.0, 0))), -d, np.zeros(3)]).T
    m[:, 2] = np.cross(m[:, 0], m[:, 1])
    return Group(out + turned(lathe([(3.4, -0.9), (3.4, 0.7), (2.0, 1.1)], 8, 'grey', tag='flange'), m, end))


def high_pipe(i):
    """The others', ever higher."""
    x, z = -17.1, 19.1
    top = {1: 66.3, 2: 76.8, 3: 100.7}[i]
    arc, end, _ = cane(top)
    mid = [(x, 71.7, z)] if i == 3 else []                       # two lengths, joined under a collar: an element is at most 32 px long
    out = (tube([(x, 49, z), *mid], 2.1, 'grey') if mid else []) + tube([*(mid or [(x, 49, z)]), *arc, end], 2.1, 'grey')
    if i == 3:
        out += tube([(x, 78.8, z), (x, 93.3, z)], 2.3, 'blue') + collar(x, z, 71, 72.4, 2.5) + collar(x, z, 92.6, 93.9, 2.6, 'navy')      # the longest has a blue piece
    return Group(out)


# ------------------------------------------------------------------------------------------------ the market link

def link_dish():
    """SR2's blue dish with the grey floor that it stands on."""
    out = lathe([(12.9, 0), (13.8, 1), (13.8, 2.3), (13.3, 3.9), (10.6, 5.2), (8.9, 5.5), (8.7, 4.5), (0, 5.45)], N, ('white', 'white', 'blue', 'blue', 'blue', 'white', 'grey'), tag='dish')

    def stuff(Q, M, tags, mat):
        c, y, side = around(Q, M)
        r = np.hypot(Q[:, 0], Q[:, 2])
        d = (tags == 'dish') & (mat == 'blue')
        mat[d & (r < 9.6)] = 'white'                             # the bright line round the hollow
        a = np.floor(np.degrees(np.arctan2(Q[:, 0], Q[:, 2])) / 5.625 + 0.5).astype(int)      # four to a side, half a one on: a colour that ended where two plates meet would show as a hairline
        mat[d & (r > 12.9) & (worn(a, 9) > 0)] = 'white'
        mat[(tags == 'dish') & (mat == 'grey') & (r > 6.7) & (r < 7.9)] = 'navy'
        return mat
    return Group(out, stuff)


def market_link():
    """gadgetMarketLink, 2.67 m wide and 3.78 m high: the common body before SR2's display, in a blue dish."""
    def prices(Q, M, tags, mat):
        mat = look(Q, M, tags, mat)
        x, y = np.floor(Q[:, 0] + 1e-3), np.floor(Q[:, 1] + 1e-3)
        g = (tags == 'glass') & (M[:, 2] > 0.9)
        for i, h in enumerate((1, 2, 4, 3)):                      # SR2's picture: columns of bars, over them a red arrow down and a green one up
            for k in range(h):
                for row, col in ((0, 'sea'), (1, 'teal')):
                    mat[g & (x >= 3 * i - 5) & (x < 3 * i - 3) & (y == 23 + 2 * k + row)] = col
        for row, line in ((32, '.rrr.g......'), (31, '..r.ggg.....')):
            for k, q in enumerate(line):
                if q != '.':
                    mat[g & (y == row) & (x == k - 6)] = {'r': 'red', 'g': 'green'}[q]
        return mat
    s = slab(z=0, y0=14.5, y1=39, glass=(22, 34), low=None)
    look, s.stuff = s.stuff, prices
    foot = Group([box(-7.6, 7.6, 5, 14.5, -5.05, -0.3, 'grey', 'south north east west', tag='foot')])
    return [link_dish(), pod(7, hide=5, wall=True).put(0, 5.5, 0), s, foot, back(-5, 5.9, 3.5, ((18.6, 5.2), (26, 3.4), (34.3, 0.1)))]      # the inner light runs into it, the outer one round it


def small_link():
    """The same where something stands over it or beside it: 6 px a metre, inside its own cell."""
    dish = lathe([(7.5, 0), (8, 0.6), (8, 1.4), (7.7, 2.3), (6.1, 3.0), (5.2, 3.2), (5.0, 2.6), (0, 3.1)], N, ('white', 'white', 'blue', 'blue', 'blue', 'white', 'grey'), tag='dish')

    def prices(Q, M, tags, mat):
        x, y = np.floor(Q[:, 0] + 1e-3), np.floor(Q[:, 1] + 1e-3)
        f = M[:, 2] > 0.9
        g = f & (x >= -3) & (x < 3) & (y >= 13) & (y < 19) & ~(((x == -3) | (x == 2)) & ((y == 13) | (y == 18)))
        mat[g] = 'recess'
        for i, h in enumerate((1, 2, 3)):
            mat[g & (x == i - 1) & (y >= 14) & (y < 14 + h)] = 'teal'
        mat[g & (x == -3) & (y == 17)] = 'red'
        mat[g & (x == -2) & (y == 17)] = 'green'
        mat[f & ((x == -4) | (x == 3)) & (y == 20)] = 'groove'
        return mat
    back = [box(-3.2, 3.2, 2.5, 12, -6, -2.9, 'grey', 'north east west up', tag='hump'), El((0, 15.25, -3.04), (6, 8.4, 2.9), rot(x=22), 'grey', 'north east west', tag='hump')]
    back[1].true = True
    return [Group(dish), B.bud(4.0).put(0, 3), Group(plate(4.5, 2.9, 22, -2.9, 0.1, high=1.3, faces='south north', tag='slab') + back, prices)]


TONE = ((214, 250, 255), (150, 226, 250), (96, 190, 238))         # SR2's files do not hold it: taken from its other blue lights
FRAMES, W, H = 16, 128, 16
RINGS = ((10.0, 5.1, 11.1, 0, 6), (12.1, 4.3, 6.3, 8, 2))         # radius, from, to, first row, rows


def noise(seed, wide):
    """0..1, soft, repeats after wide px sideways and after 16 px up."""
    r, out = np.random.default_rng(seed), np.zeros((16, wide))
    for cx, cy, a in ((8, 8, .55), (4, 4, .45)):
        g = r.random((16 // cy, max(1, round(wide / cx)))); y, x = np.mgrid[0:16, 0:wide]; fy, fx = y / cy, x * g.shape[1] / wide
        i, k = np.floor(fy).astype(int), np.floor(fx).astype(int); s = lambda t: t * t * (3 - 2 * t); v, u = s(fy - i), s(fx - k); G = lambda a_, b_: g[a_ % g.shape[0], b_ % g.shape[1]]
        out += a * ((1 - v) * ((1 - u) * G(i, k) + u * G(i, k + 1)) + v * ((1 - u) * G(i + 1, k) + u * G(i + 1, k + 1)))
    return (out - out.min()) / np.ptp(out)


def smoke():
    """The light that rises from the link's dish: SR2 has two shells of it (0.97 m wide up to 1.11 m, 1.18 m wide up to 0.62 m), a smoke that climbs, brightest
    just over the dish. 128 x 16, 16 frames: rows 0..6 the inner ring's 64 px, rows 8..10 the outer one's 77."""
    a = np.zeros((H * FRAMES, W, 4), np.uint8)
    for (r, y0, y1, row, rows), wide, seed in zip(RINGS, (64, 77), (4, 11)):
        n = noise(seed, wide)
        for t in range(FRAMES):
            for j in range(rows):                               # j = 0: the lowest
                b = (1 - (j + 0.4) / rows) ** 0.8 * (0.35 + 0.65 * n[(j - t) % 16])          # it climbs 1 px a frame
                lv = np.round(b * 6) / 6                        # few steps, as pixels have them
                a[t * H + row + rows - 1 - j, :wide, :3] = np.where(lv[:, None] > .62, TONE[0], np.where(lv[:, None] > .36, TONE[1], TONE[2]))
                a[t * H + row + rows - 1 - j, :wide, 3] = np.round(215 * lv)
    return {'textures/block/market_link_light.png': a, 'textures/block/market_link_light.png.mcmeta': {'animation': {'frametime': 3, 'interpolate': True, 'width': W, 'height': H}}}


SMALL = ((5.9, 3.1, 6.1, 3, 3), (7.0, 2.7, 3.7, 9, 1))            # the same over the small dish: only the lowest rows


def shine(j, cell, rings=RINGS):
    """Both rings as 16 plates each, seen from both sides."""
    j['textures']['light'] = 'mcslime:block/market_link_light'
    for r, y0, y1, row, rows in rings:
        half = r * math.tan(math.pi / 16)
        for k in range(16):
            u = k * 2 * half
            uv = [round(v, 4) for v in (u / W * 16, row, (u + 2 * half) / W * 16, row + rows)]
            j['elements'].append({'from': [round(8 - half, 4), y0 - 16 * cell[1], 8 + r - 0.2], 'to': [round(8 + half, 4), y1 - 16 * cell[1], 8 + r], 'rotation': {'origin': [8, 0, 8], 'axis': 'y', 'angle': (k * 22.5 + 180) % 360 - 180},
                                  'shade_direction_override': 'up', 'light_emission': 15, 'faces': {'south': {'uv': uv, 'texture': '#light'}, 'north': {'uv': [uv[2], uv[1], uv[0], uv[3]], 'texture': '#light'}}})


# ------------------------------------------------------------------------------------------------ the files

SMALLER = 0.68                                                  # the silo in an inventory: all of it in one model
#: name: (what makes it, how much higher it stands, the cells that draw it: an element goes to the first one it fits into, the light over it)
PIECES = {'silo_tank': (lambda: [silo_base()], 0, [(0, 1, 0)], None), 'silo_white': (lambda: [silo_white()], 0, [(0, 3, 0)], None), 'silo_blue': (lambda: [silo_blue()], 0, [(0, 5, 0)], None),
          'silo_dome': (lambda: [silo_top()], 0, [(0, 3, 0)], None), 'silo_dock': (port, 0, [(0, 1, -2), (0, 2, -2)], None),
          'silo_pipe_1': (lambda: [first_pipe()], 0, [(0, 3, 0)], None), 'silo_pipe_2': (lambda: [high_pipe(1)], 0, [(0, 3, 0)], None), 'silo_pipe_3': (lambda: [high_pipe(2)], 0, [(0, 4, 0)], None),
          'silo_pipe_4': (lambda: [high_pipe(3)], 0, [(0, 4, 0)], None), 'market_link_tall': (market_link, 0, [(0, 1, 0)], RINGS), 'market_link_shell': (small_link, 0, [(0, 0, 0)], SMALL)}
#: the dome on the higher tanks: the same picture, so many px higher, in a cell so many rows higher
HIGHER = {'silo_dome_2': (28, (0, 5, 0)), 'silo_dome_3': (58, (0, 7, 0))}


def corners(els):
    return np.concatenate([e.c + (e.m @ (e.h * np.array(np.meshgrid(*[(-1, 1)] * 3)).T.reshape(-1, 3)).T).T for e in els])


def machine(name):
    make, up, _, _ = PIECES[name]
    return B.baked(Machine(name, [g.put(y=up).put(yaw=180).put(8, 0, 8) for g in make()]))


def fits(e, cell):
    j = e.json(cell)
    return all(-16 <= v <= 32 for v in (*j['from'], *j['to'])) or K.within(j) is not None


def split(t, cells):
    """One model a cell: each draws what fits into it and into none before it."""
    els, eyes, uv, out = t.els, t.eyes, t.uv, []
    first = lambda e: next((c for c in range(len(cells)) if fits(e, cells[c])), None)
    at, there = [first(e) for e in els], [first(e) for e in eyes]
    assert None not in at + there, t.name
    for c, cell in enumerate(cells):
        ids = [n for n, k in enumerate(at) if k == c]
        t.els, t.eyes, t.uv = [els[n] for n in ids], [e for e, k in zip(eyes, there) if k == c], {(i, f): v for i, n in enumerate(ids) for (m, f), v in uv.items() if m == n}
        out.append(t.model(cell))
    t.els, t.eyes, t.uv = els, eyes, uv
    return out


def small_whole():
    """The silo with one port as an item: its four pieces in one model, made smaller so that it fits."""
    parts, tex, els, P = ('silo_tank', 'silo_dome', 'silo_dock', 'silo_pipe_1'), {}, [], []
    for k, name in enumerate(parts):
        t = machine(name)
        tex[str(k)] = f'mcslime:block/{name}'
        P.append(corners(t.els + t.eyes) - (8, 0, 8))
        for cell, j in zip(PIECES[name][2], split(t, PIECES[name][2])):
            for e in j['elements']:
                for f in e['faces'].values():
                    f['texture'] = f'#{k}'
                els.append((e, 16.0 * np.array(cell)))
    P = np.concatenate(P)
    mid = (P.min(0) + P.max(0)) / 2
    place = lambda v, up: [K.num(q, 4) for q in ((np.array(v) + up - (8, 0, 8) - mid) * SMALLER + 8)]
    for e, up in els:
        e['from'], e['to'] = place(e['from'], up), place(e['to'], up)
        if 'rotation' in e:
            e['rotation']['origin'] = place(e['rotation']['origin'], up)
        assert all(-16 <= v <= 32 for v in e['from'] + e['to']), e
    return {'models/item/silo.json': {'textures': tex | {'particle': tex['0']}, 'display': R.poses((P - mid) * SMALLER, 180, 0.25), 'elements': [e for e, _ in els]}}


def states():
    """Which cell draws which piece. The column over the core knows everything; a cell of a port only where it stands."""
    sides = (('north', 0), ('east', 90), ('south', 180), ('west', 270))
    apply = lambda model, y: {'model': f'mcslime:block/{model}'} | ({'y': y % 360} if y % 360 else {})
    silo = [{'when': {'half': 'lower', 'ports': str(p), 'facing': f}, 'apply': apply(f'silo_p{p}', y)} for p in (1, 2, 3, 4) for f, y in sides]
    silo += [{'when': {'half': 'upper'}, 'apply': apply('silo_upper', 0)}]
    for model, row, ports, turn in (('silo_tank', 1, '1|2|3|4', 0), ('silo_white', 3, '2|3|4', 0), ('silo_blue', 5, '3|4', 0), ('silo_dome', 3, '1', 0), ('silo_dome_2', 5, '2', 0), ('silo_dome_3', 7, '3|4', 0),
                                    ('silo_pipe_1', 3, '1|2|3|4', 0), ('silo_pipe_2', 3, '2|3|4', 90), ('silo_pipe_3', 4, '3|4', 180), ('silo_pipe_4', 4, '4', 270)):
        silo += [{'when': {'half': f'row_{row}', 'ports': ports, 'facing': f}, 'apply': apply(model, y + turn)} for f, y in sides]
    part = [{'when': {'x': str(x), 'y': str(1 + k), 'z': str(z)}, 'apply': apply('silo_dock' + ('_high' if k else ''), y)} for (x, z), (_, y) in zip(((2, 0), (4, 2), (2, 4), (0, 2)), sides) for k in (0, 1)]
    return {'blockstates/silo.json': {'multipart': silo}, 'blockstates/silo_part.json': {'multipart': part}}


def build(n):
    """{file: what it holds} of one piece, and a line about it."""
    if n in ('light', 'states', 'item'):
        files = {'light': smoke, 'states': states, 'item': small_whole}[n]()
        return files, f'{n:20s} {len(files)} files'
    _, _, cells, light = PIECES[n]
    t = machine(n)
    bad, (els, faces), P = K.flicker(t.els), t.counts(), corners(t.els + t.eyes)
    models = split(t, cells)
    line = f'{n:20s} {els:4d} elements {faces + sum(len(e.faces) for e in t.eyes):4d} faces  {t.tw} x {t.th}  px {np.round(P.min(0), 1)} .. {np.round(P.max(0), 1)}  by cells {[len(m["elements"]) for m in models]}'
    for q in sorted({(t.els[i].tag, f, t.els[j].tag, g, float(p)) for i, f, j, g, p, a in bad}):
        line += f'\n      {q}'
    if light:
        shine(models[0], cells[0], light)
    files = {f'textures/block/{n}.png': t.rgba}
    for k, m in enumerate(models):
        files[f'models/block/{n}{"_high" if k else ""}.json'] = m
    if n == 'silo_dome':
        for name, (up, cell) in HIGHER.items():
            high = machine(n)
            for e in high.els + high.eyes:
                e.c = e.c + (0, up, 0)
            files[f'models/block/{name}.json'] = split(high, [cell])[0]
    if n == 'market_link_tall':
        files[f'models/block/{n}.json'] |= {'display': R.poses(P - 16.0 * np.array(cells[0]) - 8, 180, 0.3)}
    return files, line


if __name__ == '__main__':
    raise SystemExit(1 if R.main(build, [*PIECES, 'light', 'states', 'item']) and '--check' in sys.argv else 0)
