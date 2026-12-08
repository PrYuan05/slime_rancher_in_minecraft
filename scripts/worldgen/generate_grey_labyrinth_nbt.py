#!/usr/bin/env python3
"""
Repeatable generator for Grey Labyrinth editable Jigsaw .nbt structures (MC DataVersion 4671).

Convention across all 9 pieces:
- y = 0..2 : deep subterranean foundation piers/plinths (prevents floating on slopes)
- y = 3    : walkable floor/pavement + natural tuff/andesite/gravel environmental framing
- y = 4+   : monumental brutalist ruins, odd-width symmetry, ribbed vaulted arches & recessed prism alcoves
- y = 4    : horizontal Jigsaw connectors on outer boundary faces (connector name: mcslime:labyrinth_passage)
"""

from __future__ import annotations

import gzip
import math
import struct
from pathlib import Path
from typing import Any

DATA_VERSION = 4671
CONNECTOR = "mcslime:labyrinth_passage"

OUT_DIR = Path(__file__).resolve().parents[2] / "src/main/resources/data/mcslime/structure/grey_labyrinth"


# ---------------------------------------------------------------------------
# Minimal pure-stdlib Big-Endian NBT writer
# ---------------------------------------------------------------------------
TAG_END = 0
TAG_BYTE = 1
TAG_SHORT = 2
TAG_INT = 3
TAG_LONG = 4
TAG_FLOAT = 5
TAG_DOUBLE = 6
TAG_BYTE_ARRAY = 7
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10
TAG_INT_ARRAY = 11


def _pack_str(s: str) -> bytes:
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def _pack_payload(tag_type: int, val: Any) -> bytes:
    if tag_type == TAG_BYTE:
        return struct.pack(">b", int(val))
    if tag_type == TAG_SHORT:
        return struct.pack(">h", int(val))
    if tag_type == TAG_INT:
        return struct.pack(">i", int(val))
    if tag_type == TAG_LONG:
        return struct.pack(">q", int(val))
    if tag_type == TAG_FLOAT:
        return struct.pack(">f", float(val))
    if tag_type == TAG_DOUBLE:
        return struct.pack(">d", float(val))
    if tag_type == TAG_STRING:
        return _pack_str(str(val))
    if tag_type == TAG_INT_ARRAY:
        return struct.pack(">i", len(val)) + b"".join(struct.pack(">i", int(x)) for x in val)
    if tag_type == TAG_LIST:
        elem_type, items = val
        return struct.pack(">bi", elem_type, len(items)) + b"".join(_pack_payload(elem_type, it) for it in items)
    if tag_type == TAG_COMPOUND:
        out = bytearray()
        for k, (t, v) in val.items():
            out.append(t)
            out.extend(_pack_str(k))
            out.extend(_pack_payload(t, v))
        out.append(TAG_END)
        return bytes(out)
    raise ValueError(f"Unsupported NBT tag type: {tag_type}")


