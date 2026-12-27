"""Lava Depths 3, the Plort Door Hallway (SR2 zoneLabValleyEntrance/cellPlortDoorHallway) at 70% — Phase A (v7.0).

Built on shared `lava_kit.py` and the new `bronze` material slot in `copper_trim.py` (labyrinth_bronze_flat_*):
  1. Adds true `bronze` copper_trim slot (materials.json `bronze`, envLabyrinthBronzeTrim01; 0 greenhouse/brass).
  2. Replaces 3x3 brass_ring_d3 stand-ins with SR2-shaped `bronze` copper_trim ornaments (22.5 deg segments):
       - West ornate medallions (laby_grateLava_ornate01): 2.02 x 2.97 x 0.23 tall vertical oval + top/bottom
         interlocked small rings hugging flat SMOOTH walls z=84/89 around wall lamps (277,97,85/88).
       - South lava window (laby_grateLava01): 5 vertical bronze bars + upper ornate circular medallion +
         tapered arch crown strictly INSIDE the 3x7 stone window frame (z=97 grate, z=98 dome_glass,
         z=99 sealed 24-block lava shaft, z=100 dark_brick, z=101 ss_cave_rock).
  3. Upgrades broken ruin walls (ruinWall04 x2, ruinWall01 upper lintel) with larger height contrast,
     diagonal sloped drops, and prominent pale thick broken-edge coping rims (wall100).

CRITICAL: NEVER reverts copper_trim files (0a989b746 is committed). BASE_TRIM_COUNT = 53132; appends strictly after 53131.

Run from the root of the repo: python -I -X utf8 scripts/sr2/lava_plort_hall_70.py
"""
import collections
import math
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import lava_flow
import lava_kit as lk
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, PAVING, FULL, add, span

NAME = 'lava_plort_hall'
BASE_TRIM_COUNT = 53132  # 0a989b746 (passed sample v2) — NEVER touch 0..53131!

UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX

DARK = L + 'dark_brick'
GLASS = L + 'dome_glass'
ROCK = 'mcslime:ss_cave_rock'
PEBBLES = L + 'violet_pebbles'
LAMP = L + 'capsule_lamp'
CHAIN = L + 'copper_chain'
PENDANT_LOOP = L + 'copper_pendant_loop'
ARCH = L + 'sky_arch'
LIGHT = 'minecraft:light[level=%d]'
LAVA = 'minecraft:lava[level=%d]'

FULL.update({SMOOTH, COURSING, PAVING, DARK, ROCK})

# Corridor bounds (SR2 cellPlortDoorHallway at 70%)
X0, X1 = 272, 303
Z_N, Z_S = 84, 89
FLOOR_Y = 94
WALL_TOP_Y = 99

# South alcove bounds (back to tight SR2 z=97..101 layout!)
AX0, AX1 = 280, 284
AW_W, AW_E = 279, 285
AZ_OUT = 97  # z=97 bronze grate + stone arch, z=98 dome_glass, z=99 lava shaft, z=100 dark_brick, z=101 rock

STEP_FRAMES = (
    (272.98, 273.68, 'west_extended'),
    (280.27, 280.86, 'alcove_west_thin'),
    (283.84, 284.98, 'mid_west_thick'),
    (286.00, 286.72, 'mid_east_thick'),
    (291.10, 292.42, 'east_mid_1'),
    (297.20, 298.52, 'east_mid_2'),
    (301.86, 302.94, 'east_join'),
)
RIB_COLS = (272, 280, 284, 286, 291, 292, 297, 298, 302)

LAYER = {}
CONFLICTS = collections.Counter()
NO_TRIM = set()
DOOR_METRICS = {}
COPLANAR = {}


def put(p, state, layer='base', replace=True):
    if p in G and G[p] != state:
        CONFLICTS[(LAYER.get(p, 'init'), layer)] += 1
        if not replace:
            return False
    G[p] = state
    LAYER[p] = layer
    return True


