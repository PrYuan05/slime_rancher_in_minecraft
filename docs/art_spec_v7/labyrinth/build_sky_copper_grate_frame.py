"""Generate connected copper frame texture, block/item models, multipart blockstate,
run a Python CoplanarFacesTest simulation, and render a 5x5 framed round window preview.

Does NOT modify labyrinth_sky_copper_grate.png (keeps the approved ornamental lattice intact).
All JSON outputs are written with 100% CRLF line endings.

Usage:
    python -I docs/art_spec_v7/labyrinth/build_sky_copper_grate_frame.py [--preview-out <path>]
"""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
from PIL import Image, ImageDraw

REPO_ROOT = Path(__file__).resolve().parents[3]
ASSETS = REPO_ROOT / "src/main/resources/assets/mcslime"
TEX_DIR = ASSETS / "textures/block"
MODELS = ASSETS / "models"
FRAME_DIR = MODELS / "block/labyrinth_sky_copper_grate_frame"
BLOCKSTATE_PATH = ASSETS / "blockstates/labyrinth_sky_copper_grate.json"
ITEM_DEF_PATH = ASSETS / "items/labyrinth_sky_copper_grate.json"
ITEM_MODEL_PATH = MODELS / "item/labyrinth_sky_copper_grate.json"
BASE_MODEL_PATH = MODELS / "block/labyrinth_sky_copper_grate.json"
FRAME_TEX_PATH = TEX_DIR / "labyrinth_sky_copper_grate_frame.png"
GRATE_TEX_PATH = TEX_DIR / "labyrinth_sky_copper_grate.png"
SMOOTH_TEX_PATH = TEX_DIR / "labyrinth_sky_smooth.png"
BAND_TEX_PATH = TEX_DIR / "labyrinth_sky_copper_band.png"


def rgba(h: str, a: int = 255):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a)


# Same rose-copper + bronze ramp as paint_sky_copper_grate.py
PAL = {
    "H": rgba("#ebd5c7"),  # specular highlight
    "L": rgba("#d9b7ab"),  # lit bevel
    "B": rgba("#c39a92"),  # base copper
    "M": rgba("#b68885"),  # mid-low step
    "S": rgba("#a17074"),  # shaded bevel
    "D": rgba("#8c5f67"),  # deep copper shadow
    "K": rgba("#4e3436"),  # dark bronze groove anchor
}


def write_json_crlf(path: Path, data: dict):
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
    crlf = text.replace("\r\n", "\n").replace("\n", "\r\n")
    path.write_bytes(crlf.encode("utf-8"))


