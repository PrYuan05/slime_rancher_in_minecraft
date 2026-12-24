"""野外樹的葉片圖集 <樹葉>_crown.png（128 x 128，16 texel／格）。形狀由程式依樹幹位置擺（client/render/tree）。

繪製前設定卡
1. 這是什麼：野外大樹、小樹的葉塊。葉形照 SR2 各區的樹：星光是圓瓣葉叢（objSanctuaryHeroTreeLeaves），彩虹原野柏樹是尖瓣星形葉（objFieldsHeroTreeLeaves01），
   餘燼的焦木是寬葉（objMagmaTreeCanopy01）。琥珀柏是蛋形尖葉，盆栽是小圓瓣，緋紅雲杉、紅杉、極光松是針葉枝，霧藍灌木葉是四瓣大圓葉。
2. 特性：啞光、一叢叢，每瓣有中肋和暗邊，上面的叢蓋住下面的，叢和叢之間留小縫；葉根收在圖的上緣，插進方塊裡。
3. 參照：八仙花的花球（圓瓣）、八角金盤（尖瓣）。
4. 原版基準：樹葉方塊，16 texel／格；顏色沿用現在的 <樹葉>.png，六階。

圖集（x, y, 寬, 高）：大葉片 4 張 (32i, 0, 30, 28)、短的 4 張 (32i, 110, 30, 18)；內層暗葉 (0, 42, 48, 48)；單塊的葉子 (50, 42, 16, 16)、壓暗的葉芯 (68, 42, 16, 16)、
撕邊葉片 4 張 (18i, 92, 16, 16)；細枝 (100, 42, 4, 28)

    python -I docs/art_spec_v7/overworld_trees/wild_leaves.py [--to 資料夾] [樹葉...]
"""
import functools
import importlib.util
import json
import math
import random
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime'
#        葉形, 一叢幾瓣, 叢的半徑, 瓣的半寬, 細枝用哪種木頭
LEAVES = {
    'starlight_pink_leaves': ('round', 5, 7.2, 2.9, 'ss_umbrella_tree'), 'starlight_blue_leaves': ('round', 5, 7.2, 2.9, 'ss_umbrella_tree'),
    'starlight_violet_leaves': ('round', 5, 7.2, 2.9, 'ss_umbrella_tree'),
    'rf_cypress_leaves': ('point', 7, 8.0, 2.3, 'rf_cypress_tree'),
    'rf_bonsai_leaves': ('round', 5, 5.6, 2.3, 'rf_bonsai_tree'),
    'ember_cypress_leaves': ('drop', 6, 8.0, 2.5, 'ev_amber_tree'),
    'ember_red_shrub': ('lobe', 5, 8.6, 3.6, 'ev_charwood_tree'),
    'crimson_spruce_leaves': ('spray', 4, 16.0, 4.6, 'crimson_spruce_tree'),
    'pb_spire_leaves': ('spray', 5, 15.0, 4.0, 'redwood_tree'),
    'pb_frost_shrub': ('round', 4, 7.4, 3.5, 'redwood_tree'),
    'aurora_pine_leaves': ('spray', 6, 14.0, 3.4, 'aurora_pine_tree'),
}

PLAIN = (.14, .46, .70, .88, .98)
LEAN = {'starlight_violet_leaves': 1.0, 'rf_bonsai_leaves': 1.6, 'ember_cypress_leaves': 1.0, 'ember_red_shrub': .8, 'crimson_spruce_leaves': .4, 'pb_spire_leaves': .4,
        'pb_frost_shrub': 2.0, 'aurora_pine_leaves': .7}                    # what balance() found (it takes a while)
LIGHT = {'starlight_pink_leaves': PLAIN, 'rf_cypress_leaves': PLAIN, 'starlight_blue_leaves': (.05, .27, .48, .72, .95)}
SPARK = {'aurora_pine_leaves': ((228, 92, 194), (250, 159, 212))}   # the pine's few pink buds


