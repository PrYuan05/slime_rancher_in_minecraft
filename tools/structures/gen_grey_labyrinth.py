"""Generates the underground Grey Labyrinth jigsaw complex (MC 26.3 structure NBT, DataVersion 5023).

Run from the repo root:  python tools/structures/gen_grey_labyrinth.py

Output: src/main/resources/data/mcslime/structure/grey_labyrinth/complex/*.nbt
Every file stays editable in-game with a Structure Block (load "mcslime:grey_labyrinth/complex/<name>").

The Grey Labyrinth is mostly indoors. Only a ruined gatehouse breaks the surface:
  entrances (start pool)  ruined gatehouse on the surface + spiral stair shaft ~16 blocks down
      | vertical jigsaw (down -> up)
  halls     great underground halls (water basin under the shaft breaks the fall)
      | horizontal exits
  tunnels   enclosed corridors, bends, junctions and a true maze block; they chain into more tunnels
      | at the size limit the tunnel pool falls back to:
  rooms     dead-end chambers: vault, crypt colonnade, monolith chamber, gate hall, collapse
Every underground piece carries its own floor, walls and ceiling, so caves and slopes that cut
into it only reveal masonry, never open air. Pieces rotate randomly, so corridors meet at many angles.
"""
import gzip
import os
import random
import struct

DATA_VERSION = 5023
NS = "mcslime"
OUT = os.path.join("src", "main", "resources", "data", NS, "structure", "grey_labyrinth", "complex")

ENTRY = f"{NS}:gl_entry"
EXIT = f"{NS}:gl_exit"
TUNNELS_POOL = f"{NS}:grey_labyrinth/tunnels"
HALLS_POOL = f"{NS}:grey_labyrinth/halls"
SHAFT_TOP = f"{NS}:gl_shaft_top"
SHAFT_BOTTOM = f"{NS}:gl_shaft_bottom"

# ---------------------------------------------------------------------------------------------
# Minimal NBT writer
# ---------------------------------------------------------------------------------------------
TAG_END, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 8, 9, 10


