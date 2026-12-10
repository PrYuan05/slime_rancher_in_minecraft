"""SR2 粉晶市場看板＋攤位價格牌（fandom_SR2PlortMarket.jpg）。

使用者 2026-12-10：「可以，下一個設施」→ 市場看板；「對同時改一下 Stall 的 price sign」。
使用者選配色 B「牧場白藍」（docs/collab/models_review/ranch_towers/market_palettes.png）：
看板：深藍螢幕、凸起的白色外框、白色背板帶一條藍帶（取代黑板＋雲杉木），跟收集口、倉庫、精煉廠一致；
版面維持原本的（標題＋每列粉晶圖示、價格、漲跌箭頭，使用者：「我要的是本來的那種看版 他上面要有結晶與數量」），
只有價格牌的字改成奶油色（PlortMarketDisplayRenderer）。價格牌：同一套螢幕＋凸起外框。

輸出（覆寫前已備份到 .texture_backups/2026-12-10_market_sr2/）：
  textures/block/market_chalk.png        螢幕（可無縫平鋪，連成一大片看板）
  textures/block/market_chalk_tile.png   螢幕＋2 px 粉紅框（整塊模型／物品用）
  textures/block/market_frame.png        外框零件取樣用（外圈亮、內圈斜面暗）
  textures/block/market_back.png         粉紅背板與側面
  models/block/plort_market_board*.json、plort_price_sign.json

python -I docs/art_spec_v7/machines/paint_market_sr2.py
"""
import json
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/block'
MOD = ROOT / 'src/main/resources/assets/mcslime/models/block'


def hx(s):
    s = s.lstrip('#')
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


# 螢幕：深藍（暗部往紫藍），窄明度跨度
SCR = [hx('#1d2135'), hx('#21263c'), hx('#252a42'), hx('#2a2f49'), hx('#2f3550')]
# 白色外框：亮部微暖白、暗部往冷灰藍
PNK = {'hi': hx('#fdfbf6'), 'lt': hx('#f6f3ec'), 'md': hx('#e4e0d6'), 'sh': hx('#b9b6ad'), 'dp': hx('#96939a')}
BLUE = {'lt': hx('#4f82d2'), 'md': hx('#3d6fc0'), 'sh': hx('#2f58a0')}


def screen(seed=11):
    """16×16 螢幕：2～4 px 的低對比像素簇，環面無縫。"""
    rnd = random.Random(seed)
    im = Image.new('RGBA', (16, 16), SCR[2])
    px = im.load()
    for _ in range(26):
        cx, cy = rnd.randrange(16), rnd.randrange(16)
        c = SCR[rnd.choice((1, 1, 3, 3, 0, 4))]
        shape = rnd.choice((((0, 0), (1, 0)), ((0, 0), (1, 0), (2, 0)), ((0, 0), (1, 0), (0, 1)), ((0, 0), (0, 1))))
        for dx, dy in shape:
            px[(cx + dx) % 16, (cy + dy) % 16] = c
    return im


def frame_tile(base):
    """在 16×16 上畫 2 px 外框：外圈（上左亮、下右暗）＋內圈斜面（往螢幕的暗面）。"""
    im = base.copy()
    px = im.load()
    for i in range(16):
        for j in range(16):
            d = min(i, j, 15 - i, 15 - j)
            if d > 1:
                continue
            if d == 0:
                c = PNK['lt'] if (j == 0 or i == 0) else PNK['md']
                if j == 15 or i == 15:
                    c = PNK['sh']
                if j == 0 and 2 <= i <= 13:
                    c = PNK['hi'] if i % 5 else PNK['lt']
            else:
                c = PNK['md']
                if j == 1 or i == 1:
                    c = PNK['lt']
                if j == 14 or i == 14:
                    c = PNK['sh']
            px[i, j] = c
    for (x, y) in ((0, 0), (15, 0), (0, 15), (15, 15)):   # 圓角感：四個最外角改暗一階
        px[x, y] = PNK['sh'] if y == 0 else PNK['dp']
    return im


