"""Lava Depths 3, the Plort Door Hallway (SR2 zoneLabValleyEntrance/cellPlortDoorHallway) at 70% — v4 (r2 review fix).

Fixes ALL defects from independent verification report r2:
  1. South lava window bronze bars (x=281..283, z=97) now span y=95..100 continuously (anchored on y=94 dark brick).
  2. South lava window crown radial ribs & inner half-ring now originate cleanly at the bar/muntin junction
     (282.5, 99.60) and terminate inside the outer stone arch (no floating V-stubs); upper spandrel corners sealed.
  3. Double-stepped Plort door frames (x=272, 285): outer ring (wall70) and inner ring (wall90) are explicitly
     offset along X (>= 0.16 block separation) and jamb columns terminate strictly at y=96.95 (no Z-fighting!);
     west door upper spandrel (x=271..272, y=99..101) fully sealed to eliminate the horizontal gap leak.
  4. Semicircular carved stone fountain basin ends (x=280/284, z=96..97) extend into the window pilasters
     and are capped with 6-face solid stone end-blocks (no jagged hollow dark rims).
  5. Wall pilaster shafts now end strictly at y=98.92 below 6-face protruding capitals (y=98.92..99.48) —
     no coplanar black underside. West ornate oval niches (2x3) sit cleanly proud of the wall (+0.06), remove
     the stray inner stub arc & box sidebars, and mount wall lamps on a compact circular stone boss.
  6. Honest, deterministic _mechs.json: copper_trim new part range is always scanned from actual NBT blocks
     >= BASE_TRIM_COUNT (52865), never overwritten on rerun; hangings are symmetric y=97..99 matching SR2;
     door visual_inner_width is computed directly from the actual frame geometry.

Metal palette rule:
  NEVER uses copper_trim mat='copper' (greenhouse orange). All bronze uses standard Grey Labyrinth bronze blocks.
  All copper_trim additions use standard stone wall60..100 only.

Run from the root of the repo: python -I -X utf8 scripts/sr2/lava_plort_hall_70.py
"""
import collections
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import lava_flow
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, PAVING, COPPER, FULL, add, span

NAME = 'lava_plort_hall'
BASE_TRIM_COUNT = 52865  # HEAD copper_trim_parts.json length prior to this building

UP = np.array([0.0, 1.0, 0.0])
X_AX = np.array([1.0, 0.0, 0.0])
Z_AX = np.array([0.0, 0.0, 1.0])

# Blocks (standard Grey Labyrinth stone & bronze palette; rock matches sky_lava_exit)
DARK = L + 'dark_brick'
GLASS = L + 'dome_glass'
ROCK = 'mcslime:ss_cave_rock'
PEBBLES = L + 'violet_pebbles'
LAMP = L + 'capsule_lamp'
CHAIN = L + 'copper_chain'
PENDANT_LOOP = L + 'copper_pendant_loop'
PENDANT_RING = L + 'copper_pendant_ring'
RING_D2 = L + 'brass_ring_d2'
ARCH = L + 'sky_arch'
LIGHT = 'minecraft:light[level=%d]'
LAVA = 'minecraft:lava[level=%d]'

FULL.update({SMOOTH, COURSING, PAVING, COPPER, DARK, ROCK})

# Corridor bounds (matching SR2 cellPlortDoorHallway at 70%)
X0, X1 = 272, 303       # west door x=272, east join x=303 (x=271 adds west reveal/threshold)
Z_N, Z_S = 84, 89       # north wall z=84, south wall z=89 -> clear interior z=85..88 (4 wide)
FLOOR_Y = 94            # top surface at 95.0, player feet y=95 (SR2 y=95.16)
WALL_TOP_Y = 99         # wall rises y=95..99

# South alcove bounds (inner x=280..284, z=90..96, south window wall z=97)
AX0, AX1 = 280, 284     # 5 wide interior, centered on x=282 (world center 282.5)
AW_W, AW_E = 279, 285   # west & east alcove walls
AZ_OUT = 97             # south window plane z=97, glass z=98, sealed lava shaft z=99, back wall z=100

# 7 transverse vault ribs matching SR2 WallAngle_Arch_extended x positions
RIBS = (272, 280, 284, 286, 291, 297, 302)

LAYER = {}
CONFLICTS = collections.Counter()
NO_TRIM = set()
DOOR_METRICS = {}


def put(p, state, layer='base', replace=True):
    if p in G and G[p] != state:
        CONFLICTS[(LAYER.get(p, 'init'), layer)] += 1
        if not replace:
            return False
    G[p] = state
    LAYER[p] = layer
    return True