def write_nbt_compound(path: Path, root: dict[str, tuple[int, Any]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = bytearray([TAG_COMPOUND])
    raw.extend(_pack_str(""))
    raw.extend(_pack_payload(TAG_COMPOUND, root))
    with gzip.open(path, "wb") as f:
        f.write(bytes(raw))


# ---------------------------------------------------------------------------
# Structure builder helper
# ---------------------------------------------------------------------------
class StructureBuilder:
    def __init__(self, sx: int, sy: int, sz: int) -> None:
        self.sx = sx
        self.sy = sy
        self.sz = sz
        self._blocks: dict[tuple[int, int, int], tuple[str, dict[str, str] | None, dict[str, tuple[int, Any]] | None]] = {}

    def set(
        self,
        x: int,
        y: int,
        z: int,
        block: str,
        props: dict[str, str] | None = None,
        nbt: dict[str, tuple[int, Any]] | None = None,
    ) -> None:
        if 0 <= x < self.sx and 0 <= y < self.sy and 0 <= z < self.sz:
            self._blocks[(x, y, z)] = (block, props, nbt)

    def clear(self, x: int, y: int, z: int) -> None:
        self._blocks.pop((x, y, z), None)

    def fill(
        self,
        x1: int,
        y1: int,
        z1: int,
        x2: int,
        y2: int,
        z2: int,
        block: str,
        props: dict[str, str] | None = None,
    ) -> None:
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1):
                    self.set(x, y, z, block, props)

    def hollow_box(self, x1: int, y1: int, z1: int, x2: int, y2: int, z2: int) -> None:
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1):
                    self.clear(x, y, z)

    def pillar(self, x: int, z: int, y_bot: int, y_top: int, base_plinth: bool = True) -> None:
        self.fill(x, 0, z, x, 2, z, "minecraft:deepslate")
        if base_plinth:
            self.set(x, y_bot, z, "minecraft:polished_tuff")
            self.fill(x, y_bot + 1, z, x, y_top - 1, z, "minecraft:tuff_bricks")
            self.set(x, y_top, z, "minecraft:chiseled_tuff")
        else:
            self.fill(x, y_bot, z, x, y_top, z, "minecraft:tuff_bricks")

    def jigsaw(
        self,
        x: int,
        y: int,
        z: int,
        facing: str,
        *,
        name: str,
        target: str,
        pool: str,
        final_state: str = "minecraft:air",
        joint: str = "aligned",
        selection_priority: int = 1,
        placement_priority: int = 1,
    ) -> None:
        nbt = {
            "id": (TAG_STRING, "minecraft:jigsaw"),
            "name": (TAG_STRING, name),
            "target": (TAG_STRING, target),
            "pool": (TAG_STRING, pool),
            "final_state": (TAG_STRING, final_state),
            "joint": (TAG_STRING, joint),
            "selection_priority": (TAG_INT, selection_priority),
            "placement_priority": (TAG_INT, placement_priority),
        }
        self.set(x, y, z, "minecraft:jigsaw", {"orientation": f"{facing}_up"}, nbt=nbt)

    def save(self, filename: str) -> None:
        palette_list: list[tuple[str, tuple[tuple[str, str], ...] | None]] = []
        palette_idx: dict[tuple[str, tuple[tuple[str, str], ...] | None], int] = {}
        block_entries = []

        for (x, y, z) in sorted(self._blocks.keys()):
            name, props, nbt = self._blocks[(x, y, z)]
            prop_key = tuple(sorted(props.items())) if props else None
            key = (name, prop_key)
            if key not in palette_idx:
                palette_idx[key] = len(palette_list)
                palette_list.append(key)
            state_i = palette_idx[key]
            entry: dict[str, tuple[int, Any]] = {
                "pos": (TAG_LIST, (TAG_INT, [x, y, z])),
                "state": (TAG_INT, state_i),
            }
            if nbt is not None:
                entry["nbt"] = (TAG_COMPOUND, nbt)
            block_entries.append(entry)

        palette_nbt = []
        for name, prop_key in palette_list:
            comp: dict[str, tuple[int, Any]] = {"Name": (TAG_STRING, name)}
            if prop_key:
                comp["Properties"] = (
                    TAG_COMPOUND,
                    {k: (TAG_STRING, v) for k, v in prop_key},
                )
            palette_nbt.append(comp)

        root = {
            "DataVersion": (TAG_INT, DATA_VERSION),
            "size": (TAG_LIST, (TAG_INT, [self.sx, self.sy, self.sz])),
            "palette": (TAG_LIST, (TAG_COMPOUND, palette_nbt)),
            "blocks": (TAG_LIST, (TAG_COMPOUND, block_entries)),
            "entities": (TAG_LIST, (TAG_COMPOUND, [])),
        }
        write_nbt_compound(OUT_DIR / filename, root)


# ---------------------------------------------------------------------------
# Helpers for architectural motifs (vaulted arches & environmental framing)
# ---------------------------------------------------------------------------
def ground_framing_ring(b: StructureBuilder, x1: int, z1: int, x2: int, z2: int) -> None:
    """Adds subtle natural tuff/andesite/gravel framing stones around perimeter y=3."""
    for x in range(x1, x2 + 1):
        for z in (z1, z2):
            if (x + z) % 3 == 0:
                b.fill(x, 0, z, x, 2, z, "minecraft:tuff")
                b.set(x, 3, z, "minecraft:gravel" if (x % 2 == 0) else "minecraft:andesite")
    for z in range(z1 + 1, z2):
        for x in (x1, x2):
            if (x * 2 + z) % 3 == 0:
                b.fill(x, 0, z, x, 2, z, "minecraft:tuff")
                b.set(x, 3, z, "minecraft:gravel" if (z % 2 == 0) else "minecraft:tuff")