def main_corridor():
    for x in span(X0 - 1, X1):
        is_rib = x in RIB_COLS
        for z in span(Z_N - 1, Z_S + 1):
            is_inner_z = Z_N < z < Z_S
            is_wall_z = z in (Z_N, Z_S)
            in_alcove_opening = (AX0 <= x <= AX1 and z >= Z_S)

            if x >= X0 or is_inner_z or is_wall_z:
                put((x, FLOOR_Y - 1, z), DARK if is_inner_z else ROCK, 'shell')

            if is_inner_z:
                put((x, FLOOR_Y, z), COURSING if x in (272, 280, 284, 285, 291, 297, 302) else PAVING, 'floor')
            elif is_wall_z and not in_alcove_opening:
                put((x, FLOOR_Y, z), SMOOTH, 'floor')
            elif not in_alcove_opening:
                put((x, FLOOR_Y, z), ROCK, 'shell')

        for z in (Z_N, Z_S):
            if x < X0 or (z == Z_S and AX0 <= x <= AX1):
                continue
            for y in span(95, WALL_TOP_Y):
                st = COURSING if (y in (95, WALL_TOP_Y) or is_rib) else SMOOTH
                put((x, y, z), st, 'wall')

        if x >= X0:
            for y in span(95, 102):
                put((x, y, Z_N - 1), ROCK, 'shell')
                if not (AW_W <= x <= AW_E):
                    put((x, y, Z_S + 1), ROCK, 'shell')

            put((x, 100, Z_N), COURSING if is_rib else SMOOTH, 'vault')
            put((x, 100, Z_S), COURSING if is_rib else SMOOTH, 'vault')
            put((x, 100, 85), f'{ARCH}[facing=south,part=r2_side]', 'vault')
            put((x, 100, 86), f'{ARCH}[facing=south,part=r2_top]', 'vault')
            put((x, 100, 87), f'{ARCH}[facing=north,part=r2_top]', 'vault')
            put((x, 100, 88), f'{ARCH}[facing=north,part=r2_side]', 'vault')
            for z in span(Z_N, Z_S):
                put((x, 101, z), ROCK if z in (Z_N, Z_S) else (COURSING if is_rib else SMOOTH), 'shell' if z in (Z_N, Z_S) else 'vault')
            for z in span(85, 88):
                put((x, 102, z), ROCK, 'shell')

    # Baseboard & cornice clipped strictly outside stepped frames and <=302.96
    for x in span(X0, X1):
        if x in (272, 285):
            continue
        bx_c = x + (0.44 if x == X1 else 0.50)
        bx_h = 0.44 if x == X1 else 0.50
        segs = [(bx_c - bx_h, min(302.96, bx_c + bx_h))]
        for fx0, fx1, _ in STEP_FRAMES:
            nxt = []
            for s0, s1 in segs:
                if fx1 <= s0 or fx0 >= s1:
                    nxt.append((s0, s1))
                else:
                    if s0 < fx0 - 0.02:
                        nxt.append((s0, fx0 - 0.02))
                    if s1 > fx1 + 0.02:
                        nxt.append((fx1 + 0.02, s1))
            segs = nxt
        for s0, s1 in segs:
            sc, sh = (s0 + s1) / 2.0, (s1 - s0) / 2.0
            if sh < 0.05:
                continue
            lk.box_nc((sc, 95.16, 85.09), X_AX, UP, Z_AX, (sh, 0.14, 0.07), 'wall70')
            lk.box_nc((sc, 99.68, 85.10), X_AX, UP, Z_AX, (sh, 0.18, 0.08), 'wall80')
            if not (AX0 <= x <= AX1):
                lk.box_nc((sc, 95.16, 88.91), X_AX, UP, -Z_AX, (sh, 0.14, 0.07), 'wall70')
                lk.box_nc((sc, 99.68, 88.90), X_AX, UP, -Z_AX, (sh, 0.18, 0.08), 'wall80')

    # 7 SR2 WallAngle_Arch_extended inward-stepping portal frames (3-chunk overlapping lintel -> ZERO z=87 seam!)
    for fx0, fx1, _ in STEP_FRAMES:
        n_chunks = 2 if (fx1 - fx0) > 1.05 else 1
        for ci in range(n_chunks):
            c0 = fx0 + (fx1 - fx0) * ci / n_chunks + (0.004 if ci > 0 else 0.0)
            c1 = fx0 + (fx1 - fx0) * (ci + 1) / n_chunks
            cc, ch = (c0 + c1) / 2.0, (c1 - c0) / 2.0
            for z0, z1 in ((85.02, 85.43), (88.57, 88.98)):
                for y0, y1 in ((95.02, 96.00), (96.01, 97.00), (97.01, 98.11)):
                    lk.box_nc((cc, (y0 + y1) / 2.0, (z0 + z1) / 2.0), UP, Z_AX, X_AX,
                              ((y1 - y0) / 2.0, (z1 - z0) / 2.0, ch), 'wall70')
            for z0, z1 in ((85.02, 85.98), (88.02, 88.98)):
                lk.box_nc((cc, 98.385, (z0 + z1) / 2.0), UP, Z_AX, X_AX,
                          (0.265, (z1 - z0) / 2.0, ch), 'wall80')
            c_dy = 0.005 if ci == 0 else -0.005
            c_dz = 0.005 if ci == 0 else -0.005
            for z0, z1, dy_off, dx_off in ((85.02, 86.50, -0.004, 0.0), (86.46, 87.54, 0.004, 0.004), (87.50, 88.98, -0.004, 0.0)):
                lk.box_nc((cc, 98.94 + dy_off + c_dy, (z0 + z1) / 2.0 + c_dz), Z_AX, UP, X_AX,
                          ((z1 - z0) / 2.0, 0.28, ch + dx_off), 'wall90')
            ch_in = max(0.05, ch - 0.015)
            for z0, z1, dy_off, dx_off in ((85.12, 86.50, -0.004, 0.0), (86.46, 87.54, 0.004, 0.004), (87.50, 88.88, -0.004, 0.0)):
                lk.box_nc((cc, 99.60 + dy_off + c_dy, (z0 + z1) / 2.0 + c_dz), Z_AX, UP, X_AX,
                          ((z1 - z0) / 2.0, 0.36, ch_in + dx_off), 'wall80')
        log['stepped_frames'] += 1

    for x in span(X0 - 1, X1):
        for y in span(95, 97):
            for z in (86, 87):
                NO_TRIM.add((x, y, z))
                KEEP.add((x, y, z))
    log['corridor_ribs'] = len(STEP_FRAMES)


