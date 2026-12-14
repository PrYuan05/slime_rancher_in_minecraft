#!/usr/bin/env python3
"""銅框對照圖：上排 SR2（ALl5YeG1MZw）四個參考畫面裁切，下兩排遊戲內截圖（review_brass_frame）＋貼圖預覽。

用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_brass/make_sheet.py
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

sys.stdout.reconfigure(encoding="utf-8")
REF = Path('docs/art_spec_v7/references/labyrinth_brass')
SHOTS = Path('run/screenshots')
OUT = Path('docs/collab/labyrinth_brass')
try:
    FONT = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 22)
except OSError:
    FONT = ImageFont.load_default()

CW, CH = 600, 400


def fit(im, w=CW, h=CH):
    im = im.convert('RGB')
    s = min(w / im.width, h / im.height)
    im = im.resize((max(1, int(im.width * s)), max(1, int(im.height * s))), Image.LANCZOS)
    out = Image.new('RGB', (w, h), (24, 22, 28))
    out.paste(im, ((w - im.width) // 2, (h - im.height) // 2))
    return out


def label(im, text):
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, im.width, 34), fill=(0, 0, 0))
    d.text((8, 4), text, font=FONT, fill=(255, 230, 150))
    return im


rows = [
    [(REF / 'sr2_2037_temple_door_ring.jpg', 'SR2 33:57（t=2037）神殿銅框圓門'),
     (REF / 'sr2_2040_tower_band.jpg', 'SR2 34:00（t=2040）塔上的銅箍'),
     (REF / 'sr2_2062_pillar_hoops.jpg', 'SR2 34:22（t=2062）石柱的銅箍'),
     (REF / 'sr2_2159_windmill_edges.jpg', 'SR2 35:59（t=2159）風車葉片銅邊')],
    [(SHOTS / 'bf_2_d3_d4.png', '遊戲內：直徑 3、4 圓門框'),
     (SHOTS / 'bf_3_d5_angle.png', '遊戲內：直徑 5（斜看，框深 4 px）'),
     (SHOTS / 'bf_4_tower_hoops.png', '遊戲內：圓塔兩圈銅箍（自動轉角）'),
     (SHOTS / 'bf_5_loop_blocks.png', '遊戲內：d2 圓角＋銅帶的葉片邊、銅方塊組')],
    [(SHOTS / 'bf_1_overview.png', '遊戲內：全景（白天）'),
     (SHOTS / 'bf_6_tower_above.png', '遊戲內：塔箍從上往下看'),
     (Path('build/previews/labyrinth_brass.png'), '貼圖：方塊／帶／d2～d5 圓框'),
     (None, '')],
]
OUT.mkdir(parents=True, exist_ok=True)
sheet = Image.new('RGB', (CW * 4 + 50, CH * 3 + 40), (14, 12, 16))
for r, row in enumerate(rows):
    for c, (path, text) in enumerate(row):
        if path is None:
            continue
        if not path.exists():
            print('missing', path)
            continue
        im = Image.open(path)
        if path.suffix == '.png' and 'previews' in str(path):
            im = im.convert('RGB')
        sheet.paste(label(fit(im), text), (10 + c * (CW + 10), 10 + r * (CH + 10)))
sheet.save(OUT / 'brass_frame_vs_sr2.jpg', quality=88)
print('→', OUT / 'brass_frame_vs_sr2.jpg')
