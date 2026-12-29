"""The labyrinth's own geyser (SR2 mesh_labyGeyser01: Towers A and E, Dreamland, Waterworks, the Terrarium's entry), as a
5 x 5 x 1 multiblock. SR2's is 4.99 m wide and sunk into the floor; this is what shows above it, 15 px high.

From the outside in (radii in px, SR2 metres x 16): a metal foot (39), a stone collar (36 with a slanted edge up to 35)
with three raised slabs 120 degrees apart, and a metal disc (25) whose middle (20) is a grate of three wave-shaped bars
over glowing water. Round parts are 16 turned bars, the slanted ones turned round two axes; every bar turns round its own
middle and is drawn by the cell its middle is in. Neighbours differ in height (STEP), so no two faces share a plane.

The light is painted in (shade_direction_override up; 26.3 does not read "shade"), so that the hair of a bar's side that
shows over a lower neighbour is as bright as the top it lies beside: lit by the game it made a dashed line of every joint.
A side written 'east~up' has the light and the texture row of 'up'.

Run: python scripts/sr2/labyrinth_geyser_model.py   (textures, models, blockstate, item; then the leak and flicker checks)
     then python scripts/sr2/check_hairlines.py geyser_copper geyser_patina
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'docs', 'art_spec_v7', 'labyrinth'))
from materials import tones  # noqa: E402

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime')
NAME = 'labyrinth_geyser'
STONE = 'mcslime:block/labyrinth_sky_smooth'
WATER = 'mcslime:block/labyrinth_pipe_port_water'
STEP = 0.2                       # px between neighbours' level faces
RIM = 0.6                        # px: the top of a bar, whose ends show over its neighbours
PLAIN = [12.2, 1.2, 12.8, 1.8]   # uv of texels in the stone's mean colour, for the stone's hairs
LEVELS = (50, 60, 70, 80, 90)    # percent: the painted light (100 is the plain texture)
T = math.tan(math.radians(11.25))
FOOT, COLLAR, SLAB, DISC, HOLE = 39.2, 36.6, 38.0, 25.3, 19.6
SLABS = (60, 180, 300)           # degrees from +z towards +x


def R(tilt, yaw):
    """The game's order: round x first, then y."""
    a, b = math.radians(tilt), math.radians(yaw)
    rx = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    ry = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    return ry @ rx


OUT = []                         # (centre, half sizes, tilt, yaw, faces {side: texture}, seed, light)


def bar(yaw, r0, r1, y0, y1, w, tex, sides, x=0.0, tilt=0.0, seed=0, glow=0):
    """A box from radius r0 to r1 along yaw, w wide, shifted x sideways. A tilt turns it round its outer top edge's middle
    (positive: the outer end goes down), so r1 and y1 stay where that edge is."""
    c = np.array([x, (y0 + y1) / 2, (r0 + r1) / 2])
    if tilt:
        edge = np.array([x, y1, r1])
        c = edge + R(tilt, 0) @ (c - edge)
    OUT.append((R(0, yaw) @ c, ((w) / 2, (y1 - y0) / 2, (r1 - r0) / 2), tilt, yaw, {s: tex for s in sides.split()}, seed, glow))


def topped(yaw, r0, r1, y0, y1, w, tex, sides, seed=0):
    """A bar in two: the RIM at the top, whose ends are lit like the top, and the rest, whose ends are lit like the outside."""
    bar(yaw, r0, r1, y1 - RIM, y1, w, tex, ' '.join(s for s in sides.split() if s != 'down') + ' up east~up west~up', seed=seed)
    bar(yaw, r0, r1, y0, y1 - RIM, w, tex, sides + ' east~south west~south', seed=seed)


