"""What the 70% Terrarium buildings (terr_*_70.py) add to dream_kit.py: the mod's round brass frames, low round parapets with arches in
them, and slim round pillars with copper bands. A building lays its cells into G, {(x, y, z): block state} in the 70% mod frame.
"""
import numpy as np

import dream_kit as kit
from dream_kit import G, LOG_ as log, L, SMOOTH, SIDE, add, bearing, disc, far, rounded

BAND = 'terrarium_bronze_band'                                       # the Terrarium's wide band: this one name changes it in every building
COPPER = L + BAND                                                    # its corner is <name>_round_corner; the sky zone keeps its own band
kit.COPPER = COPPER                                                  # dream_kit's round platforms take it too
kit.MASONRY = tuple(dict.fromkeys((*kit.MASONRY, COPPER)))
kit.FULL.add(COPPER)

RING_WIDTH = (0, 0, 4, 4, 5, 6, 7, 8, 8, 9, 0, 10, 0, 11, 0, 12, 0, 14)       # BrassRingMath.RING_WIDTH
CORNER = L + 'sky_round_corner'
SLAB = SMOOTH + '_slab[type=bottom]'


def ring(d, middle, facing, there=lambda p: True, over=False):
    """one of the mod's round brass frames, labyrinth_brass_ring_d<d>, d odd, round the cell `middle`, its back against what is behind it;
    its cells run row by row from the bottom left as one looks at it (LabyrinthBrassRingBlock.cells). there: which cells to lay"""
    w, i, m = RING_WIDTH[d], 0, d // 2
    dx, dz = next((k for k, v in SIDE.items() if v == facing), (0, 0))
    dy = {'up': 1, 'down': -1}.get(facing, 0)
    x, y, z = middle
    for cy in range(d):
        for cx in range(d):
            g = [((2 * (cx * 16 + u) + 1 - 16 * d) ** 2 + (2 * (cy * 16 + v) + 1 - 16 * d) ** 2) for u in range(16) for v in range(16)]
            if any((2 * (8 * d - w)) ** 2 <= q < (16 * d) ** 2 for q in g):
                p = (x + m - cx, y, z + dy * (cy - m)) if dy else (x + dz * (cx - m), y - m + cy, z - dx * (cx - m))
                if there(p) and (over or p not in G):
                    G[p] = f'{L}brass_ring_d{d}[cell={i},facing={facing}]'
                    log[f'cells of rings d{d}'] += 1
                i += 1


def within(a, a0, a1):
    return (a - a0) % 360 <= (a1 - a0) % 360


def parapet(mid, r, y, a0, a1, state=SMOOTH):
    """ruinBlockRailing01: a low round wall on the edge of a round floor, one high, with a flat arch through each straight side"""
    whole = set(disc(mid, r))
    edge = {(x, z) for x, z in whole if far(x, z, mid) > r - 1.12 and within(bearing(x, z, mid), a0, a1)}
    held = {}
    for x, z in edge:
        out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) not in whole and (x, z + b) not in whole]
        held[x, z] = len(out) == 1
        G[x, y, z] = f"{CORNER}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]" if held[x, z] else state
    for x, z in edge:                                                                    # three straight cells in a row: an arch, its corners round
        for (a, b), t0, t1 in (((1, 0), 0, 4), ((0, 1), 6, 2)):
            row = [(x + a * k, z + b * k) for k in (-1, 0, 1)]
            side = [(x + b * s, z + a * s) in whole for s in (1, -1)]
            if all(held.get(q) is False for q in row) and side.count(True) == 1:
                G[row[0][0], y, row[0][1]] = f'{L}sky_arch_corner[turn={t0}]'
                G[row[2][0], y, row[2][1]] = f'{L}sky_arch_corner[turn={t1}]'
                del G[x, y, z]
                for q in row:                                                             # its flat top; round corners have no half block yet
                    G[q[0], y + 1, q[1]] = state + '_slab[type=bottom]'
                log['arches in parapets'] += 1
    log['parapets'] += 1
    return edge


def band(mid, y, r=1.5):
    """a round copper band right round a pillar"""
    rounded(disc((mid[0] + .5, mid[1] + .5), r), y, COPPER, COPPER + '_round_corner')
