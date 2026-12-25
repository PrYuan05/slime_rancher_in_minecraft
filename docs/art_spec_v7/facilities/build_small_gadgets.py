"""The small gadgets one crafts and puts down, in SR2's own shapes: the three gordo snares, the hydro turret, the slime bait and the teleporter's pad.

Step 0:
  what      gadgets of the refinery: one family of toy-like field gear, sand-coloured casings with dark rubber and one bright colour each
  made of   moulded plastic and rubber (soft light, no grain); the bait is a stitched plush toy on a spring; steel tubes on the better snares
  real      a caltrop-like floor trap; a diver's helmet with a hose; a playground spring rider; a folding landing pad
  vanilla   sandstone (soft sand tones), gray_concrete, iron_block; wool for the plush
  SR2       Environment/Gadget/Mesh: gadgetGordoSnareNovice/Master, gadgetHydroTurret, mesh_telepadTwoWay; icons iconGadgetGordoSnare*, HydroTurret,
            Bait{Pogo,Carrot,Chicken}, Teleport*. The masks' four colours mean: dark rubber, the bright colour, sand, tan or steel

What stays from before: the blocks, their states, widths and collision; one bait block whose food state changes the toy; the teleporter's spinning ring and
its sphere (PlayerTeleporterRenderer, ring at 8.5 px); the way home on the same pad in violet (user 2026-12-19).

The shapes and the painting come from build_ranch_machines.py: 16 texels a block, nothing scaled, round things of plates that meet edge to edge.
Run from the repository's root: python -X utf8 docs/art_spec_v7/facilities/build_small_gadgets.py [names] [--check] [--to assets]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_ranch_machines as R  # noqa: E402
from build_ranch_machines import STEP, Group, Machine, knob, lathe, plate, turned  # noqa: E402
from sky_kit import El, box, flicker, hexes, rot  # noqa: E402

R.RAMPS |= {
    'sand': (hexes('#8a7350', '#a48c60', '#bfa874', '#d3bf86', '#e3d297', '#eee0ac', '#f6ecc4', '#fbf5da'), -0.1),
    'tan': (hexes('#6e4f36', '#8a6643', '#a58052', '#bd9862', '#cfad75', '#dfc28d', '#ecd7aa'), -0.6),
    'ink': (hexes('#10131f', '#181c2b', '#212639', '#2b3147', '#3a4159', '#4d556f', '#667089', '#8791a8'), -1.0),
    'steel': (hexes('#2b3148', '#3a425d', '#495372', '#5a6586', '#6f7b9c', '#8994b3', '#a8b1ca', '#c9d0e0'), -0.8),
    'seam': (hexes('#2b3148', '#3a425d', '#495372', '#5a6586', '#6f7b9c', '#8994b3', '#a8b1ca', '#c9d0e0'), -2.0),
    'lilac': (hexes('#4b4860', '#625f78', '#7a778f', '#918ea6', '#a6a3b8', '#bbb9ca', '#d1cfdb', '#e6e5ec'), -0.2),
    'tier green': (hexes('#006a2e', '#048a33', '#0fae38', '#22cf43', '#4fe463', '#8cf28e', '#c2fbb9'), -1.4),
    'tier blue': (hexes('#0a4f7e', '#0b6da3', '#0d8dc8', '#17ace8', '#48c6f6', '#85dcfb', '#bdeefe'), -1.4),
    'tier pink': (hexes('#7c1258', '#a71a6c', '#cf2781', '#f03d99', '#fb68b2', '#ff98cb', '#ffc7e2'), -1.4),
    'dive': (hexes('#0e3c7c', '#1254a0', '#176fc6', '#2089e4', '#3fa3f3', '#6fbdf9', '#a5d8fd', '#d4eefe'), -0.9),
    'red': (hexes('#7e1420', '#a81d20', '#cf2b20', '#ee4223', '#fb6338', '#ff8a58', '#ffb488'), -1.0),
    'orange': (hexes('#8e3310', '#b54a0e', '#d8640c', '#f37e12', '#ff9a30', '#ffb75c', '#ffd493'), -1.0),
    'teal': (hexes('#0f5c50', '#18796a', '#249683', '#35b396', '#57cba8', '#86dfc0', '#b9f0da'), -1.0),
    'brown': (hexes('#3f2318', '#573221', '#71442b', '#8c5937', '#a67147', '#c08d60'), -1.2),
    'down': (hexes('#8d7f86', '#ab9da0', '#c7babb', '#ddd2cf', '#ece4df', '#f6f1ec', '#fcfaf6'), 0.2),
    'comb': (hexes('#651128', '#8a1a31', '#b02739', '#d03a43', '#e55b5a', '#f38a80'), -1.0),
    'beak': (hexes('#8f4f22', '#b56d2c', '#d58a3a', '#e9a550', '#f5c076', '#fbd9a2'), -0.8),
    'coil': (hexes('#3c3c46', '#52525d', '#6a6a74', '#84848d', '#9d9da4', '#b7b7bc', '#d2d2d5'), -0.6),
    'stitch': (hexes('#a08a78', '#bfa992', '#dac7ad', '#eee0c8', '#f8efdd'), -1.0),
}
CHANNELS = {   # the teleporter's eight and the way home: (dark to light) like PlayerTeleporterRenderer.PALETTES
    0: hexes('#6f1266', '#951c84', '#bd2aa4', '#e03fc6', '#ee6ad8', '#f79be6', '#fccbf3'),
    1: hexes('#0a4f7e', '#0b6da3', '#0d8dc8', '#17ace8', '#48c6f6', '#85dcfb', '#bdeefe'),
    2: hexes('#8a3c0c', '#b3560f', '#d97414', '#f6941f', '#ffb146', '#ffcb7a', '#ffe3b0'),
    3: hexes('#43485c', '#5b6177', '#757c92', '#9097ac', '#acb3c4', '#c8cdd9', '#e3e6ec'),
    4: hexes('#38187a', '#50259c', '#6b37c0', '#874fdf', '#a272f0', '#bf9af8', '#dcc6fd'),
    5: hexes('#74101f', '#9b1828', '#c32333', '#e53846', '#f5636b', '#fc9494', '#ffc6c3'),
    6: hexes('#8a6408', '#b1840c', '#d6a414', '#f2c324', '#fcd952', '#ffe986', '#fff5bd'),
    7: hexes('#0b6152', '#108069', '#18a283', '#28c49c', '#55dbb5', '#8becce', '#c0f8e5'),
    'home': hexes('#4a2a86', '#6438a8', '#8150c8', '#9f6ee2', '#b98df2', '#d0aef9', '#e6d0fd'),
}
R.LIT = R.LIT + ('lens',)                                       # an element's light goes by its own colour
FLAT = rot(x=-90)                                              # what faces the front comes to face up, its upper side the north


def lay(g, m, at=(0, 0, 0)):
    """A group turned by any matrix and moved; it goes on being painted in its own frame."""
    turned(g.els, m, at)
    g.r, g.t = m @ g.r, m @ g.t + np.array(at, float)
    return g


def tube(way, y, w, mat, tag='tube'):
    """A bent tube through the points (x, z) of way, at one height: straight bars that reach into each other's ends, every other one a hair thinner."""
    out = []
    for i, (a, b) in enumerate(zip(way, way[1:])):
        a, b = np.array(a, float), np.array(b, float)
        ln, thin = np.hypot(*(b - a)), 2 * STEP * (i % 2)
        out.append(El(((a + b)[0] / 2, y, (a + b)[1] / 2), (w - thin, w - thin, ln + 0.45 * w), rot(y=math.degrees(math.atan2(*(b - a)))), mat, 'up down east west' + (' south' if i == len(way) - 2 else '') + (' north' if i == 0 else ''), tag=tag))
    return out


