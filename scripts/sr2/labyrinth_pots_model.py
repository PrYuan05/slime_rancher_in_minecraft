"""The sky buildings' plant pots and the planter that joins up.

Pots: the outlines of SR2's mesh_labyPottery01 (low), 03 (round) and 04 (tall), measured from the scene model and shrunk
until they are under one block wide. Each is a 16-gon of tilted staves, open on top, with soil inside for the plant.
Planter: a block just over half high. A side with a planter next to it has no wall, so a row is one trough; its corners
follow the sides on either hand and the cell across.

  python -I scripts/sr2/labyrinth_pots_model.py            writes models and block states
  python -I scripts/sr2/labyrinth_pots_model.py --check    says whether the files on disk are what it would write
"""
import importlib.util
import json
import math
import os
import sys

import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mcslime')
_s = importlib.util.spec_from_file_location('kit', os.path.join(ROOT, 'scripts', 'sr2', 'labyrinth_pipe_kit.py'))
kit = importlib.util.module_from_spec(_s)
_s.loader.exec_module(kit)

CLAY, SOIL = 'mcslime:block/labyrinth_pot_clay', 'mcslime:block/dream_soil'
STONE, RIM = 'mcslime:block/labyrinth_sky_smooth', 'mcslime:block/labyrinth_planter_rim'
PLANTS = {'blue': 'mcslime:block/ss_blue_tuft', 'pink': 'mcslime:block/ss_pink_tuft', 'dream': 'mcslime:block/dream_tuft'}
# (radius, height) of the outside from the foot up, in px; the last band is the lip
POTS = {'low': [(3.5, 0), (6.8, 4), (7.5, 7), (5.2, 10), (5.6, 12)],
        'round': [(3.4, 0), (6.8, 4), (7.4, 8), (6.2, 12), (4.2, 14), (4.6, 16)],
        'tall': [(4.4, 0), (6.8, 4), (7.4, 9), (6.6, 15), (5.0, 18), (5.4, 20)]}
THICK = 1.0
T16 = math.tan(math.pi / 16)
r3 = lambda v: round(float(v), 3) + 0.0


def staves(profile):
    """Per band 16 tilted slabs: (middle, half sizes, axes, faces drawn, column, how far down from the lip it begins)."""
    out = []
    down = [sum(math.hypot(r1 - r0, y1 - y0) for (r0, y0), (r1, y1) in list(zip(profile, profile[1:]))[i:]) for i in range(1, len(profile))]
    for i, ((r0, y0), (r1, y1)) in enumerate(zip(profile, profile[1:])):
        ln, last = math.hypot(r1 - r0, y1 - y0), i == len(profile) - 2
        if last:                                                # the lip stands out a little, over the corners of the neck's staves
            r0, r1 = r0 + 0.35, r1 + 0.35
        for k in range(16):
            a = math.pi / 8 * k
            o = np.array([math.cos(a), 0, math.sin(a)])
            up = (o * (r1 - r0) + np.array([0, y1 - y0, 0])) / ln
            across = np.array([-math.sin(a), 0, math.cos(a)])
            n = np.cross(up, across)                            # outward
            n = n if n @ o > 0 else -n
            m = np.stack([np.cross(up, n), up, n], 1)
            c = np.array([8.0, 0, 8.0]) + o * (r0 + r1) / 2 + np.array([0, (y0 + y1) / 2, 0]) - n * THICK / 2
            wide = 2 * max(r0, r1) * T16
            faces = ['south'] + ['north'] * (i >= len(profile) - 3) + ['up'] * (i >= len(profile) - 3) + ['down'] * (i == 0 or last)
            out.append((c, np.array([wide / 2, ln / 2 + (0 if last else 0.15), THICK / 2]), m, faces, k, max(0.0, down[i] - (0 if last else 0.15))))
    return out


def stave_element(s):
    c, h, m, faces, k, v = s
    w, t = 2 * h[0], 2 * h[1]
    a = 3 * (15 - k) + 1.5                                      # 3 texels a stave, so the clay's rings run on round the pot
    u0, u1 = max(0.0, a - w / 2), max(0.0, a - w / 2) + w
    px = {'south': [u0, v, u1, v + t], 'north': [u1, v, u0, v + t], 'up': [u0, 0, u1, THICK], 'down': [u0, 28, u1, 28 + THICK]}
    uv = {f: [q / 4 for q in r] for f, r in px.items()}         # the texture is 64 across
    e = {'from': [r3(x) for x in c - h], 'to': [r3(x) for x in c + h]}
    x, y, z = (r3(d) for d in kit.euler(m))
    if x or y or z:
        e['rotation'] = {'origin': [r3(q) for q in c], 'x': x, 'y': y, 'z': z}
    e['faces'] = {f: {'uv': [r3(q) for q in uv[f]], 'texture': '#clay'} for f in faces}
    return e


