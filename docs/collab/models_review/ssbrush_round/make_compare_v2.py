"""第二輪（使用者 2026-12-09 回饋：曲面漸層、鏡面過渡、苔過渡到側面、兩顆蛋用舊版）前後對照：
前＝第一輪截圖 raw/，後＝這一輪截圖（引數給的資料夾，複製到 v2/raw/）。輸出 v2/compare_*.png。

用法（在專案根目錄）：python -I docs/collab/models_review/ssbrush_round/make_compare_v2.py <這一輪截圖資料夾>
"""
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).parent
NEW = Path(sys.argv[1])
OUT = HERE / 'v2'


def main():
    (OUT / 'raw').mkdir(parents=True, exist_ok=True)
    for b_path in sorted(NEW.glob('models_*.png')):
        shutil.copy2(b_path, OUT / 'raw' / b_path.name)
        a_path = HERE / 'raw' / b_path.name
        if not a_path.exists():
            print('缺第一輪', b_path.name)
            continue
        a, b = Image.open(a_path).convert('RGB'), Image.open(b_path).convert('RGB')
        out = Image.new('RGB', (a.width + b.width + 6, a.height + 22), (20, 20, 24))
        out.paste(a, (0, 22))
        out.paste(b, (a.width + 6, 22))
        d = ImageDraw.Draw(out)
        row = b_path.stem.split('_', 2)[2]
        d.text((6, 5), f'ROUND 1 {row}', fill=(230, 230, 230))
        d.text((a.width + 12, 5), 'ROUND 2 (form shading / transitions)', fill=(140, 230, 140))
        out.save(OUT / f'compare_{row}.png')
        print('寫入', OUT / f'compare_{row}.png')


if __name__ == '__main__':
    main()
