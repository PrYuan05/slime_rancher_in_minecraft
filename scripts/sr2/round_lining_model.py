"""Round tubes, barrel vaults and round arches out of turned elements: the block labyrinth_round_lining.

The user's rules: what is round is built of turned elements, not of stairs, and the connection's tube is a round stone pipe as in
the recording. A section is one round opening seen along its axis: a circle, or half of one over straight walls. Every cell its edge
runs through gets one `part`, which draws the flat pieces of the curve that lie nearest to it, 11.25 degrees each, as SR2's own
meshes have them. The cells outside are plain blocks, those inside are empty.

  stone  a skin 3 px or more thick. Where the end of it can be seen (ends) it stands 1 or 2 px proud, neighbours by turns, so no
         two faces share a plane, and the wall round it is drawn flush: of the same stone, or of dark rock where it stands in water
  glass  a pane, with the metal ring of the stone beside it at an end, as SR2's rings sit between stone and glass: gold at the lower
         end, dark steel at the higher one (the recording, 4:36: gold is what one sees ahead on the way north)
  rock   the wall of the tank round the glass; its cells hold water
  rim    the other way about: the outside of a round thing, the stone within the circle
  lamp   SR2's labyLampWall03 in the side of the tube: labyrinth_ceiling_lamp's own model, laid on its side and let into the skin

`part` also says which way the section looks: along z, or along x (drawn turned by 90 degrees). connection_70.py lays the cells and
calls write(); the numbers follow from what is laid, so there is no item, only structures that this script writes together.

The stone is labyrinth_bridge_arch's texture and its shades (bridge_arch_model.py), the gold the flat tones of the brass rings, the
glass one texel of vanilla's light blue stained glass. Light is painted in, for the game lights a turned face by its nearest axis.
"""
import json
import math
import os

import numpy as np
from PIL import Image

import bridge_arch_model as arches

ROOT = arches.ROOT
JAVA = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'java', 'com', 'pryuan', 'mcslime', 'block')
NAME = 'labyrinth_round_lining'
STEP = 11.25
# r: inner radius, px; cx, cy: where in its cell the middle lies, px across (8 if not given) and up; low: the lowest row of cells,
# counted from the middle's; band: thickness of the skin; step: degrees a flat piece covers, if not STEP; full: how much of a cell has to
# lie inside to leave it empty
SECTIONS = {
    'tube': dict(r=62, cy=8, low=-3, band=3),                       # labyBuildingCylinder_Hollow: 3.81 blocks
    'bay': dict(r=71, cy=8, low=-3, band=2, glass=True),            # labyCurvedGlassFull: 4.42
    'tank': dict(r=128, cy=8, low=-3, band=3, step=5.625, rock=True),
    'arch16': dict(r=16, cx=0, cy=0, low=0, band=3, step=22.5),     # the alcove's windows, two cells wide
    'arch40': dict(r=40, cy=0, low=0, band=6),
    'arch56': dict(r=56, cy=0, low=0, band=6),
    'vault56': dict(r=56, cy=0, low=0, band=3),
    'vault72': dict(r=72, cy=0, low=0, band=3),
    'vault88': dict(r=88, cy=0, low=0, band=3),
    'frame88': dict(r=88, cy=0, low=-5, band=8),
    'rim136': dict(r=136, cy=0, low=-9, band=3, step=5.625, rim=True),      # the stone ring round it
    'arch24': dict(r=24, cy=0, low=0, band=3, step=22.5),          # the garden tower's door and niches, three cells wide
    'gate39': dict(r=39, cy=8, low=-3, band=6, full=0.9),                       # the button room's round doorway, five cells wide
    'slab40': dict(r=40, cy=0, low=0, band=3, rim=True),            # the round top of the slab in its fountain
}
RING = ((61, 64, 5, 1), (64, 68, 3, -1), (68, 72, 5, 0))            # the gold ring: from, to px from the middle (1 px into the glass), how far it stands out, tone
TONES = ('deep', 'dark', 'mid', 'light', 'hi')
STEEL = 'labyrinth_steel_flat_'                                     # the same five tones of labyrinth_steel
LAMP_OUT = 9.5                                                        # px the lamp is moved out of the wall
PARTS = {}                                                          # (section, ends, axis, a, q, lamp) -> number


