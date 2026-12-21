"""Sky Copper Grate (mcslime:labyrinth_sky_copper_grate) — 16x16 cutout ornamental copper lattice.

Replaces the borrowed vanilla minecraft:exposed_copper_grate in Connection C's round windows.
Uses the mod's own labyrinth_sky_copper_band warm rose-copper palette anchored with labyrinth_bronze
for crisp metallic bevels and cool-shifted deep seams.

Design:
- Seamless 16x16 ornamental quatrefoil-diamond lattice (no harsh vanilla square grid).
- Openwork transparency target: 35%–50% (alpha=0 holes) so sky light filters softly through a 5x5 window.
- Every rib has top-left highlight, warm copper body, and bottom-right shaded edge (no flat plastic fills).
- Default mode writes preview images only; pass --write to write the block texture PNG.

Usage:
    python -I docs/art_spec_v7/labyrinth/paint_sky_copper_grate.py [--preview-dir <dir>] [--write]
"""
import argparse
import os
from pathlib import Path
from PIL import Image, ImageDraw

REPO_ROOT = Path(__file__).resolve().parents[3]
OUT_TEX = REPO_ROOT / "src/main/resources/assets/mcslime/textures/block/labyrinth_sky_copper_grate.png"
SMOOTH_TEX = REPO_ROOT / "src/main/resources/assets/mcslime/textures/block/labyrinth_sky_smooth.png"
BAND_TEX = REPO_ROOT / "src/main/resources/assets/mcslime/textures/block/labyrinth_sky_copper_band.png"


def rgba(h, a=255):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a)


# Palette drawn from labyrinth_sky_copper_band (hi/lip/base/low/groove/dark)
# + labyrinth_bronze deep rim anchor for clear cutout silhouette against bright sky.
# Strict 7-color metallic ramp: warm-shifted highlight -> rose-copper body -> cool plum-brown shadow.
PAL = {
    ".": (0, 0, 0, 0),            # cutout hole (alpha=0)
    "H": rgba("#ebd5c7"),         # specular highlight (from copper_band hi)
    "L": rgba("#d9b7ab"),         # lit bevel (from copper_band lip)
    "B": rgba("#c39a92"),         # base copper (from copper_band base)
    "M": rgba("#b68885"),         # mid-low texture step (from copper_band low)
    "S": rgba("#a17074"),         # shaded rib edge (from copper_band groove)
    "D": rgba("#8c5f67"),         # deep copper shadow (from copper_band dark)
    "K": rgba("#4e3436"),         # dark bronze crevice anchor (from bronze seam, cool-shifted)
}

def _dist_to_lattice(x: float, y: float) -> float:
    """Seamless 16x16 ornamental ogee / diamond-arch lattice distance field.

    Produces:
    - Continuous intersecting diagonal-rounded arches (one primary diamond per tile
      plus quarter-arcs in each corner that join across tile edges into matching diamonds)
    - Small corner rings where ribs meet at the 4 edge midpoints (7.5, 0) etc.
    All evaluated on the 16x16 torus so tiling across a 5x5 window is 100% seamless.
    """
    import math
    # Center coordinates relative to tile center (7.5, 7.5)
    cx = (x - 7.5)
    cy = (y - 7.5)
    ax, ay = abs(cx), abs(cy)

    # Primary chamfered diamond (manhattan distance = 7.5, softened by slight L2 curvature)
    # Using p-norm blend gives graceful ogee/arch curves instead of harsh straight crosses
    d_diamond = abs(ax + ay - 7.5)

    # Inner delicate ring centered at (7.5, 7.5)
    r_center = math.hypot(cx, cy)
    d_inner_ring = abs(r_center - 2.9)

    # Corner-wrapping medallion arcs centered at each tile corner (0,0), (15,0), (0,15), (15,15)
    dx_c = min(x + 0.5, 15.5 - x)
    dy_c = min(y + 0.5, 15.5 - y)
    r_corner = math.hypot(dx_c, dy_c)
    d_corner_ring = abs(r_corner - 2.9)

    # Slight thickness balance so diagonal ribs and circular rings read as one cohesive wrought-copper grille
    return min(d_diamond, d_inner_ring + 0.15, d_corner_ring + 0.15)


def build_texture():
    """Build 16x16 RGBA cutout texture with torus-wrapped top-left metallic bevel shading."""
    # Compute continuous field on 16x16 torus
    field = [[_dist_to_lattice(x, y) for x in range(16)] for y in range(16)]

    # Solid mask: rib half-width calibrated for 35%–50% transparent openwork (~42–46%)
    RIB_HALF_W = 1.45
    solid = [[field[y][x] <= RIB_HALF_W for x in range(16)] for y in range(16)]

    ramp = [PAL["K"], PAL["D"], PAL["S"], PAL["M"], PAL["B"], PAL["L"], PAL["H"]]

    img = Image.new("RGBA", (16, 16))
    px = img.load()
    transparent = 0
    used_colors = set()

    for y in range(16):
        for x in range(16):
            if not solid[y][x]:
                px[x, y] = (0, 0, 0, 0)
                transparent += 1
                continue

            # Torus-wrapped gradient of field to estimate surface bevel facing direction.
            # Top-left side of each rib catches warm light; bottom-right drops to cool bronze.
            f_left = field[y][(x - 1) % 16]
            f_right = field[y][(x + 1) % 16]
            f_up = field[(y - 1) % 16][x]
            f_down = field[(y + 1) % 16][x]

            nx = f_right - f_left
            ny = f_down - f_up
            # Directional bevel from top-left (-1, -1)
            light = max(-1.0, min(1.0, (-nx - ny) * 0.72))

            # Crown boost along rib centerline
            crown = 1.0 - min(1.0, field[y][x] / RIB_HALF_W)

            score = 0.50 + 0.36 * light + 0.24 * (crown - 0.38)

            # Sel-out silhouette weighting against transparent sky holes
            air_tl = (not solid[(y - 1) % 16][x]) or (not solid[y][(x - 1) % 16])
            air_br = (not solid[(y + 1) % 16][x]) or (not solid[y][(x + 1) % 16])
            if air_br and not air_tl:
                score -= 0.14
            elif air_tl and not air_br:
                score += 0.12

            idx = int(round(max(0.0, min(1.0, score)) * (len(ramp) - 1)))
            c = ramp[idx]
            px[x, y] = c
            used_colors.add(c)

    total = 16 * 16
    pct = transparent * 100.0 / total
    return img, transparent, pct, len(used_colors)