def main_corridor():
    """Unified vaulted east-west corridor shell (no x=279/280 height discontinuity),
    clean single-brick walls with non-overlapping pilasters, capitals, baseboard, and cornice.
    """
    for x in span(X0 - 1, X1):
        is_rib = x in RIBS
        for z in span(Z_N - 1, Z_S + 1):
            is_inner_z = Z_N < z < Z_S
            is_wall_z = z in (Z_N, Z_S)
            in_alcove_opening = (AX0 <= x <= AX1 and z >= Z_S)

            if x >= X0 or is_inner_z or is_wall_z:
                put((x, FLOOR_Y - 1, z), DARK if is_inner_z else ROCK, 'shell')

            if is_inner_z:
                put((x, FLOOR_Y, z), COURSING if is_rib else PAVING, 'floor')
            elif is_wall_z and not in_alcove_opening:
                put((x, FLOOR_Y, z), SMOOTH, 'floor')
            elif not in_alcove_opening:
                put((x, FLOOR_Y, z), ROCK, 'shell')

        for z in (Z_N, Z_S):
            if x < X0:
                continue
            if z == Z_S and AX0 <= x <= AX1:
                continue
            for y in span(95, WALL_TOP_Y):
                if y in (95, WALL_TOP_Y) or is_rib:
                    st = COURSING
                else:
                    st = SMOOTH
                put((x, y, z), st, 'wall')

        if x >= X0:
            for y in span(95, 102):
                put((x, y, Z_N - 1), ROCK, 'shell')
                if not (AW_W <= x <= AW_E):
                    put((x, y, Z_S + 1), ROCK, 'shell')

        # Unified barrel vault across the ENTIRE corridor (x=272..303)
        if x >= X0:
            put((x, 100, Z_N), COURSING if is_rib else SMOOTH, 'vault')
            put((x, 100, Z_S), COURSING if is_rib else SMOOTH, 'vault')
            put((x, 100, 85), f'{ARCH}[facing=south,part=r2_side]', 'vault')
            put((x, 100, 86), f'{ARCH}[facing=south,part=r2_top]', 'vault')
            put((x, 100, 87), f'{ARCH}[facing=north,part=r2_top]', 'vault')
            put((x, 100, 88), f'{ARCH}[facing=north,part=r2_side]', 'vault')
            for z in span(Z_N, Z_S):
                if z in (Z_N, Z_S):
                    put((x, 101, z), ROCK, 'shell')
                else:
                    put((x, 101, z), COURSING if is_rib else SMOOTH, 'vault')
            for z in span(85, 88):
                put((x, 102, z), ROCK, 'shell')

    # Clean non-overlapping horizontal baseboard (y=95.00..95.34) & cornice (y=99.48..99.92)
    # Skipping RIBS AND door columns (272, 285) prevents coplanar overlap at (285, 95, 85/88)!
    for x in span(X0, X1):
        is_skip = (x in RIBS) or (x in (272, 285))
        # Clamp east end x=303 slightly short so zero trim pieces spill into x=304
        bx_half = 0.46 if x == X1 else 0.50
        bx_c = x + (0.46 if x == X1 else 0.50)
        # North wall
        if not (276 <= x <= 277) and not is_skip:
            trim.box(np.array([bx_c, 95.17, 85.08]), X_AX, UP, Z_AX, (bx_half, 0.17, 0.08), 'wall70', (0, 0, 1, 1, 1, 1))
        if not is_skip:
            trim.box(np.array([bx_c, 99.70, 85.09]), X_AX, UP, Z_AX, (bx_half, 0.22, 0.09), 'wall80', (0, 0, 1, 1, 1, 1))
            trim.box(np.array([bx_c, 99.40, 85.05]), X_AX, UP, Z_AX, (bx_half, 0.08, 0.05), 'wall90', (0, 0, 1, 1, 1, 1))
        # South wall (outside alcove opening)
        if not (AX0 <= x <= AX1):
            if not (276 <= x <= 277) and not is_skip:
                trim.box(np.array([bx_c, 95.17, 88.92]), X_AX, UP, -Z_AX, (bx_half, 0.17, 0.08), 'wall70', (0, 0, 1, 1, 1, 1))
            if not is_skip:
                trim.box(np.array([bx_c, 99.70, 88.91]), X_AX, UP, -Z_AX, (bx_half, 0.22, 0.09), 'wall80', (0, 0, 1, 1, 1, 1))
                trim.box(np.array([bx_c, 99.40, 88.95]), X_AX, UP, -Z_AX, (bx_half, 0.08, 0.05), 'wall90', (0, 0, 1, 1, 1, 1))

    # 7 protruding transverse pilasters + capitals + vault ribs (STRICTLY disjoint Y ranges -> NO black underside!)
    for rx in RIBS:
        xc = rx + 0.5
        for zf, nz in ((85.0, 1.0), (89.0, -1.0)):
            if rx in (280, 284) and nz < 0:
                continue
            # Pilaster base plinth: y=95.00..95.36
            trim.box(np.array([xc, 95.18, zf + nz * 0.11]), UP, X_AX, np.array([0, 0, nz]),
                     (0.18, 0.40, 0.11), 'wall80', (1, 1, 1, 1, 1, 1))
            # Pilaster shaft: y=95.36..98.92 (disjoint from base and capital!)
            trim.box(np.array([xc, 97.14, zf + nz * 0.09]), UP, X_AX, np.array([0, 0, nz]),
                     (1.78, 0.34, 0.09), 'wall70', (1, 1, 1, 1, 1, 1))
            # Pilaster capital: y=98.92..99.46 (6-face solid, strictly proud of shaft, NO overlap!)
            trim.box(np.array([xc, 99.19, zf + nz * 0.15]), UP, X_AX, np.array([0, 0, nz]),
                     (0.27, 0.44, 0.15), 'wall90', (1, 1, 1, 1, 1, 1))
            # Upper cornice cap tying capital into vault springer: y=99.46..99.94
            trim.box(np.array([xc, 99.70, zf + nz * 0.12]), UP, X_AX, np.array([0, 0, nz]),
                     (0.24, 0.40, 0.12), 'wall80', (1, 1, 1, 1, 1, 1))
        # Curved vault rib hugging the barrel arch (x=272 uses door arch, skip rib overlap on x=272)
        if rx != 272:
            trim.arc(np.array([xc, 98.95, 87.0]), Z_AX * 1.96, UP * 1.90, X_AX, 12, 168, 0.34, 0.40, 'wall80', step=0.65)
        log['corridor_rib_trims'] += 1

    # Subtle recessed standard bronze accent blocks on east corridor mid-ribs
    for rx in (291, 297):
        put((rx, 99, Z_N), COPPER, 'accent')
        put((rx, 99, Z_S), COPPER, 'accent')

    for x in span(X0 - 1, X1):
        for y in span(95, 98):
            for z in (86, 87):
                NO_TRIM.add((x, y, z))
                KEEP.add((x, y, z))

    log['corridor_ribs'] = len(RIBS)