def px(v):
    return np.floor(v + 1e-3)


# ------------------------------------------------------------------------------------------------ gordo snares

def snare(tier):
    """A sand ring with four cushions round a dark plate, four striped pads on tan arms at the corners; steel tubes on the better two."""
    out = lathe([(8.4, 0), (8.9, 1.2)], 8, 'ink', tag='foot') + lathe([(9.0, 1.2), (9.4, 3.6), (8.4, 4.7), (7.3, 3.3)], 8, 'sand', tag='ring')
    out += [box(-7.4, 7.4, 2.6, 3.5, -7.4, 7.4, 'ink', 'up', tag='plate')] + knob(3.2, 4.6, 2.9, 'lime', 'lamp')

    def disc(Q, M, tags, mat):
        d = np.hypot(px(Q[:, 0]) + 0.5, px(Q[:, 2]) + 0.5)
        mat[(tags == 'plate') & (d > 5) & (d < 6.2)] = 'lime'
        return mat
    g = [Group(out, disc)]

    def pull(Q, M, tags, mat):                                 # the little pull ring at the middle of each cushion
        x, y = px(Q[:, 0]), px(Q[:, 1])
        mat[(M[:, 2] > 0.9) & (y == 3) & ((x == -1) | (x == 0))] = 'ink'
        return mat
    for k in range(4):
        g.append(Group(plate(4.2, 1.2, 6.2, 7.2, 10.4, 'sand', high=1.5, faces='south north', tag='cushion'), pull).put(yaw=90 * k))
        g.append(Group([El((0, 5.0, 10.4), (4, 1.8, 6), rot(x=-13), 'tan', tag='arm')]).put(yaw=45 + 90 * k))

        def stripes(Q, M, tags, mat):
            P = Q - 0.5 * M                                    # a side takes the stripe of the top beside it
            band = (px(P[:, 0]) + px(-P[:, 1]) + 9) // 3 % 2
            corner = np.abs(P[:, 0]) + np.abs(P[:, 1]) > 6.2   # the cut corners are dark all over, and so is what is behind them
            corner |= (np.abs(M[:, 2]) < 0.5) & ((Q * M).sum(1) < 3.5)
            mat[(M[:, 2] > -0.5) & (band == 0) & ~corner] = 'tier ' + ('green', 'blue', 'pink')[tier]
            return mat
        board = plate(4, -4, 4, 0, 2, 'ink', low=1, high=1, faces='south north', ends='up down', tag='pad')
        for e in board:
            if abs(e.m[0, 0]) < 0.99:                          # its cut corners just a hair below it, as wide as the cut, out over its edges
                e.h[0], e.h[2] = math.sqrt(0.5) + R.MEET, 1 - STEP
                e.c[:2] *= 1 + R.MEET / np.hypot(*e.c[:2])
        pad = Group(board, stripes)
        tip = rot(y=45) @ rot(x=-10) @ rot(y=-45)              # their outer corners a little higher
        lay(pad, rot(y=90 * k) @ tip @ FLAT, rot(y=90 * k) @ np.array([9.7, 5.9, 9.7]))
        g.append(pad)
    if tier:
        r = (13.9, 15)[tier - 1]
        on = lambda deg: (r * math.sin(math.radians(deg)), r * math.cos(math.radians(deg)))
        way = [(0, -9.5), (0, 2.3 - r), on(190), on(212)] + ([on(238), on(260), (2.3 - r, 0), (-9.5, 0)] if tier == 2 else [on(236), on(251)])
        for turn in (0, 180):                                  # from one cushion out, under the pad and, on the best, into the next cushion
            g.append(Group(tube(way, 2.6, 2, 'steel')).put(yaw=turn))
            g += [Group([box(-2, 2, 1, 4.5, 9.8, 11.4, 'tan', 'south up down east west', tag='socket')]).put(yaw=turn + q) for q in ((180, 270) if tier == 2 else (180,))]
    return g


