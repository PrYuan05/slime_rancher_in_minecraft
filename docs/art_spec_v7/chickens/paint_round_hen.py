"""Paint the 64x64 texture of the SR2-shaped round Hen Hen (SRChickenRenderer.SRRoundHenModel).

SR2 Hen Hen (docs/art_spec_v7/references/chickens/sr2/HenHen.png): a cream feather ball with a beige
belly, wing curves on the sides, a big red comb leaning forward, a red ring round a big dark eye, an
orange beak and a red wattle.
Mob texture rules (minecraft-texture-crafter mob guide): 3-5 stepped tones per material, no painted
top-left light and no outlines (the game shades each face), patterns continue across faces.

Run from the repo root:  python -I docs/art_spec_v7/chickens/paint_round_hen.py
Backs the old texture up to .texture_backups/2026-12-09_round_hen/ before writing.
"""
import os
import shutil
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from paint_chickens import faces, hsh, hx, shift  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/mcslime/textures/entity/chicken')
BACKUP = os.path.join(ROOT, '.texture_backups/2026-12-09_round_hen')
PREVIEW = os.path.join(os.path.dirname(__file__), 'previews')

CREAM = [hx('#D8C9B1'), hx('#E7DCC9'), hx('#F4EEE4'), hx('#FBF8F2')]      # dark .. light
BELLY = [hx('#CFBEA3'), hx('#DDCDB4'), hx('#EADFCC'), hx('#F1E8DA')]
WING = [hx('#D2C2A8'), hx('#E0D3BE'), hx('#EEE5D6'), hx('#F7F2E9')]
RED = [hx('#9E2235'), hx('#BE2D3B'), hx('#D63A41'), hx('#EB5B56')]
ORANGE = [hx('#C98440'), hx('#E29E52'), hx('#F4B868'), hx('#FBD08C')]
EYE = hx('#2E3548')
GLINT = hx('#F6F3F8')
# Roostro (SR2 RoostroIconSR2): brown head and chest, dark green wings and tail, green spots on the head
BROWN = [hx('#6C432F'), hx('#7F523A'), hx('#94613F'), hx('#A8744F')]
BROWN_LO = [hx('#5C392A'), hx('#6C4533'), hx('#7D523A'), hx('#8C5E43')]
GREEN = [hx('#3A5A4A'), hx('#46695A'), hx('#517A6B'), hx('#628D7D')]
GREEN_LO = [hx('#324C3F'), hx('#3C5849'), hx('#466556'), hx('#527363')]


class Tex:
    def __init__(self, w=64, h=64):
        self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0))

    def px(self, x, y, c):
        self.im.putpixel((x, y), tuple(c) + (255,))

    def rect(self, r, c):
        x0, y0, w, h = r
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                self.px(x, y, c)


def down(t, r, tones, seed, base=2, light=0.16, dark=0.10):
    """Soft feathers: base tone with 1x2 tufts one step lighter or darker."""
    x0, y0, w, h = r
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            k = hsh(seed, x, y) % 1000 / 1000
            c = tones[base]
            if k < light:
                c = tones[min(base + 1, 3)]
            elif k > 1 - dark:
                c = tones[max(base - 1, 0)]
            t.px(x, y, c)


def side(t, r, seed, belly_from):
    """A side / front / back face of the ball: cream above, beige belly below (rows >= belly_from),
    one softer row where they meet."""
    x0, y0, w, h = r
    down(t, (x0, y0, w, min(h, belly_from)), CREAM, seed)
    if belly_from < h:
        down(t, (x0, y0 + belly_from, w, h - belly_from), BELLY, seed + 1, light=0.10, dark=0.12)
        for x in range(x0, x0 + w):
            if hsh(seed, x) % 3:
                t.px(x, y0 + belly_from, BELLY[3])


def ball_box(t, u, v, w, h, d, top_y, seed):
    """Paint one body box. top_y = model y of the box top; the belly starts at model y 17."""
    f = faces(u, v, w, h, d)
    down(t, f['top'], CREAM, seed, light=0.20, dark=0.06)
    down(t, f['bottom'], BELLY, seed + 7, base=1, light=0.08, dark=0.14)
    bf = max(0, 17 - top_y)
    for k, name in enumerate(('right', 'front', 'left', 'back')):
        side(t, f[name], seed + 11 * (k + 1), bf)


