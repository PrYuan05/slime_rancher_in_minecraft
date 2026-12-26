"""Round tubes, barrel vaults and round arches out of turned elements: the block labyrinth_round_lining.

The user's rules: what is round is built of turned elements, not of stairs, and the connection's tube is a round stone pipe as in
the recording. A section is one round opening seen along its axis: a circle, or half of one over straight walls. Every cell its edge
runs through gets one `part`, which draws the flat pieces of the curve that lie nearest to it, 11.25 degrees each, as SR2's own
meshes have them. The cells outside are plain blocks, those inside are empty.

  stone  a skin 3 px or more thick. Where the end of it can be seen (ends) it stands 1 or 2 px proud, neighbours by turns, so no
         two faces share a plane, and the wall round it is drawn flush: of the same stone, or of dark rock where it stands in water
  glass  a pane, with the metal ring of the stone beside it at an end, as SR2's rings sit between stone and glass: bronze at the lower
         end, dark steel at the higher one (the recording, 4:36: bronze is what one sees ahead on the way north)
  water  such a pane before a tank: one sheet, with the water's own colour in it (water()), and lit by itself, as the rock behind it is:
         thin where the sand and the corals are, nearly solid from the eyes upwards, so that nobody sees that there is a wall
  rock   the wall of the tank round the glass; its cells hold water
  rim    the other way about: the outside of a round thing, the stone within the circle
  trim   a round bar of dark steel (bar: or of magenta paint) along an end ('l': the lower one, 't': the upper one), as labyTrim_arch01 has round a room's wall
  dome   a shallow dome over a round room, SR2's labyBlock_CeilingCorner06: flat pieces that touch a sphere, wider than their share, so
         each runs on behind its neighbours (seen from inside nothing shows of that), and the one rib across it, labyBlock_Arch_B_03.
         A section for each level of blocks
  lamp   SR2's labyLampWall03 in the side of the tube: labyrinth_ceiling_lamp's own model, laid on its side and let into the skin

`part` also says which way the section looks: along z, along x (drawn turned by 90 degrees), or along y, from above: across is
then +x and up is -z. connection_70.py lays the cells and
calls write(); the numbers follow from what is laid, so there is no item, only structures that this script writes together.

The stone is labyrinth_bridge_arch's texture and its shades (bridge_arch_model.py), the bronze the Sky area's own (BRONZE), the gold
the flat tones of the brass rings, Tower D's glass one texel of vanilla's light blue stained glass. Light is painted in, for the game lights a turned face by its nearest axis.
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
# lie inside to leave it empty; high: the highest row, if not all of them; metal: of both rings of a glass section ('b' bronze, 't' steel)
# toe: flatter pieces that lead its foot on to the floor: where each begins (across, up from the middle), px, its slope, how far it goes
# even: its inside has a tone of its own for every piece (EVEN), so close that no edge shows between two; the others have the ten-percent steps of shade()
# lip: a glass section's ring lies behind its end and shows past its edge from below: every piece stands out so far that as much of the ring shows
SECTIONS = {
    'tube': dict(r=62, cy=8, low=-3, band=3, even=True),            # labyBuildingCylinder_Hollow: 3.81 blocks
    'bay': dict(r=71, cy=8, low=-3, band=2, glass=True, water=True),            # labyCurvedGlassFull: 4.42
    'tank': dict(r=128, cy=8, low=-3, band=3, step=5.625, rock=True),
    'arch16': dict(r=16, cx=0, cy=0, low=0, band=3, step=22.5),     # the alcove's windows, two cells wide
    'arch40': dict(r=40, cy=0, low=0, band=6),
    'arch56': dict(r=56, cy=0, low=0, band=6),
    'vault56': dict(r=56, cy=0, low=0, band=3, lip=True),
    'vault72': dict(r=72, cy=0, low=0, band=3),
    'vault88': dict(r=88, cy=0, low=0, band=3, even=True),
    'frame88': dict(r=88, cy=0, low=-5, band=8, even=True, toe=((46.35, -75, 17, 9), (37.75, -77.65, 8, 17))),
    'rim136': dict(r=136, cy=0, low=-9, band=3, step=5.625, rim=True),      # the stone ring round it
    'arch24': dict(r=24, cy=0, low=0, band=3, step=22.5),          # the garden tower's door and niches, three cells wide
    'slab40': dict(r=40, cy=0, low=0, band=3, rim=True),            # the round top of the slab in its fountain
}
SECTIONS |= {                                                           # the pavilion's ceiling, its middle at z + 13 px
    'band152': dict(r=152, cy=3, low=-12, band=3, poly=True, wall='#t_dark', trim={'l': (-1, 5), 't': (11, 16)}),        # labyBuildingCylinder_Half (1): 9.51
    'ring133': dict(r=133, cy=3, low=-12, band=3, poly=True),           # (4) and (5): 8.32
    'ring107': dict(r=107, cy=3, low=-12, band=3, poly=True),           # (6) and (7): 6.70
    'ring142': dict(r=142, cy=3, low=-12, band=3, poly=True),           # over them, up to the dome's edge
}
DOME = dict(r=218, up=165, levels=4, edges=(0, 5, 12, 19, 26, 33, 41), around=(1, 18, 18, 18, 36, 36), light=(50, 50, 50, 50, 60, 70))     # up: of its lowest level over the sphere's middle, px
RIB = dict(r=149, down=59, wide=18, light=(70, 60))                     # down: its middle over the sphere's; light: its underside, its sides
SECTIONS |= {f'dome{k}': dict(r=DOME['r'], cy=3, low=-12, band=3, poly=True, up=DOME['up'] + 16 * k) for k in range(DOME['levels'])}
SECTIONS |= {                                                           # Tower D's hallway and the arches under it
    'sky70': dict(r=70, cy=0, low=0, band=2, glass=True, metal='b'),    # labyCurvedGlass: 4.76, between two straight walls
    'rim88': dict(r=88, cy=0, low=0, band=3, rim=True),                 # its stone ribs, 'vault56' inside
    'rim120': dict(r=120, cy=8, low=-8, band=3, rim=True),              # the round ends of the flange where it meets the tower
    'bowl72': dict(r=72, cy=0, low=-5, high=-1, band=3),                # the round feet of its tall openings, 'vault72' over them
    'arch104': dict(r=104, cy=0, low=0, band=3),                        # between the round pillars
}
SECTIONS['well108'] = dict(r=108, cy=8, low=-8, band=3, poly=True, bar='m', trim={'l': (-1, 5), 't': (5, 11)})        # the switch room's shaft: 6.75
SECTIONS |= {n: dict(r=r, cy=0, made=wet, late=True) for n, r, wet in (                         # connection_parts.py's, each part drawn by itself; r: what it is of
    ('sand', 1, 6), ('sand_wet', 1, 7), ('slab', 0, 6), ('slab_wet', 0, 7), ('sunk', 2, 7), ('kerb', 0, 6), ('pilaster', 0, 6), ('column', 0, 6))}
SECTIONS['tank_end'] = dict(r=128, cy=8, low=-3, band=3, rock=True, flat=range(-3, 9), late=True)     # the plain wall at either end of it: a whole cell for each row
RING = ((-10, -7, 5, 1), (-7, -3, 3, -1), (-3, 1, 5, 0))             # the metal ring: from, to px from the glass (1 px into it), how far it stands out, tone
TONES = ('deep', 'dark', 'mid', 'light', 'hi')
BRONZE = 'labyrinth_bronze_flat_'                                   # five of the shades of build_sky_bronze.py's RAMP, light to dark as TONES
BRONZES = ((154, 96, 73), (173, 110, 80), (196, 135, 95), (207, 150, 107), (223, 171, 125))
LACQUER = 'labyrinth_lacquer_flat_'                                 # SR2's magenta paint; its mid tone from the recording (N, 07:28 in the shaft): the band against the stone beside it, times labyrinth_sky_smooth
LACQUERS = ((116, 72, 112), (142, 91, 130), (172, 115, 150), (190, 132, 162), (208, 154, 174))
STEEL = 'labyrinth_steel_flat_'                                     # the same five tones of labyrinth_steel
EVEN = 'labyrinth_bridge_arch_even'                                 # 4 x 4 pictures of labyrinth_bridge_arch, 64 px each, from the darkest tone to the plain one
EVENS = np.linspace(0.70, 0.99, 16)                                  # SR2's pipe: a little darker overhead (recording, 4:30)
TANK = 'labyrinth_tank_rock'                                         # the rock about the water, 8 x 8 pieces of 16 px, each with 8 px about it of what lies beside it on the wall (the game takes a hair of that at a piece's edge), the topmost first: one gradient all the way down; from the fifth line on the rows of the plain walls
TANKS = ((90, (9, 13, 44)), (45, (11, 16, 52)), (15, (15, 24, 70)), (-10, (25, 40, 98)), (-30, (38, 60, 126)))     # degrees over the middle: deep, still water without a mark in it. The user, 2026-12-27: dark outside, and the wall is not to be seen
WATER = 'labyrinth_tank_water'                                       # the pane before it: 4 x 4 pieces of 16 px with 8 px about them, the topmost first
WATERS = ((90, (13, 18, 56)), (60, (16, 22, 66)), (25, (22, 32, 88)), (0, (38, 57, 128)), (-25, (62, 94, 174)), (-55, (84, 124, 198)))     # degrees over the tube's middle; the eyes are 25 under it. SR2's hues (recording, 4:36), darker
THICK = {'a': ((90, 0.90), (25, 0.84), (0, 0.62), (-25, 0.34), (-55, 0.26)), 'b': ((90, 0.98), (25, 0.96), (0, 0.84), (-25, 0.58), (-55, 0.48))}    # how much of what is behind it the pane covers: a the thinner, b the thicker
PANE = os.environ.get('MCSLIME_TANK_PANE', 'a')                      # which of them: a, the user's choice (2026-12-27)
SEA = 'labyrinth_tank_sand'                                          # sr2_sand in SEAS tones, 2 x 8 pictures of 128 x 32 px; along each it sinks into the water, px for px from NEAR px beside the tube's middle on
SEAS, NEAR = np.linspace(0.66, 0.98, 16), 40
SUNK = 'labyrinth_tank_stone'                                        # the ruin's stone in the tank: 4 x 4 pictures of 64 px, across the four tones of a block's sides, down the four steps into the water
SUNKEN = (0.5, 0.6, 0.8, 1.0)
DEEP = lambda px: 0.12 + 0.80 * np.clip((np.asarray(px, float) - 52) / 72, 0, 1) ** 0.8              # how much of a thing the water has taken, so many px beside the tube's middle
SAND = 'labyrinth_drift_sand'                                        # sr2_sand, 4 x 4 pictures from its darkest tone to a little over its own
SANDS = np.linspace(0.70, 1.06, 16)
MADE = {}                                                             # of the sections with 'made': the elements of each part, or the name of the model it shows
LAMP_OUT = 9.5                                                        # px the lamp is moved out of the wall
PARTS = {}                                                          # (section, ends, axis, a, q, lamp) -> number
LATE = 2015                                                         # the first number of the 'late' sections, after all others: what is added there leaves the numbers in the other buildings' files as they are


def pixels(s, a, q):
    """distance from the middle of the 16 x 16 px of a cell, [up][across]"""
    x, y = np.meshgrid(np.arange(16) + 0.5 + a * 16 - s.get('cx', 8), np.arange(16) + 0.5 + q * 16 - s['cy'])
    return np.hypot(x, y)


def cells(name):
    """({cell the edge runs through}, {cell inside}), as (across, up) from the middle's cell"""
    s = SECTIONS[name]
    if 'flat' in s:
        return {(0, q) for q in s['flat']}, set()
    edge = s['r'] + (1 if s.get('glass') else 0)
    if s.get('poly'):                                                   # the flat pieces' corners stand out this far beyond the circle
        edge = s['r'] / math.cos(math.radians(s.get('step', STEP) / 2))
    cut, inside = set(), set()
    n = 13 if s.get('poly') else 10
    for a in range(1 - n, n):
        for q in range(s['low'], s.get('high', n - 1) + 1):
            d = pixels(s, a, q)
            if 'up' in s:
                roof = lambda r: np.sqrt(np.clip(r * r - d * d, 0, None)) - s['up']        # of the sphere over the cell's floor, px
                if (roof(edge) > 0).any():
                    (inside if np.clip(16 - roof(s['r']), 0, 16).mean() < 0.25 else cut).add((a, q))
                continue
            if (d < edge).any():
                if s.get('rim') and (d > s['r']).mean() < 0.015:
                    inside.add((a, q))
                    continue
                (inside if (d < s['r']).mean() > (0.9999 if s.get('glass') else s.get('full', 0.985)) else cut).add((a, q))
    return cut, inside