def build_frame_texture() -> Image.Image:
    """16x16 opaque copper frame texture with symmetrical 2 px beveled rim and subtle corner rivets."""
    img = Image.new("RGBA", (16, 16))
    px = img.load()

    # Subtle brushed base + 2 px outer frame bevel:
    # Outer ring (d=0): lit on top/left (L/H), shaded on bottom/right (S/D)
    # Inner ring (d=1): mid bevel + dark bronze inner seam (K) along inner edge of the 2 px border
    for y in range(16):
        for x in range(16):
            d = min(x, 15 - x, y, 15 - y)
            # Determine light bias from top-left (-1, -1)
            top_edge = (y <= x and y <= 15 - x)
            left_edge = (x < y and x <= 15 - y)
            bottom_edge = (y >= x and y > 15 - x)
            right_edge = (x > y and x > 15 - y)

            # Subtle horizontal/vertical brushed variation along edges
            pos = x if (top_edge or bottom_edge) else y
            grain = 1 if ((pos + (x * 3 + y * 5) % 3) % 4 == 0) else 0

            if d == 0:
                if top_edge or left_edge:
                    if (x == 0 and y == 0):
                        px[x, y] = PAL["H"]
                    elif grain == 1 and 2 <= pos <= 13:
                        px[x, y] = PAL["H"]
                    else:
                        px[x, y] = PAL["L"]
                else:
                    if (x == 15 and y == 15):
                        px[x, y] = PAL["K"]
                    elif grain == 1 and 2 <= pos <= 13:
                        px[x, y] = PAL["S"]
                    else:
                        px[x, y] = PAL["D"]
            elif d == 1:
                # Corner rivets at (1,1), (14,1), (1,14), (14,14)
                if (x in (1, 14) and y in (1, 14)):
                    px[x, y] = PAL["H"] if (x == 1 and y == 1) else (PAL["B"] if (x == 14 and y == 1) or (x == 1 and y == 14) else PAL["S"])
                elif top_edge or left_edge:
                    px[x, y] = PAL["B"] if grain == 0 else PAL["M"]
                else:
                    px[x, y] = PAL["M"] if grain == 0 else PAL["K"]
            elif d == 2:
                # Crisp recessed shadow groove separating the 2 px border from the center body
                px[x, y] = PAL["K"] if (bottom_edge or right_edge) else PAL["S"]
            else:
                # Clean brushed rose-copper core (sampled by side/bevel strips via auto_uv)
                v = (x * 3 + y * 5) % 7
                if v in (0, 1):
                    px[x, y] = PAL["B"]
                elif v in (2, 3, 4):
                    px[x, y] = PAL["M"]
                else:
                    px[x, y] = PAL["S"]

    return img


def auto_uv(f, t, face: str):
    """Exact vanilla 1:1 auto UV mapping."""
    fx, fy, fz = f
    tx, ty, tz = t
    return {
        "north": [16 - tx, 16 - ty, 16 - fx, 16 - fy],
        "south": [fx, 16 - ty, tx, 16 - fy],
        "west": [fz, 16 - ty, tz, 16 - fy],
        "east": [16 - tz, 16 - ty, 16 - fz, 16 - fy],
        "up": [fx, fz, tx, tz],
        "down": [fx, 16 - tz, tx, 16 - fz],
    }[face]


def make_bar_element(f, t, faces_with_cull=None):
    """Build a single element with exact 1:1 auto UV and #frame texture."""
    if faces_with_cull is None:
        faces_with_cull = {
            "north": "north" if f[2] == 0 else None,
            "south": "south" if t[2] == 16 else None,
            "west": "west" if f[0] == 0 else None,
            "east": "east" if t[0] == 16 else None,
            "down": "down" if f[1] == 0 else None,
            "up": "up" if t[1] == 16 else None,
        }
    faces = {}
    for d in ("north", "south", "west", "east", "up", "down"):
        if d not in faces_with_cull:
            continue
        fo = {"uv": auto_uv(f, t, d), "texture": "#frame"}
        cull = faces_with_cull[d]
        if cull is not None:
            fo["cullface"] = cull
        faces[d] = fo
    return {"from": list(f), "to": list(t), "faces": faces}


# Disjoint 3D partition of the 24 boundary edge-bars (each bar sits strictly inside [0, 16]^3).
# Groups are pairwise disjoint in volume so NO two same-facing faces can ever overlap:
#   North bars: z in [0, 1]
#   South bars: z in [15, 16]
#   West bars:  x in [0, 1],   z in [1, 15]
#   East bars:  x in [15, 16], z in [1, 15]
#   Up bars:    y in [15, 16], x in [1, 15], z in [1, 15]
#   Down bars:  y in [0, 1],   x in [1, 15], z in [1, 15]
#
# Exact 12 base submodels (the other 12 are exact y=180 rotations):
BASE_BARS = {
    # North face (z=0..1) — facing north looking south (+Z), left is +X (east), right is -X (west)
    "n_up":    ([0, 14, 0],  [16, 16, 1]),
    "n_down":  ([0, 0, 0],   [16, 2, 1]),
    "n_east":  ([14, 2, 0],  [16, 14, 1]),
    "n_west":  ([0, 2, 0],   [2, 14, 1]),
    # West face (x=0..1, z=1..15)
    "w_up":    ([0, 14, 1],  [1, 16, 15]),
    "w_down":  ([0, 0, 1],   [1, 2, 15]),
    "w_north": ([0, 2, 1],   [1, 14, 2]),
    "w_south": ([0, 2, 14],  [1, 14, 15]),
    # Up face (y=15..16, x=1..15, z=1..15)
    "u_north": ([1, 15, 1],  [15, 16, 2]),
    "u_west":  ([1, 15, 2],  [2, 16, 14]),
    # Down face (y=0..1, x=1..15, z=1..15)
    "d_north": ([1, 0, 1],   [15, 1, 2]),
    "d_west":  ([1, 0, 2],   [2, 1, 14]),
}

