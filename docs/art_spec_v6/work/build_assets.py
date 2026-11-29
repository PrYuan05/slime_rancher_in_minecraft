"""Build the mcslime v4 worked examples: pink_plort.png, pink_slime.geo.json,
pink_slime.png, pink_slime_halo.png.  Run: python3 -I build_assets.py <examples_dir>

Every pixel is placed explicitly from a palette; there is no noise or filter.
"""
import colorsys
import json
import re
import sys
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "examples"


def hexrgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


# ---------------------------------------------------------------------------
# 1. Pink plort (16x16) -- spec 1 + 3.2
# ---------------------------------------------------------------------------
PLORT_PAL = {
    "W": "#FFEAF2",  # main highlight, near-white (not #FFFFFF)
    "A": "#FFCEE2",  # left-upper facet (brightest facet)
    "B": "#FFB2D4",  # top facet (light) + reflected light
    "K": "#FF96C8",  # 1 px mid-tone seam / rim light / transmitted light
    "C": "#F97DBC",  # right facet = SR2 candy pink main colour (S 50 %, V 98 %)
    "c": "#EE6CB2",  # 1 px seam between main and the darker facets
    "D": "#DE56A4",  # left-lower facet (mid-dark)
    "E": "#C63E8C",  # bottom facet (dark)
    "o": "#BA3880",  # outline, top-left run (one step lighter)
    "O": "#9E286C",  # outline, bottom-right run (darkest pink, never black)
}
PLORT_GRID = [
    "................",
    "................",
    ".....oooooo.....",
    "....oBBBBBBo....",
    "...oABBBBBBKO...",
    "..oAWWWABBBKCO..",
    "..oAWWWAKKCCKO..",
    "..oAAAAAKCCCKO..",
    "..oKKKKKcCCBKO..",
    "...ODDDDcCCBO...",
    "...ODDDDEcccO...",
    "....ODDEEEEO....",
    ".....OEKKEO.....",
    "......OOOO......",
    "................",
    "................",
]


def build_plort():
    assert len(PLORT_GRID) == 16 and all(len(r) == 16 for r in PLORT_GRID)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(PLORT_GRID):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), hexrgb(PLORT_PAL[ch]) + (255,))
    img.save(OUT / "pink_plort.png")
    return img


# ---------------------------------------------------------------------------
# 2. Pink slime -- spec 2
# ---------------------------------------------------------------------------
# Colour ramp (H ~330, darks drift <= 6 deg cooler, lights drift warmer)
SL = {   # SR2 hot pink (spec 2.6: main #FF2F78, light #FF7AA8, dark #D8105A)
    "hl": "#FFE0EC",   # main highlight, near white
    "l2": "#FFA6C6",   # lightest step
    "l1": "#FF7AA8",   # light step (rim / reflected light / glow)
    "m":  "#FF2F78",   # main colour
    "d1": "#EC1F6A",   # one step darker
    "d2": "#D8105A",   # two steps darker  (core body)
    "d3": "#B00A48",   # three steps darker (core underside)
}
GLOW = "l1"
A45, A60, A75, A90, A100 = 115, 153, 191, 230, 255  # the only alpha levels used


def rgba(name, a):
    return hexrgb(SL[name]) + (a,)


# ---- texture layout (64x64) ------------------------------------------------
# Each direction of the rounded cube is painted as ONE picture seen from
# outside ("composite").  Shell composite = 12x12:
#   * the 10x10 centre comes from the box whose full face points that way,
#   * the 1 px ring (minus corners) comes from the two other boxes' faces,
#     which are only exposed as 1 px chamfer strips.
# Because a partial face's interior lies INSIDE another box, its UV region
# must be transparent there (spec 2.2) -> the ring and the 10x10 centre live
# in two different places:   FRAME (12x12, transparent centre) + FULL (10x10).
DIRS = ["north", "south", "east", "west", "up", "down"]
SHELL_FRAME = {"north": (0, 0), "south": (12, 0), "east": (24, 0),
               "west": (36, 0), "up": (48, 0), "down": (0, 24)}
SHELL_FULL = {"north": (1, 13), "south": (13, 13), "east": (25, 13),
              "west": (37, 13), "up": (49, 13), "down": (13, 25)}
# (no face region: the face is a parametric vector overlay drawn in code, spec 2.6 / face.py)
CORE_FRAME = {d: (i * 8, 40) for i, d in enumerate(DIRS)}
CORE_FULL = {d: (i * 8 + 1, 49) for i, d in enumerate(DIRS)}

# which box supplies the full face / the column strips / the row strips
ROLE = {
    "north": ("C", "A", "B"), "south": ("C", "A", "B"),
    "east": ("A", "C", "B"), "west": ("A", "C", "B"),
    "up": ("B", "A", "C"), "down": ("B", "A", "C"),
}


