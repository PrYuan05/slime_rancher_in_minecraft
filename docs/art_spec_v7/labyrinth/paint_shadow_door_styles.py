"""Strand court Shadow doors with their own looks (user: 「獨屬於神殿門與寶石門的柵欄shadow門」).

Same 5 x 6 round-topped picture as paint_shadow_door_sr2.py (80 x 96 px, 16 px a block, row r from the top), one per
door, closed and open:
- temple: SR2 ALl5YeG1MZw t=2037. The temple's round door is concentric brass rings round a lilac disc, and the
  portico screens beside it are dark brass scrollwork over green glass. Lunette = green glass behind brass arcs, emblem =
  a brass crest ring round a lilac disc, the grille brass.
- gem: SR2 t=2073. The gem door is a brass arch with gem sockets (a pink opal, teal stones) round a stone disc with a
  faceted diamond gem in a square bezel; ours is amethyst-purple (the court's gem tower carries an amethyst block).
  Lunette = lilac stone with grooves and sockets on the rim, emblem = a faceted amethyst diamond, grille = diagonal
  brass lattice with amethyst studs.
Open: the grille is drawn up out of sight; the lunette, emblem and crossbar stay (rows 0..2) and the emblem glows.

Material brief (texture skill Step 0)
1. What: cast brass grille door, matte stone lunette, glass/gem inlays.
2. Surface: brass lit from the top left, 4-5 values (labyrinth_brass palette B0..B6, same as the hoops and crest
   rings round these doors); gems faceted, 2 lights + 2 darks; glass flat with soft clusters.
3. Real world: Art-Nouveau cast-brass gate (temple), jeweller's lattice with cabochon studs (gem).
4. Vanilla anchor: block/iron_bars (cutout bars, gaps fully clear), block/amethyst_block / amethyst_cluster (facet
   values), block/copper_grate (brass lattice spacing).
"""
import math
import os
import sys
from PIL import Image

ROOT = os.getcwd()
TEX = os.path.join(ROOT, "src/main/resources/assets/mcslime/textures/block")
W, H = 80, 96
CX, CY, R_ARCH = 40.0, 40.0, 34.0
EX, EY = 40.0, 42.0


def hsv(hh, s, v):
    import colorsys
    r, g, b = colorsys.hsv_to_rgb(hh / 360, s / 100, v / 100)
    return (round(r * 255), round(g * 255), round(b * 255))


B0, B1, B2, B3, B3b, B4, B5, B6 = (hsv(6, 70, 25), hsv(12, 66, 37), hsv(19, 62, 50), hsv(26, 60, 64), hsv(28, 58, 68),
                                   hsv(32, 55, 78), hsv(38, 44, 90), hsv(45, 28, 97))
P0, P1 = hsv(168, 36, 46), hsv(162, 28, 62)
GLASS = [hsv(165, 38, 52), hsv(160, 32, 60), hsv(155, 26, 68)]          # the temple screens' green glass
GLASS_GLOW = [hsv(150, 30, 78), hsv(140, 24, 86), hsv(120, 16, 94)]
LILAC = [hsv(278, 26, 70), hsv(275, 22, 80), hsv(272, 16, 90), hsv(282, 30, 58)]   # disc / gem-door stone
STONE = [hsv(285, 12, 54), hsv(280, 10, 63), hsv(276, 9, 71), hsv(272, 7, 79), hsv(290, 16, 44)]   # lilac grey
AME = {"hi": hsv(290, 22, 98), "light": hsv(285, 38, 90), "base": hsv(278, 52, 74), "mid": hsv(272, 60, 58),
       "dark": hsv(265, 66, 42), "deep": hsv(258, 70, 30)}
OPAL = [hsv(345, 42, 92), hsv(20, 30, 96), hsv(190, 30, 92)]
TEAL = [hsv(175, 50, 52), hsv(172, 40, 74)]


def hh(x, y, s=0):
    n = (x * 374761393 + y * 668265263 + s * 2147483647) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536.0


def lit_of(ang):
    return math.cos(ang + math.pi * 0.75)        # 1 toward the top left


def brass_ring_px(r, r0, r1, ang):
    """A round brass band between radii r0 < r1, lit from the top left, with a dark seam each side."""
    t = (r - r0) / (r1 - r0)
    if t < 0.18 or t > 0.85:
        return B1 if t > 0.85 else B2
    l = lit_of(ang)
    if 0.35 < t < 0.6:
        return B6 if l > 0.7 else B5 if l > 0 else B4
    return B4 if l > 0.3 else B3 if l > -0.4 else B2


def brass_bar(d, half):
    """Across a vertical bar, d from -half..half: lit left edge, dark right edge."""
    if d <= -half + 0.5:
        return B5
    if d >= half - 0.5:
        return B1
    if d >= half - 1.5:
        return B2
    return B4 if d < 0 else B3


