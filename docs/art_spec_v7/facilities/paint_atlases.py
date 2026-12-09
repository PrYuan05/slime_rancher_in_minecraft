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
STONE = [hx(c) for c in ('B8C8D8', 'A2B5CA', '8B9FB8', '7C90AC', '647796', '4A5C7E', '344262')]
MOSS = [hx(c) for c in ('7AA860', '5B884C', '43683E')]
AQUA_WET = [hx(c) for c in ('74C6C8', '52A6AE', '3A7E8A')]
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


def _load_vanilla_tile(name):
    """Load a 16x16 Vanilla Minecraft 26.3 block texture directly from the local Gradle client JAR cache."""
    import glob, io, os, zipfile
    jar_entry = f"assets/minecraft/textures/block/{name}"
    for pattern in ("~/.gradle/**/minecraft-client-26.3*.jar", "~/.gradle/**/*client*.jar"):
        for p in glob.glob(os.path.expanduser(pattern), recursive=True):
            try:
                with zipfile.ZipFile(p) as z:
                    if jar_entry in z.namelist():
                        im = Image.open(io.BytesIO(z.read(jar_entry))).convert('RGBA')
                        return [[im.getpixel((x, y)) for x in range(16)] for y in range(16)]
            except Exception:
                pass
    raise FileNotFoundError(f"Could not find {jar_entry} in local Gradle cache")


# Three slate variants (使用者 2026-12-10：「不要每塊石頭都一樣，現在材質很重複」)：CorralZoneRenderer 每塊石頭依 hash
# 選一款並位移 UV。(seed, 亮斑數, 暗斑數, 裂紋)
STONE_VARIANTS = (
    (61, 9, 7, ((2, 4, ((1, 0), (1, 0), (1, 1), (1, 0))), (10, 11, ((1, 0), (0, 1), (1, 0), (1, 0), (1, 1))))),
    (63, 12, 5, ((5, 8, ((1, 0), (1, 1), (1, 0), (1, 0), (0, 1), (1, 0))),)),          # 較平整、亮面多
    (91, 6, 10, ((1, 13, ((1, 0), (1, -1), (1, 0))), (8, 2, ((1, 0), (1, 1), (1, 0), (1, 1))), (12, 7, ((0, 1), (1, 0), (1, 1))))),  # 風化、暗斑多
)


# Slate ramp (texture-crafter audit 2026-12-10): base 218°; light end warmer (208°), cracks cooler (238°);
# two near-base sub-tones (ΔLum ≈ 0.03) break up the base so no colour covers more than half the tile.
SLATE = [hx(c) for c in ('98AABA', '7C90AC', '6C7F9C', '647796', '5C6E8E', '485680', '36386A')]
#                         lip       light     sub-lt    base      sub-dk    dark      crack


def stone_top(variant=0):
    """Pond rim top: SR2 slate-blue flagstone (使用者 2026-12-10 選「SR2 藍灰大石板」，取代 12/6 的原版鵝卵石).
    Flat matte slab: narrow value span, 2..5 px clusters, a few hairline cracks; wraps on both axes."""
    seed, n_lt, n_dk, cracks = STONE_VARIANTS[variant]
    rnd = random.Random(seed)
    g = canvas(SLATE[3])
    for _ in range(11):                                # micro sub-tones first (grain), then structure on top
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), rnd.randint(3, 6), SLATE[2])
    for _ in range(11):
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), rnd.randint(3, 6), SLATE[4])
    for _ in range(n_lt):
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), rnd.randint(3, 5), SLATE[1])
    for _ in range(n_dk):
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), rnd.randint(2, 4), SLATE[5])
    for _ in range(4):
        blob(g, rnd, rnd.randrange(16), rnd.randrange(16), 2, SLATE[0])
    for sx, sy, steps in cracks:
        x, y = sx, sy                                  # hairline cracks (darkest step) with a lit lip above
        for dx, dy in steps:
            put(g, x, y, SLATE[6]); put(g, x, y - 1, SLATE[1])
            x, y = x + dx, y + dy
    return g


def stone_side():
    """Pond rim side: the same slate tile as the top. CorralZoneRenderer.obox unfolds the top's UV over each stone's
    bevel (R_STONE), so the edges must match exactly (seam audit: crease 0); game shading darkens the sides."""
    return stone_top()


