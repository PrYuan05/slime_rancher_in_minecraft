"""STAND-IN for the Labyrinth's great bell (SR2 labySwitchBell at 70 %) until its real model is made.

Writes what LabyrinthBigBellRenderer draws, in pixels from the low north-west corner of the bell's main block, its axis at 8, 8,
its front to the north, from y 9.4 (the clapper) to 108 (the top of the seat, 6.75 blocks up). They are past the -16 to 32 of the
game's own models, so they lie outside models/, which it reads whole:
  part_models/labyrinth_big_bell_seat     stands still
  part_models/labyrinth_big_bell_upper    these three swing round (8, 100, 8), each a little later than the one over it
  part_models/labyrinth_big_bell_middle
  part_models/labyrinth_big_bell_lower
  part_models/labyrinth_big_bell_sign     swings with the middle one; white, the renderer gives it the region's colour
all but the sign with textures/block/labyrinth_big_bell.png (64 x 64, 16 texels a block), and the item's model.
Run from the repository's root: python docs/art_spec_v7/labyrinth/build_big_bell.py
"""
import json, math, random
from pathlib import Path
from PIL import Image

A = Path("src/main/resources/assets/mcslime")
SIZE = 64
# what each part is made of: from and to which height, radius
PARTS = {
    "seat": [(100, 108, 12)],
    "upper": [(82, 96, 17), (94, 101, 5)],
    "middle": [(48, 80, 22), (50, 54, 23.4), (74, 78, 23.2), (78, 88, 14)],
    "lower": [(28, 46, 24), (26, 31, 25), (44, 56, 18), (14, 30, 2), (9.4, 15, 7)],
}


def face(du, dv):
    return {"uv": [0, 0, round(du * 16 / SIZE, 4), round(dv * 16 / SIZE, 4)], "texture": "#all"}


def octagon(y0, y1, r, nth):
    """Four bars across one another; each a little shorter than the last, so that no two of their ends lie in one plane."""
    half, out = r * math.tan(math.pi / 8), []
    for i in range(4):
        d = 0.12 * i + 0.03 * nth
        lo, hi, flip = y0 + d, y1 - d, i >= 2
        a, b = (r, half) if flip else (half, r)
        el = {"from": [8 - a, lo, 8 - b], "to": [8 + a, hi, 8 + b]}
        if i % 2:
            el["rotation"] = {"origin": [8, 8, 8], "axis": "y", "angle": 45}
        long_ends = ("east", "west") if flip else ("north", "south")
        el["faces"] = {f: face(2 * half, hi - lo) for f in long_ends}   # the bars' long sides are inside
        el["faces"] |= {f: face(2 * a, 2 * b) for f in ("up", "down")}
        for k in ("from", "to"):
            el[k] = [round(v, 4) for v in el[k]]
        out.append(el)
    return out


def write(path, model):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes((json.dumps(model, indent=1) + "\n").replace("\n", "\r\n").encode())


def main():
    tex = {"all": "mcslime:block/labyrinth_big_bell", "particle": "mcslime:block/labyrinth_big_bell"}
    everything = []
    for name, rings in PARTS.items():
        els = [e for n, ring in enumerate(rings) for e in octagon(*ring, n)]
        everything += els
        write(A / f"part_models/labyrinth_big_bell_{name}.json", {"textures": tex, "elements": els})
    sign = {"from": [2, 58, 8 - 23.2], "to": [14, 70, 8 - 21.5], "faces": {f: face(12, 12 if f == "north" else 1.7) for f in ("north", "east", "west", "up", "down")}}
    write(A / "part_models/labyrinth_big_bell_sign.json", {"textures": tex, "elements": [sign]})
    k = 16 / 100                                                        # the item: all of it, small
    small = []
    for e in everything:
        q = json.loads(json.dumps(e))
        for c in ("from", "to"):
            q[c] = [round(8 + (q[c][0] - 8) * k, 4), round((q[c][1] - 9) * k, 4), round(8 + (q[c][2] - 8) * k, 4)]
        small.append(q)
    write(A / "models/item/labyrinth_big_bell.json", {"parent": "minecraft:block/block", "textures": tex, "elements": small})
    write(A / "models/block/labyrinth_big_bell.json", {"textures": {"particle": tex["all"]}})
    for b in ("labyrinth_big_bell", "labyrinth_big_bell_part"):
        write(A / f"blockstates/{b}.json", {"variants": {"": {"model": "mcslime:block/labyrinth_big_bell"}}})
    for c in ("gold", "blue", "red", "violet", "emerald"):
        write(A / f"items/labyrinth_big_bell_{c}.json", {"model": {"type": "minecraft:model", "model": "mcslime:item/labyrinth_big_bell"}})
    rnd, tile = random.Random(7), Image.new("RGBA", (16, 16))
    tones = [(0x4A, 0x36, 0x31), (0x63, 0x45, 0x3D), (0x75, 0x56, 0x49), (0x88, 0x65, 0x52)]
    for y in range(16):
        x = 0
        while x < 16:
            run, tone = rnd.randint(2, 5), rnd.choices(tones, (1, 4, 6, 2))[0]
            for i in range(x, min(16, x + run)):
                tile.putpixel((i, y), tone + (255,))
            x += run
    img = Image.new("RGBA", (SIZE, SIZE))
    for x in range(0, SIZE, 16):
        for y in range(0, SIZE, 16):
            img.paste(tile, (x, y))
    img.save(A / "textures/block/labyrinth_big_bell.png")


main()