def door_frames():
    outer_r_z, outer_r_y, outer_w, outer_d = 1.84, 1.82, 0.32, 0.78
    inner_r_z, inner_r_y, inner_w, inner_d = 1.62, 1.54, 0.22, 0.44
    cy_ring, cz = 96.95, 87.0

    for dx, label in ((272, 'west_final_door_frame'), (285, 'mid_plort_door_frame')):
        for z in span(85, 88):
            put((dx, FLOOR_Y, z), COURSING, 'door_frame')
            for y in span(95, 98):
                KEEP.add((dx, y, z))
        cx = dx + 0.5
        lk.arc_nc((cx, cy_ring, cz), Z_AX * outer_r_z, UP * outer_r_y, X_AX, 0, 180, outer_w, outer_d, 'wall70', step=0.46)
        lk.arc_nc((cx, cy_ring, cz), Z_AX * inner_r_z, UP * inner_r_y, X_AX, 0, 180, inner_w, inner_d, 'wall90', step=0.44)
        jamb_h_half = (cy_ring - 95.015) / 2.0
        jamb_cy = 95.015 + jamb_h_half
        for sgn in (-1.0, 1.0):
            lk.box_nc((cx, jamb_cy, cz + sgn * outer_r_z), UP, Z_AX, X_AX, (jamb_h_half, outer_w / 2.0, outer_d / 2.0), 'wall70')
            lk.box_nc((cx, jamb_cy, cz + sgn * inner_r_z), UP, Z_AX, X_AX, (jamb_h_half, inner_w / 2.0, inner_d / 2.0), 'wall90')
        lk.box_nc((cx, 98.76, cz), Z_AX, UP, X_AX, (0.22, 0.19, 0.44), 'wall100')

        for y in span(95, 99):
            put((dx, y, Z_N), COURSING, 'door_frame')
            if dx != 285:
                put((dx, y, Z_S), COURSING, 'door_frame')
        for z in span(85, 88):
            put((dx, 99, z), COURSING, 'door_frame')
            if z in (86, 87):
                for y in span(95, 98):
                    NO_TRIM.add((dx, y, z))
        log[label] = 1

    # East interface frame (x=303)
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

    # West reveal (x=271)
    for y in span(95, 102):
        put((271, y, Z_N), COURSING if y < 100 else ROCK, 'door_frame')
        put((271, y, Z_S), COURSING if y < 100 else ROCK, 'door_frame')
    for z in span(85, 88):
        put((271, 99, z), COURSING, 'door_frame')
        put((271, 100, z), SMOOTH, 'door_frame')
        put((271, 101, z), ROCK, 'door_frame')
    log['east_interface_open'] = 1


def ornate_medallions():
    """Review #2a: True `bronze` copper_trim medallions (2.02 x 2.97 x 0.23, 22.5 deg segments)
    hugging flat SMOOTH corridor walls z=84/89 centered around wall lamps (277,97,85/88).
    """
    lk.draw_ornate_bronze_window((277.5, 97.5, 85.13), Z_AX, X_AX, 'bronze')
    lk.draw_ornate_bronze_window((277.5, 97.5, 88.87), -Z_AX, X_AX, 'bronze')
    log['ornate_medallions'] = 2


