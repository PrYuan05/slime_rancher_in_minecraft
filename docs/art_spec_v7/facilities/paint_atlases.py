"""Builds the two facility atlases used by the code-drawn ranch buildings (Blockbench-style per-face textures).

Layout (both atlases): 8 x 4 regions, one block of texture per region (16 art pixels):
  row 0 = SIDE texture of each material, row 1 = the TOP texture of the same material (region + 8), row 2 = extras.
  incinerator_atlas.png (64 px per region, 16 px art drawn x4; CORE / DOME / FLAME keep their original 64 px art)
    0 WHITE 1 BLUE 2 CORE 3 DOME 4 FLAME 5 EMBER 6 CURB 7 PLATE | 8..15 their tops | 16 LIME lamp 17 ASH
  ranch_atlas.png (16 px per region)
    0 WHITE 1 BLUE 2 LAMP 3 WOOD 4 STRAW 5 STONE 6 SCREEN 7 NAVY | 8..15 their tops
The renderers map every face at 16 texels per block (IncineratorRenderer.dq), so side textures tile across whole
blocks and tops line up with the sides they meet. Run from the repo root:  python3 docs/art_spec_v7/facilities/paint_atlases.py
"""
import random
from PIL import Image

TEX = 'src/main/resources/assets/mcslime/textures/block/'

def hx(s):
    s = s.lstrip('#'); return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)

WHITE = [hx(c) for c in ('F6F6F0', 'EAEDF1', 'E0E5EC', 'CED5E2', 'B6BFD2', '969CAA')]
BLUE = [hx(c) for c in ('7EB2E4', '5C8ED4', '406CBE', '3A62B2', '2E4A98', '26347A')]
NAVY = [hx(c) for c in ('546896', '3C4E7A', '2A365E', '263056', '1E2646', '161A36')]
STONE = [hx(c) for c in ('C4C3BD', 'B4B3AF', 'A3A3A1', '989999', '85878B', '6F7177', '5A5C63')]
MOSS = [hx(c) for c in ('8FB05A', '6E8C4A', '557038')]
WOOD = [hx(c) for c in ('C29056', 'A87242', '8C5A36', '7E5030', '643C28', '482A22')]
STRAW = [hx(c) for c in ('FCE69C', 'F2D070', 'E2B64E', 'CC963A', 'AA702E', '8A5A26')]
LIME = [hx(c) for c in ('F4FFD0', 'D6FF8A', 'A8F04A', '7CD030', '58A828')]
ASH = [hx(c) for c in ('DCDAD5', 'C6C4BF', 'AEACA8', '96938F', '7C7975', '625F5C')]


def canvas(c):
    return [[c] * 16 for _ in range(16)]


def put(g, x, y, c):
    g[y % 16][x % 16] = c


def blob(g, rnd, cx, cy, size, col, hl=None, sh=None):
    """A 2..6 px cluster (wraps at the edges); optional 1 px highlight top-left and shadow bottom-right."""
    pts = {(cx, cy)}
    while len(pts) < size:
        x, y = rnd.choice(sorted(pts))
        dx, dy = rnd.choice(((1, 0), (-1, 0), (0, 1), (0, -1)))
        pts.add((x + dx, y + dy))
    for x, y in pts:
        put(g, x, y, col)
    if hl:
        x, y = min(pts, key=lambda p: p[0] + p[1]); put(g, x, y, hl)
    if sh:
        for x, y in pts:
            if (x + 1, y) not in pts and (x, y + 1) not in pts:
                if g[(y + 1) % 16][(x + 1) % 16] not in (col, hl): put(g, x + 1, y + 1, sh)
    return pts


def to_img(g):
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), g[y][x])
    return im


def metal_top(pal, seed, rivets=False):
    """Seamless brushed panel seen from above: soft mid-tone clusters, a few lit flecks with their shadow."""
    rnd = random.Random(seed)
    g = canvas(pal[1] if pal is WHITE else pal[2])
    base = g[0][0]
    for _ in range(7):
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), rnd.randint(3, 5), pal[2] if base == pal[1] else pal[3])
    for _ in range(4):
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), rnd.randint(2, 3), pal[0] if base == pal[1] else pal[1], sh=pal[3] if base == pal[1] else pal[4])
    if rivets:
        for x, y in ((3, 3), (11, 11)):
            put(g, x, y, pal[0]); put(g, x + 1, y, pal[1]); put(g, x, y + 1, pal[1]); put(g, x + 1, y + 1, pal[4])
    return g


