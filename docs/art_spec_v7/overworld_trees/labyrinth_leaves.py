"""迷宮的樹的葉片圖：八階顏色、柏樹往上長的長葉，還有天空區的深藍葉、夢境的紫葉。大小和位置照 wild_leaves.py（128 x 128，16 texel／格）。

繪製前設定卡
1. 這是什麼：灰色迷宮裡樹的葉片。SR2 稜鏡花園的柏樹從腳到頂是藍到綠（實機畫面量到 197 → 150 度），圓樹是 215 → 158 度。
2. 特性：啞光，一叢叢；柏樹的葉子往上貼著樹身，像火焰。
3. 參照：義大利柏的鱗葉枝。
4. 原版基準：樹葉方塊，16 texel／格；明暗沿用 rf_cypress_leaves_crown.png 的六階，只換色相、飽和度和亮度。

labyrinth_tree_crown.png 是 512 x 256：八張 128 x 128，左上最藍（第 1 階），右下最綠（第 8 階）。
長葉四張 15 x 28，在每張圖的 (50／66／82／108, 60)，第四張是樹頂。
labyrinth_cobalt_leaves_crown.png、dream_canopy_crown.png 是小圓瓣葉叢，顏色就是各自方塊的顏色，不漸層（SR2 夢境的柏樹從腳到頂同一種藍紫）。
dream_canopy_crown.png 是 512 x 128：四張，左邊是方塊的紫，右邊是 SR2 圓樹頂端的淡紫（實機量到色相 264、飽和度 .12～.28）；葉片越朝上用越右邊的。

    python -I docs/art_spec_v7/overworld_trees/labyrinth_leaves.py [--to 資料夾]
"""
import colorsys
import importlib.util
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
BLOCK = HERE.parents[2] / 'src/main/resources/assets/mcslime/textures/block'
# 每一階葉子中間色的色相、飽和度、亮度；比 SR2 的亮兩成左右，因為遊戲會依面和深度壓暗
STEPS = [(214, .52, .90), (206, .53, .85), (197, .53, .77), (187, .53, .715), (176, .51, .71), (166, .51, .71), (158, .51, .72), (150, .48, .74)]
# 原圖的亮度 -> 色相往亮的一側轉多少、飽和度、亮度
KEY = [(36, -.42, 1.32, .46), (61, -.30, 1.28, .60), (89, -.17, 1.20, .72), (111, -.08, 1.12, .85), (134, 0, 1, 1), (162, .09, .78, 1.12), (168, .11, .74, 1.15)]


# 這兩種照 wild_leaves.py 的小圓瓣畫；顏色少，兩端不往中間收。每階取方塊顏色由暗到亮的哪裡
OWN = {'labyrinth_cobalt_leaves': (.0, .22, .55, .9, 1.0), 'dream_canopy': tuple(np.array((.14, .46, .70, .88, .98)) ** 1.2)}


def ramp(step):
    """the seven shades of one step: the dark side to violet, the light side to yellow; less of it in the blues, or the foot turns violet"""
    h, s, v = step
    out = []
    for _, dh, ds, dv in KEY:
        hue = (h - dh * .8 * (120 if h < 170 else 80 if h < 190 else 45)) / 360 % 1
        deep = .72 if h > 200 else .85 if h > 190 else 1
        out.append([255 * c for c in colorsys.hsv_to_rgb(hue, min(.86, s * ds), min(.95, v * (dv if dv > 1 else 1 - (1 - dv) * deep)))])
    return np.array(out)


def dye(im, step):
    a = im[..., :3].astype(float)
    wood = (a[..., 0] > a[..., 2] + 5) & (im[..., 3] > 0)
    near = np.abs((a @ [.3, .59, .11])[..., None] - np.array([k[0] for k in KEY], float)).argmin(-1)
    out = im.copy()
    out[..., :3] = np.where(wood[..., None], a, ramp(step)[near]).round().clip(0, 255)
    return out


def lance(im, own, cx, tip, long, half, lean, tone, colours):
    """one leaf pointing up, its tip at (cx, tip): widest at two fifths of its way, a fold down the middle, light on the left"""
    high, wide = im.shape[:2]
    for y in range(max(0, int(tip)), min(high, int(tip + long) + 1)):
        t = (y + .5 - tip) / long
        if not 0 <= t <= 1:
            continue
        w = half * (min(1, (t / .5) ** .62) if t < .5 else 1 - .3 * (t - .5) / .5)
        x0 = cx + lean * (t * long)
        for x in range(wide):
            d = x + .5 - x0
            if abs(d) > max(w, .5):
                continue
            v = tone + (d < -.15 * w and t < .72) - (d > .45 * w) - (t > .8)
            if t < .16:
                v = max(v, tone + 1)                                    # light tips
            im[y, x] = (*np.clip(colours[min(5, max(1, v))], 0, 255).astype(int), 255)
            own[y, x] = v
        x = math.floor(x0 + w + .5)                                     # the shadow it throws on the one beside
        if 0 <= x < wide and im[y, x, 3] and t > .25 and own[y, x] > 1:
            im[y, x, :3] = np.clip(colours[1], 0, 255).astype(int)


