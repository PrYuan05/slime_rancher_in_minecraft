"""Tower B's moon ring (SR2 labyWater_platformMoon_01 on its base) at 70%: one stands in the middle of the garden room.

Step 0:
  what      an upright stone ring, open at its upper right, both ends rolled up inwards, a stub of an axle at each side. It stands on
            a round stone plate, that on a bronze ring, that in a low round wall of six worn stones
  made of   smooth pale labyrinth stone, soft and even, with a light line along every edge; rose copper under the plate
  like      the scrolls of an Ionic column; the ring of an old astrolabe
  vanilla   smooth_stone (how even it is), polished_andesite (its light edge), cut_copper
  frames    the user's recordings, play4 seg_003 4:12, 4:21 (the whole of it) and 4:22 to 4:24 (a rolled end from near by)
  shape     zoneLabyrinthHub.glb, node 8963 and the pieces under it, 1 m = 11.2 px, heights above the room's floor:
              ring   radius 20.0..24.4, 5.9 thick, its middle 37.5 up; the ends' middles at 27.1 and 73.2 degrees, 20.4 from the
                     ring's middle, radius 3.7; the stubs reach out to 28.3, 6.0 high, 4.0 thick, their ends round
              base   the wall 12.8..17.4, 5.5 high; the bronze 7.9..13.5, 7.9 high; the plate 12.0, from 8.9 to 11.1, under it a bowl;
                     a post 7.3 x 4.4 up into the ring

It was built at full size on 2026-12-21; the labyrinth's zones are 70% of SR2 now (the user, 2026-12-23), decorations stay round.
Round parts are bars 22.5 (the small ends 45) degrees apart.

Writes textures/block/labyrinth_moon_ring.png, models/block/labyrinth_moon_ring_part{0,1,2}.json (the base; one block to the left and
to the right of it, two up; as in LabyrinthMoonRingBlock.OFFSETS), the item model and the blockstate (facing north; right = +x).
Usage: python -I docs/art_spec_v7/labyrinth/build_moon_ring.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_floor_button import closed, kept, polar  # noqa: E402  (it also sets the pale stone that both are made of)
from sky_kit import STEP, El, Thing, arc, box, flicker, lid, rot, save, staves  # noqa: E402

NAME = 'labyrinth_moon_ring'
CELLS = [(0, 0, 0), (0, 3, 0), (-1, 2, 0), (1, 2, 0)]                    # right and up in blocks, as in LabyrinthMoonRingBlock.OFFSETS
MID, OUT, IN, HALF = 37.5, 24.4, 20.0, 3                      # the ring: its middle's height, its radii, half its thickness
ENDS, AWAY, ROLL = (27.1, 73.2), 20.4, 4                      # the rolled ends: degrees from the top, from the ring's middle, their radius
JOINTS = (19.7, 69.7, 99.7, 189.7, 219.7, 289.7)              # degrees from the front towards +x: where the wall's stones meet


def end(a):
    return 8 + AWAY * math.sin(math.radians(a)), MID + AWAY * math.cos(math.radians(a))


def ring():
    """Bars from one end round to the other. The two that reach under the ends are cut there."""
    e = arc(MID, IN, OUT, 8 - HALF, 8 + HALF, [22.5 * i for i in range(-12, 1)], faces='south north up down', tag='ring')
    for a, x0, x1 in ((22.5, -5, 1), (67.5, 2, 5)):
        b = arc(MID, IN, OUT, 8 - HALF, 8 + HALF, [a], faces='south north up down', tag='ring')[0]
        b.c, b.h[0] = b.c + b.m @ np.array([(x0 + x1) / 2, 0, 0]), (x1 - x0) / 2
        e.append(b)
    for b in e:
        b.h[0], b.true = min(b.h[0], OUT * math.tan(math.radians(11.25))), True
    proud = [b for b in e if b.h[2] == HALF]
    for b in proud:                                            # their ends show by a hair beside the thinner ones
        b.faces = b.faces + ['east', 'west']
    kept(proud)
    for a in ENDS:
        (x, y), w, z = end(a), ROLL * math.tan(math.radians(22.5)), HALF + 2 * STEP      # w: half an eighth of the way round
        r = [box(x - w, x + w, y - ROLL, y + ROLL, 8 - z, 8 + z, tag='end'), box(x - ROLL, x - w, y - w, y + w, 8 - z, 8 + z, faces='north south west up down', tag='end'),
             box(x + w, x + ROLL, y - w, y + w, 8 - z, 8 + z, faces='north south east up down', tag='end')]
        r += arc(y, ROLL / 2, ROLL, 8 - z, 8 + z, [45, 135, 225, 315], faces='south north up', x=x, step=45, tag='end')
        for b in r:
            b.h[0], b.true = min(b.h[0], w), True
        e += kept(r)
    for b in e:
        b.seams = (True, True)                                 # the light lines are drawn along the whole outline, see tones
    return e


def stubs():
    """The axle's ends: half round at their tips."""
    y0, y1, t, e = MID - 2.5, MID + 3.5, 2 * math.tan(math.radians(22.5)), []
    for s, f in ((1, 'east'), (-1, 'west')):
        a, b, c = 8 + s * 22.3, 8 + s * (26.3 + t), 8 + s * 28.3
        e += kept([box(*sorted((a, b)), y0, y1, 6, 10, faces=f'south north up down {f}', tag='stub'),
                   box(*sorted((b, c)), y0, y1, 8 - t, 8 + t, faces=f'{f} up down south north', tag='stub')])
        for q in (45, 135):
            m = rot(y=s * q)
            e.append(El(np.array([8 + s * 26.3, (y0 + y1) / 2, 8]) + m @ np.array([0, 0, 1.5]), (2 * t, y1 - y0 - 2 * STEP, 1), m, 'stone', 'south up down', tag='stub'))
    for b in e:
        b.true = True
    return e


