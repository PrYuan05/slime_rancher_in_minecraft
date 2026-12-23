"""SR2's labyrinth lamps for the sky buildings: textures, models in 16 turns, block states, item models, and what of them is
solid (block/LabyrinthLampData.java).

Shapes measured from SR2's meshes (sizes below in SR2 metres, times 16 px, times SCALE, times what SR2 scales that lamp by where
it stands); colours from the user's own recording. Step 0:
  what      labyLamp04  arch lamp     a fat crystal on a ringed foot in a stone arch (Tower A, both sides of the east door)
            labyLamp03  niche lamp    a slim crystal on a stepped half-round foot in a stone capsule (Tower C)
            labyLampWall01 wall lamp  a long stone capsule, a crystal up and one down from a ringed holder (Towers E, D)
            labyLamp02  staff lamps   two dark staffs leaning apart, a crystal in the head of each (Tower C's walks, Tower E)
            labyLampHanging02 / 01    a dark cap with a crystal down from it / the ring lamp upside down (Towers C, E), on
            labyChain01c              thin rods with a ball at each joint, from a round cap at the ceiling
            labyLampWall03            a round bronze ceiling light behind three wave bars (Tower C)
  made of   dull pale stone (narrow range, soft clusters), dark metal (labyrinth_capsule_lamp's purples), copper; the crystal
            lights itself: cream at the foot, orange at the tip, its light painted on the stone round it
  like      rose quartz points; Himalayan salt lamps for the light inside
  vanilla   smooth_stone (range), lantern (metal), amethyst_cluster (facets)
  frames    play5/seg_001 0:11 (04), play5/seg_000 1:24 and play4/seg_005 0:54 (03), play4/seg_005 2:25 (02),
            play5/seg_000 4:32 and 4:51 (Wall01, Hanging01, 02), play4/seg_004 2:46 (Wall03)

Usage: python -I docs/art_spec_v7/labyrinth/build_sky_lamps.py [--check]
"""
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sky_kit import ROOT, El, STEP, T16, Thing, arc, box, crystal, flicker, lid, post, prism, rot, save, staves  # noqa: E402

SCALE = 0.7            # Tower A's (the user's); the other buildings' is not settled: set it here


def px(metres, s=1.0):
    return int(round(metres * 16 * SCALE * s))


HALF = [-67.5, -45.0, -22.5, 0.0, 22.5, 45.0, 67.5]     # an arch's bars above the two uprights
# How far a lamp on a wall comes out of its cell's back at each turn, so that its back is level with the front of the wall's steps:
# at 45 degrees they reach the middle of the cell, at 22.5 (steps 2 wide, the lamp before the outer one) 4.4 px short of it.
SHIFTS = (0.0, 4.5, 8.0, 4.5)
DEEP = 12                                              # ... and how much deeper its frame then is, to close the steps


def deeper(els):
    for e in els:
        e.c[2], e.h[2], e.deep = e.c[2] - DEEP / 2, e.h[2] + DEEP / 2, DEEP
    return els


def dome(r, yc, z0, z1):
    """An arch's round top as three boxes, for what is solid."""
    return [(8 - w, 8 + w, yc + a, yc + b, z0, z1) for a, b, w in ((0, 0.5 * r, 0.87 * r), (0.5 * r, 0.8 * r, 0.62 * r), (0.8 * r, r, 0.35 * r))]


def solid(t, *boxes, wall=False):
    """What of it stops a player: boxes x0 x1 y0 y1 z0 z1. wall: it stands or hangs before one."""
    t.solids, t.wall = [b for a in boxes for b in (a if isinstance(a, list) else [a])], wall
    return t


def slab(r_in, r_out, yc, z0, z1, y0, mat='stone', faces='south'):
    """The flat back of an arch: boxes one above the other whose corners stay under the bars round it."""
    out, y, up = [], y0, 0
    while up < r_in + 1:
        w = r_in if up == 0 else math.ceil(math.sqrt(max(0.0, r_in ** 2 - up ** 2)))
        top = up
        while top < r_in + 1 and math.hypot(w, top + 1) < r_out - 0.2:
            top += 1
        if top == up:
            break
        out.append(box(8 - w, 8 + w, y, yc + top, z0, z1, mat, faces, tag='slab'))
        y, up = yc + top, top
    return out


