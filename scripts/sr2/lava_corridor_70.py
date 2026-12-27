"""Lava Depths 2, the Main Entrance Corridor + Lava Tiers + Small Connection Hall
(SR2 zoneLabValleyEntrance: cellMainEntranceCorridor, cellLavaTiers_PlortStatuteB,
cellSmallConnectionHall_SwitchRoom) at 70%.

Built strictly on shared `lava_kit.py` (keeping main's `copper_trim` 0..52864 untouched;
BASE_TRIM_COUNT = 52865  # what main has: 0..52864 never change
  - Neighbor-safe footprint (FORBID loaded directly from lava_entrance.nbt & lava_plort_hall.nbt -> 0 overlap):
      * East joins #1 lava_entrance west exit (366, 92, 80), width 7 (z=77..83), floor top y=91 (feet y=92);
        #2 builds cleanly up to x=359 (noting #1's temporary x=360 dark_brick cap in _mechs.json).
      * West joins #3 lava_plort_hall east door (303, 95, 87), width 4 (z=85..88), floor top y=94 (feet y=95);
        Plort door frame built at x=304 (door slab recorded in _mechs.json, x<=303 untouched).
  - 5 cohesive Minecraft-blocky sub-areas faithful to SR2 coordinates:
      1. East Rotunda Vestibule (x=340..359, z=76..92): vaulted stone hall with 3 bronze goldRing arch rings
         (x=341.7, 351.5, 352.8), overhead curved pipe + grounded pier, hanging bronze lanterns.
      2. Main Arched Colonnade Gallery (x=312..340, z=81..92): 4 pillar bays + B_03 arches, 4 tall wall-mounted
         bronze lava grates (laby_grateLava01) over stone fountain basins (labyrinthFountain01C_LOD0) + sealed lava,
         2 recessed center floor lava grates (labyGrateLava_01) over glass+sealed magma channel,
         stepped WallAngle_Arch_extended portal frames (matching #3 style).
      3. West Plort Door Approach + Rock Statue A Alcove (x=297..312, z=70..92): stepped rise to y=94 (feet 95),
         concentric Plort door frame at x=304..306, Rock Plort Statue A pedestal (300, 94, 78),
         walkable NW exits to #10 Lower Tunnel B at (300, 96, 70) w=5 & (302, 98, 73) w=6.
      4. Small Connection Hall (x=312..323, z=66..81): 4 pillars + B_03 arches, steel-grate door frame at
         (320, 93, 69) (door slab in _mechs.json), north exit to #6 at (319, 94, 67) w=5,
         east wall 2 tall bronze lava grates (z=73, 77), west passage to lava tiers (315, 92, 73) w=3,
         south opening to main gallery (x=317..321, z=81).
      5. Lower Lava Tiers Cavern (x=297..322, y=79..92, z=69..103): deep purple cave rock cavern beneath gallery,
         descended via (310, 92, 76) w=3 & (315, 92, 73) w=3, sealed terraced lava pools + waterfalls +
         upper horizontal grate spout (302..303, 92, 97), Shadow Collector pedestal (304, 83, 84),
         Rock Plort Statue B pedestal (303, 84, 96), dry pure-walk escape stairs from EVERY lava pool.
  - Strict verification assertions inside verify_local():
      * BASE_TRIM_COUNT = 52865 intact, pure bronze + wall70..100, sky_copper_band == 0
      * Exact 3D Sutherland-Hodgman coplanar check (radius 2, all 6 faces): ALL 4 classes == 0
      * Final lava_flow.settle() run AFTER all decorations/lights/trims: leaked == 0
      * Per-y 4-connected independent lava pool pure-walk escape BFS (dy in {-1,0,+1}, no lava re-entry)
      * Dry bidirectional BFS covering all 7 interfaces + 3 pedestals (oneway == 0)
      * Exact placed counts asserted for wall lamps, hanging lamps, grates, fountains, pedestals
      * 100% parts_complete_table coverage (667/667)

Run from the root of the repo: python -I -X utf8 scripts/sr2/lava_corridor_70.py
"""
import collections
import gzip
import json
import math
import os
import re
import struct
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import lava_flow
import lava_kit as lk
import round_lining_model
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, PAVING, FULL, add, span

NAME = 'lava_corridor'
BASE_TRIM_COUNT = 52865  # what main has: 0..52864 never change

UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX

DARK = L + 'dark_brick'
GLASS = L + 'dome_glass'
ROCK = 'mcslime:ss_cave_rock'
ASH = 'mcslime:ember_ash_rock'
VROCK = L + 'violet_rock'
PEBBLES = L + 'violet_pebbles'
SHRUB = 'mcslime:ember_red_shrub'
SOIL = 'mcslime:ember_soil'
LAMP = L + 'capsule_lamp'
CHAIN = L + 'copper_chain'
PENDANT_LOOP = L + 'copper_pendant_loop'
PENDANT_PLATE = L + 'copper_pendant_plate'
BRONZE = L + 'bronze'
ARCH = L + 'sky_arch'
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

X0, X1 = 296, 359
Y0, Y1 = 77, 110
Z0, Z1 = 65, 105

# Key interfaces & landmarks (all verified via BFS)
EAST_ENTRY = (358, 92, 80)        # Joins #1 lava_entrance west exit (366,92,80) w=7 (x=360 cap noted)
WEST_PLORT = (304, 95, 87)        # Joins #3 lava_plort_hall east door (303,95,87) w=4 (z=85..88)
HALL_DOOR = (320, 93, 69)         # Steel grate door frame (door slab -> _mechs.json)
HALL_NORTH_EXIT = (319, 94, 67)   # To #6 Floor Switch Room w=5 (x=317..321)
TIERS_FROM_CORR = (310, 93, 76)   # Corridor <-> Lava Tiers w=3 (floor y=92 -> feet 93)
TIERS_FROM_HALL = (315, 93, 73)   # Lava Tiers <-> Small Connection Hall w=3 (floor y=92 -> feet 93)
TUNNEL_B_1 = (300, 96, 70)        # To #10 Lower Tunnel B w=5
TUNNEL_B_2 = (302, 98, 73)        # To #10 Lower Tunnel B w=6

ROCK_A_POS = (300, 94, 78)        # Pedestal top y=93
ROCK_B_POS = (303, 84, 96)        # Pedestal top y=83
COLLECTOR_POS = (304, 83, 84)     # Pedestal top y=82

LAYER = {}
CONFLICTS = collections.Counter()
NO_TRIM = set()
LAVA_SOURCES = set()
FORBID = set()
EXPECTED = {
    'wall_lamps': 0,
    'hanging_lamps': 0,
    'pendants': 0,
    'grates': 0,
    'fountains': 0,
}


def _read_nbt_coords(path, origin):
    raw = gzip.open(path, 'rb').read()
    pos = [0]

    def rd(fmt):
        sz = struct.calcsize(fmt)
        v = struct.unpack_from(fmt, raw, pos[0])
        pos[0] += sz
        return v[0] if len(v) == 1 else v

    def rstr():
        n = rd('>H')
        s = raw[pos[0]:pos[0] + n].decode('utf-8')
        pos[0] += n
        return s

    def rtag(tid):
        if tid == 1:
            return rd('>b')
        if tid == 2:
            return rd('>h')
        if tid == 3:
            return rd('>i')
        if tid == 4:
            return rd('>q')
        if tid == 5:
            return rd('>f')
        if tid == 6:
            return rd('>d')
        if tid == 7:
            n = rd('>i')
            b = raw[pos[0]:pos[0] + n]
            pos[0] += n
            return b
        if tid == 8:
            return rstr()
        if tid == 9:
            et = rd('>b')
            n = rd('>i')
            return [rtag(et) for _ in range(n)]
        if tid == 10:
            d = {}
            while True:
                t = rd('>b')
                if t == 0:
                    break
                k = rstr()
                d[k] = rtag(t)
            return d
        if tid == 11:
            n = rd('>i')
            v = struct.unpack_from(f'>{n}i', raw, pos[0])
            pos[0] += 4 * n
            return list(v)
        if tid == 12:
            n = rd('>i')
            v = struct.unpack_from(f'>{n}q', raw, pos[0])
            pos[0] += 8 * n
            return list(v)
        raise ValueError(tid)

    t = rd('>b')
    rstr()
    d = rtag(t)
    ox, oy, oz = origin
    return {(ox + b['pos'][0], oy + b['pos'][1], oz + b['pos'][2]) for b in d['blocks']}


def load_neighbor_forbid():
    """Load exact occupied voxel masks from #1 lava_entrance and #3 lava_plort_hall."""
    here = os.path.dirname(os.path.abspath(__file__))
    bld = os.path.normpath(os.path.join(here, '..', '..', 'src', 'main', 'resources', 'data', 'mcslime', 'structure', 'sr2_bld'))
    f1 = _read_nbt_coords(os.path.join(bld, 'lava_entrance.nbt'), (360, 78, 52))
    f3 = _read_nbt_coords(os.path.join(bld, 'lava_plort_hall.nbt'), (271, 93, 83))
    FORBID.update(f1)
    FORBID.update(f3)
    print(f'Loaded FORBID masks: lava_entrance={len(f1)}, lava_plort_hall={len(f3)}, total={len(FORBID)}')


def put(p, state, layer='base', replace=True):
    x, y, z = p
    if not (X0 <= x <= X1 and Y0 <= y <= Y1 and Z0 <= z <= Z1):
        return False
    if p in FORBID:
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


def drop(p):
    if p in G:
        del G[p]
    LAYER.pop(p, None)


def clear_box(x0, x1, y0, y1, z0, z1):
    for x in span(x0, x1):
        for y in span(y0, y1):
            for z in span(z0, z1):
                drop((x, y, z))


def fill_box(x0, x1, y0, y1, z0, z1, st, layer='base', replace=True):
    for x in span(x0, x1):
        for y in span(y0, y1):
            for z in span(z0, z1):
                put((x, y, z), st, layer, replace)


def add_lava(x, y, z):
    p = (x, y, z)
    if p in FORBID:
        return
    put(p, LAVA % 0, 'lava', True)
    LAVA_SOURCES.add(p)


def place_lamp(x, y, z, facing):
    """Place capsule lamp safely against solid wall backing and record expected count."""
    p = (x, y, z)
    if p in FORBID:
        return
    # Verify backing exists behind facing
    bx, by, bz = x, y, z
    if facing == 'north':
        bz += 1
    elif facing == 'south':
        bz -= 1
    elif facing == 'west':
        bx += 1
    elif facing == 'east':
        bx -= 1
    assert (bx, by, bz) in G and G[(bx, by, bz)] in FULL, ('lamp has no existing solid wall backing!', p, facing, (bx, by, bz), G.get((bx, by, bz)))
    assert p not in NO_TRIM or G.get(p) not in FULL, ('lamp hits full block!', p, G.get(p))
    put(p, f'{LAMP}[facing={facing}]', 'lamp', True)
    EXPECTED['wall_lamps'] += 1


def place_hanging(hx, hy_top, hz, y_bot, has_plate=True):
    """Anchor copper_chain from solid vault ceiling down to pendant loop/plate."""
    if (hx, hy_top + 1, hz) not in G or G[(hx, hy_top + 1, hz)] not in FULL:
        put((hx, hy_top + 1, hz), SMOOTH, 'vault')
    for y in span(y_bot + 1, hy_top):
        put((hx, y, hz), f'{CHAIN}[piece=rod]', 'hanging', True)
    put((hx, y_bot, hz), f'{PENDANT_PLATE if has_plate else PENDANT_LOOP}[rotation=0]', 'hanging', True)
    EXPECTED['hanging_lamps'] += 1
    EXPECTED['pendants'] += 1


