"""Writes the rainbow gate's veil and rainbow-stair models and blockstates (one 8 x 8 block picture, a tile per cell).

The veil texture (paint_rainbow_veil.py) is 128 x 128 a frame: 8 x 8 tiles of 16 px. A veil cell's COL / ROW
(0..7) pick its tile: COL = floorMod(-(the cell's x, or z on a Z sheet), 8), ROW = floorMod(height above the opening's
foot - 1, 8), set by the gateway datagen (LabyrinthGateway). In model UV (16 = the whole texture) a tile is 2 x 2.
Both faces map u = tile + (16 - x) / 8, the way the 16 px sheet did (u = 16 - x), so neighbouring cells meet.

The rainbow stairs sit only at the opening's top corners (row OPEN_H - 1 = 6), so they carry COL only; their fill is a
half-cell (x 0..8 "lo" or 8..16 "hi") of the top or bottom half of row 6's tile.

Usage: python -I docs/art_spec_v7/labyrinth/gen_rainbow_veil_models.py <assets/mcslime dir>
"""
import json
import os
import sys

TILES = 8
STAIR_ROW = 6


def uv(col, row, x0, x1, y0, y1):
    """(north, south) uv of the element x0..x1, y0..y1 in tile (col, row)."""
    u = lambda x: 2 * col + (16 - x) / 8
    v = lambda y: 2 * (TILES - 1 - row) + (16 - y) / 8
    n = lambda q: int(q) if q == int(q) else q
    north = [n(u(x1)), n(v(y1)), n(u(x0)), n(v(y0))]
    south = [n(u(x0)), n(v(y1)), n(u(x1)), n(v(y0))]
    return north, south


def element(col, row, x0, x1, y0, y1):
    north, south = uv(col, row, x0, x1, y0, y1)
    return {
        "render_type": "minecraft:translucent",
        "ambientocclusion": False,
        "textures": {"particle": "mcslime:block/rainbow_arch_veil", "veil": "mcslime:block/rainbow_arch_veil"},
        "elements": [{
            "from": [x0, y0, 6], "to": [x1, y1, 10], "shade": False, "light_emission": 15,
            "faces": {"north": {"uv": north, "texture": "#veil"}, "south": {"uv": south, "texture": "#veil"}},
        }],
    }


def write(path, obj):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def main(assets):
    models = os.path.join(assets, "models", "block")
    states = os.path.join(assets, "blockstates")
    # drop the old per-row models (rainbow_arch_veil_0..6, rainbow_stair_fill_*_0..6)
    for name in os.listdir(models):
        if (name.startswith("rainbow_arch_veil_") and name != "rainbow_arch_veil_off.json") or name.startswith("rainbow_stair_fill_"):
            os.remove(os.path.join(models, name))

    for col in range(TILES):
        for row in range(TILES):
            write(os.path.join(models, f"rainbow_arch_veil_{col}_{row}.json"), element(col, row, 0, 16, 0, 16))
    write(os.path.join(models, "rainbow_arch_veil_off.json"),
          {"textures": {"particle": "mcslime:block/rainbow_arch_veil"}, "elements": []})

    variants = {}
    for axis in ("x", "z"):
        for col in range(TILES):
            for lit in ("false", "true"):
                for row in range(TILES):
                    for side in ("false", "true"):
                        key = f"axis={axis},col={col},lit={lit},row={row},side={side}"
                        if lit == "false":
                            variants[key] = {"model": "mcslime:block/rainbow_arch_veil_off"}
                        else:
                            m = {"model": f"mcslime:block/rainbow_arch_veil_{col}_{row}"}
                            if axis == "z":
                                m["y"] = 90
                            variants[key] = m
    write(os.path.join(states, "rainbow_arch_veil.json"), {"variants": variants})

    # the rainbow stair: the stone stair as always, plus the fill while lit
    for side, (x0, x1) in (("lo", (0, 8)), ("hi", (8, 16))):
        for half, (y0, y1) in (("bottom", (8, 16)), ("top", (0, 8))):
            for col in range(TILES):
                write(os.path.join(models, f"rainbow_stair_fill_{side}_{half}_{col}.json"),
                      element(col, STAIR_ROW, x0, x1, y0, y1))
    path = os.path.join(states, "rainbow_labyrinth_stone_brick_stairs.json")
    with open(path, encoding="utf-8") as f:
        parts = json.load(f)["multipart"]
    parts = [p for p in parts if "rainbow_stair_fill" not in json.dumps(p)]   # keep the stone stair's own parts
    fill = {"east": ("lo", None), "west": ("hi", None), "south": ("lo", 90), "north": ("hi", 90)}
    for facing, (side, y) in fill.items():
        for half in ("bottom", "top"):
            for col in range(TILES):
                apply = {"model": f"mcslime:block/rainbow_stair_fill_{side}_{half}_{col}"}
                if y:
                    apply["y"] = y
                parts.append({"when": {"facing": facing, "half": half, "shape": "straight", "lit": "true", "col": str(col)},
                              "apply": apply})
    write(path, {"multipart": parts})


if __name__ == "__main__":
    main(sys.argv[1])