def part(name, ends, axis, a, q, lamp=False):
    """the block state of one cell. ends: which end can be seen, '' or any of 'lh' (lower and higher coordinate along the axis), in capitals
    where the wall round it is rock"""
    late = [k for k in PARTS if SECTIONS[k[0]].get('late')]
    n = PARTS.setdefault((name, ends, axis, a, q, lamp), LATE + len(late) if SECTIONS[name].get('late') else len(PARTS) - len(late))
    assert SECTIONS[name].get('late') or n < LATE, 'raise LATE and run the scripts from connection_70 to switchroom_70 again'
    return f'mcslime:{NAME}[part={n}]'


# --- models ---

def turned(cell, s, r0, r1, phi, w, z0, z1, faces, digits=3):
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
    e = {'from': [round(float(lo[0]), digits), round(float(lo[1]), digits), z0], 'to': [round(float(lo[0] + w), digits), round(float(lo[1] + h), digits), z1]}
    if abs(t) > 1e-9:
        e['rotation'] = {'origin': [round(float(org[0]), digits), round(float(org[1]), digits), 8], 'axis': 'z', 'angle': round(phi - 90, 3)}
    assert all(-16 <= v <= 32 for v in e['from'] + e['to']), (cell, phi, e)
    e['shade_direction_override'] = 'up'
    e['faces'] = faces
    return e


