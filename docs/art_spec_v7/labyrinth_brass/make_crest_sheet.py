#!/usr/bin/env python3
"""銅紋章圓框（d6～d9）對照圖：SR2 神殿銅框圓門、#126 漩渦紋章（要搭得起來的那一圈）、紋章框貼圖，
加遊戲內 review_brass_crest 的 d5/d7/d9 並排與 d7、d9 近景。

用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_brass/make_crest_sheet.py [--big]
  --big：大框 d11～d17（review_brass_crest17），輸出 brass_crest17_vs_sr2.jpg
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

sys.stdout.reconfigure(encoding="utf-8")
sys.path.insert(0, str(Path(__file__).parent))
from paint_brass_frame import in_ring  # noqa: E402

REF = Path('docs/art_spec_v7/references/labyrinth_brass')
SHOTS = Path('run/screenshots')
TEX = Path('src/main/resources/assets/mcslime/textures/block')
OUT = Path('docs/collab/labyrinth_brass')
try:
    FONT = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 22)
except OSError:
    FONT = ImageFont.load_default()
CW, CH = 640, 400


def fit(im, w=CW, h=CH, smooth=True):
    im = im.convert('RGB')
    s = min(w / im.width, h / im.height)
    im = im.resize((max(1, int(im.width * s)), max(1, int(im.height * s))), Image.LANCZOS if smooth else Image.NEAREST)
    out = Image.new('RGB', (w, h), (24, 22, 28))
    out.paste(im, ((w - im.width) // 2, (h - im.height) // 2))
    return out


def label(im, text):
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, im.width, 34), fill=(0, 0, 0))
    d.text((8, 4), text, font=FONT, fill=(255, 230, 150))
    return im


def ring_preview(sizes=(5, 7, 9), scale=2):
    parts = []
    for d in sizes:
        n = 16 * d
        tex = Image.open(TEX / f'labyrinth_brass_ring_d{d}.png').convert('RGBA').crop((0, 0, n, n))
        bg = Image.new('RGBA', (n, n), (122, 112, 138, 255))
        mask = Image.new('L', (n, n), 0)
        mp = mask.load()
        for y in range(n):
            for x in range(n):
                if in_ring(d, x, n - 1 - y):
                    mp[x, y] = 255
        bg.paste(tex, (0, 0), mask)
        parts.append(bg.resize((n * scale, n * scale), Image.NEAREST))
    W = sum(p.width for p in parts) + 20 * (len(parts) - 1)
    out = Image.new('RGB', (W, max(p.height for p in parts)), (24, 22, 28))
    x = 0
    for p in parts:
        out.paste(p, (x, out.height - p.height))
        x += p.width + 20
    return out


BIG = '--big' in sys.argv
if BIG:
    rows = [
        [(REF / 'sr2_2037_temple_door_ring.jpg', 'SR2 33:57（t=2037）神殿銅框圓門'),
         ('preview', '貼圖：d7 → d11、d13、d15、d17（同一套紋章）'),
         (SHOTS / 'bc17_4_d17_rim.png', '遊戲內：d17 左上外緣（40 顆 3×3 鉚釘、珠串帶）')],
        [(SHOTS / 'bc17_1_d11_to_d17.png', '遊戲內：d11、d13、d15、d17 並排'),
         (SHOTS / 'bc17_2_d17_front.png', '遊戲內：d17 正面（框寬 14 px，內圈直徑約 15.25 格）'),
         (SHOTS / 'bc17_3_d17_angle.png', '遊戲內：d17 斜看（凸脊 3 列、內唇 2 列）')],
    ]
else:
    rows = [
        [(REF / 'sr2_2037_temple_door_ring.jpg', 'SR2 33:57（t=2037）神殿銅框圓門'),
         (REF / 'medallion_126_sm_2_close.jpg', '#126 漩渦紋章（層疊浮雕，要搭的那一圈）'),
         ('preview', '貼圖：d5 一般框 → d7、d9 紋章框（×2）')],
        [(SHOTS / 'bc_1_d5_d7_d9.png', '遊戲內：d5、d7、d9 並排（框寬 6／8／9 px）'),
         (SHOTS / 'bc_2_d7_close.png', '遊戲內：d7 包住圓門洞（正面）'),
         (SHOTS / 'bc_3_d7_angle.png', '遊戲內：d7 斜看（外緣、內唇凸 5 px，珠串帶 4 px）')],
        [(SHOTS / 'bc_4_d9_close.png', '遊戲內：d9 近景'), (None, ''), (None, '')],
    ]
OUT.mkdir(parents=True, exist_ok=True)
sheet = Image.new('RGB', (CW * 3 + 40, CH * len(rows) + 10 * (len(rows) + 1)), (14, 12, 16))
for r, row in enumerate(rows):
    for c, (path, text) in enumerate(row):
        if path is None:
            continue
        if path == 'preview':
            im = fit(ring_preview((7, 11, 13, 15, 17), 1) if BIG else ring_preview(), smooth=False)
        elif not path.exists():
            print('missing', path)
            continue
        else:
            im = fit(Image.open(path))
        sheet.paste(label(im, text), (10 + c * (CW + 10), 10 + r * (CH + 10)))
dst = OUT / ('brass_crest17_vs_sr2.jpg' if BIG else 'brass_crest_vs_sr2.jpg')
sheet.save(dst, quality=90)
print('wrote', dst)