def ramp(name, turn=None):
    """0 the gap, 1 dark .. 5 light: the leaf block's own colours, the ends drawn in a little so that no blade shouts"""
    t = np.asarray(Image.open(ASSETS / f'textures/block/{name}.png').convert('RGBA'))
    p = t[t[..., 3] > 0][:, :3].astype(float)
    p = p[~(p[:, None] == np.array(SPARK.get(name, ((-1, -1, -1),)))).all(-1).any(1)]
    p = p[np.argsort(p @ [.3, .6, .1])]
    # the blade's own shares of dark and light differ from the old picture's: picked so that the crown as a whole stays as bright as it was
    r = [p[int(q * (len(p) - 1))] for q in (np.array(PLAIN) ** (turn or LEAN.get(name) or balance(name)) if turn or name not in LIGHT else LIGHT[name])]
    mid = np.mean(r, 0)
    r = [c + (mid - c) * k for c, k in zip(r, (.22, .10, 0, .04, .10))]
    return [r[0] * .74] + r



@functools.lru_cache(None)
def balance(name):
    """How far the shares lean to the light so that the blades come out as much lighter than the old picture as the three that were
    matched by eye against the whole tree (its dark inside shows through): 1.12 times."""
    full = ASSETS / f'textures/block/{name}_ctm.png'
    t = np.asarray(Image.open(full if full.exists() else ASSETS / f'textures/block/{name}.png').convert('RGBA'))
    want = (t[t[..., 3] > 0][:, :3] @ [.3, .6, .1]).mean() * 1.12

    def off(g):
        c = np.concatenate([card(name, i + 4 * zlib.crc32(name.encode()), R=ramp(name, g)) for i in range(4)], 1)
        return abs((c[c[..., 3] > 0][:, :3] @ [.3, .6, .1]).mean() - want)
    return min(np.arange(.3, 2.6, .1), key=off)


def rosette(im, R, kind, cx, cy, radius, petals, wide, turn, tone, wrap=False):
    """One tuft seen from above: petals round a middle, one row over another. tone: 1..5 of its main colour."""
    H, W = im.shape[:2]
    n = int(radius + 2)
    ys, xs = np.mgrid[-n:n + 1, -n:n + 1]
    ox, oy = math.floor(cx), math.floor(cy)
    dx, dy = xs + ox + .5 - cx, ys + oy + .5 - cy
    val = np.full(dx.shape, -1)
    for row, (scale, lift) in enumerate(((1, 0), (.62, 1))):
        for i in range(petals if row == 0 else max(4, petals - 2)):
            a = turn + (i + .5 * row) * 2 * math.pi / (petals if row == 0 else max(4, petals - 2))
            c, s = math.cos(a), math.sin(a)
            t = (dx * c + dy * s) / (radius * scale)
            b = -dx * s + dy * c
            if kind == 'round':
                half = wide * scale ** .5 * np.sqrt(np.clip(1 - ((t - .58) / .42) ** 2, 0, 1))
                half = np.where((t > 0) & (t <= .58), wide * scale ** .5 * (.45 + .55 * np.clip(t, 0, 1) / .58), half)
            elif kind == 'drop':                                          # an egg with a tip: widest past the middle
                half = wide * scale ** .4 * np.clip(np.where(t < .55, .3 + 1.27 * t, 1 - (np.maximum(t - .55, 0) / .45) ** 1.3), 0, 1)
            elif kind == 'lobe':                                          # broad, with a blunt tooth on each side, touching the next one
                half = wide * scale ** .4 * np.clip(np.where(t < .62, .35 + 1.05 * t, np.where(t < .72, .74, 1.05 - (np.maximum(t - .62, 0) / .38) ** 1.1)), 0, 1)
            else:
                half = wide * scale ** .4 * np.clip(np.where(t < .4, .5 + 1.25 * t, 1 - (np.maximum(t - .4, 0) / .6) ** 1.6), 0, 1)
            on = (t > 0) & (t < 1) & (np.abs(b) < half)
            lit = -(c * .5 + s * .85)                                     # the upper petals catch the light
            shaded = b > half - 1.05 if kind in ('round', 'lobe') else b > .1       # one side of a petal is darker: the round ones at the edge, the pointed ones from the fold on
            v = tone + lift - shaded + (lit > .55) * (t > .45) - (row == 0) * (t < .4)
            val = np.where(on, np.clip(v, 1, 5), val)
    for y, x in zip(*np.nonzero(val >= 0)):
        i, j = x - n + ox, y - n + oy
        if wrap or 0 <= i < W and 0 <= j < H:
            im[j % H, i % W] = (*np.clip(R[int(val[y, x])], 0, 255).astype(int), 255)