def frame_fill(x, y, pale):
    return pale.getpixel((x % 16, y % 16))[:3]


# ---------------------------------------------------------------------------------------------------- temple
def temple(x, y, opened, variant):
    fx, fy = x + 0.5, y + 0.5
    ra = math.hypot(fx - CX, fy - CY)
    re = math.hypot(fx - EX, fy - EY)
    ang_e = math.atan2(fy - EY, fx - EX)
    if fy < CY and ra > R_ARCH:
        return "frame"
    if fy < CY and ra > R_ARCH - 3:
        return brass_ring_px(ra, R_ARCH - 3, R_ARCH, math.atan2(fy - CY, fx - CX))
    # emblem: lilac disc inside two brass rings (the SR2 temple door in small)
    if re <= 13.5:
        if re > 10.5:
            return brass_ring_px(re, 10.5, 13.5, ang_e)
        if re > 9.6:
            return B0
        if 6.4 < re <= 8.2:
            c = brass_ring_px(re, 6.4, 8.2, ang_e)
            return (B6 if re < 7.6 else B5) if opened and c in (B4, B3) else c
        l = lit_of(ang_e)
        if opened:
            return LILAC[2] if re < 3 else GLASS_GLOW[2] if re < 5 else LILAC[2]
        if re < 2.2:
            return LILAC[3]
        return LILAC[2] if l > 0.5 and re > 4 else LILAC[1] if l > -0.3 else LILAC[0]
    if 37 <= y <= 44:
        # the brass crossbar
        return B6 if y == 37 else B5 if y == 38 else B1 if y == 44 else B2 if y == 43 else (B3b if hh(x // 3, y, 5) < 0.3 else B4)
    if fy < 37:
        # green glass behind brass arcs (the portico screens' scrollwork, reduced to rings and spokes)
        r = math.hypot(fx - EX, fy - EY)
        a = math.atan2(fy - EY, fx - EX)
        for rr in (19.0, 25.5):
            if abs(r - rr) < 1.3:
                return B4 if r < rr else B2
        for k in (1, 2, 3):
            ak = -math.pi + math.pi * k / 4
            if abs((a - ak) * r) < 1.2 and r > 13.5:
                return B3 if a < ak else B2
        if variant == 1:
            # little curls between the spokes on the inner arc
            for k in range(4):
                ak = -math.pi + math.pi * (k + 0.5) / 4
                cx, cy = EX + 22.2 * math.cos(ak), EY + 22.2 * math.sin(ak)
                if abs(math.hypot(fx - cx, fy - cy) - 2.4) < 0.8:
                    return B5
        band = 0 if r < 19 else 1 if r < 25.5 else 2
        g = GLASS_GLOW if opened else GLASS
        return g[2 - band] if hh(x // 2, y // 2, 3) > 0.15 else g[max(0, 1 - band)]
    # below the crossbar
    if opened:
        return None
    if y >= 91:
        return B5 if y == 91 else B1 if y == 95 else B3
    if x <= 2 or x >= 77:
        return B5 if x == 0 else B1 if x == 79 else B3
    if variant == 0:
        # five brass bars and a rail with a ring on every bar (the crest rings again)
        for bx in (10, 25, 40, 55, 70):
            if math.hypot(fx - bx, fy - 68) <= 5.2:
                rr = math.hypot(fx - bx, fy - 68)
                if rr > 3.0:
                    return brass_ring_px(rr, 3.0, 5.2, math.atan2(fy - 68, fx - bx))
                return None
            if abs(fx - bx) <= 2.5:
                return brass_bar(fx - bx, 2.5)
        if 66.5 <= fy <= 69.5:
            return B5 if fy < 67.5 else B2 if fy > 68.5 else B4
        return None
    # variant 1: a ring lattice - interlocking brass rings, three rows
    for (cx, cy) in [(10 + 15 * i, 55 + 17 * j) for i in range(5) for j in range(3)] + [(17.5 + 15 * i, 63.5 + 17 * j) for i in range(4) for j in range(2)]:
        rr = math.hypot(fx - cx, fy - cy)
        if 6.0 <= rr <= 8.4:
            return brass_ring_px(rr, 6.0, 8.4, math.atan2(fy - cy, fx - cx))
    return None


# ---------------------------------------------------------------------------------------------------- gem
def facet(fx, fy, cx, cy, s, opened):
    """A diamond (rhombus) gem of half-size s at (cx, cy): four facets lit from the top left, a table in the middle."""
    dx, dy = fx - cx, fy - cy
    m = abs(dx) + abs(dy)
    if m > s:
        return None
    if m > s - 1.0:
        return AME["deep"]
    if m < s * 0.38:
        return AME["hi"] if opened or (dx < 0 and dy < 0) else AME["light"]
    if dx <= 0 and dy <= 0:
        return AME["light"]
    if dx > 0 and dy <= 0:
        return AME["base"]
    if dx <= 0 and dy > 0:
        return AME["mid"]
    return AME["dark"]


def gem(x, y, opened, variant):
    fx, fy = x + 0.5, y + 0.5
    ra = math.hypot(fx - CX, fy - CY)
    ang = math.atan2(fy - CY, fx - CX)
    if fy < CY and ra > R_ARCH:
        return "frame"
    if fy < CY and ra > R_ARCH - 3:
        return brass_ring_px(ra, R_ARCH - 3, R_ARCH, ang)
    # gem sockets on the arch rim: a pink opal at the top, teal stones at the sides
    for k, (a, col) in enumerate(((-math.pi / 2, "opal"), (-math.pi * 0.83, "teal"), (-math.pi * 0.17, "teal"))):
        sx, sy = CX + (R_ARCH - 5.5) * math.cos(a), CY + (R_ARCH - 5.5) * math.sin(a)
        rs = math.hypot(fx - sx, fy - sy)
        if rs <= 4.2:
            if rs > 2.9:
                return brass_ring_px(rs, 2.9, 4.2, math.atan2(fy - sy, fx - sx))
            if col == "opal":
                return OPAL[0] if fx - sx < -0.5 else OPAL[2] if fy - sy > 0.5 else OPAL[1]
            return TEAL[1] if fx - sx + fy - sy < 0 else TEAL[0]
    # emblem: a square stone bezel turned 45 degrees holding the faceted amethyst
    dx, dy = fx - EX, fy - EY
    m = abs(dx) + abs(dy)
    if m <= 15.5:
        g = facet(fx, fy, EX, EY, 11.0, opened)
        if g is not None:
            return g
        if m > 14.5:
            return STONE[4]
        return STONE[3] if dx + dy < 0 else STONE[0]
    if 37 <= y <= 44:
        return B6 if y == 37 else B5 if y == 38 else B1 if y == 44 else B2 if y == 43 else (B3b if hh(x // 3, y, 5) < 0.3 else B4)
    if fy < 37:
        # lilac stone with two arched grooves (the SR2 gem door's disc), glowing lilac when open
        r = math.hypot(fx - EX, fy - EY)
        for rr in (20.0, 26.0):
            if abs(r - rr) < 0.8:
                return STONE[4] if not opened else AME["light"]
            if rr - 1.8 < r < rr - 0.8:
                return STONE[3]
        base = 2 if hh(x // 3, y // 2, 4) > 0.25 else 1
        return LILAC[2] if opened and r < 20 else STONE[base]
    if opened:
        return None
    if y >= 91:
        return B5 if y == 91 else B1 if y == 95 else B3
    if x <= 2 or x >= 77:
        return B5 if x == 0 else B1 if x == 79 else B3
    if variant == 0:
        # diagonal brass lattice, amethyst studs where the bars cross
        p = 15.0
        u, v = (fx + fy - 45) % p, (fx - fy + 1000) % p
        for (cxs, cys) in [(7.5 + p * i + (p / 2 if j % 2 else 0), 52.5 + 7.5 * j) for i in range(-1, 6) for j in range(6)]:
            pass
        # studs: crossings sit where both u and v are near 0
        uu, vv = min(u, p - u), min(v, p - v)
        if uu + vv < 3.2:
            return AME["light"] if (u < p / 2) == (v < p / 2) else AME["mid"]
        if uu < 1.6:
            return B5 if u < 0.8 or u > p - 0.5 else B3
        if vv < 1.6:
            return B4 if v < 0.8 else B2
        return None
    # variant 1: five brass bars with an amethyst diamond on each bar
    for bx in (10, 25, 40, 55, 70):
        g = facet(fx, fy, bx, 67, 5.5, opened)
        if g is not None:
            return g
        if abs(fx - bx) <= 2.5:
            return brass_bar(fx - bx, 2.5)
    return None


def paint(style, opened, variant):
    pale = Image.open(os.path.join(TEX, "labyrinth_pale_brick.png")).convert("RGBA")
    f = temple if style == "temple" else gem
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    for y in range(H):
        for x in range(W):
            c = f(x, y, opened, variant)
            if c == "frame":
                c = frame_fill(x, y, pale)
            if c is not None:
                px[x, y] = (*c[:3], 255)
    return img


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "build/shadow_door_styles"
    os.makedirs(out, exist_ok=True)
    for style in ("temple", "gem"):
        for variant in (0, 1):
            for opened in (False, True):
                paint(style, opened, variant).save(os.path.join(out, f"{style}_v{variant}_{'open' if opened else 'closed'}.png"))
    print("ok", out)