def build():
    OUT.clear()
    for k in range(16):
        a, d = 22.5 * k, STEP * (k % 2)
        ledge = 0.05 * (k % 2)
        w = lambda r: 2 * r * T + 0.12
        topped(a, 31, FOOT, 0 + d, 4.4 - d, w(FOOT), 'metal', 'south down', seed=k)
        topped(a, 31, COLLAR, 3, 7.2 - d, w(COLLAR), 'stone', 'south', seed=k + 3)
        topped(a, 24, 35, 5, 10 - d, w(35), 'stone', 'south', seed=k + 5)
        # the collar's slanted edge, from (36.6, 7.2) up to (35, 10): 60 degrees
        bar(a, COLLAR + 0.02 + ledge - 3.4, COLLAR + 0.02 + ledge, 6.2 - d, 7.2 - d, w(COLLAR) + 0.3, 'stone', 'up east~up west~up north', tilt=60, seed=k + 7)
        topped(a, HOLE, DISC, 8 + d, 15 - d, w(DISC), 'metal', 'south north', seed=k + 2)
    for s in SLABS:
        for side in (-1, 1):
            a, d = s + side * 7.25, STEP / 2 * (side > 0)
            t = math.tan(math.radians(7.25))
            w = 2 * SLAB * t + 0.12
            seam, end = ('west', 'east') if side > 0 else ('east', 'west')      # the slab's two halves meet at one side only
            bar(a, 34, SLAB, 4 + d, 8.8 - d, w, 'stone', f'south up {end} {seam}~south', seed=side + 9)
            bar(a, SLAB - d - 3.5, SLAB - d, 5.6 - d, 8.8 - d, w + 0.3, 'stone', f'up down south north~up {end} {seam}~up', tilt=36, seed=side + 4)
            bar(a, 25.2, 35.3, 7.6 - d, 11.0 - d, 2 * 35.3 * t + 0.12, 'stone', f'up down south~up north {end} {seam}~up', tilt=11, seed=side + 6)
    # three wave bars: z = 0.82 m * i + 0.34 m * sin(pi x / 1.24 m)
    for i in (-1, 0, 1):
        f = lambda x: 13.1 * i + 5.4 * math.sin(math.pi * x / 19.8)
        x, n = -22.0, 0
        while x < 22:
            nx = x
            while math.hypot(nx - x, f(nx) - f(x)) < 3.4:
                nx += 0.05
            mx, mz = (x + nx) / 2, (f(x) + f(nx)) / 2
            if math.hypot(mx, mz) < 21.5:
                yaw = -math.degrees(math.atan2(f(nx) - f(x), nx - x))
                d = STEP * (n % 3) + 0.4
                length = math.hypot(nx - x, f(nx) - f(x)) + 1.6
                for top, under, sides in ((14.6, 14.0, 'up north south east~up west~up'), (14.0, 11.4, 'north south east~south west~north down')):
                    OUT.append((np.array([mx, (top + under) / 2 - d, mz]), (length / 2, (top - under) / 2, 3.0), 0.0, yaw,
                                {q: 'metal' for q in sides.split()}, n + 5 * i, 0))
            x, n = nx, n + 1
    # the water, never level with the grate's underside (11, 10.8, 10.6): four squares 22.5 degrees and STEP apart, each in nine pieces
    for turn, y in ((0, 10.9), (45, 10.9 - STEP), (22.5, 10.9 - 2 * STEP), (67.5, 10.9 - 3 * STEP)):
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                OUT.append((R(0, turn) @ np.array([11.8 * i, y - 0.5, 11.8 * j]), (5.9, 0.5, 5.9), 0.0, turn, {'up': 'water'}, 0, 12))
    # the underside, seen when it hangs over an edge
    for i in (-1, 0, 1):
        for j in (-1, 0, 1):
            OUT.append((np.array([16.0 * i, 0.9, 16.0 * j]), (8, 0.5, 8), 0.0, 0.0, {'down': 'metal'}, i * 3 + j, 0))
    return OUT


def light(side, tilt, yaw):
    """The game's light for a face, blended between the axes where it looks between them, in percent of ten."""
    n = R(tilt, yaw) @ np.array({'up': (0, 1, 0), 'down': (0, -1, 0), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'south': (0, 0, 1), 'north': (0, 0, -1)}[side], float)
    return int(round((n[0] ** 2 * 0.6 + n[2] ** 2 * 0.8 + n[1] ** 2 * (1.0 if n[1] > 0 else 0.5)) * 10)) * 10


def shade(yaw):
    """0 light, 1 middle, 2 dark: which way the bar looks, lit from the north-west."""
    q = math.cos(math.radians(yaw - 225))
    return 0 if q > 0.4 else 1 if q > -0.4 else 2


