"""Geyser vents (geyser, gordo_geyser): 3D models whose sides and rim of stones use the ground they sit in.

Writes models/block/geyser_base.json and gordo_geyser_base.json (templates: a vent with a rim of stones and a
"virtual 3x3" apron of flat ground stones over the neighbours' tops), one model per ground (+ a dormant one for the plain geyser),
the two blockstates, and paints the only new textures: geyser_throat (wet dark vent wall) and geyser_vent /
geyser_vent_dormant (water surface at the bottom of the throat). Everything else reuses the ground's own block
texture at 16 texel/block, so the vent is the same rock as its neighbours.
Run: python -I docs/art_spec_v7/terrain/paint_geyser.py   (backs up overwritten files to .texture_backups/)
"""
import json, os, shutil, sys, datetime, random
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "mcslime")
BACKUP = os.path.join(ROOT, ".texture_backups", datetime.date.today().isoformat() + "_geyser")

GROUNDS = {  # ground: (side texture, rim texture)
    "stone": ("minecraft:block/stone", "minecraft:block/stone"),
    "soft_rock": ("mcslime:block/sr2_soft_rock", "mcslime:block/sr2_soft_rock"),
    "soft_rock_dark": ("mcslime:block/sr2_soft_rock_dark", "mcslime:block/sr2_soft_rock_dark"),
    "soft_rock_light": ("mcslime:block/sr2_soft_rock_light", "mcslime:block/sr2_soft_rock_light"),
    "soil": ("mcslime:block/sr2_soil", "mcslime:block/sr2_soil"),
    "dirt": ("minecraft:block/dirt", "minecraft:block/dirt"),
    "calcite": ("minecraft:block/calcite", "minecraft:block/calcite"),
    "dripstone": ("minecraft:block/dripstone_block", "minecraft:block/dripstone_block"),
    "sandstone": ("minecraft:block/sandstone", "minecraft:block/sandstone_top"),
    "ember_rock": ("mcslime:block/ember_boulder_rock", "mcslime:block/ember_boulder_rock"),
}

HOLE0, HOLE1 = 5, 11
# rim stones on the ring inside the block: (x0, z0, x1, z1, height above the ring top)
STONES = [(3, 2, 8, 5, 3), (8, 2, 12, 5, 2), (11, 4, 14, 9, 3), (11, 9, 14, 13, 2),
          (7, 11, 11, 14, 3), (3, 11, 7, 14, 2), (2, 6, 5, 11, 3), (2, 4, 5, 6, 1)]
# virtual 3x3: flat stones of the ground scattered over the neighbours' tops (x0, z0, x1, z1, height above ground)
APRON = [(-5, -3, 3, 2, 2), (2, -6, 9, 0, 2), (9, -4, 15, 0, 1), (16, -2, 21, 4, 2), (16, 4, 22, 10, 1),
         (16, 10, 20, 17, 2), (12, 16, 18, 21, 1), (5, 16, 12, 22, 2), (-2, 16, 5, 20, 1), (-6, 10, 0, 16, 2),
         (-4, 3, 0, 10, 1), (-12, -9, -8, -6, 1), (23, -8, 27, -4, 1), (24, 18, 28, 22, 1), (-11, 20, -7, 24, 1),
         (7, -12, 10, -9, 1), (26, 6, 29, 9, 1), (-13, 6, -10, 9, 1), (6, 25, 9, 28, 1), (-9, -1, -6, 2, 1),
         (21, 13, 24, 16, 1), (17, -9, 20, -6, 1)]
# per kind: ground level G (neighbour top), vent floor, ring top
KINDS = {"gordo": (16, 8, 16), "geyser": (0, 1, 5)}


