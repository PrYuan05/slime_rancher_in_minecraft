"""Paints mcslime:block/chiseled_labyrinth_brick (+ _top): the keystone of the Grey Labyrinth gateway arch.

Labyrinth stone brick's lavender-grey ramp. Side: a 1 px bevelled frame (lit top-left, shaded bottom-right) round a
14 x 14 panel carved with the labyrinth's own slime, the Twin slime (SR2: a round slime split down the middle into two
halves, a little orb floating either side of it): a dome in relief, its left half standing proud (lit), its right half
sunk a step (shaded), split by a groove; two orbs in relief at the panel's upper corners; two eyes and an open mouth.
Geometry mirror-symmetric (the halves differ only in tone). The panel keeps a fine grain of two near tones so it is
never one flat colour. Top: the smooth face, the same frame and grain, no carving.
Usage: python -I paint_chiseled_labyrinth_brick.py <textures/block dir>
"""
import sys

from PIL import Image

OUT = (70, 71, 103)      # the deepest groove: cooler than the stone (toward blue)
D2 = (96, 96, 127)
D1 = (117, 113, 138)
M = (134, 130, 154)
M2 = (141, 137, 161)     # micro grain near tone
L1 = (154, 148, 174)
L2 = (170, 162, 188)
HL = (190, 180, 204)


def h(x, y):
    v = (x * 374761393 + y * 668265263) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v & 0xFFFF) / 65535.0


def panel(px):
    """Frame and grained panel."""
    for y in range(16):
        for x in range(16):
            gx = min(x, 15 - x) // 2          # grain in 2-px clusters, mirrored so the panel stays symmetric
            r = h(gx, y // 2 + (y % 2) * 7)
            px[x, y] = M2 if r < 0.24 else M
    for i in range(16):
        px[i, 0] = HL
        px[0, i] = L2
        px[i, 15] = D2
        px[15, i] = D2
    px[15, 0] = L1
    px[0, 15] = D1


def body(x, y):
    """The Twin slime: a wide dome on a flat foot, centred on x = 7.5, rows 6..13."""
    dx = abs(x - 7.5)
    if y < 6 or y > 13:
        return False
    if y < 10:
        return (dx / 5.9) ** 2 + ((y - 10.3) / 4.6) ** 2 <= 1.0
    return dx <= (5.5 if y < 13 else 4.5)


def orb(x, y):
    """Each orb is 2 x 2, the left one at x 2..3, the right one mirrored at x 12..13."""
    return 2 <= y <= 3 and (2 <= x <= 3 or 12 <= x <= 13)


def solid(x, y):
    return body(x, y) or orb(x, y)


def side():
    img = Image.new("RGB", (16, 16))
    px = img.load()
    panel(px)
    # the carved groove round every relief: deep under and to the right of it, a step darker above and left
    for y in range(1, 15):
        for x in range(1, 15):
            if solid(x, y):
                continue
            if solid(x, y - 1) or solid(x - 1, y):
                px[x, y] = OUT
            elif solid(x, y + 1) or solid(x + 1, y):
                px[x, y] = D2
    # the reliefs: the proud left half (and the orbs) lit, the sunk right half a step down; rims lit top-left
    for y in range(1, 15):
        for x in range(1, 15):
            if not solid(x, y):
                continue
            proud = x <= 7 or orb(x, y)
            if not solid(x, y - 1) or not solid(x - 1, y):
                c = HL if proud else L1
            elif not solid(x, y + 1) or not solid(x + 1, y):
                c = D1 if proud else D2
            else:
                c = L1 if proud else M
            px[x, y] = c
    # the split: where the sunk half meets the proud one, a lit lip on the proud side at the crown
    px[7, 6] = HL
    px[8, 6] = L1
    # eyes: 1 x 2 deep pits, a lit glint over each
    for ex in (5, 10):
        px[ex, 9] = OUT
        px[ex, 10] = OUT
    px[5, 8] = HL
    px[10, 8] = L2
    # the open mouth: a wide dark grin, the tongue a step lighter inside it
    for x in range(6, 10):
        px[x, 11] = OUT
    px[6, 12] = D2
    px[7, 12] = D1
    px[8, 12] = D1
    px[9, 12] = D2
    return img.convert("RGBA")


def top():
    img = Image.new("RGB", (16, 16))
    panel(img.load())
    return img.convert("RGBA")


def main(out_dir):
    side().save(f"{out_dir}/chiseled_labyrinth_brick.png")
    top().save(f"{out_dir}/chiseled_labyrinth_brick_top.png")


if __name__ == "__main__":
    main(sys.argv[1])