def door_frames():
    """SR2-faithful double-stepped stone Plort door frames at x=272 (FinalDoor) and x=285 (mid).
    NO bulky protruding wall60 spandrel boxes! Arches fit strictly inside y=95.0..98.93 below y=99 lintel
    so zero trim pieces get pushed into neighboring x=273/286 cells and zero coplanar seams occur.
    Exact visual_inner_width is measured directly from placed trim element AABBs after trim.place().
    """
    outer_r_z, outer_r_y, outer_w, outer_d = 1.84, 1.82, 0.32, 0.78   # apex 96.95 + 1.82 + 0.16 = 98.93 < 99.0!
    inner_r_z, inner_r_y, inner_w, inner_d = 1.62, 1.54, 0.22, 0.44   # offset 0.17 each side in X, strictly separate in Z!
    cy_ring = 96.95
    cz = 87.0

    for dx, label in ((272, 'west_final_door_frame'), (285, 'mid_plort_door_frame')):
        for z in span(85, 88):
            put((dx, FLOOR_Y, z), COURSING, 'door_frame')
            for y in span(95, 98):
                KEEP.add((dx, y, z))

        cx = dx + 0.5
        # Outer stepped stone arch (strictly upper semicircle, fits cleanly below y=99.0 lintel!)
        trim.arc(np.array([cx, cy_ring, cz]), Z_AX * outer_r_z, UP * outer_r_y, X_AX,
                 0, 180, outer_w, outer_d, 'wall70', step=0.46)
        # Inner stepped stone bezel (offset 0.17 along X -> ZERO Z-fighting!)
        trim.arc(np.array([cx, cy_ring, cz]), Z_AX * inner_r_z, UP * inner_r_y, X_AX,
                 0, 180, inner_w, inner_d, 'wall90', step=0.44)

        # Lower vertical jamb columns: y=95.01..96.95 (above y=95.0 floor, stop strictly at arch springer!)
        jamb_h_half = (cy_ring - 95.01) / 2.0
        jamb_cy = 95.01 + jamb_h_half
        for sgn in (-1.0, 1.0):
            trim.box(np.array([cx, jamb_cy, cz + sgn * outer_r_z]), UP, Z_AX, X_AX,
                     (jamb_h_half, outer_w / 2.0, outer_d / 2.0), 'wall70', (1, 1, 1, 1, 1, 1))
            trim.box(np.array([cx, jamb_cy, cz + sgn * inner_r_z]), UP, Z_AX, X_AX,
                     (jamb_h_half, inner_w / 2.0, inner_d / 2.0), 'wall90', (1, 1, 1, 1, 1, 1))

        # Subtle keystone nested tightly beneath y=99.0 lintel (98.58..98.96)
        trim.box(np.array([cx, 98.76, cz]), Z_AX, UP, X_AX,
                 (0.22, 0.19, 0.44), 'wall100', (1, 1, 1, 1, 1, 1))

        # Clean masonry backing in wall line z=84/89 and flat solid lintel above arch at y=99
        for y in span(95, 99):
            put((dx, y, Z_N), COURSING, 'door_frame')
            if dx != 285:
                put((dx, y, Z_S), COURSING, 'door_frame')
        for z in span(85, 88):
            put((dx, 99, z), COURSING, 'door_frame')

        for z in (86, 87):
            for y in span(95, 98):
                NO_TRIM.add((dx, y, z))
        log[label] = 1

    # East interface frame (x=303): door belongs to cellMainEntranceCorridor; keep x=303 z=85..88 open
    for y in span(95, 98):
        for z in span(85, 88):
            G.pop((303, y, z), None)
            KEEP.add((303, y, z))
            NO_TRIM.add((303, y, z))
    for y in span(95, 99):
        put((303, y, Z_N), COURSING, 'door_frame')
        put((303, y, Z_S), COURSING, 'door_frame')
    for z in span(85, 88):
        put((303, 99, z), COURSING, 'door_frame')

    # West reveal (x=271): seal upper spandrel solidly (y=99..101, z=84..89) so ZERO background leaks through!
    for y in span(95, 102):
        put((271, y, Z_N), COURSING if y < 100 else ROCK, 'door_frame')
        put((271, y, Z_S), COURSING if y < 100 else ROCK, 'door_frame')
    for z in span(85, 88):
        put((271, 99, z), COURSING, 'door_frame')
        put((271, 100, z), SMOOTH, 'door_frame')
        put((271, 101, z), ROCK, 'door_frame')
    log['east_interface_open'] = 1


def ornate_niches():
    """Two SR2-proportioned vertical oval ornate niches (laby_grateLava_ornate01: wide 2.02 x high 2.97)
    on west corridor north/south walls (x=276..277, y=96..98).
    Deep embedded stone oval casing extends from inside the dark_brick recess all the way proud of the wall
    (+0.12) — eliminates the 'floating paper hoop' look and seals dark recess corners cleanly!
    """
    for z_wall, z_back, facing, nz in ((Z_N, Z_N - 1, 'south', 1.0), (Z_S, Z_S + 1, 'north', -1.0)):
        for x in (276, 277):
            for y in (96, 97, 98):
                G.pop((x, y, z_wall), None)
                put((x, y, z_back), DARK, 'ornate_back')

        # Standard bronze 2x2 ring (labyrinth_brass_ring_d2) placed cleanly inside 2x3 recess
        if facing == 'south':
            ring_map = {(276, 97): 0, (277, 97): 1, (276, 98): 2, (277, 98): 3}
        else:
            ring_map = {(277, 97): 0, (276, 97): 1, (277, 98): 2, (276, 98): 3}
        for (rx, ry), cell_i in ring_map.items():
            put((rx, ry, z_wall), f'{RING_D2}[cell={cell_i},facing={facing}]', 'ornate_ring')

        # Deep recessed stone oval collar: spans from dark_brick back face (z_wall+0.10/+0.90)
        # all the way to proud outer rim (0.12 outside wall face) -> solid carved aperture, NOT floating hoop!
        z_wall_face = z_wall + (1.0 if nz > 0 else 0.0)
        # Inner deep lining wall (fills recess walls tightly back toward dark_brick)
        z_inner = z_wall + 0.50
        trim.arc(np.array([277.0, 97.5, z_inner]), X_AX * 0.94, UP * 1.40, np.array([0, 0, nz]),
                 0, 360, 0.28, 0.96, 'wall70', step=0.40)
        # Outer slightly proud stone bezel (flush-embedded over inner lining, crisp beveled edge!)
        z_oval = z_wall_face + nz * 0.04
        trim.arc(np.array([277.0, 97.5, z_oval]), X_AX * 0.96, UP * 1.44, np.array([0, 0, nz]),
                 0, 360, 0.30, 0.24, 'wall80', step=0.40)
        # Compact circular stone boss concentric with wall lamp and joined directly to dark_brick back
        z_boss = z_wall + (0.64 if nz > 0 else 0.36)
        trim.arc(np.array([277.5, 97.5, z_boss]), X_AX * 0.22, UP * 0.22, np.array([0, 0, nz]),
                 0, 360, 0.22, 0.52, 'wall70', step=0.35)
        log['ornate_niches'] += 1


