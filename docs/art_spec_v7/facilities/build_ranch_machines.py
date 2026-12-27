"""The ranch's machines after SR2's own models: each of them one scale, nothing stretched, round out of straight bars at 22.5 and 45 degrees.

Step 0:
  what      feeder, plort collector (round a corner, side by side), music box, plort intake, garden dome, harvester, price sign, the two links, the silo,
            the refinery before and after it is put together: one family of enamelled ranch machines
  made of   enamel and hard plastic: smooth, soft light, no grain; rubber and steel in mauve greys; lamps lime and yellow
  real      a petrol pump's or a vending machine's enamelled casing
  vanilla   white_concrete / iron_block (few soft tones), blue_concrete
  SR2       Environment/Ranch/patchCorral.glb, patchSilo.glb, patchGarden.glb, Mesh/refinery.glb, gadgetRefineryLink, gadgetMarketLink, with
            mask_ranchtech.png read through the second set of texture coordinates (black = white body, red = blue, green = grey, blue = navy);
            references/machines/fandom_SR2*.jpg for the lit discs, which are dark with green patterns

The body all of them share is SR2's techDepositor: 1.74 m wide, 2.10 m high, a slanting plane cuts the opening out of drum and dome, no frame round it
("the round frames stand out too much"), the lit disc deep inside. Px a metre: feeder, collector, music box 10.3; plort intake 9.2; garden dome 8.6;
harvester 8.05; refinery link 6.3; market link 6; refinery 6.25; silo 3.76. Harvester, price sign, the pair side by side and what stands in one cell do not
exist in SR2: the same body and slab.

What the user asked for in December stays: two green eyes that blink; the collector is an L round the corral's corner, one kind of plort to a mouth, its
lamp post shows the level; the harvester shows on its back what it holds, the screen's corners round. Cells, levels, directions and screens are as before.

What the renderers draw on them has to follow the models: DynamicZoneDeviceRenderer (screens, speakers, the harvester's cells), GardenDomeRenderer (the
plant in the hoop, the count on the visor), SiloRenderer with SiloBlock (panels, buttons, eyes), animateTick of each block (sparkles at the eyes).

16 texels a block everywhere, nothing scaled. Ground at y = 0, the front to +z, in px from the low corner of the machine's own block.
Run from the repository's root: python -X utf8 docs/art_spec_v7/facilities/build_ranch_machines.py [names] [--check] [--to assets]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import round_kit as R  # noqa: E402
from round_kit import El, Group, K, Machine, MEET, RAMPS, STEP, box, hexes, knob, lathe, poses, rot, slant, turned  # noqa: E402

RAMPS |= {
    'recess': (hexes('#2c2640', '#372f4b', '#433957', '#504563', '#5f5370', '#70637e'), -1.6),
    'bowl': (hexes('#3a3250', '#473d5b', '#554a67', '#655974', '#776a83', '#8b7e94', '#a095a6'), -0.9),
    'card': (hexes('#b9a878', '#cdbd8e', '#ddcfa3', '#eadfb8', '#f3ebcc'), -1.2),
    'dark': (hexes('#0c0f22', '#121630', '#1a1f3e', '#242a4e', '#30375f'), -2.6),
    'icon': (hexes('#3a4060', '#474e70', '#555d80', '#646c90'), -2.4),
    'slot': (hexes('#5d6a5c', '#6f7d6b', '#83917c', '#97a48e'), -2.6),
    'groove': (hexes('#9c9cb2', '#abacc0', '#b9bacd', '#c6c8d9', '#d2d4e2'), 0.0),
    'yellow': (hexes('#d5a91f', '#ecc92f', '#f8e14a', '#fdf07a', '#fffabc'), -2.0),
    'citrus': (hexes('#9fb51f', '#bccf2b', '#d6e63a', '#e9f459', '#f5fb95'), -2.0),
    'leaf': (hexes('#1d6a34', '#2b8a3a', '#43ab42', '#68c950', '#97e06a', '#c4f093'), -1.0),
}
R.LIT = LIT = ('lime', 'yellow', 'green', 'citrus')
#: what is lit in the mouth's disc, by how many px it is wide: as many as the body's size leaves room for
SHOWN = {
    'sun': {7: ('...#...', '.#...#.', '...#...', '#.###.#', '...#...', '.#...#.', '...#...'), 6: ('..##..', '.#..#.', '#.##.#', '#.##.#', '.#..#.', '..##..'),
            5: ('.#.#.', '#...#', '..#..', '#...#', '.#.#.'), 4: ('.##.', '#..#', '#..#', '.##.'), 3: ('.#.', '#.#', '.#.')},
    'leaf': {7: ('.#...#.', '.##.##.', '.......', '##...##', '.......', '.##.##.', '.#...#.'), 5: ('.#.#.', '.#.#.', '#...#', '.#.#.', '.#.#.')},
    'hoop': {6: ('..##..', '.#..#.', '#....#', '#....#', '.#..#.', '..##..'), 5: ('.###.', '#...#', '#...#', '#...#', '.###.')},       # the plant's shape is drawn into it
}
N = 16
HALF, OUT = math.tan(math.pi / N), 1 / math.cos(math.pi / N)    # half a plate's width and its corner's radius, for a radius of 1
#: the dome of SR2's body (techDepositor) over its drum of radius 9: how far each ring leans in, how long it is
RINGS = ((12, 3.0), (31, 2.6), (47, 3.4), (68, 1.8))


def plate(w, y0, y1, z0, z1, mat='white', low=0.0, high=0.0, faces='south', ends='up', tag=''):
    """round_kit's board, its cut corners exactly as long as the cut, so no end sticks out."""
    out = R.plate(w, y0, y1, z0, z1, mat, low, high, faces, ends, tag)
    for e in out:
        if abs(abs(e.m[0, 0]) - math.sqrt(0.5)) < 1e-6:
            up, cut = (1, high) if e.c[1] > (y0 + y1) / 2 else (-1, low)
            t = min(2 * e.h[1], (w - cut) * math.sqrt(2) - 0.05)   # the bars right and left do not reach each other, so both may lie equally deep
            e.c = e.c + np.array([math.copysign(1, e.c[0]), up, 0]) / math.sqrt(2) * (e.h[1] - t / 2)
            e.h[:] = cut / math.sqrt(2) + 0.03, t / 2, (z1 - z0) / 2 - STEP
    return out


def bare(els):
    """A board's cut corners under their own name: their texels lie slantwise, what is painted on the board would run into them as a ragged strip."""
    for e in els:
        if abs(e.m[0, 0]) < 0.99:
            e.tag = 'corner'
    return els


def arrow_up(r, tip, foot=2.0):
    """SR2's stout arrow on the front of a drum of radius r: two bars at 45 degrees make its head, a post its shaft, an eave on either side closes the head
    below. It stands 0.4 px proud of the front plate, for the plates beside it bend away; as wide as SR2's, 31 % of the body it was measured on."""
    q = (tip - foot) / 5.45
    a, t, w = 2.7 * q, 1.05 * q, 1.45 * q                      # half the head's width, how thick its bars are, half the shaft's width
    d, out = t / math.sqrt(2), []
    long = a * math.sqrt(2)
    for s in (-1, 1):                                          # the right bar runs up to the tip, the left one up to the right one
        m, l = rot(z=-45 * s), long - (t if s < 0 else 0)
        c = np.array([s * a, tip - a]) + np.array([-s, 1]) * l / 2 / math.sqrt(2) + np.array([-s, -1]) * d / 2
        out.append(El((*c, r + 0.4 - 0.45), (l, t, 0.9), m, 'navy', 'south up ' + ('east' if s > 0 else 'west'), tag='arrow'))
        x0, x1, y0, y1 = w, a - d, tip - a - d, tip - 2 * d - w + 0.02
        out.append(box(*sorted((s * x0, s * x1)), y0, y1, r - 0.4, r + STEP, 'navy', 'south down', tag='arrow'))
    out.append(box(-w, w, foot, tip - 2 * d + 0.01, r - 0.2, r + STEP, 'navy', 'south down east west', tag='arrow'))
    for e in out:
        e.true = True
    return out


# ------------------------------------------------------------------------------------------------ SR2's round body