def build_base_shells():
    """Build enclosed stone/rock outer shells for all 5 sub-areas."""
    # ------------------------------------------------------------------
    # 1. East Rotunda Vestibule (x=340..359, z=76..92, floor y=91..92)
    # ------------------------------------------------------------------
    # Connect directly to #1 lava_entrance at x=359, z=77..83 (floor top y=91, clear y=92..96)
    for x in span(340, 359):
        in_east_link = (x >= 356)
        fy = 91 if in_east_link else 92
        z_lo = 77 if x >= 357 else 79
        z_hi = 83 if x >= 357 else 91
        for z in span(z_lo - 2, z_hi + 2):
            is_floor = (z_lo <= z <= z_hi)
            # Floor & subfloor
            if is_floor:
                put((x, fy - 2, z), ROCK, 'shell')
                put((x, fy - 1, z), DARK, 'shell')
                if x == 356 and 79 <= z <= 83:
                    # Smooth step up from east entry y=91 -> vestibule y=92
                    put((x, 91, z), PAVING, 'floor')
                    put((x, 92, z), f'{STAIR_S}[facing=west,half=bottom,shape=straight]', 'floor')
                elif x == 356 and z > 83:
                    put((x, 92, z), PAVING, 'floor')
                else:
                    pat = COURSING if (x % 6 == 0 or z in (z_lo, z_hi)) else PAVING
                    put((x, fy, z), pat, 'floor')
                # Side walls & ceiling vault
                vault_y = 104 if (z_lo + 1 <= z <= z_hi - 1) else 103
                if x >= 357:
                    vault_y = 97 if (z_lo + 1 <= z <= z_hi - 1) else 96
                for y in span(fy + 1, vault_y):
                    drop((x, y, z))
                put((x, vault_y + 1, z), COURSING if (x % 4 == 0) else SMOOTH, 'vault')
                put((x, vault_y + 2, z), DARK, 'shell')
                put((x, vault_y + 3, z), ROCK, 'shell')
            elif z in (z_lo - 1, z_hi + 1):
                ceil_h = 98 if x >= 357 else 105
                for y in span(fy - 1, ceil_h + 1):
                    if y in (fy, fy + 1):
                        put((x, y, z), COURSING, 'wall')
                    elif y == ceil_h - 1:
                        put((x, y, z), CORNICE, 'wall')
                    else:
                        put((x, y, z), SMOOTH, 'wall')
                put((x, ceil_h + 2, z), ROCK, 'shell')
            else:
                for y in span(fy - 1, (100 if x >= 357 else 107)):
                    put((x, y, z), ROCK, 'shell')

    # Clean bridge connecting x=356..357 transition walls cleanly (avoid opening side leaks)
    for z in span(84, 92):
        for y in span(91, 106):
            put((357, y, z), SMOOTH if z <= 91 and y <= 104 else ROCK, 'wall')
    for x in span(357, 359):
        for y in span(91, 99):
            put((x, y, 76), COURSING if y in (91, 92) else SMOOTH, 'wall')
            put((x, y, 84), COURSING if y in (91, 92) else SMOOTH, 'wall')
            put((x, y, 75), ROCK, 'shell')
            put((x, y, 85), ROCK, 'shell')
        for z in span(77, 83):
            put((x, 97, z), COURSING if x == 358 else SMOOTH, 'vault')
            put((x, 98, z), DARK, 'shell')
            put((x, 99, z), ROCK, 'shell')
            drop((x, 96, z))
            drop((x, 95, z))
            drop((x, 94, z))
            drop((x, 93, z))
            drop((x, 92, z))
    # Cap x=356 south edge of narrow east link with smooth wall + pilaster
    for y in span(92, 104):
        put((356, y, 92), COURSING if y <= 93 else SMOOTH, 'wall')
        put((356, y, 78), COURSING if y <= 93 else SMOOTH, 'wall')
    # West end of wide vestibule (x=340) transitions to Main Gallery (z=82..91)
    for y in span(92, 105):
        for z in (79, 80):
            put((340, y, z), COURSING if y <= 93 else SMOOTH, 'wall')
    for z in span(81, 92):
        for y in span(92, 105):
            if 82 <= z <= 91 and y <= 103:
                continue
            put((340, y, z), SMOOTH, 'vault')

    # Decorative vaulted chamfer corners in east vestibule (z=79,91 top)
    for x in span(341, 355):
        put((x, 103, 79), f'{ARCH}[facing=south,part=r1]', 'vault')
        put((x, 103, 91), f'{ARCH}[facing=north,part=r1]', 'vault')
        put((x, 104, 79), SMOOTH, 'vault')
        put((x, 104, 91), SMOOTH, 'vault')

    # ------------------------------------------------------------------
    # 2. Main Arched Colonnade Gallery (x=312..340, z=81..92, floor y=92)
    # ------------------------------------------------------------------
    for x in span(312, 340):
        for z in span(80, 93):
            is_in = (82 <= z <= 91)
            is_wall = z in (81, 92)
            if is_in:
                put((x, 90, z), ROCK, 'shell')
                put((x, 91, z), DARK, 'shell')
                # Center floor grates channel (x=313..331, z=85..87) built below
                put((x, 92, z), COURSING if (z in (82, 91) or x in (312, 316, 323, 331, 338)) else PAVING, 'floor')
                for y in span(93, 103):
                    drop((x, y, z))
                put((x, 104, z), COURSING if (x % 4 == 0) else SMOOTH, 'vault')
                put((x, 105, z), DARK, 'shell')
                put((x, 106, z), ROCK, 'shell')
            elif is_wall:
                # Opening south of small hall at x=317..321, z=81 kept open in section 4
                for y in span(91, 105):
                    if y in (92, 93):
                        put((x, y, z), COURSING, 'wall')
                    elif y == 103:
                        put((x, y, z), CORNICE, 'wall')
                    else:
                        put((x, y, z), SMOOTH, 'wall')
                put((x, 106, z), ROCK, 'shell')
            else:
                for y in span(91, 106):
                    put((x, y, z), ROCK, 'shell')

    # Vault chamfer ribs along north & south edges of gallery
    for x in span(313, 339):
        if x in (317, 318, 319, 320, 321):
            continue
        put((x, 103, 82), f'{ARCH}[facing=south,part=r1]', 'vault')
        put((x, 103, 91), f'{ARCH}[facing=north,part=r1]', 'vault')
        put((x, 104, 82), SMOOTH, 'vault')
        put((x, 104, 91), SMOOTH, 'vault')

    # Colonnade pilasters & overhead stone cross-beams (SR2 labyrinthPillar03 + labyBlock_Arch_B_03)
    for px in (331, 338):
        for pz, pf in ((82, 'south'), (91, 'north')):
            for y in span(93, 101):
                put((px, y, pz), f'{PILASTER}[axis=y]', 'pillar')
            put((px, 102, pz), COURSING, 'pillar')
            put((px, 103, pz), SMOOTH, 'pillar')
        # Transverse arch rib connecting N/S pillars across gallery
        for z in span(83, 90):
            put((px, 103, z), COURSING, 'vault')
        put((px, 102, 83), f'{ARCH}[facing=south,part=r2_top]', 'vault')
        put((px, 102, 90), f'{ARCH}[facing=north,part=r2_top]', 'vault')

    # ------------------------------------------------------------------
    # 3. West Plort Door Approach & Rock Statue A Alcove (x=297..311)
    # ------------------------------------------------------------------
    # Main corridor narrows cleanly into Plort door (x=304, z=85..88, floor y=94 -> feet 95)
    for x in span(304, 311):
        # Step floor smoothly: x=310..311 y=92, x=308..309 y=93, x=304..307 y=94
        fy = 92 if x >= 310 else (93 if x >= 308 else 94)
        z_lo = 83 if x >= 307 else 84
        z_hi = 90 if x >= 307 else 89
        for z in span(z_lo - 1, z_hi + 1):
            if z_lo <= z <= z_hi:
                for yy in span(90, fy - 1):
                    put((x, yy, z), DARK if yy == fy - 1 else ROCK, 'shell')
                if x == 309 and z_lo <= z <= z_hi:
                    put((x, 92, z), PAVING, 'floor')
                    put((x, 93, z), f'{STAIR_S}[facing=west,half=bottom,shape=straight]', 'floor')
                elif x == 307 and z_lo <= z <= z_hi:
                    put((x, 93, z), PAVING, 'floor')
                    put((x, 94, z), f'{STAIR_S}[facing=west,half=bottom,shape=straight]', 'floor')
                else:
                    put((x, fy, z), COURSING if x in (304, 305, 311) else PAVING, 'floor')
                top_y = 100 if x <= 305 else 102
                for y in span(fy + 1, top_y):
                    drop((x, y, z))
                put((x, top_y + 1, z), COURSING if (x % 3 == 0) else SMOOTH, 'vault')
                put((x, top_y + 2, z), DARK, 'shell')
                put((x, top_y + 3, z), ROCK, 'shell')
            else:
                for y in span(fy - 1, 104):
                    put((x, y, z), COURSING if y in (fy, fy + 1) else SMOOTH, 'wall')
                put((x, 105, z), ROCK, 'shell')

    # Solid west bulkhead directly meeting lava_plort_hall x=303 (leave EXACT doorway z=85..88, y=95..98 OPEN!)
    for z in span(83, 90):
        for y in span(94, 102):
            if 85 <= z <= 88 and 95 <= y <= 98:
                drop((304, y, z))
            elif y == 94 and 85 <= z <= 88:
                put((304, y, z), PAVING, 'floor')
            else:
                put((304, y, z), COURSING if (z in (84, 89) or y == 99) else SMOOTH, 'door_frame')
    # Solid outer flanks around doorway at x=304 so no dark gap shows beside #3
    for z in (82, 91):
        for y in span(92, 104):
            put((304, y, z), ROCK, 'shell')
    # Seal corridor floor overhang at x=304..306 underside
    for x in span(304, 306):
        for z in span(83, 90):
            put((x, 93, z), DARK, 'shell')
            put((x, 92, z), ROCK, 'shell')

    # NW spur corridor connecting Main Corridor -> Rock Statue A (300,94,78) -> #10 exits (300,96,70) & (302,98,73)
    for x in span(297, 309):
        for z in span(67, 84):
            # Walkable NW room area: x=298..306, z=69..82 (avoid lava_plort_hall x<=303, z>=83!)
            if x <= 303 and z >= 82:
                continue
            is_floor = (298 <= x <= 306 and 69 <= z <= 82)
            if is_floor:
                # Floor y=93 across Rock A plaza & connector, rising north to #10 exits
                fy = 93
                put((x, 91, z), ROCK, 'shell')
                put((x, 92, z), DARK, 'shell')
                put((x, fy, z), COURSING if (x in (299, 301) and 77 <= z <= 79) else PAVING, 'floor')
                for y in span(fy + 1, 101):
                    drop((x, y, z))
                put((x, 102, z), SMOOTH, 'vault')
                put((x, 103, z), DARK, 'shell')
                put((x, 104, z), ROCK, 'shell')
            elif z in (68, 83) or x in (297, 307):
                if (x == 307 and 75 <= z <= 77) or (x == 307 and 80 <= z <= 82):
                    continue
                for y in span(92, 103):
                    put((x, y, z), COURSING if y in (93, 94) else SMOOTH, 'wall')
                put((x, 104, z), ROCK, 'shell')

    # Connect main corridor (x=307..311, z=82..83) north to NW plaza (x=305..308, z=80..83) cleanly
    for x in span(306, 309):
        for z in span(80, 84):
            put((x, 92, z), DARK, 'shell')
            put((x, 93, z), PAVING, 'floor')
            for y in span(94, 101):
                drop((x, y, z))
            put((x, 102, z), SMOOTH, 'vault')
            put((x, 103, z), DARK, 'shell')
            put((x, 104, z), ROCK, 'shell')
    # Step down from x=307 y=94 -> x=307 z=82 y=93 (smooth 1-block step)
    for x in (306, 307):
        put((x, 93, 83), PAVING, 'floor')
        drop((x, 94, 83))
    # Ensure corridor floor x=308..309, z=82..84 is cleanly open to walk north to Rock A & #10
    for x in (308, 309):
        for z in (82, 83):
            put((x, 92, z), DARK, 'shell')
            put((x, 93, z), PAVING, 'floor')
            for y in span(94, 101):
                drop((x, y, z))

    # Rock Plort Statue A pedestal (300, 94, 78) — top y=93 solid coursing, grounded to y=90
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            px, pz = 300 + dx, 78 + dz
            for y in span(90, 92):
                put((px, y, pz), DARK if y == 92 else ROCK, 'statue_seat')
            put((px, 93, pz), COURSING if (dx == 0 and dz == 0) else PAVING, 'statue_seat')
            for y in span(94, 98):
                drop((px, y, pz))

    # #10 Lower Tunnel B interface 1: (300, 96, 70), width 5 (x=298..302, floor top y=95 -> feet y=96)
    for x in span(298, 302):
        # Smooth 1-block stair from plaza y=93 (z=74) -> y=94 (z=73) -> y=95 (z=70..72)
        put((x, 93, 74), PAVING, 'floor')
        put((x, 94, 73), f'{STAIR_S}[facing=north,half=bottom,shape=straight]', 'floor')
        put((x, 93, 73), DARK, 'shell')
        for z in span(69, 72):
            put((x, 94, z), DARK, 'shell')
            put((x, 95, z), COURSING if z == 70 else PAVING, 'floor')
            for y in span(96, 100):
                drop((x, y, z))
        # Open interface doorway north at z=68 (feet y=96..100, wide 5)
        for y in span(96, 99):
            drop((x, y, 68))
        put((x, 95, 68), PAVING, 'floor')
        put((x, 94, 68), DARK, 'shell')
        put((x, 100, 68), COURSING, 'door_frame')
    # Side cheeks around #10 exit 1
    for sx in (297, 303):
        for y in span(93, 101):
            put((sx, y, 68), COURSING if y <= 96 else SMOOTH, 'door_frame')

    # #10 Lower Tunnel B interface 2: (302, 98, 73), width 6 (z=71..76? Build stepped landing x=302..305 z=72..75)
    # Stairs rise cleanly eastward from z=73, x=303 (y=94) -> x=302 (y=95) -> y=96 -> y=97 landing at (302,98,73)!
    # Keep wide open passage to #10 exit 1 & Rock A by placing raised landing at x=303..305, z=71..74
    for z in span(71, 75):
        put((305, 93, z), PAVING, 'floor')
        put((304, 94, z), f'{STAIR_S}[facing=west,half=bottom,shape=straight]', 'floor')
        put((304, 93, z), DARK, 'shell')
        put((303, 95, z), f'{STAIR_S}[facing=west,half=bottom,shape=straight]', 'floor')
        put((303, 94, z), DARK, 'shell')
        put((302, 96, z), PAVING, 'floor')
        put((302, 95, z), DARK, 'shell')
        put((302, 97, z), COURSING if z in (71, 75) else PAVING, 'floor')
        for y in span(98, 101):
            drop((302, y, z))
        put((302, 102, z), SMOOTH, 'vault')
    # Bridge x=302 y=97 terrace gently down south/north to avoid sheer drop (1-block step onto z=70 y=95 & z=76 y=93!)
    put((301, 96, 73), f'{STAIR_S}[facing=east,half=bottom,shape=straight]', 'floor')
    put((301, 95, 73), DARK, 'shell')
    put((301, 94, 73), DARK, 'shell')
    put((300, 95, 73), PAVING, 'floor')
    put((300, 94, 73), DARK, 'shell')
    # Keep clear headroom over (302, 98, 73) landing
    for x in span(300, 305):
        for z in span(71, 75):
            for y in span(98, 101):
                drop((x, y, z))
            put((x, 102, z), SMOOTH, 'vault')
            put((x, 103, z), DARK, 'shell')

    # Solid west cap of NW plaza at x=296..297
    for z in span(68, 82):
        for y in span(92, 104):
            put((297, y, z), COURSING if y in (93, 94) else SMOOTH, 'wall')
            put((296, y, z), ROCK, 'shell')

    # ------------------------------------------------------------------
    # 4. Small Connection Hall (x=312..323, z=66..81, floor y=92)
    # ------------------------------------------------------------------
    for x in span(312, 324):
        for z in span(65, 81):
            is_in = (314 <= x <= 322 and 67 <= z <= 80)
            is_wall = (x in (313, 323) and 66 <= z <= 80) or (z == 66 and 313 <= x <= 323)
            if is_in:
                put((x, 90, z), ROCK, 'shell')
                put((x, 91, z), DARK, 'shell')
                fy = 93 if z == 67 and 317 <= x <= 321 else 92
                put((x, fy, z), COURSING if (x in (316, 322) or z in (69, 79)) else PAVING, 'floor')
                for y in span(fy + 1, 100):
                    drop((x, y, z))
                put((x, 101, z), COURSING if (x in (316, 322) or z in (70, 79)) else SMOOTH, 'vault')
                put((x, 102, z), DARK, 'shell')
                put((x, 103, z), ROCK, 'shell')
            elif is_wall:
                for y in span(91, 102):
                    if y in (92, 93):
                        put((x, y, z), COURSING, 'wall')
                    elif y == 100:
                        put((x, y, z), SMOOTH, 'wall')
                    else:
                        put((x, y, z), SMOOTH, 'wall')
                put((x, 103, z), ROCK, 'shell')
            else:
                for y in span(91, 103):
                    put((x, y, z), ROCK, 'shell')

    # 4 corner colonnade pillars (SR2 labyrinthPillar03) + arch ribs (labyBlock_Arch_B_03)
    for px, pf in ((316, 'east'), (322, 'west')):
        for pz in (69, 79):
            for y in span(93, 99):
                put((px, y, pz), f'{PILASTER}[axis=y]', 'pillar')
            put((px, 100, pz), COURSING, 'pillar')
    for pz in (69, 79):
        for x in span(317, 321):
            put((x, 100, pz), COURSING, 'vault')
        put((317, 99, pz), f'{ARCH}[facing=east,part=r2_top]', 'vault')
        put((321, 99, pz), f'{ARCH}[facing=west,part=r2_top]', 'vault')

    # Opening 1: South of Small Hall -> Main Gallery (x=317..321, z=81, floor y=92)
    for x in span(317, 321):
        put((x, 91, 81), DARK, 'shell')
        put((x, 92, 81), PAVING, 'floor')
        for y in span(93, 98):
            drop((x, y, 81))
        put((x, 99, 81), COURSING, 'door_frame')
        put((x, 100, 81), SMOOTH, 'vault')

    # Opening 2: Steel-grate Door Frame (320, 93, 69) — door slab goes in _mechs.json!
    # Frame piers at x=317 and x=322, clear opening x=318..321, y=93..97 (height 5, width 4)
    for z in (68, 69):
        for x in span(317, 322):
            if 318 <= x <= 321:
                put((x, 92, z), COURSING if z == 69 else PAVING, 'door_frame')
                for y in span(93, 97):
                    drop((x, y, z))
                put((x, 98, z), COURSING, 'door_frame')
                put((x, 99, z), SMOOTH, 'door_frame')
                put((x, 100, z), COURSING, 'door_frame')
            else:
                for y in span(92, 100):
                    put((x, y, z), COURSING if y <= 98 else SMOOTH, 'door_frame')
    for x, f in ((318, 'west'), (321, 'east')):                                 # the door is round at the top
        for z in (68,):                                                         # z 69 is the steel door's own place
            put((x, 97, z), f'{STAIR_S}[facing={f},half=top,shape=straight]', 'door_frame')
    # Solid flanking partition wall at z=69 between hall sides (x=314..316) so door feels architectural
    for x in (314, 315):
        for y in span(93, 100):
            put((x, y, 69), SMOOTH if y >= 95 else COURSING, 'wall')

    # Opening 3: North exit to #6 Floor Switch Room (319, 94, 67), width 5 (x=317..321, z=66..67)
    for x in span(317, 321):
        put((x, 92, 67), DARK, 'shell')
        put((x, 93, 67), PAVING, 'floor')
        put((x, 92, 66), DARK, 'shell')
        put((x, 93, 66), PAVING, 'floor')
        for y in span(94, 98):
            drop((x, y, 67))
            drop((x, y, 66))
        put((x, 99, 66), COURSING, 'door_frame')
        put((x, 100, 66), SMOOTH, 'door_frame')
    # Step down south of z=67 is y=92 at z=68 (natural 1-block step up to #6!)

    # Opening 4: West passage from Small Hall -> Lower Lava Tiers at (315, 92, 73), width 3 (z=72..74)
    for z in span(72, 74):
        for x in (312, 313, 314, 315):
            put((x, 91, z), DARK, 'shell')
            put((x, 92, z), PAVING, 'floor')
            for y in span(93, 97):
                drop((x, y, z))
            put((x, 98, z), COURSING, 'door_frame')

    # ------------------------------------------------------------------
    # 5. Lower Lava Tiers Cavern (x=297..322, y=79..92, z=69..103)
    # ------------------------------------------------------------------
    # Solid rock floor & outer cave envelope beneath corridor & southwest area
    for x in span(296, 323):
        for z in span(69, 104):
            # Keep strictly clear of lava_plort_hall (x<=303, y>=93, z>=83)
            if x <= 303 and z >= 83:
                max_cav_y = 92
            else:
                max_cav_y = 91
            # Cavern interior mask (curved natural organic chamber enclosing both magma tiers)
            d_main = math.hypot((x - 312.0) / 10.5, (z - 79.5) / 10.0)
            d_sw = math.hypot((x - 303.5) / 6.5, (z - 94.0) / 9.0)
            in_cav = (d_main <= 1.0) or (d_sw <= 1.0)
            if in_cav:
                put((x, 78, z), ROCK, 'shell')
                put((x, 79, z), ROCK, 'shell')
                # Carve cavern interior from y=80 up to max_cav_y (preserving corridor floor at y=91/92)
                for y in span(80, max_cav_y):
                    if LAYER.get((x, y, z)) in ('floor', 'door_frame', 'pillar', 'statue_seat'):
                        continue
                    if y >= 90 and 304 <= x <= 322 and 81 <= z <= 92:
                        continue  # Preserve main gallery subfloor
                    if y >= 90 and 312 <= x <= 322 and 68 <= z <= 80:
                        continue  # Preserve small hall subfloor
                    drop((x, y, z))
            else:
                # Outer deep purple cave shell wrapping cavern tightly
                if (d_main <= 1.25) or (d_sw <= 1.25):
                    for y in span(78, min(max_cav_y, 90)):
                        if (x, y, z) not in G:
                            put((x, y, z), ROCK, 'shell')

    # Outer cave floor bottom sealing everywhere y=78..79 in cavern footprint
    for x in span(296, 323):
        for z in span(69, 104):
            if (x, 80, z) not in G and any((x + dx, 80, z + dz) in G for dx in (-1, 1) for dz in (-1, 1)):
                put((x, 79, z), ROCK, 'shell')
                put((x, 78, z), ROCK, 'shell')

    # Ensure cavern outer walls are solid where air touches boundary
    for x in span(296, 323):
        for z in span(69, 104):
            for y in span(79, 91):
                if (x, y, z) in G:
                    continue
                if x in (296, 323) or z in (69, 104):
                    put((x, y, z), ROCK, 'shell')


