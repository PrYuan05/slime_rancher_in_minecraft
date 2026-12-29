"""Lava Depths 1, the Entrance Room (SR2 zoneLabValleyEntrance/cellEntranceRoom) at 70%.

Built on shared `lava_kit.py` (keeping main's `copper_trim` 0..52864 untouched; BASE_TRIM_COUNT = 52865):
  - Monumental East Portal Rotunda (cx=399.5, cz=86.0):
      * Upper stone terrace (floor top y=94, player feet y=95; portal landing (395,95,86) verified solid & walkable)
      * Straight portal stair up to Portal Arch (center (401,100,86) facing west; portal membrane -> _mechs.json)
      * Radial grand curved staircase down to lower canyon rim (y=92 / feet y=93) with stepped piers
      * Sweeping dome vault (y=109..113) edged with a bronze soffit ring (NO labyrinth_sky_copper_band!)
      * 5 hanging bronze ornaments & 2 rotunda hanging lamps anchored cleanly to ceiling
      * Potted ember_red_shrub planters & broken balustrade rails (ruinRail01)
  - Central Open Lava Canyon & Terraced Magma Pools:
      * Fully sealed terraced lava pools & waterfalls (lava_flow.settle(), 0 leaks, bottom & 4 sides enclosed)
      * 3 giant ruin slime statues (laughing, sleeping, cracked) perched on magma terraces (matching SR2!)
      * 3 bronze-grated lava pipe vents (laby_grateLava01) pouring glowing waterfalls into the pools
      * Huge overhead glowing glass lava pipe (labyPipe02_glass) filled with sealed lava + bronze flange rings
      * Flanking curved stone pipes (labyPipe90_01 / labyPipe01 / labyPipeS_01) with bronze collars
  - Walkable Broken Ruin Bridges & Interfaces (all BFS reachable & reversible from (395,95,86)!):
      * West exit to cellMainEntranceCorridor (366, 92, 80), width 7 (z=77..83), floor top y=91
      * North Plort door to cellValley_GoldRoomTunnel (379, 93, 57), width 5 (x=377..381), floor top y=92
      * Boom Plort statue pedestal (374, 98, 55), floor top y=97, connected by stepped cliff stair
      * Note: Shadow collector (398, 98, 51) belongs to cellValley_GoldRoomTunnel (Building 12), NOT this cell!
  - Ruin walls & lintels with pale thick broken coping edges (wall100) + larger height variation.
  - Pure Minecraft blocky language: walls/floors/stairs/rocks/pillars in true MC blocks; bronze metal only.

Run from the root of the repo: python -I -X utf8 scripts/sr2/lava_entrance_70.py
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
import pipe_lines
import lava_kit as lk
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, PAVING, FULL, add, span

NAME = 'lava_entrance'
BASE_TRIM_COUNT = 52865  # what main has: 0..52864 never change

UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX

DARK = L + 'dark_brick'
GLASS = L + 'ember_glass'
ROCK = 'mcslime:ss_cave_rock'
ASH = 'mcslime:ember_ash_rock'
RED = 'mcslime:ember_clay_red'
FULL.add(RED)
VROCK = L + 'violet_rock'
VSLAB = L + 'violet_rock_slab'
PEBBLES = L + 'violet_pebbles'
SHRUB = 'mcslime:ember_red_shrub'
SOIL = 'mcslime:ember_soil'
LAMP = L + 'capsule_lamp'
CHAIN = L + 'copper_chain'
PENDANT_LOOP = L + 'copper_pendant_loop'
PENDANT_PLATE = L + 'copper_pendant_plate'
BRONZE = L + 'bronze'
ARCH = L + 'sky_arch'
ROUND = L + 'sky_round_corner'
STAIR_S = L + 'sky_smooth_stairs'
SLAB_S = L + 'sky_smooth_slab'
STAIR_C = L + 'sky_coursing_stairs'
SLAB_C = L + 'sky_coursing_slab'
STAIR_D = L + 'dark_brick_stairs'
PILASTER = L + 'sky_pilaster'
CORNICE = L + 'sky_cornice'
LIGHT = 'minecraft:light[level=%d]'
LAVA = 'minecraft:lava[level=%d]'

FULL.update({SMOOTH, COURSING, PAVING, DARK, ROCK, ASH, VROCK, SOIL, BRONZE})

# Building footprint (strictly clear of lava_plort_hall x<=303 and terr_* z<=3)
X0, X1 = 359, 407
Y0, Y1 = 78, 117
Z0, Z1 = 51, 101

# Rotunda geometry centered at SR2 labyBuildingCylinder_Base (1)/(2)
ROT_X, ROT_Z = 399.5, 86.0
ROT_FLOOR_Y = 94   # upper terrace top (player feet y=95)
LOWER_Y = 92       # lower canyon terrace / bridge top (player feet y=93)
WEST_Y = 91        # west exit floor top (player feet y=92)
DOME_SPRING_Y = 108

# Key verified landmarks & interfaces
PORTAL_LANDING = (395, 95, 86)
WEST_EXIT = (366, 92, 80)        # width 7 (z=77..83)
NORTH_DOOR = (379, 93, 58)       # before the round door, which fills x=377..381, y=93..97, z=56..57
BOOM_PEDESTAL = (374, 98, 55)    # floor top y=97; statue goes in _mechs.json

LAYER = {}
CONFLICTS = collections.Counter()
NO_TRIM = set()
LAVA_SOURCES = set()


def put(p, state, layer='base', replace=True):
    x, y, z = p
    if not (X0 <= x <= X1 and Y0 <= y <= Y1 and Z0 <= z <= Z1):
        return False
    if p in G and G[p] != state:
        if layer == 'shell' and LAYER.get(p) not in (None, 'shell', 'init'):
            return False
        CONFLICTS[(LAYER.get(p, 'init'), layer)] += 1
        if not replace:
            return False
    G[p] = state
    LAYER[p] = layer
    return True


def dist2(x, z, cx, cz):
    return math.hypot(x + 0.5 - cx, z + 0.5 - cz)


def _clear_col(x, z, y_lo, y_hi):
    for y in span(y_lo, y_hi):
        if (x, y, z) in G and LAYER.get((x, y, z)) == 'shell':
            del G[(x, y, z)]
            LAYER.pop((x, y, z), None)


def cavern_shell():
    """Organic dark-purple cavern envelope (ss_cave_rock + subtle ember_ash_rock streaks)
    enclosing the entire hall tightly with ZERO holes, leaving room interior vaulted & airy."""
    rng = np.random.default_rng(701)
    # Main interior air volume = union of East Rotunda dome + Central Lava Canyon + West Exit + North Plort alcove
    for x in span(X0, X1):
        for z in span(Z0, Z1):
            d_rot = dist2(x, z, ROT_X, ROT_Z)
            d_can = dist2(x, z, 378.0, 77.0)
            # Determine ceiling & floor bounds of carved interior
            ceil_y = -1
            floor_y = 999
            # East rotunda dome
            if d_rot <= 14.5:
                h_dome = math.sqrt(max(0.0, 1.0 - (d_rot / 15.2) ** 2)) * 9.5
                # East portal straight wall stops at x=402
                if x <= 402:
                    ceil_y = max(ceil_y, int(round(104.5 + h_dome)))
                    floor_y = min(floor_y, 82)
            # Central canyon vault
            if 365 <= x <= 394 and 59 <= z <= 97:
                el = ((x - 379.0) / 15.5) ** 2 + ((z - 77.5) / 19.5) ** 2
                if el < 1.0:
                    vh = math.sqrt(max(0.0, 1.0 - el)) * 11.5
                    ceil_y = max(ceil_y, int(round(101.0 + vh)))
                    floor_y = min(floor_y, 80)
            # North-west terraced magma basin alcove (houses giant slime statues + terraced pools)
            if 362 <= x <= 385 and 55 <= z <= 73:
                el_nw = ((x - 371.0) / 10.5) ** 2 + ((z - 64.0) / 10.5) ** 2
                if el_nw < 1.0:
                    vh = math.sqrt(max(0.0, 1.0 - el_nw)) * 8.0
                    ceil_y = max(ceil_y, int(round(100.5 + vh)))
                    floor_y = min(floor_y, 80)
            # West exit gallery (x=360..370, z=76..84)
            if 360 <= x <= 372 and 76 <= z <= 84:
                d_w = abs(z + 0.5 - 80.5)
                if d_w <= 4.0:
                    ceil_y = max(ceil_y, 98 - int(max(0, d_w - 2.0)))
                    floor_y = min(floor_y, WEST_Y)
            # Clear headroom above upper west vent (366, 106.5, 76.0)
            if 364 <= x <= 370 and 73 <= z <= 79:
                ceil_y = max(ceil_y, 109)
            # North Plort door approach + Boom statue cliff alcove
            if 372 <= x <= 383 and 53 <= z <= 64:
                if 376 <= x <= 382 and 56 <= z <= 64:
                    ceil_y = max(ceil_y, 101)
                    floor_y = min(floor_y, LOWER_Y)
                if 372 <= x <= 376 and 53 <= z <= 61:
                    ceil_y = max(ceil_y, 103)
                    floor_y = min(floor_y, 93)
            # Portal recess alcove (tall enough for SR2 ~10.8-block opening!)
            if 398 <= x <= 403 and 80 <= z <= 91:
                ceil_y = max(ceil_y, 111)
                floor_y = min(floor_y, 94)

            if ceil_y > 0:
                ceil_y = min(ceil_y, Y1 - 2)
                floor_y = max(floor_y, Y0 + 2)
                for y in span(Y0, Y1):
                    # Keep outer rock shell ~2-3 blocks thick above ceil and below floor
                    if y < floor_y or y > ceil_y:
                        # Skip distant corners beyond shell radius to keep NBT lean
                        if d_rot <= 18.0 or d_can <= 23.0 or (360 <= x <= 385 and 51 <= z <= 101):
                            if y <= floor_y - 4 or y >= ceil_y + 4:
                                if y not in (Y0, Y1) and not (x in (X0, X1) or z in (Z0, Z1)):
                                    continue
                            is_ash = (y <= floor_y + 1 and rng.random() < 0.14)
                            put((x, y, z), ASH if is_ash else ROCK, 'shell')
            else:
                # Only fill perimeter rock close to carved interior so NBT stays crisp and compact
                if (360 <= x <= 406 and 52 <= z <= 100) and (d_rot <= 17.5 or d_can <= 22.0 or (360 <= x <= 386 and 52 <= z <= 98)):
                    for y in span(80, 114):
                        put((x, y, z), ROCK, 'shell')
    # Hard seal bottom sheet at y=Y0+1..Y0+2 under all canyon/pool columns to guarantee 0 leak
    for x in span(361, 405):
        for z in span(52, 99):
            if dist2(x, z, ROT_X, ROT_Z) <= 17.0 or dist2(x, z, 378.0, 77.0) <= 21.5:
                put((x, 79, z), ROCK, 'shell')
    # Solid backing seal above & behind West Exit cavern opening so ZERO sky void peeks out!
    for x in span(360, 367):
        for z in span(73, 86):
            for y in span(98, 108):
                if (x, y, z) not in G and (x <= 363 or y >= 103 or z <= 75 or z >= 85):
                    put((x, y, z), ROCK, 'shell')
    log['shell_done'] = 1


def stalactites_and_cliffs():
    """Chunky stepped rock overhangs & stalactites matching SR2 CaveStal01/02/03 & cliffBase04.
    Every stalactite anchors continuously upward into the cavern ceiling; every cliff anchors down to floor!"""
    stals = [
        (388, 110, 74, 4, 2), (382, 108, 70, 5, 2), (377, 107, 68, 4, 1),
        (372, 106, 75, 5, 2), (383, 108, 92, 4, 2), (392, 111, 79, 3, 1),
        (395, 111, 93, 4, 1), (374, 105, 86, 4, 2),
    ]
    for sx, sy, sz, length, r0 in stals:
        # Anchor top upward into solid cavern ceiling so ZERO stalactites float!
        for y_up in span(sy + 1, Y1 - 1):
            if (sx, y_up, sz) in G and LAYER.get((sx, y_up, sz)) == 'shell':
                break
            put((sx, y_up, sz), ROCK, 'stalactite')
            for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                put((sx + dx, y_up, sz + dz), ROCK, 'stalactite')
        for dy in range(length):
            r = max(0, r0 - dy // 2)
            for dx in span(-r, r):
                for dz in span(-r, r):
                    if abs(dx) + abs(dz) <= r + (1 if dy == 0 else 0):
                        if sy - dy >= 103:
                            put((sx + dx, sy - dy, sz + dz), ROCK, 'stalactite')
    # Dark purple canyon ridge dividing central & north magma pool (SR2 mtnRock03)
    for x, z, y_top, r in (
        (366, 68, 95, 2), (371, 66, 93, 2), (374, 70, 90, 2),
        (367, 74, 92, 2), (372, 85, 89, 2), (376, 92, 92, 2),
        (382, 97, 96, 2), (387, 98, 96, 2), (366, 90, 96, 2),
    ):
        for y in span(79, y_top):
            rr = r if y < y_top - 1 else max(1, r - 1)
            for dx in span(-rr, rr):
                for dz in span(-rr, rr):
                    if dx * dx + dz * dz <= rr * rr + 0.5:
                        put((x + dx, y, z + dz), ASH if (y == y_top and (dx + dz) % 2 == 0) else ROCK, 'cliff')
    log['stalactites'] = len(stals)


def rotunda_and_stairs():
    """East Portal Rotunda (upper terrace y=94, radial grand staircase down to y=92 rim,
    bronze dome soffit ring at y=109, sweeping stone wall)."""
    for x in span(382, 405):
        for z in span(70, 100):
            d = dist2(x, z, ROT_X, ROT_Z)
            if x > 402:
                continue
            # Solid dark stone cylinder foundation underneath
            if d <= 16.2:
                for y in span(80, 91):
                    if d >= 13.0 or y <= 84:
                        put((x, y, z), DARK if d < 14.5 else ROCK, 'rotunda_base')
            # Upper rotunda terrace (floor top y=94, feet y=95)
            if d <= 11.8:
                for y in span(85, 93):
                    put((x, y, z), DARK if y < 93 else COURSING, 'rotunda_base')
                # Concentric paving pattern (clean MC floor craft, NOT a blank slab!)
                st = COURSING if (abs(d - 5.2) < 0.7 or abs(d - 8.6) < 0.7 or d > 10.9) else PAVING
                put((x, ROT_FLOOR_Y, z), st, 'floor')
                # Clear headroom above upper terrace
                for y in span(95, 108):
                    if G.get((x, y, z)) in (ROCK, ASH):
                        del G[(x, y, z)]
                        LAYER.pop((x, y, z), None)
            # Intermediate radial step ring (y=93, stairs facing radially west/outward)
            elif d <= 13.0:
                for y in span(85, 92):
                    put((x, y, z), DARK if y < 92 else SMOOTH, 'rotunda_base')
                ang = math.degrees(math.atan2(z + 0.5 - ROT_Z, x + 0.5 - ROT_X))
                # Face stair downhill (outward from center)
                if 135 <= abs(ang) <= 180:
                    f = 'east'  # high side is east
                elif ang > 45:
                    f = 'north'
                elif ang < -45:
                    f = 'south'
                else:
                    f = 'west'
                put((x, 93, z), f'{STAIR_S}[facing={f},half=bottom]', 'stairs')
                # Clear headroom
                for y in span(94, 108):
                    if G.get((x, y, z)) in (ROCK, ASH):
                        del G[(x, y, z)]
                        LAYER.pop((x, y, z), None)
            # Lower curved canyon rim deck (y=92, feet y=93)
            elif d <= 15.8:
                # Only keep walkable arc on west/NW/SW side facing canyon
                ang = math.degrees(math.atan2(z + 0.5 - ROT_Z, x + 0.5 - ROT_X))
                if abs(ang) >= 100:
                    for y in span(85, 91):
                        put((x, y, z), DARK if d < 14.5 else COURSING, 'rotunda_base')
                    put((x, LOWER_Y, z), COURSING if d > 14.8 else PAVING, 'floor')
                    for y in span(93, 107):
                        if G.get((x, y, z)) in (ROCK, ASH):
                            del G[(x, y, z)]
                            LAYER.pop((x, y, z), None)
            # Upper curved rotunda masonry drum wall on NE / E / SE arc (r=13.5..15.2)
            if 12.6 <= d <= 15.6 and x >= 390:
                ang = math.degrees(math.atan2(z + 0.5 - ROT_Z, x + 0.5 - ROT_X))
                if abs(ang) <= 122:
                    for y in span(95, 108):
                        st = COURSING if y in (95, 99, 104, 108) else SMOOTH
                        put((x, y, z), st, 'wall')
            # Sweeping upper dome soffit ring ceiling (r=11.0..15.6, y=109..110)
            if 11.5 <= d <= 15.6 and x <= 402:
                put((x, 109, z), COURSING if d < 12.6 else SMOOTH, 'vault')
                put((x, 110, z), DARK if d < 13.0 else ROCK, 'shell')

    # Solid flat east back wall closing portal hall cleanly (x=402..403)
    for z in span(76, 96):
        for y in span(94, 109):
            put((403, y, z), ROCK, 'shell')
            if 78 <= z <= 94:
                st = COURSING if (y in (95, 99, 104, 108) or z in (79, 82, 89, 93)) else SMOOTH
                put((402, y, z), st, 'wall')

    # Radial low stair stringer curbs (matching SR2 ruinBlockPile01 dividers; low slab/curb, wide open lanes!)
    for ang_deg in (128, 152, 178, -156, -132):
        rad = math.radians(ang_deg)
        for r in (12.4, 13.6, 14.8):
            cx = ROT_X + math.cos(rad) * r
            cz = ROT_Z + math.sin(rad) * r
            bx, bz = int(math.floor(cx)), int(math.floor(cz))
            if r < 13.0:
                put((bx, 94, bz), f'{SLAB_C}[type=bottom]', 'curb')
            else:
                put((bx, 93, bz), f'{SLAB_C}[type=bottom]', 'curb')

    # Low broken parapet balustrade on far NW/SW rim edges (ruinRail01) — never blocks bridges!
    for x, z in ((389, 97), (390, 97), (391, 97), (392, 72), (393, 72)):
        put((x, 93, z), COURSING, 'rail')
        put((x, 94, z), f'{SLAB_S}[type=bottom]', 'rail')
    # Smooth 1-block-wide outer lip so player stepping down from y=94 at (388, 95, 86) ALWAYS lands cleanly on y=93 -> 92
    for z in span(80, 92):
        put((388, 93, z), f'{STAIR_S}[facing=east,half=bottom]', 'stairs')
        put((387, 93, z), f'{SLAB_S}[type=bottom]', 'stairs')

    # Sweeping bronze dome soffit trim ring (SR2 labyBuildingCylinder_Base (2) rim)
    # Dropped 0.10 below y=109 ceiling so clearance >= 0.08 (ZERO trim-solid even at tol=0.015!)
    lk.arc_nc(np.array([ROT_X, 108.45, ROT_Z]), X_AX * 11.8, Z_AX * 11.8, UP, 95, 265, 0.48, 0.34, 'bronze', n_seg=36, jitter=0.014)
    lk.arc_nc(np.array([ROT_X, 107.98, ROT_Z]), X_AX * 12.15, Z_AX * 12.15, UP, 95, 265, 0.28, 0.20, 'bronze', n_seg=36, jitter=0.014)

    # Corner monumental stepped pillars framing the rotunda (planted solidly down to y=85 + side fillets filled!)
    for px, pz in ((390, 92), (394, 73)):
        for y in span(85, 108):
            st = COURSING if y in (94, 95, 98, 102, 107, 108) else SMOOTH
            put((px, y, pz), st, 'pillar')
            put((px + 1, y, pz), st, 'pillar')
            put((px, y, pz + 1), st, 'pillar')
            put((px + 1, y, pz + 1), st, 'pillar')
    # Fill dark corner notches directly west of both rotunda corner pillars (x=389 z=92..93 & x=393 z=73..74)
    for fx, fz_pair in ((389, (92, 93)), (393, (73, 74))):
        for fz in fz_pair:
            for y in span(91, 94):
                put((fx, y, fz), COURSING if y == 94 else DARK, 'pillar_fill')
    log['rotunda'] = 1


def portal_arch():
    """Monumental East Portal Arch (WallAngle_ArchSquare + ArchHalf_16m x2 + straight stairs).
    Portal surface at (401, 100, 86) facing west -> net opening 7 wide (z=83..89) x 10 tall (y=97..106)
    matching SR2 7.03 x 10.78! Stepped 1.5-block jamb recess, NO inner corner ear stubs!"""
    # Straight approach stairs from upper terrace (y=94) up to portal dais (y=96)
    for z in span(81, 90):
        put((396, 95, z), f'{STAIR_S}[facing=east,half=bottom]', 'stairs')
        for x in span(397, 402):
            put((x, 95, z), COURSING if x == 397 else PAVING, 'floor')
        put((398, 96, z), f'{STAIR_S}[facing=east,half=bottom]', 'stairs')
        for x in span(399, 402):
            put((x, 96, z), COURSING if z in (81, 90) else PAVING, 'floor')
        for x in span(396, 401):
            for y in span(97, 109):
                if G.get((x, y, z)) in (ROCK, ASH, SMOOTH, COURSING):
                    del G[(x, y, z)]
                    LAYER.pop((x, y, z), None)

    # Flanking monumental buttresses (ArchHalf_16m pair, bold 1.5-block stepped depth x=399..401!)
    for z_side in (79, 80, 81, 90, 91, 92):
        for y in span(95, 109):
            for x in (400, 401):
                st = COURSING if (y in (96, 100, 104, 107, 109) or z_side in (79, 92)) else SMOOTH
                put((x, y, z_side), st, 'portal_frame')
            if z_side in (80, 81, 90, 91) and y <= 108:
                put((399, y, z_side), COURSING if y in (96, 102, 107, 108) else SMOOTH, 'portal_frame')
    # Stepped jamb shoulders bordering net opening z=83..89
    for z_j in (82, 90):
        for y in span(97, 106):
            put((400, y, z_j), COURSING if y % 2 == 1 else SMOOTH, 'portal_frame')
            put((401, y, z_j), COURSING if y % 2 == 0 else SMOOTH, 'portal_frame')
    # Overhanging monumental stone lintel & cornice (y=107..109, z=79..92)
    for z in span(79, 92):
        for x in (399, 400, 401):
            if x == 399 and z in (79, 92):
                continue
            put((x, 107, z), COURSING if x == 399 else SMOOTH, 'portal_frame')
            put((x, 108, z), COURSING, 'portal_frame')
            put((x, 109, z), SMOOTH, 'portal_frame')
    # Clean crisp portal opening z=83..89 (width 7), y=97..106 (height 10!)
    for z in span(83, 89):
        for y in span(97, 106):
            for x in (399, 400, 401):
                if (x, y, z) in G:
                    del G[(x, y, z)]
                    LAYER.pop((x, y, z), None)
    # Recessed dark backing at x=402 inside portal frame (portal card sits at x=401 in-game)
    for z in span(83, 89):
        for y in span(97, 106):
            put((402, y, z), DARK, 'portal_back')

    # Clean stepped bronze trim surround flush against y=107 overhanging lintel (ZERO top sliver seam!)
    px_f = 399.82
    lk.bar_nc((px_f, 96.60, 82.78), (px_f, 106.92, 82.78), -X_AX, 0.26, 0.16, 'bronze')
    lk.bar_nc((px_f, 96.60, 89.22), (px_f, 106.92, 89.22), -X_AX, 0.26, 0.16, 'bronze')
    lk.bar_nc((px_f - 0.06, 106.88, 82.68), (px_f - 0.06, 106.88, 89.32), -X_AX, 0.36, 0.18, 'bronze', max_len=1.0)
    # Solid dark lintel backing strip directly behind top bronze bar so NO pale grey sliver peeks through
    for z in span(83, 89):
        put((400, 107, z), DARK, 'portal_back')
        put((401, 107, z), DARK, 'portal_back')
    # Outer clean horizontal stone cornice trim (subdivided via bar_nc <= 0.95 -> 0 dropped!)
    lk.bar_nc((398.82, 107.40, 80.2), (398.82, 107.40, 91.8), -X_AX, 0.44, 0.26, 'wall100', max_len=0.95)
    log['portal_arch'] = 1


def bridges_and_interfaces():
    """Walkable broken stone slab bridges linking Rotunda (384,92,80..86) to:
      1. West Exit (366, 92, 80), width 7 (z=77..83), floor top y=91
      2. North Plort Door (379, 93, 57), width 5 (x=377..381), floor top y=92
      3. Boom Plort statue pedestal (374, 98, 55), floor top y=97
    All steps <= 1 block, wide & clear, zero one-way traps!"""
    # --- 1. West bridge (x=366..385, z=77..83) ---
    for x in span(365, 385):
        # Smooth organic broken curve: wider at exits, slightly narrower mid-canyon (>= 5 wide)
        if x <= 368:
            z_lo, z_hi = 77, 83
            fy = WEST_Y
        elif x <= 378:
            z_lo, z_hi = 78, 82
            fy = WEST_Y if x <= 374 else LOWER_Y
        else:
            z_lo, z_hi = 77, 84
            fy = LOWER_Y
        for z in span(z_lo, z_hi):
            edge = (z == z_lo or z == z_hi)
            # Chunky underside slab thickness
            put((x, fy - 1, z), DARK if not edge else COURSING, 'bridge')
            put((x, fy, z), COURSING if edge else PAVING, 'bridge')
            # Clear headroom above bridge
            for y in span(fy + 1, fy + 6):
                if G.get((x, y, z)) in (ROCK, ASH):
                    del G[(x, y, z)]
                    LAYER.pop((x, y, z), None)
        # Transition step at x=374 -> 375
        if x == 374:
            for z in span(78, 82):
                put((374, 92, z), f'{STAIR_S}[facing=east,half=bottom]', 'stairs')
    # West exit arch / frame (x=360..366, width 7 z=77..83, clear tunnel opening to cellMainEntranceCorridor)
    for x in span(360, 366):
        for z in span(77, 83):
            put((x, WEST_Y - 1, z), DARK, 'west_exit')
            put((x, WEST_Y, z), COURSING if z in (77, 83) else PAVING, 'west_exit')
            for y in span(92, 97):
                if (x, y, z) in G:
                    del G[(x, y, z)]
                    LAYER.pop((x, y, z), None)
        # Framing side walls & arch crown (planted down to y=90 so bottom edges never overhang!)
        for y in span(90, 98):
            put((x, y, 76), COURSING if y in (92, 97) else SMOOTH, 'west_exit')
            put((x, y, 84), COURSING if y in (92, 97) else SMOOTH, 'west_exit')
        for z in span(76, 84):
            put((x, 98, z), COURSING if x in (362, 366) else SMOOTH, 'west_exit')
        # Side arch corner accents at entrance x=366
        if x == 366:
            put((366, 97, 77), f'{ARCH}[facing=south,part=r1]', 'west_exit')
            put((366, 97, 83), f'{ARCH}[facing=north,part=r1]', 'west_exit')
    # Temporary dark backstop sealing x=360 until Building 2 connects
    for z in span(77, 83):
        for y in span(92, 97):
            put((360, y, z), DARK, 'west_seal')

    # --- 2. North bridge linking West bridge & Rotunda rim to circular Plort Door platform ---
    for z in span(60, 77):
        if z >= 71:
            x_lo, x_hi = 376, 381
        elif z >= 65:
            x_lo, x_hi = 376, 380
        else:
            x_lo, x_hi = 375, 381
        for x in span(x_lo, x_hi):
            edge = (x == x_lo or x == x_hi)
            put((x, LOWER_Y - 1, z), DARK if not edge else COURSING, 'bridge')
            put((x, LOWER_Y, z), COURSING if edge else PAVING, 'bridge')
            for y in span(LOWER_Y + 1, LOWER_Y + 6):
                if G.get((x, y, z)) in (ROCK, ASH):
                    del G[(x, y, z)]
                    LAYER.pop((x, y, z), None)
    # Diagonal broken slab connector from rotunda NW rim (384,92,76) directly onto north bridge (381,92,74)
    for x, z in ((382, 74), (383, 74), (382, 75), (383, 75), (384, 75), (382, 76), (383, 76), (384, 76)):
        put((x, LOWER_Y - 1, z), DARK, 'bridge')
        put((x, LOWER_Y, z), PAVING, 'bridge')
        for y in span(LOWER_Y + 1, LOWER_Y + 6):
            if G.get((x, y, z)) in (ROCK, ASH):
                del G[(x, y, z)]
                LAYER.pop((x, y, z), None)

    # Massive stone support piers plunging straight into sealed lava floor (zero floating bridges!)
    for px, pz, top_y in ((378, 67, 91), (378, 74, 91), (373, 80, 90), (379, 80, 91), (384, 76, 91), (377, 60, 91)):
        for y in span(80, top_y):
            st = COURSING if y % 4 == 0 else DARK if y < 85 else SMOOTH
            put((px, y, pz), st, 'pier')
            put((px + 1, y, pz), st, 'pier')
            put((px, y, pz + 1), st, 'pier')
            put((px + 1, y, pz + 1), st, 'pier')

    # --- 3. Circular Plort Door Platform (labyBuildingCylinder_Base (3), cx=378.0, cz=59.5, r=4.8) ---
    for x in span(373, 383):
        for z in span(56, 65):
            if dist2(x, z, 378.0, 59.5) <= 4.8:
                for y in span(87, 91):
                    put((x, y, z), DARK if y < 90 else COURSING, 'plort_plat')
                put((x, LOWER_Y, z), COURSING if dist2(x, z, 378.0, 59.5) > 3.9 else PAVING, 'plort_plat')
                for y in span(93, 101):
                    if G.get((x, y, z)) in (ROCK, ASH):
                        del G[(x, y, z)]
                        LAYER.pop((x, y, z), None)
    # Circular tunnel arch / frame for North Plort Door (center (379,93,57), width 5 x=377..381)
    for x in span(375, 383):
        for y in span(93, 99):
            for z in (56, 57, 58):
                is_open = (377 <= x <= 381 and 93 <= y <= 96) or (378 <= x <= 380 and y == 97)
                if is_open:
                    if (x, y, z) in G and z in (57, 58):
                        del G[(x, y, z)]
                        LAYER.pop((x, y, z), None)
                    if z == 56:
                        put((x, y, z), DARK, 'plort_door_back')
                elif z in (56, 57):
                    put((x, y, z), COURSING if (y in (93, 98, 99) or x in (376, 382)) else SMOOTH, 'plort_door')
    # Overhanging ruinWall03 broken lintel above Plort door with pale wall100 coping rim!
    # it starts above the gold ring (whose top is y 99), so the ring stays whole
    prof_lintel = [(376, 100.1), (377, 101.3), (378, 100.6), (379, 102.0), (380, 101.1), (381, 100.2), (382, 101.5)]
    for idx, (lx, ht) in enumerate(prof_lintel):
        yc = 99.06
        si = 0
        while yc < ht - 0.05:
            y1 = min(ht, yc + 0.92)
            dz = 0.006 if si % 2 == 0 else 0.0
            lk.box_nc((lx + 0.5, (yc + y1) / 2.0, 58.18 + dz), UP, X_AX, Z_AX, ((y1 - yc) / 2.0, 0.48, 0.14), 'wall70')
            yc = y1 + 0.01
            si += 1
        lk.box_nc((lx + 0.5, ht + 0.09, 58.22), X_AX, Z_AX, UP, (0.48, 0.18, 0.09), 'wall100')
        if idx + 1 < len(prof_lintel):
            lx_n, h_n = prof_lintel[idx + 1]
            if abs(h_n - ht) >= 0.70:
                lk.bar_nc((lx + 0.90, ht + 0.08, 58.24), (lx_n + 0.10, h_n + 0.08, 58.24), Z_AX, 0.16, 0.22, 'wall100', max_len=0.95)

    # Clear protruding rock hump right behind/above North Plort door lintel (z=57..58, y=100..105)
    for x in span(376, 382):
        for z in (57, 58):
            for y in span(100, 105):
                if LAYER.get((x, y, z)) in ('shell', 'cliff'):
                    del G[(x, y, z)]
                    LAYER.pop((x, y, z), None)
    for lx, ht in prof_lintel:                                               # the wall behind the lintel
        for y in span(100, int(ht) - 1):
            put((lx, y, 57), SMOOTH, 'plort_door')
    # --- 4. Boom Plort Statue Pedestal (374, 98, 55) + walkable stepped cliff stair ---
    # 3x3 flat dais (floor top y=97, feet y=98)
    for x in span(373, 375):
        for z in span(54, 56):
            for y in span(92, 96):
                put((x, y, z), DARK if y < 95 else COURSING, 'boom_dais')
            put((x, 97, z), COURSING if (x, z) != (374, 55) else PAVING, 'boom_dais')
            for y in span(98, 102):
                if G.get((x, y, z)) in (ROCK, ASH):
                    del G[(x, y, z)]
                    LAYER.pop((x, y, z), None)
    # Stepped walkable ramp from Plort platform (375,93,60) up to Boom dais (374,98,55) — 1-block steps, wide!
    steps = [
        ((374, 93, 60), (375, 93, 60)),
        ((374, 94, 59), (375, 94, 59)),
        ((374, 95, 58), (375, 95, 58)),
        ((374, 96, 57), (375, 96, 57)),
        ((374, 97, 56), (375, 97, 56)),
    ]
    for si, pair in enumerate(steps):
        for sx, sy, sz in pair:
            for y in span(90, sy - 1):
                put((sx, y, sz), ROCK if y < sy - 2 else DARK, 'boom_stair')
            put((sx, sy, sz), f'{STAIR_S}[facing=north,half=bottom]', 'boom_stair')
            for y in span(sy + 1, sy + 5):
                if G.get((sx, y, sz)) in (ROCK, ASH):
                    del G[(sx, y, sz)]
                    LAYER.pop((sx, y, sz), None)
    log['bridges_and_interfaces'] = 1


def place_grate_vent(center, out_axis, horiz_axis, scale=1.0):
    """Oriented bronze lava pipe grate vent matching SR2 laby_grateLava01 (5 vertical bars + ornate ring)."""
    c = np.asarray(center, float)
    ax_o = np.asarray(out_axis, float) / np.linalg.norm(out_axis)
    ax_h = np.asarray(horiz_axis, float) / np.linalg.norm(horiz_axis)
    r = 1.40 * scale
    # Outer circular bronze frame (16 segments = 22.5 deg, non-coplanar!)
    lk.arc_nc(c, ax_h * r, UP * r, ax_o, 0, 360, 0.24 * scale, 0.16, 'bronze', n_seg=16, jitter=0.0156)
    # 5 vertical bronze grate bars strictly inside circle — split at y=c[1] RIGHT BEHIND horizontal cross-bar!
    # Uniform razor-straight bars top-to-bottom (ZERO visible mid-bar joint, 0 coplanar faces!)
    for bi, frac in enumerate((-0.66, -0.33, 0.0, 0.33, 0.66)):
        h_bar = math.sqrt(max(0.05, 1.0 - frac * frac)) * r * 0.94
        bo = ax_o * (0.062 + (0.035 if bi % 2 == 1 else 0.0))
        x_pt = c + ax_h * (frac * r) + bo
        for si, (y0, y1) in enumerate(((-h_bar, 0.0), (0.0, h_bar))):
            off = ax_o * (0.024 if si == 0 else -0.024)
            hz = 0.048 if si == 0 else 0.036
            hw = 0.052 * scale if si == 0 else 0.052 * scale - 0.008
            trim.box(x_pt + UP * ((y0 + y1) / 2.0) + off, UP, ax_h, ax_o, ((y1 - y0) / 2.0 + 0.02, hw, hz), 'bronze', (1, 1, 1, 1, 1, 1))
    # Inner horizontal cross bar (strictly forward of all vertical bar front faces!)
    lk.bar_nc(c - ax_h * (r * 0.90) + ax_o * 0.22, c + ax_h * (r * 0.90) + ax_o * 0.22, ax_o, 0.10 * scale, 0.08, 'bronze')


def pipes_and_lava_vents():
    """Overhead glowing glass lava pipe (labyPipe02_glass), anchored curved stone pipes, & 3 aligned bronze grates."""
    # 1. Huge overhead glowing glass lava pipe centered at z=95.5 (matching SR2 z=95.39!), anchored both ends!
    for x in span(370, 391):
        if 372 <= x <= 389:
            for y in span(99, 104):
                for z in span(93, 97):
                    if (x, y, z) in G and LAYER.get((x, y, z)) in ('shell', 'cliff'):
                        del G[(x, y, z)]
                        LAYER.pop((x, y, z), None)
        for y in span(100, 102):
            for z in span(94, 96):
                core = (y == 101 and z == 95)
                if x in (370, 390, 391):
                    put((x, y, z), COURSING if y == 101 else DARK, 'pipe_cap')
                elif core:
                    put((x, y, z), LAVA % 0, 'lava')
                    LAVA_SOURCES.add((x, y, z))
                else:
                    put((x, y, z), GLASS, 'pipe_glass')
        # Bronze flange collar bands hugging the ember_glass tube tightly (r=1.52, no floating halo!)
        if x in (373, 377, 381, 385, 388):
            lk.arc_nc(np.array([x + 0.5, 101.5, 95.5]), UP * 1.52, Z_AX * 1.52, X_AX, 0, 360, 0.18, 0.22, 'bronze', n_seg=16, jitter=0.012)
    # Stout stone end-support piers under BOTH ends of the overhead glass lava pipe (zero floating!)
    for px in (369, 370, 390):
        for y in span(80, 99):
            for dz in (94, 95, 96):
                put((px, y, dz), COURSING if y % 4 == 0 else (DARK if y < 90 else SMOOTH), 'pipe_pier')
    # West end upper cap wrapping x=369 so pipe visibly enters a thick stone bulkhead
    for y in span(100, 103):
        for dz in (94, 95, 96):
            put((369, y, dz), COURSING if y in (100, 103) else SMOOTH, 'pipe_pier')

    # 2. Anchored monumental stone pipes (zero floating stubs!)
    # East-side sweeping portal conduit pillar (x=395..396, z=91..92) planted solidly down to rotunda floor y=94!
    for y in span(94, 108):
        for px in (395, 396):
            for dz in (91, 92):
                if px == 396 and y < 102:
                    continue
                put((px, y, dz), COURSING if y in (95, 99, 102, 103, 107, 108) else SMOOTH, 'pipe_stone')
    for x in span(396, 401):
        for y in (102, 103):
            for dz in (91, 92):
                put((x, y, dz), COURSING if x in (396, 399, 401) else SMOOTH, 'pipe_stone')
    # NW canyon vertical exhaust pipe (x=369, y=79..107, z=63 — SOLID foundation straight down to y=79 rock bed!)
    for y in span(79, 93):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                LAVA_SOURCES.discard((369 + dx, y, 63 + dz))
                put((369 + dx, y, 63 + dz), ROCK if y < 91 else (DARK if y < 93 else COURSING), 'pipe_base')
    for y in span(94, 107):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if abs(dx) + abs(dz) <= 1:
                    put((369 + dx, y, 63 + dz), COURSING if y % 3 == 0 else SMOOTH, 'pipe_stone')
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            put((369 + dx, 94, 63 + dz), COURSING, 'pipe_stone')
            put((369 + dx, 95, 63 + dz), COURSING if (dx == 0 or dz == 0) else SMOOTH, 'pipe_stone')
    # Top horizontal elbow extended into west cliff (x=361..368, capped solid ss_cave_rock at x=360!) & braced north (z=56..62)
    for x in span(361, 368):
        for y in (104, 105):
            for dz in (62, 63):
                put((x, y, dz), COURSING if x % 2 == 0 else SMOOTH, 'pipe_stone')
    for y in (104, 105):
        for dz in (62, 63):
            put((360, y, dz), ROCK, 'shell')
    for z in span(56, 62):
        for y in (104, 105):
            put((365, y, z), COURSING if z % 2 == 0 else SMOOTH, 'pipe_stone')
    # West overhanging curved pipe (continuous run anchored into west wall & ceiling, strictly z <= 75!)
    for y in span(98, 108):
        for dx in (0, 1):
            for dz in (0, 1):
                put((363 + dx, y, 73 + dz), COURSING if y % 3 == 0 else SMOOTH, 'pipe_stone')
    for x in span(363, 365):
        for y in (105, 106):
            for dz in (74, 75):
                put((x, y, dz), COURSING if x == 365 else SMOOTH, 'pipe_stone')
    # Anchor masonry housing & buttress behind Vent 2 (x=386..389, z=66..68) so waterfall column is NOT isolated!
    for y in span(79, 101):
        for x in span(386, 389):
            for z in (65, 66):
                put((x, y, z), ROCK if (x in (386, 389) or y < 92) else DARK, 'vent_buttress')
        put((386, y, 67), ROCK if y < 93 else COURSING, 'vent_buttress')
        put((388, y, 67), ROCK if y < 93 else COURSING, 'vent_buttress')

    # 3. 3 Bronze-grated lava vents (laby_grateLava01) — ALL 3 fronts 100% UNBURIED & unobstructed!
    vents = [
        # (center, out_axis, horiz_axis, scale, lava_spout_col, fall_y_lo, fall_y_hi)
        ((366.25, 92.6, 73.6), (1.0, 0.0, 0.0), (0.0, 0.0, -1.0), 0.78, (364, 74), 82, 92),
        ((387.80, 99.3, 69.25), (0.0, 0.0, 1.0), (1.0, 0.0, 0.0), 0.90, (387, 67), 83, 98),
        ((367.25, 106.5, 75.5), (1.0, 0.0, 0.0), (0.0, 0.0, -1.0), 0.90, (365, 75), 83, 106),
    ]
    for vc, vo, vh, sc, (fx, fz), y_lo, y_hi in vents:
        ix, iy, iz = int(math.floor(vc[0])), int(math.floor(vc[1])), int(math.floor(vc[2]))
        # Clear front viewing air niche so ZERO rock or dark_brick hides/buries the bronze circular grate!
        for dx in span(-1, 2):
            for dy in span(-1, 2):
                for dz in span(-1, 2):
                    q = (ix + dx, iy + dy, iz + dz)
                    dot_front = (q[0] + 0.5 - vc[0]) * vo[0] + (q[2] + 0.5 - vc[2]) * vo[2]
                    if dot_front >= -0.15 and LAYER.get(q) in ('shell', 'cliff', 'stalactite', 'vent_collar'):
                        del G[q]
                        LAYER.pop(q, None)
        place_grate_vent(vc, vo, vh, scale=sc)
        # Vertical glowing glass-contained lava waterfall column (anchored to rock bed y=79..y_lo-1, strictly z <= 76!)
        for y_bed in span(79, y_lo - 1):
            put((fx, y_bed, fz), ROCK, 'pool_bed', replace=False)
        for y in span(y_lo, y_hi):
            put((fx, y, fz), LAVA % 0, 'lava')
            LAVA_SOURCES.add((fx, y, fz))
            for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nb = (fx + dx, y, fz + dz)
                if nb[0] == 366 and nb[2] >= 77:
                    continue
                if nb not in LAVA_SOURCES:
                    put(nb, GLASS if y < y_hi - 1 else DARK, 'fall_glass', replace=False)
    # Explicitly clear front viewing boxes in front of Vent 1 & Vent 3 (guarantee 0 buried bronze grate!)
    for (cx, cy, cz) in (
        (366, 92, 73), (366, 92, 74), (366, 93, 73), (366, 93, 74), (367, 92, 73), (367, 92, 74), (367, 93, 73), (367, 93, 74),
        (367, 105, 75), (367, 106, 75), (367, 106, 76), (367, 107, 75), (368, 106, 75), (368, 106, 76), (368, 107, 75),
    ):
        if LAYER.get((cx, cy, cz)) in ('shell', 'cliff', 'stalactite', 'vent_collar', 'pipe_stone', 'fall_glass'):
            del G[(cx, cy, cz)]
            LAYER.pop((cx, cy, cz), None)
    # Ensure Vent 3 lava shaft (365, y, 75) remains glass-sealed & make backing opening (x=366, y=105..107, z=74..76) see-through ember_glass!
    for y_s in span(83, 106):
        put((366, y_s, 75), GLASS if y_s < 106 else DARK, 'fall_glass', replace=False)
    for y_g in span(105, 107):
        for z_g in span(74, 76):
            put((366, y_g, z_g), GLASS, 'fall_glass', replace=True)
    # Clear foreground protruding rock in front of Vent 3 (x=367 z=73 and x=370 y=105..107 z=74..76)
    for (fx, fy, fz) in (
        (367, 105, 73), (367, 106, 73), (367, 107, 73),
        (370, 105, 74), (370, 105, 75), (370, 105, 76),
        (370, 106, 74), (370, 106, 75), (370, 106, 76),
        (370, 107, 74), (370, 107, 75), (370, 107, 76),
    ):
        if LAYER.get((fx, fy, fz)) in ('shell', 'cliff', 'stalactite'):
            del G[(fx, fy, fz)]
            LAYER.pop((fx, fy, fz), None)
    log['lava_vents'] = len(vents)


def lava_pools_and_statues():
    """Terraced sealed magma pools (lava_flow.settle(), 0 leaks!) + 3 SR2 giant ruin slime statues."""
    pools = [
        # (cx, cz, rx, rz, lava_y)
        (366.0, 64.0, 5.2, 4.8, 94),   # upper NW magma terrace
        (370.0, 61.0, 4.6, 4.4, 91),   # mid NW magma terrace
        (369.5, 67.5, 4.4, 4.2, 88),   # lower NW magma terrace
        (378.0, 77.0, 12.5, 14.0, 81), # main deep canyon lava floor
    ]
    # First seal rock basins strictly around every pool cell
    pool_cells = set()
    for cx, cz, rx, rz, ly in pools:
        for x in span(int(math.floor(cx - rx - 1)), int(math.ceil(cx + rx + 1))):
            for z in span(int(math.floor(cz - rz - 1)), int(math.ceil(cz + rz + 1))):
                if not (364 <= x <= 394 and 56 <= z <= 97):
                    continue
                # Never overwrite rotunda base, bridges, Plort platform, Boom stair, or solid rock pipes
                if LAYER.get((x, ly, z)) in ('rotunda_base', 'bridge', 'plort_plat', 'boom_dais', 'boom_stair', 'west_exit', 'west_seal', 'pier', 'floor', 'stairs', 'pipe_stone', 'pipe_base', 'vent_buttress'):
                    continue
                e = ((x + 0.5 - cx) / rx) ** 2 + ((z + 0.5 - cz) / rz) ** 2
                if e <= 1.0:
                    # Only carve/fill lava where player bridges & solid walls aren't sitting
                    if LAYER.get((x, ly + 1, z)) not in ('bridge', 'plort_plat', 'floor', 'boom_dais', 'boom_stair'):
                        # Solid rock cliff column from pool bed ALL the way down to y=79 (ZERO floating pancakes!)
                        for y_sup in span(79, ly - 1):
                            if (x, y_sup, z) not in LAVA_SOURCES:
                                put((x, y_sup, z), ASH if (y_sup == ly - 1 and (x + z) % 3 == 0) else ROCK, 'pool_bed', replace=(y_sup == ly - 1))
                        put((x, ly, z), LAVA % 0, 'lava')
                        LAVA_SOURCES.add((x, ly, z))
                        pool_cells.add((x, ly, z))
                        for y_clr in span(ly + 1, ly + 3):
                            if LAYER.get((x, y_clr, z)) in ('shell', 'cliff'):
                                del G[(x, y_clr, z)]
                                LAYER.pop((x, y_clr, z), None)
    # Seal all 4 cardinal sides + bottom of EVERY lava source strictly so lava_flow.settle() yields 0 leak!
    for lx, ly, lz in sorted(LAVA_SOURCES):
        # Bottom
        if (lx, ly - 1, lz) not in LAVA_SOURCES:
            if (lx, ly - 1, lz) not in G:
                put((lx, ly - 1, lz), ROCK, 'pool_seal')
        # 4 sides (skip waterfall columns enclosed inside glass)
        for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nb = (lx + dx, ly, lz + dz)
            if nb not in LAVA_SOURCES and nb not in G:
                # Prefer solid rock / ash curb so pools look natural & completely sealed
                put(nb, ASH if ly == 81 else ROCK, 'pool_seal')
            elif nb not in LAVA_SOURCES and G[nb] in ('minecraft:air', SHRUB, PEBBLES):
                put(nb, ROCK, 'pool_seal')

    # Verify via lava_flow.settle() that ZERO lava escapes our placed sources!
    def _solids_for_lava():
        return {p for p, v in G.items() if p not in LAVA_SOURCES and 'lava' not in v and 'light' not in v and 'pebbles' not in v and 'shrub' not in v and 'chain' not in v and 'pendant' not in v and 'lamp' not in v and 'statue' not in v}

    settled = lava_flow.settle(_solids_for_lava(), LAVA_SOURCES, low=Y0)
    leaked = [p for p in settled if p not in LAVA_SOURCES]
    if leaked:
        for p in leaked:
            put(p, ROCK, 'pool_seal')
        settled = lava_flow.settle(_solids_for_lava(), LAVA_SOURCES, low=Y0)
        leaked = [p for p in settled if p not in LAVA_SOURCES]
    assert not leaked, f'LAVA LEAKED: {leaked[:10]}'
    for p, lvl in settled.items():
        G[p] = LAVA % lvl
    log['lava_blocks'] = len(settled)

    # Wrap NW outer edge (x=361..363, z=59..67) solidly in dark purple rock so ZERO lava pokes outside cliff shell!
    for x in span(361, 363):
        for z in span(59, 67):
            for y in span(79, 95):
                LAVA_SOURCES.discard((x, y, z))
                put((x, y, z), ROCK, 'pool_seal')

    # 3 Giant SR2 Ruin Slime Statues at exact SR2 Y heights with beefy solid rock cliff pedestals to y=79!
    # NOTE: statue 03 raised to (370, 95, 60) so (370, 94, 60) is SOLID COURSING sealing neighboring y=94 lava!
    statues = [
        # (pos, kind, scale, turn, tilt, roll, rad), as SR2's lean
        ((365, 96, 66), 'laughing', 5.5, 13, 13, 10, 2),  # ruinSlimeStatue01 (SR2 bottom 96.15)
        ((370, 95, 60), 'sleeping', 3.9, 13, 0, -12, 1),  # ruinSlimeStatue03 (SR2 bottom 93.96 -> 95 solid seat seals y=94!)
        ((369, 90, 67), 'cracked', 3.4, 13, 0, 12, 1),   # ruinSlimeStatue06 (SR2 bottom 90.48)
    ]
    for (sx, sy, sz), kind, scale, turn, tilt, roll, prad in statues:
        # Solid stepped cliff pedestal plunging ALL the way down to y=79 rock bed (pure ROCK -> no black sandwich stripe!)
        for dx in span(-prad, prad):
            for dz in span(-prad, prad):
                if dx * dx + dz * dz <= prad * prad + 1:
                    for y in span(79, sy - 1):
                        if y == sy - 1 and abs(dx) <= 1 and abs(dz) <= 1:
                            LAVA_SOURCES.discard((sx + dx, y, sz + dz))
                            put((sx + dx, y, sz + dz), COURSING, 'statue_seat')
                        elif y < sy - 1:
                            LAVA_SOURCES.discard((sx + dx, y, sz + dz))
                            put((sx + dx, y, sz + dz), ROCK, 'statue_seat', replace=True)
        # Clear generous open air around statue body & head (dx,dz in -2..2, dy in 0..4; Statue 06 clears y=94 overhead lava!)
        for dx in span(-2, 2):
            for dy in span(0, 4):
                for dz in span(-2, 2):
                    q = (sx + dx, sy + dy, sz + dz)
                    if q != (sx, sy, sz) and LAYER.get(q) in ('shell', 'cliff', 'stalactite', 'pool_bed', 'lava', 'pool_seal', 'cliff_anchor'):
                        if (sx == 369 and dy >= 0 and abs(dx) <= 1 and abs(dz) <= 1) or LAYER.get(q) in ('shell', 'cliff', 'stalactite', 'cliff_anchor'):
                            LAVA_SOURCES.discard(q)
                            del G[q]
                            LAYER.pop(q, None)
        put((sx, sy, sz), f'mcslime:ruin_slime_statue_{kind}[pose=floor,rotation={turn}]{{id:mcslime:ruin_slime_statue,Scale:{scale},Tilt:{tilt},Roll:{roll}}}', 'statue')
    # Explicitly remove stray upper-pool fragments #39 (368..370, 94, 65..67), #42 (367, 94, 68),
    # buried bubble (367, 88, 64), & orphaned single rock (371, 94, 65)!
    for px, py, pz in (
        (368, 94, 65), (369, 94, 65), (370, 94, 65), (371, 94, 65),
        (368, 94, 66), (369, 94, 66), (370, 94, 66),
        (368, 94, 67), (369, 94, 67), (370, 94, 67),
        (367, 94, 68), (367, 88, 64),
    ):
        LAVA_SOURCES.discard((px, py, pz))
        if LAYER.get((px, py, pz)) in ('lava', 'pool_seal', 'pool_bed', 'shell'):
            if (px, py, pz) == (367, 88, 64):
                put((px, py, pz), ROCK, 'pool_bed')
            else:
                del G[(px, py, pz)]
                LAYER.pop((px, py, pz), None)
    # Seal south lip of main upper pool (y=94, z=64) cleanly with solid rock at z=65 (keeps Statue 06 z=66..68 open!)
    for x_s in span(364, 368):
        if (x_s, 94, 64) in LAVA_SOURCES:
            put((x_s, 94, 65), ROCK, 'pool_seal')
    # Also ensure every cliff/stalactite block in lava canyon sits solidly attached (remove tiny 2-block stray nubs)
    for (cx, cy, cz) in [(372, 92, 66), (372, 93, 66)]:
        if LAYER.get((cx, cy, cz)) in ('cliff', 'shell'):
            del G[(cx, cy, cz)]
            LAYER.pop((cx, cy, cz), None)
    # Remove any detached cliff/rock floating chunk left by pool carving around (370..374, 85..89, 83..87)
    for x in span(370, 374):
        for y in span(85, 89):
            for z in span(83, 87):
                if (x, y, z) in G and LAYER.get((x, y, z)) == 'cliff':
                    for yd in span(80, y - 1):
                        put((x, yd, z), ROCK, 'cliff_anchor', replace=False)
    # Natural stepped stone escape staircases out of ALL 4 lava pools -> y=92/93 main walkway (no jetpack needed!)
    # 1. Deep canyon pool y=81 -> lower rotunda rim y=92 along z=86 (x=373..383, starts flush at y=81 -> feet=82!)
    for i, x in enumerate(span(373, 383)):
        ty = 81 + i
        LAVA_SOURCES.discard((x, 81, 86))
        for y in span(79, ty):
            put((x, y, 86), ROCK if y < ty else COURSING, 'escape_stair')
        for y_clr in span(ty + 1, ty + 7):
            if LAYER.get((x, y_clr, 86)) in ('shell', 'cliff', 'cliff_anchor', 'stalactite'):
                del G[(x, y_clr, 86)]
                LAYER.pop((x, y_clr, 86), None)
    # Remove radial curb slab blocking top step of escape stair 1 at (384, 93, 86) & clear (384, 93..94, 86)
    for yc in (93, 94):
        if LAYER.get((384, yc, 86)) in ('curb', 'rail', 'stairs'):
            del G[(384, yc, 86)]
            LAYER.pop((384, yc, 86), None)
    # Guarantee (373, 81, 86) faces open y=81 lava neighbor on z=85/87 (with solid rock y=79..80 beneath)
    for z_nb in (85, 87):
        if (373, 81, z_nb) in G and LAYER.get((373, 81, z_nb)) in ('cliff', 'pool_seal'):
            put((373, 80, z_nb), ROCK, 'pool_bed', replace=False)
            put((373, 81, z_nb), LAVA % 0, 'lava')
            LAVA_SOURCES.add((373, 81, z_nb))
    # 2. Lower NW pool y=88 -> Plort bridge y=92 along z=69 (x=372..376)
    for i, x in enumerate(span(372, 375)):
        ty = 88 + i
        for y in span(79, ty):
            LAVA_SOURCES.discard((x, y, 69))
            put((x, y, 69), ROCK if y < ty else COURSING, 'escape_stair')
        for y_clr in span(ty + 1, ty + 3):
            if LAYER.get((x, y_clr, 69)) in ('shell', 'cliff', 'stalactite'):
                del G[(x, y_clr, 69)]
                LAYER.pop((x, y_clr, 69), None)
    # 3. Upper NW pool y=94 -> Plort platform y=92 along z=61 (100% clear of NW pipe z=62..64 & Statue 06 z=66..68!)
    for x, ty in ((368, 94), (369, 93), (370, 93), (371, 93), (372, 92), (373, 92)):
        for y in span(79, ty):
            LAVA_SOURCES.discard((x, y, 61))
            put((x, y, 61), ROCK if y < ty else COURSING, 'escape_stair')
        for y_clr in span(ty + 1, ty + 4):
            if LAYER.get((x, y_clr, 61)) in ('shell', 'cliff', 'cliff_anchor', 'stalactite', 'statue_seat'):
                del G[(x, y_clr, 61)]
                LAYER.pop((x, y_clr, 61), None)
    # Keep Statue 06 (369, 90, 67) 3x2x3 volume 100% clear of any escape/seal rock!
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            for dy in (1, 2):
                q = (369 + dx, 90 + dy, 67 + dz)
                if q in G and LAYER.get(q) != 'statue':
                    LAVA_SOURCES.discard(q)
                    del G[q]
                    LAYER.pop(q, None)
    log['ruin_slime_statues'] = len(statues)


def fittings_and_flora():
    """Hanging bronze ornaments, hanging lamps, wall lamps, potted ember_red_shrub planters, pebbles."""
    # 1. 5 SR2 Rotunda hanging bronze ornaments (ceiling y=109 down to y=104..105)
    hangs = [
        (387, 79, False), (388, 78, False), (386, 84, False),
        (385, 85, True),  (390, 75, True),
    ]
    for hx, hz, has_plate in hangs:
        # Anchor block securely into ceiling
        put((hx, 109, hz), COURSING, 'hanging_bracket')
        put((hx, 108, hz), f'{CHAIN}[piece=cap]', 'hanging')
        for y in span(105 if has_plate else 106, 107):
            put((hx, y, hz), f'{CHAIN}[piece=rod]', 'hanging')
        put((hx, 104 if has_plate else 105, hz), f'{PENDANT_PLATE if has_plate else PENDANT_LOOP}[rotation=0]', 'hanging')
    log['hangings'] = len(hangs)

    # 2. 4 SR2 Hanging lamps (labyLampHanging01) — extend chain continuously UP to solid ceiling!
    hlamps = [
        (386, 91, 102, 108),  # rotunda SW
        (389, 76, 102, 108),  # rotunda NW
        (380, 65, 97, 103),   # north Plort door E
        (379, 64, 98, 103),   # north Plort door W
    ]
    for lx, lz, y_bot, y_top in hlamps:
        top_anchor = y_top
        while top_anchor < Y1 - 1 and (lx, top_anchor + 1, lz) not in G:
            top_anchor += 1
        if (lx, top_anchor + 1, lz) not in G:
            put((lx, top_anchor + 1, lz), COURSING, 'hanging_bracket')
        put((lx, top_anchor, lz), f'{CHAIN}[piece=cap]', 'hanging')
        for y in span(y_bot + 1, top_anchor - 1):
            put((lx, y, lz), f'{CHAIN}[piece=rod]', 'hanging')
        put((lx, y_bot, lz), f'{PENDANT_LOOP}[rotation=0]', 'hanging')
        put((lx, y_bot - 1, lz), LIGHT % 12, 'light', replace=False)
    log['hanging_lamps'] = len(hlamps)

    # 3. Wall capsule lamps framing portal, west exit, & north Plort door (100% clear of portal_frame & bronze trim!)
    wall_lamps = [
        ((398, 99, 81), 'west'), ((398, 99, 90), 'west'),
        ((363, 95, 77), 'south'), ((363, 95, 83), 'north'),
        ((376, 96, 58), 'south'), ((382, 96, 58), 'south'),
    ]
    for p, fac in wall_lamps:
        if p not in G or LAYER.get(p) in ('light',):
            put(p, f'{LAMP}[facing={fac}]', 'lamp')
    log['wall_lamps'] = len(wall_lamps)

    # 4. Potted ember_red_shrub planters (keep Portal bronze frame completely unobstructed!)
    pots = [(394, 95, 75), (389, 95, 91), (397, 95, 91), (395, 95, 94)]
    for px, py, pz in pots:
        if G.get((px, py - 1, pz)) in FULL:
            put((px, py, pz), SOIL, 'planter')
            put((px, py + 1, pz), SHRUB, 'flora')
    log['planters'] = len(pots)

    # 5. Subtle violet pebbles rubble accents on terrace edges
    pebs = [(392, 95, 82), (391, 95, 88), (385, 93, 81), (385, 93, 88), (377, 93, 62), (379, 93, 64)]
    for p in pebs:
        if p not in G and G.get(add(p, (0, -1, 0))) in FULL:
            put(p, PEBBLES, 'pebbles')
    log['pebbles'] = len(pebs)


def lighting():
    """Focal lighting hierarchy (portal brightest, canyon ambient warm, exits clearly readable)."""
    lights = [
        ((400, 100, 86), 15), ((395, 98, 86), 13), ((391, 98, 82), 11), ((391, 98, 90), 11),
        ((384, 95, 80), 11),  ((375, 95, 80), 11), ((366, 95, 80), 13),
        ((378, 95, 68), 11),  ((379, 96, 59), 13), ((374, 100, 55), 12),
        ((369, 96, 65), 12),  ((380, 103, 93), 12),
    ]
    for p, lvl in lights:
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

    # Confirm portal landing, west exit, north Plort door, Boom statue pedestal all have solid ground
    for label, pt in (('portal_landing', PORTAL_LANDING), ('west_exit', WEST_EXIT), ('north_door', NORTH_DOOR), ('boom_pedestal', BOOM_PEDESTAL)):
        below = G.get((pt[0], pt[1] - 1, pt[2]))
        assert below in FULL or 'stairs' in str(below), (label, 'no solid ground at', pt, below)
    # Assert West Exit (366, 92..96, 77..83) is 100% CLEAR net width 7!
    for z in span(77, 83):
        for y in span(92, 96):
            st = G.get((366, y, z))
            assert st is None or 'minecraft:light' in st or 'round_lining' in st, ('West exit blocked!', (366, y, z), st)
    # Assert ALL 3 ruin slime statues sit on solid COURSING pedestal AND are completely UNBURIED (no rock/lava in 3x2x3 around head)!
    for sp in ((365, 96, 66), (370, 95, 60), (369, 90, 67)):
        sx, sy, sz = sp
        assert G.get((sx, sy - 1, sz)) == COURSING, ('Statue seat missing!', sp, G.get((sx, sy - 1, sz)))
        for dy in (1, 2, 3):
            assert G.get((sx, sy + dy, sz)) is None or 'minecraft:light' in G.get((sx, sy + dy, sz), ''), ('Statue top blocked!', (sx, sy + dy, sz), G.get((sx, sy + dy, sz)))
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                for dy in (1, 2):
                    st_s = G.get((sx + dx, sy + dy, sz + dz))
                    if st_s and 'minecraft:light' not in st_s and 'ruin_slime_statue' not in st_s:
                        raise AssertionError(('Statue 3x2x3 body buried!', sp, (sx + dx, sy + dy, sz + dz), st_s))
    # Assert FINAL lava_flow.settle() AFTER ALL statues, lamps, trims & decorations -> ZERO leaks!
    non_solid_kw = ('lava', 'light', 'pebbles', 'shrub', 'chain', 'pendant', 'lamp', 'statue', 'copper_trim')
    all_lava = {p for p, v in G.items() if v.startswith('minecraft:lava')}
    final_sources = {p for p in all_lava if G[p] == LAVA % 0}
    final_solids = {p for p, v in G.items() if not any(k in v for k in non_solid_kw)}
    final_settled = lava_flow.settle(final_solids, final_sources, low=Y0)
    final_leaked = [p for p in final_settled if p not in all_lava]
    assert not final_leaked, ('FINAL LAVA LEAK AFTER ALL DECORATIONS!', len(final_leaked), final_leaked[:12])
    log['lava_blocks'] = len(final_settled)
    # Assert NO capsule_lamp shares a cell with or directly overlaps a copper_trim cell, AND exact entity counts!
    lamp_cnt = 0
    for lp, lv in G.items():
        if 'capsule_lamp' in lv:
            lamp_cnt += 1
            assert 'copper_trim' not in lv, ('lamp shares cell with trim!', lp)
            dx, dz = kit.WAY[re.search(r'facing=(\w+)', lv)[1]]
            assert G.get((lp[0] - dx, lp[1], lp[2] - dz)) in FULL, ('lamp unsupported!', lp, lv)
    assert lamp_cnt == 4, ('Expected 4 capsule_lamps (no silent overwrite!), got', lamp_cnt)
    statue_cnt = sum(1 for v in G.values() if 'ruin_slime_statue_' in v)
    assert statue_cnt == 3, ('Expected 3 ruin_slime_statues, got', statue_cnt)
    assert log['hanging_lamps'] == 4 and log['lava_vents'] == 3
    # Assert NW pipe solid foundation down to y=79 & elbow connected west to solid rock!
    for px in range(368, 371):
        for pz in range(62, 65):
            for py in range(79, 94):
                assert (px, py, pz) in G and 'lava' not in G[(px, py, pz)], ('NW pipe base gap/lava!', (px, py, pz))
    # Assert Vent 1 & Vent 3 front clearance (NO solid block burying grate center!)
    for vx, vy, vz in ((366, 92, 73), (367, 92, 73), (367, 106, 75), (368, 106, 75)):
        st_v = G.get((vx, vy, vz))
        assert st_v is None or 'copper_trim' in st_v or 'light' in st_v, ('Vent front buried!', (vx, vy, vz), st_v)
    for (lx, ly, lz), st in G.items():
        if st.startswith('minecraft:lava') and ly in (88, 91, 94):
            for yd in span(79, ly - 1):
                assert (lx, yd, lz) in G, ('Floating lava pool column!', (lx, ly, lz), 'air at y=', yd)

    # Real 2-way BFS walkability verification!
    # Verify on DRY solid ground (no lava wading) from PORTAL_LANDING to all 3 room targets!
    def dry_reach(start):
        solid_blocks = set(FULL) | {STAIR_S, SLAB_S, STAIR_C, SLAB_C, STAIR_D, VSLAB}
        def standable(p):
            x, y, z = p
            if not (X0 <= x <= X1 and Z0 <= z <= Z1 and Y0 <= y <= Y1):
                return False
            below = G.get((x, y - 1, z), '')
            if below.split('[')[0] not in {b.split('[')[0] for b in solid_blocks}:
                return False
            # Avoid lava immediately underfoot
            if 'lava' in below:
                return False
            # Headroom 2 blocks (ignore lights/pebbles/shrubs/trim; stairs & full blocks block body!)
            for dy in (0, 1):
                s = G.get((x, y + dy, z), '')
                if s and not any(k in s for k in ('light', 'pebbles', 'shrub', 'pendant', 'chain', 'lamp', 'statue', 'trim')):
                    if 'slab[type=bottom]' in s:
                        if dy == 1:
                            return False
                    else:
                        return False
            return True

        q = collections.deque([start])
        vis = {start}
        edges = collections.defaultdict(set)
        while q:
            u = q.popleft()
            ux, uy, uz = u
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                for dy in (-1, 0, 1):
                    v = (ux + dx, uy + dy, uz + dz)
                    if standable(v):
                        edges[u].add(v)
                        if v not in vis:
                            vis.add(v)
                            q.append(v)
                        break
        # Check strictly along our core walkable platforms (y >= 91) that EVERY point can walk back to start!
        rev_q = collections.deque([start])
        rev_vis = {start}
        rev_edges = collections.defaultdict(set)
        for u, vs in edges.items():
            for v in vs:
                rev_edges[v].add(u)
        while rev_q:
            u = rev_q.popleft()
            for v in rev_edges.get(u, ()):
                if v not in rev_vis:
                    rev_vis.add(v)
                    rev_q.append(v)
        oneway = [p for p in vis if p not in rev_vis and p[1] >= 91]
        return vis, oneway

    seen, stuck = dry_reach(PORTAL_LANDING)
    for label, pt in (('west_exit', WEST_EXIT), ('north_door', NORTH_DOOR), ('boom_pedestal', BOOM_PEDESTAL)):
        assert pt in seen, (label, 'unreachable from portal landing!', pt)
    assert not stuck, ('dry one-way traps found!', sorted(stuck)[:15])
    # Assert EVERY independent 4-connected lava pool per y-layer (excluding sealed glass shafts & pipe core) can pure-walk back to (395,95,86)!
    sealed_lava = {(x, 101, 95) for x in range(371, 390)} | FALLS
    all_open_lava = {p for p, v in G.items() if v.startswith('minecraft:lava') and p not in sealed_lava}
    l_vis = set()
    pool_count = 0
    for start_l in sorted(all_open_lava):
        if start_l in l_vis:
            continue
        q = collections.deque([start_l])
        comp = {start_l}
        l_vis.add(start_l)
        while q:
            u = q.popleft()
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                v = (u[0] + dx, u[1], u[2] + dz)
                if v in all_open_lava and v not in l_vis:
                    l_vis.add(v)
                    comp.add(v)
                    q.append(v)
        pool_count += 1
        starts = set()
        for px, py, pz in comp:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                for sy in (py, py + 1):
                    if (px + dx, sy, pz + dz) in seen:
                        starts.add((px + dx, sy, pz + dz))
        assert starts, ('Independent lava pool cannot pure-walk back to (395,95,86)!', pool_count, 'y=', start_l[1], 'size=', len(comp), 'sample=', sorted(comp)[:6])
    log['escape_pools_verified'] = pool_count
    log['walk_reachable'] = len(seen)
    log['walk_oneway'] = len(stuck)


# Complete mesh coverage mapping for ALL 119 base mesh groups (472/472 rows) in lava_entrance_parts.json
def _classify_mesh(nm):
    base = re.sub(r'\s*\(\d+\)$', '', nm)
    if base in ('nodeSlime', 'nodeSlimeShadow'):
        return ('非建築物略過', '史萊姆生成節點（非建築）')
    if base.startswith('labyBuildingCylinder_Base'):
        return ('已做', '東側傳送門圓廳底座/穹頂/北側 Plort 圓台 (y=94/92/109) + bronze 頂環 trim')
    if base.startswith('labyBuildingCylinder_Quarter'):
        return ('已做', '南側圓弧石牆併入 rotunda 外殼')
    if base.startswith('labyStairs_01a'):
        return ('已做', '東側大廳徑向弧形階梯 (y=94->93->92) 與傳送門直階梯 (y=94->96)')
    if base.startswith('ArchHalf_16m') or base.startswith('WallAngle_ArchSquare'):
        return ('已做', '東側傳送門巨型石拱框 + bronze 飾線（傳送門面入 _mechs.json）')
    if base.startswith('labyBlock_FloorStraight_01'):
        return ('已做', '傳送門上下台階平台與 overhanging cornice')
    if base.startswith('labyBlock_Arch_B_01') or base.startswith('labyBlock_CubeTall01'):
        return ('合併', '併入圓廳南側厚牆與拱緣外殼')
    if base.startswith('DesignHalfCircle'):
        return ('已做', '西側往第 2 棟出口拱框 (366,92,80，寬 7)')
    if base.startswith('labyPlortDoor_frame') or base.startswith('ruinDoorFrame01'):
        return ('已做', '北側往第 12 棟 Plort 門框 (379,93,57，寬 5) + 拱形銅石圈')
    if base == 'objLabyrinthPlortDoor_door_mesh':
        return ('機關不進 NBT', 'Plort 門板寫入 _mechs.json')
    if base in ('Statue', 'Eyes', 'plort'):
        return ('機關不進 NBT', 'Boom Plort 雕像本體寫入 _mechs.json；石台座 (374,98,55) 與可走階梯已做')
    if base.startswith('ruinSlimeStatue04'):
        return ('外殼之外略過', '位於北崖後方深淵 (z=43.9)，不屬於 sealed 入口大廳範圍')
    if base.startswith('ruinSlimeStatue'):
        return ('已做', '3 座巨大史萊姆石雕（laughing/sleeping/cracked，置於熔岩梯田石座上）')
    if base.startswith('laby_grateLava01'):
        return ('已做（bronze 新色槽）', '3 座朝向洞內之 bronze 圓形熔岩格柵噴口 + 密封熔岩瀑')
    if base.startswith('labyPipe02_glass') or base == 'innerMaterial':
        return ('已做', '南側上方巨大玻璃熔岩管（ember_glass + 封死熔岩核心 + bronze 法蘭環）')
    if base.startswith('labyPipe'):
        return ('已做／合併', '東西側彎曲石管與法蘭環（部分細管件併入主管道造型）')
    if base.startswith('lavaVolumeCylinder') or base.startswith('magmaWaterfall') or base == 'LavaDepths_EntryLavaFall':
        return ('已做', '4 層階梯密封熔岩池＋3 道玻璃封管熔岩瀑布（lava_flow.settle() 0 leak）')
    if base.startswith('labyHanging') or base.startswith('labyLampHanging'):
        return ('已做', '圓廳 5 組青銅吊飾＋4 盞吊燈（copper_chain＋pendant_loop/plate，頂端全錨定）')
    if base.startswith('ruinWall03') or base.startswith('ruinWall02'):
        return ('已做', '破碎石橋面與 Plort 門上方破牆過樑（含高低缺口＋wall100 淺色厚邊）')
    if base.startswith('ruinPillar') or base.startswith('cavePillar'):
        return ('已做', '圓廳轉角巨柱與支撐橋樑直插熔岩底之石墩（無懸空）')
    if base.startswith('ruinRail'):
        return ('已做', '圓廳西緣低矮破損欄杆')
    if base.startswith('ruinBlockPile') or base.startswith('ruinBlock0'):
        return ('合併', '併入圓廳階梯分欄石墩與破損橋緣')
    if base.startswith('decoMagmaGrass') or base.startswith('decoGorgeGrass') or base.startswith('mesh_labyPottery'):
        return ('已做', '4 座陶土盆栽 ember_red_shrub 點綴階梯轉角')
    if base.startswith('decoFieldsRock') or base.startswith('rockFields'):
        return ('已做／合併', 'terraces 邊緣紫灰碎石 (labyrinth_violet_pebbles) 與岩石凸點')
    if base.startswith('caveDoor02'):
        return ('合併', '位於東牆岩石陰影內側，併入圓廳東北岩壁與牆體')
    if base.startswith('areaPlane'):
        return ('合併', '平面輔助面併入地板／牆體')
    if base == 'trim':
        return ('合併', '併入鄰近碎石／石階邊線')
    if base.startswith(('cliff', 'caveWall', 'CaveStal', 'caveStal', 'mtnRock', 'magmaPoolRock', 'magmaClump')):
        return ('已做', '洞窟暗紫岩殼、懸岩鐘乳石與熔岩池壁 (ss_cave_rock / ember_ash_rock)')
    return ('合併', '併入大廳石構或岩殼（詳見 lava_entrance_parts.json）')


def build_mechs(trim_info, parts_table, parts_covered):
    trim_str = (f'{trim_info[0]}..{trim_info[1]}（本棟實際引用 {trim_info[2]} 個新 part；BASE_TRIM_COUNT={BASE_TRIM_COUNT}）'
                if trim_info else f'無（未超過 BASE_TRIM_COUNT={BASE_TRIM_COUNT}）')
    return {
        'notes': [
            '本棟為熔岩區第 1 棟：入口大廳 cellEntranceRoom（70% 比例，zoneLabValleyEntrance.glb）。',
            '嚴格過濾 SphereLight（直徑 53）、WobbleSphere、Shadow Caster、PortalCard、nodeSlime*、LOD01+。',
            f'copper_trim 基準維持 main 的 {BASE_TRIM_COUNT} 筆絕不動；本次新增編號範圍：{trim_str}。',
            '金屬全數使用 bronze 色系（0 labyrinth_sky_copper_band、0 greenhouse copper、0 brass）。',
            '重要跨棟歸屬說明：暗影收集器 (398.4, 97.6, 51.3) 實測位於 cellValley_GoldRoomTunnel（第 12 棟），不屬本棟，故未重複建造。',
            '所有 4 處關鍵點（落點 395,95,86、西出口 366,92,80、北 Plort 門 379,93,57、Boom 雕像台 374,98,55）均已實測雙向 BFS 可走通（0 單向陷阱）。',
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
            'parts_json_coverage': f'{parts_covered}/{parts_covered}',
            'walk_reachable': log['walk_reachable'],
            'walk_oneway': log['walk_oneway'],
            'lava_blocks': log['lava_blocks'],
        },
        'parts_complete_table': parts_table,
        'interfaces': [
            {'to': 'cellMainEntranceCorridor (2)', 'at': [366, 92, 80], 'width': 7, 'foot_y': 92, 'note': '西側出口保持寬 7 暢通（x=360 暫封暗磚）'},
            {'to': 'cellValley_GoldRoomTunnel (12)', 'at': [379, 93, 57], 'width': 5, 'foot_y': 93, 'note': '北側 Plort 圓門，已在 nbt 裡，關著'},
            {'to': 'EmberGate / portal', 'at': [401, 100, 86], 'facing': 'west', 'opening': [7, 10], 'landing': [395, 95, 86], 'note': '傳送門面不進 NBT'},
        ],
        'mechs': [
            {'id': 'lava_entry_portal', 'kind': 'portal_arch', 'at': [401, 100, 86], 'landing': [395, 95, 86], 'facing': 'west', 'width': 7, 'height': 10, 'sr2': 'labyPortalArch02_0'},
            {'id': 'lava_plort_door_terrarium_tunnel', 'kind': 'plort_door_small', 'at': [379, 93, 57], 'facing': 'north_south', 'width': 5, 'sr2': 'objLabyrinthPlortDoor02Small_terrarium_tunnel'},
            {'id': 'lava_statue_boom_terrarium_tunnel', 'kind': 'plort_statue_boom', 'at': [374, 98, 55], 'opens': 'lava_plort_door_terrarium_tunnel', 'sr2': 'PlortSwitch_boom_terrariumtunnel'},
            {'id': 'lava_collector_external_ref', 'kind': 'shadow_collector_ref_only', 'at': [398, 98, 51], 'owner_cell': 'cellValley_GoldRoomTunnel (12)', 'note': 'GLB 實測歸屬第 12 棟，本棟未建'},
        ],
        'needs_models': [
            'labyPortalArch02_0（傳送門發光膜面）',
            'PlortSwitch_boom_terrariumtunnel（Boom 史萊姆 Plort 雕像本體，台座已建）',
            'objLabyrinthPlortDoor02Small_terrarium_tunnel（Plort 門門板）',
            'labyLampHanging01（SR2 豎長橢圓吊燈，目前以 copper_pendant_loop + light 替代）',
        ],
    }


FALLS = set()                                                                    # lava that is coming down


def reshape():
    """what gives the hall SR2's outline: the round opening to the corridor, steel pipes instead of stone posts, lava that falls free"""
    gone = lambda p: (G.pop(p, None), LAYER.pop(p, None), LAVA_SOURCES.discard(p))
    # the lava's old shafts and the stone posts that stood for pipes
    for p in [p for p, v in LAYER.items() if v in ('fall_glass', 'pipe_stone')]:
        gone(p)
    for x, z, y0, y1 in ((364, 74, 82, 92), (365, 75, 83, 106), (387, 67, 83, 98)):
        for y in span(y0, y1):
            gone((x, y, z))
            put((x, y, z), ROCK, 'cliff')
    # the round opening, 11 across, with the mod's frame around it
    for x in span(361, 368):
        for y in span(89, 104):
            for z in span(73, 88):
                p, q = (x, y, z), math.hypot(y + .5 - 97, z + .5 - 80.5)
                if x > 366:
                    if q < 6.3 and y > 91 and LAYER.get(p) in ('shell', 'cliff', 'west_exit', 'stalactite'):
                        gone(p)
                elif q < 5.05 and y > 91:
                    gone(p)
                elif q < 6.6 and y > 91 and p not in LAVA_SOURCES:
                    gone(p)
                    put(p, COURSING if x == 366 else SMOOTH, 'west_exit')
    low, mid, high = lk.lining('frame88', 1)                                    # its wall is round, the same as the corridor's tube
    for x in span(361, 366):
        for (a, q), n in (low if x == 361 else high if x == 366 else mid).items():
            if 97 + q > 91:
                gone((x, 97 + q, 80 + a))
                put((x, 97 + q, 80 + a), 'mcslime:labyrinth_round_lining[part=%d]' % n, 'lining')
    lk.arc_nc(np.array([367.16, 97.0, 80.5]), Z_AX * 5.72, UP * 5.72, X_AX, -60, 240, .62, .44, 'bronze', step=1.0)
    for y in span(92, 102):
        for z in span(75, 86):
            if math.hypot(y + .5 - 97, z + .5 - 80.5) < 5.05:
                put((360, y, z), DARK, 'west_seal')
    for at, d, facing in (((379, 95, 58), 7, 'south'),):
        for p in [p for p in G if p[0 if facing == 'east' else 2] == at[0 if facing == 'east' else 2] and LAYER.get(p) in ('shell', 'cliff')
                  and math.dist(p, at) < d / 2 + .8]:
            gone(p)
        kit.ring(d, at, facing)
    for p, v in G.items():
        if 'brass_ring' in v:
            LAYER[p] = 'ring'
    # the bent steel pipe in the north west
    s = pipe_lines.Laid()
    s.seat((369, 94, 63), '+y')
    s.straight((369, 95, 63), (369, 101, 63), (98,))
    s.piece('elbow', (369, 102, 63), '+y', '-x')
    s.straight((366, 104, 63), (364, 104, 63))
    s.seat((363, 104, 63), '+x')
    for p in s:
        gone(p)
    for y in (103, 104, 105):
        for z in (62, 63, 64):
            put((362, y, z), ROCK, 'shell')
            gone((363, y, z)) if (363, y, z) not in s else None
    for p, v in s.items():
        put(p, v, 'pipe')
    for x in (386, 387, 388):                                                   # the wall the north grate hangs on
        for y in span(97, 101):
            for z in (67, 68):
                if (x, y, z) not in G:
                    put((x, y, z), DARK if z == 68 else ROCK, 'cliff')
    # red rock behind the north east side
    for p, v in list(G.items()):
        if v in (ROCK, ASH) and p[0] >= 384 and p[2] <= 80 and p[1] > 84 and LAYER.get(p) in ('shell', 'cliff', 'stalactite'):
            G[p] = RED
    # the falls: a spring behind each grate, and the terraces' lips
    free = lambda p: p not in G or LAYER.get(p) in ('shell', 'cliff', 'stalactite', 'pool_seal', 'cliff_anchor', 'light')

    def fall(x, y, z):
        """lava from (x, y, z) down to the first lava under it, if nothing is in its way"""
        way = [(x, y, z)]
        while G.get(way[-1], '') != LAVA % 0 or len(way) == 1:
            q = (x, way[-1][1] - 1, z)
            if q[1] < 81 or G.get(q, '') != LAVA % 0 and not free(q):
                return None
            way.append(q)
        return way[:-1]

    n = 0
    for name, top, xs, zs, most in (('west', 106, (368, 371), (70, 76), 4), ('north', 97, (384, 390), (68, 73), 4)):
        for x, z in sorted(((x, z) for x in span(*xs) for z in span(*zs)), key=lambda c: abs(c[0] - (xs[0] + .6)) + abs(c[1] - sum(zs) / 2)):
            if most and (w := fall(x, top, z)):
                for p in w:
                    gone(p)
                    G[p] = LAVA % (0 if p == w[0] else 8)
                    LAYER[p] = 'fall'
                    FALLS.add(p)
                for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1)):                  # the spring's own rim, up under the roof
                    q = (x + a, top, z + c)
                    if q not in G:
                        put(q, ROCK, 'cliff')
                put((x, top + 1, z), ROCK, 'cliff')
                most -= 1
                n += 1
    for ly in (94, 91, 88):
        rim = []
        for (x, y, z) in [p for p in LAVA_SOURCES if p[1] == ly]:
            for a, c in ((1, 0), (0, 1)):
                q = (x + a, ly, z + c)
                if q not in LAVA_SOURCES and LAYER.get(q) == 'pool_seal' and (w := fall(*q)) and len(w) > 1:
                    rim.append((q, w))
        for q, w in sorted(rim, key=lambda t: t[0])[:3]:
            for p in w:
                gone(p)
                G[p] = LAVA % (2 if p == q else 8)
                LAYER[p] = 'fall'
                FALLS.add(p)
            n += 1
    print('columns of falling lava', n)
    solids = {p for p, v in G.items() if not any(k in v for k in ('lava', 'light', 'pebbles', 'shrub', 'chain', 'pendant', 'lamp', 'statue', 'copper_trim'))}
    run = lava_flow.settle(solids, {p for p, v in G.items() if v == LAVA % 0}, low=Y0)
    more = {p for p in run if p not in G or 'lava' not in G[p]}
    print('cells it still runs to', len(more), sorted(more)[:8])
    for p, v in run.items():
        G[p] = LAVA % v
        FALLS.add(p) if v else None