def build_window_preview(grate: Image.Image, out_path: Path):
    """Render a 5x5 round window framed in labyrinth_sky_smooth over a soft sky gradient."""
    scale = 6
    cell = 16 * scale
    grid_n = 7  # 1-block smooth border around a 5x5 round window
    W = H = grid_n * cell

    canvas = Image.new("RGBA", (W, H))
    # Soft daytime sky background
    bg = ImageDraw.Draw(canvas)
    for y in range(H):
        t = y / max(1, H - 1)
        r = int(130 + 68 * t)
        g = int(178 + 46 * t)
        b = int(228 + 18 * t)
        bg.line([(0, y), (W, y)], fill=(r, g, b, 255))

    smooth = Image.open(SMOOTH_TEX).convert("RGBA").resize((cell, cell), Image.NEAREST) if SMOOTH_TEX.exists() else None
    band = Image.open(BAND_TEX).convert("RGBA").resize((cell, cell), Image.NEAREST) if BAND_TEX.exists() else None
    grate_big = grate.resize((cell, cell), Image.NEAREST)

    # 5x5 round window mask centered at (3, 3): corners cut out for a classic circular porthole
    for gy in range(grid_n):
        for gx in range(grid_n):
            dx = gx - 3
            dy = gy - 3
            dist2 = dx * dx + dy * dy
            px = gx * cell
            py = gy * cell
            if dist2 <= 5:  # 21-block circle inside 5x5
                canvas.alpha_composite(grate_big, (px, py))
            elif dist2 <= 8 and band is not None:
                canvas.alpha_composite(band, (px, py))
            elif smooth is not None:
                canvas.alpha_composite(smooth, (px, py))
            else:
                bg.rectangle([px, py, px + cell - 1, py + cell - 1], fill=(210, 212, 218, 255))

    # Also save a 3x3 raw tile sheet next to it on the right
    sheet_w = W + 24 + 3 * cell
    sheet_h = max(H, 3 * cell + 80)
    sheet = Image.new("RGBA", (sheet_w, sheet_h), (42, 48, 56, 255))
    sheet.alpha_composite(canvas, (0, 0))

    # Sky background for 3x3 tile sheet
    ox = W + 24
    sd = ImageDraw.Draw(sheet)
    for y in range(3 * cell):
        t = y / max(1, 3 * cell - 1)
        r = int(125 + 70 * t)
        g = int(172 + 48 * t)
        b = int(224 + 20 * t)
        sd.line([(ox, y), (ox + 3 * cell - 1, y)], fill=(r, g, b, 255))
    for ty in range(3):
        for tx in range(3):
            sheet.alpha_composite(grate_big, (ox + tx * cell, ty * cell))

    # Single 16x16 zoomed swatch (x4) + dark backdrop check below 3x3
    sw = 64
    sy = 3 * cell + 12
    sd.rectangle([ox, sy, ox + sw - 1, sy + sw - 1], fill=(28, 34, 42, 255))
    sheet.alpha_composite(grate.resize((sw, sw), Image.NEAREST), (ox, sy))
    sd.rectangle([ox + sw + 12, sy, ox + 2 * sw + 11, sy + sw - 1], fill=(210, 224, 240, 255))
    sheet.alpha_composite(grate.resize((sw, sw), Image.NEAREST), (ox + sw + 12, sy))

    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.convert("RGB").save(out_path)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--preview-dir", default=str(REPO_ROOT / "build/previews"))
    parser.add_argument("--write", action="store_true", help="Write final 16x16 texture into assets/")
    args = parser.parse_args()

    img, transparent, pct, n_colors = build_texture()
    print(f"sky_copper_grate: 16x16 RGBA | transparent={transparent}/256 ({pct:.1f}%) | opaque_colors={n_colors}")

    pdir = Path(args.preview_dir)
    pdir.mkdir(parents=True, exist_ok=True)
    preview_single = pdir / "labyrinth_sky_copper_grate_preview.png"
    preview_window = pdir / "labyrinth_sky_copper_grate_5x5_preview.png"
    img.save(preview_single)
    build_window_preview(img, preview_window)
    print(f"preview saved: {preview_single}")
    print(f"5x5 window preview saved: {preview_window}")

    if args.write:
        OUT_TEX.parent.mkdir(parents=True, exist_ok=True)
        img.save(OUT_TEX)
        print(f"written: {OUT_TEX}")


if __name__ == "__main__":
    main()