def spray(im, R, x, y, turn, long, wide, tone, wrap=False):
    """A conifer's twig, hanging: needles off both sides of a stem, slanting to its tip, a gap after each pair."""
    H, W = im.shape[:2]
    c, s = math.cos(turn), math.sin(turn)                                 # turn 0 hangs straight down
    n = int(long + wide + 2)
    for j in range(int(y) - n, int(y) + n + 1):
        for i in range(int(x) - n, int(x) + n + 1):
            if not wrap and not (0 <= i < W and 0 <= j < H):
                continue
            dx, dy = i + .5 - x, j + .5 - y
            a, b = dx * s + dy * c, dx * c - dy * s
            if a < 0 or a > long:
                continue
            half = wide * min(1, .45 + a / long * 2.2) * min(1, (long - a) / (long * .42) + .12)
            if abs(b) > max(half, .55):
                continue
            stem = abs(b) < .62
            row = (a - abs(b) * .85) % 3.0                                # which needle, and where across it
            if not stem and row > 2.05:
                if abs(b) > 1.4:
                    continue
                v = tone - 2                                              # the shadow between two needles, by the stem
            else:
                v = tone - (1 if b > .6 else 0) + (1 if a > long * .55 and b < .6 else 0) - (1 if a < long * .25 else 0)   # in the shadow at the root, light to the tip
            im[j % H, i % W] = (*np.clip(R[min(5, max(1, v))], 0, 255).astype(int), 255)


def hollow(im, R, x, y, turn, long, wide):
    """The shadow of the twig that comes next, on those under it."""
    H, W = im.shape[:2]
    j, i = np.mgrid[:H, :W]
    dx, dy = i + .5 - x, j + .5 - y
    a, b = dx * math.sin(turn) + dy * math.cos(turn), dx * math.cos(turn) - dy * math.sin(turn)
    im[(im[..., 3] > 0) & (a > long * .2) & (a < long * 1.08) & (np.abs(b) < wide * np.clip((long * 1.06 - a) / (long * .42) + .12, 0, 1) + 1)] = (*R[1].astype(int), 255)


def sprays(name, R, r, W, H, plan):
    """A card of twigs: they fan out from the upper edge, the outer and lower ones first."""
    _, count, long, wide, _ = LEAVES[name]
    im = np.zeros((H, W, 4), np.uint8)
    long = min(long, H - 4)
    for row, (n, y, tones) in enumerate(((count, H - long - 1.5, plan[0]), (count - 1, max(1, (H - long) * .45), plan[1]), (max(2, count - 3), 0, plan[2]))):
        for i in sorted(range(n), key=lambda i: -abs(i - (n - 1) / 2)):
            u = (i + .5) / n * 2 - 1
            x = W / 2 + u * (W / 2 - wide - 2.5)
            hollow(im, R, x, y - abs(u) * 2, u * .55, long, wide)
            spray(im, R, x + r.uniform(-.6, .6), y - abs(u) * 2 + r.uniform(-.8, .8), u * .55 + r.uniform(-.1, .1), long * r.uniform(.86, 1.02) * (1 if row < 2 else .8),
                  wide, tones[i % len(tones)])
    return im


