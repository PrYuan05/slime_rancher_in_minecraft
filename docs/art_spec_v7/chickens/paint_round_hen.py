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


def ramp(*hexes):
    return [hx(h) for h in hexes]


# Per-chick look (SR2 *ChickIconSR2): body / lower-body ramps, wattle, an optional second plumage
# (front mask, wings, rear) and small marks. The model is shared; only Sea Chick has a longer beak.
CHICK_SPECS = {
    'chickadoo': dict(),
    'briar_chick': dict(lo=ramp('#9E5C27', '#AE692F', '#BC7637', '#C98541'), lo_from=20.5,
                        wattle=hx('#7E4219'), streak=hx('#B46A2E')),
    'candied_chick': dict(base=ramp('#E7A2DD', '#F4B7EB', '#FCCBF6', '#FFDEFB'),
                          lo=ramp('#E393DA', '#EFA6E8', '#F6B8F0', '#FBC9F6'),
                          wattle=hx('#F45EE6'), sparkle=True),
    'painted_chick': dict(wattle=hx('#2C4268'), mask=ramp('#2F4A73', '#3A5886', '#456698', '#5576A9')),
    'sea_chick': dict(wattle=None, wing=ramp('#5B7AA2', '#6A8AB4', '#7A9AC2', '#8FADD1'),
                      rear=lambda y, z: z > 3.2 - 0.9 * (y - 18), beak_tip=hx('#C75A55')),
    'stony_chick': dict(wattle=hx('#8C6143'), patch=hx('#A9805C')),
    'thunder_chick': dict(wattle=None, wing=ramp('#5E6232', '#6C7039', '#7C7F4B', '#8D905B'),
                          rear=lambda y, z: z > 1.6 - 0.45 * (y - 17), sleepy=True, tooth=hx('#F3ECDA')),
}
CHICK_TAIL_SPARKLE = ['..O',
                      '.WO',
                      'OOo']


def chick_tone(ch, sp):
    base, wing = sp.get('base', CHICK), sp.get('wing') or sp.get('base', CHICK)
    return {'O': base[2], 'o': base[1], 'B': sp.get('wattle', WATTLE_DROP), 'W': GLINT,
            'G': wing[2], 'g': wing[1]}[ch]


def put_chick_shape(t, x0, y0, shape, mirror, sp):
    for y, row in enumerate(shape):
        for x, ch in enumerate(row[::-1] if mirror else row):
            if ch != '.':
                t.px(x0 + x, y0 + y, chick_tone(ch, sp))


def chick_color(y, k, sp, z=0.0):
    if sp.get('rear') and sp['rear'](y, z):
        tones = sp['wing']
    else:
        tones = sp.get('lo', CHICK_LO) if y >= sp.get('lo_from', 21) else sp.get('base', CHICK)
    return tones[3] if k < 0.14 else tones[1] if k > 0.90 else tones[2]


def chick_eye(t, x0, y0, col, front=False, ring=EYE_RING, sleepy=False, lid=None):
    """Big eye with a thin pale ring (SR2 chicks have no red ring): 2x2 dark at the front corner.
    The front face only gets the lid row above, so the two eyes don't read as goggles.
    Sleepy (Thunder Chick): a heavy lid covers the top half."""
    if sleepy:
        for c in (0, 1):
            t.px(col(c), y0 + 1, lid)
            t.px(col(c), y0 + 2, EYE)
        if not front:
            t.px(col(2), y0 + 2, ring)
        return
    rr_ = [(0, 0), (1, 0)] if front else [(0, 0), (1, 0), (2, 1), (2, 2)]
    for c, rr in rr_:
        t.px(col(c), y0 + rr, ring)
    for c, rr in [(0, 1), (1, 1), (0, 2), (1, 2)]:
        t.px(col(c), y0 + rr, EYE)


