"""Repaint resource-node part textures, give every SR fruit tree its own bark, and
rebuild the Giant Egg block models as a tapered egg.

Usage (from repo root):  python -I scripts/textures/gen_nature_and_node_textures.py

Textures follow the project's vanilla-style rules: 4-5 tone hue-shifted ramps (shadows cooler,
highlights warmer), clustered pixels instead of noise, seamless tiling.
"""
import colorsys, json, random
from pathlib import Path
from PIL import Image

ASSETS = Path("src/main/resources/assets/mcslime")
TEX = ASSETS / "textures" / "block"
MODELS = ASSETS / "models" / "block"


def ramp(hex_mid, n=5, spread=0.13, hue_shift=0.025, sat=1.0):
    """Hue-shifted ramp darkest->lightest around a mid colour."""
    r, g, b = (int(hex_mid[i:i + 2], 16) / 255 for i in (1, 3, 5))
    h, l, s = colorsys.rgb_to_hls(r, g, b)
    out = []
    for i in range(n):
        t = i - (n - 1) / 2
        hh = (h - t * hue_shift) % 1          # lighter -> warmer, darker -> cooler
        ll = max(0.04, min(0.94, l + t * spread))
        ss = max(0, min(1, s * sat * (1 - 0.08 * abs(t))))
        out.append(tuple(int(255 * v) for v in colorsys.hls_to_rgb(hh, ll, ss)) + (255,))
    return out


def save(img, name):
    img.save(TEX / f"{name}.png")
    print("wrote", name)


