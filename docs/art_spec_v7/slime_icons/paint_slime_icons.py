"""32x32 slime face icons (spawn eggs; also the Vacpack slot HUD).  v2

- Drawn at 32x32 (texture-crafter: item icons may be 32x32, every pixel rule x2).
- Coordinates are written in 16-space floats and rasterised at 32 (`F = 2`).
- Body: round jelly lit from the top-left, 1 px sel-out outline in the body's darkest tone (one step lighter
  on the lit side), bounce light inside the bottom rim, glossy highlight streak.
- Face = the in-game face (client/render/SlimeFace.java): small upright oval eyes in the species' ink colour
  with a tiny glint at the upper right, a thin smile line; open mouths use the in-game mouth / tongue colours;
  per-species expressions follow SlimeFace.speciesFace (Yolky no mouth, Sloomber asleep, Tangle ^ ^ ...).
- Pixel-list features (ears, spikes, petals...) are drawn on a 16-px layer and enlarged with Scale2x,
  which keeps them crisp but rounds their diagonals.

Run:  python3 docs/art_spec_v7/slime_icons/paint_slime_icons.py
"""
import colorsys
import math
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/mcslime/textures/item')
PREVIEW = os.path.join(os.path.dirname(__file__), 'previews')
N = 32
F = N / 16

GLINT = (0xF7, 0xF5, 0xFC)

# ink, mouth inside, tongue  (SlimeFace.Palette)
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