def pixels(s, a, q):
    """distance from the middle of the 16 x 16 px of a cell, [up][across]"""
    x, y = np.meshgrid(np.arange(16) + 0.5 + a * 16 - s.get('cx', 8), np.arange(16) + 0.5 + q * 16 - s['cy'])
    return np.hypot(x, y)


def cells(name):
    """({cell the edge runs through}, {cell inside}), as (across, up) from the middle's cell"""
    s = SECTIONS[name]
    edge = s['r'] + (1 if s.get('glass') else 0)
    cut, inside = set(), set()
    for a in range(-9, 10):
        for q in range(s['low'], 10):
            d = pixels(s, a, q)
            if (d < edge).any():
                if s.get('rim') and (d > s['r']).mean() < 0.015:
                    inside.add((a, q))
                    continue
                (inside if (d < s['r']).mean() > (0.9999 if s.get('glass') else s.get('full', 0.985)) else cut).add((a, q))
    return cut, inside


def part(name, ends, axis, a, q, lamp=False):
    """the block state of one cell. ends: which end can be seen, '' or any of 'lh' (lower and higher coordinate along the axis), in capitals
    where the wall round it is rock"""
    n = PARTS.setdefault((name, ends, axis, a, q, lamp), len(PARTS))
    return f'mcslime:{NAME}[part={n}]'


# --- models ---

def turned(cell, s, r0, r1, phi, w, z0, z1, faces):
    """An element w along the curve from r0 to r1 px from the middle, looking phi degrees away from it: up is outward, down inward."""
    h = r1 - r0
    t = math.radians(phi - 90)
    R = np.array([[math.cos(t), -math.sin(t)], [math.sin(t), math.cos(t)]])
    c, y = math.cos(math.radians(phi)), math.sin(math.radians(phi))
    lo = np.array([8 - w / 2, 8 - math.floor(h / 2)])
    at = np.array([c * (r0 + r1) / 2 - cell[0] * 16 + s.get('cx', 8), y * (r0 + r1) / 2 - cell[1] * 16 + s['cy']])
    org = np.linalg.solve(np.eye(2) - R, at - R @ (lo + np.array([w, h]) / 2)) if abs(t) > 1e-9 else np.zeros(2)
    if abs(t) <= 1e-9:
        lo = at - np.array([w, h]) / 2
    e = {'from': [round(float(lo[0]), 3), round(float(lo[1]), 3), z0], 'to': [round(float(lo[0] + w), 3), round(float(lo[1] + h), 3), z1]}
    if abs(t) > 1e-9:
        e['rotation'] = {'origin': [round(float(org[0]), 3), round(float(org[1]), 3), 8], 'axis': 'z', 'angle': round(phi - 90, 3)}
    assert all(-16 <= v <= 32 for v in e['from'] + e['to']), (cell, phi, e)
    e['shade_direction_override'] = 'up'
    e['faces'] = faces
    return e


def shade(n, axis):
    """the stone's texture for a face looking along n = (across, up, along): the game's light, blended between the axes"""
    across, along = (0.6, 0.8) if axis == 'z' else (0.8, 0.6)
    v = int(round((n[0] ** 2 * across + n[2] ** 2 * along + n[1] ** 2 * (1.0 if n[1] > 0 else 0.5)) * 10)) * 10
    return '#s' + str(v)


def tone(phi, step, metal):
    """the ring's (g: gold, t: steel): light comes from above on the left"""
    v = 2 + step + (1 if math.cos(math.radians(phi - 120)) > 0.6 else -1 if math.cos(math.radians(phi - 120)) < -0.6 else 0)
    return f'#{metal}_' + TONES[max(0, min(4, v))]


def angles(s, name):
    """the middles of the flat pieces that show over the floor"""
    step = s.get('step', STEP)
    half = step / 2
    out = []
    for i in range(round(360 / step)):
        phi = (i + 0.5) * step
        top = max(s['r'] * math.sin(math.radians(phi + d)) for d in (-half, half))
        if top > s['low'] * 16 - s['cy'] + 0.5:
            out.append((i, phi))
    return out