def eye(t, r, front_right):
    """Head side (5x5): the back half of the big eye, which wraps round the front corner. A 2x2 dark eye
    at the front edge with a red ring behind, above and below it."""
    x0, y0, w, h = r
    col = (lambda c: x0 + w - 1 - c) if front_right else (lambda c: x0 + c)
    for c, rr in [(0, 0), (1, 0), (2, 1), (2, 2), (0, 3), (1, 3)]:
        t.px(col(c), y0 + rr, RED[2])
    t.px(col(2), y0 + 0, RED[3])
    t.px(col(2), y0 + 3, RED[1])
    for c, rr in [(0, 1), (1, 1), (0, 2), (1, 2)]:
        t.px(col(c), y0 + rr, EYE)


def face_front(t, r):
    """Head front (9x5): the front half of each eye, 2x2 at the outer corners with a glint, the red ring
    on the inner side, above and below; cream in the middle where the beak sits."""
    x0, y0, w, h = r
    for side in (0, 1):
        col = (lambda c: x0 + c) if side == 0 else (lambda c: x0 + w - 1 - c)
        for c, rr in [(0, 0), (1, 0), (2, 1), (2, 2), (0, 3), (1, 3)]:
            t.px(col(c), y0 + rr, RED[2])
        t.px(col(2), y0 + 0, RED[3])
        t.px(col(2), y0 + 3, RED[1])
        for c, rr in [(0, 1), (1, 1), (0, 2), (1, 2)]:
            t.px(col(c), y0 + rr, EYE)
        t.px(col(1), y0 + 1, GLINT)


# Plane shapes, front (beak side) on the LEFT, rows top to bottom; '.' = transparent.
# R/r/H/D red tones, W glint, C/c/L cream tones, F/f wing tones.
COMB = ['.HRR..',
        'HWRRr.',
        'RRRRRr',
        'RRRRRr',
        '.RRRr.',
        '..rr..']
WATTLE = ['RRr',
          'RRr',
          'RR.',
          '.r.']
TAIL_SIDE = ['....LC.',
             '...LCcC',
             '..LCcC.',
             '.CCcCCC',
             '.CcCCc.',
             'CCCCcCC',
             'CCCcCC.',
             'CCCCC..']
TAIL_BACK = ['..LLL..',
             '.CLCLC.',
             'CCcCcCC',
             'CcCCCcC',
             '.CCCCC.',
             '..CcC..']
WING_SHAPE = ['.FFFFF.',
              'FLFFFFF',
              'FFfFFFf',
              '.FFfFf.',
              '..fF.f.']


def tone(ch):
    return {'R': RED[2], 'r': RED[1], 'H': RED[3], 'D': RED[0], 'W': GLINT,
            'C': CREAM[2], 'c': CREAM[1], 'L': CREAM[3], 'F': WING[2], 'f': WING[1],
            'G': GREEN[2], 'g': GREEN_LO[1], 'E': GREEN[3], 'e': GREEN_LO[2]}[ch]


def put_shape(t, x0, y0, shape, mirror):
    for y, row in enumerate(shape):
        for x, ch in enumerate(row[::-1] if mirror else row):
            if ch != '.':
                t.px(x0 + x, y0 + y, tone(ch))


def plane_yz(t, u, v, d, h, shape):
    """Zero-width box in the YZ plane: 'right' face at (u, v+d) has the front on its right edge (mirrored
    shape), 'left' face at (u+d, v+d) has it on its left edge."""
    put_shape(t, u, v + d, shape, mirror=True)
    put_shape(t, u + d, v + d, shape, mirror=False)


def plane_xy(t, u, v, w, h, shape):
    """Zero-depth box in the XY plane: front face at (u, v), back face at (u+w, v); shapes are symmetric."""
    put_shape(t, u, v, shape, mirror=False)
    put_shape(t, u + w, v, shape, mirror=True)


