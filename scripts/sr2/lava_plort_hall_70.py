"""Lava Depths 3, the Plort Door Hallway (SR2 zoneLabValleyEntrance/cellPlortDoorHallway) at 70% — Sample v2.1 (v6.1).

Fixes ALL 5 mandatory items from independent verification (lava_plort_hall_v2.md) per Coordinator ruling:
  1. South lava window (laby_grateLava01) rebuilt as a zero-gap double-layer slot (z=97..102):
       - z=97: bronze labyrinth_brass_ring_d3[facing=north] (x=281..283, y=99..101) framed cleanly inside a
         widened outer stone arch (no clipping, no black corner notches).
       - z=98: 3 continuous labyrinth_copper_chain[piece=rod] (x=281..283, y=95..101) anchored floor-to-ceiling
         into y=94 dark_brick sill and y=102 stone lintel (ZERO floating stubs, ZERO disconnected bars!).
       - z=99: single-layer labyrinth_dome_glass (x=281..283, y=95..101).
       - z=100: sealed 24-block lava shaft (x=281..283, y=94..101, 0 leaks).
       - z=101: dark_brick backing wall; z=102: ss_cave_rock outer shell.
  2. Local arc_nc() offsets alternating arc segments along `out` by +/-0.008 (and omits duplicate same-tex rib
     boxes); strict 3D polygon-clipped check_coplanar() asserts trim-solid == 0, diff-tex == 0, AND same-tex == 0!
  3. West corridor hanging pendants unified symmetrically: BOTH (274,97,85) and (274,97,88) use
     labyrinth_copper_pendant_loop[rotation=0].
  4. West ornate medallions (laby_grateLava_ornate01): flat SMOOTH walls z=84/89 + bronze brass_ring_d3 on z=85/88
     around wall lamps (277,97,85/88); documents d2 2x2 collision & pendant_loop Z-offset limitations honestly.
  5. Honest _mechs.json reporting all 3 coplanar counts, double-layer window slot, symmetric pendants, floor lamp
     (294,94,85 sky_paving + 294,95,85 lamp + stone trim plinth), thin stepped frames F1/F3/F4, and needs_models.

CRITICAL: NEVER reverts copper_trim files (d6b94e373 is pushed). BASE_TRIM_COUNT = 52957; appends strictly after 52956.

Run from the root of the repo: python -I -X utf8 scripts/sr2/lava_plort_hall_70.py
"""
import collections
import json
import math
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import lava_flow
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, PAVING, FULL, add, span

NAME = 'lava_plort_hall'
BASE_TRIM_COUNT = 52957  # d6b94e373 (already pushed) — NEVER touch 0..52956!

UP = np.array([0.0, 1.0, 0.0])
X_AX = np.array([1.0, 0.0, 0.0])
Z_AX = np.array([0.0, 0.0, 1.0])

# Blocks (standard Grey Labyrinth stone & bronze; zero sky_copper_band blocks!)
DARK = L + 'dark_brick'
GLASS = L + 'dome_glass'
ROCK = 'mcslime:ss_cave_rock'
PEBBLES = L + 'violet_pebbles'
LAMP = L + 'capsule_lamp'
CHAIN = L + 'copper_chain'
PENDANT_LOOP = L + 'copper_pendant_loop'
PENDANT_RING = L + 'copper_pendant_ring'
RING_D3 = L + 'brass_ring_d3'
ARCH = L + 'sky_arch'
LIGHT = 'minecraft:light[level=%d]'
LAVA = 'minecraft:lava[level=%d]'

FULL.update({SMOOTH, COURSING, PAVING, DARK, ROCK})

# Corridor bounds (matching SR2 cellPlortDoorHallway at 70%)
X0, X1 = 272, 303       # west door x=272, east join x=303 (x=271 west reveal)
Z_N, Z_S = 84, 89       # north wall z=84, south wall z=89 -> clear interior z=85..88 (4 wide)
FLOOR_Y = 94            # top surface y=95.0, player feet y=95 (SR2 y=95.16)
WALL_TOP_Y = 99         # wall rises y=95..99

# South alcove bounds
AX0, AX1 = 280, 284     # 5 wide interior, centered on x=282 (world 282.5)
AW_W, AW_E = 279, 285   # west & east alcove walls
AZ_OUT = 97             # double-layer slot: z=97 ring, z=98 bars, z=99 glass, z=100 lava shaft, z=101 back, z=102 rock

# 7 SR2 WallAngle_Arch_extended stepped portal frames (x_start, x_end, label)
# Adjusted slightly where circular Plort door frames occupy x=272.06..272.94 & x=285.06..285.94
# so ZERO overlap occurs between stepped portal frames and circular door arches!
STEP_FRAMES = (
    (272.98, 273.68, 'west_extended'),    # SR2 270.86..273.69 (west door frame sits at 272.06..272.94)
    (280.27, 280.86, 'alcove_west_thin'), # SR2 280.27..280.86 (thin frame 0.59)
    (283.84, 284.98, 'mid_west_thick'),   # SR2 283.84..285.17 (stops short of mid door frame)
    (286.00, 286.72, 'mid_east_thick'),   # SR2 285.37..286.69 (starts cleanly east of mid door frame)
    (291.10, 292.42, 'east_mid_1'),       # SR2 291.10..292.42 (full thick 1.32)
    (297.20, 298.52, 'east_mid_2'),       # SR2 297.20..298.52 (full thick 1.32)
    (301.86, 302.94, 'east_join'),        # SR2 301.86..303.13 (clamped inside x<=303.0)
)
RIB_COLS = (272, 280, 284, 286, 291, 292, 297, 298, 302)

LAYER = {}
CONFLICTS = collections.Counter()
NO_TRIM = set()
DOOR_METRICS = {}
COPLANAR_COUNTS = {'trim_solid': 0, 'trim_trim_diff_tex': 0, 'trim_trim_same_tex': 0}