def fruit_on_the_plate():
    """What a baited snare holds: a round fruit in the middle of its plate."""
    out = lathe([(1.6, 4.4), (2.9, 5.6), (3.1, 7.2), (2.2, 8.8), (0, 9.4)], 8, 'red', tag='ball')
    return [Group(out + [El((0.3, 10, 0), (1, 2, 1), rot(z=-15), 'brown', 'south north east west up', tag='stem'), El((-1.4, 10.2, 0), (3, 0.8, 2), rot(z=-20), 'teal', tag='leaf')])]


# ------------------------------------------------------------------------------------------------ hydro turret

LENS = ('.gggg.', 'gggggg', 'gggggg', 'iiiiii', 'iiiiii', '.iiii.')      # a lid half shut over the dark; the smile is lit


def turret():
    """A sand foot, a dark neck, a diver's helmet with a glass on either side, and the nozzle to the right."""
    y = 13
    foot = lathe([(8, 0), (7.7, 2.2), (6.2, 3.8), (4.2, 4.3)], 16, 'sand', tag='foot') + lathe([(4.6, 4), (4.4, 6.6), (3.2, 8.6)], 8, 'ink', tag='neck')

    def slots(Q, M, tags, mat):
        t, h = np.round(np.arctan2(M[:, 0], M[:, 2]) / (math.pi / 8)), px(Q[:, 1])
        mat[(tags == 'foot') & np.isin(t, (-6, -2, 2, 6)) & (h == 1)] = 'ink'
        mat[(tags == 'neck') & (np.round(t / 2) % 2 == 0) & (np.abs(px(Q[:, 0] * np.cos(t * math.pi / 8) - Q[:, 2] * np.sin(t * math.pi / 8)) + 0.5) < 1)] = 'lilac'
        return mat
    head = turned(lathe([(4.4, -4.4), (5.8, -3.0), (5.8, 3.0), (4.4, 4.4)], 16, 'dive', tag='head'), rot(x=90), (0, y, 0))
    g = [Group(foot, slots), Group(head)]

    def lens(Q, M, tags, mat):
        L = tags == 'lens'
        i, j = np.clip(px(Q[L, 0] + 3), 0, 5).astype(int), np.clip(px(y + 3 - Q[L, 1]), 0, 5).astype(int)
        mat[L] = np.where(np.array([list(q) for q in LENS])[j, i] == 'i', 'ink', 'lilac')
        return mat
    for turn in (0, 180):
        eye = turned(lathe([(4.5, 4.0), (4.4, 5.0), (3.1, 5.2)], 12, 'ink', tag='rim'), rot(x=90), (0, y, 0)) + [box(-w, w, y - h, y + h, 4, z, 'lilac', 'south', tag='lens') for w, h, z in ((3.2, 3.2, 4.98), (3.9, 2, 4.8), (2, 3.9, 4.62))]
        eye += [box(a, b, y - c, y - c + 1, 4, 5.2, 'green', 'south', tag='smile') for a, b, c in ((-2, -1, 2), (1, 2, 2), (-1, 1, 3))]
        g.append(Group(eye, lens).put(yaw=turn))
    hose = lathe([(3.7, 4.4), (3.7, 6.2), (2.6, 6.4)], 8, 'ink', tag='collar') + lathe([(2.9, 6.2), (2.7, 10.4), (1.8, 10.6), (1.7, 9.2)], 8, 'sand', tag='nozzle')

    def dipped(Q, M, tags, mat):                               # sand-coloured from its mouth back, the edge in waves
        mat[(tags == 'nozzle') & (Q[:, 0] < 8.6 + 0.6 * np.sin(1.6 * Q[:, 1] + 1.1 * Q[:, 2]))] = 'lilac'
        return mat
    g.append(Group(turned(hose, rot(z=-90) @ rot(y=22.5), (0, y, 0)) + [box(9.0, 9.4, y - 2, y + 2, -2, 2, 'ink', 'east', tag='mouth')], dipped))
    g.append(Group(turned(plate(3, -3.6, 3.6, 5, 7, 'ink', low=1.2, high=1.2, ends='up down', tag='back'), rot(y=-90), (0, y, 0))))
    return g


