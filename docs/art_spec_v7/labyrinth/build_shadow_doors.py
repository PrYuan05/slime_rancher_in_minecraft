"""The labyrinth's big shadow doors, 5 x 6 blocks, out of real bars and stones instead of one flat picture: the gem door (sheet 59, which the
user approved on 2026-12-24). The temple's, the vault's and the Sky zone's are still flat: paint_shadow_door_*.py.

  python -X utf8 docs/art_spec_v7/labyrinth/build_shadow_doors.py [--check] [--to <assets/mcslime>]

Step 0:
  what      a grille under a round stone arch: a carved U of pale stone between two brass beads with three set stones, in it a slanted
            brass lattice with amethyst studs, a stone kick panel under it, and in the middle a round brass frame in a stone collar
            with a faceted amethyst. One feeds it shadow plorts; when it has had enough lattice and panel are gone, the round frame
            hangs small in the crown, its stone lighter
  made of   lilac grey stone, matt; cast brass, worn light along its edges; amethyst, cut
  like      an Art Nouveau garden gate in a church's stone arch; a jeweller's setting
  vanilla   copper_grate (brass strips, clear gaps), amethyst_block (the facets' values), polished_andesite (soft stone)
  frames    SR2 video ALl5YeG1MZw 34:33: the gem tower's door, an arch with three set stones and a square stone in a round disc.
            SR2 has no lattice there: ours is the one the user picked on 2026-12-19 (the gem door's A)
  shape     the flat picture's own measures (paint_shadow_door_styles.paint_v3), px: arch 40 round a point 56 over the floor, stone 11
            wide with beads of 2 on either side, stones 34.5 out, round frame 19 round a point 46 over the floor, collar 4.5, lattice
            strips 2 wide every 14, panel 14 high

It looks the same from both sides, for the block knows only the axis it stands along: every north face shows the texels of the south
face that lies there when the door is turned half round.
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit  # noqa: E402
from sky_kit import STEP, T16, T8, El, Thing, arc, box, fine, flicker, hexes, rot, save  # noqa: E402

NAME = 'shadow_sundial_door_gem'
MID, R = 56, 40                                                # the arch's middle over the floor, its radius
LEG = 29                                                       # from the middle to the U's inner side
SHUT, OPEN = (46, 19), (72, 13)                                # the round frame: its middle's height, its radius
COLLAR = 4.5
KICK = 14
PITCH = 14                                                     # between two strips of the lattice, along x
WALL, STONES, BEADS, SETS = 8, 9, 10, 11                       # half the depth of the wall, the U's stone, its beads, the set stones' rings
SET, SIDE = 34.5, 35                                           # how far out the set stones sit: the crown's, the two at the sides
CORNERS = (1, 5)                                               # cells the walls keep: nothing may be drawn by them

dim = lambda f, ramp: [tuple(f * v for v in c) for c in ramp]
BRASS = dim(0.88, hexes('#401813', '#5e2d20', '#804930', '#a36c41', '#c7945a', '#e6c081', '#f7e6b2'))   # the gold rings' own; all as bright as the game shows a wall's face
STONE = dim(0.85, hexes('#574a5b', '#6d5e70', '#86798a', '#9b91a1', '#afa5b5', '#c3bbc9', '#d8d1dc'))
AMETHYST = dim(0.9, hexes('#27174c', '#42246b', '#6a3b94', '#995bbd', '#d08ee6', '#f0c3fa'))
OPAL = dim(0.94, hexes('#c4627f', '#eb88a1', '#f3b3b0', '#f5d2bd', '#a4deeb', '#7fbfdc', '#fbeef0'))
OPAL_ = ('0111230', '1161234', '1611234', '1112345', '1123445', '0234455', '0344550')
TEAL = dim(0.94, hexes('#2c5f5e', '#42857f', '#5aa199', '#71bdb3', '#c4ece0'))
TEAL_ = ('0122210', '1333221', '2343221', '2332211', '2222110', '1221110', '0111000')


def hoop(r0, r1, half, tag, faces, mat='copper'):
    """An arch: bars, cut where they meet, on two legs."""
    e = arc(MID, r0, r1, 8 - half, 8 + half, [22.5 * i for i in range(-3, 4)], mat, faces, tag=tag)
    for b in e:
        b.h[0], b.true = r1 * T16, True
    for s, out, back in ((-1, 'west', 'east'), (1, 'east', 'west')):
        x = sorted((8 + s * r0, 8 + s * r1))
        e.append(box(*x, 0, MID + r1 * T16, 8 - half, 8 + half, mat, 'south north' + f' {back}' * ('down' in faces) + f' {out}' * ('up' in faces), tag=tag))
        e[-1].true = True
    return e


def ring(y, r0, r1, half, tag, faces, mat='copper', x=8.0, step=22.5):
    e = arc(y, r0, r1, 8 - half, 8 + half, [step * i for i in range(round(360 / step))], mat, faces, tag=tag, x=x, step=step)
    for b in e:
        b.h[0], b.true = r1 * math.tan(math.radians(step / 2)), True
    return e


def cut_stone(y, size, table, tag, tilt=25, z0=3):
    """A square stone, size px a side, standing on a corner: a setting of four bars 1 px wide round four sides tilted by tilt degrees, which
    rise from the disc's front, z0 before the door's middle, to a square table. Every side's texels run (to 2.8 degrees) along the door's
    own, so the edges between two sides are straight; the steps of their outer and inner ends lie under the setting and the table."""
    t, k = math.radians(tilt), math.sqrt(2) / math.cos(math.radians(tilt))       # k: texels from the middle to a corner's diagonal, a px outwards
    foot = 8 + z0 + 0.2                                        # the sides' height at the setting's inner edge
    top = foot + (size / 2 - 1) * math.tan(t)                  # where the four planes would meet
    far, near = math.floor(size / 2 * k - 1), math.floor(table / 2 * k)          # the outermost and innermost texels' diagonals
    assert far >= (size / 2 - 1) * k and near >= 1, (far, near)
    n, out = far, []
    for sx, sy in ((-1, 1), (1, 1), (1, -1), (-1, -1)):
        v = np.array([sx, sy, 0]) / math.sqrt(2)
        a = np.cross((0, 0, 1), v)                             # tilts the front towards v
        K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
        m = np.eye(3) + math.sin(t) * K + (1 - math.cos(t)) * K @ K
        e = El(np.array([8, y, top]) + m @ np.array([sx * n / 2, sy * n / 2, -0.5]), (n, n, 1), m, 'crystal', 'south', tag=tag)
        i, j = np.meshgrid(np.arange(n) + 0.5, np.arange(n) + 0.5)
        e.ox, e.oy = i if sx > 0 else n - i, n - j if sy > 0 else j              # px from the stone's middle
        e.far = e.ox + e.oy
        e.hole = (e.far > far + 0.1) | (e.far < near - 0.1)
        out.append(e)
    high = foot + (size / 2 - 1 - (near - 1) / k) * math.tan(t) + 0.1
    out.append(El((8, y, high - 0.5), (table, table, 1), rot(z=45), 'crystal', 'south east west up down', tag=tag + '_table'))
    for i in range(4):                                         # each bar runs from one corner to the next bar
        m = rot(z=45 + 90 * i)
        out.append(El(np.array([8, y, 8 + z0]) + m @ np.array([-0.5, size / 2 - 0.5, 0]), (size - 1, 1, 2), m, 'crystal', 'south up down west', tag=tag + '_edge'))
    return out


_holes = sky_kit.holes_of
sky_kit.holes_of = lambda e, pw, ph: e.hole if getattr(e, 'hole', None) is not None else _holes(e, pw, ph)


def frame(at, tag):
    """The round frame: a brass ring in a stone collar, in it a stone disc with the amethyst."""
    y, r = at
    e = ring(y, r - 0.5, r + COLLAR, 4, 'collar' + tag, 'south north up', 'stone')
    e += ring(y, r - 4, r, 6, 'ring' + tag, 'south north up down')
    half = math.ceil(r - 3)
    e.append(box(8 - half, 8 + half, y - half, y + half, 5, 11, 'stone', 'south north', tag='disc' + tag))
    e += cut_stone(y, *((17, 6) if tag == '' else (9, 3)), 'gem' + tag)
    return e


def socket(a, tag, r):
    x, y = 8 + r * math.sin(math.radians(a)), MID + r * math.cos(math.radians(a))
    e = ring(y, 3, 5, SETS, 'socket', 'south north up', x=x, step=45)
    e.append(box(x - 3.5, x + 3.5, y - 3.5, y + 3.5, 8.5 - SETS, 7.5 + SETS, 'stone', 'south north', tag=tag))
    return e


def strips():
    """The lattice: (its two ends round the middle, slope) of every strip, from where either of its edges leaves the arch, the rail or the
    round frame's collar to where it meets the next, so no cut end shows."""
    (cy, r), out = SHUT, []
    t = np.arange(-60, 60, 0.02)                               # along y = x + c
    apart = lambda x, y, n: np.max([x * math.sin(math.pi * i / n) + y * math.cos(math.pi * i / n) for i in range(2 * n)], axis=0)      # a polygon's distance
    for c in range(-6, 7):
        c = cy + c * PITCH
        shows = np.zeros(len(t), bool)
        for o in (-1, -0.5, 0, 0.5, 1):
            x, y = t - o / math.sqrt(2), t + c + o / math.sqrt(2)
            shows |= (np.abs(x) < LEG) & (y > KICK) & ((y < MID) | (apart(x, y - MID, 8) < LEG)) & (apart(x, y - cy, 8) > r + COLLAR)
        runs = np.split(t[shows], np.nonzero(np.diff(t[shows]) > 0.1)[0] + 1) if shows.any() else []
        out += [(q[0] - 0.15, q[-1] + 0.15, c) for q in runs if (q[-1] - q[0]) * math.sqrt(2) > 3]
    return out