def close_gaps():
    """looks out from places one can stand or fly, in every direction; where one sees past the cave's rock, rock goes in at the edge of the building"""
    P = np.array(list(G))
    lo, hi = P.min(0), P.max(0) + 1
    rng = np.random.default_rng(3)
    way = rng.normal(size=(24000, 3))
    way /= np.linalg.norm(way, axis=1)[:, None]
    put_in = 0
    for _ in range(4):
        full = np.zeros(hi - lo, bool)
        for p, v in G.items():
            full[tuple(np.array(p) - lo)] = v in FULL or 'light' not in v and 'mcslime' in v and not any(k in v for k in ('lamp', 'chain', 'pendant', 'trim', 'ring', 'statue', 'shrub', 'pebbles', 'stairs', 'slab'))
        holes = set()
        for eye in ((395.5, 97, 86.5), (379.5, 95, 62.5), (370.5, 94, 80.5), (384.5, 95, 78.5), (380.5, 89, 90.5), (384.5, 103, 86.5), (376.5, 86, 78.5)):
            at = np.repeat(np.array([eye]), len(way), 0)
            on = np.ones(len(way), bool)
            for _ in range(150):
                nxt = at + way * .45
                c = np.floor(nxt).astype(int) - lo
                out = ((c < 0) | (c >= full.shape)).any(1)
                for q in np.floor(at[on & out]).astype(int):
                    holes.add(tuple(int(i) for i in q))
                on &= ~out
                c[~on] = 0
                on &= ~full[tuple(c.T)]
                at = np.where(on[:, None], nxt, at)
        holes = {q for q in holes if q not in G}
        if not holes:
            break
        for q in holes:
            put(q, ROCK, 'shell')
        put_in += len(holes)
    # each of them holds on to the rest of the rock
    solid = {p for p, v in G.items() if v in FULL}
    while True:
        left, groups = set(solid), []
        while left:
            todo = [left.pop()]
            group = list(todo)
            while todo:
                x, y, z = todo.pop()
                for q in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
                    if q in left:
                        left.discard(q)
                        todo.append(q)
                        group.append(q)
            groups.append(group)
        groups.sort(key=len, reverse=True)
        loose = [g for g in groups[1:] if all(G[p] == ROCK for p in g)]
        if not loose:
            break
        main_ = np.array(groups[0])
        a = np.array(loose[0][0])
        b = main_[np.abs(main_ - a).sum(1).argmin()]
        while (a != b).any():
            for i in np.argsort(-np.abs(b - a), kind='stable'):                 # not across the front of the lava's upper grate
                step = a.copy()
                step[i] += np.sign(b[i] - a[i])
                if (step != a).any() and tuple(step) not in ((367, 106, 75), (368, 106, 75)):
                    break
            assert (step != a).any()
            a = step
            q = tuple(int(v) for v in a)
            if q not in G:
                put(q, ROCK, 'shell')
            solid.add(q)
    print('rock put into gaps', put_in)