# ------------------------------------------------------------------------------------------------ slime bait

def bait(food):
    """A plush toy on a spring."""
    out = lathe([(6.8, 0), (6.6, 1.7), (3.2, 2.3)], 8, 'sand', tag='base') + lathe([(3.5, 2.1), (3.4, 3.1)], 8, 'lime', tag='light') + lathe([(3.4, 3.0), (2.7, 4.5), (0, 5.0)], 8, 'tan', tag='dome')
    for y, lean in ((6.1, 13), (8.1, -13), (10.1, 13)):
        out += turned(lathe([(0, -0.9), (2.7, -0.6), (2.7, 0.6), (0, 0.9)], 8, 'coil', tag='coil'), rot(z=lean), (0, y, 0))
    out.append(box(-0.8, 0.8, 4.6, 10.4, -0.8, 0.8, 'coil', 'south north east west', tag='rod'))
    g = [Group(out)]
    dash = lambda Q, r: np.floor(np.arctan2(Q[:, 0], Q[:, 2]) * r + 100) % 4 < 2
    if food == 'fruit':
        def sewn(Q, M, tags, mat):
            b = tags == 'ball'
            mat[b & (px(Q[:, 1]) == 15) & dash(Q, 5.4)] = 'stitch'
            return mat
        ball = lathe([(1.4, 10.6), (4.0, 11.9), (5.4, 14.4), (5.4, 17.0), (4.2, 19.4), (0, 20.9)], 12, 'red', tag='ball') + lathe([(2.7, 20.0), (2.4, 21.2), (0, 21.7)], 8, 'comb', tag='crown')
        ball += [El((0.6, 22.8, 0), (1.4, 3.6, 1.4), rot(z=-14), 'brown', 'south north east west up', tag='stem'), El((-2.4, 22.6, 0), (5, 1, 3), rot(z=-16), 'teal', tag='leaf')]
        g.append(Group(ball, sewn))
    if food == 'veggie':
        def sewn(Q, M, tags, mat):
            b = tags == 'root'
            mat[b & np.isin(px(Q[:, 1]), (-2, 2)) & dash(Q, 4.2)] = 'stitch'
            return mat
        root = lathe([(0.7, -7), (2.4, -5), (3.9, -1), (4.6, 2.4), (4.2, 4.8), (0, 6.0)], 12, 'orange', tag='root')
        root += [El((x, 8.0, z), (3, 6, 1), rot(y=turn) @ rot(z=lean), 'teal', tag='leaf') for x, z, lean, turn in ((-1.6, 0.6, 24, 10), (1.7, -0.4, -30, -14))]
        g.append(lay(Group(root, sewn), rot(z=-34), (-0.6, 16.2, 0)))
    if food == 'meat':
        def face(Q, M, tags, mat):
            x, y, z = px(Q[:, 0]), px(Q[:, 1]), Q[:, 2]
            h = tags == 'head'
            mat[h & (z > 5.2) & (y >= 19)] = 'comb'
            mat[(tags == 'eye') & (z > 3.9) & (y == 19)] = 'ink'
            mat[(tags == 'wing') & (np.abs(M[:, 0]) > 0.8) & (Q[:, 1] < 14.6 - 0.24 * z)] = 'stitch'
            return mat
        hen = turned(lathe([(0, -6.2), (1.8, -5.8), (3.8, -4.4), (5.0, -1.6), (5.0, 1.6), (3.8, 4.2), (0, 5.2)], 12, 'down', tag='body'), rot(x=90), (0, 15.6, 0))
        hen += turned(lathe([(2.6, 0), (2.7, 2.6), (1.7, 4.2), (0, 4.6)], 8, 'down', tag='head'), np.eye(3), (0, 17.6, 3.6))
        hen += [El((0, 21.8 + a, 3.4 + b), (1.4, 2.4, 2.4), rot(x=c), 'comb', tag='comb') for a, b, c in ((0.5, 1.4, 20), (0.8, -0.4, -8), (0, -2.0, -40))]
        hen[-2].h[0] += STEP                                   # the middle one a hair wider than its neighbours
        hen += [El((0, 19.4, 6.9), (1.6, 1.6, 2.4), rot(x=14), 'beak', tag='beak'), box(-1, 1, 16.4, 18.6, 5.9, 7.1, 'comb', tag='wattle'), box(-1.5, 1.5, 10.4, 11.4, -1.5, 1.5, 'beak', 'south north east west', tag='foot')]
        hen += [box(*sorted((s * 2.3, s * 2.9)), 19, 21, 2.9, 4.9, 'down', tag='eye') for s in (-1, 1)]
        for s in (-1, 1):
            hen += turned(plate(3, -2.2, 2.2, -0.6, 0.6, 'down', low=1.5, ends='up down', tag='wing'), rot(y=-8 * s) @ rot(x=-14) @ rot(y=90 * s), (s * 5.0, 15.6, -0.8))
        hen += [El((0.0, 18.2 + a, -5.4 + b), (w, 5, 1.4), rot(x=c), 'down', tag='tail') for a, b, c, w in ((0.9, 0.6, -28, 3), (-0.7, -0.9, -52, 4.4))]
        g.append(Group(hen, face))
    return g


