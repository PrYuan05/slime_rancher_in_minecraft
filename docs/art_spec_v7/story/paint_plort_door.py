"""
Paints the SR2 plort door slab for PlortDoorRenderer (textures/block/plort_door_slab.png, 128 x 128, 16 px per block)
and its emissive layer (plort_door_slab_glow.png).

Material brief (minecraft-texture-crafter Step 0):
  1. What: the ancient plort door that seals Gordo caves and labyrinth rooms; a carved stone slab with a round seal and
     the plort diamond, which sinks into the floor when the linked statues are fed.
  2. Surface: matte, finely carved stone (soft, narrow value range, 2-4 px clusters); the diamond's core is an inset
     violet crystal (higher contrast, the only saturated part, 80 / 20 rule).
  3. Real-world: a carved limestone temple seal (Mesoamerican calendar stone: raised disc, incised rings) with an
     amethyst cabochon set in the middle.
  4. Vanilla anchor: block/chiseled_tuff (bevelled frame, carved emblem, 1 px groove + highlight) and polished_tuff
     for the slab's edges. Colours from SR2's objLabyrinthPlortDoor01 (lavender grey stone), lifted one step because
     SR2's albedo is lit brighter in-game than Minecraft's block light.

Layout (u, v in px): 5 x 5 face at (0, 0) 80 x 80; 3 x 3 face at (80, 0) 48 x 48; edge stone at (80, 48) 16 x 16;
1 x 1 face (legacy single-block doors) at (96, 48) 16 x 16. Run: python -I docs/art_spec_v7/story/paint_plort_door.py
"""
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
OUT = os.path.join(ROOT, "src/main/resources/assets/mcslime/textures/block")

def hx(s):
    return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)

# lavender stone, cool shadows -> warm-ish highlights
O = hx("#36354f")    # groove / outline
D = hx("#4d4a63")
M2 = hx("#605b74")
M = hx("#746c83")    # base
M3 = hx("#7d758c")   # micro texture
L = hx("#958aa1")
H = hx("#ada2b3")
# violet crystal core
C0 = hx("#4a3270")
C1 = hx("#6e4aa6")
C2 = hx("#9474cf")
C3 = hx("#c3b0ea")
CLEAR = (0, 0, 0, 0)


def cluster_noise(w, h, seed, palette=(M2, M, M, M3, M3, M)):
    """2-4 px clusters of near-base tones (no single-pixel speckle)."""
    rnd = random.Random(seed)
    grid = [[None] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            if grid[y][x] is None:
                c = rnd.choice(palette)
                cw, ch = rnd.choice([(2, 1), (3, 1), (2, 2), (3, 2), (4, 1)])
                for yy in range(y, min(h, y + ch)):
                    for xx in range(x, min(w, x + cw)):
                        if grid[yy][xx] is None:
                            grid[yy][xx] = c
    return grid


def paint_face(img, glow, ox, oy, n, seed):
    s = 16 * n
    g = cluster_noise(s, s, seed)
    cx = cy = (s - 1) / 2.0
    big = n >= 3
    R = s * 0.44
    d = R * 0.42 if big else 4.2
    for y in range(s):
        for x in range(s):
            c = g[y][x]
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            ang = math.degrees(math.atan2(dy, dx)) % 360   # 0 = east, 90 = south (screen space)
            lit = (-dx - dy) / (abs(dx) + abs(dy) + 1e-6)  # +1 toward top-left
            if big:
                if r < R - 2.4:   # raised disc: one step lighter
                    c = {M2: M, M: M3, M3: L}.get(c, c) if (x * 7 + y * 3) % 5 else c
                if R - 1.2 <= r < R + 0.9:
                    c = O
                elif R - 2.4 <= r < R - 1.2:
                    c = L if lit > 0.2 else (D if lit < -0.2 else M3)
                elif R + 0.9 <= r < R + 1.9 and lit < -0.1:
                    c = L   # light catching the groove's far lip
                # incised arcs on the left of the seal (SR2)
                for ra in (R * 0.80, R * 0.66):
                    if 115 <= ang <= 245 and ra - 0.6 <= r < ra + 0.6:
                        c = O
                    elif 115 <= ang <= 245 and ra + 0.6 <= r < ra + 1.6:
                        c = L
            # plort diamond
            m = abs(dx) + abs(dy)
            if d <= m < d + 1.3:
                c = O
            elif d + 1.3 <= m < d + 2.3 and big:
                c = L if dx + dy > 0 else D   # outer bevel: lit on the lower-right lip
            elif m < d:
                if m < d * 0.34:
                    core = d * 0.34 - m
                    c = C3 if (dx < 0 and dy < 0 and core > 1.2) else (C2 if dy < 0 else (C1 if core > 0.8 else C0))
                    glow[oy + y][ox + x] = c[:3] + (255,)
                elif dy < 0 and abs(dx) <= -dy:
                    c = H if -dy > abs(dx) + 1.5 else L
                elif dx < 0:
                    c = M3
                elif dy > 0 and abs(dx) <= dy:
                    c = D
                else:
                    c = M2
            # bevelled frame
            e = min(x, y, s - 1 - x, s - 1 - y)
            if e == 0:
                c = H if (x == 0 or y == 0) and not (x == s - 1 or y == s - 1) else O
            elif e == 1:
                c = L if (x == 1 or y == 1) and not (x == s - 2 or y == s - 2) else D
            img[oy + y][ox + x] = c


def main():
    W = 128
    img = [[CLEAR] * W for _ in range(W)]
    glow = [[CLEAR] * W for _ in range(W)]
    paint_face(img, glow, 0, 0, 5, 51)
    paint_face(img, glow, 80, 0, 3, 31)
    edge = cluster_noise(16, 16, 7, palette=(M2, M, M3, M, D, M3, L))
    for y in range(16):
        for x in range(16):
            img[48 + y][80 + x] = H if y == 0 else (L if y == 1 else edge[y][x])
    paint_face(img, glow, 96, 48, 1, 11)
    for name, px in (("plort_door_slab.png", img), ("plort_door_slab_glow.png", glow)):
        im = Image.new("RGBA", (W, W))
        im.putdata([p for row in px for p in row])
        path = os.path.join(OUT, name)
        im.save(path)
        print("wrote", path)


if __name__ == "__main__":
    sys.exit(main())