def lattice():
    e = []
    for x0, x1, c in strips():
        ln = math.ceil((x1 - x0) * math.sqrt(2) - 0.3)
        x = (x0 + x1) / 2
        for s in (1, -1):                                      # / behind, \ before it, seen from the south
            e.append(El((8 + s * x, x + c, 8 - 0.5 * s), (2, ln, 3), rot(z=-45 * s), 'copper', 'south north east west', tag='strip' if s > 0 else 'strip_'))
    (cy, r) = SHUT
    for i in range(-3, 4):
        for j in range(-5, 7):
            x, y = PITCH / 2 * i, cy + PITCH / 2 * j
            if (i + j) % 2 == 0 and y > KICK + 2 and (y < MID or math.hypot(x, y - MID) < LEG - 2) and math.hypot(x, y - cy) > r + COLLAR + 2:
                e.append(box(8 + x - 1.5, 8 + x + 1.5, y - 1.5, y + 1.5, 5, 11, 'crystal', tag='stud'))
    return e


def panel():
    e = []
    for s in (-1, 1):
        x = sorted((8, 8 + s * LEG))
        e.append(box(*x, 0, KICK - 2, 5, 11, 'stone', 'south north', tag='kick'))
        e.append(box(*x, KICK - 2, KICK, 4, 12, 'copper', 'south north up', tag='rail'))
    return e