# ------------------------------------------------------------------------------------------------ teleporter

def pad(ring=False):
    """A puffed core in the channel's colour with a glass in its middle, and three wings folded out over the ground. ring: as an item, with the ring that
    the renderer turns over the pad."""
    core = lathe([(5.6, 0), (6.0, 2.8)], 12, 'ink', tag='foot') + lathe([(6.2, 2.6), (6.9, 4.6), (6.3, 6.8), (4.7, 7.8), (3.1, 6.6)], 12, 'chan', tag='core')
    core.append(box(-3.8, 3.8, 6, 7, -3.8, 3.8, 'lens', 'up', tag='lens'))
    core += [box(-1.4, 1.4, 5.0, 7.4, 4.8, 10.6, 'lilac', 'south up down east west', tag='latch'), box(-1.1, 1.1, 7.2, 8.0, 7.4, 9.6, 'chan', 'south up north east west', tag='latch')]

    def glass(Q, M, tags, mat):
        mat[(tags == 'core') & (M[:, 1] > 0) & (np.hypot(Q[:, 0], Q[:, 2]) < 4.7)] = 'ink'
        mat[(tags == 'lens') & (px(Q[:, 0]) + px(Q[:, 2]) == -2)] = 'shine'
        return mat
    g = [Group(core, glass)]
    for turn in (180, 60, -60):
        t = 22.5
        sheet, low = [box(-3, 3, -0.8, 0, 4.6, 14.4, 'steel', 'up', tag='sheet')], lambda k: 0.4 + k * STEP
        bars = [box(-3.3, 3.3, -1.3, 0.8, 13.8, 15.5, 'lilac', 'up south north east west', tag='tip')]
        for s in (-1, 1):
            n = np.array([s * math.cos(math.radians(t)), 0, math.sin(math.radians(t))])
            out, back = np.array([s * 4.37, 0, 11.6]), np.array([s * 4.95, 0, 6.6])
            sheet.append(El(out - 1.9 * n - [0, low(1.5 + s / 2), 0], (3.8, 0.8, 8.2), rot(y=-t * s), 'steel', 'up', tag='sheet'))
            sheet.append(El(back - 1.8 * n * [1, 0, -1] - [0, low(3.5 + s / 2), 0], (3.6, 0.8, 5.6), rot(y=t * s), 'steel', 'up', tag='sheet'))
            bars.append(El(out + [0, -0.3, 0], (1.4, 1.6, 7.6), rot(y=-t * s), 'ink', 'up south north east west', tag='bar'))
            bars.append(El(back + [0, -0.4, 0], (1.4, 1.4, 4.6), rot(y=t * s), 'ink', 'up south north east west', tag='bar'))

        def tiles(Q, M, tags, mat):                            # glass tiles: dark seams in rows of triangles, a spark of colour at every other corner
            x, z = px(Q[:, 0] + 0.5), px(Q[:, 2])
            mat[(tags == 'sheet') & (np.abs((x + 2) % 4 - 2) == z % 4)] = 'seam'
            mat[(tags == 'sheet') & (x % 4 == 0) & (z % 4 == 0)] = 'chan'
            return mat
        w = lay(Group(sheet + bars, tiles), rot(x=4), (0, 2.9, 0.4))
        g += [w.put(yaw=turn), Group([box(-2, 2, 1.2, 4.4, 5, 7.6, 'ink', 'south up down east west', tag='hinge')]).put(yaw=turn)]
    if ring:
        g.append(Group(lathe([(10.7, 8.4), (10.7, 9.6), (9.1, 9.8), (9.1, 8.6)], 16, 'ink', tag='ring') + [e for x in (-9.9, 9.9) for e in knob(9.2, 10.6, 1.9, 'chan', 'clasp', at=(x, 0, 0))]))
    return g