def element(part, cell, scale=1.0, painted=True):
    c, h, tilt, yaw, faces, seed, glow = part
    o = c * scale + np.array([8.0, 0.0, 8.0]) - (np.array([16.0 * cell[0], 0, 16.0 * cell[1]]) if cell else 0)
    lo, hi = o - np.array(h) * scale, o + np.array(h) * scale
    e = {'from': [round(float(v), 3) for v in lo], 'to': [round(float(v), 3) for v in hi], 'faces': {}}
    size = {'up': (h[0], h[2]), 'down': (h[0], h[2]), 'north': (h[0], h[1]), 'south': (h[0], h[1]), 'east': (h[2], h[1]), 'west': (h[2], h[1])}
    for s, tex in faces.items():
        s, _, host = s.partition('~')
        host = host or s
        w, t = 2 * size[s][0], 2 * size[s][1]
        u0 = (seed * 5) % max(1, int(17 - w)) if w < 16 else 0
        if tex == 'metal':                              # the texture runs from light rows down to dark ones
            rows = max(1, int(17 - t))
            v0 = min(rows - 1, shade(yaw + (180 if host == 'north' else 0)) * 5) if host in ('north', 'south', 'up') else rows // 2
            if host != s:                               # the middle of the rows its neighbour face shows
                v0 = min(rows - 1, v0 + int(size[host][1]))
        else:
            v0 = 1 + (seed * 3) % max(1, int(15 - t)) if t < 14 else 0
        e['faces'][s] = {'uv': [round(u0, 3), round(v0, 3), round(min(16, u0 + w), 3), round(min(16, v0 + t), 3)], 'texture': '#' + tex}
        if host != s and tex == 'stone' and painted:
            e['faces'][s]['uv'] = PLAIN
        level = light(host, tilt, yaw)
        if painted and tex != 'water' and level < 100:
            e['faces'][s]['texture'] += str(level)
    if tilt or yaw:
        yw = (yaw + 180) % 360 - 180
        at = [round(float(v), 3) for v in o]
        e['rotation'] = {'origin': at, 'x': round(tilt, 3), 'y': round(yw, 3), 'z': 0} if tilt else {'origin': at, 'axis': 'y', 'angle': round(yw, 3)}
    if glow:
        e['light_emission'] = glow
    if painted or glow:
        e['shade_direction_override'] = 'up'
    return e


def dump(path, d):
    p = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8', newline='\r\n') as f:
        f.write(json.dumps(d, ensure_ascii=False, indent=1) + '\n')


def cell_no(dx, dz):
    return (dz + 2) * 5 + dx + 2


def textures():
    from PIL import Image
    # light to dark, two near tones a band: SR2's bronze (labyrinth_sky_copper_band beside it) and its green patina; docs/art_spec_v7/labyrinth/materials.json
    pal = {'copper': tones('bronze_kit')[7::-1], 'patina': tones('patina_geyser')[::-1]}
    # soft worn patches, wider than high, wrapping round; no streaks along the row (they read as wood)
    rows = ['0000111100001111', '0001111100000111', '1001122110000111', '2222233222111222', '2233333222222233', '2233332222233333',
            '3222222233333322', '3344422333332224', '4444444455544444', '5444444555544445', '5544445555444455', '4455544444444554',
            '4666554446655444', '6666667766666666', '6677777766666677', '7777766666667777']
    for n, p in pal.items():
        c = [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in p]
        im = Image.new('RGB', (16, 16))
        for y, row in enumerate(rows):
            for x, k in enumerate(row):
                im.putpixel((x, y), c[int(k)])
        im.save(os.path.join(ROOT, 'textures', 'block', f'{NAME}_{n}.png'))
        for f in LEVELS:
            im.point(lambda v: round(v * f / 100)).save(os.path.join(ROOT, 'textures', 'block', f'{NAME}_{n}_shade{f}.png'))
    im = Image.open(os.path.join(ROOT, 'textures', *STONE.split(':')[1].split('/')) + '.png').convert('RGB').crop((0, 0, 16, 16))
    im.point(lambda v: round(v * 0.9)).save(os.path.join(ROOT, 'textures', *STONE.split(':')[1].split('/')) + '_shade90.png')   # the others: round_pillar_model.py


def lit(key, tex):
    return {key: tex, **{f'{key}{f}': f'{tex}_shade{f}' for f in LEVELS}}


def corner(e):
    """the same piece half a block further south-east: the geyser's middle on a corner of its middle block (on a pillar of even width)"""
    go = lambda p: [round(p[0] + 8, 4), p[1], round(p[2] + 8, 4)]
    e = {**e, 'from': go(e['from']), 'to': go(e['to'])}
    if 'rotation' in e:
        e['rotation'] = {**e['rotation'], 'origin': go(e['rotation']['origin'])}
    return e


