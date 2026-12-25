"""The Waterworks' small things, as on sheets 63 and 64 (user 2026-12-25): round barrel corals, nets on wooden poles, steel bands without a break,
round spouts and the water that bends out of them into the pool, broad leaves and twigs in planters, sand that falls out of the ceiling itself.
Loose pieces of a Lining: whole px in size, wherever they are wanted. Two that lie over each other are never in one plane: every other one is a tenth
of a px off.
"""
import math
import numpy as np
import ww_lining as lin
import ww_stream
from ww_lining import norm

T = '!mcslime:block/waterworks_'
PINK, BLUE, IN = T + 'tube_pink', T + 'tube_blue', '_in'
WOOD, ROPE, LEAF, TWIG, TIP, DISC, STEEL, WATER = (T + n for n in ('wood', 'rope', 'leaf', 'twig', 'twig_tip', 'disc', 'steel_smooth', 'water'))
SAND = '!mcslime:block/labyrinth_sand_stream'
SIDES = ('north', 'south', 'east', 'west')
UP = np.array((0, 1., 0))


def free(L_, m, Q, size, faces, look=None, cell=None, own=False):
    """a loose piece. m: its middle, px; Q: columns are its own x, y, z; size: whole px; look: by which point its cell is sought (px); cell: that one and no other; own: as light as a face that looks up, not in the game's shade. True if it has a place"""
    m, size = np.array(m, float), np.array(size, int)
    look = m if look is None else np.array(look, float)
    c0 = np.floor(look / 16).astype(int)
    for c in [cell] if cell is not None else [tuple(int(v) for v in c0 + d) for d in lin.ROUND_ABOUT]:
        o = m - np.array(c) * 16
        if c not in L_.cut or (o - size / 2 < -16).any() or (o + size / 2 > 32).any():
            continue
        a = [round(v, 3) + 0.0 for v in lin.euler(Q)]
        r3 = lambda v: [round(float(x), 3) + 0.0 for x in v]
        lo = r3(o - size / 2)
        on = [i for i in range(3) if abs(a[i]) > 1e-3]
        turn = {} if not on else {'rotation': {'origin': r3(o), 'axis': 'xyz'[on[0]], 'angle': a[on[0]]}} if len(on) == 1 else {'rotation': {'origin': r3(o), **{'xyz'[i]: a[i] for i in range(3)}}}
        L_.els[c].append({'from': lo, 'to': r3(np.array(lo) + size), **turn, **({'shade_direction_override': 'up'} if own else {}), 'faces': faces})
        return True
    L_.lost.append(tuple(int(v) for v in c0) if cell is None else cell)
    return False


def small(w, h, texture, u=0, v=0):
    """so many px of a sheet of 16"""
    u, v = u % (17 - min(w, 16)), v % (17 - min(h, 16))
    return {'uv': [u, v, u + min(w, 16), v + min(h, 16)], 'texture': texture}


def big(w, h, texture=STEEL, u=0, v=0):
    """so many px of a sheet of 128"""
    u, v = u % (129 - w), v % (129 - h)
    return {'uv': lin.uv8([u, v, u + w, v + h]), 'texture': texture}


def basis(n):
    """columns: across, along n, across"""
    n = norm(n)
    h = UP if abs(n[1]) < .95 else np.array((1., 0, 0))
    z = norm(np.cross(n, h))
    return np.stack([np.cross(n, z), n, z], 1)


def spin(Q, deg):
    """turned about its own y"""
    return Q @ lin.about('y', deg)


# --- corals

def tube(L_, p, n, size, picture, rnd):
    """a barrel coral, eight sides, thickest in the middle, with a lip round its dark mouth. p: the middle of its foot, blocks; n: where it opens; size: as ww_steel_70's old box had it"""
    d, high = max(7, round(size[0] * rnd.uniform(1.15, 1.5))), max(6, round(size[1] * rnd.uniform(1., 1.3)))
    n = norm(n)
    Q, p, look = basis(n), (np.array(p, float) - n * .12) * 16, np.array(p, float) * 16 + n * 2
    foot, neck = round(high * .4), max(2, round(high * .25))
    side = lambda v: int(np.ceil(v * np.tan(np.radians(22.5)) - .02))
    ok = True
    for i in range(4):
        q, s = spin(Q, 45 * i), i * 3
        w = side(d - 2)
        ok &= free(L_, p + n * foot / 2, q, (w, foot, d - 2), {f: small(w, foot, picture, s, 9) for f in ('north', 'south')}, look)
        w, h = side(d), high - foot - neck
        m = p + n * (foot + h / 2 + i * .1)
        ok &= free(L_, m, q, (w, h, d), {**{f: small(w, h, picture, s, 3) for f in ('north', 'south')}, **{f: small(w, d, picture, s, 0) for f in ('up', 'down')}}, look)
    for i in range(8):
        q, w = spin(Q, 45 * i), side(d - 1)
        m = p + n * (high - neck / 2 + i % 4 * .1) + q[:, 2] * ((d - 1) / 2 - 1)
        ok &= free(L_, m, q, (w, neck, 2), {'south': small(w, neck, picture, i, 0), 'north': small(w, neck, picture + IN, i, 0), 'up': small(w, 2, picture, i, i)}, look)
    w = d - 4
    free(L_, p + n * (high - neck + .5), Q, (w, 1, w), {'up': small(w, w, picture + IN, 2, 2)}, look)
    return ok