def base():
    e = closed(staves(13, 17.4, -0.5, 5.5, span=180, tag='wall')) + closed(staves(10, 13.5, 4.9, 7.9, mat='copper', span=180, tag='bronze'))
    e += closed(staves(8, 12, 9.1, 11.1, span=180, tag='plate')) + [lid(8.5, 9.1, 11.1, tag='plate')]
    for b, r in zip(e, [17.4] * 16 + [13.5] * 16 + [12] * 16):
        b.h[0], b.true = r * math.tan(math.radians(11.25)), True       # exactly a sixteenth of the way round
    e += staves(8, 10.6, 6.9, 9.4, n=8, faces='south', span=180, tag='bowl')
    return e + [box(4, 12, 10, 15, 6, 10, faces='south north east west', tag='post')]


def inside(P):
    """How far a point of the ring's front lies within its outline (the ends' round ones reckoned in), px."""
    x, y = P[..., 0] - 8, P[..., 1] - MID
    r, a = np.hypot(x, y), np.degrees(np.arctan2(x, y))
    band = np.where((a > ENDS[0]) & (a < ENDS[1]), -9.0, np.minimum(OUT - r, r - IN))
    return np.max([band] + [ROLL - np.hypot(P[..., 0] - end(t)[0], P[..., 1] - end(t)[1]) for t in ENDS], axis=0)


def tones(P, L, N, tags):
    """Light from above, the same from every side, and SR2's light lines along the edges."""
    r, a = polar(P)
    front, wall, plate, bronze, hoop = np.abs(N[..., 2]) > 0.9, tags == 'wall', tags == 'plate', tags == 'bronze', (tags == 'ring') | (tags == 'end')
    joint = (np.abs(N[..., 1]) < 0.5) & (wall | plate | bronze) & (np.abs(N[..., 0] * (P[..., 0] - 8) + N[..., 2] * (P[..., 2] - 8)) < 0.7 * r)      # hairs between two tops
    level, side = (N[..., 1] > 0.9) | joint, (N[..., 1] < 0.6) & ~joint
    out = 0.7 - 0.45 * N[..., 2] + np.where(joint, 1.5, 0)
    out = out + np.where(hoop & front, np.where(inside(P) > 1.15, 0.2, 2.3), 0)
    out = out + np.where((tags == 'stub') & (np.abs(N[..., 1]) < 0.5), np.where(np.abs(P[..., 1] - MID - 0.5) > 2, 1.3, 0.2), 0)
    turn = np.radians(a[..., None] - np.array(JOINTS))
    q = np.where(np.cos(turn) > 0, r[..., None] * np.sin(turn), 99)     # px beside each joint
    out = out - np.where(wall & (np.abs(q) <= 0.6).any(-1), 1.7, 0) + np.where(wall & ((q > 0.6) & (q < 1.7)).any(-1), 1.2, 0)
    out = out + np.where(wall & level & (r > 16.4), 1.9, 0) - np.where(wall & level & (r < 14.5), 1.2, 0) - np.where(wall & side, 0.4, 0)
    out = out + np.where(plate & level & (r > 10.9), 1.9, 0) + np.where(plate & side, 0.6, 0)
    out = out - np.where(bronze & level, np.select([r > 12.5, r > 11.5], [0.5, 3.4], 4.2), 0) - np.where(bronze & side, 0.8, 0)
    return out - np.where(tags == 'bowl', 3.4, 0) - np.where((tags == 'post') & (P[..., 1] < 12.1), 0.8, 0)


def files(t):
    out = {f'textures/block/{NAME}.png': t.rgba}
    for p, m in enumerate(t.grid(CELLS).values()):
        out[f'models/block/{NAME}_part{p}.json'] = m
    out[f'blockstates/{NAME}.json'] = {'variants': {
        f'facing={facing},part={p}': {'model': f'mcslime:block/{NAME}_part{p}', **({'y': 90 * turn} if turn else {})}
        for turn, facing in enumerate(('north', 'east', 'south', 'west')) for p in range(len(CELLS))}}
    out[f'models/item/{NAME}.json'] = item = t.item(14.2, (20, 200, 0))
    item['display']['gui']['translation'] = [0, 0.55, 0]                          # its base is the wide end, and seen from above
    out[f'items/{NAME}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{NAME}'}}
    return out


if __name__ == '__main__':
    made = Thing(NAME, base() + ring() + stubs(), seed=3, extra=tones).bake()
    print(f'{NAME}: {made.counts()[0]} elements, {made.counts()[1]} faces, atlas {made.tw}x{made.th} ({made.area():.0%} full), '
          f'in its parts {[len(m["elements"]) for m in made.grid(CELLS).values()]}')
    bad = flicker(made.els)
    print(f'  {len(bad)} pairs of faces that would flicker', [(made.els[i].tag, f, made.els[j].tag, g, d, q) for i, f, j, g, d, q in bad[:8]])
    if save(files(made)) and '--check' in sys.argv:
        raise SystemExit(1)