# ------------------------------------------------------------------ node parts
def rock(name, mid, seed):
    rnd = random.Random(seed)
    pal = ramp(mid, 5, 0.09)
    img = Image.new("RGBA", (16, 16), pal[2])
    # clustered 2x2..3x2 stone patches, seamless
    for _ in range(22):
        x, y, w, h = rnd.randrange(16), rnd.randrange(16), rnd.choice([2, 3]), rnd.choice([1, 2])
        c = pal[rnd.choice([1, 3, 3, 1, 2])]
        for dx in range(w):
            for dy in range(h):
                img.putpixel(((x + dx) % 16, (y + dy) % 16), c)
    # a few dark cracks with a light lip above
    for _ in range(3):
        x, y = rnd.randrange(16), rnd.randrange(16)
        for i in range(rnd.randint(3, 5)):
            img.putpixel(((x + i) % 16, (y + (i // 2)) % 16), pal[0])
            img.putpixel(((x + i) % 16, (y + (i // 2) - 1) % 16), pal[4])
    save(img, name)


def honeycomb():
    pal = ramp("#E0A030", 5, 0.11, 0.03)
    img = Image.new("RGBA", (16, 16), pal[1])
    # 4x4 hex-ish cells offset every other row (seamless on 16)
    for row in range(4):
        for col in range(4):
            ox = col * 4 + (2 if row % 2 else 0)
            oy = row * 4
            for dx, dy, c in [(1, 1, 3), (2, 1, 3), (1, 2, 2), (2, 2, 2), (1, 0, 4), (2, 0, 4)]:
                img.putpixel(((ox + dx) % 16, (oy + dy) % 16), pal[c])
            img.putpixel(((ox + 3) % 16, (oy + 1) % 16), pal[0])
            img.putpixel(((ox + 3) % 16, (oy + 2) % 16), pal[0])
            img.putpixel(((ox + 1) % 16, (oy + 3) % 16), pal[0])
            img.putpixel(((ox + 2) % 16, (oy + 3) % 16), pal[0])
    save(img, "sr2_part_hive")


def bark(name, mid, seed, fissure=1.0, knots=1):
    """Vertical bark: fissure columns of varying length, warm ridge highlights, seamless."""
    rnd = random.Random(seed)
    pal = ramp(mid, 5, 0.10)
    img = Image.new("RGBA", (16, 16), pal[2])
    for x in range(16):
        tone = pal[rnd.choice([1, 2, 2, 3])]
        for y in range(16):
            img.putpixel((x, y), tone)
    for _ in range(int(9 * fissure)):
        x, y, ln = rnd.randrange(16), rnd.randrange(16), rnd.randint(3, 7)
        for i in range(ln):
            img.putpixel((x, (y + i) % 16), pal[0])
            if rnd.random() < 0.7:
                img.putpixel(((x + 1) % 16, (y + i) % 16), pal[4] if i % 3 == 0 else pal[3])
    for _ in range(knots):
        x, y = rnd.randrange(1, 14), rnd.randrange(1, 14)
        for dx, dy, c in [(0, 0, 0), (1, 0, 1), (0, 1, 1), (1, 1, 0), (-1, 0, 3), (2, 1, 3)]:
            img.putpixel(((x + dx) % 16, (y + dy) % 16), pal[c])
    return img, pal


def log_top(pal, core):
    img = Image.new("RGBA", (16, 16), pal[1])
    cr = ramp(core, 4, 0.08)
    for x in range(16):
        for y in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            if d > 7:
                img.putpixel((x, y), pal[1] if (x + y) % 3 else pal[0])
            else:
                ring = int(d) % 2
                img.putpixel((x, y), cr[2 + ring] if d > 1 else cr[3])
            if 6.2 < d <= 7:
                img.putpixel((x, y), pal[0])
    return img


# name: (bark mid, ring core, fissure density, knots) -- coloured after each tree's SR fruit/foliage
TREES = {
    "cuberry":      ("#4A5878", "#C9B9D8", 1.1, 1),  # cool blue-slate trunk under blue berries
    "mint_mango":   ("#7D8A5A", "#D8E2B0", 0.8, 1),  # pale sage-green bark
    "pogofruit":    ("#6A4A6E", "#D6B7D6", 1.0, 2),  # dusky violet-brown
    "phase_lemon":  ("#C9C0A8", "#F3EBC7", 0.6, 0),  # pale cream bark (ghostly lemon tree)
    "polaricherry": ("#9AA6B8", "#E6EEF6", 0.7, 1),  # icy birch-like grey-blue
    "pomegranite":  ("#7A3E36", "#E2B79A", 1.0, 1),  # deep red-brown
    "prickle_pear": ("#8E8A52", "#E3D9A0", 1.5, 0),  # ridged olive desert trunk
    "kookadoba":    ("#3E2E26", "#B08A64", 1.2, 2),  # very dark jungle trunk
}


# ------------------------------------------------------------------ giant egg
# Two octagonal sections (square box + the same box turned 45 deg) instead of a stack of layers:
# (y0, y1, half-width). Body is broad, crown is narrower; a small turned cap rounds the tip.
# (y0, y1, outer radius); each section = 4 squares at 0/22.5/45/-22.5 deg -> near-round outline
EGG_SECTIONS = [(0, 10, 5.6), (10, 14.5, 3.8)]


def _el(a, y0, b, y1, rot=None):
    side = [a, 16 - y1, b, 16 - y0]
    el = {
        "from": [a, y0, a], "to": [b, y1, b],
        "faces": {
            **{f: {"uv": side, "texture": "#all"} for f in ("north", "south", "east", "west")},
            "up": {"uv": [a, a, b, b], "texture": "#all"},
            "down": {"uv": [a, a, b, b], "texture": "#all"},
        },
    }
    if rot:
        el["rotation"] = rot
    return el


def egg_model(tex):
    els = []
    for y0, y1, r in EGG_SECTIONS:
        hw = r / 2 ** 0.5
        a, b = 8 - hw, 8 + hw
        els.append(_el(a, y0, b, y1))
        for ang in (22.5, 45, -22.5):
            els.append(_el(a, y0, b, y1, {"angle": ang, "axis": "y", "origin": [8, 8, 8]}))
    els.append(_el(7.0, 14.5, 9.0, 15.6))
    els.append(_el(7.0, 14.5, 9.0, 15.6, {"angle": 45, "axis": "y", "origin": [8, 8, 8]}))
    return {"parent": "minecraft:block/block",
            "textures": {"all": tex, "particle": tex},
            "elements": els}


def paint_procedural():
    """Superseded by recolor_from_vanilla.py (vanilla skeletons); kept for reference only."""
    rock("sr2_part_rock", "#8C8C94", 11)
    rock("sr2_part_dark", "#3A3D4A", 23)
    honeycomb()
    wood, _ = bark("sr2_part_wood", "#7A5434", 37)
    save(wood, "sr2_part_wood")
    for i, (tree, (mid, core, fis, kn)) in enumerate(TREES.items()):
        side, pal = bark(f"{tree}_log", mid, 100 + i, fis, kn)
        save(side, f"{tree}_log")
        save(log_top(pal, core), f"{tree}_log_top")


def main():
    # Textures now come from scripts/textures/recolor_from_vanilla.py; this script only builds egg models.
    for f in sorted(MODELS.glob("giant_egg_*.json")):
        old = json.loads(f.read_text(encoding="utf-8"))
        tex = old["textures"]["all"]
        f.write_text(json.dumps(egg_model(tex), indent=1), encoding="utf-8")
        print("egg", f.stem)


if __name__ == "__main__":
    main()