# body boxes with model z0: (u, v, w, h, d, y0, z0)
CHICK_BOXES_Z = [(0, 0, 6, 4, 6, 18, -3), (0, 10, 4, 1, 4, 17, -2), (16, 10, 4, 1, 4, 22, -2)]
HEAD_Z0, HEAD_Y0 = -4, 16          # head box in model space: y 16..20, z -4..-1


def face_yz(name, i, j, y0, z0, h, d):
    """Model (y, z) of texel (i, j) on a box face (z0 = front)."""
    return {'top': (y0, z0 + (d - 1 - j) + 0.5), 'bottom': (y0 + h, z0 + j + 0.5),
            'right': (y0 + j + 0.5, z0 + (d - 1 - i) + 0.5), 'front': (y0 + j + 0.5, z0),
            'left': (y0 + j + 0.5, z0 + i + 0.5), 'back': (y0 + j + 0.5, z0 + d)}[name]


def paint_chick(variant):
    sp = CHICK_SPECS[variant]
    base = sp.get('base', CHICK)
    t = Tex(32, 32)
    for k, (u, v, w, h, d, y0, z0) in enumerate(CHICK_BOXES_Z):
        f = faces(u, v, w, h, d)
        for name, (x0, yy0, fw, fh) in f.items():
            for j in range(fh):
                for i in range(fw):
                    y, z = face_yz(name, i, j, y0, z0, h, d)
                    t.px(x0 + i, yy0 + j, chick_color(y, hsh(800 + k, x0 + i, yy0 + j) % 1000 / 1000, sp, z))
    hd = faces(0, 15, 7, 4, 3)
    for name, r in hd.items():
        down(t, r, base, 830 + len(name), light=0.14, dark=0.08)
    if sp.get('mask'):                         # Painted: blue mask over the face and the front of the chest
        m = sp['mask']
        for name, (x0, yy0, fw, fh) in hd.items():
            for j in range(fh):
                for i in range(fw):
                    y, z = face_yz(name, i, j, HEAD_Y0, HEAD_Z0, 4, 3)
                    if name in ('front', 'right', 'left') and y > 17 and z < -2.0 or name == 'bottom':
                        t.px(x0 + i, yy0 + j, m[3] if hsh(850, x0 + i, yy0 + j) % 9 == 0 else m[2])
        cf = faces(0, 0, 6, 4, 6)
        for name in ('front', 'right', 'left'):
            x0, yy0, fw, fh = cf[name]
            for j in range(fh):
                for i in range(fw):
                    y, z = face_yz(name, i, j, 18, -3, 4, 6)
                    if z < -1.6 + 0.5 * (y - 18) * (name != 'front') or name == 'front' and j < 3:
                        t.px(x0 + i, yy0 + j, m[1] if y > 21 else m[2])
    if sp.get('streak'):                       # Briar: curling vine streaks on the sides and crown
        st = sp['streak']
        cf = faces(0, 0, 6, 4, 6)
        for name, mirror in (('right', True), ('left', False)):
            x0, yy0, fw, fh = cf[name]
            for (c, r) in [(1, 0), (2, 1), (2, 2), (3, 2), (4, 1), (4, 0)]:
                t.px(x0 + (fw - 1 - c if mirror else c), yy0 + r, st)
        x0, yy0, fw, fh = hd['top']
        for (c, r) in [(1, 1), (2, 2), (3, 2), (4, 1), (5, 2)]:
            t.px(x0 + c, yy0 + r, st)
    ring = EYE_RING
    if sp.get('patch'):                        # Stony: brown patch round the eye, a spot behind it
        pt = sp['patch']
        for name, flip in (('right', True), ('left', False)):
            x0, yy0, fw, fh = hd[name]
            cc = (lambda c: x0 + fw - 1 - c) if flip else (lambda c: x0 + c)
            for (c, r) in [(2, 0), (2, 3), (1, 3), (0, 3), (2, 1), (2, 2)]:
                t.px(cc(c), yy0 + r, pt)
        cf = faces(0, 0, 6, 4, 6)
        for name, flip in (('right', True), ('left', False)):
            x0, yy0, fw, fh = cf[name]
            t.px(x0 + (fw - 1 - 1 if flip else 1), yy0 + 0, pt)
    sleepy, lid = sp.get('sleepy', False), base[0]
    x0, y0, w, h = hd['right']
    chick_eye(t, x0, y0, lambda c: x0 + w - 1 - c, ring=ring, sleepy=sleepy, lid=lid)
    x0, y0, w, h = hd['left']
    chick_eye(t, x0, y0, lambda c: x0 + c, ring=ring, sleepy=sleepy, lid=lid)
    x0, y0, w, h = hd['front']
    chick_eye(t, x0, y0, lambda c: x0 + c, front=True, ring=ring, sleepy=sleepy, lid=lid)
    chick_eye(t, x0, y0, lambda c: x0 + w - 1 - c, front=True, ring=ring, sleepy=sleepy, lid=lid)
    if not sleepy:
        t.px(x0 + 1, y0 + 1, GLINT)
        t.px(x0 + w - 2, y0 + 1, GLINT)
    wing_shape = [row.replace('O', 'G').replace('o', 'g') for row in C_WING] if sp.get('wing') else C_WING
    tail = CHICK_TAIL_SPARKLE if sp.get('sparkle') else C_TAIL
    if sp.get('wing') and sp.get('rear'):
        tail = [row.replace('O', 'G').replace('o', 'g') for row in tail]
    if variant == 'sea_chick':
        tail = C_TAIL                                                 # Sea Chick: the tail tuft stays orange
    planes = [(24, 2, 3, 3, tail), (20, 15, 4, 3, C_TUFT), (0, 22, 4, 3, wing_shape)]
    if sp.get('wattle', WATTLE_DROP) is not None:
        planes.insert(0, (30, 0, 1, 2, C_WATTLE))
    for (u, v, d, h, shape) in planes:
        put_chick_shape(t, u, v + d, shape, True, sp)
        put_chick_shape(t, u + d, v + d, shape, False, sp)
    if variant == 'sea_chick':                                         # long beak 2x1x2 with a red tip
        bk = faces(18, 24, 2, 1, 2)
        for name, r in bk.items():
            t.rect(r, ORANGE[3] if name == 'top' else ORANGE[1] if name == 'bottom' else ORANGE[2])
        tip = sp['beak_tip']
        t.rect(bk['front'], tip)
        t.px(bk['right'][0] + 1, bk['right'][1], tip)
        t.px(bk['left'][0], bk['left'][1], tip)
        t.px(bk['top'][0], bk['top'][1] + 1, tip)
        t.px(bk['top'][0] + 1, bk['top'][1] + 1, tip)
    else:
        for name, r in faces(24, 0, 2, 1, 1).items():                 # beak 2x1x1
            t.rect(r, ORANGE[3] if name == 'top' else ORANGE[1] if name == 'bottom' else ORANGE[2])
        if sp.get('tooth'):                                            # Thunder Chick: a little fang
            x0, y0, w, h = faces(24, 0, 2, 1, 1)['front']
            t.px(x0, y0, sp['tooth'])
    for name, r in faces(8, 22, 1, 1, 1).items():                 # legs
        t.rect(r, ORANGE[1])
    t.rect((14, 22, 2, 2), ORANGE[2])                               # feet (flat planes, both sides)
    return t.im


