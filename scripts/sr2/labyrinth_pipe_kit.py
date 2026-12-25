"""The joined-up fittings of the labyrinth's 3-wide round pipe (labyrinth_pipe_med: 3 x 3 cells, 44 px across).

Shapes from SR2's labyPipe90_01, labyPipeS_01, labyPipeSupport_01, labyPipeDecoCap_01, labyPipeConnectorWall_01 and
labyPipeGrate_01, sized for the sky buildings at 0.7. Every piece ends in the straight pipe's own 3 x 3 opening, centred on
its middle cell, so any two of them join. Round parts are 16-gons of bars, each bend a run of 22.5 degree turns.

  labyrinth_pipe_med_elbow     90 degrees, 4 x 4 x 3 cells
  labyrinth_pipe_med_s_long    4 cells sideways in 9; labyrinth_pipe_med_s_short 3 in 7
  labyrinth_pipe_med_elbow45   from a straight pipe into a slanted one
  labyrinth_pipe_med_slant     the slanted straight, repeating every cell of (1, 1)

A piece is drawn standing: it enters at the bottom through the cells round (0, 0, 0) and leans to +x. Each bar belongs to the
cell its middle is in. PART is that cell, TURN one of the block state's 24 quarter turns (x, then y, then z).

Textures from docs/art_spec_v7/labyrinth/paint_pipe_kit_textures.py, one texel a px. The metal carries on from bar to bar
round the pipe and from stretch to stretch along it. Bars that overlap on a plate's face lie a hair apart (STEP), so every
face can have its own grain and none flickers.

  python -I scripts/sr2/labyrinth_pipe_kit.py            writes models, block states and the Java tables
  python -I scripts/sr2/labyrinth_pipe_kit.py --check    says whether the files on disk are what it would write
"""
import importlib.util
import itertools
import json
import math
import os
import sys

import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mcslime')
_s = importlib.util.spec_from_file_location('rp', os.path.join(ROOT, 'docs', 'art_spec_v7', 'labyrinth', 'build_round_pipes_3d.py'))
rp = importlib.util.module_from_spec(_s)
_s.loader.exec_module(rp)

R_IN, R_OUT, RING_IN, RING_OUT = rp.MED_R_IN, rp.MED_R_OUT, rp.MED_R_RING_IN, rp.MED_R_RING_OUT
T = math.tan(math.radians(11.25))
N = np.array([0.0, 0.0, 1.0])                 # every canonical bend lies in the x-y plane
OPEN_STEP = 0.05                             # every other bar's open end stops this much short, so the ends never share a plane
STEP = 0.05                                  # the same for the bars of a round plate that lie over one another
TEX = 'mcslime:block/labyrinth_pipe_kit_'
STRIPS = {3: 0, 4: 6, 5: 13, 7: 21, 8: 31}   # the edge texture: height of a narrow face -> first row
CUT_ROW = 42                                 # and the pipe wall cut across
JOINT_ROW = 52                               # the same where two stretches of a bend meet: a hair of it shows, so it keeps to the skin's darker tones
HALF = 8 * math.sqrt(2)                       # half a period of the slanted pipe
START = np.array([8.0, 0.0, 8.0])             # the middle of the opening a piece starts at


def way(deg):
    return np.array([math.sin(math.radians(deg)), math.cos(math.radians(deg)), 0.0])


def euler(m):
    """x, y, z in degrees with m = Rz Ry Rx."""
    y = math.asin(max(-1.0, min(1.0, -m[2, 0])))
    if abs(m[2, 0]) > 1 - 1e-9:
        return [math.degrees(math.atan2(-m[1, 2], m[1, 1])), math.degrees(y), 0.0]
    return [math.degrees(v) for v in (math.atan2(m[2, 1], m[2, 2]), y, math.atan2(m[1, 0], m[0, 0]))]