def hx(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def sh(c, dv=0.0, ds=0.0, dh=0.0):
    h, s, v = colorsys.rgb_to_hsv(*[x / 255 for x in c])
    r, g, b = colorsys.hsv_to_rgb((h + dh) % 1, min(1, max(0, s + ds)), min(1, max(0, v + dv)))
    return (round(r * 255), round(g * 255), round(b * 255))


def ramp(base):
    """0 outline, 1 shadow, 2 base, 3 light, 4 highlight (shadows cooler & deeper, lights warmer & paler)."""
    c = hx(base) if isinstance(base, str) else base
    h, s, v = colorsys.rgb_to_hsv(*[x / 255 for x in c])
    cool = -0.04 if (h < 0.12 or h > 0.8) else 0.04
    return [sh(c, -0.42, 0.14, cool), sh(c, -0.18, 0.08, cool * 0.6), c,
            sh(c, 0.12, -0.18, -cool * 0.3), sh(c, 0.26, -0.45, -cool * 0.4)]


# ------------------------------------------------------------------ canvas
class Icon:
    def __init__(self, name):
        self.name = name
        self.im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
        self.layer = None

    # fine (32) pixels
    def put(self, x, y, c):
        if 0 <= x < N and 0 <= y < N:
            self.im.putpixel((x, y), tuple(c[:3]) + (255,))

    def get(self, x, y):
        if not (0 <= x < N and 0 <= y < N):
            return None
        p = self.im.getpixel((x, y))
        return None if p[3] == 0 else p[:3]

    # coarse (16) pixel lists -> Scale2x
    def px(self, x, y, c):
        if self.layer is None:
            self.layer = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        if 0 <= x < 16 and 0 <= y < 16:
            self.layer.putpixel((x, y), tuple(c[:3]) + (255,))

    def pts(self, pts, c):
        for (x, y) in pts:
            self.px(x, y, c)

    def flush(self):
        """Scale2x the coarse layer and composite it."""
        if self.layer is None:
            return
        L = self.layer
        out = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
        g = lambda x, y: L.getpixel((min(15, max(0, x)), min(15, max(0, y))))
        for y in range(16):
            for x in range(16):
                P = g(x, y)
                A, B, C, D = g(x, y - 1), g(x + 1, y), g(x - 1, y), g(x, y + 1)
                e0 = e1 = e2 = e3 = P
                if C == A and C != D and A != B:
                    e0 = A
                if A == B and A != C and B != D:
                    e1 = B
                if D == C and D != B and C != A:
                    e2 = C
                if B == D and B != A and D != C:
                    e3 = D
                for (dx, dy, e) in ((0, 0, e0), (1, 0, e1), (0, 1, e2), (1, 1, e3)):
                    out.putpixel((2 * x + dx, 2 * y + dy), e)
        self.im.alpha_composite(out)
        self.layer = None

    # shapes in 16-space floats
    def ellipse(self, cx, cy, rx, ry, c, cond=None):
        for y in range(N):
            for x in range(N):
                u, v = (x + 0.5) / F, (y + 0.5) / F
                if ((u - cx) / rx) ** 2 + ((v - cy) / ry) ** 2 <= 1 and (cond is None or cond(x, y)):
                    self.put(x, y, c)

    def line(self, pts, c, cond=None):
        for (a, b) in zip(pts, pts[1:]):
            n = int(max(abs(b[0] - a[0]), abs(b[1] - a[1])) * F * 2) + 1
            for i in range(n + 1):
                t = i / n
                x = int((a[0] + (b[0] - a[0]) * t) * F)
                y = int((a[1] + (b[1] - a[1]) * t) * F)
                if cond is None or cond(x, y):
                    self.put(x, y, c)


# ------------------------------------------------------------------ body
def blob_mask(cx, cy, rx, ry, flat=0.15):
    m = set()
    for y in range(N):
        for x in range(N):
            dx = ((x + 0.5) / F - cx) / rx
            dy = ((y + 0.5) / F - cy) / ry
            if dy > 0:
                dy *= (1.0 + flat)
            else:
                dx *= 1.0 + 0.18 * (-dy)
            if abs(dx) ** 2.4 + abs(dy) ** 2.4 <= 1.0:
                m.add((x, y))
    return m


def edge(m, x, y):
    return any((x + dx, y + dy) not in m for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def shade_body(ic, m, t, cx, cy, rx, ry):
    for (x, y) in m:
        nx = ((x + 0.5) / F - cx) / rx
        ny = ((y + 0.5) / F - cy) / ry
        lit = -(nx * 0.55 + ny * 0.85)
        c = t[2]
        if lit > 0.62:
            c = t[3]
        elif lit < -0.50:
            c = t[1]
        ic.put(x, y, c)
    # bounce light: a lighter band just inside the lower rim
    for (x, y) in m:
        ny = ((y + 0.5) / F - cy) / ry
        if ny > 0.55 and not edge(m, x, y) and edge(m, x, y + 2) if (x, y + 2) else False:
            ic.put(x, y, sh(t[2], 0.06, -0.08))
    for (x, y) in m:
        if edge(m, x, y):
            nx = (x + 0.5) / F - cx
            ny = (y + 0.5) / F - cy
            ic.put(x, y, t[1] if (nx * 0.55 + ny * 0.85) < -1.2 else t[0])
    # glossy highlight streak (top-left) + a small dot
    hx0 = (cx - rx * 0.58) * F
    hy0 = (cy - ry * 0.52) * F
    for (x, y) in ((hx0, hy0 + 2), (hx0 + 1, hy0 + 1), (hx0 + 2, hy0), (hx0 + 3, hy0), (hx0 + 1, hy0 + 2),
                   (hx0 + 2, hy0 + 1)):
        x, y = int(x), int(y)
        if (x, y) in m and not edge(m, x, y):
            ic.put(x, y, t[4])
    x, y = int(hx0 + 5), int(hy0)
    if (x, y) in m and not edge(m, x, y):
        ic.put(x, y, t[3])


def body(ic, base, cx=8.0, cy=8.6, rx=6.3, ry=5.6, flat=0.15):
    t = ramp(base)
    m = blob_mask(cx, cy, rx, ry, flat)
    shade_body(ic, m, t, cx, cy, rx, ry)
    return t, m


# ------------------------------------------------------------------ in-game face
def face(ic, sp, eyes='dot', mouth='smile', cx=8.0, ey=7.6, gap=2.8, my=None, eye_cols=None):
    """eyes: dot | happy (^ ^) | sleep (closed down-arcs) | small.   mouth: smile | o | open | big | cat | flat | none."""
    ink, m_in, tongue = (hx(c) for c in FACE[sp])
    my = ey + 2.6 if my is None else my
    for i, side in enumerate((-1, 1)):
        ex = cx + side * gap
        col = eye_cols[i] if eye_cols else ink
        X, Y = int(ex * F), int(ey * F)
        if eyes == 'dot':          # small upright oval (2x3) + glint at the upper right, like the in-game eye
            for (dx, dy) in ((0, -1), (1, -1), (0, 0), (1, 0), (0, 1), (1, 1)):
                ic.put(X + dx, Y + dy, col)
            ic.put(X + 1, Y - 1, GLINT)
        elif eyes == 'small':
            for (dx, dy) in ((0, 0), (1, 0), (0, 1), (1, 1)):
                ic.put(X + dx, Y + dy, col)
            ic.put(X + 1, Y, sh(GLINT, -0.1))
        elif eyes == 'happy':      # ^
            for (dx, dy) in ((-2, 1), (-1, 0), (0, -1), (1, 0), (2, 1)):
                ic.put(X + dx, Y + dy, col)
        elif eyes == 'sleep':      # closed, curving down ︶
            for (dx, dy) in ((-2, 0), (-1, 1), (0, 1), (1, 1), (2, 0)):
                ic.put(X + dx, Y + dy, col)
    X, Y = int(cx * F), int(my * F)
    if mouth == 'smile':
        for (dx, dy) in ((-3, -1), (-2, 0), (-1, 0), (0, 0), (1, 0), (2, -1)):
            ic.put(X + dx, Y + dy, ink)
    elif mouth == 'flat':
        for dx in (-2, -1, 0, 1):
            ic.put(X + dx, Y, ink)
    elif mouth == 'cat':       # :3 / w
        for (dx, dy) in ((-3, 0), (-2, 1), (-1, 0), (0, 0), (1, 1), (2, 0)):
            ic.put(X + dx, Y + dy, ink)
    elif mouth == 'o':         # small upright oval (surprised / sleeping)
        for (dx, dy) in ((-1, 0), (0, -1), (1, 0), (0, 1)):
            ic.put(X + dx, Y + dy, ink)
        ic.put(X, Y, m_in)
    elif mouth in ('open', 'big'):
        w = 3 if mouth == 'open' else 4
        h = 3 if mouth == 'open' else 5
        for dy in range(h):
            half = w - (1 if dy in (0, h - 1) else 0) - (1 if dy == h - 1 and h > 3 else 0)
            for dx in range(-half, half):
                ic.put(X + dx, Y + dy - 1, m_in)
        for dx in range(-w, w):                                   # upper lip line
            if abs(dx + 0.5) < w - 0.5:
                ic.put(X + dx, Y - 1, ink)
        for dx in range(-w + 1, w - 1):                            # tongue
            ic.put(X + dx, Y + h - 2, tongue)


# ------------------------------------------------------------------ species
def standard(ic, sp, base, eyes='dot', mouth='smile', **kw):
    geo = {k: kw.pop(k) for k in ('cx', 'cy', 'rx', 'ry', 'flat') if k in kw}
    t, m = body(ic, base, **geo)
    face(ic, sp, eyes, mouth, cx=geo.get('cx', 8.0), **kw)
    return t, m


def p_pink(ic):
    standard(ic, 'pink', '#F45D8C', mouth='smile')


def p_honey(ic):
    t, m = body(ic, '#F2B033')
    d = ramp('#FFD86A')
    ic.ellipse(8, 3.9, 3.2, 1.3, d[3], lambda x, y: (x, y) in m)
    ic.ellipse(6.0, 5.2, 0.7, 1.2, d[3], lambda x, y: (x, y) in m)
    ic.ellipse(10.2, 5.0, 0.6, 1.0, d[3], lambda x, y: (x, y) in m)
    ic.ellipse(7.2, 3.6, 1.0, 0.45, d[4])
    face(ic, 'honey', 'dot', 'smile')


def p_puddle(ic):
    drop = ramp('#8FE0FF')
    ic.ellipse(8, 4.6, 1.4, 1.6, drop[2])
    ic.line([(8, 2.2), (8, 3.6)], drop[2])
    ic.line([(7.6, 3.0), (8.3, 3.0)], drop[2])
    ic.put(15, 8, drop[4])
    t, m = body(ic, '#5FC7F0', cx=8.0, cy=10.4, rx=6.9, ry=4.3, flat=0.35)
    face(ic, 'puddle', 'dot', 'smile', ey=9.6)


def p_tabby(ic):
    t = ramp('#979E9F')
    ic.pts([(3, 3), (3, 4), (4, 4), (4, 5), (3, 5), (12, 3), (12, 4), (11, 4), (11, 5), (12, 5)], t[2])
    ic.pts([(3, 3), (12, 3)], t[0])
    ic.pts([(4, 5), (11, 5)], hx('#E8A7A0'))
    ic.flush()
    t, m = body(ic, '#979E9F', cy=9.0)
    for (x0, y0, x1, y1) in ((7.2, 3.6, 7.6, 5.6), (8.6, 3.6, 8.4, 5.4), (5.6, 4.4, 6.2, 5.8), (10.2, 4.4, 9.8, 5.8),
                             (2.6, 9.4, 4.2, 9.6), (13.4, 9.4, 11.8, 9.6), (2.8, 11.2, 4.2, 11.0), (13.2, 11.2, 11.8, 11.0)):
        ic.line([(x0, y0), (x1, y1)], t[1], lambda x, y: (x, y) in m and not edge(m, x, y))
    face(ic, 'tabby', 'happy', 'cat', ey=8.2)


def p_rock(ic):
    r = ramp('#7A8494')
    for (bx, h) in ((3.6, 3.2), (6.8, 4.2), (10.0, 3.4)):
        for y in range(int((5.8 - h) * F), int(5.8 * F)):
            hw = (y / F - (5.8 - h)) / h * 1.4
            for x in range(int((bx - hw) * F), int((bx + hw) * F) + 1):
                ic.put(x, y, r[3] if x < bx * F else r[1])
        ic.put(int(bx * F), int((5.8 - h) * F), r[4])
    t, m = body(ic, '#4F70C3', cy=9.4, ry=5.0)
    face(ic, 'rock', 'sleep', 'flat', ey=8.6)


def p_phosphor(ic):
    w = ramp('#D8D6FF')
    for side in (-1, 1):
        ic.ellipse(8 + side * 6.4, 5.0, 2.2, 1.4, w[3])
        ic.ellipse(8 + side * 6.4, 5.0, 1.0, 0.6, w[4])
    t = ramp('#787CE1')
    ic.line([(6.6, 4.0), (6.0, 1.6)], t[0])
    ic.line([(9.4, 4.0), (10.0, 1.6)], t[0])
    ic.ellipse(5.9, 1.4, 0.7, 0.7, hx('#FFF2A8'))
    ic.ellipse(10.1, 1.4, 0.7, 0.7, hx('#FFF2A8'))
    t, m = body(ic, '#787CE1', cy=9.0)
    cream = ramp('#E8D9C3')
    ic.ellipse(8, 10.4, 3.6, 3.0, cream[2], lambda x, y: (x, y) in m and not edge(m, x, y))
    ic.ellipse(8, 12.2, 3.0, 1.2, cream[1], lambda x, y: (x, y) in m and not edge(m, x, y)
               and ((x + 0.5) / F - 8) ** 2 / 12.96 + ((y + 0.5) / F - 10.4) ** 2 / 9 <= 1)
    face(ic, 'phosphor', 'dot', 'o', ey=8.6)


def p_cotton(ic):
    t = ramp('#E7C68F')
    for ex in (5.6, 10.4):
        for y in range(1, 12):
            for x in range(int((ex - 1.1) * F), int((ex + 1.1) * F)):
                d = (x + 0.5) / F - ex
                inner = abs(d) < 0.45 and 3 <= y <= 9
                ic.put(x, y, hx('#F2B8B0') if inner else (t[3] if d < 0 else t[2]))
        ic.put(int((ex - 1.1) * F), 1, t[0])
    t, m = body(ic, '#E7C68F', cy=10.0, ry=5.0)
    for side in (-1, 1):
        ic.line([(8 + side * 4.2, 11.2), (8 + side * 6.8, 10.8)], t[0])
        ic.line([(8 + side * 4.2, 12.0), (8 + side * 6.8, 12.2)], t[0])
    face(ic, 'cotton', 'dot', 'cat', ey=9.0)


def p_angler(ic):
    fin = ramp('#1F5FB8')
    ic.pts([(7, 3), (8, 3), (8, 2), (9, 2), (9, 3), (10, 3), (10, 4), (9, 4), (8, 4), (7, 4)], fin[2])
    ic.pts([(9, 2), (10, 3)], fin[3])
    ic.flush()
    t = ramp('#2F8FE0')
    ic.line([(4.6, 4.4), (3.6, 2.8), (2.4, 2.4)], t[0])
    ic.ellipse(1.9, 1.9, 1.0, 1.0, hx('#FFE45A'))
    ic.ellipse(1.6, 1.6, 0.4, 0.4, hx('#FFF8C8'))
    t, m = body(ic, '#2F8FE0', cy=9.4, ry=5.0)
    face(ic, 'angler', 'sleep', 'smile', ey=8.4)


def p_batty(ic):
    w = ramp('#3E1C78')
    ic.pts([(4, 3), (4, 4), (5, 4), (3, 2), (11, 3), (11, 4), (10, 4), (12, 2)], w[2])
    ic.pts([(0, 7), (1, 6), (1, 7), (1, 8), (2, 7), (2, 8), (15, 7), (14, 6), (14, 7), (14, 8), (13, 7), (13, 8)], w[2])
    ic.pts([(0, 8), (15, 8), (3, 2), (12, 2)], w[0])
    ic.flush()
    t, m = body(ic, '#5B2E9E', cy=9.2)
    face(ic, 'batty', 'dot', 'o', ey=8.0)
    X, Y = int(8 * F), int(10.6 * F)
    ic.put(X - 3, Y + 1, GLINT)
    ic.put(X + 2, Y + 1, GLINT)


def p_flutter(ic):
    w1, w2, w3 = hx('#F0A020'), hx('#5A2A6A'), hx('#FFD86A')
    for side in (-1, 1):
        ic.ellipse(8 + side * 5.0, 5.0, 3.0, 2.6, w2)          # fore wing
        ic.ellipse(8 + side * 5.0, 5.0, 2.5, 2.1, w1)
        ic.ellipse(8 + side * 5.6, 9.0, 2.0, 1.8, w2)          # hind wing
        ic.ellipse(8 + side * 5.6, 9.0, 1.5, 1.3, w1)
        ic.ellipse(8 + side * 6.0, 4.4, 0.8, 0.8, w3)
        ic.ellipse(8 + side * 6.6, 9.2, 0.5, 0.5, w2)
    t = ramp('#F05535')
    ic.line([(6.8, 4.6), (6.0, 2.4), (5.2, 1.6)], t[0])
    ic.line([(9.2, 4.6), (10.0, 2.4), (10.8, 1.6)], t[0])
    ic.ellipse(5.1, 1.4, 0.6, 0.6, hx('#FFD27A'))
    ic.ellipse(10.9, 1.4, 0.6, 0.6, hx('#FFD27A'))
    t, m = body(ic, '#F05535', cy=9.6, rx=5.8, ry=4.9)
    face(ic, 'flutter', 'happy', 'smile', ey=8.6)


def p_ringtail(ic):
    t1, t2 = ramp('#5A3420'), ramp('#C89A70')
    for i in range(6):
        y0 = 12.6 - i * 1.25
        ic.ellipse(13.6 + 0.35 * math.sin(i), y0, 1.6, 0.75, (t1 if i % 2 == 0 else t2)[2])
    t = ramp('#7A4A30')
    ic.pts([(3, 3), (3, 4), (4, 4), (10, 3), (10, 4), (9, 4)], t[2])
    ic.pts([(3, 3), (10, 3)], t[0])
    ic.flush()
    t, m = body(ic, '#7A4A30', cx=7.4, rx=5.8, cy=9.2)
    muzzle = ramp('#D8B48A')
    ic.ellipse(7.4, 11.0, 2.6, 1.6, muzzle[2], lambda x, y: (x, y) in m and not edge(m, x, y))
    ic.ellipse(7.4, 9.0, 4.4, 1.0, ramp('#3A2418')[2], lambda x, y: (x, y) in m and not edge(m, x, y))
    face(ic, 'ringtail', 'dot', 'cat', cx=7.4, ey=8.6, my=10.8)


def p_boom(ic):
    t, m = body(ic, '#E0302A', cy=8.8)
    crack, glow = hx('#FFD23A'), hx('#FF8A2A')
    inside = lambda x, y: (x, y) in m and not edge(m, x, y)
    for path in ([(3.4, 4.6), (4.6, 5.6), (4.8, 7.0), (3.6, 8.2)], [(11.6, 4.0), (11.2, 5.4), (12.6, 6.6)],
                 [(8.6, 3.2), (8.0, 4.6)], [(3.0, 11.2), (4.4, 12.0), (5.0, 13.2)], [(13.2, 10.2), (12.0, 11.6), (12.4, 12.8)]):
        ic.line([(x + 0.25, y + 0.25) for x, y in path], glow, inside)
        ic.line(path, crack, inside)
    face(ic, 'boom', 'dot', 'big', ey=7.6)


def p_rad(ic):
    aura = ramp('#7CF040')
    for a in range(0, 360, 4):
        if (a // 20) % 2 == 0:
            x = 8 + 7.4 * math.cos(math.radians(a))
            y = 8.6 + 6.9 * math.sin(math.radians(a))
            ic.put(int(x * F), int(y * F), aura[3])
    t, m = body(ic, '#2EA82A', rx=5.7, ry=5.0, cy=8.8)
    core = ramp('#B8FF3A')
    ic.ellipse(8, 11.0, 1.8, 1.4, core[2], lambda x, y: (x, y) in m)
    ic.ellipse(7.6, 10.6, 0.6, 0.5, core[4])
    face(ic, 'rad', 'dot', 'none', ey=7.6)


def p_crystal(ic):
    c = ramp('#3FD8F0')
    for (bx, h, w) in ((3.4, 2.6, 0.9), (6.2, 4.4, 1.1), (9.4, 3.6, 1.0), (12.4, 2.4, 0.8)):
        top = 5.6 - h
        for y in range(int(top * F), int(5.8 * F)):
            hw = (y / F - top) / h * w
            for x in range(int((bx - hw) * F), int((bx + hw) * F) + 1):
                ic.put(x, y, c[3] if x < bx * F else c[1])
        ic.put(int(bx * F), int(top * F), c[4])
    t, m = body(ic, '#4A3EC8', cy=9.4, ry=5.0)
    for (x, y) in ((1.2, 9.4), (14.6, 8.6)):
        ic.ellipse(x, y, 0.7, 0.9, c[2])
    face(ic, 'crystal', 'dot', 'big', ey=8.4)


def p_hunter(ic):
    ears = ramp('#5A3624')
    ic.pts([(2, 1), (2, 2), (3, 2), (2, 3), (3, 3), (4, 3), (2, 4), (3, 4), (4, 4), (5, 4),
            (13, 1), (13, 2), (12, 2), (13, 3), (12, 3), (11, 3), (13, 4), (12, 4), (11, 4), (10, 4)], ears[2])
    ic.pts([(2, 1), (13, 1)], ears[0])
    ic.pts([(3, 3), (12, 3)], hx('#E8B890'))
    ic.flush()
    t, m = body(ic, '#7A5038', cy=9.6, ry=5.0)
    mask = hx('#2A1E1A')
    inside = lambda x, y: (x, y) in m
    ic.ellipse(8, 8.4, 6.2, 1.2, mask, inside)
    for side in (-1, 1):            # yellow eyes in the mask (Hunter's palette eye = yellow)
        X, Y = int((8 + side * 2.8) * F), int(8.0 * F)
        for (dx, dy) in ((0, 0), (1, 0), (-1, 0), (0, 1), (1, 1), (-1, 1)):
            ic.put(X + dx, Y + dy, hx('#F6E462'))
        ic.put(X, Y + 1, hx('#212438'))
        ic.put(X, Y, hx('#212438'))
    face(ic, 'hunter', 'none', 'smile', ey=8.0, my=11.0)


def p_fire(ic):
    f1, f2, f3 = hx('#F2531E'), hx('#F79A1A'), hx('#FFE070')
    for (x, peak, w) in ((2.6, 5.2, 1.3), (4.4, 3.0, 1.4), (6.6, 1.2, 1.6), (8.8, 1.8, 1.5), (11.0, 2.6, 1.5), (13.2, 4.6, 1.3)):
        for y in range(int(peak * F), int(9 * F)):
            hw = min(w, (y / F - peak) * 0.7 + 0.3)
            for xx in range(int((x - hw) * F), int((x + hw) * F) + 1):
                ic.put(xx, y, f1)
        for y in range(int((peak + 1.2) * F), int(9 * F)):
            hw = min(w * 0.55, (y / F - peak - 1.2) * 0.5 + 0.2)
            for xx in range(int((x - hw) * F), int((x + hw) * F) + 1):
                ic.put(xx, y, f2)
        ic.ellipse(x, peak + 2.6, w * 0.3, 0.6, f3)
    t, m = body(ic, '#E2232E', cy=10.6, ry=4.5, flat=0.35)
    face(ic, 'fire', 'small', 'o', ey=9.8, gap=2.2, my=12.0)


def p_quantum(ic):
    b = ramp('#E7B92A')
    ic.ellipse(8, 14.2, 6.6, 1.2, b[1])
    ic.ellipse(8, 14.0, 5.6, 0.8, b[3])
    ic.ellipse(8, 14.0, 3.0, 0.4, b[4])
    t, m = body(ic, '#E7B92A', cy=8.0, ry=5.2)
    sw = hx('#B86E10')
    pts = [(8 + 0.25 * a * math.cos(a), 4.6 + 0.18 * a * math.sin(a)) for a in [i * 0.35 for i in range(4, 22)]]
    ic.line(pts, sw, lambda x, y: (x, y) in m)
    face(ic, 'quantum', 'dot', 'big', ey=7.4)


def p_dervish(ic):
    ring = ramp('#C6A6E6')
    ic.ellipse(8, 11.0, 7.8, 1.6, ring[0])
    ic.ellipse(8, 10.8, 7.4, 1.2, ring[3])
    ic.ellipse(8, 11.3, 7.0, 0.6, ring[1])
    t, m = body(ic, '#8E58B0', cy=8.0, ry=5.2)
    band = ramp('#5E2E86')
    ic.ellipse(8, 9.8, 6.0, 0.35, band[2], lambda x, y: (x, y) in m and not edge(m, x, y))
    # front half of the ring passes in front of the body
    for y in range(N):
        for x in range(N):
            u, v = (x + 0.5) / F, (y + 0.5) / F
            d = ((u - 8) / 7.8) ** 2 + ((v - 11.0) / 1.6) ** 2
            if d <= 1 and v > 11.0:
                ic.put(x, y, ring[0] if d > 0.6 else ring[2])
    face(ic, 'dervish', 'dot', 'big', ey=6.6)


def p_tangle(ic):
    pet = ramp('#F7C21E')
    for a in range(-80, 260, 40):
        r = math.radians(a)
        ic.ellipse(8 + 3.6 * math.cos(r), 3.6 - 1.4 * math.sin(r), 1.7, 1.0, pet[2])
    for a in range(-60, 240, 40):
        r = math.radians(a)
        ic.ellipse(8 + 3.2 * math.cos(r), 3.4 - 1.2 * math.sin(r), 0.8, 0.5, pet[3])
    ic.ellipse(8, 3.4, 1.6, 0.9, hx('#E86A1A'))
    ic.ellipse(7.6, 3.2, 0.5, 0.3, hx('#FFB060'))
    t, m = body(ic, '#2EC27A', cy=9.8, ry=5.0)
    face(ic, 'tangle', 'happy', 'smile', ey=8.8)


def p_mosaic(ic):
    t, m = body(ic, '#3AA6D8', cy=8.8)
    tiles = [ramp('#58D07A'), ramp('#F29A3A'), ramp('#7AE0F0'), ramp('#F2D84A'), ramp('#9A7AE0'), ramp('#E86AA8')]
    seeds = [(4.2, 5.0), (10.4, 4.2), (12.6, 9.4), (4.0, 11.4), (8.4, 12.6), (8.0, 7.8)]
    for (x, y) in m:
        if edge(m, x, y):
            continue
        u, v = (x + 0.5) / F, (y + 0.5) / F
        d = sorted(((u - sx) ** 2 + (v - sy) ** 2, i) for i, (sx, sy) in enumerate(seeds))
        if d[1][0] - d[0][0] < 1.1:
            ic.put(x, y, hx('#DDF2FF'))                       # pale seams
        elif d[0][1] != 5:
            r = tiles[d[0][1]]
            ic.put(x, y, r[3] if (u - seeds[d[0][1]][0]) + (v - seeds[d[0][1]][1]) < -0.6 else r[2])
    for (x, y) in ((3.8, 3.4), (4.6, 3.0)):
        ic.ellipse(x, y, 0.5, 0.4, hx('#F2F0FA'))
    ic.line([(13.6, 1.4), (13.6, 4.0)], hx('#FFF6C0'))
    ic.line([(12.4, 2.7), (14.8, 2.7)], hx('#FFF6C0'))
    face(ic, 'mosaic', 'dot', 'smile', ey=7.6)


def p_saber(ic):
    t, m = body(ic, '#D8B080', cy=8.8)
    mz = ramp('#7A4A2E')
    inside = lambda x, y: (x, y) in m and not edge(m, x, y)
    ic.ellipse(8, 10.6, 3.6, 2.0, mz[2], inside)
    ic.ellipse(6.4, 9.6, 1.2, 0.9, mz[3], inside)
    ic.ellipse(9.6, 9.6, 1.2, 0.9, mz[3], inside)
    for (x, y) in ((6.2, 9.8), (7.0, 10.6), (9.0, 10.6), (9.8, 9.8)):
        ic.put(int(x * F), int(y * F), mz[0])
    tusk = ramp('#F4EEDC')
    for tx in (6.6, 9.4):
        for y in range(int(11.4 * F), int(14.6 * F)):
            ic.put(int(tx * F), y, tusk[2])
            ic.put(int(tx * F) + 1, y, tusk[1])
        ic.put(int(tx * F), int(14.6 * F), tusk[1])
    face(ic, 'saber', 'small', 'none', ey=7.0, gap=2.4)


def p_yolky(ic):
    w = ramp('#F4F0E6')
    white = blob_mask(8, 12.3, 7.6, 2.7, 0.0)
    for (x, y) in white:
        ic.put(x, y, w[2] if y < 26 else w[1])
    for (x, y) in white:
        if edge(white, x, y):
            ic.put(x, y, w[0] if y >= 24 else w[1])
    t, m = body(ic, '#F2C81E', cx=8, cy=9.4, rx=5.0, ry=4.4, flat=0.4)
    face(ic, 'yolky', 'sleep', 'none', ey=9.0, gap=2.2)


def p_twin(ic):
    for (x, y, c, l) in ((1.9, 2.5, '#E83A4A', '#FF9AA0'), (14.0, 13.2, '#2E7AD8', '#9AC8FF')):
        ic.ellipse(x, y, 1.3, 1.3, ramp(c)[0])
        ic.ellipse(x, y, 1.0, 1.0, hx(c))
        ic.ellipse(x - 0.4, y - 0.4, 0.4, 0.4, hx(l))
    t, m = body(ic, '#E83A4A', cy=9.0)
    b = ramp('#2E7AD8')
    for (x, y) in m:
        u, v = (x + 0.5) / F, (y + 0.5) / F
        if u - 8 > -(v - 9.0) * 1.0 + 0.4 * math.sin(v * 1.3):
            c = ic.get(x, y)
            idx = t.index(c) if c in t else 2
            ic.put(x, y, b[idx])
    face(ic, 'twin', 'dot', 'big', ey=7.8, eye_cols=[hx('#1B4FD8'), hx('#E8283C')])


def p_sloomber(ic):
    t, m = body(ic, '#B89AE8', cy=8.0, ry=5.0)
    cl = ramp('#E6D6FF')
    for (cx, cy, r) in ((3.0, 12.4, 2.2), (6.8, 13.2, 2.4), (10.8, 12.8, 2.3), (13.8, 11.2, 1.6), (1.2, 11.2, 1.4)):
        ic.ellipse(cx, cy, r + 0.25, r + 0.25, cl[1])
    for (cx, cy, r) in ((3.0, 12.4, 2.2), (6.8, 13.2, 2.4), (10.8, 12.8, 2.3), (13.8, 11.2, 1.6), (1.2, 11.2, 1.4)):
        ic.ellipse(cx, cy, r, r, cl[2])
        ic.ellipse(cx - r * 0.3, cy - r * 0.35, r * 0.45, r * 0.35, cl[4])
    s = hx('#FFF6C8')
    ic.line([(13.2, 1.6), (13.2, 4.4)], s)
    ic.line([(11.8, 3.0), (14.6, 3.0)], s)
    face(ic, 'sloomber', 'sleep', 'o', ey=6.8, my=9.2)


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
        ic = Icon(name)
        fn(ic)
        ic.flush()
        ic.im.save(os.path.join(OUT, name + '_slime_spawn_egg.png'))
        sheet.alpha_composite(ic.im.resize((128, 128), Image.NEAREST), ((i % 8) * 140 + 6, (i // 8) * 140 + 6))
    sheet.save(os.path.join(PREVIEW, 'slime_icons.png'))
    print('wrote', len(SPECIES), 'slime icons (32x32)')


if __name__ == '__main__':
    main()