# Multipart entries: (when_dict, model_key, y_rot)
MULTIPART_BARS = [
    # North face
    ({"north": "false", "up": "false"},    "n_up",    0),
    ({"north": "false", "down": "false"},  "n_down",  0),
    ({"north": "false", "east": "false"},  "n_east",  0),
    ({"north": "false", "west": "false"},  "n_west",  0),
    # South face (y=180 maps x->16-x, z->16-z, so n_east->s_west and n_west->s_east!)
    ({"south": "false", "up": "false"},    "n_up",    180),
    ({"south": "false", "down": "false"},  "n_down",  180),
    ({"south": "false", "west": "false"},  "n_east",  180),
    ({"south": "false", "east": "false"},  "n_west",  180),
    # West face
    ({"west": "false", "up": "false"},     "w_up",    0),
    ({"west": "false", "down": "false"},   "w_down",  0),
    ({"west": "false", "north": "false"},  "w_north", 0),
    ({"west": "false", "south": "false"},  "w_south", 0),
    # East face (y=180 maps w_north->e_south, w_south->e_north!)
    ({"east": "false", "up": "false"},     "w_up",    180),
    ({"east": "false", "down": "false"},   "w_down",  180),
    ({"east": "false", "south": "false"},  "w_north", 180),
    ({"east": "false", "north": "false"},  "w_south", 180),
    # Up face
    ({"up": "false", "north": "false"},    "u_north", 0),
    ({"up": "false", "south": "false"},    "u_north", 180),
    ({"up": "false", "west": "false"},     "u_west",  0),
    ({"up": "false", "east": "false"},     "u_west",  180),
    # Down face
    ({"down": "false", "north": "false"},  "d_north", 0),
    ({"down": "false", "south": "false"},  "d_north", 180),
    ({"down": "false", "west": "false"},   "d_west",  0),
    ({"down": "false", "east": "false"},   "d_west",  180),
]


def build_base_model():
    """6 flat cutout planes inset 0.25 px along each face normal:
    - 100% seamless tiling across adjacent grates (0 px gap along U/V edges!)
    - 0.25 px depth separation behind the flush 0..1 / 15..16 copper frame bars (0 z-fighting!)
    """
    elements = [
        {
            "from": [0, 0, 0.25], "to": [16, 16, 0.25],
            "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "north"}},
        },
        {
            "from": [0, 0, 15.75], "to": [16, 16, 15.75],
            "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "south"}},
        },
        {
            "from": [0.25, 0, 0], "to": [0.25, 16, 16],
            "faces": {"west": {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "west"}},
        },
        {
            "from": [15.75, 0, 0], "to": [15.75, 16, 16],
            "faces": {"east": {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "east"}},
        },
        {
            "from": [0, 0.25, 0], "to": [16, 0.25, 16],
            "faces": {"down": {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "down"}},
        },
        {
            "from": [0, 15.75, 0], "to": [16, 15.75, 16],
            "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "up"}},
        },
    ]
    return {
        "parent": "minecraft:block/block",
        "render_type": "minecraft:cutout",
        "textures": {
            "particle": "mcslime:block/labyrinth_sky_copper_grate",
            "all": "mcslime:block/labyrinth_sky_copper_grate",
        },
        "elements": elements,
    }


