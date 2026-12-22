"""Paint the SR2 chicken textures on the vanilla 26.3 chicken UV layout.

Adult: 64x32 (AdultChickenModel + SRChickenRenderer parts), chick: 16x16 (BabyChickenModel).
Breeds differ in beak, comb, face (expression) and plumage. Colours sampled from the SR2
Slimepedia icons in docs/art_spec_v7/references/chickens/sr2/.
Mob texture rules (minecraft-texture-crafter mob guide): 3-5 tones per material, stepped,
no painted top-left light, no outlines, patterns continue across faces.

Run:  python3 docs/art_spec_v7/chickens/paint_chickens.py
"""
import colorsys
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
sys.path.insert(0, os.path.join(ROOT, 'docs', 'art_spec_v7'))
from hand_painted import locked  # noqa: E402  hand-painted icons are never overwritten
OUT = os.path.join(ROOT, 'src/main/resources/assets/mcslime/textures/entity/chicken')
EGG_OUT = os.path.join(ROOT, 'src/main/resources/assets/mcslime/textures/item')
PREVIEW = os.path.join(os.path.dirname(__file__), 'previews')


def hx(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def shift(c, dv=0.0, ds=0.0, dh=0.0):
    r, g, b = [x / 255 for x in c]
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    h = (h + dh) % 1.0
    s = min(1, max(0, s + ds))
    v = min(1, max(0, v + dv))
    r, g, b = colorsys.hsv_to_rgb(h, s, v)
    return (round(r * 255), round(g * 255), round(b * 255))


def ramp(base):
    """4 stepped tones dark -> light (mob guide sec. 5): shadows more saturated and hue-shifted
    10-15 deg (warm hues toward red, cool hues toward violet), lights toward yellow and desaturated."""
    c = hx(base) if isinstance(base, str) else base
    h, sat, v = colorsys.rgb_to_hsv(*[x / 255 for x in c])
    cool = 0.40 < h < 0.85
    d = 0.035 if cool else -0.03          # shadow hue direction
    lt = -0.015 if cool else 0.02         # light hue direction (toward warm/yellow)
    ds = 0.10 if sat > 0.08 else 0.05     # near-white plumage: shadow becomes a warm grey
    return [shift(c, -0.15, ds + 0.04, d), shift(c, -0.065, ds * 0.6, d * 0.5), c,
            shift(c, 0.05 if v < 0.92 else 0.03, -0.07, lt)]


def faces(u, v, w, h, d):
    return {
        'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d),
        'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
        'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h),
    }


class Tex:
    def __init__(self, w, h, seed):
        self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        self.rng = random.Random(seed)

    def px(self, x, y, c):
        self.im.putpixel((x, y), tuple(c) + (255,))

    def get(self, x, y):
        return self.im.getpixel((x, y))[:3]

    def fill(self, rect, tones, grain=0.30, base=2):
        """Fill with the base tone plus clustered 2-px feather tufts (one step up / down)."""
        x0, y0, w, h = rect
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                self.px(x, y, tones[base])
        n = int(w * h * grain / 2)
        for _ in range(n):
            x = x0 + self.rng.randrange(w)
            y = y0 + self.rng.randrange(h)
            t = tones[base - 1] if self.rng.random() < 0.55 else tones[min(base + 1, len(tones) - 1)]
            self.px(x, y, t)
            if x + 1 < x0 + w and self.rng.random() < 0.6:
                self.px(x + 1, y, t)

    def feather_rows(self, rect, tones, every=2, offset=0, vertical=True):
        """Scalloped feather rows: a darker pixel run every few rows (like the vanilla chicken)."""
        x0, y0, w, h = rect
        for y in range(y0, y0 + h):
            if (y - y0 + offset) % every:
                continue
            for x in range(x0, x0 + w):
                if (x + y) % 3 == 0:
                    self.px(x, y, tones[1])


def hsh(*a):
    h = 2166136261
    for x in a:
        h = ((h ^ (x & 0xffffffff)) * 16777619) & 0xffffffff
    return h


def scales(t, rect, tones, cw=3, ch=3, tip='down', strength=1.0, seed=0, hi=0.5):
    """Overlapping scale feathers (mob guide sec. 6), tips toward the tail.
    Each 3x3 feather is a U-shaped scallop: shadowed sides on the middle row, shadowed tip at the
    bottom centre, a light quill at the root; rows are staggered by half a feather so they interlock.
    tip='down'/'up'/'left'/'right' = direction the feather tips point inside the face."""
    x0, y0, w, h = rect
    stamp = [[2, 3, 2],
             [1, 2, 1],
             [2, 1, 2]]
    for y in range(h):
        for x in range(w):
            if tip in ('down', 'up'):
                a, b = y, x
            else:
                a, b = x, y
            if tip == 'up':
                a = h - 1 - a
            elif tip == 'left':
                a = w - 1 - a
            row = a // ch
            b2 = b + (row % 2) * (cw // 2 + (cw % 2) // 2 if cw > 2 else 1)
            col = b2 // cw
            ia, ib = a % ch, b2 % cw
            k = hsh(seed, row, col)
            ia3 = min(2, ia * 3 // ch)
            ib3 = min(2, ib * 3 // cw)
            tone = stamp[ia3][ib3]
            if tone == 3 and (k % 100) >= hi * 100:
                tone = 2
            if tone == 1 and ia3 == 2 and (k >> 7) % 3 == 0 and strength >= 0.6:
                tone = 0                        # a few deeper tips for depth
            if strength < 0.6 and tone == 1 and ia3 == 1:
                tone = 2                        # soft variant: only the tip shows
            t.px(x0 + x, y0 + y, tones[tone])


def band(t, rect, tones, side, k=1, tone=1):
    """Darken (or lighten) k rows/cols along one edge of a face: contact shadow / belly band."""
    x0, y0, w, h = rect
    for i in range(k):
        if side in ('bottom', 'top'):
            yy = y0 + h - 1 - i if side == 'bottom' else y0 + i
            for x in range(x0, x0 + w):
                t.px(x, yy, tones[tone])
        else:
            xx = x0 + w - 1 - i if side == 'right' else x0 + i
            for y in range(y0, y0 + h):
                t.px(xx, y, tones[tone])


def down(t, rect, tones, seed, base=2, light=0.18, dark=0.12):
    """Soft down / short head feathers: base tone with 1x2 tufts one step lighter or darker."""
    x0, y0, w, h = rect
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            t.px(x, y, tones[base])
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            k = hsh(seed, x, y) % 1000 / 1000
            if k < light:
                t.px(x, y, tones[min(base + 1, 3)])
                if y + 1 < y0 + h and (hsh(seed, y, x) & 1):
                    t.px(x, y + 1, tones[min(base + 1, 3)])
            elif k > 1 - dark:
                t.px(x, y, tones[max(base - 1, 0)])


def blob(t, x, y, r, tones, clip):
    """A rounded patch with a 1-step softened rim (Thundercluck patches, Stony pebbles)."""
    x0, y0, w, h = clip
    for yy in range(int(y - r - 1), int(y + r + 2)):
        for xx in range(int(x - r - 1), int(x + r + 2)):
            if not (x0 <= xx < x0 + w and y0 <= yy < y0 + h):
                continue
            d = math.hypot(xx - x, yy - y)
            if d <= r - 0.3:
                t.px(xx, yy, tones[0] if d < r - 1.2 else tones[1])
            elif d <= r + 0.5:
                t.px(xx, yy, tones[2])


# ---------------------------------------------------------------- adult layout
HEAD = faces(0, 0, 4, 6, 3)
BODY = faces(0, 9, 6, 8, 6)       # rotated: top=chest, bottom=rear, front=belly, back=top of back
WING = faces(24, 13, 1, 4, 6)
LEG = faces(26, 0, 3, 5, 3)
COMB = (40, 0, 10, 8)
TAIL = (38, 9, 10, 7)
SPIKE = (0, 23, 4, 3)
EYE_DARK = hx('#2B2233')
# (x, y, tone) of the opaque leg pixels in vanilla chicken_temperate.png (everything else transparent)
VANILLA_LEG = [(33, 0, 3), (32, 1, 3), (33, 1, 3), (34, 1, 3), (32, 2, 2), (33, 2, 3), (34, 2, 2),
               (36, 3, 0), (36, 4, 1), (36, 5, 1), (36, 6, 2), (36, 7, 2)]
EYE_GLINT = hx('#F4F1F8')

BREEDS = {
    'hen_hen': dict(head='#F1E9DC', body='#F1E9DC', back='#E9DFCE', wing='#E7DCCA', tail='#E9DFCE',
                    comb='#D2433D', wattle='#D2433D', beak='#F0A23E', face='normal'),
    'roostro': dict(head='#956248', neck='#956248', body='#44655D', back='#3F5A4E', chest='#DBA573',
                    belly='#4A6A60', wing='#405548', tail='#3B5C55', tail_tip='#2F8C7A',
                    comb='#C23E3D', wattle='#C23E3D', beak='#E9A03F', face='normal'),
    'stony_hen': dict(head='#58626E', neck='#58626E', body='#F2EDE3', back='#EAE3D6', wing='#E6DFD2',
                      tail='#E6DFD2', comb='#A9ABA6', beak='#8A9099', spots='#B1ACA0', face='normal'),
    'sea_hen': dict(head='#F3EBDF', body='#F3EBDF', back='#6897BD', side_top='#6897BD', wing='#6897BD',
                    wing_tip='#4F6882', tail='#5F8AB0', beak='#F0B45E', beak_tip='#D9503F', face='normal'),
    'briar_hen': dict(head='#E9D4B8', body='#DDC2A3', back='#9B7158', wing='#9B7158', tail='#8E6550',
                      streak='#6A4634', comb='#B0463F', wattle='#B0463F', beak='#E9A03F', face='brow',
                      brow='#6A4634'),
    'painted_hen': dict(head='#558BB5', neck='#558BB5', chest='#4F84AE', body='#F47E00', back='#E87100',
                        wing='#F07800', tail='#E26C00', front_half='#558BB5', comb='#57498E',
                        beak='#E8A040', face='normal'),
    'candied_hen': dict(head='#FFD1FF', body='#FFCDFB', back='#FFB8FA', wing='#FFB2F6', tail='#FFB2F6',
                        comb='#ED64E0', comb2='#FFE3FD', beak='#ED64E0', sparkle='#FFFFFF', face='sparkle'),
    'thundercluck': dict(head='#F3EEE4', body='#F3EEE4', back='#ECE4D4', wing='#E9E0CF', tail='#E9E0CF',
                         comb='#7FA56E', spikes='#7FA56E', spots='#46704C', beak='#E8A040',
                         zig='#FFF1C8', face='normal'),
    'elder_hen': dict(head='#8A817E', body='#7B7373', back='#71594C', wing='#6A625F', tail='#6A5A50',
                      comb='#9B897D', wattle='#A07C78', beak='#B48C62', face='sleepy'),
    'elder_roostro': dict(head='#9B8B81', neck='#9B8B81', body='#7B7373', back='#71584A', chest='#99897F',
                          wing='#6A625E', tail='#6A5448', tail_tip='#5A4A42', comb='#A3928A', wattle='#A07C78',
                          beak='#B48C62', face='sleepy'),
}


def paint_eyes(t, style, cfg):
    # front-face outer corners (x=3, x=6) on row 4 plus the wrap onto the side faces (x=2, x=7)
    if style == 'sleepy':
        line = shift(hx(cfg['head']), -0.38)
        for x in (1, 2, 3, 6, 7, 8):
            t.px(x, 4, line)
        return
    for x in (3, 6, 2, 7):
        t.px(x, 4, EYE_DARK)
    if style == 'sparkle':
        t.px(2, 3, EYE_GLINT)
        t.px(7, 3, EYE_GLINT)
    if style == 'brow':
        b = hx(cfg['brow'])
        for x in (2, 3, 6, 7):
            t.px(x, 3, b)
    if style == 'angry':
        b = hx(cfg.get('brow', '#3A2E2A'))
        for x in (4, 5):
            t.px(x, 3, b)
        t.px(3, 3, b)
        t.px(6, 3, b)


def paint_adult(name, cfg):
    t = Tex(64, 32, name)
    head = ramp(cfg['head'])
    body = ramp(cfg['body'])
    back = ramp(cfg.get('back', cfg['body']))
    wing = ramp(cfg.get('wing', cfg['body']))
    tail = ramp(cfg.get('tail', cfg['body']))

    seed = hsh(*[ord(ch) for ch in name])
    # head: short soft feathers; crown a touch lighter; neck ruff = scale row on the lower 2 rows
    for f, r in HEAD.items():
        down(t, r, head, seed + len(f), light=0.14, dark=0.10)
    down(t, HEAD['top'], head, seed + 7, base=2, light=0.35, dark=0.0)
    neck = ramp(cfg['neck']) if 'neck' in cfg else head
    for f in ('right', 'left', 'back'):
        x0, y0, w, h = HEAD[f]
        scales(t, (x0, y0 + 3, w, 3), neck, cw=3, ch=3, tip='down', seed=seed + 11, hi=0.4)
    if 'neck' in cfg:
        x0, y0, w, h = HEAD['front']
        for x in range(x0, x0 + w):
            for y in (y0 + 5,):
                if t.get(x, y) == head[2] or True:
                    t.px(x, y, neck[2])
    down(t, HEAD['bottom'], neck, seed + 3, base=1, light=0.2, dark=0.0)

    # body (rotated): back = top of the back, sides, chest, belly, rear
    chest = ramp(cfg.get('chest', cfg['body']))
    belly = ramp(cfg.get('belly', cfg['body']))
    scales(t, BODY['back'], back, cw=3, ch=3, tip='down', seed=seed + 21, hi=0.55)
    for f in ('right', 'left'):
        scales(t, BODY[f], body, cw=3, ch=3, tip='down', seed=seed + 23, hi=0.45)
    # sides: the column next to the belly is in shadow, the one next to the back catches light
    band(t, BODY['right'], body, 'right', 1, 1)
    band(t, BODY['left'], body, 'left', 1, 1)
    band(t, BODY['right'], body, 'left', 1, 3)
    band(t, BODY['left'], body, 'right', 1, 3)
    scales(t, BODY['top'], chest, cw=2, ch=2, tip='down', seed=seed + 25, hi=0.4, strength=0.5)
    down(t, BODY['front'], belly, seed + 27, base=1, light=0.22, dark=0.05)
    band(t, BODY['front'], belly, 'bottom', 1, 0)          # under the tail
    down(t, BODY['bottom'], tail, seed + 29, base=1, light=0.2, dark=0.1)
    if 'side_top' in cfg:   # Sea Hen: blue saddle over the back half of the sides, scale edge
        st = ramp(cfg['side_top'])
        for f, cols in (('right', (0, 1, 2)), ('left', (15, 16, 17))):
            x0, y0, w, h = BODY[f]
            scales(t, (cols[0], y0, 3, h), st, cw=3, ch=3, tip='down', seed=seed + 31, hi=0.4)
    if 'front_half' in cfg:  # Painted Hen: blue fore-quarters, ragged scale border into the orange
        fh = ramp(cfg['front_half'])
        for f in ('right', 'left', 'back', 'front'):
            x0, y0, w, h = BODY[f]
            scales(t, (x0, y0, w, 3), fh, cw=3, ch=3, tip='down', seed=seed + 33, hi=0.4)
            for x in range(x0, x0 + w):
                if hsh(seed, x) % 2:
                    t.px(x, y0 + 3, fh[1])
        scales(t, BODY['top'], fh, cw=2, ch=2, tip='down', seed=seed + 35, hi=0.4, strength=0.5)

    # wings: coverts (2x2 scales) on the top 2 rows, primaries = long feathers pointing back
    tipc = ramp(cfg['wing_tip']) if 'wing_tip' in cfg else wing
    for f, back_edge in (('right', 'left'), ('left', 'right')):
        x0, y0, w, h = WING[f]
        scales(t, (x0, y0, w, 2), wing, cw=2, ch=2, tip=back_edge, seed=seed + 41, hi=0.5)
        for y in (y0 + 2, y0 + 3):
            for i in range(w):
                x = x0 + i if back_edge == 'left' else x0 + w - 1 - i   # i = 0 at the wing tip
                tones = tipc if i < 3 else wing
                c = tones[2] if (y - y0) % 2 == 0 else tones[1]
                if i == 0:
                    c = tones[0] if y == y0 + 3 else tones[1]
                t.px(x, y, c)
            # quill gap between the two primary rows
        t.px(x0 + (w // 2), y0 + 2, wing[3])
    for f in ('top', 'bottom', 'front', 'back'):
        down(t, WING[f], wing, seed + 45, base=2 if f == 'top' else 1, light=0.2, dark=0.0)

    # tail: long feathers, light shafts, darker tips at the top
    x0, y0, w, h = TAIL
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            c = tail[2] if x % 2 == 0 else tail[1]
            if y - y0 < 2:
                c = tail[3] if x % 3 == 0 else tail[2]
            t.px(x, y, c)
    if 'tail_tip' in cfg:
        tt = ramp(cfg['tail_tip'])
        for x in range(x0, x0 + w):
            for y in range(y0 + 2, y0 + 4):
                t.px(x, y, tt[2] if x % 2 == 0 else tt[1])
            t.px(x, y0 + 1, tt[3] if x % 3 == 0 else tt[2])

    # legs: vanilla 26.3 leg is a see-through 3x5x3 box with a thin leg + foot drawn in it
    legs = ramp('#E8A040')
    for (x, y, k) in VANILLA_LEG:
        t.px(x, y, legs[k])

    # beak (front / tip may be coloured), wattle, comb
    beak = ramp(cfg['beak'])
    t.fill((14, 0, 12, 6), beak, grain=0.15)
    if 'beak_tip' in cfg:     # Sea Hen long beak (2x2x4): tip = front face + the column next to it
        bt = ramp(cfg['beak_tip'])
        for (x, y) in [(18, 4), (19, 4), (18, 5), (19, 5), (17, 4), (17, 5), (20, 4), (20, 5),
                       (18, 3), (19, 3)]:
            t.px(x, y, bt[2])
    if 'zig' in cfg:          # Thundercluck beak (2x2x3, texOffs 14,0): two-tone, flipped at the base
        bl = shift(hx(cfg['beak']), 0.12, -0.28, 0.02)    # light (upper)
        bd = shift(hx(cfg['beak']), -0.24, 0.10, -0.03)   # dark (lower)
        # side faces: right x=14..16 (x=14 next to the head), left x=19..21 (x=21 next to the head)
        for x in list(range(14, 17)) + list(range(19, 22)):
            at_body = x in (14, 21)
            t.px(x, 3, bd if at_body else bl)
            t.px(x, 4, bl if at_body else bd)
        for x in (17, 18):        # front (tip)
            t.px(x, 3, bl)
            t.px(x, 4, bd)
        for x in (17, 18):        # top face light, bottom face dark (3 rows: y=0..2, the row y=0 is at the head)
            for y in range(0, 3):
                t.px(x, y, bl if y > 0 else bd)
        for x in (19, 20):
            for y in range(0, 3):
                t.px(x, y, bd if y > 0 else bl)
    if 'wattle' in cfg:
        t.fill((14, 4, 6, 3), ramp(cfg['wattle']), grain=0.2)

    comb = ramp(cfg.get('comb', cfg['head']))
    t.fill(COMB, comb, grain=0.25)
    if name == 'candied_hen':
        light = hx(cfg['comb2'])
        for (fx, fy) in ((40, 4), (45, 4)):   # the two big faces of the lollipop disc
            for y in range(4):
                for x in range(4):
                    a = math.atan2(y - 1.5, x - 1.5) / (2 * math.pi)
                    r = math.hypot(x - 1.5, y - 1.5)
                    on = ((a + r * 0.42) % 1.0) < 0.5
                    t.px(fx + x, fy + y, light if on else comb[2])
    if name == 'stony_hen':     # pebbles: rounded light tops, darker bases
        x0, y0, w, h = COMB
        for x in range(x0, x0 + w):
            t.px(x, y0 + 7, comb[0])

    if 'spikes' in cfg:
        t.fill(SPIKE, ramp(cfg['spikes']), grain=0.2)

    # patterns that cross faces (mob guide sec. 6: 3-8 px patches with a 1-step rim)
    if name == 'thundercluck':
        sp = ramp(cfg['spots'])
        mid = [sp[1], sp[2], shift(sp[3], 0.30, -0.35)]
        # patches placed on the back, sides and wings so they meet across the edges
        # irregular patches: two overlapping blobs each; the back patch runs off both edges onto the sides
        for (x, y, r, clip) in [(19, 17, 2.0, BODY['back']), (21, 18, 1.6, BODY['back']), (22, 21, 1.6, BODY['back']),
                                (0, 17, 1.8, BODY['right']), (1, 19, 1.4, BODY['right']), (4, 21, 1.4, BODY['right']),
                                (17, 17, 1.8, BODY['left']), (16, 19, 1.4, BODY['left']), (13, 21, 1.4, BODY['left']),
                                (26, 20, 1.5, WING['right']), (34, 20, 1.5, WING['left']),
                                (11, 5, 1.5, HEAD['back']), (0, 6, 1.3, HEAD['right']), (9, 6, 1.3, HEAD['left'])]:
            blob(t, x, y, r, mid, clip)
    if name == 'stony_hen':
        sp = ramp(cfg['spots'])
        peb = [sp[0], sp[1], sp[2]]
        for (x, y, r, clip) in [(19, 16, 1.0, BODY['back']), (22, 19, 1.0, BODY['back']), (20, 21, 0.8, BODY['back']),
                                (1, 16, 0.9, BODY['right']), (16, 16, 0.9, BODY['left']),
                                (25, 19, 0.8, WING['right']), (35, 19, 0.8, WING['left'])]:
            blob(t, x, y, r, peb, clip)
    if 'streak' in cfg:   # Briar: dark brown feather tips = thorny streaks along back and wings
        s_ = ramp(cfg['streak'])
        for r in (BODY['back'], BODY['right'], BODY['left']):
            x0, y0, w, h = r
            for y in range(y0, y0 + h):
                for x in range(x0, x0 + w):
                    # short diagonal thorn strokes (2 px) running toward the tail, staggered
                    band_ = (y - y0) // 3
                    if (y - y0) % 3 in (1, 2) and (x - (y - y0) + band_ * 2) % 4 == 0:
                        t.px(x, y, s_[1] if (y - y0) % 3 == 1 else s_[0])
        for f in ('right', 'left'):
            x0, y0, w, h = WING[f]
            for x in range(x0, x0 + w):
                if x % 2:
                    t.px(x, y0 + 1, s_[1])
        x0, y0, w, h = TAIL
        for x in range(x0, x0 + w, 2):
            t.px(x, y0 + 3, s_[1])
            t.px(x, y0 + 4, s_[1])
    if 'sparkle' in cfg:   # Candied: tiny 4-point sparkles, bright centre + pale arms
        s_ = hx(cfg['sparkle'])
        arm = shift(body[3], 0.0, -0.10)
        for (x, y) in [(20, 17), (2, 19), (15, 20), (27, 20), (33, 21), (9, 12)]:
            t.px(x, y, s_)
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                t.px(x + dx, y + dy, arm)

    paint_eyes(t, cfg['face'], cfg)
    return t.im


# ---------------------------------------------------------------- chicks (16x16)
CHICK = dict(base='#ECA654', face='normal')
CHICKS = {
    'chickadoo': dict(),
    'stony_chick': dict(spots='#C28644'),
    'sea_chick': dict(wing='#7B9AC0', back='#7B9AC0', beak_tip='#D9503F'),
    'briar_chick': dict(lower='#B0703A', brow='#7A4524', face='brow'),
    'painted_chick': dict(front='#6A84A8', head_top='#4E6A92'),
    'candied_chick': dict(base='#FFCFFC', wing='#FFB3FF', beak='#E070C8'),
    'thunder_chick': dict(wing='#7E7944', back='#7E7944', face='angry', brow='#4A3A24'),
}
C_FACES = faces(0, 0, 4, 4, 4)


def paint_chick(name, cfg):
    cfg = dict(CHICK, **cfg)
    t = Tex(16, 16, name)
    base = ramp(cfg['base'])
    seed = hsh(*[ord(ch) for ch in name])
    # fluffy down: 1x2 tufts, crown lighter, the bottom row of every side a darker band (mob guide sec. 4)
    for f, r in C_FACES.items():
        down(t, r, base, seed + len(f), light=0.30, dark=0.04)
    down(t, C_FACES['top'], base, seed + 3, light=0.45, dark=0.0)
    down(t, C_FACES['bottom'], base, seed + 5, base=1, light=0.15, dark=0.1)
    for f in ('right', 'front', 'left', 'back'):
        band(t, C_FACES[f], base, 'bottom', 1, 1)
    # tuft of down sticking up on the crown edge
    for (x, y) in [(5, 3), (6, 3), (5, 0)]:
        t.px(x, y, base[3])
    if 'back' in cfg:
        b = ramp(cfg['back'])
        down(t, C_FACES['back'], b, seed + 7, light=0.2, dark=0.12)
        down(t, C_FACES['top'], b, seed + 9, light=0.3, dark=0.05)
        band(t, C_FACES['back'], b, 'bottom', 1, 1)
        # the colour wraps onto the back columns of both sides (pattern continues across faces)
        for y in range(4, 8):
            t.px(0, y, b[2])
            t.px(11, y, b[2])
    if 'front' in cfg:   # Painted chick: blue face & chest, darker blue crown
        fr = ramp(cfg['front'])
        t.fill(C_FACES['front'], fr, grain=0.2)
        for x in (3, 8):
            for y in range(4, 8):
                t.px(x, y, fr[2])
        t.fill((4, 2, 4, 2), ramp(cfg['head_top']), grain=0.2)
    if 'lower' in cfg:   # Briar chick: dark brown lower half all round
        lo = ramp(cfg['lower'])
        for x in range(0, 16):
            for y in (6, 7):
                t.px(x, y, lo[2] if (x + y) % 3 else lo[1])
    if 'spots' in cfg:   # Stony chick: brown pebble spots around the eyes and on top
        sp = ramp(cfg['spots'])
        for (x, y) in [(5, 4), (6, 4), (2, 5), (9, 5), (5, 1), (6, 2), (14, 5), (1, 6), (10, 6)]:
            t.px(x, y, sp[2])
    # wings (1x2 planes at x=6 and x=8, rows 8-9)
    w = ramp(cfg.get('wing', shift(hx(cfg['base']), -0.08)))
    for (x, y) in [(6, 8), (6, 9), (8, 8), (8, 9)]:
        t.px(x, y, w[1] if y == 9 else w[2])
    # legs + feet
    leg = ramp('#C07933')
    for (x, y) in [(1, 0), (1, 1), (0, 2), (2, 2), (0, 3), (2, 3)]:
        t.px(x, y, leg[2] if y < 2 else leg[1])
    # beak 2x1x1 at (10,8)
    bk = ramp(cfg.get('beak', '#D58D40'))
    for (x, y) in [(11, 8), (12, 8), (13, 8), (14, 8), (10, 9), (11, 9), (12, 9), (13, 9), (14, 9), (15, 9)]:
        t.px(x, y, bk[2] if y == 8 else bk[1])
    if 'beak_tip' in cfg:
        for (x, y) in [(11, 9), (12, 9)]:
            t.px(x, y, hx(cfg['beak_tip']))
    # eyes: front corners (4,5) (7,5), like the vanilla chick
    for (x, y) in [(4, 5), (7, 5)]:
        t.px(x, y, EYE_DARK)
    if cfg['face'] == 'brow':
        for (x, y) in [(4, 4), (7, 4)]:
            t.px(x, y, hx(cfg['brow']))
    if cfg['face'] == 'angry':
        b = hx(cfg['brow'])
        for (x, y) in [(5, 4), (6, 4), (4, 4), (7, 4)]:
            t.px(x, y, b)
    return t.im


# ---------------------------------------------------------------- spawn eggs (16x16 face icons)
def paint_egg(name, cfg, adult=True):
    """Recolour the existing Hen Hen spawn-egg face icon per breed."""
    src = Image.open(os.path.join(EGG_OUT, 'hen_hen_spawn_egg.png')).convert('RGBA')
    body = ramp(cfg.get('head', cfg.get('base', '#ECA654')))
    out_tone = ramp(shift(body[0], -0.15))
    m = {
        (242, 239, 230): body[2], (250, 249, 245): body[3], (247, 245, 252): body[3], (217, 214, 204): body[1],
        (158, 166, 181): out_tone[2], (92, 99, 115): out_tone[1],
        (255, 122, 38): hx(cfg.get('beak', '#E9A03F')),
    }
    comb = cfg.get('comb')
    m[(255, 77, 94)] = hx(comb) if comb else body[2]
    im = Image.new('RGBA', src.size, (0, 0, 0, 0))
    for y in range(src.size[1]):
        for x in range(src.size[0]):
            p = src.getpixel((x, y))
            if p[3] == 0:
                continue
            c = m.get(p[:3], p[:3])
            im.putpixel((x, y), tuple(c) + (255,))
    return im


def save_egg(im, name):
    p = os.path.join(EGG_OUT, name + '_spawn_egg.png')
    if not locked(p):
        im.save(p)


def main():
    os.makedirs(PREVIEW, exist_ok=True)
    sheet = Image.new('RGBA', (2 * 520, ((len(BREEDS) + 1) // 2) * 270), (44, 46, 56, 255))
    for i, (name, cfg) in enumerate(BREEDS.items()):
        im = paint_adult(name, cfg)
        im.save(os.path.join(OUT, name + '.png'))
        sheet.alpha_composite(im.resize((512, 256), Image.NEAREST), ((i % 2) * 520, (i // 2) * 270))
        if name not in ('hen_hen', 'roostro'):
            save_egg(paint_egg(name, cfg), name)
    sheet.save(os.path.join(PREVIEW, 'adult_textures.png'))
    cs = Image.new('RGBA', (len(CHICKS) * 136, 136), (44, 46, 56, 255))
    for i, (name, cfg) in enumerate(CHICKS.items()):
        im = paint_chick(name, cfg)
        im.save(os.path.join(OUT, name + '.png'))
        cs.alpha_composite(im.resize((128, 128), Image.NEAREST), (i * 136, 0))
        if name != 'chickadoo':
            save_egg(paint_egg(name, dict(CHICK, **cfg), adult=False), name)
    cs.save(os.path.join(PREVIEW, 'chick_textures.png'))
    print('wrote', len(BREEDS), 'adult +', len(CHICKS), 'chick textures')


if __name__ == '__main__':
    main()