class Bar:
    """A box: middle c, half sizes h along the columns of m (across, outward, along the pipe)."""

    pitch = 9.0                                              # texels from bar to bar round the pipe
    row = None                                               # how far up its cell is, wherever it reaches; it keeps to the 3 x 3 across

    def __init__(self, c, h, m, mat, seed, skip=(), flat=None, within=None, at=(0, 0.0), joined=()):
        self.c, self.h, self.m, self.mat, self.seed, self.skip = c, h, m, mat, seed, tuple(skip)
        self.flat, self.within = flat or {}, within          # face -> tone of its broad brass texture; keep to cells -n..n across
        self.at = at                                         # which bar round the pipe, how far along it the bar begins
        self.joined = joined                                 # its ends that meet the next stretch of a bend

    def cell(self):
        c = [int(math.floor(v / 16 + 1e-6)) for v in self.c]
        if self.row is not None:
            return max(-1, min(1, c[0])), self.row, max(-1, min(1, c[2]))
        if self.within is not None:
            c = [max(-1, min(1, c[0])), 0, max(-1, min(1, c[2]))]
        return tuple(c)

    def face(self, f):
        """(texture, x0, y0, x1, y1 in texels, the texture's size)."""
        a, b = {'n': (0, 1), 's': (0, 1), 'e': (2, 1), 'w': (2, 1), 'u': (0, 2), 'd': (0, 2)}[f[0]]
        w, h = 2 * self.h[a], 2 * self.h[b]
        if self.mat == 'window':
            x, y = self.at
            return 'window', x, y, x + w, y + h, (64, 128)
        if f in self.flat:                                   # the outer edge at the texture's right
            y = self.seed * 7 % max(1, int(33 - h))
            return self.flat[f], 32 - w, y, 32, y + h, 32
        if self.mat == 'body' and f in ('up', 'down'):
            k, s = self.at
            x = int(k * self.pitch + .5) % 48
            y = (s if f == 'up' else -s - h) % 32
            return 'pipe', x, y, x + w, y + h, 64
        row = JOINT_ROW if f in self.joined else CUT_ROW if self.mat == 'body' else STRIPS[min(STRIPS, key=lambda v: abs(v - h))]
        x = self.seed * 11 % max(1, int(65 - w))
        return 'edge', x, row, x + w, row + h, 64

    def element(self, cell, k=1.0, off=None):
        o = self.c - 16.0 * np.array(cell) if off is None else self.c * k + off
        e = rp.box_to_element(rp.Box(o - self.h * k, o + self.h * k, self.mat, skip=self.skip), 0, 0, 0, self.seed)
        x, y, z = (round(v, 3) + 0.0 for v in euler(self.m))
        if x or y or z:
            e['rotation'] = {'origin': [rp.r4(v) for v in o], 'x': x, 'y': y, 'z': z}
        for f in e['faces']:
            tex, *uv, size = self.face(f)
            size = (size, size) if isinstance(size, int) else size
            assert all(-1e-6 <= v <= size[i % 2] + 1e-6 for i, v in enumerate(uv)), (f, tex, uv)
            e['faces'][f] = {'uv': [rp.r4(v * 16 / size[i % 2]) for i, v in enumerate(uv)], 'texture': '#' + tex}
        if self.mat == 'window':
            e.update(light_emission=15, shade_direction_override='up')
        return e


def shell(a, b, deg, turn0, turn1, seed, r_in=R_IN, r_out=R_OUT, wide=9.0, mat='body', shrink=0.0, along=0.0, ks=range(16), most=24):
    """The 16 bars (or only ks) of a straight stretch from a to b running at deg, in lengths of most px at most; turn0/1 = half the
    turn at each end, None = an open end."""
    d = way(deg)
    u = np.array([d[1], -d[0], 0.0])           # sideways in the bend's plane, towards the inside of a turn to +x
    ln = float(np.linalg.norm(b - a))
    out = []
    for k in ks:
        p = math.radians(22.5 * k)
        n = math.cos(p) * u + math.sin(p) * N
        t = np.cross(n, d)
        def past(turn):                         # how far the bar runs on past an end: to the mitre, its far edge covered
            if turn is None:
                return -OPEN_STEP * (k % 2)
            q, s = math.tan(math.radians(turn)), math.cos(p)
            return max(-q * s * r_out, -q * s * r_in) + abs(q) * 0.5 * wide * abs(math.sin(p)) + (0.5 + STEP * (k % 2)) * (q != 0)
        e0, e1 = past(turn0), past(turn1)
        lo, hi = -e0, ln + e1
        parts = max(1, math.ceil((hi - lo) / most - 1e-6))
        cuts = [lo + (hi - lo) * i / parts for i in range(parts + 1)]
        for i, (s0, s1) in enumerate(zip(cuts, cuts[1:])):
            skip = ['east', 'west'] * (mat == 'body') + [f for f, keep in (('north', i == 0 and turn0 != 0), ('south', i == parts - 1 and turn1 != 0)) if not keep]
            joined = [f for f, turn in (('north', i == 0 and turn0), ('south', i == parts - 1 and turn1)) if turn]
            r = (r_in + r_out) / 2 - shrink
            out.append(Bar(a + d * (s0 + s1) / 2 + n * r, np.array([wide / 2, (r_out - r_in) / 2, (s1 - s0) / 2]),
                           np.stack([t, n, d], 1), mat, seed * 97 + k * 5 + i, skip, at=(k, along + s0), joined=joined))
            if mat == 'body' and wide != 9.0:
                out[-1].pitch = wide
    return out


def collar(at, deg, seed, r_in=RING_IN, r_out=RING_OUT, wide=10.0, half=2.5):
    d = way(deg)
    return shell(at - d * half, at + d * half, deg, None, None, seed, r_in, r_out, wide, 'brass')