def rot_box_y180(f, t):
    return [16 - t[0], f[1], 16 - t[2]], [16 - f[0], t[1], 16 - f[2]]


def build_item_model(base_model):
    """Standalone framed block for inventory/hand (all 6 faces bordered)."""
    els = list(base_model["elements"])
    for _, key, y_rot in MULTIPART_BARS:
        f, t = BASE_BARS[key]
        if y_rot == 180:
            f, t = rot_box_y180(f, t)
        els.append(make_bar_element(f, t))
    return {
        "parent": "minecraft:block/block",
        "render_type": "minecraft:cutout",
        "textures": {
            "particle": "mcslime:block/labyrinth_sky_copper_grate",
            "all": "mcslime:block/labyrinth_sky_copper_grate",
            "frame": "mcslime:block/labyrinth_sky_copper_grate_frame",
        },
        "elements": els,
    }


# --- CoplanarFacesTest Python simulator ---
PLANE_EPS = 0.01 / 16.0
AREA_EPS = 1e-4


def face_corners(d, f, t):
    fx, fy, fz = f
    tx, ty, tz = t
    return {
        "north": [[fx, fy, fz], [tx, fy, fz], [tx, ty, fz], [fx, ty, fz]],
        "south": [[fx, fy, tz], [tx, fy, tz], [tx, ty, tz], [fx, ty, tz]],
        "west":  [[fx, fy, fz], [fx, fy, tz], [fx, ty, tz], [fx, ty, fz]],
        "east":  [[tx, fy, fz], [tx, fy, tz], [tx, ty, tz], [tx, ty, fz]],
        "down":  [[fx, fy, fz], [tx, fy, fz], [tx, fy, tz], [fx, fy, tz]],
        "up":    [[fx, ty, fz], [tx, ty, fz], [tx, ty, tz], [fx, ty, tz]],
    }[d]


def normal_of(d):
    return {
        "north": (0.0, 0.0, -1.0), "south": (0.0, 0.0, 1.0),
        "east":  (1.0, 0.0, 0.0),  "west":  (-1.0, 0.0, 0.0),
        "up":    (0.0, 1.0, 0.0),  "down":  (0.0, -1.0, 0.0),
    }[d]


def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def faces_from_elements(label, elements, y_rot=0):
    out = []
    for ei, el in enumerate(elements):
        f, t = list(el["from"]), list(el["to"])
        for d in el["faces"]:
            pts = [[p[0] / 16.0, p[1] / 16.0, p[2] / 16.0] for p in face_corners(d, f, t)]
            n = normal_of(d)
            if y_rot == 180:
                pts = [[1.0 - p[0], p[1], 1.0 - p[2]] for p in pts]
                n = (-n[0], n[1], -n[2])
            off = dot(n, pts[0])
            out.append((label, ei, d, pts, n, off))
    return out


def overlap_2d(fa, fb):
    n = fa[4]
    u = (0.0, -n[2], n[1]) if abs(n[0]) < 0.9 else (n[2], 0.0, -n[0])
    ul = math.sqrt(dot(u, u))
    u = (u[0] / ul, u[1] / ul, u[2] / ul)
    v = (n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0])
    pa = [(dot(p, u), dot(p, v)) for p in fa[3]]
    pb = [(dot(p, u), dot(p, v)) for p in fb[3]]
    for poly in (pa, pb):
        for i in range(len(poly)):
            p, q = poly[i], poly[(i + 1) % len(poly)]
            ax, ay = -(q[1] - p[1]), q[0] - p[0]
            l = math.hypot(ax, ay)
            if l < 1e-9:
                continue
            ax /= l
            ay /= l
            da = [pt[0] * ax + pt[1] * ay for pt in pa]
            db = [pt[0] * ax + pt[1] * ay for pt in pb]
            if min(max(da), max(db)) - max(min(da), min(db)) < AREA_EPS:
                return False
    return True