def paint_shell_composite(d):
    """Return dict (row, col) -> RGBA for a 12x12 shell composite, as seen from outside."""
    px = {}
    n = 12
    front_like = d in ("north",)
    side_like = d in ("east", "west", "south")
    for r in range(n):
        for c in range(n):
            if (r in (0, n - 1)) and (c in (0, n - 1)):
                continue  # chamfered corner: no geometry
            ring0 = r in (0, n - 1) or c in (0, n - 1)
            ring1 = (not ring0) and (r in (1, n - 2) or c in (1, n - 2))
            if d == "up":
                col, a = ("l1", A60)
                if ring1:
                    col, a = ("l1", A60)
                if ring0:
                    col, a = ("l2", A75)
                px[(r, c)] = rgba(col, a)
                continue
            if d == "down":
                col = "d3" if ring0 else "d2"
                px[(r, c)] = rgba(col, A90)
                continue
            # vertical faces --------------------------------------------
            # jelly = denser, lighter rim + clearer centre (NOT clear glass with
            # thin bright lines).  Sides use the same zones one ramp step darker.
            lit = front_like
            body = "m" if lit else "d1"
            col, a = body, A45                          # zone 3: clear centre, core shows through
            if c in (2, n - 3) or r == n - 3:
                col, a = body, A60                      # veil over the core's edges (softens the inner box)
            if ring1:
                col, a = body, A75                      # denser jelly towards the silhouette
            if r in (1, 2) and not ring0:
                col, a = ("l1" if lit else "m"), A75    # domed, light-catching upper part
            if c in (0, n - 1):
                col, a = ("l1" if lit else "m"), A75    # rim light, inner edges
            if r == 0:
                col, a = ("l2" if lit else "l1"), A90   # zone 1: top edge, brightest
            if r >= n - 2:
                col, a = ("d1" if lit else "d2"), A75   # zone 4: bottom 2 px, heavier
            px[(r, c)] = rgba(col, a)
    # zone 2: main highlight (near white, 90 %) ------------------------------
    if d == "north":
        for rc in [(1, 2), (1, 3), (1, 4), (2, 1), (2, 2), (2, 3)]:
            px[rc] = rgba("hl", A90)
        for rc in [(3, 1), (2, 4)]:
            px[rc] = rgba("l2", A75)            # 1 px soft fall-off of the highlight
        for rc in [(9, 9), (9, 10), (8, 10)]:   # zone 5: reflected light, bottom-right
            px[rc] = rgba("l1", A75)
    elif d in ("east", "west", "south"):
        # light comes from the viewer's upper-left on the front = from east/north.
        # seen from outside: east face -> north edge is on the right,
        # west face -> north edge is on the left, south -> east edge is on the right.
        hi_right = d in ("east", "south")
        cols = (8, 9) if hi_right else (2, 3)
        for c in cols:
            px[(1, c)] = rgba("hl", A90)        # highlight shrinks to 2x1
        rc = (9, 2) if hi_right else (9, 9)     # reflected light on the far-from-light corner
        px[rc] = rgba("m", A75)
    elif d == "up":
        for r in (4, 5):
            for c in (4, 5, 6):
                px[(r, c)] = rgba("hl", A90)    # 3x2 highlight "ellipse"
        for rc in [(3, 5), (6, 5), (4, 3), (5, 3), (4, 7), (5, 7)]:
            px[rc] = rgba("l2", A75)            # soft rim of the ellipse
    return px


def paint_core_composite(d):
    px = {}
    n = 8
    for r in range(n):
        for c in range(n):
            if (r in (0, n - 1)) and (c in (0, n - 1)):
                continue
            ring0 = r in (0, n - 1) or c in (0, n - 1)
            if d == "up":
                col = "d1"
            elif d == "down":
                col = "d3"
            else:
                col = "d2"
                if r == 0:
                    col = "d1"
                if r == n - 1 or (r == n - 2 and ring0):
                    col = "d3"
            px[(r, c)] = rgba(col, A100)
    bubbles = {"north": [(2, 2), (4, 5), (5, 2)], "south": [(3, 4), (5, 2)],
               "east": [(2, 4), (5, 3)], "west": [(2, 3), (5, 4)],
               "up": [(3, 3), (4, 5)], "down": []}[d]
    for rc in bubbles:
        px[rc] = rgba("m", A100)                # bubble dots, 1 px, one step lighter
    return px


def put(img, origin, px):
    ou, ov = origin
    for (r, c), col in px.items():
        img.putpixel((ou + c, ov + r), col)


def build_slime_textures():
    tex = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    halo = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
    glow = hexrgb(SL[GLOW])
    for d in DIRS:
        comp = paint_shell_composite(d)
        fu, fv = SHELL_FRAME[d]
        cu, cv = SHELL_FULL[d]
        for (r, c), col in comp.items():
            ring0 = r in (0, 11) or c in (0, 11)
            if ring0:
                tex.putpixel((fu + c, fv + r), col)
            else:
                tex.putpixel((cu + c - 1, cv + r - 1), col)
            # halo: outer 2 px of every shell face, 60 % -> 25 %
            ring1 = (not ring0) and (r in (1, 10) or c in (1, 10))
            k = 0.60 if ring0 else (0.25 if ring1 else 0.0)
            if ring0 and min(r, c, 11 - r, 11 - c) == 0 and max(min(r, 11 - r), min(c, 11 - c)) == 1:
                k = 0.40  # next to a chamfered corner: dimmer, so the glow reads round, not as a box frame
            if k:
                g = tuple(int(round(v * k)) for v in glow) + (255,)
                if ring0:
                    halo.putpixel((fu + c, fv + r), g)
                else:
                    halo.putpixel((cu + c - 1, cv + r - 1), g)
        comp = paint_core_composite(d)
        fu, fv = CORE_FRAME[d]
        cu, cv = CORE_FULL[d]
        for (r, c), col in comp.items():
            if r in (0, 7) or c in (0, 7):
                tex.putpixel((fu + c, fv + r), col)
            else:
                tex.putpixel((cu + c - 1, cv + r - 1), col)
    tex.save(OUT / "pink_slime.png")
    halo.save(OUT / "pink_slime_halo.png")