def paint_chickadoo():
    return paint_chick('chickadoo')


# ---------------------------------------------------------------- adult breeds (64x64; elder roostro 128x64)
def rp(*hexes):
    return [hx(h) for h in hexes]


SLATE = rp('#2F393F', '#3E4A51', '#4F5C63', '#66757C')
SEA_BLUE = rp('#4E7DA6', '#5D8CB5', '#6A9AC4', '#7FAED4')
SEA_DEEP = rp('#223F5C', '#2D4F70', '#36597B', '#40668A')
BEIGE = rp('#CDB394', '#DCC4A6', '#E8D4B6', '#F1E1C9')
BEIGE_LO = rp('#C3A788', '#D2B898', '#DEC8A8', '#E8D6BC')
BRIAR_BROWN = rp('#6E4D3C', '#7E5A47', '#8B6450', '#9A7360')
P_BLUE = rp('#2D6BA6', '#3479B6', '#3A87C8', '#55A0DA')
P_BLUE_LO = rp('#285F94', '#2E6CA4', '#337AB5', '#4B91C9')
P_ORANGE = rp('#D2690A', '#E3790D', '#F28A10', '#F9A23A')
PURPLE = rp('#352E6C', '#42397E', '#4F4596', '#6A60B0')
PINK = rp('#F2B2EC', '#FBC3F6', '#FFD0FB', '#FFE2FD')
PINK_LO = rp('#EDA6E7', '#F6B6F1', '#FCC5F8', '#FFD6FC')
MAGENTA = rp('#B93FB0', '#D94DCE', '#F45EE6', '#F98AEE')
T_GREEN = rp('#2F5A39', '#3A6B45', '#457A50', '#5A8F63')
T_CREST = rp('#4E9460', '#5EA571', '#6BB07A', '#85C491')
E_GRAY = rp('#635A57', '#716864', '#7F7672', '#8F8682')
E_GRAY_LO = rp('#5B5350', '#685F5C', '#756C68', '#837A76')
E_BROWN = rp('#583F33', '#654A3D', '#735445', '#836253')
E_COMB = rp('#6E6461', '#7F7471', '#8E8582', '#A79C99')
CLOSED_LINE = hx('#3B2D27')

