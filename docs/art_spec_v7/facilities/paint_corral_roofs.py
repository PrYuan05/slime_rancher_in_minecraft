"""Corral roof upgrades, SR2 look (GOAL G5, 2026-12-10). Writes two new translucent 16x16 tiles that
CorralZoneRenderer lays flat over the wall tops at 16 texels per block (world-aligned, so they tile seamlessly):

- air_net_hex.png (fandom_SR2CorralAirNet.jpg): a holographic honeycomb net, 1 px lines shifting pink -> orange ->
  magenta from edge to edge, a faint pink film in the cells. Hex centres on (8i, 8j + 4(i mod 2)) wrap at 16 on both axes.
- solar_shield.png (fandom_SR2CorralSolarShield.jpg): violet tinted glass with soft magenta diagonal streaks
  (x + y lines, so they wrap at 16 too).

    python -I docs/art_spec_v7/facilities/paint_corral_roofs.py
"""
import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/block/'


def hx(c, a=255):
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), a)


HEX_LINE = [hx('FF6AB8', 140), hx('FF8C96', 125), hx('E070F0', 140)]   # translucent holo pink, soft orange / violet shift
HEX_FILM = hx('FF7AC0', 16)
VIOLET = [hx('7C5CE8', 64), hx('8E66F2', 72), hx('B47CF6', 110), hx('E49CFF', 150)]


def air_net():
    # one period of hex centres; the 3x3 shifted copies below wrap them (no duplicates, or every pixel ties)
    centres = [(0, 0), (0, 8), (8, 4), (8, 12)]
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5, y + 0.5
            d = sorted(math.hypot(px - cx - sx, py - cy - sy)
                       for sx in (-16, 0, 16) for sy in (-16, 0, 16) for cx, cy in centres)
            if d[1] - d[0] < 1.0:                        # on the boundary between two cells: a net line
                k = (x + y) % 16
                im.putpixel((x, y), HEX_LINE[0 if k < 6 else 1 if k < 11 else 2])
            else:
                im.putpixel((x, y), HEX_FILM)
    return im


def solar():
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            k = (x + y) % 16
            c = VIOLET[0] if (x * 3 + y * 5) % 7 else VIOLET[1]
            if k in (3, 4):
                c = VIOLET[2]
            if k == 4 and 4 <= x <= 9:
                c = VIOLET[3]
            if k == 11:
                c = VIOLET[2] if x % 4 else VIOLET[1]
            im.putpixel((x, y), c)
    return im


if __name__ == '__main__':
    for name, img in (('air_net_hex', air_net()), ('solar_shield', solar())):
        path = TEX / f'{name}.png'
        assert not path.exists() or '--force' in __import__('sys').argv, f'{path} exists (new file expected)'
        img.save(path)
        print('wrote', path)
