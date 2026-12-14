"""Ember 門後岩洞的紫藍色洞岩：ev_cave_plate_rock／ember_boulder_rock／ember_boulder_rock_dark 的 _violet 變體（2026-12-14）。

使用者：「岩洞照 SR2 改成紫藍色（要與 ember valley 相近 然後洞穴大小可以增大」。地形（#133）已把洞放大、岩壁換成 Ember
Valley 的三種洞岩，但遊戲裡仍偏紫灰、偏暗；SR2 9:09:38（RPOdy1XP2WI t=32978）的岩洞是中高飽和的藍紫色。
這裡沿用三種岩石的生成器與種子（同一套板塊、裂紋、4×4 位置拼貼），只換色階，所以和熔岩谷的岩石是同一家族。

32978 量到的顏色（docs/art_spec_v7/references/ember_violet_cave/）：
  受光的岩柱／洞底   #3f2d6f ~ #654699   H 245~280  S 50~60  V 44~60
  背光的大圓石／岩壁 #220f32 ~ #391d3f   H 270~300  S 55~73  V 20~25（是陰影，不是岩石固有色）
  洞穴深處的岩柱     #1d398a ~ #284fb1   H 223~231  S 77      V 54~70（被深處的藍光照到）
  → 固有色取受光面：藍紫 H ≈ 250、S ≈ 55；暗部往藍（cold_to 232，接近深處藍光），亮部往紫紅（hs 的 warm 方向，
    對應 SR2 受光面偏 H 280 的紫）。

材質設定卡（Material Brief）
1. 是什麼：熔岩谷洞穴（Ember 門後往灰色迷宮的岩洞）的岩壁。ev_cave_plate_rock_violet 是主岩壁（約 80%）、
   ember_boulder_rock_violet 是較亮的大圓石塊面、ember_boulder_rock_dark_violet 是洞頂與深處的暗岩。
   環境：洞裡沒有天光，被洞深處的藍光與水晶照亮 → 共通暗部收斂到深靛藍 #241f52 一帶。
2. 物理特性：冷卻熔岩的板塊與風化圓石，堅硬、啞光、大塊面圓潤（SR2 的岩面是大而圓的面）。啞光岩石 → 窄明度跨度
   （ΔLum ≈ 0.20~0.30），像素簇 2~6 px，不放單點高光；比原本三種岩石提高飽和（S 25~35% → 50~60%），
   明度稍提（遊戲裡洞內光照會再壓暗）。
3. 現實參照：夏威夷繩狀熔岩冷卻後的板狀表面（slabby pahoehoe，板緣微隆、縫深），以及藍紫色調的方鈉石
   （sodalite）／紫藍色的玄武岩在藍光下的樣子 —— 只借顏色的藍紫與暗部的深靛，結構仍是熔岩板塊。
4. 原版基準：block/basalt_top（板塊密度，原岩石已用）、block/amethyst_block（只借中高飽和紫色在啞光方塊上的
   明度跨度 ≈ 0.25 與暗部往藍）。結構沿用 island_gens.plates，與原岩石一致；只改色階。

用法（worktree 根目錄）：python -I docs/art_spec_v7/terrain/paint_ember_violet_cave.py [--dry]
新檔案，不覆寫任何既有貼圖（Writer 仍會在 .texture_backups/2026-12-14_ember_violet_cave/ 備份已存在的檔）。
預覽：build/previews/ember_violet_cave.png（每種岩石 4 款 64 px 拼貼 ＋ 16 px 單圖，並排原本的三種岩石）。
"""
from __future__ import annotations

import importlib.util
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import ctm_core as C  # noqa: E402
import island_gens as G  # noqa: E402

_argv, sys.argv = sys.argv, [sys.argv[0], 'ember', '--dry']   # the shared painter reads argv at import
_spec = importlib.util.spec_from_file_location('pic', HERE / 'paint_island_connected.py')
pic = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(pic)
sys.argv = _argv

DRY = '--dry' in sys.argv
W = C.Writer(Path('.texture_backups/2026-12-14_ember_violet_cave_r2'), DRY)
P = C.hs
COLD = 232   # darks lean to the deep-cave blue (round 1 ramps, kept for the record)


