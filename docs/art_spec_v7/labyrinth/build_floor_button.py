"""SR2's round floor button (objLabySwitchSimple) at 70%: one stands under Tower A, others in every zone of the labyrinth.

Step 0:
  what      a stone bell on a low round step. Its top is a round plate that sinks when one uses it, stands on it or shoots it, and
            lets out a ring of light. Between the bell's foot, the ring round it and the ten stones of the step the same light shows
  made of   smooth pale labyrinth stone, soft and even, rubbed light along every edge; copper round the top and over the three
            small knobs; the light runs through pale rainbow colours. The one that opens the Waterworks' rune gate has dark steel for
            the copper, and three steel plates with the gate's sign cut into them, which lights up
  like      a cast ship's bell cut in stone; paving stones laid round a well
  vanilla   smooth_stone (how even it is), polished_andesite (its light edge), cut_copper; for the steel our own labyrinth_steel
  frames    the user's recordings: play5 seg_008 1:19 (from the side), seg_000 2:22 (Tower A from above, before and after),
            play4 seg_001 3:11 (the one with the sign, before and after)
  shape     zoneLabyrinthHub's labySwitchSimple, 1 m = 11.2 px. The floor is taken 0.31 m under its middle, as on the paved floor
            of zoneLabyrinthTerrarium_JungleGlacier and, by the frames, in the other rooms: the step stands out by 0.18 m

Three-sided, as in SR2: three big round plates 120 degrees apart, a metal-rimmed knob with a plain strip above it between each two.
Round parts are bars 22.5 (the bell 30) degrees apart (the user, 2026-12-23: decorations stay round).

Writes textures/block/labyrinth_floor_button{_step,,_rune,_cap}.png, the item models, the blockstates (facing north, one of the
three big plates looks north) and models/block/labyrinth_floor_button/:
  body_<x><z>      x, z = 0 or 1: what the lower cell x, z of the middle 2 x 2 draws, the step's outer cells included
  body_<x><z>_top  the same for the cell above it
  rune_..., rune_on_...   the same with steel and the sign, dark or lit
  cap_up, cap_half, cap_down   the plate, for the upper cell 0 0: at rest, 1 px down, 2 px down with the ring of light round it
Usage: python -I docs/art_spec_v7/labyrinth/build_floor_button.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit  # noqa: E402
from materials import ramp  # noqa: E402
from sky_kit import AX, El, STEP, Thing, arc, box, euler, fine, flicker, hexes, lid, num, rot, save, staves  # noqa: E402

GAPS = [0.3, 18.3, 66.85, 84.55, 132.4]                       # degrees; the step looks the same turned half round
GAPS += [a + 180 for a in GAPS]
STONES = list(zip(GAPS, GAPS[1:] + [GAPS[0] + 360]))
IN, OUT, TOP = 18.2, 29.2, 2                                  # the step: from, to, height
LEAN, FOOT, LONG, NECK = 14.5, 2.5, 17, 8.7                   # the bell: its side's slant, where it starts, how long it is, its radius at the top
SLOPE = (FOOT, NECK + LONG * math.sin(math.radians(LEAN)))    # height and radius of the side's lower edge
# labyrinth stone, evenly lit, a little violet as in SR2, its edges nearly white
PALE = hexes('#625e6e', '#77737f', '#8d8995', '#a09ca8', '#b0acb7', '#bebac5', '#cac7d1', '#d6d3dc', '#e3e0e8', '#efedf3')
STEEL = ramp('steel')                                      # labyrinth_steel's
sky_kit.MATS['stone'] = (PALE, -1.1, 0.0, 0.6, 0.0)
sky_kit.MATS['metal'] = (STEEL, -0.9, 0.0, 0.6, 0.0)
RAINBOW = hexes('#dcc4f6', '#f7cbe6', '#fae0c6', '#f5f5c2', '#d5f6cb', '#c5f0f2', '#ccd7f9')
SHINE = hexes('#ffd6f2', '#ffeccb', '#fffbd2', '#fff6e6')
# the Waterworks' sign: two waves, an eye, a brow (play4 seg_001 3:11)
SIGN = ('............',
        '............',
        '.+##..+###..',
        '....#.....#.',
        '....#.###.#.',
        '+##.#.#.#...',
        '..#.+.###...',
        '...#.#......',
        '...#..####..',
        '....#.......',
        '.....####...',
        '............')


def placed(els, at, m, frm):
    """els, built round the point frm, brought to the point at and turned by m."""
    for e in els:
        e.c, e.m = np.array(at, float) + m @ (e.c - np.array(frm, float)), m @ e.m
    return els


def spoke(a, x0, x1, r0, r1, y0, y1, mat='stone', faces='up south north east west', tag=''):
    """A box in the frame that looks from the middle out along a degrees: x0..x1 across, r0..r1 outwards."""
    b = box(x0, x1, y0, y1, r0, r1, mat, faces, tag=tag)
    return placed([b], AX, rot(y=a), (0, 0, 0))


def kept(els):
    """What shows only through a hair's breadth, or only at times."""
    for e in els:
        e.keep = True
    return els