def run(steps, seed, end=None, size=None, most=24):
    """A bend: steps = [(length, degrees)...] from the bottom opening."""
    size = size or MED
    out, p, along = [], START.copy(), 0.0
    for i, (ln, deg) in enumerate(steps):
        q = p + way(deg) * ln
        half = lambda j: None if not 0 <= j < len(steps) else (steps[j][1] - deg) / 2
        t0, t1 = half(i - 1), half(i + 1)
        out += shell(p, q, deg, None if t0 is None else -t0, t1, seed + i, shrink=0.25 * (i % 2), along=along, most=most, **size['pipe'])
        p, along = q, along + ln
    at = size['ring']['half'] + size.get('gap', 1)
    out += collar(START + way(0) * at, 0, seed + 20, **size['ring'])
    if end is not False:
        out += collar(p - way(steps[-1][1]) * at, steps[-1][1], seed + 21, **size['ring'])
    return out, p


def s_bend(side, up, b):
    c = (side - 2 * b * math.sin(math.radians(22.5))) / math.sin(math.radians(45))
    a = (up - 2 * b * math.cos(math.radians(22.5)) - c * math.cos(math.radians(45))) / 2
    assert a > 7 and c > 7, (a, c)
    return [(a, 0), (b, 22.5), (c, 45), (b, 22.5), (a, 0)]


def cells(bars):
    """The bars by the cell each has its middle in."""
    out = {}
    for b in bars:
        out.setdefault(b.cell(), []).append(b)
    return dict(sorted(out.items()))


def slant_tube(p, lo, hi):
    """The endless slanted pipe through p (where the axes meet), its half periods lo..hi-1 counted from p."""
    out = []
    for i in range(lo, hi):
        a = p + way(45) * HALF * i
        out += [(i, b) for b in shell(a, a + way(45) * HALF, 45, 0.0, 0.0, 300 + i % 2, along=HALF * (i % 2))]
    return out


def spoke(deg, r0, r1, y0, y1, wide, seed, skip=(), flat=None, z=0.0):
    """A box lying across the pipe (which runs up): from r0 to r1 out along deg, z to its side."""
    m = np.stack([way_flat(deg), np.array([0.0, 1.0, 0.0]), np.cross(way_flat(deg), [0.0, 1.0, 0.0])], 1)
    c = np.array([8.0, 0.0, 8.0]) + m @ np.array([(r0 + r1) / 2, (y0 + y1) / 2, z])
    return Bar(c, np.array([(r1 - r0) / 2, (y1 - y0) / 2, wide / 2]), m, 'brass', seed, skip, flat, 1)


def way_flat(deg):
    return np.array([math.cos(math.radians(deg)), 0.0, math.sin(math.radians(deg))])