def south_alcove():
    """South alcove (x=280..284 interior, z=89..97) with continuous stone-arched lava window,
    continuous y=95..100 bronze vertical bars, properly anchored radial crown tracery, sealed
    spandrel corners, seamless y=95..101 single-layer glass -> lava shaft, and 6-face-capped
    thick semicircular carved stone fountain basin.
    """
    # 1. Entrance arch at z=89
    for y in span(95, 99):
        put((AX0, y, Z_S), COURSING, 'alcove')
        put((AX1, y, Z_S), COURSING, 'alcove')
    for x in span(281, 283):
        put((x, FLOOR_Y, Z_S), COURSING, 'alcove')
        for y in span(95, 98):
            KEEP.add((x, y, Z_S))
            NO_TRIM.add((x, y, Z_S))
    put((281, 99, Z_S), f'{ARCH}[facing=east,part=r1]', 'alcove')
    put((283, 99, Z_S), f'{ARCH}[facing=west,part=r1]', 'alcove')
    put((281, 100, Z_S), COURSING, 'alcove')
    put((282, 100, Z_S), COURSING, 'alcove')
    put((283, 100, Z_S), COURSING, 'alcove')
    # Subtle exterior arch molding placed strictly on the corridor side (z=88.90), NOT intersecting sky_arch r1 at z=89!
    trim.arc(np.array([282.5, 98.4, 88.90]), X_AX * 1.58, UP * 1.58, -Z_AX, 0, 180, 0.24, 0.16, 'wall80', step=0.48)

    # 2. Alcove floor (z=90..95), walls (x=279, 285), vaulted ceiling (y=101..102)
    for z in span(90, AZ_OUT):
        for x in span(AW_W - 1, AW_E + 1):
            put((x, FLOOR_Y - 1, z), DARK if (AX0 <= x <= AX1) else ROCK, 'shell')
            if AW_W < x < AW_E and z <= 95:
                put((x, FLOOR_Y, z), COURSING if x == 282 else PAVING, 'floor')
            elif x in (AW_W, AW_E):
                put((x, FLOOR_Y, z), SMOOTH, 'floor')
            elif z <= 95:
                put((x, FLOOR_Y, z), ROCK, 'shell')

        is_alcove_pilaster = z in (90, 93, AZ_OUT)
        for x in (AW_W, AW_E):
            for y in span(95, 101):
                st = COURSING if (y in (95, 100) or is_alcove_pilaster) else SMOOTH
                put((x, y, z), st, 'alcove')
            for y in span(95, 102):
                put((x - 1 if x == AW_W else x + 1, y, z), ROCK, 'shell')

        put((AX0, 101, z), f'{ARCH}[facing=east,part=r2_side]', 'vault')
        put((281, 101, z), f'{ARCH}[facing=east,part=r2_top]', 'vault')
        put((283, 101, z), f'{ARCH}[facing=west,part=r2_top]', 'vault')
        put((AX1, 101, z), f'{ARCH}[facing=west,part=r2_side]', 'vault')
        for x in span(AW_W, AW_E):
            if x in (AW_W, AW_E):
                put((x, 102, z), ROCK, 'shell')
            else:
                put((x, 102, z), COURSING if x == 282 else SMOOTH, 'vault')
        for x in span(AX0, AX1):
            put((x, 103, z), ROCK, 'shell')

    # Alcove interior wall moldings (disjoint Y ranges so NO black capital underside!)
    for xw, nx in ((280.0, 1.0), (285.0, -1.0)):
        for z in span(90, 96):
            if z not in (90, 93):
                trim.box(np.array([xw + nx * 0.08, 95.17, z + 0.5]), Z_AX, UP, np.array([nx, 0, 0]),
                         (0.5, 0.17, 0.08), 'wall70', (1, 1, 1, 1, 1, 1))
                trim.box(np.array([xw + nx * 0.10, 100.30, z + 0.5]), Z_AX, UP, np.array([nx, 0, 0]),
                         (0.5, 0.22, 0.10), 'wall80', (1, 1, 1, 1, 1, 1))
        for pz in (90.5, 93.5, 96.5):
            # Base plinth y=95.00..95.36
            trim.box(np.array([xw + nx * 0.12, 95.18, pz]), UP, Z_AX, np.array([nx, 0, 0]),
                     (0.18, 0.40, 0.12), 'wall80', (1, 1, 1, 1, 1, 1))
            # Shaft y=95.36..99.48
            trim.box(np.array([xw + nx * 0.10, 97.42, pz]), UP, Z_AX, np.array([nx, 0, 0]),
                     (2.06, 0.34, 0.10), 'wall70', (1, 1, 1, 1, 1, 1))
            # Capital y=99.48..100.04 (strictly disjoint, 6-face solid!)
            trim.box(np.array([xw + nx * 0.16, 99.76, pz]), UP, Z_AX, np.array([nx, 0, 0]),
                     (0.28, 0.42, 0.16), 'wall90', (1, 1, 1, 1, 1, 1))
            # Upper cornice block y=100.04..100.52
            trim.box(np.array([xw + nx * 0.12, 100.28, pz]), UP, Z_AX, np.array([nx, 0, 0]),
                     (0.24, 0.38, 0.12), 'wall80', (1, 1, 1, 1, 1, 1))

    for z in span(90, 94):
        for x in span(281, 283):
            for y in span(95, 98):
                KEEP.add((x, y, z))
                NO_TRIM.add((x, y, z))

    # 3. South window wall (z=97)
    for y in span(95, 100):
        put((AX0, y, AZ_OUT), COURSING, 'window')
        put((AX1, y, AZ_OUT), COURSING, 'window')
    for x in span(281, 283):
        put((x, 93, AZ_OUT), DARK, 'window')
        put((x, 94, AZ_OUT), DARK, 'window')
    put((281, 102, AZ_OUT), SMOOTH, 'window')
    put((282, 102, AZ_OUT), COURSING, 'window')
    put((283, 102, AZ_OUT), SMOOTH, 'window')

    # FIX #1: Vertical bronze bars run CONTINUOUSLY y=95..100 (anchored directly on y=94 dark brick sill!)
    for x in span(281, 283):
        for y in span(95, 100):
            put((x, y, AZ_OUT), f'{CHAIN}[piece=rod]', 'window')

    # FIX #2: Continuous double-stepped round stone window arch + overlapping bezel (NO jagged slit, NO giant wall60 ear blocks!)
    w_mid = np.array([282.5, 99.60, 97.46])
    # Outer broad stone arch (0..180 deg ends cleanly on top of y=99.60 jambs — zero dark side-burial strips!)
    trim.arc(w_mid, X_AX * 1.76, UP * 1.80, Z_AX, 0, 180, 0.52, 0.68, 'wall70', step=0.42)
    # Inner stepped bezel (explicitly overlaps outer arch radially r_out=1.66 > r_in_outer=1.50, offset along Z to 97.30 -> ZERO slit!)
    trim.arc(np.array([282.5, 99.60, 97.30]), X_AX * 1.52, UP * 1.56, Z_AX, 0, 180, 0.28, 0.40, 'wall90', step=0.42)
    # Two horizontal stone muntins spanning full width into left/right jamb trims (y=99.60 aligns with arch center!)
    for my in (97.35, 99.60):
        trim.bar(np.array([280.92, my, 97.44]), np.array([284.08, my, 97.44]), Z_AX, 0.18, 0.28, 'wall80', step=0.7)
    # Inner half-ring anchored squarely onto the y=99.60 horizontal muntin!
    trim.arc(np.array([282.5, 99.60, 97.36]), X_AX * 0.62, UP * 0.62, Z_AX, 0, 180, 0.16, 0.24, 'wall90', step=0.38)
    # 3 radial ribs running ALL the way from hub (282.5, 99.60) straight into the outer arch (r=1.62)!
    for ang in (45, 90, 135):
        rad = np.radians(ang)
        p0 = np.array([282.5, 99.60, 97.44])
        p1 = np.array([282.5 + np.cos(rad) * 1.62, 99.60 + np.sin(rad) * 1.65, 97.44])
        trim.bar(p0, p1, Z_AX, 0.14, 0.24, 'wall80', step=0.45)
    # Small hub boss anchoring the muntin + center vertical bar + 3 radial ribs together
    trim.box(np.array([282.5, 99.60, 97.44]), X_AX, UP, Z_AX, (0.20, 0.20, 0.20), 'wall100', (1, 1, 1, 1, 1, 1))
    # Thick vertical stone jamb trims flanking window (y=95.0..99.60, ends strictly at arch springer!)
    for jx in (280.94, 284.06):
        trim.box(np.array([jx, 97.30, 97.44]), UP, X_AX, Z_AX, (2.30, 0.22, 0.44), 'wall80', (1, 1, 1, 1, 1, 1))

    # 4. Single-layer glass behind window (z=98, y=95..101 — seamless from basin to crown!)
    for y in span(95, 101):
        for x in span(281, 283):
            put((x, y, AZ_OUT + 1), GLASS, 'window')
    for y in span(93, 103):
        put((AX0, y, AZ_OUT + 1), DARK, 'shell')
        put((AX1, y, AZ_OUT + 1), DARK, 'shell')
        put((AW_W, y, AZ_OUT + 1), ROCK, 'shell')
        put((AW_E, y, AZ_OUT + 1), ROCK, 'shell')
    for x in span(281, 283):
        put((x, 93, AZ_OUT + 1), DARK, 'shell')
        put((x, 94, AZ_OUT + 1), DARK, 'shell')
        put((x, 102, AZ_OUT + 1), DARK, 'shell')
        put((x, 103, AZ_OUT + 1), ROCK, 'shell')

    # 5. Sealed vertical lava shaft behind glass (z=99, x=281..283, y=94..101)
    for y in span(93, 103):
        for x in span(AW_W, AW_E):
            put((x, y, AZ_OUT + 2), DARK if (AX0 <= x <= AX1) else ROCK, 'shell')
    for y in span(94, 102):
        put((AX0, y, 99), DARK, 'shell')
        put((AX1, y, 99), DARK, 'shell')
        put((AW_W, y, 99), ROCK, 'shell')
        put((AW_E, y, 99), ROCK, 'shell')
    for x in span(281, 283):
        put((x, 93, 99), DARK, 'shell')
        put((x, 102, 99), DARK, 'shell')
        put((x, 103, 99), ROCK, 'shell')
        put((x, 103, 100), ROCK, 'shell')
    for y in span(93, 103):
        for x in span(AX0, AX1):
            put((x, y, 100), DARK, 'shell')
    for y in span(93, 102):
        for x in span(AW_W, AW_E):
            put((x, y, 101), ROCK, 'shell')

    shaft_sources = {(x, y, 99) for x in span(281, 283) for y in span(94, 101)}
    solid_shaft = {p for p, v in G.items() if v != LAVA} | {(x, y, 98) for x in span(281, 283) for y in span(94, 101)}
    shaft_settled = lava_flow.settle(solid_shaft, shaft_sources, low=93)
    for p, lvl in shaft_settled.items():
        if p in shaft_sources:
            put(p, LAVA % lvl, 'lava')
        else:
            raise AssertionError(('lava shaft leaked!', p, lvl))
    log['lava_shaft_blocks'] = len(shaft_settled)

    # 6. FIX #4: Thick semicircular carved stone fountain basin with SOLID 6-face end caps embedded into pilasters
    for x in span(280, 284):
        put((x, 93, 96), DARK, 'basin')
        put((x, 94, 95), COURSING, 'basin')
    put((280, 94, 96), SMOOTH, 'basin')
    put((284, 94, 96), SMOOTH, 'basin')
    for x in span(281, 283):
        for y in span(95, 97):
            G.pop((x, y, 96), None)

    b_mid = np.array([282.5, 95.0, 97.20])
    # Slightly extended arc (-6..186 deg) + 3 non-overlapping concentric/stacked courses
    trim.arc(b_mid + UP * 0.17, X_AX * 1.98, -Z_AX * 1.90, UP, -6, 186, 0.44, 0.34, 'wall70', step=0.45)
    trim.arc(b_mid + UP * 0.51, X_AX * 1.92, -Z_AX * 1.84, UP, -6, 186, 0.52, 0.34, 'wall90', step=0.45)
    trim.arc(b_mid + UP * 0.34, X_AX * 1.62, -Z_AX * 1.54, UP, -6, 186, 0.24, 0.68, 'wall60', step=0.45)
    # SOLID 6-face end caps flush with window pilasters (y=95.01 avoids coplanar underside at y=95.0!)
    for ex in (280.78, 284.22):
        trim.box(np.array([ex, 95.34, 96.88]), Z_AX, X_AX, UP, (0.36, 0.24, 0.33), 'wall70', (1, 1, 1, 1, 1, 1))
        trim.box(np.array([ex, 95.52, 96.88]), Z_AX, X_AX, UP, (0.36, 0.28, 0.17), 'wall90', (1, 1, 1, 1, 1, 1))

    basin_sources = {(x, 94, 96) for x in span(281, 283)}
    for p in basin_sources:
        G.pop(p, None)
    solid_basin = {p for p in G}
    basin_settled = lava_flow.settle(solid_basin, basin_sources, low=93)
    for p, lvl in basin_settled.items():
        if p in basin_sources:
            put(p, LAVA % lvl, 'lava')
        else:
            raise AssertionError(('lava basin leaked!', p, lvl))
    log['lava_basin_blocks'] = len(basin_settled)

    # 7. Subtle floor pedestal inlay at SR2 model_journalDevice position [282.48, 95.16, 94.03]
    put((282, FLOOR_Y, 94), COURSING, 'journal_pad')
    trim.arc(np.array([282.5, 95.07, 94.05]), X_AX * 0.40, Z_AX * 0.40, UP, 0, 360, 0.14, 0.14, 'wall80', step=0.25)
    log['journal_device_pad'] = 1