def main():
    parts = build()
    textures()
    cells = {}
    for p in parts:
        cells.setdefault((int(math.floor((p[0][0] + 8) / 16)), int(math.floor((p[0][2] + 8) / 16))), []).append(element(p, (int(math.floor((p[0][0] + 8) / 16)), int(math.floor((p[0][2] + 8) / 16)))))
    metal = {'false': f'mcslime:block/{NAME}_copper', 'true': f'mcslime:block/{NAME}_patina'}
    variants = {}
    for dz in range(-2, 3):
        for dx in range(-2, 3):
            n = cell_no(dx, dz)
            els = cells.get((dx, dz), [])
            moved = [corner(e) for e in els]
            for e in els + moved:
                assert all(-16 <= v <= 32 for v in e['from'] + e['to']), (dx, dz, e)
            dump(f'models/block/{NAME}/c{n}.json', {'ambientocclusion': False, 'textures': {**lit('metal', metal['false']), **lit('stone', STONE), 'water': WATER, 'particle': STONE}, 'elements': els})
            dump(f'models/block/{NAME}/c{n}_patina.json', {'parent': f'mcslime:block/{NAME}/c{n}', 'textures': lit('metal', metal['true'])})
            dump(f'models/block/{NAME}/c{n}_corner.json', {'parent': f'mcslime:block/{NAME}/c{n}', 'elements': moved})
            dump(f'models/block/{NAME}/c{n}_corner_patina.json', {'parent': f'mcslime:block/{NAME}/c{n}_corner', 'textures': lit('metal', metal['true'])})
            for v in metal:
                for to in ('false', 'true'):
                    variants[f'cell={n},on_corner={to},patina={v}'] = {'model': f'mcslime:block/{NAME}/c{n}' + ('_corner' if to == 'true' else '') + ('_patina' if v == 'true' else '')}
    assert set(cells) <= {(x, z) for x in range(-2, 3) for z in range(-2, 3)}, sorted(cells)
    dump(f'blockstates/{NAME}.json', {'variants': variants})
    dump(f'models/item/{NAME}.json', {'parent': 'minecraft:block/block', 'gui_light': 'side', 'ambientocclusion': False,
         'textures': {'metal': metal['false'], 'stone': STONE, 'water': WATER, 'particle': STONE}, 'elements': [element(p, None, 0.2, False) for p in parts]})
    dump(f'items/{NAME}.json', {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{NAME}'}})
    print(len(parts), 'elements;', {k: len(v) for k, v in sorted(cells.items())})
    check(parts)


def quads(parts):
    P, N, I = [], [], []
    ax = {'up': (1, 1), 'down': (1, -1), 'east': (0, 1), 'west': (0, -1), 'south': (2, 1), 'north': (2, -1)}
    for i, (c, h, tilt, yaw, faces, *_) in enumerate(parts):
        m = R(tilt, yaw)
        for s in faces:
            a, g = ax[s.partition('~')[0]]
            b, d = [q for q in range(3) if q != a]
            n = np.zeros(3); n[a] = g
            o = n * h[a]
            u = np.zeros(3); u[b] = h[b]
            v = np.zeros(3); v[d] = h[d]
            P.append((c + m @ o, m @ u, m @ v)); N.append(m @ n); I.append((i, s))
    return P, np.array(N), I


def check(parts):
    """No opening shows the inside (the first face a look meets must be a front), no two faces share a plane."""
    P, N, I = quads(parts)
    C = np.array([p[0] for p in P]); U = np.array([p[1] for p in P]); V = np.array([p[2] for p in P])
    uu, vv = (U ** 2).sum(1), (V ** 2).sum(1)
    rng = np.random.default_rng(5)
    bad, rays = [], 60000
    for i in range(rays):
        r, a = 41 * math.sqrt(rng.random()), rng.random() * 2 * math.pi
        to = np.array([r * math.cos(a), rng.random() * 12, r * math.sin(a)])
        e, b = math.radians(rng.choice([3, 10, 25, 45, 65, 85])), rng.random() * 2 * math.pi
        d = -np.array([math.cos(e) * math.cos(b), math.sin(e), math.cos(e) * math.sin(b)])
        o = to - d * 400
        nd = N @ d
        with np.errstate(divide='ignore', invalid='ignore'):
            t = ((C - o) * N).sum(1) / nd
        q = o + d * t[:, None] - C
        ok = (abs(nd) > 1e-9) & (abs((q * U).sum(1)) <= uu + 1e-6) & (abs((q * V).sum(1)) <= vv + 1e-6)
        ok &= (o[1] + d[1] * t >= 0)                    # under the floor
        f, k = np.where(ok & (nd < 0), t, 1e9), np.where(ok & (nd > 0), t, 1e9)
        if k.min() < f.min() - 0.3:
            j = int(k.argmin()); bad.append((I[j], np.round(o + d * k[j], 1).tolist(), round(math.degrees(e)), round(float(min(f.min() - k[j], 999)), 1)))
    print('leaks', len(bad), 'of', rays, bad[:8])
    flick = []
    for i in range(len(P)):
        same = np.where((np.arange(len(P)) > i) & (N @ N[i] > 0.99999) & (abs((C - C[i]) @ N[i]) < 0.06))[0]
        for j in same:
            g = np.linspace(-0.98, 0.98, 25)
            pts = C[i] + g[:, None, None] * U[i] + g[None, :, None] * V[i]
            q = pts - C[j]
            inside = (abs(q @ U[j]) < uu[j] * 0.99) & (abs(q @ V[j]) < vv[j] * 0.99)
            if inside.any():
                flick.append((I[i], I[int(j)], round(float(inside.mean()), 3)))
    print('faces in one plane', len(flick), flick[:8])
    return bad, flick


if __name__ == '__main__':
    main()