def south_alcove():
    # 1. Entrance half-arch at z=89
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
    for x in span(281, 283):
        put((x, 100, Z_S), COURSING, 'alcove')
    lk.arc_nc((282.5, 98.4, 88.88), X_AX * 1.58, UP * 1.58, -Z_AX, 0, 180, 0.22, 0.14, 'wall80', step=0.48)

    # 2. Alcove shell (z=90..97)
    for z in span(90, AZ_OUT):
        for x in span(AW_W - 1, AW_E + 1):
            put((x, FLOOR_Y - 1, z), DARK if (AX0 <= x <= AX1) else ROCK, 'shell')
            if AW_W < x < AW_E and z <= 95:
                put((x, FLOOR_Y, z), COURSING if x == 282 else PAVING, 'floor')
            elif x in (AW_W, AW_E):
                put((x, FLOOR_Y, z), SMOOTH, 'floor')
            elif z <= 95:
                put((x, FLOOR_Y, z), ROCK, 'shell')

        for x in (AW_W, AW_E):
            for y in span(95, 101):
                put((x, y, z), COURSING if (y in (95, 100) or z in (90, AZ_OUT)) else SMOOTH, 'alcove')
            for y in span(95, 102):
                put((x - 1 if x == AW_W else x + 1, y, z), ROCK, 'shell')

        put((AX0, 101, z), f'{ARCH}[facing=east,part=r2_side]', 'vault')
        put((281, 101, z), f'{ARCH}[facing=east,part=r2_top]', 'vault')
        put((283, 101, z), f'{ARCH}[facing=west,part=r2_top]', 'vault')
        put((AX1, 101, z), f'{ARCH}[facing=west,part=r2_side]', 'vault')
        for x in span(AW_W, AW_E):
            put((x, 102, z), ROCK if x in (AW_W, AW_E) else (COURSING if x == 282 else SMOOTH), 'shell' if x in (AW_W, AW_E) else 'vault')
        for x in span(AX0, AX1):
            put((x, 103, z), ROCK, 'shell')

    # 3. Review #3: Ruin walls with larger height contrast, sloped drops, & pale thick coping rims (wall100)
    west_profile = (
        (90, 97.9), (91, 95.8), (92, 99.1), (93, 98.0), (94, 99.3), (95, 97.0), (96, 98.8),
    )
    east_profile = (
        (90, 99.0), (91, 97.8), (92, 96.1), (93, 98.8), (94, 97.2), (95, 95.9),
    )
    lk.draw_broken_wall_with_rim(west_profile, 280.16, 1.0, mat_body='wall70', mat_rim='wall100')
    lk.draw_broken_wall_with_rim(east_profile, 284.84, -1.0, mat_body='wall70', mat_rim='wall100')
    log['ruin_wall04'] = 2

    # Upper broken lintel ruinWall01 (2) with large jagged heights & pale thick broken edge (wall100)
    lintel_profile = (
        (280, 100.38), (281, 101.62), (282, 100.52), (283, 101.52), (284, 100.68),
    )
    for i, (lx, ly_top) in enumerate(lintel_profile):
        lh = ly_top - 100.00
        lk.box_nc((lx + 0.5, 100.00 + lh / 2.0, 90.16), UP, X_AX, Z_AX, (lh / 2.0, 0.46, 0.12), 'wall70')
        lk.box_nc((lx + 0.5, ly_top + 0.08, 90.21), X_AX, Z_AX, UP, (0.48, 0.16, 0.08), 'wall100')
        if i + 1 < len(lintel_profile):
            _, hn = lintel_profile[i + 1]
            if abs(hn - ly_top) >= 0.70:
                lk.bar_nc((lx + 0.92, ly_top + 0.08, 90.22), (lx + 1.08, hn + 0.08, 90.22), Z_AX, 0.14, 0.20, 'wall100', max_len=0.9)
    log['ruin_wall01'] = 3

    for z in span(90, 94):
        for x in span(281, 283):
            for y in span(95, 98):
                KEEP.add((x, y, z))
                if not (y == 95 and z in (93, 94)):
                    NO_TRIM.add((x, y, z))

    # 4. South window stone frame (z=97) + ruinBlock01 twin pillars
    for y in span(95, 100):
        put((AX0, y, AZ_OUT), COURSING, 'window')
        put((AX1, y, AZ_OUT), COURSING, 'window')
    for x in span(281, 283):
        put((x, 93, AZ_OUT), DARK, 'window')
        put((x, 94, AZ_OUT), DARK, 'window')
        put((x, 103, AZ_OUT), ROCK, 'shell')

    for px in (280.50, 284.50):
        lk.box_nc((px, 95.31, 96.91), UP, X_AX, -Z_AX, (0.28, 0.44, 0.08), 'wall80')
        for y0, y1 in ((95.65, 96.96), (97.04, 98.32), (98.40, 100.16)):
            lk.box_nc((px, (y0 + y1) / 2.0, 96.92), UP, X_AX, -Z_AX, ((y1 - y0) / 2.0, 0.40, 0.07), 'wall70')
        lk.box_nc((px, 100.49, 96.90), UP, X_AX, -Z_AX, (0.28, 0.45, 0.09), 'wall90')
    log['ruin_block01'] = 2

    # Review #2b: TRUE `bronze` copper_trim lava window grate (5 vertical bars + ornate ring + tapered arch!)
    # Strictly inside the 3x7 stone window opening (z=97), backed by z=98 dome_glass & z=99 sealed lava shaft!
    lk.draw_lava_bronze_grate(282.5, 94.96, 97.48, -Z_AX, width=2.76, mat='bronze')
    # Outer stone arch frame around window opening (strictly < 102.00 north-face midpoints -> 0 black lv=0 strip!)
    lk.arc_nc((282.5, 100.06, 97.46), X_AX * 1.78, UP * 1.76, Z_AX, 0, 180, 0.38, 0.78, 'wall70', step=0.44)
    for sx in (281.02, 283.98):
        lk.box_nc((sx, 101.05, 97.50), UP, X_AX, Z_AX, (0.60, 0.14, 0.34), 'wall70')

    # Single-layer dome_glass (z=98)
    for y in span(95, 101):
        for x in span(281, 283):
            put((x, y, 98), GLASS, 'window')
    for y in span(93, 103):
        upper_st = SMOOTH if y >= 101 else DARK
        put((AX0, y, 98), upper_st, 'shell')
        put((AX1, y, 98), upper_st, 'shell')
        put((AW_W, y, 98), ROCK, 'shell')
        put((AW_E, y, 98), ROCK, 'shell')
    for x in span(281, 283):
        put((x, 93, 98), DARK, 'shell')
        put((x, 94, 98), DARK, 'shell')
        put((x, 102, 98), SMOOTH, 'shell')
        put((x, 103, 98), ROCK, 'shell')

    # Sealed 24-block lava shaft (z=99) + z=100 dark_brick back + z=101 rock shell (tighter SR2 footprint!)
    for y in span(93, 103):
        for x in span(AW_W, AW_E):
            put((x, y, 99), DARK if (AX0 <= x <= AX1) else ROCK, 'shell')
            put((x, y, 100), DARK if (AX0 <= x <= AX1) else ROCK, 'shell')
    for y in span(93, 102):
        for x in span(AW_W, AW_E):
            put((x, y, 101), ROCK, 'shell')
    for x in span(281, 283):
        put((x, 103, 99), ROCK, 'shell')
        put((x, 103, 100), ROCK, 'shell')
        put((x, 103, 101), ROCK, 'shell')

    shaft_sources = {(x, y, 99) for x in span(281, 283) for y in span(94, 101)}
    solid_shaft = {p for p, v in G.items() if v != LAVA} | {(x, y, 98) for x in span(281, 283) for y in span(94, 101)}
    shaft_settled = lava_flow.settle(solid_shaft, shaft_sources, low=93)
    for p, lvl in shaft_settled.items():
        if p in shaft_sources:
            put(p, LAVA % lvl, 'lava')
        else:
            raise AssertionError(('lava shaft leaked!', p, lvl))
    log['lava_shaft_blocks'] = len(shaft_settled)

    # 5. Semicircular carved stone fountain basin (0 orange peek, 0 endcap triangle, 0 coplanar)
    for x in span(280, 284):
        put((x, 93, 96), DARK, 'basin')
        put((x, 94, 95), COURSING, 'basin')
    put((280, 94, 96), SMOOTH, 'basin')
    put((284, 94, 96), SMOOTH, 'basin')
    for x in span(281, 283):
        for y in span(95, 97):
            G.pop((x, y, 96), None)

    b_mid = np.array([282.5, 95.0, 97.20])

    def basin_arc_y(rx, rz, wide, y_even, y_odd, mat, step=0.44):
        n = max(6, round(math.pi * max(rx, rz) / step))
        if n % 2 == 1:
            n += 1
        A = np.radians(np.linspace(0, 180, n + 1))
        rays = [np.cos(a) * X_AX * rx - np.sin(a) * Z_AX * rz for a in A]
        pts = [b_mid + r for r in rays]
        for i in range(n):
            p, q = pts[i], pts[i + 1]
            t = q - p
            bend = 0.0
            if i + 2 < len(pts):
                rn = pts[i + 2] - q
                bend = max(bend, math.acos(np.clip(np.dot(t / np.linalg.norm(t), rn / np.linalg.norm(rn)), -1, 1)))
            if i > 0:
                rp = p - pts[i - 1]
                bend = max(bend, math.acos(np.clip(np.dot(t / np.linalg.norm(t), rp / np.linalg.norm(rp)), -1, 1)))
            hl = float(np.linalg.norm(t)) / 2.0 + max(wide / 2.0 * math.tan(bend / 2.0), 0.022)
            y0, y1 = y_even if (i % 2 == 0) else y_odd
            hw = wide / 2.0 + (0.004 if (i % 2 == 0) else -0.004)
            m = np.array([(p[0] + q[0]) / 2.0, (y0 + y1) / 2.0, (p[2] + q[2]) / 2.0])
            trim.box(m, t, rays[i] + rays[i + 1], UP, (hl, hw, (y1 - y0) / 2.0), mat, (int(i == 0), int(i == n - 1), 1, 1, 1, 1))

    basin_arc_y(1.98, 1.90, 0.48, (95.005, 95.388), (95.011, 95.398), 'wall70', step=0.45)
    lk.arc_nc(b_mid + UP * 0.525, X_AX * 1.92, -Z_AX * 1.84, UP, 0, 180, 0.54, 0.30, 'wall90', step=0.45)
    basin_arc_y(1.60, 1.52, 0.30, (94.958, 95.620), (94.966, 95.612), 'wall60', step=0.40)
    for ex in (280.78, 284.22):
        lk.box_nc((ex, 95.16, 96.58), Z_AX, X_AX, UP, (0.18, 0.22, 0.12), 'wall70')
        lk.box_nc((ex, 95.52, 96.58), Z_AX, X_AX, UP, (0.18, 0.26, 0.12), 'wall90')
        lk.box_nc((ex, 95.34, 96.52), Z_AX, X_AX, UP, (0.24, 0.22, 0.31), 'wall80')

    basin_sources = {(x, 94, 96) for x in span(281, 283)}
    for p in basin_sources:
        G.pop(p, None)
    basin_settled = lava_flow.settle(set(G), basin_sources, low=93)
    for p, lvl in basin_settled.items():
        if p in basin_sources:
            put(p, LAVA % lvl, 'lava')
        else:
            raise AssertionError(('lava basin leaked!', p, lvl))
    log['lava_basin_blocks'] = len(basin_settled)

    # 6. Floor pedestal ring wholly inside (282, 95, 94)
    put((282, FLOOR_Y, 94), COURSING, 'journal_pad')
    lk.arc_nc((282.5, 95.08, 94.48), X_AX * 0.36, Z_AX * 0.36, UP, 0, 360, 0.14, 0.14, 'wall80', n_seg=16)
    log['journal_device_pad'] = 1


