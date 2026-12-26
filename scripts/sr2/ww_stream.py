"""The Waterworks' thin streams (SR2 "Sand Stream", "Waterfall_Thin_Long"): one bent sheet, 1.3 blocks wide, falling from a crack or a pipe's mouth.
Writes the pictures, models, block states and items of mcslime:labyrinth_sand_stream and mcslime:labyrinth_water_stream. Run from the root of the repo: python -I scripts/sr2/ww_stream.py [--root=<folder>]

  part   fall: a cell of the sheet; foot: the lowest, going on below its cell (sand 16 px, for steps a block high; water 2 px, to the pool); crack: the same going on for 16 px above its cell, into the round vault over it; lip: the top, coming over from a mouth
         1.3 blocks behind
  facing where the sheet's bow points, away from the mouth
  thin   0.7 blocks wide, not 1.3
Imported: lay() finds the cells of a building's streams.
"""
import json, math, os, random, sys
import numpy as np
from PIL import Image

A = 'src/main/resources/assets/mcslime/'
W, FRAMES, STEP = 32, 8, 2                     # px across; a frame a tick, 2 px down: the pattern repeats every 16 px, so every cell is the same
SANDS = [(176, 148, 126), (188, 160, 139), (201, 178, 155), (210, 194, 168), (219, 207, 181), (229, 222, 196)]       # sr2_sand's own colours, and one darker
# the pool's own hue, a little lighter than it looks in the game, (42, 141, 140): the biome's water_color #2DD4BF on the game's water; the last is the foam's
WATERS = [(26, 118, 115), (34, 136, 132), (44, 152, 147), (56, 166, 160), (80, 184, 177), (198, 236, 230)]
SIDE, BEND, X0, Z = 8, 35, 4, 11               # the wide sheet: three strips of 8 px, the outer two turned back by 35 degrees; where its picture begins; its front
THIN, LEAN = 6, 20                             # the thin one: two strips of 6 px, turned back by 20


def water():
    rnd = random.Random(11)
    slow, fast = np.zeros((16, W)), np.zeros((16, W), bool)
    tone = [rnd.choice((1, 2, 2, 3, 3, 4)) for _ in range(W)]
    for x in range(W):                         # long streaks: a column keeps its tone and leaves it for a run of 4 to 9 px
        slow[:, x] = tone[x]
        y0, n = rnd.randrange(16), rnd.randrange(4, 10)
        for i in range(n):
            slow[(y0 + i) % 16, x] += rnd.choice((-1, 1)) if i == 0 else 0
            slow[(y0 + i) % 16, x] = slow[(y0 + i - 1) % 16, x] if i else slow[y0, x]
    for k in range(15):                        # what falls faster: foam, a little of it (only the first 8 are drawn; the edges' numbers come after)
        x, y0, n = rnd.randrange(X0, W - X0), rnd.randrange(16), rnd.randrange(2, 6)
        for i in range(n if k < 8 else 0):
            fast[(y0 + i) % 16, x] = True
    ragged = {x: (rnd.randrange(16), rnd.randrange(*((9, 13) if d == 0 else (5, 8) if d == 1 else (2, 4)))) for d in range(3) for x in (X0 + d, W - 1 - X0 - d)}
    out = np.zeros((W * FRAMES, W, 4), np.uint8)
    for f in range(FRAMES):
        for y in range(W):
            for x in range(X0, W - X0):
                a, b = (y - f * STEP) % 16, (y - f * STEP * 2) % 16
                if x in ragged and (a - ragged[x][0]) % 16 < ragged[x][1]:
                    continue
                t = 5 if fast[b, x] else int(np.clip(slow[a, x], 0, 4))
                out[f * W + y, x] = *WATERS[t], 225 if t == 5 else 150 + 14 * t
    return Image.fromarray(out)


