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

    def __init__(self, c, h, m, mat, seed, skip=(), flat=None, within=None):
        self.c, self.h, self.m, self.mat, self.seed, self.skip = c, h, m, mat, seed, tuple(skip)
        self.flat, self.within = flat or {}, within          # face -> one-colour texture; keep to cells -n..n across

    def cell(self):
        c = [int(math.floor(v / 16 + 1e-6)) for v in self.c]
        if self.within is not None:
            c = [max(-1, min(1, c[0])), 0, max(-1, min(1, c[2]))]
        return tuple(c)

    def element(self, cell):
        o = self.c - 16.0 * np.array(cell)
        box = rp.Box(o - self.h, o + self.h, self.mat, skip=self.skip)
        e = rp.box_to_element(box, 0, 0, 0, self.seed)
        x, y, z = (round(v, 3) + 0.0 for v in euler(self.m))
        if x or y or z:
            e['rotation'] = {'origin': [rp.r4(v) for v in o], 'x': x, 'y': y, 'z': z}
        for f, tone in self.flat.items():
            if f in e['faces']:
                e['faces'][f] = {'uv': [7, 7, 8, 8], 'texture': '#' + tone}
        return e


def shell(a, b, deg, turn0, turn1, seed, r_in=R_IN, r_out=R_OUT, wide=9.0, mat='body', shrink=0.0):
    """The 16 bars of a straight stretch from a to b running at deg; turn0/1 = half the turn at each end, None = an open end."""
    d = way(deg)
    u = np.array([d[1], -d[0], 0.0])           # sideways in the bend's plane, towards the inside of a turn to +x
    ln = float(np.linalg.norm(b - a))
    out = []
    for k in range(16):
        p = math.radians(22.5 * k)
        n = math.cos(p) * u + math.sin(p) * N
        t = np.cross(n, d)
        def past(turn):                         # how far the bar runs on past an end: to the mitre, its far edge covered
            if turn is None:
                return -0.05 * (k % 2)
            q, s = math.tan(math.radians(turn)), math.cos(p)
            return max(-q * s * r_out, -q * s * r_in) + abs(q) * 0.5 * wide * abs(math.sin(p)) + 0.5 * (q != 0)
        e0, e1 = past(turn0), past(turn1)
        lo, hi = -e0, ln + e1
        parts = max(1, math.ceil((hi - lo) / 24))
        cuts = [lo + (hi - lo) * i / parts for i in range(parts + 1)]
        for i, (s0, s1) in enumerate(zip(cuts, cuts[1:])):
            skip = ['east', 'west'] * (mat == 'body') + [f for f, keep in (('north', i == 0 and turn0 is None), ('south', i == parts - 1 and turn1 is None)) if not keep]
            r = (r_in + r_out) / 2 - shrink
            out.append(Bar(a + d * (s0 + s1) / 2 + n * r, np.array([wide / 2, (r_out - r_in) / 2, (s1 - s0) / 2]),
                           np.stack([t, n, d], 1), mat, seed * 97 + k * 5 + i, skip))
    return out


def collar(at, deg, seed):
    d = way(deg)
    return shell(at - d * 2.5, at + d * 2.5, deg, None, None, seed, RING_IN, RING_OUT, 10.0, 'brass')


def run(steps, seed, end=None):
    """A bend: steps = [(length, degrees)...] from the bottom opening."""
    out, p = [], START.copy()
    for i, (ln, deg) in enumerate(steps):
        q = p + way(deg) * ln
        half = lambda j: None if not 0 <= j < len(steps) else (steps[j][1] - deg) / 2
        t0, t1 = half(i - 1), half(i + 1)
        out += shell(p, q, deg, None if t0 is None else -t0, t1, seed + i, shrink=0.25 * (i % 2))
        p = q
    out += collar(START + way(0) * 3.5, 0, seed + 20)
    if end is not False:
        out += collar(p - way(steps[-1][1]) * 3.5, steps[-1][1], seed + 21)
    return out, p