def groove(yc, r_in, r_out, low=None):
    """Tones across an arch's band, front view: a light outer edge, a dark line, a light inner edge; the slab darker at its rim."""
    def f(P, L, N, tags):
        dx, dy = np.abs(P[..., 0] - 8), P[..., 1]
        r = np.hypot(dx, np.maximum(0, dy - yc) if low is None else np.maximum(0, np.maximum(dy - yc, low - dy)))
        r = np.where(tags == 'arc', (r_in + r_out) / 2 + L[..., 1], np.where(tags == 'band', dx, r))     # rows follow the bars
        front, band = N[..., 2] > 0.9, (tags == 'arc') | (tags == 'band')
        mid = r_out - (r_out - r_in) // 2 - 0.5
        out = np.where(front & band & (r > r_out - 1), 0.8, 0.0) - np.where(front & band & (np.abs(r - mid) < 0.5), 1.9, 0.0)
        return out - np.where(front & (tags == 'slab') & (r > r_in - 1.1), 1.7, 0.0)
    return f


def arch_lamp():
    ro, ri = px(1.45), px(1.05)
    yc = px(5.88) - ro
    back, front = -2, -2 + px(0.63)
    leg = yc + math.ceil(ro * T16)
    e = [box(8 - ro, 8 - ri, 0, leg, back, front, faces='south north east west', tag='band'), box(8 + ri, 8 + ro, 0, leg, back, front, faces='south north east west', tag='band')]
    e = deeper(e + arc(yc, ri, ro, back, front, HALF, tag='arc'))
    e += slab(ri, ro, yc, back + 1, front - 1, 0, faces='south north')
    e += staves(7, 11, -1, 12, lean=6, mat='foot')                                   # the flared foot
    e += staves(8, 12, 12, 16, mat='foot', faces='south up down')                    # its ring
    e += staves(6, 9, 16, 23, mat='foot', faces='south')
    e += staves(6, 10.05, 22, 27, mat='foot', faces='south up down')                 # the second ring
    e += staves(5, 8.4, 27, 29, mat='foot')
    e += crystal(28, (6.0, 8.3, 5.0, 0.6), (8, 17, 6), 6, span=150, phase=-14, core=((4, 1, 16), (3, 16, 25), (1, 25, 28), (0.5, 27.3, 28.3)))[0]
    t = Thing('labyrinth_arch_lamp', e, 4, [((8, v, 9), 0.42) for v in (32, 40, 48)], seed=3, reach=8.0, extra=groove(yc, ri, ro))
    return solid(t, (8 - ro, 8 + ro, 0, yc, 0, front), dome(ro, yc, 0, front), (-3, 19, 0, 16, front, 15), (1, 15, 0, 16, 15, 19), (-2, 18, 16, 29, front, 14),
                 (2, 14, 16, 29, 14, 18), (0, 16, 29, 50, front, 15), (3, 13, 50, 59, front, 13), wall=True)


def niche_lamp():
    s = 0.865
    ro, ri = px(0.74, s), px(0.74, s) - 2
    yc, z = px(4.68, s) - ro, 2.5
    leg = yc + math.ceil(ro * T16)
    e = [box(8 - ro, 8 - ri, 0, leg, 0, 4, faces='south north east west', tag='band'), box(8 + ri, 8 + ro, 0, leg, 0, 4, faces='south north east west', tag='band')]
    e = deeper(e + arc(yc, ri, ro, 0, 4, HALF, tag='arc'))
    e += slab(ri, ro, yc, 1, 2, 0, faces='south north')
    e += staves(5.3, 8.3, 0, 4, z=z, mat='foot')
    e += staves(3.7, 5.7, 4, 20, z=z, mat='foot')
    e += staves(2.5, 4.5, 20, 24, z=z, mat='foot') + [lid(3, 20, 24, 'foot', z=z)]
    top = px(4.12, s)
    e += prism(23, 3, top - 23, z=z)
    t = Thing('labyrinth_niche_lamp', e, 3, [((8, v, 5), 0.42) for v in (26, 31, 36)], seed=5, reach=6.0, extra=groove(yc, ri, ro))
    return solid(t, (8 - ro, 8 + ro, 0, yc, 0, 4), dome(ro, yc, 0, 4), (0, 16, 0, 4, 4, 7), (3, 13, 0, 4, 7, 10.5), (3, 13, 4, 20, 4, 8), (5, 11, 20, top, 4, 7), wall=True)


