"""The Waterworks' two other metals. From the root of the repo:  python -I docs/art_spec_v7/waterworks/paint_ww_metals.py [folder to write to]

waterworks_grey_steel_flat_*   SR2's envTechLabMetalTrim01: swirl windows, water gates, the gates' slots in the floor (the user, 2026-12-25)
waterworks_grey_steel_grate, _frame     the same grey on the sky area's grate: the gratings of lower tunnel C
waterworks_bronze_flat_*       SR2's envLabyrinthBronzeTrim01 in the pale bronze of build_sky_bronze.py (RAMP): the pavilion's broken window

繪製前設定卡
1. 這是什麼：花窗的鋼條、水閘、地板凹槽、水溝格柵；青銅只用在涼亭的破窗。都是彎條和直條，每一面一個平色，明暗靠面朝哪裡分階。
2. 特性：灰鋼是霧面、舊而沒有生鏽，偏冷灰，比水工廠的藍綠鋼（waterworks_steel）少了綠；青銅是包漿的淡青銅。
3. 現實參照：老水閘的鑄鋼格；青銅窗框。
4. 原版基準：block/iron_block 的低對比、block/exposed_copper。
SR2 的灰鋼整張平均 (88, 90, 99)，10%～90% 是 (82, 85, 90)～(99, 102, 112)；和 waterworks_steel 一樣提亮 3 %。
"""
import sys

import numpy as np
from PIL import Image

T = 'src/main/resources/assets/mcslime/textures/block/'
OUT = sys.argv[1] if len(sys.argv) > 1 else T
GREY = (90, 93, 101)
FLAT = {'deep': .56, 'dark': .78, 'mid': .94, 'light': 1.1, 'hi': 1.42}          # as waterworks_steel_flat_*
BRONZE = {'deep': '#9a6049', 'dark': '#ad6e50', 'mid': '#c4875f', 'light': '#cf966b', 'hi': '#dfab7d'}
GRATE = [.46, .62, .78, .92, 1.04, 1.2, 1.42]                                  # the grate's seven tones, dark to light


def save(name, I):
    Image.fromarray(np.clip(np.round(I), 0, 255).astype(np.uint8)).save(f'{OUT}{name}.png')


def tone(k):
    """a little cooler in the dark, warmer in the light"""
    return np.array(GREY) * k + (k - 1) * np.array([4., 0, -5])


def main():
    for name, k in FLAT.items():
        save('waterworks_grey_steel_flat_' + name, np.ones((16, 16, 1)) * tone(k))
        save('waterworks_bronze_flat_' + name, np.ones((16, 16, 1)) * [int(BRONZE[name][i:i + 2], 16) for i in (1, 3, 5)])
        print(name, '#%02x%02x%02x' % tuple(np.clip(np.round(tone(k)), 0, 255).astype(int)), BRONZE[name])
    for part in ('', '_frame'):
        I = np.array(Image.open(f'{T}labyrinth_sky_copper_grate{part}.png').convert('RGBA')).astype(float)
        lum = (I[..., :3] @ [.3, .59, .11]).round(1)
        seen = np.unique(lum[I[..., 3] > 0])
        at = np.interp(lum, [seen[0], seen[-1]], [0, len(GRATE) - 1]) if len(seen) > 1 else lum * 0 + 3
        I[..., :3] = np.array([tone(k) for k in GRATE])[np.round(at).astype(int)] * (I[..., 3:] > 0)
        save('waterworks_grey_steel_grate' + part, I)


if __name__ == '__main__':
    main()