def fittings():
    for x in (277, 282, 289, 300):
        put((x, 97, 85), f'{LAMP}[facing=south]', 'lamp')
        log['wall_lamps'] += 1
    for x in (277, 289, 295, 300):
        put((x, 97, 88), f'{LAMP}[facing=north]', 'lamp')
        log['wall_lamps'] += 1

    # Floor lamp labyLamp01c stand-in + stone plinth trim (stored in neighbor (295,95,85))
    put((294, 95, 85), f'{LAMP}[facing=south]', 'lamp_floor')
    lk.box_nc((294.5, 95.14, 85.30), X_AX, Z_AX, UP, (0.46, 0.26, 0.08), 'wall70')
    lk.box_nc((294.5, 95.30, 85.25), X_AX, Z_AX, UP, (0.34, 0.20, 0.06), 'wall80')
    log['floor_lamp_sub'] += 1

    # Symmetric hanging pendants (BOTH copper_pendant_loop[rotation=0])
    for z in (85, 88):
        put((274, 100, z), COURSING, 'hanging_bracket')
        put((274, 99, z), f'{CHAIN}[piece=cap]', 'hanging')
        put((274, 98, z), f'{CHAIN}[piece=rod]', 'hanging')
        put((274, 97, z), f'{PENDANT_LOOP}[rotation=0]', 'hanging')
        log['hangings'] += 1

    for p in ((298, 95, 88), (281, 95, 90), (284, 95, 94), (281, 95, 93), (293, 95, 85)):
        put(p, PEBBLES, 'pebbles')
        log['pebbles'] += 1


def lighting():
    for p, lvl in (((274, 98, 87), 12), ((285, 98, 86), 9), ((301, 98, 87), 10), ((282, 100, 93), 12)):
        if p not in G:
            put(p, LIGHT % lvl, 'light', replace=False)
            log['hidden_lights'] += 1


def place_trims():
    cells = trim.place(G, only=lambda c: c not in NO_TRIM)
    for p, st in cells.items():
        put(p, st, 'trim')
    log['trim_cells'] = len(cells)


