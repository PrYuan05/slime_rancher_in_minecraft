"""Generates a 32x16 pixel-art texture atlas for Tangle Slime's vines & tropical leaves.

Layout (32x16):
- Left 16x16 (u: 0.0..0.5): Strictly toroidal seamless twisted jungle vine stem with sunlit ridges,
  dual micro-grain midtones, cool teal-emerald crevices, and subtle woody node flecks.
- Right 16x16 (u: 0.5..1.0): Transparent alpha-cutout tropical leaf with sunlit midrib,
  branching veins, and hue-shifted deep emerald edges.
"""
import math
from pathlib import Path
from PIL import Image

OUT = Path("src/main/resources/assets/mcslime/textures/entity/slime/tangle_vine.png")


def hx(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


TR = (0, 0, 0, 0)
# Hue-shifted jungle vine ramp: warm yellow-green highlight -> rich green -> cool teal-emerald shadow
V_HL   = hx("8AD64C")
V_LT   = hx("64B842")
V_MID1 = hx("489C3C")
V_MID2 = hx("3B8A3A")
V_SH   = hx("296E38")
V_DK   = hx("1C5234")
NODE   = hx("7B6A3A")  # subtle woody vine node / thorn bud accent


def build_vine_tile():
    g = [[V_MID1] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            # Diagonal helical vine fibers (strictly 16-periodic in X and Y!)
            diag = (x * 2 + y) % 16
            wave = math.sin(2.0 * math.pi * (x + y * 0.5) / 8.0)
            ridge = math.sin(2.0 * math.pi * (x * 2 + y) / 16.0)
            if ridge > 0.72:
                c = V_HL if ((x + y) % 3 == 0) else V_LT
            elif ridge > 0.25:
                c = V_LT if wave > 0.1 else V_MID1
            elif ridge > -0.35:
                c = V_MID1 if ((x * 3 + y * 5) % 3 != 0) else V_MID2
            elif ridge > -0.75:
                c = V_SH
            else:
                c = V_DK if ((x + y) % 2 == 0) else V_SH
            # Subtle organic vine node ring at y=7..8 and tiny thorn buds
            if y == 7 and (x % 4 == 1):
                c = V_DK
            elif y == 8 and (x % 4 == 2):
                c = NODE
            g[y][x] = c
    return g


def build_leaf_tile():
    g = [[TR] * 16 for _ in range(16)]
    for y in range(16):
        # Leaf runs from stem base (y=15, x=7.5) to pointed tip (y=1, x=7.5)
        t = (15.0 - y) / 14.0  # 0 at base, 1 at tip
        if t < 0.0 or t > 1.0:
            continue
        # Graceful pointed tropical leaf width profile
        half_w = 5.6 * (math.sin(t * math.pi) ** 0.78) * (1.0 - 0.18 * t)
        for x in range(16):
            dx = x - 7.5
            adx = abs(dx)
            if adx > half_w:
                continue
            # Central sunlit midrib
            if adx < 0.85 and y >= 2:
                c = V_HL if y < 11 else V_LT
            # Lateral branching veins
            elif abs((adx * 1.4 + y) % 4.0 - 1.5) < 0.55 and adx < half_w - 0.9:
                c = V_LT if dx < 0 else V_MID1
            # Outer shaded margin
            elif adx > half_w - 1.15:
                c = V_SH if dx < 0 else V_DK
            else:
                # Left side catches sunlit highlight, right side shifts cooler emerald
                if dx < 0:
                    c = V_LT if ((x + y) % 3 == 0) else V_MID1
                else:
                    c = V_MID2 if ((x + y) % 2 == 0) else V_SH
            g[y][x] = c
    # Small petiole stem at bottom
    g[15][7] = V_SH
    g[15][8] = V_DK
    return g


def build():
    vine = build_vine_tile()
    leaf = build_leaf_tile()

    # Seam continuity audit on the 16x16 vine stem tile
    def avg_diff(a, b):
        return sum(abs(p[0] - q[0]) + abs(p[1] - q[1]) + abs(p[2] - q[2]) for p, q in zip(a, b)) / (3.0 * len(a))

    lr = avg_diff([vine[y][0] for y in range(16)], [vine[y][15] for y in range(16)])
    tb = avg_diff(vine[0], vine[15])
    ih = sum(avg_diff([vine[y][x] for y in range(16)], [vine[y][x + 1] for y in range(16)]) for x in range(15)) / 15.0
    iv = sum(avg_diff(vine[y], vine[y + 1]) for y in range(15)) / 15.0
    print(f"[TangleVine] L-R={lr:.1f} ({lr / max(ih, 1.0):.2f}x), T-B={tb:.1f} ({tb / max(iv, 1.0):.2f}x)")
    assert lr / max(ih, 1.0) <= 1.25 and tb / max(iv, 1.0) <= 1.25

    im = Image.new("RGBA", (32, 16), TR)
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), vine[y][x])
            im.putpixel((16 + x, y), leaf[y][x])

    OUT.parent.mkdir(parents=True, exist_ok=True)
    im.save(OUT)
    print("Saved:", OUT)


if __name__ == "__main__":
    build()