def pot(profile):
    lip_y = profile[-1][1] - 2
    els = [stave_element(s) for s in staves([(r, y + 0.15) for r, y in profile])]
    a = profile[-2][0] - 0.75                                    # soil: four strips make an octagon, its edge inside the wall
    w = r3(a * math.tan(math.pi / 8))
    for n in range(4):
        y = lip_y + 0.8 - 0.2 * n
        e = {'from': [r3(8 - a), r3(y - 1), r3(8 - w)], 'to': [r3(8 + a), r3(y), r3(8 + w)]}
        if n:
            e['rotation'] = {'origin': [8, 8, 8], 'x': 0, 'y': 45 * n, 'z': 0}
        e['faces'] = {'up': {'uv': [r3(8 - a), r3(8 - w), r3(8 + a), r3(8 + w)], 'texture': '#soil'}}
        els.append(e)
    return {'ambientocclusion': False, 'textures': {'particle': CLAY, 'clay': CLAY, 'soil': SOIL}, 'elements': els}


def plant(tex, y, wide):
    """The tuft's own two crossed leaves, cut to fit the opening, at the tuft's own scale."""
    a, b = 8 - wide / 2, 8 + wide / 2
    els = []
    for f, t, faces in (([a, y, 8], [b, y + 16, 8], ('north', 'south')), ([8, y, a], [8, y + 16, b], ('west', 'east'))):
        els.append({'from': f, 'to': t, 'shade': False, 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45},
                    'faces': {d: {'uv': [a, 0, b, 16], 'texture': '#cross'} for d in faces}})
    return {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': {'particle': tex, 'cross': tex}, 'elements': els}


H, SOIL_Y, W = 10, 8, 3                                          # planter: height, soil, wall


def box(f, t, tex, faces):
    uv = {'up': lambda: [f[0], f[2], t[0], t[2]], 'down': lambda: [f[0], 16 - t[2], t[0], 16 - f[2]],
          'north': lambda: [16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]], 'south': lambda: [f[0], 16 - t[1], t[0], 16 - f[1]],
          'west': lambda: [f[2], 16 - t[1], t[2], 16 - f[1]], 'east': lambda: [16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]]}
    return {'from': list(f), 'to': list(t), 'faces': {d: {'uv': uv[d](), 'texture': '#' + tex} for d in faces}}


def planter():
    """The pieces, drawn for the north side and the north-east corner; the block state turns them."""
    lo = H - 3
    P = {'middle': [box((W, 0, W), (16 - W, SOIL_Y, 16 - W), 'soil', ['up']), box((W, 0, W), (16 - W, 1, 16 - W), 'stone', ['down'])],
         'open': [box((W, 0, 0), (16 - W, SOIL_Y, W), 'soil', ['up']), box((W, 0, 0), (16 - W, 1, W), 'stone', ['down'])],
         'wall': [box((W, 0, 1), (16 - W, lo, W), 'stone', ['north', 'down']), box((W, lo, 0), (16 - W, H, W), 'rim', ['north', 'south', 'up', 'down'])]}
    a, b = 16 - W, 16
    # corner cell x a..16, z 0..W
    P['corner_out'] = [box((a, 0, 1), (15, lo, W), 'stone', ['north', 'east', 'down']), box((a, lo, 0), (b, H, W), 'rim', ['north', 'east', 'up', 'down'])]
    P['corner_along_x'] = [box((a, 0, 1), (b, lo, W), 'stone', ['north', 'down']), box((a, lo, 0), (b, H, W), 'rim', ['north', 'south', 'up', 'down'])]
    P['corner_along_z'] = [box((a, 0, 0), (15, lo, W), 'stone', ['east', 'down']), box((a, lo, 0), (b, H, W), 'rim', ['east', 'west', 'up', 'down'])]
    P['corner_in'] = [box((a, 0, 0), (15, lo, W), 'stone', ['east', 'down']), box((15, 0, 1), (b, lo, W), 'stone', ['north', 'down']),
                      box((a, lo, 0), (b, H, W), 'rim', ['north', 'east', 'south', 'west', 'up', 'down'])]
    P['corner_soil'] = [box((a, 0, 0), (b, SOIL_Y, W), 'soil', ['up']), box((a, 0, 0), (b, 1, W), 'stone', ['down'])]
    return {n: {'textures': {'particle': STONE, 'stone': STONE, 'rim': RIM, 'soil': SOIL}, 'elements': e} for n, e in P.items()}