def shade(n, axis):
    """the stone's texture for a face looking along n = (across, up, along): the game's light, blended between the axes"""
    if axis == 'y':
        n, axis = (n[0], n[2], n[1]), 'z'
    across, along = (0.6, 0.8) if axis == 'z' else (0.8, 0.6)
    v = int(round((n[0] ** 2 * across + n[2] ** 2 * along + n[1] ** 2 * (1.0 if n[1] > 0 else 0.5)) * 10)) * 10
    return '#s' + str(v)


def tone(phi, step, metal):
    """the ring's (g: gold, t: steel): light comes from above on the left"""
    v = 2 + step + (1 if math.cos(math.radians(phi - 120)) > 0.6 else -1 if math.cos(math.radians(phi - 120)) < -0.6 else 0)
    return f'#{metal}_' + TONES[max(0, min(4, v))]


def angles(s, r=None):
    """the middles of the flat pieces that show over the floor, r px from the middle if not where the section's inside is"""
    step = s.get('step', STEP)
    half = step / 2
    out = []
    for i in range(round(360 / step)):
        phi = (i + 0.5) * step
        ends = [(r or s['r']) * math.sin(math.radians(phi + d)) for d in (-half, half)]
        if max(ends) > s['low'] * 16 - s['cy'] + 0.5 and min(ends) < s.get('high', 99) * 16 + 15.5 - s['cy']:
            out.append((i, phi))
    return out


