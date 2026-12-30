"""溫室銅條（labyrinth_copper_trim）的銅和黃銅：每個色階一張 64x64 的拉絲舊銅板，取代整張單色。

Step 0 設定卡
1. 是什麼：溫室和黃金之門的銅框、銅蓋、大圓框。
2. 特性：拉絲的舊金屬板。金屬的大明暗由模型上每一面拿哪個色階決定，所以貼圖自己只有很小的明暗差。
   - 銅板：32x32 一片，上緣和左緣亮、下緣和右緣暗，上下兩排錯開半片；
   - 鉚釘：每片上下各三顆 2x2，左上亮、右下有影子；
   - 光澤：每片有斜的寬亮帶（木頭沒有這個，太多橫紋會看成木板）；
   - 拉絲和磨損：3~8 px 的橫向同色短段，很淡，不要單點雜點。
3. 現實參考：鉚接的舊銅板、溫室的銅窗框。
4. 原版基準：block/cut_copper（板縫）、block/copper_block（平整金屬面）。
色階：materials.json 的顏色都從現在的 labyrinth_<copper|brass>_flat_* 讀，往相鄰色階走一點點；每張的平均等於原本的單色。
貼圖照世界座標鋪，四邊接得起來，4 格才重複一次。

python -X utf8 docs/art_spec_v7/labyrinth/paint_trim_metal.py
"""
from pathlib import Path

import numpy as np
from PIL import Image

T = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime/textures/block'
TONES = ('deep', 'dark', 'mid', 'light', 'hi')
N = 64
STEPS = np.array([-.62, -.36, -.17, 0, .15, .32, .56])                    # how far toward the next tone: seven colours in a sheet


def runs(rng, lo, hi):
    """rows of short level runs, each row on its own, joined round the edge"""
    out = np.zeros((N, N))
    for y in range(N):
        x, end, start = 0, N, rng.integers(N)
        while x < end:
            w = min(int(rng.integers(lo, hi)), end - x)
            out[y, (start + np.arange(x, x + w)) % N] = rng.normal()
            x += w
    return out


def soft(rng, wide, high):
    """slow patches, wrapped"""
    f = np.fft.fft2(rng.normal(size=(N, N)))
    kx, ky = np.meshgrid(np.fft.fftfreq(N) * wide, np.fft.fftfreq(N) * high)
    a = np.fft.ifft2(f * np.exp(-(kx ** 2 + ky ** 2) * 6)).real
    return a / a.std()


def sheet(seed):
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[:N, :N]
    a = .075 * runs(rng, 3, 9) + .075 * soft(rng, 9, 7)                     # brushed, a little worn
    for px, py in ((0, 0), (32, 0), (16, 32), (48, 32)):                    # plates 2 x 2 blocks, each row half a plate further
        u, v = (x - px) % N, (y - py) % N
        on = (u < 32) & (v < 32)
        gleam = (u + v + rng.integers(-5, 6)) % 32                          # light slides over a plate aslant, in broad soft bands
        a += on * (np.where((gleam > 8) & (gleam < 15), .15, 0) + np.where((gleam > 17) & (gleam < 20), .13, 0) - .05 + .06 * rng.normal())
        a += on * (np.where((v == 0) | (u == 0), .30, 0) - np.where((v == 31) | (u == 31), .46, 0) - np.where((v == 30) & (u < 31), .10, 0))
        for ru in (3, 15, 27):                                              # rivets along the top and the foot
            for rv in (3, 27):
                k = on & (u >= ru) & (u < ru + 2) & (v >= rv) & (v < rv + 2)
                a = np.where(k, np.where((u == ru) & (v == rv), .62, .3), a)
                a = np.where(on & (((v == rv + 2) & (u >= ru) & (u <= ru + 2)) | ((u == ru + 2) & (v > rv) & (v <= rv + 2))), -.42, a)
    return a


def steel(seed):
    """the blue-green steel: brushed along, long plates that meet in a faint seam, a slow gleam; no rivets, its bars are too narrow for them"""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[:N, :N]
    a = .10 * runs(rng, 4, 11) + .10 * soft(rng, 10, 6)
    for px, py in ((0, 0), (32, 32)):
        u, v = (x - px) % N, (y - py) % N
        on = v < 32
        gleam = (u + v + rng.integers(-5, 6)) % 32
        a += on * (np.where((gleam > 6) & (gleam < 14), .17, 0) + np.where((gleam > 17) & (gleam < 20), .14, 0))
        a += on * (np.where(u == 0, .26, 0) - np.where(u == 63, .44, 0))
    return a


def stone(seed):
    """the white stone: blocks 2 wide and 1 high, each row half a block further, soft joints, worn in short level runs like labyrinth_sky_smooth"""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[:N, :N]
    a = .13 * runs(rng, 3, 8) + .13 * soft(rng, 8, 6)
    for row in range(4):
        for col in range(2):
            u, v = (x - 32 * col - 16 * (row % 2)) % N, (y - 16 * row) % N
            on = (u < 32) & (v < 16)
            a += on * .07 * rng.normal()
            a += on * (np.where((v == 0) | (u == 0), .24, 0) - np.where((v == 15) | (u == 31), .58, 0))
    return a


def paint(metal, k, a):
    c = [np.array(Image.open(T / f'labyrinth_{metal}_flat_{t}.png').convert('RGB'))[0, 0].astype(float) for t in TONES]
    down = c[k - 1] if k else c[0] - (c[1] - c[0]) * .7
    up = c[k + 1] if k < 4 else c[4] + (c[4] - c[3]) * .7
    cols = np.array([c[k] + ((up if s > 0 else down) - c[k]) * abs(s) for s in STEPS])
    shift = 0
    for _ in range(12):                                                     # the mean stays the plain colour it takes the place of
        i = np.abs(a[..., None] + shift - STEPS).argmin(-1)
        off = (cols[i].mean((0, 1)) - c[k]) @ (up - down) / ((up - down) @ (up - down))
        shift -= off
    return np.clip(cols[i].round(), 0, 255).astype(np.uint8), c[k]


def main():
    for m, metal in enumerate(('copper', 'brass', 'steel', 'stone')):
        for k, t in enumerate(TONES):
            im, plain = paint(metal, k, {'steel': steel, 'stone': stone}.get(metal, sheet)(40 + 5 * m + k))
            Image.fromarray(np.tile(im, (2, 2, 1))).save(T / f'labyrinth_trim_{metal}_{t}.png')     # twice over: a face as long as 64 px needs no cut (LaidQuad)
            print(metal, t, 'plain', plain.astype(int).tolist(), 'mean', im.mean((0, 1)).round(1).tolist(), 'colours', len(np.unique(im.reshape(-1, 3), axis=0)))


if __name__ == '__main__':
    main()