SIDES = ['north', 'east', 'south', 'west']
DIAG = ['north_east', 'south_east', 'south_west', 'north_west']


def planter_state():
    M = lambda n, r: {'model': f'mcslime:block/labyrinth_planter/{n}', **({'y': 90 * r} if r else {})}
    parts = [{'apply': M('middle', 0)}]
    s = lambda b: 'true' if b else 'false'
    for r in range(4):
        n, e, d = SIDES[r], SIDES[(r + 1) % 4], DIAG[r]
        parts += [{'when': {n: s(1)}, 'apply': M('open', r)}, {'when': {n: s(0)}, 'apply': M('wall', r)},
                  {'when': {n: s(0), e: s(0)}, 'apply': M('corner_out', r)}, {'when': {n: s(0), e: s(1)}, 'apply': M('corner_along_x', r)},
                  {'when': {n: s(1), e: s(0)}, 'apply': M('corner_along_z', r)},
                  {'when': {n: s(1), e: s(1), d: s(0)}, 'apply': M('corner_in', r)}, {'when': {n: s(1), e: s(1), d: s(1)}, 'apply': M('corner_soil', r)}]
    parts += [{'when': {'plant': p}, 'apply': {'model': f'mcslime:block/labyrinth_planter/plant_{p}'}} for p in PLANTS]
    return {'multipart': parts}


def turned(e, r):
    """An unturned box after the block state's y turn (clockwise seen from above): for the item and the previews."""
    f, t, faces = e['from'], e['to'], e['faces']
    nxt = {'north': 'east', 'east': 'south', 'south': 'west', 'west': 'north', 'up': 'up', 'down': 'down'}
    for _ in range(r):
        f, t = [16 - t[2], f[1], f[0]], [16 - f[2], t[1], t[0]]
        faces = {nxt[k]: v for k, v in faces.items()}
    return {**e, 'from': f, 'to': t, 'faces': faces}


def files():
    out = {}
    for n, prof in POTS.items():
        b = f'labyrinth_pot_{n}'
        y, wide = prof[-1][1] - 2, 2 * math.floor(prof[-1][0] - 0.5)
        out[f'models/block/labyrinth_pot/{n}.json'] = pot(prof)
        for p, tex in PLANTS.items():
            out[f'models/block/labyrinth_pot/{n}_plant_{p}.json'] = plant(tex, min(y, 16), wide)
        out[f'blockstates/{b}.json'] = {'multipart': [{'apply': {'model': f'mcslime:block/labyrinth_pot/{n}'}}]
                                        + [{'when': {'plant': p}, 'apply': {'model': f'mcslime:block/labyrinth_pot/{n}_plant_{p}'}} for p in PLANTS]}
        out[f'models/item/{b}.json'] = {'parent': 'minecraft:block/block', **pot(prof)}
        out[f'items/{b}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{b}'}}
    P = planter()
    out.update({f'models/block/labyrinth_planter/{n}.json': m for n, m in P.items()})
    out.update({f'models/block/labyrinth_planter/plant_{p}.json': plant(tex, SOIL_Y, 14) for p, tex in PLANTS.items()})
    out['blockstates/labyrinth_planter.json'] = planter_state()
    els = P['middle']['elements'] + [turned(e, r) for r in range(4) for n in ('wall', 'corner_out') for e in P[n]['elements']]
    out['models/item/labyrinth_planter.json'] = {'parent': 'minecraft:block/block', **P['middle'], 'elements': els}
    out['items/labyrinth_planter.json'] = {'model': {'type': 'minecraft:model', 'model': 'mcslime:item/labyrinth_planter'}}
    return {os.path.join(RES, *k.split('/')): kit.dumps(v) for k, v in out.items()}


if __name__ == '__main__':
    sys.exit(kit.write(files()))
