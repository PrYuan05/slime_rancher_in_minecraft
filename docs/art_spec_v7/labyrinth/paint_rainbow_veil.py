"""Paints mcslime:block/rainbow_arch_veil_0..6: the swirling rainbow in the Grey Labyrinth gateway arch (SR2).

Material brief: self-lit energy veil; thin-film interference (soap film / oil slick) bands that flow and curl, with
aurora-like pale streaks. Vanilla anchor: block/nether_portal.png (16 x 16 frames, translucent, slow swirl); the
structure is changed from purple blobs to one rainbow gradient with a swirl in it. 80 / 20: a pastel band base, a few
bright 2-3 px streak clusters.

The veil is seven blocks tall; one texture per row (the block's ROW property), each continuing the one under it, so
the opening shows a single rainbow that flows upward instead of a tile repeated twelve times. Each row tiles
sideways (periodic in x).

Usage: python -I docs/art_spec_v7/labyrinth/paint_rainbow_veil.py <textures/block dir>
"""
import colorsys
import math
import sys

from PIL import Image

N = 16
FRAMES = 32
ROWS = 7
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


def frame(t, row):
    img = Image.new("RGBA", (N, N))
    px = img.load()
    a = 2 * math.pi * t / FRAMES
    for y in range(N):
        for x in range(N):
            u = 2 * math.pi * x / N
            gy = row * N + (N - 1 - y)                      # height in the opening, in pixels from its foot
            w = 2 * math.pi * gy / (N * 2)                  # the swirl repeats every two blocks up
            field = (math.sin(u + 0.9 * math.sin(w + a)) + 0.8 * math.sin(w - u + 0.7 * math.cos(u - a))
                     + 0.45 * math.sin(2 * u + w + a))
            # one band per block up, so the seven rows hold the whole rainbow once; it flows upward over the loop
            f = field * 0.55 + 1.0 * (gy + 0.5) / N - 7.0 * t / FRAMES
            k = math.floor(f) % 7
            frac = f - math.floor(f)
            ripple = 0.10 * math.sin(3 * u - 2 * w - a)                    # a second, finer film inside the band
            col = DEEP[k] if frac < 0.16 else MID[k] if 0.52 + ripple < frac < 0.70 + ripple else BASE[k]
            s = math.sin(2 * u + w - 2 * a) + math.sin(u - 2 * w + a)   # pale crests where a second swirl peaks
            light = s > 1.62                                            # (more crests: the veil glows more)
            if light:
                col = LIGHT[k]
            px[x, y] = (*col, 236 if light else 212)
    return img


def main(out_dir):
    for row in range(ROWS):
        out = f"{out_dir}/rainbow_arch_veil_{row}.png"
        sheet = Image.new("RGBA", (N, N * FRAMES))
        for t in range(FRAMES):
            sheet.paste(frame(t, row), (0, N * t))
        sheet.save(out)
        with open(out + ".mcmeta", "w", encoding="utf-8") as f:
            f.write('{\n  "animation": {\n    "frametime": 3,\n    "interpolate": true\n  }\n}\n')


if __name__ == "__main__":
    main(sys.argv[1])
