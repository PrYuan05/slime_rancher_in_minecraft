"""SR2's shadow plort door (labyDoorShadow_bronze) at 70%, for a door opening of 4 x 4 blocks: Tower B's. style=vault_small.

Step 0:
  what      a cast bronze door under a round arch: a broad flat rim, a crossbar, over that a half-round window of dark olive enamel
            with a sun on it; in the middle a stepped boss with a pointed cap, in its hole a green sign; under the bar four bars, the
            outer two on quarter curls. One feeds it shadow plorts. When it has had enough all of it is gone and the way is free;
            only the thin bead round the opening stays (labyrinthDoor_frameEdge)
  made of   the copper gate's old bronze: rose brown, light along its worn edges, green in patches. Dull enamel. The sun and the
            sign shine by themselves, flat and bright
  like      the door of an old stove; an enamelled clock face
  vanilla   cut_copper, weathered_copper (how the green sits on the brown), sea_lantern (light with only a few tones)
  frames    the user's recording play4 seg_004 2:54 (the same sun, cap and sign on Tower C's collector, in this zone's light); SR2
            video RPOdy1XP2WI 8:14:17 (shut), 8:16:25 (fed: the sun has turned into a moon and stars), 8:17:10 (open)
  shape     labyrinthDoorShadow_LOD00.glb, 8.69 x 9.04 m, as 64 px across, measured from the arch's middle:
              rim 22..32 with the bead over its outer 3, the crossbar's top 4 px up and 5.3 high, the boss 11.5 with a ring 5.4..8.3
              on it, the cap's point at 14.3 and 90 degrees wide, bars 5.5 wide at 3 and 13 from the middle, curls 6.5..10.8 round a
              point 8 px over the floor at the rim's edge. The boss's middle is 1 px over the arch's there, here they are one
              thickness: the rim most, then the ring, the curls, the boss, the crossbar, the bars; the window lies deepest

It looks the same from both sides, for the block knows only the axis it stands along. Round parts are bars 22.5 degrees apart (the
user, 2026-12-23: decorations stay round).

Writes textures/block/shadow_sundial_door_vault_small.png and models/block/shadow_sundial_door_vault_small{,_open}_<part>.json,
parts 1 to 16 row by row from the top left, seen from the south (axis=x). Parts 1 and 4 draw nothing, what lies in those two cells
is drawn by their neighbours: labyrinth_sky_arch_corner can stand there, as with labyrinth_copper_gate.

Usage: python -I docs/art_spec_v7/labyrinth/build_shadow_door_small.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit  # noqa: E402
from build_copper_gate import cloud  # noqa: E402
from sky_kit import STEP, T16, El, Thing, arc, box, fine, flicker, hexes, rot, save  # noqa: E402

NAME = 'shadow_sundial_door_vault_small'
MID, R, BEAD, IN = 32, 32, 3, 22                               # the arch's middle over the floor, its radius, the bead's width, the rim's inner radius
BOSS, RING, HOLE = 12, 9, 6                                    # radii
BAR = (30, 35)                                                 # the crossbar's foot and top
CURL, FOOT, C0, C1 = 22, 8, 7, 11                              # the curls: their middle's distance from the door's and height, their radii
CORNERS = (1, 4)
ENAMEL = hexes('#3d3a24', '#504b2b', '#645d32', '#79703a', '#8d8443', '#a0974f', '#b3ab60')
sky_kit.MATS['stone'] = (ENAMEL, -0.6, 0.0, 0.0, 0.0)
SUN = hexes('#cf9a35', '#eec640', '#fbe45a', '#fff5a4')
SIGN = hexes('#4aa03a', '#74d847', '#a6f56c')
SHAPE = ('............',
         '.....22.....',
         '.2........2.',
         '.2..2222..2.',
         '...21..12...',
         '...2....2...',
         '...2....2...',
         '...21..12...',
         '.2..2222..2.',
         '.2........2.',
         '.....22.....',
         '............')
# the right half of the sun, which rises over the crossbar's middle: rays every 22.5 degrees, long, short, middling, short, long
SUNRISE = ('.....................',
           '.....................',
           '1....................',
           '2....................',
           '2....1...............',
           '2....2......1........',
           '31..22.....2.........',
           '32.32....22..........',
           '32.32...232..........',
           '33.32..232...........',
           '33.32.232............',
           '33.33.332............',
           '...........221.......',
           '.........332.........',
           '.........33..........',
           '..........3221.......',
           '..........33322221...',
           '..........33333332221')


def hoop(r0, r1, half, tag, faces='south north up down'):
    """An arch from floor to floor: bars, cut where they meet, on two legs."""
    e = arc(MID, r0, r1, 8 - half, 8 + half, [22.5 * i for i in range(-3, 4)], 'copper', faces, tag=tag)
    for s, out, back in ((-1, 'west', 'east'), (1, 'east', 'west')):
        x = sorted((8 + s * r0, 8 + s * r1))
        e.append(box(*x, 0, MID + r1 * T16, 8 - half, 8 + half, 'copper', f'south north {back} down' + f' {out}' * ('up' in faces), tag=tag))
    for b in e[:7]:
        b.h[0] = r1 * T16
    for b in e:
        b.true = True
    return e


def disc(r0, r1, half, tag, faces):
    e = arc(MID, r0, r1, 8 - half, 8 + half, [22.5 * i for i in range(16)], 'copper', faces, tag=tag)
    for b in e:
        b.h[0], b.true = r1 * T16, True
    return e


def door():
    e = hoop(IN, R - BEAD, 4, 'rim', 'south north down')
    for s in (-1, 1):
        at = lambda a, b: sorted((8 + s * a, 8 + s * b))
        e.append(box(*at(0, IN), BAR[1] - 1, MID + IN, 7.5, 8.5, 'stone', 'south north', tag='window'))
        e.append(box(*at(0, len(SUNRISE[0])), BAR[1], BAR[1] + len(SUNRISE), 7.5 - STEP, 8.5 + STEP, 'glow', 'south north', tag='sun'))
        e.append(box(*at(BOSS - 3, IN + 1), *BAR, 6, 10, 'copper', 'south north up down', tag='cross'))
        e.append(box(*at(3, 8), 0, 25, 6, 10, 'copper', 'south north east west down', tag='bar'))
        e.append(box(*at(13, 18), MID - 18, BAR[0], 6, 10, 'copper', 'south north east west', tag='bar'))
        x, side = 8 + s * CURL, 'south north up down'
        curl = arc(FOOT, C0, C1, 5, 11, [-s * a for a in (22.5, 45, 67.5)], 'copper', side, x=x, tag='curl')
        for b in curl:
            b.h[0], b.true = C1 * T16, True
        w = C1 * T16
        curl += [box(*sorted((x, x - s * w)), FOOT + C0, FOOT + C1, 5, 11, 'copper', side, tag='curl'),
                 box(*sorted((x - s * C0, x - s * C1)), 0, FOOT + w, 5, 11, 'copper', 'south north east west down', tag='foot')]
        curl[-2].true = curl[-1].true = True
        e += curl
    e += disc(RING - 2, BOSS, 3, 'boss', 'south north up') + disc(HOLE, RING, 4, 'ring', 'south north up down')
    e.append(El((8, MID + 14.6 - 3 * math.sqrt(2), 8), (6, 6, 2 * 3.4), rot(z=45), 'copper', 'south north up east west', tag='cap'))   # its lower corner ends behind the ring
    e.append(box(8 - HOLE, 8 + HOLE, MID - HOLE, MID + HOLE, 7, 9, 'metal', 'south north', tag='hole'))
    e.append(box(8 - HOLE, 8 + HOLE, MID - HOLE, MID + HOLE, 7 - STEP, 9 + STEP, 'glow', 'south north', tag='sign'))
    return e


def many(x, y, angles):
    """How far a point lies from the middle of a ring of flat bars, each reckoned outwards from its own flat."""
    a = np.radians(np.array(angles))
    return (x[..., None] * np.sin(a) + y[..., None] * np.cos(a)).max(-1)


def tones(P, L, N, tags):
    """Light from above, the same from both sides; the edges worn light, what lies behind a higher part dark beside it."""
    x, y = P[..., 0] - 8, P[..., 1] - MID
    front = np.abs(N[..., 2]) > 0.9
    arch, ring = many(x, y, [22.5 * i for i in range(-4, 5)]), many(x, y, [22.5 * i for i in range(16)])
    own = L[..., 0] * np.sign(N[..., 2])
    is_ = lambda *t: np.isin(tags.astype(str), t)
    out = -1.0 - 0.45 * N[..., 2] + np.where(is_('window', 'sun', 'sign', 'hole'), 0, 0.012 * y - 0.0)
    f = lambda *t: front & is_(*t)
    out = out + np.where(f('bead'), np.select([arch > R - 1, arch > R - 2], [0.1, 1.9], 0.7), 0)
    out = out + np.where(f('rim'), np.select([arch < IN + 1, arch < IN + 2, arch > R - BEAD - 1], [1.6, 0.5, -0.9], 0.1), 0)
    h = P[..., 1] - BAR[0]
    out = out + np.where(f('cross'), np.select([h > 4, h > 3, h > 2, h > 1], [1.7, 0.4, -0.7, 0.1], -0.6), 0)
    out = out + np.where(f('bar', 'foot'), np.where(own < -np.where(is_('foot'), 1, 1.5), 1.2, np.where(own > np.where(is_('foot'), 1, 1.5), -0.7, 0.0)), 0)
    cx = CURL - np.abs(x)
    curl = many(cx, P[..., 1] - FOOT, [0, 22.5, 45, 67.5, 90])
    out = out + np.where(f('curl'), np.select([curl > C1 - 1, curl > C1 - 2, curl < C0 + 1], [1.6, 0.4, -0.5], 0.0), 0)
    out = out + np.where(f('boss'), 0.7 + np.select([ring > BOSS - 1, ring < RING + 1], [1.2 + 0.04 * y, -1.5], 0.3), 0)
    out = out + np.where(f('ring'), 0.8 + np.select([ring > RING - 1, ring > RING - 2], [0.3 + 0.05 * y, 2.0], 0.5), 0)
    out = out + np.where(f('cap'), np.select([L[..., 1] > 2, L[..., 0] * np.sign(N[..., 2]) > 2], [2.4, 0.2], 1.1), 0)
    out = out + np.where(is_('window'), 1.5 - 0.15 * (np.hypot(x, y) - BOSS) - np.where(arch > IN - 1, 0.8, 0) - np.where(P[..., 1] < BAR[1] + 1, 0.5, 0), 0)
    return out - np.where(is_('hole'), 1.6, 0) - np.where(~front & is_('rim', 'bead', 'cross', 'curl', 'foot', 'bar'), 0.4, 0)


def green(P, tags):
    """Where the bronze has gone green: soft patches on the arch, its legs and the curls, hardly any on the boss."""
    x, y, t = P[..., 0] - 8, P[..., 1], tags.astype(str)
    hoop_, curl = np.isin(t, ('rim', 'bead')), np.isin(t, ('curl', 'foot'))

    def wound(x, y, r):                                        # along an arch and its leg, and across it, over its edge into the opening
        y0 = np.maximum(y, 0)
        far = r * np.arctan2(x, y0) - np.sign(x) * np.minimum(y, 0)
        return far, np.hypot(x, y0) + np.where(np.hypot(x, y0) < r + 0.1, np.abs(P[..., 2] - 8) - 5, 0)
    a, b = wound(x, y - MID, IN), wound(CURL - np.abs(x), y - FOOT, C0)
    u = np.where(hoop_, a[0], np.where(curl, b[0] + 40 * np.sign(x), x))
    v = np.where(hoop_, a[1], np.where(curl, b[1], y))
    u, v = np.floor(u / 2) * 2, np.floor(v)
    n = 0.5 * cloud(u, v, 13, 38.0) + 0.5 * cloud(u, v, 6, 4.0)
    return n > np.select([np.isin(t, ('rim', 'bead')), np.isin(t, ('curl', 'foot')), np.isin(t, ('boss', 'ring', 'cap'))], [0.63, 0.60, 0.90], 0.80)


class Door(Thing):
    def paint(self):
        super().paint()
        cv = self.cv
        tags = np.array([e.tag for e in self.els] + [''], object)[cv.owner]
        x, y = cv.pos[..., 0] - 8, cv.pos[..., 1] - MID
        for tag, ramp, shape, row, col in (('sun', SUN, SUNRISE, 21 - y, np.abs(x)), ('sign', SIGN, SHAPE, HOLE - y, x + HOLE)):
            w = cv.mask & (tags == tag)
            at = [np.clip(np.floor(v), 0, most - 1).astype(int) for v, most in ((row, len(shape)), (col, len(shape[0])))]
            s = np.array([['.123'.index(c) for c in line] for line in shape])[tuple(at)]
            cv.paint_ramp(ramp, w, 0, s)
            self.cut |= w & (s == 0)


def parts(t, only=()):
    """{part: model json}, of all or only of the elements with these tags: each goes to the nearest cell that can hold it, but for the
    two corners."""
    cell = {p: ((p - 1) % 4 - 1, 3 - (p - 1) // 4, 0) for p in range(1, 17)}       # the door's middle lies on the edge between cells 0 and 1
    out = {p: [] for p in cell}
    for n, e in enumerate(t.els):
        if only and e.tag not in only:
            continue
        c, e.c = e.c, e.c + np.array([8.0, 0, 0])
        for p in sorted(set(cell) - set(CORNERS), key=lambda p: (np.abs(e.c - 16 * np.array(cell[p]) - 8).max().round(3), p)):
            j = e.json(cell[p])
            if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                break
        else:
            raise SystemExit(f'no cell holds element {n} {e.tag} {e.c} {e.h}')
        e.c = c
        j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
        if 'down' in e.faces and e.c[1] == e.h[1]:
            j['faces']['down']['cullface'] = 'down'            # what stands on the floor
        out[p].append(j)
    maps = {'0': f'mcslime:block/{NAME}', 'particle': f'mcslime:block/{NAME}'}
    return {p: {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': maps, 'elements': v} for p, v in out.items()}


def make():
    """The back shows the front's texels, every element those of the one across the middle from it, so that one sees the same door from
    either side. Its right half's edges show the left half's."""
    t, lent = Door(NAME, hoop(R - BEAD, R, 5, 'bead') + door(), seed=7, extra=tones, patina=green), {}
    for b in t.els:
        b.seams = (True, True)                                 # every light and dark line is drawn in tones
        b.keep = b.tag in ('window', 'hole')                   # seen through the holes of what lies before them
        lent[id(b)] = [f for f in b.faces if f == 'north' or f != 'south' and b.c[0] > 8.01]
        b.faces = [f for f in b.faces if f not in lent[id(b)]]
    t.bake()
    more = {}
    for n, b in enumerate(t.els):
        k = next(k for k, o in enumerate(t.els) if o.tag == b.tag and np.allclose(o.c, b.c * (-1, 1, 1) + (16, 0, 0)) and np.allclose(o.h, b.h))
        for f in lent[id(b)]:
            u0, v0, u1, v1 = t.uv[(k, {'north': 'south', 'east': 'west', 'west': 'east'}.get(f, f))]
            more[(n, f)] = [u0, v0, u1, v1] if f == 'north' else [u1, v0, u0, v1]
    for (n, f), uv in more.items():
        t.uv[(n, f)] = uv
        t.els[n].faces.append(f)
    return t


def files(t):
    out = {f'textures/block/{NAME}.png': t.rgba}
    for state, only in (('', ()), ('_open', ('bead',))):
        out |= {f'models/block/{NAME}{state}_{p}.json': m for p, m in parts(t, only).items()}
    return out


if __name__ == '__main__':
    made = make()
    bead = [e for e in made.els if e.tag == 'bead']
    print(f'{NAME}: {made.counts()[0]} elements, {made.counts()[1]} faces, open {len(bead)} and {sum(len(e.faces) for e in bead)}, atlas {made.tw}x{made.th} ({made.area():.0%} full)')
    bad = flicker(made.els)
    print(f'  {len(bad)} pairs of faces that would flicker', [(made.els[i].tag, f, made.els[j].tag, g, d, q) for i, f, j, g, d, q in bad[:8]])
    if save(files(made)) and '--check' in sys.argv:
        raise SystemExit(1)