# ------------------------------------------------------------------------------------------------ files

def machine(name, groups, yaw=0):
    for e in (e for q in groups for e in q.els):               # what is not a whole number of px wide shows a part of its last texel, unstretched
        e.true = getattr(e, 'true', False) or bool(np.abs(2 * e.h - np.round(2 * e.h)).max() > 1e-6)
    return Machine(name, [q.put(yaw=yaw).put(8, 0, 8) for q in groups])


def channel(ramp):
    R.RAMPS |= {'chan': (ramp, -1.0), 'lens': (ramp, -0.4), 'shine': (ramp, 1.6)}


SNARES, FOODS = ('novice', 'advanced', 'master'), ('none', 'fruit', 'veggie', 'meat')
# name: how to make it, where its front is for the hand and the slot (degrees from the south), how steeply the slot looks down on it, its size in the hand
BUILD = {f'{t}_gordo_snare': (lambda t=t: machine(f'{t}_gordo_snare', snare(SNARES.index(t))), -45, 55, 0.28) for t in SNARES}
BUILD |= {'hydro_turret_shell': (lambda: machine('hydro_turret_shell', turret(), 180), 180, 30, 0.4)}
BUILD |= {f'slime_bait_{f}_shell': (lambda f=f: machine(f'slime_bait_{f}_shell', bait(f), 180), 180, 30, 0.4) for f in FOODS}
BUILD |= {n: (lambda n=n: machine(n, pad(n.endswith('item')), 180), 135, 55, 0.28) for n in ('teleporter_shell', 'teleporter_item')}
channel(CHANNELS[0])
# where the pictures have had other names than the models, they keep them
PICTURES = {f'{t}_gordo_snare': f'gordo_snare_{t}' for t in SNARES} | {'hydro_turret_shell': 'hydro_turret', 'slime_bait_fruit_shell': 'slime_bait', 'home_portal': 'home_portal_pad'}
PICTURES |= {f'slime_bait_{f}_shell': f'slime_bait_{f}' for f in FOODS if f != 'fruit'} | {'teleporter_shell': 'teleporter'} | {f'teleporter_shell_{k}': f'teleporter_{k}' for k in range(1, 8)}