def models(name, ends, axis, cut):
    """{cell: its elements} for one section seen from its lower end; along x the drawing is turned, so its lower end is the far one"""
    s = SECTIONS[name]
    if axis == 'x':
        ends = ends.translate(str.maketrans('lhLH', 'hlHL'))
    rock = {e.lower() for e in ends if e.isupper()}
    ends = ends.lower()
    out = {c: [] for c in cut}
    near = lambda phi, r: min(cut, key=lambda c: (c[0] * 16 + 8 - s.get('cx', 8) - r * math.cos(math.radians(phi))) ** 2 + (c[1] * 16 + 8 - s['cy'] - r * math.sin(math.radians(phi))) ** 2)
    r, b = s['r'], s['band']
    half = math.tan(math.radians(s.get('step', STEP) / 2))
    for i, phi in angles(s, name):
        c, y = math.cos(math.radians(phi)), math.sin(math.radians(phi))
        cell = near(phi, r)
        if s.get('glass'):
            w = round(2 * r * half, 3)
            out[cell].append(turned(cell, s, r, r + b, phi, w, 0, 16, {'down': {'uv': [6, 6, 7, 7], 'texture': '#pane'}, 'up': {'uv': [6, 6, 7, 7], 'texture': '#pane'}}))
            for r0, r1, deep, step in RING if ends else ():
                w = math.ceil(2 * r1 * half) + 1
                deep = deep - (i % 2) * 0.5
                z0, z1 = (0, deep) if ends == 'l' else (16 - deep, 16)
                metal = 'g' if ends == 'l' else 't'
                flat = {'uv': [4, 4, 12, 6], 'texture': tone(phi, step, metal)}
                faces = {'south' if ends == 'l' else 'north': flat}
                if deep > 3:                                        # the groove between the two others: they cover its sides, a face there would only touch theirs
                    faces |= {'down': {'uv': [4, 4, 12, 6], 'texture': tone(phi + 180, step, metal)}, 'up': {'uv': [4, 4, 12, 6], 'texture': tone(phi, step - 1, metal)}}
                out[near(phi, r0)].append(turned(near(phi, r0), s, r0, r1, phi, w, z0, z1, faces))
            continue
        if s.get('rock'):                                           # one plain rock, lit by which way the face is told to look
            e = turned(cell, s, r, r + b, phi, 14, 0, 16, {'down': {'uv': [1, 0, 15, 16], 'texture': '#rock'}})
            e['shade_direction_override'] = 'down' if y > 0.7 else 'east' if y > 0.2 else 'north' if y > -0.2 else 'up'
            out[cell].append(e)
            continue
        if s.get('rim'):
            z0, z1 = (-1 - i % 2 if 'l' in ends else 0), (17 + i % 2 if 'h' in ends else 16)
            uv = lambda p, q, pw, ph: [round(v / 4, 4) for v in (p, q, p + pw, q + ph)]
            w = 2 * math.ceil(r * half)
            u0, v0, flat = i * 13 % (arches.SIDE - w), i * 7 % (arches.SIDE - 24), shade((0, 0, 1), axis)
            faces = {'up': {'uv': uv(u0, v0, w, z1 - z0), 'texture': shade((c, y, 0), axis)}, 'down': {'uv': arches.PLAIN, 'texture': flat}}
            for f, on in (('north', 'l'), ('south', 'h')):
                if on in ends:
                    faces[f] = {'uv': uv(u0, v0 + 8, w, b), 'texture': flat}
            out[cell].append(turned(cell, s, r - b, r, phi, w, z0, z1, faces))
            continue
        z0, z1 = (-1 - i % 2 if 'l' in ends else 0), (17 + i % 2 if 'h' in ends else 16)
        w = 2 * math.ceil((r + b if ends else r) * half)
        u0, v0 = i * 13 % (arches.SIDE - w), i * 7 % (arches.SIDE - 24)
        uv = lambda p, q, pw, ph: [round(v / 4, 4) for v in (p, q, p + pw, q + ph)]
        flat, under = shade((0, 0, 1), axis), shade((-c, -y, 0), axis)
        faces = {'down': {'uv': uv(u0, v0, w, z1 - z0), 'texture': under}}
        if ends:
            faces['up'] = {'uv': uv(u0, v0, w, z1 - z0), 'texture': shade((c, y, 0), axis)}
            for f in ('east', 'west'):                              # a hair of these shows at the joints: lit like the end beside it
                faces[f] = {'uv': arches.PLAIN, 'texture': flat}
            for f, on in (('north', 'l'), ('south', 'h')):
                if on in ends:
                    faces[f] = {'uv': uv(u0, v0 + 8, w, b), 'texture': flat}
        out[cell].append(turned(cell, s, r, r + b, phi, w, z0, z1, faces))
    if ends and not s.get('glass'):
        for (a, q), els in out.items():
            strips(els, pixels(s, a, q) <= r - b / 2 if s.get('rim') else pixels(s, a, q) >= r + b / 2, ends, {e: '#rock' if e in rock else shade((0, 0, 1), axis) for e in ends})
    return out