def paint():
    t = Tex()
    # body boxes (u, v, w, h, d, model top y)
    for k, (u, v, w, h, d, ty) in enumerate([(0, 0, 8, 7, 10, 13), (0, 17, 10, 5, 8, 14), (0, 30, 6, 5, 12, 14),
                                            (0, 47, 6, 1, 8, 12), (28, 47, 6, 1, 8, 20)]):
        ball_box(t, u, v, w, h, d, ty, 100 + 17 * k)
    # head 9x5x5: cream, big eyes wrapping round the front corners
    hd = faces(36, 0, 9, 5, 5)
    down(t, hd['top'], CREAM, 300, light=0.22, dark=0.05)
    down(t, hd['bottom'], CREAM, 301, base=1)
    for name in ('right', 'front', 'left', 'back'):
        down(t, hd[name], CREAM, 302 + len(name))
    eye(t, hd['right'], front_right=True)
    eye(t, hd['left'], front_right=False)
    face_front(t, hd['front'])
    # thin parts are single planes: their shapes are cut out (transparent outside the letters)
    plane_yz(t, 36, 11, 6, 6, COMB)
    plane_yz(t, 48, 11, 3, 4, WATTLE)
    plane_yz(t, 36, 24, 7, 8, TAIL_SIDE)
    plane_xy(t, 50, 36, 7, 6, TAIL_BACK)
    plane_yz(t, 50, 24, 7, 5, WING_SHAPE)
    # beak 2x2x2: orange, darker lower row
    bk = faces(54, 11, 2, 2, 2)
    for name, r in bk.items():
        t.rect(r, ORANGE[2])
        if name in ('right', 'front', 'left'):
            x0, y0, w, h = r
            for x in range(x0, x0 + w):
                t.px(x, y0 + h - 1, ORANGE[1])
    t.rect(bk['top'], ORANGE[3])
    t.rect(bk['bottom'], ORANGE[0])
    # legs 1x3x1 + feet 2x1x3: orange
    for (u, v, w, h, d) in [(48, 19, 1, 3, 1), (54, 15, 2, 1, 3)]:
        for name, r in faces(u, v, w, h, d).items():
            t.rect(r, ORANGE[1] if name in ('left', 'back') else ORANGE[2])
    return t.im


# ---------------------------------------------------------------- Roostro (128x64)
R_COMB = ['.R..R..',
          'RR.RR.R',
          'HRRRRRr',
          'WRRRRr.',
          '.RRRRr.',
          '..RRr..',
          '..RRr..',
          '..rr...']
R_WATTLE = ['RRr',
            'RRr',
            'RRr',
            'RR.',
            'Rr.',
            '.r.']
R_TAIL_SIDE = ['.....E...',
               '....GE.E.',
               '...GGgGE.',
               '..GGgGG.E',
               '.GGgGGgGG',
               '.GgGGgGG.',
               'GGGGgGGG.',
               'GGGgGGG..',
               'GGGGGG...',
               'GGGGG....']
R_TAIL_BACK = ['.E..E..E.',
               '.GE.G.EG.',
               'GGgGGGgGG',
               'GgGGgGGgG',
               '.GGgGgGG.',
               '.GGGGGGG.',
               '..GGgGG..',
               '...GGG...']
R_WING = ['.GGGGG.',
          'GEGGGGG',
          'GGgGGGg',
          '.GGgGg.',
          '..gG.g.']
# body boxes: (u, v, w, h, d, model y0, model z0)
BODY_BOXES = [(0, 0, 8, 7, 10, 13, -5), (0, 17, 10, 5, 8, 14, -4), (0, 30, 6, 5, 12, 14, -6),
              (0, 47, 6, 1, 8, 12, -4), (28, 47, 6, 1, 8, 20, -4)]


def roostro_color(y, z, k):
    """Brown at the front (head side), dark green behind; the line between them slants forward toward the
    bottom like the SR2 wing edge; darker below y 17; a darker green edge along the line."""
    edge = 1.0 - 0.45 * (y - 12)
    lo = y >= 17
    if z < edge:
        tones = BROWN_LO if lo else BROWN
    else:
        tones = GREEN_LO if lo else GREEN
        if z - edge < 1.0:
            return tones[1]
    return tones[3] if k < 0.13 else tones[1] if k > 0.90 else tones[2]


