"""天空區天花板的銅吊飾：一種吊鍊（碗形底座、桿、圓珠）和五種吊牌。

繪製前設定卡
1. 這是什麼：塔頂和 Prisma 核心室天花板垂下來的銅飾串。現在用 minecraft:iron_chain 代替（塔 E）。一串＝碗形底座＋2～6 段桿和圓珠＋最下面一塊吊牌。
     labyrinth_copper_chain            labyHangingTop、labyHangingChain01   底座 ⌀11 px、桿 2 px、圓珠 4 px
     labyrinth_copper_pendant_plate    labyHanging01 ×1.09  膠囊牌，凸邊、中間一道弧   7×16×4 px
     labyrinth_copper_pendant_keyhole  labyHanging02        下半有圓孔的牌             6×14×2 px
     labyrinth_copper_pendant_ring     labyHanging03        圓環                       10×10×2 px
     labyrinth_copper_pendant_flower   labyHanging04        圓環裡一朵五顆珠子的花     11×11×4 px
     labyrinth_copper_pendant_loop     labyHanging05 ×1.18  長圓環                     8×16×2 px
2. 特性：老銅，半啞光。邊緣磨亮，凹處偏暗，零星綠鏽（約一成）。不發光。
   顏色和牆上的銅邊、圓框同一組淡青銅（build_sky_bronze.py 的 RAMP；使用者 2026-12-25 選的乙）。
3. 現實參照：包漿的青銅風鈴、銅門環。
4. 原版基準：block/oxidized_copper 和 exposed_copper 的綠鏽面積比例；block/chain 的細桿粗細。
尺寸照 SR2 模型 × 70%（1 m = 11.2 px），圓的部分都用 22.5 度的斜條拼。

    python -I docs/art_spec_v7/labyrinth/build_sky_pendants.py [--check]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402

import sky_kit  # noqa: E402
from build_sky_bronze import ORDER, RAMP  # noqa: E402
from sky_kit import El, Thing, arc, box, flicker, post, rot, save, staves  # noqa: E402

# only here: the lamps and doors keep the kit's own darker copper. These models are drawn without the game's light by direction, so the ramp's
# dark half is as dark as the band on a wall beside them.
SHADE = (0.70, 0.75, 0.80, 0.84, 0.90, 0.95, 1.0, 1.0)
sky_kit.MATS['copper'] = ([tuple(c * k for c in rgb) for rgb, k in zip(sky_kit.hexes(*(RAMP[t] for t in ORDER)), SHADE)] + sky_kit.hexes('#f1cfab'), *sky_kit.MATS['copper'][1:])
sky_kit.PATINA = sky_kit.hexes('#524a35', '#635b42', '#776e50', '#8a805f', '#998f6d', '#afa582', '#c5bb99', '#d3caac', '#e0d9c0')

TURNS = (0.0, 22.5, 45.0, -22.5)
FULL, EIGHT = [22.5 * k for k in range(16)], [45.0 * k for k in range(8)]


def green(share):
    """Verdigris in soft patches."""
    def at(P, tags):
        q = np.floor((P + (0.3, 0.7, 0.1)) / (4, 3, 4)).astype(np.int64)
        r = (((q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791)) >> 4) & 1023
        return r < 1023 * share
    return at


def rod(y0, y1=16):
    return box(7, 9, y0, y1, 7, 9, 'copper', 'north south east west down')            # down: the lowest piece may hang free


def ball(y, r=2, x=8.0, z=8.0):
    """A bead: a box and another turned 45 degrees in it, a little higher."""
    return [box(x - r, x + r, y - r, y + r, z - r, z + r, 'copper'), El((x, y, z), (2 * r, 2 * r + 0.6, 2 * r), rot(y=45), 'copper')]


def chain(piece):
    e = [rod(0)]
    if piece == 'joint':
        e = [rod(0, 1), rod(5)] + ball(3)
    if piece == 'cap':
        e = [rod(0, 10)] + staves(4, 6, 13, 16, 16, 'copper', 'south down', 180) + staves(4, 5.4, 10, 13, 16, 'copper', 'south', 180, lean=-40) + post(4, 10, 11.4, 2, 'copper', front=False, up=False, down=True)
    return e


def frame(w, h, top, z0, z1, cut):
    """An upright capsule's rim, 2 px wide, its corners cut off at 45 degrees."""
    x0, x1, y0 = 8 - w / 2, 8 + w / 2, top - h
    e = [box(x0, x0 + 2, y0 + cut, top - cut, z0, z1, 'copper'), box(x1 - 2, x1, y0 + cut, top - cut, z0, z1, 'copper'),
         box(x0 + cut, x1 - cut, y0, y0 + 2, z0, z1, 'copper'), box(x0 + cut, x1 - cut, top - 2, top, z0, z1, 'copper')]
    for sx in (-1, 1):
        for sy, y in ((-1, y0), (1, top)):
            c = np.array([8 + sx * (w / 2 - cut / 2), y - sy * cut / 2, (z0 + z1) / 2])
            m = rot(z=-45 * sx * sy)
            e.append(El(c - m @ np.array([0, sy * 1.0, 0]), (int(np.ceil(cut * 1.42)) + 1, 2, z1 - z0 - 0.4), m, 'copper'))
    return e