def pump_drum():
    """Region 21: the pond pump's horizontal blue drum. CorralZoneRenderer.xCylinder maps u along the drum's axis and
    v around it (continuous, seam underneath), so the metal sheen runs as long 1 px lines parallel to the axis
    (anisotropic sheen) and the tile wraps top-to-bottom."""
    g = canvas(BLUE[2])
    rows = {0: BLUE[3], 1: BLUE[2], 2: BLUE[1], 3: BLUE[0], 4: BLUE[1], 5: BLUE[2], 6: BLUE[2], 7: BLUE[3],
            8: BLUE[2], 9: BLUE[2], 10: BLUE[3], 11: BLUE[4], 12: BLUE[5], 13: BLUE[4], 14: BLUE[3], 15: BLUE[2]}
    for y, c in rows.items():
        for x in range(16):
            g[y][x] = c
    for x0, y, ln, c in ((2, 3, 4, BLUE[1]), (10, 3, 3, BLUE[1]), (5, 6, 5, BLUE[1]), (12, 8, 3, BLUE[3]),
                         (1, 9, 4, BLUE[3]), (7, 13, 5, BLUE[4]), (13, 1, 3, BLUE[1]), (3, 11, 3, BLUE[2]),
                         (11, 11, 4, BLUE[4]), (9, 5, 3, BLUE[1]), (0, 14, 4, BLUE[2]), (6, 0, 4, BLUE[2]),
                         (14, 7, 3, BLUE[3])):
        for k in range(ln):
            put(g, x0 + k, y, c)                       # broken sheen / shadow streaks (3..5 px, along the axis)
    return g


def lilypad_tile():
    """Region 16: SR2 floating pond lily pad (transparent cutout, hue-shifted warm sunlit veins to cool teal rim)."""
    TR = (0, 0, 0, 0)
    L_HL = hx('98D86C')
    L_LT = hx('6EC05C')
    L_MID = hx('4FA458')
    L_SUB = hx('3F8F52')
    L_SH = hx('2C6F4C')
    L_DK = hx('1F5242')
    g = canvas(TR)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            d = (dx * dx + dy * dy) ** 0.5
            if d > 6.6:
                continue
            # V-shaped notch on the lower-right side
            if dx > 0.5 and abs(dy - dx * 0.35) < 1.35:
                continue
            if d > 5.7:
                c = L_LT if (dx + dy) < -2.0 else (L_SH if (dx + dy) > 1.5 else L_SUB)
            elif d < 1.6:
                c = L_HL
            else:
                # Radial leaf veins + micro-grain clusters
                vein = (abs(dx) < 0.7 and dy < 0) or (abs(dy) < 0.7 and dx < 0) or (abs(dx - dy) < 0.9 and dx < 0)
                if vein and d < 5.3:
                    c = L_HL if (dx + dy) < -1.5 else L_LT
                elif (dx + dy) < -2.0:
                    c = L_LT
                elif (dx + dy) > 2.2:
                    c = L_SH if d > 4.2 else L_SUB
                else:
                    c = L_MID if ((x + y * 2) % 3 != 0) else L_SUB
            g[y][x] = c
    # Deep notch accent pixels
    for x, y in ((9, 8), (10, 9), (11, 9)):
        if g[y][x] != TR:
            g[y][x] = L_DK
    return g


