"""32x32 SR2-style menu icons for the ranch build / upgrade carousel (cute, chunky, soft outlines).

Run:  python3 docs/art_spec_v7/ui_icons/paint_ui_icons.py
"""
import math
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/mcslime/textures/gui/icons')
PREVIEW = os.path.join(os.path.dirname(__file__), 'ui_icons_preview.png')


def hx(h, a=255):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


NAVY, NAVY_L, NAVY_D = hx('2E3A7A'), hx('4D60B0'), hx('1E2550')
GREEN, GREEN_L, GREEN_D = hx('7EDB3A'), hx('B8F26A'), hx('4FA82A')
GREY, GREY_L, GREY_D = hx('8A93A6'), hx('B9C1CF'), hx('5A6275')
CREAM, CREAM_D = hx('F6EBCB'), hx('D9C493')
YEL, YEL_L, YEL_D = hx('F7C238'), hx('FFE27A'), hx('D18E1A')
PINK, PINK_D = hx('F25C8E'), hx('B8336A')
SKY, SKY_L = hx('5EC8F0'), hx('A8E6FF')
SOIL, SOIL_L, SOIL_D = hx('7A4A2A'), hx('9C6638'), hx('55311A')
WHITE = hx('FAF7F0')
OUTL = hx('2A2440')