CANDY_COMB = ['.HRR..',
              'HRrrR.',
              'RrHRrR',
              'RrRrRr',
              '.RrrR.',
              '..RR..']
T_CREST_SHAPE = ['E...E.',
                 'G.E.GE',
                 'GGGEGG',
                 'GGGGGg',
                 '.GGGg.',
                 '..gg..']
BRIAR_VINE = ['..........',
              '...VV.....',
              '..V..V..V.',
              '.V....VV..',
              '.V.VV.....',
              '..V..V....',
              '..........']

# rear(y, z) / front(y, z): model-space regions painted with the second ramp (head z -7..-2, body z -6..6)
ADULT_SPECS = {
    'stony_hen': dict(acc=SLATE, spots=rp('#8E948F', '#A3A9A3')),
    'sea_hen': dict(acc=SEA_DEEP, comb=None, wattle=None, beak='sea',
                    rear=lambda y, z: z > -1.5 + 0.4 * (y - 12), rear_ramp=SEA_BLUE, tail=SEA_BLUE,
                    wing=[SEA_DEEP[0], SEA_DEEP[1], SEA_BLUE[2], SEA_BLUE[3]]),
    'briar_hen': dict(main=BEIGE, belly=BEIGE_LO, acc=RED, vine=BRIAR_BROWN[1],
                      rear=lambda y, z: z > 2.0 + 0.5 * (y - 12), rear_ramp=BRIAR_BROWN, tail=BRIAR_BROWN,
                      wing=BEIGE, wattle_shape=['RRr', 'RRr', 'RRr', 'Rr.']),
    'painted_hen': dict(main=P_BLUE, belly=P_BLUE_LO, acc=PURPLE,
                        rear=lambda y, z: z > -1.0 + 0.45 * (y - 12), rear_ramp=P_ORANGE, tail=P_ORANGE,
                        wing=P_BLUE),
    'candied_hen': dict(main=PINK, belly=PINK_LO, acc=MAGENTA, comb=CANDY_COMB, tail=PINK, wing=PINK,
                        sparkles=True),
    'thundercluck': dict(acc=T_GREEN, comb=T_CREST_SHAPE, comb_ramp=T_CREST, wattle=None, beak='thunder',
                         eyes='sleepy', spots=[T_GREEN[1], T_GREEN[2]],
                         front=lambda y, z: z < -4.5 and 12.5 < y < 18, front_ramp=T_GREEN),
    'elder_hen': dict(main=E_GRAY, belly=E_GRAY_LO, acc=E_COMB, wattle=None, eyes='closed',
                      front=lambda y, z: (z < -5.5 and y > 11) or (z < -2.5 and 15 <= y < 20), front_ramp=E_BROWN,
                      tail=E_GRAY, wing=E_BROWN),
    'elder_roostro': dict(main=E_GRAY, belly=E_GRAY_LO, acc=E_COMB, wattle=None, eyes='closed', rooster=True,
                          front=lambda y, z: (z < -5.5 and y > 11) or (z < -2.5 and 15 <= y < 20),
                          front_ramp=E_BROWN, tail=E_GRAY, wing=E_BROWN),
}
BODY_Z = [(0, 0, 8, 7, 10, 13, -5), (0, 17, 10, 5, 8, 14, -4), (0, 30, 6, 5, 12, 14, -6),
          (0, 47, 6, 1, 8, 12, -4), (28, 47, 6, 1, 8, 20, -4)]


