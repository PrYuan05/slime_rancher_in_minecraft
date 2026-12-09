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


class Tex:
    def __init__(self):
        self.im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))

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
            'C': CREAM[2], 'c': CREAM[1], 'L': CREAM[3], 'F': WING[2], 'f': WING[1]}[ch]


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


def main():
    dst = os.path.join(OUT, 'hen_hen.png')
    os.makedirs(BACKUP, exist_ok=True)
    bk = os.path.join(BACKUP, 'hen_hen.png')
    if os.path.exists(dst) and not os.path.exists(bk):
        shutil.copy2(dst, bk)
    im = paint()
    im.save(dst)
    os.makedirs(PREVIEW, exist_ok=True)
    im.resize((512, 512), Image.NEAREST).save(os.path.join(PREVIEW, 'round_hen_texture.png'))
    print('wrote', dst)


if __name__ == '__main__':
    main()
