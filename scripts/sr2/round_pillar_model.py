"""The labyrinth's round stone pillars (SR2 cellHub_Tower_E: labyrinthPillar02 and labyrinthPillar01C with its
labyPillar_Center02 ring), as block models. User (2026-12-22) on Tower E's voxel ones: 「這部分應該是柱子」.

A pillar is 3 x 3 blocks across, one layer a block high. Each 16-sided slice (up to 4 a layer, radii measured on SR2's
mesh every 0.25 m) is 16 wedges turned in 22.5 degree steps. Every cell draws just the outside that lies in it: a side
cell (north, east, south, west) the middle wedge and the near part of the two beside it, a corner cell the slanting
wedge and the rest of those two, each with one model turned by the blockstate. So where a wall stands in one of the
cells, the pillar runs into it without a gap. Neighbouring wedges stand at different heights, so no two level faces
share a plane. The ring of the second pillar is 16 bars round a level axis, turned 0..150 degrees round the pillar in
30 degree steps, three slices thick; each slice is drawn by the cell its middle is in.

Run: python scripts/sr2/round_pillar_model.py   (models, blockstates, item models; checks bounds), then check_hairlines.py
"""
import json
import math
import os
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime')
TEX = 'mcslime:block/labyrinth_sky_smooth'
# circumradius in px (1/16 block), bottom up, 4 a layer: SR2's profile
TAPERED = [34.4, 34.4, 30.4, 32.6, 32.6, 30.1, 26.5, 27.1, 27.5, 27.5, 25.6, 25.2, 24.9, 24.4, 23.9, 23.3,
           22.8, 22.3, 21.8, 21.3, 20.8, 20.3, 19.7, 19.2, 18.7, 18.2, 17.7, 17.2, 17.0, 16.8, 16.5, 16.3,
           16.1, 15.8, 15.6, 15.3, 15.1, 14.9, 14.6, 14.4, 16.8, 18.3, 18.0, 17.3, 19.0, 20.3, 30.5, 31.8,
           31.3, 32.5, 33.8, 34.7]
RINGED = ([36.7, 36.0, 33.5, 28.0, 22.3, 22.3, 22.3] + [18.6] * 33 + [18.9, 20.8, 21.3, 21.9, 21.9, 19.7] + [0] * 14
          + [18.1, 21.3, 21.9, 21.6, 21.0, 20.5] + [18.6] * 5 + [24.5, 25.0, 25.2, 25.4, 26.6, 32.2, 33.4, 34.2, 31.9, 35.1, 35.9, 36.7, 37.6])
RING = dict(y=13.285 * 16, r_in=17.9, r_out=35.0, thick=45.0, lobe=47.3, k=1, layers=range(9, 18))
SMALL = 0.7   # the labyrinth's buildings at 70%: the same pillars, 9 and 15 layers high
RING_SMALL = dict({k: v * SMALL for k, v in RING.items() if k != 'layers'}, y=RING['y'] * 15 / 21, layers=range(6, 13))
STAGGER = [0.4 * k for k in (0, 2, 1, 3)]     # by wedge number mod 4: neighbours 0.4 px or more apart
LAP = 0.1     # px: neighbours reach past the edge they share, or a pixel of sky shows through it now and then
# where one face is cut in two at a cell's border, one part goes on UNDER_LAP under the other, UNDER deep: a look in along
# the face slips between them from atan(UNDER_LAP / UNDER) = 88 degrees off (at 0.1 and 0.1 it did from 45, seen in game)
UNDER, UNDER_LAP = 0.02, 0.47
THIN = 1.0    # px
DEEP = 4.0    # px: an underside less deep is not seen, but the wedges' sides over it are, from above: they stay as light as the outside
RIM = 1.8     # px: over (or under) a level part the wedges' sides show for as much as they differ in height (STAGGER, 1.2; the lid lies 1.6 down)
# The light is painted in and the game's own left out (shade_direction_override up = 1.0; 26.3 no longer reads "shade").
# By itself the game lights a face by the way it looks (up 1.0, north and south 0.8, east and west 0.6, down 0.5), so
# where a wedge shows a hair of its side at a seam, or a ledge is thinner than a pixel, that hair was lit unlike the
# face beside it: dots and dashes. Here everything of one wedge that can show as a hair is as bright as its face.
SHADES = {'a': 0.6, 'm': 0.7, 'b': 0.8, 'under': 0.5}   # a: looks more or less east (this model's), m: 45 degrees, b: south
PLAIN = [12.2, 1.2, 12.8, 1.8]   # uv of texels in the stone's mean colour: a hair must not show the texture's dark border
CELLS = [(x, z) for x in (-1, 0, 1) for z in (-1, 0, 1)]
R16 = math.cos(math.radians(11.25))