def bricks():
    """The wall's own bricks between the arch and the opening's right angles, level with the wall."""
    e = []
    for s in (-1, 1):
        for x0, x1, y0, y1 in ((8, 24, 32, 40), (32, 40, 8, 24)):
            b = box(*sorted((8 + s * x0, 8 + s * x1)), MID + y0, MID + y1, 8 - WALL, 8 + WALL, 'wall', 'south north', tag='brick')
            b.tile = 'labyrinth_pale_brick'
            e.append(b)
    return e


def gem():
    e = hoop(31, 38, STONES, 'rim', 'south north', mat='stone')
    e += hoop(38, R, BEADS, 'bead', 'south north up down') + hoop(LEG, 31, BEADS, 'inner', 'south north up down')
    e += socket(0, 'opal', SET) + socket(-56.25, 'teal', SIDE) + socket(56.25, 'teal', SIDE) + bricks()
    return e + frame(SHUT, '') + frame(OPEN, '_o') + lattice() + panel()


ONLY_SHUT = ('collar', 'ring', 'disc', 'gem', 'gem_table', 'gem_edge', 'strip', 'strip_', 'stud', 'kick', 'rail')
ONLY_OPEN = ('collar_o', 'ring_o', 'disc_o', 'gem_o', 'gem_o_table', 'gem_o_edge')


# ------------------------------------------------------------------------------------------------ paint

def light(x, y):
    """1 towards the upper left, -1 towards the lower right."""
    return (y - x) / (math.sqrt(2) * (np.hypot(x, y) + 1e-6))