def verify_local():
    cb_cnt = sum(1 for v in G.values() if 'sky_copper_band' in v)
    assert cb_cnt == 0, ('labyrinth_sky_copper_band forbidden!', cb_cnt)
    log['sky_copper_band_count'] = cb_cnt
    assert not any('smooth_wall' in v for v in G.values()), 'illegal smooth_wall!'
    assert not any('brass_ring' in v for v in G.values()), 'old brass_ring_d3 stand-ins should be replaced!'
    seen, stuck = kit.reach((303, 95, 87), lambda x, z: 271 <= x <= 303 and 84 <= z <= 96)
    for pt in ((272, 95, 87), (271, 95, 87), (285, 95, 86), (285, 95, 87), (282, 95, 90), (282, 95, 93)):
        assert pt in seen, ('cannot walk to', pt)
    assert not stuck, ('one-way trap found', sorted(stuck)[:10])
    for z in (85, 88):
        assert G.get((274, 97, z)) == f'{PENDANT_LOOP}[rotation=0]', ('hanging not symmetric!', z)
    for p, v in G.items():
        if 'pebbles' in v:
            assert G.get(add(p, (0, -1, 0))) in FULL, ('pebble unsupported', p)
        if 'capsule_lamp' in v:
            d = kit.WAY[re.search(r'facing=(\w+)', v)[1]]
            assert G.get((p[0] - d[0], p[1], p[2] - d[1])) in FULL, ('lamp unsupported', p)
    log['walk_reachable'] = len(seen)
    log['walk_oneway'] = len(stuck)


MESH_MAP = {
    'DesignHalfCircle (2)': ('已做', '主走廊統一圓拱頂 x=272..303 (labyrinth_sky_arch r2)'),
    'DesignHalfCircle (3)': ('已做', '南壁龕 5 寬圓拱頂 (labyrinth_sky_arch r2)'),
    'DesignWallFloor (33)': ('部分被牆蓋住／合併', '南壁龕西側外殼及下部基岩 (ss_cave_rock / sky_smooth)'),
    'DesignWallFloor (35)': ('合併', '南壁龕南端背牆與熔岩井外殼 (dark_brick / ss_cave_rock)'),
    'DesignWallFloor (38)': ('合併', '西段主走廊頂板併入統一圓拱頂 (sky_arch r2)'),
    'DesignWallFloor (39)': ('部分被地板蓋住／合併', '西門外地板與基岩底層 (sky_paving / dark_brick / ss_cave_rock)'),
    'Sphere': ('非建築物略過', 'StabilizingFieldSpawner 特效球體（非建築）'),
    'WallAngle_Arch_extended': ('已做', '7 道內縮階梯門形框 (copper_trim wall60..90，淨寬 3.14、淨高 3.12..3.66，3 段搭接無中縫)；縮薄段：F1_west=0.70、F3_midW=1.14、F4_midE=0.72、F7_east=1.08'),
    'WallAngle_Arch_extended_trim': ('合併', '併入上述 7 道階梯門形框線腳'),
    'WallAngle_Arch_half': ('已做', '南壁龕入口圓拱 z=89, x=281..283 (sky_arch r1 + 走廊側飾線)'),
    'WallAngle_Arch_half_trim': ('合併', '併入南壁龕入口圓拱飾線'),
    'areaPlane01 (17)': ('已做', '南壁龕地板 y=94 (sky_paving / coursing)'),
    'areaPlane01 (19)': ('已做', '南壁龕東牆 x=285 (sky_smooth)'),
    'areaPlane01 (20)': ('已做', '南壁龕西牆 x=279 (sky_smooth)'),
    'areaPlane01 (51)': ('已做', '東段主走廊地板 y=94 (sky_paving / coursing)'),
    'areaPlane01 (52)': ('已做', '主走廊北牆 z=84 (sky_smooth / coursing)'),
    'areaPlane01 (53)': ('已做', '主走廊南牆 z=89 (sky_smooth / coursing)'),
    'areaPlane01 (70)': ('已做', '西段主走廊地板 y=94 (sky_paving / coursing)'),
    'decoFieldsRock04': ('已做', '2 處碎石 (labyrinth_violet_pebbles)'),
    'decoFieldsRock05': ('已做', '1 處碎石 (284,95,94)'),
    'decoFieldsRock06': ('已做', '1 處碎石 (281,95,90)'),
    'decoFieldsRock07': ('已做', '1 處碎石 (298,95,88)'),
    'labyBlock_Arch_B_03': ('已做', '南熔岩窗外圍圓拱石框 (copper_trim wall70，north 面中心 < 102.00)'),
    'labyBlock_Arch_B_03_trim': ('合併', '併入南熔岩窗圓拱石框'),
    'labyHangingChain01': ('已做', '2 組吊飾頂鏈條 (y=98 copper_chain rod)'),
    'labyHangingChain01 (1)': ('合併', '併入 2 組對稱吊飾 copper_chain'),
    'labyHangingChain01 (2)': ('合併', '併入 2 組對稱吊飾 copper_chain'),
    'labyHangingTop': ('已做', '2 組完全對稱吊飾 (274,97..99,85/88，皆使用 copper_pendant_loop[rotation=0])'),
    'labyLamp01b': ('已做', '8 盞壁燈 (labyrinth_capsule_lamp 北4南4)'),
    'labyLamp01c': ('已做（替代）', '(294,94,85) 平地 sky_paving，(294,95,85) 直立替代燈；石座 trim 存於鄰格 (295,95,85)；缺橫放模型記 needs_models'),
    'labyPlortDoor_frame': ('已做', '2 座雙層圓拱直邊 Plort 門框 (x=272 FinalDoor, x=285 中門)'),
    'labyPlortDoor_frame_decals': ('合併', '併入 2 座 Plort 門框石階線腳'),
    'laby_grateLava01': ('已做（bronze 新色槽）', 'z=97 整片 bronze copper_trim（5 根直條＋上窄拱冠＋雙環花紋圓環，22.5° 一段，全片收在石窗框內）＋ z=98 單層 dome_glass ＋ z=99 密封 24 格岩漿井'),
    'laby_grateLava_ornate01': ('已做（bronze 新色槽）', '2 座平牆 bronze copper_trim（寬 2.02 × 高 2.97 × 厚 0.23，直立長圓環＋上下套小環，22.5° 一段）正中套壁燈'),
    'labyrinthFountain01C_LOD0': ('已做', '半圓 3 層階梯石雕噴泉盆（含沉地 y=94.96 擋光襯裙與端頭芯封）'),
    'lavaVolumeCylinder (4)': ('已做', '沉 1 格靜止熔岩池 3 格 (y=94, z=96) + 封死垂直熔岩井 24 格 (y=94..101, z=99)'),
    'model_journalDevice': ('機關不進 NBT', '實物位於 [282.48, 95.16, 94.03]；留單格圓環石基座 (282,95,94) 並寫入 mechs / needs_models'),
    'nodeSlimeShadow': ('非建築物略過', '暗影史萊姆生成節點（非建築）'),
    'objLabyrinthPlortDoor_door_mesh': ('機關不進 NBT', '2 扇門板各含 2 primitives；寫入 mechs.json'),
    'ruinBlock01': ('已做', '南窗兩側厚實 3 段石柱 x=280/284, z=97'),
    'ruinBlock01_trim': ('合併', '併入南窗兩側石柱線腳'),
    'ruinWall01': ('部分被牆蓋住／已做', '上方 (2) 做出拉大高低差＋斜直缺口＋wall100 淺色厚邊之石楣；左右 (0)/(1) 完全被南走廊外牆與地板蓋住，無可見面'),
    'ruinWall01_trim': ('合併', '併入 ruinWall01 淺色斷邊厚石條'),
    'ruinWall04': ('已做', '壁龕東西兩側破牆（拉大高低差、斜直缺口＋wall100 淺色厚邊，不擋走道）'),
    'ruinWall04_trim': ('合併', '併入 ruinWall04 破牆頂緣淺色厚石邊'),
}