def closed(els, ax=1):
    """A ring of bars of which every other one stands out STEP further (upwards, or with ax=2 to the front): their ends, which show
    by that hair, get faces as well."""
    top = max(e.c[ax] + e.h[ax] for e in els)
    for e in els:
        if e.c[ax] + e.h[ax] > top - STEP / 2:
            e.faces = e.faces + ['east', 'west']
    return kept(els)


def step():
    """The ten stones and the ring inside them. A stone's ends lie along the gaps, so that these are 1 px wide from end to end; its
    boxes' tops lie STEP apart."""
    e = []
    for a, b in STONES:
        w = 8 if b - a > 30 else 4
        e += spoke(a, 0.5, 0.5 + w, IN - 0.2, OUT - 1.2, 0, TOP, tag='stone') + spoke(b, -0.5 - w, -0.5, IN - 0.2, OUT - 1.2, -2 * STEP, TOP - 2 * STEP, tag='stone')
        if w == 8:
            e += spoke((a + b) / 2, -4, 4, IN, OUT, -STEP, TOP - STEP, tag='stone')
        e += spoke(a, -1, 1, IN - 1, OUT - 4.2, 0, 1, 'glow', 'up south', 'light') + spoke(a, -1, 1, OUT - 5.2, OUT - 2.2, -0.4, 0.6, faces='up south', tag='gap')
    return e + staves(16, 19, 0.4, 1.4, mat='glow', faces='up', span=180, tag='light') + closed(staves(12, 17, 0, 3, span=180, tag='ring'))


def bell(metal='copper', sign=None):
    y1 = FOOT + LONG * math.cos(math.radians(LEAN))
    e = staves(NECK - 2, NECK, y1 - LONG, y1, n=12, faces='south up', span=180, lean=LEAN, tag='bell')
    t = 2 * math.tan(math.radians(15))
    for q in e:                                                # its sides are cut to what their neighbours leave of them
        q.trim = (NECK * t, SLOPE[1] * t)
    for k in range(3):
        out = rot(y=180 + 120 * k)                             # one of the three looks north
        slope = out @ rot(x=-LEAN)
        at = lambda up: AX + slope @ np.array([0, up, 0]) + out @ np.array([0, *SLOPE])
        plate = El((8, 0, -0.95), (9.7, 9.7, 3), None, 'stone', 'south', tag='plate')
        plate.true = True
        disc = closed(arc(0, 4.9, 6.9, -3, 1, [22.5 * i for i in range(16)], faces='south up down', tag='rim'), 2) + [plate]
        if sign:
            disc = closed(arc(0, 6.1, 7.1, -2.8, 1.2, [22.5 * i for i in range(16)], faces='south up down', tag='rim'), 2)
            disc += [El((8, 0, -0.95), (12, 12, 3), None, metal, 'south', tag='signed'), El((8, 0, -0.95 + STEP), (12, 12, 3), None, 'glow', 'south', tag='sign')]
        e += placed(disc, at(9.0), slope, (8, 0, 0))
        out = out @ rot(y=60)
        slope = out @ rot(x=-LEAN)
        e += placed([box(-3.5, 3.5, 0, 11, -2, 1, faces='south east west up', tag='strip')], at(5.4), slope, (0, 0, 0))
        half = [22.5 * i for i in range(-4, 5)]
        knob = arc(0, 3.65, 5.65, 9, 13, half, metal, 'south up', tag='band') + arc(0, 2.65, 4.65, 11, 15, half, 'stone', 'south up down', tag='knob')
        e += placed(knob + [box(5, 11, 0, 3, 10, 14.6, faces='south', tag='core')], AX + np.array([0, 3, 0]), out, (8, 0, 0))
    return e + closed(staves(6, 8, 18, 21, mat=metal, faces='south up north', span=180, tag='collar'))


