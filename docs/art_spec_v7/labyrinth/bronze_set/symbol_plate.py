"""青銅門上的符號牌（圖 104 的 C，方塊 labyrinth_symbol_plate）：一圈石頭圓環，裡面一塊銅盤，盤上是岩漿符號。

繪製前設定卡
1. 這是什麼：SR2 labyrinthDoor_* 拱頂前面的牌子，告訴玩家這扇門由哪一種機關控制。熔岩開關房的是岩漿。
2. 特性：石環是啞光的牆石；銅盤是舊青銅，邊緣貼著石環的地方暗一圈；符號會發光。
3. 現實參照：石砌圓形徽章框，中間嵌一塊敲平的銅盤。
4. 原版基準：石環直接用旁邊牆上的 labyrinth_sky_smooth；銅盤用通用青銅的表面；符號一格一個像素，不做漸層。

- 門是四格寬，中心在兩格中間，所以牌子的中心放在這一格的邊上。整塊牌子是一個方塊、一個模型。
- 石環用 16 段斜的零件，外半徑 18.5 px，內半徑 12.5 px；前面多一道凸起，背面貼牆，不懸空。
- 符號照 SR2 labyDoorSymbolDecal_bronze_Lava 右下角那一個重畫：一個圓環，下面一個有兩隻手、三隻腳的身體。
- 符號有兩種：關著時是銅盤上的淺色浮雕，開關啟動後亮起岩漿橘。
  浮雕照使用者錄影裡溫室的花朵門（同一款門，terrarium_flower_door.jpg）。
  亮起來的顏色不確定：SR2 檔案裡符號是紅綠藍的遮罩色，錄影沒有拍到亮的，這裡沿用現在的岩漿橘。

    python -X utf8 docs/art_spec_v7/labyrinth/bronze_set/symbol_plate.py      寫進遊戲：方塊狀態、關著和亮著的模型、三張貼圖、物品圖
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parents[3] / 'src/main/resources/assets/mcslime'
TEX = ASSETS / 'textures'
sys.path.insert(0, str(HERE))
import bronze_block as bb  # noqa: E402

Y, OUT, IN, N = 11, 18.5, 12.5, 16                   # the middle's height in the cell (px), the ring's radii, its bars
LAVA = [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in ('b4501f', 'e98430', 'ffc163')]      # edge, body (labyrinth_ember_flat), core
SIGN = """
......####......
.....######.....
....###..###....
....##....##....
....###..###....
.....######.....
......####......
................
.##..........##.
.####......####.
..#####..#####..
...##########...
..############..
.####.####.####.
####...##...####
###....##....###
.......##.......
""".split()


def sign(lit=True):
    """32 x 32, 16 x 17 of them used: the sign with a darker lower edge and a bright core; unlit it is a relief in the disc's own metal."""
    tones = LAVA if lit else [tuple(bb.colour(np.array([[k]]))[0, 0]) for k in (bb.DEEP, bb.LIGHT, bb.SHINE)]
    on = np.zeros((19, 18), bool)
    on[1:18, 1:17] = np.array([[c == '#' for c in r] for r in SIGN])
    core = on & np.roll(on, 1, 0) & np.roll(on, -1, 0) & np.roll(on, 1, 1) & np.roll(on, -1, 1)
    foot = on & ~np.roll(on, -1, 0)
    a = np.zeros((32, 32, 4), np.uint8)
    for m, c in ((on, tones[1]), (core, tones[2]), (foot, tones[0])):
        a[:17, :16][m[1:18, 1:17]] = (*c, 255)
    return a


def disc():
    """32 x 32, 26 of them used: a round bronze plate; a dark line where it goes under the stone, a lit one inside that."""
    y, x = np.mgrid[:26, :26] + .5 - 13
    r = np.hypot(x, y)
    l = np.where(bb.SHEET == 9, bb.LOW, bb.SHEET)[64:90, 32:58].copy()
    l[r > 11.6] = bb.GROOVE
    l[(r > 10.6) & (r <= 11.6)] = np.where((x + y < 0), bb.DARK, bb.LIGHT)[(r > 10.6) & (r <= 11.6)]
    a = np.zeros((32, 32, 4), np.uint8)
    a[:26, :26, :3] = bb.colour(l)
    a[:26, :26, 3] = np.where(r < 13.2, 255, 0)
    return a