class Door(Thing):
    def paint(self):
        cv, P, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask
        pad = self.els + [None]
        get = lambda f, none: np.array([none if e is None else f(e) for e in pad])[cv.owner]
        tags = np.array([e.tag for e in self.els] + [''], object)[cv.owner].astype(str)
        C, M = get(lambda e: e.c, np.zeros(3)), get(lambda e: e.m, np.eye(3))
        H = get(lambda e: e.h, np.ones(3))
        L = np.einsum('...i,...ij->...j', P - C, M)            # from the element's middle, along its own axes
        row, col, fh, fw = cv.face_rc()
        front = np.abs(N[..., 2]) > 0.9
        x, y, z = P[..., 0] - 8, P[..., 1], np.abs(P[..., 2] - 8)
        turned = np.abs(M[..., 0, 1]) > 1e-6
        is_ = lambda *t: np.isin(tags, t)
        self.cut = np.zeros(m.shape, bool)
        for r in self.rects:
            h = sky_kit.holes_of(self.els[r.cube.idx], r.pw, r.ph)
            if h is not None:
                self.cut[r.py:r.py + r.ph, r.px:r.px + r.pw] = h
        soft = lambda cell, share, k=0: self.soft_(P + 7.3 * k, cell, share)
        leg = is_('rim', 'inner', 'bead') & (C[..., 1] < MID) & ~turned
        # how far out on the arch, and which way its bar looks
        out = np.where(leg, np.abs(x), L[..., 1] + np.hypot(C[..., 0] - 8, C[..., 1] - MID))
        lit = np.where(leg, np.where(x < 0, 0.6, -0.6), light(C[..., 0] - 8, C[..., 1] - MID))
        depth = np.where(z > H[..., 2] - 1, 1.0, 0.0)          # the outermost px of a side: a worn edge

        def put(ramp, where, level):
            cv.paint_ramp(fine(ramp), m & where, 0, np.round(2 * np.broadcast_to(level, m.shape) + 1e-6).astype(int))

        # the carved stone
        s = 4.0 + 0.75 * np.round(1.3 * lit) + 0.5 * soft((3, 5), 0.16)
        s = s + np.select([(out > 34) & (out < 35), (out > 33) & (out < 34), out > 37, out < 32], [-2.8, 0.6, -0.8, -0.6], 0)
        put(STONE, is_('rim'), s)
        # the beads
        put(BRASS, is_('bead') & front, np.where(out > R - 1, 3.6 + 1.1 * lit, 2.0) + 0.4 * soft((4, 4), 0.2))
        put(BRASS, is_('inner') & front, np.where(out > 30, 4.7 + 0.8 * lit, 2.6 + 0.4 * lit) + 0.4 * soft((4, 4), 0.18))
        put(BRASS, is_('bead') & ~front, 3.0 + 1.0 * depth + 0.5 * soft((4, 3), 0.2))
        w = is_('inner') & ~front
        put(BRASS, w, np.select([z > BEADS - 1, z > BEADS - 2], [4.2, 2.8], 1.6) + 0.4 * soft((4, 3), 0.2))
        put(STONE, w & (z < BEADS - 3), np.select([z > BEADS - 4, z < 3, z < 4], [1.9, 0.5, 3.6], 2.9) + 0.5 * soft((4, 3), 0.22) * (z > 3))
        # the round frame, shut and open
        for tag, (cy, r) in (('', SHUT), ('_o', OPEN)):
            glow = 0.6 if tag else 0.0
            rr = L[..., 1] + np.hypot(C[..., 0] - 8, C[..., 1] - cy)
            l = light(C[..., 0] - 8, C[..., 1] - cy)
            w = is_('collar' + tag)
            put(STONE, w & front, 4.0 + 0.9 * np.round(1.3 * l) + 0.5 * soft((4, 3), 0.22) - np.select([rr < r + 0.5, rr > r + COLLAR - 1], [1.6, 1.3], 0))
            put(STONE, w & ~front, 2.6 + 0.9 * depth + 0.7 * np.round(l) + 0.5 * soft((4, 3), 0.2))
            w = is_('ring' + tag)
            rows = np.select([rr > r - 1, rr > r - 2, rr > r - 3], [1.6 + 0.5 * l, 3.1 + 0.9 * l, 5.0 + 1.0 * l], 2.4 + 0.2 * l)
            put(BRASS, w & front, rows + 0.3 * soft((3, 3), 0.15) + glow)
            put(BRASS, w & ~front, 2.2 + 1.5 * depth + 0.5 * l * np.sign(np.einsum('...i,...i->...', N, C - (8, cy, 8))) + 0.4 * soft((3, 3), 0.2) + glow)
            w = is_('disc' + tag)
            d = np.hypot(x, y - cy)
            put(STONE, w, np.where(y - cy > x, 4.9, 3.4) + 0.4 * soft((4, 2), 0.2) - np.select([d > r - 5, d > r - 6], [2.4, 0.9], 0))
            # the amethyst: four sides from the upper left's light to the lower right's dark; the row along an edge between two sides has
            # the tone between theirs, on both, so where one side's row reaches past the edge it is not seen
            tone = {(-1, 1): 4.0, (1, 1): 3.0, (-1, -1): 2.0, (1, -1): 1.0}
            for q in self.rects:
                e = self.els[q.cube.idx]
                if e.tag != 'gem' + tag:
                    continue
                sx, sy = (1 if e.c[0] > 8 else -1), (1 if e.c[1] > cy else -1)
                level = np.full(e.far.shape, tone[(sx, sy)])
                level[e.ox < 1] = (tone[(1, sy)] + tone[(-1, sy)]) / 2
                level[e.oy < 1] = (tone[(sx, 1)] + tone[(sx, -1)]) / 2
                where, at = np.zeros(m.shape, bool), np.zeros(m.shape)
                where[q.py:q.py + q.ph, q.px:q.px + q.pw], at[q.py:q.py + q.ph, q.px:q.px + q.pw] = True, level
                put(AMETHYST, where, at + glow)
            w = is_('gem' + tag + '_table')
            put(AMETHYST, w & front, np.where(y - cy > x, 5.0, 4.5) + glow)
            put(AMETHYST, w & ~front, 3.0 + 1.0 * (N[..., 1] - N[..., 0]) / math.sqrt(2) + glow)
            put(AMETHYST, is_('gem' + tag + '_edge'), np.where(front, 0.5 + 0.5 * np.round((C[..., 1] - cy - C[..., 0] + 8) / (np.abs(C[..., 1] - cy) + np.abs(C[..., 0] - 8) + 1e-6)), 0.0) + glow)
        # the lattice
        up = np.where(is_('strip'), -L[..., 0], L[..., 0])     # towards its upper edge
        ns = np.where(is_('strip'), -1, 1) * np.where(np.abs(N[..., 2]) > 0.9, 0, np.einsum('...i,...i->...', N, M[..., :, 0]))
        w = is_('strip', 'strip_')
        put(BRASS, w & front, np.where(up > 0, 4.8, 2.7) - np.where(is_('strip'), 0.0, 0.6) * 0 + 0.4 * soft((3, 3), 0.2))
        put(BRASS, w & ~front, np.where(ns > 0, 3.8, 1.5) + 0.4 * soft((3, 3), 0.2))
        w = is_('stud')
        put(AMETHYST, w & front, 3.9 + 0.55 * (np.sign(np.round(L[..., 1])) - np.sign(np.round(L[..., 0]))))
        put(AMETHYST, w & ~front, 2.4 + 1.6 * N[..., 1])
        # the panel and its rail
        put(STONE, is_('kick'), 3.9 + 0.5 * soft((6, 2), 0.3) - np.select([y > KICK - 3, y < 1], [1.5, 1.6], 0) + np.where((y > KICK - 4) & (y < KICK - 3), 0.5, 0))
        put(BRASS, is_('rail') & front, np.where(y > KICK - 1, 5.0, 2.4) + 0.3 * soft((5, 3), 0.2))
        put(BRASS, is_('rail') & ~front, 3.8 + 0.8 * depth + 0.4 * soft((5, 3), 0.2))
        # the set stones
        w = is_('socket')
        l = light(L[..., 0] * 0 + np.einsum('...i,...i->...', M[..., :, 1], np.array([1.0, 0, 0])), M[..., 1, 1])
        put(BRASS, w & front, np.where(L[..., 1] > 0, 2.7 + 0.8 * l, 4.6 + 1.0 * l))
        put(BRASS, w & ~front, 2.4 + 1.5 * depth + 0.6 * l)
        u, v = L[..., 0], L[..., 1]
        for tag, ramp, shape in (('opal', OPAL, OPAL_), ('teal', TEAL, TEAL_)):
            at = [np.clip(np.floor(q), 0, 6).astype(int) for q in (3.5 - v, u + 3.5)]
            put(ramp, is_(tag), np.array([[int(c) for c in line] for line in shape])[tuple(at)])
        cv.share_horizontal(0.45, 0.05, self.seed, m & is_('rim', 'collar', 'collar_o', 'disc', 'disc_o', 'kick', 'inner', 'bead'))

    def soft_(self, P, cell, share):
        q = [np.floor(P[..., 0] / cell[0]), np.floor(P[..., 1] / cell[1]), np.floor(P[..., 2] / cell[0])]
        v = (q[0].astype(np.int64) * 73856093) ^ (q[1].astype(np.int64) * 19349663) ^ (q[2].astype(np.int64) * 83492791) ^ (self.seed * 2654435761)
        r = ((v >> 5) & 0xFFFF) / 65535.0
        return np.where(r < share, 1.0, 0.0) - np.where(r > 1 - share, 1.0, 0.0)