def V(*hsv):
    """Round 2 (2026-12-14, coordinator after the #133 shots: still too dark and grey-violet next to 32978): ramps given
    directly as (H, S%, V%) so the hue shift is explicit — darks deep indigo H 236~246 (not black, V >= 34), mids +10~15% V,
    lit faces magenta-violet H 268~281 at S 58~62 — the low end of the asked 270~290, because Minecraft's warm block
    light pushes them on toward wine-pink in game (first try at H 272~288 read pink under the light blocks)."""
    import colorsys
    out = []
    for h, sat, val in hsv:
        r, g, b = colorsys.hsv_to_rgb(h / 360, sat / 100, val / 100)
        out.append('#%02x%02x%02x' % (round(r * 255), round(g * 255), round(b * 255)))
    return out

# same generators and seeds as the Ember rocks (paint_sr2_cave_rock.py / paint_island_connected.py EMBER), violet ramps
SPECS = {
    'ev_cave_plate_rock_violet': dict(
        kind='cube', seed=704,
        pal=V((236, 62, 40), (241, 60, 47), (248, 58, 54), (258, 58, 62), (268, 60, 70), (277, 62, 79)),
        gen=G.plates(count=13, aspect=1.25, tones=(2, 3, 3, 4), edge='dark', cracks=6, lit=0.95, grains=((1, 340), (-1, 340)))),
    'ember_boulder_rock_violet': dict(
        kind='cube', seed=402,
        pal=V((240, 58, 52), (248, 56, 59), (257, 56, 66), (266, 58, 73), (274, 60, 80), (281, 58, 87)),
        gen=G.plates(count=11, aspect=1.25, tones=(2, 3, 3, 4), cracks=14, grains=((1, 380), (-1, 380)))),
    'ember_boulder_rock_dark_violet': dict(
        kind='cube', seed=403,
        pal=V((234, 64, 34), (238, 62, 40), (244, 60, 46), (251, 58, 52), (259, 58, 58), (268, 60, 65)),
        gen=G.plates(count=13, aspect=1.25, tones=(2, 3, 3, 4), cracks=12, grains=((1, 420), (-1, 420)))),
}
ORIGINAL = {'ev_cave_plate_rock_violet': 'ev_cave_plate_rock', 'ember_boulder_rock_violet': 'ember_boulder_rock',
            'ember_boulder_rock_dark_violet': 'ember_boulder_rock_dark'}


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    results = {n: pic.build(n, s) for n, s in SPECS.items()}
    lines = []
    for n, r in results.items():
        lines += r['lines']
        if not DRY:
            pic.W = W
            pic.write(n, r)
            W.json(C.MODELS / f'{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'mcslime:block/{n}'}})
    # preview: per rock, the original's 4 maps then the violet 4 maps + 16 px single, 64 px cells
    rows = []
    for n, r in results.items():
        o = ORIGINAL[n]
        orig = [pic.tex(f'{o}_ctm' if k == 0 else f'{o}_ctm_v{k}') for k in range(4)]
        rows.append((o, orig + [pic.tex(o).resize((64, 64), Image.NEAREST)]))
        rows.append((n, r['maps'][n] + [r['small'][n].resize((64, 64), Image.NEAREST)]))
    lab = 230
    sheet = Image.new('RGBA', (lab + 5 * 68 + 4, len(rows) * 68 + 4), (30, 30, 36, 255))
    d = ImageDraw.Draw(sheet)
    for j, (name, ims) in enumerate(rows):
        d.text((6, 4 + j * 68 + 26), name, fill=(230, 230, 240, 255), font=C.FONT)
        for i, im in enumerate(ims):
            sheet.alpha_composite(im.convert('RGBA'), (lab + 4 + i * 68, 4 + j * 68))
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.save('build/previews/ember_violet_cave.png')
    print('\n'.join(lines))
    print('preview build/previews/ember_violet_cave.png', '(dry)' if DRY else f'wrote {len(W.written)} files')


if __name__ == '__main__':
    main()