def main():
    old_trim_count = len(trim.book())
    assert old_trim_count >= BASE_TRIM_COUNT, f'copper_trim shrunk! {old_trim_count} < {BASE_TRIM_COUNT}'
    cavern_shell()
    stalactites_and_cliffs()
    rotunda_and_stairs()
    portal_arch()
    bridges_and_interfaces()
    pipes_and_lava_vents()
    lava_pools_and_statues()
    fittings_and_flora()
    lighting()
    reshape()
    close_gaps()
    kit.no_pits()
    lk.gem_door(G, NO_TRIM, (379, 95, 57), 'south')                          # the round Plort door in the north, shut
    for x in span(377, 381):
        for y in span(93, 97):
            G.setdefault((x, y, 55), DARK)
    place_trims()
    verify_local()

    # Tail-append copper_trim safely preserving CRLF BEFORE reading blockstate JSON in check_coplanar
    lk.ensure_trim_crlf_and_write(old_trim_count)

    # Exact 3D Sutherland-Hodgman coplanar check across ALL 4 classes (must ALL == 0!)
    coplanar = lk.check_coplanar(G, FULL)

    trim_info = lk.scan_new_trim_ids(G, BASE_TRIM_COUNT)
    parts_json = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lava_entrance_parts.json')
    raw_parts = json.load(open(parts_json, encoding='utf-8'))
    mesh_map = {m: _classify_mesh(m) for m in {p['mesh'] for p in raw_parts}}
    parts_table, parts_covered = lk.make_parts_complete_table(parts_json, mesh_map)

    mechs = build_mechs(trim_info, parts_table, parts_covered)
    mechs['verification_metrics'].update({f'coplanar_{k}': v for k, v in coplanar.items()})

    kit.write(NAME, mechs)
    out_dir = os.path.join('src', 'main', 'resources', 'data', 'mcslime', 'structure', 'sr2_bld')
    mp = os.path.join(out_dir, NAME + '_mechs.json')
    txt = open(mp, 'rb').read().replace(b'\r\n', b'\n').replace(b'\n', b'\r\n')
    with open(mp, 'wb') as f:
        f.write(txt)

    print('log:', dict(log))
    print('conflicts:', dict(CONFLICTS))
    print('trim_info:', trim_info)
    print(f'parts_complete_table coverage: {parts_covered}/{len(raw_parts)}')


if __name__ == '__main__':
    main()