def cap():
    """The ring of light lies hidden under the plate until that has sunk."""
    e = closed(staves(4, 6, 18, 22, span=180, tag='cap')) + closed(staves(3, 5, 21, 23, faces='south up north', span=180, tag='cap'))
    return e + [lid(3, 21, 23, tag='cap')] + kept(staves(4, 7, 19.4, 20.4, mat='glow', faces='up', span=180, tag='shine'))


def polar(P):
    x, z = P[..., 0] - 8, P[..., 2] - 8
    return np.hypot(x, z), np.degrees(np.arctan2(x, z)) % 360


def signed(L):
    """How much of a px the sign's strokes cover: 1, 0.5 where one ends or turns, 0."""
    col, row = np.clip(np.floor(L[..., 0] + 6), 0, 11).astype(int), np.clip(np.floor(6 - L[..., 1]), 0, 11).astype(int)
    return np.array([['.+#'.index(c) / 2 for c in line] for line in SIGN])[row, col]


def tones(P, L, N, tags):
    """Light from above, the same from every side, and SR2's light edges."""
    r, a = polar(P)
    near = np.min([np.where(np.cos(np.radians(a - g)) > 0, r * np.abs(np.sin(np.radians(a - g))), 99) for g in GAPS], axis=0) - 0.5
    ends = np.abs(N[..., 0] * (P[..., 0] - 8) + N[..., 2] * (P[..., 2] - 8)) < 0.7 * r      # faces that look along the ring
    joint = (np.abs(N[..., 1]) < 0.5) & ends & (((tags == 'stone') & (near > 1.2) & (P[..., 1] > TOP - 1)) | (tags == 'ring') | (tags == 'cap') | (tags == 'collar'))
    level, front = (N[..., 1] > 0.9) | joint, (N[..., 1] < 0.6) & ~joint
    out = 0.7 - 0.45 * N[..., 2] + np.where(joint, 1.5, 0) + np.where((tags == 'band') | (tags == 'collar'), 0.35 * np.abs(N[..., 0]), 0.0)
    edge = np.minimum(np.minimum(near, r - IN + 0.4), OUT + 0.4 - r)
    s = (tags == 'stone') & level
    out = out + np.where(s & (edge < 1.3), 1.9, 0) - np.where(s & (edge >= 1.3) & (edge < 2.3), 0.5, 0)
    out = out - np.where(((tags == 'stone') | (tags == 'ring')) & ~level, 1.0, 0)
    out = out + np.where((tags == 'ring') & level & (r > 16), 1.7, 0) - np.where((tags == 'ring') & level & (r < 13.6), 1.2, 0)
    out = out + np.where((tags == 'rim') & front & (L[..., 1] > 0), 1.9, 0) + np.where((tags == 'rim') & front & (L[..., 1] <= 0), 0.5, 0)
    out = out + np.where(tags == 'plate', 0.5, 0) - np.where((tags == 'plate') & (np.hypot(L[..., 0], L[..., 1]) > 4.2), 0.7, 0)
    out = out - np.where(tags == 'gap', 2.6, 0)
    out = out + np.where((tags == 'strip') & front & (np.abs(L[..., 0]) > 2.4), 1.5, 0) - np.where((tags == 'strip') & front & (np.abs(L[..., 0]) < 2.4), 0.2, 0)
    out = out + np.where((tags == 'knob') & (np.abs(N[..., 1]) < 0.99) & (L[..., 1] > 0), 1.0, 0) - np.where(tags == 'core', 0.8, 0)
    out = out - np.where((tags == 'bell') & front, 0.5 * np.clip((9 - P[..., 1]) / 6, 0, 1), 0)
    out = out + np.where((tags == 'cap') & level & (r > 4), 1.3, 0) + np.where((tags == 'collar') & level, 1.0, 0)
    return out - np.where((tags == 'collar') & front & (P[..., 1] < 19), 1.6, 0)


