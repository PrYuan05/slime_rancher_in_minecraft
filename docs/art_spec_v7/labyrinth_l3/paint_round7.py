"""#91 review round 7: the warp portal's floor under the gate (user: 「這個下方的傳送門要好好調整」).

Since round 5 an upright gate stands across the 3x3 portal's middle row, and the round-3 floor art (a small round swirl
0.8 blocks across in the middle, a carved ring, grey flagstones) was cut in half by the door: a clipped spiral peeking
out under the door on a grey tray. This repaints the floor as the door's threshold.

Material Brief
--------------
1. The floor of light under the gate's door: where the door's light pools on the ground, both sides of the gate.
2. Light, flush with the floor: one round pool filling the 3x3 (1.2 blocks radius, centred on the door line, so each
   side of the gate shows a whole half-moon against the door) of ripples running outward from the door, brightest at
   the door's foot (cyan-white) through violet to a dark indigo edge; a thin glowing lilac inlay ring and a pale bevel
   round it; matte indigo flagstones (the gate frame's colour) only in the corners. 80% violet, 20% cyan focus, no spiral (it never lines up with
   the door's own spiral and looks cut).
3. Real: ripples in a lit fountain basin seen from above; a stone well-head's rim.
4. Vanilla: block/end_portal_frame_top.png (ring set in a square) and block/nether_portal.png (animated, translucent).
   Texel density stays 16 per block (the 3x3 top is one 48x48 picture), models unchanged.

Backups: .texture_backups/2026-12-12_labyrinth_round7/. Run from the project root: python -I <this file>.
"""
import importlib.util
import json
import math
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('r3', HERE / 'paint_round3.py')
r3 = importlib.util.module_from_spec(spec)
spec.loader.exec_module(r3)
TEX, ramp, h2, hx, CLEAR = r3.TEX, r3.ramp, r3.h2, r3.hx, r3.CLEAR
STONE, INDIGO, RING_GLOW = r3.STONE, r3.INDIGO, r3.RING_GLOW

POOL, INLAY, BEVEL = 18.6, 19.8, 21.0   # radii in px on the 48-px 3x3 top (16 px per block); the curb starts at 21


def atlas():
    img = Image.open(TEX / 'labyrinth_warp_portal.png').convert('RGBA')   # keep the side, bottom and curb strips
    glow = Image.new('RGBA', (64, 64), CLEAR)

    def top(x0, y0, n, scale):
        c = n / 2
        for y in range(n):
            for x in range(n):
                r = math.hypot(x + 0.5 - c, y + 0.5 - c) / scale
                gx, gy = x0 + x, y0 + y
                if r < POOL:          # basin under the pool: dark indigo, darker toward the rim
                    img.putpixel((gx, gy), ramp(INDIGO, 0.35 - 0.25 * r / POOL + 0.08 * (h2(x // 2, y // 2, 51) - 0.5)))
                elif r < INLAY:       # glowing inlay ring
                    img.putpixel((gx, gy), INDIGO[3])
                    glow.putpixel((gx, gy), RING_GLOW[2])
                elif r < BEVEL:       # pale bevel
                    img.putpixel((gx, gy), STONE[5] if (x + y) % 7 else STONE[4])
                else:                 # indigo flagstones in the corners, the gate's frame colour, so it is no grey tray
                    k = 0.5 + 0.18 * (h2(x // 3, y // 3, 35) - 0.5) + 0.1 * (h2(x, y, 36) - 0.5)
                    seam = (x % 8 == 0) or (y % 8 == 0)
                    img.putpixel((gx, gy), ramp(INDIGO, k - 0.3 if seam else k))
    top(0, 0, 48, 1.0)
    top(48, 0, 16, 16 / 48)
    return img, glow


def pool(frames=8):
    """64 x 64 frames; the 3x3 sees the middle 48 x 48. Ripples run outward from the middle (the door's foot)."""
    sheet = Image.new('RGBA', (64, 64 * frames), CLEAR)
    cols = [(40, 26, 96), (70, 44, 150), (110, 72, 210), (150, 110, 240), (120, 214, 240), (214, 252, 255)]
    for f in range(frames):
        ph = f * 2 * math.pi / frames
        for y in range(64):
            for x in range(64):
                dx, dy = x + 0.5 - 32, y + 0.5 - 32
                r = math.hypot(dx, dy)
                if r >= POOL:
                    continue
                ripple = 0.5 + 0.5 * math.cos(r * 0.9 - ph)                  # rings moving outward
                ripple = 1.0 if ripple > 0.82 else 0.55 if ripple > 0.45 else 0.0
                heart = max(0.0, 1 - r / 7.0)                                # bright at the door's foot
                k = min(0.999, 0.12 + 0.5 * (1 - r / POOL) + 0.22 * ripple + 0.6 * heart
                        + 0.06 * (r3.h2(x // 2, y // 2, 52 + f) - 0.5))
                c = cols[int(k * len(cols))]
                alpha = 235 if r < POOL - 1.5 else int(235 * (POOL - r) / 1.5)
                alpha = int(alpha * (0.6 + 0.4 * max(ripple, heart)))
                sheet.putpixel((x, f * 64 + y), c + (alpha,))
    return sheet


def main():
    img, glow = atlas()
    img.save(TEX / 'labyrinth_warp_portal.png')
    glow.save(TEX / 'labyrinth_warp_portal_glow.png')
    pool().save(TEX / 'labyrinth_warp_portal_swirl.png')
    (TEX / 'labyrinth_warp_portal_swirl.png.mcmeta').write_text(
        json.dumps({'animation': {'frametime': 3, 'interpolate': True}}, indent=2) + '\n', encoding='utf-8')
    # preview: the 3x3 top with the pool's first frame over it, x6
    p = img.crop((0, 0, 48, 48))
    p.alpha_composite(glow.crop((0, 0, 48, 48)))
    p.alpha_composite(pool(1).crop((8, 8, 56, 56)))
    p.resize((288, 288), Image.NEAREST).save(HERE / 'preview_round7_pad.png')
    print('done')


if __name__ == '__main__':
    main()