# ---- geometry ----------------------------------------------------------------
def rounded_boxes(half, y0, size):
    """Three crossing boxes of spec 2.2 (Blockbench/model space, x0..x1 etc.)."""
    h, s = half, size
    return {
        "A": ((-h, y0 + 1, -h + 1), (h, y0 + s - 1, h - 1)),
        "B": ((-h + 1, y0, -h + 1), (h - 1, y0 + s, h - 1)),
        "C": ((-h + 1, y0 + 1, -h), (h - 1, y0 + s - 1, h)),
    }


def face_uvs(n, frame, full):
    """Per-box per-face UVs.  n = composite size (12 shell / 8 core)."""
    uv = {"A": {}, "B": {}, "C": {}}
    for d in DIRS:
        full_box, col_box, row_box = ROLE[d]
        fu, fv = frame[d]
        cu, cv = full[d]
        uv[full_box][d] = (cu, cv, n - 2, n - 2)
        uv[col_box][d] = (fu, fv + 1, n, n - 2)
        uv[row_box][d] = (fu + 1, fv, n - 2, n)
    return uv


def bedrock_face(d, u, v, w, h):
    # Blockbench writes up/down faces of bedrock models rotated 180 deg
    # (uv at the far corner, negative uv_size).  Keep that convention so the
    # file round-trips through Blockbench / GeckoLib unchanged.
    if d in ("up", "down"):
        return {"uv": [u + w, v + h], "uv_size": [-w, -h]}
    return {"uv": [u, v], "uv_size": [w, h]}


def cube_json(lo, hi, faces, inflate=0.0):
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    cube = {
        # bedrock x axis is mirrored vs. Blockbench: origin.x = -(x1)
        "origin": [-x1, y0, z0],
        "size": [x1 - x0, y1 - y0, z1 - z0],
        "uv": {d: bedrock_face(d, *faces[d]) for d in DIRS if d in faces},
    }
    if inflate:
        cube["inflate"] = inflate
    return cube


def build_geo():
    shell = rounded_boxes(6, 0, 12)
    core = rounded_boxes(4, 1, 8)
    suv = face_uvs(12, SHELL_FRAME, SHELL_FULL)
    cuv = face_uvs(8, CORE_FRAME, CORE_FULL)
    order = ["A", "B", "C"]
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.pink_slime",
                "texture_width": 64, "texture_height": 64,
                "visible_bounds_width": 2, "visible_bounds_height": 2,
                "visible_bounds_offset": [0, 0.5, 0],
            },
            "bones": [
                {"name": "root", "pivot": [0, 0, 0]},
                {"name": "core", "parent": "root", "pivot": [0, 5, 0],
                 "cubes": [cube_json(*core[b], cuv[b]) for b in order]},
                {"name": "shell", "parent": "root", "pivot": [0, 0, 0],
                 "cubes": [cube_json(*shell[b], suv[b]) for b in order]},
                # halo = the shell boxes inflated by 0.5 -> 13x13x13, SAME UVs:
                # pink_slime_halo.png paints the glow at the shell's UV regions.
                {"name": "halo", "parent": "root", "pivot": [0, 0, 0],
                 "cubes": [cube_json(*shell[b], suv[b], inflate=0.5) for b in order]},
            ],
        }],
    }
    text = json.dumps(geo, indent=2)
    # keep short number arrays on one line ([x, y, z], [u, v]) for readability
    text = re.sub(r"\[\s+([-0-9.,\s]+?)\s+\]", lambda m: "[" + ", ".join(x.strip() for x in m.group(1).split(",")) + "]", text)
    (OUT / "pink_slime.geo.json").write_text(text + "\n", encoding="utf-8")


def report_palette():
    for name, pal in (("plort", PLORT_PAL), ("slime", SL)):
        print(f"[{name}]")
        for k, v in pal.items():
            r, g, b = (x / 255 for x in hexrgb(v))
            h, s, val = colorsys.rgb_to_hsv(r, g, b)
            print(f"  {k:4s} {v}  H{h*360:5.1f} S{s*100:4.0f}% V{val*100:4.0f}%")


if __name__ == "__main__":
    if len(sys.argv) > 1:
        OUT = Path(sys.argv[1])
    OUT.mkdir(parents=True, exist_ok=True)
    build_plort()
    build_slime_textures()
    build_geo()
    report_palette()
    print("written to", OUT.resolve())
