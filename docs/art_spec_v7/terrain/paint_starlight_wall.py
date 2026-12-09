"""Starlight Strand: the Grey Labyrinth wall as SR2 builds it, and the strand's grass sides without brown soil.

材質設定卡（Material Brief）
- ss_ruin_stone／ss_ruin_stone_pale／ss_ruin_stone_rose：灰色迷宮巨牆的巨大切石（SR2 實機：每塊石頭有好幾公尺、
  表面光滑、邊角圓潤，淡灰紫色，受光處偏粉）。在方塊世界裡一塊石頭由 8×5 個方塊組成，所以單一方塊的貼圖必須
  幾乎是平的：極窄明度跨度、只有很淡的柔和斑駁，平鋪後看不出格子。三種色調讓每塊大石頭彼此分得開。
  借 clay 的柔和細斑骨架。現實參照：打磨過的石灰岩砌石（埃及神廟的石灰岩塊）。
- ss_ruin_carving：石面上的刻紋（SR2 實機：大石頭表面有流動的曲線刻痕）。刻痕是凹進去的陰影，比石面暗、比石縫亮，
  同樣柔和。刻紋的線條在世界生成時以整塊石頭為單位畫出，貼圖本身不帶線條。
- ss_ruin_seam：大石頭之間的接縫（陰影中的石縫），偏藍紫、較暗、細顆粒。借 white_concrete_powder 的細顆粒。
- starlight_pink_grass_side／starlight_blue_grass_side：SR2 的星光海濱沒有棕色泥土，草毯直接蓋在淡色岩石上。
  保留原本的草穗邊（上緣），下面的棕土換成淡粉白／淡藍白的岩石。

寫入前先備份到 .texture_backups/2026-12-09_starlight_wall/。預覽：build/previews/starlight_wall.png。加 --dry 只出預覽。
"""
from __future__ import annotations

import importlib.util
import shutil
import sys
from pathlib import Path

from PIL import Image

_spec = importlib.util.spec_from_file_location('rf', Path(__file__).with_name('paint_route_a_rf.py'))
rf = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rf)

OUT = rf.OUT
BACKUP = Path('.texture_backups/2026-12-09_starlight_wall')
DRY = '--dry' in sys.argv


def grass_side(name: str, rock_base: str, cold_target: float) -> Image.Image:
    """The existing grass fringe over pale rock instead of brown soil."""
    old = Image.open(OUT / f'{name}.png').convert('RGBA')
    rock, _ = rf.surface('clay', rock_base, 0.78, 0.92, (5, 2), n=5, warm=6.0, cold=12.0, cold_target=cold_target)
    out = rock.copy()
    for x in range(16):
        for y in range(16):
            r, g, b, a = old.getpixel((x, y))
            # keep only the fringe: pink (red and blue both over green) or blue (blue well over red); the rest was soil
            fringe = (r > g + 25 and b > g + 5) or (b > r + 20 and b > g - 10)
            if fringe and a > 0:
                out.putpixel((x, y), (r, g, b, a))
    return out


def build() -> dict[str, Image.Image]:
    out = {}
    out['ss_ruin_stone'], _ = rf.surface('clay', '#c4bbd8', 0.72, 0.87, (3, 5), n=5, warm=8.0, cold=14.0, cold_target=250.0)
    out['ss_ruin_stone_pale'], _ = rf.surface('clay', '#dcd5ea', 0.84, 0.93, (6, 1), n=5, warm=8.0, cold=12.0, cold_target=255.0)
    out['ss_ruin_stone_rose'], _ = rf.surface('clay', '#d9bfd6', 0.8, 0.9, (2, 9), n=5, warm=10.0, cold=12.0, cold_target=300.0)
    out['ss_ruin_carving'], _ = rf.surface('clay', '#a39abf', 0.6, 0.72, (7, 3), n=5, warm=6.0, cold=16.0, cold_target=250.0)
    out['ss_ruin_seam'], _ = rf.surface('white_concrete_powder', '#7d7499', 0.42, 0.56, (4, 4), n=5, warm=6.0, cold=16.0, cold_target=245.0)
    out['starlight_pink_grass_side'] = grass_side('starlight_pink_grass_side', '#ecd3e4', 320.0)
    out['starlight_blue_grass_side'] = grass_side('starlight_blue_grass_side', '#d3dcef', 225.0)
    return out


def main():
    imgs = build()
    sheet = Image.new('RGBA', (len(imgs) * 52, 52), (40, 40, 48, 255))
    for i, (n, im) in enumerate(imgs.items()):
        tile = Image.new('RGBA', (48, 48))
        for ty in range(3):
            for tx in range(3):
                tile.paste(im, (tx * 16, ty * 16))
        sheet.alpha_composite(tile, (i * 52 + 2, 2))
        if DRY:
            continue
        dst = OUT / f'{n}.png'
        if dst.exists() and not (BACKUP / dst.name).exists():
            BACKUP.mkdir(parents=True, exist_ok=True)
            shutil.copy2(dst, BACKUP / dst.name)
        im.save(dst)
        print('wrote', dst)
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save('build/previews/starlight_wall.png')
    print('preview build/previews/starlight_wall.png')


if __name__ == '__main__':
    main()