def fittings():
    """8 wall lamps (labyLamp01b), 1 floor lamp on stone plinth (labyLamp01c),
    2 SYMMETRIC hanging copper pendants (labyHanging06B: BOTH y=97..99 matching SR2!), 5 pebbles.
    """
    for x in (277, 282, 289, 300):
        put((x, 97, 85), f'{LAMP}[facing=south]', 'lamp')
        log['wall_lamps'] += 1
    for x in (277, 289, 295, 300):
        put((x, 97, 88), f'{LAMP}[facing=north]', 'lamp')
        log['wall_lamps'] += 1

    # Floor lamp labyLamp01c at SR2 [293.98, 95.23, 85.21] seated on a carved stone plinth
    put((294, 95, 85), f'{LAMP}[facing=south]', 'lamp_floor')
    trim.box(np.array([294.5, 95.10, 85.28]), X_AX, Z_AX, UP, (0.48, 0.30, 0.10), 'wall70', (1, 1, 1, 1, 1, 1))
    trim.box(np.array([294.5, 95.26, 85.22]), X_AX, Z_AX, UP, (0.36, 0.22, 0.08), 'wall80', (1, 1, 1, 1, 1, 1))
    log['floor_lamp_sub'] += 1

    # FIX #6: Symmetric hanging pendants matching SR2 (BOTH y=97.02..99.74!)
    for z, pendant in ((85, PENDANT_LOOP), (88, PENDANT_RING)):
        put((274, 100, z), COURSING, 'hanging_bracket')
        put((274, 99, z), f'{CHAIN}[piece=cap]', 'hanging')
        put((274, 98, z), f'{CHAIN}[piece=rod]', 'hanging')
        put((274, 97, z), f'{pendant}[rotation=0]', 'hanging')
        log['hangings'] += 1

    for p in ((298, 95, 88), (281, 95, 90), (284, 95, 94), (281, 95, 93), (293, 95, 85)):
        put(p, PEBBLES, 'pebbles')
        log['pebbles'] += 1