def wall_lamp():
    s = 1.179
    ro, ri = px(0.74, s), px(0.74, s) - 3
    h, z = 2 * px(3.05, s), 3.0
    lo, hi, mid = ro, h - ro, h / 2
    leg = math.ceil(ro * T16)
    e = [box(8 - ro, 8 - ri, lo - leg, hi + leg, 0, 4, faces='south north east west', tag='band'), box(8 + ri, 8 + ro, lo - leg, hi + leg, 0, 4, faces='south north east west', tag='band')]
    e = deeper(e + arc(hi, ri, ro, 0, 4, HALF, tag='arc') + arc(lo, ri, ro, 0, 4, [a + 180 for a in HALF], tag='arc'))
    top = slab(ri, ro, hi, 1, 2, mid, faces='south north')
    e += top + [box(b.c[0] - b.h[0], b.c[0] + b.h[0], h - b.c[1] - b.h[1], h - b.c[1] + b.h[1], 1, 2, faces='south north', tag='slab') for b in top]
    e += staves(4, 6, mid - 12, mid + 11, z=z, mat='foot', faces='south up down') + [lid(4, mid - 12, mid + 11, 'foot', z=z, down=True)]
    e += staves(5.54, 7.54, mid - 1, mid + 4, z=z, mat='foot', faces='south up down')
    n = px(2.45, s) - 10
    for y, down in ((mid + 10, False), (mid - 11, True)):
        e += prism(y, 4, n, z=z, down=down)
    lights = [((8, mid + d, 6), 0.42) for d in (15, 22, 29, -15, -22, -29)]
    t = Thing('labyrinth_wall_lamp', e, 5, lights, seed=7, reach=6.5, extra=groove(hi, ri, ro, lo))
    up = dome(ro, hi, 0, 4)
    return solid(t, (8 - ro, 8 + ro, lo, hi, 0, 4), up, [(a, b, h - d, h - c, 0, 4) for a, b, c, d, _, _ in up], (2, 14, mid - 12, mid + 11, 4, 9), (5, 11, mid - 12 - n, mid + 11 + n, 4, 6), wall=True)


def staff(k, foot, lean, turn, tag):
    """One staff k times SR2's size, on foot (x, z), leaning lean degrees towards turn (degrees from +z towards +x)."""
    y = [int(round(v * k * 16 * SCALE)) for v in (0.0, 1.0, 1.32, 1.62, 2.64, 2.9)]     # shaft, grip, collar, crystal, cap
    m = rot(y=turn) @ rot(x=lean)
    side = 'north south east west'
    e = [El((0, y[1] / 2, 0), (2, y[1], 2), None, 'metal', side),
         El((0, (y[1] + y[2]) / 2, 0), (3, y[2] - y[1], 3), None, 'metal', side + ' down'),
         El((0, (y[2] + y[3]) / 2, 0), (4, y[3] - y[2], 4), None, 'metal', side + ' up down', tag='grip'),
         El((0, (y[3] + y[4]) / 2, 0), (2, y[4] - y[3], 2), None, 'crystal', side, tag=tag),
         El((0, (y[4] + y[5]) / 2, 0), (4, y[5] - y[4], 4), None, 'metal', side + ' up down'),
         El((0, y[5] + 0.5, 0), (2, 1, 2), None, 'metal', side + ' up')]
    for q in e:
        q.c, q.m = m @ q.c + np.array([foot[0], 0, foot[1]]), m @ q.m
    return e


def plinth(x, z, h=3):
    """The dark block a staff stands in: two squares, 45 degrees apart, that hide its slanted foot."""
    return [El((x, h / 2, z), (5, h, 5), None, 'metal', 'north south east west up'), El((x, h / 2 - STEP, z), (5, h, 5), rot(y=45), 'metal', 'north south east west up')]


def staff_lamp():
    # SR2's usual pair (Tower E, the puzzle tower): the taller nearly upright, the smaller 24 degrees out, 0.41 m between
    e = plinth(5.5, 8) + staff(1.256, (5.5, 8.0), 7, -60, 'a') + plinth(10.9, 8.9, 2) + staff(1.0, (10.9, 8.9), 23.6, 75, 'b')
    t = Thing('labyrinth_staff_lamp', e, 2, [((3, 28, 9), 0.2), ((20, 22, 11), 0.2)], seed=9, reach=5.0)
    return solid(t, (3, 8, 0, 3, 5.5, 10.5), (8.5, 13.5, 0, 2, 6.5, 11.5), (3, 7, 3, 20, 6.5, 10.5), (0, 4, 20, 41, 8, 12), (10, 14, 2, 10, 7, 11), (13, 17, 10, 18, 8, 12), (16, 20, 18, 25, 9, 13), (19, 24, 25, 30, 10, 14))


