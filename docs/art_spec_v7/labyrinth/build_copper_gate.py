"""SR2's barred copper gate (labyrinthDoor_simple) for a door opening of 4 x 4 blocks. It opens by sinking into the floor.

Step 0:
  what      a cast copper gate in an arch-shaped rim: four upright bars, half a ring hanging from the top's middle, a quarter curl
            in each lower corner, no bar along the bottom (in SR2 it drops 8.85 m into the copper slot under it)
  made of   old copper: rose brown, lighter along its worn edges, green in patches on the arch and the curls. Middling contrast,
            long soft patches along each bar
  like      cast bronze garden gates; the green is verdigris, thickest where water stands
  vanilla   copper_grate, weathered_copper (how the green sits on the brown), lantern
  frames    sky_material_refs/3_tower_a_door_pipe.jpg (the gate by day), labyrinthDoor_simple's mesh for the shape

SR2's gate is 8.69 x 9.04 m; Tower A at 70% has openings of 4 x 4 blocks, so this one is 64 x 64 px with SR2's proportions: a round
arch, 2 blocks in radius, on two uprights. labyrinth_sky_arch_corner fills what the arch leaves of the opening's top corners. An
opening at 45 degrees is 3.9 px wider than the gate: there a flange round the rim runs in the stone.
Round parts are bars 22.5 degrees apart (the user, 2026-12-23: decorations stay round).

Writes textures/block/labyrinth_copper_gate.png and models/block/labyrinth_copper_gate/: straight_<column>_<row> for a gate along
x, diagonal_<column>_<row> for one from the south-west to the north-east, empty. Columns count from the west, rows from the floor;
a cell without a model is drawn by a neighbour's. scripts/sr2/labyrinth_copper_gate.py makes the block state, the whole gate for
the renderer and the item from them.

Usage: python -I docs/art_spec_v7/labyrinth/build_copper_gate.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sky_kit import El, STEP, T16, Thing, arc, flicker, rot, save  # noqa: E402

W, H, R = 64, 64, 32                             # px; R: the arch's radius, its middle 32 px up


def beam(p, q, flat, bevel, mat='copper', tag='', thin=0.0):
    """A bar from p to q (x, y; in the middle of the gate's thickness) with bevelled edges: flat px wide sides, bevel px wide edges.
    thin: how much further back its front and back lie, for every other one of a row of bars that reach into each other. They are
    wider then and the bevels end at them. The sides meet at their very edges: while the gate sinks, the game draws both sides of
    every face, and through a slit, or behind an edge that ran on, one sees the bar's dark inside."""
    p, q = np.array(p, float), np.array(q, float)
    long, a = np.linalg.norm(q - p), math.degrees(math.atan2(-(q - p)[0], (q - p)[1]))
    c, m = np.array([*((p + q) / 2), 8.0]), rot(z=a)
    r = flat / 2 + bevel / math.sqrt(2)
    d, less = (flat / 2 + r) / math.sqrt(2), thin * math.sqrt(2)
    out = [El(c, (flat + 2 * thin, long, 2 * (r - thin)), m, mat, 'south north', tag=tag), El(c, (2 * r, long, flat), m, mat, 'east west', tag=tag)]
    for t, side in ((45, 1), (-45, -1), (135, -1), (-135, 1)) if thin else ((45, 0), (-45, 0)):      # side: which way along it the bar's side lies
        turn = m @ rot(y=t)
        out.append(El(c + turn @ np.array([side * less / 2, 0, 0]), (bevel - less, long, 2 * d), turn, mat, 'south' if thin else 'south north', tag=tag))
    for q in out:
        q.true = True
    return out


def cloud(x, y, cell, seed):
    """Smooth noise, 0 to 1, in patches of about cell px, wider than high."""
    u, v = x / cell, y / (0.7 * cell)
    i, j = np.floor(u), np.floor(v)
    f, g = u - i, v - j
    f, g = f * f * (3 - 2 * f), g * g * (3 - 2 * g)
    h = lambda a, b: np.abs(np.sin(a * 12.9898 + b * 78.233 + seed) * 43758.5453) % 1.0
    return (h(i, j) * (1 - f) + h(i + 1, j) * f) * (1 - g) + (h(i, j + 1) * (1 - f) + h(i + 1, j + 1) * f) * g


def green(P, tags):
    """Where the copper has gone green: soft patches on the arch's crown, its right leg and on the curls, as in SR2."""
    x, y = np.floor(P[..., 0] / 2) * 2 + 0.7 * np.floor(P[..., 2] / 3), np.floor(P[..., 1])
    y = np.where(tags == 'curl', np.maximum(y, 5), y)           # the curls' feet like what stands on them
    n = 0.65 * cloud(x, y, 13, 3.0) + 0.35 * cloud(x, y, 5, 8.0)
    more = 0.20 * np.exp(-((x - 10) / 9) ** 2 - ((y - 62) / 7) ** 2) + 0.20 * np.exp(-((x - 37) / 6) ** 2 - ((y - 20) / 11) ** 2) + 0.12 * np.exp(-((x - 32) / 8) ** 2 - ((y - 54) / 7) ** 2)
    return n + more > np.where(tags == 'rim', 0.66, np.where(tags == 'curl', 0.60 - 0.12 * (y > 14), np.where(tags == 'ring', 0.74, 0.86)))


def gate():
    """Measured on the mesh at 64 px across: a rim 9.8 px thick, bars 5.6 px at 15.5 and 6 px from the middle, half a ring 10 px in
    radius under the arch, curls that rise 8 px and bend into the uprights; the outer bars stand on the curls."""
    k = 2 + 4 / math.sqrt(2)                                   # half the rim's thickness
    mid, spring = 8.0, H - R
    e = []
    for sx in (-1, 1):
        x = mid + sx * (R - k)
        leg = beam((x, 0), (x, spring + R * T16 + 0.1), 4, 4, tag='rim')       # up to its corner with the first slanted bar, and a hair on
        for q in leg:
            q.seams = (True, False)
        leg[0].faces.append('up')                              # seen by a hair: the slanted bar's front lies further back
        leg[0].seams, leg[0].keep = (False, False), True
        e += leg
    for j in range(-3, 4):
        a = math.radians(22.5 * j)
        c, d = np.array([mid, spring]) + (R - k) * np.array([math.sin(a), math.cos(a)]), np.array([math.cos(a), -math.sin(a)]) * math.ceil(2 * R * T16) / 2
        part = beam(c - d, c + d, 4, 4, tag='rim', thin=STEP * (j % 2))
        for q in part:
            q.seams = (True, True)                             # they run on into each other
        e += part
    for x, y0, y1 in ((-15.5, 12, 52), (-6, 0, 48), (6, 0, 48), (15.5, 12, 52)):
        e += beam((mid + x, y0), (mid + x, y1), 3, 2, tag='bar')
    side = 'south north up down'
    e += arc(53.5, 6, 10, 4.5, 11.5, [90 + 22.5 * i for i in range(9)], 'copper', side, tag='ring')
    for sx in (-1, 1):
        x = mid + sx * 21.6
        e += arc(8.0, 6.05, 10.05, 4.5, 11.5, [-sx * a for a in (0, 22.5, 45, 67.5)], 'copper', side, tag='curl', x=x)
        e.append(El((x - sx * 8.05, 5, 8), (10, 4, 7), rot(z=sx * 90), 'copper', side, tag='curl'))
    for sx in (-1, 1):                                         # the flange: into the wall's edges, and into the stone arch
        for x, y, long, turn, deep in ((R + 1.4, 19.5, 39, 0, 2), ((R + 0.5) * math.sin(math.radians(67.5)), spring + (R + 0.5) * math.cos(math.radians(67.5)), 14, sx * 22.5, 2 - 2 * STEP)):
            e.append(El((mid + sx * x, y, 8), (3, long, deep), rot(z=turn), 'copper', 'south north', tag='flange'))
            e[-1].like = 'bar'
    return Thing('labyrinth_copper_gate', e, 4, seed=21, extra=worn, patina=green)


def worn(P, L, N, tags):
    """Old copper, darker than the band under it, rubbed bright along the bevels, more on one side, as where the sun comes round
    SR2's bars."""
    edge = (np.abs(N[..., 0]) > 0.3) & (np.abs(N[..., 2]) > 0.3)
    out = np.where(edge & (N[..., 0] > 0), 1.5, 0.0) + np.where(edge & (N[..., 0] < 0), 0.3, 0.0)
    out = out + np.where((N[..., 1] > 0.3) & (np.abs(N[..., 2]) > 0.3), 0.6, 0.0) - np.where((N[..., 1] < -0.3) & (np.abs(N[..., 2]) > 0.3), 0.3, 0.0)
    plain = (tags == 'ring') | (tags == 'curl')
    out = out + np.where(plain & (np.abs(N[..., 2]) > 0.9) & (L[..., 1] > 1), 1.2, 0.0) - np.where(plain & (np.abs(N[..., 2]) > 0.9) & (L[..., 1] < -1), 0.4, 0.0)
    return out - 1.25


def cells(t, diagonal=False):
    """The gate's models: straight it is centred on a cell's edge and takes four of its 4 x 4 cells; at 45 degrees it is centred
    on the middle one of three cells that touch at their corners, which holds nearly all of it."""
    if diagonal:
        return t.grid([(x, y, -x) for x in (0, 1, -1) for y in (1, 3)], 45.0)
    return t.grid([(0, 1, 0), (1, 1, 0), (0, 3, 0), (1, 3, 0)], 0.0, (8, 0, 0), 'flange')


def things():
    return [gate()]


def files(t):
    name = f'mcslime:block/{t.name}'
    out = {f'textures/block/{t.name}.png': t.rgba, f'models/block/{t.name}/empty.json': {'textures': {'particle': name}}}
    for kind, askew in (('straight', False), ('diagonal', True)):
        out |= {f'models/block/{t.name}/{kind}_{x + 1}_{y}.json': m for (x, y, _), m in cells(t, askew).items() if m['elements']}
    return out


if __name__ == '__main__':
    for t in things():
        t.bake()
        print(f'{t.name}: {t.counts()[0]} elements, {t.counts()[1]} faces, atlas {t.tw}x{t.th}, {len(flicker(t.els))} faces that would flicker')
        if save(files(t)) and '--check' in sys.argv:
            raise SystemExit(1)