def told(name, t):
    bad, (els, faces) = flicker(t.els), t.counts()
    P = corners(t)
    line = f'{name:28s} {els:4d} elements {faces:4d} faces  {t.tw} x {t.th}  px {np.round(P.min(0), 1)} .. {np.round(P.max(0), 1)}  too near {len(bad)}'
    for q in sorted({(t.els[i].tag, f, t.els[j].tag, g, float(p)) for i, f, j, g, p, a in bad}):
        line += f'\n      {q}'
    return line


def corners(t):
    return np.concatenate([e.c + (e.m @ (e.h * np.array(np.meshgrid(*[(-1, 1)] * 3)).T.reshape(-1, 3)).T).T for e in t.els])


def build(name):
    """{file: what it holds} of one gadget, and a line about it."""
    make, front, tilt, hand = BUILD[name]
    t = make().bake()
    flat = tilt > 45                                           # snares and teleporters: seen from above in a frame, tipped towards the eye in the hand
    shown = {'display': R.poses(corners(t) - 8, front, hand, tilt, **(dict(frame=75, lean=30, lift=4) if flat else dict(lift=2)))}
    pic = PICTURES.get(name, name)
    files = {f'textures/block/{pic}.png': t.rgba, f'models/block/{name}.json': t.model(texture=pic) | shown}
    if name.endswith('_gordo_snare'):
        fruit = machine('gordo_snare_bait', fruit_on_the_plate()).bake()
        files['textures/block/gordo_snare_bait.png'] = fruit.rgba
        more, m = fruit.model()['elements'], t.model(texture=pic)
        for e in more:
            for f in e['faces'].values():
                f['texture'] = '#1'
        m['textures']['1'] = 'mcslime:block/gordo_snare_bait'
        files[f'models/block/{name}_baited.json'] = m | {'elements': m['elements'] + more} | shown
        files[f'models/item/{name}.json'] = {'parent': f'mcslime:block/{name}'}
    if name.startswith('teleporter'):                          # the other colours: the same shape, painted anew
        for ch, ramp in CHANNELS.items():
            n = {'home': 'home_portal' + name.removeprefix('teleporter').removesuffix('_shell')}.get(ch, f'{name}_{ch}')
            if ch and (ch == 'home' or name.endswith('_shell')):
                channel(ramp)
                pic = PICTURES.get(n, n)
                files[f'textures/block/{pic}.png'] = make().bake().rgba
                files[f'models/block/{n}.json'] = {'parent': f'mcslime:block/{name}', 'textures': {k: f'mcslime:block/{pic}' for k in ('0', 'particle')}}
        channel(CHANNELS[0])
    return files, told(name, t)


if __name__ == '__main__':
    raise SystemExit(1 if R.main(build, list(BUILD)) and '--check' in sys.argv else 0)