def staff_single():
    t = Thing('labyrinth_staff_lamp_single', plinth(8, 8) + staff(1.0, (8.0, 8.0), 5.5, 40, 'a'), 2, [((8, 22, 8), 0.2)], seed=9, reach=5.0)
    return solid(t, (5, 11, 0, 3, 5, 11), (6, 11, 3, 33, 6, 11))


def cap_band(y):
    """The band round the cap: a light line over a dark one."""
    def f(P, L, N, tags):
        on = (tags == 'cap') & (np.abs(N[..., 1]) < 0.6)
        return np.where(on & (np.abs(P[..., 1] - y) < 0.5), 0.8, 0.0) - np.where(on & (np.abs(P[..., 1] - y + 1) < 0.5), 0.8, 0.0)
    return f


def collar(y):
    """The plate that a hanging crystal comes out of, 1 px high: level, so the crystal starts in one clean line."""
    return box(5, 11, y, y + 1, 5, 11, 'metal', 'north south east west down')


def hanging_lamp():
    """Hangs from y 32. SR2 has it at 1.0 (Towers B, C, the puzzle tower) and 1.179 (Tower E)."""
    e = post(3, 31, 32, 2, 'metal', front=False) + post(4, 26, 31, 2, 'metal', front=False, down=True, tag='cap') + [collar(25)]
    n = px(2.48) - 6
    y = 26 - n
    e += prism(26, 3, n, down=True)
    return solid(Thing('labyrinth_hanging_lamp', e, 2, [((8, y + 14, 8), 0.3)], seed=11, reach=6.0, extra=cap_band(28.4)), (4, 12, 26, 32, 4, 12), (6, 10, y, 26, 6, 10))


def ring_lamp():
    """SR2's ring lamp upside down on a chain, its pot at the top (y 32). 1.25 in Tower B, the courtyard and the Prisma room."""
    s = 1.25
    ro, ri, h = px(0.52, s), px(0.52, s) - 3, px(1.97, s)
    hi, z0, z1 = 32 - px(0.17, s) - ro, 6, 10
    lo = 32 - h + ro
    leg = math.ceil(ro * T16)
    e = [box(8 + ri if i > 0 else 8 - ro, 8 + ro if i > 0 else 8 - ri, lo - leg, hi + leg, z0 - STEP, z1 + STEP, 'metal', 'south north east west', tag='band') for i in (-1, 1)]
    e += arc(lo, ri, ro, z0, z1, [a + 180 for a in HALF], 'metal', tag='arc') + arc(hi, ri, ro, z0, z1, HALF[:2] + HALF[-2:], 'metal', tag='arc')
    e += post(3, 31, 32, 2, 'metal', front=False) + post(4, 26, 31, 2, 'metal', front=False, down=True) + [collar(25)]
    tip = 32 - px(1.55, s)
    e += prism(26, 4, 26 - tip, down=True)
    e += [box(x0 - 0.5, x0 + 3.5, 15, 17, z0 - 0.5, z1 + 0.5, 'metal', tag='notch') for x0 in (8 - ro, 8 + ri)]
    t = Thing('labyrinth_ring_lamp', e, 2, [((8, tip + v, 8), 0.3) for v in (3, 8, 13)], seed=13, reach=6.0)
    return solid(t, (8 - ro, 8 + ro, 32 - h, 26, z0, z1), (4, 12, 26, 32, 4, 12))