def adult_ramp(sp, y, z):
    if sp.get('rear') and sp['rear'](y, z):
        return sp['rear_ramp']
    if sp.get('front') and sp['front'](y, z):
        return sp['front_ramp']
    return sp.get('belly', BELLY) if y >= 17 else sp.get('main', CREAM)


def adult_tone(sp):
    acc, tail, wing = sp['acc'], sp.get('tail', CREAM), sp.get('wing', WING)
    comb = sp.get('comb_ramp', acc)
    return {'R': acc[2], 'r': acc[1], 'H': acc[3], 'D': acc[0], 'W': GLINT,
            'C': tail[2], 'c': tail[1], 'L': tail[3], 'F': wing[2], 'f': wing[1],
            'G': comb[2] if 'comb_ramp' in sp else tail[2], 'g': comb[1] if 'comb_ramp' in sp else tail[0],
            'E': comb[3] if 'comb_ramp' in sp else tail[3], 'e': tail[1], 'V': sp.get('vine', acc[1])}


def adult_plane(t, sp, u, v, d, h, shape, yz=True, comb=False):
    tones = adult_tone(sp)
    if comb and sp.get('rooster') is None and sp.get('comb_ramp') is None:
        pass
    def put(x0, y0, mirror):
        for yy, row in enumerate(shape):
            for xx, ch in enumerate(row[::-1] if mirror else row):
                if ch != '.':
                    t.px(x0 + xx, y0 + yy, tones[ch])
    if yz:
        put(u, v + d, True)
        put(u + d, v + d, False)
    else:
        put(u, v, False)
        put(u + d, v, True)


def adult_eye(t, sp, r, front_right=None, front_face=False):
    x0, y0, w, h = r
    style, acc = sp.get('eyes', 'open'), sp['acc']
    sides = [(lambda c: x0 + c), (lambda c: x0 + w - 1 - c)] if front_face else \
        [(lambda c: x0 + w - 1 - c) if front_right else (lambda c: x0 + c)]
    for col in sides:
        if style == 'closed':
            t.px(col(0), y0 + 2, CLOSED_LINE)
            t.px(col(1), y0 + 2, CLOSED_LINE)
            if not front_face:
                t.px(col(2), y0 + 1, CLOSED_LINE)
            continue
        ring = [(0, 0), (1, 0), (2, 1), (2, 2), (0, 3), (1, 3)]
        for c, rr in ring:
            t.px(col(c), y0 + rr, acc[2])
        t.px(col(2), y0 + 0, acc[3])
        t.px(col(2), y0 + 3, acc[1])
        if style == 'sleepy':
            lid = adult_ramp(sp, 11.5, -6)[1]
            for c in (0, 1):
                t.px(col(c), y0 + 1, lid)
                t.px(col(c), y0 + 2, EYE)
        else:
            for c, rr in [(0, 1), (1, 1), (0, 2), (1, 2)]:
                t.px(col(c), y0 + rr, EYE)
            if front_face:
                t.px(col(1), y0 + 1, GLINT)