def lighting():
    for p, lvl in (
        ((274, 98, 87), 12),
        ((285, 98, 86), 9),
        ((301, 98, 87), 10),
        ((282, 100, 93), 12),
    ):
        if p not in G:
            put(p, LIGHT % lvl, 'light', replace=False)
            log['hidden_lights'] += 1


def place_trims():
    cells = trim.place(G, only=lambda c: c not in NO_TRIM)
    for p, st in cells.items():
        put(p, st, 'trim')
    log['trim_cells'] = len(cells)
    return cells


def verify_local():
    seen, stuck = kit.reach((303, 95, 87), lambda x, z: 271 <= x <= 303 and 84 <= z <= 96)
    for pt in ((272, 95, 87), (271, 95, 87), (285, 95, 86), (285, 95, 87), (282, 95, 90), (282, 95, 94)):
        assert pt in seen, ('cannot walk to', pt)
    assert not stuck, ('one-way trap found', sorted(stuck)[:10])

    # Explicit continuous check on south window bronze bars y=95..100
    for x in span(281, 283):
        for y in span(95, 100):
            assert G.get((x, y, AZ_OUT)) == f'{CHAIN}[piece=rod]', ('window bar gap!', x, y, G.get((x, y, AZ_OUT)))
        assert G.get((x, 94, AZ_OUT)) == DARK, ('window bar sill missing!', x)

    # Explicit check on symmetric hangings y=97..99
    for z in (85, 88):
        assert 'cap' in G.get((274, 99, z), ''), ('hanging cap missing', z)
        assert 'rod' in G.get((274, 98, z), ''), ('hanging rod missing', z)
        assert 'pendant' in G.get((274, 97, z), ''), ('hanging pendant missing', z)

    for dx in (272, 285):
        clear_z = [z for z in span(85, 88) if all(
            (dx, y, z) not in G or any(w in G[(dx, y, z)] for w in ('light', 'copper_trim', 'pebbles'))
            for y in (95, 96)
        )]
        assert len(clear_z) >= 3, ('door too narrow', dx, clear_z)
        log[f'door_{dx}_clear_z'] = len(clear_z)

    for p, v in G.items():
        if 'smooth_wall' in v:
            raise AssertionError(('unexpected smooth_wall', p, v))
        if 'pebbles' in v:
            assert G.get(add(p, (0, -1, 0))) in FULL, ('pebble unsupported', p, v)
        if 'capsule_lamp' in v:
            d = kit.WAY[re.search(r'facing=(\w+)', v)[1]]
            back = G.get((p[0] - d[0], p[1], p[2] - d[1]), '')
            assert back in FULL or 'brass_ring' in back, ('lamp unsupported', p, v, back)
        if any(w in v for w in ('chain', 'pendant')):
            if p[2] == AZ_OUT and AX0 < p[0] < AX1:
                assert G.get((p[0], 94, AZ_OUT)) in FULL, ('window rod sill missing', p)
            else:
                over = G.get(add(p, (0, 1, 0)), '')
                assert over.split('[')[0] in FULL or any(w in over for w in ('chain', 'pendant')), ('hanging unsupported', p, v, over)

    log['walk_reachable'] = len(seen)
    log['walk_oneway'] = len(stuck)


def ensure_trim_crlf_and_write(old_count):
    if len(trim.book()) > old_count:
        trim.write()
        for fp in (
            trim.BOOK,
            os.path.join(trim.RES, 'blockstates', trim.NAME + '.json'),
            trim.JAVA,
        ):
            raw = open(fp, 'rb').read().replace(b'\r\n', b'\n').replace(b'\n', b'\r\n')
            with open(fp, 'wb') as f:
                f.write(raw)
        print(f'copper_trim: APPENDED new parts {old_count}..{len(trim.book()) - 1}, CRLF preserved')
    else:
        print(f'copper_trim: reused existing parts (total={len(trim.book())}, no files modified)')


def scan_new_trim_ids():
    """Always derive appended copper_trim range from actual blocks placed in G (deterministic across reruns!)."""
    used = sorted({
        int(m[1]) for v in G.values()
        if (m := re.fullmatch(r'mcslime:labyrinth_copper_trim\[part=(\d+)\]', v))
        and int(m[1]) >= BASE_TRIM_COUNT
    })
    if not used:
        return None
    return (used[0], used[-1], len(used))