def pod(r=9.0, lamp='sun', cap='blue', eyes=True, side='grey', belt=8, foot=0.0, ring=True, low=None, drum=None, arrow=True, hide=99, wall=False):
    """SR2's techDepositor, 1.74 m wide and 2.10 m high, round x = z = 0 on y = 0, its front to +z. A slanting plane cuts the opening out of drum and
    dome, 64 % as wide as the body; no frame round it, only the shell's own edge. The lit disc lies a third of the radius before the axis, in a grey ring.
    foot: where the drum begins (the links' bodies are round below). hide: the plates from this one round to the back are inside something else;
    wall: a slab stands through the dome."""
    k, out = r / 9.0, []
    lamp = SHOWN[lamp][max(n for n in SHOWN[lamp] if n <= 7.2 * k + 0.05)]
    low, drum = low or round(9 * k), drum or round(13 * k)
    w, inner = r * HALF, 0.62 * r * HALF
    climb = min(3.55 * k, drum - low - 0.3 * k)

    def leaf(m, o, u0, u1, v0, v1, tag='drum', back=0.0, thick=0.2, faces='south', turn=0.0, down=0.0):
        v0 -= down                                             # how far it reaches down behind the piece below
        e = El(o + m @ np.array([(u0 + u1) / 2, (v0 + v1) / 2, -back - thick / 2]), (u1 - u0 + 2 * MEET, v1 - v0 + (2 * MEET if v0 else 0), thick), m @ rot(z=turn) if turn else m, 'white', faces, tag=tag)
        e.true = True
        out.append(e)
        return e

    def sided(s, a, b):                                        # from a to b towards the body's side, on the right or the left
        return (a, b) if s > 0 else (-b, -a)

    for n in range(N):
        s = n if n <= N // 2 else n - N
        m, a = rot(y=360 / N * s), abs(s)
        if a >= hide:
            continue
        o = m @ np.array([0, 0, r])
        if a == 0:
            leaf(m, o, -w, w, foot, low, thick=0.6, faces='south up')
            for i, f in ((-1, 'west'), (1, 'east')):           # the plates beside it end a step lower: without these one looks through that step
                leaf(m, o, *sided(i, w - 0.3, w), low - STEP - 0.1, low - 0.01, 'drum', 0.01, 0.58, f)
        elif a == 1:                                           # the opening's lower edge climbs across this plate
            leaf(m, o, -w, w, foot, *((low - STEP, 'drum', 0.0, 0.6, 'south up') if low - foot > 1 else (low,)))
            end = ' west' if s > 0 else ' east'                # the steps' own ends: without them one looks past them, from the side, between them and the bar behind
            for i in (1, 2, 3, 4):
                u, v = (w * (i / 2 - 1), i / 4) if i < 4 else (w - 0.15, 1 - 0.075 / w)
                leaf(m, o, *sided(s, u + 0.08, w + 0.47 * (i % 2)), low + climb * (i - 1) / 4, low + climb * v, 'lip', STEP * (i % 2), 0.7, 'south up' + end + ' down' * (1 - i % 2), down=0.5 * k * (i % 2))
            t = math.atan2(climb, 2 * w)
            h, long = w / 2 * math.sin(t) + 0.25, math.hypot(climb, 2 * w) + 0.7
            c = np.array([s * math.sin(t), -math.cos(t)]) * h / 2 + (0, low + climb / 2)
            e = leaf(m, o, c[0] - long / 2, c[0] + long / 2, c[1] - h / 2, c[1] + h / 2, 'lip', 2 * STEP, 1.8 * k, 'south up', math.degrees(t) * s)
            e.h[:2] = long / 2, h / 2
        elif a == 2:
            leaf(m, o, -w, w, foot, low + climb, thick=0.6, faces='south up')
            leaf(m, o, *sided(s, -inner, w + 0.47), low + climb, drum + 0.5 * k, 'lip', STEP, 0.65 * k, 'south ' + ('west' if s > 0 else 'east'), down=0.3 * k)
        else:
            leaf(m, o, -w, w, foot, drum)
    line = [(r, float(drum))]
    for lean, long in RINGS:
        line.append((line[-1][0] - k * long * math.sin(math.radians(lean)), line[-1][1] + k * long * math.cos(math.radians(lean))))
    for i, ((r0, y0), (r1, y1)) in enumerate(zip(line, line[1:])):
        for n in range(N):
            s = n if n <= N // 2 else n - N
            q, a, u = rot(y=360 / N * s), abs(s), r0 * HALF
            m, o, long = q @ rot(x=-RINGS[i][0]), q @ np.array([0, y0, r0]), RINGS[i][1] * k
            if i < 2 and a < 2 or a >= hide or wall and i > 1 and a > 3:
                continue                                       # the opening, and what stands inside something else
            if i < 2 and a == 2:
                leaf(m, o, *sided(s, -inner - max(0.2 * k, STEP) - 0.25 * k * i, u), 0, long, 'ring', thick=(0.65, 1.0)[i] * k, faces='south ' + ('west' if s > 0 else 'east'))
            elif i == 2 and a < 2:                             # the visor
                leaf(m, o, -u, u, 0, long, 'ring', thick=0.5 * k, faces='south down')
            else:
                leaf(m, o, -u, u, 0, long, 'ring')
    rr, y = line[-1]
    out += lathe([(rr + 0.1 * k, y - 0.08 * k), (0, y + 0.3 * k)], N if k > 0.7 else 8, cap, 101.25 if wall else 360, 'cap')
    # inside: the floor, the walls beside it and the ceiling run straight back to a dark board
    r1, y1, r2, y2 = *line[1], *line[2]
    at = lambda rad: ((rad - inner) * math.sqrt(0.5), (rad + inner) * math.sqrt(0.5))      # the opening's side on the plates at 45 degrees
    corner = [(w, low, r)]
    x, z = at(r - STEP)                                        # behind the lip, which lies that much deeper than the shell: no end pokes through it
    corner += [(x - 0.05 * k, low + climb + 0.45 * k, z), (at(r1)[0], y1, at(r1)[1]), (at(r2)[0] - 0.35 * k, y2 + 0.1 * k, at(r2)[1] - 0.5 * k)]
    disc = 3.4 * k
    corner[3:] = [tuple(np.array(corner[2]) + (np.array(corner[3]) - corner[2]) * i / 3 + (0.1 * (i < 3), 0, 0)) for i in (1, 2, 3)]      # a hair of a bulge, so no two boards lie in one plane
    for (xa, ya, za), (xb, yb, zb) in zip(corner, corner[1:]):
        for s in (-1, 1):
            d, t = math.hypot(xb - xa, yb - ya), math.degrees(math.atan2(yb - ya, xb - xa))
            front, back = min(za, zb) - 0.12, disc - 0.2          # its back end stands behind the dark board's face
            m = rot(z=t if s > 0 else 180 - t)                 # its x along the edge, its face to the opening's middle
            c = np.array([s * (xa + xb) / 2, (ya + yb) / 2, (front + back) / 2]) - (m @ np.array([0, 0.1 * s, 0]))
            out.append(El(c, (d + 0.1 * k, 0.2, front - back), m, 'bowl', 'up' if s > 0 else 'down', tag='bowl'))
            out[-1].true = True
    out.append(box(-w, w, low - 0.2, low, disc, r - 0.6, 'bowl', 'up', tag='bowl'))
    out[-1].true = True
    out += lathe([(disc * 0.7, y2 + 0.08 * k + (r2 - 0.25 * k - disc * 0.7) * 0.11), (r2 - 0.25 * k, y2 + 0.08 * k)], N, 'bowl', 46, 'bowl')
    yc = low + 5.0 * k
    for half, a, b in ((5.7, low - 0.2, y2 - 0.2 * k), (4.3, y2 - 0.2 * k, y2 + 0.9 * k)):
        out.append(box(-half * k, half * k, a, b, disc - 0.4, disc, 'recess', 'south', tag='board'))
        out[-1].true = True
    if ring:
        out += turned(lathe([(4.9 * k, disc - 0.1), (4.2 * k, disc + 0.9 * k), (3.4 * k, disc + 0.25 * k)], 12, 'grey', tag='torus'), rot(x=90), (0, yc, 0))
    size = len(lamp) / 2
    out.append(box(-size, size, yc - size, yc + size, disc, disc + 0.3, 'lime', 'south', tag='lamp'))
    if arrow:
        out += arrow_up(r, min(belt, low) - 0.55)
    see = []
    for s in (-1, 1) if eyes else ():
        q = rot(y=45 * s)
        m, p = q @ rot(x=-RINGS[2][0]), line[2]
        d = 2 if k > 0.7 else 1
        see.append(El(q @ np.array([0, p[1], p[0]]) + m @ np.array([-0.5 * s * k, 0.55 * d, 0.0]), (d, d, 0.8), m, 'green', 'south up down east west'))

    def stuff(Q, M, tags, mat):
        x, y, z = Q.T
        d = (tags == 'drum') & (np.abs(M[:, 1]) < 0.5)
        turn = np.round(np.arctan2(M[:, 0], M[:, 2]) / (2 * math.pi / N))
        t, n = turn * 2 * math.pi / N, max(round(2 * w), 1)
        u = np.clip(np.floor(x * np.cos(t) - z * np.sin(t) + n / 2 + 1e-3), 0, n - 1)
        c, h = np.abs(n * turn + u + 0.5 - n / 2), np.floor(y + 1e-3)
        mat[d & (h >= 1) & (h < belt)] = 'blue'
        for at_, at_u, high in ((2, 0, 1), (2, 1, 1), (-1, 2, 1), (5, 1, 2), (-6, 2, 1), (-3, 0, 1), (7, 3, 1)):   # worn at the upper edge
            mat[d & (h >= belt - high) & (h < belt) & (turn == at_) & (u == at_u)] = 'white'
        t1 = np.sign(x) * 2 * math.pi / N
        mat[(tags == 'lip') & (M[:, 1] > 0.5) & (r - x * np.sin(t1) - z * np.cos(t1) > 1.15)] = 'bowl'
        shell = np.isin(tags, ('drum', 'ring')) & (np.abs(turn) >= N // 4 - 1) & (np.abs(turn) <= N // 4 + 1)
        arch = 5.1 * k
        mat[shell & (y >= 1) & (np.abs(z) < arch) & (y < 10.4 * k + np.sqrt(np.maximum(arch ** 2 - z ** 2, 0)))] = side
        b = tags == 'board'
        mat[b & (np.hypot(x, y - yc) < 3.6 * k)] = 'dark'
        L = tags == 'lamp'
        if L.any():
            wide = len(lamp)
            i, j = np.clip(np.floor(x[L] + size).astype(int), 0, wide - 1), np.clip(np.floor(yc + size - y[L]).astype(int), 0, wide - 1)
            mat[L] = np.where(np.array([list(q) for q in lamp])[j, i] == '#', 'lime', 'dark')
        return mat
    return Group(out, stuff, see)


# ------------------------------------------------------------------------------------------------ the slab with the screen, and what stands behind it

def card(mat, g, ax, h, top):
    """A screen's light card, 8 texels wide, with the dark square for the icon over the place for the count: ax 0 1 2 .. from its middle outwards, h up from its lower edge."""
    on = g & (ax <= 3) & (h >= 0) & (h <= top) & ~((ax == 3) & ((h == 0) | (h == top)))
    mat[on] = 'card'
    mat[on & (ax <= 2) & (h >= top - 6) & (h < top) & ~((ax == 2) & ((h == top - 6) | (h == top - 1)))] = 'icon'


def slab(z=1.5, y0=3, y1=40, w=8, deep=5, glass=(22, 35), low=23, bars=None):
    """SR2's techDisplay1x1, 1.50 m wide and 3.58 m high: two studs under its round upper corners, the screen sunk 1 px in, its lower corners round."""
    a, out = w - 2, []
    for s, f in ((-1, 'west'), (1, 'east')):
        i = 'east' if s < 0 else 'west'
        out += [box(*sorted((s * w, s * a)), y0, glass[0], z - deep, z, 'white', f'south north {f}', tag='slab'),
                box(*sorted((s * w, s * a)), glass[0], y1 - 2, z - deep, z, 'white', f'south north {f} {i} up', tag='slab')]
        c = np.array([s * a, glass[0], z - 0.6 - STEP / 2])    # the screen's round lower corner
        n = np.array([-s, 1, 0]) / math.sqrt(2)
        out.append(El(c + n * (2.5 / math.sqrt(2) - 1.1), (slant(2.5), 2.2, 1.2 - STEP), rot(z=45 * s), 'white', 'south up', tag='slab'))
        out[-1].true = True
        out.append(box(*sorted((s * 4, s * 6)), y1 - 5, y1 - 3, z, z + 0.6, 'white', 'south up down east west', tag='stud'))
    out += [e for e in plate(w, y0, y1, z - deep, z, high=2, faces='south north', tag='slab') if abs(e.m[0, 0]) < 0.99]
    out += [box(-a, a, glass[1], y1, z - deep, z, 'white', 'south north up down east west', tag='slab'), box(-a + 1, a - 1, glass[1] - 1, glass[1], z - 1, z, 'white', 'south down east west', tag='slab'),
            box(-a, a, glass[0], glass[1], z - 2, z - 1, 'recess', 'south', tag='glass'), box(-a, a, y0, glass[0], z - 2, z, 'white', 'south up', tag='slab'),
            box(-a, a, y0, glass[1], z - deep, z - deep + 1, 'white', 'north', tag='slab')]

    def stuff(Q, M, tags, mat):
        x, y = np.floor(Q[:, 0] + 1e-4), np.floor(Q[:, 1] + 1e-4)
        ax = np.where(x < 0, -x - 1, x)                        # 0 1 2 .. from the middle outwards
        up = y - (y1 - 6)                                      # 0 .. 3: the groove round a stud
        mat[(tags == 'slab') & (M[:, 2] > 0.9) & (ax >= 3) & (ax <= 6) & (up >= 0) & (up <= 3) & ~(((ax == 3) | (ax == 6)) & ((up == 0) | (up == 3)))] = 'groove'
        g = tags == 'glass'
        if low:
            h = y - low
            card(mat, g, ax, h, 10 if bars is None else 9)
            if bars is not None:
                p = g & (h == -1) & (ax <= 2)
                mat[p] = np.where(x[p] < -3 + 2 * bars, 'yellow', 'slot')
        return mat
    return Group(out, stuff)


def hump(z=-3.5, w=5.5, y1=37, low=0.0):
    """What thickens the slab's back downwards. low: how much deeper its steps lie, for one that crosses another."""
    a, b = 18 - low, 29 - low
    out = [box(-w, w, 0, a, z - 1.7, z, 'grey', 'east west', tag='hump'), box(-w, w, a, y1, z - 1.7, z, 'grey', 'east west up', tag='hump'), box(-w, w, 0, b, z - 4.3, z - 1.7, 'grey', 'east west up', tag='hump'), box(-w, w, 0, a, z - 6.5, z - 4.3, 'grey', 'east west north up', tag='hump')]
    for q, ((ya, za), (yb, zb)) in enumerate((((a, z - 6.5), (b, z - 4.3)), ((b, z - 4.3), (y1, z - 1.7)))):
        t, long = math.degrees(math.atan2(zb - za, yb - ya)), math.hypot(zb - za, yb - ya)
        m = rot(x=t)
        out.append(El(np.array([0, (ya + yb) / 2, (za + zb) / 2]) + m @ np.array([0, 0, 1.3]), (2 * w - 2 * STEP * (1 + q), long, 2.6), m, 'grey', 'north east west', tag='hump'))
        out[-1].true = True
    return Group(out)


def tank(z=-7.4, r=4.4, y1=35):
    """The feeder's tank behind its slab. It is round all the way: between the two one sees its front from the side."""
    out = lathe([(r, 0), (r, 10), (r - 0.02, 29), (r - 0.04, y1 - 0.8), (0, y1)], 8, ('grey', 'navy', 'grey', 'grey'), tag='tank')
    return Group(out).put(z=z, yaw=180)


def clamp(z, reach=None, y=24):
    """The ring that holds the corral's post at z, with an arm forward to reach."""
    return Group([box(-4, 4, y, y + 3, z - 4, z + 4, 'white', tag='clamp')] + ([box(-3, 3, y - 2, y + 5, z + 4, reach, 'grey', 'up down east west south', tag='clamp')] if reach else []))


def lamp_post(tier):
    """SR2's techActivator01, 0.55 m wide and 1.58 m high: blue foot, three bars that show the level, white neck, blue ring, yellow button."""
    out = lathe([(2.85, 0), (2.85, 2)], 8, 'blue', tag='post') + lathe([(2.75, 2), (2.75, 8)], 8, 'citrus', tag='bars')
    out += lathe([(2.75, 7.9), (2.95, 8.1), (2.95, 11.6)], 8, 'white', tag='post') + lathe([(2.95, 11.5), (3.3, 12), (3.3, 14), (2, 14.6)], 8, 'blue', tag='post') + knob(14, 16.2, 2.1, 'citrus', 'button')

    def stuff(Q, M, tags, mat):
        y, b = np.floor(Q[:, 1] + 1e-3), tags == 'bars'
        mat[b] = 'navy'
        for i in range(3):
            mat[b & (y == 2 + 2 * i)] = 'citrus' if i < tier else 'slot'
        mat[(tags == 'post') & (y < 1)] = 'white'
        return mat
    return Group(out, stuff)


# ------------------------------------------------------------------------------------------------ the machines

def name_of(base, tier):
    return base + ('' if tier == 1 else f'_lv{tier}')


def button(y, z, lean=42, r=2.9):
    k = r / 2.9
    return knob(-1.6 * k, 1.1 * k, r, 'blue', 'ring', lean, (0, y, z)) + knob(0.8 * k, 2.1 * k, 2.1 * k, 'yellow', 'button', lean, (0, y, z))


def feeder(tier=1):
    # the pipe beside the slab, from its shoulder down to the body's side
    x, z = 9.7, -3.0
    pipe = [box(x - 1.2, x + 1.2, 17.5, 28.5, z - 1.2, z + 1.2, 'grey', 'north south east west', tag='pipe')]
    for a, b in ((16.2, 18), (18, 19.5), (26.5, 28), (28, 29.8)):
        g = 1.9 if a in (16.2, 28) else 1.6
        pipe.append(box(x - g, x + g, a, b, z - g, z + g, 'white', tag='collar'))
    pipe.append(box(7.9, x + 1.5, 22, 23, z - 1.5, z + 1.5, 'white', 'up down north south east', tag='collar'))
    for y0, s in ((29.8, 1), (16.2, -1)):                      # quarter bends towards the slab above and the body below
        for a, d in ((22.5, 0.0), (67.5, STEP)):
            t = math.radians(a)
            c = np.array([x - 2.4 * (1 - math.cos(t)), y0 + s * 2.4 * math.sin(t), z])
            pipe.append(El(c, (2.4 - 2 * d, 2.9, 2.4 - 2 * d), rot(z=a * s), 'grey', 'south north east west' + (' up' if s > 0 and d else ''), tag='pipe'))   # its last end shows behind the slab
    for e in pipe:
        e.true = True

    def bands(Q, M, tags, mat):
        y = np.floor(Q[:, 1])
        mat[(tags == 'pipe') & (((y >= 19) & (y < 27)) | (y >= 31) | (y < 15))] = 'navy'
        return mat
    g = [pod(lamp='leaf', hide=8, wall=True), slab(bars=tier, low=24), tank(), clamp(-15), Group(pipe, bands), Group(button(20.3, 4.6))]
    return Machine(name_of('auto_feeder_tower', tier), [q.put(8, 0, 7) for q in g])


def collector(tier=1, twin=False):
    one = lambda low=0.0: [pod(hide=7, wall=True), slab(), hump(low=low)]
    if twin:
        g = [q.put(-1, 0, 7) for q in one()] + [q.put(17, 0, 7) for q in one()]
        g += [lamp_post(tier).put(8, 0, 13), clamp(-8, -1).put(8), Group([box(0, 16, 22.2, 28.8, -2.6, 1.4, 'grey', 'up down north south east west', tag='clamp')]).put()]
    else:
        g = [q.put(8, 0, 7) for q in one()] + [q.put(0, 0, 7).put(8, yaw=90, at=(0, -8)) for q in one(STEP)]
        g += [lamp_post(tier).put(19, 0, 3), clamp(-8).put(8)]
        m = rot(y=45)                                          # closes the corner between the two slabs
        g.append(Group([El(np.array([17.6, y, 1.7]), (5, h, 5), m, 'grey', f, tag='spine') for y, h, f in ((10, 20, 'south north east west'), (28.5, 17, 'south north east west up'))]).put())
    return Machine(name_of('plort_collector_twin_tower' if twin else 'plort_collector_tower', tier), g)


def speaker(y, z, r, cone):
    """A speaker: a dark ring round a painted cone whose front is at z; the renderer lets the cone beat."""
    w, n = 2 * r * math.tan(math.pi / 8), len(cone)
    out = [El((0, y, z - 1.0 - 0.2 * i), (w, 2 * r, 1.6), rot(z=a), 'navy', 'south north up down', tag='ring') for i, a in enumerate((0, 90, 45, 135))]
    out.append(box(-n / 2, n / 2, y - n / 2, y + n / 2, z - 0.9, z, 'cream', 'south up down east west', tag='cone'))
    for e in out:
        e.true = True

    def stuff(Q, M, tags, mat):
        c = (tags == 'cone') & (M[:, 2] > 0.9)
        if c.any():
            i, j = np.clip(np.floor(Q[c, 0] + n / 2 + 1e-3).astype(int), 0, n - 1), np.clip(np.floor(y + n / 2 - Q[c, 1] + 1e-3).astype(int), 0, n - 1)
            mat[c] = np.array([{'.': 'navy', 'c': 'cream', 'd': 'recess', 'D': 'dark'}[q] for q in ''.join(cone)], object)[j * n + i]
        return mat
    return Group(out, stuff)


BIG, SMALL = ('.ccc.', 'cdddc', 'cdDdc', 'cdddc', '.ccc.'), ('ccc', 'cDc', 'ccc')        # the music box's two speaker cones


def music(tier=1):
    y, w = 26, 5.0                                             # the middle of its round lower half
    out = plate(w, y - 5, 37, 3, 7, low=2.93, high=2, faces='south north', ends='up down', tag='shield')
    out += turned(knob(36.8, 38.4, 1.8, 'white', 'dome'), np.eye(3), (0, 0, 5))
    out.append(box(-4, 4, 27, 35, 7, 7.6, 'blue', 'south up down east west', tag='board'))

    def rivets(Q, M, tags, mat):
        b = (tags == 'board') & (M[:, 2] > 0.9)
        mat[b & (np.abs(Q[:, 0]) > 3 - 1e-3) & (np.abs(Q[:, 1] - 31) > 3 - 1e-3)] = 'white'
        return mat
    g = [Group(out, rivets), speaker(31, 9, 3.6, BIG), speaker(24.4, 8.6, 2.4, SMALL)]
    for s in (-1, 1):                                          # SR2's two light strips, stadium-shaped, each turned to its own side: a third of their light for each level
        lights = [box(-1.5, 1.5, 3.5 + 9 * k, 12.5 + 9 * k, 1.5, 1.7, 'citrus' if k < tier else 'cream', 'south', tag='light') for k in range(3)]
        e = plate(3, 0.6, 33.6, -1.5, 1.5, low=1.75, high=1.75, faces='south north', ends='up down', tag='strip') + lights
        g.append(Group(e).put(s * 4.4, 0, -0.6, 45 * s))

    def rings(Q, M, tags, mat):
        y = np.floor(Q[:, 1])
        mat[(y < 3) | ((y >= 9) & (y < 11)) | ((y >= 13) & (y < 15))] = 'navy'
        mat[((y >= 4) & (y < 6)) | ((y >= 17) & (y < 19))] = 'cream'
        return mat
    g += [Group(lathe([(3.4, 0), (2.5, 3), (2.5, 28.1)], 8, 'grey', tag='post'), rings).put(z=-2.5), Group([box(-3, 3, 28, 31, -6, 3, 'grey', 'up down east west', tag='clamp'), box(-4, 4, 28, 31, -14, -6, 'white', tag='clamp')])]
    return Machine(name_of('slime_music_box_tower', tier), [q.put(8, 0, 2) for q in g])


# ------------------------------------------------------------------------------------------------ one body in one cell

def intake():
    return Machine('plort_intake', [pod().put(8, 0, 8)])


def garden():
    p = pod(9, 'hoop')
    m = rot(x=-RINGS[2][0])                                    # on the visor, between the lamps, the renderer writes how many beds are planted
    y, z = 13 + 3 * math.cos(math.radians(12)) + 2.6 * math.cos(math.radians(31)), 9 - 3 * math.sin(math.radians(12)) - 2.6 * math.sin(math.radians(31))
    p.els.append(El(np.array([0, y, z]) + m @ np.array([0, 1.75, 0]), (6, 3, 0.6), m, 'dark', 'south up east west', tag='label'))
    p.els[-1].true = True
    return Machine('garden_dome', [p.put(8, 5, 8), Group(lathe([(6.6, 0), (6.6, 4), (8.6, 5.2)], N, 'grey', tag='plinth')).put(8, 0, 8)])


def harvester():
    def shown(Q, M, tags, mat):
        x, h = np.floor(Q[:, 0] + 1e-3), np.floor(Q[:, 1] + 1e-3) - 5
        f, ax = (M[:, 2] > 0.9) & (tags != 'corner'), np.where(x < 0, -x - 1, x)
        mat[f & (ax < 6) & (h >= 0) & (h < 12) & (ax + np.abs(h - 5.5) < 10)] = 'recess'
        card(mat, f, ax, h - 1, 9)
        return mat
    back = Group(bare(plate(7, 4, 18, 5.2, 9.9, low=2, high=2, faces='south north', ends='up down', tag='back')), shown).put(yaw=180)
    leaves = [box(-0.5, 0.5, 20.8, 24, -0.5, 0.5, 'leaf', 'north south east west')]
    leaves += [El((s * 2.2, 24.0, 0), (4, 1, 3), rot(z=24 * s), 'leaf', tag='leaf') for s in (-1, 1)]
    plinth = Group(lathe([(6.6, 0), (6.6, 4), (8.6, 5.2)], N, 'grey', tag='plinth')).put(8, 0, 8)      # the garden's rail stands 5 px into its block
    return Machine('harvester', [q.put(8, 5, 8) for q in (pod(cap='navy'), back, Group(leaves))] + [plinth])


def price_sign():
    """The slab's upper part alone."""
    a, out = 6, []
    for s, f in ((-1, 'west east'), (1, 'east west')):
        out += [box(*sorted((s * 8, s * a)), 2, 14, 0, 3, 'white', f'south north {f}', tag='slab')]
        c, n = np.array([s * a, 2, 1.9]), np.array([-s, 1, 0]) / math.sqrt(2)
        out.append(El(c + n * (2.5 / math.sqrt(2) - 1.1), (slant(2.5), 2.2, 1.0), rot(z=45 * s), 'white', 'south up', tag='slab'))
        out[-1].true = True
    out += [e for e in plate(8, 0, 16, 0, 3, low=2, high=2, faces='south north', ends='up down', tag='slab') if abs(e.m[0, 0]) < 0.99]
    out += [box(-a, a, 14, 16, 0, 3, 'white', 'south north up down', tag='slab'), box(-a, a, 0, 2, 0, 3, 'white', 'south north up down', tag='foot'),
            box(-a, a, 2, 14, 1, 2, 'recess', 'south', tag='glass'), box(-a, a, 2, 14, 0, 1, 'white', 'north', tag='slab')]

    def stuff(Q, M, tags, mat):
        mat[(M[:, 2] > 0.9) & (tags == 'foot') & (np.abs(Q[:, 0]) < 5)] = 'blue'
        mat[(M[:, 2] > 0.9) & (Q[:, 1] > 14) & (np.abs(np.abs(Q[:, 0]) - 5) < 1)] = 'groove'       # SR2's two studs
        return mat
    return Machine('plort_price_sign', [Group(out, stuff).put(8)])


def small(name):
    """What stands where there is no room above: the body alone, as high as the cell."""
    if name == 'slime_music_box':
        out = plate(5, 0, 16, 3, 7, low=2.93, high=2, faces='south north', ends='up down', tag='shield') + [box(-4, 4, 6, 14, 7, 7.6, 'blue', 'south up down east west', tag='board')]
        return Machine(name, [q.put(8) for q in (Group(out), speaker(10, 9, 3.6, BIG), speaker(3.4, 8.6, 2.4, SMALL))])
    return Machine(name, [pod(6.7, 'leaf' if name == 'auto_feeder' else 'sun', cap='yellow' if name == 'auto_feeder' else 'blue').put(8, 0, 8)])


# ------------------------------------------------------------------------------------------------ the two links

def egg(r, **more):
    """The refinery's body: SR2 rounds it off below, too. Its lowest point is at y = 0."""
    p = pod(r, foot=1.07 * r, low=1.12 * r, drum=1.62 * r, belt=0, arrow=False, side='white', **more)
    p.els += lathe([(0.42 * r, 0), (0.79 * r, 0.36 * r), (0.96 * r, 0.76 * r), (r, 1.07 * r)], N, 'blue', tag='bowl_')
    for s in (-1, 1):                                          # the dark oval shield on each side
        p.els += Group(plate(0.53 * r, 0.42 * r, 2.12 * r, 0.8 * r, 1.03 * r, 'navy', 0.32 * r, 0.32 * r, ends='up down', tag='shield')).put(yaw=90 * s).els
    return p


def chimney(y, r, lean, yaw):
    """A short chimney on the shoulder: a grey collar, a navy neck, a grey lid."""
    out = [box(-1.6, 1.6, -1, 0.9, -1.6, 1.6, 'grey', 'up north south east west', tag='collar'), box(-1.1, 1.1, 0.8, 2.6, -1.1, 1.1, 'navy', 'north south east west', tag='neck')]
    out += [El((0, 3.2 - d / 2, 0), (2.6 - d, 1.4 - d, 2.6 - d), rot(y=a), 'grey', 'up north south east west', tag='lid') for a, d in ((0, 0), (45, STEP))]
    for e in out:
        e.true = True
    return turned(out, rot(y=yaw) @ rot(x=lean), rot(y=yaw) @ np.array([0, y, r]))


def cord(r, y, thick, n, front, lean, up=0.0):
    """A cable round the back, open in front of z = front, tipped up at the back; a plug on each end."""
    h = thick * 0.6
    out = [e for e in lathe([(r, y - h), (r + h, y), (r, y + h), (r - h, y), (r, y - h)], n, 'navy', tag='cable') if e.c[2] < front]
    a = max(abs(math.degrees(math.atan2(e.c[0], -e.c[2]))) for e in out) + 180 / n
    for s in (-1, 1):
        q = rot(y=(180 - a) * s)
        out.append(El(q @ np.array([0, y, r]), (thick * 1.2, thick * 1.7, thick * 1.7), q, 'navy', tag='plug'))
        out[-1].true = True
    return turned(out, rot(x=lean), (0, up, 0))


def refinery_link():
    """gadgetRefineryLink, 2.53 m wide and 3.13 m high."""
    out = lathe([(9.4, 0), (9.3, 1.2), (7.6, 2.8), (4.8, 3.2)], N, ('white', 'blue', 'blue'), tag='base')
    out += lathe([(5.2, 2.9), (4.9, 4.1), (2.6, 6.1)], N, ('navy', 'grey'), tag='stem')
    out += cord(7.5, 5.2, 1.2, N, 3.5, 16)
    g = [Group(out), egg(6.3).put(0, 5.8), Group(chimney(18.8, 4.0, 24, 145) + chimney(18.8, 4.0, 24, -145))]
    return Machine('refinery_link_shell', [q.put(yaw=180).put(8, 0, 8) for q in g])


def bud(r, z=0.0, button=None):
    """The same body where it is only 8 px wide: eight sides, two rings to the dome, the opening as wide as the front side. Its back leans on something."""
    k, w, out = r / 9.0, r * math.tan(math.pi / 8), []
    low, drum, inside = round(9 * k), round(13 * k), r - 2.0

    def leaf(m, o, half, v0, v1, tag, faces='south', thick=0.2):
        out.append(El(o + m @ np.array([0, (v0 + v1) / 2, -thick / 2]), (2 * half + 2 * MEET, v1 - v0, thick), m, 'white', faces, tag=tag))
        out[-1].true = True
    line = [(r, drum), (r - 5.2 * k * math.sin(math.radians(24)), drum + 5.2 * k * math.cos(math.radians(24)))]
    line.append((line[1][0] - 5 * k * math.sin(math.radians(56)), line[1][1] + 5 * k * math.cos(math.radians(56))))
    for s in range(-2, 3):
        q = rot(y=45 * s)
        leaf(q, q @ np.array([0, 0, r]), w, 0, drum if s else low, 'drum', 'south' if s else 'south up', 0.2 if s else r - inside)
        for i, ((r0, y0), (r1, y1)) in enumerate(zip(line, line[1:])):
            if s or i:
                leaf(q @ rot(x=-(24, 56)[i]), q @ np.array([0, y0, r0]), r0 * math.tan(math.pi / 8), 0, (5.2, 5)[i] * k, 'ring', 'south' if s else 'south down', 0.2 if s else 0.6)
    rr, y = line[2]
    rr -= 0.1
    out.append(box(-rr, rr, y - 0.5, y + 0.2, -rr, rr, 'blue', 'up south east west', tag='cap'))
    top = line[1][1]
    out += [box(-w, w, low - 0.2, top + 0.6, inside - 0.6, inside, 'recess', 'south', tag='board'), box(-1.5, 1.5, low + 0.4, low + 3.4, inside, inside + 0.3, 'lime', 'south', tag='lamp')]
    for s in (-1, 1):                                          # the opening's two side walls: upright, then leaning back with the dome's first ring
        side, m = 'west' if s > 0 else 'east', rot(x=-24)
        out.append(box(*sorted((s * w, s * (w + 0.06))), low - 0.2, drum, inside, r - 0.08, 'bowl', side, tag='bowl'))
        out.append(El(np.array([s * (w + 0.03 + STEP), drum, r]) + m @ np.array([0, 2.6 * k, -1.08]), (0.06, 5.2 * k, 2), m, 'bowl', side, tag='bowl'))
    for e in out:
        e.true = True
    see = []
    for s in (-1, 1):
        q = rot(y=45 * s)
        m = q @ rot(x=-56)
        see.append(El(q @ np.array([0, line[1][1], line[1][0]]) + m @ np.array([0, 0.55 * k * 2, 0]), (1, 1, 0.4), m, 'green', 'south up down east west'))
    pattern = SHOWN['sun'][3]

    def stuff(Q, M, tags, mat):
        x, y = Q[:, 0], np.floor(Q[:, 1] + 1e-3)
        side = np.abs(np.degrees(np.arctan2(M[:, 0], M[:, 2])))
        d = tags == 'drum'
        mat[d & (np.abs(M[:, 1]) < 0.5) & (y >= 1) & (y < round(8 * k))] = 'blue'
        mat[(d | (tags == 'ring')) & (side > 70) & (y >= 1) & (y < drum + 1)] = 'grey'
        L = tags == 'lamp'
        i, j = np.clip(np.floor(x[L] + 1.5 + 1e-3).astype(int), 0, 2), np.clip(np.floor(low + 3.4 - Q[L, 1] + 1e-3).astype(int), 0, 2)
        mat[L] = np.where(np.array([list(q) for q in pattern])[j, i] == '#', 'lime', 'dark')
        return mat
    if button:
        out += turned([box(-1.5, 1.5, -1.8, 0.8, -1.5, 1.5, 'blue', 'up north south east west', tag='ring_'), box(-1, 1, 0.8, 1.4, -1, 1, button, 'up north south east west', tag='button')], rot(x=40), (0, top + 1.6, line[1][0] - 0.6))
    return Group(out, stuff, see).put(z=z)


# ------------------------------------------------------------------------------------------------ the silo and the refinery

def silo(ports):
    """patchSilo at 3.76 px a metre: eight pillars, a white waist, a big dome; one landing more, 2.25 px more."""
    up = 2.25 * (ports - 1)
    out = lathe([(7.5, 0), (7.5, 1.4), (0, 2.3)], N, 'grey', tag='base') + lathe([(1.8, 1.8), (1.8, 6.4), (6, 11.1)], 8, ('navy', 'grey'), tag='core')
    for i in range(8):
        m = rot(y=45 * i + 22.5)
        out.append(El(m @ np.array([0, 6.3, 6.2]), (1.8, 9.8, 1.8), m, 'grey', 'south east west north', tag='strut'))
    hoop = lathe([(7.4, 4), (7.4, 5.5)], N, 'white', tag='hoop')
    for e in hoop:                                             # between the pillars one sees the far side of the hoop from inside
        e.faces = [*e.faces, 'north']
    out += hoop + lathe([(5.6, 10.6), (7.7, 11), (7.7, 13.6)], N, 'white', tag='waist') + lathe([(8, 13.5), (7.9, 14.4), (7.3, 14.7)], N, ('navy', 'white'), tag='rim')
    line = [(7.4, 14.6), (7.4, 15.4 + up)]
    for lean, long in ((17, 3.0), (39, 3.0), (60, 3.0)):
        line.append((line[-1][0] - long * math.sin(math.radians(lean)), line[-1][1] + long * math.cos(math.radians(lean))))
    out += lathe(line, N, ('white', *['navy'] * 3), tag='dome')
    r, y = line[-1]
    out += lathe([(r + 0.5, y - 0.4), (r, y + 0.7), (0, y + 1.1)], 8, 'grey', tag='cap')
    m = rot(y=45)                                              # the little chimney with its lamp
    out.append(El(m @ np.array([0, y - 0.4, 4.6]), (1.4, 3.6, 1.4), m, 'navy', 'north south east west', tag='pole'))
    out[-1].true = True
    see = [El(m @ np.array([0, y + 1.9, 4.6]), (2, 1, 2), m, 'green')]
    top = 15.4 + up

    def stuff(Q, M, tags, mat):
        x, y, z = Q.T
        ang = np.degrees(np.arctan2(x, z)) % 90 - 45           # blue print between the landings
        w = (tags == 'waist') & (np.abs(M[:, 1]) < 0.3)
        mat[w & (y < 12)] = 'blue'
        mat[w & (y > 12) & (y < 13) & (np.abs(ang) < 17) & (np.floor(ang / 5) % 4 != 0)] = 'blue'
        d = (tags == 'dome') & (np.abs(M[:, 1]) < 0.05)
        if up:
            h = top - y
            mat[d & (h > 0.4) & (h < 1.4)] = 'navy'
            mat[d & (h > 1.4) & (h < 3.4) & (ports > 2)] = 'blue'
            mat[d & (h > 1.4) & (h < 2.4) & (ports > 2) & (np.abs(ang) < 20) & (np.floor(ang / 6) % 3 > 0)] = 'cream'
            mat[d & (h > 5.4) & (h < 6.4)] = 'navy'
        return mat

    def screen(Q, M, tags, mat):
        x, y = np.floor(Q[:, 0] + 1e-4) + 0.5, np.floor(Q[:, 1] + 1e-4) + 0.5
        f, ax = (M[:, 2] > 0.9) & (tags != 'corner'), np.abs(x)
        mat[f & (ax < 3) & (y > 8) & (y < 18) & ~((ax > 2) & ((y < 9) | (y > 17)))] = 'recess'
        for low in (9, 12, 15):
            mat[f & (ax < 3) & (y > low) & (y < low + 2) & ~((ax > 2) & (y < 10))] = 'icon'
        p = tags == 'pipe'
        mat[p & (np.floor(Q[:, 1] / 2) % 3 == 0)] = 'navy'
        return mat
    g = [Group(out, stuff, see)]
    for i in range(ports):
        e = bare(plate(4, 0, 20, 4.8, 8.5, high=2, faces='south north', tag='slab')) + [box(4.3, 5.5, 2.6, 17.4, 5.6, 6.8, 'white', 'up south east west north', tag='pipe')]
        # one pipe from the dome's shoulder down beside the slab and round it into the little body
        e += [El((4.0, 16.7, 5.1), (1.0, 1.0, 3.2), rot(y=38), 'white', 'up down east west', tag='bend'), El((4.1, 3.3, 7.6), (1.0, 1.0, 3.6), rot(y=-28), 'white', 'up south east west', tag='bend')]
        for q in e[-3:]:
            q.true = True
        land = Group(e, screen)
        for q in (land, bud(3.75, 8.4, 'lime')):
            g.append(q.put(y=-STEP * (i % 2), yaw=180 - 90 * i))
    return Machine(f'silo_p{ports}', [q.put(8, 0, 8) for q in g])


def refinery_body():
    """refinery at 6.25 px a metre, its heights as in SR2: a stand 5.9 px high, in it a dish, on five feet the ball, 38.4 px wide, its cap at 48 px. Only the
    stand and the dish are narrower than SR2's 60 px: they end where the three blocks end. SR2's stand is round in front and square behind."""
    n = 24
    out = [e for e in lathe([(23.4, 0), (23.4, 5.9), (22.3, 6.02)], n, 'grey', tag='stand') if e.c[2] > 1]
    z = 23.4 * math.tan(math.pi / n)                           # where the round half ends
    out += [box(-23.4, 23.4, 0.02, 5.9, -23.6, z, 'grey', 'up north east west', tag='stand')]
    for a in (-60, -29.4, 29.4, 60):                           # the bolts that hold it down
        q = rot(y=a)
        out.append(El(q @ np.array([0, 0.85, 24.1]), (5, 1.7, 2.8), q, 'grey', 'south east west up', tag='bolt'))
        for t, h in ((0, 0.0), (45, STEP)):
            out.append(El(q @ np.array([0, 2.75 - h / 2, 23.9]), (2.4 - h, 2.2 - h, 2.4 - h), q @ rot(y=t), 'grey', 'north south east west up', tag='bolt'))
    out += lathe([(22.6, 5.9), (22.6, 7.4), (21.4, 8.7), (19.9, 8.9), (19.5, 6.6), (0, 8.7)], n, ('blue', 'blue', 'blue', 'white', 'grey'), tag='dish')
    ball = lambda a: (19.2 * math.cos(math.radians(a)), 27.9 + 19.2 * math.sin(math.radians(a)))
    out += lathe([(0, 9.7), (8.5, 10.7)], 12, 'navy', tag='ball')          # closed below, too: one may look up at it from a lower place
    out += lathe([ball(a) for a in (-64, -43, -25, -11)], n, 'navy', tag='ball') + lathe([(18.6, 24.1), (19.9, 24.6), (19.9, 28.7)], n, 'white', tag='belt')
    out += lathe([(19.7, 28.6), (20.6, 29.3), (20.4, 30.3), (18.7, 31.2)], n, ('navy', 'navy', 'white'), tag='hoop')
    out += lathe([(18.9, 31.1), ball(29), ball(47), ball(64), ball(79)], n, 'navy', tag='ball') + knob(46.6, 47.7, 3.5, 'grey', 'cap')
    for a in (0, 72, 144, 216, 288):                           # the round feet it rests on; the one in front lies lower, under the opening
        part = lathe([(5.3, 6.6), (5.0, 10.4), (3.4, 12.8), (0, 13.9)], 8, 'grey', tag='foot')
        out += Group(part).put(y=0 if a else -3.6, z=15.3).put(yaw=a).els
    out += cord(22.0, 0, 1.5, n, 13.4, 16.7, 14.6)
    for s in (-1, 1):                                          # the two legs in front, from the belt down to the dish
        q = rot(y=45 * s)
        out.append(El(q @ np.array([0, 18.7, 21.2]), (2.4, 19.6, 2.4), q @ rot(x=-1.6), 'grey', 'north south east west', tag='leg'))
        out.append(El(q @ np.array([0, 9.0, 21.4]), (3.8, 3.6, 3.4), q, 'navy', 'north south east west up', tag='shoe'))
    for lean in (21, -22):                                     # two round lids at the back
        out += turned(lathe([(4.8, -0.8), (4.6, 0.5), (0, 1.1)], 8, 'grey', tag='lid'), rot(x=lean - 90), rot(x=-lean) @ np.array([0, 0, -19.2]) + (0, 27.9, 0))

    def stuff(Q, M, tags, mat):
        x, y, z = Q.T
        ang = np.degrees(np.arctan2(x, z))
        k = np.round(ang / 15)                                 # which plate, and where on it: px to its right, px over its lower edge
        t = np.radians(15 * k)
        u = np.floor(x * np.cos(t) - z * np.sin(t) + 2.5 + 1e-3)
        row = np.floor(28.7 - y - 1e-3)
        for at, print_ in ((-2, ('..#..', '.#.#.', '#####')), (2, ('.###.', '.....', '#####'))):       # a warning sign and two lines of print
            for i, line in enumerate(print_):
                for j, c in enumerate(line):
                    if c == '#':
                        mat[(tags == 'belt') & (k == at) & (u == j) & (row == i + 1)] = 'blue'
        r = np.hypot(x, z)
        for at, a0, a1, deep in ((-10, 1, 3, 0), (-7, 2, 4, 1), (-5, 1, 2, 0), (-1, 0, 2, 1), (1, 3, 4, 0), (5, 0, 3, 0), (8, 2, 3, 0), (10, 1, 4, 1), (12, 2, 4, 0)):
            rim = (r > 21.45) & (M[:, 1] > 0.2) if deep else (r <= 21.45) & (y > 8.6)
            mat[(tags == 'dish') & (mat == 'blue') & (k == at) & (u >= a0) & (u < a1) & rim] = 'white'     # worn at the edge; none where a leg's shoe stands (-3, 3): it would leave a thin line of it
        for at, y0, rows in ((-5, 33.1, ('.##..', '#####')), (-1, 33.1, ('..#..', '.###.')), (3, 33.1, ('.....', '###..')), (6, 34.1, ('...#.', '.###.', '..###')), (10, 33.1, ('.#...', '####.')),
                             (-9, 34.1, ('...#.', '..##.', '..#..')), (-3, 24.1, ('.###.', '..##.')), (4, 24.1, ('.##..', '###..')), (9, 24.1, ('..###', '...#.'))):
            for i, line in enumerate(rows):                    # the paint worn off beside the belt
                for j, c in enumerate(line):
                    if c == '#':
                        mat[(tags == 'ball') & (k == at) & (u == j) & (y < y0 - i) & (y >= y0 - i - 1)] = 'grey'
        mat[(tags == 'leg') & (y > 21)] = 'white'
        mat[(tags == 'foot') & (np.abs(M[:, 1]) < 0.3) & (np.abs(y - np.where(np.abs(ang) < 36, 6.0, 9.6)) < 0.55)] = 'navy'
        return mat
    port = egg(5.46)
    m = rot(x=14)                                              # it leans out at the top
    for e in port.els + port.eyes:
        e.c, e.m = m @ e.c, m @ e.m
        if getattr(e, 'top', None) is not None:
            e.top = m @ e.top
    look = port.stuff
    port.stuff = lambda Q, M, tags, mat: look(Q @ m, M @ m, tags, mat)
    return Machine('refinery_formed_body', [q.put(8, 0, 8) for q in (Group(out, stuff), port.put(0, 12.7, 14.6))])


def refinery_chimneys():
    """The three chimneys, in the cell above: a little larger than SR2's, so that the refinery stays as high as it has always been, 3.5 blocks."""
    out, places, k, more = [], [], 1.15, 2.3
    for yaw in (0, 120, 240):
        m, at = rot(y=yaw) @ rot(x=25), rot(y=yaw) @ np.array([0, 9.85, 11.3])
        part = lathe([(4.9 * k, -4), (4.4 * k, 1.3 * k), (3.3 * k, 1.45 * k)], 8, 'grey', tag='collar') + lathe([(3.4 * k, 1.35 * k), (3.4 * k, 5.6 * k + more)], 8, 'navy', tag='neck')
        part += lathe([(3.4 * k, 5.5 * k + more), (3.9 * k, 6 * k + more), (3.9 * k, 9.4 * k + more), (0, 9.82 * k + more)], 8, 'grey', tag='lid')
        out += turned(part, m, at)
        places.append((m, at))

    def stuff(Q, M, tags, mat):
        up = np.full(len(Q), 99.0)
        for m, at in places:
            L = (Q - at) @ m
            near = np.hypot(L[:, 0], L[:, 2]) < 6
            up[near] = L[near, 1]
        mat[(tags == 'neck') & (up > 4.6) & (up < 6.7)] = 'lime'
        return mat
    return Machine('refinery_formed_chimneys', [Group(out, stuff).put(8, 0, 8)])


def cubes():
    """The blocks the refinery is put together from: full cubes in its colours."""
    c = {k: RAMPS[k][0] for k in RAMPS}
    rgb = lambda name, i: np.array([*np.round(255 * np.array(c[name][i])), 255]).astype(np.uint8)
    yy, xx = np.mgrid[0:16, 0:16]

    def fill(a, x0, x1, y0, y1, name, i):
        a[y0:y1 + 1, x0:x1 + 1] = rgb(name, i)

    def grain(a, where, name, i, seed):                        # soft patches of the next tone, two to six px each
        r = np.random.default_rng(seed)
        for _ in range(9):
            x, y, w, h = r.integers(0, 15), r.integers(0, 15), r.integers(2, 4), r.integers(1, 3)
            p = where & (xx >= x) & (xx < x + w) & (yy >= y) & (yy < y + h)
            a[p] = rgb(name, i)

    def frame(a, name, i):                                     # lit from the upper left
        fill(a, 0, 15, 15, 15, name, i - 2)
        fill(a, 15, 15, 0, 15, name, i - 2)
        fill(a, 0, 15, 0, 0, name, i + 2)
        fill(a, 0, 0, 0, 15, name, i + 2)
        a[0, 15] = a[15, 0] = rgb(name, i)

    def casing(seed):
        a = np.zeros((16, 16, 4), np.uint8)
        fill(a, 0, 15, 0, 15, 'navy', 3)
        inner = (xx > 3) & (xx < 12) & (yy > 3) & (yy < 12)
        frame(a, 'navy', 3)
        fill(a, 3, 12, 3, 12, 'navy', 2)
        fill(a, 4, 12, 4, 12, 'navy', 4)
        a[inner] = rgb('navy', 3)
        grain(a, inner, 'navy', 2, seed)
        grain(a, inner, 'navy', 4, seed + 8)
        grain(a, inner, 'navy', 2, seed + 3)
        for x in (1, 13):
            for y in (1, 13):
                fill(a, x, x + 1, y, y + 1, 'grey', 4)
                a[y, x] = rgb('grey', 5)
                a[y + 1, x + 1] = rgb('grey', 3)
        return a

    front = casing(5)
    d = np.hypot(xx - 7.5, yy - 8.5)
    for r, name, i in ((6.2, 'white', 6), (4.6, 'grey', 4), (3.7, 'dark', 1)):
        front[d < r] = rgb(name, i)
    front[(d < 6.2) & (d >= 4.6) & (xx + yy > 18)] = rgb('white', 4)
    front[(d < 4.6) & (d >= 3.7) & (xx + yy < 14)] = rgb('grey', 2)
    for x, y in ((7, 8), (8, 8), (7, 9), (8, 9), (7, 6), (8, 6), (7, 11), (8, 11), (5, 8), (5, 9), (10, 8), (10, 9)):
        front[y, x] = rgb('lime', 2)
    fill(front, 6, 9, 1, 1, 'blue', 4)
    fill(front, 3, 4, 2, 2, 'green', 2)
    fill(front, 11, 12, 2, 2, 'green', 2)

    top = np.zeros((16, 16, 4), np.uint8)
    fill(top, 0, 15, 0, 15, 'blue', 4)
    frame(top, 'blue', 4)
    fill(top, 2, 13, 2, 13, 'white', 6)
    fill(top, 3, 13, 3, 13, 'white', 4)
    floor = (xx > 2) & (xx < 13) & (yy > 2) & (yy < 13)
    top[floor] = rgb('grey', 4)
    grain(top, floor, 'grey', 3, 8)
    grain(top, floor, 'grey', 5, 21)

    side = np.zeros((16, 16, 4), np.uint8)
    fill(side, 0, 15, 0, 15, 'grey', 4)
    frame(side, 'grey', 4)
    for y, i in enumerate((6, 5, 4, 4, 3)):
        fill(side, 0, 15, y, y, 'blue', i)
    fill(side, 0, 15, 5, 5, 'white', 6)
    fill(side, 0, 15, 6, 6, 'grey', 2)
    grain(side, (yy > 6) & (yy < 15) & (xx > 0) & (xx < 15), 'grey', 3, 4)
    for y in (8, 11):
        fill(side, 4, 11, y, y, 'grey', 1)
        fill(side, 4, 11, y + 1, y + 1, 'grey', 0)
        fill(side, 4, 11, y + 2, y + 2, 'grey', 5)
    files = {f'textures/block/refinery_{n}.png': a for n, a in (('casing', casing(5)), ('terminal_front', front), ('base_top', top), ('base_side', side))}
    corner = 8.0 * np.array(np.meshgrid(*[(-1, 1)] * 3)).T.reshape(-1, 3)
    look = {'particle': 'casing', 'north': 'casing', 'south': 'terminal_front', 'east': 'casing', 'west': 'casing', 'up': 'casing', 'down': 'casing'}
    files['models/block/refinery.json'] = {'parent': 'minecraft:block/cube', 'textures': {k: f'mcslime:block/refinery_{v}' for k, v in look.items()}, 'display': poses(corner, 0, 0.4)}
    return files


def drawn():
    """The small pictures the renderers lay on the models: the X of an empty screen, the cones that beat, the frame round the silo's chosen slot."""
    def picture(w, h, rows, tones, at=(0, 0)):
        a = np.zeros((h, w, 4), np.uint8)
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c != '.':
                    a[at[1] + j, at[0] + i] = [int(tones[c][k:k + 2], 16) for k in (1, 3, 5)] + [255]
        return a
    cross = picture(16, 16, ('a..a', '.aa.', '.bb.', 'b..b'), {'a': '#d4d8e6', 'b': '#b4b9cc'}, (2, 2))
    t = baked(music())                                        # the cones exactly as the model has them, so nothing jumps when a beat begins
    cones = np.zeros((16, 16, 4), np.uint8)
    for rows, x in ((BIG, 0), (SMALL, 8)):
        n = len(rows)
        r = next(r for r in t.rects if t.els[r.cube.idx].tag == 'cone' and r.face == 'south' and r.pw == n)
        cones[:n, x:x + n] = t.rgba[r.py:r.py + n, r.px:r.px + n]
        cones[:n, x:x + n, 3] = [[255 * (c != '.') for c in row] for row in rows]
    frame = picture(12, 6, ('.aaaaaaaaaa.', *['a..........b'] * 4, '.bbbbbbbbbb.'), {'a': '#96ff50', 'b': '#60dc40'})
    return {'textures/block/device_screen_icons.png': cross, 'textures/block/music_box_speaker.png': cones, 'textures/misc/silo_select.png': frame}


MIDDLE = (0, 1, 0)                                             # the towers and the refinery are drawn by the block in their middle
#: name: (what makes it, which of its blocks draws it, how many levels it has, whether it also stands turned by 45 degrees)
BUILD = {'auto_feeder_tower': (feeder, MIDDLE, 3, True), 'plort_collector_tower': (collector, MIDDLE, 3, False), 'plort_collector_twin_tower': (lambda t=1: collector(t, True), MIDDLE, 3, False),
         'slime_music_box_tower': (music, MIDDLE, 3, True), 'plort_intake': (intake,), 'garden_dome': (garden,), 'harvester': (harvester,), 'plort_price_sign': (price_sign,),
         'refinery_link_shell': (refinery_link,),
         **{f'silo_p{k}': (lambda k=k: silo(k),) for k in (1, 2, 3, 4)}, 'refinery_formed_body': (refinery_body, MIDDLE, 1, False), 'refinery_formed_chimneys': (refinery_chimneys,),
         **{n: (lambda n=n: small(n),) for n in ('auto_feeder', 'plort_collector', 'slime_music_box')}, 'refinery_blocks': (cubes,), 'drawn': (drawn,)}


# what shows a machine as an item: (the model that only poses it, or None: its own; how far round its front is from the south; how large it is in the hand)
ITEMS = {'auto_feeder_tower': ('block/auto_feeder_item', 0, 0.25), 'plort_collector_tower': ('block/plort_collector_item', 0, 0.25), 'slime_music_box_tower': ('block/slime_music_box_item', 0, 0.25),
         'plort_intake': (None, 0, 0.4), 'garden_dome': ('item/garden_dome', 0, 0.4), 'harvester': (None, 0, 0.4), 'plort_price_sign': ('item/plort_price_sign', 0, 0.4),
         'silo_p1': (None, 180, 0.35), 'refinery_link_shell': (None, 180, 0.4)}


def baked(t):
    """Painted, and every face shows exactly as much of the picture as it is large, also those that are not whole px."""
    for e in t.els:
        e.true = True
    t.even = True
    return t.bake()


def build(n):
    """{file: what it holds} of one machine, and a line about it."""
    if n in ('refinery_blocks', 'drawn'):
        files = BUILD[n][0]()
        return files, f'{n:28s} {len(files)} files'
    make, cell, tiers, diag = (*BUILD[n], (0, 0, 0), 1, False)[:4] if len(BUILD[n]) == 1 else BUILD[n]
    files, t = {}, baked(make())
    bad, (els, faces) = K.flicker(t.els), t.counts()
    P = np.concatenate([e.c + (e.m @ (e.h * np.array(np.meshgrid(*[(-1, 1)] * 3)).T.reshape(-1, 3)).T).T for e in t.els + t.eyes])
    line = f'{n:28s} {els:4d} elements {faces + sum(len(e.faces) for e in t.eyes):4d} faces  {t.tw} x {t.th}  px {np.round(P.min(0), 1)} .. {np.round(P.max(0), 1)}  eyes {[list(np.round(e.c, 1)) for e in t.eyes]}  too near {len(bad)}'
    for q in sorted({(t.els[i].tag, f, t.els[j].tag, g, float(p)) for i, f, j, g, p, a in bad}):
        line += f'\n      {q}'
    files[f'textures/block/{n}.png'] = t.rgba
    files[f'models/block/{n}.json'] = t.model(cell)
    if n in ITEMS:
        item, front, hand = ITEMS[n]
        shown = {'display': poses(P - 16.0 * np.array(cell) - 8, front, hand)}
        if item:
            files[f'models/{item}.json'] = {'parent': f'mcslime:block/{n}'} | shown
        else:
            files[f'models/block/{n}.json'] |= shown
    if diag:
        files[f'models/block/{n}_diag.json'] = t.model(cell, 45)
    for k in range(2, tiers + 1):                              # the same model, other lamps lit
        other = baked(make(k))
        files[f'textures/block/{n}_lv{k}.png'] = other.rgba
        if [e.mat in LIT for e in other.els] != [e.mat in LIT for e in t.els]:
            for d, turn in (('', 0), ('_diag', 45)) if diag else (('', 0),):
                files[f'models/block/{n}_lv{k}{d}.json'] = other.model(cell, turn)
            continue
        for d in ('', '_diag') if diag else ('',):
            files[f'models/block/{n}_lv{k}{d}.json'] = {'parent': f'mcslime:block/{n}{d}', 'textures': {'0': f'mcslime:block/{n}_lv{k}', 'particle': f'mcslime:block/{n}_lv{k}'}}
    return files, line


if __name__ == '__main__':
    raise SystemExit(1 if R.main(build, list(BUILD)) and '--check' in sys.argv else 0)
