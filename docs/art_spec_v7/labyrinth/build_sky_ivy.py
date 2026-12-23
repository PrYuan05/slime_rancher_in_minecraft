"""天空區牆上的藤：綠藤、紅藤、藍藤（SR2 decoFieldsVines01～09，材質 objFieldsVines01／03_Red／02_Blue）。

繪製前設定卡
1. 這是什麼：爬在迷宮塔牆上、拱門邊的常春藤。綠藤四座塔都有；紅藤、藍藤只在塔 E 室內（左半紅、右半藍）。現在用原版藤蔓、
   crimson_spruce_leaves、starlight_blue_leaves 代替。方塊狀態和原版藤蔓一樣（north／east／south／west／up），可以直接換名字；
   多一個 tip：下面沒有藤時畫成收尖的尾巴。
2. 特性：有機、啞光。葉子像屋瓦一片蓋一片，葉尖朝下，每排葉子的下緣離開牆面（22.5°），下面那排在它的陰影裡。藤叢邊緣是葉子的輪廓，
   不能是方格的直線：葉片伸過方塊邊界 1～2 px，左右兩片深度不同，和隔壁方塊的葉片不同面。
3. 現實參照：常春藤（Hedera helix）的盾形葉；紅藤是秋天的地錦（Parthenocissus），菱形葉，夾幾片橘葉。
4. 原版基準：block/vine（貼牆、可爬、可多面）、block/azalea_leaves（一片片看得出形狀的葉子）。大小照 SR2：一片葉約 0.4 公尺，
   70% 是 4.5 px，畫 5×6 和 4×5 兩種。

參考畫面：綠藤 play4/seg_004 0:55（白天，壁龕燈上方）；紅藤、藍藤 play5/seg_000 4:26～4:27（塔 E 入口）；葉形照 SR2 的藤蔓貼圖。

    python -I docs/art_spec_v7/labyrinth/build_sky_ivy.py [--check]
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402

import sky_kit as kit  # noqa: E402
from leaf_kit import Leaf, NONE, Sheet, Sprite, leaves, noise, ramp, rot, table  # noqa: E402

# dark to light: SR2's own leaf colours, lit as in the daylight frames
RAMPS = {
    'labyrinth_ivy': ramp('#1d4a47', '#265b51', '#30705f', '#3d826b', '#4c9474', '#5fa57d', '#79b983', '#98cd86', '#b9df90'),
    'labyrinth_crimson_ivy': ramp('#38152f', '#4b1d39', '#612744', '#77324f', '#8d3f59', '#a34f64', '#b86570', '#cc8081', '#dfa19a'),
    'labyrinth_blue_ivy': ramp('#132262', '#182e7b', '#1d3d95', '#234eac', '#2c62bf', '#3b78cf', '#5590dc', '#79ace7', '#a3c8f1'),
}
RUSSET = ramp('#43202d', '#592a31', '#713636', '#89443c', '#a05344', '#b36651', '#c47c63', '#d3957c', '#e1b09a')
SHIELD = [table('..44..', '.4555.', '455544', '455443', '.44433', '..433.', '...3..'), table('..44..', '.5554.', '455544', '355444', '33444.', '.344..', '..3...'),
          table('.44.', '4554', '4543', '.443', '..3.'), table('.44.', '4554', '3544', '344.', '.3..')]
DIAMOND = [table('...4..', '..455.', '.45554', '455543', '.44433', '..433.', '...3..'), table('..4...', '.554..', '45554.', '345554', '33444.', '.334..', '..3...'),
           table('..4.', '.554', '4543', '.43.', '.3..'), table('.4..', '455.', '3454', '.34.', '..3.')]


def cluster(w, h, seed, shapes, few=0, clear=()):
    """A bunch of leaves w x h px, its outline made of leaves. few: leaves left out at random; clear: (left, right) margins at its foot."""
    rnd, spots = noise(seed), []
    rows = max(1, round((h - 7) / 3.7) + 1)
    for r in range(rows):
        y = round(r * (h - 7) / max(1, rows - 1)) if rows > 1 else 0
        a, b = (clear[0] * r / max(1, rows - 1), clear[1] * r / max(1, rows - 1)) if clear else (0, 0)
        wide = w - a - b
        n = max(1, round((wide - 1) / 4.4))
        for i in range(n):
            x = a + (wide - 6) * (i / (n - 1) if n > 1 else 0.5) + (rnd.uniform(0.6, 1.8) if r % 2 and 0 < i < n - 1 else 0)
            k, dy = int(rnd.integers(0, 2)), int(rnd.integers(-1, 2)) if 0 < r < rows - 1 else 0
            tone = int(rnd.choice([-1, 0, 1, 2], p=[.27, .43, .22, .08]))
            spots.append((min(max(0, int(round(x))), w - 6), min(max(0, y + dy), h - 7), k, tone))
    for _ in range(few):
        spots.pop(int(rnd.integers(len(spots))))
    return leaves(w, h, spots, shapes, seed)


def bright(t, add):
    return np.where(t == NONE, NONE, t + add)


def sprites(name):
    """{sprite name: Sprite}: b back, l and r the two plates of a row, s the leaves that stand out of the wall, t for the tail."""
    shapes, colours, red = (DIAMOND if 'crimson' in name else SHIELD), RAMPS[name], 'crimson' in name
    out = {}

    def add(key, tones, seed):
        s = Sprite(tones.shape[1], tones.shape[0]).put(tones, colours)
        if red:                                                 # a few leaves have turned russet
            rnd = noise(seed + 900)
            for _ in range(2 * (seed % 3 == 0)):
                k = int(rnd.integers(0, 2))
                x, y = int(rnd.integers(0, max(1, s.w - 5))), int(rnd.integers(0, max(1, s.h - 6)))
                if y + 7 > s.h or x + 6 > s.w:
                    continue
                t = np.where(shapes[k] == NONE, NONE, shapes[k])
                if s.on[y:y + 7, x:x + 6][t[:s.h - y, :s.w - x] != NONE].all():
                    s.put(t, RUSSET, x, y)
        out[key] = s

    # the back: leaves in the shade, going on without a seam from block to block upwards
    rnd = noise(41)
    spots = [(1 + round(i * 4.4 + 2.2 * (r % 2)) % 10, r * 4, int(rnd.integers(0, 2)), int(rnd.integers(-1, 1))) for r in range(4) for i in range(3)]
    back = np.full((16, 16), NONE)
    tall = leaves(16, 48, [(x, y + 16 * k, s, a) for x, y, s, a in spots for k in range(3)], shapes)
    back[:] = tall[16:32]
    add('back', bright(back, -2), 41)
    add('back_t', bright(cluster(11, 12, 43, shapes, clear=(3, 3)), -2), 43)
    for v in range(3):
        for r in range(2):
            add(f'l{v}{r}', cluster(10, 11, 100 + 10 * v + r, shapes), 100 + 10 * v + r)
            add(f'r{v}{r}', cluster(10, 10, 200 + 10 * v + r, shapes), 200 + 10 * v + r)
    for v in range(2):
        add(f's{v}', bright(cluster(6, 15, 300 + v, shapes, few=1), -1), 300 + v)
        add(f'tl{v}', cluster(8, 10, 400 + v, shapes, clear=(2, 0)), 400 + v)
        add(f'tr{v}', cluster(8, 9, 410 + v, shapes, clear=(0, 2)), 410 + v)
        add(f'tm{v}', cluster(8, 11, 420 + v, shapes, clear=(2, 2)), 420 + v)
    add('end', leaves(6, 7, [(0, 0, 0, 0)], shapes), 430)
    return out


TILT = 22.5


def plate(sp, key, x, y, z, tilt=TILT, yaw=0.0):
    """A plate of leaves hung on the wall behind it (z = 0) by its upper edge; its foot stands out."""
    return Leaf.hung(key, sp[key], (x, y, z), rot(y=yaw) @ rot(x=-tilt))


def body(sp, v):
    """One block of the ivy on a wall at z = 0, looking to +z."""
    lean = ((0, 0), (3, -2), (-2, 3))[v]
    out = [Leaf('back', sp['back'], (8, 8, 1), None, 'south')]
    for r, y in enumerate((16.0, 8.0)):
        out.append(plate(sp, f'l{v}{r}', 4.0 - 0.5 * (r == v % 2), y - 0.3, 1.8, TILT + lean[0] * (1 - 2 * r)))
        out.append(plate(sp, f'r{v}{r}', 12.3, y + 0.4, 2.7, TILT + lean[1] * (1 - 2 * r)))
    for i, x in enumerate(((4.4, 11.8), (7.9, 13.2), (2.7, 9.3))[v]):     # leaves edge on to the wall: they fill it seen from the side
        out.append(Leaf(f's{i}', sp[f's{i}'], (x, 7.7 + 0.6 * i, 3.6), rot(y=90 + (14, -11)[i])))
    return out


def tail(sp, v):
    """The lowest block of a strand: it runs out in a point."""
    x = (7.2, 9.0)[v]
    return [Leaf.hung('back_t', sp['back_t'], (x, 16, 1), rot(), 'south'), plate(sp, f'tl{v}', x - 2.6, 15.8, 1.8), plate(sp, f'tr{v}', x + 2.9, 16.4, 2.7, TILT - 2),
            plate(sp, f'tm{v}', x, 9.4, 1.6, TILT - 4), Leaf(f's{v}', sp[f's{v}'], (x + 0.4, 8.6, 3.3), rot(y=90 + 12)), plate(sp, 'end', x + (0.6, -0.7)[v], 4.6, 2.2, 12)]


def ceiling(sp):
    """Under a ceiling: bunches that hang from it at a slant."""
    out = []
    for i, (yaw, key) in enumerate(((0, 'l00'), (90, 'r11'), (180, 'l21'), (270, 'r20'))):
        m = rot(y=yaw + 8) @ rot(x=-52)
        out.append(Leaf.hung(key, sp[key], np.array([8, 15.6 - 0.35 * i, 8.0]) + rot(y=yaw + 8) @ np.array([(1.5, -1.5)[i % 2], 0, 0.4]), m))
    return out


SIDES = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def files():
    out = {}
    for name in RAMPS:
        sp = sprites(name)
        sheet = Sheet(name, sp)
        kinds = {**{f'body_{v}': body(sp, v) for v in range(3)}, **{f'tail_{v}': tail(sp, v) for v in range(2)}, 'ceiling': ceiling(sp)}
        for k, els in kinds.items():
            bad = kit.flicker(els)
            if bad:
                raise SystemExit(f'{name} {k}: flickers {bad[:3]}')
            out[f'models/block/{name}/{k}.json'] = sheet.model(els)
        out[f'textures/block/{name}.png'] = sheet.rgba
        turned = lambda m, y: {'model': f'mcslime:block/{name}/{m}', **({'y': y} if y else {})}
        parts = []
        for side, y in SIDES.items():
            parts.append({'when': {side: 'true', 'tip': 'false'}, 'apply': [turned(f'body_{v}', y) for v in range(3)]})
            parts.append({'when': {side: 'true', 'tip': 'true'}, 'apply': [turned(f'tail_{v}', y) for v in range(2)]})
        parts.append({'when': {'up': 'true'}, 'apply': [turned('ceiling', y) for y in (0, 90, 180, 270)]})
        out[f'blockstates/{name}.json'] = {'multipart': parts}
        whole = body(sp, 0) + [Leaf(e.mat, e.sprite, e.c - np.array([0, 16, 0]), e.m, ' '.join(e.faces)) for e in tail(sp, 1)]
        out[f'models/item/{name}.json'] = sheet.item(whole, 15.5, (0, 25, 0))
        out[f'items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}
        print(f'{name}: {sheet.size} px, {sheet.used:.0%} used, elements ' + ', '.join(f'{k} {len(e)}' for k, e in kinds.items()))
    return out


if __name__ == '__main__':
    sys.exit(1 if kit.save(files()) and '--check' in sys.argv else 0)