def curb_side():
    """Curb face read from the top edge down: lit edge, white panel, blue band, dark vent (rows 0-8 show on the
    0.52-block curb), then more panel below for taller faces."""
    g = canvas(WHITE[1])
    for x in range(16):
        put(g, x, 0, WHITE[0])
        for y in (1, 2, 3):
            put(g, x, y, WHITE[1] if (x + y) % 7 else WHITE[2])
        put(g, x, 4, WHITE[3])
        put(g, x, 5, BLUE[1]); put(g, x, 6, BLUE[2])
        put(g, x, 7, NAVY[4] if x % 4 else NAVY[2]); put(g, x, 8, NAVY[5] if x % 4 else NAVY[3])
        put(g, x, 9, BLUE[4])
        for y in range(10, 16):
            put(g, x, y, WHITE[1] if (x * 3 + y) % 9 else WHITE[2])
        put(g, x, 15, WHITE[3])
    return g


def plate_side():
    """Warning plate decal for one curb block: framed white plate with a blue warning triangle in rows 0-8."""
    g = curb_side()
    for y in range(0, 9):
        for x in range(2, 14):
            put(g, x, y, WHITE[0] if y in (0,) else WHITE[1])
    for x in range(2, 14):
        put(g, x, 0, BLUE[4]); put(g, x, 8, BLUE[5])
    for y in range(0, 9):
        put(g, 2, y, BLUE[4]); put(g, 13, y, BLUE[5])
    # triangle (rows 2..7), apex at x 7-8
    rows = {2: (7, 8), 3: (6, 9), 4: (6, 9), 5: (5, 10), 6: (5, 10), 7: (4, 11)}
    for y, (a, b) in rows.items():
        for x in range(a, b + 1):
            edge = x in (a, b) or y == 7
            put(g, x, y, BLUE[3] if edge else WHITE[0])
    put(g, 7, 4, BLUE[4]); put(g, 8, 4, BLUE[4]); put(g, 7, 5, BLUE[4]); put(g, 8, 5, BLUE[4]); put(g, 7, 6, BLUE[2]); put(g, 8, 6, BLUE[2])
    return g


def curb_top():
    """White top of the curb strip (the 0.26-block strip shows rows ~6-10): lit outer edge, soft inner edge."""
    g = metal_top(WHITE, 61)
    for x in range(16):
        put(g, x, 6, WHITE[0]); put(g, x, 10, WHITE[3])
    return g


def stone_top():
    """Pond rim stones from above: rounded pale tops packed with dark joints, a few moss flecks (wet rim)."""
    rnd = random.Random(7)
    g = canvas(STONE[5])
    centres = [(2, 2), (8, 1), (13, 4), (4, 8), (10, 8), (1, 13), (7, 13), (13, 12)]
    for cx, cy in centres:
        r = rnd.choice((2, 3))
        for y in range(-r, r + 1):
            for x in range(-r, r + 1):
                if x * x + y * y <= r * r + 1:
                    d = x + y
                    put(g, cx + x, cy + y, STONE[1] if d < -1 else (STONE[2] if d < 2 else STONE[3]))
        put(g, cx - 1, cy - 1, STONE[0])
        put(g, cx + r - 1, cy + r - 1, STONE[4])
    for _ in range(5):
        x, y = rnd.randrange(16), rnd.randrange(16)
        if g[y][x] == STONE[5]:
            put(g, x, y, MOSS[1]); put(g, x + 1, y, MOSS[2])
    return g


def wood_top():
    """Log end grain: rings around the middle, bark rim."""
    g = canvas(WOOD[1])
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            ring = int(d) % 3
            c = WOOD[0] if ring == 0 else (WOOD[1] if ring == 1 else WOOD[2])
            if d > 6.8: c = WOOD[4] if (x + y) % 3 else WOOD[5]
            put(g, x, y, c)
    return g