def face_uv(d, a, b):
    """Vanilla default UV for face d of box a..b, which lies inside one 16-cell (coords taken mod 16)."""
    o = [16 * (min(a[i], b[i] - 1e-6) // 16) for i in range(3)]
    x0, y0, z0 = (a[i] - o[i] for i in range(3))
    x1, y1, z1 = (b[i] - o[i] for i in range(3))
    return {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
            "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
            "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}[d]


def split16(a, b):
    """Split box a..b at every multiple of 16 so each piece samples one texture tile."""
    parts = [(list(a), list(b))]
    for ax in range(3):
        out = []
        for lo, hi in parts:
            cuts = [lo[ax]] + [c for c in range(-16, 48, 16) if lo[ax] < c < hi[ax]] + [hi[ax]]
            for c0, c1 in zip(cuts, cuts[1:]):
                l, h = list(lo), list(hi)
                l[ax], h[ax] = c0, c1
                out.append((l, h))
        parts = out
    return parts


def add(el, a, b, faces):
    """faces: {dir: (texture, cullface or None)}; boxes are split per tile and get explicit UVs."""
    for l, h in split16(a, b):
        f = {}
        for d, (tex, cull) in faces.items():
            e = {"uv": face_uv(d, l, h), "texture": tex}
            if cull:
                e["cullface"] = cull
            f[d] = e
        el.append({"from": l, "to": h, "faces": f})


def build_template(kind):
    G, FLOOR, RING = KINDS[kind]
    el = []
    four = ("north", "south", "east", "west")
    sides = {d: ("#side", d) for d in four}
    add(el, (0, 0, 0), (16, FLOOR, 16), dict(sides, down=("#side", "down"), up=("#vent", None)))
    ring = [((0, FLOOR, 0), (16, RING, HOLE0), "south"), ((0, FLOOR, HOLE1), (16, RING, 16), "north"),
            ((0, FLOOR, HOLE0), (HOLE0, RING, HOLE1), "east"), ((HOLE1, FLOOR, HOLE0), (16, RING, HOLE1), "west")]
    for a, b, inner in ring:
        f = {"up": ("#rim", "up" if RING == 16 else None), inner: ("#throat", None)}
        for d in four:
            if d == inner:
                continue
            if (d == "north" and a[2] == 0) or (d == "south" and b[2] == 16) or (d == "west" and a[0] == 0) or (d == "east" and b[0] == 16):
                # below the ground line it is the block's side; above it (geyser on a floor) the mound's rock
                f[d] = ("#side", d) if RING == 16 else ("#rim", None)
        add(el, a, b, f)
    for x0, z0, x1, z1, h in STONES:
        add(el, (x0, RING, z0), (x1, RING + h, z1), {d: ("#rim", None) for d in four + ("up",)})
    for x0, z0, x1, z1, h in APRON:
        n0 = len(el)
        add(el, (x0, G, z0), (x1, G + h, z1), {d: ("#rim", None) for d in four + ("up",)})
        if G == 16:
            # 2026-12-10: the Gordo vent sits in the ground, so a chip's outward side lies past the block edge and vanilla
            # flat lighting reads its light from the solid ground block next to it (light 0): a 1-2 px black seam under every
            # chip. A light floor of 14 keeps those sides near their daylight shade (10 still read brown in game).
            for e in el[n0:]:
                e["light_emission"] = 14
    return {"parent": "minecraft:block/block", "ambientocclusion": False,  # AO would sample inside the neighbours and blacken the apron
            "textures": {"particle": "#side"}, "elements": el}


def paint_throat():
    # wet dark rock, lighter at the lip (v 3) fading to near-black teal at the water (v 8); 2-3 px streak clusters
    ramp = [(0x74, 0x6c, 0x70), (0x5c, 0x58, 0x66), (0x48, 0x48, 0x5c), (0x36, 0x3a, 0x50), (0x28, 0x2e, 0x44), (0x1c, 0x24, 0x38)]
    rnd = random.Random(7)
    im = Image.new("RGB", (16, 16))
    for x in range(16):
        shift = rnd.choice([0, 0, 1, -1]) if x % 2 == 0 else shift
        for y in range(16):
            k = min(5, max(0, (y - 3) + shift)) if 3 <= y <= 8 else (0 if y < 3 else 5)
            im.putpixel((x, y), ramp[k])
    # micro tone: 2 px clusters nudged one shade (wrapping), so no flat bands
    for (x, y) in ((2, 0), (7, 1), (12, 2), (4, 4), (10, 5), (0, 6), (13, 7), (6, 9), (11, 12), (3, 14)):
        for dx in (0, 1):
            r, g, b = im.getpixel(((x + dx) % 16, y))
            im.putpixel(((x + dx) % 16, y), (min(255, r + 9), min(255, g + 8), min(255, b + 9)))
    # glistening wet streaks (vertical 2 px) just under the lip
    for x in (1, 6, 9, 14):
        im.putpixel((x, 4), (0x7c, 0x8c, 0x98)); im.putpixel((x, 5), (0x5c, 0x6e, 0x7c))
    return im


def paint_vent(erupting):
    # water in a 6x6 opening (x, z 5..10): bright foam boil in the middle when erupting, still dark water when not
    if erupting:
        ramp = [(0x1f, 0x5c, 0x6a), (0x2c, 0x86, 0x92), (0x48, 0xb8, 0xc0), (0x8c, 0xe4, 0xe0), (0xd8, 0xf4, 0xf0)]
    else:
        ramp = [(0x15, 0x2c, 0x36), (0x1c, 0x3c, 0x48), (0x24, 0x4c, 0x58), (0x2e, 0x5c, 0x66), (0x3c, 0x6e, 0x76)]
    deep = (0x18, 0x34, 0x52) if erupting else (0x12, 0x22, 0x34)
    ramp = [deep] + ramp
    im = Image.new("RGB", (16, 16), deep)
    c = 7.5
    for x in range(16):
        for z in range(16):
            d = max(abs(x - c), abs(z - c)) + 0.35 * min(abs(x - c), abs(z - c))
            k = 5 if d < 1.1 else 4 if d < 1.9 else 3 if d < 2.6 else 2 if d < 3.4 else 1 if d < 4.2 else 0
            im.putpixel((x, z), ramp[k])
    # a few bubble clusters
    for (x, z) in ((5, 6), (10, 9), (6, 10)):
        im.putpixel((x, z), ramp[4 if erupting else 3])
    return im


def write(path, data):
    full = os.path.join(ASSETS, path)
    if os.path.exists(full):
        dst = os.path.join(BACKUP, path)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        if not os.path.exists(dst):
            shutil.copy2(full, dst)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    if isinstance(data, Image.Image):
        data.save(full)
    else:
        with open(full, "w", newline="\n") as f:
            json.dump(data, f, indent=2)
            f.write("\n")


def main():
    write("models/block/geyser_base.json", build_template("geyser"))
    write("models/block/gordo_geyser_base.json", build_template("gordo"))
    write("textures/block/geyser_throat.png", paint_throat())
    write("textures/block/geyser_vent.png", paint_vent(True))
    write("textures/block/geyser_vent_dormant.png", paint_vent(False))
    for g, (side, rim) in GROUNDS.items():
        for dormant in (False, True):
            tex = {"side": side, "rim": rim, "throat": "mcslime:block/geyser_throat",
                   "vent": "mcslime:block/geyser_vent" + ("_dormant" if dormant else "")}
            write("models/block/geyser_%s%s.json" % (g, "_dormant" if dormant else ""),
                  {"parent": "mcslime:block/geyser_base", "textures": tex})
        tex = {"side": side, "rim": rim, "throat": "mcslime:block/geyser_throat", "vent": "mcslime:block/geyser_vent"}
        write("models/block/gordo_geyser_%s.json" % g, {"parent": "mcslime:block/gordo_geyser_base", "textures": tex})
    write("blockstates/geyser.json", {"variants": {
        "erupting=%s,ground=%s" % (e, g): {"model": "mcslime:block/geyser_%s%s" % (g, "" if e == "true" else "_dormant")}
        for e in ("false", "true") for g in GROUNDS}})
    write("blockstates/gordo_geyser.json", {"variants": {
        "ground=%s" % g: {"model": "mcslime:block/gordo_geyser_%s" % g} for g in GROUNDS}})
    # item / legacy model names point at the default grounds
    write("models/block/geyser.json", {"parent": "mcslime:block/geyser_stone"})
    write("models/block/gordo_geyser.json", {"parent": "mcslime:block/gordo_geyser_soft_rock"})
    print("backups in", BACKUP)


if __name__ == "__main__":
    main()
