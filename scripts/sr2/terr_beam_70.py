"""The Terrarium's main beam (SR2's cellTerrarium_MainEnergyBeamPuzzle): the two light sources that move, the windows their light goes through, and where
it arrives. RisingRoute.TERRARIUM_MAIN_BEAM moves them.

What SR2's scene has, in the mod's coordinates (70%, y100): the emitter in the museum's pool (413, 146, -167), which goes 21.8 blocks up; vents in both walls
at 168.8 and 174.7; the receiver on the stone arch in the gazebo (538, 167.5, -167.1); the emitter in the gazebo's ceiling (511.2, 186, -167), which comes
down to 175.6; the receiver over the museum's west niche (390.4, 173.6, -167.4), and a switch that hangs under it (390.2, 169.3, -167.3); a small switch right
under the Hyper Gordo. Which switch moves which, and which receiver opens which door, is not in the files: after their names and the user's recording of
2026-12-20 (15:49 to 15:54) the niche's switch raises the pool's, its light opens the gazebo's door; the Gordo's brings the ceiling's down, its light goes
back to the museum and opens the museum's door. SR2's vents are open; ours are glazed, or one could fly round the doors.

terr_museum and terr_gazebo do not come out of their scripts any more as they are, so this writes a plan for joint_mend.py, and two small files of its own:
terr_pool_emitter and terr_ceiling_emitter, each as it stands in the end (RisingRoute.Slide).

Run from the root of the repo:
  python -W ignore scripts/sr2/terr_beam_70.py <plan.json> && python -I -X utf8 scripts/sr2/joint_mend.py put <plan.json>
"""
import gzip
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import copper_trim as trim
import dream_kit as kit
import joint_mend
import round_pane
from dream_kit import GLASS, RING_WIDTH, ring_cells

M = 'mcslime:labyrinth_'
SMOOTH, BAND = M + 'sky_smooth', M + 'sky_copper_band'
UP = np.array((0, 1., 0))

POOL, RISE = (413, -167), 20                                           # the pool's emitter: its light source goes from 147 to 167 (feet)
CEILING, DROP = (511, -167), 13                                        # the ceiling's: from 185 to 172
GAZEBO_ORB, MUSEUM_ORB = (538, 167, -167), (390, 174, -168)
BUTTON = (390, 169, -167)
VENTS = (-166.5, 168.5), (-166.5, 174.5)                               # z, y: the middles of the museum's two
GREAT = (-167.0, 171.0), 4.1                                           # the middle of the gazebo's golden ring (labyEnergyBeamWall), and the glass in it


def old(name):
    """a finished building's blocks, in the mod's coordinates"""
    o = joint_mend.origin(name)
    f = joint_mend.File(gzip.open(f'{joint_mend.BLD}/{name}.nbt').read())
    return {tuple(a + b for a, b in zip(c, o)): r[0] for c, r in f.records().items()}


def layer(G, x, y, z, band=False):
    """a round pillar three wide, one block of it"""
    mat = BAND if band else SMOOTH
    for i in (-1, 0, 1):
        for k in (-1, 0, 1):
            way = {(-1, -1): 'west', (-1, 1): 'south', (1, -1): 'north', (1, 1): 'east'}.get((i, k))
            G[x + i, y, z + k] = f'{mat.removesuffix("_smooth")}_round_corner[facing={way}]' if way else mat