class Button(Thing):
    def paint(self):
        super().paint()
        cv = self.cv
        get = lambda f, none, t=None: np.array([f(e) for e in self.els] + [none], t)[cv.owner]
        tags = get(lambda e: e.tag, '', object)
        L = np.einsum('...i,...ij->...j', cv.pos - get(lambda e: e.c, np.zeros(3)), get(lambda e: e.m, np.eye(3)))
        ramp, lit = np.array(fine(RAINBOW + RAINBOW[:1])), cv.mask & ((tags == 'light') | (tags == 'shine'))
        cv.rgba[lit, :3] = ramp[np.floor((polar(cv.pos)[1][lit] / 360 * 2 % 1) * (len(ramp) - 1)).astype(int)]
        ramp, lit = np.array(fine(SHINE)), cv.mask & (tags == 'sign')
        cv.rgba[lit, :3] = ramp[np.clip((L[lit][:, 0] - 0.6 * L[lit][:, 1] + 7) / 13 * len(ramp), 0, len(ramp) - 1).astype(int)]
        half = lit & (signed(L) == 0.5)
        cv.rgba[half, :3] = (cv.rgba[half, :3] + np.array(fine(STEEL))[8]) / 2
        self.cut |= lit & (signed(L) == 0)
        w, far = cv.mask & (tags == 'signed'), np.hypot(L[..., 0], L[..., 1])       # a shallow steel dish, light towards its foot
        cv.paint_ramp(fine(STEEL), w, 0, np.round(2 * np.select([signed(L) == 1, signed(L) > 0], [1.4, 3.0], np.where(far > 5.3, 3.4, 5.0 - 0.13 * np.round(L[..., 1] / 3) * 3))).astype(int))
        self.cut |= w & (far > 6.6)                            # its corners stand out behind the rim


def things():
    name = 'labyrinth_floor_button'
    return [Button(name + part, els, 2, seed=seed, extra=tones, copper=sky_kit.ROSE)                      # materials.json: the button keeps the rose copper
            for part, els, seed in (('_step', step(), 5), ('', bell(), 5), ('_rune', bell('metal', SIGN), 5), ('_cap', cap(), 9))]


def cell_of(e):
    x, y, z = (e.c + np.array([8, 0, 8])) / 16
    return int(x >= 1), int(y >= 1), int(z >= 1)


def model(parts, cell, down=0.0):
    """One model of the elements (thing, which of them) for the cell (x, y, z), the thing's middle line on the corner 1 1."""
    out, maps, cut = [], {}, False
    for t, pick in parts:
        k = str(len(maps))
        mine = [(n, e) for n, e in enumerate(t.els) if pick(e)]
        if not mine:
            continue
        maps[k] = f'mcslime:block/{t.name}'
        cut |= bool(t.cut.any())
        for n, e in mine:
            c, e.c = e.c, e.c + np.array([8, -down, 8])
            j = e.json(cell)
            e.c = c
            if not all(-16 <= v <= 32 for v in j['from'] + j['to']):
                raise SystemExit(f'{t.name}: cell {cell} does not hold element {n}: {j["from"]} {j["to"]}')
            j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': f'#{k}'} for f in e.faces}
            out.append(j)
    maps['particle'] = 'mcslime:block/labyrinth_floor_button_step'
    return {'ambientocclusion': False, **({'render_type': 'minecraft:cutout'} if cut else {}), 'textures': maps, 'elements': out}


def item(parts, size=15.5, turn=(30, 205, 0)):
    """The elements of the things parts in one model, as small as an item: size px at its longest."""
    p = np.concatenate([e.c + (np.array(s) * 2 - 1) * e.h @ e.m.T for t in parts for e in t.els for s in [list(np.ndindex(2, 2, 2))]])
    lo, hi = p.min(0), p.max(0)
    k, mid, out = size / (hi - lo).max(), (lo + hi) / 2, []
    for i, t in enumerate(parts):
        for n, e in enumerate(t.els):
            if e.tag in ('shine', 'sign'):
                continue
            c, h = 8 + k * (e.c - mid), k * e.h
            j = {'from': [num(v, 4) for v in c - h], 'to': [num(v, 4) for v in c + h]}
            turns = [num(v) for v in euler(e.m)]
            if any(turns):
                j['rotation'] = {'origin': [num(v, 4) for v in c], **dict(zip('xyz', turns))}
            j['shade_direction_override'] = 'up'
            if e.mat == 'glow':
                j['light_emission'] = 15
            j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': f'#{i}'} for f in e.faces}
            out.append(j)
    show = lambda s, turn=(0, 0, 0), up=0: {'rotation': list(turn), 'translation': [0, up, 0], 'scale': [s, s, s]}
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False, **({'render_type': 'minecraft:cutout'} if any(t.cut.any() for t in parts) else {}),
            'display': {'gui': show(1.0, turn), 'ground': show(0.6, up=3), 'fixed': show(1.0, (0, 180, 0)), 'thirdperson_righthand': show(0.6, (75, 45, 0), 2.5), 'firstperson_righthand': show(0.6, (0, 45, 0))},
            'textures': {**{str(i): f'mcslime:block/{t.name}' for i, t in enumerate(parts)}, 'particle': f'mcslime:block/{parts[0].name}'}, 'elements': out}


