"""Paints mcslime:block/chiseled_labyrinth_brick (+ _top): the keystone of the Grey Labyrinth gateway arch.

Labyrinth stone brick's lavender-grey ramp. Side: a 1 px bevelled frame (lit top-left, shaded bottom-right) round a
14 x 14 panel carved with a slime's face (the labyrinth's slimes), mirror-symmetric; the panel keeps a fine grain
of two near tones so it is never one flat colour. Top: the smooth face, the same frame and grain, no carving.
Usage: python -I paint_chiseled_labyrinth_brick.py <textures/block dir>
"""
import sys

from PIL import Image

OUT = (76, 78, 108)      # the deepest groove: cooler than the stone (toward blue)
D2 = (99, 100, 129)
D1 = (120, 116, 139)
M = (134, 130, 154)
M2 = (141, 137, 161)     # micro grain near tone
M3 = M2                  # (one near tone is enough)
L1 = (152, 146, 172)
L2 = (168, 160, 186)
HL = (186, 176, 201)


def h(x, y):
    v = (x * 374761393 + y * 668265263) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v & 0xFFFF) / 65535.0


def panel(px):
    """Frame and grained panel."""
    for y in range(16):
        for x in range(16):
            # grain in 2-px clusters, mirrored so the panel stays symmetric
            gx = min(x, 15 - x) // 2
            r = h(gx, y // 2 + (y % 2) * 7)
            px[x, y] = M2 if r < 0.22 else M3 if r > 0.80 else M
    for i in range(16):
        px[i, 0] = HL
        px[0, i] = L2
        px[i, 15] = D2
        px[15, i] = D2
    px[0, 0] = HL
    px[15, 0] = L1
    px[0, 15] = D1


def body(x, y):
    """The slime's silhouette: a dome over a flat foot, centred on x = 7.5."""
    dx = abs(x - 7.5)
    if y > 12 or y < 3:
        return False
    if y < 9:
        return (dx / 5.6) ** 2 + ((y - 9) / 5.6) ** 2 <= 1.0
    if y == 12:
        return dx <= 4.5
    return dx <= 5.5


def side():
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    panel(px)
    for y in range(1, 15):
        for x in range(1, 15):
            if body(x, y):
                px[x, y] = L1
                if not body(x, y - 1) or (x < 8 and not body(x - 1, y)):
                    px[x, y] = HL if y < 9 else L2          # its lit rim, top and left
                elif not body(x, y + 1) or (x >= 8 and not body(x + 1, y)):
                    px[x, y] = D1                           # its shaded rim, below and right
            elif body(x, y + 1) or body(x + 1, y) or body(x - 1, y) or body(x, y - 1):
                below = body(x, y - 1)                      # the carved groove round it: deep under and right
                px[x, y] = OUT if below or (x > 7 and body(x - 1, y)) else D2
    for x, y, c in ((5, 7, OUT), (5, 8, OUT), (10, 7, OUT), (10, 8, OUT), (5, 6, L2), (10, 6, L2),
                    (6, 10, D2), (7, 10, D2), (8, 10, D2), (9, 10, D2), (5, 9, D2), (10, 9, D2)):
        px[x, y] = c + (255,) if len(c) == 3 else c
    for y in range(16):
        for x in range(16):
            c = px[x, y]
            px[x, y] = c if len(c) == 4 else c + (255,)
    return img


def top():
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    panel(px)
    for y in range(16):
        for x in range(16):
            c = px[x, y]
            px[x, y] = c if len(c) == 4 else c + (255,)
    return img


def main(out_dir):
    side().save(f"{out_dir}/chiseled_labyrinth_brick.png")
    top().save(f"{out_dir}/chiseled_labyrinth_brick_top.png")


if __name__ == "__main__":
    main(sys.argv[1])
