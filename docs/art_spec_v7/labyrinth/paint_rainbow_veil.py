"""Paints mcslime:block/rainbow_arch_veil: the swirling rainbow in the Grey Labyrinth gateway arch (SR2).

Material brief: self-lit energy veil; thin-film interference (soap film / oil slick) bands that flow and curl, with
aurora-like pale streaks. Vanilla anchor: block/nether_portal.png (16 x 16 frames, translucent, slow swirl); the
structure is changed from purple blobs to one rainbow gradient with a swirl in it. 80 / 20: a pastel band base, a few
bright 2-3 px streak clusters.

One picture for an 8 x 8 block patch of the gate's plane (128 x 128 px a frame, 16 px a block, so the density matches
the blocks around it): each veil cell shows its own 16 x 16 tile of it (the block's COL / ROW properties pick the tile,
the models: gen_rainbow_veil_models.py), so the rainbow repeats only every eight blocks either way instead of every
block. The picture is periodic in x and y, so the 8 x 8 patches meet without a seam.

Usage: python -I docs/art_spec_v7/labyrinth/paint_rainbow_veil.py <textures/block dir> [preview.png]
"""
import colorsys
import math
import sys

from PIL import Image

TILES = 8            # blocks a side
N = 16 * TILES       # 128 px
FRAMES = 32
# seven pastel hues round the rainbow (S <= 56 %, V 80-97 %)
HUES = [350, 28, 52, 120, 178, 222, 275]


def band(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360.0, s, v)
    return int(r * 255), int(g * 255), int(b * 255)


def toward_yellow(h, d):
    """h turned d degrees toward yellow (55 degrees); a negative d turns it away (toward blue / violet)."""
    diff = ((55 - h + 180) % 360) - 180
    return h + (d if diff > 0 else -d) if abs(diff) > abs(d) or d < 0 else 55


BASE = [band(h, 0.44, 0.92) for h in HUES]
MID = [band(h, 0.50, 0.87) for h in HUES]                         # a near tone inside each band (micro-texture)
DEEP = [band(toward_yellow(h, -18), 0.56, 0.78) for h in HUES]    # the band's lower edge: cooler, more saturated
LIGHT = [band(toward_yellow(h, 14), 0.20, 0.97) for h in HUES]    # the pale streak: warmer, washed out


def frame(t):
    img = Image.new("RGBA", (N, N))
    px = img.load()
    a = 2 * math.pi * t / FRAMES
    for y in range(N):
        for x in range(N):
            # every term has whole frequencies over the 8 blocks, so the picture wraps in x and y
            u = 2 * math.pi * x / N
            gy = N - 1 - y                                  # height in the patch, in pixels from its foot
            w = 2 * math.pi * gy / N
            field = (math.sin(2 * u + 0.9 * math.sin(2 * w + a)) + 0.8 * math.sin(3 * w - u + 0.7 * math.cos(2 * u - a))
                     + 0.45 * math.sin(4 * u + w + a) + 0.25 * math.sin(3 * u - 5 * w - a))
            # the seven bands once up the eight blocks, flowing upward one patch a loop
            f = field * 0.55 + 7.0 * (gy + 0.5) / N - 7.0 * t / FRAMES
            k = math.floor(f) % 7
            frac = f - math.floor(f)
            ripple = 0.10 * math.sin(7 * u - 5 * w - a)                    # a second, finer film inside the band
            col = DEEP[k] if frac < 0.16 else MID[k] if 0.52 + ripple < frac < 0.70 + ripple else BASE[k]
            # pale streaks: a thin line inside the band, following its curls, where a slower swirl crests
            mask = math.sin(3 * u + 2 * w - 2 * a) + 0.7 * math.sin(u - 4 * w + a)
            light = 0.30 < frac < 0.30 + 0.09 * min(1.0, mask - 0.55) * 1.6 and mask > 0.55
            if light:
                col = LIGHT[k]
            px[x, y] = (*col, 236 if light else 212)
    return img


def main(out_dir, preview=None):
    out = f"{out_dir}/rainbow_arch_veil.png"
    sheet = Image.new("RGBA", (N, N * FRAMES))
    for t in range(FRAMES):
        sheet.paste(frame(t), (0, N * t))
    sheet.save(out)
    with open(out + ".mcmeta", "w", encoding="utf-8") as f:
        f.write('{\n  "animation": {\n    "frametime": 3,\n    "interpolate": true\n  }\n}\n')
    if preview:   # frame 0 laid 2 x 2 (16 x 16 blocks) on dark grey, 3x, to check the seams and the repeat
        f0 = sheet.crop((0, 0, N, N))
        wall = Image.new("RGBA", (2 * N, 2 * N), (40, 40, 46, 255))
        for i in range(2):
            for j in range(2):
                wall.alpha_composite(f0, (i * N, j * N))
        wall.resize((6 * N, 6 * N), Image.NEAREST).save(preview)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