def wave(mid, ring):
    """One S-shaped bar of the ceiling lamp, mid px beside the lamp's middle: pieces 3 px thick, 22.5 degrees apart seen from
    below, on a dome that hangs 5.8 px out of the ring. From crest to trough it runs 12.5 px along and 6.4 across, as in SR2.
    The pieces are whole px long and reach just past the corners where they meet, so neither gaps nor steps show there."""
    way = [np.array([math.cos(math.radians(a)), math.sin(math.radians(a))]) for a in (-45, -22.5, 0, 22.5, 45, 22.5, 0)]
    plan = [5.4, 3.4, 2.4, 3.4, 5.4, 3.4, 2.4]
    middle, long = np.array([0.0, mid]), {0: plan[0]}
    for sign in (-1, 1):                                       # outwards until an end lies in the ring
        q, k = middle + sign * way[0] * plan[0] / 2, 0
        while math.hypot(*q) < ring + 0.7:
            k += 1
            long[sign * k] = next(v for v in np.arange(1, 9, 0.5) if v >= plan[k] or math.hypot(*(q + sign * way[k] * v)) >= ring + 0.7)
            q = q + sign * way[k] * long[sign * k]
    ks, want = sorted(long), None
    for _ in range(60):                                        # from corner to corner + what the bends need = whole px
        q = [middle - way[0] * long[0] / 2, middle + way[0] * long[0] / 2]
        for k in range(1, ks[-1] + 1):
            q.append(q[-1] + way[k] * long[k])
        for k in range(1, -ks[0] + 1):
            q.insert(0, q[0] - way[k] * long[-k])
        v = np.array([[x, 12.2 - 5.8 * max(0.0, 1 - (x * x + z * z) / ring ** 2), z] for x, z in q])
        d = np.diff(v, axis=0)
        far = np.linalg.norm(d, axis=1)
        d /= far[:, None]
        bend = np.array([0.3] + [1.5 * math.tan(math.acos(min(1.0, a @ b)) / 2) + 0.35 for a, b in zip(d, d[1:])] + [0.3])
        need = far + bend[:-1] + bend[1:]
        want = np.maximum(2, np.round(need)) if want is None else want
        for i, k in enumerate(ks):
            long[k] += 0.5 * (want[i] - need[i])
    out = []
    for i, w in enumerate(want):
        up = np.array([0.0, 1.0, 0.0]) - d[i] * d[i][1]
        up /= np.linalg.norm(up)
        c = (v[i] + v[i + 1]) / 2 + d[i] * (bend[i + 1] - bend[i]) / 2 + 8 * np.array([1, 0, 1])
        out.append(El(c, (w, 3, 3), np.column_stack([d[i], up, np.cross(d[i], up)]), 'copper', 'down north south up', tag='bar'))         # up: seen across the lamp from far away
    return out


def ceiling_lamp():
    """Sunk into the ceiling's underside: the ring, the light in it and three S bars that bulge out of it like a dome."""
    ro, ri = px(1.45), 12.57
    e = staves(12, ro, 10, 16, 16, 'copper', 'south north down', 180, tag='ring')
    for i, a in enumerate((0, 45, 90, 135)):
        e.append(El((8, 13.5 - 0.2 * i, 8), (26, 1, 11), rot(y=a), 'glow', 'down'))
    e += wave(-7.7, ri) + wave(0.0, ri) + wave(7.7, ri)
    # the lowest row of what stands round the openings is as dark as the undersides
    foot = lambda P, L, N, tags: np.where((tags == 'bar') & (np.abs(N[..., 1]) < 0.7) & (L[..., 1] < -0.5), -2.8, np.where((tags == 'ring') & (((P - (8, 0, 8)) * N).sum(-1) < 0) & (np.abs(N[..., 1]) < 0.7) & (P[..., 1] < 11), -2.8, 0.0))
    t = Thing('labyrinth_ceiling_lamp', e, 1, [((8, 12, 8), 0.75), ((1, 12, 8), 0.45), ((15, 12, 8), 0.45), ((8, 12, 1), 0.45), ((8, 12, 15), 0.45)], seed=15, reach=6.0, extra=foot)
    return solid(t, (8 - ro, 8 + ro, 10, 16, 1, 15), (1, 15, 10, 16, 8 - ro, 8 + ro), (-4, 20, 10, 16, -4, 20), (0, 16, 6.5, 10, 0, 16))


def chain(cap=False, joint=False):
    e = [box(7, 9, 0, 16, 7, 9, 'metal', 'north south east west down')]        # down: the lowest piece may hang free
    if joint:
        e += [box(6, 10, 1, 5, 6, 10, 'metal'), El((8, 3, 8), (4, 3, 4), rot(y=45), 'metal')]
    if cap:
        e += post(6, 12, 16, 3.5, 'metal', front=False, up=False, down=True) + post(4, 9, 12, 2, 'metal', front=False, up=False, down=True)
    return Thing('labyrinth_lamp_chain' + ('_cap' if cap else '_joint' if joint else ''), e, 1, seed=17)


def things():
    return [arch_lamp(), niche_lamp(), wall_lamp(), staff_lamp(), staff_single(), hanging_lamp(), ring_lamp(), ceiling_lamp(), chain(), chain(joint=True), chain(cap=True)]


PIECE = {'labyrinth_lamp_chain': 'rod', 'labyrinth_lamp_chain_joint': 'joint', 'labyrinth_lamp_chain_cap': 'cap'}