def sand():
    """loose sand: short runs of 2 to 4 px, close in the middle and thin at the edges, half of them falling twice as fast. Long streaks on a full sheet look like bark"""
    rnd = random.Random(5)
    layers = [np.full((16, W), -1), np.full((16, W), -1)]
    for x in range(X0, W - X0):
        edge = min(x - X0, W - 1 - X0 - x)                       # 0 at the edge, 11 in the middle
        share = min(.88, .16 + .10 * edge)                        # how much of the column is sand
        for k, l in enumerate(layers):
            y = rnd.randrange(16)
            end = y + 16
            while y < end:
                n = min(rnd.randrange(2, 5), end - y)
                if rnd.random() < (share if k == 0 else .22 * share):
                    c = rnd.choice((1, 2, 2, 3, 3, 4) if k == 0 else (4, 5, 5))
                    for i in range(n):
                        l[(y + i) % 16, x] = c
                y += n
    out = np.zeros((W * FRAMES, W, 4), np.uint8)
    for f in range(FRAMES):
        for y in range(W):
            for x in range(W):
                t = max(layers[0][(y - f * STEP) % 16, x], layers[1][(y - f * STEP * 2) % 16, x])
                if t >= 0:
                    out[f * W + y, x] = *SANDS[t], 255
    return Image.fromarray(out)


def turned(o, axis, deg):
    return {'origin': [round(v, 3) for v in o], 'axis': axis, 'angle': round(deg, 3)}


def strips(thin):
    """left edge, right edge, where the picture begins, which end is turned (the strip hangs on the other), by how much"""
    if thin:
        return [(8 - THIN, 8, X0, 8, -LEAN), (8, 8 + THIN, W - X0 - THIN, 8, LEAN)]
    return [(4 - SIDE, 4, X0, 4, -BEND), (4, 12, X0 + SIDE, 0, 0), (12, 12 + SIDE, X0 + 2 * SIDE, 12, BEND)]


def sheet(y0, y1, thin):
    """upright strips; the bow points south"""
    out, v0 = [], (16 - y1) % 16 / 2
    for a, b, u, hinge, deg in strips(thin):
        u0, u1, v1 = u / 2, (u + b - a) / 2, v0 + (y1 - y0) / 2
        out.append({'from': [a, y0, Z], 'to': [b, y1, Z], **({'rotation': turned((hinge, 8, Z), 'y', deg)} if deg else {}),
                    'faces': {'south': {'uv': [u0, v0, u1, v1], 'texture': '#s'}, 'north': {'uv': [u1, v0, u0, v1], 'texture': '#s'}}})
    return out


def lip(thin):
    """five flat pieces of a quarter round, from lying at the mouth to hanging, then the sheet"""
    out, n, R, z, y = sheet(0, 4, thin), 5, 21, Z - (.8 if thin else 1.6), 4.
    step, half = 90 / n, THIN if thin else SIDE * (.5 + math.cos(math.radians(BEND)))
    run = 2 * R * math.sin(math.radians(step / 2))
    for i in range(n):                         # each starts where the last one ended, turned back by 18 degrees more
        a, v = step * (i + .5), (i % 2 * 4, i % 2 * 4 + run / 2)
        for x0, x1, u0 in ((8 - half, 8, X0), (8, 8 + half, W - X0 - half)):
            out.append({'from': [round(x0, 3), round(y, 3), round(z, 3)], 'to': [round(x1, 3), round(y + run, 3), round(z, 3)], 'rotation': turned((8, y, z), 'x', -a),
                        'faces': {'south': {'uv': [round(u0 / 2, 3), v[0], round((u0 + half) / 2, 3), round(v[1], 3)], 'texture': '#s'},
                                  'north': {'uv': [round((u0 + half) / 2, 3), v[0], round(u0 / 2, 3), round(v[1], 3)], 'texture': '#s'}}})
        y, z = y + run * math.cos(math.radians(a)), z - run * math.sin(math.radians(a))
    return out