def shrunk(prof, layers):
    """The profile at 70%, sampled again for that many layers."""
    step = len(prof) / (4 * layers)
    return [round(prof[int((i + 0.5) * step)] * SMALL, 1) for i in range(4 * layers)]


def slices(prof):
    """(y0, y1, r) per layer: equal radii in a layer run together."""
    out = []
    for i, r in enumerate(prof):
        if r and out and out[-1][1] == i * 4 and out[-1][2] == r and i % 4:
            out[-1][1] = i * 4 + 4
        elif r:
            out.append([i * 4, i * 4 + 4, r])
    return out


def face(u0, v0, u1, v1):
    return {'uv': [round(max(0, min(16, t)), 3) for t in (u0, v0, u1, v1)], 'texture': '#stone'}


def wedge(k, y0, y1, r, below, above, corner):
    """Wedge k (0..4: 0, 22.5, 45, 67.5, 90 degrees from east towards south) of the east side cell or the south-east corner
    cell: the part of its outside in that cell (they meet at z = 8 px from the axis), in one to three pieces up the height."""
    ap, half = r * R16, r * math.sin(math.radians(11.25))
    a = 22.5 * k
    s0, s1 = -half, half                                # along the face, towards south
    if abs(k) == 1:                                     # 22.5 degrees: cut where it crosses from the side cell to the corner
        cut = (8 - ap * math.sin(math.radians(22.5))) / math.cos(math.radians(22.5))
        cut = max(-half, min(half, cut))
        s0, s1 = (cut, half) if corner else (-half, cut)
        if k < 0:
            s0, s1 = -s1, -s0
    if k == 3:                                          # the mirror image, across the corner cell
        cut = (8 - ap * math.sin(math.radians(22.5))) / math.cos(math.radians(22.5))
        s0, s1 = -half, -max(-half, min(half, cut))
    if s1 - s0 < 0.05:
        return []
    under = 0.0
    if corner and k != 2:                               # the cut-off part goes on a little under the side cell's part of the face
        under = UNDER
        s0, s1 = (s0 - UNDER_LAP, s1 + LAP / 2) if k == 1 else (s0 - LAP / 2, s1 + UNDER_LAP)
    else:
        s0, s1 = s0 - (LAP / 2 if s0 == -half else 0), s1 + (LAP / 2 if s1 == half else 0)
    cx, cz = -8.0, -8.0 if corner else 8.0              # the pillar's axis from this cell's corner
    inner = max(half + 2 * LAP, ap - 15.9)              # short of the axis: a quarter turn on, the wedge at the same height begins
    lo = cx + inner + under
    d = STAGGER[k % 4] + (LAP / 2 if under else 0)
    w = s1 - s0
    off = max(0, (k % 4 * 5) % max(1, int(17 - 2 * half)) + s0 + half)
    lit = '#' + ('m' if k == 2 else 'b' if k == 3 else 'a')
    v1 = 16 - y0 % 16
    v0 = v1 - (y1 - y0)
    e = {'from': [round(lo, 3), round(y0 - d, 3), round(cz + s0, 3)], 'to': [round(cx + ap - under, 3), round(y1 - d, 3), round(cz + s1, 3)],
         'faces': {'east': face(off, v0, off + w, v1)}}
    if a:
        e['rotation'] = {'origin': [cx, 8, cz], 'axis': 'y', 'angle': -a}
    L = ap - inner - 2 * under
    # neighbours change radius at different heights (STAGGER): the thicker one shows a bit of its side there
    e['faces']['north'] = e['faces']['south'] = face(0, v0, L, v1)
    if not above:                                       # the very top: STAGGER leaves a bit of the inner end standing over the lower neighbours
        e['faces']['west'] = face(off, v0, off + w, v1)
    if above < r:
        e['faces']['up'] = face(0, off, L, off + w)
    if below < r:
        e['faces']['down'] = face(0, off, L, off + w)
    e['shade_direction_override'] = 'up'
    top, foot = above < r and not (above and r - above < THIN), below < r and not (below and r - below < THIN)
    for s, f in e['faces'].items():
        f['texture'] = '#stone' if s == 'up' and top else '#under' if s == 'down' and foot else lit
        if s == 'up' and not top or s == 'down' and not foot:
            f['uv'] = PLAIN
    # beside a wide level part the sides are as bright as that part, not as the outside: a rim of its own
    out = []
    ya, yb = e['from'][1], e['to'][1]
    dark = foot and r - below >= DEEP
    cuts = [ya] + [round(ya + RIM, 3)] * dark + [round(yb - RIM, 3)] * top + [yb]
    for a0, a1 in zip(cuts, cuts[1:]):
        q = {**e, 'from': [e['from'][0], a0, e['from'][2]], 'to': [e['to'][0], a1, e['to'][2]], 'faces': {}}
        side = '#stone' if top and a1 == yb else '#under' if dark and a0 == ya else lit
        for s, f in e['faces'].items():
            if s == 'up' and a1 != yb or s == 'down' and a0 != ya or s == 'west' and a1 != yb:
                continue
            f = dict(f)
            if s not in ('up', 'down'):
                u0, w0, u1, w1 = f['uv']
                f['uv'] = [u0, round(w1 - (a1 - ya), 3), u1, round(w1 - (a0 - ya), 3)]
                if s != 'east':
                    f = {'uv': PLAIN, 'texture': side}
            q['faces'][s] = f
        out.append(q)
    return out


