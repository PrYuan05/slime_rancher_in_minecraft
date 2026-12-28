"""熔岩區的銅邊（labyrinth_copper_trim 裡材質是 bronze 的零件）加上通用淡青銅的花紋。圖 104，使用者 2026-12-29 說照建議做。

繪製前設定卡
1. 這是什麼：拱圈、欄杆、路緣、地上的嵌條、格柵，斜著放的一段一段的銅條。以前每一面只有一個單色。
2. 特性：和通用青銅方塊（bronze_block.py）同一種金屬。哪一面亮、哪一面暗還是照原本的五個色階，這裡只加面上的深淺；
   4 px 以上的面，上緣多一條 1 px 的亮線，下緣一條暗線（上下一樣高的兩邊都亮），由遊戲加上去（client/model/TrimRims）。
3. 現實參照：老教堂的青銅窗框；SR2 envLabyrinthBronzeTrim01（大片很平，只有邊上一條細亮線）。
4. 原版基準：block/copper_block（相鄰色階差很小、整片連續）。
顏色只用 materials.json 的 bronze。

- 圖照世界位置鋪（client/model/LaidQuad），所以一段一段的零件接起來花紋是連著的，兩段疊在一起的地方也不會閃。
- 零件的編號、形狀都不用動：copper_trim_parts.json 一個字也沒有改，新房間的銅邊會自己有花紋。
- shine：最亮那兩階的上緣，淺色裡有幾段反光。low：中間那一階的下緣。

    python -X utf8 docs/art_spec_v7/labyrinth/bronze_set/build_bronze_trims.py      -> labyrinth_trim_bronze_*.png
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parents[1])]
import bronze_block as bb  # noqa: E402
from hand_painted import locked  # noqa: E402

BLOCKS = HERE.parents[3] / 'src/main/resources/assets/mcslime/textures/block'
TONES = {'deep': bb.DEEP, 'dark': bb.DARK, 'mid': bb.WARM, 'light': bb.MID, 'hi': bb.LIGHT}      # the plain colours labyrinth_bronze_flat_*


def surface():
    """4 x 4 blocks of the common bronze's surface that wrap: how many tones darker or lighter than its side's own"""
    bb.N = 64                                                      # its noise and its level runs, on half the sheet
    n = .66 * bb.noise(131, 3, 6) + .34 * bb.noise(132, 7, 21)
    lo, hi = np.quantile(n, .27), np.quantile(n, .77)
    out = bb.runs((n > hi).astype(int) - (n < lo).astype(int))
    glint = bb.runs((bb.noise(151, 5, 4) > .58).astype(int), 5)
    bb.N = 128
    return out, glint


def pictures():
    a, glint = surface()
    out = {t: np.clip(k + a, 0, 7) for t, k in TONES.items()}
    out['shine'] = np.where(glint > 0, bb.SHINE, bb.LIGHT)
    out = {t: bb.colour(np.tile(l, (2, 2))) for t, l in out.items()}       # twice over: a face as long as 64 px needs no cut (LaidQuad)
    return {**out, 'low': bb.colour(np.full((16, 16), bb.LOW))}


if __name__ == '__main__':
    for t, im in pictures().items():
        p = BLOCKS / f'labyrinth_trim_bronze_{t}.png'
        if not locked(p):
            Image.fromarray(im).save(p)
        plain = bb.colour(np.array([[TONES.get(t, bb.LOW)]]))[0, 0]
        print(p.name, im.shape[:2], 'plain', plain.tolist(), 'mean', im.mean((0, 1)).round(1).tolist())