def turf_bed_tile():
    """Region 17: Organic feathered coop bedding / mossy-straw soil patch so Spring Grass roots naturally on non-grass floors."""
    TR = (0, 0, 0, 0)
    # Warm straw wisps + muted olive-sage moss + soft earthy mulch (hue-shifted, low-medium saturation)
    ST_HL = hx('E6CC7E')
    ST_MD = hx('CCA858')
    SOIL_LT = hx('9A7E54')
    SOIL_MD = hx('7E6644')
    SOIL_DK = hx('624E36')
    SAGE_LT = hx('86A056')
    SAGE_MD = hx('688446')
    g = canvas(TR)
    rnd = random.Random(42)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            d = (dx * dx + dy * dy) ** 0.5
            # Ragged organic silhouette radius (no square edge!)
            wobble = 1.3 * ((x * 7 + y * 13) % 5 - 2) / 2.0
            if d + wobble > 6.4:
                continue
            if d > 4.9 and (x * 5 + y * 3) % 3 == 0:
                continue  # feathered pixel fringe
            r = rnd.random()
            if d < 3.6:
                c = SOIL_MD if r < 0.45 else (SAGE_MD if r < 0.72 else SOIL_LT)
            else:
                c = ST_MD if r < 0.36 else (SAGE_LT if r < 0.64 else (SOIL_LT if r < 0.86 else ST_HL))
            if dx + dy > 3.2 and c in (SOIL_MD, SOIL_LT):
                c = SOIL_DK
            g[y][x] = c
    # Small straw wisps radiating slightly (2-3 px clusters)
    for sx, sy, dx, dy in ((3, 6, 1, 0), (10, 5, 1, 1), (6, 11, 1, 0), (11, 10, 0, 1)):
        for k in range(3):
            px, py = sx + dx * k, sy + dy * k
            if 1 <= px <= 14 and 1 <= py <= 14 and g[py][px] != TR:
                g[py][px] = ST_HL if k == 0 else ST_MD
    return g


def pond_slime_stone_tile():
    """Region 18: Submerged SR2 smiling slime stone medallion carved in Vanilla stone tones (circular alpha cutout)."""
    TR = (0, 0, 0, 0)
    V_ST = STONE                                       # same slate as the SR2 rim (was vanilla stone grey)
    g = canvas(TR)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            d = (dx * dx + dy * dy) ** 0.5
            if d > 7.25:
                continue
            elif d > 6.1:
                g[y][x] = V_ST[1] if (dx + dy) < 0 else V_ST[5]
            else:
                if (dx + dy) < -3.0:
                    c = V_ST[1]
                elif (dx + dy) > 3.0:
                    c = V_ST[4]
                else:
                    c = V_ST[2] if ((x + y) % 2 == 0) else V_ST[3]
                g[y][x] = c
    # Carved smiling slime face (two round eyes + wide smile)
    for x, y in ((4, 6), (5, 6), (4, 7), (5, 7), (10, 6), (11, 6), (10, 7), (11, 7)):
        g[y][x] = V_ST[6]
    for x, y in ((5, 10), (6, 11), (7, 11), (8, 11), (9, 11), (10, 10), (6, 10), (7, 10), (8, 10), (9, 10)):
        g[y][x] = V_ST[6]
    # Lower rim highlight under carved eyes/mouth for authentic stone relief depth
    for x, y in ((4, 8), (5, 8), (10, 8), (11, 8), (6, 12), (7, 12), (8, 12), (9, 12)):
        g[y][x] = V_ST[1]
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


LEAF = [hx(c) for c in ('E0904C', 'C8643C', 'A84A34', '86362E', '642A2C')]   # dry red-brown leaves (warm lit -> cool dark)


def leaf_litter():
    """Region 22: SR2 coop nest's ring of fallen red-brown leaves (fandom_SR2CoopDefault.jpg), transparent between
    the leaves. Each leaf is a 3..5 px cluster: lit tip (top-left), mid body, darker stem side (bottom-right)."""
    TR = (0, 0, 0, 0)
    g = canvas(TR)
    rnd = random.Random(22)
    leaves = ((2, 2), (9, 1), (13, 5), (5, 6), (1, 10), (10, 9), (6, 13), (13, 13), (3, 15), (15, 1))
    for cx, cy in leaves:
        shade = rnd.choice((0, 1, 1, 2))
        dx, dy = rnd.choice(((1, 0), (0, 1), (1, 1), (1, -1)))
        pts = [(cx, cy), (cx + dx, cy + dy), (cx + 2 * dx, cy + 2 * dy), (cx + dx - dy, cy + dy + dx)]
        if rnd.random() < 0.5:
            pts.append((cx + 3 * dx, cy + 3 * dy))
        for k, (x, y) in enumerate(pts):
            col = LEAF[shade] if k == 0 else LEAF[min(4, shade + 1 + (k >= 3))]
            put(g, x, y, col)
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
    """The incinerator floor's ash layer: the same gravel-style tile as the ash_layer block (textures/block/ash_layer_top.png)."""
    im = Image.open(TEX + 'ash_layer_top.png').convert('RGBA')
    return [[im.getpixel((x, y)) for x in range(16)] for y in range(16)]