def sparks(im, name, r, count):
    """A few buds, two pixels each, on the light parts."""
    if name not in SPARK:
        return im
    dark, light = SPARK[name]
    ys, xs = np.nonzero((im[:, :-1, 3] > 0) & (im[:, 1:, 3] > 0))
    for k in r.sample(range(len(ys)), count):
        im[ys[k], xs[k], :3], im[ys[k], xs[k] + 1, :3] = light, dark
    return im


def slit(im, cx, cy, radius):
    """A thin gap round the tuft that comes next, so that each stands by itself."""
    H, W = im.shape[:2]
    y, x = np.mgrid[:H, :W]
    d = np.hypot(x + .5 - cx, y + .5 - cy)
    im[(d < radius * .80) & (d > radius * .62)] = 0


def rooted(im):
    """Only what hangs together with the upper end stays, and the upper end comes to the picture's edge."""
    H, W = im.shape[:2]
    on = im[..., 3] > 0
    first = np.nonzero(on.any(1))[0][0]
    todo = [(y, x) for y in range(first, first + 5) for x in range(W // 4, W * 3 // 4) if on[y, x]]
    seen = set(todo)
    while todo:
        y, x = todo.pop()
        for q in ((y + 1, x), (y - 1, x), (y, x + 1), (y, x - 1)):
            if 0 <= q[0] < H and 0 <= q[1] < W and on[q] and q not in seen:
                seen.add(q)
                todo.append(q)
    out = np.zeros_like(im)
    for y, x in seen:
        out[y - first, x] = im[y, x]
    return out


def card(name, seed, W=30, H=28, R=None):
    kind, petals, radius, wide, _ = LEAVES[name]
    R, r, im = ramp(name) if R is None else R, random.Random(seed), np.zeros((H, W, 4), np.uint8)
    plan = [[(2, 3, 3), (3, 3), (3, 4)], [(3, 2, 3), (4, 3), (3, 3)], [(3, 3, 2), (3, 4), (3, 3)], [(3, 3, 3), (3, 3), (4, 3)]][seed % 4]
    if kind == 'spray':
        return sparks(rooted(sprays(name, R, r, W, H, plan)), name, r, 3)
    # the lowest first: upper tufts lie over lower ones
    if radius < 6 and H > 20:                                             # small tufts: one row more
        rows = [(H - radius - .5, (2, 3, 3, 2)), (H * .60, plan[0]), (H * .40, (3, 4, 3, 3)), (radius * .95, plan[1])]
    else:
        rows = [(H - radius - .5, plan[0]), (H * .52, plan[1]), (radius * .95, plan[2])] if H > 20 else [(H - radius - .5, plan[0]), (radius * .9, plan[1])]
    for k, (y, tones) in enumerate(rows):
        n = len(tones)
        for i in r.sample(range(n), n):
            u = (i + .5) / n * 2 - 1
            x = W / 2 + u * (W / 2 - radius * .55) + r.uniform(-.8, .8)
            q = radius * r.uniform(.88, 1.06)
            yy = y - (abs(u) * 3.2 if k == 0 else 0) + r.uniform(-1, 1)
            slit(im, x, yy, q)
            rosette(im, R, kind, min(max(x, q * .8), W - q * .8), yy, q, petals, wide, r.uniform(0, 6.28), tones[i % len(tones)])
    return rooted(im)


def under(name, seed=3, tones=(2, 2, 3)):
    """32 x 32, closed, wraps both ways: the leaves deeper in"""
    kind, petals, radius, wide, _ = LEAVES[name]
    R, r = ramp(name), random.Random(seed)
    im = np.zeros((32, 32, 4), np.uint8)
    im[:] = (*R[0].astype(int), 255)
    if kind == 'spray':
        for k in range(5):
            for i in range(6):
                spray(im, R, i * 5.33 + 2.7 * (k % 2) + r.uniform(-.8, .8), k * 6.4, r.uniform(-.35, .35), 9, wide * .8, r.choice(tones), True)
        return im
    for k in range(4):
        for i in range(4):
            rosette(im, R, kind, i * 8 + 4 * (k % 2) + r.uniform(-1, 1), k * 8 + r.uniform(-1, 1), radius * .86, petals, wide, r.uniform(0, 6.28), r.choice([2, 2, 3]), True)
    return im


def torn(tile, seed):
    """The leaf block's own picture with a ragged edge."""
    r = np.random.default_rng(seed)
    im = np.roll(tile, (int(r.integers(16)), int(r.integers(16))), (0, 1)).copy()
    y, x = np.mgrid[:16, :16] - 7.5
    a, turn = np.arctan2(y, x), r.uniform(0, 6.28, 3)
    im[np.hypot(x, y) > 7.1 + .9 * np.sin(3 * a + turn[0]) + .7 * np.sin(5 * a + turn[1]) + .5 * np.sin(8 * a + turn[2])] = 0
    return im


def sheet(name):
    im = np.zeros((128, 128, 4), np.uint8)
    for i in range(4):
        im[0:28, i * 32:i * 32 + 30] = card(name, i + 4 * zlib.crc32(name.encode()))
        im[110:128, i * 32:i * 32 + 30] = card(name, i + 4 * zlib.crc32(f'{name} short'.encode()), H=18)
    im[42:90, 0:48] = np.tile(under(name), (2, 2, 1))[:48, :48]
    tile = np.asarray(Image.open(ASSETS / f'textures/block/{name}.png').convert('RGBA'))
    if LEAVES[name][0] == 'spray':                                        # its needles, or the single blocks at a crown's edge stand out as bands
        tile = under(name, 5, (3, 3, 4))[8:24, 8:24].copy()
        tile[torn(tile, 9)[..., 3] == 0] = 0
        tile = np.where(tile[..., 3:] > 0, tile, under(name)[8:24, 8:24])
    im[42:58, 50:66] = tile
    im[42:58, 68:84] = np.where(tile[..., 3:] > 0, tile, np.array([*ramp(name)[1], 255]).astype(np.uint8))
    for i in range(4):
        im[92:108, i * 18:i * 18 + 16] = torn(tile, zlib.crc32(f'{name}{i}'.encode()))
    im[42:70, 100:104] = twig(name)
    return im



def twig(name):
    """4 x 28 of the tree's own bark: two shades lying along it."""
    log = {'ss_umbrella_tree': 'ss_puffball', 'redwood_tree': 'redwood'}.get(LEAVES[name][4], LEAVES[name][4].removesuffix('_tree'))
    t = np.asarray(Image.open(ASSETS / f'textures/block/{log}_log.png').convert('RGBA'))
    return np.tile(t, (2, 1, 1))[:28, 6:10]


if __name__ == '__main__':
    a = sys.argv[1:]
    to = Path(a[a.index('--to') + 1]) if '--to' in a else ASSETS / 'textures/block'
    spec = importlib.util.spec_from_file_location('fruit_leaves', ASSETS.parents[4] / 'docs/art_spec_v7/fruit_trees/leaves.py')
    fruit = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(fruit)
    crown = (ASSETS / 'models/block/pogofruit_crown.json').read_text(encoding='utf-8')
    for name in [n for n in LEAVES if n in a] or LEAVES:
        Image.fromarray(sheet(name)).save(to / f'{name}_crown.png')
        if '--to' in a:
            continue
        both = {'particle': f'mcslime:block/{name}', 'leaf': f'mcslime:block/{name}_crown'}
        for path, text in ((f'textures/block/{name}_crown.png.mcmeta', '{\n  "texture": {\n    "mipmap_strategy": "dark_cutout"\n  }\n}\n'),
                           (f'models/block/{name}_crown.json', json.dumps(json.loads(crown) | {'textures': both}, indent=1) + '\n'),
                           (f'models/item/{name}.json', json.dumps(fruit.item(name) | {'textures': both}, indent=1) + '\n')):   # the block in the hand: one bush
            (ASSETS / path).write_text(text, encoding='utf-8', newline='\r\n')