class C:
    def __init__(self):
        self.im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))

    def px(self, x, y, c):
        if 0 <= x < 32 and 0 <= y < 32:
            self.im.putpixel((int(x), int(y)), c)

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def disc(self, cx, cy, r, c):
        for y in range(32):
            for x in range(32):
                if (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r * r:
                    self.px(x, y, c)

    def ring(self, cx, cy, r, w, c):
        for y in range(32):
            for x in range(32):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if r - w <= d <= r:
                    self.px(x, y, c)

    def outline(self):
        """1 px dark rounded outline around everything drawn (sticker look)."""
        src = self.im.copy()
        for y in range(32):
            for x in range(32):
                if src.getpixel((x, y))[3]:
                    continue
                if any(0 <= x + dx < 32 and 0 <= y + dy < 32 and src.getpixel((x + dx, y + dy))[3]
                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    self.px(x, y, OUTL)


def posts(c, y0=6, y1=26):
    for x0 in (4, 24):
        c.rect(x0, y0, x0 + 3, y1, NAVY)
        c.rect(x0, y0, x0, y1, NAVY_L)
        c.rect(x0 - 1, y0 - 2, x0 + 4, y0, NAVY_L)
        c.rect(x0 - 1, y1, x0 + 4, y1 + 1, CREAM_D)


def high_walls():
    c = C()
    c.rect(8, 6, 23, 25, GREEN)
    c.rect(8, 6, 23, 8, GREEN_L)
    for i in range(5):
        c.px(10 + i * 3, 12 + (i % 2) * 4, WHITE)
    c.rect(8, 9, 23, 9, GREEN_D)
    posts(c, 4, 26)
    c.outline()
    return c


def low_walls():
    c = C()
    c.rect(8, 14, 23, 25, GREEN)
    c.rect(8, 14, 23, 15, GREEN_L)
    posts(c, 12, 26)
    for i in range(3):                                   # down arrow
        c.rect(14 - i, 4 + i, 17 + i, 4 + i, PINK)
    c.rect(15, 1, 16, 4, PINK)
    c.outline()
    return c


def air_net():
    c = C()
    c.rect(8, 8, 23, 25, hx('2E3A7A'))
    for x in range(8, 24, 3):
        c.rect(x, 8, x, 25, SKY)
    for y in range(8, 26, 3):
        c.rect(8, y, 23, y, SKY)
    c.px(12, 12, WHITE); c.px(19, 17, WHITE); c.px(14, 21, WHITE)
    posts(c, 6, 26)
    c.outline()
    return c


def solar():
    c = C()
    c.disc(16, 13, 7, YEL)
    c.disc(15, 12, 4, YEL_L)
    for a in range(0, 360, 45):
        r = math.radians(a)
        c.rect(int(16 + math.cos(r) * 10), int(13 + math.sin(r) * 10), int(16 + math.cos(r) * 10) + 1, int(13 + math.sin(r) * 10) + 1, YEL_D)
    for y in range(22, 28):                              # canopy
        w = (y - 21) * 2 + 4
        c.rect(16 - w, y, 15 + w, y, hx('F0A830') if y % 2 else hx('F7C86A'))
    c.outline()
    return c


def trash():
    c = C()
    c.rect(8, 10, 23, 27, GREY)
    c.rect(8, 10, 10, 27, GREY_L)
    for x in (12, 16, 20):
        c.rect(x, 13, x, 25, GREY_D)
    c.rect(6, 6, 25, 9, GREY_L)
    c.rect(6, 8, 25, 9, GREY)
    c.rect(13, 3, 18, 5, GREY)
    c.outline()
    return c


def round_corral():
    c = C()
    c.ring(16, 18, 12, 3, GREEN)
    c.ring(16, 18, 12, 1, GREEN_L)
    for a in range(0, 360, 60):
        r = math.radians(a)
        x, y = 16 + math.cos(r) * 10.5, 18 + math.sin(r) * 10.5
        c.rect(int(x) - 1, int(y) - 3, int(x) + 1, int(y) + 1, NAVY)
    c.disc(16, 18, 3, hx('F45D8C'))
    c.px(15, 17, WHITE)
    c.outline()
    return c


def poly_corral():
    c = C()
    pts = [(5, 26), (8, 8), (20, 5), (27, 15), (22, 27)]
    for (a, b) in zip(pts, pts[1:] + pts[:1]):
        n = 30
        for i in range(n + 1):
            x = a[0] + (b[0] - a[0]) * i / n
            y = a[1] + (b[1] - a[1]) * i / n
            c.rect(int(x) - 1, int(y) - 1, int(x), int(y), GREEN)
    for (x, y) in pts:
        c.rect(x - 2, y - 3, x + 1, y + 1, NAVY)
        c.px(x - 2, y - 3, NAVY_L)
    c.disc(16, 17, 3, hx('F45D8C'))
    c.px(15, 16, WHITE)
    c.outline()
    return c


def garden():
    c = C()
    c.rect(3, 14, 28, 28, WHITE)
    c.rect(5, 16, 26, 26, SOIL)
    for y in (18, 21, 24):
        c.rect(6, y, 25, y, SOIL_D)
    for (x, h) in ((9, 7), (16, 9), (23, 6)):          # sprouts
        c.rect(x, 16 - h, x, 16, GREEN_D)
        c.rect(x - 3, 15 - h, x - 1, 16 - h, GREEN)
        c.rect(x + 1, 13 - h + 2, x + 3, 14 - h + 2, GREEN_L)
    c.rect(20, 8, 23, 11, hx('F07A2A'))                 # a carrot top
    c.outline()
    return c


def undo():
    c = C()
    c.ring(17, 17, 10, 3, SKY)
    c.rect(4, 17, 12, 20, (0, 0, 0, 0))
    for i in range(5):
        c.rect(5 + i, 12 - i, 6 + i, 12 + i, SKY)
    c.rect(4, 17, 4, 17, SKY)
    c.outline()
    return c


def cancel():
    c = C()
    c.disc(16, 16, 12, PINK)
    for i in range(-6, 7):
        c.rect(16 + i - 1, 16 + i - 1, 16 + i, 16 + i, WHITE)
        c.rect(16 + i - 1, 16 - i - 1, 16 + i, 16 - i, WHITE)
    c.outline()
    return c


def coin():
    c = C()
    c.disc(16, 16, 11, hx('3FAF5A'))
    c.disc(16, 16, 8, hx('7EE08A'))
    for i in range(6):                                  # emerald diamond
        c.rect(16 - i, 10 + i, 15 + i, 10 + i, hx('2E8A48'))
        c.rect(16 - i, 21 - i, 15 + i, 21 - i, hx('2E8A48'))
    c.px(14, 12, WHITE)
    c.outline()
    return c


def water_tank():
    """Round glass tank full of water with a navy cap and a droplet."""
    c = C()
    c.rect(11, 4, 20, 7, NAVY)                       # cap
    c.rect(12, 5, 19, 5, NAVY_L)
    c.disc(16, 18, 11, hx('D6EEFF'))                 # glass
    c.disc(16, 19, 9, SKY)                           # water
    for x in range(6, 27):                            # water surface wave
        y = 14 + int(round(math.sin(x * 0.7)))
        c.px(x, y, SKY_L)
    c.rect(10, 12, 11, 15, WHITE)                     # glass glint
    c.disc(22, 22, 2.2, WHITE)                        # bubble
    c.outline()
    return c


def tank_booster():
    """Navy tank with a big green up-arrow (more room per slot)."""
    c = C()
    c.rect(8, 9, 23, 27, NAVY)
    c.rect(9, 10, 22, 11, NAVY_L)
    c.rect(11, 6, 20, 8, YEL)
    for i in range(7):                                # arrow head
        c.rect(16 - i, 12 + i, 15 + i, 12 + i, GREEN)
    c.rect(13, 19, 18, 24, GREEN)
    c.rect(14, 13, 15, 16, GREEN_L)
    c.outline()
    return c


def jetpack():
    """Twin yellow thrusters with orange flames."""
    c = C()
    for x0 in (7, 17):
        c.rect(x0, 5, x0 + 7, 19, YEL)
        c.rect(x0 + 1, 6, x0 + 2, 17, YEL_L)
        c.rect(x0, 19, x0 + 7, 21, NAVY)
        c.rect(x0 + 2, 22, x0 + 5, 24, hx('FF8A2A'))
        c.rect(x0 + 3, 25, x0 + 4, 28, hx('FFD24A'))
    c.rect(14, 9, 17, 13, NAVY)                       # strap between
    c.outline()
    return c


def pulse_wave():
    """Pink core with two expanding rings (pushes slimes away)."""
    c = C()
    c.ring(16, 16, 14, 2, SKY)
    c.ring(16, 16, 10, 2, SKY_L)
    c.disc(16, 16, 6, PINK)
    c.disc(15, 15, 2, WHITE)
    c.outline()
    return c


def whistle():
    """Cream whistle with a pink ribbon and music notes."""
    c = C()
    c.disc(13, 19, 7, CREAM)
    c.rect(13, 13, 26, 18, CREAM)
    c.rect(22, 12, 26, 13, CREAM_D)
    c.disc(13, 19, 3, CREAM_D)
    c.rect(4, 22, 7, 25, PINK)                        # ribbon
    c.rect(20, 4, 21, 10, NAVY)                       # note
    c.disc(19, 10, 2, NAVY)
    c.rect(26, 5, 27, 9, NAVY)
    c.disc(25, 9, 1.6, NAVY)
    c.outline()
    return c


def owned():
    """Green check badge (upgrade already installed)."""
    c = C()
    c.disc(16, 16, 12, GREEN)
    for i in range(5):
        c.rect(9 + i, 15 + i, 10 + i, 16 + i, WHITE)
    for i in range(9):
        c.rect(14 + i, 19 - i, 15 + i, 20 - i, WHITE)
    c.outline()
    return c


def feeder():
    """Cream feeder bowl on a navy stand, heaped with carrots / fruit."""
    c = C()
    c.rect(14, 20, 17, 27, NAVY)
    c.rect(9, 27, 22, 28, NAVY_D)
    c.disc(16, 15, 10, CREAM)
    c.rect(5, 4, 27, 14, (0, 0, 0, 0))
    c.rect(6, 12, 25, 14, CREAM_D)
    c.disc(11, 10, 3, hx('FF8A2A'))                   # carrot / fruit pile
    c.disc(16, 9, 3.4, hx('F25C8E'))
    c.disc(21, 10, 3, hx('7EDB3A'))
    c.px(15, 7, WHITE)
    c.outline()
    return c


def collector():
    """Navy funnel tank pulling in a pink plort."""
    c = C()
    for i in range(8):                                # funnel
        c.rect(6 + i, 4 + i, 25 - i, 4 + i, NAVY_L if i < 2 else NAVY)
    c.rect(12, 12, 19, 27, NAVY)
    c.rect(13, 13, 14, 25, NAVY_L)
    c.rect(15, 18, 18, 22, SKY)
    for i in range(4):                                # plort cube
        c.rect(12 + i, 1, 19 - i, 1 + i, PINK)
    c.rect(13, 1, 14, 1, WHITE)
    c.outline()
    return c


def heart(col=hx('FF4F7B'), hi=hx('FFB3C6')):
    c = C()
    c.disc(11, 12, 6.5, col)
    c.disc(21, 12, 6.5, col)
    for i in range(12):                               # bottom point
        c.rect(5 + i, 13 + i, 26 - i, 13 + i, col)
    c.disc(10, 10, 2.2, hi)
    c.outline()
    return c


def hud_heart():
    return heart()


def hud_mount():
    return heart(hx('F7A23B'), hx('FFE0A8'))


def hud_food():
    """Drumstick."""
    c = C()
    c.disc(13, 13, 8, hx('C9783A'))
    c.disc(11, 11, 3, hx('E8A46A'))
    for i in range(8):
        c.rect(18 + i, 18 + i, 20 + i, 20 + i, WHITE)
    c.disc(27, 26, 2.5, WHITE)
    c.disc(25, 28, 2.5, WHITE)
    c.outline()
    return c


def hud_armor():
    """Shield / chestplate."""
    c = C()
    c.rect(7, 5, 24, 16, GREY_L)
    for i in range(10):
        c.rect(7 + i, 16 + i, 24 - i, 16 + i, GREY_L)
    c.rect(15, 6, 16, 24, GREY)
    c.rect(8, 6, 10, 9, WHITE)
    c.outline()
    return c


def hud_air():
    c = C()
    c.disc(16, 16, 11, SKY)
    c.disc(16, 16, 8, SKY_L)
    c.disc(12, 12, 3, WHITE)
    c.outline()
    return c


def hud_xp():
    """Green experience orb."""
    c = C()
    c.disc(16, 16, 11, hx('6FD13A'))
    c.disc(16, 16, 7, hx('C8F56A'))
    c.disc(12, 12, 3, WHITE)
    c.outline()
    return c


ICONS = {'high_walls': high_walls, 'lower_walls': low_walls, 'air_net': air_net, 'solar_shield': solar,
         'trash': trash, 'round_corral': round_corral, 'poly_corral': poly_corral, 'garden': garden,
         'undo': undo, 'cancel': cancel, 'coin': coin,
         'water_tank': water_tank, 'tank_booster': tank_booster, 'jetpack': jetpack, 'pulse_wave': pulse_wave,
         'companion_whistle': whistle, 'owned': owned, 'auto_feeder': feeder, 'plort_collector': collector,
         'hud_heart': hud_heart, 'hud_mount': hud_mount, 'hud_food': hud_food, 'hud_armor': hud_armor, 'hud_air': hud_air, 'hud_xp': hud_xp}


def main():
    os.makedirs(OUT, exist_ok=True)
    sheet = Image.new('RGBA', (len(ICONS) * 104, 104), (246, 235, 203, 255))
    for i, (n, fn) in enumerate(ICONS.items()):
        im = fn().im
        im.save(os.path.join(OUT, n + '.png'))
        sheet.alpha_composite(im.resize((96, 96), Image.NEAREST), (i * 104 + 4, 4))
    sheet.save(PREVIEW)
    print('wrote', len(ICONS))


if __name__ == '__main__':
    main()