def roostro_box(t, u, v, w, h, d, y0, z0, seed):
    f = faces(u, v, w, h, d)
    def put(r, yz):
        x0, yy0, fw, fh = r
        for j in range(fh):
            for i in range(fw):
                y, z = yz(i, j)
                t.px(x0 + i, yy0 + j, roostro_color(y, z, hsh(seed, x0 + i, yy0 + j) % 1000 / 1000))
    put(f['top'], lambda i, j: (y0, z0 + (d - 1 - j) + 0.5))
    put(f['bottom'], lambda i, j: (y0 + h, z0 + j + 0.5))
    put(f['right'], lambda i, j: (y0 + j + 0.5, z0 + (d - 1 - i) + 0.5))
    put(f['front'], lambda i, j: (y0 + j + 0.5, z0))
    put(f['left'], lambda i, j: (y0 + j + 0.5, z0 + i + 0.5))
    put(f['back'], lambda i, j: (y0 + j + 0.5, z0 + d))


def paint_roostro():
    t = Tex(128, 64)
    for k, (u, v, w, h, d, y0, z0) in enumerate(BODY_BOXES):
        roostro_box(t, u, v, w, h, d, y0, z0, 700 + 13 * k)
    hd = faces(36, 0, 9, 5, 5)
    for name in ('top', 'bottom', 'right', 'front', 'left', 'back'):
        down(t, hd[name], BROWN, 720 + len(name), light=0.14, dark=0.10)
    x0, y0, w, d = hd['top']                         # SR2: three green spots on the crown
    for (c, r) in [(2, 1), (3, 1), (5, 2), (6, 2), (3, 3), (4, 3)]:
        t.px(x0 + c, y0 + r, GREEN[2])
    for name, flip in (('right', True), ('left', False)):
        x0, y0, w, h = hd[name]
        cc = (lambda c: x0 + w - 1 - c) if flip else (lambda c: x0 + c)
        t.px(cc(3), y0 + 0, GREEN[2])
        t.px(cc(4), y0 + 0, GREEN[2])
    eye(t, hd['right'], front_right=True)
    eye(t, hd['left'], front_right=False)
    face_front(t, hd['front'])
    plane_yz(t, 64, 0, 7, 8, R_COMB)
    plane_yz(t, 78, 0, 3, 6, R_WATTLE)
    plane_yz(t, 84, 0, 9, 10, R_TAIL_SIDE)
    plane_xy(t, 102, 0, 9, 8, R_TAIL_BACK)
    plane_yz(t, 50, 24, 7, 5, R_WING)
    bk = faces(54, 11, 2, 2, 2)
    for name, r in bk.items():
        t.rect(r, ORANGE[2])
        if name in ('right', 'front', 'left'):
            x0, y0, w, h = r
            for x in range(x0, x0 + w):
                t.px(x, y0 + h - 1, ORANGE[1])
    t.rect(bk['top'], ORANGE[3])
    t.rect(bk['bottom'], ORANGE[0])
    for (u, v, w, h, d) in [(48, 19, 1, 3, 1), (54, 15, 2, 1, 3)]:
        for name, r in faces(u, v, w, h, d).items():
            t.rect(r, ORANGE[1] if name in ('left', 'back') else ORANGE[2])
    return t.im


# ---------------------------------------------------------------- Chickadoo (32x32)
CHICK = [hx('#C97E36'), hx('#DE9645'), hx('#EDA758'), hx('#F5BC72')]      # dark .. light
CHICK_LO = [hx('#B96F2C'), hx('#CF863B'), hx('#E0974A'), hx('#EAA95E')]
WATTLE_DROP = hx('#B66F27')
EYE_RING = hx('#FAF2E4')
C_TUFT = ['.O.O',
          'OOOO',
          'OOOo']
C_TAIL = ['..O',
          '.OO',
          'OOo']
C_WING = ['OOO.',
          'OOOO',
          '.OoO']
C_WATTLE = ['B',
            'B']
# body boxes: (u, v, w, h, d, model y0)
CHICK_BOXES = [(0, 0, 6, 4, 6, 18), (0, 10, 4, 1, 4, 17), (16, 10, 4, 1, 4, 22)]


def chick_tone(ch):
    return {'O': CHICK[2], 'o': CHICK[1], 'B': WATTLE_DROP}[ch]