def models(name, ends, axis, cut):
    """{cell: its elements} for one section seen from its lower end; along x the drawing is turned, so its lower end is the far one"""
    s = SECTIONS[name]
    if axis == 'x':
        ends = ends.translate(str.maketrans('lhLH', 'hlHL'))
    rock = {e.lower() for e in ends if e.isupper()}
    trims = {e: s['trim'][e] for e in ends if e in s.get('trim', ())}
    ends = ends.lower().replace('t', '')
    out = {c: [] for c in cut}
    if 'flat' in s:
        for _, q in cut:
            out[0, q].append({'from': [0, 0, 0], 'to': [16, 16, 16], 'shade_direction_override': 'up', 'faces': {f: {'uv': tank_row(q, 0, 0, 16, 16), 'texture': '#tank'} for f, e in (('north', 'l'), ('south', 'h')) if e in ends.lower()}, 'light_emission': 15})
        return out
    near = lambda phi, r: min(cut, key=lambda c: (c[0] * 16 + 8 - s.get('cx', 8) - r * math.cos(math.radians(phi))) ** 2 + (c[1] * 16 + 8 - s['cy'] - r * math.sin(math.radians(phi))) ** 2)
    r, b = s['r'], s['band']
    half = math.tan(math.radians(s.get('step', STEP) / 2))
    shown = angles(s)
    for i, phi in angles(s, r + RING[0][0]) if s.get('glass') and ends else shown:         # (the ring's foot goes on into the floor where the glass has ended)
        c, y = math.cos(math.radians(phi)), math.sin(math.radians(phi))
        cell = near(phi, r)
        if s.get('glass'):
            w = round(2 * r * half, 3)
            if (i, phi) in shown and s.get('water'):                    # one sheet, seen from the tube only. Its pieces meet in one line to the last digit: neither a gap nor a double layer between them
                u, v = tank_at(int((90 - (phi if phi < 90 else 180 - phi if phi < 270 else phi - 360)) / STEP), 4)
                u0, u1 = (u + 0.125, u + 1.875) if phi < 90 or phi > 270 else (u + 1.875, u + 0.125)
                out[cell].append(turned(cell, s, r, r + b, phi, 2 * r * half, 0, 16, {'down': {'uv': [u0, v, u1, v + 2], 'texture': '#water'}}, 7) | {'light_emission': 15})
            elif (i, phi) in shown:
                out[cell].append(turned(cell, s, r, r + b, phi, w, 0, 16, {'down': {'uv': [6, 6, 7, 7], 'texture': '#pane'}, 'up': {'uv': [6, 6, 7, 7], 'texture': '#pane'}}))
            for r0, r1, deep, step in [(r + a, r + b, *t) for a, b, *t in RING] if ends else ():
                w = math.ceil(2 * r1 * half) + 1
                deep = deep - (i % 2) * 0.5
                z0, z1 = (0, deep) if ends == 'l' else (16 - deep, 16)
                metal = s.get('metal') or ('b' if ends == 'l' else 't')
                flat = {'uv': [4, 4, 12, 6], 'texture': tone(phi, step, metal)}
                faces = {'south' if ends == 'l' else 'north': flat}
                if deep > 3:                                        # the groove between the two others: they cover its sides, a face there would only touch theirs
                    faces |= {'down': {'uv': [4, 4, 12, 6], 'texture': tone(phi + 180, step, metal)}, 'up': {'uv': [4, 4, 12, 6], 'texture': tone(phi, step - 1, metal)}}
                out[near(phi, r0)].append(turned(near(phi, r0), s, r0, r1, phi, w, z0, z1, faces))
            continue
        if s.get('rock'):                                           # its light is painted, so that it changes from px to px and not from piece to piece
            k = int((90 - (phi if phi < 90 else 180 - phi if phi < 270 else phi - 360)) / s['step'])
            u, v = tank_at(k)
            out[cell].append(turned(cell, s, r, r + b, phi, 14, 0, 16, {'down': {'uv': [u + 0.0625, v, u + 0.9375, v + 1] if phi < 90 or phi > 270 else [u + 0.9375, v, u + 0.0625, v + 1], 'texture': '#tank'}}) | {'light_emission': 15})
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
        far = 2.5 - i % 2 / 2 if s.get('lip') else 1 + i % 2             # (the ring's pieces are 5 and 4.5 px deep in turn)
        z0, z1 = (-far if 'l' in ends else 0), (16 + far if 'h' in ends else 16)
        w = 2 * math.ceil((r + b if ends else r) * half)
        u0, v0 = i * 13 % (arches.SIDE - w), i * 7 % (arches.SIDE - 24)
        uv = lambda p, q, pw, ph: [round(v / 4, 4) for v in (p, q, p + pw, q + ph)]
        flat, under = shade((0, 0, -1), axis), shade((-c, -y, 0), axis)
        for e, (t0, t1) in trims.items():                               # on the wall, half of it standing out
            at, w1, tone1 = near(phi, r - 4), 2 * math.ceil((r + 4) * half), lambda v: {'uv': [4, 4, 12, 6], 'texture': f"#{s.get('bar', 't')}_{v}"}
            t0, t1 = t0 - i % 2 * 0.5, t1 - (i % 2 * 0.5 if t1 < 16 else 0)
            out[at].append(turned(at, s, r - 4, r + 4, phi, w1, t0, t1, {'down': tone1('mid'), 'north': tone1('dark' if s.get('bar') else 'deep'), **({'south': tone1('light')} if t1 < 16 else {})}))
        if trims and 'l' in ends:                                       # the bar hides the wall's end
            z0 = 0
        faces = {'down': {'uv': uv(u0, v0, w, z1 - z0), 'texture': under}}
        if s.get('even'):
            k = round((1 - y) / 2 * (len(EVENS) - 1))
            u, v = k % 4 * 4 + (i * 13 % (arches.SIDE - w)) / 16, k // 4 * 4 + (i * 7 % (arches.SIDE - 24)) / 16
            faces['down'] = {'uv': [round(t, 4) for t in (u, v, u + w / 16, v + (z1 - z0) / 16)], 'texture': '#even'}
        if ends:
            faces['up'] = {'uv': uv(u0, v0, w, z1 - z0), 'texture': shade((c, y, 0), axis)}
            for f in ('east', 'west'):                              # a hair of these shows at the joints: lit like the end beside it
                faces[f] = {'uv': arches.PLAIN, 'texture': flat}
            for f, on in (('north', 'l'), ('south', 'h')):
                if on in ends and not (trims and on == 'l'):
                    faces[f] = {'uv': uv(u0, v0 + 8, w, b), 'texture': shade((0, 0, -1 if on == 'l' else 1), axis)}
        out[cell].append(turned(cell, s, r, r + b, phi, w, z0, z1, faces))
    for i, (x, y, slope, far) in enumerate(s.get('toe', ())):
        for side in (-1, 1):
            t, phi = math.radians(slope), 270 + side * slope
            mx, my, w = side * (x - far / 2), y - far / 2 * math.tan(t), round(far / math.cos(t) + 1, 3)
            c, up = math.cos(math.radians(phi)), math.sin(math.radians(phi))
            cell = min(cut, key=lambda v: (v[0] * 16 + 8 - s.get('cx', 8) - mx) ** 2 + (v[1] * 16 + 8 - s['cy'] - my) ** 2)
            u, v = (len(EVENS) - 1) % 4 * 4 + i * 1.5, (len(EVENS) - 1) // 4 * 4
            z0, z1 = (-2.4 + i / 5 if 'l' in ends else 0), (18.4 - i / 5 if 'h' in ends else 16)         # a hair before the ring's own ends
            faces = {'down': {'uv': [round(k, 4) for k in (u, v, u + w / 16, v + (z1 - z0) / 16)], 'texture': '#even'}}
            for f, on in (('north', 'l'), ('south', 'h')):
                if on in ends:
                    faces[f] = {'uv': [round(k / 4, 4) for k in (8 + i * 20, 8, 8 + i * 20 + w, 12)], 'texture': shade((0, 0, -1 if on == 'l' else 1), axis)}
            out[cell].append(turned(cell, {'cx': s.get('cx', 8) + mx - 40 * c, 'cy': s['cy'] + my - 40 * up}, 40, 44, phi, w, z0, z1, faces))
    if ends and not s.get('glass'):
        for (a, q), els in out.items():
            strips(els, q, pixels(s, a, q) <= r - b / 2 if s.get('rim') else pixels(s, a, q) >= r + b / 2, ends, {e: '#rock' if e in rock else s.get('wall') or shade((0, 0, -1 if e == 'l' else 1), axis) for e in ends})
    return {c: [upright(e) for e in els] for c, els in out.items()} if axis == 'y' else out


