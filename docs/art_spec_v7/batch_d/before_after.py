"""第 D 批貼圖前後對照：左邊是 .texture_backups 裡的原檔，右邊是現在的貼圖，各平鋪 2×2（動畫取第一幀）。
用法：python -I docs/art_spec_v7/batch_d/before_after.py"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[3]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/block'
BK = ROOT / '.texture_backups/2026-12-09_batch_d/textures/block'
OUT = ROOT / 'docs/collab/models_review/batch_d/textures_before_after.png'
NAMES = ['labyrinth_stone_brick', 'labyrinth_pale_brick', 'labyrinth_dark_brick', 'gilded_labyrinth_brick',
         'labyrinth_void_crack', 'geyser', 'map_data_node_locked', 'map_data_node_unlocked', 'plort_door_closed',
         'plort_door_open', 'plort_statue_idle', 'plort_statue_active', 'aurora_bridge_faint',
         'aurora_bridge_solid', 'sr2_part_cyan_glow']
SC, COLS = 4, 3


def tile(p: Path):
    im = Image.open(p).convert('RGBA')
    im = im.crop((0, 0, im.width, im.width))
    t = Image.new('RGBA', (32, 32), (60, 66, 84, 255))
    for a in (0, 16):
        for b in (0, 16):
            t.alpha_composite(im.resize((16, 16), Image.NEAREST), (a, b))
    return t.resize((32 * SC, 32 * SC), Image.NEAREST)


def main():
    c = 32 * SC
    w, h = 2 * c + 24, c + 18
    rows = (len(NAMES) + COLS - 1) // COLS
    sheet = Image.new('RGBA', (COLS * w, rows * h), (34, 34, 40, 255))
    d = ImageDraw.Draw(sheet)
    for i, n in enumerate(NAMES):
        x, y = (i % COLS) * w, (i // COLS) * h
        d.text((x, y), n, fill=(230, 230, 230, 255))
        if (BK / f'{n}.png').exists():
            sheet.alpha_composite(tile(BK / f'{n}.png'), (x, y + 14))
        sheet.alpha_composite(tile(TEX / f'{n}.png'), (x + c + 6, y + 14))
    sheet.save(OUT)
    print('wrote', OUT.relative_to(ROOT))


if __name__ == '__main__':
    main()