def placing(name):
    """What each part of LabyrinthFloorButtonBlock shows, for the four ways it can face: the middle four cells of its lower layer
    (parts 5, 6, 9, 10) hold the whole step, so the twelve round them show nothing. With rune it is the one of steel, its sign lit when it is down."""
    at, out = f'mcslime:block/{name}/', []
    for turn, facing in enumerate(('north', 'east', 'south', 'west')):
        show = lambda part, model, **more: out.append({'when': {'facing': facing, 'part': str(part), **more},
                                                       'apply': {'model': at + model, **({'y': 90 * turn} if turn else {})}})
        for z, x in np.ndindex(2, 2):
            for part, end in ((5 + x + 4 * z, ''), (16 + x + 2 * z, '_top')):
                show(part, f'body_{x}{z}{end}', rune='false')
                show(part, f'rune_{x}{z}{end}', rune='true', press='up|half')
                show(part, f'rune_on_{x}{z}{end}', rune='true', press='down')
        for press in ('up', 'half', 'down'):
            show(16, f'cap_{press}', press=press)
    return {'multipart': out}


def files(steps, plain, rune, plate):
    out = {f'textures/block/{t.name}.png': t.rgba for t in (steps, plain, rune, plate)}
    at = f'models/block/{plain.name}/'
    for c in np.ndindex(2, 2, 2):
        here = lambda e: cell_of(e) == c
        name = f'{c[0]}{c[2]}{"_top" * c[1]}'
        out[f'{at}body_{name}.json'] = model([(steps, here), (plain, here)], c)
        out[f'{at}rune_{name}.json'] = model([(steps, here), (rune, lambda e: here(e) and e.tag != 'sign')], c)
        out[f'{at}rune_on_{name}.json'] = model([(steps, here), (rune, here)], c)
    for down, name in enumerate(('up', 'half', 'down')):
        m = model([(plate, lambda e: e.tag == 'cap')], (0, 1, 0), down)
        if down == 2:
            m['elements'] += model([(plate, lambda e: e.tag == 'shine')], (0, 1, 0))['elements']
        out[f'{at}cap_{name}.json'] = m
    out[f'blockstates/{plain.name}.json'] = placing(plain.name)
    for t in (plain, rune):
        out[f'models/item/{t.name}.json'] = item([steps, t, plate])
        out[f'items/{t.name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{t.name}'}}
    return out


if __name__ == '__main__':
    made = [t.bake() for t in things()]
    for t in made:
        print(f'{t.name}: {t.counts()[0]} elements, {t.counts()[1]} faces, atlas {t.tw}x{t.th} ({t.area():.0%} full)')
    steps, plain, rune, plate = made
    for t, down in ((plain, 0), (plain, 1), (plain, 2), (rune, 0), (rune, 2)):
        for e in plate.els:
            e.c = e.c - np.array([0, down * (e.tag == 'cap'), 0])
        els = steps.els + t.els + [e for e in plate.els if e.tag == 'cap' or down == 2]
        bad = flicker(els)
        for e in plate.els:
            e.c = e.c + np.array([0, down * (e.tag == 'cap'), 0])
        print(f'  {t.name}, plate {down} px down: {len(els)} elements, {len(bad)} pairs of faces that would flicker',
              [(els[i].tag, f, els[j].tag, g, round(float(d), 4)) for i, f, j, g, d, _ in bad[:6]])
    if save(files(*made)) and '--check' in sys.argv:
        raise SystemExit(1)