def pendants():
    top = 14
    plate = [rod(top)] + frame(8, 16, top, 6, 10, 2) + [box(5.5, 10.5, top - 14.5, top - 1.5, 7.2, 8.8, 'copper', 'north south', tag='deep'),
        El((7.0, top - 9.4, 8), (4, 1, 3), rot(z=0), 'copper'), El((9.6, top - 10.4, 8), (3, 1, 2.4), rot(z=-45), 'copper')]
    keyhole = [rod(top), box(5, 11, 6, top - 1, 7, 9, 'copper'), box(6, 10, top - 1, top, 7.2, 8.8, 'copper', 'north south east west up')]
    keyhole += arc(3, 2, 3, 7, 9, EIGHT, 'copper', step=45) + [box(x, x + 1, 4.5, 6.5, 7.4, 8.6, 'copper', 'north south east west') for x in (5.2, 9.8)]
    ring = [rod(top)] + arc(top - 5, 3, 5, 7, 9, FULL, 'copper')
    flower = [rod(top)] + arc(top - 6, 4, 6, 6.5, 9.5, FULL, 'copper')
    for x, y in ((0, 0), (-1.9, 1.9), (1.9, 1.9), (-1.9, -1.9), (1.9, -1.9)):
        flower += [El((8 + x, top - 6 + y, 8), (2, 2, 3.4 if x else 4), rot(z=0 if x else 45), 'copper', tag='bead')]
    loop = [rod(top)] + [box(x, x + 2, top - 10, top - 6, 7, 9, 'copper', 'north south east west') for x in (4, 10)]
    loop += arc(top - 4, 2, 4, 7, 9, [a for a in EIGHT if a <= 90 or a >= 270], 'copper', step=45) + arc(top - 12, 2, 4, 7, 9, [a for a in EIGHT if 90 <= a <= 270], 'copper', step=45)
    return {'plate': plate, 'keyhole': keyhole, 'ring': ring, 'flower': flower, 'loop': loop}


def files():
    out = {}
    dark = lambda P, L, N, tags: np.where(tags == 'deep', -1.6, 0.0)
    for piece in ('rod', 'joint', 'cap'):
        name = 'labyrinth_copper_chain' + ('' if piece == 'rod' else f'_{piece}')
        t = Thing(name, chain(piece), 1, seed=31, patina=green(0.08))
        check(t)
        t.bake()
        out[f'textures/block/{name}.png'] = t.rgba
        out[f'models/block/{name}.json'] = t.models((0.0,))[(0, 0)]
        if piece == 'cap':
            out['models/item/labyrinth_copper_chain.json'] = t.item(14.0)         # as wide as high: turned, it reaches further
            out['items/labyrinth_copper_chain.json'] = {'model': {'type': 'minecraft:model', 'model': 'mcslime:item/labyrinth_copper_chain'}}
    out['blockstates/labyrinth_copper_chain.json'] = {'variants': {f'piece={p}': {'model': 'mcslime:block/labyrinth_copper_chain' + ('' if p == 'rod' else f'_{p}')} for p in ('rod', 'joint', 'cap')}}
    for i, (shape, els) in enumerate(pendants().items()):
        name = f'labyrinth_copper_pendant_{shape}'
        t = Thing(name, els, 1, seed=41 + i, extra=dark, patina=green(0.10))
        check(t)
        t.bake()
        out[f'textures/block/{name}.png'] = t.rgba
        for (k, _), m in t.models(TURNS).items():
            out[f'models/block/{name}/turn{k}.json'] = m
        # rotation counts 22.5 degrees clockwise from facing south; front and back are alike, so 8 of them are all there are
        out[f'blockstates/{name}.json'] = {'variants': {f'rotation={r}': {'model': f'mcslime:block/{name}/turn{-r % 4}', **({'y': 90 * q} if (q := (r + (0, 1, 2, -1)[-r % 4]) // 4 % 4) else {})} for r in range(8)}}
        out[f'models/item/{name}.json'] = t.item()
        out[f'items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}
        print(f'{name}: {len(t.els)} elements, {sum(len(e.faces) for e in t.els)} faces, {t.tw}x{t.th}')
    return out


BAD = []


def check(t):
    bad = flicker(t.els)
    if bad:
        BAD.append(f'{t.name}: flickers {[(b, t.els[b[0]].c.round(2).tolist(), t.els[b[2]].c.round(2).tolist()) for b in bad[:5]]}')


if __name__ == '__main__':
    made = files()
    if BAD:
        raise SystemExit('\n'.join(BAD))
    sys.exit(1 if save(made) and '--check' in sys.argv else 0)