def vault_rib_x_axis(
    b: StructureBuilder,
    z: int,
    x1: int,
    x2: int,
    y_spring: int,
    y_crown: int,
    *,
    block: str = "minecraft:tuff_bricks",
    keystone: str = "minecraft:chiseled_tuff",
) -> None:
    """Sweeps a pointed cathedral-style stone arch rib across X=[x1..x2] at fixed Z."""
    mid = (x1 + x2) / 2.0
    half = max(1.0, (x2 - x1) / 2.0)
    for x in range(x1, x2 + 1):
        norm = abs(x - mid) / half
        arch_y = int(round(y_crown - (y_crown - y_spring) * (norm ** 1.55)))
        b.set(x, arch_y, z, keystone if x == int(round(mid)) else block)
        b.set(x, arch_y + 1, z, "minecraft:deepslate_bricks")
        # Inverted stair soffit curve for smooth inner cavern vault silhouette
        if x < mid and arch_y - 1 >= y_spring:
            b.set(x, arch_y - 1, z, "minecraft:tuff_brick_stairs", {"facing": "west", "half": "top", "shape": "straight"})
        elif x > mid and arch_y - 1 >= y_spring:
            b.set(x, arch_y - 1, z, "minecraft:tuff_brick_stairs", {"facing": "east", "half": "top", "shape": "straight"})
        else:
            b.set(x, arch_y - 1, z, "minecraft:tuff_brick_slab", {"type": "top"})


def vault_rib_z_axis(
    b: StructureBuilder,
    x: int,
    z1: int,
    z2: int,
    y_spring: int,
    y_crown: int,
    *,
    block: str = "minecraft:tuff_bricks",
    keystone: str = "minecraft:chiseled_tuff",
) -> None:
    """Sweeps a pointed cathedral-style stone arch rib across Z=[z1..z2] at fixed X."""
    mid = (z1 + z2) / 2.0
    half = max(1.0, (z2 - z1) / 2.0)
    for z in range(z1, z2 + 1):
        norm = abs(z - mid) / half
        arch_y = int(round(y_crown - (y_crown - y_spring) * (norm ** 1.55)))
        b.set(x, arch_y, z, keystone if z == int(round(mid)) else block)
        b.set(x, arch_y + 1, z, "minecraft:deepslate_bricks")
        if z < mid and arch_y - 1 >= y_spring:
            b.set(x, arch_y - 1, z, "minecraft:tuff_brick_stairs", {"facing": "north", "half": "top", "shape": "straight"})
        elif z > mid and arch_y - 1 >= y_spring:
            b.set(x, arch_y - 1, z, "minecraft:tuff_brick_stairs", {"facing": "south", "half": "top", "shape": "straight"})
        else:
            b.set(x, arch_y - 1, z, "minecraft:tuff_brick_slab", {"type": "top"})