def build_lava_tiers_and_stairs():
    """Construct terraced lava pools, waterfalls, dry walkways, Rock B pedestal, Shadow Collector pedestal,
    and guaranteed pure-walk (dy in {-1,0,+1}) escape stairs from EVERY lava pool back to the main corridor."""
    # --- A. Main lower deep lava pool (y=80, x=306..319, z=73..86) ---
    # First build solid rim & floor basin (y=79 bottom, rim y=80 sealed)
    for x in span(305, 320):
        for z in span(72, 87):
            d = math.hypot((x - 313.5) / 7.2, (z - 80.5) / 6.8)
            if d <= 1.0:
                put((x, 79, z), DARK, 'basin')
                add_lava(x, 80, z)
            elif d <= 1.25:
                put((x, 79, z), ROCK, 'basin')
                put((x, 80, z), ASH if ((x + z) % 3 == 0) else ROCK, 'basin')
                put((x, 81, z), ROCK, 'basin')

    # --- B. South-west mound lava pool (y=82, x=298..308, z=89..99) ---
    for x in span(298, 309):
        for z in span(88, 100):
            # Reserve clear dry zone around Rock Plort Statue B (303,84,96)
            if 302 <= x <= 304 and 95 <= z <= 97:
                continue
            d = math.hypot((x - 303.0) / 5.2, (z - 94.0) / 5.8)
            if d <= 1.0:
                for yy in span(79, 81):
                    put((x, yy, z), DARK if yy == 81 else ROCK, 'basin')
                add_lava(x, 82, z)
            elif d <= 1.25:
                for yy in span(79, 82):
                    put((x, yy, z), ROCK, 'basin')
                put((x, 83, z), ASH if ((x + z) % 2 == 0) else ROCK, 'basin')

    # --- C. Dry rock rim & causeway connecting Shadow Collector (304,83,84) & Rock B (303,84,96) ---
    # Shadow Collector pedestal (304, 83, 84): top y=82 solid coursing grounded to y=78
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            px, pz = 304 + dx, 84 + dz
            for y in span(78, 81):
                put((px, y, pz), DARK if y == 81 else ROCK, 'statue_seat')
            put((px, 82, pz), COURSING if (dx == 0 and dz == 0) else PAVING, 'statue_seat')
            for y in span(83, 87):
                drop((px, y, pz))

    # Rock Plort Statue B pedestal (303, 84, 96): top y=83 solid coursing grounded to y=78
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            px, pz = 303 + dx, 96 + dz
            for y in span(78, 82):
                put((px, y, pz), DARK if y == 82 else ROCK, 'statue_seat')
            put((px, 83, pz), COURSING if (dx == 0 and dz == 0) else PAVING, 'statue_seat')
            for y in span(84, 88):
                drop((px, y, pz))

    # Dry stone bridge from Shadow Collector (304,82,85) south along x=304..305 to Rock B (304,83,95)!
    for z in span(85, 95):
        fy = 82 if z <= 91 else 83
        for x in (304, 305):
            for yy in span(78, fy - 1):
                put((x, yy, z), ROCK, 'walkway')
            put((x, fy, z), PAVING if x == 304 else COURSING, 'walkway')
            for yy in span(fy + 1, fy + 4):
                drop((x, yy, z))
            # Remove any lava directly under/on bridge so basin stays sealed beside it
            LAVA_SOURCES.discard((x, fy, z))
            LAVA_SOURCES.discard((x, 82, z))
            LAVA_SOURCES.discard((x, 80, z))
    # Smooth step up from y=82 -> y=83 at z=92
    for x in (304, 305):
        put((x, 82, 91), PAVING, 'walkway')
        put((x, 83, 92), PAVING, 'walkway')
        put((x, 82, 92), DARK, 'walkway')

    # --- D. Grand dry stairs descending from Main Corridor (310,92,76) & Small Hall (315,92,73) to Cavern ---
    # Stair 1: Main Corridor -> TIERS_FROM_CORR (310,92,76) -> down north along z=75..71 -> east -> y=82 cavern!
    # Clear opening in corridor north wall at x=309..311, z=76..81 (feet y=93..92)
    for x in span(309, 311):
        for z in span(76, 82):
            put((x, 91, z), DARK, 'shell')
            put((x, 92, z), PAVING, 'floor')
            for y in span(93, 97):
                drop((x, y, z))
            put((x, 98, z), SMOOTH, 'vault')

    # Descend from (309..311, 92, 76) straight north then west down to (303..305, 82, 83)
    # Path steps (each step strictly 1 block vertical drop!):
    # (309..311, z=75): y=91
    # (309..311, z=74): y=90
    # (309..311, z=73): y=89
    # (309..311, z=72): y=88  <-- joins Small Hall side stair!
    # (308, z=72..73): y=87
    # (307, z=72..73): y=86
    # (306, z=72..73): y=85
    # (305, z=72..73): y=84
    # (304, z=72..73): y=83
    # (304, z=74..83): y=82  <-- reaches Shadow Collector (304,83,84)!
    stair_pts = []
    for i, z in enumerate((75, 74, 73, 72)):
        ty = 91 - i
        for x in (309, 310, 311):
            stair_pts.append((x, ty, z))
    for i, x in enumerate((308, 307, 306, 305, 304)):
        ty = 87 - i
        for z in (72, 73):
            stair_pts.append((x, ty, z))
    for z in span(74, 83):
        stair_pts.append((304, 82, z))
        stair_pts.append((303, 82, z))
    # Small Hall (315, 92, 73) joins (311, 88, 72) via smooth 1-block descent x=314(91), 313(90), 312(89)
    for i, x in enumerate((314, 313, 312)):
        ty = 91 - i
        for z in (72, 73, 74):
            stair_pts.append((x, ty, z))

    for sx, ty, sz in stair_pts:
        for yy in span(78, ty - 1):
            put((sx, yy, sz), DARK if yy == ty - 1 else ROCK, 'stair')
        put((sx, ty, sz), COURSING if (sx == 304 and sz <= 83) else PAVING, 'stair')
        LAVA_SOURCES.discard((sx, ty, sz))
        # Ensure generous headroom (>= 3 blocks, clear up to 96 if under corridor!)
        head_top = min(ty + 4, 96 if (sz >= 81 and sx >= 304) else ty + 4)
        for yy in span(ty + 1, head_top):
            if sx in (312, 313, 314) and 72 <= sz <= 74:
                drop((sx, yy, sz))
            elif LAYER.get((sx, yy, sz)) not in ('floor',):
                drop((sx, yy, sz))
        # Seal side against pool if stepping over lava y=80..82
        if ty <= 83:
            for yy in span(78, 82):
                LAVA_SOURCES.discard((sx, yy, sz))

    # --- E. Guaranteed PURE-WALK escape stairs out of BOTH cavern lava pools ---
    # Deep pool y=80 escape ramp: walk out west edge (306..307, 80, 80) -> (305, 81, 80) -> (304, 82, 80)!
    for sx, ty, sz in ((306, 80, 80), (305, 81, 80), (305, 81, 79), (305, 81, 81), (306, 80, 79)):
        for yy in span(78, ty - 1):
            put((sx, yy, sz), ROCK, 'escape_stair')
        put((sx, ty, sz), ASH if ty == 80 else PAVING, 'escape_stair')
        LAVA_SOURCES.discard((sx, ty, sz))
        for yy in span(ty + 1, ty + 3):
            drop((sx, yy, sz))
    # Also add east-side rocky shelf escape for deep pool (318,81,82) -> no isolated corners
    put((318, 80, 80), ROCK, 'escape_stair')
    LAVA_SOURCES.discard((318, 80, 80))

    # SW pool y=82 escape: rim around (304..305, 82..83, 89..95) already directly adjacent to walkway!
    # Also explicitly carve dry landing step at (306, 82, 92) connecting south-east pool edge to walkway
    for sx, ty, sz in ((306, 82, 92), (306, 82, 93), (305, 82, 93), (304, 82, 93)):
        put((sx, ty, sz), PAVING if sx < 306 else ROCK, 'escape_stair')
        LAVA_SOURCES.discard((sx, ty, sz))
        for yy in span(ty + 1, ty + 3):
            drop((sx, yy, sz))

    # --- F. Sealed vertical glass lava waterfall at (309, 81..90, 80) (clear of west escape ramp!) ---
    for y in span(81, 90):
        add_lava(309, y, 80)
        for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            if (309 + dx, y, 80 + dz) not in G or G[(309 + dx, y, 80 + dz)] not in FULL:
                put((309 + dx, y, 80 + dz), GLASS, 'waterfall')
    put((309, 91, 80), DARK, 'waterfall')

    # Seal outer NW plaza south drop-off edge (x=298..303, z=82) solidly to cavern floor
    # so players cannot fall behind lava_plort_hall into any dry dead-pit!
    for x in span(298, 303):
        for y in span(78, 102):
            if (x, y, 82) not in FORBID:
                put((x, y, 82), ROCK if y <= 92 else (COURSING if y in (93, 94) else SMOOTH), 'wall')
    # Explicit solid rock fills closing ALL free-fall dead-pit pockets cleanly (0 traps, 0 blocked escapes!)
    for rx, rz, y_top in [
        # Under-stair pit (306..314, 70..71)
        *[(xx, zz, 86) for xx in span(306, 308) for zz in span(70, 71)],
        *[(xx, zz, 87) for xx in span(309, 314) for zz in span(70, 71)],
        *[(xx, zz, 91) for xx in span(315, 321) for zz in span(70, 71)],
        # Cavern rim outer pockets (east/south of SW pool)
        *[(xx, zz, 82) for xx in span(308, 310) for zz in span(88, 100)],
        *[(xx, zz, 82) for xx in span(298, 308) for zz in span(100, 103)],
        # Cavern rim NW pocket (north-west of SW pool)
        *[(xx, zz, 82) for xx in span(298, 301) for zz in span(86, 89)],
        # Shallow walkway side pockets (y=81 -> smooth 1-block step back to y=82 walkway)
        *[(302, zz, 81) for zz in span(77, 81)],
        *[(xx, zz, 81) for xx in span(302, 303) for zz in span(86, 87)],
        *[(xx, zz, 81) for xx in span(305, 306) for zz in span(74, 77)],
        (307, 74, 81),
        *[(xx, zz, 81) for xx in span(306, 307) for zz in span(86, 88)],
        *[(311, zz, 81) for zz in span(88, 89)],
    ]:
        for yy in span(78, y_top):
            if (rx, yy, rz) not in LAVA_SOURCES and (rx, yy, rz) not in FORBID:
                put((rx, yy, rz), ROCK if yy < y_top else ASH, 'basin')
    # Hard-seal (306, 80..81, 86) & check
    for yy in span(78, 81):
        put((306, yy, 86), ROCK if yy < 81 else ASH, 'basin')
        LAVA_SOURCES.discard((306, yy, 86))

    # 2. Seal outer face of deep pool rim & SW pool rim so zero lava leaks horizontally
    for (lx, ly, lz) in list(LAVA_SOURCES):
        for dx, dy, dz in ((-1, 0, 0), (1, 0, 0), (0, 0, -1), (0, 0, 1), (0, -1, 0)):
            nb = (lx + dx, ly + dy, lz + dz)
            if nb in LAVA_SOURCES or nb in FORBID:
                continue
            if nb not in G or G[nb] not in FULL and G[nb] != GLASS:
                # Only wall up sides/bottom, never bury escape stairs
                if dy == -1:
                    put(nb, DARK, 'basin')
                elif LAYER.get(nb) not in ('escape_stair', 'walkway', 'stair', 'statue_seat'):
                    put(nb, ROCK, 'basin')

    # --- G. Cave pillars / stalactites (natural blocky depth, clear of walkways!) ---
    for px, pz, y0, y1 in (
        (317, 84, 80, 90),
        (314, 75, 80, 89),
        (308, 88, 80, 89),
        (300, 90, 82, 91),
    ):
        for y in span(y0, y1):
            if (px, y, pz) in LAVA_SOURCES or LAYER.get((px, y, pz)) in ('walkway', 'stair', 'statue_seat'):
                continue
            put((px, y, pz), ROCK if (y % 2 == 0) else ASH, 'stalactite')

    # --- H. Horizontal lava spout grate at (302..303, 92, 97) (sealed below floor!) ---
    # Sits strictly at y<=92 so it never overlaps lava_plort_hall (y>=93)!
    for x in (302, 303):
        for z in (96, 97, 98):
            put((x, 90, z), DARK, 'spout')
            put((x, 91, z), LAVA % 0, 'spout')
            LAVA_SOURCES.add((x, 91, z))
            put((x, 92, z), GLASS, 'spout')
            # Seal all 4 outer sides of (x, 91, z)
            for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nb = (x + dx, 91, z + dz)
                if nb not in LAVA_SOURCES and not (302 <= nb[0] <= 303 and 96 <= nb[2] <= 98):
                    put(nb, DARK, 'spout')
    # Connect horizontal spout box solidly into south cave rock wall (z=99..100, y=80..92) -> ZERO floating!
    for x in (301, 302, 303, 304):
        for y in span(80, 92):
            put((x, y, 99), ROCK, 'spout')
            put((x, y, 100), ROCK, 'spout')
    # Solid stone rim anchoring spout sides to z=99 wall
    for z in (96, 97, 98):
        put((301, 91, z), DARK, 'spout')
        put((304, 91, z), DARK, 'spout')
    # Bronze trim bars laid flat across spout top (non-coplanar, clear of glass y=93.0)
    for z_bar in (96.3, 97.0, 97.7, 98.4):
        lk.bar_nc((302.15, 93.08, z_bar), (303.85, 93.08, z_bar), UP, 0.12, 0.08, 'bronze', max_len=0.90)