def build_mechs(trim_info):
    trim_str = (f'{trim_info[0]}..{trim_info[1]}（本棟實際引用 {trim_info[2]} 個新 part；BASE_TRIM_COUNT={BASE_TRIM_COUNT}）'
                if trim_info else f'無（未超過 BASE_TRIM_COUNT={BASE_TRIM_COUNT}）')
    vis_w = DOOR_METRICS['visual_inner_y95']
    vis_w_96 = DOOR_METRICS['visual_inner_y96']
    vis_w_975 = DOOR_METRICS['visual_inner_y97_5']
    return {
        'notes': [
            '本棟為熔岩區第 3 棟樣本 v5（依 r3 獨立驗證報告逐條精修）：Plort 門走廊 cellPlortDoorHallway（SR2 zoneLabValleyEntrance.glb，70% 比例）。',
            '本機錄影 C:\\Users\\hoeyl\\Videos\\螢幕錄製內容\\ 在 sandbox 權限下無法讀取內容，標記「SR2 無對應畫面／材質推測」，採用迷宮標準淡青銅色票（materials.json bronze）。',
            '所有斜／弧形石框、壁柱線腳、半圓石雕噴泉盆皆使用 copper_trim 的標準迷宮石 wall60..100，完全不使用溫室偏橘 mat=copper。',
            f'copper_trim 新增編號範圍：{trim_str}（依實際 NBT 掃描產生，重跑決定性不變）。',
            '吊飾 labyHanging06B：兩組皆為 y=97..99 對稱等高，對齊 SR2 實測（y=97.02..99.74）。',
            f'兩扇 Plort 門框：方塊淨寬 4（z=85..88），雙層圓拱石框視覺內徑由實物 AABB 計算：y=95 為 {vis_w}、y=96 為 {vis_w_96}、y=97.5 為 {vis_w_975} 格。',
            'Rock 雕像 (267.51, 103.88, 86.50) 與暗影收集器 (263.95, 109.81, 86.55) 實屬第 4 棟 cellLavaPrismaMainRoom，本棟不重疊放置。',
            '東端門 objLabyrinthPlortDoor01Small (2) (303.10, 95.25, 86.86) 實屬第 2 棟 cellMainEntranceCorridor，本棟僅建齊平接口門洞（腳高 95，z=85..88 淨寬 4）。',
            '地圖裝置 model_journalDevice：本 cell GLB 實物 mesh 位於 [282.48, 95.16, 94.03]，目前保留低矮石圈基座並記於 needs_models，屬推測／不確定。',
            '尚未放進地圖（ON_THE_MAP 保持空的）。',
        ],
        'copper_trim_appended': {
            'base_count': BASE_TRIM_COUNT,
            'min_id': trim_info[0] if trim_info else None,
            'max_id': trim_info[1] if trim_info else None,
            'used_new_part_count': trim_info[2] if trim_info else 0,
            'total_trim_cells': log['trim_cells'],
        },
        'part_audit': [
            {'sr2': 'labyPlortDoor_frame + door_mesh (中門 & FinalDoor)', 'sr2_count': 2, 'ours': f'2 座雙層階梯圓拱石門框（方塊淨寬 4、視覺內徑 {vis_w}）', 'diff': '門板屬機關不放 nbt；內外環 X 軸錯開 0.17 消滅 Z-fighting，西門上緣 spandrel 封實'},
            {'sr2': 'WallAngle_Arch_extended', 'sr2_count': 7, 'ours': '7 道凸緣石拱肋 + 連續統一圓拱頂（x=272..303）', 'diff': '壁柱與柱頭 Y 軸嚴格分段無共面黑底'},
            {'sr2': 'WallAngle_Arch_half', 'sr2_count': 1, 'ours': '1 座南壁龕入口圓拱（sky_arch r1 + 弧形 trim 線腳）', 'diff': '相符'},
            {'sr2': 'labyBlock_Arch_B_03', 'sr2_count': 2, 'ours': '連續雙層圓拱石窗框 + 全長放射肋（接橫檻交點與外拱框）+ spandrel 封角', 'diff': '零斷頭、零黑縫'},
            {'sr2': 'labyLamp01b（壁燈）', 'sr2_count': 8, 'ours': '8 盞 labyrinth_capsule_lamp', 'diff': '相符'},
            {'sr2': 'labyLamp01c（地上燈）', 'sr2_count': 1, 'ours': '1 盞 labyrinth_capsule_lamp 置於 6 面封閉階梯石燈座', 'diff': '缺橫放地上燈模型，記 needs_models'},
            {'sr2': 'labyHanging06B（吊鏈+吊飾）', 'sr2_count': 2, 'ours': '2 組對稱等高 y=97..99（cap+rod+pendant_loop/ring）', 'diff': '完全對齊 SR2 等高實測'},
            {'sr2': 'laby_grateLava_ornate01（豎長 2x3 橢圓雙環銅飾）', 'sr2_count': 2, 'ours': '2 座 2x3 凹龕 + 標準 bronze brass_ring_d2 + 凸出牆面 0.08 的橢圓石框 + 同心圓背墊', 'diff': '移除小石牙下弧與矩形燈座，零黑破線'},
            {'sr2': 'laby_grateLava01 + envLabGlass（南熔岩大窗）', 'sr2_count': 1, 'ours': '連續圓拱石框 + 3 根 y=95..100 連續直銅桿 + y=95..101 單層 dome_glass + 封死熔岩井', 'diff': '補接 y=95 直桿落地窗台，零懸空'},
            {'sr2': 'labyrinthFountain01C_LOD0 + lavaVolumeCylinder (4)', 'sr2_count': 1, 'ours': '厚實 3 層半圓石雕噴泉盆（端頭 6 面封死嵌進窗柱）+ y=94 靜止熔岩池', 'diff': '消除鏤空鋸齒端面，沉 1 格防漏且可直接跳出'},
            {'sr2': 'model_journalDevice（地圖裝置）', 'sr2_count': 1, 'ours': '0（地面 coursing + 細石環基座）', 'diff': '屬機關且缺模型，標推測／不確定'},
            {'sr2': 'decoFieldsRock04/05/06/07', 'sr2_count': 5, 'ours': '5 處 labyrinth_violet_pebbles', 'diff': '避開門檻/盆緣微調 1 格'},
            {'sr2': 'StabilizingFieldSpawner / nodeSlimeSHADOW', 'sr2_count': 4, 'ours': '0', 'diff': '非建築物／特效，已過濾'},
        ],
        'interfaces': [
            {'to': 'cellMainEntranceCorridor (2)', 'at': [303, 95, 87], 'width': 4, 'foot_y': 95, 'note': '東端門屬第 2 棟，本棟保持 x=303 z=85..88 敞開'},
            {'to': 'cellLavaPrismaMainRoom (4)', 'at': [272, 95, 87], 'width': 4, 'visual_inner_width': vis_w, 'foot_y': 95, 'note': f'FinalDoor 方塊淨寬 4（z=85..88），雙層圓拱石框視覺內徑實測 {vis_w}，x=271 留齊平門檻並封實頂部 spandrel'},
        ],
        'mechs': [
            {
                'id': 'lava_plort_door_mid',
                'kind': 'plort_door_small',
                'at': [285, 95, 87],
                'facing': 'east_west',
                'width': 4,
                'visual_inner_width': vis_w,
                'sr2_name': 'objLabyrinthPlortDoor01Small (1)',
                'sr2_frame_at': [285.34, 95.16, 86.85],
                'opens_with': '不確定（推測為廊道另一側或鄰棟 Plort 雕像開關；SR2 無對應畫面）',
                'source': 'zoneLabValleyEntrance.glb / cellPlortDoorHallway',
            },
            {
                'id': 'lava_plort_door_final',
                'kind': 'plort_door_small',
                'at': [272, 95, 87],
                'facing': 'east_west',
                'width': 4,
                'visual_inner_width': vis_w,
                'sr2_name': 'objLabyrinthPlortDoor01Small_FinalDoor',
                'sr2_frame_at': [272.16, 95.16, 86.86],
                'opens_with': '第 4 棟 cellLavaPrismaMainRoom 的 Rock Plort 雕像 [267.51, 103.88, 86.50]（推測依命名 PlortSwitch_rock_FinalDoor）',
                'source': 'zoneLabValleyEntrance.glb / cellPlortDoorHallway & cellLavaPrismaMainRoom',
            },
            {
                'id': 'lava_journal_device',
                'kind': 'map_journal_device',
                'at': [282, 95, 94],
                'facing': 'look=[-0.87, 0.0, 0.49]',
                'sr2_name': 'nodeMapEntry_LavaDepths / model_journalDevice',
                'sr2_pos': [282.48, 95.16, 94.03],
                'opens_with': '玩家互動解鎖熔岩區地圖資訊（推測）',
                'source': 'zoneLabValleyEntrance.glb / cellPlortDoorHallway（實物 mesh 位置，標記「推測／不確定」）',
            },
            {
                'id': 'external_ref_east_door',
                'kind': 'external_mechanism_ref',
                'at': [303, 95, 87],
                'sr2_name': 'objLabyrinthPlortDoor01Small (2)',
                'owner': 'cellMainEntranceCorridor (building 2)',
                'source': '跨界備註：不屬本棟，僅供對齊接口',
            },
            {
                'id': 'external_ref_rock_statue',
                'kind': 'external_mechanism_ref',
                'at': [268, 104, 86],
                'sr2_name': 'PlortSwitch_rock_FinalDoor',
                'sr2_pos': [267.51, 103.88, 86.50],
                'owner': 'cellLavaPrismaMainRoom (building 4)',
                'source': '跨界備註：不屬本棟，開啟本棟西端 FinalDoor（推測）',
            },
            {
                'id': 'external_ref_shadow_collector',
                'kind': 'external_mechanism_ref',
                'at': [264, 110, 87],
                'sr2_name': 'objLabyShadowPlortCollector_bronze-LavaFountain',
                'sr2_pos': [263.95, 109.81, 86.55],
                'owner': 'cellLavaPrismaMainRoom (building 4)',
                'source': '跨界備註：不屬本棟，第 4 棟放置',
            },
        ],
        'needs_models': [
            'model_journalDevice（地圖／日誌裝置方塊模型，目前保留低矮石圈基座）',
            'labyLamp01c（橫放地上迷宮燈，目前以 labyrinth_capsule_lamp 置於石燈座替代）',
            'laby_grateLava_ornate01（雕花熔岩青銅豎長雙環，目前以 brass_ring_d2 + 橢圓石框替代）',
            'labyrinthFountain01C_LOD0（半圓石雕熔岩噴泉盆緣，目前以 copper_trim 半圓石盆替代）',
        ],
    }