def card(k, colours):
    im = np.zeros((28, 15, 4), np.uint8)
    own = np.zeros((28, 15), int)
    if k == 3:                                                          # the very top: one spire with a leaf on either side
        for leaf in ((4.0, 10, 18, 3.0, .03, 3), (11.0, 8, 20, 3.0, -.03, 2), (7.5, 0, 28, 3.6, 0, 4), (6.0, 17, 11, 3.2, .03, 3)):
            lance(im, own, *leaf, colours)
        return im
    a, b, c = [(8, 0, 5), (4, 7, 0), (0, 5, 9)][k]
    for cx, tip, half, lean, tone in sorted(((3.4, a, 3.4, .03, 3), (11.6, c, 3.4, -.03, 3), (7.5, b, 3.9, 0, 4)), key=lambda leaf: leaf[1]):
        lance(im, own, cx, tip, 28 - tip, half, lean, tone, colours)
    lance(im, own, [10.2, 4.8, 8.6][k], 15 + k, 13 - k, 3.7, 0, 3, colours)
    return im


def lances(im, colours):
    for k, u in enumerate((50, 66, 82, 108)):
        im[60:88, u:u + 15] = card(k, colours)
    return im


def wild():
    spec = importlib.util.spec_from_file_location('wild_leaves', HERE / 'wild_leaves.py')
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def tree():
    green = lances(np.array(Image.open(BLOCK / 'rf_cypress_leaves_crown.png').convert('RGBA')), wild().ramp('rf_cypress_leaves'))
    out = np.zeros((256, 512, 4), np.uint8)
    for i, step in enumerate(STEPS):
        out[i // 4 * 128:i // 4 * 128 + 128, i % 4 * 128:i % 4 * 128 + 128] = dye(green, step)
    return out


def own(name):
    leaves = wild()
    t = np.asarray(Image.open(BLOCK / f'{name}.png').convert('RGBA'))
    p = t[t[..., 3] > 0][:, :3].astype(float)
    p = p[np.argsort(p @ [.3, .6, .1])]
    shades = [p[int(q * (len(p) - 1))] for q in OWN[name]]
    leaves.LEAVES[name] = ('round', 5, 5.6, 2.3, 'ss_umbrella_tree')
    leaves.ramp = lambda *_: [shades[0] * .74] + shades
    return lances(leaves.sheet(name), leaves.ramp())



# dream_canopy 由暗到亮的六色，和最淡那張裡對應的色相、飽和度、亮度
DREAM = [(65, 47, 123), (88, 64, 167), (118, 74, 188), (150, 86, 209), (182, 105, 231), (209, 122, 245)]
PALE = [(252, .47, .58), (255, .41, .71), (259, .34, .82), (264, .27, .91), (269, .20, .96), (277, .14, .98)]


def pales(im):
    out = np.zeros((128, 512, 4), np.uint8)
    for i, t in enumerate((0, .38, .72, 1)):
        one = im.copy()
        for c, (h, s, v) in zip(DREAM, PALE) if t else ():
            at = np.array(colorsys.rgb_to_hsv(*(np.array(c) / 255)))
            to = colorsys.hsv_to_rgb(*(at + (np.array((h / 360, s, v)) - at) * t))
            one[(im[..., :3] == c).all(-1) & (im[..., 3] > 0), :3] = [round(255 * x) for x in to]
        out[:, i * 128:i * 128 + 128] = one
    return out


if __name__ == '__main__':
    to = Path(sys.argv[sys.argv.index('--to') + 1]) if '--to' in sys.argv else BLOCK
    Image.fromarray(tree()).save(to / 'labyrinth_tree_crown.png')
    for name in OWN:
        Image.fromarray(pales(own(name)) if name == 'dream_canopy' else own(name)).save(to / f'{name}_crown.png')
        if to == BLOCK:
            (to / f'{name}_crown.png.mcmeta').write_bytes((BLOCK / 'rf_cypress_leaves_crown.png.mcmeta').read_bytes())
            model = json.loads((BLOCK.parents[1] / 'models/block/rf_cypress_leaves_crown.json').read_text(encoding='utf-8'))
            model['textures'] = {'particle': f'mcslime:block/{name}', 'leaf': f'mcslime:block/{name}_crown'}
            (BLOCK.parents[1] / f'models/block/{name}_crown.json').write_text(json.dumps(model, indent=1) + '\n', encoding='utf-8', newline='\r\n')