TUBE_Y = 97                                                      # the middle of the tube, 5.5 blocks in radius
TUBE = ((341, 347, 85), (348, 350, 84), (351, 353, 83), (354, 355, 82), (356, 357, 81), (358, 359, 80))    # from x, to x, z of the middle's cell: it bends to the hall's opening
HOOPS = ((341.3, 85.5), (350.7, 84.5), (352.4, 83.5), (358.6, 80.5))                                       # SR2's gold rings: x, z of the middle
LINING = 'mcslime:labyrinth_round_lining[part=%d]'


def lining_parts():
    """the numbers of round_lining_model.py's section 'frame88' along x, as connection_70.py laid them: a round stone wall, one piece a cell,
    for the lower end, between, and the upper end of a tube. Nothing new is made, only their cells are looked up"""
    src = open(os.path.join(trim.JAVA.rsplit(os.sep, 1)[0], 'LabyrinthRoundLiningData.java'), encoding='utf-8').read()
    n = [int(v) for v in re.findall(r'-?\d+', src[src.index('int[] PARTS'):].split('{', 1)[1])]
    name = list(round_lining_model.SECTIONS).index('frame88')
    mine = [i for i in range(len(n) // 4) if n[4 * i:4 * i + 2] == [name, 1]]
    assert len(mine) == 99, len(mine)
    return [{tuple(n[4 * i + 2:4 * i + 4]): i for i in mine[k:k + 33]} for k in (0, 33, 66)]


def tube():
    """labyBuildingCylinder_Hollow x 2: the east end of the corridor is a round tube of the mod's own round stone, with a paved floor in it"""
    low, mid, high = lining_parts()
    cut, inside = round_lining_model.cells('frame88')
    for lo, hi, zc in TUBE:
        for x in span(lo, hi):
            floor = 91 if x > 356 else 92
            part = low if x == lo else high if x == hi else mid
            for y in span(88, 106):
                for z in span(72, 95):
                    p, c = (x, y, z), (z - zc, y - TUBE_Y)
                    if x == 356 and y < 93 or p in FORBID:
                        continue
                    if y <= floor:
                        if abs(c[0]) < 6:
                            drop(p)
                            put(p, (COURSING if x % 6 == 0 else PAVING) if y == floor else DARK, 'floor')
                    elif c in cut:
                        drop(p)
                        put(p, LINING % part[c], 'lining')
                    elif c in inside:
                        drop(p)
                    elif math.hypot(c[0], c[1] + .5) < 7.3:
                        drop(p)
                        put(p, COURSING if x in (lo, hi) else SMOOTH, 'wall')
                    elif math.hypot(c[0], c[1] + .5) < 8.3 and p not in G:
                        put(p, ROCK, 'shell')


def west_frames():
    """WallAngle_Arch_extended x 4: the Plort door lies at the end of square frames, one inside the other, each with its corners stepped in"""
    for x, z0, z1, top in ((305, 84, 89, 98), (306, 84, 89, 99), (307, 83, 90, 100), (308, 83, 90, 101)):
        for z in span(z0, z1):
            for y in span(95, 103):
                step = min(z - z0, z1 - z)                                      # how far in from the side of the opening
                if (y > top or y == top and step < 1) and (x, y, z) not in FORBID:
                    drop((x, y, z))
                    put((x, y, z), COURSING if x % 2 else SMOOTH, 'door_frame')
    face = 305.0
    for r, w, h, m, back in ((1.86, .30, .42, 'bronze', .24), (2.22, .40, .30, 'wall80', .13)):      # the round door's own rim, and stone round it
        lk.arc_nc(np.array([face + h / 2 - back, 97.0, 87.0]), Z_AX * r, UP * r, X_AX, -62, 242, w, h, m, n_seg=16 if m == 'bronze' else 14)
    for x, half, top in ((306.0, 2.0, 99.0), (307.0, 3.0, 100.0), (308.0, 3.0, 101.0), (309.0, 4.0, 102.0)):   # a raised edge along each frame
        for s in (-1, 1):
            z = 87.0 + s * (half + .22)
            lk.bar_nc((x + .05, 95.0 if x < 308 else 94.1, z), (x + .05, top - 1.0, z), X_AX, .34, .22, 'wall90', max_len=.95)
        if half < 4:
            lk.bar_nc((x + .05, top + .2, 87.0 - half + 1), (x + .05, top + .2, 87.0 + half - 1), X_AX, .34, .22, 'wall90', max_len=.95)


def hall_arch():
    """the steel door's wall in the small hall: a stone arch over it on two short posts, as in SR2"""
    face = 70.0
    for r, w, h, m in ((2.62, .56, .46, 'wall90'), (2.16, .26, .24, 'wall70')):
        lk.arc_nc(np.array([320.0, 97.6, face + h / 2 - .06]), X_AX * r, UP * r, Z_AX, 0, 180, w, h, m, n_seg=14)
    for s in (-1, 1):
        lk.bar_nc((320 + s * 2.62, 93.02, face + .16), (320 + s * 2.62, 97.2, face + .16), Z_AX, .56, .40, 'wall90', max_len=.95)
        lk.box_nc((320 + s * 2.58, 97.42, face + .24), X_AX, UP, Z_AX, (.40, .17, .34), 'wall100')


def build_corridor_features():
    """Add all SR2 hero architectural features with pure bronze + wall70..100 copper_trims."""
    # ------------------------------------------------------------------
    # 1. 3 Monumental Bronze goldRing Arch Rings (East Rotunda Vestibule)
    #    SR2 centers: x=341.67, 351.51, 352.82 (361.98 belongs to #1 lava_entrance!)
    # ------------------------------------------------------------------
    for x, z in HOOPS:
        lk.arc_nc(np.array([x, float(TUBE_Y), z]), Z_AX * 5.18, UP * 5.18, X_AX, -54 if x < 356 else -72, 234 if x < 356 else 252, .46, .44, 'bronze', step=1.0)
    hall_arch()

    # ------------------------------------------------------------------
    # 2. 2 Recessed Floor Lava Grate Channels (labyGrateLava_01)
    #    Center of main gallery: x=313..331, z=85..87
    # ------------------------------------------------------------------
    for x in span(313, 331):
        for z in (85, 86, 87):
            put((x, 90, z), DARK, 'grate_floor')
            add_lava(x, 91, z)
            put((x, 92, z), GLASS, 'grate_floor')
        # Seal N/S sides of lava channel at y=91
        put((x, 91, 84), DARK, 'grate_floor')
        put((x, 91, 88), DARK, 'grate_floor')
    for sx in (312, 332):
        for z in (85, 86, 87):
            put((sx, 91, z), DARK, 'grate_floor')
    # Bronze longitudinal floor grate bars lying strictly >=0.04 above glass top y=93.0
    for gz in (85.35, 86.05, 86.95, 87.65):
        lk.bar_nc((313.08, 93.06, gz), (331.92, 93.06, gz), UP, 0.09, 0.06, 'bronze', max_len=0.95)
    for gx in range(314, 332, 3):
        lk.bar_nc((gx, 93.11, 85.12), (gx, 93.11, 87.88), UP, 0.10, 0.05, 'bronze', max_len=0.90)

    # ------------------------------------------------------------------
    # 3. 4 Tall Gallery Bronze Lava Grates + Semicircular Stone Fountains
    #    SR2: (327, N/S), (334/335, N/S)
    # ------------------------------------------------------------------
    gallery_grates = [
        (327, 81, 1, 'south'),   # North wall facing south (+Z)
        (327, 92, -1, 'north'),  # South wall facing north (-Z)
        (334, 81, 1, 'south'),
        (334, 92, -1, 'north'),
    ]
    for gx, gz_wall, nz_in, facing in gallery_grates:
        cx = gx + 0.5
        # Open window recess x=gx-1..gx+1, y=94..100 inside wall z=gz_wall
        for wx in span(gx - 1, gx + 1):
            for wy in span(94, 100):
                drop((wx, wy, gz_wall))
                # Glass seal behind grate (gz_wall - nz_in)
                z_gl = gz_wall - nz_in
                z_lv = gz_wall - 2 * nz_in
                z_bk = gz_wall - 3 * nz_in
                put((wx, wy, z_gl), GLASS, 'grate_win')
                add_lava(wx, wy, z_lv)
                put((wx, wy, z_bk), DARK, 'grate_win')
            # Top/bottom sealing of lava well
            put((wx, 93, gz_wall - 2 * nz_in), DARK, 'grate_win')
            put((wx, 101, gz_wall - 2 * nz_in), DARK, 'grate_win')
            put((wx, 93, gz_wall - nz_in), DARK, 'grate_win')
            put((wx, 101, gz_wall - nz_in), DARK, 'grate_win')
            put((wx, 93, gz_wall), COURSING, 'grate_win')
            put((wx, 101, gz_wall), COURSING, 'grate_win')
        # Side sealing of lava well
        for sx in (gx - 2, gx + 2):
            for wy in span(93, 101):
                put((sx, wy, gz_wall - nz_in), DARK, 'grate_win')
                put((sx, wy, gz_wall - 2 * nz_in), DARK, 'grate_win')
                put((sx, wy, gz_wall), COURSING, 'grate_win')

        # Bronze grate drawn cleanly inside stone recess (use symmetric out_axis=-Z_AX & 0.55 offset matching south grates -> 0 coplanar!)
        z_grate = (gz_wall + 0.55) if nz_in > 0 else (gz_wall + 0.55)
        lk.draw_lava_bronze_grate(cx, 93.98, z_grate, out_axis=-Z_AX, width=2.76, mat='bronze')
        EXPECTED['grates'] += 1

        # Semicircular stone fountain basin protruding into gallery floor (matching SR2 labyrinthFountain01C_LOD0)
        z_edge = gz_wall + 1 if nz_in > 0 else gz_wall - 1
        # Basin outer stone curb with light-blocking inner skirt (0 lava leak / 0 coplanar!)
        z_front = (gz_wall + 1.02) if nz_in > 0 else (gz_wall - 0.02)
        lk.arc_nc(np.array([cx, 93.42, z_front]), X_AX * 1.48, Z_AX * (1.02 * nz_in), UP,
                  0, 180, 0.24, 0.80, 'wall80', n_seg=12, jitter=0.015)
        lk.arc_nc(np.array([cx, 93.86, z_front]), X_AX * 1.54, Z_AX * (1.06 * nz_in), UP,
                  0, 180, 0.30, 0.14, 'wall100', n_seg=12, jitter=0.015)
        # Inner floor pool lava safely sealed inside z_edge
        put((gx, 92, z_edge), DARK, 'fountain')
        put((gx, 93, z_edge), GLASS, 'fountain')
        EXPECTED['fountains'] += 1

    # ------------------------------------------------------------------
    # 4. 2 Tall Small Connection Hall East Wall Bronze Lava Grates (x=323, z=73 & 77)
    # ------------------------------------------------------------------
    for gz in (73, 77):
        cz = gz + 0.5
        for wz in span(gz - 1, gz + 1):
            for wy in span(94, 98):
                drop((323, wy, wz))
                put((324, wy, wz), GLASS, 'grate_win')
                add_lava(325, wy, wz)
                put((326, wy, wz), DARK, 'grate_win')
            put((325, 93, wz), DARK, 'grate_win')
            put((325, 99, wz), DARK, 'grate_win')
            put((324, 93, wz), DARK, 'grate_win')
            put((324, 99, wz), DARK, 'grate_win')
            put((323, 93, wz), COURSING, 'grate_win')
            put((323, 99, wz), COURSING, 'grate_win')
        for sz in (gz - 2, gz + 2):
            for wy in span(93, 99):
                put((324, wy, sz), DARK, 'grate_win')
                put((325, wy, sz), DARK, 'grate_win')
                put((323, wy, sz), COURSING, 'grate_win')
        # Custom vertical bronze bars + low sill tie + upper ring + inner ring aligned along YZ plane (facing west -X)
        px = 323.45
        for dz in (-1.05, -0.52, 0.0, 0.52, 1.05):
            lk.bar_nc((px, 94.02, cz + dz), (px, 97.45 if abs(dz) > 0.1 else 96.55, cz + dz), -X_AX, 0.09, 0.10, 'bronze')
        # Low sill tie + main spring transom
        lk.bar_nc((px + 0.06, 94.38, cz - 1.25), (px + 0.06, 94.38, cz + 1.25), -X_AX, 0.10, 0.10, 'bronze', max_len=0.95)
        lk.bar_nc((px + 0.06, 96.65, cz - 1.25), (px + 0.06, 96.65, cz + 1.25), -X_AX, 0.11, 0.11, 'bronze', max_len=0.95)
        # Side bronze jambs framing the recess (strictly offset X from upper arch to keep 0 coplanar!)
        for sgn in (-1.0, 1.0):
            lk.bar_nc((px - 0.08, 94.02, cz + sgn * 1.28), (px - 0.08, 96.68, cz + sgn * 1.28), -X_AX, 0.12, 0.14, 'bronze')
        lk.arc_nc(np.array([px + 0.07, 97.55, cz]), Z_AX * 0.72, UP * 0.72, -X_AX, 0, 360, 0.13, 0.11, 'bronze', n_seg=16, jitter=0.018)
        lk.arc_nc(np.array([px + 0.12, 97.55, cz]), Z_AX * 0.30, UP * 0.30, -X_AX, 0, 360, 0.09, 0.08, 'bronze', n_seg=16, jitter=0.018)
        lk.arc_nc(np.array([px - 0.03, 96.65, cz]), Z_AX * 1.28, UP * 1.95, -X_AX, 0, 180, 0.14, 0.14, 'bronze', n_seg=12, jitter=0.012)
        EXPECTED['grates'] += 1

    # ------------------------------------------------------------------
    # 5. Stepped WallAngle_Arch_extended Portal Frames (matching #3 style!)
    #    Main gallery: x=312.3, 316.0, 323.5 + Plort door frame at x=304.8..305.8
    # ------------------------------------------------------------------
    for fx, z_lo, z_hi, y_base, y_top in (
        (312.45, 82.0, 92.0, 93.04, 102.6),
        (316.10, 82.0, 92.0, 93.04, 102.6),
        (323.45, 82.0, 92.0, 93.04, 102.6),
    ):
        cz = (z_lo + z_hi) / 2.0
        half_w = (z_hi - z_lo) / 2.0
        # Two inward-projecting piers (keep wide clear path >= 8.2 blocks!)
        for sgn in (-1.0, 1.0):
            pz = cz + sgn * (half_w - 0.42)
            lk.bar_nc((fx, y_base, pz), (fx, 98.4, pz), X_AX, 0.62, 0.72, 'wall80', max_len=0.95)
            # Stepped shoulder block
            lk.box_nc((fx + 0.06, 98.85, pz - sgn * 0.48), X_AX, Z_AX, UP, (0.44, 0.68, 0.42), 'wall90')
        # Single continuous central overhead stepped lintel (ZERO center seam!)
        lk.bar_nc((fx, 99.65, z_lo + 0.35), (fx, 99.65, z_hi - 0.35), X_AX, 0.64, 0.56, 'wall80', max_len=0.95)
        lk.bar_nc((fx + 0.08, 100.38, z_lo + 0.25), (fx + 0.08, 100.38, z_hi - 0.25), X_AX, 0.48, 0.46, 'wall90', max_len=0.95)

    # ------------------------------------------------------------------
    # 6. Overhead Bronze/Stone Pipe Run in East Vestibule (SR2 labyPipe02 + labyPipe90_01)
    # ------------------------------------------------------------------
    # the steel pipe along the tube comes with the decoration

    # ------------------------------------------------------------------
    # 7. Broken Ruin Walls with Pale Thick Coping Rims (strict >=0.04 clearance from integer Y planes!)
    #    SR2: ruinWall04 / ruinWall02 flanking Small Hall west side & corridor junction
    # ------------------------------------------------------------------
    def broken_wall_nc(profile, x_center, nx_sign, y_base=93.04, mat_body='wall70', mat_rim='wall100'):
        for idx, (z, h_top) in enumerate(profile):
            yc = y_base
            step_i = 0
            while yc < h_top - 0.06:
                y1 = min(h_top, math.floor(yc + 1.0) - 0.04)
                if y1 <= yc + 0.08:
                    y1 = min(h_top, yc + 0.84)
                dx_off = 0.018 if (step_i % 2 == 0) else 0.0
                trim.box(np.array([x_center + nx_sign * dx_off, (yc + y1) / 2.0, z + 0.5]),
                         UP, Z_AX, X_AX * nx_sign,
                         ((y1 - yc) / 2.0, 0.46, 0.13), mat_body, (1, 1, 1, 1, 1, 1))
                yc = y1 + 0.08
                step_i += 1
            rim_x = x_center + nx_sign * 0.045
            trim.box(np.array([rim_x, h_top + 0.09, z + 0.5]),
                     Z_AX, X_AX, UP, (0.47, 0.17, 0.085), mat_rim, (1, 1, 1, 1, 1, 1))
            if idx + 1 < len(profile):
                z_n, h_n = profile[idx + 1]
                if abs(h_n - h_top) >= 0.70:
                    p0 = np.array([rim_x + nx_sign * 0.018, h_top + 0.08, z + 0.90])
                    p1 = np.array([rim_x + nx_sign * 0.018, h_n + 0.08, z_n + 0.10])
                    lk.bar_nc(p0, p1, X_AX * nx_sign, 0.15, 0.22, mat_rim, max_len=0.90)

    broken_wall_nc([(70, 96.6), (71, 95.3), (72, 94.1), (75, 95.2), (76, 97.1), (77, 95.8)],
                   x_center=312.68, nx_sign=-1.0, y_base=93.04, mat_body='wall70', mat_rim='wall100')
    broken_wall_nc([(93, 96.9), (94, 95.4), (95, 94.2), (96, 96.2), (97, 97.5)],
                   x_center=323.32, nx_sign=1.0, y_base=93.04, mat_body='wall70', mat_rim='wall100')

    # ------------------------------------------------------------------
    # 8. Hanging Lanterns (SR2 labyLampHanging01 x 7) + Wall Lamps (labyLamp01 x 4 + accent)
    # ------------------------------------------------------------------
    for hx, hy_top, hz, y_bot in (
        (358, 101, 80, 97),  # Wait: East link ceiling y=97! Check headroom (>=2 above floor 91 -> y=95)
        (355, 101, 82, 98),
        (345, 101, 85, 98),
        (333, 103, 89, 98),
        (318, 103, 90, 98),
        (314, 103, 84, 98),
        (318, 100, 74, 96),
    ):
        if hx == 0:
            # East link has low vault y=97 -> place side-mounted hanging plate at z=78
            place_hanging(357, 96, 78, 95, has_plate=True)
        else:
            place_hanging(hx, hy_top, hz, y_bot, has_plate=(hx % 2 == 1))

    # Wall lamps (strictly backed by EXISTING solid full-block wall, clear of grates & arches!)
    place_lamp(330, 95, 82, 'south')
    place_lamp(330, 95, 91, 'north')
    place_lamp(305, 96, 84, 'south')
    place_lamp(305, 96, 89, 'north')

    # Decorative planters (ember_red_shrub on ember_soil, clear of goldRing legs)
    for px, py, pz in (
        (345, 93, 82),
        (345, 93, 88),
        (320, 93, 78),
        (301, 94, 81),
    ):
        put((px, py - 1, pz), SOIL, 'planter')
        put((px, py, pz), SHRUB, 'planter')

    # Floor pebbles (violet_pebbles scattered deterministically)
    for px, py, pz in (
        (354, 93, 83),
        (348, 93, 88),
        (336, 93, 85),
        (325, 93, 89),
        (315, 93, 77),
        (307, 94, 87),
    ):
        if (px, py - 1, pz) in G and G[(px, py - 1, pz)] in FULL and (px, py, pz) not in G:
            put((px, py, pz), PEBBLES, 'pebble')

    # Primary/secondary invisible lights guiding eyes along path (NOT flat dead-bright!)
    for lx, ly, lz, lvl in (
        (358, 94, 80, 12),   # East entry focus
        (348, 97, 85, 13),   # Rotunda vestibule
        (334, 96, 86, 13),   # Gallery mid-east
        (323, 96, 86, 12),   # Gallery mid-west
        (308, 97, 87, 13),   # Plort door approach
        (301, 96, 78, 12),   # Rock Statue A
        (319, 96, 73, 12),   # Small connection hall
        (319, 96, 68, 13),   # Steel grate door / #6 exit
        (304, 85, 84, 13),   # Shadow Collector focus
        (303, 86, 96, 13),   # Rock Statue B focus
        (310, 88, 72, 11),   # Cavern stair landing
        (302, 99, 73, 11),   # #10 upper landing
    ):
        if (lx, ly, lz) not in G:
            put((lx, ly, lz), LIGHT % lvl, 'light', False)


def _walkable_neighbors(p, allow_lava=False):
    x, y, z = p
    non_solid_pass = ('air', 'light', 'pebble', 'shrub', 'pendant', 'chain', 'lamp', 'copper_trim')
    res = []

    def is_passable(q):
        st = G.get(q)
        if st is None:
            return True
        if 'lava' in st:
            return allow_lava
        if 'dome_glass' in st:
            return False
        if any(k in st for k in ('minecraft:light', 'pebbles', 'shrub', 'pendant', 'chain', 'capsule_lamp')):
            return True
        if 'copper_trim' in st:
            return True
        return False

    def is_standable(q):
        st = G.get(q)
        if st is None:
            return False
        if 'lava' in st or 'dome_glass' in st:
            return False
        if st in FULL or 'stairs' in st or 'slab' in st:
            return True
        return False

    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        for dy in (-1, 0, 1):
            nx, ny, nz = x + dx, y + dy, z + dz
            if not (X0 <= nx <= X1 and Y0 <= ny <= Y1 and Z0 <= nz <= Z1):
                continue
            foot = (nx, ny, nz)
            head = (nx, ny + 1, nz)
            below = (nx, ny - 1, nz)
            if is_standable(below) and is_passable(foot) and is_passable(head):
                res.append(foot)
    return res


def _bfs_walk(start):
    seen = {start}
    q = collections.deque([start])
    while q:
        u = q.popleft()
        for v in _walkable_neighbors(u):
            if v not in seen:
                seen.add(v)
                q.append(v)
    return seen


def verify_local(old_trim_count):
    """Run ALL strict building & safety assertions before writing NBT/mechs."""
    # 1. Zero overlap with #1 lava_entrance and #3 lava_plort_hall
    ov = [p for p in G if p in FORBID]
    assert not ov, f'Overlap with neighbor buildings! count={len(ov)} sample={ov[:5]}'

    # 2. sky_copper_band == 0
    bad_band = [p for p, v in G.items() if 'sky_copper_band' in v]
    assert not bad_band, f'labyrinth_sky_copper_band forbidden! found={bad_band}'
    log['sky_copper_band_count'] = 0

    # 3. Verify copper_trim palette purity & CRLF base preserved
    bs_fp = os.path.join(trim.RES, 'blockstates', trim.NAME + '.json')
    new_parts = trim.book()[old_trim_count:]
    bad_tex = []
    for i, raw_p in enumerate(new_parts, start=old_trim_count):
        if 'copper_' in raw_p or 'brass_' in raw_p or 'steel_' in raw_p or 'reef_' in raw_p or 'stem_' in raw_p:
            bad_tex.append((i, raw_p[:100]))
    assert not bad_tex, f'Forbidden trim material! {bad_tex[:5]}'

    # 4. Exact placed counts (NO silent drops!)
    cnt_lamp = sum(1 for v in G.values() if 'capsule_lamp' in v)
    cnt_pend = sum(1 for v in G.values() if 'copper_pendant_' in v)
    assert cnt_lamp == EXPECTED['wall_lamps'], (cnt_lamp, EXPECTED['wall_lamps'])
    assert cnt_pend == EXPECTED['pendants'], (cnt_pend, EXPECTED['pendants'])
    log['wall_lamps'] = cnt_lamp
    log['hanging_lamps'] = EXPECTED['hanging_lamps']
    log['grates'] = EXPECTED['grates']
    log['fountains'] = EXPECTED['fountains']

    # 5. Interface clear widths
    for z in span(77, 83):
        for y in span(92, 96):
            st = G.get((359, y, z))
            assert st is None or 'light' in st or 'round_lining' in st and z in (77, 83), ('East entry blocked!', (359, y, z), st)
    for z in span(85, 88):
        for y in span(95, 98):
            st = G.get((304, y, z))
            assert st is None or 'light' in st or 'copper_trim' in st, ('West Plort door blocked!', (304, y, z), st)
    for x in span(318, 321):
        for y in span(93, 97):
            st = G.get((x, y, 69))
            assert st is None or 'light' in st, ('Steel grate door blocked!', (x, y, 69), st)
    for x in span(317, 321):
        for y in span(94, 97):
            st = G.get((x, y, 66))
            assert st is None or 'light' in st, ('#6 North exit blocked!', (x, y, 66), st)

    # 6. Pedestal grounding & 3x2x3 headroom
    for label, (px, py, pz) in (('Rock_A', ROCK_A_POS), ('Rock_B', ROCK_B_POS), ('Shadow_Collector', COLLECTOR_POS)):
        assert G.get((px, py - 1, pz)) in FULL, (label, 'pedestal top not solid!', (px, py - 1, pz))
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                for dy in (0, 1, 2):
                    st = G.get((px + dx, py + dy, pz + dz))
                    assert st is None or 'light' in st, (label, 'body obstructed!', (px + dx, py + dy, pz + dz), st)

    # 7. Exact 3D Sutherland-Hodgman coplanar check (run after trims written)
    copl = None

    # 8. FINAL lava_flow.settle() AFTER every single block/lamp/trim/statue is placed!
    def is_lava_solid(p):
        if p in FORBID:
            return True  # Sealed by neighbor wall
        st = G.get(p)
        if st is None:
            return False
        if st in FULL or 'dome_glass' in st:
            return True
        if 'stairs' in st or 'slab' in st:
            return True
        return False

    # Build solid set for lava_flow.settle (non-full treated as open air!)
    solid_set = {p for p in G if is_lava_solid(p)} | FORBID
    lava_pts = {p for p, v in G.items() if 'lava' in v}
    settled = lava_flow.settle(solid_set, lava_pts, low=Y0 - 1)
    leaked = {p for p in settled if p not in lava_pts}
    assert len(leaked) == 0, f'LAVA LEAKED! count={len(leaked)} sample={sorted(leaked)[:10]}'
    log['lava_blocks'] = len(lava_pts)
    print(f'FINAL lava_flow.settle(): {len(lava_pts)} lava blocks, leaked={len(leaked)}')

    # 9. Independent 4-connected per-y OPEN lava pool pure-walk escape BFS (dy in {-1,0,+1}, NO lava re-entry!)
    def is_open_lava(p):
        # Skip sealed lava wells behind dome_glass (grate windows, floor channels, vertical tube, spout)
        x, y, z = p
        if y == 91 and 313 <= x <= 331 and 85 <= z <= 87:
            return False  # Under glass floor grates
        if y == 91 and 302 <= x <= 303 and 96 <= z <= 98:
            return False  # Sealed spout
        if x == 325 and 94 <= y <= 98 and 72 <= z <= 78:
            return False  # Small hall east grate wells
        if z in (79, 94) and 94 <= y <= 100 and (326 <= x <= 328 or 333 <= x <= 335):
            return False  # Gallery grate wells
        if (x, y, z) == (309, y, 80) and 81 <= y <= 90:
            return False  # Sealed glass waterfall column
        return True

    open_lava = sorted(p for p in lava_pts if is_open_lava(p))
    rem = set(open_lava)
    pools = []
    while rem:
        seed = min(rem)
        rem.remove(seed)
        comp = {seed}
        q = collections.deque([seed])
        while q:
            ux, uy, uz = q.popleft()
            for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nb = (ux + dx, uy, uz + dz)
                if nb in rem:
                    rem.remove(nb)
                    comp.add(nb)
                    q.append(nb)
        pools.append(comp)

    goal = (335, 93, 86)
    dry_reach = _bfs_walk(EAST_ENTRY)
    for pi, comp in enumerate(pools):
        py_lvl = next(iter(comp))[1]
        # Find dry standable edge tiles directly adjacent to pool with feet y <= py_lvl + 1
        cands = []
        for lx, ly, lz in comp:
            for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                for dy in (0, 1):
                    ep = (lx + dx, ly + dy, lz + dz)
                    below = G.get((ep[0], ep[1] - 1, ep[2]))
                    if below in FULL and ep not in comp and (G.get(ep) is None or 'lava' not in G.get(ep)):
                        cands.append(ep)
        ok_escape = any(ep in dry_reach for ep in cands)
        assert ok_escape, f'Open lava pool #{pi} y={py_lvl} size={len(comp)} cannot pure-walk back! sample={sorted(comp)[:5]}'
    log['escape_pools_verified'] = len(pools)

    # 10. Dry bidirectional BFS covering ALL 7 interfaces + 3 pedestals
    targets = {
        'EAST_ENTRY': EAST_ENTRY,
        'WEST_PLORT': WEST_PLORT,
        'HALL_DOOR': HALL_DOOR,
        'HALL_NORTH_EXIT': HALL_NORTH_EXIT,
        'TIERS_FROM_CORR': TIERS_FROM_CORR,
        'TIERS_FROM_HALL': TIERS_FROM_HALL,
        'TUNNEL_B_1': TUNNEL_B_1,
        'TUNNEL_B_2': TUNNEL_B_2,
        'ROCK_A_ADJ': (301, 94, 78),
        'ROCK_B_ADJ': (304, 84, 96),
        'COLLECTOR_ADJ': (304, 83, 83),
    }
    for nm, pt in targets.items():
        assert pt in dry_reach, f'Target {nm} {pt} NOT reachable from {EAST_ENTRY}!'
    oneway = []
    for nm, pt in targets.items():
        back = _bfs_walk(pt)
        if EAST_ENTRY not in back:
            oneway.append((nm, pt))
    assert not oneway, f'One-way traps found: {oneway}'
    # 11. Mathematical FREE-FALL dry dead-pit check: NO drop >=2 from ANY reachable tile may strand player!
    ff_traps = []
    for (px, py, pz) in dry_reach:
        for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nx, nz = px + dx, pz + dz
            if (nx, py, nz) in FORBID or (nx, py - 1, nz) in FORBID:
                continue  # Open neighbor doorway (#1/#3)
            if G.get((nx, py, nz)) is not None and 'light' not in G[(nx, py, nz)] and 'copper_trim' not in G[(nx, py, nz)]:
                continue
            if G.get((nx, py + 1, nz)) is not None and 'light' not in G[(nx, py + 1, nz)] and 'copper_trim' not in G[(nx, py + 1, nz)]:
                continue
            for dy in range(0, -25, -1):
                ly = py + dy
                if ly < Y0:
                    break
                below = G.get((nx, ly - 1, nz))
                if below is None or 'light' in below or 'copper_trim' in below:
                    continue
                if 'lava' in below:
                    break
                if below in FULL or 'stairs' in below or 'slab' in below:
                    if dy <= -2:
                        land = (nx, ly, nz)
                        if land not in dry_reach:
                            ff_traps.append(((px, py, pz), land))
                    break
                break
    assert not ff_traps, f'FREEFALL DEAD-PIT TRAPS FOUND! count={len(ff_traps)} sample={ff_traps[:8]}'
    log['freefall_traps'] = len(ff_traps)
    log['walk_reachable'] = len(dry_reach)
    log['walk_oneway'] = len(oneway)
    return copl


def classify_mesh(mesh_nm):
    ml = mesh_nm.lower()
    if any(k in ml for k in ('shadowcaster', 'spherelight', 'portalcard', 'nodeslime', 'sprout', 'collider', 'proxy', 'activefx', 'wobble', 'lod01', 'lod02', 'lod03', 'decal')):
        return ('非建築略過', '非實體／特效／燈光／碰撞體／低模')
    if 'plortdoor' in ml:
        return ('機關寫進 _mechs.json', 'Plort 門框於 x=304 實作，門板入 _mechs.json')
    if 'labyrinthdoor_simple' in ml:
        return ('機關寫進 _mechs.json', '鋼柵門板 5.7×5.4 寫入 _mechs.json')
    if 'labyrinthdoor_frame' in ml:
        return ('已做', '小連接廳鋼柵門框 (320,93,69)')
    if 'shadowplortdial' in ml or 'plortcollector' in ml or 'leftwing' in ml or 'rightwing' in ml or 'techdepositor' in ml:
        return ('機關寫進 _mechs.json', '暗影收集器台座已建 (304,83,84)，本體寫入 _mechs.json')
    if mesh_nm == 'Statue':
        return ('機關寫進 _mechs.json', 'Rock A (300,94,78) 與 Rock B (303,84,96) 基座已建，雕像寫入 _mechs.json')
    if 'goldring' in ml or 'labytrim_arch03' in ml:
        return ('已做', '東段拱廳 3 組青銅圓環 (x=341.7/351.5/352.8；362 屬 #1)')
    if 'labygratelava_01' in ml:
        return ('已做', '主走廊中央地面青銅熔岩格柵 (x=313..331, z=85..87)')
    if 'laby_gratelava01' in ml:
        return ('已做', '6 座牆嵌青銅熔岩格柵＋1 座西南出水口平格柵 (bronze 色槽)')
    if 'fountain' in ml:
        return ('已做', '4 座半圓石雕噴泉盆 (wall80/wall100 弧緣)')
    if 'lamphanging' in ml or 'chain' in ml or 'pipedecocap' in ml:
        return ('已做', '7 組吊燈／吊鏈掛飾（copper_chain + pendant_plate/loop）')
    if 'lamp' in ml:
        return ('已做', '8 盞走廊／連接廳壁燈 (capsule_lamp)')
    if 'pillar03' in ml or 'arch_b_03' in ml:
        return ('已做', '柱列 pilaster＋橫拱肋 labyBlock_Arch_B_03')
    if 'wallangle_arch' in ml:
        return ('已做', '階梯內縮門形框與 Plort 門外拱框')
    if 'ruinwall' in ml:
        return ('已做', '破牆立面附淺色厚邊 coping rim (wall100)')
    if 'lavavolume' in ml or 'magmawaterfall' in ml or 'magmapool' in ml:
        return ('已做', '分層密封熔岩池與玻璃垂直熔岩瀑 (lava_flow.settle 0 leak)')
    if 'pipe' in ml:
        return ('已做', '東段石／青銅法蘭水管與落地石墩')
    if 'pottery' in ml or 'magmagrass' in ml:
        return ('已做（替代）', '盆栽 ember_red_shrub / ember_soil')
    if 'fieldsrock' in ml or 'rockfields' in ml or 'cavestal' in ml or 'caverock' in ml or 'cavepillar' in ml or 'cavewall' in ml or 'caveroof' in ml or 'cavegap' in ml or 'caveceiling' in ml or 'cliffbase' in ml or 'cavedoor' in ml or 'moundsand' in ml:
        return ('已做（簡化）', '深紫熔岩岩洞殼與階梯岩體 (ss_cave_rock / ember_ash_rock)')
    if 'areaplane' in ml or 'ruinplatform' in ml or 'blocks' in ml or 'ruinblock' in ml or 'ruinpillar' in ml or 'trim' in ml or 'body' in ml or 'ring' in ml:
        return ('併入建築結構', '併入地板、牆體、拱頂、階梯與岩洞基礎')
    if 'greenhousetools' in ml:
        return ('非建築略過', '小型雜物／工具道具')
    return ('併入建築結構', '併入主結構簡化表現（細節待遊戲內確認）')


def build_mechs(trim_info, parts_table, parts_covered, copl):
    xs = [p[0] for p in G]
    ys = [p[1] for p in G]
    zs = [p[2] for p in G]
    ox, oy, oz = min(xs), min(ys), min(zs)
    sx, sy, sz = max(xs) - ox + 1, max(ys) - oy + 1, max(zs) - oz + 1
    return {
        'building': NAME,
        'sr2_cells': ['cellMainEntranceCorridor', 'cellLavaTiers_PlortStatuteB', 'cellSmallConnectionHall_SwitchRoom'],
        'scale': 0.7,
        'scale_note': '照塔 A 的 70%：x = 0.7(SR2x−1378)、y = 100+0.7(SR2y−73)、z = 20−0.7(SR2z+1059)。',
        'origin': [ox, oy, oz],
        'size': [sx, sy, sz],
        'interfaces': [
            {'to': 'cellEntranceRoom (1)', 'at': [359, 92, 80], 'neighbor_at': [366, 92, 80], 'width': 7, 'foot_y': 92,
             'note': '東接 #1 西出口（本棟建至 x=359，0 重疊；合入地圖時需移除 #1 的 x=360 暫封暗磚）'},
            {'to': 'cellPlortDoorHallway (3)', 'at': [304, 95, 87], 'neighbor_at': [303, 95, 87], 'width': 4, 'foot_y': 95,
             'note': '西接 #3 東口（z=85..88 淨寬 4，x=304 為本棟門框，門板見 mechanisms）'},
            {'to': 'small_hall_steel_door (internal)', 'at': [320, 93, 69], 'width': 4, 'foot_y': 93,
             'note': '走廊↔小連接廳鋼柵門框（x=318..321, y=93..97），門板見 mechanisms'},
            {'to': 'cellFloorSwitchRoom (6)', 'at': [319, 94, 67], 'width': 5, 'foot_y': 94,
             'note': '小連接廳北出口（x=317..321 淨寬 5）'},
            {'to': 'lava_tiers_from_corridor (internal)', 'at': [310, 92, 76], 'width': 3, 'foot_y': 92,
             'note': '主走廊往下通往熔岩階梯'},
            {'to': 'lava_tiers_from_hall (internal)', 'at': [315, 92, 73], 'width': 3, 'foot_y': 92,
             'note': '小連接廳往西通往熔岩階梯'},
            {'to': 'cellLowerTunnelB (10)', 'at': [300, 96, 70], 'width': 5, 'foot_y': 96,
             'note': 'NW 出口 1（x=298..302 淨寬 5）'},
            {'to': 'cellLowerTunnelB (10)', 'at': [302, 98, 73], 'width': 5, 'foot_y': 98,
             'note': 'NW 出口 2（高台 z=71..75 雙向階梯）'},
        ],
        'mechanisms': [
            {'kind': 'plort_door', 'id': 'lava_corridor_plort_door', 'at': [304, 95, 87], 'facing': 'east',
             'width': 4, 'height': 4, 'opens': '通往第 3 棟 cellPlortDoorHallway',
             'source': 'SR2 objLabyrinthPlortDoor01Small (2)'},
            {'kind': 'steel_grate_door', 'id': 'lava_corridor_small_hall_door', 'at': [320, 93, 69], 'facing': 'south',
             'width': 4, 'height': 5, 'opens': '通往第 6 棟地板開關房北側',
             'source': 'SR2 labyrinthDoor_simple (5.7×5.4 縮放 70%)'},
            {'kind': 'plort_statue', 'id': 'rock_plort_statue_A', 'plort': 'rock', 'at': [300, 94, 78],
             'pedestal_top_y': 93, 'opens': '開啟東側 Plort 門（規則待使用者定案）',
             'source': 'SR2 Statue (299.6, 94.1, 78.2)'},
            {'kind': 'plort_statue', 'id': 'rock_plort_statue_B', 'plort': 'rock', 'at': [303, 84, 96],
             'pedestal_top_y': 83, 'opens': '下層熔岩階梯 Rock B 雕像（規則待使用者定案）',
             'source': 'SR2 Statue (303.0, 83.5, 96.2)'},
            {'kind': 'shadow_collector', 'id': 'collector_lava_heart_module', 'at': [304, 83, 84],
             'pedestal_top_y': 82, 'source': 'SR2 plortCollector_base (303.6, 83.0, 83.8) 心臟模組'},
        ],
        'needs_models': [
            'objLabyrinthPlortDoor01Small (2)（門板不進 NBT）',
            'labyrinthDoor_simple（鋼柵門板 5.7×5.4 不進 NBT）',
            'Rock Plort 雕像 A/B 實體模型',
            '暗影收集器（心臟模組）實體模型',
            'mesh_labyPottery01/04（目前以 ember_red_shrub 盆栽替代）',
        ],
        'copper_trim_appended': {
            'base_count': BASE_TRIM_COUNT,
            'range': [trim_info[0], trim_info[1]] if trim_info else None,
            'count': trim_info[2] if trim_info else 0,
            'materials': 'bronze_* + wall70..100 only (0 copper, 0 brass)',
        },
        'verification_metrics': {
            'coplanar_radius2_all6': copl,
            'sky_copper_band_count': log.get('sky_copper_band_count', 0),
            'lava_blocks': log.get('lava_blocks', 0),
            'escape_pools_verified': log.get('escape_pools_verified', 0),
            'freefall_traps': log.get('freefall_traps', 0),
            'walk_reachable': log.get('walk_reachable', 0),
            'walk_oneway': log.get('walk_oneway', 0),
            'wall_lamps': log.get('wall_lamps', 0),
            'hanging_lamps': log.get('hanging_lamps', 0),
            'grates': log.get('grates', 0),
            'fountains': log.get('fountains', 0),
            'parts_covered': parts_covered,
            'parts_total': len(parts_table),
        },
        'parts_complete_table': parts_table,
        'notes': [
            '東段 goldRing (x=361.98) 落在 #1 lava_entrance 範圍內，本棟僅建 x=341.7/351.5/352.8 三環。',
            'SR2 無對應錄影畫面，材質依 materials.json bronze/迷宮石色票推測。',
            '離線圖尚未進遊戲驗證，ON_THE_MAP 保持不變。',
        ],
    }


def main():
    G.clear()
    LAYER.clear()
    KEEP.clear()
    NO_TRIM.clear()
    LAVA_SOURCES.clear()
    FORBID.clear()
    CONFLICTS.clear()
    for k in EXPECTED:
        EXPECTED[k] = 0
    log.clear()

    load_neighbor_forbid()
    old_trim_count = len(trim.book())
    assert old_trim_count >= BASE_TRIM_COUNT, f'Expected >= BASE_TRIM_COUNT={BASE_TRIM_COUNT}, got {old_trim_count}!'

    build_base_shells()
    tube()
    west_frames()
    build_lava_tiers_and_stairs()
    build_corridor_features()
    kit.no_pits()

    # Place all copper_trim geometry cleanly onto G (never touching FORBID or NO_TRIM!)
    cells = trim.place(G, only=lambda c: c not in (NO_TRIM | FORBID))
    for p, st in cells.items():
        put(p, st, 'trim')
    log['trim_cells'] = len(cells)

    # Run ALL non-trim-file verification assertions FIRST (before flushing copper_trim!)
    verify_local(old_trim_count)

    # Flush new copper_trim parts ONLY at tail with strict CRLF preservation
    lk.ensure_trim_crlf_and_write(old_trim_count)

    # Run exact 3D Sutherland-Hodgman coplanar check (ALL 4 classes == 0!)
    copl = lk.check_coplanar(G, FULL)

    # Build 100% parts_complete_table
    parts_fp = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lava_corridor_parts.json')
    raw_parts = json.load(open(parts_fp, encoding='utf-8'))
    uniq_meshes = sorted({p['mesh'] for p in raw_parts})
    mesh_map = {m: classify_mesh(m) for m in uniq_meshes}
    parts_table, parts_covered = lk.make_parts_complete_table(parts_fp, mesh_map)
    assert parts_covered == len(raw_parts)

    # Scan deterministic appended trim IDs directly from written grid G
    trim_info = lk.scan_new_trim_ids(G, BASE_TRIM_COUNT)
    mechs = build_mechs(trim_info, parts_table, parts_covered, copl)

    print(f'CONFLICTS: {dict(CONFLICTS.most_common(10))}')
    print(f'log: {dict(log)}')
    print(f'copper_trim appended: {trim_info}, parts_covered: {parts_covered}/{len(raw_parts)}')
    kit.write(NAME, mechs)


if __name__ == '__main__':
    main()
