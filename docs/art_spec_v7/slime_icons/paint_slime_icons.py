"""16x16 slime face icons (spawn eggs; also used by the Vacpack slot HUD).

One shared look: a round jelly body lit from the top-left (item rules: top-left light,
1 px sel-out outline from the body's own darkest tone, lighter outline on the lit side,
4-6 tones per material, no pure black / white), 2x2 eyes with a glint, and each species'
SR2 signature feature + expression (references: docs/art_spec_v7/references/icons/*_slime_*).

Run:  python3 docs/art_spec_v7/slime_icons/paint_slime_icons.py
"""
import colorsys
import math
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/mcslime/textures/item')
PREVIEW = os.path.join(os.path.dirname(__file__), 'previews')

EYE = (0x21, 0x18, 0x2E)
GLINT = (0xF7, 0xF5, 0xFC)


def hx(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def sh(c, dv=0.0, ds=0.0, dh=0.0):
    h, s, v = colorsys.rgb_to_hsv(*[x / 255 for x in c])
    r, g, b = colorsys.hsv_to_rgb((h + dh) % 1, min(1, max(0, s + ds)), min(1, max(0, v + dv)))
    return (round(r * 255), round(g * 255), round(b * 255))


def ramp(base):
    """outline, shadow, base, light, highlight (item ramp: shadows cooler & deeper, lights warmer)."""
    c = hx(base) if isinstance(base, str) else base
    h, s, v = colorsys.rgb_to_hsv(*[x / 255 for x in c])
    cool = -0.04 if (h < 0.12 or h > 0.8) else 0.04      # warm hues -> red/purple, others -> blue
    return [sh(c, -0.42, 0.14, cool), sh(c, -0.20, 0.08, cool * 0.6), c,
            sh(c, 0.14, -0.20, -cool * 0.3), sh(c, 0.24, -0.42, -cool * 0.4)]


class Icon:
    def __init__(self):
        self.im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))

    def px(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.im.putpixel((x, y), tuple(c[:3]) + (255,))

    def get(self, x, y):
        p = self.im.getpixel((x, y))
        return None if p[3] == 0 else p[:3]

    def pts(self, pts, c):
        for (x, y) in pts:
            self.px(x, y, c)


def blob_mask(cx, cy, rx, ry, flat=0.0):
    """Jelly drop: a superellipse, wider at the bottom (flat>0 flattens the base)."""
    m = set()
    for y in range(16):
        for x in range(16):
            dx = (x + 0.5 - cx) / rx
            dy = (y + 0.5 - cy) / ry
            if dy > 0:
                dy *= (1.0 + flat)
            else:
                dx *= 1.0 + 0.18 * (-dy)          # narrower toward the top
            if abs(dx) ** 2.4 + abs(dy) ** 2.4 <= 1.0:
                m.add((x, y))
    return m


def shade_body(ic, mask, tones, cx, cy, rx, ry, rim=True):
    for (x, y) in mask:
        nx = (x + 0.5 - cx) / rx
        ny = (y + 0.5 - cy) / ry
        lit = -(nx * 0.55 + ny * 0.85)
        c = tones[2]
        if lit > 0.55:
            c = tones[3]
        elif lit < -0.45:
            c = tones[1]
        ic.px(x, y, c)
    # sel-out outline: darkest tone, one step lighter on the lit (top-left) side
    for (x, y) in mask:
        edge = any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            nx = (x + 0.5 - cx)
            ny = (y + 0.5 - cy)
            lit_side = (nx * 0.55 + ny * 0.85) < -0.5
            ic.px(x, y, tones[1] if lit_side else tones[0])
    # glossy highlight: a 2-3 px streak at the top-left
    hx0, hy0 = int(cx - rx * 0.55), int(cy - ry * 0.55)
    for (x, y) in ((hx0, hy0 + 1), (hx0 + 1, hy0), (hx0 + 2, hy0)):
        if (x, y) in mask and ic.get(x, y) != tones[0]:
            ic.px(x, y, tones[4])


# in-game face colours (client/render/SlimeFace.Palette): ink (eyes + mouth line), mouth inside, tongue
FACE = {
    'pink': ('480A26', '6E1234', 'FF6698'), 'honey': ('4D2006', '74330B', 'F58B42'),
    'puddle': ('0C3052', '164672', 'FF7CA8'), 'tabby': ('324547', '4B3B49', 'F08CA4'),
    'rock': ('0A1B47', '351D49', 'D85E84'), 'phosphor': ('141547', '3E1A49', 'E87CB4'),
    'cotton': ('47350F', '643120', 'F68E78'), 'angler': ('0A2E47', 'C3243A', 'FF6E88'),
    'batty': ('2A0F45', '5A1440', 'FF7B8C'), 'flutter': ('302B49', '64161A', 'FF8468'),
    'ringtail': ('2E1C14', '642F30', 'E87C78'), 'boom': ('3A0A0E', '640F1A', 'FF9844'),
    'rad': ('104A14', '1E6A20', 'B8FF44'), 'crystal': ('0F0A47', '390F49', 'E878A4'),
    'hunter': ('212438', '642B30', 'E87C78'), 'fire': ('580B0C', '7A1410', 'FDD059'),
    'quantum': ('472808', '6B3B10', 'FF9466'), 'dervish': ('2C113A', '573C5D', 'E87CB4'),
    'tangle': ('0D3D24', '52212E', 'F3889C'), 'mosaic': ('0C1E4E', '2F308C', 'FF88B4'),
    'saber': ('2A160C', '8A2A3A', 'E8788C'), 'yolky': ('4D2A06', '7A420C', 'FF9466'),
    'twin': ('380A14', '6E1234', 'FF7CA8'), 'sloomber': ('3D235C', '663B8A', 'F4A3FC'),
}
CUR = {'sp': 'pink'}
EYE_COLS = {'twin': ((0x1B, 0x4F, 0xD8), (0xE8, 0x28, 0x3C))}   # Twin: eye opposite to the colour behind it


def ink():
    return hx(FACE[CUR['sp']][0])


def eyes(ic, lx, y, gap=4, style='open', col=None, glint=GLINT):
    """In-game eyes (SlimeFace): small upright 1x2 dots in the species' ink colour, set wide apart.
    styles: open | small (1x1) | happy (^) | arc (closed ︶, smiling) | sleepy (closed, flat lid)."""
    cols = EYE_COLS.get(CUR['sp'], (col or ink(), col or ink()))
    for i, ex in enumerate((lx, lx + gap + 1)):
        c = cols[i]
        if style == 'open':
            ic.pts([(ex, y), (ex, y + 1)], c)
        elif style == 'small':
            ic.px(ex, y + 1, c)
        elif style == 'happy':
            ic.pts([(ex - 1, y + 1), (ex, y), (ex + 1, y + 1)], c)
        elif style == 'arc':
            ic.pts([(ex - 1, y), (ex, y + 1), (ex + 1, y)], c)
        elif style == 'sleepy':
            ic.pts([(ex - 1, y + 1), (ex, y + 1), (ex + 1, y + 1)], c)


def mouth(ic, cx, y, style, tones, w=4):
    """In-game mouth: thin ink line; open mouths use the in-game mouth-inside and tongue colours."""
    k = ink()
    m_in, tongue = hx(FACE[CUR['sp']][1]), hx(FACE[CUR['sp']][2])
    X = int(cx)
    if style == 'smile':
        ic.pts([(X - 2, y), (X - 1, y + 1), (X, y + 1), (X + 1, y)], k)
    elif style == 'flat':
        ic.pts([(X - 1, y + 1), (X, y + 1)], k)
    elif style == 'cat':
        ic.pts([(X - 2, y), (X - 1, y + 1), (X, y), (X + 1, y + 1)], k)
    elif style == 'o':
        ic.pts([(X - 1, y), (X, y)], k)
        ic.pts([(X - 1, y + 1), (X, y + 1)], m_in)
    elif style == 'open':
        ic.pts([(X - 2, y), (X - 1, y), (X, y), (X + 1, y)], k)
        ic.pts([(X - 1, y + 1), (X, y + 1)], tongue)
    elif style == 'big':
        ic.pts([(X - 2, y), (X - 1, y), (X, y), (X + 1, y)], k)
        ic.pts([(X - 2, y + 1), (X - 1, y + 1), (X, y + 1), (X + 1, y + 1)], m_in)
        ic.pts([(X - 1, y + 2), (X, y + 2)], tongue)


def stamp(ic, x0, y0, rows, pal):
    """Hand-placed pixel art: rows of characters, '.' = skip, other chars looked up in pal."""
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != '.' and ch != ' ':
                ic.px(x0 + i, y0 + j, pal[ch])


def tri(ic, pts, c):
    for p in pts:
        ic.px(*p, c)


# --------------------------------------------------------------------- species
def standard(base, eyes_style='open', mouth_style='open', cx=8.0, cy=8.6, rx=6.3, ry=5.6, flat=0.15, eye_y=7):
    def paint(ic):
        t = ramp(base)
        m = blob_mask(cx, cy, rx, ry, flat)
        shade_body(ic, m, t, cx, cy, rx, ry)
        eyes(ic, int(cx) - 3, eye_y, gap=4, style=eyes_style)
        if mouth_style:
            mouth(ic, cx, eye_y + 3, mouth_style, t)
        return t, m
    return paint


def p_pink(ic):
    standard('#F45D8C', mouth_style='smile')(ic)


def p_honey(ic):
    t, m = standard('#F2B033', mouth_style='smile')(ic)
    d = ramp('#FFD86A')
    stamp(ic, 5, 3, ["..hhhh..",
                     ".hLLLLh.",
                     ".L.LL.L.",
                     ".L....L."], {'h': d[4], 'L': d[3]})


def p_puddle(ic):
    t = ramp('#5FC7F0')
    cx, cy, rx, ry = 8.0, 10.0, 6.8, 4.4
    m = blob_mask(cx, cy, rx, ry, 0.35)
    shade_body(ic, m, t, cx, cy, rx, ry)
    eyes(ic, 5, 9, style='open')
    ic.pts([(7, 12), (8, 12)], t[0])
    drop = ramp('#8FE0FF')
    ic.pts([(8, 3), (8, 4), (7, 5), (8, 5), (9, 5)], drop[2])
    ic.pts([(7, 4), (9, 4), (6, 5), (10, 5), (7, 6), (8, 6), (9, 6)], drop[0])
    ic.px(8, 4, drop[4])


def p_tabby(ic):
    t, m = standard('#979E9F', eyes_style='arc', mouth_style='cat', cy=9.0)(ic)
    pal = {'o': t[0], 'b': t[2], 'l': t[3], 'p': hx('#E8A7A0'), 's': t[1]}
    stamp(ic, 3, 2, ["o.........o.",
                     "ob........bo",
                     "bpb......bpb",
                     ".bb.s..s.bb.",
                     "....s..s...."], pal)
    stamp(ic, 2, 9, ["s..........s",
                     "ss........ss"], pal)


def p_rock(ic):
    t, m = standard('#4F70C3', eyes_style='sleepy', mouth_style='flat', cy=9.4, ry=5.0)(ic)
    r = ramp('#7A8494')
    for base_x, h in ((4, 3), (7, 4), (10, 3)):
        for k in range(h):
            y = 5 - k
            ic.px(base_x, y, r[2] if k else r[1])
            ic.px(base_x + 1, y, r[1] if k else r[0])
        ic.px(base_x, 5 - h + 1, r[4])


def p_phosphor(ic):
    w = ramp('#D8D6FF')
    pal = {'w': w[3], 'W': w[4], 'e': w[1]}
    stamp(ic, 0, 3, ["eWw...........wWe",
                     ".ewW.........Wwe.",
                     "..ew.........we.."], pal)
    t = ramp('#787CE1')
    stamp(ic, 5, 1, ["y....y", ".o..o.", ".o..o."], {'y': hx('#FFF2A8'), 'o': t[0]})
    t, m = standard('#787CE1', eyes_style='open', mouth_style=None, cy=9.0)(ic)
    cream = ramp('#E8D9C3')
    stamp(ic, 5, 9, [".cccc.",
                     "cCccCc",
                     "cccccc",
                     ".dddd."], {'c': cream[2], 'C': cream[3], 'd': cream[1]})
    eyes(ic, 5, 7)
    mouth(ic, 8, 10, 'o', t)


def p_cotton(ic):
    t, m = standard('#E7C68F', eyes_style='open', mouth_style='cat', cy=10.0, ry=5.0)(ic)
    for ex in (5, 9):
        for y in range(0, 6):
            ic.px(ex, y, t[2] if y > 0 else t[1])
            ic.px(ex + 1, y, t[1] if y > 0 else t[0])
        ic.pts([(ex, 1), (ex, 2), (ex, 3)], hx('#F2B8B0'))
        ic.px(ex - 1, 2, t[0])
        ic.px(ex + 2, 2, t[0])
    ic.pts([(2, 11), (13, 11)], t[0])


def p_angler(ic):
    t, m = standard('#2F8FE0', eyes_style='sleepy', mouth_style='smile', cy=9.4, ry=5.0)(ic)
    fin = ramp('#1F5FB8')
    ic.pts([(7, 3), (8, 3), (8, 2), (9, 2), (9, 3), (10, 3), (10, 4), (9, 4), (8, 4)], fin[2])
    ic.pts([(9, 2), (10, 3)], fin[3])
    ic.pts([(4, 3), (3, 2), (2, 2)], t[0])                                         # lure stalk
    ic.pts([(1, 1), (2, 1), (1, 2)], hx('#FFE45A'))
    ic.px(1, 1, hx('#FFF8C8'))


def p_batty(ic):
    t, m = standard('#5B2E9E', eyes_style='open', mouth_style='o', cy=9.2)(ic)
    w = ramp('#3E1C78')
    ic.pts([(4, 3), (4, 4), (5, 4), (3, 2), (11, 3), (11, 4), (10, 4), (12, 2)], w[2])
    ic.pts([(0, 7), (1, 6), (1, 7), (1, 8), (2, 7), (15, 7), (14, 6), (14, 7), (14, 8), (13, 7)], w[2])
    ic.pts([(0, 8), (15, 8)], w[0])
    ic.pts([(6, 11), (9, 11)], hx('#F7F5FC'))                                       # fangs


def p_flutter(ic):
    o, w, y = hx('#5A2A6A'), hx('#F0A020'), hx('#FFD86A')
    wing = ["oo...",
            "owwo.",
            "owywo",
            "owwwo",
            ".owwo",
            ".oww.",
            "..oo."]
    stamp(ic, 0, 3, wing, {'o': o, 'w': w, 'y': y})
    stamp(ic, 11, 3, [r[::-1] for r in wing], {'o': o, 'w': w, 'y': y})
    t, m = standard('#F05535', eyes_style='arc', mouth_style='smile', cy=9.6, rx=5.4, ry=4.9)(ic)
    stamp(ic, 5, 1, ["y....y", ".o..o.", "..o.o."], {'y': hx('#FFD27A'), 'o': t[0]})


def p_ringtail(ic):
    t1, t2 = ramp('#4A2A18'), ramp('#C89A70')
    stamp(ic, 12, 5, [".dd.",
                      "llll",
                      "dddd",
                      "llll",
                      "dddd",
                      "lll.",
                      "dd.."], {'d': t1[2], 'l': t2[2]})
    t, m = standard('#7A4A30', eyes_style='open', mouth_style=None, cx=7.4, rx=5.6, cy=9.2)(ic)
    pal = {'o': t[0], 'b': t[2], 'p': hx('#E8B090')}
    stamp(ic, 2, 3, ["o......o", "bp....pb"], pal)
    mask = ramp('#3A2418')
    stamp(ic, 3, 7, ["mmmmmmmmm"], {'m': mask[2]})
    muzzle = ramp('#D8B48A')
    stamp(ic, 5, 10, ["ccccc", ".ccc."], {'c': muzzle[2]})
    eyes(ic, 4, 7)
    mouth(ic, 7.4, 10, 'cat', t)


def p_boom(ic):
    t, m = standard('#E0302A', eyes_style='open', mouth_style='big', cy=8.8)(ic)
    crack = hx('#FFD23A')
    ic.pts([(4, 4), (5, 5), (5, 6), (11, 4), (11, 5), (12, 6), (3, 11), (4, 12), (12, 11), (13, 10), (8, 3)], crack)


def p_rad(ic):
    aura = ramp('#7CF040')
    for a in range(0, 360, 12):
        x = 8 + 7.3 * math.cos(math.radians(a))
        y = 8.5 + 6.8 * math.sin(math.radians(a))
        ic.px(int(round(x - 0.5)), int(round(y - 0.5)), aura[3])
    t, m = standard('#2EA82A', eyes_style='open', mouth_style=None, rx=5.6, ry=5.0, cy=8.8)(ic)
    core = ramp('#B8FF3A')
    ic.pts([(7, 10), (8, 10), (7, 11), (8, 11), (6, 10), (9, 10)], core[2])
    ic.px(7, 10, core[4])


def p_crystal(ic):
    t, m = standard('#4A3EC8', eyes_style='open', mouth_style='big', cy=9.4, ry=5.0)(ic)
    c = ramp('#3FD8F0')
    for (bx, h) in ((3, 2), (6, 4), (9, 3), (12, 2)):
        for k in range(h):
            ic.px(bx, 5 - k, c[3] if k else c[2])
            if k < h - 1:
                ic.px(bx + 1, 5 - k, c[1])
        ic.px(bx, 5 - h + 1, c[4])
    ic.pts([(1, 9), (14, 8)], c[3])


def p_hunter(ic):
    ears = ramp('#5A3624')
    pal = {'o': ears[0], 'b': ears[2], 'p': hx('#E8B890')}
    stamp(ic, 2, 1, ["o..........o",
                     "ob........bo",
                     "bpb......bpb",
                     "bbbb....bbbb"], pal)
    t, m = standard('#7A5038', eyes_style=None, mouth_style='smile', cy=9.6, ry=5.0)(ic)
    k = hx('#2A1E1A')
    stamp(ic, 3, 7, ["kkkkkkkkkk",
                     "kyykkkkyyk",
                     ".kkk..kkk."], {'k': k, 'y': hx('#F6E462')})
    ic.pts([(5, 8), (11, 8)], hx('212438'))


def p_fire(ic):
    f1, f2, f3 = ramp('#F2531E'), ramp('#F79A1A'), hx('#FFE070')
    flame = [(2, 6), (2, 5), (3, 4), (3, 3), (4, 2), (5, 3), (6, 2), (7, 1), (7, 2), (8, 1), (9, 2), (10, 2),
             (11, 3), (12, 2), (12, 4), (13, 5), (13, 6), (14, 7)]
    for (x, y) in flame:
        for yy in range(y, 8):
            ic.px(x, yy, f2[2] if yy > y else f1[2])
    for (x, y) in [(5, 4), (7, 3), (8, 3), (10, 4), (6, 5), (9, 5)]:
        ic.px(x, y, f3)
    t, m = standard('#E2232E', eyes_style='small', mouth_style='o', cy=10.4, ry=4.6, flat=0.35, eye_y=9)(ic)


def p_quantum(ic):
    base = ramp('#E7B92A')
    stamp(ic, 1, 13, [".dllllllllllld.",
                      "..dddddddddddd."], {'l': base[3], 'd': base[1]})
    t, m = standard('#E7B92A', eyes_style='open', mouth_style='big', cy=8.0, ry=5.2)(ic)
    sw = hx('#B86E10')
    stamp(ic, 6, 3, [".sss.",
                     "s...s",
                     "s.s.s",
                     ".ss.."], {'s': sw})


def p_dervish(ic):
    t, m = standard('#8E58B0', eyes_style='open', mouth_style='big', cy=8.0, ry=5.2, eye_y=6)(ic)
    ring = ramp('#C6A6E6')
    for x in range(0, 16):
        y = 11 if 2 <= x <= 13 else 10
        ic.px(x, y, ring[3] if x < 8 else ring[2])
        if 1 <= x <= 14:
            ic.px(x, y + 1, ring[0] if x not in (0, 15) else ring[1])
    ic.pts([(0, 10), (15, 10)], ring[1])


def p_tangle(ic):
    t, m = standard('#2EC27A', eyes_style='arc', mouth_style='smile', cy=9.8, ry=5.0)(ic)
    pet = ramp('#F7C21E')
    ic.pts([(4, 3), (5, 3), (6, 2), (7, 2), (8, 2), (9, 2), (10, 3), (11, 3), (3, 4), (12, 4), (5, 4), (10, 4),
            (7, 1), (8, 1)], pet[2])
    ic.pts([(4, 3), (7, 1), (6, 2)], pet[3])
    ic.pts([(7, 3), (8, 3), (6, 4), (9, 4), (7, 4), (8, 4)], hx('#E86A1A'))


def p_mosaic(ic):
    t, m = standard('#3AA6D8', eyes_style='open', mouth_style='smile', cy=8.8)(ic)
    tiles = [hx('#58D07A'), hx('#F29A3A'), hx('#7AE0F0'), hx('#F2D84A'), hx('#9A7AE0')]
    seeds = [(4, 5), (10, 4), (12, 9), (4, 11), (8, 12)]
    for (x, y) in m:
        if ic.get(x, y) in (ink(), GLINT, t[0]):
            continue
        d = sorted(((x - sx) ** 2 + (y - sy) ** 2, i) for i, (sx, sy) in enumerate(seeds))
        if d[0][0] <= 4.5 and d[1][0] - d[0][0] > 1.2:
            ic.px(x, y, tiles[d[0][1]])
    ic.pts([(3, 3), (4, 3)], hx('#F2F0FA'))
    ic.pts([(13, 2), (14, 3), (13, 4), (12, 3)], hx('#FFF6C0'))


def p_saber(ic):
    t, m = standard('#D8B080', eyes_style='small', mouth_style=None, cy=8.8, eye_y=6)(ic)
    mz = ramp('#7A4A2E')
    ic.pts([(5, 9), (6, 9), (7, 9), (8, 9), (9, 9), (10, 9), (5, 10), (6, 10), (9, 10), (10, 10)], mz[2])
    ic.pts([(7, 10), (8, 10)], mz[0])
    ic.pts([(6, 8), (9, 8)], mz[3])
    tusk = ramp('#F4EEDC')
    ic.pts([(6, 11), (6, 12), (6, 13), (9, 11), (9, 12), (9, 13)], tusk[2])
    ic.pts([(6, 13), (9, 13)], tusk[1])


def p_yolky(ic):
    w = ramp('#F4F0E6')
    white = blob_mask(8, 12.2, 7.6, 2.8, 0.0)
    for (x, y) in white:
        ic.px(x, y, w[2] if y < 13 else w[1])
    for (x, y) in white:
        if any((x + dx, y + dy) not in white for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            ic.px(x, y, w[0] if y >= 12 else w[1])
    t = ramp('#F2C81E')
    m = blob_mask(8, 9.0, 5.0, 4.4, 0.4)
    shade_body(ic, m, t, 8, 9.0, 5.0, 4.4)
    eyes(ic, 5, 8, style='arc')


def p_twin(ic):
    t, m = standard('#E83A4A', eyes_style='open', mouth_style='big', cy=9.0)(ic)
    b = ramp('#2E7AD8')
    for (x, y) in m:
        if x - y > -1 and ic.get(x, y) not in EYE_COLS['twin'] + (GLINT, ink()):
            c = ic.get(x, y)
            rt = ramp('#E83A4A')
            idx = rt.index(c) if c in rt else 2
            ic.px(x, y, b[idx])
    ic.pts([(1, 2), (2, 2), (1, 3), (2, 3)], hx('#E83A4A'))
    ic.px(1, 2, hx('#FF9AA0'))
    ic.pts([(13, 12), (14, 12), (13, 13), (14, 13)], hx('#2E7AD8'))
    ic.px(13, 12, hx('#9AC8FF'))


def p_sloomber(ic):
    t, m = standard('#B89AE8', eyes_style='sleepy', mouth_style='o', cy=8.0, ry=5.0, eye_y=6)(ic)
    cl = ramp('#E6D6FF')
    for (cx, cy, r) in ((3, 12, 2.2), (7, 13, 2.4), (11, 12.6, 2.3), (14, 11, 1.6), (1, 11, 1.4)):
        for y in range(16):
            for x in range(16):
                if (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r * r:
                    ic.px(x, y, cl[3] if y + 0.5 < cy else cl[2])
    ic.pts([(12, 3), (13, 2), (13, 3), (14, 3), (13, 4)], hx('#FFF6C8'))


SPECIES = {
    'pink': p_pink, 'honey': p_honey, 'puddle': p_puddle, 'tabby': p_tabby, 'rock': p_rock,
    'phosphor': p_phosphor, 'cotton': p_cotton, 'angler': p_angler, 'batty': p_batty, 'flutter': p_flutter,
    'ringtail': p_ringtail, 'boom': p_boom, 'rad': p_rad, 'crystal': p_crystal, 'hunter': p_hunter,
    'fire': p_fire, 'quantum': p_quantum, 'dervish': p_dervish, 'tangle': p_tangle, 'mosaic': p_mosaic,
    'saber': p_saber, 'yolky': p_yolky, 'twin': p_twin, 'sloomber': p_sloomber,
}


def main():
    os.makedirs(PREVIEW, exist_ok=True)
    sheet = Image.new('RGBA', (8 * 140, 3 * 140), (44, 46, 56, 255))
    for i, (name, fn) in enumerate(SPECIES.items()):
        CUR['sp'] = name
        ic = Icon()
        fn(ic)
        ic.im.save(os.path.join(OUT, name + '_slime_spawn_egg.png'))
        sheet.alpha_composite(ic.im.resize((128, 128), Image.NEAREST), ((i % 8) * 140 + 6, (i // 8) * 140 + 6))
    sheet.save(os.path.join(PREVIEW, 'slime_icons.png'))
    print('wrote', len(SPECIES), 'slime icons')


if __name__ == '__main__':
    main()