def check_coplanar(faces):
    bad = []
    for i in range(len(faces)):
        a = faces[i]
        for j in range(i + 1, len(faces)):
            b = faces[j]
            # Same-direction normals within PLANE_EPS
            if dot(a[4], b[4]) < 0.999:
                continue
            if abs(a[5] - b[5]) > PLANE_EPS:
                continue
            if overlap_2d(a, b):
                bad.append(f"{a[0]}#{a[1]} {a[2]} / {b[0]}#{b[1]} {b[2]}")
    return bad


def verify_all_orientations():
    """Verify every single one of the 24 (when, model, y_rot) bars sits on its exact expected boundary."""
    for when, key, y_rot in MULTIPART_BARS:
        f, t = BASE_BARS[key]
        if y_rot == 180:
            f, t = rot_box_y180(f, t)
        assert all(0 <= f[i] < t[i] <= 16 for i in range(3)), f"Invalid box {key} y={y_rot}: {f} -> {t}"
        # Check the bar touches the boundary corresponding to BOTH false directions in `when`
        for d in when:
            assert when[d] == "false"
            if d == "north":
                assert f[2] <= 1, f"{when} {key} y={y_rot} not on north boundary: {f}->{t}"
            elif d == "south":
                assert t[2] >= 15, f"{when} {key} y={y_rot} not on south boundary: {f}->{t}"
            elif d == "west":
                assert f[0] <= 1, f"{when} {key} y={y_rot} not on west boundary: {f}->{t}"
            elif d == "east":
                assert t[0] >= 15, f"{when} {key} y={y_rot} not on east boundary: {f}->{t}"
            elif d == "down":
                assert f[1] <= 1, f"{when} {key} y={y_rot} not on down boundary: {f}->{t}"
            elif d == "up":
                assert t[1] >= 15, f"{when} {key} y={y_rot} not on up boundary: {f}->{t}"
    print(f"orientation check: ALL 24 multipart edge bars verified (0 errors)")