def s_bend(side, up, b):
    c = (side - 2 * b * math.sin(math.radians(22.5))) / math.sin(math.radians(45))
    a = (up - 2 * b * math.cos(math.radians(22.5)) - c * math.cos(math.radians(45))) / 2
    assert a > 7 and c > 7, (a, c)
    return [(a, 0), (b, 22.5), (c, 45), (b, 22.5), (a, 0)]


def cells(bars):
    out = {}
    for b in bars:
        out.setdefault(b.cell(), []).append(b)
    return dict(sorted(out.items()))


def slant_tube(p, lo, hi):
    """The endless slanted pipe through p (where the axes meet), its half periods lo..hi-1 counted from p."""
    out = []
    for i in range(lo, hi):
        a = p + way(45) * HALF * i
        out += [(i, b) for b in shell(a, a + way(45) * HALF, 45, 0.0, 0.0, 300 + i % 2)]
    return out


def spoke(deg, r0, r1, y0, y1, wide, seed, skip=(), flat=None, z=0.0):
    """A box lying across the pipe (which runs up): from r0 to r1 out along deg, z to its side."""
    m = np.stack([way_flat(deg), np.array([0.0, 1.0, 0.0]), np.cross(way_flat(deg), [0.0, 1.0, 0.0])], 1)
    c = np.array([8.0, 0.0, 8.0]) + m @ np.array([(r0 + r1) / 2, (y0 + y1) / 2, z])
    return Bar(c, np.array([(r1 - r0) / 2, (y1 - y0) / 2, wide / 2]), m, 'brass', seed, skip, flat, 1)


def way_flat(deg):
    return np.array([math.cos(math.radians(deg)), 0.0, math.sin(math.radians(deg))])


def plate(r0, r1, y0, y1, seed, tone='mid', under=False, sides=16):
    """A round plate or ring lying across the pipe: 16 bars whose outer ends are the 16-gon's sides."""
    skip = ['north', 'south'] + ['west'] * (r0 == 0) + ['down'] * (not under)
    wide = 2 * r1 * math.tan(math.pi / sides)
    return [spoke(360 / sides * k, r0, r1, y0, y1, wide, seed + k, skip, {'up': tone, 'down': tone}) for k in range(sides)]


def straight():
    out = shell(START, START + way(0) * 16, 0, None, None, 500)
    for b in out:
        b.within = 1
    return out


def fittings():
    """Drawn as lying on an opening that faces up (cap, grate), or round the pipe's own first cell (seat, support)."""
    cap = plate(0, 23.5, 0, 8, 600) + plate(0, 15, 8, 12, 620, 'dark') + plate(0, 6, 12, 16, 640, 'light', sides=6)
    grate = plate(17, 23.5, 0, 5, 660, under=True) + plate(0, 5, 0.5, 4.5, 680, 'dark', under=True)
    for k in range(4):                                       # SR2's swirl: each blade bends on its way out
        for deg, r0, r1, z in ((0, 4, 12, 0.0), (22.5, 10.5, 18.5, -4.4)):
            grate.append(spoke(90 * k + deg, r0, r1, 1, 4, 5, 700 + k, ['north', 'south'][2:], {'up': 'dark', 'down': 'dark', 'north': 'deep', 'south': 'deep'}, z))
    seat = straight() + plate(21, 34, 0, 5, 720) + plate(21, 29, 5, 9, 740, 'dark')
    seat += [spoke(45 + 90 * k, 23, 32, 9, 12, 9, 760 + k, ['down'], {'up': 'light'}) for k in range(4)]
    band = straight() + plate(21, 24.5, 4, 12, 780, under=True)
    for z in (-27, 27):
        band += [spoke(180, 8, 23.9, 4.5, 11.5, 13, 800, (), {'up': 'mid', 'down': 'mid'}, z), spoke(0, -8, -6, 6, 10, 4, 801, ['west'], {'east': 'light'}, z)]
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
    return kit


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
    tones = sorted({t for b in bars for t in b.flat.values()})
    return {'particle': rp.TEX_REF, 'pipe': rp.TEX_REF, **{t: f'mcslime:block/labyrinth_brass_flat_{t}' for t in tones}}