def files(t):
    """{path: json or picture} of one lamp. Its front faces south, turned clockwise by rotation times 22.5 degrees: one of four
    models (0, 22.5, 45, -22.5 degrees the other way) and the game's quarter turns."""
    name = f'block/{t.name}'
    out = {f'textures/{name}.png': t.rgba}
    if t.name in PIECE:
        return out | {f'models/{name}.json': t.models((0.0,))[(0, 0)]} | (item(t, 'labyrinth_lamp_chain') if PIECE[t.name] == 'joint' else {})
    for (i, k), m in t.models(shifts=SHIFTS if t.wall else (0, 0, 0, 0)).items():
        out[f'models/{name}/turn{i}_{k}.json'] = m
    part = (lambda k: f'part={k},') if t.cells > 1 else (lambda k: '')
    out[f'blockstates/{t.name}.json'] = {'variants': {
        f'{part(k)}rotation={r}': {'model': f'mcslime:{name}/turn{-r % 4}_{k}', **({'y': 90 * q} if (q := (r + (0, 1, 2, -1)[-r % 4]) // 4 % 4) else {})} for k in range(t.cells) for r in range(16)}}
    return out | item(t, t.name)


def item(t, name):
    return {f'models/item/{name}.json': t.item(), f'items/{name}.json': {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}}


def java(ts):
    """The sizes that the blocks need, as Java."""
    n = lambda v: f'{round(float(v), 1):g}'
    out = ['package com.pryuan.mcslime.block;', '',
           '/** The sky lamps\' sizes, written by docs/art_spec_v7/labyrinth/build_sky_lamps.py with their models: change them there. */', 'final class LabyrinthLampData {',
           '    /**', '     * One lamp.', '     *', '     * @param cells  how many blocks high', '     * @param lit    the cells that a crystal is in, as bits', '     * @param shift  px it comes out of its cell\'s back at rotations 0, 3, 2 and 1 past a quarter turn',
           '     * @param solids what stops a player: boxes x0 x1 y0 y1 z0 z1 in px, its front to +z', '     */', '    record Lamp(int cells, int lit, double[] shift, double[][] solids) {}', '']
    for t in ts:
        if t.name in PIECE:
            continue
        lit = 0
        for k in range(t.cells):
            lit |= (1 << k) * any(e.mat in ('crystal', 'glow') and k == min(t.cells - 1, max(0, int(e.c[1] // 16))) for e in t.els)
        rows = [', '.join('{' + ', '.join(n(v) for v in b) + '}' for b in t.solids[i:i + 4]) for i in range(0, len(t.solids), 4)]
        out += [f'    static final Lamp {t.name[10:].upper()} = new Lamp({t.cells}, 0b{lit:b}, new double[]{{' + ', '.join(n(v) for v in (SHIFTS if t.wall else (0, 0, 0, 0))) + '}, new double[][]{',
                ',\n'.join('            ' + r for r in rows) + '});']
    return '\r\n'.join('\n'.join(out + ['', '    private LabyrinthLampData() {}', '}', '']).split('\n'))


def baked(i):
    """Lamp i: what to print, how many of its faces would flicker, its files. Runs in a process of its own."""
    t = things()[i].bake()
    hits = len(flicker(t.els))
    return f'{t.name:28s} elements {t.counts()[0]:3d}  faces {t.counts()[1]:3d}  atlas {t.tw}x{t.th}  {t.area():.0%} used  cells {t.cells}  flicker {hits}', hits, files(t)


if __name__ == '__main__':
    ts, bad = things(), 0
    out = {'blockstates/labyrinth_lamp_chain.json': {'variants': {f'piece={v}': {'model': f'mcslime:block/{k}'} for k, v in PIECE.items()}}}
    with ProcessPoolExecutor(6) as pool:
        for line, hits, made in pool.map(baked, range(len(ts))):
            print(line)
            bad += hits
            out |= made
    old = save(out)
    code = ROOT / 'src/main/java/com/pryuan/mcslime/block/LabyrinthLampData.java'
    if not code.exists() or code.read_bytes().decode('utf-8') != java(ts):
        old.append(code.name)
        print(code.name, 'not up to date' if '--check' in sys.argv else 'written')
        if '--check' not in sys.argv:
            code.write_bytes(java(ts).encode('utf-8'))
    if bad or old and '--check' in sys.argv:
        raise SystemExit(1)