def render_5x5_preview(frame_tex: Image.Image, out_path: Path):
    """Side-by-side preview: BEFORE (no border) vs AFTER (connected copper border) + standalone block."""
    scale = 6
    cell = 16 * scale
    grid_n = 7  # 1-block smooth border around a 5x5 round window
    W = H = grid_n * cell

    grate_img = Image.open(GRATE_TEX_PATH).convert("RGBA").resize((cell, cell), Image.NEAREST)
    smooth_img = Image.open(SMOOTH_TEX_PATH).convert("RGBA").resize((cell, cell), Image.NEAREST) if SMOOTH_TEX_PATH.exists() else None
    band_img = Image.open(BAND_TEX_PATH).convert("RGBA").resize((cell, cell), Image.NEAREST) if BAND_TEX_PATH.exists() else None

    # Extract exact 2 px strips from frame texture scaled with NEAREST
    frame_big = frame_tex.resize((cell, cell), Image.NEAREST)
    strip_px = 2 * scale
    top_strip = frame_big.crop((0, 0, cell, strip_px))
    bot_strip = frame_big.crop((0, cell - strip_px, cell, cell))
    left_strip = frame_big.crop((0, strip_px, strip_px, cell - strip_px))
    right_strip = frame_big.crop((cell - strip_px, strip_px, cell, cell - strip_px))

    def is_grate(gx, gy):
        dx, dy = gx - 3, gy - 3
        return 0 <= gx < grid_n and 0 <= gy < grid_n and (dx * dx + dy * dy <= 5)

    def make_panel(with_frame: bool) -> Image.Image:
        c = Image.new("RGBA", (W, H))
        bg = ImageDraw.Draw(c)
        for y in range(H):
            t = y / max(1, H - 1)
            bg.line([(0, y), (W, y)], fill=(int(130 + 68 * t), int(178 + 46 * t), int(228 + 18 * t), 255))
        for gy in range(grid_n):
            for gx in range(grid_n):
                dx, dy = gx - 3, gy - 3
                d2 = dx * dx + dy * dy
                px, py = gx * cell, gy * cell
                if is_grate(gx, gy):
                    c.alpha_composite(grate_img, (px, py))
                    if with_frame:
                        if not is_grate(gx, gy - 1):
                            c.alpha_composite(top_strip, (px, py))
                        if not is_grate(gx, gy + 1):
                            c.alpha_composite(bot_strip, (px, py + cell - strip_px))
                        if not is_grate(gx - 1, gy):
                            c.alpha_composite(left_strip, (px, py + strip_px))
                        if not is_grate(gx + 1, gy):
                            c.alpha_composite(right_strip, (px + cell - strip_px, py + strip_px))
                elif d2 <= 8 and band_img is not None:
                    c.alpha_composite(band_img, (px, py))
                elif smooth_img is not None:
                    c.alpha_composite(smooth_img, (px, py))
        return c

    before = make_panel(False)
    after = make_panel(True)

    # Single standalone framed block (all 4 edges) zoomed next to it
    single_size = cell * 2
    single = Image.new("RGBA", (single_size, single_size), (138, 186, 232, 255))
    sg = Image.open(GRATE_TEX_PATH).convert("RGBA").resize((single_size, single_size), Image.NEAREST)
    sf = frame_tex.resize((single_size, single_size), Image.NEAREST)
    ss = 2 * (single_size // 16)
    single.alpha_composite(sg, (0, 0))
    single.alpha_composite(sf.crop((0, 0, single_size, ss)), (0, 0))
    single.alpha_composite(sf.crop((0, single_size - ss, single_size, single_size)), (0, single_size - ss))
    single.alpha_composite(sf.crop((0, ss, ss, single_size - ss)), (0, ss))
    single.alpha_composite(sf.crop((single_size - ss, ss, single_size, single_size - ss)), (single_size - ss, ss))

    pad = 24
    header = 34
    sheet_w = W * 2 + single_size + pad * 4
    sheet_h = H + header + pad * 2
    sheet = Image.new("RGBA", (sheet_w, sheet_h), (32, 36, 44, 255))
    draw = ImageDraw.Draw(sheet)

    x1 = pad
    x2 = pad * 2 + W
    x3 = pad * 3 + W * 2
    sheet.alpha_composite(before, (x1, header))
    sheet.alpha_composite(after, (x2, header))
    sheet.alpha_composite(single, (x3, header))

    draw.text((x1, 10), "BEFORE (no connected border)", fill=(220, 224, 232, 255))
    draw.text((x2, 10), "AFTER (connected 2px copper border)", fill=(235, 213, 199, 255))
    draw.text((x3, 10), "Single Block / Item", fill=(220, 224, 232, 255))

    # 16x16 frame texture swatch under single block
    sw = 128
    sy = header + single_size + 28
    draw.text((x3, sy - 18), "Frame Tex 16x16 (8x zoom)", fill=(190, 196, 206, 255))
    sheet.alpha_composite(frame_tex.resize((sw, sw), Image.NEAREST), (x3, sy))

    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.convert("RGB").save(out_path)
    print(f"preview saved: {out_path}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--preview-out", required=True)
    args = parser.parse_args()

    # 1. Texture
    frame_tex = build_frame_texture()
    FRAME_TEX_PATH.parent.mkdir(parents=True, exist_ok=True)
    frame_tex.save(FRAME_TEX_PATH)
    # Verify 100% opaque
    assert all(frame_tex.getpixel((x, y))[3] == 255 for y in range(16) for x in range(16))
    print(f"written frame texture: {FRAME_TEX_PATH} (16x16 RGBA, 100% opaque)")

    # 2. Base block model
    base_model = build_base_model()
    write_json_crlf(BASE_MODEL_PATH, base_model)
    print(f"written base model: {BASE_MODEL_PATH}")

    # 3. 12 tiny frame submodels
    submodels = {}
    for key, (f, t) in BASE_BARS.items():
        m = {
            "textures": {
                "particle": "mcslime:block/labyrinth_sky_copper_grate_frame",
                "frame": "mcslime:block/labyrinth_sky_copper_grate_frame",
            },
            "elements": [make_bar_element(f, t)],
        }
        p = FRAME_DIR / f"{key}.json"
        write_json_crlf(p, m)
        submodels[key] = m
    print(f"written {len(BASE_BARS)} frame submodels in {FRAME_DIR}")

    # 4. Blockstate multipart
    multipart = [{"apply": {"model": "mcslime:block/labyrinth_sky_copper_grate"}}]
    for when, key, y_rot in MULTIPART_BARS:
        apply_obj = {"model": f"mcslime:block/labyrinth_sky_copper_grate_frame/{key}"}
        if y_rot != 0:
            apply_obj["y"] = y_rot
        multipart.append({"when": when, "apply": apply_obj})
    write_json_crlf(BLOCKSTATE_PATH, {"multipart": multipart})
    print(f"written blockstate multipart ({len(multipart)} parts): {BLOCKSTATE_PATH}")

    # 5. Item model + item definition
    item_model = build_item_model(base_model)
    write_json_crlf(ITEM_MODEL_PATH, item_model)
    write_json_crlf(ITEM_DEF_PATH, {
        "model": {
            "type": "minecraft:model",
            "model": "mcslime:item/labyrinth_sky_copper_grate",
        }
    })
    print(f"written item model + item definition")

    # 6. Orientation check
    verify_all_orientations()

    # 7. CoplanarFacesTest simulation
    # 7a. Standalone single block (all 6 properties = false)
    all_faces = faces_from_elements("base", base_model["elements"], 0)
    for when, key, y_rot in MULTIPART_BARS:
        all_faces.extend(faces_from_elements(f"{key}@y{y_rot}", submodels[key]["elements"], y_rot))
    bad_single = check_coplanar(all_faces)
    print(f"coplanar check (single block, all 6 false): {len(bad_single)} overlaps")
    assert not bad_single, f"Single block coplanar overlaps: {bad_single[:5]}"

    # 7b. Item model
    item_faces = faces_from_elements("item", item_model["elements"], 0)
    bad_item = check_coplanar(item_faces)
    print(f"coplanar check (item model): {len(bad_item)} overlaps")
    assert not bad_item, f"Item model coplanar overlaps: {bad_item[:5]}"

    # 7c. Every cell of the 5x5 round window (21 grate blocks)
    def is_g(gx, gy):
        return (gx - 3) ** 2 + (gy - 3) ** 2 <= 5

    max_bad = 0
    for gy in range(7):
        for gx in range(7):
            if not is_g(gx, gy):
                continue
            state = {
                "north": "false",
                "south": "false",
                "up": "true" if is_g(gx, gy - 1) else "false",
                "down": "true" if is_g(gx, gy + 1) else "false",
                "west": "true" if is_g(gx - 1, gy) else "false",
                "east": "true" if is_g(gx + 1, gy) else "false",
            }
            cf = faces_from_elements("base", base_model["elements"], 0)
            for when, key, y_rot in MULTIPART_BARS:
                if all(state[k] == v for k, v in when.items()):
                    cf.extend(faces_from_elements(f"{key}@y{y_rot}", submodels[key]["elements"], y_rot))
            bad = check_coplanar(cf)
            if bad:
                max_bad += len(bad)
                print(f"  ERROR at cell ({gx},{gy}): {bad[:3]}")
    print(f"coplanar check (5x5 round window, 21 blocks): {max_bad} overlaps")
    assert max_bad == 0

    # 8. Preview image
    render_5x5_preview(frame_tex, Path(args.preview_out))


if __name__ == "__main__":
    main()
