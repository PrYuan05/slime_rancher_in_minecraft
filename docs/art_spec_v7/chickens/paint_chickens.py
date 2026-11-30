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

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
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
    """4 stepped tones dark -> light with a small hue shift (shadows cooler, lights warmer)."""
    c = hx(base) if isinstance(base, str) else base
    return [shift(c, -0.20, 0.06, -0.015), shift(c, -0.09, 0.03, -0.006), c, shift(c, 0.06, -0.07, 0.008)]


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

    # head: all six faces; neck (lower rows of the side/back) may differ
    for f, r in HEAD.items():
        t.fill(r, head, grain=0.22)
    if 'neck' in cfg:
        neck = ramp(cfg['neck'])
        for f in ('right', 'left', 'back', 'front'):
            x0, y0, w, h = HEAD[f]
            t.fill((x0, y0 + 4, w, 2), neck, grain=0.3)

    # body: chest, rear, sides, belly, back
    chest = ramp(cfg.get('chest', cfg['body']))
    belly = ramp(cfg.get('belly', cfg['body']))
    t.fill(BODY['top'], chest, grain=0.25)
    t.fill(BODY['bottom'], tail, grain=0.25)
    t.fill(BODY['front'], belly, grain=0.18, base=2)
    t.fill(BODY['back'], back, grain=0.32)
    t.feather_rows(BODY['back'], back, every=2)
    for f in ('right', 'left'):
        t.fill(BODY[f], body, grain=0.28)
        t.feather_rows(BODY[f], body, every=2, offset=1)
    if 'side_top' in cfg:   # Sea Hen: blue saddle on the upper half of the sides
        st = ramp(cfg['side_top'])
        for f, cols in (('right', range(0, 3)), ('left', range(15, 18))):
            x0, y0, w, h = BODY[f]
            for y in range(y0, y0 + h):
                for x in cols:
                    t.px(x, y, st[2] if (x + y) % 4 else st[1])
    if 'front_half' in cfg:  # Painted Hen: blue front half, orange rear half
        fh = ramp(cfg['front_half'])
        for f in ('right', 'left', 'back', 'front'):
            x0, y0, w, h = BODY[f]
            for y in range(y0, y0 + 3):
                for x in range(x0, x0 + w):
                    t.px(x, y, fh[2] if (x * 3 + y) % 5 else fh[1])
            for x in range(x0, x0 + w):
                if (x + 1) % 2:
                    t.px(x, y0 + 3, fh[1])

    # wings: darker tip at the back end (west face x=24, east face x=36)
    for f, r in WING.items():
        t.fill(r, wing, grain=0.22)
    t.feather_rows(WING['right'], wing, every=2)
    t.feather_rows(WING['left'], wing, every=2)
    tip = ramp(cfg['wing_tip']) if 'wing_tip' in cfg else [wing[0]] * 4
    for y in range(19, 23):
        for x in (24, 25, 35, 36):
            t.px(x, y, tip[1] if 'wing_tip' in cfg else wing[0])
        if 'wing_tip' in cfg:
            t.px(26, y, tip[2])
            t.px(34, y, tip[2])

    # tail
    t.fill(TAIL, tail, grain=0.3)
    if 'tail_tip' in cfg:
        tt = ramp(cfg['tail_tip'])
        x0, y0, w, h = TAIL
        for x in range(x0, x0 + w):
            for y in range(y0 + 2, y0 + 4):
                t.px(x, y, tt[2] if (x + y) % 3 else tt[3])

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
    if 'zig' in cfg:          # Thundercluck (2x2x3): zig-zag "lightning" lip on the side faces
        z = hx(cfg['zig'])
        for x in range(14, 24):
            if x % 2 == 0:
                t.px(x, 4, z)
            else:
                t.px(x, 3, z)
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

    # pattern spots that cross faces (Stony pebbles, Thundercluck dino patches, candy sparkles, briar streaks)
    if 'spots' in cfg:
        sp = ramp(cfg['spots'])
        rng = random.Random(name + 'spots')
        dense = name == 'thundercluck'
        targets = [BODY['back'], BODY['right'], BODY['left'], HEAD['back'], WING['right'], WING['left']]
        for r in targets:
            x0, y0, w, h = r
            for _ in range(max(2, (w * h) // (6 if dense else 10))):
                x = x0 + rng.randrange(w)
                y = y0 + rng.randrange(h)
                t.px(x, y, sp[1])
                if dense or rng.random() < 0.5:
                    if x + 1 < x0 + w:
                        t.px(x + 1, y, sp[2] if not dense else sp[1])
                    if dense and y + 1 < y0 + h:
                        t.px(x, y + 1, sp[0])
    if 'streak' in cfg:   # Briar: thorny dark strokes running along the back and wings
        s = hx(cfg['streak'])
        for r in (BODY['back'], BODY['right'], BODY['left'], WING['right'], WING['left'], TAIL):
            x0, y0, w, h = r
            for y in range(y0, y0 + h):
                for x in range(x0, x0 + w):
                    if (x * 2 + y) % 5 == 0 and (y - y0) % 3 != 2:
                        t.px(x, y, s)
    if 'sparkle' in cfg:
        s = hx(cfg['sparkle'])
        for (x, y) in [(20, 17), (2, 18), (15, 20), (27, 20), (33, 21), (9, 12)]:
            t.px(x, y, s)

    paint_eyes(t, cfg['face'], cfg)
    return t.im


# ---------------------------------------------------------------- chicks (16x16)
CHICK = dict(base='#ECA654', face='normal')
CHICKS = {
    'chickadoo': dict(),
    'stony_chick': dict(spots='#9C6A3A'),
    'sea_chick': dict(wing='#7B9AC0', back='#7B9AC0', beak_tip='#D9503F'),
    'briar_chick': dict(lower='#9B612E', brow='#7A4524', face='brow'),
    'painted_chick': dict(front='#566E91', head_top='#3A567E'),
    'candied_chick': dict(base='#FFCFFC', wing='#FFB3FF', beak='#E070C8'),
    'thunder_chick': dict(wing='#7E7944', back='#7E7944', face='angry', brow='#4A3A24'),
}
C_FACES = faces(0, 0, 4, 4, 4)


def paint_chick(name, cfg):
    cfg = dict(CHICK, **cfg)
    t = Tex(16, 16, name)
    base = ramp(cfg['base'])
    for f, r in C_FACES.items():
        t.fill(r, base, grain=0.25)
    if 'back' in cfg:
        b = ramp(cfg['back'])
        t.fill(C_FACES['back'], b, grain=0.25)
        t.fill(C_FACES['top'], b, grain=0.25)
        for x in range(0, 16):
            if C_FACES['right'][0] <= x < 4 or 8 <= x < 12:
                pass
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


def main():
    os.makedirs(PREVIEW, exist_ok=True)
    sheet = Image.new('RGBA', (2 * 520, ((len(BREEDS) + 1) // 2) * 270), (44, 46, 56, 255))
    for i, (name, cfg) in enumerate(BREEDS.items()):
        im = paint_adult(name, cfg)
        im.save(os.path.join(OUT, name + '.png'))
        sheet.alpha_composite(im.resize((512, 256), Image.NEAREST), ((i % 2) * 520, (i // 2) * 270))
        if name not in ('hen_hen', 'roostro'):
            paint_egg(name, cfg).save(os.path.join(EGG_OUT, name + '_spawn_egg.png'))
    sheet.save(os.path.join(PREVIEW, 'adult_textures.png'))
    cs = Image.new('RGBA', (len(CHICKS) * 136, 136), (44, 46, 56, 255))
    for i, (name, cfg) in enumerate(CHICKS.items()):
        im = paint_chick(name, cfg)
        im.save(os.path.join(OUT, name + '.png'))
        cs.alpha_composite(im.resize((128, 128), Image.NEAREST), (i * 136, 0))
        if name != 'chickadoo':
            paint_egg(name, dict(CHICK, **cfg), adult=False).save(os.path.join(EGG_OUT, name + '_spawn_egg.png'))
    cs.save(os.path.join(PREVIEW, 'chick_textures.png'))
    print('wrote', len(BREEDS), 'adult +', len(CHICKS), 'chick textures')


if __name__ == '__main__':
    main()