def column(prof, corner):
    """layer -> elements of the east side cell, or of the south-east corner cell."""
    S = slices(prof)
    out = {}
    for i, (y0, y1, r) in enumerate(S):
        below = S[i - 1][2] if i and S[i - 1][1] == y0 else 0
        above = S[i + 1][2] if i + 1 < len(S) and S[i + 1][0] == y1 else 0
        L = y0 // 16
        for k in ((1, 2, 3) if corner else (-1, 0, 1)):
            out.setdefault(L, []).extend(wedge(k, y0 - 16 * L, y1 - 16 * L, r, below, above, corner))
    return out


def cap(prof):
    """The middle cell's lid under the top slice: the wedges stop short of the axis, so from above one looked into the
    pillar. Eight bars across, each a little lower than the last, in thirds (no face is longer than the texture)."""
    y = slices(prof)[-1][1] - 16 * (len(prof) // 4 - 1) - max(STAGGER) - 0.4
    r = max(0.0, prof[-1] * R16 - 15.9) + 1
    w = r * math.tan(math.radians(11.25)) + LAP
    out = []
    for k in range(8):
        for s in (-1, 0, 1):
            a, b = 8 + (s - 0.5) * r * 2 / 3, 8 + (s + 0.5) * r * 2 / 3
            e = {'shade_direction_override': 'up', 'from': [round(a, 3), round(y - 1 - 0.05 * k, 3), round(8 - w, 3)], 'to': [round(b, 3), round(y - 0.05 * k, 3), round(8 + w, 3)],
                 'faces': {'up': face(0, 0, b - a, 2 * w)}}
            if k:
                e['rotation'] = {'origin': [8, 8, 8], 'axis': 'y', 'angle': 22.5 * k if k <= 4 else 22.5 * k - 180}
            out.append(e)
    return out


def ring(turn, R):
    """[(centre from the middle cell's layer 0 corner, element)] of the ring whose axis points 30 * turn degrees clockwise
    from +z seen from above. Modelled with its axis along x: turned round x first, then round y (the game's order)."""
    psi = math.radians(30 * turn)                       # axis (sin -> x): +z turned clockwise goes to -x
    ax = (-math.sin(psi), math.cos(psi))                # x, z of the axis
    yaw = math.degrees(math.atan2(-ax[1], ax[0]))       # the y turn that takes +x onto the axis (x -> x cos, -sin z)
    side = (math.sin(math.radians(yaw)), math.cos(math.radians(yaw)))   # where +z goes
    out = []

    def light(theta, s):
        """The game's light for side s of a bar turned theta, as a texture of the painted ones: the nearest axis, up and down first."""
        a, b = math.radians(theta), math.radians(yaw)
        x, y, z = {'up': (0, 1, 0), 'down': (0, -1, 0), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'south': (0, 0, 1), 'north': (0, 0, -1)}[s]
        y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
        x, z = x * math.cos(b) + z * math.sin(b), z * math.cos(b) - x * math.sin(b)
        k = max(range(3), key=lambda i: round((abs(y), abs(z), abs(x))[i], 4))
        return '#' + (('stone' if y > 0 else 'under'), 'b', 'a')[k]

    def bar(theta, r0, r1, wide, thick, slot, ends, cap):
        t = math.radians(theta)                         # round x: +y towards +z
        rm = (r0 + r1) / 2
        for s in range(3):
            tk = thick / 3
            o = (s - 1) * tk
            lap, under = (UNDER_LAP, UNDER) if s == 1 else (0, 0)   # the middle slice goes on a little under the outer two
            c = [8 + ax[0] * o + side[0] * rm * math.sin(t), R['y'] + rm * math.cos(t), 8 + ax[1] * o + side[1] * rm * math.sin(t)]
            f = {'up': face(0, slot, tk, slot + wide)}
            if cap:
                f['down'] = face(0, slot, tk, slot + wide)
            u = (0, 16 - (r1 - r0), wide, 16)
            if s == 0:
                f['west'] = face(*u)
            if s == 2:
                f['east'] = face(*u)
            if ends or s != 1:                          # neighbouring bars differ in thickness: the step between them has a side
                f['north'], f['south'] = face(0, 0, tk, r1 - r0), face(0, 0, tk, r1 - r0)
            for q in f:                                 # that step is as bright as the flat face it stands on
                hair = q in ('north', 'south') and not ends
                f[q]['texture'] = light(theta, ('west', 'east')[s // 2] if hair else q)
                if hair:
                    f[q]['uv'] = PLAIN
            h = (tk / 2 + lap, (r1 - r0) / 2 - under, wide / 2 + (-under if ends else LAP / 2))
            out.append((c, dict(h=h, faces=f, rot=(theta, yaw))))

    for i in range(16):
        w = 2 * R['r_out'] * math.sin(math.radians(11.25))
        # the flat faces of neighbouring bars lie over each other near the hole: four thicknesses
        bar(22.5 * i, R['r_in'], R['r_out'] * R16, w, R['thick'] - (0, .9, .45, 1.35)[i % 4], i % 3, False, True)
    for th in (0, 180):
        bar(th, R['r_out'] - 3 * R['k'], R['lobe'], 13.0 * R['k'], R['thick'] - 3.0, 1, True, False)
        bar(th + 22.5, R['r_out'] - 5 * R['k'], R['r_out'] + 6 * R['k'], 9.0 * R['k'], R['thick'] - 3.6, 2, True, False)
        bar(th - 22.5, R['r_out'] - 5 * R['k'], R['r_out'] + 6 * R['k'], 9.0 * R['k'], R['thick'] - 4.2, 2, True, False)
    return out


def ring_cells(turn, R):
    """(layer, dx, dz) -> elements: every slice of a bar in the cell its middle is in (the nearest of the 3 x 3)."""
    out, layers = {}, R['layers']
    for c, b in ring(turn, R):
        L = max(min(layers), min(max(layers), int(c[1] // 16)))
        dx, dz = (max(-1, min(1, int(c[i] // 16))) for i in (0, 2))
        p = (c[0] - 16 * dx, c[1] - 16 * L, c[2] - 16 * dz)
        out.setdefault((L, dx, dz), []).append({
            'from': [round(p[j] - b['h'][j], 3) for j in range(3)], 'to': [round(p[j] + b['h'][j], 3) for j in range(3)],
            'shade_direction_override': 'up', 'rotation': {'origin': [round(v, 3) for v in p], 'x': round(b['rot'][0], 3), 'y': round(b['rot'][1], 3), 'z': 0},
            'faces': b['faces']})
    return out


def dump(path, d):
    p = os.path.join(ROOT, *path.split('/'))
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump(d, f, indent=1)
        f.write('\n')


def shades(turned):
    """The painted light of a side or corner model, as it stands or turned a quarter (its east then looks south)."""
    t = {k: f'{TEX}_shade{round(v * 100)}' for k, v in SHADES.items()}
    if turned:
        t['a'], t['b'] = t['b'], t['a']
    return t


def model(els):
    for e in els:
        for a, b in zip(e['from'], e['to']):
            assert -16 <= a < b <= 32, e
    return {'ambientocclusion': False, 'textures': {'stone': TEX, **shades(False), 'particle': TEX}, 'elements': els}


def small(prof, with_ring):
    """The item: the whole pillar at 1/n size, every wedge in one model."""
    n = len(prof) / 4 / 16 * 16
    k = 1 / n
    out = []

    def shrink(e, off):
        q = {'from': [round(8 + (v + o - 8) * k if i != 1 else (v + o) * k, 4) for i, (v, o) in enumerate(zip(e['from'], off))],
             'to': [round(8 + (v + o - 8) * k if i != 1 else (v + o) * k, 4) for i, (v, o) in enumerate(zip(e['to'], off))],
             'faces': {s: dict(f, texture='#stone') for s, f in e['faces'].items()}}   # an item is lit by its own light
        if 'rotation' in e:
            r = dict(e['rotation'])
            r['origin'] = [round(8 + (v + o - 8) * k if i != 1 else (v + o) * k, 4) for i, (v, o) in enumerate(zip(r['origin'], off))]
            q['rotation'] = r
        return q
    for corner in (False, True):
        for L, els in column(prof, corner).items():
            for e in els:
                for t in range(4):
                    a = e.get('rotation', {}).get('angle', 0) - 90 * t
                    f = dict(e, rotation={'origin': [-8, 8, -8 if corner else 8], 'axis': 'y', 'angle': (a + 180) % 360 - 180})
                    out.append(shrink(f, (16, 16 * L, 16 if corner else 0)))
    out += [shrink(e, (0, 16 * (len(prof) // 4 - 1), 0)) for e in cap(prof)]
    if with_ring:
        for (L, dx, dz), els in ring_cells(0, with_ring).items():
            out += [shrink(e, (16 * dx, 16 * L, 16 * dz)) for e in els]
    return {'parent': 'minecraft:block/block', 'textures': {'stone': TEX, 'particle': TEX}, 'elements': out}


def shade_textures():
    """The stone in each painted light."""
    from PIL import Image
    tex = os.path.join(ROOT, 'textures', *TEX.split(':')[1].split('/'))
    r, g, b, a = Image.open(tex + '.png').convert('RGBA').crop((0, 0, 16, 16)).split()
    for f in SHADES.values():
        Image.merge('RGBA', [c.point(lambda v: round(v * f)) for c in (r, g, b)] + [a]).save(f'{tex}_shade{round(f * 100)}.png')


def write(name, prof, turns):
    turned = {False: {'east': 0, 'south': 90, 'west': 180, 'north': 270},
              True: {'south_east': 0, 'south_west': 90, 'north_west': 180, 'north_east': 270}}
    parts = [{'apply': {'model': f'mcslime:block/{name}/core'}}]
    dump(f'models/block/{name}/core.json', {'textures': {'particle': TEX}})
    seen = {}
    for corner in (False, True):
        for L, els in sorted(column(prof, corner).items()):
            key = json.dumps(els)
            if key not in seen:
                seen[key] = f'{name}/{"corner" if corner else "layer"}{L}'
                dump(f'models/block/{seen[key]}.json', model(els))
                dump(f'models/block/{seen[key]}_turned.json', {'parent': f'mcslime:block/{seen[key]}', 'textures': shades(True)})
            for s, y in turned[corner].items():
                a = {'model': f'mcslime:block/{seen[key]}' + ('_turned' if y % 180 else '')}
                if y:
                    a['y'] = y
                parts.append({'when': {'layer': str(L), 'cell': s}, 'apply': a})
    cellname = {(0, 0): 'middle', (1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north',
                (1, 1): 'south_east', (-1, 1): 'south_west', (1, -1): 'north_east', (-1, -1): 'north_west'}
    dump(f'models/block/{name}/cap.json', model(cap(prof)))
    parts.append({'when': {'layer': str(len(prof) // 4 - 1), 'cell': 'middle'}, 'apply': {'model': f'mcslime:block/{name}/cap'}})
    n = 0
    for t in range(3 if turns else 0):
        for (L, dx, dz), els in sorted(ring_cells(t, turns).items()):
            f = f'{name}/ring{t}_{L}_{cellname[dx, dz]}'
            dump(f'models/block/{f}.json', model(els))
            dump(f'models/block/{f}_turned.json', {'parent': f'mcslime:block/{f}', 'textures': shades(True)})
            n += 1
            parts.append({'when': {'layer': str(L), 'cell': cellname[dx, dz], 'turn': str(t)}, 'apply': {'model': f'mcslime:block/{f}'}})
            parts.append({'when': {'layer': str(L), 'cell': cellname[-dz, dx], 'turn': str(t + 3)}, 'apply': {'model': f'mcslime:block/{f}_turned', 'y': 90}})
    dump(f'blockstates/{name}.json', {'multipart': parts})
    dump(f'models/item/{name}.json', small(prof, turns))
    dump(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}})
    print(name, len(prof) / 4, 'layers,', len(seen), 'layer models,', n, 'ring models')
    print('  layer radii px:', [int(max(prof[i:i + 4])) for i in range(0, len(prof), 4)])


if __name__ == '__main__':
    assert len(TAPERED) == 13 * 4 and len(RINGED) == 21 * 4, (len(TAPERED), len(RINGED))
    shade_textures()
    write('labyrinth_pillar_tapered', TAPERED, None)
    write('labyrinth_pillar_ringed', RINGED, RING)
    write('labyrinth_pillar_tapered_small', shrunk(TAPERED, 9), None)
    write('labyrinth_pillar_ringed_small', shrunk(RINGED, 15), RING_SMALL)