# ------------------------------------------------------------------------------------------------ put together

OTHER = {'north': 'south', 'east': 'west', 'west': 'east', 'up': 'up', 'down': 'down'}               # where a face lies after half a turn


def make(els=None):
    """Bakes the faces that have texels of their own, then gives the rest theirs: a north face those of the south face half a turn away,
    a side of the right half those of the left half's, and so on. Strips take theirs from the longest of their slope."""
    t = Door(NAME, els or gem(), seed=5)
    every, seen = {id(e): list(e.faces) for e in t.els}, {id(e): set() for e in t.els}
    for without in (ONLY_OPEN, ONLY_SHUT):                     # what shows in at least one state
        mine = [e for e in t.els if e.tag not in without]
        for e in mine:
            e.faces = list(every[id(e)])
        for e in sky_kit.drop_unseen(mine):
            seen[id(e)] |= set(e.faces)
    for e in t.els:
        e.faces = [f for f in every[id(e)] if f in seen[id(e)]]
        e.keep = True
    full = [e for e in t.els if e.faces]
    half_turn = lambda e: np.array([16 - e.c[0], e.c[1], 16 - e.c[2]])

    def find(tag, at, h, m=None):
        return next(o for o in t.els if o.tag.rstrip('_') == tag.rstrip('_') and np.allclose(o.c, at, atol=1e-6) and np.allclose(o.h, h, atol=1e-6) and (m is None or np.allclose(o.m, m)))
    longest = max((e for e in full if e.tag == 'strip'), key=lambda e: e.h[1], default=None)
    masters = {} if longest is None else {'strip': longest, 'strip_': find('strip_', half_turn(longest), longest.h)}
    left = 8 + SIDE * math.sin(math.radians(-56.25)), MID + SIDE * math.cos(math.radians(56.25))     # the left set stone's middle

    def lender(e, f):
        """(element, face, turned round?) whose texels this face shows, or None: it has its own."""
        if e.tile or e.tag.startswith('gem'):
            return None
        if e.tag in ('socket', 'teal') and f != 'north':       # three settings alike, two stones alike
            for x, y in ((8, MID + SET), (16 - left[0], left[1])):
                if np.hypot(e.c[0] - x, e.c[1] - y) < 5:
                    return find(e.tag, e.c + (left[0] - x, left[1] - y, 0), e.h, e.m), f, False
        if e.tag in masters and e is not masters[e.tag]:
            return masters[e.tag], f, False
        if f == 'north' or f != 'south' and (e.c[0] > 8.01 or e.tag == 'strip_'):
            return find(e.tag, half_turn(e), e.h), OTHER[f], f in ('up', 'down')
        thin = {'inner': ('up', 'west'), 'bead': ('down', 'east')}.get(e.tag, ())
        if f in thin:                                          # a step of one px: the outermost texels of its other side
            return e, {'up': 'down', 'down': 'up', 'west': 'east', 'east': 'west'}[f], False
        return None

    lent = {(id(e), f): lender(e, f) for e in full for f in e.faces}
    for (k, f), v in list(lent.items()):                       # a lender must have its texels, even where it shows none of them itself
        while v is not None and f'{v[1]}' not in v[0].faces:
            v[0].faces.append(v[1])
            v[0].extra = getattr(v[0], 'extra', []) + [v[1]]
            lent[(id(v[0]), v[1])] = v = lender(v[0], v[1])
    want = {id(e): list(e.faces) for e in t.els}
    for e in t.els:
        e.faces = [f for f in want[id(e)] if lent.get((id(e), f)) is None]
    rest = [e for e in t.els if not e.faces and want[id(e)]]
    t.els = [e for e in t.els if e.faces]
    t.bake()
    t.els += rest
    index = {id(e): n for n, e in enumerate(t.els)}

    def uv(e, f):
        if e.tile:
            return None
        v = lent.get((id(e), f))
        if v is None:
            return t.uv[(index[id(e)], f)]
        u0, v0, u1, v1 = uv(v[0], v[1])
        if v[0].h[1] > e.h[1] + 1e-6 and e.tag in masters:     # a shorter strip: a stretch of the longest
            ln = 2 * e.h[1] / t.th * 16
            slack = round((v1 - v0 - ln) * t.th / 16)
            v0 += (index[id(e)] * 5 % (slack + 1)) / t.th * 16
            v1 = v0 + ln
        return [u1, v1, u0, v0] if v[2] else [u0, v0, u1, v1]
    all_uv = {(n, f): uv(e, f) for n, e in enumerate(t.els) for f in want[id(e)] if f not in getattr(e, 'extra', ())}
    for e in t.els:
        e.faces = [f for f in want[id(e)] if f not in getattr(e, 'extra', ())]
    t.uv = {k: v and [sky_kit.num(q, 4) for q in v] for k, v in all_uv.items()}
    for n, e in list(enumerate(t.els)):                        # the stone's other side
        if e.tag.startswith('gem'):
            c = El(half_turn(e), 2 * e.h, rot(y=180) @ e.m, e.mat, ' '.join(e.faces), e.trim, e.tag)
            for f in e.faces:
                t.uv[(len(t.els), f)] = t.uv[(n, f)]
            t.els.append(c)
    return t