def lay(kind, spots, free, reach=2.6, least=3):
    """the cells of the streams, {cell: block}, and a list of them. spots: name, x and z where SR2's lands, facing, thin; free: the open cells.
    Each takes the nearest column that is open from the floor to the ceiling"""
    out, runs = {}, []
    for name, (x, z), facing, thin in spots:
        best = None
        for a in range(math.floor(x - reach), math.ceil(x + reach)):
            for b in range(math.floor(z - reach), math.ceil(z + reach)):
                ys = sorted(c[1] for c in free if c[0] == a and c[2] == b) if math.hypot(a + .5 - x, b + .5 - z) <= reach else []
                while ys and ys[-1] - ys[0] != len(ys) - 1:       # the lowest run alone
                    ys.pop()
                if len(ys) >= least and not any((a, y, b) in out for y in ys):
                    best = min(best or (99,), (math.hypot(a + .5 - x, b + .5 - z), a, b, ys[0], ys[-1]))
        assert best, name + ' has no open column'
        far, a, b, y0, y1 = best
        for y in range(y0, y1 + 1):
            out[a, y, b] = f"mcslime:labyrinth_{kind}_stream[facing={facing},part={'crack' if y == y1 else 'fall' if y > y0 else 'foot'},thin={'true' if thin else 'false'}]"
        runs.append({'name': name, 'columns_mod': [[a, b, y0, y1]], 'from_sr2': round(far, 1)})
    return out, runs


def main():
    root = next((a[7:] for a in sys.argv[1:] if a.startswith('--root=')), '')
    dump = lambda p, v: (os.makedirs(os.path.dirname(root + A + p), exist_ok=True), open(root + A + p, 'w', encoding='utf-8', newline='\r\n').write(json.dumps(v, indent=1) + '\n'))
    for d in ('block', 'item'):
        os.makedirs(f'{root}{A}textures/{d}', exist_ok=True)
    parts = {(part, thin): els(thin) for thin in (False, True) for part, els in (('fall', lambda t: sheet(0, 16, t)), ('foot', lambda t: sheet(0, 16, t)), ('crack', lambda t: sheet(0, 16, t) + sheet(16, 32, t)), ('lip', lip))}
    for kind in ('sand', 'water'):
        name, states, p = f'labyrinth_{kind}_stream', {}, sand() if kind == 'sand' else water()
        t = f'mcslime:block/{name}'
        p.save(f'{root}{A}textures/block/{name}.png')
        dump(f'textures/block/{name}.png.mcmeta', {'animation': {'width': W, 'height': W, 'frametime': 1}})
        for (part, thin), els in parts.items():
            m = f'{name}_{part}' + '_thin' * thin
            els = els + (sheet(-16, 0, thin) if kind == 'sand' else sheet(-2, 0, thin)) if part == 'foot' else els
            if kind == 'sand':  # as light as the sand it falls on: a side in the game's own shade is half as dark again
                els = [e | {'shade_direction_override': 'up'} for e in els]
            dump(f'models/block/{m}.json', {'render_type': 'minecraft:translucent' if kind == 'water' else 'minecraft:cutout', 'ambientocclusion': False,
                                                      'textures': {'particle': t, 's': t}, 'elements': els})
            for facing, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270)):
                states[f'facing={facing},part={part},thin={str(thin).lower()}'] = {'model': f'mcslime:block/{m}', **({'y': y} if y else {})}
        dump(f'blockstates/{name}.json', {'variants': states})
        dump(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}})
        dump(f'models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'mcslime:item/{name}'}})
        icon = np.zeros((16, 16, 4), np.uint8)       # the picture's two edges put together, as wide as an item goes
        a = np.array(p)[:16]
        icon[:, 2:8], icon[:, 8:14] = a[:, X0:X0 + THIN], a[:, W - X0 - THIN:W - X0]
        Image.fromarray(icon).save(f'{root}{A}textures/item/{name}.png')


if __name__ == '__main__':
    main()