def straw_top():
    """A nest seen from above: woven straw rings, a slightly darker hollow in the middle."""
    g = canvas(STRAW[2])
    rnd = random.Random(5)
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            band = (int(d * 1.3) + (x * 3 + y) // 5) % 4
            c = (STRAW[1], STRAW[2], STRAW[2], STRAW[3])[band]
            if d < 2.6: c = STRAW[3] if (x + y) % 2 else STRAW[4]
            put(g, x, y, c)
    for _ in range(10):
        x, y = rnd.randrange(16), rnd.randrange(16)
        put(g, x, y, STRAW[0])
    return g


def lime_strip():
    g = canvas(LIME[2])
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5)
            c = LIME[0] if d < 1 else (LIME[1] if d < 3 else (LIME[2] if d < 5.5 else LIME[3]))
            if y % 8 == 7 and d >= 1: c = LIME[3] if d < 5.5 else LIME[4]
            put(g, x, y, c)
    return g


def ash_top():
    rnd = random.Random(23)
    g = canvas(ASH[2])
    for _ in range(9):
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), rnd.randint(3, 6), ASH[3])
    for _ in range(7):
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), rnd.randint(2, 4), ASH[1], hl=ASH[0], sh=ASH[4])
    for _ in range(4):
        x, y = rnd.randrange(16), rnd.randrange(16); put(g, x, y, ASH[5])
    return g


def region(img, r, size):
    return img.crop(((r % 4) * size, (r // 4) * size, (r % 4) * size + size, (r // 4) * size + size))


def place(atlas, r, im, size):
    atlas.paste(im if im.size[0] == size else im.resize((size, size), Image.NEAREST), ((r % 8) * size, (r // 8) * size))


def build():
    old_inc = Image.open('docs/art_spec_v7/facilities/src/incinerator_atlas_v1.png').convert('RGBA')
    old_r = Image.open('docs/art_spec_v7/facilities/src/ranch_atlas_v1.png').convert('RGBA')

    inc = Image.new('RGBA', (512, 256), (0, 0, 0, 0))
    S = 64
    for r in (0, 1, 2, 3, 4, 5):                      # white, blue, core, dome, flame, embers: original art
        place(inc, r, region(old_inc, r, S), S)
    place(inc, 6, to_img(curb_side()), S)
    place(inc, 7, to_img(plate_side()), S)
    place(inc, 8, to_img(metal_top(WHITE, 11)), S)    # tops
    place(inc, 9, to_img(metal_top(BLUE, 12, rivets=True)), S)
    place(inc, 10, region(old_inc, 2, S).resize((16, 16), Image.BOX).resize((S, S), Image.NEAREST), S)
    place(inc, 11, region(old_inc, 3, S), S)
    place(inc, 12, region(old_inc, 4, S), S)
    place(inc, 13, region(old_inc, 5, S), S)
    place(inc, 14, to_img(curb_top()), S)
    place(inc, 15, to_img(metal_top(WHITE, 13)), S)
    place(inc, 16, to_img(lime_strip()), S)
    place(inc, 17, to_img(ash_top()), S)
    inc.save(TEX + 'incinerator_atlas.png')

    ra = Image.new('RGBA', (128, 64), (0, 0, 0, 0))
    for r in range(8):                                # sides: original 16 px art
        place(ra, r, region(old_r, r, 16), 16)
    place(ra, 8, to_img(metal_top(WHITE, 21)), 16)
    place(ra, 9, to_img(metal_top(BLUE, 22, rivets=True)), 16)
    place(ra, 10, region(old_r, 2, 16), 16)
    place(ra, 11, to_img(wood_top()), 16)
    place(ra, 12, to_img(straw_top()), 16)
    place(ra, 13, to_img(stone_top()), 16)
    place(ra, 14, to_img(metal_top(NAVY, 24)), 16)
    place(ra, 15, to_img(metal_top(NAVY, 25, rivets=True)), 16)
    ra.save(TEX + 'ranch_atlas.png')


if __name__ == '__main__':
    build()