def upright(e):
    """an element of a section along z, stood on its lower end: up in the section is north"""
    (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
    out = {**e, 'from': [x0, z0, round(16 - y1, 3)], 'to': [x1, z1, round(16 - y0, 3)]}
    if 'rotation' in e:
        x, y, z = e['rotation']['origin']
        out['rotation'] = {'origin': [x, z, round(16 - y, 3)], 'axis': 'y', 'angle': e['rotation']['angle']}
    to = {'north': 'down', 'south': 'up', 'up': 'north', 'down': 'south', 'east': 'east', 'west': 'west'}
    out['faces'] = {to[f]: {**v, **({'cullface': to[v['cullface']]} if 'cullface' in v else {})} for f, v in e['faces'].items()}
    return out


def dome():
    """{(level, across, up): the elements of the dome and its rib}. Every piece turns about its own middle: first its slope, then round the room.
    Lit by rings, not by where each piece looks: that would draw a ragged line round the dome where one shade gives way to the next."""
    out = {(k, *c): [] for k in range(DOME['levels']) for c in cells(f'dome{k}')[0]}
    keys = np.array(list(out))
    mid = np.stack([keys[:, 1] * 16, keys[:, 0] * 16 + DOME['up'] + 8, SECTIONS['dome0']['cy'] - 8 - keys[:, 2] * 16], 1)     # the cells' middles, px from the sphere's: x, y, z

    def put(at, size, slope, turn, faces):
        n = np.abs(mid - at).max(1).argmin()                            # the cell it lies in
        p = at - (mid[n] - 8)
        lo, hi = p - np.array(size) / 2, p + np.array(size) / 2
        assert (lo >= -16).all() and (hi <= 32).all(), (at, lo, hi)
        r3 = lambda v: [round(float(t), 3) for t in v]
        out[tuple(keys[n].tolist())].append({'from': r3(lo), 'to': r3(hi), 'rotation': {'origin': r3(p), 'x': round(slope, 3), 'y': round(turn, 3), 'z': 0}, 'shade_direction_override': 'up', 'faces': faces})

    R, uv = DOME['r'], lambda u, v, w, h: [round(t / 4, 4) for t in (u, v, u + w, v + h)]
    for k, (t0, t1, n) in enumerate(zip(DOME['edges'], DOME['edges'][1:], DOME['around'])):
        if n == 1:                                                      # the flat middle, in four squares
            w = math.ceil(R * math.tan(math.radians(t1))) + 1
            for x, z in ((-1, -1), (-1, 1), (1, -1), (1, 1)):
                put(np.array([x * w / 2, R + 1, z * w / 2]), (w, 2, w), 0, 0, {'down': {'uv': uv(20 + x * w // 2, 20 + z * w // 2, w, w), 'texture': shade((0, 0, -1), 'y')}})
            continue
        slope = math.radians((t0 + t1) / 2)
        long = math.ceil(2 * R * math.tan(math.radians(t1 - t0) / 2)) + 1
        w = math.ceil(2 * R * math.sin(math.radians(t1)) * math.tan(math.pi / n)) + 1
        for i in range(n):
            turn = 2 * math.pi * (i + 0.5) / n
            out_ = np.array([math.sin(slope) * math.sin(turn), math.cos(slope), math.sin(slope) * math.cos(turn)])      # away from the sphere's middle
            put(out_ * (R + 1), (w, 2, long), math.degrees(slope), math.degrees(turn),
                {'down': {'uv': uv((i * 13 + k * 7) % (arches.SIDE - w), (i * 7 + k * 11) % (arches.SIDE - long), w, long), 'texture': f"#s{DOME['light'][k]}"}})
    r, down = RIB['r'], RIB['down']
    n = round(180 / STEP)
    for i in range(n):
        phi = math.radians((i + 0.5) * STEP)
        c, y = math.cos(phi), math.sin(phi)
        if r * y + down < DOME['up'] - 16:                              # it stands on the inner ring
            continue
        far = -down * y + math.sqrt(R * R - down * down * c * c)        # from the rib's middle to the sphere
        h = min(math.ceil(far - r) + 4, 24)
        w, wide = 2 * math.ceil(r * math.tan(math.radians(STEP / 2))) + 2, RIB['wide'] - i % 2
        at, u0 = np.array([0, down + y * (r + h / 2), c * (r + h / 2)]), i * 13 % (arches.SIDE - w)
        side = {'uv': uv(u0, i * 7 % (arches.SIDE - h), w, h), 'texture': f"#s{RIB['light'][1]}"}
        put(at, (wide, h, w), 90 - math.degrees(phi), 0, {'down': {'uv': uv(i * 7 % (arches.SIDE - wide), u0, wide, w), 'texture': f"#s{RIB['light'][0]}"}, 'east': side, 'west': side})
    return out


def tank_at(k, n=8):
    """where the k-th piece begins in the tank's picture of n x n pieces, as uv"""
    return (k % n + 0.25) * 16 / n, (k // n + 0.25) * 16 / n


def tank_row(q, x0, y0, x1, y1):
    """uv of that part of a cell of the tank's plain walls"""
    u, v = tank_at(40 - q)
    return [u + x0 / 16, v + 1 - y1 / 16, u + x1 / 16, v + 1 - y0 / 16]


def strips(els, q, solid, ends, flat):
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
            faces['north'] = {'uv': [(32 - x1) / 4, (32 - y1) / 4, (32 - x0) / 4, (32 - y0) / 4] if flat['l'] != '#rock' else tank_row(q, 16 - x1, y0, 16 - x0, y1), 'texture': flat['l'].replace('rock', 'tank'), 'cullface': 'north'}
        if 'h' in ends:
            faces['south'] = {'uv': [(16 + x0) / 4, (32 - y1) / 4, (16 + x1) / 4, (32 - y0) / 4] if flat['h'] != '#rock' else tank_row(q, x0, y0, x1, y1), 'texture': flat['h'].replace('rock', 'tank'), 'cullface': 'south'}
        lit = {'light_emission': 15} if faces and all(v['texture'] == '#tank' for v in faces.values()) else {}      # the tank's wall: the same by day and by night, and no cell of it lighter than the next
        els.append({'from': [x0, y0, 0], 'to': [x1, y1, 16], 'shade_direction_override': 'up', **lit, 'faces': faces})


def write():
    """models, block states and LabyrinthRoundLiningData.java for the parts laid so far"""
    folder = os.path.join(ROOT, 'models', 'block', NAME)
    for f in os.listdir(folder) if os.path.isdir(folder) else []:
        os.remove(os.path.join(folder, f))
    made, shown, most = {}, [], 0
    for (name, ends, axis, a, q, lamp), n in PARTS.items():
        if 'made' in SECTIONS[name] and isinstance(MADE[name][a], str):          # another block's model
            arches.dump(f'models/block/{NAME}/p{n}.json', {'parent': MADE[name][a], 'textures': {k: f'mcslime:block/{SUNK}_violet' for k in ('0', 'particle')}})
            shown.append({'when': {'part': str(n)}, 'apply': {'model': f'mcslime:block/{NAME}/p{n}'}})
            continue
        if 'made' in SECTIONS[name]:
            made[name, ends, axis] = {(a, q): MADE[name][a]}
        elif (name, ends, axis) not in made:
            if name.startswith('dome'):
                domes = dome()
                made |= {(f'dome{k}', '', 'y'): {c[1:]: v for c, v in domes.items() if c[0] == k} for k in range(DOME['levels'])}
            else:
                made[name, ends, axis] = models(name, ends, axis, cells(name)[0])
        els = made[name, ends, axis][a, q]
        most = max(most, len(els))
        text = json.dumps(els)
        tex = {'particle': arches.TEX}
        for v in arches.LEVELS + (100,):
            if f'"#s{v}"' in text:
                tex[f's{v}'] = arches.TEX + ('' if v == 100 else f'_shade{v}')
        for t in TONES:
            if f'"#m_{t}"' in text:
                tex[f'm_{t}'] = f'mcslime:block/{LACQUER}{t}'
            if f'"#b_{t}"' in text:
                tex[f'b_{t}'] = f'mcslime:block/{BRONZE}{t}'
            if f'"#t_{t}"' in text:
                tex[f't_{t}'] = f'mcslime:block/{STEEL}{t}'
        model = {'ambientocclusion': False}
        if '"#even"' in text:
            tex['even'] = f'mcslime:block/{EVEN}'
        if '"#tank"' in text:
            tex['tank'] = f'mcslime:block/{TANK}'
        if '"#sand"' in text:
            tex['sand'] = f'mcslime:block/{SAND}'
        if '"#sea"' in text:
            tex['sea'] = f'mcslime:block/{SEA}'
        if '"#sunk"' in text:
            tex['sunk'] = f'mcslime:block/{SUNK}'
        if '"#water"' in text:
            tex['water'] = f'mcslime:block/{WATER}'
            model['render_type'] = 'minecraft:translucent'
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
    even()
    tank()
    water()
    sea()
    sunken()
    sand()
    bronze()
    arches.dump(f'blockstates/{NAME}.json', {'multipart': shown})
    java(sorted(PARTS.items(), key=lambda t: t[1]))
    return len(PARTS), most


def picture(name, px):
    """a block's picture, written only if it is another one: Windows often holds a file that was just read"""
    path = os.path.join(ROOT, 'textures', 'block', name + '.png')
    if not os.path.exists(path) or not np.array_equal(np.array(Image.open(path).convert('RGB' if px.shape[2] == 3 else 'RGBA')), px):
        Image.fromarray(px).save(path)


def steel():
    """five plain tones of labyrinth_steel, for the rings: like labyrinth_brass_flat_*, one colour a texture, so the turned pieces' faces
    may cross without a flicker"""
    folder = os.path.join(ROOT, 'textures', 'block')
    px = np.array(Image.open(os.path.join(folder, 'labyrinth_steel.png')).convert('RGB'), float).reshape(-1, 3)
    px = px[np.argsort(px @ (0.299, 0.587, 0.114))]
    for t, at, k in zip(TONES, (0.12, 0.2, 0.5, 0.8, 0.96), (0.8, 0.88, 1.0, 1.1, 1.22)):
        c = np.clip(px[int(at * len(px))] * k, 0, 250).round().astype(np.uint8)
        picture(f'{STEEL}{t}', np.tile(c, (16, 16, 1)))


def even():
    folder = os.path.join(ROOT, 'textures', 'block')
    px = np.array(Image.open(os.path.join(folder, 'labyrinth_bridge_arch.png')).convert('RGB'), float)
    rows = [np.concatenate([px * EVENS[i * 4 + j] for j in range(4)], 1) for i in range(4)]
    picture(EVEN, np.concatenate(rows).round().astype(np.uint8))


def tank():
    """The gradient alone, no grain: the water has taken it. Across a piece's picture the wall goes down, 2 r px to a radian; 14 of its 16 px are used.
    The plain walls have the round wall's tone at each height, so that no edge shows where they meet"""
    at, tones = [t for t, _ in TANKS][::-1], np.array([c for _, c in TANKS][::-1], float)
    out, s, edge = np.zeros((256, 256, 3)), SECTIONS['tank'], np.arange(-8, 24)
    for q in SECTIONS['tank_end']['flat']:
        for py in edge:
            up = math.degrees(math.asin(min(1, (q * 16 + 7.5 - py) / s['r'])))
            out[(40 - q) // 8 * 32 + 8 + py, (40 - q) % 8 * 32 + 8 + edge] = np.array([np.interp(up, at, tones[:, c]) for c in range(3)])
    for k in range(32):
        for px in edge:
            down = (k + 0.5) * s['step'] + math.degrees((px - 7.5) / s['r'])
            tone = np.array([np.interp(90 - down, at, tones[:, c]) for c in range(3)])
            out[k // 8 * 32 + 8 + edge, k % 8 * 32 + 8 + px] = tone
    picture(TANK, np.clip(out, 0, 250).round().astype(np.uint8))


def along(table, at):
    """the colour, or the number, that stands at `at` degrees in a table from the top down"""
    t, v = [t for t, _ in table][::-1], np.array([v for _, v in table][::-1], float).reshape(len(table), -1)
    return np.array([np.interp(at, t, c) for c in v.T])


def water():
    """the pane before the tank: across a piece's picture it goes down the tube, one gradient from piece to piece"""
    r, out = SECTIONS['bay']['r'], np.zeros((128, 128, 4))
    for k in range(16):
        for px in range(-8, 24):
            up = 90 - (k + 0.5) * STEP - (px - 7.5) / 14 * STEP
            out[k // 4 * 32:k // 4 * 32 + 32, k % 4 * 32 + 8 + px] = [*along(WATERS, up), 255 * along(THICK[PANE], up)[0]]
    picture(WATER, out.round().astype(np.uint8))


def sink(px, deep):
    """that much of it the colour of the water by the sand"""
    return px * (1 - deep) + np.array(along(TANKS, -30)) * deep


def sea():
    grain = np.array(Image.open(os.path.join(ROOT, 'textures', 'block', 'sr2_sand.png')).convert('RGB'), float)
    grain = np.tile(grain, (2, 8, 1))
    deep = DEEP(np.arange(128) + NEAR + 0.5)[None, :, None]
    rows = [np.concatenate([sink(np.roll(grain, -NEAR, 1) * SEAS[i * 2 + j], deep) for j in range(2)], 1) for i in range(8)]
    picture(SEA, np.concatenate(rows).round().astype(np.uint8))


def sunken():
    folder = os.path.join(ROOT, 'textures', 'block')
    px = np.array(Image.open(os.path.join(folder, 'labyrinth_bridge_arch.png')).convert('RGB'), float)
    steps = [DEEP(d) for d in (60, 80, 100, 120)]
    picture(SUNK, np.concatenate([np.concatenate([sink(px * v * 0.9, d) for v in SUNKEN], 1) for d in steps]).round().astype(np.uint8))
    px = np.array(Image.open(os.path.join(folder, 'labyrinth_violet_boulder.png')).convert('RGBA'), float)
    picture(SUNK + '_violet', np.concatenate([sink(px[..., :3].mean(2, keepdims=True) * (1.12, 1.14, 1.24), DEEP(66)), px[..., 3:]], 2).round().astype(np.uint8))


def sand():
    """sr2_sand in SANDS' tones, two by two of it in each, so that a piece's picture can begin at any px of it"""
    px = np.array(Image.open(os.path.join(ROOT, 'textures', 'block', 'sr2_sand.png')).convert('RGB'), float)
    px = np.tile(px, (2, 2, 1))
    rows = [np.concatenate([np.clip(px * SANDS[i * 4 + j], 0, 250) for j in range(4)], 1) for i in range(4)]
    picture(SAND, np.concatenate(rows).round().astype(np.uint8))


def bronze():
    for name, tones in ((BRONZE, BRONZES), (LACQUER, LACQUERS)):
        for t, c in zip(TONES, tones):
            Image.fromarray(np.tile(np.array(c, np.uint8), (16, 16, 1))).save(os.path.join(ROOT, 'textures', 'block', f'{name}{t}.png'))


def java(parts):
    names = list(SECTIONS)
    rows = {n: f'{names.index(name)}, {"zxy".index(axis)}, {a}, {q}' for (name, ends, axis, a, q, _), n in parts}
    rows = [rows.get(n, '0, 0, 0, 0') for n in range(max(rows) + 1)]            # (a gap before LATE is there only until the last building's script has run)
    lines = [', '.join(rows[i:i + 6]) + ',' for i in range(0, len(rows), 6)]
    text = ['package com.pryuan.mcslime.block;', '',
            '/** Written by scripts/sr2/round_lining_model.py: the round openings of {@link LabyrinthRoundLiningBlock} and the cell of each part. */',
            'final class LabyrinthRoundLiningData {',
            '    /** By section: radius, where in its cell the middle lies (across, up), px; 1 for glass, 2 for rock in water, 3 for the outside of something round, 4 for one level of a dome, 5 for a whole block of rock, 6 for a thing that stands by itself, 7 for one in water, whose part gives its height, and how high the dome\'s level lies over the middle of its sphere. */',
            '    static final int[][] SECTIONS = {' + ', '.join('{%d, %d, %d, %d, %d}' % (s['r'], s.get('cx', 8), s['cy'], 1 if s.get('glass') else s['made'] if 'made' in s else 5 if 'flat' in s else 2 if s.get('rock') else 3 if s.get('rim') else 4 if 'up' in s else 0, s.get('up', 0)) for s in SECTIONS.values()) + '};',
            '    /** The parts with a lamp in them. */',
            '    static final int[] LAMPS = {' + ', '.join(str(n) for k, n in parts if k[5]) + '};',
            '    /** Four numbers a part: its section, 1 if the opening runs along x, 2 if along y, its cell across and up from the middle\'s. */',
            '    static final int[] PARTS = {'] + ['        ' + v for v in lines] + ['    };', '', '    private LabyrinthRoundLiningData() {}', '}', '']
    with open(os.path.join(JAVA, 'LabyrinthRoundLiningData.java'), 'w', encoding='utf-8', newline='') as f:
        f.write('\r\n'.join(text))