# ---------------------------------------------------------------------------
# 1. sunken_courtyard.nbt (17 x 15 x 17) — Primary 4-way Vaulted Anchor
# ---------------------------------------------------------------------------
def build_sunken_courtyard() -> None:
    b = StructureBuilder(17, 15, 17)
    ground_framing_ring(b, 0, 0, 16, 16)
    b.fill(1, 0, 1, 15, 2, 15, "minecraft:tuff")
    b.fill(1, 3, 1, 15, 3, 15, "minecraft:polished_tuff")

    # Sunken central basin (y=2 carved out) with glowing geometric floor inlay
    b.hollow_box(4, 3, 4, 12, 3, 12)
    b.fill(4, 0, 4, 12, 1, 12, "minecraft:deepslate_bricks")
    b.fill(4, 2, 4, 12, 2, 12, "minecraft:tuff_bricks")
    b.set(8, 2, 8, "minecraft:sea_lantern")
    b.set(8, 3, 8, "minecraft:light_blue_stained_glass")
    for dx, dz in ((2, 0), (-2, 0), (0, 2), (0, -2)):
        b.set(8 + dx, 2, 8 + dz, "minecraft:gilded_blackstone")

    # Thick stepped corner & gate buttress piers
    piers = [
        (1, 1), (15, 1), (1, 15), (15, 15),
        (5, 1), (11, 1), (5, 15), (11, 15),
        (1, 5), (1, 11), (15, 5), (15, 11),
    ]
    for x, z in piers:
        b.pillar(x, z, 3, 11, base_plinth=True)
        b.set(x, 4, z, "minecraft:deepslate_bricks")

    # Double-tier recessed glowing wall bays
    for x in (2, 3, 4, 12, 13, 14):
        for z in (1, 15):
            b.fill(x, 3, z, x, 9, z, "minecraft:tuff_bricks")
            b.set(x, 10, z, "minecraft:tuff_brick_slab", {"type": "bottom"})
    for z in (2, 3, 4, 12, 13, 14):
        for x in (1, 15):
            b.fill(x, 3, z, x, 9, z, "minecraft:tuff_bricks")
            b.set(x, 10, z, "minecraft:tuff_brick_slab", {"type": "bottom"})
    for x, z in ((3, 1), (13, 1), (3, 15), (13, 15), (1, 3), (1, 13), (15, 3), (15, 13)):
        b.set(x, 6, z, "minecraft:light_blue_stained_glass")
        b.set(x, 7, z, "minecraft:light_blue_stained_glass")
        b.set(x, 5, z, "minecraft:gilded_blackstone")

    # 4 monumental vaulted entry portals (arch ribs across N/S/E/W gates)
    for x in (6, 7, 8, 9, 10):
        b.set(x, 3, 0, "minecraft:polished_tuff")
        b.fill(x, 0, 0, x, 2, 0, "minecraft:tuff")
        b.set(x, 3, 16, "minecraft:polished_tuff")
        b.fill(x, 0, 16, x, 2, 16, "minecraft:tuff")
    for z in (6, 7, 8, 9, 10):
        b.set(0, 3, z, "minecraft:polished_tuff")
        b.fill(0, 0, z, 0, 2, z, "minecraft:tuff")
        b.set(16, 3, z, "minecraft:polished_tuff")
        b.fill(16, 0, z, 16, 2, z, "minecraft:tuff")

    for gz in (1, 2, 14, 15):
        vault_rib_x_axis(b, gz, 5, 11, 8, 12, keystone="minecraft:gilded_blackstone")
    for gx in (1, 2, 14, 15):
        vault_rib_z_axis(b, gx, 5, 11, 8, 12, keystone="minecraft:gilded_blackstone")

    b.jigsaw(8, 4, 0, "north", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=2)
    b.jigsaw(8, 4, 16, "south", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=2)
    b.jigsaw(16, 4, 8, "east", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=2)
    b.jigsaw(0, 4, 8, "west", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=2)
    b.save("sunken_courtyard.nbt")


