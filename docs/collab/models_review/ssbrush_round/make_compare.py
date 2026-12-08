"""工法 H 重畫（2026-12-09）前後對照：前＝上一輪截圖（從舊對照圖取右半「AFTER」或原圖），後＝這一輪 review_models 截圖。

用法（在專案根目錄）：python -I docs/collab/models_review/ssbrush_round/make_compare.py <這一輪截圖資料夾>
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).parent
REV = HERE.parent
NEW = Path(sys.argv[1])

# 這一輪的排名 → 上一輪的來源
BEFORE = {
    'soil_snares': 'compare_models_03_soil_snares_{v}.png',
    'eggs': 'batch3/compare_eggs_{v}.png',
    'nodes_tall_mineral': 'batch3/compare_nodes_mineral_{v}.png',
    'nodes_tall_geyser_hive': 'batch3/compare_nodes_geyser_hive_{v}.png',
    'prisma_c': 'batch3/compare_prisma_c_{v}.png',
    'prisma_on': 'batch3/compare_prisma_on_{v}.png',
    'prisma_a': 'tall_prisma/compare_prisma_a_{v}.png',
    'prisma_b': 'tall_prisma/compare_prisma_b_{v}.png',
    'tall_prisma_a': 'tall_prisma/models_28_tall_prisma_a_{v}.png',
    'tall_prisma_b': 'tall_prisma/models_29_tall_prisma_b_{v}.png',
}


def before_img(src):
    """舊圖都是 854×480 的遊戲截圖＋上方標題列；左右對照圖的右半是上一輪的成果。所以一律取右下角 854×480。"""
    im = Image.open(REV / src).convert('RGB')
    return im.crop((im.width - 854, im.height - 480, im.width, im.height))


def main():
    for row, pat in BEFORE.items():
        for v in ('close', 'angle'):
            news = sorted(NEW.glob(f'models_*_{row}_{v}.png'))
            if not news:
                print('缺', row, v)
                continue
            a = before_img(pat.format(v=v))
            b = Image.open(news[0]).convert('RGB')
            h = 480
            a = a.resize((round(a.width * h / a.height), h))
            b = b.resize((round(b.width * h / b.height), h))
            out = Image.new('RGB', (a.width + b.width + 6, h + 22), (20, 20, 24))
            out.paste(a, (0, 22))
            out.paste(b, (a.width + 6, 22))
            d = ImageDraw.Draw(out)
            d.text((6, 5), f'BEFORE {row}_{v}', fill=(230, 230, 230))
            d.text((a.width + 12, 5), 'AFTER (ssbrush)', fill=(140, 230, 140))
            dst = HERE / f'compare_{row}_{v}.png'
            out.save(dst)
            print('寫入', dst)


if __name__ == '__main__':
    main()