def strips(els, solid, ends, flat):
    """the wall round the opening, flush with it, in strips 2 px wide that end inside the skin"""
    rows = abs(int(solid[:, 0].sum()) - int(solid[:, 15].sum())) > abs(int(solid[0].sum()) - int(solid[15].sum()))
    boxes = []
    for t in range(0, 16, 2):
        line = solid[t] & solid[t + 1] if rows else solid[:, t] & solid[:, t + 1]
        on = np.flatnonzero(line)
        for run in np.split(on, np.flatnonzero(np.diff(on) > 1) + 1) if len(on) else ():
            lo, hi = int(run[0]), int(run[-1]) + 1
            last = next((x for x in boxes if x[1] == t and x[2:] == [lo, hi]), None)
            if last:
                last[1] = t + 2
            else:
                boxes.append([t, t + 2, lo, hi])
    for t0, t1, lo, hi in boxes:
        x0, x1, y0, y1 = (lo, hi, t0, t1) if rows else (t0, t1, lo, hi)
        faces = {}
        if 'l' in ends:
            faces['north'] = {'uv': [(32 - x1) / 4, (32 - y1) / 4, (32 - x0) / 4, (32 - y0) / 4] if flat['l'] != '#rock' else [16 - x1, 16 - y1, 16 - x0, 16 - y0], 'texture': flat['l'], 'cullface': 'north'}
        if 'h' in ends:
            faces['south'] = {'uv': [(16 + x0) / 4, (32 - y1) / 4, (16 + x1) / 4, (32 - y0) / 4] if flat['h'] != '#rock' else [x0, 16 - y1, x1, 16 - y0], 'texture': flat['h'], 'cullface': 'south'}
        els.append({'from': [x0, y0, 0], 'to': [x1, y1, 16], **({} if '#rock' in flat.values() else {'shade_direction_override': 'up'}), 'faces': faces})


