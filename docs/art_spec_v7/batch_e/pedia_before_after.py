"""圖鑑圖示前後對照：SR2 原圖｜舊圖（.texture_backups）｜新圖，每組一張，放大 6 倍。

用法：python -I docs/art_spec_v7/batch_e/pedia_before_after.py
輸出 docs/collab/models_review/batch_e/pedia_<組>_before_after.png。pedia 組的舊圖是原本借用的物品圖示。
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import sr2_icons as S  # noqa: E402

OUT = S.ROOT / 'docs/collab/models_review/batch_e'
OLD_PEDIA = {'radiant': None, 'gordo': 'pink_slime_spawn_egg', 'largo': 'honey_slime_spawn_egg',
             'rainbow_fields': 'pogofruit', 'starlight_strand': 'honey_plort', 'ember_valley': 'lava_dust',
             'powderfall_bluffs': 'perfect_snowflake', 'rainbow_island': 'radiant_ore', 'weather': 'lightning_mote'}


def old_of(which, name, new):
    if which == 'pedia':
        k = OLD_PEDIA[name[6:]]
        if k is None:
            return None                       # 原版下界之星，不在本專案
        p = S.BACKUP / 'textures/item' / f'{k}.png'
        return p if p.exists() else S.OUT / f'{k}.png'
    p = S.BACKUP / new.relative_to(S.ASSETS)
    return p if p.exists() else None


def sheet(which):
    src = S.icons(which)
    cols, cw, ch, z = 4, 320, 116, 96
    im = Image.new('RGBA', (cols * cw, ((len(src) + cols - 1) // cols) * ch + 18), (52, 54, 64, 255))
    d = ImageDraw.Draw(im)
    d.text((4, 2), 'SR2 | old | new', fill=(255, 230, 120, 255))
    for k, (n, (sr2, new, _)) in enumerate(src.items()):
        x, y = (k % cols) * cw, (k // cols) * ch + 18
        r = Image.open(sr2).convert('RGBA')
        r.thumbnail((z, z))
        im.alpha_composite(r, (x + 2, y + 14))
        o = old_of(which, n, new)
        if o is not None:
            im.alpha_composite(Image.open(o).convert('RGBA').resize((z, z), Image.NEAREST), (x + 104, y + 14))
        else:
            d.text((x + 110, y + 50), 'vanilla', fill=(200, 120, 120, 255))
        nw = Image.open(new).convert('RGBA')
        nw = nw.resize((z, z), Image.LANCZOS if nw.size[0] > 32 else Image.NEAREST)   # 256 px 的史萊姆平滑縮
        im.alpha_composite(nw, (x + 206, y + 14))
        d.text((x + 2, y + 1), n, fill=(230, 230, 230, 255))
    p = OUT / f'pedia_{which}_before_after.png'
    im.save(p)
    print(p.relative_to(S.ROOT))


if __name__ == '__main__':
    for w in ('slimes', 'birds', 'food', 'toys', 'pedia'):
        sheet(w)
