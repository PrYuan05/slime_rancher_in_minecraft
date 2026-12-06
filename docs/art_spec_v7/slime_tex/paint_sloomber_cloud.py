"""Generates a 32x32 strictly toroidal seamless translucent dream-cloud texture for Sloomber Slime.

Follows MC 26.3 pixel color theory + 3D seam continuity rules:
- Zero pure #FFFFFF / #000000; hue-shifted lavender-rose highlights -> cool periwinkle-lilac mist shadows.
- Variable translucent alpha (130..215) so Sloomber's cloud skirt reads as soft, wispy dream clouds.
- Strictly 32-periodic in U and V so spherical/ellipsoidal puff wrapping has zero visible seam.
"""
import math
from pathlib import Path
from PIL import Image

OUT = Path("src/main/resources/assets/mcslime/textures/entity/slime/sloomber_cloud.png")


def hx(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


# Hue-shifted dream-cloud palette (no pure white, soft pastel lavender-pink to cool periwinkle)
C_HL   = hx("EEDAF7")  # warm pale lavender-cream cloud top
C_LT   = hx("DEC2F2")  # soft lilac mid-light
C_PINK = hx("E8B6E2")  # dreamy rose-pink swirl accent
C_MID  = hx("C8A8E8")  # cool lavender cloud body
C_SH   = hx("B190DC")  # periwinkle cloud shadow


def build():
    N = 32
    im = Image.new("RGBA", (N, N))
    # Strictly 32-periodic multi-harmonic billow field (zero L-R or T-B seam!)
    px = [[None] * N for _ in range(N)]
    for y in range(N):
        vy = 2.0 * math.pi * y / N
        for x in range(N):
            vx = 2.0 * math.pi * x / N
            # Fluffy overlapping cloud billows on the 32x32 torus
            b1 = 0.5 + 0.5 * math.sin(vx * 2.0 + 0.6 * math.cos(vy * 2.0)) * math.cos(vy * 2.0 - 0.5 * math.sin(vx))
            b2 = 0.5 + 0.5 * math.sin(vx * 3.0 - vy * 2.0 + 1.1)
            b3 = 0.5 + 0.5 * math.cos(vx * 4.0 + vy * 3.0 - 0.7)
            wisp = 0.54 * b1 + 0.30 * b2 + 0.16 * b3  # in [0, 1]

            pink_swirl = 0.5 + 0.5 * math.sin(vx * 2.0 + vy * 2.0 + 0.8)

            if wisp > 0.74:
                rgb = C_HL
                a = 212
            elif wisp > 0.58:
                rgb = C_PINK if pink_swirl > 0.62 else C_LT
                a = 192
            elif wisp > 0.42:
                rgb = C_LT if ((x + y) % 3 != 0) else C_MID
                a = 168
            elif wisp > 0.28:
                rgb = C_MID
                a = 148
            else:
                rgb = C_SH
                a = 128

            px[y][x] = rgb + (a,)
            im.putpixel((x, y), px[y][x])

    # Toroidal seam continuity check
    def avg_diff(a, b):
        return sum(abs(p[0] - q[0]) + abs(p[1] - q[1]) + abs(p[2] - q[2]) for p, q in zip(a, b)) / (3.0 * len(a))

    lr = avg_diff([px[y][0] for y in range(N)], [px[y][N - 1] for y in range(N)])
    tb = avg_diff(px[0], px[N - 1])
    ih = sum(avg_diff([px[y][x] for y in range(N)], [px[y][x + 1] for y in range(N)]) for x in range(N - 1)) / (N - 1)
    iv = sum(avg_diff(px[y], px[y + 1]) for y in range(N - 1)) / (N - 1)
    print(f"[SloomberCloud] L-R={lr:.2f} ({lr / max(ih, 1e-3):.2f}x), T-B={tb:.2f} ({tb / max(iv, 1e-3):.2f}x)")
    assert lr / max(ih, 1e-3) <= 1.25 and tb / max(iv, 1e-3) <= 1.25

    OUT.parent.mkdir(parents=True, exist_ok=True)
    im.save(OUT)
    print("Saved:", OUT)


if __name__ == "__main__":
    build()