def write():
    """models, block states and LabyrinthRoundLiningData.java for the parts laid so far"""
    folder = os.path.join(ROOT, 'models', 'block', NAME)
    for f in os.listdir(folder) if os.path.isdir(folder) else []:
        os.remove(os.path.join(folder, f))
    made, shown, most = {}, [], 0
    for (name, ends, axis, a, q, lamp), n in PARTS.items():
        if (name, ends, axis) not in made:
            made[name, ends, axis] = models(name, ends, axis, cells(name)[0])
        els = made[name, ends, axis][a, q]
        most = max(most, len(els))
        text = json.dumps(els)
        tex = {'particle': arches.TEX}
        for v in arches.LEVELS + (100,):
            if f'"#s{v}"' in text:
                tex[f's{v}'] = arches.TEX + ('' if v == 100 else f'_shade{v}')
        for t in TONES:
            if f'"#g_{t}"' in text:
                tex[f'g_{t}'] = f'mcslime:block/labyrinth_brass_flat_{t}'
            if f'"#t_{t}"' in text:
                tex[f't_{t}'] = f'mcslime:block/{STEEL}{t}'
        model = {'ambientocclusion': False}
        if '"#rock"' in text:
            tex['rock'] = 'mcslime:block/labyrinth_violet_rock'
        if '"#pane"' in text:
            tex['pane'] = 'minecraft:block/light_blue_stained_glass'
            model['render_type'] = 'minecraft:translucent'
        arches.dump(f'models/block/{NAME}/p{n}.json', {**model, 'textures': tex, 'elements': els})
        shown.append({'when': {'part': str(n)}, 'apply': {'model': f'mcslime:block/{NAME}/p{n}', **({'y': 90} if axis == 'x' else {})}})
        if lamp:                                                    # its back to the east or to the west
            assert axis == 'z' and q == 0
            shown.append({'when': {'part': str(n)}, 'apply': {'model': f'mcslime:block/{NAME}/lamp', 'x': 90, 'y': 90 if a > 0 else 270}})
    if any(k[5] for k in PARTS):
        with open(os.path.join(ROOT, 'models', 'block', 'labyrinth_ceiling_lamp', 'turn0_0.json'), encoding='utf-8') as f:
            model = json.load(f)
        for e in model['elements']:
            for v in (e['from'], e['to'], e['rotation']['origin'] if 'rotation' in e else [0, 0, 0]):
                v[1] = round(v[1] - LAMP_OUT, 3)
        arches.dump(f'models/block/{NAME}/lamp.json', model)
    steel()
    arches.dump(f'blockstates/{NAME}.json', {'multipart': shown})
    java(sorted(PARTS.items(), key=lambda t: t[1]))
    return len(PARTS), most


def steel():
    """five plain tones of labyrinth_steel, for the rings: like labyrinth_brass_flat_*, one colour a texture, so the turned pieces' faces
    may cross without a flicker"""
    folder = os.path.join(ROOT, 'textures', 'block')
    px = np.array(Image.open(os.path.join(folder, 'labyrinth_steel.png')).convert('RGB'), float).reshape(-1, 3)
    px = px[np.argsort(px @ (0.299, 0.587, 0.114))]
    for t, at, k in zip(TONES, (0.12, 0.2, 0.5, 0.8, 0.96), (0.8, 0.88, 1.0, 1.1, 1.22)):
        c = np.clip(px[int(at * len(px))] * k, 0, 250).round().astype(np.uint8)
        Image.fromarray(np.tile(c, (16, 16, 1))).save(os.path.join(folder, f'{STEEL}{t}.png'))


def java(parts):
    names = list(SECTIONS)
    rows = [f'{names.index(name)}, {int(axis == "x")}, {a}, {q}' for (name, ends, axis, a, q, _), _ in parts]
    lines = [', '.join(rows[i:i + 6]) + ',' for i in range(0, len(rows), 6)]
    text = ['package com.pryuan.mcslime.block;', '',
            '/** Written by scripts/sr2/round_lining_model.py: the round openings of {@link LabyrinthRoundLiningBlock} and the cell of each part. */',
            'final class LabyrinthRoundLiningData {',
            '    /** By section: radius, where in its cell the middle lies (across, up), px; 1 for glass, 2 for rock in water, 3 for the outside of something round. */',
            '    static final int[][] SECTIONS = {' + ', '.join('{%d, %d, %d, %d}' % (s['r'], s.get('cx', 8), s['cy'], 1 if s.get('glass') else 2 if s.get('rock') else 3 if s.get('rim') else 0) for s in SECTIONS.values()) + '};',
            '    /** The parts with a lamp in them. */',
            '    static final int[] LAMPS = {' + ', '.join(str(n) for k, n in parts if k[5]) + '};',
            '    /** Four numbers a part: its section, 1 if the opening runs along x, its cell across and up from the middle\'s. */',
            '    static final int[] PARTS = {'] + ['        ' + v for v in lines] + ['    };', '', '    private LabyrinthRoundLiningData() {}', '}', '']
    with open(os.path.join(JAVA, 'LabyrinthRoundLiningData.java'), 'w', encoding='utf-8', newline='') as f:
        f.write('\r\n'.join(text))