def parts(t, without=()):
    """{part: model json}: each element goes to the nearest cell that can hold it, but for the two corners."""
    cell = {p: ((p - 1) % 5 - 2, 5 - (p - 1) // 5, 0) for p in range(1, 31)}
    out = {p: [] for p in cell}
    for n, e in enumerate(t.els):
        if e.tag in without:
            continue
        for p in sorted(set(cell) - set(CORNERS), key=lambda p: (np.abs(e.c - 16 * np.array(cell[p]) - 8).max().round(3), p)):
            j = e.json(cell[p])
            if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                break
        else:
            raise SystemExit(f'no cell holds element {n} {e.tag} {e.c} {e.h}')
        j.pop('light_emission', None)                          # like the flat door: open, the stone is only painted lighter
        j['faces'] = {f: {'uv': sky_kit.tiled(e, f), 'texture': '#brick', 'cullface': f} if e.tile else {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
        out[p].append(j)
    maps = {'0': f'mcslime:block/{NAME}', 'particle': f'mcslime:block/{NAME}', 'brick': 'mcslime:block/labyrinth_pale_brick'}
    used = lambda v: {k: q for k, q in maps.items() if k == 'particle' or any(d['texture'] == '#' + k for e in v for d in e['faces'].values())}
    return {p: {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': used(v), 'elements': v} for p, v in out.items()}


def files(t):
    out = {f'textures/block/{NAME}.png': t.rgba}
    for state, without in (('', ONLY_OPEN), ('_open', ONLY_SHUT)):
        out |= {f'models/block/{NAME}{state}_{p}.json': m for p, m in parts(t, without).items()}
    return out


if __name__ == '__main__':
    made = make()
    fs = files(made)
    print(f'{NAME}: atlas {made.tw}x{made.th} ({made.area():.0%} full)')
    for state in ('', '_open'):
        ms = [m for n, m in fs.items() if n.startswith(f'models/block/{NAME}{state}_') and (state or '_open_' not in n)]
        print(f'  {state or "shut":6} {sum(len(m["elements"]) for m in ms)} elements, {sum(len(e["faces"]) for m in ms for e in m["elements"])} faces')
    for state, without in (('shut', ONLY_OPEN), ('open', ONLY_SHUT)):
        es = [e for e in made.els if e.tag not in without]
        bad = flicker(es)
        print(f'  {state}: {len(bad)} pairs of faces that would flicker', [(es[i].tag, f, es[j].tag, g, d, q) for i, f, j, g, d, q in bad[:10]])
    save(fs, sys.argv[sys.argv.index('--to') + 1] if '--to' in sys.argv else None)