def paint_adult(variant):
    sp = ADULT_SPECS[variant]
    rooster = sp.get('rooster', False)
    t = Tex(128 if rooster else 64, 64)
    for k, (u, v, w, h, d, y0, z0) in enumerate(BODY_Z):
        for name, (x0, yy0, fw, fh) in faces(u, v, w, h, d).items():
            for j in range(fh):
                for i in range(fw):
                    y, z = face_yz(name, i, j, y0, z0, h, d)
                    tones = adult_ramp(sp, y, z)
                    q = hsh(100 + 17 * k, x0 + i, yy0 + j) % 1000 / 1000
                    if name == 'bottom':
                        c = tones[1] if q > 0.14 else tones[0]
                    else:
                        c = tones[3] if q < 0.14 else tones[1] if q > 0.90 else tones[2]
                    t.px(x0 + i, yy0 + j, c)
    hd = faces(36, 0, 9, 5, 5)
    for name, (x0, yy0, fw, fh) in hd.items():
        for j in range(fh):
            for i in range(fw):
                y, z = face_yz(name, i, j, 10, -7, 5, 5)
                tones = adult_ramp(sp, y, z)
                q = hsh(300 + len(name), x0 + i, yy0 + j) % 1000 / 1000
                t.px(x0 + i, yy0 + j, tones[3] if q < 0.16 else tones[1] if q > 0.90 else tones[2])
    # marks
    core = faces(0, 0, 8, 7, 10)
    if sp.get('spots'):                    # Stony / Thundercluck: little 2-px spots, mostly low and in front
        sc = sp['spots']
        for k, (u, v, w, h, d, y0, z0) in enumerate(BODY_Z[:3]):
            for name, (x0, yy0, fw, fh) in faces(u, v, w, h, d).items():
                if name in ('top', 'bottom'):
                    continue
                for j in range(fh):
                    for i in range(fw - 1):
                        y, z = face_yz(name, i, j, y0, z0, h, d)
                        if hsh(910 + k, x0 + i, yy0 + j) % 19 == 0 and (y > 16 or z < -2):
                            t.px(x0 + i, yy0 + j, sc[0])
                            t.px(x0 + i + 1, yy0 + j, sc[1])
        for name in ('right', 'left'):
            x0, yy0, fw, fh = hd[name]
            back = (lambda c: x0 + c) if name == 'right' else (lambda c: x0 + fw - 1 - c)
            t.px(back(1), yy0 + 1, sc[0]); t.px(back(0), yy0 + 2, sc[1]); t.px(back(1), yy0 + 3, sc[0])
    if sp.get('vine'):                     # Briar: curling vine lines on the sides and the crown
        for name, mirror in (('right', True), ('left', False)):
            x0, yy0, fw, fh = core[name]
            for j, row in enumerate(BRIAR_VINE):
                for i, ch in enumerate(row):
                    if ch == 'V':
                        t.px(x0 + (fw - 1 - i if mirror else i), yy0 + j, sp['vine'])
        x0, yy0, fw, fh = hd['top']
        for (c, r) in [(2, 1), (3, 2), (4, 2), (5, 1), (6, 2)]:
            t.px(x0 + c, yy0 + r, sp['vine'])
    if sp.get('sparkles'):                 # Candied: white four-point sparkles on the sides
        for name, mirror in (('right', True), ('left', False)):
            x0, yy0, fw, fh = core[name]
            for (cx, cy) in [(6, 2), (3, 5)]:
                cx = fw - 1 - cx if mirror else cx
                for dx, dy in [(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)]:
                    t.px(x0 + cx + dx, yy0 + cy + dy, GLINT)
    if sp.get('front') and variant == 'thundercluck':
        t.rect(hd['bottom'], T_GREEN[1])
    # eyes
    adult_eye(t, sp, hd['right'], front_right=True)
    adult_eye(t, sp, hd['left'], front_right=False)
    adult_eye(t, sp, hd['front'], front_face=True)
    # planes
    if rooster:
        comb_at, wattle_at, tail_s, tail_b = (64, 0, 7, 8), (78, 0, 3, 6), (84, 0, 9, 10), (102, 0, 9, 8)
        comb_shape, wattle_shape, ts, tb = R_COMB, R_WATTLE, R_TAIL_SIDE, R_TAIL_BACK
        sp = dict(sp, comb_ramp=sp.get('tail'))      # rooster tail letters G/g/E use the tail ramp
    else:
        comb_at, wattle_at, tail_s, tail_b = (36, 11, 6, 6), (48, 11, 3, 4), (36, 24, 7, 8), (50, 36, 7, 6)
        comb_shape, wattle_shape, ts, tb = COMB, sp.get('wattle_shape', WATTLE), TAIL_SIDE, TAIL_BACK
    comb = sp.get('comb', comb_shape)
    if comb is not None:
        adult_plane(t, sp, *comb_at, comb)
    if sp.get('wattle', wattle_shape) is not None:
        adult_plane(t, sp, *wattle_at, wattle_shape)
    adult_plane(t, sp, *tail_s, ts)
    adult_plane(t, sp, tail_b[0], tail_b[1], tail_b[2], tail_b[3], tb, yz=False)
    adult_plane(t, sp, 50, 24, 7, 5, WING_SHAPE)
    # beak
    if sp.get('beak') in ('sea', 'thunder'):
        bk = faces(0, 56, 2, 2, 3)
    else:
        bk = faces(54, 11, 2, 2, 2)
    for name, r in bk.items():
        t.rect(r, ORANGE[2])
        if name in ('right', 'front', 'left'):
            x0, y0, w, h = r
            for x in range(x0, x0 + w):
                t.px(x, y0 + h - 1, ORANGE[1])
    t.rect(bk['top'], ORANGE[3])
    t.rect(bk['bottom'], ORANGE[0])
    if sp.get('beak') == 'sea':            # red tip
        tip = hx('#C75A55')
        t.rect(bk['front'], tip)
        x0, y0, w, h = bk['right']; t.px(x0 + w - 1, y0, tip); t.px(x0 + w - 1, y0 + 1, tip)
        x0, y0, w, h = bk['left']; t.px(x0, y0, tip); t.px(x0, y0 + 1, tip)
        x0, y0, w, h = bk['top']; t.px(x0, y0 + h - 1, tip); t.px(x0 + 1, y0 + h - 1, tip)
    if sp.get('beak') == 'thunder':        # zigzag teeth line
        zz = hx('#8A5A2B')
        for name, flip in (('right', True), ('left', False)):
            x0, y0, w, h = bk[name]
            for c, rr in [(0, 1), (1, 0), (2, 1)]:
                t.px(x0 + (w - 1 - c if flip else c), y0 + rr, zz)
    for (u, v, w, h, d) in [(48, 19, 1, 3, 1), (54, 15, 2, 1, 3)]:
        for name, r in faces(u, v, w, h, d).items():
            t.rect(r, ORANGE[1] if name in ('left', 'back') else ORANGE[2])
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
        os.path.join(PREVIEW, 'round_' + ('hen' if name == 'hen_hen' else name) + '_texture.png'))
    print('wrote', dst)


def main():
    which = sys.argv[1:] or ['hen_hen', 'roostro', *CHICK_SPECS, *ADULT_SPECS]
    if 'hen_hen' in which:
        write('hen_hen', paint(), 8)
    if 'roostro' in which:
        write('roostro', paint_roostro(), 6)
    for v in CHICK_SPECS:
        if v in which:
            write(v, paint_chick(v), 16)
    for v in ADULT_SPECS:
        if v in which:
            write(v, paint_adult(v), 8 if v != 'elder_roostro' else 6)


if __name__ == '__main__':
    main()