def flat_ring(G, d, x, y, z, facing):
    s = 1 if facing == 'up' else -1
    for i, (cx, cy) in enumerate(ring_cells(d)):
        G[x + d // 2 - cx, y, z + s * (cy - d // 2)] = f'{M}brass_ring_d{d}[cell={i},facing={facing}]'


def source(G, x, y, z, facing):
    G[x, y, z] = f'mcslime:light_source[facing={facing}]'
    G[x, y + 1, z] = 'mcslime:prisma_upper'


def pool_emitter():
    G, (x, z) = {}, POOL
    top = 147 + RISE
    plate = [(i, k) for i in range(-3, 4) for k in range(-3, 4) if abs(i) + abs(k) < 5]
    for y in range(145, top - 2):
        layer(G, x, y, z, band=y in (151, 158, top - 3))
    for i, k in plate:
        for y in (top - 2, top - 1):
            G[x + i, y, z + k] = SMOOTH
        for y in (145, 146):                                           # the plate leaves its bed in the floor, and the pool runs into it
            G.setdefault((x + i, y, z + k), 'minecraft:water[level=0]')
    flat_ring(G, 7, x, top, z, 'up')
    source(G, x, top, z, 'east')
    return G


def ceiling_emitter():
    """it hangs in a cage of four rods, so that it stands on something"""
    G, (x, z) = {}, CEILING
    y = 185 - DROP
    for h in range(y + 2, 190):
        layer(G, x, h, z, band=h in (y + 2, y + 8, y + 14))
    source(G, x, y, z, 'west')
    G[x, y - 1, z] = SMOOTH
    flat_ring(G, 3, x, y - 1, z, 'down')
    for i in (-1, 1):
        for k in (-1, 1):
            p = np.array((x + .5 + i * .97, y - .1, z + .5 + k * .97))
            trim.bar(p, p + UP * 2.15, (i, 0, k), .2, .2)
    G.update(trim.place(G))
    return G


def start(G, way, steps):
    """the part of it that is to be seen before it moves: shifted back, and only what lies inside its own box (Sinking.at)"""
    lo, hi = np.min(list(G), 0), np.max(list(G), 0)
    return {(x, y - way * steps, z): s for (x, y, z), s in G.items() if lo[1] <= y - way * steps <= hi[1]}


def write(name, G, note):
    kit.G.clear()
    kit.G.update(G)
    kit.write(name, {'sr2_cell': 'zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_MainEnergyBeamPuzzle', 'build_note': 'scripts/sr2/terr_beam_70.py', 'note': note})


def museum(W, pool):
    G = dict(W)
    G.update(start(pool, 1, RISE))
    # the two windows in the east wall, the glass in the inner layer, behind a brass ring. Outside, over the foyer's roof, they have a rim of stone
    far = lambda h, v: min(np.hypot(h - z, v - y) for z, y in VENTS)
    for p in [p for p, s in W.items() if p[0] == 449 and -169 <= p[2] <= -165 and 165 <= p[1] <= 178 and 'ivy' in s]:
        if p[1] == 178:
            G[p] = W[p].replace('tip=false', 'tip=true')
        else:
            G[p] = None
    for h, v in VENTS:
        z, y = int(h // 1), int(v // 1)
        for x in (450, 451):
            for i in range(-2, 3):
                for j in range(-2, 3):
                    if np.hypot(i, j) < 2:
                        G[x, y + j, z + i] = GLASS if x == 450 else None
        for n, (cx, cy) in enumerate(ring_cells(5)):
            G[449, y - 2 + cy, z + cx - 2] = f'{M}brass_ring_d5[cell={n},facing=west]'
    panes = round_pane.Panes('terr_museum')
    inside = 2.5 - RING_WIDTH[5] / 32
    for x, sides, edges in ((450, '-', [round_pane.ring(5, m) for m in VENTS]), (451, '+', [round_pane.edge(inside, m) for m in VENTS])):
        panes.cut(G, 'x', x, edges, lambda h, v, x=x: (GLASS if x == 450 else '') if far(h, v) < inside else SMOOTH, sides)
    print(panes.write())
    # the receiver over the niche, and the switch that hangs under it: a lamp, like the one over the Waterworks' pit
    x, y, z = MUSEUM_ORB
    for h in (y, y + 1):
        G[x, h, z] = None
    x, y, z = BUTTON
    G[x, y, z] = 'minecraft:pearlescent_froglight[axis=y]'
    G[x, y + 1, z] = G[x, y + 2, z] = BAND
    flat_ring(G, 3, x, y + 2, z, 'down')
    flat_ring(G, 3, x, y, z, 'down')
    return G


def gazebo(W, ceiling):
    G = dict(W)
    begun = start(ceiling, -1, DROP)
    x, z = CEILING
    for p in W:                                                        # its shaft is clear
        if abs(p[0] - x) < 2 and abs(p[2] - z) < 2 and min(c[1] for c in ceiling) <= p[1] < 190:
            G[p] = None
    G.update(begun)
    (h, v), r = GREAT
    far = lambda a, b: np.hypot(a - h, b - v)
    for y in range(166, 176):
        for k in range(-172, -161):
            if far(k + .5, y + .5) < r:
                G[478, y, k], G[477, y, k] = GLASS, None
    panes, H = round_pane.Panes('terr_gazebo'), {p: b for p, b in G.items() if b}
    for wall, sides in ((478, '+'), (477, '-')):
        panes.cut(H, 'x', wall, [round_pane.edge(r, GREAT[0])], lambda a, b, w=wall: (GLASS if w == 478 else '') if far(a, b) < r else SMOOTH, sides)
    print(panes.write())
    G.update(H)
    return G


def main(out):
    pool, ceiling = pool_emitter(), ceiling_emitter()
    plan = {}
    for name, make, part in (('terr_museum', museum, pool), ('terr_gazebo', gazebo, ceiling)):
        W = old(name)
        G = make(W, part)
        tidy = joint_mend.tidy
        rows = [[*p, s] for p, s in sorted(G.items()) if tidy(s) != W.get(p)]
        plan[name] = rows
        print(name, len(plan[name]), 'cells;', len(W), 'before')
    write('terr_pool_emitter', pool, '溫室微縮博物館水池裡的光源台升起來以後的樣子（RisingRoute.TERRARIUM_MAIN_BEAM 的 Slide）；升起前露出來的部分在 terr_museum 裡。')
    write('terr_ceiling_emitter', ceiling, '溫室涼亭天花板的光源降下來以後的樣子（RisingRoute.TERRARIUM_MAIN_BEAM 的 Slide）；降下來前露出來的部分在 terr_gazebo 裡。')
    trim.write()
    json.dump(plan, open(out, 'w'))


if __name__ == '__main__':
    main(sys.argv[1])