# ---------------------------------------------------------------------------
# 2. vaulted_cavern_hall.nbt (17 x 18 x 17) — NEW Cavern-Style Groin Vault Hall
# ---------------------------------------------------------------------------
def build_vaulted_cavern_hall() -> None:
    b = StructureBuilder(17, 18, 17)
    ground_framing_ring(b, 0, 0, 16, 16)
    b.fill(1, 0, 1, 15, 2, 15, "minecraft:deepslate")
    b.fill(1, 3, 1, 15, 3, 15, "minecraft:polished_tuff")
    # Decorative floor ring + glowing prism heart
    for i in range(4, 13):
        b.set(i, 3, 4, "minecraft:deepslate_bricks")
        b.set(i, 3, 12, "minecraft:deepslate_bricks")
        b.set(4, 3, i, "minecraft:deepslate_bricks")
        b.set(12, 3, i, "minecraft:deepslate_bricks")
    b.set(8, 2, 8, "minecraft:sea_lantern")
    b.set(8, 3, 8, "minecraft:light_blue_stained_glass")

    # 4 corner heavy 3x3 cavern bastions
    for cx in (1, 13):
        for cz in (1, 13):
            b.fill(cx, 0, cz, cx + 2, 2, cz + 2, "minecraft:deepslate")
            b.fill(cx, 3, cz, cx + 2, 5, cz + 2, "minecraft:deepslate_bricks")
            b.fill(cx, 6, cz, cx + 2, 12, cz + 2, "minecraft:tuff_bricks")
            b.fill(cx, 13, cz, cx + 2, 13, cz + 2, "minecraft:chiseled_tuff")
            # Recessed glowing lantern inside inner bastion corner
            lx = cx + 2 if cx == 1 else cx
            lz = cz + 2 if cz == 1 else cz
            b.set(lx, 7, lz, "minecraft:sea_lantern")
            b.set(lx, 8, lz, "minecraft:light_blue_stained_glass")

    # Gate walkways out to boundary faces
    for x in (6, 7, 8, 9, 10):
        b.fill(x, 0, 0, x, 2, 0, "minecraft:tuff")
        b.set(x, 3, 0, "minecraft:polished_tuff")
        b.fill(x, 0, 16, x, 2, 16, "minecraft:tuff")
        b.set(x, 3, 16, "minecraft:polished_tuff")
    for z in (6, 7, 8, 9, 10):
        b.fill(0, 0, z, 0, 2, z, "minecraft:tuff")
        b.set(0, 3, z, "minecraft:polished_tuff")
        b.fill(16, 0, z, 16, 2, z, "minecraft:tuff")
        b.set(16, 3, z, "minecraft:polished_tuff")

    # Sweeping ribbed cavern barrel/groin vaults overhead!
    for z in (2, 4, 8, 12, 14):
        vault_rib_x_axis(b, z, 3, 13, 8, 15, keystone="minecraft:gilded_blackstone" if z == 8 else "minecraft:chiseled_tuff")
    for x in (2, 4, 8, 12, 14):
        vault_rib_z_axis(b, x, 3, 13, 8, 15, keystone="minecraft:gilded_blackstone" if x == 8 else "minecraft:chiseled_tuff")

    # Partial cavern stone vault roof web bridging ribs (leaving dramatic oculus/breaks at center)
    for x in range(3, 14):
        for z in range(3, 14):
            dx = abs(x - 8)
            dz = abs(z - 8)
            if dx <= 1 and dz <= 1:
                continue  # Central skylight oculus
            dome_y = int(round(16 - 0.14 * (dx * dx + dz * dz)))
            dome_y = max(11, min(16, dome_y))
            b.set(x, dome_y, z, "minecraft:deepslate_bricks" if (dx + dz) % 2 == 0 else "minecraft:tuff_bricks")

    # Hanging prism chandelier ring beneath oculus
    for dx, dz in ((2, 2), (-2, 2), (2, -2), (-2, -2)):
        b.set(8 + dx, 13, 8 + dz, "minecraft:tuff_bricks")
        b.set(8 + dx, 12, 8 + dz, "minecraft:sea_lantern")

    b.jigsaw(8, 4, 0, "north", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=1)
    b.jigsaw(8, 4, 16, "south", name=CONNECTOR, target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=1)
    b.jigsaw(16, 4, 8, "east", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=1)
    b.jigsaw(0, 4, 8, "west", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=1)
    b.save("vaulted_cavern_hall.nbt")