def put_chick_shape(t, x0, y0, shape, mirror):
    for y, row in enumerate(shape):
        for x, ch in enumerate(row[::-1] if mirror else row):
            if ch != '.':
                t.px(x0 + x, y0 + y, chick_tone(ch))


def chick_color(y, k):
    tones = CHICK_LO if y >= 21 else CHICK
    return tones[3] if k < 0.14 else tones[1] if k > 0.90 else tones[2]


def chick_eye(t, x0, y0, col, front=False):
    """Big eye with a thin pale ring (SR2 chicks have no red ring): 2x2 dark at the front corner.
    The front face only gets the lid row above, so the two eyes don't read as goggles."""
    ring = [(0, 0), (1, 0)] if front else [(0, 0), (1, 0), (2, 1), (2, 2)]
    for c, rr in ring:
        t.px(col(c), y0 + rr, EYE_RING)
    for c, rr in [(0, 1), (1, 1), (0, 2), (1, 2)]:
        t.px(col(c), y0 + rr, EYE)


def paint_chickadoo():
    t = Tex(32, 32)
    for k, (u, v, w, h, d, y0) in enumerate(CHICK_BOXES):
        f = faces(u, v, w, h, d)
        for name, (x0, yy0, fw, fh) in f.items():
            for j in range(fh):
                for i in range(fw):
                    y = y0 if name == 'top' else y0 + h if name == 'bottom' else y0 + j + 0.5
                    t.px(x0 + i, yy0 + j, chick_color(y, hsh(800 + k, x0 + i, yy0 + j) % 1000 / 1000))
    hd = faces(0, 15, 7, 4, 3)
    for name, r in hd.items():
        down(t, r, CHICK, 830 + len(name), light=0.14, dark=0.08)
    x0, y0, w, h = hd['right']
    chick_eye(t, x0, y0, lambda c: x0 + w - 1 - c)
    x0, y0, w, h = hd['left']
    chick_eye(t, x0, y0, lambda c: x0 + c)
    x0, y0, w, h = hd['front']
    chick_eye(t, x0, y0, lambda c: x0 + c, front=True)
    chick_eye(t, x0, y0, lambda c: x0 + w - 1 - c, front=True)
    t.px(x0 + 1, y0 + 1, GLINT)
    t.px(x0 + w - 2, y0 + 1, GLINT)
    for (u, v, d, h, shape) in [(30, 0, 1, 2, C_WATTLE), (24, 2, 3, 3, C_TAIL), (20, 15, 4, 3, C_TUFT), (0, 22, 4, 3, C_WING)]:
        put_chick_shape(t, u, v + d, shape, mirror=True)
        put_chick_shape(t, u + d, v + d, shape, mirror=False)
    for name, r in faces(24, 0, 2, 1, 1).items():                 # beak 2x1x1
        t.rect(r, ORANGE[3] if name == 'top' else ORANGE[1] if name == 'bottom' else ORANGE[2])
    for name, r in faces(8, 22, 1, 1, 1).items():                 # legs
        t.rect(r, ORANGE[1])
    t.rect((14, 22, 2, 2), ORANGE[2])                               # feet (flat planes, both sides)
    return t.im


def write(name, im, preview_scale):
    dst = os.path.join(OUT, name + '.png')
    os.makedirs(BACKUP, exist_ok=True)
    bk = os.path.join(BACKUP, name + '.png')
    if os.path.exists(dst) and not os.path.exists(bk):
        shutil.copy2(dst, bk)
    im.save(dst)
    os.makedirs(PREVIEW, exist_ok=True)
    im.resize((im.size[0] * preview_scale, im.size[1] * preview_scale), Image.NEAREST).save(
        os.path.join(PREVIEW, 'round_' + name.split('_')[0] + '_texture.png'))
    print('wrote', dst)


def main():
    which = sys.argv[1:] or ['hen_hen', 'roostro', 'chickadoo']
    if 'hen_hen' in which:
        write('hen_hen', paint(), 8)
    if 'roostro' in which:
        write('roostro', paint_roostro(), 6)
    if 'chickadoo' in which:
        write('chickadoo', paint_chickadoo(), 16)


if __name__ == '__main__':
    main()
