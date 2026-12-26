"""The Waterworks' stone and steel sheets, 16 texels a block, 8 x 8 blocks a sheet (see STEP0_設定卡.md). From the root of the repo:
python -I docs/art_spec_v7/waterworks/paint_ww_stones.py [folder to write to]

waterworks_<kind>_stone_ctm     with joints, for whole blocks         _smooth, _shade50..90   without, for the turned pieces
waterworks_<kind>_stone         one block of the smooth one, for slabs, stairs, walls and the item
"""
import sys
import numpy as np
from PIL import Image
from scipy import ndimage as nd

T = sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/mcslime/textures/block/'
N = 128


def noise(seed, s, n=N):
    a = nd.gaussian_filter(np.random.default_rng(seed).normal(size=(n, n)), s, mode='wrap')
    return a / a.std()


def ramp(base, dl, n):
    """n tones round the base, the darker cooler, the lighter warmer"""
    k = np.linspace(-1, 1, n)[:, None]
    return np.array(base, float) * (1 + dl * k) + k * np.array([2.5, 0, -3.])


def stone(base, rows, seed, dl=.075, joint=.16, lip=.06, gap=.3, cracks=2, patch=6):
    """rows: height of a course and where its upright joints are, px"""
    v = .62 * noise(seed, (7, 11)) + .45 * noise(seed + 1, (2.2, 3.4)) + .28 * noise(seed + 2, (.8, 1.5))
    J, E, y, rng = np.zeros((N, N)), np.zeros((N, N)), 0, np.random.default_rng(seed + 9)
    for h, js in rows:
        J[(y + h - 1) % N] = 1
        E[y % N] = 1
        for a, b in zip(js, js[1:] + [js[0] + N]):
            J[y:y + h, a % N] = 1
            E[y:y + h - 1, (a + 1) % N] = .7
            v[y:y + h, np.arange(a, b) % N] += rng.normal(0, .42)
        y += h
    J *= np.where(noise(seed + 5, (3, 5)) > gap - 1, 1, .35)              # worn away here and there
    E *= np.where(noise(seed + 6, (3, 5)) > -.1, 1, .25)
    I = ramp(base, dl, 7)[np.clip(np.round(v / v.std() * 1.25 + 3), 0, 6).astype(int)]
    hue = noise(seed + 3, (9, 12))
    I = I + (hue > .9)[..., None] * np.array([patch, 0, 0]) + (hue < -.9)[..., None] * np.array([-patch * .6, -1, patch * .7])
    for _ in range(cracks):
        x, yy, d = rng.integers(8, 120), rng.integers(8, 110), rng.choice([-1, 1])
        for _ in range(rng.integers(7, 15)):
            I[yy % N, x % N] *= .86
            I[(yy + 1) % N, x % N] *= 1.03
            x += d * int(rng.random() < .75)
            yy += int(rng.random() < .6)
    return I * (1 + lip * E[..., None]) * (1 - joint * J[..., None] * np.array([1.05, 1.08, .92]))


def save(name, I):
    Image.fromarray(np.clip(np.round(I), 0, 255).astype(np.uint8)).save(f'{T}{name}.png')


WALL, LARGE = [(48, [10, 74]), (32, [44, 104]), (48, [22, 90])], [(64, [30]), (64, [96])]
KINDS = {'pale': ((190, 177, 205), WALL), 'lilac': ((180, 163, 196), [(48, [52, 116]), (48, [20, 84]), (32, [66])]), 'grey': ((157, 153, 178), LARGE),
         'indigo': ((124, 112, 149), [(48, [34]), (48, [70]), (32, [8, 100])]), 'dusk': ((160, 146, 176), WALL),
         'wine': ((143, 113, 141), [(48, [0, 56]), (32, [36, 100]), (48, [14, 76])]), 'blush': ((197, 174, 190), [(32, [8, 72]), (48, [40, 100]), (48, [0, 64])])}
STEEL = (72, 96, 95)


def steel(seed=400):
    """weathered, green and brown in patches"""
    v = .6 * noise(seed, (3, 7)) + .5 * noise(seed + 1, (1.2, 2.6))
    I = ramp(STEEL, .11, 7)[np.clip(np.round(v / v.std() * 1.1 + 3), 0, 6).astype(int)]
    I = np.where((noise(seed + 2, (3, 4)) > 1.15)[..., None], I * .6 + np.array([52, 112, 92]) * .4, I)
    return np.where((noise(seed + 3, (2.2, 3.5)) > 1.3)[..., None], I * .62 + np.array([112, 92, 66]) * .38, I)


def main():
    for i, (name, (base, rows)) in enumerate(KINDS.items()):
        seed, name = 100 + 17 * i, f'waterworks_{name}_stone'
        save(name + '_ctm', stone(base, rows, seed, joint=.2 if 'wine' in name else .16))
        save(name, stone(base, [], seed, cracks=0)[:16, :16])
        p = stone(base, [], seed, dl=.04, cracks=0, patch=2.5)              # hardly any large blotch: a piece shows any part of it
        save(name + '_smooth', p)
        for k in (50, 60, 70, 80, 90):                                      # which way a piece faces: half as strong as its name says
            save(f'{name}_shade{k}', p * (k + 100) / 200 * np.array([1 - .0006 * (100 - k), 1 - .0008 * (100 - k), 1]))
    S = steel()
    save('waterworks_steel', S[:16, :16])
    for y in (0, 64):
        S[y] *= 1.16
        S[y + 63] *= .78
    save('waterworks_steel_ctm', S)
    for name, k in (('deep', .56), ('dark', .78), ('mid', .94), ('light', 1.1), ('hi', 1.42)):
        save('waterworks_steel_flat_' + name, np.ones((16, 16, 1)) * np.array(STEEL) * k)


if __name__ == '__main__':
    main()