def back_panel():
    """白色背板：中間調為主，中間一條 2 px 藍帶（同收集口的藍）。"""
    rnd = random.Random(23)
    im = Image.new('RGBA', (16, 16), PNK['md'])
    px = im.load()
    for _ in range(18):
        x, y = rnd.randrange(16), rnd.randrange(16)
        c = rnd.choice((PNK['lt'], PNK['sh'], PNK['lt']))
        px[x, y] = c
        px[(x + 1) % 16, y] = c
    for x in range(16):
        px[x, 7] = BLUE['lt'] if x % 8 else BLUE['md']
        px[x, 8] = BLUE['sh']
    return im


def face(tex, uv, **kw):
    f = {'texture': tex, 'uv': uv}
    f.update(kw)
    return f


def frame_bar(side, z0, z1):
    """凸起外框的一條邊（z0～z1），正面取 market_frame 對應位置，內側邊用內圈斜面色、外側邊用外圈色。"""
    if side == 'top':
        return {'from': [0, 14, z0], 'to': [16, 16, z1], 'faces': {
            'south': face('#frame', [0, 0, 16, 2]), 'up': face('#frame', [0, 0, 16, 1]), 'down': face('#frame', [0, 14, 16, 15])}}
    if side == 'bottom':
        return {'from': [0, 0, z0], 'to': [16, 2, z1], 'faces': {
            'south': face('#frame', [0, 14, 16, 16]), 'down': face('#frame', [0, 15, 16, 16]), 'up': face('#frame', [0, 1, 16, 2])}}
    if side == 'left':
        return {'from': [0, 0, z0], 'to': [2, 16, z1], 'faces': {
            'south': face('#frame', [0, 0, 2, 16]), 'west': face('#frame', [0, 0, 1, 16]), 'east': face('#frame', [14, 0, 15, 16])}}
    return {'from': [14, 0, z0], 'to': [16, 16, z1], 'faces': {
        'south': face('#frame', [14, 0, 16, 16]), 'east': face('#frame', [15, 0, 16, 16]), 'west': face('#frame', [1, 0, 2, 16])}}


def body(z1, front):
    """背板＋螢幕：0～z1 厚，正面是螢幕，其餘粉紅。"""
    return {'from': [0, 0, 0], 'to': [16, 16, z1], 'faces': {
        'south': face(front, [0, 0, 16, 16]), 'north': face('#back', [0, 0, 16, 16]),
        'east': face('#back', [0, 0, z1, 16]), 'west': face('#back', [0, 0, z1, 16]),
        'up': face('#back', [0, 0, 16, z1]), 'down': face('#back', [0, 0, 16, z1])}}


def write_json(name, obj):
    (MOD / f'{name}.json').write_text(json.dumps(obj, indent=2) + '\n', encoding='utf-8')
    print('寫入', name)


def main():
    scr = screen()
    scr.save(TEX / 'market_chalk.png')
    frame_tile(scr).save(TEX / 'market_chalk_tile.png')
    frame_tile(scr).save(TEX / 'market_frame.png')
    back_panel().save(TEX / 'market_back.png')
    print('寫入 4 張貼圖')

    tex_board = {'particle': 'mcslime:block/market_back', 'screen': 'mcslime:block/market_chalk',
                 'back': 'mcslime:block/market_back'}
    write_json('plort_market_board_base', {'parent': 'minecraft:block/block', 'textures': tex_board,
                                           'elements': [body(1, '#screen')]})
    for side in ('top', 'bottom', 'left', 'right'):
        write_json(f'plort_market_board_frame_{side}', {'textures': {'frame': 'mcslime:block/market_frame'},
                                                        'elements': [frame_bar(side, 1, 2)]})
    write_json('plort_market_board', {'parent': 'minecraft:block/block',
                                      'textures': dict(tex_board, frame='mcslime:block/market_frame'),
                                      'elements': [body(1, '#screen')] + [frame_bar(s, 1, 2) for s in ('top', 'bottom', 'left', 'right')]})
    write_json('plort_price_sign', {'parent': 'minecraft:block/block',
                                    'textures': dict(tex_board, frame='mcslime:block/market_frame'),
                                    'elements': [body(2, '#screen')] + [frame_bar(s, 2, 3) for s in ('top', 'bottom', 'left', 'right')]})


if __name__ == '__main__':
    main()