def plate(r0, r1, y0, y1, seed, tone='mid', faces=('up',), sides=16, inner=False):
    """A round plate or ring lying across the pipe: bars whose outer ends are the polygon's sides. faces: the broad faces that show."""
    skip = ['north', 'south'] + ['west'] * (not inner) + [f for f in ('up', 'down') if f not in faces]
    wide = 2 * r1 * math.tan(math.pi / sides)
    lies_over = lambda n: r0 < wide / 2 / math.sin(math.pi / sides * n) - 1e-6          # bars n apart overlap
    levels = next(n for n in range(2, sides // 2 + 1) if sides % n == 0 and not any(lies_over(m) for m in range(n, sides // 2, n)))
    out = []
    for k in range(sides):
        d = STEP * (k % levels)
        out.append(spoke(360 / sides * k, r0, r1, y0 + d * ('down' in faces), y1 - d * ('up' in faces), wide, seed + k, skip, {f: tone for f in faces}))
    return out


MED = dict(arm=40, half=1, pipe=dict(r_in=R_IN, r_out=R_OUT, wide=9.0), ring=dict(r_in=RING_IN, r_out=RING_OUT, wide=10.0, half=2.5))
THIN = dict(arm=8, half=0, gap=0.6, pipe=dict(r_in=3.6, r_out=rp.THIN_R_BARREL, wide=2.9), ring=dict(r_in=5.0, r_out=rp.THIN_R_RING - 0.2, wide=3.2, half=1.2))
LARGE = dict(arm=56, half=2, pipe=dict(r_in=rp.LARGE_R_IN, r_out=rp.LARGE_R_OUT, wide=15.2), ring=dict(r_in=rp.LARGE_R_RING_IN, r_out=rp.LARGE_R_RING_OUT, wide=16.0, half=3.5))


def tee(size, seed):
    """A straight run and, from its middle to +x, a branch of the same pipe; every opening lies arm from where the axes meet. The
    run is cut open behind the branch, the branch's bars begin inside the run's wall."""
    arm, pipe, ring = size['arm'], size['pipe'], size['ring']
    r0, r1, wide = pipe['r_in'], pipe['r_out'], pipe['wide']
    mid, top, side = START + way(0) * arm, START + way(0) * 2 * arm, way(90)
    out = []
    for k in range(16):
        p = math.radians(22.5 * k)
        z = (r0 + r1) / 2 * abs(math.sin(p))
        g = math.sqrt(max(0.0, (r0 + 1.8) ** 2 - z * z)) if math.cos(p) > 0.5 else 0
        for a, b in (((0, arm - g), (arm + g, 2 * arm)) if g else ((0, 2 * arm),)):
            out += shell(START + way(0) * a, START + way(0) * b, 0, None, None, seed, **pipe, along=a, ks=[k], most=16)
        far = r1 * abs(math.sin(p)) + wide / 2 * abs(math.cos(p))
        x = math.sqrt(max(0.0, r1 * r1 - far * far)) - 0.6
        out += shell(mid + side * max(x, 0.5), mid + side * arm, 90, None, None, seed + 1, **pipe, along=x, ks=[k], shrink=0.25, most=16)
    at = ring['half'] + 1
    return out + collar(START + way(0) * at, 0, seed + 20, **ring) + collar(top - way(0) * at, 0, seed + 21, **ring) + collar(mid + side * (arm - at), 90, seed + 22, **ring)


def on_pipe(arc, along, r0, r1, wide, long, turn, mat, seed, skip=(), at=(0, 0.0), joined=()):
    """A box lying on the standing pipe's skin: arc degrees round from +x, along px up, turned about its own outward way."""
    p, q = math.radians(arc), math.radians(turn)
    n = np.array([math.cos(p), 0.0, math.sin(p)])
    up = np.array([0.0, 1.0, 0.0])
    t = np.cross(n, up)
    m = np.stack([math.cos(q) * t + math.sin(q) * up, n, -math.sin(q) * t + math.cos(q) * up], 1)
    return Bar(START + up * along + n * (r0 + r1) / 2, np.array([wide / 2, (r1 - r0) / 2, long / 2]), m, mat, seed, skip, at=at, joined=joined)


WINDOW = 96                                   # the piece's length; the frame's: 79.5
PANE = 0.35                                   # how far the glowing pane lies before the pipe's skin


def window_end(s):
    """How far the frame's middle line lies in from the frame's end, s px round from the window's middle (half an ellipse)."""
    return 14.0 * (1 - math.sqrt(max(0.0, 1 - (s / 21.9) ** 2)))


def window(seed):
    """SR2's glass port: a long round-ended steel frame on the pipe's skin (towards +x), glowing water in it."""
    out = shell(START, START + way(0) * WINDOW, 0, None, None, seed, most=16)
    c, half = WINDOW / 2, 38                                                    # to the middle of the frame's end pieces
    side = 2 * R_OUT * T
    for k in range(-2, 3):
        cuts = [c - half, c - 14, c + 14, c + half]
        for i, (a, b) in enumerate(zip(cuts, cuts[1:])):                        # the texture's own cut-out rounds the ends
            out.append(on_pipe(22.5 * k, (a + b) / 2, R_OUT, R_OUT + PANE, 9.0, b - a, 0, 'window', seed, ['down', 'north', 'south', 'east', 'west'], at=((k + 2) * 9, a - (c - half))))
    for b in out:                                                               # the skin quite hidden by the pane
        k = b.at[0]
        if b.mat == 'body' and b.h[1] > 2 and (k <= 2 or k >= 14) and abs(b.c[1] - c) + b.h[2] < half - window_end(side * (2.5 if k in (2, 14) else 1.5)):
            b.skip = tuple({*b.skip, 'up'})
    seat = ['down']
    for end in (-1, 1):
        for k in range(-2, 3):
            a, b = side * (k - 0.5), side * (k + 0.5)                           # the frame crosses this facet from a to b
            ya, yb = window_end(a), window_end(b)
            turn, long = math.degrees(math.atan2(yb - ya, b - a)), math.hypot(b - a, yb - ya)
            h = 0.12 * (2 - abs(k))
            out.append(on_pipe(22.5 * k, c + end * (half - (ya + yb) / 2), R_OUT - 1, R_OUT + 2.4 - h, long + 2.4 * (k != 0) + 0.4, 3.5, -end * turn, 'body', seed + 30 + k, seat, at=(k + 5, 3.0), joined=('east', 'west')))
    for s in (-1, 1):
        ln = 2 * (half - 14) + 3
        for i in range(2):
            out.append(on_pipe(56.25 * s, c + (i - 0.5) * ln / 2, R_OUT - 1.4, R_OUT + 2.0, 3.5, ln / 2, 0, 'body', seed + 40 + i, seat + ([['south'], ['north']][i]), at=(3 + 5 * i, 7.0), joined=('north', 'south')))
    return out + collar(START + way(0) * 3.5, 0, seed + 20) + collar(START + way(0) * (WINDOW - 3.5), 0, seed + 21)


# the torn end, bar by bar round from +x as SR2's labyPipe01_burst from its top: how far each tongue of metal reaches, how wide its tip
TORN = [(28, 7), (27, 9), (23, 6), (17, 5), (14, 7), (29, 3), (12, 6), (13, 5), (25, 8), (31, 6), (28, 9), (17, 5), (20, 7), (18, 5), (24, 8), (27, 9)]


def burst(seed):
    """The pipe's last whole cell, then its wall torn into tongues that bend out, each a little more towards its tip."""
    out, foot = [], [19.0 + (k * 5 % 4) for k in range(16)]
    for k in range(16):
        out += shell(START, START + way(0) * foot[k], 0, None, None, seed, ks=[k], most=16)
        p = math.radians(22.5 * k)
        n, up = np.array([math.cos(p), 0.0, math.sin(p)]), np.array([0.0, 1.0, 0.0])
        ln, tip = TORN[k]
        at, y = START + n * R_OUT + up * (foot[k] - 1.5), foot[k]
        for i, (part, lean, thick, wide) in enumerate(((0.42, 6, 4.0, 9.6), (0.33, 17, 3.2, 9.8 if ln > 16 else 8.0), (0.25, 30, 2.4, float(tip)))):
            a = math.radians(lean)
            d, o = math.cos(a) * up + math.sin(a) * n, math.cos(a) * n - math.sin(a) * up
            h = ln * part + 1.5
            off = np.cross(n, up) * (0 if i < 2 else (9.6 - tip) / 2 * (1 if TORN[(k + 1) % 16][0] > TORN[k - 1][0] else -1))   # the tip leans to its longer neighbour
            out.append(Bar(at + d * h / 2 - o * (thick / 2 + STEP * ((k + i) % 2)) + off, np.array([wide / 2, thick / 2, h / 2]), np.stack([np.cross(o, d), o, d], 1), 'body', seed + 60 + 3 * k + i,
                           ['north'] if i else [], at=(k, y)))
            out[-1].row = min(i, 1) + 1                                         # tongues bend out over the edge of the pipe's own 3 x 3 cells
            at, y = at + d * (h - 1.5), y + h
    return out + collar(START + way(0) * 3.5, 0, seed + 20)


def straight():
    out = shell(START, START + way(0) * 16, 0, None, None, 500)
    for b in out:
        b.within = 1
    return out


def fittings():
    """Drawn as lying on an opening that faces up (cap, grate), or round the pipe's own first cell (seat, support).
    A cap and a seat are wider than the pipe, so their backs show round it (scripts/sr2/check_missing_faces.py)."""
    both = ('up', 'down')
    cap = plate(13, 23.5, 0, 8, 600, faces=both) + plate(5.5, 15, 8, 12, 620, 'dark') + plate(0, 6, 12, 16, 640, 'light', sides=6)
    cap += plate(0, 18, 1, 6, 650, 'deep', ('down',))                                          # what is seen from inside the pipe
    grate = plate(17, 23.5, 0, 5, 660, 'mid', both, inner=True) + plate(0, 5, 0.5, 4.5, 680, 'dark', both, sides=8)
    for k in range(4):                                       # SR2's swirl: each blade bends on its way out
        for n, (deg, r0, r1, z) in enumerate(((0, 4, 12, 0.0), (22.5, 10.5, 18.5, -4.4))):
            grate.append(spoke(90 * k + deg, r0, r1, 1 + STEP * n, 4 - STEP * n, 5, 700 + 2 * k + n, (), {f: 'dark' for f in both}, z))
    seat = straight() + plate(R_OUT, 34, 0, 5, 720, faces=both) + plate(21, 29, 5, 9, 740, 'dark')
    seat += [spoke(45 + 90 * k, 23, 32, 9, 12, 9, 760 + k, (), {'up': 'light', 'down': 'dark'}) for k in range(4)]
    band = straight() + plate(21, 24.5, 4, 12, 780, 'mid', both)
    for z in (-27, 27):
        band += [spoke(180, 8, 23.9, 4.5, 11.5, 13, 800, (), {f: 'mid' for f in both}, z), spoke(0, -8, -6, 6, 10, 4, 801, ['west'], {'east': 'light'}, z)]
    up, down = (0, 1, 0), (0, -1, 0)
    o = (0, 0, 0)
    return {'end_cap': (cells(cap), [(o, down)]), 'round_grate': (cells(grate), [(o, down)]),
            'wall_seat': (cells(seat), [(o, down), (o, up)]), 'round_support': (cells(band), [(o, down), (o, up)])}


def build():
    """name -> (cells -> bars, ports [(middle cell, way out)])."""
    kit = {}
    a = 40 * T
    bars, end = run([(a, 0), (2 * a, 22.5), (2 * a, 45), (2 * a, 67.5), (a, 90)], 11)
    assert np.allclose(end, [48, 40, 8]), end
    kit['elbow'] = cells(bars), [((0, 0, 0), (0, -1, 0)), ((2, 2, 0), (1, 0, 0))]
    for name, side, up, b, seed in (('s_long', 64, 144, 40, 41), ('s_short', 48, 112, 32, 71)):
        bars, end = run(s_bend(side, up, b), seed)
        assert np.allclose(end, [8 + side, up, 8]), end
        kit[name] = cells(bars), [((0, 0, 0), (0, -1, 0)), ((side // 16, up // 16 - 1, 0), (0, 1, 0))]
    # into a slanted pipe: the axes meet one cell up, the slanted pipe's own bars begin two half periods on
    p = START + way(0) * 16
    r = 16 / math.tan(math.radians(22.5))
    bars, end = run([(r * T, 0), (2 * r * T, 22.5), (2 * HALF - 16 + r * T, 45)], 101, False)
    assert np.allclose(end, p + way(45) * 2 * HALF), end
    tube = slant_tube(p, -6, 12)
    before, after = {b.cell() for i, b in tube if i < 2}, {b.cell() for i, b in tube if i >= 2}
    own = set(cells(bars)) | (before & after)
    kit['elbow45'] = cells(bars + [b for i, b in tube if i >= 2 and b.cell() in own]), [((0, 0, 0), (0, -1, 0))]
    # the slanted pipe: cells one (1, 1) apart are alike
    line = {}
    for c, bs in cells([b for i, b in slant_tube(p, -8, 14)]).items():
        line.setdefault((c[0] - c[1], c[2]), []).append((abs(c[0] + c[1] - 4.5), c, bs))
    first = {}
    for k, l in line.items():
        first[min(l, key=lambda v: v[0])[1]] = min(l, key=lambda v: v[0])[2]
    kit['slant'] = dict(sorted(first.items())), []
    # where the slanted pipe goes on after elbow45: its first cell of each sort
    nxt = {}
    for c, bs in cells([b for i, b in tube]).items():
        if c not in own and all(b.cell() != c for i, b in tube if i < 2):
            q = (c[0] - c[1], c[2])
            nxt[q] = min(nxt.get(q, c), c)
    kit['next'] = [nxt[c[0] - c[1], c[2]] for c in kit['slant'][0]]
    kit.update(fittings())
    kit['tee'] = cells(tee(MED, 811)), [((0, 0, 0), (0, -1, 0)), ((0, 4, 0), (0, 1, 0)), ((2, 2, 0), (1, 0, 0))]
    kit['window'] = cells(window(841)), [((0, 0, 0), (0, -1, 0)), ((0, 5, 0), (0, 1, 0))]
    kit['burst'] = cells(burst(871)), [((0, 0, 0), (0, -1, 0))]
    a = LARGE['arm'] * T
    bars, end = run([(a, 0), (2 * a, 22.5), (2 * a, 45), (2 * a, 67.5), (a, 90)], 901, size=LARGE, most=16)
    assert np.allclose(end, [64, 56, 8]), end
    kit['large_elbow'] = cells(bars), [((0, 0, 0), (0, -1, 0)), ((3, 3, 0), (1, 0, 0))]
    kit['large_tee'] = cells(tee(LARGE, 931)), [((0, 0, 0), (0, -1, 0)), ((0, 6, 0), (0, 1, 0)), ((3, 3, 0), (1, 0, 0))]
    return kit


def thin_elbow(ring):
    """The 1-wide pipe's bend, all in its one cell: from below to +x. It is solid like the straight one, so nothing inside it is
    drawn, and its cut ends keep to the skin's darker tones: no ring hides the hair between it and the next pipe."""
    a = 8 * T
    bars, end = run([(a, 0), (2 * a, 22.5), (2 * a, 45), (2 * a, 67.5), (a, 90)], 961, size=THIN)
    assert np.allclose(end, [16, 8, 8]), end
    skin = [b for b in bars if b.mat == 'body']
    for i, b in enumerate(skin):
        ends = ['north'] * (i >= 16) + ['south'] * (i < 64)                     # the stretches' ends inside the bend
        b.skip, b.joined = tuple({*b.skip, 'down', *ends}), ('north', 'south')
    for at, deg in ((START, 0), (end, 90)):                                     # the middle of each cut end
        d, k = way(deg), -1 if deg else 1
        skin.append(Bar(at + d * k * 1.2, np.array([3.7, 3.7, 1.0]), np.stack([N, np.cross(d, N), d], 1), 'body', 990 + deg, ['up', 'down', 'east', 'west', 'north' if deg else 'south'], joined=('north', 'south')))
    rings = [b for b in bars if b.mat != 'body']
    for b in rings:
        b.skip = tuple({*b.skip, 'down', 'east', 'west'})
    return skin + (rings if ring else [])


def turns():
    """The 24 quarter turns as (x, y, z, matrix): turned -x about X, then -y about Y, then -z about Z."""
    def q(ax, deg):
        c, s = {0: (1, 0), 90: (0, 1), 180: (-1, 0), 270: (0, -1)}[deg % 360]
        return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[ax])
    out, seen = [], set()
    for z, y, x in itertools.product((0, 90, 180, 270), repeat=3):
        m = q('z', -z) @ q('y', -y) @ q('x', -x)
        if m.tobytes() not in seen:
            seen.add(m.tobytes())
            out.append((x, y, z, m))
    assert len(out) == 24
    return out


def bounds(all_bars, cell):
    """The part of a cell the piece fills, as a box in whole px, from points all through its bars."""
    lo, hi = np.full(3, 16.0), np.zeros(3)
    o = 16.0 * np.array(cell)
    g = np.stack(np.meshgrid(*[np.linspace(-1, 1, 9)] * 3), -1).reshape(-1, 3)
    for b in all_bars:
        q = b.c - o + (g * b.h) @ b.m.T
        q = q[((q >= -0.01) & (q <= 16.01)).all(1)]
        if len(q):
            lo, hi = np.minimum(lo, q.min(0)), np.maximum(hi, q.max(0))
    lo, hi = np.floor(np.clip(lo, 0, 16) + 0.3).astype(int), np.ceil(np.clip(hi, 0, 16) - 0.3).astype(int)
    hi = np.maximum(hi, lo + 1)
    return [int(v) for v in np.concatenate([lo, hi])]


def texture_map(bars):
    used = {b.face(f)[0] for b in bars for f in ('north', 'east', 'south', 'west', 'up', 'down') if f not in b.skip}
    return {'particle': TEX + 'body', **{t: TEX + {'pipe': 'body', 'edge': 'edge', 'window': 'window'}.get(t, 'brass_' + t) for t in sorted(used)}}


def dumps(d, wide=False):
    return json.dumps(d, ensure_ascii=False, indent=None if wide else 1, separators=(',', ':') if wide else None) + '\n'


def item(bars):
    """The whole piece shrunk into one cell."""
    pts = np.concatenate([[b.c + b.m @ (b.h * np.array(s)) for s in itertools.product((-1, 1), repeat=3)] for b in bars])
    lo, hi = pts.min(0), pts.max(0)
    k = 15.0 / max(hi - lo)
    out = [b.element(None, k, 8 - (lo + hi) / 2 * k) for b in bars]
    cut = {'render_type': 'minecraft:cutout'} if any(b.mat == 'window' for b in bars) else {}
    return {'parent': 'minecraft:block/block', **cut, 'ambientocclusion': False, 'textures': texture_map(bars), 'elements': out}


JAVA = """package com.pryuan.mcslime.block;

/** Where each cell of the labyrinth's pipe fittings lies. Written by scripts/sr2/labyrinth_pipe_kit.py: do not edit by hand. */
final class LabyrinthPipeKitData {
    private LabyrinthPipeKitData() {}

    /**
     * @param cells the cells, x y z each, in the order of the block's {@code part}
     * @param boxes what each cell is filled with, x0 y0 z0 x1 y1 z1 in px
     * @param ports the openings: the middle cell at the opening, then the way out of it
     * @param inward the faces of each cell that look into the hollow, a bit each in the order of Direction
     */
    record Shape(int[] cells, int[] boxes, int[] ports, int[] inward) {
        int parts() { return cells.length / 3; }
    }
%s
    /** The 24 quarter turns in the order of the block's {@code turn}, nine numbers each: the rows of the matrix. */
    static final int[] TURNS = {%s};

    /** After {@code ELBOW45}: the first cell of the slanted pipe for each of its parts. */
    static final int[] SLANT_NEXT = {%s};
}
"""


NAMES = ('down', 'up', 'north', 'south', 'west', 'east')


def thin_ends():
    """The 12 ways the thin bend lies: for each the first quarter turn that opens it to those two sides, and their names."""
    out = {}
    for t in turns():
        ways = sorted(FACES.index(tuple(int(v) for v in t[3] @ np.array(d))) for d in ((0, -1, 0), (1, 0, 0)))
        out.setdefault('_'.join(NAMES[i] for i in ways), t)
    assert len(out) == 12
    return [(t, ends) for ends, t in sorted(out.items())]


FACES = ((0, -1, 0), (0, 1, 0), (0, 0, -1), (0, 0, 1), (-1, 0, 0), (1, 0, 0))   # Direction: down up north south west east


def inward(name, cs, ports, nxt):
    """Which faces of each cell look into the pipe. The piece stands with pipe on every opening, those runs closed at their far ends;
    what a walk from outside cannot get to is the hollow."""
    step = lambda a, b, k=1: tuple(int(p + k * q) for p, q in zip(a, b))
    wall = set(cs)
    r = 2 if name.startswith('large') else 1
    for mid, way_out in ports:
        for k in range(1, r + 4):                                               # the pipe's ring; the last one is a whole plate
            m = step(mid, way_out, k)
            flat = (d for d in itertools.product(range(-r, r + 1), repeat=3) if not any(a and b for a, b in zip(d, way_out)))
            wall |= {step(m, d) for d in flat if k == r + 3 or max(map(abs, d)) == r}
    if name == 'burst':                                                         # its mouth is open: a plate across it
        wall |= {(x, 3, z) for x in (-1, 0, 1) for z in (-1, 0, 1)}
    slanted = {'slant': (cs, range(-6, 7)), 'elbow45': (nxt, range(6))}.get(name)
    if slanted:
        wall |= {step(c, (1, 1, 0), k) for c in slanted[0] for k in slanted[1]}
        ends = [(7, 7), (7, 8), (7, 9), (8, 7), (8, 8), (8, 9)] + ([(-3, -2), (-3, -3), (-4, -3), (-2, -3), (-3, -4)] if name == 'slant' else [])
        wall |= {(x, y, 0) for x, y in ends}
    lo, hi = [min(c[i] for c in wall) - 1 for i in range(3)], [max(c[i] for c in wall) + 1 for i in range(3)]
    seen, todo = {tuple(lo)}, [tuple(lo)]
    while todo:
        c = todo.pop()
        for d in FACES:
            q = step(c, d)
            if q not in wall and q not in seen and all(lo[i] <= q[i] <= hi[i] for i in range(3)):
                seen.add(q)
                todo.append(q)
    out = [sum(1 << i for i, d in enumerate(FACES) if step(c, d) not in wall and step(c, d) not in seen) for c in cs]
    assert any(out), name + ': its hollow is open'
    return out


def item_kit():
    """The pieces for the item models: shrunk about ten times, so their open ends are stepped ten times as far."""
    global OPEN_STEP, STEP
    OPEN_STEP, STEP = 0.5, 0.15
    kit = build()
    OPEN_STEP = STEP = 0.05
    return kit


def files():
    kit, small = build(), item_kit()
    nxt = kit.pop('next')
    out, java = {}, ''
    nums = lambda l: ', '.join(str(int(v)) for v in l)
    for name, (cs, ports) in kit.items():
        assert all((x, y, -z) in cs for x, y, z in cs), name                    # mirrored by hand and by structures
        block = 'labyrinth_pipe_' + (name if name.startswith('large') else 'med_' + name)
        bars = [b for l in cs.values() for b in l]
        solid = bars if name != 'slant' else [b for i, b in slant_tube(START + way(0) * 16, -8, 14)]
        for n, l in enumerate(cs.items()):
            cut = {'render_type': 'minecraft:cutout'} if any(b.mat == 'window' for b in l[1]) else {}
            out[f'models/block/labyrinth_pipe_kit/{name}_{n}.json'] = dumps({**cut, 'ambientocclusion': False, 'textures': texture_map(l[1]), 'elements': [b.element(l[0]) for b in l[1]]})
        var = {}
        for t, (x, y, z, m) in enumerate(turns()):
            for n in range(len(cs)):
                v = {'model': f'mcslime:block/labyrinth_pipe_kit/{name}_{n}'}
                v.update({k: d for k, d in (('x', x), ('y', y), ('z', z)) if d})
                var[f'part={n},turn={t}'] = v
        out[f'blockstates/{block}.json'] = dumps({'variants': var})
        out[f'items/{block}.json'] = dumps({'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{block}'}})
        out[f'models/item/{block}.json'] = dumps(item([b for l in small[name][0].values() for b in l]))
        java += f"\n    static final Shape {name.upper()} = new Shape(\n            new int[] {{{nums(v for c in cs for v in c)}}},\n" \
                f"            new int[] {{{nums(v for c in cs for v in bounds(solid, c))}}},\n" \
                f"            new int[] {{{nums(v for c, d in ports for v in c + d)}}},\n" \
                f"            new int[] {{{nums(inward(name, list(cs), ports, nxt))}}});\n"
    var = {}
    for ring in (False, True):
        bars, model = thin_elbow(ring), 'labyrinth_pipe_kit/thin_elbow' + '_ring' * ring
        out[f'models/block/{model}.json'] = dumps({'ambientocclusion': False, 'textures': texture_map(bars), 'elements': [b.element((0, 0, 0)) for b in bars]})
        for (x, y, z, m), ends in thin_ends():
            v = {'model': 'mcslime:block/' + model}
            v.update({k: d for k, d in (('x', x), ('y', y), ('z', z)) if d})
            var[f'ends={ends},ring={str(ring).lower()}'] = v
    out['blockstates/labyrinth_pipe_thin_elbow.json'] = dumps({'variants': var})
    out['items/labyrinth_pipe_thin_elbow.json'] = dumps({'model': {'type': 'minecraft:model', 'model': 'mcslime:item/labyrinth_pipe_thin_elbow'}})
    out['models/item/labyrinth_pipe_thin_elbow.json'] = dumps(item(thin_elbow(True)))
    res = {os.path.join(RES, *k.split('/')): v for k, v in out.items()}
    res[os.path.join(ROOT, 'src', 'main', 'java', 'com', 'pryuan', 'mcslime', 'block', 'LabyrinthPipeKitData.java')] = JAVA % (java, nums(v for r in turns() for v in r[3].reshape(-1)), nums(v for c in nxt for v in c))
    return res


def write(out):
    bad = 0
    for p, s in out.items():
        b = s.replace('\n', '\r\n').encode('utf-8')
        same = os.path.exists(p) and open(p, 'rb').read() == b
        if '--check' in sys.argv:
            bad += not same
        elif not same:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, 'wb') as f:
                f.write(b)
    print(len(out), 'files', f'{bad} differ' if '--check' in sys.argv else 'written')
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(write(files()))