def dumps(d, wide=False):
    return json.dumps(d, ensure_ascii=False, indent=None if wide else 1, separators=(',', ':') if wide else None) + '\n'


def item(bars):
    """The whole piece shrunk into one cell."""
    pts = np.concatenate([[b.c + b.m @ (b.h * np.array(s)) for s in itertools.product((-1, 1), repeat=3)] for b in bars])
    lo, hi = pts.min(0), pts.max(0)
    k = 15.0 / max(hi - lo)
    out = []
    for b in bars:
        o = (b.c - (lo + hi) / 2) * k + 8
        box = rp.Box(o - b.h * k, o + b.h * k, b.mat, skip=b.skip)
        e = rp.box_to_element(box, 0, 0, 0, b.seed)
        x, y, z = (round(v, 3) + 0.0 for v in euler(b.m))
        if x or y or z:
            e['rotation'] = {'origin': [rp.r4(v) for v in o], 'x': x, 'y': y, 'z': z}
        for f, tone in b.flat.items():
            if f in e['faces']:
                e['faces'][f] = {'uv': [7, 7, 8, 8], 'texture': '#' + tone}
        out.append(e)
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': texture_map(bars), 'elements': out}


JAVA = """package com.pryuan.mcslime.block;

/** Where each cell of the labyrinth's pipe fittings lies. Written by scripts/sr2/labyrinth_pipe_kit.py: do not edit by hand. */
final class LabyrinthPipeKitData {
    private LabyrinthPipeKitData() {}

    /**
     * @param cells the cells, x y z each, in the order of the block's {@code part}
     * @param boxes what each cell is filled with, x0 y0 z0 x1 y1 z1 in px
     * @param ports the openings: the middle cell at the opening, then the way out of it
     */
    record Shape(int[] cells, int[] boxes, int[] ports) {
        int parts() { return cells.length / 3; }
    }
%s
    /** The 24 quarter turns in the order of the block's {@code turn}, nine numbers each: the rows of the matrix. */
    static final int[] TURNS = {%s};

    /** After {@code ELBOW45}: the first cell of the slanted pipe for each of its parts. */
    static final int[] SLANT_NEXT = {%s};
}
"""


def files():
    kit = build()
    nxt = kit.pop('next')
    out, java = {}, ''
    nums = lambda l: ', '.join(str(int(v)) for v in l)
    for name, (cs, ports) in kit.items():
        block = 'labyrinth_pipe_med_' + name
        bars = [b for l in cs.values() for b in l]
        solid = bars if name != 'slant' else [b for i, b in slant_tube(START + way(0) * 16, -8, 14)]
        for n, l in enumerate(cs.items()):
            out[f'models/block/labyrinth_pipe_kit/{name}_{n}.json'] = dumps({'ambientocclusion': False, 'textures': texture_map(l[1]), 'elements': [b.element(l[0]) for b in l[1]]})
        var = {}
        for t, (x, y, z, m) in enumerate(turns()):
            for n in range(len(cs)):
                v = {'model': f'mcslime:block/labyrinth_pipe_kit/{name}_{n}'}
                v.update({k: d for k, d in (('x', x), ('y', y), ('z', z)) if d})
                var[f'part={n},turn={t}'] = v
        out[f'blockstates/{block}.json'] = dumps({'variants': var})
        out[f'items/{block}.json'] = dumps({'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{block}'}})
        out[f'models/item/{block}.json'] = dumps(item(bars))
        java += f"\n    static final Shape {name.upper()} = new Shape(\n            new int[] {{{nums(v for c in cs for v in c)}}},\n" \
                f"            new int[] {{{nums(v for c in cs for v in bounds(solid, c))}}},\n" \
                f"            new int[] {{{nums(v for c, d in ports for v in c + d)}}});\n"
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