def ring(r0, r1, depth, odd):
    """N bars round the middle, from the wall (x 0) out to `depth`; every second one a hair lower, so no two faces lie in one plane."""
    out, wide = [], int(np.ceil(2 * r1 * np.tan(np.pi / N)))
    for k in range(N):
        d = depth - (k % 2) * .2
        a, b = r0 - (k % 2) * .2, r1 - (k % 2) * .2
        high = round(r1 - r0)
        u, v = (k * 5) % 8, (k * 3 + odd) % 6
        up = np.cos(2 * np.pi * k / N)                                            # the walls' arch beside it is not shaded by the game: each side has the tone of where it looks
        tone = lambda c: '#stone' + str(int(np.clip(round(8 + 2 * c), 6, 9)) * 10)
        side = {'uv': [u, v, u + wide, v + high], 'texture': '#stone90' if odd else '#stone80'}
        flat = {'uv': [u, 0, u + wide, round(depth)], 'texture': tone(up)}
        inner = {**flat, 'texture': tone(-up)}
        end = {'uv': [0, v, round(depth), v + high], 'texture': '#stone70'}
        out.append({'from': [0, Y + a, -wide / 2], 'to': [d, Y + b, wide / 2], 'rotation': {'origin': [0, Y, 0], 'axis': 'x', 'angle': k * 360 / N if k <= N / 2 else k * 360 / N - 360}, 'shade_direction_override': 'up',
                    'faces': {'east': side, 'up': flat, 'down': inner, 'north': end, 'south': dict(end)}})
    return out


def icon():
    """16 x 16: the same plate from the front, its sign lit"""
    y, x = np.mgrid[:16, :16] - 7.5
    r, lit = np.hypot(x, y), x + y < 0
    stone = [np.asarray(Image.open(TEX / f'block/labyrinth_sky_smooth_shade{k}.png').convert('RGB')).reshape(-1, 3).mean(0).round() for k in (60, 70, 80, 90)]
    a = np.zeros((16, 16, 4), np.uint8)
    for m, c in ((r < 8, stone[2]), ((r < 8) & (r > 7) & ~lit, stone[0]), ((r < 7) & (r > 6) & lit, stone[3]), ((r < 6.2) & ~lit, stone[1]), ((r < 6.2) & lit, stone[1])):
        a[m] = (*c, 255)
    a[r < 5.7] = (*bb.colour(np.array([[bb.GROOVE]]))[0, 0], 255)
    a[(r < 4.9) | (r < 5.7) & ~lit] = (*bb.colour(np.array([[bb.DARK]]))[0, 0], 255)
    for j, row in enumerate(('..####..', '..#..#..', '..####..', '#..##..#', '.######.', '..####..', '.##..##.', '.#....#.')):
        for i, c in enumerate(row):
            if c == '#':
                a[4 + j, 4 + i] = (*LAVA[2 if 1 < i < 6 and j in (0, 4) else 0 if j == 7 else 1], 255)
    return a


def model():
    els = ring(IN, OUT, 8, 0) + ring(IN + 1, OUT - 1, 10, 4)
    els.append({'from': [7, Y - 13, -13], 'to': [7, Y + 13, 13], 'shade_direction_override': 'up', 'faces': {'east': {'uv': [0, 0, 13, 13], 'texture': '#disc'}}})
    els.append({'from': [7.4, Y - 8.5, -8], 'to': [7.4, Y + 8.5, 8], 'shade_direction_override': 'up', 'light_emission': 15, 'faces': {'east': {'uv': [0, 0, 8, 8.5], 'texture': '#sign'}}})
    return {'textures': {'particle': 'mcslime:block/labyrinth_sky_smooth', **{f'stone{k}': f'mcslime:block/labyrinth_sky_smooth_shade{k}' for k in (60, 70, 80, 90)}, 'disc': 'mcslime:block/symbol_plate_disc', 'sign': 'mcslime:block/symbol_plate_lava'}, 'elements': els}


def write(path, data):
    path.write_text(json.dumps(data, indent=1) + '\n', encoding='utf-8', newline='\n')


if __name__ == '__main__':
    m, name = model(), 'labyrinth_symbol_plate'
    m['ambientocclusion'] = False                                                  # like the arch of trims round the gate
    m['textures'].update(disc=f'mcslime:block/{name}_disc', sign=f'mcslime:block/{name}_lava_off')
    lit = json.loads(json.dumps(m))
    lit['textures']['sign'] = f'mcslime:block/{name}_lava'
    del m['elements'][-1]['light_emission']                                        # the sign shines only when the gate has opened
    write(ASSETS / f'models/block/{name}.json', m)
    write(ASSETS / f'models/block/{name}_lit.json', lit)
    write(ASSETS / f'blockstates/{name}.json', {'variants': {f'facing={f},lit={str(on).lower()}': {'model': f'mcslime:block/{name}' + '_lit' * on, **({'y': y} if y else {})}
                                                             for f, y in (('east', 0), ('south', 90), ('west', 180), ('north', 270)) for on in (False, True)}})
    write(ASSETS / f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}})
    write(ASSETS / f'models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'mcslime:item/{name}'}})
    for path, im in ((f'block/{name}_lava', sign()), (f'block/{name}_lava_off', sign(False)), (f'block/{name}_disc', disc()), (f'item/{name}', icon())):
        Image.fromarray(im).save(TEX / (path + '.png'))
    print(name, len(m['elements']), 'elements,', sum(len(e['faces']) for e in m['elements']), 'faces')