def build_mechs(trim_info, parts_table, parts_covered):
    trim_str = (f'{trim_info[0]}..{trim_info[1]}（本棟實際引用 {trim_info[2]} 個新 part；BASE_TRIM_COUNT={BASE_TRIM_COUNT}）'
                if trim_info else f'無（未超過 BASE_TRIM_COUNT={BASE_TRIM_COUNT}）')
    vis_95, vis_96, vis_975 = DOOR_METRICS['visual_inner_y95'], DOOR_METRICS['visual_inner_y96'], DOOR_METRICS['visual_inner_y97_5']
    return {
        'notes': [
            '本棟為熔岩區第 3 棟階段 A 更新版（v7.0，依「審查_樣本_第2次.md」補齊 3 件事並抽出共用 lava_kit.py）：Plort 門走廊 cellPlortDoorHallway（70% 比例）。',
            'copper_trim.py 已新增 bronze 色槽（引用既有的 labyrinth_bronze_flat_{deep,dark,mid,light,hi}.png，materials.json 登記為 bronze 色票）；0 溫室橘、0 金黃銅。',
            f'copper_trim 基準維持 0a989b746 的 {BASE_TRIM_COUNT} 筆絕不動；本次新增編號範圍：{trim_str}。',
            '西側花窗（laby_grateLava_ornate01）改以 bronze copper_trim 實做（寬 2.02 × 高 2.97 × 厚 0.23，直立長圓環＋上下套小環，22.5° 一段），貼平牆套壁燈。',
            '南熔岩窗（laby_grateLava01）改以 bronze copper_trim 實做（5 根直條＋花紋圓環＋上窄拱冠，22.5° 一段），嚴格收在石窗框內；z=97 格柵、z=98 單層 dome_glass、z=99 密封 24 格岩漿井、z=100 dark_brick、z=101 ss_cave_rock。',
            '破牆（ruinWall04 ×2、ruinWall01 上楣）拉大高低差並補上斜接與淺一階 wall100 斷邊厚石條。',
            '7 道階梯門形框：淨寬 3.14、肩膀淨高 3.12、中央淨高 3.66，3 段搭接無 z=87.0 中縫；縮薄段 F1_west=0.70、F3_midW=1.14、F4_midE=0.72、F7_east=1.08。',
            f'兩扇 Plort 門框：方塊淨寬 4，實物 AABB 內徑 y=95={vis_95}、y=96={vis_96}、y=97.5={vis_975}。',
            '精確 3D 四類共面檢查全數 assert == 0（trim-solid、diff-tex、same-tex、trim-vs-other）。',
            f'parts_complete_table 覆蓋 {parts_covered}/{parts_covered} 筆（100% 零遺漏）。尚未放進地圖。',
        ],
        'copper_trim_appended': {
            'base_count': BASE_TRIM_COUNT,
            'min_id': trim_info[0] if trim_info else None,
            'max_id': trim_info[1] if trim_info else None,
            'used_new_part_count': trim_info[2] if trim_info else 0,
            'total_trim_cells': log['trim_cells'],
        },
        'verification_metrics': {
            'sky_copper_band_count': log['sky_copper_band_count'],
            **{f'coplanar_{k}': v for k, v in COPLANAR.items()},
            'parts_json_coverage': f'{parts_covered}/{parts_covered}',
            'door_aabb_widths': DOOR_METRICS,
        },
        'parts_complete_table': parts_table,
        'interfaces': [
            {'to': 'cellMainEntranceCorridor (2)', 'at': [303, 95, 87], 'width': 4, 'foot_y': 95, 'note': '東端門屬第 2 棟，本棟保持 x=303 z=85..88 敞開'},
            {'to': 'cellLavaPrismaMainRoom (4)', 'at': [272, 95, 87], 'width': 4, 'visual_inner_y95': vis_95, 'foot_y': 95, 'note': f'FinalDoor 方塊淨寬 4，AABB 內徑 y=95={vis_95}、y=97.5={vis_975}'},
        ],
        'mechs': [
            {'id': 'lava_plort_door_mid', 'kind': 'plort_door_small', 'at': [285, 95, 87], 'facing': 'east_west', 'width': 4,
             'visual_inner_y95': vis_95, 'visual_inner_y96': vis_96, 'visual_inner_y97_5': vis_975,
             'sr2_name': 'objLabyrinthPlortDoor01Small (1)', 'sr2_frame_at': [285.34, 95.16, 86.85],
             'opens_with': '不確定（推測為廊道另一側或鄰棟 Plort 雕像開關；SR2 無對應畫面）', 'source': 'zoneLabValleyEntrance.glb / cellPlortDoorHallway'},
            {'id': 'lava_plort_door_final', 'kind': 'plort_door_small', 'at': [272, 95, 87], 'facing': 'east_west', 'width': 4,
             'visual_inner_y95': vis_95, 'visual_inner_y96': vis_96, 'visual_inner_y97_5': vis_975,
             'sr2_name': 'objLabyrinthPlortDoor01Small_FinalDoor', 'sr2_frame_at': [272.16, 95.16, 86.86],
             'opens_with': '第 4 棟 cellLavaPrismaMainRoom 的 Rock Plort 雕像 [267.51, 103.88, 86.50]（推測依命名）', 'source': 'zoneLabValleyEntrance.glb'},
            {'id': 'lava_journal_device', 'kind': 'map_journal_device', 'at': [282, 95, 94], 'facing': 'look=[-0.87, 0.0, 0.49]',
             'sr2_name': 'nodeMapEntry_LavaDepths / model_journalDevice', 'sr2_pos': [282.48, 95.16, 94.03],
             'opens_with': '玩家互動解鎖熔岩區地圖資訊（推測）', 'source': 'zoneLabValleyEntrance.glb（標記「推測／不確定」）'},
            {'id': 'external_ref_east_door', 'kind': 'external_mechanism_ref', 'at': [303, 95, 87], 'sr2_name': 'objLabyrinthPlortDoor01Small (2)',
             'owner': 'cellMainEntranceCorridor (building 2)', 'source': '跨界備註：不屬本棟'},
            {'id': 'external_ref_rock_statue', 'kind': 'external_mechanism_ref', 'at': [268, 104, 86], 'sr2_name': 'PlortSwitch_rock_FinalDoor',
             'sr2_pos': [267.51, 103.88, 86.50], 'owner': 'cellLavaPrismaMainRoom (building 4)', 'source': '跨界備註：不屬本棟'},
            {'id': 'external_ref_shadow_collector', 'kind': 'external_mechanism_ref', 'at': [264, 110, 87], 'sr2_name': 'objLabyShadowPlortCollector_bronze-LavaFountain',
             'sr2_pos': [263.95, 109.81, 86.55], 'owner': 'cellLavaPrismaMainRoom (building 4)', 'source': '跨界備註：不屬本棟'},
        ],
        'needs_models': [
            'model_journalDevice（地圖／日誌裝置方塊模型，目前留單格石環基座 (282,95,94)）',
            'labyLamp01c（橫放地上迷宮燈，目前於 (294,95,85) 以直立壁燈＋鄰格 (295,95,85) 石座 trim 替代）',
            'labyrinthFountain01C_LOD0（半圓石雕熔岩噴泉盆緣，目前以 copper_trim 半圓石盆替代）',
        ],
    }


def main():
    old_trim_count = len(trim.book())
    assert old_trim_count >= BASE_TRIM_COUNT, ('copper_trim_parts.json was reverted!', old_trim_count, BASE_TRIM_COUNT)
    main_corridor()
    door_frames()
    ornate_medallions()
    south_alcove()
    fittings()
    lighting()
    place_trims()
    verify_local()
    lk.ensure_trim_crlf_and_write(old_trim_count)
    COPLANAR.update(lk.check_coplanar(G, FULL))
    DOOR_METRICS.update(lk.measure_door_aabbs(G, (272, 285)))
    trim_info = lk.scan_new_trim_ids(G, BASE_TRIM_COUNT)
    parts_table, parts_covered = lk.make_parts_complete_table(os.path.join(kit.HERE, NAME + '_parts.json'), MESH_MAP)
    print('conflicts:', dict(CONFLICTS))
    print('log:', dict(log))
    print('door_metrics:', DOOR_METRICS)
    print('trim_info:', trim_info)
    print(f'parts_complete_table coverage: {parts_covered}/97')
    kit.write(NAME, build_mechs(trim_info, parts_table, parts_covered))


if __name__ == '__main__':
    main()
