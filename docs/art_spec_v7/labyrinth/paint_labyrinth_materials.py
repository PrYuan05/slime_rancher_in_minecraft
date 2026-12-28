"""Paints the M4 Grey Labyrinth material blocks: labyrinth_bronze (#705144), labyrinth_steel (#556A71)
and labyrinth_cloud (translucent pink cloud-sea puff). Deterministic; run from the repo root."""
import random
from PIL import Image

OUT = 'src/main/resources/assets/mcslime/textures/block/'

def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)

def bronze():
    # riveted bronze trim plate: two horizontal bands, bevelled edges, warm highlights, plum-brown shadows
    P = [hexc(c) for c in ('#3A2630', '#4E3436', '#5F423C', '#705144', '#7C5C4A', '#8E6C52', '#A98762')]
    rnd = random.Random(11)
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            band = 0 if y < 8 else 1
            yy = y - band * 8
            v = 3
            # grain clusters along x (cast metal streaks)
            if (x // 3 + band * 2 + (yy // 2)) % 5 == 0: v = 4
            if (x // 2 + yy * 3 + band) % 7 == 0: v = 2
            if yy == 0: v = 5          # lit top bevel
            if yy == 7: v = 1          # shadow seam
            if yy == 6: v = min(v, 2)  # cushion above the seam
            if x == 0 and 0 < yy < 7: v = max(v, 4)
            im.putpixel((x, y), P[v])
    for (rx, ry) in ((2, 2), (13, 2), (7, 10), (13, 13), (2, 13)):
        im.putpixel((rx, ry), P[6]); im.putpixel((rx + 1, ry + 1), P[1]); im.putpixel((rx + 1, ry), P[4])
    return im

def steel():
    # brushed steel panel with a recessed frame and a cross seam; blue-grey with cool shadows
    P = [hexc(c) for c in ('#2C3644', '#3C4A57', '#4A5B66', '#556A71', '#5F767B', '#6E878A', '#8BA3A2')]
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            v = 3
            if (y * 5 + x // 4) % 6 == 0: v = 4   # brushed streaks run horizontally
            if (y * 3 + x // 5) % 7 == 3: v = 2
            if y == 0 or x == 0: v = 5
            if y == 15 or x == 15: v = 1
            if y == 7: v = 1
            if y == 8: v = 5 if x not in (0, 15) else v
            im.putpixel((x, y), P[v])
    for (rx, ry) in ((2, 2), (13, 2), (2, 11), (13, 11)):
        im.putpixel((rx, ry), P[6]); im.putpixel((rx + 1, ry), P[0]); im.putpixel((rx, ry + 1), P[2])
    return im

def cloud():
    # soft pink puff, semi-transparent, lighter billows top-left, lilac undersides
    P = [hexc('#C79AD0', 170), hexc('#D9A9D8', 185), hexc('#E8BCDF', 200), hexc('#F2CDE6', 210), hexc('#FBE3F0', 220)]
    rnd = random.Random(7)
    im = Image.new('RGBA', (16, 16))
    blobs = [(rnd.uniform(0, 16), rnd.uniform(0, 16), rnd.uniform(3.0, 5.5)) for _ in range(7)]
    for y in range(16):
        for x in range(16):
            best = 0.0
            for (bx, by, r) in blobs:
                for ox in (-16, 0, 16):
                    for oy in (-16, 0, 16):
                        d = ((x - bx - ox) ** 2 + (y - by - oy) ** 2) ** 0.5 / r
                        if d < 1:
                            # light from the top-left of each billow
                            lx = (x - bx - ox) / r; ly = (y - by - oy) / r
                            best = max(best, (1 - d) * 0.6 + max(0, -lx - ly) * 0.35)
            v = 1 if best < 0.12 else 2 if best < 0.32 else 3 if best < 0.5 else 4
            if best == 0.0: v = 0 if (x + 2 * y) % 5 else 1
            im.putpixel((x, y), P[v])
    return im

if __name__ == '__main__':
    # labyrinth_bronze.png is painted by bronze_set/build_bronze_blocks.py since 2026-12-29
    steel().save(OUT + 'labyrinth_steel.png')
    cloud().save(OUT + 'labyrinth_cloud.png')
    print('painted 2 labyrinth material textures')