def region(img, r, size):
    return img.crop(((r % 4) * size, (r // 4) * size, (r % 4) * size + size, (r // 4) * size + size))


def place(atlas, r, im, size):
    atlas.paste(im if im.size[0] == size else im.resize((size, size), Image.NEAREST), ((r % 8) * size, (r // 8) * size))


def wood_side():
    """Seamless toroidal vertical log bark (zero L-R wrap seam on cylindrical coop nest)."""
    g = canvas(WOOD[3])
    # Periodic bark ridges repeating cleanly across x = 0..15
    ridge = [3, 2, 1, 2, 4, 3, 2, 1, 3, 4, 2, 1, 2, 3, 4, 2]
    for y in range(16):
        for x in range(16):
            # Subtle periodic bark grain drift along y
            rx = (x + ((y // 5) % 2 if x % 4 == 0 else 0)) % 16
            idx = ridge[rx]
            if (x * 5 + y * 3) % 11 == 0 and idx > 0:
                idx -= 1
            elif (x * 7 + y * 2) % 13 == 0 and idx < 5:
                idx += 1
            g[y][x] = WOOD[idx]
    return g


def audit_atlas_seams(ra):
    """Mandatory 3D seam & cross-face continuity audit (relative to each tile's own interior contrast) + 3D unfold visual sheet."""
    def get_tile(idx):
        r, c = divmod(idx, 8)
        return [[ra.getpixel((c * 16 + x, r * 16 + y)) for x in range(16)] for y in range(16)]

    def avg_rgb_diff(a, b):
        return sum(abs(p[0] - q[0]) + abs(p[1] - q[1]) + abs(p[2] - q[2]) for p, q in zip(a, b)) / (3.0 * len(a))

    def inner_avg(tile):
        ih = sum(avg_rgb_diff([tile[y][x] for y in range(16)], [tile[y][x + 1] for y in range(16)]) for x in range(15)) / 15.0
        iv = sum(avg_rgb_diff(tile[y], tile[y + 1]) for y in range(15)) / 15.0
        return max(ih, 1.0), max(iv, 1.0)

    pairs = [("white", 0, 8), ("blue", 1, 9), ("wood", 3, 11), ("straw", 4, 12), ("stone", 5, 13)]
    print("[SeamAudit] Material | Side L-R (ratio) | Top L-R (ratio) | Top<->Side Crease (0=exact)")
    for name, s_i, t_i in pairs:
        s, t = get_tile(s_i), get_tile(t_i)
        s_ih, s_iv = inner_avg(s)
        t_ih, t_iv = inner_avg(t)
        slr = avg_rgb_diff([s[y][0] for y in range(16)], [s[y][15] for y in range(16)])
        tlr = avg_rgb_diff([t[y][0] for y in range(16)], [t[y][15] for y in range(16)])
        # Unfolded cube-net check: Top face crease rows (y=0, y=15) vs Side face top crease (y=0, y=15)
        c_top = avg_rgb_diff(t[0], s[0])
        c_bot = avg_rgb_diff(t[15], s[15])
        c_left = avg_rgb_diff([t[y][0] for y in range(16)], [s[y][0] for y in range(16)])
        c_right = avg_rgb_diff([t[y][15] for y in range(16)], [s[y][15] for y in range(16)])
        crease = max(c_top, c_bot, c_left, c_right)
        print(f"[SeamAudit] {name:8s} | {slr:5.1f} ({slr / s_ih:4.2f}x)    | {tlr:5.1f} ({tlr / t_ih:4.2f}x)   | max={crease:5.1f} (T={c_top:.1f} B={c_bot:.1f} L={c_left:.1f} R={c_right:.1f})")
        if name == "stone":
            assert slr / s_ih <= 1.25 and tlr / t_ih <= 1.25, f"Stone L-R wrap ratio too high: {slr / s_ih:.2f}, {tlr / t_ih:.2f}"
            assert crease <= 5.0, f"Stone Top<->Side unfolded crease mismatch: {crease:.1f}"
    for r in (19, 20):                                 # slate variants B / C: one region for top and sides, so only the wrap matters
        t = get_tile(r)
        ih, iv = inner_avg(t)
        lr = avg_rgb_diff([t[y][0] for y in range(16)], [t[y][15] for y in range(16)]) / ih
        tb = avg_rgb_diff(t[0], t[15]) / iv
        print(f"[SeamAudit] slate r{r} | wrap L-R {lr:4.2f}x | T-B {tb:4.2f}x")
        assert lr <= 1.25 and tb <= 1.25, f"Slate variant {r} wrap seam too high: {lr:.2f}, {tb:.2f}"

    # Build visual 3D seam audit sheet (4x nearest-neighbor zoom):
    # Left = 3x3 tiled stone_top, Center = 3x3 tiled stone_side, Right = Unfolded 3D Box Cross (Top + 4 attached Sides)
    st_top = ra.crop((5 * 16, 1 * 16, 6 * 16, 2 * 16))
    st_side = ra.crop((5 * 16, 0 * 16, 6 * 16, 1 * 16))
    Z = 4
    block = 48 * Z
    pad = 16
    sheet = Image.new("RGBA", (block * 3 + pad * 4, block + pad * 2), (24, 28, 36, 255))

    # Panel 1: 3x3 stone_top
    p1 = Image.new("RGBA", (48, 48))
    for gy in range(3):
        for gx in range(3):
            p1.paste(st_top, (gx * 16, gy * 16))
    sheet.paste(p1.resize((block, block), Image.NEAREST), (pad, pad))

    # Panel 2: 3x3 stone_side
    p2 = Image.new("RGBA", (48, 48))
    for gy in range(3):
        for gx in range(3):
            p2.paste(st_side, (gx * 16, gy * 16))
    sheet.paste(p2.resize((block, block), Image.NEAREST), (pad * 2 + block, pad))

    # Panel 3: Unfolded 3D Cube Net (Top at center, Bottom/Top/Left/Right sides attached along exact 90-deg creases)
    p3 = Image.new("RGBA", (48, 48), (18, 22, 30, 255))
    p3.paste(st_top, (16, 16))
    p3.paste(st_side, (16, 32))                                    # South side unfolding downward from Top bottom
    p3.paste(st_side.transpose(Image.FLIP_TOP_BOTTOM), (16, 0))    # North side unfolding upward from Top top
    p3.paste(st_side.transpose(Image.ROTATE_90), (0, 16))          # West side unfolding left from Top left
    p3.paste(st_side.transpose(Image.ROTATE_270), (32, 16))        # East side unfolding right from Top right
    sheet.paste(p3.resize((block, block), Image.NEAREST), (pad * 3 + block * 2, pad))
    sheet.save('docs/art_spec_v7/facilities/seam_audit_sheet.png')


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
    place(ra, 3, to_img(wood_side()), 16)             # seamless horizontal-wrapping bark for wooden coop nest
    place(ra, 5, to_img(stone_side()), 16)            # SR2 slate pond stone side
    place(ra, 8, to_img(metal_top(WHITE, 21)), 16)
    place(ra, 9, to_img(metal_top(BLUE, 22, rivets=True)), 16)
    place(ra, 10, region(old_r, 2, 16), 16)
    place(ra, 11, to_img(wood_top()), 16)
    place(ra, 12, to_img(straw_top()), 16)
    place(ra, 13, to_img(stone_top()), 16)
    place(ra, 14, to_img(metal_top(NAVY, 24)), 16)
    place(ra, 15, to_img(metal_top(NAVY, 25, rivets=True)), 16)
    # Row 2 extras: lily pad, organic coop bedding turf patch, submerged smiling slime stone medallion
    place(ra, 16, to_img(lilypad_tile()), 16)
    place(ra, 17, to_img(turf_bed_tile()), 16)
    place(ra, 18, to_img(pond_slime_stone_tile()), 16)
    place(ra, 19, to_img(stone_top(1)), 16)           # slate variant B (side = top, same region)
    place(ra, 20, to_img(stone_top(2)), 16)           # slate variant C
    place(ra, 21, to_img(pump_drum()), 16)            # pond pump drum (wraps around the axis)
    place(ra, 22, to_img(leaf_litter()), 16)          # coop nest leaf litter (cutout)
    ra.save(TEX + 'ranch_atlas.png')
    audit_atlas_seams(ra)


if __name__ == '__main__':
    build()