# ---------------------------------------------------------------------------
# 3. twin_gate_towers.nbt (17 x 20 x 11) — Taller Vaulted Gate Towers
# ---------------------------------------------------------------------------
def build_twin_gate_towers() -> None:
    b = StructureBuilder(17, 20, 11)
    ground_framing_ring(b, 0, 0, 16, 10)
    b.fill(1, 0, 1, 15, 2, 9, "minecraft:tuff")
    b.fill(1, 3, 1, 15, 3, 9, "minecraft:polished_tuff")
    b.fill(6, 0, 0, 10, 2, 10, "minecraft:tuff")
    b.fill(6, 3, 0, 10, 3, 10, "minecraft:polished_tuff")

    for tx in (1, 11):
        b.fill(tx, 3, 2, tx + 4, 5, 8, "minecraft:deepslate_bricks")
        b.fill(tx, 6, 2, tx + 4, 15, 8, "minecraft:tuff_bricks")
        b.hollow_box(tx + 1, 4, 3, tx + 3, 14, 7)
        # Crown cornice & corner pinnacles
        b.fill(tx, 16, 2, tx + 4, 16, 8, "minecraft:chiseled_tuff")
        for cx in (tx, tx + 4):
            for cz in (2, 8):
                b.fill(cx, 17, cz, cx, 18, cz, "minecraft:tuff_bricks")
        # Double-height recessed prism slits
        for wz in (2, 8):
            b.fill(tx + 1, 9, wz, tx + 3, 12, wz, "minecraft:light_blue_stained_glass")
        b.fill(tx + 2, 9, 5, tx + 2, 12, 5, "minecraft:sea_lantern")

    # Soaring vaulted gateway tunnel connecting both towers (z=2..8)
    for z in range(2, 9):
        vault_rib_x_axis(b, z, 5, 11, 8, 13, keystone="minecraft:gilded_blackstone" if z == 5 else "minecraft:chiseled_tuff")
    b.fill(6, 14, 3, 10, 14, 7, "minecraft:polished_tuff")

    b.jigsaw(8, 4, 10, "south", name=CONNECTOR, target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=1)
    b.jigsaw(8, 4, 0, "north", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=2, placement_priority=1)
    b.save("twin_gate_towers.nbt")