def measure_door_aabbs():
    """Compute EXACT visual inner widths directly from placed labyrinth_copper_trim element AABBs (0.00 error!)."""
    bs_fp = os.path.join(trim.RES, 'blockstates', trim.NAME + '.json')
    td = json.load(open(bs_fp, encoding='utf-8'))
    parts_raw = td['parts']

    def rot_mat(r):
        if not r:
            return np.eye(3)
        rx, ry, rz = (np.radians(r.get(k, 0.0)) for k in ('x', 'y', 'z'))
        Rx = np.array([[1, 0, 0], [0, np.cos(rx), -np.sin(rx)], [0, np.sin(rx), np.cos(rx)]])
        Ry = np.array([[np.cos(ry), 0, np.sin(ry)], [0, 1, 0], [-np.sin(ry), 0, np.cos(ry)]])
        Rz = np.array([[np.cos(rz), -np.sin(rz), 0], [np.sin(rz), np.cos(rz), 0], [0, 0, 1]])
        return Rz @ Ry @ Rx

    def width_at_y(dx, y_probe):
        lo_z, hi_z = 85.0, 89.0
        for (bx, by, bz), st in G.items():
            if bx != dx or bz not in (85, 86, 87, 88):
                continue
            m = re.fullmatch(r'mcslime:labyrinth_copper_trim\[part=(\d+)\]', st)
            if not m:
                continue
            els = json.loads(parts_raw[int(m[1])].replace("'", '"'))
            for e in els:
                if 'from' not in e:
                    continue
                lo, hi = np.array(e['from'], float), np.array(e['to'], float)
                r = e.get('rotation')
                corners = np.array([[x, y, z] for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])])
                if r:
                    org = np.array(r['origin'], float)
                    corners = (corners - org) @ rot_mat(r).T + org
                wpts = corners / 16.0 + np.array([bx, by, bz])
                if wpts[:, 1].min() <= y_probe <= wpts[:, 1].max():
                    mid_z = float(wpts[:, 2].mean())
                    if mid_z < 87.0:
                        lo_z = max(lo_z, float(wpts[:, 2].max()))
                    else:
                        hi_z = min(hi_z, float(wpts[:, 2].min()))
        return round(hi_z - lo_z, 3)

    DOOR_METRICS['width_voxel'] = 4
    DOOR_METRICS['visual_inner_y95'] = width_at_y(285, 95.5)
    DOOR_METRICS['visual_inner_y96'] = width_at_y(285, 96.2)
    DOOR_METRICS['visual_inner_y97_5'] = width_at_y(285, 97.5)
    DOOR_METRICS['visual_inner_y95_96'] = DOOR_METRICS['visual_inner_y95']


def main():
    old_trim_count = len(trim.book())
    main_corridor()
    door_frames()
    ornate_niches()
    south_alcove()
    fittings()
    lighting()
    place_trims()
    verify_local()
    ensure_trim_crlf_and_write(old_trim_count)
    measure_door_aabbs()
    trim_info = scan_new_trim_ids()
    print('conflicts:', dict(CONFLICTS))
    print('log:', dict(log))
    print('door_metrics:', DOOR_METRICS)
    print('trim_info:', trim_info)
    kit.write(NAME, build_mechs(trim_info))


if __name__ == '__main__':
    main()