def twig(L_, x, y, z, out, rnd):
    """SR2's thin dark coral: a crooked stem with side twigs, light at their tips. out: 1 or -1, the way the planter looks along z"""
    p, d = np.array((x, y, z)), np.array((rnd.uniform(-.25, .25), 1, 0.))
    left = rnd.choice((0, 1))
    for k in range(4):
        q = p + norm(d) * rnd.uniform(.2, .3)
        rod(L_, p, q, 1, TWIG)
        f = 1 if (k + left) % 2 else -1
        e = q + (f * .2, .14, out * rnd.uniform(0, .1))
        rod(L_, q, e, 1, TWIG, off=np.array((0, 0, .01 * (1 + k % 2))))
        rod(L_, e, e + (f * .03, .1, 0), 2, TIP, True)
        p, d = q, np.array((rnd.uniform(-.5, .5), 1, rnd.uniform(-.1, .1)))
    rod(L_, p, p + (0, .12, 0), 2, TIP, True)


def leaf(L_, p, d, out, long, rnd):
    """a broad blade in five flats, bending over to a point. d: the way it starts, out: the way it bends"""
    p, d, out = np.array(p, float), norm(d), np.array(out, float)
    side = norm(np.cross(d, out))
    n = max(2, round(long * 16 / 5))
    for i, w in enumerate((3, 5, 5, 3, 1)):
        free(L_, (p + d * n / 32) * 16, np.stack([side, d, np.cross(side, d)], 1), (w, n + (i < 4), 0), {f: small(w, n + 1, LEAF, 5 - w // 2, 3 * i) for f in ('north', 'south')}, p * 16)
        p = p + d * n / 16
        d = norm(d + (0, -.08 * (i + 1), 0) + out * .06)


# --- rods, poles, nets

def rod(L_, a, b, w, picture, tip=False, off=0):
    """a square one from a to b, blocks; w: px"""
    a, b = np.array(a, float) + off, np.array(b, float) + off
    long, u = np.linalg.norm(b - a) * 16, norm(b - a)
    Q, at = basis(u), 0
    while at < long - .3:
        h = min(16, int(np.ceil(long - at)))
        f = {k: small(w, h, picture, 3 + 4 * i, at) for i, k in enumerate(SIDES)}
        if tip and at + h >= long:
            f['up'] = small(w, w, picture, 6, 6)
        free(L_, a * 16 + u * (at + h / 2), Q, (w, h, w), f)
        at += h


def pole(L_, x, y, z, high, lean=(.12, .08)):
    """a round one of wood, two turns of rope about it"""
    a, b = np.array((x, y, z), float), np.array((x + lean[0], y + high, z + lean[1]))
    u = norm(b - a)

    def round_(m, d, h, picture, cap):
        w = int(np.ceil(d * np.tan(np.radians(22.5)) - .02))
        for i in range(4):
            f = {k: small(w, h, picture, 4 * i) for k in ('north', 'south')}
            free(L_, m + u * i * .1 * cap, spin(basis(u), 45 * i), (w, h, d), {**f, **({'up': small(w, d, picture, 5, 3)} if cap else {})}, m)
    at, long = 0, high * 16
    while at < long - .3:
        h = min(16, int(np.ceil(long - at)))
        round_(a * 16 + u * (at + h / 2), 5, h, WOOD, at + h >= long)
        at += h
    for t in (.45, .85):
        round_((a + (b - a) * t) * 16, 6, 2, ROPE, 1)


def net(L_, a, b, high):
    """slack, of crossed ropes, between the feet a and b of two poles (blocks); it hangs lower towards b"""
    a, b = np.array(a, float), np.array(b, float)
    n = norm(np.cross(b - a, UP))
    pt = lambda s, t: a + (b - a) * (.03 + .94 * s) + UP * (.2 + (high * t + .15) * (1 - .62 * np.sin(np.pi * min(1, s * .62))) - .3 * np.sin(np.pi * s) * t) + n * .22 * np.sin(np.pi * s) * np.sin(np.pi * t)
    across, up = 8, 5
    for i in range(across):
        for t, w in ((1, 2), (0, 1)):
            rod(L_, pt(i / across, t), pt((i + 1) / across, t), w, ROPE, off=-n * (1 + i % 2) / 160)
        for j in range(up):
            p, q = ((i, j), (i + 1, j + 1)) if (i + j) % 2 else ((i, j + 1), (i + 1, j))
            rod(L_, pt(p[0] / across, p[1] / up), pt(q[0] / across, q[1] / up), 1, ROPE, off=n * (i % 2 * 2 + j % 2) / 160)


# --- steel

def band(L_, c, r, a0, a1, y, inward, high=6, deep=3, k=None):
    """along an upright round wall, all of one height, with a lip. a0, a1: degrees from +x to +z; inward: the wall is hollow; y: its middle"""
    turn = np.radians(abs(a1 - a0))
    k = k or max(1, round(abs(a1 - a0) / 11.25), int(np.ceil(turn * r - .02)))
    for i in range(k):
        phi = np.radians(a0 + (a1 - a0) * (i + .5) / k)
        out = np.array((np.cos(phi), 0, np.sin(phi)))
        n = out * (-1 if inward else 1)
        Q = np.stack([np.cross(UP, n), UP, n], 1)
        at = np.array((c[0], y, c[1])) * 16. + out * r * 16 + UP * (i % 2 * .1 + .05)      # and not level with a straight bar it meets
        for h, d0, d1, up in ((high, -1, deep, 0), (2, deep - 1, deep + 1, high / 2 - 1.5)):
            front = r * 16 + (-d1 if inward else d1)
            w = int(np.ceil(2 * front * np.tan(turn / k / 2) - .02))
            tex = (lambda u, v: big(u, v, STEEL, i * 23, 40)) if not up else (lambda u, v: {'uv': [4, 4, 5, 5], 'texture': T + 'steel_flat_light'})
            free(L_, at + n * (d0 + d1) / 2 + UP * up, Q, (w, h, d1 - d0), {'south': tex(w, h), 'up': tex(w, d1 - d0), 'down': tex(w, d1 - d0)}, at + n * 3, own=True)


def spout(L_, c, n):
    """SR2's round spout on a wall: four round lobes behind a disc with a thick rim, an S of openwork before its dark mouth. c: its middle on the wall, blocks; n: out of it"""
    n = norm(n)
    w, c = np.cross(UP, n), np.array(c, float) * 16 + n * 1.6
    way = lambda deg: np.cos(np.radians(deg)) * w + np.sin(np.radians(deg)) * UP

    def disc(m, r, back, front, paint):
        """sixteen sides: eight boxes across each other"""
        side = int(np.ceil(2 * r * np.tan(np.radians(11.25)) - .02))
        for i in range(8):
            out = way(22.5 * i)
            free(L_, m + n * ((back + front) / 2 - i * .1), np.stack([np.cross(out, n), out, n], 1), (side, 2 * r, front - back), {f: paint(side, 2 * r if f == 'south' else front - back, 17 * i) for f in ('south', 'up', 'down')}, m + n * 3)

    def ring(m, r0, r1, back, front, a0=0, a1=360, step=22.5, paint=None):
        for i in range(round((a1 - a0) / step)):
            out = way(a0 + (i + .5) * step)
            side = int(np.ceil(2 * r1 * np.tan(np.radians(step / 2)) - .02))
            free(L_, m + out * (r0 + r1) / 2 + n * ((back + front) / 2 - i % 2 * .1), np.stack([np.cross(out, n), out, n], 1), (side, r1 - r0, front - back),
                 {f: (paint or plain)(side, r1 - r0 if f == 'south' else front - back, 17 * i) for f in ('south', 'up', 'down')}, m + n * 3)
    plain = lambda u, v, s: big(u, v, STEEL, s, s)
    dark = lambda u, v, s: small(min(u, 16), min(v, 16), DISC)
    for i in range(4):
        o = c + way(90 * i) * 13.8
        disc(o, 10, -5, 4, plain)
        ring(o - n * .85, 7, 10, 3, 6)
    disc(c, 18, -5, 6, plain)
    ring(c, 14, 18, 5, 9)
    ring(c, 12, 14, 5, 8)
    disc(c, 13, 6, 7, dark)
    for t in (0, 180):
        ring(c + way(t + 180) * 6.4 - n * (.25 + t / 900), 5, 7, 7, 9, t, t + 180)
        ring(c + way(t + 90) * 6.4 - n * (.25 + t / 900), 5, 6, 7, 8, t + 90, t + 270)


# --- what falls

STRIP, BEND, X0 = ww_stream.SIDE, math.radians(ww_stream.BEND), ww_stream.X0


def pour(L_, c, n, top, face=7, back=6, low=58.125, foot=59):
    """water out of a spout: level out of its mouth, round a tight bend, down into the pool in one sheet. c: the spout's middle on the wall, blocks; top: how high it leaves;
    face: px from the wall to the mouth; low: how deep it goes; foot: the lowest cell it may be drawn by. The cells it falls through, from above"""
    n, steps = norm(n), 6
    R = 1 / math.sin(math.radians(45 / steps))                   # so that a step of the bend is 2 px
    right = np.cross(UP, n)
    C = np.array(c, float) * 16
    C[1] = math.floor(top * 16 - R) + R                          # the straight sheet starts on a whole px
    P = [(0., face - back), (0., float(face))] + [(-R * (1 - math.cos(math.radians(90 * i / steps))), face + R * math.sin(math.radians(90 * i / steps))) for i in range(1, steps + 1)]
    y = round(C[1] - R)
    levels = [y] + [v for v in range((y - 1) // 16 * 16, int(low * 16), -16)] + [int(low * 16)]
    P = P[:-1] + [(v - C[1], face + R) for v in levels]
    lens = [round(math.dist(a, b)) for a, b in zip(P, P[1:])]
    s = -sum(lens[:steps + 1]) - y % 16                           # a whole cell shows the picture from its top, as the stream's own block does
    base = np.floor(np.array(c) + n * (face + R) / 16).astype(int)
    cells = []
    for (y0, e0), (y1, e1), l in zip(P, P[1:], lens):
        d = norm(UP * (y1 - y0) + n * (e1 - e0))
        m = C + UP * (y0 + y1) / 2 + n * (e0 + e1) / 2
        cell = (int(base[0]), max(foot, int(math.floor((m[1] - .01) / 16))), int(base[2]))
        cells += [cell] * (cell not in cells)
        out = np.cross(right, -d)
        for k in (0, -1, 1):
            across = right * math.cos(BEND) - out * math.sin(BEND) * k if k else right
            mid = m + (right * (STRIP / 2 * k) + across * (STRIP / 2 * k) if k else 0)
            u, v = (X0 + STRIP * (k + 1)) / 2, s % 16 / 2
            uv = [u, v, u + STRIP / 2, v + l / 2]
            free(L_, mid, np.stack([across, -d, np.cross(across, -d)], 1), (STRIP, l, 0), {'south': {'uv': uv, 'texture': WATER}, 'north': {'uv': [uv[2], uv[1], uv[0], uv[3]], 'texture': WATER}}, cell=cell, own=True)
        s += l
    return cells


def sand_on(runs, streams, open_, els):
    """the sand's streams go on into the ceiling: {cell of a lining over one: elements more}. runs: what ww_stream.lay gave, streams: its cells, els: the linings' cells.
    A stream's own top reaches to the end of the cell over it"""
    more = {}
    for run in runs:
        x, z, _, y1 = run['columns_mod'][0]
        state = streams[x, y1, z]
        thin, turn = 'thin=true' in state, next(d for k, d in (('south', 0), ('west', -90), ('north', 180), ('east', 90)) if f'facing={k}' in state)
        A, mid = lin.about('y', turn), np.array((x + .5, 0, z + .5))
        lines = []                                                # upright lines the sheet consists of
        for a, b, _, hinge, deg in ww_stream.strips(thin):
            for t in (0, .25, .5, .75, 1):
                p = lin.about('y', deg) @ np.array((a + (b - a) * t - hinge, 0, 0)) + (hinge - 8, 0, ww_stream.Z - 8)
                lines.append(A @ p / 16 + mid)
        h = np.arange(16) / 16 + 1 / 32
        y = y1 + 2
        while True:
            p = np.array([[(q[0], y + v, q[2]) for v in h] for q in lines])
            on = np.flatnonzero(open_(p).any(0))
            if not len(on):
                break
            assert (x, y, z) in els, (run, (x, y, z))
            top = min(16, int(on[-1]) + 3)
            out = more.setdefault((x, y, z), [])
            for e in ww_stream.sheet(0, top, thin):
                a, b = np.array(e['from']), np.array(e['to'])
                Q = A @ (lin.about('y', e['rotation']['angle']) if 'rotation' in e else np.eye(3))
                o = np.array(e['rotation']['origin']) if 'rotation' in e else np.zeros(3)
                m = A @ ((lin.about('y', e['rotation']['angle']) if 'rotation' in e else np.eye(3)) @ ((a + b) / 2 - o) + o - 8) + 8
                L_ = lin.Lining({(x, y, z)})
                assert free(L_, m + np.array((x, y, z)) * 16, Q, b - a, {f: {**v, 'texture': SAND} for f, v in e['faces'].items()}, cell=(x, y, z), own=True)
                out += L_.els[x, y, z]
            run['columns_mod'][0][3] = y
            if top < 16:
                break
            y += 1
    return more