# ---------------------------------------------------------------------------
# 4. pillar_colonnade.nbt (13 x 16 x 15) — Vaulted Gallery Corridor
# ---------------------------------------------------------------------------
def build_pillar_colonnade() -> None:
    b = StructureBuilder(13, 16, 15)
    ground_framing_ring(b, 0, 0, 12, 14)
    b.fill(2, 0, 0, 10, 2, 14, "minecraft:tuff")
    b.fill(2, 3, 0, 10, 3, 14, "minecraft:polished_tuff")

    for z in (1, 5, 9, 13):
        for x in (2, 10):
            b.pillar(x, z, 3, 11, base_plinth=True)
            b.set(x, 4, z, "minecraft:deepslate_bricks")
            # Outer buttress fin
            bx = x - 1 if x == 2 else x + 1
            b.fill(bx, 0, z, bx, 2, z, "minecraft:deepslate")
            b.fill(bx, 3, z, bx, 7, z, "minecraft:deepslate_bricks")
            b.set(bx, 8, z, "minecraft:tuff_brick_stairs", {"facing": "east" if x == 2 else "west", "half": "bottom", "shape": "straight"})
        # Vaulted stone ribs overhead (leave z=5 partially ruined open!)
        if z != 5:
            vault_rib_x_axis(b, z, 2, 10, 8, 13)
        else:
            b.set(3, 9, z, "minecraft:tuff_brick_stairs", {"facing": "west", "half": "top", "shape": "straight"})
            b.set(9, 9, z, "minecraft:tuff_brick_stairs", {"facing": "east", "half": "top", "shape": "straight"})

    # Vault roof shell over unbroken bay z=9..13
    for z in range(9, 14):
        for x in range(3, 10):
            norm = abs(x - 6) / 4.0
            ry = int(round(14 - 5 * (norm ** 1.55)))
            b.set(x, ry, z, "minecraft:tuff_bricks")

    # Glowing side lanterns between z=9..13
    b.set(2, 7, 11, "minecraft:sea_lantern")
    b.set(10, 7, 11, "minecraft:sea_lantern")

    b.jigsaw(6, 4, 14, "south", name=CONNECTOR, target="minecraft:empty", pool="minecraft:empty", selection_priority=1, placement_priority=1)
    b.jigsaw(6, 4, 0, "north", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/landmarks", selection_priority=1, placement_priority=1)
    b.save("pillar_colonnade.nbt")


# ---------------------------------------------------------------------------
# 5. collapsed_bridge.nbt (13 x 15 x 15) — Monumental Viaduct Span
# ---------------------------------------------------------------------------
def build_collapsed_bridge() -> None:
    b = StructureBuilder(13, 15, 15)
    ground_framing_ring(b, 0, 0, 12, 14)
    b.fill(3, 0, 0, 9, 2, 14, "minecraft:tuff")
    b.fill(3, 3, 0, 9, 3, 3, "minecraft:polished_tuff")
    b.fill(3, 3, 11, 9, 3, 14, "minecraft:polished_tuff")
    b.fill(3, 2, 4, 9, 2, 10, "minecraft:gravel")
    b.fill(4, 3, 4, 8, 3, 10, "minecraft:tuff_bricks")

    for z in (2, 7, 12):
        for x in (3, 9):
            b.pillar(x, z, 3, 10, base_plinth=True)
        vault_rib_x_axis(b, z, 3, 9, 7, 12)
    b.hollow_box(5, 11, 7, 7, 13, 7)  # Intentional central ruin break on middle rib

    for z in range(3, 12):
        b.set(3, 4, z, "minecraft:tuff_brick_slab", {"type": "bottom"})
        b.set(9, 4, z, "minecraft:tuff_brick_slab", {"type": "bottom"})

    b.jigsaw(6, 4, 14, "south", name=CONNECTOR, target="minecraft:empty", pool="minecraft:empty", selection_priority=1, placement_priority=1)
    b.jigsaw(6, 4, 0, "north", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/landmarks", selection_priority=1, placement_priority=1)
    b.save("collapsed_bridge.nbt")


# ---------------------------------------------------------------------------
# 6. broken_archway.nbt (15 x 18 x 9) — Towering Ruined Vaulted Triumphal Arch
# ---------------------------------------------------------------------------
def build_broken_archway() -> None:
    b = StructureBuilder(15, 18, 9)
    ground_framing_ring(b, 0, 0, 14, 8)
    b.fill(1, 0, 0, 13, 2, 8, "minecraft:tuff")
    b.fill(1, 3, 0, 13, 3, 8, "minecraft:polished_tuff")

    for px in (1, 10):
        b.fill(px, 3, 2, px + 3, 5, 6, "minecraft:deepslate_bricks")
        b.fill(px, 6, 2, px + 3, 12, 6, "minecraft:tuff_bricks")
        # Recessed tall prism niche
        b.clear(px + 1, 7, 2)
        b.clear(px + 2, 7, 2)
        b.clear(px + 1, 8, 2)
        b.clear(px + 2, 8, 2)
        b.set(px + 1, 7, 3, "minecraft:sea_lantern")
        b.set(px + 2, 8, 3, "minecraft:gilded_blackstone")

    for z in (2, 3, 4, 5, 6):
        vault_rib_x_axis(b, z, 4, 10, 9, 14, keystone="minecraft:gilded_blackstone" if z == 4 else "minecraft:chiseled_tuff")
    b.fill(4, 15, 3, 8, 16, 5, "minecraft:tuff_bricks")
    b.set(6, 17, 4, "minecraft:chiseled_tuff")

    b.jigsaw(7, 4, 8, "south", name=CONNECTOR, target="minecraft:empty", pool="minecraft:empty", selection_priority=1, placement_priority=1)
    b.jigsaw(7, 4, 0, "north", name="minecraft:empty", target=CONNECTOR, pool="mcslime:grey_labyrinth/corridors", selection_priority=1, placement_priority=1)
    b.save("broken_archway.nbt")


# ---------------------------------------------------------------------------
# 7. prism_obelisk.nbt (11 x 21 x 11) — Towering Stepped Prism Obelisk
# ---------------------------------------------------------------------------
def build_prism_obelisk() -> None:
    b = StructureBuilder(11, 21, 11)
    ground_framing_ring(b, 0, 0, 10, 10)
    b.fill(1, 0, 1, 9, 2, 9, "minecraft:deepslate")
    b.fill(1, 3, 1, 9, 3, 9, "minecraft:polished_tuff")
    b.fill(3, 0, 8, 7, 2, 10, "minecraft:tuff")
    b.fill(3, 3, 8, 7, 3, 10, "minecraft:polished_tuff")

    b.fill(2, 4, 2, 8, 5, 8, "minecraft:deepslate_bricks")
    # Cantilevered buttress fins on 4 cardinal faces
    for dx, dz in ((3, 0), (-3, 0), (0, 3), (0, -3)):
        b.fill(5 + dx, 4, 5 + dz, 5 + dx, 11, 5 + dz, "minecraft:tuff_bricks")
        b.set(5 + dx, 12, 5 + dz, "minecraft:tuff_brick_slab", {"type": "bottom"})

    for y in range(6, 16):
        for dx, dz in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            b.set(5 + dx, y, 5 + dz, "minecraft:tuff_bricks")
        is_core = 8 <= y <= 13
        b.set(5, y, 5, "minecraft:sea_lantern" if is_core else "minecraft:chiseled_tuff")
        for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            b.set(5 + dx, y, 5 + dz, "minecraft:light_blue_stained_glass" if is_core else "minecraft:polished_tuff")

    b.fill(4, 16, 4, 6, 17, 6, "minecraft:chiseled_tuff")
    b.set(5, 18, 5, "minecraft:gilded_blackstone")
    b.set(5, 19, 5, "minecraft:sea_lantern")
    b.set(5, 20, 5, "minecraft:tuff_brick_slab", {"type": "bottom"})

    b.jigsaw(5, 4, 10, "south", name=CONNECTOR, target="minecraft:empty", pool="minecraft:empty", selection_priority=0, placement_priority=0)
    b.save("prism_obelisk.nbt")


# ---------------------------------------------------------------------------
# 8. ruined_end_wall.nbt (9 x 11 x 4) — Vaulted Blind-Arch Fallback End-Cap
# ---------------------------------------------------------------------------
def build_ruined_end_wall() -> None:
    b = StructureBuilder(9, 11, 4)
    ground_framing_ring(b, 0, 0, 8, 3)
    b.fill(0, 0, 0, 8, 2, 3, "minecraft:tuff")
    b.fill(1, 3, 0, 7, 3, 3, "minecraft:polished_tuff")

    b.fill(1, 4, 1, 7, 8, 1, "minecraft:tuff_bricks")
    vault_rib_x_axis(b, 2, 1, 7, 5, 9)
    b.set(4, 6, 1, "minecraft:gilded_blackstone")
    b.set(3, 4, 2, "minecraft:tuff_brick_slab", {"type": "bottom"})
    b.set(5, 4, 2, "minecraft:andesite")

    b.jigsaw(4, 4, 3, "south", name=CONNECTOR, target="minecraft:empty", pool="minecraft:empty", final_state="minecraft:tuff_bricks", selection_priority=0, placement_priority=0)
    b.save("ruined_end_wall.nbt")


# ---------------------------------------------------------------------------
# 9. collapsed_pillar_cap.nbt (9 x 10 x 4) — Ruined Arch Springer End-Cap
# ---------------------------------------------------------------------------
def build_collapsed_pillar_cap() -> None:
    b = StructureBuilder(9, 10, 4)
    ground_framing_ring(b, 0, 0, 8, 3)
    b.fill(0, 0, 0, 8, 2, 3, "minecraft:tuff")
    b.fill(1, 3, 0, 7, 3, 3, "minecraft:gravel")
    b.fill(2, 3, 1, 6, 3, 3, "minecraft:polished_tuff")

    b.pillar(1, 1, 3, 8, base_plinth=True)
    b.pillar(7, 1, 3, 6, base_plinth=True)
    b.set(2, 7, 1, "minecraft:tuff_brick_stairs", {"facing": "west", "half": "top", "shape": "straight"})
    b.set(6, 5, 1, "minecraft:tuff_brick_stairs", {"facing": "east", "half": "top", "shape": "straight"})
    b.set(3, 4, 1, "minecraft:andesite")

    b.jigsaw(4, 4, 3, "south", name=CONNECTOR, target="minecraft:empty", pool="minecraft:empty", final_state="minecraft:air", selection_priority=0, placement_priority=0)
    b.save("collapsed_pillar_cap.nbt")


def main() -> None:
    build_sunken_courtyard()
    build_vaulted_cavern_hall()
    build_twin_gate_towers()
    build_pillar_colonnade()
    build_collapsed_bridge()
    build_broken_archway()
    build_prism_obelisk()
    build_ruined_end_wall()
    build_collapsed_pillar_cap()
    print(f"Generated 9 Grey Labyrinth vaulted NBT structures in {OUT_DIR}")


if __name__ == "__main__":
    main()