def _str(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def _payload(tag, v):
    if tag == TAG_INT:
        return struct.pack(">i", v)
    if tag == TAG_STRING:
        return _str(v)
    if tag == TAG_LIST:
        etype, items = v
        out = struct.pack(">bi", etype if items else TAG_END, len(items))
        return out + b"".join(_payload(etype, i) for i in items)
    if tag == TAG_COMPOUND:
        out = b""
        for k, (t, val) in v.items():
            out += struct.pack(">b", t) + _str(k) + _payload(t, val)
        return out + b"\x00"
    raise ValueError(tag)


def S(v):
    return (TAG_STRING, v)


def I(v):
    return (TAG_INT, v)


def C(d):
    return (TAG_COMPOUND, d)


# ---------------------------------------------------------------------------------------------
# Voxel piece model
# ---------------------------------------------------------------------------------------------
class Piece:
    def __init__(self, name, sx, sy, sz, seed):
        self.name, self.size = name, (sx, sy, sz)
        self.rng = random.Random(seed)
        self.blocks = {}

    def inb(self, x, y, z):
        sx, sy, sz = self.size
        return 0 <= x < sx and 0 <= y < sy and 0 <= z < sz

    def set(self, x, y, z, block, props=None, nbt=None):
        if self.inb(x, y, z):
            self.blocks[(x, y, z)] = (block, props, nbt)

    def get(self, x, y, z):
        return self.blocks.get((x, y, z), (None,))[0]

    def jigsaw(self, x, y, z, orientation, name, target, pool, final="minecraft:air", joint="rollable"):
        nbt = {"id": S("minecraft:jigsaw"), "name": S(name), "target": S(target), "pool": S(pool),
               "joint": S(joint), "final_state": S(final)}
        self.set(x, y, z, "minecraft:jigsaw", {"orientation": orientation}, nbt)

    def entry(self, x, z, facing):
        """Where this piece attaches to its parent (faces the parent)."""
        self.jigsaw(x, 1, z, f"{facing}_up", ENTRY, EXIT, "minecraft:empty")

    def exit(self, x, z, facing):
        """Where a further tunnel (or, at the size limit, a dead-end room) attaches."""
        self.jigsaw(x, 1, z, f"{facing}_up", EXIT, ENTRY, TUNNELS_POOL)

    def fill_rock(self, y_max=None):
        """Fills every unset cell (below y_max) with native rock. The structure uses beard_thin, which
        clears terrain inside each piece's box; filling keeps the labyrinth buried in solid rock."""
        sx, sy, sz = self.size
        top = sy if y_max is None else y_max
        for x in range(sx):
            for y in range(top):
                for z in range(sz):
                    if (x, y, z) not in self.blocks:
                        self.set(x, y, z, pick(self.rng, ROCK))

    def write(self):
        palette, index, blocks = [], {}, []
        for (x, y, z), (block, props, nbt) in sorted(self.blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
            key = (block, tuple(sorted((props or {}).items())))
            if key not in index:
                index[key] = len(palette)
                entry = {"id": S(block)}
                if props:
                    entry["properties"] = C({k: S(v) for k, v in props.items()})
                palette.append(entry)
            b = {"pos": (TAG_LIST, (TAG_INT, [x, y, z])), "state": I(index[key])}
            if nbt:
                b["nbt"] = C(nbt)
            blocks.append(b)
        root = {
            "DataVersion": I(DATA_VERSION),
            "size": (TAG_LIST, (TAG_INT, list(self.size))),
            "palette": (TAG_LIST, (TAG_COMPOUND, palette)),
            "blocks": (TAG_LIST, (TAG_COMPOUND, blocks)),
            "entities": (TAG_LIST, (TAG_COMPOUND, [])),
        }
        data = struct.pack(">b", TAG_COMPOUND) + _str("") + _payload(TAG_COMPOUND, root)
        os.makedirs(OUT, exist_ok=True)
        with open(os.path.join(OUT, self.name + ".nbt"), "wb") as f:
            f.write(gzip.compress(data))
        return len(blocks)


# ---------------------------------------------------------------------------------------------
# Materials (same grey masonry family as the hand-placed ruins)
# ---------------------------------------------------------------------------------------------
def pick(rng, table):
    total = sum(w for _, w in table)
    r = rng.uniform(0, total)
    for b, w in table:
        r -= w
        if r <= 0:
            return b
    return table[-1][0]


WALL = [("minecraft:tuff_bricks", 6), ("minecraft:deepslate_bricks", 3), ("minecraft:cracked_deepslate_bricks", 2),
        ("minecraft:polished_tuff", 1), ("minecraft:chiseled_tuff_bricks", 1)]
FLOOR = [("minecraft:polished_tuff", 5), ("minecraft:tuff", 2), ("minecraft:cobbled_deepslate", 2),
         ("minecraft:chiseled_tuff", 1)]
RUBBLE = [("minecraft:tuff", 3), ("minecraft:cobbled_deepslate", 2), ("minecraft:cracked_deepslate_bricks", 1)]
TRIM = "minecraft:chiseled_tuff"
ACCENT = "minecraft:gilded_blackstone"
LIGHT = "minecraft:sea_lantern"
AIR = "minecraft:air"
ROCK = [("minecraft:tuff", 6), ("minecraft:stone", 3), ("minecraft:andesite", 1)]


def wall_column(p, x, z, h, lantern_chance=0.03):
    rng = p.rng
    for y in range(1, h + 1):
        if y == h and rng.random() < 0.25:
            p.set(x, y, z, TRIM)
        elif y == 2 and rng.random() < lantern_chance:
            p.set(x, y, z, LIGHT)
        else:
            p.set(x, y, z, pick(rng, WALL))


def floor(p, x, z, table=FLOOR):
    p.set(x, 0, z, pick(p.rng, table))


def clear_above(p, x, z, top=5):
    for y in range(1, top + 1):
        if p.get(x, y, z) is None:
            p.set(x, y, z, AIR)


WATER = "minecraft:water"
CEIL = [("minecraft:deepslate_bricks", 4), ("minecraft:tuff_bricks", 3), ("minecraft:cracked_deepslate_bricks", 2),
        ("minecraft:deepslate_tiles", 1)]


def box_shell(p, x0, x1, y0, y1, z0, z1):
    """Solid masonry box with hollow (air) interior: floor, four walls and a ceiling."""
    rng = p.rng
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(y0, y1 + 1):
                edge = x in (x0, x1) or z in (z0, z1)
                if y == y0:
                    p.set(x, y, z, pick(rng, FLOOR))
                elif y == y1:
                    p.set(x, y, z, pick(rng, CEIL))
                elif edge:
                    if y == 3 and rng.random() < 0.05:
                        p.set(x, y, z, LIGHT)
                    elif y == y1 - 1 and rng.random() < 0.3:
                        p.set(x, y, z, TRIM)
                    else:
                        p.set(x, y, z, pick(rng, WALL))
                else:
                    p.set(x, y, z, AIR)


def doorway(p, x, z, axis, y0=1, h=3):
    """Opens a 3-wide doorway through a wall (axis 'x' = wall runs along x)."""
    for y in range(y0, y0 + h):
        for d in (-1, 0, 1):
            if axis == "x":
                p.set(x + d, y, z, AIR)
            else:
                p.set(x, y, z + d, AIR)


def column(p, x, z, y0, y1, mat="minecraft:polished_deepslate"):
    for y in range(y0, y1 + 1):
        p.set(x, y, z, TRIM if y in (y0, y1) else mat)


# ---------------------------------------------------------------------------------------------
# Tunnels: 3-wide path, 4 high, fully encased (floor, walls 2 thick, ceiling)
# ---------------------------------------------------------------------------------------------
def tunnel(name, sx, sz, path_cells, entry, exits, seed, floor_at=None, rooms=()):
    floor_at = floor_at or (lambda x, z: 0)
    sy = max(floor_at(x, z) for x in range(sx) for z in range(sz)) + 6
    p = Piece(name, sx, sy, sz, seed)
    rng = p.rng
    path = set(path_cells)
    for x in range(sx):
        for z in range(sz):
            f = floor_at(x, z)
            if (x, z) in path:
                for y in range(0, f):
                    p.set(x, y, z, pick(rng, RUBBLE))
                p.set(x, f, z, pick(rng, FLOOR))
                for y in range(f + 1, f + 5):
                    p.set(x, y, z, AIR)
                p.set(x, f + 5, z, TRIM if (x + z) % 4 == 0 else pick(rng, CEIL))
                if rng.random() < 0.035:
                    p.set(x, f + 1, z, pick(rng, RUBBLE))      # fallen masonry
                continue
            near = any((x + dx, z + dz) in path for dx in range(-2, 3) for dz in range(-2, 3))
            if not near:
                continue
            adj = any((x + dx, z + dz) in path for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            for y in range(0, f + 6):
                if adj and y == f + 3 and rng.random() < 0.07:
                    p.set(x, y, z, LIGHT)
                elif adj and y == f + 1 and rng.random() < 0.1:
                    p.set(x, y, z, TRIM)
                else:
                    p.set(x, y, z, pick(rng, WALL))
    for (x0, x1, z0, z1, h) in rooms:      # side alcoves / small chambers inside the tunnel piece
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                for y in range(1, h):
                    p.set(x, y, z, AIR)
                p.set(x, h, z, pick(rng, CEIL))
    ex, ez, ef = entry
    p.jigsaw(ex, floor_at(ex, ez) + 1, ez, f"{ef}_up", ENTRY, EXIT, "minecraft:empty")
    for (x, z, f) in exits:
        p.jigsaw(x, floor_at(x, z) + 1, z, f"{f}_up", EXIT, ENTRY, TUNNELS_POOL)
    return p


def straight(x0, x1, z0, z1):
    return [(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)]


def tunnel_pieces():
    out = [
        tunnel("tunnel_straight", 9, 17, straight(3, 5, 0, 16), (4, 0, "north"), [(4, 16, "south")], 11),
        tunnel("tunnel_long_alcoves", 13, 25, straight(5, 7, 0, 24), (6, 0, "north"), [(6, 24, "south")], 12,
               rooms=[(2, 4, 6, 8, 4), (8, 10, 15, 17, 4)]),
        tunnel("tunnel_bend_east", 15, 15, straight(3, 5, 0, 9) + straight(3, 14, 7, 9),
               (4, 0, "north"), [(14, 8, "east")], 13),
        tunnel("tunnel_bend_west", 15, 15, straight(9, 11, 0, 9) + straight(0, 11, 7, 9),
               (10, 0, "north"), [(0, 8, "west")], 14),
        tunnel("tunnel_tee", 19, 13, straight(8, 10, 0, 9) + straight(0, 18, 7, 9),
               (9, 0, "north"), [(0, 8, "west"), (18, 8, "east")], 15),
        tunnel("tunnel_cross", 19, 19, straight(8, 10, 0, 18) + straight(0, 18, 8, 10),
               (9, 0, "north"), [(9, 18, "south"), (0, 9, "west"), (18, 9, "east")], 17),
    ]
    # a real labyrinth block: winding corridors, dead-end pockets, three ways on
    maze = (straight(9, 11, 0, 5) + straight(3, 11, 3, 5) + straight(3, 5, 3, 11) + straight(3, 17, 9, 11)
            + straight(15, 17, 9, 20) + straight(9, 17, 15, 17) + straight(9, 11, 15, 20)
            + straight(15, 20, 3, 5) + straight(15, 17, 3, 9) + straight(0, 5, 15, 17) + straight(3, 5, 13, 20))
    out.append(tunnel("labyrinth_maze", 21, 21, maze, (10, 0, "north"),
                      [(16, 20, "south"), (20, 4, "east"), (0, 16, "west")], 16))
    # stairs: the labyrinth climbs and dives, so it never sits on one flat layer
    def down(x, z):     # entry high (z=0), exit 5 lower
        return max(0, min(5, (14 - z) // 2))

    def up(x, z):
        return max(0, min(5, (z - 2) // 2))
    out.append(tunnel("tunnel_stair_down", 9, 17, straight(3, 5, 0, 16), (4, 0, "north"), [(4, 16, "south")], 18,
                      floor_at=down))
    out.append(tunnel("tunnel_stair_up", 9, 17, straight(3, 5, 0, 16), (4, 0, "north"), [(4, 16, "south")], 19,
                      floor_at=up))
    return out


# ---------------------------------------------------------------------------------------------
# Halls: the great chambers under each entrance shaft
# ---------------------------------------------------------------------------------------------
def hall_common(p, sx, sy, sz):
    cx, cz = sx // 2, sz // 2
    box_shell(p, 0, sx - 1, 0, sy - 1, 0, sz - 1)
    doorway(p, cx, 0, "x")
    doorway(p, cx, sz - 1, "x")
    doorway(p, 0, cz, "z")
    doorway(p, sx - 1, cz, "z")
    p.exit(cx, 0, "north")
    p.exit(cx, sz - 1, "south")
    p.exit(0, cz, "west")
    p.exit(sx - 1, cz, "east")
    # shaft opening in the ceiling + water basin to land in
    for x in range(cx - 1, cx + 2):
        for z in range(cz - 1, cz + 2):
            p.set(x, sy - 1, z, AIR)
    p.jigsaw(cx, sy - 1, cz, "up_north", SHAFT_BOTTOM, SHAFT_TOP, "minecraft:empty", joint="aligned")
    for x in range(cx - 3, cx + 4):
        for z in range(cz - 3, cz + 4):
            ring = max(abs(x - cx), abs(z - cz))
            if ring == 3:
                p.set(x, 1, z, TRIM)
            else:
                p.set(x, 0, z, "minecraft:deepslate_tiles")
                p.set(x, 1, z, WATER)
    # ladder pillar from the basin up to the shaft opening, so the way back up exists too
    for y in range(1, sy - 1):
        p.set(cx, y, cz, "minecraft:polished_deepslate" if y % 4 else TRIM)
        for (dx, dz, facing) in ((0, -1, "north"), (0, 1, "south"), (-1, 0, "west"), (1, 0, "east")):
            p.set(cx + dx, y, cz + dz, "minecraft:ladder", {"facing": facing, "waterlogged": "true" if y == 1 else "false"})


def hall_grand():
    sx, sy, sz = 29, 15, 29
    p = Piece("hall_grand", sx, sy, sz, 101)
    hall_common(p, sx, sy, sz)
    rng = p.rng
    for x in range(4, sx - 4, 5):     # colonnade grid with vault ribs
        for z in range(4, sz - 4, 5):
            if abs(x - 14) <= 4 and abs(z - 14) <= 4:
                continue
            column(p, x, z, 1, sy - 2)
            if rng.random() < 0.6:
                for d in range(1, 5):
                    p.set(x + d, sy - 2, z, "minecraft:tuff_bricks")
    for (x, z) in [(2, 2), (26, 2), (2, 26), (26, 26)]:
        p.set(x, 2, z, LIGHT)
        p.set(x, 1, z, ACCENT)
    return p


def hall_pillar_ring():
    sx, sy, sz = 27, 13, 27
    p = Piece("hall_pillar_ring", sx, sy, sz, 102)
    hall_common(p, sx, sy, sz)
    import math
    for i in range(12):
        a = i * math.pi / 6
        x, z = round(13 + 9 * math.cos(a)), round(13 + 9 * math.sin(a))
        column(p, x, z, 1, sy - 2)
        if i % 3 == 0:
            p.set(x, 4, z, LIGHT)
    for x in range(1, sx - 1):        # mosaic band on the floor
        for z in range(1, sz - 1):
            d = ((x - 13) ** 2 + (z - 13) ** 2) ** 0.5
            if 5.5 < d < 6.5 and (x + z) % 2 == 0:
                p.set(x, 0, z, ACCENT)
    return p


# ---------------------------------------------------------------------------------------------
# Entrance: the only part that shows on the surface
# ---------------------------------------------------------------------------------------------
SHAFT_DEPTH = 17   # local y of the surface (start_height -18 puts it on the ground)


def entrance(name, seed, style):
    sx = sz = 15
    sy = SHAFT_DEPTH + 12
    p = Piece(name, sx, sy, sz, seed)
    rng = p.rng
    c = 7
    # shaft shell 9x9, interior 7x7 from y=0 to the surface
    for x in range(c - 4, c + 5):
        for z in range(c - 4, c + 5):
            edge = max(abs(x - c), abs(z - c)) == 4
            for y in range(0, SHAFT_DEPTH + 1):
                if y == 0 or edge:
                    p.set(x, y, z, LIGHT if (edge and y % 6 == 3 and (x == c or z == c)) else pick(rng, WALL))
                else:
                    p.set(x, y, z, AIR)
    # spiral stair around the inner perimeter, one step per block, up to the surface
    ring = ([(x, c - 3) for x in range(c - 3, c + 3)] + [(c + 3, z) for z in range(c - 3, c + 3)]
            + [(x, c + 3) for x in range(c + 3, c - 3, -1)] + [(c - 3, z) for z in range(c + 3, c - 3, -1)])
    for i in range(SHAFT_DEPTH):
        x, z = ring[i % len(ring)]
        h = i + 1
        lap = i // len(ring)
        for y in range(1 + lap * len(ring), h + 1):
            p.set(x, y, z, "minecraft:polished_tuff" if y == h else pick(rng, WALL))
    # drop hole into the hall ceiling (the hall's water basin is right below)
    for x in range(c - 1, c + 2):
        for z in range(c - 1, c + 2):
            p.set(x, 0, z, AIR)
    p.jigsaw(c, 0, c, "down_north", SHAFT_TOP, SHAFT_BOTTOM, HALLS_POOL, joint="aligned")
    # surface ruin: cracked platform, broken walls and a gate
    s = SHAFT_DEPTH
    for x in range(sx):
        for z in range(sz):
            inner = max(abs(x - c), abs(z - c)) <= 3
            if inner:
                continue
            d = max(abs(x - c), abs(z - c))
            if d == 7 and rng.random() < 0.35:
                continue
            p.set(x, s, z, pick(rng, FLOOR) if rng.random() < 0.85 else "minecraft:cracked_deepslate_bricks")
            if d == 4:     # shaft rim / parapet
                for y in range(s + 1, s + 1 + rng.randint(0, 3)):
                    p.set(x, y, z, pick(rng, WALL))
            for y in range(s + 1, s + 5):
                if p.get(x, y, z) is None:
                    p.set(x, y, z, AIR)
    # keep the stair's top landing open: the last step leads out through the south rim
    lx, lz = ring[SHAFT_DEPTH - 1]
    for y in range(s + 1, s + 4):
        for d in (-1, 0, 1):
            p.set(lx + d, y, lz + 1, AIR)
    if style == 0:      # twin gate pylons with a lintel
        for px in (c - 3, c + 3):
            column(p, px, 1, s + 1, s + 10, "minecraft:polished_deepslate")
        for x in range(c - 3, c + 4):
            p.set(x, s + 10, 1, "minecraft:tuff_bricks")
        p.set(c, s + 11, 1, LIGHT)
    elif style == 1:    # four broken corner obelisks
        for (x, z) in [(1, 1), (13, 1), (1, 13), (13, 13)]:
            column(p, x, z, s + 1, s + 3 + rng.randint(2, 8), "minecraft:polished_deepslate")
        p.set(1, s + 2, 1, LIGHT)
        p.set(13, s + 2, 13, LIGHT)
    else:               # half-buried dome ribs over the shaft
        import math
        for i in range(8):
            a = i * math.pi / 4
            for t in range(0, 9):
                r = 6 - t * 0.45
                x, z = round(c + r * math.cos(a)), round(c + r * math.sin(a))
                y = s + 1 + round(5 * math.sin(t * math.pi / 16))
                if rng.random() < 0.85:
                    p.set(x, y, z, "minecraft:tuff_bricks")
    return p


# ---------------------------------------------------------------------------------------------
# Rooms: dead ends of the labyrinth (entry on the north wall, centred)
# ---------------------------------------------------------------------------------------------
def room(name, sx, sy, sz, seed):
    p = Piece(name, sx, sy, sz, seed)
    box_shell(p, 0, sx - 1, 0, sy - 1, 0, sz - 1)
    doorway(p, sx // 2, 0, "x")
    p.entry(sx // 2, 0, "north")
    return p


def room_vault():
    p = room("room_vault", 15, 10, 15, 201)
    for step in range(3):
        r = 4 - step
        for x in range(7 - r, 8 + r):
            for z in range(8 - r, 9 + r):
                p.set(x, 1 + step, z, "minecraft:polished_tuff" if step < 2 else ACCENT)
    p.set(7, 4, 8, LIGHT)
    for (x, z) in [(2, 3), (12, 3), (2, 12), (12, 12)]:
        column(p, x, z, 1, 8)
    return p


def room_crypt():
    p = room("room_crypt", 13, 8, 23, 202)
    for z in range(4, 21, 4):
        for x in (3, 9):
            column(p, x, z, 1, 6)
        for x in range(5, 8):   # sarcophagus
            p.set(x, 1, z, "minecraft:polished_deepslate")
        p.set(6, 2, z, "minecraft:chiseled_deepslate")
    p.set(6, 3, 21, LIGHT)
    return p


def room_monolith():
    p = room("room_monolith", 13, 20, 13, 203)
    for y in range(1, 18):
        r = 1 if y < 12 else 0
        lean = (y - 1) // 8
        for x in range(6 - r, 7 + r):
            for z in range(7 - r, 8 + r):
                p.set(x + lean, y, z, LIGHT if y in (5, 13) and x == 6 else
                      ("minecraft:polished_deepslate" if y % 3 else TRIM))
    return p


def room_gate_hall():
    p = room("room_gate_hall", 19, 15, 13, 204)
    rng = p.rng
    import math
    for x in range(1, 18):      # sealed inner gate on the far wall
        t = (x - 9) / 6.0
        under = int(round(3 + 7 * math.sqrt(max(0.0, 1 - t * t)))) if abs(t) <= 1 else 1
        for y in range(under, 14):
            p.set(x, y, 10, pick(rng, WALL))
        for y in range(1, under):
            p.set(x, y, 11, ACCENT if (x + y) % 3 == 0 else "minecraft:deepslate_tiles")
    p.set(9, 11, 9, LIGHT)
    return p


def room_collapse():
    p = room("room_collapse", 11, 8, 11, 205)
    rng = p.rng
    for x in range(1, 10):
        for z in range(3, 10):
            h = max(0, int(6 - ((x - 6) ** 2 + (z - 8) ** 2) ** 0.5))
            for y in range(1, h + 1):
                if rng.random() < 0.85:
                    p.set(x, y, z, pick(rng, RUBBLE))
    p.set(5, 2, 2, LIGHT)
    return p


def main():
    import glob
    for old in glob.glob(os.path.join(OUT, "*.nbt")):
        os.remove(old)
    pieces = (tunnel_pieces() + [hall_grand(), hall_pillar_ring()]
              + [entrance("entrance_gate", 301, 0), entrance("entrance_obelisks", 302, 1), entrance("entrance_dome", 303, 2)]
              + [room_vault(), room_crypt(), room_monolith(), room_gate_hall(), room_collapse()])
    for p in pieces:
        p.fill_rock(SHAFT_DEPTH if p.name.startswith("entrance") else None)
        n = p.write()
        print(f"{p.name:22s} size={p.size} blocks={n}")


if __name__ == "__main__":
    main()