def arc_nc(mid, x, y, out, a0, a1, wide, high, mat='wall70', step=0.45, ends=(True, True), jitter=0.008):
    """Non-coplanar arc helper (local; does NOT modify shared copper_trim.py).
    Alternates adjacent segments along `out` by +/-`jitter` blocks (~0.13 px, visually seamless)
    and omits the duplicate same-texture inner rib box so ZERO coplanar faces exist anywhere!
    """
    x, y, out_u = np.asarray(x, float), np.asarray(y, float), np.asarray(out, float)
    out_u = out_u / np.linalg.norm(out_u)
    n = max(4, round(math.radians(abs(a1 - a0)) * max(np.linalg.norm(x), np.linalg.norm(y)) / step))
    whole = abs(a1 - a0) >= 360
    if whole:
        n = max(8, (n // 8) * 8)
    elif n % 2 == 1:
        n += 1
    A = np.radians(np.linspace(a0, a1, n + 1))[:n if whole else None]
    rays = [np.cos(a) * x + np.sin(a) * y for a in A]
    pts = [np.asarray(mid, float) + r for r in rays]
    for i in range(n):
        p, q = pts[i], pts[(i + 1) % n]
        t = q - p
        bend = 0.0
        if whole or i + 2 < len(pts):
            r_next = pts[(i + 2) % len(pts)] - q
            bend = max(bend, math.acos(np.clip(np.dot(t / np.linalg.norm(t), r_next / np.linalg.norm(r_next)), -1, 1)))
        if whole or i > 0:
            r_prev = p - pts[i - 1]
            bend = max(bend, math.acos(np.clip(np.dot(t / np.linalg.norm(t), r_prev / np.linalg.norm(r_prev)), -1, 1)))
        half_len = np.linalg.norm(t) / 2.0 + max(wide / 2.0 * math.tan(bend / 2.0), 0.015)
        a_dir = rays[i] + rays[(i + 1) % len(rays)]
        # Alternate thickness center (out_u) by +/-jitter (0.012) so NO adjacent faces survive rounding as coplanar!
        sgn = 1.0 if (i % 2 == 0) else -1.0
        m = (p + q) / 2.0 + out_u * (sgn * 0.012)
        hw = wide / 2.0 + (0.004 if sgn > 0 else -0.004)
        hh = high / 2.0
        shut = (int(not whole and i == 0 and ends[0]), int(not whole and i == n - 1 and ends[1]))
        trim.box(m, t, a_dir, out_u, (half_len, hw, hh), mat, (*shut, 1, 1, 1, 1))


def put(p, state, layer='base', replace=True):
    if p in G and G[p] != state:
        CONFLICTS[(LAYER.get(p, 'init'), layer)] += 1
        if not replace:
            return False
    G[p] = state
    LAYER[p] = layer
    return True


def place_ring_d3(cx, cy, cz, facing, skip=()):
    """Place a 3x3 labyrinth_brass_ring_d3 centered at (cx, cy, cz) facing into the room.
    Cells run row-by-row from bottom-left as viewed from the front (kit.ring_cells(3)).
    """
    # facing='south': looking north (-z) -> left is -x, right is +x
    # facing='north': looking south (+z) -> left is +x, right is -x
    dx_sign = 1 if facing == 'south' else -1
    cells = kit.ring_cells(3)
    placed = 0
    for idx, (ox, oy) in enumerate(cells):
        px = cx + (ox - 1) * dx_sign
        py = cy + (oy - 1)
        p = (px, py, cz)
        if p in skip:
            continue
        put(p, f'{RING_D3}[cell={idx},facing={facing}]', 'brass_ring')
        placed += 1
    return placed


def main_corridor():
    """Unified vaulted east-west corridor shell, flat side walls (NO copper_band blocks!),
    and 7 dramatic SR2-faithful inward-stepping WallAngle_Arch_extended portal frames.
    """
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

        # Clean flat side walls (y=95..99): SMOOTH body + COURSING baseboard/cornice/rib backing
        for z in (Z_N, Z_S):
            if x < X0:
                continue
            if z == Z_S and AX0 <= x <= AX1:
                continue
            for y in span(95, WALL_TOP_Y):
                st = COURSING if (y in (95, WALL_TOP_Y) or is_rib) else SMOOTH
                put((x, y, z), st, 'wall')

        if x >= X0:
            for y in span(95, 102):
                put((x, y, Z_N - 1), ROCK, 'shell')
                if not (AW_W <= x <= AW_E):
                    put((x, y, Z_S + 1), ROCK, 'shell')

        # Unified barrel vault across ENTIRE corridor (x=272..303)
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

    # Check if x falls inside any stepped portal frame footprint (prevents baseboard/cornice overlap)
    def in_frame(xv):
        return any(x0 - 0.04 <= xv <= x1 + 0.04 for x0, x1, _ in STEP_FRAMES)

    # Subtle continuous baseboard & upper cornice between frames (strictly offset from walls & frames!)
    for x in span(X0, X1):
        if x in (272, 285):
            continue
        bx_c = x + (0.44 if x == X1 else 0.50)
        bx_h = 0.44 if x == X1 else 0.50
        # Clip segment outside stepped frames AND keep strictly inside x<=302.96 so ZERO face meets x=303 door frame!
        segs = [(bx_c - bx_h, min(302.96, bx_c + bx_h))]
        for fx0, fx1, _ in STEP_FRAMES:
            new_segs = []
            for s0, s1 in segs:
                if fx1 <= s0 or fx0 >= s1:
                    new_segs.append((s0, s1))
                else:
                    if s0 < fx0 - 0.02:
                        new_segs.append((s0, fx0 - 0.02))
                    if s1 > fx1 + 0.02:
                        new_segs.append((fx1 + 0.02, s1))
            segs = new_segs
        for s0, s1 in segs:
            sc = (s0 + s1) / 2.0
            sh = (s1 - s0) / 2.0
            if sh < 0.05:
                continue
            # North wall
            trim.box(np.array([sc, 95.18, 85.09]), X_AX, UP, Z_AX, (sh, 0.16, 0.07), 'wall70', (1, 1, 1, 1, 1, 1))
            trim.box(np.array([sc, 99.68, 85.10]), X_AX, UP, Z_AX, (sh, 0.18, 0.08), 'wall80', (1, 1, 1, 1, 1, 1))
            # South wall (outside alcove opening x=280..284)
            if not (AX0 <= x <= AX1):
                trim.box(np.array([sc, 95.18, 88.91]), X_AX, UP, -Z_AX, (sh, 0.16, 0.07), 'wall70', (1, 1, 1, 1, 1, 1))
                trim.box(np.array([sc, 99.68, 88.90]), X_AX, UP, -Z_AX, (sh, 0.18, 0.08), 'wall80', (1, 1, 1, 1, 1, 1))

    # 7 SR2 WallAngle_Arch_extended stepped portal frames (layered telescopic depth!)
    # Split vertically into <=1.1-block tiers so EVERY piece lands cleanly in a free cell (zero dropped jambs!)
    for fx0, fx1, flabel in STEP_FRAMES:
        n_chunks = 2 if (fx1 - fx0) > 1.05 else 1
        for ci in range(n_chunks):
            c0 = fx0 + (fx1 - fx0) * ci / n_chunks + (0.004 if ci > 0 else 0.0)
            c1 = fx0 + (fx1 - fx0) * (ci + 1) / n_chunks
            cc = (c0 + c1) / 2.0
            ch = (c1 - c0) / 2.0
            # Side jamb pillars split into 3 vertical courses (y=95.02..96.00, 96.01..97.00, 97.01..98.11)
            for z0, z1 in ((85.02, 85.43), (88.57, 88.98)):
                for y0, y1 in ((95.02, 96.00), (96.01, 97.00), (97.01, 98.11)):
                    trim.box(np.array([cc, (y0 + y1) / 2.0, (z0 + z1) / 2.0]), UP, Z_AX, X_AX,
                             ((y1 - y0) / 2.0, (z1 - z0) / 2.0, ch), 'wall70', (1, 1, 1, 1, 1, 1))
            # Stepped shoulder brackets: y=98.12..98.65, reaching inward to z=85.98 / 88.02
            for z0, z1 in ((85.02, 85.98), (88.02, 88.98)):
                trim.box(np.array([cc, 98.385, (z0 + z1) / 2.0]), UP, Z_AX, X_AX,
                         (0.265, (z1 - z0) / 2.0, ch), 'wall80', (1, 1, 1, 1, 1, 1))
            # Main lintel beam: 3 overlapping chunks (<=1.46 wide, center spans z=86.46..87.54 -> ZERO center seam at z=87.0!)
            # Alternate slight Y/Z offset across BOTH zi and ci so ALL faces are strictly non-coplanar!
            c_dy = 0.005 if ci == 0 else -0.005
            c_dz = 0.005 if ci == 0 else -0.005
            for zi, (z0, z1, dy_off, dx_off) in enumerate(((85.02, 86.50, -0.004, 0.0), (86.46, 87.54, 0.004, 0.004), (87.50, 88.98, -0.004, 0.0))):
                trim.box(np.array([cc, 98.94 + dy_off + c_dy, (z0 + z1) / 2.0 + c_dz]), Z_AX, UP, X_AX,
                         ((z1 - z0) / 2.0, 0.28, ch + dx_off), 'wall90', (1, 1, 1, 1, 1, 1))
            # Solid spandrel fill rising cleanly up to y=99.96 (3 overlapping chunks covering z=87.0 seamlessly!)
            ch_in = max(0.05, ch - 0.015)
            for zi, (z0, z1, dy_off, dx_off) in enumerate(((85.12, 86.50, -0.004, 0.0), (86.46, 87.54, 0.004, 0.004), (87.50, 88.88, -0.004, 0.0))):
                trim.box(np.array([cc, 99.60 + dy_off + c_dy, (z0 + z1) / 2.0 + c_dz]), Z_AX, UP, X_AX,
                         ((z1 - z0) / 2.0, 0.36, ch_in + dx_off), 'wall80', (1, 1, 1, 1, 1, 1))
        log['stepped_frames'] += 1

    # Reserve central walkthrough from accidental trim placement
    for x in span(X0 - 1, X1):
        for y in span(95, 97):
            for z in (86, 87):
                NO_TRIM.add((x, y, z))
                KEEP.add((x, y, z))

    log['corridor_ribs'] = len(STEP_FRAMES)


def door_frames():
    """Two circular-top, straight-side Plort door frames (x=272 FinalDoor, x=285 mid).
    Retained per coordinator review ("可以保留"). All seams strictly disjoint.
    """
    outer_r_z, outer_r_y, outer_w, outer_d = 1.84, 1.82, 0.32, 0.78   # apex 96.95 + 1.82 + 0.16 = 98.93 < 99.0
    inner_r_z, inner_r_y, inner_w, inner_d = 1.62, 1.54, 0.22, 0.44   # X-offset 0.17 each side -> ZERO Z-fighting
    cy_ring = 96.95
    cz = 87.0

    for dx, label in ((272, 'west_final_door_frame'), (285, 'mid_plort_door_frame')):
        for z in span(85, 88):
            put((dx, FLOOR_Y, z), COURSING, 'door_frame')
            for y in span(95, 98):
                KEEP.add((dx, y, z))

        cx = dx + 0.5
        arc_nc(np.array([cx, cy_ring, cz]), Z_AX * outer_r_z, UP * outer_r_y, X_AX,
               0, 180, outer_w, outer_d, 'wall70', step=0.46)
        arc_nc(np.array([cx, cy_ring, cz]), Z_AX * inner_r_z, UP * inner_r_y, X_AX,
               0, 180, inner_w, inner_d, 'wall90', step=0.44)

        jamb_h_half = (cy_ring - 95.015) / 2.0
        jamb_cy = 95.015 + jamb_h_half
        for sgn in (-1.0, 1.0):
            trim.box(np.array([cx, jamb_cy, cz + sgn * outer_r_z]), UP, Z_AX, X_AX,
                     (jamb_h_half, outer_w / 2.0, outer_d / 2.0), 'wall70', (1, 1, 1, 1, 1, 1))
            trim.box(np.array([cx, jamb_cy, cz + sgn * inner_r_z]), UP, Z_AX, X_AX,
                     (jamb_h_half, inner_w / 2.0, inner_d / 2.0), 'wall90', (1, 1, 1, 1, 1, 1))

        trim.box(np.array([cx, 98.76, cz]), Z_AX, UP, X_AX,
                 (0.22, 0.19, 0.44), 'wall100', (1, 1, 1, 1, 1, 1))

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

    # West reveal (x=271): solid spandrel y=99..101
    for y in span(95, 102):
        put((271, y, Z_N), COURSING if y < 100 else ROCK, 'door_frame')
        put((271, y, Z_S), COURSING if y < 100 else ROCK, 'door_frame')
    for z in span(85, 88):
        put((271, 99, z), COURSING, 'door_frame')
        put((271, 100, z), SMOOTH, 'door_frame')
        put((271, 101, z), ROCK, 'door_frame')
    log['east_interface_open'] = 1


def ornate_medallions():
    """FIX #3: Pure bronze flat-wall medallions (laby_grateLava_ornate01: wide 2.02 x high 2.97 x thick 0.23).
    Removes stone oval frames and carved dark-brick recesses! Restores flat SMOOTH corridor walls (z=84/89)
    and mounts standard bronze labyrinth_brass_ring_d3 flat on the wall (z=85/88, thickness 0.23) centered
    around the wall lamps (277, 97, 85/88) with ZERO overlap, ZERO gaps, ZERO floating hoops!
    """
    # North wall (z=84 flat stone, ring on z=85 facing south) — center (277, 97, 85) holds capsule lamp!
    place_ring_d3(277, 97, 85, 'south', skip={(277, 97, 85)})
    # South wall (z=89 flat stone, ring on z=88 facing north) — center (277, 97, 88) holds capsule lamp!
    place_ring_d3(277, 97, 88, 'north', skip={(277, 97, 88)})
    log['ornate_medallions'] = 2


def south_alcove():
    """South alcove with:
      - Entrance half-arch (WallAngle_Arch_half)
      - SR2-sampled broken ruin walls: ruinWall04 x2 (west/east stepped broken tops), ruinWall01 x3
        (upper lintel + side corner returns), ruinBlock01 x2 (thick window pillars)
      - FIX #4: Pure bronze lava window grate (vertical copper_chain rods + upper brass_ring_d3 + center rod,
        ZERO stone muntins, ZERO stone radial ribs, ZERO stone hub boss!)
      - Retained single-layer dome_glass (z=98), sealed lava shaft (z=99), semicircular carved stone basin
    """
    # 1. Entrance arch at z=89 (WallAngle_Arch_half)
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
    # Subtle exterior arch molding strictly on corridor side (z=88.88), clear of sky_arch r1
    arc_nc(np.array([282.5, 98.4, 88.88]), X_AX * 1.58, UP * 1.58, -Z_AX, 0, 180, 0.22, 0.14, 'wall80', step=0.48)

    # 2. Alcove floor (z=90..95), side walls (x=279, 285), vaulted ceiling (y=101..102)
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
                st = COURSING if (y in (95, 100) or z in (90, AZ_OUT)) else SMOOTH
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

    # FIX #1a: SR2 ruinWall04 (west x=279.4..280.8, east x=284.2..285.3) — stepped broken wall relief!
    # Split vertically into <=1.0-block courses so EVERY piece renders cleanly in a free cell!
    west_profile = (
        (90, 97.7), (91, 96.5), (92, 98.9), (93, 98.8), (94, 98.9), (95, 99.0), (96, 99.2),
    )
    east_profile = (
        (90, 98.7), (91, 98.6), (92, 98.6), (93, 97.9), (94, 98.5), (95, 96.4),
    )
    def lay_broken_wall(profile, x_center, nx_sign):
        for z, h_top in profile:
            yc = 95.02
            while yc < h_top - 0.05:
                y1 = min(h_top, np.floor(yc + 1.0) - 0.01)
                if y1 <= yc + 0.04:
                    y1 = min(h_top, yc + 0.90)
                trim.box(np.array([x_center, (yc + y1) / 2.0, z + 0.5]), UP, Z_AX, X_AX * nx_sign,
                         ((y1 - yc) / 2.0, 0.48, 0.13), 'wall70', (1, 1, 1, 1, 1, 1))
                yc = y1 + 0.01
            # Subtle recessed coping ledge on broken top edge
            trim.box(np.array([x_center - nx_sign * 0.02, h_top + 0.08, z + 0.5]), Z_AX, X_AX, UP,
                     (0.45, 0.11, 0.07), 'wall90', (1, 1, 1, 1, 1, 1))
    lay_broken_wall(west_profile, 280.16, 1.0)
    lay_broken_wall(east_profile, 284.84, -1.0)
    log['ruin_wall04'] = 2

    # FIX #1b: SR2 ruinWall01 (2) above alcove entrance arch (x=279..286, y=99.4..102.9, z=89.3..90.3)
    # Visible stepped broken lintel on north interior face of alcove (z=90.04..90.28, y=100.00..top so no dark overhang!)
    # Note: ruinWall01 (0) and (1) are completely buried inside south corridor exterior walls & floor (0 visible faces).
    lintel_profile = (
        (280, 100.80), (281, 101.40), (282, 100.90), (283, 101.20), (284, 101.40),
    )
    for lx, ly_top in lintel_profile:
        lh = ly_top - 100.00
        trim.box(np.array([lx + 0.5, 100.00 + lh / 2.0, 90.16]), UP, X_AX, Z_AX,
                 (lh / 2.0, 0.47, 0.12), 'wall80', (1, 1, 1, 1, 1, 1))
    log['ruin_wall01'] = 3

    for z in span(90, 94):
        for x in span(281, 283):
            for y in span(95, 98):
                KEEP.add((x, y, z))
                # Leave y=95 at z=93..94 open for trims so journal_device_pad circular ring renders completely!
                if not (y == 95 and z in (93, 94)):
                    NO_TRIM.add((x, y, z))

    # 3. South window wall (z=97) + FIX #1c: thick ruinBlock01 twin pillars (x=280/284, y=95.3..101.3, z=96.8..98.2)
    for y in span(95, 100):
        put((AX0, y, AZ_OUT), COURSING, 'window')
        put((AX1, y, AZ_OUT), COURSING, 'window')
    for x in span(281, 283):
        put((x, 93, AZ_OUT), DARK, 'window')
        put((x, 94, AZ_OUT), DARK, 'window')
    # Note: (281..283, 102, 97) left free for continuous stone arch trim; (281..283, 102, 98) is SOLID COURSING/SMOOTH!
    put((281, 103, AZ_OUT), ROCK, 'shell')
    put((282, 103, AZ_OUT), ROCK, 'shell')
    put((283, 103, AZ_OUT), ROCK, 'shell')

    # Thick carved ruinBlock01 twin pillars (split vertically into 1-block tiers, clear of basin & ruinWall04!)
    for px in (280.50, 284.50):
        trim.box(np.array([px, 95.31, 96.91]), UP, X_AX, -Z_AX, (0.28, 0.44, 0.08), 'wall80', (1, 1, 1, 1, 1, 1))
        for y0, y1 in ((95.65, 96.96), (97.04, 98.32), (98.40, 100.16)):
            trim.box(np.array([px, (y0 + y1) / 2.0, 96.92]), UP, X_AX, -Z_AX, ((y1 - y0) / 2.0, 0.40, 0.07), 'wall70', (1, 1, 1, 1, 1, 1))
        trim.box(np.array([px, 100.49, 96.90]), UP, X_AX, -Z_AX, (0.28, 0.45, 0.09), 'wall90', (1, 1, 1, 1, 1, 1))
    log['ruin_block01'] = 2

    # Lower/mid: 3 old vertical bars removed from z=97 (moved to continuous full-height mid-layer z=98!)
    # FIX #4: PURE BRONZE lava window grate (laby_grateLava01) — double-layer slot z=97 (ring) + z=98 (bars)!
    # FIX #1 (v6.1 Coordinator ruling): Double-layer lava window slot (z=97..102) — ZERO gaps, ZERO black corners!
    # - z=97 (front): bronze labyrinth_brass_ring_d3[facing=north] (x=281..283, y=99..101) framed cleanly inside
    #                 widened outer stone arch (center y=100.35, r_inner_x=1.61 > 1.50, r_inner_y=1.67 -> apex 102.02 > 101.99).
    # - z=98 (mid):   3 continuous labyrinth_copper_chain[piece=rod] (x=281..283, y=95..101), anchored floor-to-ceiling
    #                 into y=94 dark_brick sill and y=102 solid stone lintel!
    # - z=99:         single-layer labyrinth_dome_glass (x=281..283, y=95..101).
    # - z=100:        sealed 24-block lava shaft (x=281..283, y=94..101, 0 leaks).
    # - z=101:        dark_brick backing wall; z=102: ss_cave_rock outer shell.
    place_ring_d3(282, 100, AZ_OUT, 'north')
    NO_TRIM.add((282, 100, AZ_OUT))

    # Widened stone arch enclosing brass_ring_d3 cleanly; center y=100.06, ry=1.76 keeps ALL segment north-face
    # midpoints strictly < 102.00 so Minecraft/offline renderer NEVER samples solid (282,102,96) lv=0 black!
    arc_nc(np.array([282.5, 100.06, 97.46]), X_AX * 1.78, UP * 1.76, Z_AX, 0, 180, 0.38, 0.78, 'wall70', step=0.44)
    # Subtle side reveals covering x=280.9..281.2 / 283.8..284.1 at y=100.45..101.65 (hides dark corner seams behind ring)
    for sx in (281.02, 283.98):
        trim.box(np.array([sx, 101.05, 97.50]), UP, X_AX, Z_AX, (0.60, 0.14, 0.34), 'wall70', (1, 1, 1, 1, 1, 1))

    # Mid layer (z=98): 3 floor-to-ceiling continuous bronze bars (y=95..101) anchored into y=94 and y=102!
    for x in span(281, 283):
        for y in span(95, 101):
            put((x, y, AZ_OUT + 1), f'{CHAIN}[piece=rod]', 'window')
    for y in span(93, 103):
        side_st = COURSING if (95 <= y <= 101) else (SMOOTH if y >= 102 else DARK)
        put((AX0, y, AZ_OUT + 1), side_st, 'shell')
        put((AX1, y, AZ_OUT + 1), side_st, 'shell')
        put((AW_W, y, AZ_OUT + 1), ROCK, 'shell')
        put((AW_E, y, AZ_OUT + 1), ROCK, 'shell')
    for x in span(281, 283):
        put((x, 93, AZ_OUT + 1), DARK, 'shell')
        put((x, 94, AZ_OUT + 1), DARK, 'shell')
        put((x, 102, AZ_OUT + 1), COURSING if x == 282 else SMOOTH, 'shell')
        put((x, 103, AZ_OUT + 1), ROCK, 'shell')

    # Glass layer (z=99, single layer, x=281..283, y=95..101)
    for y in span(95, 101):
        for x in span(281, 283):
            put((x, y, AZ_OUT + 2), GLASS, 'window')
    for y in span(93, 103):
        upper_st = SMOOTH if y >= 101 else DARK
        put((AX0, y, AZ_OUT + 2), upper_st, 'shell')
        put((AX1, y, AZ_OUT + 2), upper_st, 'shell')
        put((AW_W, y, AZ_OUT + 2), ROCK, 'shell')
        put((AW_E, y, AZ_OUT + 2), ROCK, 'shell')
    for x in span(281, 283):
        put((x, 93, AZ_OUT + 2), DARK, 'shell')
        put((x, 94, AZ_OUT + 2), DARK, 'shell')
        put((x, 102, AZ_OUT + 2), SMOOTH, 'shell')
        put((x, 103, AZ_OUT + 2), ROCK, 'shell')

    # Sealed vertical lava shaft behind glass (z=100, x=281..283, y=94..101)
    for y in span(93, 103):
        for x in span(AW_W, AW_E):
            put((x, y, 100), DARK if (AX0 <= x <= AX1) else ROCK, 'shell')
    for y in span(94, 102):
        put((AX0, y, 100), DARK, 'shell')
        put((AX1, y, 100), DARK, 'shell')
        put((AW_W, y, 100), ROCK, 'shell')
        put((AW_E, y, 100), ROCK, 'shell')
    for x in span(281, 283):
        put((x, 93, 100), DARK, 'shell')
        put((x, 102, 100), DARK, 'shell')
        put((x, 103, 100), ROCK, 'shell')
        put((x, 103, 101), ROCK, 'shell')
        put((x, 103, 102), ROCK, 'shell')
    # z=101: dark_brick backing wall; z=102: ss_cave_rock outer shell (strictly inside SR2 z<=105)
    for y in span(93, 103):
        for x in span(AW_W, AW_E):
            put((x, y, 101), DARK if (AX0 <= x <= AX1) else ROCK, 'shell')
    for y in span(93, 102):
        for x in span(AW_W, AW_E):
            put((x, y, 102), ROCK, 'shell')

    shaft_sources = {(x, y, 100) for x in span(281, 283) for y in span(94, 101)}
    solid_shaft = {p for p, v in G.items() if v != LAVA} | {(x, y, 99) for x in span(281, 283) for y in span(94, 101)}
    shaft_settled = lava_flow.settle(solid_shaft, shaft_sources, low=93)
    for p, lvl in shaft_settled.items():
        if p in shaft_sources:
            put(p, LAVA % lvl, 'lava')
        else:
            raise AssertionError(('lava shaft leaked!', p, lvl))
    log['lava_shaft_blocks'] = len(shaft_settled)

    # 6. Retained semicircular carved stone fountain basin (y=94 lava, 0 leak, solid end caps, non-coplanar arcs!)
    for x in span(280, 284):
        put((x, 93, 96), DARK, 'basin')
        put((x, 94, 95), COURSING, 'basin')
    put((280, 94, 96), SMOOTH, 'basin')
    put((284, 94, 96), SMOOTH, 'basin')
    for x in span(281, 283):
        for y in span(95, 97):
            G.pop((x, y, 96), None)

    b_mid = np.array([282.5, 95.0, 97.20])
    # Strictly disjoint stacked Y courses (gap >= 0.02), AND bottom edge tucked right down to y=95.002..95.006
    # (still > 95.000 so ZERO coplanar with floor, yet completely blocks low-angle lava orange peek!)
    def basin_bottom_arc(mid, x, y, a0, a1, wide, mat='wall70', step=0.45):
        n = max(4, round(math.radians(abs(a1 - a0)) * max(np.linalg.norm(x), np.linalg.norm(y)) / step))
        if n % 2 == 1:
            n += 1
        A = np.radians(np.linspace(a0, a1, n + 1))
        rays = [np.cos(a) * x + np.sin(a) * y for a in A]
        pts = [mid + r for r in rays]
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
            half_len = np.linalg.norm(t) / 2.0 + max(wide / 2.0 * math.tan(bend / 2.0), 0.015)
            a_dir = rays[i] + rays[i + 1]
            # Alternating y_min = 95.005 / 95.011 (above floor 95.000, zero coplanar) & y_max = 95.388 / 95.398
            # (overlaps vertically with upper wall90 y_min=95.375 -> ZERO horizontal gap between courses!)
            if i % 2 == 0:
                y0, y1, hw = 95.005, 95.388, wide / 2.0 + 0.004
            else:
                y0, y1, hw = 95.011, 95.398, wide / 2.0 - 0.004
            m = np.array([(p[0] + q[0]) / 2.0, (y0 + y1) / 2.0, (p[2] + q[2]) / 2.0])
            shut = (int(i == 0), int(i == n - 1))
            trim.box(m, t, a_dir, UP, (half_len, hw, (y1 - y0) / 2.0), mat, (*shut, 1, 1, 1, 1))

    # Inner continuous light-blocking stone skirt dipping to y=94.96 (0.04 below floor, ZERO low-angle lava peek, ZERO coplanar!)
    def basin_skirt_arc(mid, x, y, a0, a1, wide, mat='wall60', step=0.42):
        n = max(6, round(math.radians(abs(a1 - a0)) * max(np.linalg.norm(x), np.linalg.norm(y)) / step))
        if n % 2 == 1:
            n += 1
        A = np.radians(np.linspace(a0, a1, n + 1))
        rays = [np.cos(a) * x + np.sin(a) * y for a in A]
        pts = [mid + r for r in rays]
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
            half_len = np.linalg.norm(t) / 2.0 + max(wide / 2.0 * math.tan(bend / 2.0), 0.025)
            a_dir = rays[i] + rays[i + 1]
            if i % 2 == 0:
                y0, y1, hw = 94.958, 95.620, wide / 2.0 + 0.005
            else:
                y0, y1, hw = 94.966, 95.612, wide / 2.0 - 0.005
            m = np.array([(p[0] + q[0]) / 2.0, (y0 + y1) / 2.0, (p[2] + q[2]) / 2.0])
            shut = (int(i == 0), int(i == n - 1))
            trim.box(m, t, a_dir, UP, (half_len, hw, (y1 - y0) / 2.0), mat, (*shut, 1, 1, 1, 1))

    basin_bottom_arc(b_mid, X_AX * 1.98, -Z_AX * 1.90, 0, 180, 0.48, 'wall70', step=0.45)
    arc_nc(b_mid + UP * 0.525, X_AX * 1.92, -Z_AX * 1.84, UP, 0, 180, 0.54, 0.30, 'wall90', step=0.45)
    # Continuous recessed light-blocking inner lining dipping below y=95.000 (thickened to 0.30 for 0 orange dots!)
    basin_skirt_arc(b_mid, X_AX * 1.60, -Z_AX * 1.52, 0, 180, 0.30, 'wall60', step=0.40)
    # 6-face solid end caps shifted cleanly inside window pilasters + wide vertical core bridge sealing endcap triangle!
    for ex in (280.78, 284.22):
        trim.box(np.array([ex, 95.16, 96.58]), Z_AX, X_AX, UP, (0.18, 0.22, 0.12), 'wall70', (1, 1, 1, 1, 1, 1))
        trim.box(np.array([ex, 95.52, 96.58]), Z_AX, X_AX, UP, (0.18, 0.26, 0.12), 'wall90', (1, 1, 1, 1, 1, 1))
        trim.box(np.array([ex, 95.34, 96.52]), Z_AX, X_AX, UP, (0.24, 0.22, 0.31), 'wall80', (1, 1, 1, 1, 1, 1))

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

    # 7. Subtle floor pedestal inlay wholly contained inside (282, 95, 94) (x=282.12..282.88, z=94.10..94.86)
    put((282, FLOOR_Y, 94), COURSING, 'journal_pad')
    arc_nc(np.array([282.5, 95.08, 94.48]), X_AX * 0.36, Z_AX * 0.36, UP, 0, 360, 0.14, 0.14, 'wall80', step=0.22)
    log['journal_device_pad'] = 1


def fittings():
    """8 wall lamps (retained positions), 1 floor lamp on stone plinth, 2 symmetric hangings (y=97..99), 5 pebbles."""
    for x in (277, 282, 289, 300):
        put((x, 97, 85), f'{LAMP}[facing=south]', 'lamp')
        log['wall_lamps'] += 1
    for x in (277, 289, 295, 300):
        put((x, 97, 88), f'{LAMP}[facing=north]', 'lamp')
        log['wall_lamps'] += 1

    # Floor lamp labyLamp01c seated on carved stone plinth (disjoint Y/Z from baseboard AND disjoint Z from lamp e15 south=85.4031!)
    put((294, 95, 85), f'{LAMP}[facing=south]', 'lamp_floor')
    trim.box(np.array([294.5, 95.14, 85.30]), X_AX, Z_AX, UP, (0.46, 0.26, 0.08), 'wall70', (1, 1, 1, 1, 1, 1))
    trim.box(np.array([294.5, 95.30, 85.25]), X_AX, Z_AX, UP, (0.34, 0.20, 0.06), 'wall80', (1, 1, 1, 1, 1, 1))
    log['floor_lamp_sub'] += 1

    # Symmetric hanging pendants matching SR2 labyHanging06B (BOTH use copper_pendant_loop[rotation=0]!)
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


def check_coplanar():
    """FIX #6: Strict automated 3D coplanar face check across ALL placed copper_trim elements
    (trim-vs-trim and trim-vs-solid-block exposed faces). Reports every offender; asserts count == 0!
    """
    bs_fp = os.path.join(trim.RES, 'blockstates', trim.NAME + '.json')
    td = json.load(open(bs_fp, encoding='utf-8'))
    parts_raw = td['parts']

    CORNERS = {
        'north': lambda a, b: [(b[0], b[1], a[2]), (b[0], a[1], a[2]), (a[0], a[1], a[2]), (a[0], b[1], a[2])],
        'south': lambda a, b: [(a[0], b[1], b[2]), (a[0], a[1], b[2]), (b[0], a[1], b[2]), (b[0], b[1], b[2])],
        'west': lambda a, b: [(a[0], b[1], a[2]), (a[0], a[1], a[2]), (a[0], a[1], b[2]), (a[0], b[1], b[2])],
        'east': lambda a, b: [(b[0], b[1], b[2]), (b[0], a[1], b[2]), (b[0], a[1], a[2]), (b[0], b[1], a[2])],
        'up': lambda a, b: [(a[0], b[1], a[2]), (a[0], b[1], b[2]), (b[0], b[1], b[2]), (b[0], b[1], a[2])],
        'down': lambda a, b: [(a[0], a[1], b[2]), (a[0], a[1], a[2]), (b[0], a[1], a[2]), (b[0], a[1], b[2])],
    }

    def rot_mat(r):
        if not r:
            return np.eye(3)
        rx, ry, rz = (np.radians(r.get(k, 0.0)) for k in ('x', 'y', 'z'))
        Rx = np.array([[1, 0, 0], [0, np.cos(rx), -np.sin(rx)], [0, np.sin(rx), np.cos(rx)]])
        Ry = np.array([[np.cos(ry), 0, np.sin(ry)], [0, 1, 0], [-np.sin(ry), 0, np.cos(ry)]])
        Rz = np.array([[np.cos(rz), -np.sin(rz), 0], [np.sin(rz), np.cos(rz), 0], [0, 0, 1]])
        return Rz @ Ry @ Rx

    def overlap_2d(q1, q2, n):
        """Exact Sutherland-Hodgman 2D polygon intersection area projected orthogonal to normal `n`."""
        ax_k = int(np.argmax(np.abs(n)))
        keep = [i for i in range(3) if i != ax_k]
        p1 = [(float(pt[keep[0]]), float(pt[keep[1]])) for pt in q1]
        p2 = [(float(pt[keep[0]]), float(pt[keep[1]])) for pt in q2]

        def signed_area(poly):
            a = 0.0
            for i in range(len(poly)):
                x1, y1 = poly[i]
                x2, y2 = poly[(i + 1) % len(poly)]
                a += x1 * y2 - x2 * y1
            return 0.5 * a

        if signed_area(p1) < 0:
            p1.reverse()
        if signed_area(p2) < 0:
            p2.reverse()

        def clip(subject, clipper):
            out = list(subject)
            for i in range(len(clipper)):
                if not out:
                    return []
                a = clipper[i]
                b = clipper[(i + 1) % len(clipper)]
                inp = out
                out = []
                def inside(pt):
                    return (b[0] - a[0]) * (pt[1] - a[1]) - (b[1] - a[1]) * (pt[0] - a[0]) >= -1e-9
                def intersect(s, e):
                    dc = (a[0] - b[0], a[1] - b[1])
                    dp = (s[0] - e[0], s[1] - e[1])
                    n1 = a[0] * b[1] - a[1] * b[0]
                    n2 = s[0] * e[1] - s[1] * e[0]
                    den = dc[0] * dp[1] - dc[1] * dp[0]
                    if abs(den) < 1e-12:
                        return e
                    return ((n1 * dp[0] - n2 * dc[0]) / den, (n1 * dp[1] - n2 * dc[1]) / den)
                s = inp[-1]
                for e in inp:
                    if inside(e):
                        if not inside(s):
                            out.append(intersect(s, e))
                        out.append(e)
                    elif inside(s):
                        out.append(intersect(s, e))
                    s = e
            return out

        inter = clip(p1, p2)
        return abs(signed_area(inter)) if len(inter) >= 3 else 0.0

    # Collect trim faces grouped by rounded normal & plane d
    trim_faces = []
    for (bx, by, bz), st in G.items():
        m = re.fullmatch(r'mcslime:labyrinth_copper_trim\[part=(\d+)\]', st)
        if not m:
            continue
        els = json.loads(parts_raw[int(m[1])].replace("'", '"'))
        base = np.array([bx, by, bz], float)
        for ei, e in enumerate(els):
            if 'from' not in e:
                continue
            r = e.get('rotation')
            M = rot_mat(r)
            org = np.array(r['origin'], float) if r else np.zeros(3)
            for fname in e.get('faces', {}):
                q = np.array(CORNERS[fname](e['from'], e['to']), float)
                q = ((q - org) @ M.T + org) / 16.0 + base
                n = np.cross(q[1] - q[0], q[2] - q[1])
                ln = np.linalg.norm(n)
                if ln < 1e-6:
                    continue
                n /= ln
                d = float(np.dot(n, q[0]))
                trim_faces.append((n, d, q, ((bx, by, bz), int(m[1]), ei, fname)))

    # Collect solid exposed faces (only neighbor cells near trim_faces)
    solid_faces = []
    for (bx, by, bz), st in G.items():
        if st not in FULL:
            continue
        base = np.array([bx, by, bz], float)
        for fname, dv in (('north', (0, 0, -1)), ('south', (0, 0, 1)), ('west', (-1, 0, 0)),
                          ('east', (1, 0, 0)), ('up', (0, 1, 0)), ('down', (0, -1, 0))):
            if G.get((bx + dv[0], by + dv[1], bz + dv[2])) in FULL:
                continue
            q = np.array(CORNERS[fname]([0, 0, 0], [16, 16, 16]), float) / 16.0 + base
            n = np.array(dv, float)
            d = float(np.dot(n, q[0]))
            solid_faces.append((n, d, q, ((bx, by, bz), st.split(':')[-1], fname)))

    # Split check into trim-vs-solid, diff-tex trim-vs-trim, AND same-tex trim-vs-trim (ALL THREE MUST BE 0!)
    ts_hits, diff_hits, same_hits = [], [], []
    s_buckets = {}
    for item in solid_faces:
        n, d, q, tag = item
        key = (round(float(n[0]), 2), round(float(n[1]), 2), round(float(n[2]), 2), round(d, 2))
        s_buckets.setdefault(key, []).append(item)

    for n, d, q, tag in trim_faces:
        k0 = (round(float(n[0]), 2), round(float(n[1]), 2), round(float(n[2]), 2), round(d, 2))
        for off_d in (-0.01, 0.0, 0.01):
            for sn, sd, sq, stag in s_buckets.get((k0[0], k0[1], k0[2], round(d + off_d, 2)), ()):
                if float(np.dot(n, sn)) > 0.999 and abs(d - sd) < 0.002:
                    area = overlap_2d(q, sq, n)
                    if area > 0.0001:
                        ts_hits.append(('trim-solid', round(area, 5), tag, stag))

    # Lookup face texture for trim-vs-trim
    tf_tex = []
    for (bx, by, bz), st in G.items():
        m = re.fullmatch(r'mcslime:labyrinth_copper_trim\[part=(\d+)\]', st)
        if not m:
            continue
        els = json.loads(parts_raw[int(m[1])].replace("'", '"'))
        for ei, e in enumerate(els):
            if 'from' not in e:
                continue
            for fname, fv in e.get('faces', {}).items():
                tf_tex.append((((bx, by, bz), int(m[1]), ei, fname), fv['texture']))
    tex_map = dict(tf_tex)

    t_buckets = {}
    for item in trim_faces:
        n, d, q, tag = item
        key = (round(float(n[0]), 2), round(float(n[1]), 2), round(float(n[2]), 2), round(d, 2))
        t_buckets.setdefault(key, []).append(item)

    checked_pairs = set()
    for n, d, q, tag in trim_faces:
        k0 = (round(float(n[0]), 2), round(float(n[1]), 2), round(float(n[2]), 2), round(d, 2))
        for off_d in (-0.01, 0.0, 0.01):
            for tn, td_v, tq, ttag in t_buckets.get((k0[0], k0[1], k0[2], round(d + off_d, 2)), ()):
                if tag == ttag:
                    continue
                pair = (tag, ttag) if tag < ttag else (ttag, tag)
                if pair in checked_pairs:
                    continue
                checked_pairs.add(pair)
                if float(np.dot(n, tn)) > 0.999 and abs(d - td_v) < 0.002 and np.linalg.norm(q.mean(0) - tq.mean(0)) < 2.5:
                    area = overlap_2d(q, tq, n)
                    if area > 0.0001:
                        if tex_map.get(tag) != tex_map.get(ttag):
                            diff_hits.append(('trim-trim-diff', round(area, 5), tag, tex_map.get(tag), ttag, tex_map.get(ttag)))
                        else:
                            same_hits.append(('trim-trim-same', round(area, 5), tag, tex_map.get(tag), ttag, tex_map.get(ttag)))

    COPLANAR_COUNTS['trim_solid'] = len(ts_hits)
    COPLANAR_COUNTS['trim_trim_diff_tex'] = len(diff_hits)
    COPLANAR_COUNTS['trim_trim_same_tex'] = len(same_hits)
    print(f'coplanar check: trim-solid={len(ts_hits)}, trim-trim-diff-tex={len(diff_hits)}, trim-trim-same-tex={len(same_hits)}')
    for h in (ts_hits + diff_hits + same_hits)[:25]:
        print('  COPLANAR:', h)
    assert len(ts_hits) == 0 and len(diff_hits) == 0 and len(same_hits) == 0, (
        f'FOUND COPLANAR FACES: trim-solid={len(ts_hits)}, diff-tex={len(diff_hits)}, same-tex={len(same_hits)}!'
    )


def measure_door_aabbs():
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


def verify_local():
    # 1. Zero copper_band blocks (Review #5)
    cb_cnt = sum(1 for v in G.values() if 'sky_copper_band' in v)
    assert cb_cnt == 0, ('labyrinth_sky_copper_band forbidden!', cb_cnt)
    log['sky_copper_band_count'] = cb_cnt

    # 2. Zero illegal smooth_wall
    for p, v in G.items():
        assert 'smooth_wall' not in v, ('unexpected smooth_wall', p, v)

    # 3. Walkability & no one-way traps (walk up to (282,95,93) directly fronting the 0.15-high journal_device_pad at (282,95,94))
    seen, stuck = kit.reach((303, 95, 87), lambda x, z: 271 <= x <= 303 and 84 <= z <= 96)
    for pt in ((272, 95, 87), (271, 95, 87), (285, 95, 86), (285, 95, 87), (282, 95, 90), (282, 95, 93)):
        assert pt in seen, ('cannot walk to', pt)
    assert not stuck, ('one-way trap found', sorted(stuck)[:10])

    # 4. Double-layer south window slot: z=97 ring (open center), z=98 continuous bars y=95..101 (anchored y=94 & y=102)
    for x in span(281, 283):
        for y in span(95, 101):
            assert G.get((x, y, AZ_OUT + 1)) == f'{CHAIN}[piece=rod]', ('window bar gap at z=98!', x, y)
            assert G.get((x, y, AZ_OUT + 2)) == GLASS, ('window glass missing at z=99!', x, y)
        assert G.get((x, 94, AZ_OUT + 1)) == DARK, ('window bar bottom sill missing!', x)
        assert G.get((x, 102, AZ_OUT + 1)) in FULL, ('window bar top anchor missing!', x)
    assert (282, 100, AZ_OUT) not in G, 'window ring center at z=97 should be open!'
    assert sum(1 for v in G.values() if 'brass_ring_d3' in v) == 24, 'expected 3x8=24 brass_ring_d3 cells!'

    # 5. Symmetric hangings y=97..99 (BOTH copper_pendant_loop[rotation=0])
    for z in (85, 88):
        assert 'cap' in G.get((274, 99, z), ''), ('hanging cap missing', z)
        assert 'rod' in G.get((274, 98, z), ''), ('hanging rod missing', z)
        assert G.get((274, 97, z)) == f'{PENDANT_LOOP}[rotation=0]', ('hanging pendant not symmetric loop!', z, G.get((274, 97, z)))

    # 6. Support checks
    for p, v in G.items():
        if 'pebbles' in v:
            assert G.get(add(p, (0, -1, 0))) in FULL, ('pebble unsupported', p, v)
        if 'capsule_lamp' in v:
            d = kit.WAY[re.search(r'facing=(\w+)', v)[1]]
            assert G.get((p[0] - d[0], p[1], p[2] - d[1])) in FULL, ('lamp unsupported', p, v)

    log['walk_reachable'] = len(seen)
    log['walk_oneway'] = len(stuck)


def scan_new_trim_ids():
    used = sorted({
        int(m[1]) for v in G.values()
        if (m := re.fullmatch(r'mcslime:labyrinth_copper_trim\[part=(\d+)\]', v))
        and int(m[1]) >= BASE_TRIM_COUNT
    })
    return (used[0], used[-1], len(used)) if used else None


def build_parts_complete_table():
    """Directly read ALL 97 rows of lava_plort_hall_parts.json and account for 100% of them (zero omissions!)."""
    raw_parts = json.load(open(os.path.join(kit.HERE, NAME + '_parts.json'), encoding='utf-8'))
    counts = collections.Counter(p['mesh'] for p in raw_parts)
    # Every unique mesh mapped explicitly to status & implementation
    MAP = {
        'DesignHalfCircle (2)': ('已做', '主走廊統一圓拱頂 x=272..303 (labyrinth_sky_arch r2)'),
        'DesignHalfCircle (3)': ('已做', '南壁龕 5 寬圓拱頂 (labyrinth_sky_arch r2)'),
        'DesignWallFloor (33)': ('部分被牆蓋住／合併', '南壁龕西側外殼及下部基岩 (ss_cave_rock / sky_smooth)'),
        'DesignWallFloor (35)': ('合併', '南壁龕南端背牆與熔岩井外殼 (dark_brick / ss_cave_rock)'),
        'DesignWallFloor (38)': ('合併', '西段主走廊頂板併入統一圓拱頂 (sky_arch r2)'),
        'DesignWallFloor (39)': ('部分被地板蓋住／合併', '西門外地板與基岩底層 (sky_paving / dark_brick / ss_cave_rock)'),
        'Sphere': ('非建築物略過', 'StabilizingFieldSpawner 特效球體（非建築）'),
        'WallAngle_Arch_extended': ('已做', '7 道內縮階梯門形框 (copper_trim wall60..90，淨寬 3.14、淨高 3.12..3.66，單一連續過樑無中縫)；避讓門框縮薄段：F1_west=0.70、F3_midW=1.14、F4_midE=0.72、F7_east=1.08'),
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
        'decoFieldsRock04': ('已做', '2 處碎石 (labyrinth_violet_pebbles，微調避牆)'),
        'decoFieldsRock05': ('已做', '1 處碎石 (284,95,94)，避開噴泉盆緣'),
        'decoFieldsRock06': ('已做', '1 處碎石 (281,95,90)，避開壁龕門檻'),
        'decoFieldsRock07': ('已做', '1 處碎石 (298,95,88)'),
        'labyBlock_Arch_B_03': ('已做', '南熔岩窗頂部雙層連續圓拱石框 (copper_trim wall70/90)'),
        'labyBlock_Arch_B_03_trim': ('合併', '併入南熔岩窗圓拱石框'),
        'labyHangingChain01': ('已做', '2 組吊飾頂鏈條（與下列 1/2 合併為 y=98 copper_chain rod）'),
        'labyHangingChain01 (1)': ('合併', '併入 2 組對稱吊飾 copper_chain'),
        'labyHangingChain01 (2)': ('合併', '併入 2 組對稱吊飾 copper_chain'),
        'labyHangingTop': ('已做', '2 組完全對稱吊飾頂座 (274,99,85/88 copper_chain cap，下接 rod 與統一之 copper_pendant_loop[rotation=0]，等高 y=97..99)'),
        'labyLamp01b': ('已做', '8 盞壁燈 (labyrinth_capsule_lamp 北4南4)'),
        'labyLamp01c': ('已做（替代）', '(294,94,85) 為平地 sky_paving，(294,95,85) 為直立替代燈 labyrinth_capsule_lamp[facing=south]；兩層石座 trim 存於鄰格 (295,95,85) part=52980 延伸至 x=294.04..294.96；缺橫放模型記 needs_models'),
        'labyPlortDoor_frame': ('已做', '2 座雙層圓拱直邊 Plort 門框 (x=272 FinalDoor, x=285 中門)'),
        'labyPlortDoor_frame_decals': ('合併', '併入 2 座 Plort 門框石階線腳'),
        'laby_grateLava01': ('已做（雙層替代）', '受限既有 bronze 網格限制採雙層窗槽：z=97 放 brass_ring_d3 (y=99..101)，z=98 放 3 根通頂 copper_chain[piece=rod] (y=95..101 接地接頂)，z=99 單層 dome_glass，z=100 密封岩漿井；5 直條＋雙弧版記 needs_models'),
        'laby_grateLava_ornate01': ('已做（純青銅替代）', '未用 d2+小環（因 d2 2x2 全滿無中洞會撞毀壁燈，且 pendant_loop 固定 z=0.4375..0.5625 與 d2 脫節 0.204 格）；改於平牆 z=85/88 放 labyrinth_brass_ring_d3 正中套壁燈，記 needs_models'),
        'labyrinthFountain01C_LOD0': ('已做', '半圓 3 層階梯石雕噴泉盆 (arc_nc 非共面 wall60..90)'),
        'lavaVolumeCylinder (4)': ('已做', '沉 1 格靜止熔岩池 3 格 (y=94, z=96) + 封死垂直熔岩井 24 格 (y=94..101, z=100)'),
        'model_journalDevice': ('機關不進 NBT', '實物位於 [282.48, 95.16, 94.03]；留地面石環基座並寫入 mechs / needs_models'),
        'nodeSlimeShadow': ('非建築物略過', '暗影史萊姆生成節點（非建築）'),
        'objLabyrinthPlortDoor_door_mesh': ('機關不進 NBT', '2 扇門板各含 2 primitives；寫入 mechs.json'),
        'ruinBlock01': ('已做', '南窗兩側厚實 3 段石柱 x=280/284, z=97 (copper_trim wall70..90)'),
        'ruinBlock01_trim': ('合併', '併入南窗兩側石柱線腳'),
        'ruinWall01': ('部分被牆蓋住／已做', '上方 (2) 做出壁龕北側缺角石楣；左右 (0)/(1) 完全被南走廊外牆與地板蓋住，無可見面'),
        'ruinWall01_trim': ('合併', '併入 ruinWall01 浮雕'),
        'ruinWall04': ('已做', '壁龕東西兩側破牆（GLB 頂點實測高低輪廓，階梯缺角浮雕不擋走道）'),
        'ruinWall04_trim': ('合併', '併入 ruinWall04 破牆頂緣石階'),
    }
    table = []
    for mesh_nm, cnt in sorted(counts.items()):
        assert mesh_nm in MAP, ('unmapped mesh in parts.json!', mesh_nm)
        status, note = MAP[mesh_nm]
        table.append({'mesh': mesh_nm, 'sr2_count': cnt, 'status': status, 'detail': note})
    covered = sum(r['sr2_count'] for r in table)
    assert covered == len(raw_parts), (covered, len(raw_parts))
    return table, covered


def build_mechs(trim_info, parts_table, parts_covered):
    trim_str = (f'{trim_info[0]}..{trim_info[1]}（本棟實際引用 {trim_info[2]} 個新 part；BASE_TRIM_COUNT={BASE_TRIM_COUNT}）'
                if trim_info else f'無（未超過 BASE_TRIM_COUNT={BASE_TRIM_COUNT}）')
    vis_95, vis_96, vis_975 = DOOR_METRICS['visual_inner_y95'], DOOR_METRICS['visual_inner_y96'], DOOR_METRICS['visual_inner_y97_5']
    return {
        'notes': [
            '本棟為熔岩區第 3 棟樣本第 2.3 版（v6.3，依獨立驗證報告 lava_plort_hall_v2_r3.md 完成最後 2 項畫面收尾）：Plort 門走廊 cellPlortDoorHallway（70% 比例）。',
            '本機錄影 C:\\Users\\hoeyl\\Videos\\螢幕錄製內容\\ 在 sandbox 權限下無法讀取內容，標記「SR2 無對應畫面／材質推測」，採用迷宮標準淡青銅 families（bronze / bronze_kit）。',
            f'copper_trim 基準維持 d6b94e373 的 {BASE_TRIM_COUNT} 筆絕不動；本次新增編號範圍：{trim_str}（僅 #wall60..100 石材，0 溫室橘、0 金黃銅）。',
            '已徹底移除全部 4 塊 labyrinth_sky_copper_band（NBT 中 count == 0）。',
            '7 道 WallAngle_Arch_extended 內縮階梯門形框：淨寬 3.14（≥3）、兩側肩膀淨高 3.12、中央淨高 3.66（≥3），單一連續過樑無 z=87.0 中縫，上方實心封滿至拱頂；避讓門框縮薄段：F1_west=0.70（SR2 2.83）、F3_midW=1.14（1.33）、F4_midE=0.72（1.32）、F7_east=1.08（1.27）。',
            f'兩扇 Plort 門框（圓拱加直邊保留）：方塊淨寬 4，實物 AABB 視覺內徑 y=95 為 {vis_95}、y=96 為 {vis_96}、y=97.5 為 {vis_975} 格。',
            '南熔岩窗（laby_grateLava01）雙層窗槽：z=97 放 brass_ring_d3 (y=99..101，外石拱放大收邊無黑角)，z=98 放 3 根通頂 copper_chain[piece=rod] (y=95..101 底插 y=94 窗台、頂插 y=102 石拱頂，零懸空)，z=99 單層 dome_glass，z=100 密封 24 格岩漿井，z=101 背牆 dark_brick，z=102 外殼 ss_cave_rock。',
            '西側兩座青銅花窗（laby_grateLava_ornate01）：因 d2 為 2x2 全滿無中洞會撞毀壁燈，且 pendant_loop Z 固定 0.4375..0.5625 與 d2 脫節 0.204 格，故改於平牆 z=85/88 放置 labyrinth_brass_ring_d3 正中套壁燈 (277,97,85/88)；註記 bronze 與 bronze_kit 官方核可色票同框色差待實機確認。',
            '西側兩座吊飾完全對稱：(274,97,85) 與 (274,97,88) 皆使用 mcslime:labyrinth_copper_pendant_loop[rotation=0]（上接 copper_chain rod 與 cap）。',
            '地上燈 labyLamp01c：(294,94,85) 為平地 labyrinth_sky_paving，(294,95,85) 為直立替代燈 labyrinth_capsule_lamp[facing=south]；兩層石座 trim 實際存放於鄰格 (295,95,85) 並延伸至 x=294.04..294.96（距燈座 south 面 ≥0.0469 格）。',
            '精確 3D 多邊形裁剪自動共面檢查 check_coplanar()：trim-vs-solid == 0、trim-vs-trim 異材質 == 0、trim-vs-trim 同材質 == 0（三類全數強制 assert == 0）。',
            f'parts_complete_table 由 lava_plort_hall_parts.json 逐列自動產生：覆蓋 {parts_covered}/{parts_covered} 筆（100% 零遺漏）。',
            '尚未放進地圖（ON_THE_MAP 保持空的）。',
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
            'coplanar_trim_solid': COPLANAR_COUNTS['trim_solid'],
            'coplanar_trim_trim_diff_tex': COPLANAR_COUNTS['trim_trim_diff_tex'],
            'coplanar_trim_trim_same_tex': COPLANAR_COUNTS['trim_trim_same_tex'],
            'parts_json_coverage': f'{parts_covered}/{parts_covered}',
            'door_aabb_widths': DOOR_METRICS,
        },
        'parts_complete_table': parts_table,
        'interfaces': [
            {'to': 'cellMainEntranceCorridor (2)', 'at': [303, 95, 87], 'width': 4, 'foot_y': 95, 'note': '東端門屬第 2 棟，本棟保持 x=303 z=85..88 敞開'},
            {'to': 'cellLavaPrismaMainRoom (4)', 'at': [272, 95, 87], 'width': 4, 'visual_inner_y95': vis_95, 'foot_y': 95, 'note': f'FinalDoor 方塊淨寬 4，AABB 內徑 y=95={vis_95}、y=97.5={vis_975}'},
        ],
        'mechs': [
            {
                'id': 'lava_plort_door_mid',
                'kind': 'plort_door_small',
                'at': [285, 95, 87],
                'facing': 'east_west',
                'width': 4,
                'visual_inner_y95': vis_95,
                'visual_inner_y96': vis_96,
                'visual_inner_y97_5': vis_975,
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
                'visual_inner_y95': vis_95,
                'visual_inner_y96': vis_96,
                'visual_inner_y97_5': vis_975,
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
            'labyLamp01c（橫放地上迷宮燈，目前於 (294,95,85) 以 labyrinth_capsule_lamp 置於石座 trim 替代）',
            'laby_grateLava01（5 直條＋雙弧青銅熔岩格柵窗；受限無 copper_trim bronze 槽且 chain 與 d3 網格脫節，目前採雙層 z=97 d3 + z=98 通頂 copper_chain 替代，若未來核准 bronze 槽可升級一體版）',
            'laby_grateLava_ornate01（2x3 豎長雙環雕花青銅花窗；受限 d2 無中洞與 pendant_loop 脫節，目前以平牆純青銅 brass_ring_d3 替代，若未來核准 bronze 槽可升級一體版）',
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
    ensure_trim_crlf_and_write(old_trim_count)
    check_coplanar()
    measure_door_aabbs()
    trim_info = scan_new_trim_ids()
    parts_table, parts_covered = build_parts_complete_table()
    print('conflicts:', dict(CONFLICTS))
    print('log:', dict(log))
    print('door_metrics:', DOOR_METRICS)
    print('trim_info:', trim_info)
    print(f'parts_complete_table coverage: {parts_covered}/97')
    kit.write(NAME, build_mechs(trim_info, parts_table, parts_covered))


if __name__ == '__main__':
    main()
